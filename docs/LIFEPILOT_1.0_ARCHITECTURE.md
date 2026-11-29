# LifePilot 1.0 — Final Architecture & Delivery Plan

## Product contract
- Free, offline-first native Android application; no mandatory account, cloud, paid API, subscription or ads in MVP.
- Kotlin, Jetpack Compose, MVVM, Room, DataStore, WorkManager and Android NotificationManager.
- Bengali and English; light and dark themes; API 24+ baseline.
- Preserve user data across upgrades. Never use destructive Room migrations in production.

## Architecture
- Presentation: single Activity, Compose navigation, feature screens and reusable design-system components.
- State: ViewModels expose StateFlow; UI sends explicit events and does not access DAOs directly.
- Domain: use cases for task lifecycle, goal progress, recurrence, reminders, habit logs, focus sessions, reports and backup.
- Data: repository interfaces and implementations; Room is the source of truth for structured data; DataStore stores preferences.
- Platform: WorkManager for inexact reminders, NotificationManager for channels/actions, Android document picker for backup.
- Keep feature dependencies one-way: UI -> ViewModel -> domain -> repository -> Room/DataStore/platform adapters.

## Proposed package structure
```text
com.digitalbd.lifepilot/
  app/                 Application, Activity, app-level wiring
  core/
    database/          Room database, migrations, converters
    datastore/         user preferences
    designsystem/      colors, typography, reusable components
    navigation/        routes and navigation host
    notifications/     channels, permission helper, workers
    backup/            versioned export/import
    common/            date/time and formatting helpers
  data/
    local/entity/      Room entities
    local/dao/         DAOs
    repository/        repository implementations
  domain/              models, repository contracts, use cases
  feature/
    dashboard/ profile/ planner/ tasks/ goals/ habits/
    focus/ journal/ reports/ settings/
```

## Database schema target
| Entity | Responsibility |
|---|---|
| UserProfile | Personal profile and daily targets |
| Goals | Long/short-term goals and progress |
| Milestones | Measurable steps belonging to a goal |
| Tasks | Tasks, priority, due/scheduled date, completion, recurrence |
| PlannerItems | Calendar blocks and appointments |
| Routines | Reusable daily/weekly routines |
| Reminders | Trigger, offset, recurrence, enabled and snooze state |
| Habits | Habit definition, frequency and target |
| HabitLogs | Per-day progress; unique habit/date pair |
| JournalEntries | Notes, mood and tags |
| FocusSessions | Planned/actual focus time and optional task link |
| DailyReviews | Daily reflection and summary |
| AppSettings | Language, theme and preferences |

Current Room database has eight entities: tasks, goals, planner items, habits, habit logs, journal entries, focus sessions and profile. Add missing entities with explicit versioned migrations. Store instants as epoch milliseconds and use local date keys for day-based logs/reviews. Add indices and foreign keys deliberately. Export files must carry a schema version and be validated before import.

## Navigation plan
Five primary destinations:
1. আজ — date-scoped dashboard, today's tasks, next planner item, habit summary and focus shortcut.
2. পরিকল্পনা — day/week/month calendar, events, task scheduling and reminders.
3. কাজ — task list, filters, priority, completion, due dates and recurrence.
4. লক্ষ্য — goals, milestones, progress and linked tasks.
5. আরও — habits, focus timer, journal, reports, profile, settings and backup.

All visible controls must work. Include empty, loading, validation, permission-denied and error states. Dashboard metrics must be date-scoped; do not label all tasks as today's tasks. Use resource-backed strings for both languages.

## Reminder contract
- Request POST_NOTIFICATIONS on Android 13+ with a clear explanation and a settings recovery path.
- WorkManager reminders are inexact. Doze, battery optimization and OEM policies may delay delivery; do not promise exact-to-the-minute alarms.
- Persist reminder definitions in Room and treat WorkManager jobs as rebuildable scheduled work.
- Reschedule after edits; cancel after deletion/completion/disable; reconcile after reboot/app update.
- Support one-time and recurring reminders, advance offsets, snooze and mark-done actions.
- Use a dedicated monochrome notification small icon, not multicolor launcher artwork.

## 21-day delivery sequence
| Days | Scope | Acceptance gate |
|---|---|---|
| 1–2 | Architecture cleanup, migrations, theme, localization, branding | Clean build; existing data retained |
| 3–4 | Profile, settings and DataStore | Preferences persist after restart |
| 5–7 | Full task management | CRUD, filters, validation and recurrence tests |
| 8–10 | Planner and calendar | Day/week/month boundaries and edit tests |
| 11–12 | Reminders and notification actions | Permission, delay, cancel, reschedule and reboot tests |
| 13–14 | Goals and milestones | Progress and links verified |
| 15–16 | Habit tracker | Date uniqueness and streak tests |
| 17 | Focus timer | Pause/resume/finish and lifecycle tests |
| 18 | Journal | CRUD, search and persistence |
| 19 | Reports and daily reviews | Aggregates match source records |
| 20 | Backup/export/import and accessibility | Round-trip restore test |
| 21 | Regression, performance and release | CI build and device acceptance |

## Risks and mitigations
- Room changes: versioned migrations and migration tests; no destructive fallback.
- Reminder variance: communicate WorkManager limits and reconcile jobs from Room.
- Permission denial: graceful state and settings shortcut.
- Time zones/day boundaries: store instants consistently; use local date keys for habit and review records.
- Backup corruption: schema version, validation, staging and explicit replacement confirmation.
- Low-end devices: avoid heavy animations; test on Android 12 and low-memory profile.
- Signing: keep keystore/password only in GitHub Actions secrets; never commit them.

## Test and release strategy
- Unit tests: date math, recurrence, goal progress, habit streaks, report aggregation, validation and backup parsing.
- Room tests: CRUD, uniqueness, foreign keys and every migration path.
- WorkManager tests: enqueue, replace, cancel, completed-item suppression and reschedule.
- UI tests: navigation, form validation, empty states, accessibility and core flows.
- Manual Android 12 acceptance: install/update, persistence after force-close, notifications, reboot, themes, languages and backup restore.
- CI should run lint and tests before APK assembly; verify release signature and upload debug/release artifacts.

## Verified baseline at plan creation
- Existing Compose UI supports dashboard, task CRUD/completion, goal create/progress/delete and a planner list/create flow.
- Existing Room database has eight entities; profile, habits, journal and focus data models exist but their complete user-facing workflows are not yet finished.
- A signed release APK was previously built and installed on the user's Android 12 phone.
- Launcher/splash vector resources and a WorkManager reminder worker/scheduler are present in the repository, but the complete reminder lifecycle still needs tests.
- Remaining work includes full navigation, missing entities, recurring routines, complete notification lifecycle, bilingual resources, reports, backup/import, automated tests and regression.

**Completion rule:** a feature is complete only after implementation, successful build, relevant automated tests and device verification. The 21-day sequence is a plan, not a claim of completion.