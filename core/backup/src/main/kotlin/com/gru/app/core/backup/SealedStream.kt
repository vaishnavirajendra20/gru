package com.gru.app.core.backup

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val PIECE = 64 * 1024
private const val TAG_BITS = 128
private const val SALT = 16
private const val PREFIX = 4
private const val KEY_BITS = 256
private const val ROUNDS = 600_000
private const val MOST_ROUNDS = 5_000_000

private class Sealing(
    passphrase: String,
    salt: ByteArray,
    rounds: Int,
    private val prefix: ByteArray,
) {
    private val key: SecretKeySpec

    init {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, rounds, KEY_BITS)
        key = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        spec.clearPassword()
    }

    /** Each piece has its own number, and says whether it is the last, so none can be moved, dropped or cut off. */
    fun run(
        mode: Int,
        number: Long,
        last: Boolean,
        bytes: ByteArray,
        length: Int,
    ): ByteArray {
        val nonce = java.nio.ByteBuffer.allocate(PREFIX + Long.SIZE_BYTES)
        nonce.put(prefix).putLong(number)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(mode, key, GCMParameterSpec(TAG_BITS, nonce.array()))
        cipher.updateAAD(byteArrayOf(if (last) 1 else 0))
        return cipher.doFinal(bytes, 0, length)
    }
}

/** Writes what goes in as AES-GCM pieces under [passphrase]. [close] writes the last piece and must be called. */
internal class SealedOutput(
    out: OutputStream,
    passphrase: String,
) : OutputStream() {
    private val target = DataOutputStream(out)
    private val sealing: Sealing
    private val buffer = ByteArray(PIECE)
    private var filled = 0
    private var number = 0L
    private var closed = false

    init {
        val random = SecureRandom()
        val salt = ByteArray(SALT).also(random::nextBytes)
        val prefix = ByteArray(PREFIX).also(random::nextBytes)
        target.write(salt)
        target.writeInt(ROUNDS)
        target.write(prefix)
        sealing = Sealing(passphrase, salt, ROUNDS, prefix)
    }

    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

    override fun write(
        b: ByteArray,
        off: Int,
        len: Int,
    ) {
        var from = off
        var left = len
        while (left > 0) {
            if (filled == PIECE) piece(last = false)
            val some = minOf(left, PIECE - filled)
            b.copyInto(buffer, filled, from, from + some)
            filled += some
            from += some
            left -= some
        }
    }

    private fun piece(last: Boolean) {
        val sealed = sealing.run(Cipher.ENCRYPT_MODE, number++, last, buffer, filled)
        target.writeBoolean(last)
        target.writeInt(sealed.size)
        target.write(sealed)
        filled = 0
    }

    override fun close() {
        if (closed) return
        closed = true
        piece(last = true)
        target.close()
    }
}

/** Reads what [SealedOutput] wrote. Fails on a wrong passphrase and on a changed or shortened file. */
internal class SealedInput(
    input: InputStream,
    passphrase: String,
) : InputStream() {
    private val source = DataInputStream(input)
    private val sealing: Sealing
    private var piece = ByteArray(0)
    private var at = 0
    private var number = 0L
    private var ended = false

    init {
        val salt = ByteArray(SALT).also(source::readFully)
        val rounds = source.readInt()
        if (rounds !in 1..MOST_ROUNDS) throw IOException("not a backup")
        val prefix = ByteArray(PREFIX).also(source::readFully)
        sealing = Sealing(passphrase, salt, rounds, prefix)
    }

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toUByte().toInt()
    }

    override fun read(
        b: ByteArray,
        off: Int,
        len: Int,
    ): Int {
        while (at == piece.size && !ended) next()
        if (at == piece.size) return -1
        val some = minOf(len, piece.size - at)
        piece.copyInto(b, off, at, at + some)
        at += some
        return some
    }

    private fun next() {
        val last = source.readBoolean()
        val length = source.readInt()
        if (length !in 0..PIECE + TAG_BITS / Byte.SIZE_BITS) throw IOException("damaged backup")
        val sealed = ByteArray(length).also(source::readFully)
        piece = sealing.run(Cipher.DECRYPT_MODE, number++, last, sealed, length)
        at = 0
        ended = last
    }

    override fun close() = source.close()
}
