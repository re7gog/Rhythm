# Rhythm (Ритм)

Личный офлайн-планировщик задач на **Kotlin Multiplatform (KMP)** и **Compose Multiplatform (Material 3)** для **Android** и **iOS**.

Все данные хранятся локально на устройстве — без облачной синхронизации и серверной части.

---

## Возможности

- **Списки задач**: переключение между списками, создание новых списков, базовый список «Мои задачи».
- **Задачи и подзадачи**: название, заметка, срок выполнения, отметка важности и выполнения; поддержка подзадач (до 1 уровня вложенности) с каскадным удалением и быстрым восстановлением («Вернуть»).
- **Три раздела навигации**:
  - **Задачи** — активный список задач.
  - **Календарь** — задачи со всех списков по дате, с недельной лентой (`Пн–Вс`) и переходом на «Сегодня».
  - **Важные** — отмеченные звёздочкой задачи со всех списков.
- **Фильтрация, сортировка и поиск**: фильтры «Все» / «Активные» / «Выполненные», 4 режима сортировки, поиск по названию и заметке внутри текущей вкладки.
- **Интерфейс**: иллюстративная шапка `Vista` с прогрессом выполнения, светлая и тёмная темы с сохранением выбора.

---

## Стек и архитектура

### Целевые платформы
- **Android** (`minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`)
- **iOS** (`iosArm64`, `iosSimulatorArm64`)

### Технологии
- **Kotlin** `2.5.0`, **Kotlin Multiplatform**
- **Compose Multiplatform** `1.13.0` + **Material 3** `1.13.0`
- **Decompose** `3.7.0` + **Essenty** `2.7.1` — навигация (`ChildStack`, `ChildSlot`) и lifecycle-компоненты экранов
- **Metro DI** `1.6.1` (`dev.zacsweers.metro`) — compile-time DI (`@DependencyGraph`, `@ContributesBinding`, `@AssistedFactory`)
- **SQLDelight** `2.4.1` (`runtime`, `coroutines-extensions`, `android-driver`, `native-driver`) — локальная SQLite-база для списков и задач на Android и iOS
- **DataStore Preferences** `1.3.0` (`androidx.datastore:datastore-preferences-core`) — локальное хранение настроек (`activeListId`, `isDarkTheme`) на Android и iOS
- `kotlinx-coroutines` `1.11.0`, `kotlinx-datetime` `0.9.0`, `kotlinx-serialization` `1.11.0`

### Архитектура

Слоистая KMP-архитектура с инверсией зависимостей (`ui -> domain <- data`) и чистыми Decompose-компонентами в качестве state holder'ов:

```text
Rhythm/
├── androidApp/                 # Android-точка входа (RhythmApplication, MainActivity + retainedComponent)
├── iosApp/                     # Xcode / SwiftUI-обёртка вокруг MainViewController()
└── shared/                     # Общий KMP-модуль (логика + Decompose + Compose UI)
    └── src/
        ├── commonMain/kotlin/ru/tguproj/rhythm/
        │   ├── domain/         # Модели, интерфейсы репозиториев, бизнес-правила (use cases)
        │   ├── data/           # Реализации репозиториев (SQLDelight + DataStore Preferences), мапперы, драйверы, время/UUID
        │   ├── ui/             # Decompose-компоненты и Compose-экраны (root, tasks, calendar, important, editor, lists)
        │   └── di/             # Граф зависимостей AppGraph (Metro DI)
        ├── androidMain/        # AndroidDatabaseDriverFactory, Dispatchers.IO, createAppGraph
        ├── iosMain/            # IosDatabaseDriverFactory, Dispatchers.IO, createAppGraph, MainViewController
        ├── commonTest/         # Юнит-тесты домена, репозиториев и Decompose-сценариев
        ├── androidHostTest/    # JVM/Android host-тесты (in-memory JdbcSqliteDriver)
        └── iosTest/            # iOS-тесты (in-memory NativeSqliteDriver)
```

- **`domain`** — чистый Kotlin без зависимостей от Compose, Decompose, Android SDK, iOS UIKit и SQLDelight.
- **`data`** — реализует интерфейсы репозиториев из `domain`, инкапсулирует SQLDelight и платформенные драйверы (`androidMain` / `iosMain`).
- **`ui`** — Decompose-компоненты (`RootComponent` с `ChildStack` для 3 вкладок и `ChildSlot` для редактора задач и списков) + декларативные Compose-экраны.

---

## Сборка и запуск

### Требования
- JDK 11+ (для Gradle и Android)
- Android SDK (API 37)
- macOS + Xcode (для сборки и запуска iOS-версии)

### Android
Сборка debug APK:
```bash
./gradlew :androidApp:assembleDebug
```
Также проект можно открыть в Android Studio / Fleet и запустить конфигурацию `androidApp`.

### iOS
Откройте проект [iosApp](iosApp/iosApp.xcodeproj) в Xcode и запустите на симуляторе или устройстве.

---

## Тестирование

Запуск общих и Android host-тестов:
```bash
./gradlew :shared:testAndroidHostTest
```

Запуск iOS-тестов на симуляторе (macOS):
```bash
./gradlew :shared:iosSimulatorArm64Test
```

---

## Инструменты разработки

Для быстрой навигации по коду в проекте используется `ast-index`. Правила работы для AI-агентов и настройка хуков описаны в [AGENTS.md](AGENTS.md) и [.agents/hooks.json](.agents/hooks.json).
