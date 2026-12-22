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
  - AndroidX Lifecycle `lifecycle-viewmodel-compose` & `lifecycle-runtime-compose` `2.11.1`
  - **Metro DI** `1.6.1` (`dev.zacsweers.metro` + `metrox-viewmodel-compose`) — compile-time KMP dependency injection
  - **SQLDelight** `2.4.1` (`app.cash.sqldelight` + `coroutines-extensions`) — local SQLite persistence (`AndroidSqliteDriver` on Android, `NativeSqliteDriver` on iOS, `JdbcSqliteDriver` in `androidHostTest`)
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

## 4. Target Architecture (MAD / MVVM for KMP)

Use standard **Modern Android Development (MAD) / MVVM** adapted cleanly for KMP inside `:shared`, with **Dependency Inversion** between layers:

**Dependency direction**: `ui -> domain <- data`

- `ui` depends on `domain` (models, use cases / repository interfaces).
- `data` depends on `domain` (implements repository interfaces and maps DB rows to domain models).
- `domain` has **zero** dependencies on `ui`, `data`, Compose, Android SDK, iOS UIKit, or SQLDelight.

```text
shared/src/commonMain/kotlin/ru/tguproj/rhythm/
├── domain/
│   ├── model/        # Task, TaskList, TaskFilter, TaskSort, PlannerTab, AppPreferences
│   ├── repository/   # Interfaces: TaskRepository, TaskListRepository, PreferencesRepository
│   └── usecase/      # Focused business rules when logic spans models/repos (SaveTask, ObserveVisibleTasks, DeleteTask, ...)
├── data/
│   ├── local/        # Local data sources & SQLDelight driver/queries wrapper (expect/actual SqlDriver in androidMain/iosMain)
│   ├── mapper/       # Storage entities <-> domain models
│   └── repository/   # Implementations of domain repositories
├── ui/
│   ├── theme/        # Material 3 light/dark schemes, typography, shapes, brand tokens
│   ├── components/   # Stateless reusable composables (VistaHeader, WeekStrip, TaskCard, TaskEditorDialog, ListsDialog)
│   └── planner/      # PlannerUiState, PlannerEvent (one-shot), PlannerViewModel, PlannerScreen
└── di/               # Dependency graph wiring (designed for Metro DI; lightweight manual wiring until Metro is added)
```

### Architectural Guidelines

1. **Idiomatic MVVM (not over-engineered)**:
   - Use `androidx.lifecycle.ViewModel` in `commonMain`, exposing `StateFlow<UiState>` collected via `collectAsStateWithLifecycle()`.
   - Keep UI state immutable (`data class`). Handle user actions via clear ViewModel methods (no unnecessary boilerplate).
   - Emit one-shot UI events (e.g., `"Задача удалена"` Undo Snackbar) through a `Channel` / `Flow` observed once in UI.
2. **Don't create pass-through UseCases blindly**:
   - Create use cases in `domain/usecase/` where real business rules, validation, filtering/sorting, or multi-step coordination live (e.g., `SaveTaskUseCase`, `ObserveVisibleTasksUseCase`, `DeleteTaskUseCase`). Simple CRUD lookups can call repository interfaces directly from ViewModel when no business logic exists.
3. **Metro DI & SQLDelight conventions**:
   - Use `@Inject` constructor injection, `@ContributesBinding(AppScope::class)` for repository implementations, and `@SingleIn(AppScope::class)` for app-scoped singletons in `AppGraph` (`ru.tguproj.rhythm.di.AppGraph`).
   - Contribute ViewModels into `ViewModelGraph` (via `RhythmViewModelFactory` + `@ContributesIntoMap` / `@ViewModelKey`) and resolve them in Compose with `metroViewModel()` via `LocalMetroViewModelFactory`.
   - Keep SQLDelight schema & queries in `shared/src/commonMain/sqldelight/ru/tguproj/rhythm/data/local/db/RhythmDatabase.sq`, with foreign key constraints enabled on both Android and iOS drivers (`DatabaseDriverFactory`).
   - Expose reactive reads from repositories as `Flow` (`asFlow().mapToList(...)` / `mapToOneOrNull(...)` on `Dispatchers.IO`) and mutations as `suspend` functions.
4. **Minimal platform code (`androidMain` / `iosMain`)**:
   - Restrict `androidMain` and `iosMain` to platform entry points (`MainActivity`, `MainViewController`) and platform drivers/bindings (e.g., SQLDelight `SqlDriver`, key-value preferences, platform DI graph provider).
   - All shared logic and UI belong in `commonMain` using KMP-compatible libraries (`kotlinx.datetime`, `kotlinx.coroutines`, Compose Multiplatform).
5. **Clean Compose UI**:
   - No persistence or business rules inside `@Composable` functions.
   - Respect system bars and keyboard insets (`Scaffold`, `imePadding()`, `safeDrawingPadding()`). Center content with a sensible max width (`widthIn(max = 680.dp)`) for large screens.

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
