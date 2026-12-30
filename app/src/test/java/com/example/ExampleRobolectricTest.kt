package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.TemporaryFileManager
import com.example.domain.model.QualityProfile
import com.example.domain.model.VideoMetadata
import com.example.processing.ffmpeg.LocalVideoProcessor
import com.example.processing.metadata.VideoMetadataReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches SwCiputih`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SwCiputih", context.getString(R.string.app_name))
    }

    @Test
    fun `createPlans splits long videos per WAstatus clip limits`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val temp = TemporaryFileManager(context)
        val reader = VideoMetadataReader(context, temp)
        val processor = LocalVideoProcessor(context, temp, reader)

        val dummyFile = File(context.cacheDir, "dummy.mp4").apply { writeText("test") }
        val video70s = VideoMetadata(
            uriString = Uri.fromFile(dummyFile).toString(),
            displayName = "vlog.mp4",
            mimeType = "video/mp4",
            isPhoto = false,
            durationMs = 70_000L,
            width = 1080,
            height = 1920,
            rotationDegrees = 0,
            sizeBytes = 10_000_000L,
            hasAudio = true
        )

        val hd29Plans = processor.createPlans(listOf(video70s to dummyFile), emptyList(), QualityProfile.HD29)
        assertEquals(3, hd29Plans.size)
        assertEquals(0.0, hd29Plans[0].startSeconds, 0.01)
        assertEquals(29.0, hd29Plans[0].durationSeconds, 0.01)
        assertEquals(29.0, hd29Plans[1].startSeconds, 0.01)
        assertEquals(29.0, hd29Plans[1].durationSeconds, 0.01)
        assertEquals(58.0, hd29Plans[2].startSeconds, 0.01)
        assertEquals(12.0, hd29Plans[2].durationSeconds, 0.01)

        val hd90Plans = processor.createPlans(listOf(video70s to dummyFile), emptyList(), QualityProfile.HD90)
        assertEquals(1, hd90Plans.size)
        assertEquals(70.0, hd90Plans[0].durationSeconds, 0.01)

        val long59Plans = processor.createPlans(listOf(video70s to dummyFile), emptyList(), QualityProfile.Long59)
        assertEquals(2, long59Plans.size)
        assertEquals(59.0, long59Plans[0].durationSeconds, 0.01)
        assertEquals(11.0, long59Plans[1].durationSeconds, 0.01)

        val photoMeta = video70s.copy(isPhoto = true, displayName = "foto.jpg", mimeType = "image/jpeg")
        val photoPlans = processor.createPlans(emptyList(), listOf(photoMeta to dummyFile), QualityProfile.Photo5)
        assertEquals(1, photoPlans.size)
        assertTrue(photoPlans[0].isPhoto)
        assertEquals(5.0, photoPlans[0].durationSeconds, 0.01)

        dummyFile.delete()
    }

    @Test
    fun `temporary file manager computes sha256 and clears cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val temp = TemporaryFileManager(context)
        val out = temp.createOutputFile("sample.mp4", "HD29", 0, 1)
        out.writeText("swciputih-payload")
        val hash = temp.sha256OfFile(out)
        assertEquals(64, hash.length)
        assertTrue(temp.getProcessedUsageBytes() > 0L)
        temp.deleteFileQuietly(out.absolutePath)
        assertTrue(!out.exists())
    }
}
