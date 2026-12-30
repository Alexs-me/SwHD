package com.example.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatDurationMs(durationMs: Long): String {
        val totalSeconds = (abs(durationMs) / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSeconds(seconds: Double): String {
        return formatDurationMs((seconds * 1000.0).toLong())
    }

    fun formatTimestamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
        return sdf.format(Date(epochMillis))
    }

    fun formatResolution(width: Int, height: Int): String {
        return if (width > 0 && height > 0) "${width}×${height}" else "Tidak diketahui"
    }

    fun formatElapsed(elapsedMs: Long): String {
        return if (elapsedMs < 1000L) {
            "${elapsedMs} md"
        } else {
            String.format(Locale.US, "%.1f dtk", elapsedMs / 1000.0)
        }
    }

    fun sanitizeFileName(name: String): String {
        val base = name.substringBeforeLast(".")
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .trim('_')
            .take(40)
        return base.ifEmpty { "swciputih_media" }
    }
}
