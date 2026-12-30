package com.example.selfhost

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Security and validation primitives mirrored directly from bot.mjs:
 * - Phone digit masking in logs (8+ digits -> 62…210)
 * - Constant-time token comparison
 * - Canonical path confinement inside SD_CLIPS_DIR
 * - Clip count, size, dimension, duration, and base64 thumb validation
 * - Cryptographic 9-character activation code generator (^[A-Z0-9]{9}$)
 * - Real ZXing QR bitmap renderer for Baileys QR linking events
 */
object SelfHostSecurity {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val DIGIT_RUN = Regex("\\d{8,}")
    private val BASE64_PATTERN = Regex("^[A-Za-z0-9+/=]+$")
    private val secureRandom = SecureRandom()

    fun maskPhoneDigits(text: String): String {
        return DIGIT_RUN.replace(text) { match ->
            val digits = match.value
            "${digits.take(2)}…${digits.takeLast(3)}"
        }
    }

    fun tokenMatches(expected: String, candidate: String?): Boolean {
        if (candidate == null || candidate.length != expected.length) return false
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            candidate.toByteArray(Charsets.UTF_8)
        )
    }

    fun generateActivationCode(): String {
        val sb = StringBuilder(9)
        repeat(9) {
            sb.append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun isValidActivationCode(code: String?): Boolean {
        return code != null && SelfHostConfig.CODE_PATTERN.matches(code)
    }

    fun sanitizePhoneNumber(input: String): String {
        return input.replace(Regex("\\D"), "")
    }

    fun isValidPhoneNumber(digits: String): Boolean {
        return digits.length in 10..15
    }

    fun isPathInsideRoot(candidate: File, rootDir: File): Boolean {
        return runCatching {
            val rootCanonical = rootDir.canonicalPath.trimEnd(File.separatorChar) + File.separator
            val candidateCanonical = candidate.canonicalPath
            candidateCanonical.startsWith(rootCanonical)
        }.getOrDefault(false)
    }

    fun validateClips(
        clips: List<SelfHostClipPayload>,
        clipsRootDir: File
    ): Result<List<SelfHostClipPayload>> {
        if (clips.isEmpty() || clips.size > SelfHostConfig.MAX_CLIPS) {
            return Result.failure(
                SelfHostException("INVALID_CLIPS", "Kirim antara 1 sampai ${SelfHostConfig.MAX_CLIPS} klip.")
            )
        }
        val validated = mutableListOf<SelfHostClipPayload>()
        clips.forEachIndexed { index, clip ->
            val file = File(clip.path)
            if (!file.exists()) {
                return Result.failure(
                    SelfHostException("CLIP_MISSING", "Klip ${index + 1} sudah tidak ada di perangkat.")
                )
            }
            if (!isPathInsideRoot(file, clipsRootDir)) {
                return Result.failure(
                    SelfHostException("PATH_NOT_ALLOWED", "Klip ${index + 1} berada di luar folder klip SwCiputih.")
                )
            }
            val size = file.length()
            if (!file.isFile || size < 1L || size > SelfHostConfig.MAX_CLIP_BYTES) {
                return Result.failure(
                    SelfHostException("INVALID_CLIPS", "Ukuran klip ${index + 1} tidak valid.")
                )
            }
            if (clip.width !in 1..SelfHostConfig.MAX_DIMENSION ||
                clip.height !in 1..SelfHostConfig.MAX_DIMENSION
            ) {
                return Result.failure(
                    SelfHostException("INVALID_CLIPS", "Dimensi klip ${index + 1} tidak valid.")
                )
            }
            if (clip.seconds !in 0..SelfHostConfig.MAX_DURATION_SECONDS) {
                return Result.failure(
                    SelfHostException("INVALID_CLIPS", "Durasi klip ${index + 1} tidak valid.")
                )
            }
            val safeThumb = clip.thumb?.takeIf {
                it.length <= SelfHostConfig.MAX_THUMB_CHARS && BASE64_PATTERN.matches(it)
            }
            validated.add(clip.copy(path = file.canonicalPath, thumb = safeThumb))
        }
        return Result.success(validated)
    }

    /**
     * Checks local pairing-code rate limit mirroring bot.mjs (2 per 10 min, 30s gap, 1h block on 429).
     */
    fun computePairingRetryAt(
        attemptsMillis: List<Long>,
        blockedUntilMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val recent = attemptsMillis.filter { nowMillis - it < SelfHostConfig.PAIRING_WINDOW_MS }
        var retryAt = 0L
        if (blockedUntilMillis > nowMillis) retryAt = blockedUntilMillis
        val last = recent.maxOrNull() ?: 0L
        if (last > 0L && nowMillis - last < SelfHostConfig.PAIRING_MIN_GAP_MS) {
            retryAt = maxOf(retryAt, last + SelfHostConfig.PAIRING_MIN_GAP_MS)
        }
        if (recent.size >= SelfHostConfig.PAIRING_MAX_IN_WINDOW) {
            val oldest = recent.minOrNull() ?: nowMillis
            retryAt = maxOf(retryAt, oldest + SelfHostConfig.PAIRING_WINDOW_MS)
        }
        return if (retryAt > nowMillis) retryAt else 0L
    }

    /**
     * Encodes Baileys QR payload string into a crisp pixel-sharp Bitmap for scanning on another device.
     */
    fun renderQrBitmap(data: String, sizePx: Int = 512): Bitmap? {
        if (data.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    pixels[rowOffset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }
}
