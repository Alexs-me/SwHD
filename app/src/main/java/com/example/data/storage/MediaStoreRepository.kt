package com.example.data.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.domain.model.ProcessingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Exports processed MP4 files to Movies/SwCiputih/ using Scoped Storage / MediaStore,
 * and generates safe FileProvider intents for sharing.
 */
class MediaStoreRepository(private val context: Context) {

    suspend fun saveVideoToGallery(
        sourceFile: File,
        displayName: String = sourceFile.name,
        relativeFolder: String = DEFAULT_RELATIVE_FOLDER
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                throw ProcessingException.StorageError("File hasil pemrosesan tidak ditemukan atau kosong.")
            }

            val finalName = if (displayName.endsWith(".mp4", ignoreCase = true)) {
                displayName
            } else {
                "$displayName.mp4"
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, finalName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, relativeFolder)
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                    put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000L)
                    put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000L)
                }

                val resolver = context.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = resolver.insert(collection, values)
                    ?: throw ProcessingException.StorageError("Gagal membuat entri galeri MediaStore.")

                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: throw ProcessingException.StorageError("Gagal membuka aliran penyimpanan MediaStore.")

                    val completeValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, completeValues, null, null)
                    uri
                } catch (t: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw ProcessingException.StorageError(
                        "Gagal menulis video ke galeri: ${t.localizedMessage ?: "error"}",
                        t
                    )
                }
            } else {
                @Suppress("DEPRECATION")
                val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                val targetDir = File(moviesDir, SUBFOLDER_NAME).apply { mkdirs() }
                val destFile = File(targetDir, finalName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(destFile).use { out ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, finalName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    @Suppress("DEPRECATION")
                    put(MediaStore.Video.Media.DATA, destFile.absolutePath)
                }
                context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: Uri.fromFile(destFile)
            }
        }
    }

    fun buildShareIntent(file: File, chooserTitle: String = "Bagikan Video SwCiputih"): Intent {
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, chooserTitle)
    }

    fun buildShareIntentFromUri(uri: Uri, chooserTitle: String = "Bagikan Video SwCiputih"): Intent {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, chooserTitle)
    }

    companion object {
        const val SUBFOLDER_NAME = "SwCiputih"
        const val DEFAULT_RELATIVE_FOLDER = "Movies/SwCiputih/"
    }
}
