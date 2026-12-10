package com.example.data.repository

import com.example.core.common.AppDispatchers
import com.example.data.local.dao.BackupMetadataDao
import com.example.data.local.mapper.toDomain
import com.example.data.local.mapper.toEntity
import com.example.domain.models.BackupMetadata
import com.example.domain.repository.BackupMetadataRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalBackupMetadataRepository(
    private val backupMetadataDao: BackupMetadataDao,
    private val dispatchers: AppDispatchers,
) : BackupMetadataRepository {

    override suspend fun insertMetadata(metadata: BackupMetadata) = withContext(dispatchers.io) {
        backupMetadataDao.insertMetadata(metadata.toEntity())
    }

    override suspend fun updateMetadata(metadata: BackupMetadata) = withContext(dispatchers.io) {
        backupMetadataDao.updateMetadata(metadata.toEntity())
    }

    override suspend fun getMetadataById(id: String): BackupMetadata? =
        withContext(dispatchers.io) {
            backupMetadataDao.getMetadataById(id)?.toDomain()
        }

    override fun observeAllMetadata(): Flow<List<BackupMetadata>> =
        backupMetadataDao.observeAllMetadata().map { list -> list.map { it.toDomain() } }

    override suspend fun getLatestMetadata(limit: Int): List<BackupMetadata> =
        withContext(dispatchers.io) {
            backupMetadataDao.getLatestMetadata(limit).map { it.toDomain() }
        }

    override suspend fun deleteMetadataById(id: String) = withContext(dispatchers.io) {
        backupMetadataDao.deleteMetadataById(id)
        Unit
    }
}
