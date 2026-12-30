package com.example.data.repository

import com.example.data.local.HistoryDao
import com.example.data.local.HistoryEntity
import com.example.data.storage.TemporaryFileManager
import com.example.domain.model.ProcessedVideo
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.QualityProfile
import kotlinx.coroutines.flow.Flow
import java.io.File

class LocalHistoryRepository(
    private val historyDao: HistoryDao,
    private val tempFileManager: TemporaryFileManager
) {
    val historyFlow: Flow<List<HistoryEntity>> = historyDao.observeAll()

    suspend fun recordProcessedOutputs(
        sourceUri: String,
        outputs: List<ProcessedVideo>,
        isPhoto: Boolean
    ) {
        val entities = outputs.map { video ->
            HistoryEntity(
                id = video.id,
                sourceUri = sourceUri,
                sourceName = video.sourceName,
                thumbnailPath = video.thumbnailPath,
                profileId = video.profile.id,
                status = ProcessingStatus.COMPLETED.name,
                clipIndex = video.clipIndex,
                totalClips = video.totalClips,
                outputFilePath = video.filePath,
                savedGalleryUri = video.savedToGalleryUri,
                width = video.width,
                height = video.height,
                durationMs = video.durationMs,
                sizeBytes = video.sizeBytes,
                sha256 = video.sha256,
                attemptsUsed = video.attemptsUsed,
                processingTimeMs = video.processingTimeMs,
                errorMessage = null,
                isConforming = video.isConforming,
                isPhoto = isPhoto,
                completedAtMillis = video.completedAtMillis
            )
        }
        historyDao.upsertAll(entities)
    }

    suspend fun recordStatus(
        id: String,
        sourceUri: String,
        sourceName: String,
        thumbnailPath: String?,
        profile: QualityProfile,
        status: ProcessingStatus,
        processingTimeMs: Long,
        errorMessage: String? = null,
        isPhoto: Boolean = profile.isPhoto
    ) {
        historyDao.upsert(
            HistoryEntity(
                id = id,
                sourceUri = sourceUri,
                sourceName = sourceName,
                thumbnailPath = thumbnailPath,
                profileId = profile.id,
                status = status.name,
                clipIndex = 0,
                totalClips = 1,
                outputFilePath = null,
                savedGalleryUri = null,
                width = profile.width,
                height = profile.height,
                durationMs = 0L,
                sizeBytes = 0L,
                sha256 = "",
                attemptsUsed = 0,
                processingTimeMs = processingTimeMs,
                errorMessage = errorMessage,
                isConforming = false,
                isPhoto = isPhoto,
                completedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun markSavedToGallery(id: String, galleryUri: String) {
        historyDao.updateSavedGalleryUri(id, galleryUri)
    }

    suspend fun deleteEntry(entity: HistoryEntity, deleteOutputFile: Boolean) {
        if (deleteOutputFile) {
            tempFileManager.deleteFileQuietly(entity.outputFilePath)
        }
        historyDao.deleteById(entity.id)
    }

    suspend fun deleteAll(deleteOutputFiles: Boolean) {
        if (deleteOutputFiles) {
            tempFileManager.clearProcessedOutputs()
        }
        historyDao.deleteAll()
    }

    suspend fun getById(id: String): HistoryEntity? = historyDao.getById(id)

    fun isOutputAvailable(entity: HistoryEntity): Boolean {
        val path = entity.outputFilePath ?: return false
        return File(path).exists() && File(path).length() > 0L
    }
}
