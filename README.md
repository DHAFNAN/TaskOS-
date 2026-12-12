# TaskOS

**TaskOS** is a native, offline-first, gamified personal productivity and task management Android application built with **Kotlin** and **Jetpack Compose**.

## Core Principles

- **100% Offline-First**: Runs locally on Android using Room + SQLite (introduced in Milestone 1) with zero mandatory cloud backend or paid services.
- **Data Integrity First**: Separates task templates from scheduled occurrences, records point transactions in an immutable ledger, and enforces transactional updates with duplicate prevention.
- **Clean Modular MVVM**: Pure Kotlin domain engines (`ScoringEngine`, `StreakEngine`, `RecurrenceEngine`, `CarryOverEngine`, `RankEngine`) isolated from Jetpack Compose UI and storage adapters.
- **Free & Open Architecture**: Uses native Android APIs (`WorkManager`, `AlarmManager`, Storage Access Framework) and zero-cost open-source libraries.

## Project Structure

```text
app/src/main/java/com/example/
├── core/
│   ├── backup/          # Backup format & retention contracts
│   ├── common/          # Dispatchers, TimeProvider, UiState
│   ├── database/        # Room database contract (M1)
│   ├── navigation/      # Navigation Compose routes & adaptive shell
│   ├── notifications/   # Reminder & notification channel contracts (M6)
│   └── theme/           # Material 3 colors, typography, shapes, spacing, components
├── data/
│   ├── backup/          # SAF & Drive storage contracts (M7)
│   ├── local/           # Room DAOs & local data sources (M1)
│   └── repository/      # Offline-first repository implementations
├── domain/
│   ├── engines/         # ScoringEngine, StreakEngine, RecurrenceEngine, CarryOverEngine, RankEngine
│   ├── models/          # Pure Kotlin domain models
│   └── usecases/        # Business use cases
└── features/
    ├── analytics/       # Productivity trends (M6)
    ├── archive/         # Archived tasks & categories with non-destructive restore (M2)
    ├── backup/          # Manual & scheduled backup/restore UI (M7)
    ├── calendar/        # Scheduled windows & timeline (M3)
    ├── categories/      # Category & optional section management + details (M2)
    ├── dashboard/       # Today hub backed by real Room occurrences & categories (M2)
    ├── rankings/        # Ranks, points ledger & achievements (M5)
    ├── settings/        # Theme, preferences & policies
    ├── streaks/         # Task, category & overall streaks (M5)
    └── tasks/           # Task list, search/filter/sort, TaskDetail & TaskEditor (M2-M4)
docs/
├── ARCHITECTURE.md
├── DATABASE.md
├── DATA_MODEL.md
├── MILESTONES.md
├── RECURRENCE_ENGINE.md
└── TASK_EXECUTION.md
```

## Milestone Status

- **M0 — Project Foundation & Architecture**: Complete
- **M1 — Local Database & Core Data Models**: Complete (schema v1 + immutable ledger triggers)
- **M2 — Task & Category Management**: Complete (schema v2, categories, optional sections, task CRUD, archive/restore, dashboard Room integration)
- **M3 — Recurrence & Scheduling Engine**: Complete (deterministic `java.time` `RecurrenceEngine`, DST/timezone & overnight windows, 30-day rolling horizon, duplicate prevention, safe future reconciliation, TaskEditor recurrence UI & live preview)
- **M4 — Completion, Measurement & Carry-Over Engine**: Implemented (schema v4, `task_progress_logs`, immutable `task_completion_events` history ledger, Yes/No & quantitative execution, Strict/Proportional policies, safe undo, `DefaultCarryOverEngine` with `NEXT_DAY` / `NEXT_AVAILABLE_DAY` destination policies and global/per-task overrides)
- **M5–M8**: Planned incrementally (see `docs/MILESTONES.md`).

## Build & Verification

```bash
./gradlew assembleDebug
./gradlew :app:testDebugUnitTest
```
