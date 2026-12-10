package com.example.data.repository

import com.example.core.common.AppDispatchers
import com.example.core.common.TimeProvider
import com.example.core.theme.ThemeMode
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.mapper.toDomain
import com.example.data.local.mapper.toEntity
import com.example.domain.models.UserSettings
import com.example.domain.repository.UserSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalUserSettingsRepository(
    private val userSettingsDao: UserSettingsDao,
    private val dispatchers: AppDispatchers,
    private val timeProvider: TimeProvider,
) : UserSettingsRepository {

    override fun observeSettings(): Flow<UserSettings> =
        userSettingsDao.observeSettings().map { entity ->
            entity?.toDomain() ?: createDefaultSnapshot()
        }

    override suspend fun getOrCreateDefaultSettings(): UserSettings = withContext(dispatchers.io) {
        val existing = userSettingsDao.getSettings()?.toDomain()
        if (existing != null) {
            existing
        } else {
            val defaults = createDefaultSnapshot()
            userSettingsDao.upsertSettings(defaults.toEntity())
            defaults
        }
    }

    override suspend fun saveSettings(settings: UserSettings) = withContext(dispatchers.io) {
        userSettingsDao.upsertSettings(settings.toEntity())
    }

    override suspend fun updateThemeMode(themeMode: ThemeMode) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        val updatedRows = userSettingsDao.updateThemeMode(themeMode = themeMode, updatedAt = now)
        if (updatedRows == 0) {
            val defaults = createDefaultSnapshot().copy(
                themePreference = themeMode,
                updatedAt = now,
            )
            userSettingsDao.upsertSettings(defaults.toEntity())
        }
    }

    private fun createDefaultSnapshot(): UserSettings {
        val now = timeProvider.currentTimeMillis()
        return UserSettings(
            defaultTimezone = timeProvider.currentTimeZoneId(),
            createdAt = now,
            updatedAt = now,
        )
    }
}
