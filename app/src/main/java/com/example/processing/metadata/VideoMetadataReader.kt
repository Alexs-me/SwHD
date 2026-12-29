package com.example.processing.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.storage.TemporaryFileManager
import com.example.domain.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

/**
 * Reads video and photo metadata directly on device without network access,
 * and generates cached JPEG thumbnails for UI previews and history rows.
 */
class VideoMetadataReader(
    private val context: Context,
    private val tempFileManager: TemporaryFileManager
) {

    suspend fun readMetadata(uri: Uri): Result<VideoMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val mimeType = context.contentResolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
            val displayName = queryDisplayName(uri) ?: uri.lastPathSegment ?: "media"
            val sizeBytes = queryFileSize(uri)
            val isPhoto = mimeType.startsWith("image/") ||
                displayName.lowercase().let {
                    it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
                }

            if (isPhoto) {
                readPhotoMetadata(uri, displayName, mimeType, sizeBytes)
            } else {
                readVideoMetadata(uri, displayName, mimeType, sizeBytes)
            }
        }
    }

    private fun readVideoMetadata(
        uri: Uri,
        displayName: String,
        mimeType: String,
        sizeBytes: Long
    ): VideoMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val hasAudioStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            val hasAudio = hasAudioStr.equals("yes", ignoreCase = true)
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull() ?: 0L
            val resolvedMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?: mimeType
            val fps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    ?.toDoubleOrNull() ?: 0.0
                if (frameCount > 0 && durationMs > 0) {
                    ((frameCount / (durationMs / 1000.0)).toFloat()).coerceIn(1f, 240f)
                } else 30f
            } else 30f

            val thumbFile = tempFileManager.createThumbnailFile(uri.toString())
            if (!thumbFile.exists()) {
                val frame = retriever.getFrameAtTime(
                    (durationMs.coerceAtLeast(1000L) / 4L) * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.getFrameAtTime(0L)
                if (frame != null) {
                    saveScaledThumbnail(frame, thumbFile.absolutePath)
                    frame.recycle()
                }
            }

            VideoMetadata(
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = resolvedMime,
                isPhoto = false,
                durationMs = durationMs,
                width = width,
                height = height,
                rotationDegrees = normalizeRotation(rotation),
                sizeBytes = sizeBytes,
                hasAudio = hasAudio,
                frameRate = fps,
                videoCodec = resolvedMime,
                bitrateBps = bitrate,
                thumbnailPath = thumbFile.absolutePath.takeIf { thumbFile.exists() }
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readPhotoMetadata(
        uri: Uri,
        displayName: String,
        mimeType: String,
        sizeBytes: Long
    ): VideoMetadata {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        val rotation = readExifRotation(uri)
        val thumbFile = tempFileManager.createThumbnailFile(uri.toString())
        if (!thumbFile.exists()) {
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, 360, 360)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
            if (rawBitmap != null) {
                val rotated = rotateBitmapIfNeeded(rawBitmap, rotation)
                saveScaledThumbnail(rotated, thumbFile.absolutePath)
                if (rotated !== rawBitmap) rotated.recycle()
                rawBitmap.recycle()
            }
        }

        return VideoMetadata(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            isPhoto = true,
            durationMs = 5000L,
            width = bounds.outWidth.coerceAtLeast(0),
            height = bounds.outHeight.coerceAtLeast(0),
            rotationDegrees = rotation,
            sizeBytes = sizeBytes,
            hasAudio = false,
            frameRate = 30f,
            videoCodec = mimeType,
            thumbnailPath = thumbFile.absolutePath.takeIf { thumbFile.exists() }
        )
    }

    fun readExifRotation(uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        val norm = normalizeRotation(degrees)
        if (norm == 0) return bitmap
        val matrix = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun saveScaledThumbnail(source: Bitmap, targetPath: String) {
        val maxEdge = 360
        val scale = (maxEdge.toFloat() / maxOf(source.width, source.height).coerceAtLeast(1))
            .coerceAtMost(1f)
        val w = (source.width * scale).toInt().coerceAtLeast(1)
        val h = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, w, h, true)
        FileOutputStream(targetPath).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
        if (scaled !== source) scaled.recycle()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun queryFileSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(
                uri, arrayOf(OpenableColumns.SIZE), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) cursor.getLong(idx) else 0L
                } else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private fun normalizeRotation(degrees: Int): Int {
        val m = ((degrees % 360) + 360) % 360
        return when (m) {
            90, 180, 270 -> m
            else -> 0
        }
    }
}
