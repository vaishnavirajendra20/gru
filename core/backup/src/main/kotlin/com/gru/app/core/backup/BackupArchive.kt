package com.gru.app.core.backup

import com.gru.app.core.storage.PendingRestore
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val PLAIN = "GRUBK1P\n"
private const val SEALED = "GRUBK1E\n"
private const val MANIFEST = "manifest"
private const val MAX_MANIFEST = 8 * 1024 * 1024
private const val FILES = "files/"
private const val SETTINGS = "settings/"
private const val HEADER = "gru-backup 1"

/** What a backup says it holds (the plan's `BackupRecord`). */
data class BackupRecord(
    val createdAt: Long,
    val schema: Int,
    val files: Int,
    val bytes: Long,
    /** The top-level folders that a restore replaces. */
    val areas: List<String>,
)

/** Something wrong with a backup file, in terms the screen can explain. */
class BackupProblem(
    val reason: Reason,
) : IOException(reason.name) {
    enum class Reason { NOT_A_BACKUP, NEEDS_PASSPHRASE, DAMAGED_OR_WRONG_PASSPHRASE, NEWER_APP }
}

/**
 * The backup file: a zip, sealed when there is a passphrase, whose last entry lists every file with its size and
 * SHA-256. A file cut off part way has no list and is refused.
 */
internal class BackupWriter(
    out: OutputStream,
    passphrase: String?,
) : AutoCloseable {
    private val zip: ZipOutputStream
    private val lines = mutableListOf<String>()
    private var bytes = 0L

    init {
        out.write((if (passphrase.isNullOrEmpty()) PLAIN else SEALED).toByteArray())
        zip = ZipOutputStream(if (passphrase.isNullOrEmpty()) out else SealedOutput(out, passphrase))
    }

    fun file(
        path: String,
        source: File,
    ) = source.inputStream().use { add(FILES + path, it) }

    fun settings(
        name: String,
        text: String,
    ) = add(SETTINGS + name, text.byteInputStream())

    fun finish(
        createdAt: Long,
        schema: Int,
        areas: List<String>,
    ): BackupRecord {
        val head = listOf(HEADER, "created $createdAt", "schema $schema") + areas.map { "area $it" }
        zip.putNextEntry(ZipEntry(MANIFEST))
        zip.write((head + lines).joinToString("\n").toByteArray())
        zip.closeEntry()
        return BackupRecord(createdAt, schema, lines.size, bytes, areas)
    }

    private fun add(
        name: String,
        source: InputStream,
    ) {
        zip.putNextEntry(ZipEntry(name))
        val digest = MessageDigest.getInstance("SHA-256")
        val size = DigestInputStream(source, digest).copyTo(zip)
        zip.closeEntry()
        bytes += size
        lines += "file ${digest.digest().joinToString("") { "%02x".format(it) }} $size $name"
    }

    override fun close() = zip.close()
}

/** Reads a whole backup into [pending] and checks every file against the list. Nothing is committed. */
internal fun stage(
    input: InputStream,
    passphrase: String?,
    pending: PendingRestore,
    newestSchema: Int,
): BackupRecord {
    val source = BufferedInputStream(input)
    val magic = ByteArray(PLAIN.length)
    var read = 0
    while (read < magic.size) {
        val some = source.read(magic, read, magic.size - read)
        if (some < 0) break
        read += some
    }
    val plain =
        when (String(magic, 0, read)) {
            PLAIN -> source
            SEALED -> SealedInput(source, passphrase?.ifEmpty { null } ?: fail(BackupProblem.Reason.NEEDS_PASSPHRASE))
            else -> fail(BackupProblem.Reason.NOT_A_BACKUP)
        }
    val seen = mutableSetOf<String>()
    var manifest: String? = null
    ZipInputStream(plain).use { zip ->
        generateSequence { zip.nextEntry }.forEach { entry ->
            val name = entry.name
            when {
                manifest != null -> fail(BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE)
                name == MANIFEST -> manifest = String(zip.readAtMost(MAX_MANIFEST))
                else -> seen += stageEntry(name, zip, pending)
            }
        }
    }
    return record(manifest ?: fail(BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE), seen, newestSchema)
}

private fun stageEntry(
    name: String,
    zip: InputStream,
    pending: PendingRestore,
): String {
    val (sha256, size) =
        when {
            name.startsWith(FILES) -> pending.addFile(name.removePrefix(FILES), zip)
            name.startsWith(SETTINGS) -> pending.addExtra(name.removePrefix(SETTINGS), zip)
            else -> fail(BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE)
        }
    return "file $sha256 $size $name"
}

private fun record(
    manifest: String,
    seen: Set<String>,
    newestSchema: Int,
): BackupRecord {
    val lines = manifest.lines()

    fun values(key: String) = lines.filter { it.startsWith("$key ") }.map { it.removePrefix("$key ") }
    val listed = lines.filter { it.startsWith("file ") }.toSet()
    val created = values("created").firstOrNull()?.toLongOrNull()
    val schema = values("schema").firstOrNull()?.toIntOrNull()
    val complete = lines.firstOrNull() == HEADER && listed == seen
    if (!complete || created == null || schema == null) fail(BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE)
    if (schema > newestSchema) fail(BackupProblem.Reason.NEWER_APP)
    val bytes = listed.sumOf { it.split(' ')[2].toLong() }
    return BackupRecord(created, schema, listed.size, bytes, values("area"))
}

private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var read = read(buffer)
    while (read >= 0) {
        if (out.size() + read > limit) fail(BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE)
        out.write(buffer, 0, read)
        read = read(buffer)
    }
    return out.toByteArray()
}

private fun fail(reason: BackupProblem.Reason): Nothing = throw BackupProblem(reason)
