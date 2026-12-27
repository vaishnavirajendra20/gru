package com.gru.app.core.storage

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest

private const val STAGING = "restore-staging"
private const val FILES = "files"
private const val EXTRAS = "extras"
private const val READY = "ready"
private const val SPARE_BYTES = 50L * 1024 * 1024
private const val CHUNK = 64 * 1024

/**
 * A restore in two halves. The files of a backup are first put beside the app's own, and nothing changes until
 * [commit]. They take over in [takeOver], which runs at the next start before anything opens them and can be run again
 * after being cut off.
 */
class PendingRestore(
    private val root: File,
) {
    private val staging = File(root, STAGING)

    fun discard() {
        staging.deleteRecursively()
    }

    /** Keeps [source] as [path] among the files to be put in place, and gives its SHA-256 and length. */
    fun addFile(
        path: String,
        source: InputStream,
    ): Pair<String, Long> = add(File(staging, FILES), path, source)

    /** Something the caller will apply itself, such as settings. */
    fun addExtra(
        name: String,
        source: InputStream,
    ): Pair<String, Long> = add(File(staging, EXTRAS), name, source)

    fun file(path: String): File = inside(File(staging, FILES), path)

    /** From here on the restore will happen. [areas] are the top-level entries it replaces. */
    fun commit(areas: Collection<String>) {
        areas.forEach { require(it.isNotBlank() && '/' !in it && '\\' !in it && it != STAGING && ".." !in it) }
        val marker = File(staging, "$READY.tmp")
        marker.parentFile?.mkdirs()
        FileOutputStream(marker).use {
            it.write(areas.joinToString("\n").toByteArray())
            it.fd.sync()
        }
        if (!marker.renameTo(File(staging, READY))) throw IOException("could not mark the restore as ready")
    }

    /** Puts a committed restore in place; does nothing when there is none. True when something was restored. */
    fun takeOver(extra: (name: String, bytes: ByteArray) -> Unit): Boolean {
        val marker = File(staging, READY)
        if (!marker.isFile) {
            // A restore that never got as far as being committed.
            discard()
            return false
        }
        marker.readLines().filter(String::isNotBlank).forEach { area ->
            val incoming = File(staging, "$FILES/$area")
            // Gone from staging means an earlier, interrupted run already moved it.
            if (incoming.exists()) {
                val target = File(root, area)
                target.deleteRecursively()
                if (!incoming.renameTo(target)) throw IOException("could not put $area in place")
            }
        }
        File(staging, EXTRAS).listFiles()?.forEach { extra(it.name, it.readBytes()) }
        discard()
        return true
    }

    private fun add(
        base: File,
        path: String,
        source: InputStream,
    ): Pair<String, Long> {
        val target = inside(base, path)
        target.parentFile?.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes =
            FileOutputStream(target).use { output ->
                val copied = copyLeavingRoom(DigestInputStream(source, digest), output)
                output.fd.sync()
                copied
            }
        return digest.digest().joinToString("") { "%02x".format(it) } to bytes
    }

    /**
     * Stops before a huge or hostile backup has filled the device. Plain free space is the floor: allocatable bytes
     * counts cache that may not be freed in time.
     */
    @Suppress("UsableSpace")
    private fun copyLeavingRoom(
        source: InputStream,
        output: FileOutputStream,
    ): Long {
        val buffer = ByteArray(CHUNK)
        var total = 0L
        var read = source.read(buffer)
        while (read >= 0) {
            if (root.usableSpace < SPARE_BYTES) throw IOException("no room for the restore")
            output.write(buffer, 0, read)
            total += read
            read = source.read(buffer)
        }
        return total
    }

    private fun inside(
        base: File,
        path: String,
    ): File {
        val canonical = base.canonicalFile
        val target = File(canonical, path).canonicalFile
        require(target.path.startsWith(canonical.path + File.separator)) { "path leaves the restore folder" }
        return target
    }
}
