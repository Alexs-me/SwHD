package com.example.selfhost

import android.content.Context
import java.io.File

/**
 * Exact paths, protocol limits, and rate limits mirrored from bot.mjs (StatusDrop self-host).
 */
object SelfHostConfig {
    const val MAX_LINE_BYTES = 1024 * 1024
    const val MAX_CLIPS = 24
    const val MAX_CLIP_BYTES = 100L * 1024L * 1024L
    const val MAX_THUMB_CHARS = 64 * 1024
    const val MAX_DIMENSION = 4096
    const val MAX_DURATION_SECONDS = 600

    val CODE_PATTERN = Regex("^[A-Z0-9]{9}$")

    const val PAIRING_WINDOW_MS = 10L * 60L * 1000L
    const val PAIRING_MAX_IN_WINDOW = 2
    const val PAIRING_MIN_GAP_MS = 30L * 1000L
    const val PAIRING_BLOCK_AFTER_429_MS = 60L * 60L * 1000L
    const val PAIRING_CODE_LIFETIME_MS = 150L * 1000L

    const val DEFAULT_ARM_MS = 15L * 60L * 1000L
    const val MAX_ARM_MS = 30L * 60L * 1000L
    const val SEND_TIMEOUT_MS = 180_000L
    const val CONNECT_TIMEOUT_MS = 5_000
    const val COMMAND_TIMEOUT_MS = 45_000L
    const val LOG_CAP_BYTES = 512L * 1024L

    const val BRIDGE_HOST = "127.0.0.1"
    const val ASSETS_DIR = "selfhost"
    const val SCRIPT_MAIN = "main.js"
    const val SCRIPT_BOT = "bot.mjs"
    const val SCRIPT_PACKAGE = "package.json"

    const val HD_STEPS_ID: String =
        "📱 *Cara posting Status Full HD:*\n" +
            "1. Ketuk video, lalu ketuk ⬇ *Unduh* untuk menyimpannya\n" +
            "2. Kirim ulang ke chat mana saja — paling mudah *Pesan ke diri sendiri* — lewat 📎 → *Galeri*\n" +
            "   (tambahkan caption di situ jika perlu)\n" +
            "3. Pada salinan *baru* tersebut, ketuk ikon ↪ *Teruskan* → *Status Saya*\n" +
            "4. Posting — selesai!\n\n" +
            "⚠️ *Penting:* Langkah 1–2 yang menjaga kualitas tetap Full HD — meneruskan langsung dari bot akan dikompresi ulang oleh WhatsApp. Jangan mengedit atau memotong video."

    data class Paths(
        val scriptDir: File,
        val dataDir: File,
        val tmpDir: File,
        val clipsDir: File
    ) {
        val authDir: File get() = File(dataDir, "auth")
        val bridgeFile: File get() = File(dataDir, "bridge.json")
        val pairingFile: File get() = File(dataDir, "pairing.json")
        val versionFile: File get() = File(dataDir, "wa-version.json")
        val lastDeliveryFile: File get() = File(dataDir, "last-delivery.json")
        val logFile: File get() = File(dataDir, "bot.log")
    }

    fun resolvePaths(context: Context): Paths {
        val app = context.applicationContext
        val scriptDir = File(app.filesDir, "selfhost").apply { mkdirs() }
        val dataDir = File(app.filesDir, "selfhost-data").apply { mkdirs() }
        val tmpDir = File(app.cacheDir, "selfhost-tmp").apply { mkdirs() }
        // Same folder where LocalVideoProcessor stores encoded MP4 outputs (SD_CLIPS_DIR)
        val clipsDir = File(app.cacheDir, "processed").apply { mkdirs() }
        return Paths(
            scriptDir = scriptDir,
            dataDir = dataDir,
            tmpDir = tmpDir,
            clipsDir = clipsDir
        )
    }

    /**
     * Checks whether the embedded nodejs-mobile native runtime (libnode.so) is present
     * in this APK build.
     */
    fun hasNativeNodeRuntime(context: Context): Boolean {
        // Native libraries may be stored directly inside the APK instead of being
        // extracted to nativeLibraryDir. Check both locations without loading Node
        // in the UI process (Node is started only inside :selfhost).
        val app = context.applicationContext
        val nativeDir = app.applicationInfo.nativeLibraryDir
        if (File(nativeDir, "libnode.so").isFile) return true

        return try {
            java.util.zip.ZipFile(app.applicationInfo.sourceDir).use { apk ->
                apk.getEntry("lib/arm64-v8a/libnode.so") != null
            }
        } catch (_: Exception) {
            false
        }
    }
}
