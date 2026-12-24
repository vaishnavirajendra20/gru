package com.gru.app.core.storage

import android.annotation.SuppressLint
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

/** Top-level folders (master plan 4.2). */
enum class StorageArea(
    val folder: String,
) {
    DATABASE("database"),
    DOCUMENTS("documents"),
    MEMORY("memory"),
    SESSIONS("sessions"),
    MODELS("models"),
    EXPORTS("exports"),
    NOTEBOOKS("notebooks"),
}

data class StoredFile(
    val file: File,
    val bytes: Long,
    val sha256: String,
)

/** Lets a caller follow a long write and refuse the result. */
class WriteCheck(
    /** Called with the bytes copied so far; may throw to stop the write. */
    val onProgress: (Long) -> Unit = {},
    /** A non-null answer discards the new content, so the target keeps what it had. */
    val reject: (bytes: Long, sha256: String) -> AppError? = { _, _ -> null },
    /**
     * For long copies: an interrupted write leaves `<path>.part`, and the next one skips what is already there. The
     * result must then be checked by [reject], as the old part may have come from a different source.
     */
    val resume: Boolean = false,
)

/**
 * App-private files under [root]. A write is atomic: the target holds either the old content or the complete new one.
 * Calls block, so run them on the IO dispatcher. Free space is the plain figure, without the cache Android could
 * clear for us, so the check errs towards "full".
 */
@SuppressLint("UsableSpace")
class FileStore(
    private val root: File,
    private val reserveBytes: Long = DEFAULT_RESERVE_BYTES,
    private val freeSpace: () -> Long = { root.usableSpace },
) {
    /** Creates the folders and removes temporary files left by a killed process. Call once at start-up. */
    fun ensureLayout() {
        StorageArea.entries.forEach { File(root, it.folder).mkdirs() }
        root.walkBottomUp().filter { it.isFile && TEMP_MARK in it.name }.forEach { it.delete() }
    }

    /** [path] is relative, for example `"$documentId/original.pdf"`, and cannot leave its area. */
    fun resolve(
        area: StorageArea,
        path: String,
    ): File {
        val base = File(root, area.folder).canonicalFile
        val target = File(base, path).canonicalFile
        require(target.path.startsWith(base.path + File.separator)) { "path leaves ${area.folder}" }
        return target
    }

    fun write(
        area: StorageArea,
        path: String,
        source: InputStream,
        expectedBytes: Long = 0,
        check: WriteCheck = WriteCheck(),
    ): AppResult<StoredFile> {
        val target = resolve(area, path)
        val suffix = if (check.resume) PART_SUFFIX else TEMP_MARK + UUID.randomUUID()
        val temp = File(target.parentFile, target.name + suffix)
        if (!hasRoomFor(expectedBytes - temp.length())) return AppResult.Err(AppError.StorageFull)
        return try {
            temp.parentFile?.mkdirs()
            val digest = MessageDigest.getInstance(SHA_256)
            val bytes = copy(source, temp, digest, check.onProgress)
            val sha256 = digest.digest().toHex()
            check.reject(bytes, sha256)?.let {
                temp.delete()
                return AppResult.Err(it)
            }
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            AppResult.Ok(StoredFile(target, bytes, sha256))
        } catch (ignored: IOException) {
            AppResult.Err(if (hasRoomFor(1)) AppError.FileUnreadable else AppError.StorageFull)
        } finally {
            if (!check.resume) temp.delete()
        }
    }

    fun sha256(
        file: File,
        onProgress: (Long) -> Unit = {},
    ): String {
        val digest = MessageDigest.getInstance(SHA_256)
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
                total += read
                onProgress(total)
            }
        }
        return digest.digest().toHex()
    }

    fun delete(
        area: StorageArea,
        path: String,
    ): Boolean = resolve(area, path).deleteRecursively()

    fun usedBytes(area: StorageArea): Long = File(root, area.folder).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    /** True when [bytes] fit while keeping the reserve free. */
    fun hasRoomFor(bytes: Long): Boolean = freeSpace() - reserveBytes >= bytes

    private fun copy(
        source: InputStream,
        target: File,
        digest: MessageDigest,
        onProgress: (Long) -> Unit,
    ): Long {
        var total = alreadyCopied(source, target, digest)
        FileOutputStream(target, total > 0).use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                total += read
                onProgress(total)
            }
            output.fd.sync()
        }
        return total
    }

    /** Takes what a part file holds into the digest and moves [source] past it. */
    private fun alreadyCopied(
        source: InputStream,
        part: File,
        digest: MessageDigest,
    ): Long {
        if (!part.isFile) return 0
        var total = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        part.inputStream().use { old ->
            while (true) {
                val read = old.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
                total += read
            }
        }
        var left = total
        while (left > 0) {
            val read = source.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
            if (read < 0) {
                part.delete()
                throw IOException("source is shorter than the part already copied")
            }
            left -= read
        }
        return total
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private companion object {
        const val SHA_256 = "SHA-256"
        const val TEMP_MARK = ".tmp-"
        const val PART_SUFFIX = ".part"
        const val DEFAULT_RESERVE_BYTES = 200L * 1024 * 1024
    }
}

/** The names of what is directly in [area]. */
fun FileStore.names(area: StorageArea): List<String> =
    resolve(area, "x")
        .parentFile
        ?.list()
        ?.toList()
        .orEmpty()
