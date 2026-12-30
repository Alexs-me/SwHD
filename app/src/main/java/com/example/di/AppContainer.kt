package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.repository.LocalHistoryRepository
import com.example.data.repository.SettingsRepository
import com.example.data.storage.MediaStoreRepository
import com.example.data.storage.TemporaryFileManager
import com.example.processing.VideoProcessingService
import com.example.processing.ffmpeg.LocalVideoProcessor
import com.example.processing.metadata.VideoMetadataReader
import com.example.processing.queue.ProcessingQueue
import com.example.selfhost.SelfHostManager

/**
 * Manual dependency injection container keeping architecture lightweight and explicit.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val tempFileManager = TemporaryFileManager(appContext)
    val mediaStoreRepository = MediaStoreRepository(appContext)
    val database = AppDatabase.getInstance(appContext)
    val historyRepository = LocalHistoryRepository(database.historyDao(), tempFileManager)
    val settingsRepository = SettingsRepository(database.settingsDao())
    val metadataReader = VideoMetadataReader(appContext, tempFileManager)
    val videoProcessor = LocalVideoProcessor(appContext, tempFileManager, metadataReader)
    val selfHostManager = SelfHostManager(appContext)
    val processingQueue = ProcessingQueue(
        processor = videoProcessor,
        historyRepository = historyRepository,
        settingsRepository = settingsRepository,
        onActiveStateChanged = { isActive, message, progress ->
            VideoProcessingService.updateOrStop(appContext, isActive, message, progress)
        }
    )
}
