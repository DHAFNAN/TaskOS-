package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.theme.ThemeMode
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.models.DEFAULT_USER_SETTINGS_ID
import kotlinx.coroutines.flow.Flow

@Dao
interface UserSettingsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsEntity)

    @Query("SELECT * FROM user_settings WHERE id = :id LIMIT 1")
    fun observeSettings(id: String = DEFAULT_USER_SETTINGS_ID): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = :id LIMIT 1")
    suspend fun getSettings(id: String = DEFAULT_USER_SETTINGS_ID): UserSettingsEntity?

    @Query("UPDATE user_settings SET themePreference = :themeMode, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateThemeMode(
        themeMode: ThemeMode,
        updatedAt: Long,
        id: String = DEFAULT_USER_SETTINGS_ID,
    ): Int
}
