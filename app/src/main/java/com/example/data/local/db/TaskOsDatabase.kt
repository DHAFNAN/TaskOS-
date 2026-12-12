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
import com.example.data.local.entity.TaskCompletionEventEntity
import com.example.data.local.entity.TaskOccurrenceEntity
import com.example.data.local.entity.TaskProgressLogEntity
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
        TaskCompletionEventEntity::class,
        TaskProgressLogEntity::class,
        PointTransactionEntity::class,
        UserSettingsEntity::class,
        StreakRecordEntity::class,
        RankProgressEntity::class,
        AchievementEntity::class,
        BackupMetadataEntity::class,
    ],
    version = DatabaseContract.CURRENT_SCHEMA_VERSION,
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
        private const val TRIGGER_PREVENT_POINT_UPDATE = """
            CREATE TRIGGER IF NOT EXISTS prevent_point_transactions_update
            BEFORE UPDATE ON point_transactions
            BEGIN
                SELECT RAISE(ABORT, 'point_transactions is immutable: UPDATE is prohibited');
            END
        """

        private const val TRIGGER_PREVENT_POINT_DELETE = """
            CREATE TRIGGER IF NOT EXISTS prevent_point_transactions_delete
            BEFORE DELETE ON point_transactions
            BEGIN
                SELECT RAISE(ABORT, 'point_transactions is immutable: DELETE is prohibited');
            END
        """

        private const val TRIGGER_PREVENT_COMPLETION_EVENT_UPDATE = """
            CREATE TRIGGER IF NOT EXISTS prevent_task_completion_events_update
            BEFORE UPDATE ON task_completion_events
            BEGIN
                SELECT RAISE(ABORT, 'task_completion_events is immutable: UPDATE is prohibited');
            END
        """

        private const val TRIGGER_PREVENT_COMPLETION_EVENT_DELETE = """
            CREATE TRIGGER IF NOT EXISTS prevent_task_completion_events_delete
            BEFORE DELETE ON task_completion_events
            BEGIN
                SELECT RAISE(ABORT, 'task_completion_events is immutable: DELETE is prohibited');
            END
        """

        fun immutabilityCallback(): Callback = object : Callback() {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                super.onCreate(db)
                ensureLedgerImmutabilityTriggers(db)
            }

            override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                super.onOpen(db)
                ensureLedgerImmutabilityTriggers(db)
            }
        }

        fun ensureLedgerImmutabilityTriggers(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(TRIGGER_PREVENT_POINT_UPDATE)
            db.execSQL(TRIGGER_PREVENT_POINT_DELETE)
            db.execSQL(TRIGGER_PREVENT_COMPLETION_EVENT_UPDATE)
            db.execSQL(TRIGGER_PREVENT_COMPLETION_EVENT_DELETE)
        }

        fun buildPersistent(context: Context): TaskOsDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                TaskOsDatabase::class.java,
                DatabaseContract.DATABASE_NAME,
            )
                .addMigrations(*TaskOsDatabaseMigrations.ALL_MIGRATIONS)
                .addCallback(immutabilityCallback())
                .build()
        }

        fun buildInMemory(context: Context, allowMainThreadQueries: Boolean = false): TaskOsDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                TaskOsDatabase::class.java,
            )
                .apply {
                    if (allowMainThreadQueries) allowMainThreadQueries()
                }
                .addCallback(immutabilityCallback())
                .build()
        }
    }
}
