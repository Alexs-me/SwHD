package com.example.processing.ffmpeg

import com.example.domain.model.ClipPlan
import com.example.domain.model.QualityProfile
import com.example.domain.model.RetryProfile
import java.util.Locale
import kotlin.math.min

/**
 * Pure Kotlin FFmpeg command assembler faithfully implementing WAstatus encoding parameters
 * (HD29, HD90, Long59, Photo5) and retry rate/CRF adjustments.
 */
object FFmpegCommandBuilder {

    data class TargetDimensions(
        val width: Int,
        val height: Int
    )

    /**
     * Computes aspect-preserving, even-aligned target dimensions fitting within the profile box.
     * Respects video rotation metadata (90/270 swaps effective input dimensions).
     */
    fun computeTargetDimensions(
        sourceWidth: Int,
        sourceHeight: Int,
        rotationDegrees: Int,
        profile: QualityProfile
    ): TargetDimensions {
        val rawW = if (sourceWidth > 0) sourceWidth else profile.width
        val rawH = if (sourceHeight > 0) sourceHeight else profile.height
        val rotated = rotationDegrees == 90 || rotationDegrees == 270
        val effW = if (rotated) rawH else rawW
        val effH = if (rotated) rawW else rawH

        val maxW: Int
        val maxH: Int
        if (effW > effH) {
            // Preserve landscape orientation without distorting into a tall box
            maxW = maxOf(profile.width, profile.height)
            maxH = minOf(profile.width, profile.height)
        } else {
            maxW = profile.width
            maxH = profile.height
        }

        val scale = min(
            min(maxW.toDouble() / effW.toDouble(), maxH.toDouble() / effH.toDouble()),
            1.0
        )

        val scaledW = makeEven((effW * scale).toInt().coerceAtLeast(2))
        val scaledH = makeEven((effH * scale).toInt().coerceAtLeast(2))
        return TargetDimensions(width = scaledW, height = scaledH)
    }

    /**
     * Builds the argument array for FFmpegKit video encoding matching WAstatus specs.
     */
    fun buildCommandArgs(
        plan: ClipPlan,
        retry: RetryProfile
    ): Array<String> {
        val profile = plan.profile
        val effectiveCrf = profile.effectiveCrf(retry)
        val effectiveMaxRate = profile.effectiveMaxRateKbps(retry)
        val effectiveBufSize = profile.effectiveBufferKbps(retry)
        val dims = computeTargetDimensions(
            sourceWidth = plan.sourceWidth,
            sourceHeight = plan.sourceHeight,
            rotationDegrees = plan.rotationDegrees,
            profile = profile
        )

        val vf = "scale=${dims.width}:${dims.height}:flags=lanczos,setsar=1"
        val args = mutableListOf(
            "-y",
            "-hide_banner",
            "-loglevel", "warning"
        )

        if (plan.startSeconds > 0.0) {
            args.add("-ss")
            args.add(formatSecondsArg(plan.startSeconds))
        }

        args.add("-i")
        args.add(plan.localInputPath)

        args.add("-t")
        args.add(formatSecondsArg(plan.durationSeconds))

        args.add("-vf")
        args.add(vf)

        args.add("-c:v")
        args.add("libx264")
        args.add("-preset")
        args.add("medium")
        args.add("-profile:v")
        args.add("high")
        args.add("-level:v")
        args.add(profile.level)
        args.add("-pix_fmt")
        args.add("yuv420p")
        args.add("-crf")
        args.add(effectiveCrf.toString())
        args.add("-maxrate")
        args.add("${effectiveMaxRate}k")
        args.add("-bufsize")
        args.add("${effectiveBufSize}k")
        args.add("-r")
        args.add("30")
        args.add("-fps_mode")
        args.add("cfr")
        args.add("-g")
        args.add("60")
        args.add("-keyint_min")
        args.add("60")
        args.add("-sc_threshold")
        args.add("0")

        if (plan.hasAudio) {
            args.add("-c:a")
            args.add("aac")
            args.add("-b:a")
            args.add("128k")
            args.add("-ar")
            args.add("48000")
            args.add("-ac")
            args.add("2")
        } else {
            args.add("-an")
        }

        args.add("-map_metadata")
        args.add("-1")
        args.add("-movflags")
        args.add("+faststart")
        // WAstatus caps software x264 parallelism to keep mobile thermals/RAM stable.
        args.add("-threads")
        args.add("2")
        args.add(plan.outputPath)

        return args.toTypedArray()
    }

    /**
     * Builds the argument array for encoding a rendered static photo PNG into a 5s HD MP4 clip.
     */
    fun buildPhotoCommandArgs(
        renderedPngPath: String,
        outputPath: String,
        profile: QualityProfile,
        retry: RetryProfile
    ): Array<String> {
        val effectiveCrf = profile.effectiveCrf(retry)
        val effectiveMaxRate = profile.effectiveMaxRateKbps(retry)
        val effectiveBufSize = profile.effectiveBufferKbps(retry)

        return arrayOf(
            "-y",
            "-hide_banner",
            "-loglevel", "warning",
            "-loop", "1",
            "-framerate", "30",
            "-i", renderedPngPath,
            "-f", "lavfi",
            "-i", "anullsrc=channel_layout=stereo:sample_rate=48000",
            "-t", formatSecondsArg(profile.clipSeconds.toDouble()),
            "-shortest",
            "-vf", "setsar=1,pad=ceil(iw/2)*2:ceil(ih/2)*2",
            "-c:v", "libx264",
            "-preset", "medium",
            "-tune", "stillimage",
            "-profile:v", "high",
            "-level:v", profile.level,
            "-pix_fmt", "yuv420p",
            "-crf", effectiveCrf.toString(),
            "-maxrate", "${effectiveMaxRate}k",
            "-bufsize", "${effectiveBufSize}k",
            "-r", "30",
            "-fps_mode", "cfr",
            "-g", "60",
            "-c:a", "aac",
            "-b:a", "64k",
            "-ar", "48000",
            "-ac", "2",
            "-map_metadata", "-1",
            "-movflags", "+faststart",
            "-threads", "2",
            outputPath
        )
    }

    fun formatCommandForDisplay(args: Array<String>): String {
        return "ffmpeg " + args.joinToString(" ") { arg ->
            if (arg.contains(" ") || arg.contains(":") && arg.contains(",")) "\"$arg\"" else arg
        }
    }

    fun formatSecondsArg(seconds: Double): String {
        return String.format(Locale.US, "%.3f", seconds.coerceAtLeast(0.0))
    }

    fun makeEven(value: Int): Int {
        val safe = value.coerceAtLeast(2)
        return if (safe % 2 == 0) safe else safe - 1
    }
}
