package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM processing_history ORDER BY completedAtMillis DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM processing_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HistoryEntity>)

    @Query("UPDATE processing_history SET savedGalleryUri = :galleryUri WHERE id = :id")
    suspend fun updateSavedGalleryUri(id: String, galleryUri: String)

    @Query("DELETE FROM processing_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM processing_history")
    suspend fun deleteAll()
}
