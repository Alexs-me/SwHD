package com.example.selfhost

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.AssetManager
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.system.Os
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.util.Date

/**
 * Foreground service hosting Node in an isolated :selfhost process.
 *
 * This follows WAstatus's lifecycle: Node is started exactly once, bridge
 * metadata is removed before boot, environment variables are set before
 * node::Start(), and the service process is terminated after Node exits.
 */
class SelfHostService : Service() {
    @Volatile
    private var nodeStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Log.i(TAG, "Stop requested.")
            stopAndExit()
            return START_NOT_STICKY
        }

        startInForeground(intent?.getStringExtra(EXTRA_MESSAGE) ?: "Menyiapkan bot WhatsApp…")
        if (!nodeStarted) {
            nodeStarted = true
            Thread(::runNode, "swciputih-node").start()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service time limit reached.")
        stopAndExit()
    }

    override fun onDestroy() {
        super.onDestroy()
        // nodejs-mobile cannot be restarted in this process.
        Process.killProcess(Process.myPid())
    }

    private fun runNode() {
        val exitCode = try {
            val paths = SelfHostConfig.resolvePaths(this)
            paths.dataDir.mkdirs()
            paths.tmpDir.mkdirs()
            paths.clipsDir.mkdirs()
            paths.bridgeFile.delete()

            val main = prepareBundle(paths.scriptDir)
            Os.setenv("SD_DATA_DIR", paths.dataDir.absolutePath, true)
            Os.setenv("SD_TMP_DIR", paths.tmpDir.absolutePath, true)
            Os.setenv("SD_CLIPS_DIR", paths.clipsDir.absolutePath, true)

            Log.i(TAG, "Starting embedded Node.js in :selfhost.")
            NodeRunner.startNode(arrayOf("node", main.absolutePath))
        } catch (error: Throwable) {
            Log.e(TAG, "Self-host bot failed to start.", error)
            appendStartupLog(error)
            -1
        }

        Log.i(TAG, "Node runtime stopped with exit code $exitCode.")
        stopAndExit()
    }

    private fun prepareBundle(target: File): File {
        val stamp = File(target, ".apk-stamp")
        val apkStamp = packageManager.getPackageInfo(packageName, 0).lastUpdateTime.toString()
        val main = File(target, SelfHostConfig.SCRIPT_MAIN)
        if (!main.isFile || !stamp.isFile || stamp.readText() != apkStamp) {
            target.deleteRecursively()
            copyAssetTree(assets, SelfHostConfig.ASSETS_DIR, target)
            stamp.writeText(apkStamp)
        }
        check(main.isFile) { "Bundled self-host main.js is missing from the APK." }
        check(File(target, SelfHostConfig.SCRIPT_BOT).isFile) {
            "Bundled self-host bot.mjs is missing from the APK."
        }
        return main
    }

    private fun copyAssetTree(manager: AssetManager, from: String, to: File) {
        val children = manager.list(from).orEmpty()
        if (children.isEmpty()) {
            to.parentFile?.mkdirs()
            manager.open(from).use { input ->
                FileOutputStream(to).use { output -> input.copyTo(output) }
            }
            return
        }
        to.mkdirs()
        children.forEach { child ->
            copyAssetTree(manager, "$from/$child", File(to, child))
        }
    }

    private fun appendStartupLog(error: Throwable) {
        runCatching {
            val file = SelfHostConfig.resolvePaths(this).logFile
            file.parentFile?.mkdirs()
            file.appendText(
                "${Date()} [android] ${error.javaClass.name}: ${error.message}\\n" +
                    (error.stackTraceToString().take(12000)) + "\\n",
                Charsets.UTF_8,
            )
        }.onFailure { Log.e(TAG, "Could not persist startup error log.", it) }
    }

    private fun stopAndExit() {
        runCatching { SelfHostConfig.resolvePaths(this).bridgeFile.delete() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        Process.killProcess(Process.myPid())
    }

    private fun startInForeground(message: String) {
        ensureChannel(this)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, SelfHostService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.selfhost_notification_title))
            .setContentText(message)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Stop", stopPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "SwCiputihSelfHost"
        private const val CHANNEL_ID = "swciputih_selfhost"
        private const val NOTIFICATION_ID = 2002
        const val ACTION_START = "com.example.action.SELFHOST_START"
        const val ACTION_STOP = "com.example.action.SELFHOST_STOP"
        const val EXTRA_MESSAGE = "extra_selfhost_message"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    manager.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_ID,
                            context.getString(R.string.selfhost_channel_name),
                            NotificationManager.IMPORTANCE_LOW,
                        ).apply {
                            description = context.getString(R.string.selfhost_channel_desc)
                            setShowBadge(false)
                        },
                    )
                }
            }
        }

        fun deployBundledScripts(context: Context): Boolean = runCatching {
            val paths = SelfHostConfig.resolvePaths(context)
            val stamp = File(paths.scriptDir, ".apk-stamp")
            val apkStamp = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
            val main = File(paths.scriptDir, SelfHostConfig.SCRIPT_MAIN)
            if (!main.isFile || !stamp.isFile || stamp.readText() != apkStamp) {
                paths.scriptDir.deleteRecursively()
                copyAssetTreeStatic(context.assets, SelfHostConfig.ASSETS_DIR, paths.scriptDir)
                stamp.writeText(apkStamp)
            }
            main.isFile && File(paths.scriptDir, SelfHostConfig.SCRIPT_BOT).isFile
        }.onFailure {
            Log.e(TAG, "Failed to deploy bundled self-host files.", it)
        }.getOrDefault(false)

        private fun copyAssetTreeStatic(manager: AssetManager, from: String, to: File) {
            val children = manager.list(from).orEmpty()
            if (children.isEmpty()) {
                to.parentFile?.mkdirs()
                manager.open(from).use { input ->
                    FileOutputStream(to).use { output -> input.copyTo(output) }
                }
                return
            }
            to.mkdirs()
            children.forEach { child ->
                copyAssetTreeStatic(manager, "$from/$child", File(to, child))
            }
        }

        fun start(context: Context, message: String = "Bot self-host aktif di perangkat") {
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

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context, SelfHostService::class.java).apply { action = ACTION_STOP }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure {
                Log.e(TAG, "Could not request self-host stop.", it)
            }
        }
    }
}
