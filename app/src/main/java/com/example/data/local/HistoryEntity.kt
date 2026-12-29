package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "processing_history")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val sourceUri: String,
    val sourceName: String,
    val thumbnailPath: String?,
    val profileId: String,
    val status: String,
    val clipIndex: Int,
    val totalClips: Int,
    val outputFilePath: String?,
    val savedGalleryUri: String?,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val sha256: String,
    val attemptsUsed: Int,
    val processingTimeMs: Long,
    val errorMessage: String?,
    val isConforming: Boolean,
    val isPhoto: Boolean,
    val completedAtMillis: Long
)
