package com.example.selfhost

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import java.io.File
import java.io.FileOutputStream
import org.json.JSONObject

/**
 * Dedicated ":selfhost" foreground service matching StatusDrop's process isolation design.
 * Extracts bundled main.js, bot.mjs, and package.json into private app storage and
 * tracks lifecycle when an embedded nodejs-mobile runtime (libnode.so) is present.
 */
class SelfHostService : Service() {

    private external fun startNodeWithArguments(arguments: Array<String>): Int

    private fun startNodeRuntime() {
        synchronized(runtimeLock) {
            if (runtimeStarted) {
                Log.i(TAG, "Runtime Node.js sudah dimulai pada proses :selfhost.")
                return
            }
            runtimeStarted = true
        }

        Thread({
            try {
                // nodejs-mobile exposes node::Start through this JNI entry point.
                System.loadLibrary("node")
                System.loadLibrary("native-lib")

                val paths = SelfHostConfig.resolvePaths(this)
                val bootstrap = buildString {
                    append("process.env.SD_DATA_DIR=").append(JSONObject.quote(paths.dataDir.absolutePath)).append(";")
                    append("process.env.SD_TMP_DIR=").append(JSONObject.quote(paths.tmpDir.absolutePath)).append(";")
                    append("process.env.SD_CLIPS_DIR=").append(JSONObject.quote(paths.clipsDir.absolutePath)).append(";")
                    append("process.chdir(").append(JSONObject.quote(paths.scriptDir.absolutePath)).append(");")
                    append("require(").append(JSONObject.quote(File(paths.scriptDir, SelfHostConfig.SCRIPT_MAIN).absolutePath)).append(");")
                }

                Log.i(TAG, "Menjalankan Node.js self-host pada proses :selfhost.")
                val exitCode = startNodeWithArguments(arrayOf("node", "-e", bootstrap))
                Log.e(TAG, "Runtime Node.js berhenti dengan kode: $exitCode")
            } catch (error: Throwable) {
                Log.e(TAG, "Gagal menjalankan runtime Node.js.", error)
            }
        }, "swciputih-node-runtime").start()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val message = intent.getStringExtra(EXTRA_MESSAGE)
                    ?: "Menyiapkan bot self-host lokal…"
                promoteForeground(message)
                val deployed = deployBundledScripts(this)
                if (!deployed) {
                    Log.e(TAG, "Gagal menyalin project Node.js ke penyimpanan aplikasi.")
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                startNodeRuntime()
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteForeground(message: String) {
        ensureChannel(this)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.selfhost_notification_title))
            .setContentText(message)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "SwHD-SelfHost"
        private val runtimeLock = Any()
        @Volatile private var runtimeStarted = false

        const val CHANNEL_ID = "swciputih_selfhost"
        const val NOTIFICATION_ID = 2002
        const val ACTION_START = "com.example.action.SELFHOST_START"
        const val ACTION_STOP = "com.example.action.SELFHOST_STOP"
        const val EXTRA_MESSAGE = "extra_selfhost_message"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.selfhost_channel_name),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = context.getString(R.string.selfhost_channel_desc)
                        setShowBadge(false)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        /**
         * Copies bundled main.js, bot.mjs, and package.json into private filesDir/selfhost/.
         */
        fun deployBundledScripts(context: Context): Boolean {
            return runCatching {
                val paths = SelfHostConfig.resolvePaths(context)
                // Do not delete the directory: the :selfhost process may already be
                // running while the UI process is recreated.
                paths.scriptDir.mkdirs()
                copyAssetTree(
                    context = context,
                    assetPath = SelfHostConfig.ASSETS_DIR,
                    target = paths.scriptDir
                )
                File(paths.scriptDir, SelfHostConfig.SCRIPT_MAIN).isFile &&
                    File(paths.scriptDir, SelfHostConfig.SCRIPT_BOT).isFile &&
                    File(paths.scriptDir, SelfHostConfig.SCRIPT_PACKAGE).isFile &&
                    File(paths.scriptDir, "node_modules").isDirectory
            }.onFailure {
                Log.e(TAG, "Gagal deploy project self-host.", it)
            }.getOrDefault(false)
        }

        private fun copyAssetTree(context: Context, assetPath: String, target: File) {
            val children = context.assets.list(assetPath).orEmpty()
            if (children.isNotEmpty()) {
                target.mkdirs()
                children.forEach { child ->
                    copyAssetTree(context, "$assetPath/$child", File(target, child))
                }
                return
            }

            target.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }

        fun start(context: Context, message: String = "Bot self-host aktif di perangkat") {
            runCatching {
                val intent = Intent(context, SelfHostService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_MESSAGE, message)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, SelfHostService::class.java))
            }
        }
    }
}
