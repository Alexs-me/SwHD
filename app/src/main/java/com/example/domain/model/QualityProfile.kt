package com.example.domain.model

/**
 * Retry attempt schedule preserved from WAstatus:
 * - attempt 0: rateFactor 1.00, crfBump 0
 * - attempt 1: rateFactor 0.90, crfBump +1
 * - attempt 2: rateFactor 0.72, crfBump +3
 */
data class RetryProfile(
    val attemptIndex: Int,
    val rateFactor: Double,
    val crfBump: Int
)

/**
 * Quality profiles verified against WAstatus configuration.
 */
enum class QualityProfile(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val description: String,
    val width: Int,
    val height: Int,
    val clipSeconds: Int,
    val crf: Int,
    val maxRateKbps: Int,
    val bufferKbps: Int,
    val maxClipBytes: Long,
    val level: String,
    val isPhoto: Boolean = false
) {
    HD29(
        id = "HD29",
        displayName = "HD 29 Detik",
        shortBadge = "HD 29d",
        description = "Kualitas tinggi 1152×1920, dipotong otomatis tiap 29 detik agar aman di Status HD.",
        width = 1152,
        height = 1920,
        clipSeconds = 29,
        crf = 23,
        maxRateKbps = 3800,
        bufferKbps = 5700,
        maxClipBytes = 15_800_000L,
        level = "4.2",
        isPhoto = false
    ),
    HD90(
        id = "HD90",
        displayName = "HD 90 Detik",
        shortBadge = "HD 89d",
        description = "Kualitas tinggi 1152×1920 tanpa potong pendek, hingga 89 detik per klip (maks 60 MB).",
        width = 1152,
        height = 1920,
        clipSeconds = 89,
        crf = 23,
        maxRateKbps = 3800,
        bufferKbps = 5700,
        maxClipBytes = 60_000_000L,
        level = "4.2",
        isPhoto = false
    ),
    Long59(
        id = "Long59",
        displayName = "Long 59 Detik",
        shortBadge = "720p 59d",
        description = "Resolusi hemat 720×1280 dengan CRF 24 untuk klip durasi panjang hingga 59 detik.",
        width = 720,
        height = 1280,
        clipSeconds = 59,
        crf = 24,
        maxRateKbps = 2200,
        bufferKbps = 3300,
        maxClipBytes = 15_800_000L,
        level = "4.0",
        isPhoto = false
    ),
    Photo5(
        id = "Photo5",
        displayName = "Foto HD 5 Detik",
        shortBadge = "Foto 5d",
        description = "Konversi foto menjadi video MP4 HD 1152×1920 berdurasi 5 detik (CRF 18).",
        width = 1152,
        height = 1920,
        clipSeconds = 5,
        crf = 18,
        maxRateKbps = 3800,
        bufferKbps = 5700,
        maxClipBytes = 15_800_000L,
        level = "4.2",
        isPhoto = true
    );

    fun effectiveCrf(retry: RetryProfile): Int = (crf + retry.crfBump).coerceIn(0, 51)

    fun effectiveMaxRateKbps(retry: RetryProfile): Int =
        (maxRateKbps * retry.rateFactor).toInt().coerceAtLeast(300)

    fun effectiveBufferKbps(retry: RetryProfile): Int =
        (bufferKbps * retry.rateFactor).toInt().coerceAtLeast(450)

    companion object {
        const val MAX_RETRY_ATTEMPTS = 3

        val RETRY_SCHEDULE: List<RetryProfile> = listOf(
            RetryProfile(attemptIndex = 0, rateFactor = 1.00, crfBump = 0),
            RetryProfile(attemptIndex = 1, rateFactor = 0.90, crfBump = 1),
            RetryProfile(attemptIndex = 2, rateFactor = 0.72, crfBump = 3)
        )

        fun fromId(id: String?): QualityProfile =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HD29

        fun videoProfiles(): List<QualityProfile> = entries.filter { !it.isPhoto }
    }
}
