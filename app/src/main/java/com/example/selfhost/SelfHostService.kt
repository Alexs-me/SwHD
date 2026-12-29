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
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import java.io.File
import java.io.FileOutputStream

/**
 * Dedicated ":selfhost" foreground service matching StatusDrop's process isolation design.
 * Extracts bundled main.js, bot.mjs, and package.json into private app storage and
 * tracks lifecycle when an embedded nodejs-mobile runtime (libnode.so) is present.
 */
class SelfHostService : Service() {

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
                deployBundledScripts(this)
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
                val files = listOf(
                    SelfHostConfig.SCRIPT_MAIN,
                    SelfHostConfig.SCRIPT_BOT,
                    SelfHostConfig.SCRIPT_PACKAGE
                )
                for (name in files) {
                    val target = File(paths.scriptDir, name)
                    context.assets.open("${SelfHostConfig.ASSETS_DIR}/$name").use { input ->
                        FileOutputStream(target).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                true
            }.getOrDefault(false)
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
