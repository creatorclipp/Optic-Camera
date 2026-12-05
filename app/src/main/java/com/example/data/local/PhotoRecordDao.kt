package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoRecordDao {
    @Query("SELECT * FROM photo_records ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<PhotoRecordEntity>>

    @Query("SELECT * FROM photo_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PhotoRecordEntity?

    @Query("SELECT * FROM photo_records WHERE originalUri = :uri OR enhancedUri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): PhotoRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PhotoRecordEntity): Long

    @Update
    suspend fun update(entity: PhotoRecordEntity)

    @Query("DELETE FROM photo_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}
