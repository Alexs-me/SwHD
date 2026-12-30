package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val themeVariant: String,
    val defaultVideoProfileId: String,
    val defaultPhotoProfileId: String,
    val saveFolderName: String,
    val autoCleanTempFiles: Boolean,
    val keepSourceInQueueOnError: Boolean,
    val showFfmpegDetails: Boolean
)
