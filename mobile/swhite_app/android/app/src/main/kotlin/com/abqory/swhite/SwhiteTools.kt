package com.abqory.swhite

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback
import com.arthenica.ffmpegkit.LogCallback
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.StatisticsCallback
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors

/** Status saver, converter, compressor, history storage and notifications. */
class SwhiteTools(private val activity: Activity) {
    companion object {
        private const val TREE_REQUEST = 5201
        private const val VIDEO_REQUEST = 5202
        private const val NOTIFY_REQUEST = 5203
        private const val PREFS = "swhite"
        private const val STATUS_PATH = "Android/media/com.whatsapp/WhatsApp/Media/.Statuses"
    }

    private val io = Executors.newFixedThreadPool(2)
    private val prefs by lazy { activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val workDir by lazy { File(activity.cacheDir, "tools").apply { mkdirs() } }
    private lateinit var channel: MethodChannel
    private var pending: MethodChannel.Result? = null

    fun register(messenger: BinaryMessenger) {
        channel = MethodChannel(messenger, "swhite/tools")
        channel.setMethodCallHandler(::handle)
    }

    private fun handle(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "hasStatusAccess" -> result.success(treeUri() != null)
            "requestStatusAccess" -> requestTree(result)
            "revokeStatusAccess" -> background(result) {
                treeUri()?.let {
                    activity.contentResolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                prefs.edit().remove("tree").apply()
                null
            }
            "listStatuses" -> background(result) { listStatuses() }
            "thumbnail" -> background(result) {
                thumbnail(Uri.parse(call.argument("uri")), call.argument<Boolean>("video") == true,
                    call.argument<Int>("size") ?: 360)
            }
            "save" -> background(result) {
                save(Uri.parse(call.argument("uri")), call.argument<String>("name")!!,
                    call.argument<String>("mime")!!, call.argument<Boolean>("copy") == true)
            }
            "open" -> view(Uri.parse(call.argument("uri")), call.argument<String>("mime")!!, false, result)
            "share" -> view(Uri.parse(call.argument("uri")), call.argument<String>("mime")!!, true, result)
            "pickVideo" -> pickVideo(result)
            "process" -> process(call, result)
            "notify" -> {
                notifyDone(call.argument<String>("title")!!, call.argument<String>("text")!!)
                result.success(null)
            }
            "cancel" -> {
                call.argument<Number>("session")?.let { FFmpegKit.cancel(it.toLong()) } ?: FFmpegKit.cancel()
                result.success(null)
            }
            "getStore" -> result.success(prefs.getString("store_${call.argument<String>("key")}", null))
            "setStore" -> {
                prefs.edit().putString("store_${call.argument<String>("key")}", call.argument<String>("value")).apply()
                result.success(null)
            }
            "cacheSize" -> background(result) { workDir.walk().filter { it.isFile }.sumOf { it.length() } }
            "clearToolCache" -> background(result) { workDir.listFiles()?.forEach { it.delete() }; null }
            "requestNotifications" -> {
                if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFY_REQUEST)
                }
                result.success(null)
            }
            else -> result.notImplemented()
        }
    }

    private fun background(result: MethodChannel.Result, work: () -> Any?) {
        io.execute {
            try {
                val value = work()
                activity.runOnUiThread { result.success(value) }
            } catch (error: Exception) {
                activity.runOnUiThread { result.error("SWHITE", error.message ?: "Terjadi kesalahan.", null) }
            }
        }
    }

    // ---- Status WhatsApp (Storage Access Framework) ----

    private fun treeUri(): Uri? {
        val saved = prefs.getString("tree", null) ?: return null
        val uri = Uri.parse(saved)
        return uri.takeIf { activity.contentResolver.persistedUriPermissions.any { p -> p.uri == uri } }
    }

    private fun requestTree(result: MethodChannel.Result) {
        if (pending != null) return result.error("BUSY", "Pemilih sudah terbuka.", null)
        pending = result
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(
            DocumentsContract.EXTRA_INITIAL_URI,
            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$STATUS_PATH"),
        )
        activity.startActivityForResult(intent, TREE_REQUEST)
    }

    private fun listStatuses(): List<Map<String, Any>> {
        val tree = treeUri() ?: return emptyList()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val items = mutableListOf<Map<String, Any>>()
        activity.contentResolver.query(children, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val mime = c.getString(2) ?: continue
                if (!mime.startsWith("image/") && !mime.startsWith("video/")) continue
                items += mapOf(
                    "uri" to DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)).toString(),
                    "name" to c.getString(1),
                    "mime" to mime,
                    "size" to c.getLong(3),
                    "modified" to c.getLong(4),
                )
            }
        }
        return items.sortedByDescending { it["modified"] as Long }
    }

    private fun thumbnail(uri: Uri, video: Boolean, size: Int): ByteArray? {
        val bitmap: Bitmap = (if (video) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(activity, uri)
                retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, size, size)
            } finally {
                retriever.release()
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            activity.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= size) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            activity.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }) ?: return null
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }

    // ---- Galeri ----

    /** Byte-for-byte copy into the gallery, so quality is unchanged. */
    private fun save(source: Uri, name: String, mime: String, copy: Boolean): Map<String, Any> {
        val resolver = activity.contentResolver
        val video = mime.startsWith("video/")
        val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val folder = (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/Swhite/"
        val finalName = if (copy) "salinan_${System.currentTimeMillis()}_$name" else name
        if (!copy) {
            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE),
                "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                arrayOf(name, folder),
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    return mapOf(
                        "uri" to ContentUris.withAppendedId(collection, c.getLong(0)).toString(),
                        "name" to name, "size" to c.getLong(1), "duplicate" to true,
                    )
                }
            }
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = resolver.insert(collection, values) ?: error("Galeri menolak file ini.")
        try {
            var size = 0L
            resolver.openInputStream(source).use { input ->
                resolver.openOutputStream(target).use { output ->
                    size = input!!.copyTo(output!!)
                }
            }
            resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return mapOf("uri" to target.toString(), "name" to finalName, "size" to size, "duplicate" to false)
        } catch (error: Exception) {
            resolver.delete(target, null, null)
            throw error
        }
    }

    private fun view(uri: Uri, mime: String, share: Boolean, result: MethodChannel.Result) {
        try {
            activity.contentResolver.openFileDescriptor(uri, "r")!!.close()
            val intent = if (share) {
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    "Bagikan",
                )
            } else {
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(intent)
            result.success(null)
        } catch (error: Exception) {
            result.error("OPEN", "File sudah tidak tersedia atau tidak ada aplikasi pembuka.", null)
        }
    }

    // ---- Converter & Compressor ----

    private fun pickVideo(result: MethodChannel.Result) {
        if (pending != null) return result.error("BUSY", "Pemilih sudah terbuka.", null)
        pending = result
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")
        activity.startActivityForResult(intent, VIDEO_REQUEST)
    }

    private fun importVideo(uri: Uri): Map<String, Any> {
        var name = "video.mp4"
        activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0)
        }
        val file = File(workDir, "in_${System.currentTimeMillis()}.${name.substringAfterLast('.', "mp4")}")
        activity.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.path)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull() ?: 0L
            return mapOf(
                "path" to file.path, "name" to name, "size" to file.length(),
                "durationMs" to number(MediaMetadataRetriever.METADATA_KEY_DURATION),
                "width" to number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),
                "height" to number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),
            )
        } finally {
            retriever.release()
        }
    }

    private fun process(call: MethodCall, result: MethodChannel.Result) {
        val input = File(call.argument<String>("path")!!)
        if (!input.canonicalPath.startsWith(workDir.canonicalPath + File.separator) || !input.exists()) {
            return result.error("INPUT", "Pilih video lagi.", null)
        }
        val format = call.argument<String>("format")!!
        val crf = call.argument<Int>("crf")
        val height = call.argument<Int>("height") ?: 0
        val durationMs = call.argument<Number>("durationMs")?.toDouble() ?: 0.0
        val base = call.argument<String>("name")!!.substringBeforeLast('.')
        val tag = if (crf == null) "convert" else "kompres"
        val output = File(workDir, "${base}_${tag}_${System.currentTimeMillis()}.$format")
        val mime = when (format) {
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "avi" -> "video/avi"
            else -> "video/mp4"
        }

        val head = arrayOf("-y", "-i", input.path, "-map", "0:v:0", "-map", "0:a?")
        val scale = if (height > 0) {
            "scale='if(gt(iw,ih),-2,trunc(min($height,iw)/2)*2)':'if(gt(iw,ih),trunc(min($height,ih)/2)*2,-2)'"
        } else {
            "scale=trunc(iw/2)*2:trunc(ih/2)*2"
        }
        val avi = arrayOf("-vf", scale, "-c:v", "mpeg4", "-q:v", "4", "-c:a", "libmp3lame", output.path)
        val h264 = arrayOf(
            "-vf", scale, "-c:v", "libx264", "-preset", "veryfast", "-crf", (crf ?: 18).toString(),
            "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "128k", output.path,
        )
        val encode = head + if (format == "avi") avi else h264
        // Changing container only: try a lossless stream copy first. AVI codecs
        // often produce broken MP4 files when copied, so those are re-encoded.
        val canCopy = crf == null && format != "avi" && call.argument<Boolean>("reencode") != true &&
            !input.extension.equals("avi", true)

        fun run(args: Array<String>, fallback: Array<String>?) {
            val session = FFmpegKit.executeWithArgumentsAsync(
                args,
                FFmpegSessionCompleteCallback { session ->
                    val code = session.returnCode
                    when {
                        ReturnCode.isSuccess(code) -> background(result) {
                            try {
                                save(Uri.fromFile(output), output.name, mime, false)
                            } finally {
                                output.delete()
                                input.delete()
                            }
                        }
                        ReturnCode.isCancel(code) || fallback == null -> activity.runOnUiThread {
                            output.delete()
                            result.error(
                                if (ReturnCode.isCancel(code)) "CANCELLED" else "FFMPEG",
                                if (ReturnCode.isCancel(code)) "Dibatalkan." else "Video ini gagal diproses.",
                                null,
                            )
                        }
                        else -> activity.runOnUiThread { run(fallback, null) }
                    }
                },
                LogCallback { },
                StatisticsCallback { stats ->
                    if (durationMs > 0) {
                        val progress = (stats.time.toDouble() / durationMs).coerceIn(0.0, 1.0)
                        activity.runOnUiThread { channel.invokeMethod("progress", progress) }
                    }
                },
            )
            channel.invokeMethod("session", session.sessionId)
        }

        if (canCopy) run(head + arrayOf("-c", "copy", output.path), encode) else run(encode, null)
    }

    // ---- Notifikasi ----

    fun notifyDone(title: String, text: String) {
        val manager = activity.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("swhite_done", "Proses selesai", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification = android.app.Notification.Builder(activity, "swhite_done")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        manager.notify(title.hashCode(), notification)
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != TREE_REQUEST && requestCode != VIDEO_REQUEST) return false
        val result = pending ?: return true
        pending = null
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null) {
            result.success(if (requestCode == TREE_REQUEST) false else null)
        } else if (requestCode == VIDEO_REQUEST) {
            background(result) { importVideo(uri) }
        } else {
            val id = DocumentsContract.getTreeDocumentId(uri)
            if (!id.endsWith(".Statuses") || !id.contains("com.whatsapp/")) {
                result.error("WRONG_FOLDER", "Pilih folder .Statuses milik WhatsApp biasa.", null)
            } else {
                activity.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("tree", uri.toString()).apply()
                result.success(true)
            }
        }
        return true
    }

    fun dispose() {
        io.shutdown()
    }
}
