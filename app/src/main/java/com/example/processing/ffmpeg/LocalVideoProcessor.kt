package com.example.processing.ffmpeg

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.ReturnCode
import com.example.data.storage.TemporaryFileManager
import com.example.domain.model.ClipPlan
import com.example.domain.model.ProcessedVideo
import com.example.domain.model.ProcessingException
import com.example.domain.model.QualityProfile
import com.example.domain.model.RetryProfile
import com.example.domain.model.VideoMetadata
import com.example.processing.metadata.VideoMetadataReader
import com.example.processing.metadata.VideoValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.min

/**
 * Callback interface emitted during local video/photo processing.
 */
data class ProcessingProgressUpdate(
    val progress: Float,
    val currentClip: Int,
    val totalClips: Int,
    val attempt: Int,
    val isRetrying: Boolean,
    val message: String,
    val commandPreview: String = ""
)

/**
 * Core on-device video processor faithfully migrated from Shamanthnp1/WAstatus.
 * Preserves the exact function names and processing contracts:
 * - start()
 * - cancel()
 * - clearProcessedOutputs()
 * - shutdown()
 * - parseSources()
 * - parsePhotoSources()
 * - renderPhotoFrame()
 * - createPlans()
 * - encodeWithRetries()
 * - runFfmpegAttempt()
 * - buildCommand()
 * - buildPhotoCommand()
 * - isConformingOutput()
 */
class LocalVideoProcessor(
    private val context: Context,
    private val tempFileManager: TemporaryFileManager,
    private val metadataReader: VideoMetadataReader
) {

    private val isCancelled = AtomicBoolean(false)
    private val activeSession = AtomicReference<FFmpegSession?>(null)

    /**
     * Entry point to process a list of videos or photos locally with the requested QualityProfile.
     */
    suspend fun start(
        sources: List<VideoMetadata>,
        profile: QualityProfile,
        cleanTempAfter: Boolean = true,
        onProgress: (ProcessingProgressUpdate) -> Unit = {}
    ): Result<List<ProcessedVideo>> = withContext(Dispatchers.IO) {
        isCancelled.set(false)
        val startMs = System.currentTimeMillis()
        val stagedFiles = mutableListOf<File>()
        val outputs = mutableListOf<ProcessedVideo>()

        try {
            if (sources.isEmpty()) {
                throw ProcessingException.InvalidSource("Tidak ada media yang dipilih untuk diproses.")
            }

            onProgress(
                ProcessingProgressUpdate(
                    progress = 0.03f,
                    currentClip = 0,
                    totalClips = sources.size,
                    attempt = 0,
                    isRetrying = false,
                    message = "Memeriksa dan menyalin sumber media…"
                )
            )

            val videoInputs = sources.filter { !it.isPhoto }
            val photoInputs = sources.filter { it.isPhoto }

            val parsedVideos = if (videoInputs.isNotEmpty()) {
                parseSources(videoInputs, stagedFiles)
            } else emptyList()

            val parsedPhotos = if (photoInputs.isNotEmpty()) {
                parsePhotoSources(photoInputs, profile, stagedFiles)
            } else emptyList()

            coroutineContext.ensureActive()
            if (isCancelled.get()) throw ProcessingException.Cancelled()

            val allPlans = createPlans(parsedVideos, parsedPhotos, profile)
            if (allPlans.isEmpty()) {
                throw ProcessingException.InvalidSource("Tidak dapat menyusun rencana pemotongan media.")
            }

            val totalClips = allPlans.size
            allPlans.forEachIndexed { idx, plan ->
                coroutineContext.ensureActive()
                if (isCancelled.get()) throw ProcessingException.Cancelled()

                val processed = encodeWithRetries(
                    plan = plan,
                    planIndex = idx,
                    totalPlans = totalClips,
                    onProgress = onProgress
                )
                outputs.add(processed.copy(processingTimeMs = System.currentTimeMillis() - startMs))
            }

            onProgress(
                ProcessingProgressUpdate(
                    progress = 1f,
                    currentClip = totalClips,
                    totalClips = totalClips,
                    attempt = outputs.lastOrNull()?.attemptsUsed?.minus(1)?.coerceAtLeast(0) ?: 0,
                    isRetrying = false,
                    message = "Selesai memproses $totalClips klip!"
                )
            )
            Result.success(outputs)
        } catch (ce: CancellationException) {
            cleanupPartialOutputs(outputs)
            Result.failure(ProcessingException.Cancelled("Pemrosesan dibatalkan."))
        } catch (pe: ProcessingException) {
            cleanupPartialOutputs(outputs)
            Result.failure(pe)
        } catch (t: Throwable) {
            cleanupPartialOutputs(outputs)
            Result.failure(
                ProcessingException.EncodingFailed(
                    message = "Terjadi kesalahan saat memproses media: ${t.localizedMessage ?: "error"}",
                    cause = t
                )
            )
        } finally {
            activeSession.set(null)
            if (cleanTempAfter) {
                stagedFiles.forEach { file ->
                    runCatching { if (file.exists()) file.delete() }
                }
            }
        }
    }

    /**
     * Cancels the currently active FFmpeg session safely.
     */
    fun cancel() {
        isCancelled.set(true)
        val session = activeSession.getAndSet(null)
        if (session != null) {
            runCatching { FFmpegKit.cancel(session.sessionId) }
        } else {
            runCatching { FFmpegKit.cancel() }
        }
    }

    /**
     * Deletes all processed MP4 outputs in private app cache.
     */
    suspend fun clearProcessedOutputs(): Int {
        return tempFileManager.clearProcessedOutputs()
    }

    /**
     * Shuts down any running encode and releases session references.
     */
    fun shutdown() {
        cancel()
    }

    /**
     * Validates and copies video URIs into private app cache for reliable FFmpeg path access.
     */
    suspend fun parseSources(
        sources: List<VideoMetadata>,
        stagedCollector: MutableList<File>
    ): List<Pair<VideoMetadata, File>> {
        val result = mutableListOf<Pair<VideoMetadata, File>>()
        for (source in sources) {
            VideoValidator.validateSource(source).getOrThrow()
            val tempFile = tempFileManager.copyUriToTemp(
                uri = source.uri,
                preferredName = source.displayName,
                extensionFallback = "mp4"
            )
            stagedCollector.add(tempFile)
            result.add(source to tempFile)
        }
        return result
    }

    /**
     * Validates photo sources and renders EXIF-corrected portrait PNG frames ready for Photo5 encoding.
     */
    suspend fun parsePhotoSources(
        sources: List<VideoMetadata>,
        profile: QualityProfile,
        stagedCollector: MutableList<File>
    ): List<Pair<VideoMetadata, File>> {
        val result = mutableListOf<Pair<VideoMetadata, File>>()
        for (source in sources) {
            VideoValidator.validateSource(source).getOrThrow()
            val renderedPng = renderPhotoFrame(
                sourceUri = source.uri,
                targetWidth = profile.width,
                targetHeight = profile.height,
                rotationDegrees = source.rotationDegrees
            )
            stagedCollector.add(renderedPng)
            result.add(source to renderedPng)
        }
        return result
    }

    /**
     * Decodes a photo with orientation correction and renders it centered on an opaque HD canvas.
     */
    fun renderPhotoFrame(
        sourceUri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        rotationDegrees: Int
    ): File {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw ProcessingException.InvalidSource("Gagal membaca resolusi foto sumber.")
        }

        val sample = metadataReader.computeInSampleSize(
            bounds.outWidth, bounds.outHeight, targetWidth, targetHeight
        )
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw ProcessingException.InvalidSource("Gagal mendekode gambar sumber.")

        val oriented = metadataReader.rotateBitmapIfNeeded(raw, rotationDegrees)
        val canvasW = FFmpegCommandBuilder.makeEven(targetWidth)
        val canvasH = FFmpegCommandBuilder.makeEven(targetHeight)

        val outputBitmap = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        canvas.drawColor(Color.BLACK)

        val scale = min(
            canvasW.toFloat() / oriented.width.toFloat(),
            canvasH.toFloat() / oriented.height.toFloat()
        )
        val drawW = oriented.width * scale
        val drawH = oriented.height * scale
        val left = (canvasW - drawW) / 2f
        val top = (canvasH - drawH) / 2f
        val dst = RectF(left, top, left + drawW, top + drawH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(oriented, null, dst, paint)

        val outPng = tempFileManager.createTempPngFile("photo_frame")
        FileOutputStream(outPng).use { fos ->
            outputBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }

        outputBitmap.recycle()
        if (oriented !== raw) oriented.recycle()
        raw.recycle()
        return outPng
    }

    /**
     * Splits video sources into WAstatus-compliant ClipPlans based on profile.clipSeconds.
     */
    fun createPlans(
        parsedVideos: List<Pair<VideoMetadata, File>>,
        parsedPhotos: List<Pair<VideoMetadata, File>>,
        profile: QualityProfile
    ): List<ClipPlan> {
        val plans = mutableListOf<ClipPlan>()

        for ((meta, localFile) in parsedVideos) {
            val totalSeconds = (meta.durationMs / 1000.0).coerceAtLeast(0.5)
            val effectiveProfile = if (profile.isPhoto) QualityProfile.HD29 else profile
            val clipLimit = effectiveProfile.clipSeconds.toDouble()
            val segments = ceil(totalSeconds / clipLimit).toInt().coerceAtLeast(1)

            for (i in 0 until segments) {
                val start = i * clipLimit
                val remaining = (totalSeconds - start).coerceAtLeast(0.5)
                val duration = min(clipLimit, remaining)
                val outFile = tempFileManager.createOutputFile(
                    sourceName = meta.displayName,
                    profileId = effectiveProfile.id,
                    clipIndex = i,
                    totalClips = segments
                )
                plans.add(
                    ClipPlan(
                        sourceUri = meta.uriString,
                        sourceName = meta.displayName,
                        localInputPath = localFile.absolutePath,
                        clipIndex = i,
                        totalClips = segments,
                        startSeconds = start,
                        durationSeconds = duration,
                        profile = effectiveProfile,
                        isPhoto = false,
                        sourceWidth = meta.width,
                        sourceHeight = meta.height,
                        rotationDegrees = meta.rotationDegrees,
                        hasAudio = meta.hasAudio,
                        outputPath = outFile.absolutePath
                    )
                )
            }
        }

        for ((meta, renderedPng) in parsedPhotos) {
            val photoProfile = QualityProfile.Photo5
            val outFile = tempFileManager.createOutputFile(
                sourceName = meta.displayName,
                profileId = photoProfile.id,
                clipIndex = 0,
                totalClips = 1
            )
            plans.add(
                ClipPlan(
                    sourceUri = meta.uriString,
                    sourceName = meta.displayName,
                    localInputPath = renderedPng.absolutePath,
                    clipIndex = 0,
                    totalClips = 1,
                    startSeconds = 0.0,
                    durationSeconds = photoProfile.clipSeconds.toDouble(),
                    profile = photoProfile,
                    isPhoto = true,
                    sourceWidth = photoProfile.width,
                    sourceHeight = photoProfile.height,
                    rotationDegrees = 0,
                    hasAudio = false,
                    outputPath = outFile.absolutePath
                )
            )
        }

        return plans
    }

    /**
     * Runs up to 3 bounded WAstatus encoding attempts until output conforms to size & codec rules.
     */
    suspend fun encodeWithRetries(
        plan: ClipPlan,
        planIndex: Int,
        totalPlans: Int,
        onProgress: (ProcessingProgressUpdate) -> Unit
    ): ProcessedVideo {
        var lastReason = "Encoding gagal."
        for (retry in QualityProfile.RETRY_SCHEDULE) {
            coroutineContext.ensureActive()
            if (isCancelled.get()) throw ProcessingException.Cancelled()

            val outFile = File(plan.outputPath)
            if (outFile.exists()) outFile.delete()

            val isRetry = retry.attemptIndex > 0
            if (isRetry) {
                onProgress(
                    ProcessingProgressUpdate(
                        progress = planIndex.toFloat() / totalPlans.toFloat(),
                        currentClip = planIndex + 1,
                        totalClips = totalPlans,
                        attempt = retry.attemptIndex,
                        isRetrying = true,
                        message = "Mengulang percobaan ${retry.attemptIndex + 1}/${QualityProfile.MAX_RETRY_ATTEMPTS} " +
                            "(bitrate ${(retry.rateFactor * 100).toInt()}%, CRF +${retry.crfBump})…"
                    )
                )
            }

            val cmdArgs = if (plan.isPhoto) {
                buildPhotoCommand(plan, retry)
            } else {
                buildCommand(plan, retry)
            }
            val cmdPreview = FFmpegCommandBuilder.formatCommandForDisplay(cmdArgs)

            val attemptStart = System.currentTimeMillis()
            val returnCode = runFfmpegAttempt(
                args = cmdArgs,
                plan = plan,
                planIndex = planIndex,
                totalPlans = totalPlans,
                attemptIndex = retry.attemptIndex,
                cmdPreview = cmdPreview,
                onProgress = onProgress
            )

            if (isCancelled.get()) {
                if (outFile.exists()) outFile.delete()
                throw ProcessingException.Cancelled()
            }

            if (ReturnCode.isSuccess(returnCode)) {
                val validation = isConformingOutput(outFile, plan.profile)
                if (validation.isConforming) {
                    val hash = tempFileManager.sha256OfFile(outFile)
                    val thumb = tempFileManager.createThumbnailFile(outFile.absolutePath)
                    return ProcessedVideo(
                        sourceName = plan.sourceName,
                        clipIndex = plan.clipIndex,
                        totalClips = plan.totalClips,
                        filePath = outFile.absolutePath,
                        profile = plan.profile,
                        width = validation.width,
                        height = validation.height,
                        durationMs = validation.durationMs,
                        sizeBytes = validation.sizeBytes,
                        sha256 = hash,
                        attemptsUsed = retry.attemptIndex + 1,
                        isConforming = true,
                        processingTimeMs = System.currentTimeMillis() - attemptStart,
                        thumbnailPath = thumb.absolutePath.takeIf { thumb.exists() }
                    )
                } else {
                    lastReason = validation.reason ?: "Hasil tidak memenuhi standar WAstatus."
                }
            } else {
                lastReason = "FFmpeg selesai dengan kode ${returnCode?.value ?: -1}."
            }
        }

        throw ProcessingException.OutputNotConforming(
            "Gagal setelah ${QualityProfile.MAX_RETRY_ATTEMPTS} percobaan: $lastReason"
        )
    }

    /**
     * Executes a single FFmpegKit session synchronously on Dispatchers.IO while reporting progress.
     */
    fun runFfmpegAttempt(
        args: Array<String>,
        plan: ClipPlan,
        planIndex: Int,
        totalPlans: Int,
        attemptIndex: Int,
        cmdPreview: String,
        onProgress: (ProcessingProgressUpdate) -> Unit
    ): ReturnCode? {
        val totalDurationMs = (plan.durationSeconds * 1000.0).coerceAtLeast(500.0)
        val clipWeight = 1f / totalPlans.toFloat()
        val baseProgress = planIndex.toFloat() * clipWeight

        FFmpegKitConfig.enableStatisticsCallback { stats ->
            if (!isCancelled.get()) {
                val timeMs = stats.time.toDouble().coerceAtLeast(0.0)
                val localProgress = (timeMs / totalDurationMs).toFloat().coerceIn(0f, 0.99f)
                val globalProgress = (baseProgress + localProgress * clipWeight).coerceIn(0f, 0.99f)
                val speed = if (stats.speed > 0) String.format("%.2fx", stats.speed) else ""
                onProgress(
                    ProcessingProgressUpdate(
                        progress = globalProgress,
                        currentClip = planIndex + 1,
                        totalClips = totalPlans,
                        attempt = attemptIndex,
                        isRetrying = attemptIndex > 0,
                        message = "Klip ${planIndex + 1}/$totalPlans • Percobaan ${attemptIndex + 1}" +
                            if (speed.isNotEmpty()) " • $speed" else "",
                        commandPreview = cmdPreview
                    )
                )
            }
        }

        return try {
            val session = FFmpegKit.executeWithArguments(args)
            activeSession.set(session)
            session.returnCode
        } finally {
            activeSession.set(null)
            FFmpegKitConfig.enableStatisticsCallback(null)
        }
    }

    fun buildCommand(plan: ClipPlan, retry: RetryProfile): Array<String> {
        return FFmpegCommandBuilder.buildCommandArgs(plan, retry)
    }

    fun buildPhotoCommand(plan: ClipPlan, retry: RetryProfile): Array<String> {
        return FFmpegCommandBuilder.buildPhotoCommandArgs(
            renderedPngPath = plan.localInputPath,
            outputPath = plan.outputPath,
            profile = plan.profile,
            retry = retry
        )
    }

    fun isConformingOutput(outputFile: File, profile: QualityProfile) =
        VideoValidator.validateEncodedFile(outputFile, profile)

    private fun cleanupPartialOutputs(outputs: List<ProcessedVideo>) {
        outputs.forEach { video ->
            tempFileManager.deleteFileQuietly(video.filePath)
        }
    }

    companion object {
        fun getFfmpegVersionInfo(): String {
            return runCatching {
                val version = com.arthenica.ffmpegkit.FFmpegKitConfig.getFFmpegVersion()
                if (version.isNullOrBlank()) "FFmpeg 8.1 (GPL/libx264)" else "FFmpeg $version (GPL/libx264)"
            }.getOrDefault("FFmpeg 8.1 (GPL/libx264)")
        }
    }
}
