# TaskOS Architecture

## 1. Architectural Pattern

TaskOS follows **MVVM with Clean Architecture** across three logical layers inside the `com.example` Android namespace:

1. **Presentation (`features/*`, `core/navigation`, `core/theme`)**:
   - Jetpack Compose Material 3 UI with adaptive navigation (`NavigationBar` on compact screens, `NavigationRail` on medium/expanded screens).
   - `ViewModel` + `StateFlow` collected lifecycle-safely via `collectAsStateWithLifecycle()`.
2. **Domain (`domain/models`, `domain/usecases`, `domain/engines`)**:
   - Pure Kotlin business logic independent of Android framework or Room entities.
   - Dedicated engines:
     - `RecurrenceEngine`: Template-to-occurrence generation with timezone and overnight safety.
     - `ScoringEngine`: Hybrid window-based scoring with immutable ledger policy.
     - `StreakEngine`: Occurrence-based (not calendar-day) streaks across task, category, and global scopes.
     - `CarryOverEngine`: Forward carry-over without retroactively altering missed-schedule streaks.
     - `RankEngine`: Points-based rank progression and achievements.
3. **Data (`data/local`, `data/repository`, `data/backup`, `core/database`)**:
   - Room + SQLite local persistence (Milestone 1) behind repository interfaces so future optional cloud sync adapters can be added without modifying domain rules or UI.

## 2. Key Technical Decisions (Milestone 0)

- **Android Namespace & Application ID**: Preserves `com.example` as the Gradle/R-class namespace while assigning a unique `applicationId` (`com.aistudio.taskos.vkmxqr`) for device and store isolation.
- **Zero Paid/Cloud Dependencies**: Firebase and unnecessary network libraries are excluded/disabled. All persistence, scheduling, and scoring work fully offline.
- **Bundled Typography**: `Plus Jakarta Sans`, `Inter`, and `JetBrains Mono` are bundled locally in `app/src/main/res/font/` for reliable offline rendering.
- **Clock & Timezone Abstraction**: `TimeProvider` wraps system time and timezone IDs so upcoming scoring and recurrence engines can enforce explicit offline-event timestamp policies and deterministic unit tests.

## 3. Milestone 1 & 2 Persistence, Domain Use Cases & UI

- **Local Database**: `TaskOsDatabase` (`Room 2.7.0` + SQLite, schema v4 exported via KSP) provides 15 normalized tables with `ForeignKey.RESTRICT` on historical records, unique idempotency/slot indexes, SQLite immutability triggers on `point_transactions` and `task_completion_events`, and non-destructive migrations (`MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`).
- **Repositories**: Pure domain interfaces in `domain/repository/Repositories.kt` are implemented by local Room repositories in `data/repository/Local*Repository.kt`.
- **Milestone 2 Use Cases (`domain/usecases/`)**:
  - `CategoryUseCases.kt`: `SaveCategoryUseCase`, `ArchiveCategoryUseCase`, `RestoreCategoryUseCase`, `SaveSectionUseCase`, `ReorderSectionsUseCase`, `ArchiveSectionUseCase` with normalized duplicate prevention and empty-name validation.
  - `TaskUseCases.kt`: `SaveTaskUseCase`, `ArchiveTaskUseCase`, `RestoreTaskUseCase`, `UpdateTaskPriorityUseCase`, `FilterAndSortTasksUseCase`, `BuildDashboardSnapshotUseCase`. Enforces strict template-vs-occurrence separation: creating a template without a date writes 0 occurrences; creating with a date writes at most 1 `PENDING` occurrence; editing a template never mutates historical occurrences; no fake completions or points are created.
- **Milestone 2 Presentation (`features/*`)**:
  - Top-level adaptive destinations: `Dashboard`, `Tasks`, `Categories`, `Archive`, `Settings`.
  - Secondary destinations: `CategoryDetail`, `TaskDetail`, `TaskEditor` (create/edit).
- **Dependency Injection**: Manual constructor injection via `AppContainer` (`DefaultAppContainer`) initialized in `TaskOsApplication`, providing singleton instances of `TaskOsDatabase`, DAOs, repositories, `RecurrenceEngine`, M2/M3 use cases, `AppDispatchers`, and `TimeProvider`.

## 4. Milestone 3 Recurrence & Scheduling Engine

- **`java.time` Core Library Desugaring**: Enabled in `app/build.gradle.kts` (`desugar_jdk_libs:2.1.5`) so pure `java.time` (`LocalDate`, `LocalTime`, `ZonedDateTime`, `ZoneId`, `YearMonth`) runs reliably down to `minSdk = 24`.
- **`RecurrenceEngine` (`domain/engines/RecurrenceEngine.kt`)**: Supports `NONE`, `DAILY`, `WEEKLY`, `MONTHLY` (specific day or last day + `CLAMP_TO_LAST_DAY` / `SKIP_MONTH`), and `YEARLY` (with Feb 29 policies `FEBRUARY_28` / `MARCH_1` / `SKIP_YEAR`), optional `startDate`/`endDate`/`maxOccurrences`, DST-safe `ScheduleDateHelper`, and overnight window calculation (`end < start` -> `D+1`).
- **Rolling Horizon & Reconciliation (`domain/usecases/RecurrenceUseCases.kt`)**:
  - `SaveTaskUseCase` auto-generates a 30-day rolling horizon (`DEFAULT_HORIZON_DAYS = 30`) on recurring task creation and safely reconciles strictly future `PENDING`/`CANCELLED` occurrences on template edits without altering historical/started/completed rows.
  - `TaskOsApplication.onCreate()` triggers `GenerateMissingOccurrencesUseCase` asynchronously on `dispatchers.io` to backfill upcoming dates on startup idempotently.
  - `TaskEditorScreen` and `TaskEditorViewModel` integrate full recurrence controls and live upcoming-date previews via `PreviewRecurrenceDatesUseCase`.
  - See `docs/RECURRENCE_ENGINE.md` for detailed rules.

## 5. Milestone 4 Completion, Measurement & Carry-Over Engine

- **Execution & Progress (`domain/usecases/ExecutionUseCases.kt`)**: Supports `StartTaskOccurrenceUseCase`, `RecordTaskProgressUseCase` (appending granular `task_progress_logs` rows), `CompleteTaskOccurrenceUseCase` (enforcing `STRICT` vs `PROPORTIONAL`), and `UndoTaskCompletionUseCase` (strictly requiring `OccurrenceStatus.COMPLETED` and an active `task_completions` projection row).
- **Completion History Preservation (`task_completion_events`)**: `task_completions` serves as the active 1:1 completion projection (`UNIQUE(occurrenceId)`), while `task_completion_events` acts as an append-only, SQLite-trigger-protected audit ledger recording both `COMPLETED` and `UNDONE` events across repeated complete/undo/re-complete cycles.
- **Carry-Over Destination Policies (`domain/engines/CarryOverEngine.kt`)**: `DefaultCarryOverEngine` resolves per-task `CarryOverOverride` eligibility orthogonally from destination routing (`UserSettings.globalCarryOverDestinationPolicy` and `TaskTemplate.carryOverDestinationOverride`), routing unfinished occurrences either to `NEXT_DAY` (`sourceDate.plusDays(1)`) or `NEXT_AVAILABLE_DAY` (`RecurrenceEngine.findNextEligibleDate` with one-time `NONE` fallback to `sourceDate.plusDays(1)` and safe deferral if no future eligible date exists).
- See `docs/TASK_EXECUTION.md` for complete Milestone 4 details.

## 6. Android Platform Constraints & Free Alternatives

- **Automatic Google Drive Backups (Planned for Milestone 7)**:
  - Android's Storage Access Framework (SAF) `ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT` grants user-selected file access cleanly for manual Drive or local exports, but Android does not guarantee indefinite silent background uploads to arbitrary Drive folders via SAF alone.
  - For Milestone 7, manual backups use SAF (`ActivityResultContracts.CreateDocument` / `OpenDocument`), automatic local daily backups (retaining the latest 7 files) use `WorkManager` in app-managed/SAF-persisted storage, and automatic Google Drive backups require explicit Google OAuth (`drive.appdata` or `drive.file` scope) with user consent and WorkManager retry/failure notifications.
- **Exact Reminders (Planned for Milestone 6)**:
  - Android 12+ restricts `SCHEDULE_EXACT_ALARM` / `POST_NOTIFICATIONS` (Android 13+). Milestone 6 will request runtime notification permissions gracefully and fall back to inexact/WorkManager scheduling if exact alarm permission is denied.
