# TaskOS Core Data Models

All domain models reside in `com.example.domain.models` as pure Kotlin data classes and enums with zero Android or Room dependencies. Room entities (`com.example.data.local.entity`) map cleanly via `EntityMappers.kt`.

## 1. Core Domain Models

- **`Category` & `Section`**: Organize tasks into subjects (`color`, `icon`, `archivedAt`) and ordered sub-sections (`sortOrder`).
- **`CategoryScoringConfig`**: Optional per-category scoring overrides (`ScoringConfiguration`).
- **`MeasurementUnit`**: Built-in (`Litre`, `Kilometre`, `Page`, `Minute`, `Repetition`, `Glass`) and custom user-created units (`YES_NO` or `QUANTITY`).
- **`TaskTemplate`**: Reusable task definition separating recurrence, scheduled local time window (`scheduledStartTime`, `scheduledEndTime`, `timezoneId`), priority, measurement target/policy, carry-over eligibility (`carryOverOverride: CarryOverOverride`), carry-over destination override (`carryOverDestinationOverride: CarryOverDestinationOverride`, added in schema v4), custom scoring override, and optional `customReminderPreferences` (added in schema v2) from generated occurrences.
  - *Overnight Schedule Support*: When `scheduledEndTime < scheduledStartTime` (e.g., `22:00` to `06:00`), the template represents an overnight window resolved in `timezoneId` when generating `TaskOccurrence.scheduledStartAt` / `scheduledEndAt` epoch timestamps.
- **`TaskOccurrence`**: Concrete scheduled or carried-over instance on a local `scheduledDate` (`YYYY-MM-DD`) with immutable template snapshots (`templateTitleSnapshot`, measurement/policy snapshots), execution timestamps (`actualStartedAt`, `completedAt`, `carryOverExpiresAt`), cumulative `measurementValue`, and `OccurrenceStatus` (`PENDING`, `IN_PROGRESS`, `COMPLETED`, `PARTIAL`, `MISSED`, `SKIPPED`, `CARRIED_OVER`, and `CANCELLED`).
- **`TaskCompletion`**: Active one-to-one completion projection linked to an occurrence (`occurrenceId` unique) capturing `CompletionStatus` (`COMPLETED_ON_TIME`, `COMPLETED_LATE`, `COMPLETED_SAME_DAY`, `PARTIAL`, `MISSED`) and `CompletionSource`. When a `PROPORTIONAL` quantity task is completed below target, `CompletionStatus.PARTIAL` is recorded; `UndoTaskCompletionUseCase` removes the active 1:1 `TaskCompletion` projection row while appending an immutable `UNDONE` record to `TaskCompletionEvent` and preserving `TaskProgressLog` entries.
- **`TaskCompletionEvent`** (added in schema v4): Immutable append-only completion history record (`id`, `occurrenceId`, `completionId`, `eventType: CompletionEventType` (`COMPLETED` / `UNDONE`), `completionStatus`, `measurementValue`, `completionSource`, `recordedAt`, `idempotencyKey`, `createdAt`) preserving the full chronological history across multiple complete/undo/re-complete cycles.
- **`TaskProgressLog`** (added in schema v3): Granular timestamped progress entry (`id`, `occurrenceId`, `measurementValue`, `loggedAt`, `createdAt`) appended on each quantity progress update.
- **`PointTransaction`**: Immutable ledger entry (`idempotencyKey`, `transactionType`, `points`, `reason`, `occurrenceId`).
- **`UserSettings`**: Singleton preference record for theme (`ThemeMode`), default timezone, global carry-over settings (`globalCarryOverEnabled`, `globalCarryOverExpirationHours`, `globalCarryOverDestinationPolicy: CarryOverDestinationPolicy` added in schema v4), default scoring rules, reminder defaults, and manual/automatic backup settings.

## 2. Supporting Models (Section 4H Decisions)

| Model | Separate Table? | Rationale |
| :--- | :--- | :--- |
| `RecurrenceConfiguration` | **Embedded JSON column** on `TaskTemplate` | Strictly 1:1 with a template; avoids extra joins on every template query while preserving structured fields (`interval`, `daysOfWeek`, `dayOfMonth`, `lastDayOfMonth`, `monthOfYear`, `startDate`, `endDate`, `maxOccurrences`, `MonthlyMissingDayPolicy`, `YearlyLeapDayPolicy`) via backward-compatible JSON in `TaskOsConverters`. |
| `CategoryScoringConfig` | **Yes** (`category_scoring_configs`) | Optional override; keeps `categories` table minimal when categories use default scoring. |
| `StreakRecord` | **Yes** (`streak_records`) | Required for independent task, category, and overall occurrence-based streak tracking (`scopeType` + `scopeId`). |
| `RankProgress` | **Yes** (`rank_progress`) | Required for task, category, and overall point totals and rank progression. |
| `Achievement` | **Yes** (`achievements`) | Tracks achievement definitions, progress counters, and unlock timestamps. |
| `BackupMetadata` | **Yes** (`backup_metadata`) | Stores backup timestamps, sizes, format versions, checksums, encryption flags, retention tracking, and failure diagnostics. |
