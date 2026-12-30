package com.example.domain.model

/**
 * Processing lifecycle statuses for queue items and UI display.
 */
enum class ProcessingStatus(val labelId: String) {
    WAITING("Menunggu"),
    PREPARING("Menyiapkan"),
    PROCESSING("Memproses"),
    RETRYING("Mengulang"),
    COMPLETED("Selesai"),
    FAILED("Gagal"),
    CANCELLED("Dibatalkan")
}

sealed interface ProcessingState {
    data object Idle : ProcessingState
    data object Waiting : ProcessingState
    data class Preparing(val message: String = "Membaca metadata media…") : ProcessingState
    data class Processing(
        val progress: Float,
        val currentClip: Int,
        val totalClips: Int,
        val attempt: Int,
        val speedHint: String = "",
        val message: String = "Mengodekan dengan FFmpeg lokal…"
    ) : ProcessingState

    data class Retrying(
        val attempt: Int,
        val maxAttempts: Int = QualityProfile.MAX_RETRY_ATTEMPTS,
        val reason: String
    ) : ProcessingState

    data class Completed(
        val outputs: List<ProcessedVideo>,
        val elapsedMs: Long
    ) : ProcessingState

    data class Failed(
        val error: ProcessingException
    ) : ProcessingState

    data class Cancelled(
        val reason: String = "Proses dibatalkan oleh pengguna."
    ) : ProcessingState
}
