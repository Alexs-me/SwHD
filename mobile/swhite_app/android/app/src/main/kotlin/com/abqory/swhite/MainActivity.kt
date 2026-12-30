package com.abqory.swhite

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : FlutterActivity() {
    companion object {
        const val METHOD_CHANNEL = "com.abqory.swhite/video"
        const val EVENT_CHANNEL = "com.abqory.swhite/video_events"
        const val MAX_FILES = 3
        const val PICK_VIDEOS_REQUEST = 4107
        const val PICK_PHOTOS_REQUEST = 4109
        private val PHOTO_MIME_TYPES = arrayOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif")
        // Small app state (for example, whether the rating prompt was shown).
        private const val APP_PREFS = "app"
        private const val APP_STATE_KEY = "state"
    }

    private val ioExecutor = Executors.newSingleThreadExecutor()
    // Self-host delivery in the MAX edition; an empty stand-in in global.
    private val selfHostChannel = SelfHostChannel(this)
    private val swhiteTools = SwhiteTools(this)
    private var eventSink: EventChannel.EventSink? = null
    private var pendingPickResult: MethodChannel.Result? = null
    private var pendingMaxFiles = MAX_FILES
    private val videoProcessor by lazy {
        LocalVideoProcessor(applicationContext) { event ->
            runOnUiThread { eventSink?.success(event) }
        }
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_CHANNEL)
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    eventSink = events
                }

                override fun onCancel(arguments: Any?) {
                    eventSink = null
                }
            })

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, METHOD_CHANNEL)
            .setMethodCallHandler(::handleMethodCall)

        swhiteTools.register(flutterEngine.dartExecutor.binaryMessenger)
        selfHostChannel.register(flutterEngine.dartExecutor.binaryMessenger)
    }

    private fun handleMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "platformReady" -> result.success(true)
            "pickVideos" -> pickVideos(call, result)
            "pickPhotos" -> pickPhotos(call, result)
            "startProcessing" -> startProcessing(call, result)
            "getProcessedClips" -> result.success(videoProcessor.getProcessedClips())
            "cancelProcessing" -> {
                videoProcessor.cancel()
                result.success(null)
            }
            "clearProcessedClips" -> clearProcessedClips(result)
            "openExternalUrl" -> openExternalUrl(call, result)
            "getAppState" -> result.success(
                getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE).getString(APP_STATE_KEY, null),
            )
            "setAppState" -> {
                val json = call.argument<String>("json")
                if (json == null || json.length > 4096) {
                    result.error("INVALID_STATE", "App state is missing or too large.", null)
                    return
                }
                getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
                    .edit().putString(APP_STATE_KEY, json).apply()
                result.success(null)
            }
            "deleteCachedFile" -> deleteCachedFile(call, result)
            "clearCache" -> clearAppCache(result)
            else -> result.notImplemented()
        }
    }

    private fun startProcessing(call: MethodCall, result: MethodChannel.Result) {
        try {
            videoProcessor.start(
                rawVideos = call.argument<List<Any?>>("videos"),
                profileId = call.argument<String>("profile"),
            )
            result.success(null)
        } catch (error: IllegalStateException) {
            result.error("PROCESSING_BUSY", error.message, null)
        } catch (error: IllegalArgumentException) {
            result.error("INVALID_PROCESSING_REQUEST", error.message, null)
        }
    }

    private fun openExternalUrl(call: MethodCall, result: MethodChannel.Result) {
        val url = call.argument<String>("url")
        val uri = url?.let(Uri::parse)
        val scheme = uri?.scheme?.lowercase()
        val host = uri?.host?.lowercase()
        val path = uri?.path.orEmpty().trimEnd('/')

        val allowed = scheme == "https" &&
            (host == "wa.me" || (host == "www.instagram.com" && path == "/abqoryme"))
        if (uri == null || !allowed) {
            result.error("INVALID_URL", "Tautan ini tidak diizinkan.", null)
            return
        }

        try {
            val action = Intent.ACTION_VIEW
            startActivity(Intent(action, uri))
            result.success(null)
        } catch (error: Exception) {
            result.error("OPEN_URL_FAILED", "Tautan tidak bisa dibuka.", null)
        }
    }

    @Suppress("DEPRECATION")
    private fun pickVideos(call: MethodCall, result: MethodChannel.Result) {
        if (pendingPickResult != null) {
            result.error("PICK_IN_PROGRESS", "Pemilih video sudah terbuka.", null)
            return
        }
        pendingPickResult = result
        pendingMaxFiles = (call.argument<Int>("maxFiles") ?: MAX_FILES).coerceIn(1, MAX_FILES)

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, pendingMaxFiles > 1)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try {
            startActivityForResult(intent, PICK_VIDEOS_REQUEST)
        } catch (error: Exception) {
            pendingPickResult = null
            result.error("PICKER_UNAVAILABLE", "Tidak ada pemilih video di perangkat ini.", null)
        }
    }

    @Suppress("DEPRECATION")
    private fun pickPhotos(call: MethodCall, result: MethodChannel.Result) {
        if (pendingPickResult != null) {
            result.error("PICK_IN_PROGRESS", "Pemilih sudah terbuka.", null)
            return
        }
        pendingPickResult = result
        pendingMaxFiles = (call.argument<Int>("maxFiles") ?: LocalVideoProcessor.MAX_PHOTO_FILES)
            .coerceIn(1, LocalVideoProcessor.MAX_PHOTO_FILES)

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_MIME_TYPES, PHOTO_MIME_TYPES)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, pendingMaxFiles > 1)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivityForResult(intent, PICK_PHOTOS_REQUEST)
        } catch (error: Exception) {
            pendingPickResult = null
            result.error("PICKER_UNAVAILABLE", "Tidak ada pemilih foto di perangkat ini.", null)
        }
    }

    @Deprecated("Uses the Android document picker callback supported by FlutterActivity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (swhiteTools.onActivityResult(requestCode, resultCode, data)) return
        if (requestCode != PICK_VIDEOS_REQUEST && requestCode != PICK_PHOTOS_REQUEST) {
            super.onActivityResult(requestCode, resultCode, data)
            return
        }
        val photos = requestCode == PICK_PHOTOS_REQUEST
        val maxFiles = if (photos) LocalVideoProcessor.MAX_PHOTO_FILES else MAX_FILES

        val result = pendingPickResult
        pendingPickResult = null
        if (result == null) return
        if (resultCode != Activity.RESULT_OK) {
            result.success(emptyList<Map<String, Any?>>())
            return
        }

        val uris = mutableListOf<Uri>()
        val clipData = data?.clipData
        if (clipData != null) {
            for (index in 0 until clipData.itemCount) {
                uris.add(clipData.getItemAt(index).uri)
            }
        } else {
            data?.data?.let(uris::add)
        }

        if (uris.isEmpty()) {
            result.success(emptyList<Map<String, Any?>>())
            return
        }

        val selected = uris.take(pendingMaxFiles.coerceIn(1, maxFiles))
        ioExecutor.execute {
            val videos = mutableListOf<Map<String, Any?>>()
            try {
                selected.forEach { uri -> videos.add(if (photos) copyPickedPhoto(uri) else copyPickedVideo(uri)) }
                runOnUiThread { result.success(videos) }
            } catch (error: Exception) {
                videos.forEach { video ->
                    (video["path"] as? String)?.let { path -> File(path).delete() }
                }
                runOnUiThread {
                    result.error(
                        "PICK_FAILED",
                        error.message ?: "File terpilih tidak bisa dibaca.",
                        null,
                    )
                }
            }
        }
    }

    private fun copyPickedVideo(uri: Uri): Map<String, Any?> {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Some document providers grant only temporary permission; copying now is sufficient.
        }

        val originalName = queryDisplayName(uri) ?: "video_${System.currentTimeMillis()}.mp4"
        val safeName = originalName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .takeLast(120)
            .ifBlank { "video.mp4" }
        val selectedDir = File(cacheDir, "selected").apply { mkdirs() }
        val target = File(selectedDir, "${UUID.randomUUID()}_$safeName")

        try {
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Video tidak bisa dibuka." }
                target.outputStream().use { output -> input.copyTo(output) }
            }

            if (target.length() <= 0) {
                error("Video kosong.")
            }

            val metadata = readVideoMetadata(target)
            return mapOf(
                "id" to UUID.randomUUID().toString(),
                "path" to target.absolutePath,
                "name" to originalName,
                "sizeBytes" to target.length(),
                "durationSeconds" to metadata.durationSeconds,
                "width" to metadata.width,
                "height" to metadata.height,
            )
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }

    private fun copyPickedPhoto(uri: Uri): Map<String, Any?> {
        val originalName = queryDisplayName(uri) ?: "photo_${System.currentTimeMillis()}.jpg"
        val safeName = originalName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .takeLast(120)
            .ifBlank { "photo.jpg" }
        val selectedDir = File(cacheDir, "selected").apply { mkdirs() }
        val target = File(selectedDir, "${UUID.randomUUID()}_$safeName")

        try {
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Foto tidak bisa dibuka." }
                target.outputStream().use { output -> input.copyTo(output) }
            }
            if (target.length() <= 0) error("Foto kosong.")

            // Size from the header only. EXIF rotation is applied later, when
            // the frame is drawn.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            var width = bounds.outWidth
            var height = bounds.outHeight
            if (width <= 0 || height <= 0) {
                // Some formats (older HEIC encoders) only decode through ImageDecoder.
                try {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(target)) { decoder, info, _ ->
                        width = info.size.width
                        height = info.size.height
                        decoder.setTargetSampleSize(16)
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }.recycle()
                } catch (_: Exception) {
                    width = 0
                    height = 0
                }
            }
            if (width <= 0 || height <= 0) {
                error("\"$originalName\" tidak bisa dibaca. Coba JPEG atau PNG.")
            }
            return mapOf(
                "id" to UUID.randomUUID().toString(),
                "path" to target.absolutePath,
                "name" to originalName,
                "sizeBytes" to target.length(),
                "durationSeconds" to null,
                "width" to width,
                "height" to height,
                "kind" to "photo",
            )
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }

    private fun queryDisplayName(uri: Uri): String? =
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index < 0) null else cursor.getString(index)
            }

    private fun readVideoMetadata(file: File): VideoMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            var width = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?: 0
            var height = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?: 0
            val rotation = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()
                ?: 0
            if (rotation == 90 || rotation == 270) {
                val oldWidth = width
                width = height
                height = oldWidth
            }
            VideoMetadata(durationMs / 1000.0, width, height)
        } finally {
            retriever.release()
        }
    }

    private fun clearProcessedClips(result: MethodChannel.Result) {
        if (videoProcessor.isProcessing) {
            result.error("PROCESSING_BUSY", "Batalkan proses sebelum mengganti pilihan.", null)
            return
        }
        ioExecutor.execute {
            try {
                videoProcessor.clearProcessedOutputs()
                runOnUiThread { result.success(null) }
            } catch (error: Exception) {
                runOnUiThread { result.error("CLEAR_PROCESSED_FAILED", error.message, null) }
            }
        }
    }

    private fun deleteCachedFile(call: MethodCall, result: MethodChannel.Result) {
        if (videoProcessor.isProcessing) {
            result.error("PROCESSING_BUSY", "Tunggu proses selesai sebelum menghapus file.", null)
            return
        }
        val path = call.argument<String>("path")
        if (path.isNullOrBlank()) {
            result.error("INVALID_PATH", "A cached file path is required.", null)
            return
        }
        ioExecutor.execute {
            try {
                val deleted = deleteIfInsideCache(path)
                runOnUiThread { result.success(deleted) }
            } catch (error: Exception) {
                runOnUiThread { result.error("DELETE_FAILED", error.message, null) }
            }
        }
    }

    private fun clearAppCache(result: MethodChannel.Result) {
        if (videoProcessor.isProcessing) {
            result.error("PROCESSING_BUSY", "Batalkan proses sebelum membersihkan file.", null)
            return
        }
        ioExecutor.execute {
            try {
                videoProcessor.clearProcessedOutputs()
                listOf("selected", "processed").forEach { name ->
                    File(cacheDir, name).deleteRecursively()
                }
                runOnUiThread { result.success(null) }
            } catch (error: Exception) {
                runOnUiThread { result.error("CLEAR_FAILED", error.message, null) }
            }
        }
    }

    private fun deleteIfInsideCache(path: String): Boolean {
        val file = File(path).canonicalFile
        val ownedRoots = listOf("selected", "processed").map { name ->
            File(cacheDir, name).canonicalFile
        }
        require(ownedRoots.any { root -> file.path.startsWith(root.path + File.separator) }) {
            "Refusing to delete a file outside Swhite media storage."
        }
        return !file.exists() || file.delete()
    }

    override fun onDestroy() {
        pendingPickResult?.error("ACTIVITY_DESTROYED", "Pemilih ditutup.", null)
        pendingPickResult = null
        videoProcessor.shutdown()
        selfHostChannel.dispose()
        swhiteTools.dispose()
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private data class VideoMetadata(
        val durationSeconds: Double,
        val width: Int,
        val height: Int,
    )
}
