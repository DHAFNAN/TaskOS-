package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.core.database.DatabaseContract
import com.example.data.local.converter.TaskOsConverters
import com.example.data.local.dao.BackupMetadataDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.GamificationDao
import com.example.data.local.dao.LedgerDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.BackupMetadataEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryScoringConfigEntity
import com.example.data.local.entity.MeasurementUnitEntity
import com.example.data.local.entity.PointTransactionEntity
import com.example.data.local.entity.RankProgressEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.StreakRecordEntity
import com.example.data.local.entity.TaskCompletionEntity
import com.example.data.local.entity.TaskOccurrenceEntity
import com.example.data.local.entity.TaskTemplateEntity
import com.example.data.local.entity.UserSettingsEntity

@Database(
    entities = [
        CategoryEntity::class,
        SectionEntity::class,
        CategoryScoringConfigEntity::class,
        MeasurementUnitEntity::class,
        TaskTemplateEntity::class,
        TaskOccurrenceEntity::class,
        TaskCompletionEntity::class,
        PointTransactionEntity::class,
        UserSettingsEntity::class,
        StreakRecordEntity::class,
        RankProgressEntity::class,
        AchievementEntity::class,
        BackupMetadataEntity::class,
    ],
    version = DatabaseContract.INITIAL_SCHEMA_VERSION,
    exportSchema = true,
)
@TypeConverters(TaskOsConverters::class)
abstract class TaskOsDatabase : RoomDatabase() {

    abstract fun categoryDao(): CategoryDao
    abstract fun taskDao(): TaskDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun gamificationDao(): GamificationDao
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun backupMetadataDao(): BackupMetadataDao

    companion object {
        fun buildPersistent(context: Context): TaskOsDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                TaskOsDatabase::class.java,
                DatabaseContract.DATABASE_NAME,
            )
                .addMigrations(*TaskOsDatabaseMigrations.ALL_MIGRATIONS)
                .build()
        }
    }
}
