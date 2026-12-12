# TaskOS Development Milestones

| Milestone | Scope | Status |
| :--- | :--- | :--- |
| **M0** | Project foundation, Kotlin/Compose setup, modular packages, Navigation Compose, Material 3 Light/Dark design system, custom icon, docs, GitHub CI | **Complete** |
| **M1** | Room + SQLite database, core entities (templates, occurrences, categories, ledger, streaks, ranks, measurements, settings), DAOs, repositories, DI, migrations | **Complete** |
| **M2** | Task & category CRUD, optional sections, priorities, archive/restore, descriptions, search/filter/sort, Dashboard Room integration | **Complete** |
| **M3** | Recurrence & scheduling engine (`NONE`/`DAILY`/`WEEKLY`/`MONTHLY`/`YEARLY`), `java.time` DST/timezone & overnight handling, 30-day rolling horizon, duplicate prevention, safe future reconciliation, `TaskEditor` recurrence UI & preview | **Complete** |
| **M4** | Measurement system (Yes/No, quantitative, custom units, strict/proportional), `task_progress_logs` (v3), immutable `task_completion_events` ledger (v4), execution/undo workflow, global & per-task carry-over engine with `NEXT_DAY` and `NEXT_AVAILABLE_DAY` destination policies | **Implemented (Pending Approval)** |
| **M5** | Hybrid scoring engine, immutable points ledger, occurrence-based streaks, ranks & achievements | Planned |
| **M6** | Android notifications, exact/fallback reminders, dashboard KPIs & daily/weekly/monthly/yearly analytics | Planned |
| **M7** | Manual & WorkManager automatic local/Drive backup, versioned format, optional encryption, integrity validation, safe restore | Planned |
| **M8** | Comprehensive unit/Robolectric test suite, performance optimization, release APK hardening | Planned |
