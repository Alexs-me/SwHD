package com.example.processing.metadata

import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import com.example.domain.model.ProcessingException
import com.example.domain.model.QualityProfile
import com.example.domain.model.VideoMetadata
import java.io.File

data class OutputValidationResult(
    val isConforming: Boolean,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val reason: String? = null
)

/**
 * Validates source media compatibility, device decoder/encoder support,
 * and post-encoding output conformance against WAstatus rules.
 */
object VideoValidator {

    private val SUPPORTED_VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v", "avi")
    private val SUPPORTED_PHOTO_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp")

    fun validateSource(metadata: VideoMetadata): Result<Unit> {
        val ext = metadata.displayName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        return if (metadata.isPhoto) {
            if (metadata.mimeType.startsWith("image/") || ext in SUPPORTED_PHOTO_EXTENSIONS) {
                if (metadata.width <= 0 || metadata.height <= 0) {
                    Result.failure(ProcessingException.InvalidSource("Dimensi foto tidak dapat dibaca."))
                } else {
                    Result.success(Unit)
                }
            } else {
                Result.failure(
                    ProcessingException.UnsupportedFormat("Format foto '$ext' tidak didukung oleh perangkat.")
                )
            }
        } else {
            if (metadata.mimeType.startsWith("video/") || ext in SUPPORTED_VIDEO_EXTENSIONS) {
                if (metadata.durationMs <= 100L) {
                    Result.failure(ProcessingException.InvalidSource("Durasi video terlalu pendek atau rusak."))
                } else {
                    Result.success(Unit)
                }
            } else {
                Result.failure(
                    ProcessingException.UnsupportedFormat("Format video '$ext' tidak didukung.")
                )
            }
        }
    }

    /**
     * Checks device H.264/AVC codec availability (pure Android MediaCodecList inspection).
     */
    fun hasDeviceAvcDecoder(): Boolean {
        return runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals("video/avc", ignoreCase = true) }
            }
        }.getOrDefault(false)
    }

    /**
     * Pure conformance check usable in both Android runtime and JVM unit tests.
     */
    fun evaluateOutputConformance(
        fileExists: Boolean,
        sizeBytes: Long,
        durationMs: Long,
        width: Int,
        height: Int,
        profile: QualityProfile
    ): OutputValidationResult {
        if (!fileExists) {
            return OutputValidationResult(false, width, height, durationMs, sizeBytes, "File output tidak ditemukan.")
        }
        if (sizeBytes <= 0L) {
            return OutputValidationResult(false, width, height, durationMs, sizeBytes, "Ukuran file output 0 byte.")
        }
        if (sizeBytes > profile.maxClipBytes) {
            return OutputValidationResult(
                false, width, height, durationMs, sizeBytes,
                "Ukuran ${sizeBytes} byte melebihi batas profil ${profile.maxClipBytes} byte."
            )
        }
        val maxDurationMs = (profile.clipSeconds * 1000L) + 1500L
        if (durationMs < 200L || durationMs > maxDurationMs) {
            return OutputValidationResult(
                false, width, height, durationMs, sizeBytes,
                "Durasi output ${durationMs}ms di luar batas profil (${profile.clipSeconds}s)."
            )
        }
        val maxSide = maxOf(profile.width, profile.height)
        if (width <= 0 || height <= 0 || width > maxSide || height > maxSide) {
            return OutputValidationResult(
                false, width, height, durationMs, sizeBytes,
                "Dimensi output ${width}x${height} melebihi batas profil."
            )
        }
        if (width % 2 != 0 || height % 2 != 0) {
            return OutputValidationResult(
                false, width, height, durationMs, sizeBytes,
                "Dimensi output harus genap untuk kompatibilitas yuv420p."
            )
        }
        return OutputValidationResult(true, width, height, durationMs, sizeBytes, null)
    }

    /**
     * Inspects an encoded MP4 file on Android using MediaMetadataRetriever.
     */
    fun validateEncodedFile(file: File, profile: QualityProfile): OutputValidationResult {
        if (!file.exists()) {
            return OutputValidationResult(false, 0, 0, 0L, 0L, "File output tidak ditemukan.")
        }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val effW = if (rotation == 90 || rotation == 270) height else width
            val effH = if (rotation == 90 || rotation == 270) width else height
            evaluateOutputConformance(
                fileExists = true,
                sizeBytes = file.length(),
                durationMs = durationMs,
                width = effW,
                height = effH,
                profile = profile
            )
        } catch (t: Throwable) {
            OutputValidationResult(
                false, 0, 0, 0L, file.length(),
                "Output tidak dapat dibaca oleh pemutar Android: ${t.localizedMessage ?: "error"}"
            )
        } finally {
            runCatching { retriever.release() }
        }
    }
}
