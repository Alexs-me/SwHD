package com.example.data.repository

import com.example.data.local.SettingsDao
import com.example.data.local.SettingsEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.QualityProfile
import com.example.ui.theme.PixelThemeVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val settingsDao: SettingsDao) {

    val settingsFlow: Flow<AppSettings> = settingsDao.observeSettings().map { entity ->
        entity?.toDomain() ?: AppSettings()
    }

    suspend fun getCurrentSettings(): AppSettings {
        return settingsDao.getSettings()?.toDomain() ?: AppSettings()
    }

    suspend fun saveSettings(settings: AppSettings) {
        settingsDao.upsert(settings.toEntity())
    }

    private fun SettingsEntity.toDomain(): AppSettings = AppSettings(
        themeVariant = runCatching { PixelThemeVariant.valueOf(themeVariant) }
            .getOrDefault(PixelThemeVariant.MINECRAFT_DARK),
        defaultVideoProfile = QualityProfile.fromId(defaultVideoProfileId),
        defaultPhotoProfile = QualityProfile.fromId(defaultPhotoProfileId).let {
            if (it.isPhoto) it else QualityProfile.Photo5
        },
        saveFolderName = saveFolderName.ifBlank { "Movies/SwCiputih" },
        autoCleanTempFiles = autoCleanTempFiles,
        keepSourceInQueueOnError = keepSourceInQueueOnError,
        showFfmpegDetails = showFfmpegDetails
    )

    private fun AppSettings.toEntity(): SettingsEntity = SettingsEntity(
        id = 1,
        themeVariant = themeVariant.name,
        defaultVideoProfileId = defaultVideoProfile.id,
        defaultPhotoProfileId = defaultPhotoProfile.id,
        saveFolderName = saveFolderName,
        autoCleanTempFiles = autoCleanTempFiles,
        keepSourceInQueueOnError = keepSourceInQueueOnError,
        showFfmpegDetails = showFfmpegDetails
    )
}
