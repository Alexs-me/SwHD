package com.example.domain.model

import com.example.ui.theme.PixelThemeVariant

data class AppSettings(
    val themeVariant: PixelThemeVariant = PixelThemeVariant.MINECRAFT_DARK,
    val defaultVideoProfile: QualityProfile = QualityProfile.HD29,
    val defaultPhotoProfile: QualityProfile = QualityProfile.Photo5,
    val saveFolderName: String = "Movies/SwCiputih",
    val autoCleanTempFiles: Boolean = true,
    val keepSourceInQueueOnError: Boolean = true,
    val showFfmpegDetails: Boolean = false
)
