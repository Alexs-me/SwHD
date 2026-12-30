package com.example

import com.example.domain.model.ClipPlan
import com.example.domain.model.QualityProfile
import com.example.domain.model.VideoMetadata
import com.example.processing.ffmpeg.FFmpegCommandBuilder
import com.example.processing.metadata.VideoValidator
import com.example.utils.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WAstatusProcessorTest {

    @Test
    fun `quality profiles preserve exact WAstatus parameters`() {
        val hd29 = QualityProfile.HD29
        assertEquals(1152, hd29.width)
        assertEquals(1920, hd29.height)
        assertEquals(29, hd29.clipSeconds)
        assertEquals(23, hd29.crf)
        assertEquals(3800, hd29.maxRateKbps)
        assertEquals(5700, hd29.bufferKbps)
        assertEquals(15_800_000L, hd29.maxClipBytes)
        assertEquals("4.2", hd29.level)
        assertFalse(hd29.isPhoto)

        val hd90 = QualityProfile.HD90
        assertEquals(1152, hd90.width)
        assertEquals(1920, hd90.height)
        assertEquals(89, hd90.clipSeconds)
        assertEquals(23, hd90.crf)
        assertEquals(3800, hd90.maxRateKbps)
        assertEquals(5700, hd90.bufferKbps)
        assertEquals(60_000_000L, hd90.maxClipBytes)
        assertEquals("4.2", hd90.level)

        val long59 = QualityProfile.Long59
        assertEquals(720, long59.width)
        assertEquals(1280, long59.height)
        assertEquals(59, long59.clipSeconds)
        assertEquals(24, long59.crf)
        assertEquals(2200, long59.maxRateKbps)
        assertEquals(3300, long59.bufferKbps)
        assertEquals(15_800_000L, long59.maxClipBytes)
        assertEquals("4.0", long59.level)

        val photo5 = QualityProfile.Photo5
        assertEquals(1152, photo5.width)
        assertEquals(1920, photo5.height)
        assertEquals(5, photo5.clipSeconds)
        assertEquals(18, photo5.crf)
        assertEquals(3800, photo5.maxRateKbps)
        assertEquals(5700, photo5.bufferKbps)
        assertTrue(photo5.isPhoto)
        assertEquals("4.2", photo5.level)
    }

    @Test
    fun `retry schedule matches WAstatus three attempt curve`() {
        val schedule = QualityProfile.RETRY_SCHEDULE
        assertEquals(3, schedule.size)
        assertEquals(3, QualityProfile.MAX_RETRY_ATTEMPTS)

        // attempt 0: 1.0, +0
        assertEquals(1.0, schedule[0].rateFactor, 0.001)
        assertEquals(0, schedule[0].crfBump)
        assertEquals(23, QualityProfile.HD29.effectiveCrf(schedule[0]))
        assertEquals(3800, QualityProfile.HD29.effectiveMaxRateKbps(schedule[0]))
        assertEquals(5700, QualityProfile.HD29.effectiveBufferKbps(schedule[0]))

        // attempt 1: 0.90, +1
        assertEquals(0.90, schedule[1].rateFactor, 0.001)
        assertEquals(1, schedule[1].crfBump)
        assertEquals(24, QualityProfile.HD29.effectiveCrf(schedule[1]))
        assertEquals(3420, QualityProfile.HD29.effectiveMaxRateKbps(schedule[1]))
        assertEquals(5130, QualityProfile.HD29.effectiveBufferKbps(schedule[1]))

        // attempt 2: 0.72, +3
        assertEquals(0.72, schedule[2].rateFactor, 0.001)
        assertEquals(3, schedule[2].crfBump)
        assertEquals(26, QualityProfile.HD29.effectiveCrf(schedule[2]))
        assertEquals(2736, QualityProfile.HD29.effectiveMaxRateKbps(schedule[2]))
        assertEquals(4104, QualityProfile.HD29.effectiveBufferKbps(schedule[2]))
    }

    @Test
    fun `target dimensions respect rotation and even alignment`() {
        // Portrait 1080x1920 into HD29 stays even and inside box
        val portrait = FFmpegCommandBuilder.computeTargetDimensions(1080, 1920, 0, QualityProfile.HD29)
        assertEquals(1080, portrait.width)
        assertEquals(1920, portrait.height)

        // 4K video rotated 90 degrees becomes portrait and scales down inside 1152x1920
        val rotated4k = FFmpegCommandBuilder.computeTargetDimensions(3840, 2160, 90, QualityProfile.HD29)
        assertTrue(rotated4k.width <= 1152)
        assertTrue(rotated4k.height <= 1920)
        assertEquals(0, rotated4k.width % 2)
        assertEquals(0, rotated4k.height % 2)
        assertTrue(rotated4k.height > rotated4k.width)

        // Landscape 1920x1080 into Long59 preserves landscape aspect inside 1280x720
        val landscapeLong = FFmpegCommandBuilder.computeTargetDimensions(1920, 1080, 0, QualityProfile.Long59)
        assertEquals(1280, landscapeLong.width)
        assertEquals(720, landscapeLong.height)
    }

    @Test
    fun `buildCommandArgs contains H264 yuv420p faststart and retry values`() {
        val plan = ClipPlan(
            sourceUri = "content://media/1",
            sourceName = "sample.mp4",
            localInputPath = "/tmp/sample.mp4",
            clipIndex = 1,
            totalClips = 2,
            startSeconds = 29.0,
            durationSeconds = 18.5,
            profile = QualityProfile.HD29,
            isPhoto = false,
            sourceWidth = 1080,
            sourceHeight = 1920,
            rotationDegrees = 0,
            hasAudio = true,
            outputPath = "/tmp/out.mp4"
        )
        val args = FFmpegCommandBuilder.buildCommandArgs(plan, QualityProfile.RETRY_SCHEDULE[2]).toList()

        assertTrue(args.contains("-ss"))
        assertTrue(args.contains("29.000"))
        assertTrue(args.contains("libx264"))
        assertTrue(args.contains("yuv420p"))
        assertTrue(args.contains("4.2"))
        assertTrue(args.contains("26")) // CRF 23 + 3
        assertTrue(args.contains("2736k"))
        assertTrue(args.contains("4104k"))
        assertTrue(args.contains("+faststart"))
        assertTrue(args.contains("aac"))
    }

    @Test
    fun `buildCommandArgs uses -an when source has no audio`() {
        val plan = ClipPlan(
            sourceUri = "content://media/2",
            sourceName = "silent.mp4",
            localInputPath = "/tmp/silent.mp4",
            clipIndex = 0,
            totalClips = 1,
            startSeconds = 0.0,
            durationSeconds = 10.0,
            profile = QualityProfile.Long59,
            isPhoto = false,
            sourceWidth = 720,
            sourceHeight = 1280,
            rotationDegrees = 0,
            hasAudio = false,
            outputPath = "/tmp/silent_out.mp4"
        )
        val args = FFmpegCommandBuilder.buildCommandArgs(plan, QualityProfile.RETRY_SCHEDULE[0]).toList()
        assertFalse(args.contains("-ss"))
        assertTrue(args.contains("-an"))
        assertFalse(args.contains("aac"))
        assertTrue(args.contains("4.0"))
        assertTrue(args.contains("2200k"))
    }

    @Test
    fun `buildPhotoCommandArgs encodes 5s stillimage clip with CRF 18`() {
        val args = FFmpegCommandBuilder.buildPhotoCommandArgs(
            renderedPngPath = "/tmp/frame.png",
            outputPath = "/tmp/photo.mp4",
            profile = QualityProfile.Photo5,
            retry = QualityProfile.RETRY_SCHEDULE[0]
        ).toList()

        assertTrue(args.contains("stillimage"))
        assertTrue(args.contains("5.000"))
        assertTrue(args.contains("18"))
        assertTrue(args.contains("3800k"))
        assertTrue(args.contains("5700k"))
        assertTrue(args.contains("yuv420p"))
        assertTrue(args.contains("+faststart"))
    }

    @Test
    fun `output conformance enforces size duration and even dimensions`() {
        assertTrue(
            VideoValidator.evaluateOutputConformance(
                fileExists = true,
                sizeBytes = 10_000_000L,
                durationMs = 28_500L,
                width = 1080,
                height = 1920,
                profile = QualityProfile.HD29
            ).isConforming
        )

        // Exceeds HD29 15.8MB cap
        assertFalse(
            VideoValidator.evaluateOutputConformance(
                fileExists = true,
                sizeBytes = 16_000_000L,
                durationMs = 28_500L,
                width = 1080,
                height = 1920,
                profile = QualityProfile.HD29
            ).isConforming
        )

        // Allowed under HD90 60MB cap
        assertTrue(
            VideoValidator.evaluateOutputConformance(
                fileExists = true,
                sizeBytes = 40_000_000L,
                durationMs = 88_000L,
                width = 1080,
                height = 1920,
                profile = QualityProfile.HD90
            ).isConforming
        )

        // Odd width fails
        assertFalse(
            VideoValidator.evaluateOutputConformance(
                fileExists = true,
                sizeBytes = 2_000_000L,
                durationMs = 5_000L,
                width = 1079,
                height = 1920,
                profile = QualityProfile.Photo5
            ).isConforming
        )
    }

    @Test
    fun `source validation rejects unsupported format and tiny duration`() {
        val validVideo = VideoMetadata(
            uriString = "content://1", displayName = "clip.mp4", mimeType = "video/mp4",
            isPhoto = false, durationMs = 15_000L, width = 1080, height = 1920,
            rotationDegrees = 0, sizeBytes = 4_000_000L, hasAudio = true
        )
        assertTrue(VideoValidator.validateSource(validVideo).isSuccess)

        val tinyVideo = validVideo.copy(durationMs = 50L)
        assertTrue(VideoValidator.validateSource(tinyVideo).isFailure)

        val validPhoto = VideoMetadata(
            uriString = "content://2", displayName = "pic.jpg", mimeType = "image/jpeg",
            isPhoto = true, durationMs = 5000L, width = 2000, height = 3000,
            rotationDegrees = 90, sizeBytes = 1_200_000L, hasAudio = false
        )
        assertTrue(VideoValidator.validateSource(validPhoto).isSuccess)
        assertEquals(3000, validPhoto.effectiveWidth)
        assertEquals(2000, validPhoto.effectiveHeight)
    }

    @Test
    fun `formatters output readable Indonesian-friendly values`() {
        assertEquals("01:29", Formatters.formatDurationMs(89_000L))
        assertEquals("1.00 MB", Formatters.formatBytes(1024L * 1024L))
        assertEquals("1152×1920", Formatters.formatResolution(1152, 1920))
    }
}
