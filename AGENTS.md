# AGENTS.md — Rhythm (Ритм)

## 1. Project Overview

**Rhythm (Ритм)** is an offline-first personal task planner built with **Kotlin Multiplatform (KMP)** and **Compose Multiplatform (Material 3)** targeting **Android and iOS only** (no Desktop/JVM or Web targets).

- **Repository root**: `Rhythm`
- **Base package**: `ru.tguproj.rhythm`
- **Modules** (standard KMP template layout):
  - `:shared` — KMP library (`commonMain`, `androidMain`, `iosMain`, `commonTest`, `androidHostTest`, `iosTest`), namespace `ru.tguproj.rhythm.shared`, static iOS framework `Shared`.
  - `:androidApp` — Android application host (`MainActivity`), `applicationId = "ru.tguproj.rhythm"`.
  - `iosApp/` — Xcode/SwiftUI host wrapping `MainViewController()`.
- **Current stack** (see `gradle/libs.versions.toml`):
  - Kotlin `2.5.0`, AGP `9.3.1`, Compose Multiplatform `1.13.0`, Material 3 `1.13.0`
  - **Decompose** `3.7.0` (`decompose` + `extensions-compose`) & **Essenty** `2.7.1` (`lifecycle-coroutines`) — KMP navigation (`ChildStack`, `ChildSlot`) and lifecycle-scoped screen components
  - **Metro DI** `1.6.1` (`dev.zacsweers.metro`) — compile-time KMP dependency injection (`@DependencyGraph`, `@ContributesBinding`, `@AssistedInject`, `@AssistedFactory`)
  - **SQLDelight** `2.4.1` (`app.cash.sqldelight` + `coroutines-extensions`) — local SQLite persistence for lists & tasks (`AndroidSqliteDriver` on Android, `NativeSqliteDriver` on iOS, `JdbcSqliteDriver` in `androidHostTest`)
  - **DataStore Preferences** `1.3.0` (`androidx.datastore:datastore-preferences-core`) — local key-value persistence for `AppPreferences` (`activeListId`, `isDarkTheme`) on Android and iOS
  - `kotlinx-coroutines` `1.11.0`, `kotlinx-datetime` `0.9.0`, `kotlinx-serialization` `1.11.0`
  - Android `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`, JVM target `11`
- **Scope**: Local-only persistence per device. No cloud sync or system notifications unless explicitly requested later.

---

## 2. Read-Only Reference Prototype (`Rhythm-Dirty`)

The sibling workspace `Rhythm-Dirty` (`/Users/re7gog/Temp/Rhythm-Dirty`) is a rough visual/product prototype ("Ритм 2.0", old package `ru.yanis.rhythm`).

- **STRICTLY READ-ONLY**: Never create, edit, delete, or format any files in `Rhythm-Dirty`.
- **What to take from it**:
  - **Visual design / UI look & feel**: screens, layout hierarchy, Russian UI copy, color palette, `Vista` illustrated sunset header, week strip, task rows, editor & lists dialogs.
  - **Core domain concepts & data shapes**: the basic entities (`TaskList`/`Group`, `Task`, active list, dark theme flag) and business rules are a good baseline.
- **What NOT to take from it**:
  - Do **not** copy its architecture, single-state god class (`State`), monolithic composables, inline persistence in UI, Desktop target, or `SharedPreferences` JSON blob storage.

---

## 3. Product Specification & Domain Models

### Core Models (baseline aligned with prototype)

- **`TaskList`** (list/folder, called `Group` in prototype):
  - `id: String`, `title: String`, `createdAt: Long` (or `Instant`)
  - Default list `"Мои задачи"` exists on first launch; one list is always active.
- **`Task`**:
  - `id: String`, `listId: String`, `parentTaskId: String?`
  - `title: String` (non-blank, trimmed), `note: String`
  - `isCompleted: Boolean`, `isStarred: Boolean`
  - `dueDate: LocalDate?` (or ISO-8601 date string mapped at data boundary), `order: Int`
  - `createdAt`, `updatedAt`
- **User preferences**: `activeListId: String`, `isDarkTheme: Boolean`.

### Domain Invariants

1. **Max subtask depth = 1**: `parentTaskId`, when non-null, must reference an existing root task (`parentTaskId == null`) in the **same** `listId`. Subtasks cannot have children.
2. **Task validation**: `title` must be non-blank (trimmed on save) and `listId` must reference an existing `TaskList`.
3. **Cascade delete + Undo**: Deleting a parent task also deletes its subtasks and offers an immediate Snackbar action (`"Вернуть"`) to restore the deleted task/branch (restoring a subtask only if its parent still exists).
4. **Active filter & completed parents**: Under `"Активные"`, incomplete subtasks whose parent is completed are hidden.
5. **Hierarchy display**: Visible subtasks render directly under their visible parent; if a subtask matches a filter/search while its parent does not, display the parent's title as context above the subtask.
6. **Context-aware task creation**:
   - **Задачи**: creates task in the active list.
   - **Календарь**: pre-fills `dueDate` with the selected calendar date.
   - **Важные**: pre-sets `isStarred = true`.
   - If a newly created task no longer matches the current tab (e.g., date changed on Calendar, or star removed on Important), navigate to its list on **Задачи**.

### UI & Visual Reference

- **Bottom bar (3 tabs) + FAB (`+`)**: **Задачи** (active list; re-tapping active tab or folder/logo opens lists switcher/creator), **Календарь** (tasks across all lists by date + 7-day `Пн–Вс` week strip + prev/next week + `"Сегодня"`), **Важные** (starred tasks across all lists).
- **Vista header** (hidden during search): illustrated sunset/mountain canvas card with current weekday/date, title (active list / date / `"Важные"`), completion counter, and animated progress bar.
- **Filter, sort & search**: filters `"Все"` / `"Активные"` / `"Выполненные"`; sort `"По умолчанию"` (incomplete first, starred first, order) / `"По сроку"` / `"По важности"` / `"По названию"`; case-insensitive search across `title` and `note` within the active tab.
- **Task editor**: `title`, `note`, `dueDate` (DatePicker + `"Сегодня"` / `"Завтра"` + clear), `isStarred`, `"＋ Подзадача"` for existing root tasks, delete with confirmation dialog.
- **Theme & Brand Colors**: persisted light/dark toggle; Iris `#6454DE` (light primary) / `#BDB1FF` (dark primary), Gold `#FFB634` (star), Mint `#35A784` (completed check).

---

## 4. Target Architecture (KMP Layered Architecture + Decompose)

Use a clean layered KMP architecture inside `:shared` with **Dependency Inversion** (`ui -> domain <- data`) and **Decompose** components as screen/navigation state holders (no duplicate AndroidX `ViewModel` layer):

**Dependency direction**: `ui -> domain <- data`

- `ui` depends on `domain` (models, use cases, repository interfaces).
- `data` depends on `domain` (implements repository interfaces and maps SQLDelight rows to domain models).
- `domain` has **zero** dependencies on `ui`, `data`, Compose, Decompose, Android SDK, iOS UIKit, or SQLDelight.

```text
shared/src/commonMain/kotlin/ru/tguproj/rhythm/
├── domain/
│   ├── model/        # Task, TaskList, TaskItem, PlannerTab, TaskFilter, TaskSort, AppPreferences, DeletedTaskBranch
│   ├── repository/   # Interfaces: TaskRepository, TaskListRepository, PreferencesRepository
│   └── usecase/      # Focused business rules (EnsureDefaultList, CreateTaskList, SaveTask, DeleteTask, RestoreTasks, FilterAndSortTasks)
├── data/
│   ├── local/        # DatabaseDriverFactory, PreferencesDataStoreFactory (expect/actual platform factories), CoroutineDispatchers, RhythmDatabase.sq
│   ├── mapper/       # SQLDelight rows <-> domain models
│   ├── repository/   # SqlDelightTaskRepository, SqlDelightTaskListRepository, DataStorePreferencesRepository
│   └── system/       # SystemTimeProvider, UuidIdGenerator
├── ui/
│   ├── common/       # TaskFeedContract, TaskFeedPrototype, RussianDateFormatter
│   ├── root/         # RootComponent (ChildStack for tabs + ChildSlot for Editor/Lists), RootScreen
│   ├── tasks/        # TasksComponent, TasksScreen
│   ├── calendar/     # CalendarComponent, CalendarScreen
│   ├── important/    # ImportantComponent, ImportantScreen
│   ├── editor/       # TaskEditorComponent, TaskEditorDialog
│   └── lists/        # TaskListsComponent, TaskListsDialog
└── di/               # AppGraph (Metro DI), AndroidAppGraph, IosAppGraph
```

### Architectural Guidelines

1. **Pure Decompose components as state holders**:
   - Screen & navigation state lives in Decompose components (`ComponentContext` + Essenty `coroutineScope(dispatchers.mainImmediate + SupervisorJob())`), exposing immutable `StateFlow<UiState>` collected via `collectAsState()`.
   - Navigation uses `ChildStack` (`bringToFront`) for the 3 main tabs (`Tasks`, `Calendar`, `Important`) and `ChildSlot` for modal overlays (`TaskEditorComponent`, `TaskListsComponent`), with `handleBackButton = true`.
   - One-shot UI events (e.g., `"Задача удалена"` Undo Snackbar) flow through `Channel` / `Flow` observed in `RootScreen`.
2. **Don't create pass-through UseCases blindly**:
   - Keep `domain/usecase/` focused on real business rules, validation, filtering/sorting, or multi-step coordination. Simple reactive reads or single-flag updates can call repository interfaces directly from components.
3. **Metro DI & SQLDelight conventions**:
   - Use `@Inject` constructor injection, `@ContributesBinding(AppScope::class)` for repository/system implementations, `@SingleIn(AppScope::class)` for app-scoped singletons in `AppGraph`, and `@AssistedInject` + `@AssistedFactory` for Decompose components (passing `ComponentContext` and navigation callbacks at runtime).
   - Keep SQLDelight schema & queries in `shared/src/commonMain/sqldelight/ru/tguproj/rhythm/data/local/db/RhythmDatabase.sq`, with foreign key constraints enabled on Android, iOS, and test drivers.
   - **No database migrations before release**: Until the app is released to production, do **not** create SQLDelight `.sqm` migration files — update `RhythmDatabase.sq` directly (schema version 1).
   - Expose reactive reads from repositories as `Flow` (`asFlow().mapToList(...)` / `mapToOneOrNull(...)` on `dispatchers.io`) and mutations as `suspend` functions.
4. **Minimal platform code (`androidMain` / `iosMain`)**:
   - Restrict `androidMain` and `iosMain` to platform entry points (`MainActivity` with `retainedComponent`, `MainViewController` with `DefaultComponentContext(ApplicationLifecycle())`) and platform bindings (`AndroidDatabaseDriverFactory` / `IosDatabaseDriverFactory`, `platformIoDispatcher`, `createAppGraph`).
   - All shared logic and UI belong in `commonMain` using KMP-compatible libraries (`kotlinx.datetime`, `kotlinx.coroutines`, Decompose, Compose Multiplatform).
5. **Clean Compose UI**:
   - No persistence or business rules inside `@Composable` functions.
   - Respect system bars and keyboard insets (`Scaffold`, `imePadding()`, `safeDrawingPadding()`). Center content with a sensible max width (`widthIn(max = 680.dp)`) for large screens.
6. **Zero-Warning & Current-Stack Conventions (avoid recurring deprecations/pitfalls)**:
   - Keep builds free of Kotlin/Android/iOS compiler warnings and do **not** use deprecated APIs or `@Suppress("DEPRECATION")` workarounds.
   - **`kotlinx-datetime 0.9.0` + Kotlin `2.5.0`**:
     - Use `kotlin.time.Clock` and `kotlin.time.Instant` (not deprecated/removed `kotlinx.datetime` equivalents).
     - Use `TimeZoneContext.System.currentTimeZone()` (not deprecated `TimeZone.currentSystemDefault()`).
     - When calling `LocalDateTime.toInstant(timeZone, ...)` with a variable `TimeZone`, always pass an explicit `TransitionHandler` (e.g., `TransitionHandler.USE_OFFSET_BEFORE`). Only `FixedOffsetTimeZone` (such as `TimeZone.UTC`) has a non-deprecated single-argument `toInstant` overload.
     - Use `LocalDate.day` and `LocalDate.month.number` (not deprecated `dayOfMonth` / `monthNumber`).
   - **Android (`minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`)**:
     - Use AndroidX compat APIs (`NotificationCompat`, `NotificationManagerCompat`, `ContextCompat`) instead of raw deprecated framework notification builders/priorities.
     - Do not leave unused `runCatching { ... }` return values (triggers Kotlin unused-return-value warnings); use explicit `try/catch` for fire-and-forget platform calls.
   - **Robolectric / `androidHostTest`**:
     - Register `Class.forName("org.sqlite.JDBC")` before opening `JdbcSqliteDriver` inside Robolectric's `SandboxClassLoader`.
     - Use `ShadowAlarmManager.setCanScheduleExactAlarms(...)` (static) and `ScheduledAlarm.triggerAtMs` (not deprecated `triggerAtTime`).
   - **iOS Framework**:
     - Keep `binaryOption("bundleId", "ru.tguproj.rhythm.shared")` set on iOS framework binaries in `shared/build.gradle.kts`.

---

## 5. Mandatory Code Search Policy (`ast-index`)

**`ast-index` is mandatory as the primary code search and navigation tool in this repository.**

Enforced automatically by `.agents/hooks.json`:
- `PreToolUse` blocks standalone `grep`, `egrep`, `fgrep`, `rg`, `ag`, `ack`, `git grep`, `find`, `grep_search`, and `find_by_name`.
- `PostToolUse` runs `ast-index update` after `edit_file` / `write_file`.
- `SessionStart` ensures the index is initialized and up to date.

### Preferred Commands

- Intent / natural-language exploration: `ast-index explore "<query>"`
- Universal search: `ast-index search "<name>" [--with-content]`
- Symbols & classes: `ast-index symbol "<Name>" --with-content` / `ast-index class "<Name>"`
- Files: `ast-index file "<pattern>"`
- Usages / refs / implementations: `ast-index usages "<Name>"` / `ast-index refs "<Name>"` / `ast-index implementations "<Type>"`
- File outline before reading: `ast-index outline "<path>"`
- Project overview: `ast-index map` / `ast-index conventions`

### Allowed Fallback

Use `rg`/`grep`/`find` **only** when `ast-index` returns empty results, or when searching for regex patterns, string literals inside code, or comment text. In those cases only, append `# ast-index-fallback` at the end of the `run_command` line. Never use it on a first lookup.

---

## 6. Build & Test Commands

> **No Emulators or Devices**: Agents must **never** start, boot, install apps onto, or run instrumented tests on Android emulators, iOS Simulator UI, or physical devices (`emulator`, `adb`, `connectedAndroidTest`, `androidDeviceTest`, `xcrun simctl boot`, `Simulator.app`). Running and visually verifying the app on emulators or devices is strictly the human developer's responsibility.

Run from `/Users/re7gog/AndroidStudioProjects/Rhythm`:

- **Build Android debug APK**: `./gradlew :androidApp:assembleDebug`
- **Run shared unit tests (Android host / `commonTest`)**: `./gradlew :shared:testAndroidHostTest`
- **Link iOS framework (compile check, macOS)**: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`
- **Check index stats**: `ast-index stats`

### Testing Expectations

Cover domain invariants and ViewModel behavior in `shared/src/commonTest/kotlin/ru/tguproj/rhythm/`:
- Validation (blank titles, missing list, subtask depth > 1, cross-list parent).
- Active filter hiding incomplete subtasks of a completed parent.
- Cascade delete of parent + subtasks and Undo restore guard.
- Tab filtering (Tasks / Calendar / Important), search on `title` + `note`, and all 4 sort modes.
- Deterministic clock/ID injection and fake repositories (never rely on real wall-clock time or `Random` in unit tests).
