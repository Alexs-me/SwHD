package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.utils.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

/**
 * Safely manages private temporary staging files and processed output cache.
 */
class TemporaryFileManager(private val context: Context) {

    val tempDir: File
        get() = File(context.cacheDir, "temp").apply { mkdirs() }

    val processedDir: File
        get() = File(context.cacheDir, "processed").apply { mkdirs() }

    val thumbsDir: File
        get() = File(context.cacheDir, "thumbs").apply { mkdirs() }

    suspend fun copyUriToTemp(uri: Uri, preferredName: String, extensionFallback: String): File =
        withContext(Dispatchers.IO) {
            val safeName = Formatters.sanitizeFileName(preferredName)
            val ext = resolveExtension(uri, preferredName, extensionFallback)
            val target = File(tempDir, "${safeName}_${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("Tidak dapat membuka file media dari perangkat.")
            target
        }

    fun createOutputFile(sourceName: String, profileId: String, clipIndex: Int, totalClips: Int): File {
        val safeName = Formatters.sanitizeFileName(sourceName)
        val partSuffix = if (totalClips > 1) "_p${clipIndex + 1}of$totalClips" else ""
        val stamp = System.currentTimeMillis()
        return File(processedDir, "SwCiputih_${safeName}_${profileId}${partSuffix}_${stamp}.mp4")
    }

    fun createTempPngFile(prefix: String): File {
        return File(tempDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.png")
    }

    fun createThumbnailFile(key: String): File {
        val hash = sha256OfString(key).take(16)
        return File(thumbsDir, "thumb_${hash}.jpg")
    }

    fun getCacheUsageBytes(): Long {
        return dirSize(tempDir) + dirSize(processedDir) + dirSize(thumbsDir)
    }

    fun getTempUsageBytes(): Long = dirSize(tempDir)

    fun getProcessedUsageBytes(): Long = dirSize(processedDir)

    suspend fun clearTempFiles(): Int = withContext(Dispatchers.IO) {
        deleteChildren(tempDir)
    }

    suspend fun clearProcessedOutputs(): Int = withContext(Dispatchers.IO) {
        deleteChildren(processedDir)
    }

    suspend fun clearAllCache(): Int = withContext(Dispatchers.IO) {
        deleteChildren(tempDir) + deleteChildren(processedDir) + deleteChildren(thumbsDir)
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun sha256OfFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256OfString(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun resolveExtension(uri: Uri, name: String, fallback: String): String {
        val fromName = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (fromName.length in 2..5 && fromName.all { it.isLetterOrDigit() }) return fromName
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        return when {
            mime.contains("mp4") -> "mp4"
            mime.contains("quicktime") || mime.contains("mov") -> "mov"
            mime.contains("webm") -> "webm"
            mime.contains("matroska") || mime.contains("mkv") -> "mkv"
            mime.contains("3gpp") -> "3gp"
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            else -> fallback
        }
    }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun deleteChildren(dir: File): Int {
        if (!dir.exists()) return 0
        var count = 0
        dir.listFiles()?.forEach { child ->
            if (child.deleteRecursively()) count++
        }
        return count
    }
}
