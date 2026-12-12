package com.example.core.di

import android.content.Context
import com.example.core.common.AppDispatchers
import com.example.core.common.DefaultAppDispatchers
import com.example.core.common.SystemTimeProvider
import com.example.core.common.TimeProvider
import com.example.data.local.dao.BackupMetadataDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.GamificationDao
import com.example.data.local.dao.LedgerDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.db.TaskOsDatabase
import com.example.data.repository.LocalBackupMetadataRepository
import com.example.data.repository.LocalCategoryRepository
import com.example.data.repository.LocalGamificationRepository
import com.example.data.repository.LocalLedgerRepository
import com.example.data.repository.LocalTaskRepository
import com.example.data.repository.LocalUserSettingsRepository
import com.example.domain.engines.DefaultRecurrenceEngine
import com.example.domain.engines.RecurrenceEngine
import com.example.domain.repository.BackupMetadataRepository
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.GamificationRepository
import com.example.domain.repository.LedgerRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserSettingsRepository
import com.example.domain.usecases.ArchiveCategoryUseCase
import com.example.domain.usecases.ArchiveSectionUseCase
import com.example.domain.usecases.ArchiveTaskUseCase
import com.example.domain.usecases.BuildDashboardSnapshotUseCase
import com.example.domain.usecases.FilterAndSortTasksUseCase
import com.example.domain.usecases.GenerateMissingOccurrencesUseCase
import com.example.domain.usecases.PreviewRecurrenceDatesUseCase
import com.example.domain.usecases.ReconcileTemplateOccurrencesUseCase
import com.example.domain.usecases.ReorderSectionsUseCase
import com.example.domain.usecases.RestoreCategoryUseCase
import com.example.domain.usecases.RestoreTaskUseCase
import com.example.domain.usecases.SaveCategoryUseCase
import com.example.domain.usecases.SaveSectionUseCase
import com.example.domain.usecases.SaveTaskUseCase
import com.example.domain.engines.CarryOverEngine
import com.example.domain.engines.DefaultCarryOverEngine
import com.example.domain.usecases.CompleteTaskOccurrenceUseCase
import com.example.domain.usecases.ProcessCarryOverUseCase
import com.example.domain.usecases.RecordTaskProgressUseCase
import com.example.domain.usecases.StartTaskOccurrenceUseCase
import com.example.domain.usecases.UndoTaskCompletionUseCase
import com.example.domain.usecases.UpdateTaskPriorityUseCase

interface AppContainer {
    val dispatchers: AppDispatchers
    val timeProvider: TimeProvider
    val database: TaskOsDatabase

    val categoryDao: CategoryDao
    val taskDao: TaskDao
    val ledgerDao: LedgerDao
    val gamificationDao: GamificationDao
    val userSettingsDao: UserSettingsDao
    val backupMetadataDao: BackupMetadataDao

    val categoryRepository: CategoryRepository
    val taskRepository: TaskRepository
    val ledgerRepository: LedgerRepository
    val gamificationRepository: GamificationRepository
    val userSettingsRepository: UserSettingsRepository
    val backupMetadataRepository: BackupMetadataRepository

    // Milestone 3 Engines & Use Cases
    val recurrenceEngine: RecurrenceEngine
    val generateMissingOccurrencesUseCase: GenerateMissingOccurrencesUseCase
    val reconcileTemplateOccurrencesUseCase: ReconcileTemplateOccurrencesUseCase
    val previewRecurrenceDatesUseCase: PreviewRecurrenceDatesUseCase

    // Milestone 2 Use Cases
    val saveCategoryUseCase: SaveCategoryUseCase
    val archiveCategoryUseCase: ArchiveCategoryUseCase
    val restoreCategoryUseCase: RestoreCategoryUseCase
    val saveSectionUseCase: SaveSectionUseCase
    val reorderSectionsUseCase: ReorderSectionsUseCase
    val archiveSectionUseCase: ArchiveSectionUseCase
    val saveTaskUseCase: SaveTaskUseCase
    val archiveTaskUseCase: ArchiveTaskUseCase
    val restoreTaskUseCase: RestoreTaskUseCase
    val updateTaskPriorityUseCase: UpdateTaskPriorityUseCase
    val filterAndSortTasksUseCase: FilterAndSortTasksUseCase
    val buildDashboardSnapshotUseCase: BuildDashboardSnapshotUseCase

    // Milestone 4 Engines & Use Cases
    val carryOverEngine: CarryOverEngine
    val startTaskOccurrenceUseCase: StartTaskOccurrenceUseCase
    val recordTaskProgressUseCase: RecordTaskProgressUseCase
    val completeTaskOccurrenceUseCase: CompleteTaskOccurrenceUseCase
    val undoTaskCompletionUseCase: UndoTaskCompletionUseCase
    val processCarryOverUseCase: ProcessCarryOverUseCase
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val dispatchers: AppDispatchers by lazy { DefaultAppDispatchers() }
    override val timeProvider: TimeProvider by lazy { SystemTimeProvider() }

    override val database: TaskOsDatabase by lazy {
        TaskOsDatabase.buildPersistent(appContext)
    }

    override val categoryDao: CategoryDao by lazy { database.categoryDao() }
    override val taskDao: TaskDao by lazy { database.taskDao() }
    override val ledgerDao: LedgerDao by lazy { database.ledgerDao() }
    override val gamificationDao: GamificationDao by lazy { database.gamificationDao() }
    override val userSettingsDao: UserSettingsDao by lazy { database.userSettingsDao() }
    override val backupMetadataDao: BackupMetadataDao by lazy { database.backupMetadataDao() }

    override val categoryRepository: CategoryRepository by lazy {
        LocalCategoryRepository(categoryDao, dispatchers, timeProvider, database)
    }

    override val taskRepository: TaskRepository by lazy {
        LocalTaskRepository(database, taskDao, ledgerDao, dispatchers, timeProvider)
    }

    override val ledgerRepository: LedgerRepository by lazy {
        LocalLedgerRepository(ledgerDao, dispatchers)
    }

    override val gamificationRepository: GamificationRepository by lazy {
        LocalGamificationRepository(gamificationDao, dispatchers)
    }

    override val userSettingsRepository: UserSettingsRepository by lazy {
        LocalUserSettingsRepository(userSettingsDao, dispatchers, timeProvider)
    }

    override val backupMetadataRepository: BackupMetadataRepository by lazy {
        LocalBackupMetadataRepository(backupMetadataDao, dispatchers)
    }

    override val recurrenceEngine: RecurrenceEngine by lazy {
        DefaultRecurrenceEngine()
    }

    override val generateMissingOccurrencesUseCase: GenerateMissingOccurrencesUseCase by lazy {
        GenerateMissingOccurrencesUseCase(taskRepository, recurrenceEngine, timeProvider)
    }

    override val reconcileTemplateOccurrencesUseCase: ReconcileTemplateOccurrencesUseCase by lazy {
        ReconcileTemplateOccurrencesUseCase(taskRepository, recurrenceEngine, timeProvider)
    }

    override val previewRecurrenceDatesUseCase: PreviewRecurrenceDatesUseCase by lazy {
        PreviewRecurrenceDatesUseCase(recurrenceEngine, timeProvider)
    }

    override val saveCategoryUseCase: SaveCategoryUseCase by lazy {
        SaveCategoryUseCase(categoryRepository, timeProvider)
    }

    override val archiveCategoryUseCase: ArchiveCategoryUseCase by lazy {
        ArchiveCategoryUseCase(categoryRepository)
    }

    override val restoreCategoryUseCase: RestoreCategoryUseCase by lazy {
        RestoreCategoryUseCase(categoryRepository)
    }

    override val saveSectionUseCase: SaveSectionUseCase by lazy {
        SaveSectionUseCase(categoryRepository, timeProvider)
    }

    override val reorderSectionsUseCase: ReorderSectionsUseCase by lazy {
        ReorderSectionsUseCase(categoryRepository)
    }

    override val archiveSectionUseCase: ArchiveSectionUseCase by lazy {
        ArchiveSectionUseCase(categoryRepository)
    }

    override val saveTaskUseCase: SaveTaskUseCase by lazy {
        SaveTaskUseCase(taskRepository, categoryRepository, timeProvider, recurrenceEngine)
    }

    override val archiveTaskUseCase: ArchiveTaskUseCase by lazy {
        ArchiveTaskUseCase(taskRepository, recurrenceEngine, timeProvider)
    }

    override val restoreTaskUseCase: RestoreTaskUseCase by lazy {
        RestoreTaskUseCase(taskRepository, recurrenceEngine, timeProvider)
    }

    override val updateTaskPriorityUseCase: UpdateTaskPriorityUseCase by lazy {
        UpdateTaskPriorityUseCase(taskRepository)
    }

    override val filterAndSortTasksUseCase: FilterAndSortTasksUseCase by lazy {
        FilterAndSortTasksUseCase()
    }

    override val buildDashboardSnapshotUseCase: BuildDashboardSnapshotUseCase by lazy {
        BuildDashboardSnapshotUseCase(timeProvider)
    }

    override val carryOverEngine: CarryOverEngine by lazy {
        DefaultCarryOverEngine(recurrenceEngine)
    }

    override val startTaskOccurrenceUseCase: StartTaskOccurrenceUseCase by lazy {
        StartTaskOccurrenceUseCase(taskRepository, timeProvider)
    }

    override val recordTaskProgressUseCase: RecordTaskProgressUseCase by lazy {
        RecordTaskProgressUseCase(taskRepository, timeProvider)
    }

    override val completeTaskOccurrenceUseCase: CompleteTaskOccurrenceUseCase by lazy {
        CompleteTaskOccurrenceUseCase(taskRepository, timeProvider)
    }

    override val undoTaskCompletionUseCase: UndoTaskCompletionUseCase by lazy {
        UndoTaskCompletionUseCase(taskRepository, timeProvider)
    }

    override val processCarryOverUseCase: ProcessCarryOverUseCase by lazy {
        ProcessCarryOverUseCase(taskRepository, userSettingsRepository, carryOverEngine, timeProvider)
    }
}
