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
    ├── backup/          # Manual & scheduled backup/restore UI (M7)
    ├── calendar/        # Scheduled windows & timeline (M3)
    ├── categories/      # Categories & sections (M2)
    ├── dashboard/       # Today hub & quick overview
    ├── rankings/        # Ranks, points ledger & achievements (M5)
    ├── settings/        # Theme, preferences & policies
    ├── streaks/         # Task, category & overall streaks (M5)
    └── tasks/           # Task templates, occurrences & measurements (M2-M4)
docs/
├── ARCHITECTURE.md
└── MILESTONES.md
```

## Milestone Status

- **M0 — Project Foundation & Architecture**: Complete (awaiting review)
- **M1–M8**: Planned incrementally (see `docs/MILESTONES.md`).

## Build & Verification

```bash
./gradlew assembleDebug
./gradlew :app:testDebugUnitTest
```
