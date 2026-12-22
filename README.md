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
- **AndroidX Lifecycle** (`lifecycle-viewmodel-compose`, `lifecycle-runtime-compose` `2.11.1`)
- **Metro DI** `1.6.1` (`dev.zacsweers.metro` + `metrox-viewmodel-compose`) — compile-time DI и инъекция ViewModel для KMP
- **SQLDelight** `2.4.1` (`runtime`, `coroutines-extensions`, `android-driver`, `native-driver`) — локальная SQLite-база для Android и iOS

### Архитектура

Классическая **Modern Android Development (MAD) / MVVM** архитектура с инверсией зависимостей между слоями (`ui -> domain <- data`):

```text
Rhythm/
├── androidApp/                 # Android-точка входа (MainActivity, манифест, ресурсы)
├── iosApp/                     # Xcode / SwiftUI-обёртка вокруг MainViewController()
└── shared/                     # Общий KMP-модуль (логика + Compose UI)
    └── src/
        ├── commonMain/kotlin/ru/tguproj/rhythm/
        │   ├── domain/         # Модели, интерфейсы репозиториев, бизнес-правила (use cases)
        │   ├── data/           # Реализации репозиториев, мапперы, локальное хранилище (SQLDelight)
        │   ├── ui/             # Тема Material 3, компоненты, экраны, UiState и ViewModel
        │   └── di/             # Граф зависимостей (Metro DI)
        ├── androidMain/        # Android-специфичные драйверы и привязки
        ├── iosMain/            # iOS-специфичные драйверы и MainViewController
        ├── commonTest/         # Общие юнит-тесты домена и ViewModel
        ├── androidHostTest/    # JVM/Android host-тесты
        └── iosTest/            # iOS-тесты
```

- **`domain`** — чистый Kotlin без зависимостей от Compose, Android SDK, iOS UIKit и базы данных.
- **`data`** — реализует интерфейсы репозиториев из `domain`, инкапсулирует SQLDelight и платформенные драйверы (`androidMain` / `iosMain`).
- **`ui`** — декларативный Compose Multiplatform UI, `ViewModel` с `StateFlow<UiState>` и одноразовыми событиями (Snackbar).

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
