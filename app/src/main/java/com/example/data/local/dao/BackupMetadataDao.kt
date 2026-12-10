package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.BackupMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BackupMetadataDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMetadata(metadata: BackupMetadataEntity)

    @Update
    suspend fun updateMetadata(metadata: BackupMetadataEntity)

    @Query("SELECT * FROM backup_metadata WHERE id = :id LIMIT 1")
    suspend fun getMetadataById(id: String): BackupMetadataEntity?

    @Query("SELECT * FROM backup_metadata ORDER BY createdAt DESC")
    fun observeAllMetadata(): Flow<List<BackupMetadataEntity>>

    @Query("SELECT * FROM backup_metadata ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getLatestMetadata(limit: Int): List<BackupMetadataEntity>

    @Query("DELETE FROM backup_metadata WHERE id = :id")
    suspend fun deleteMetadataById(id: String): Int
}
