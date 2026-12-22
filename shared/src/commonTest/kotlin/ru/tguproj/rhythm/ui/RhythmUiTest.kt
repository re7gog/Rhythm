package ru.tguproj.rhythm.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.resume
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import ru.tguproj.rhythm.App
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.data.local.createInMemoryDriverFactory
import ru.tguproj.rhythm.data.local.createTestPreferencesDataStoreFactory
import ru.tguproj.rhythm.data.reminder.FakeNotificationPermissionController
import ru.tguproj.rhythm.data.reminder.FakeReminderPlatformFactory
import ru.tguproj.rhythm.data.reminder.FakeTaskReminderScheduler
import ru.tguproj.rhythm.di.AppGraph
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.ui.root.RootComponent

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class RhythmUiTest : ComposeUiTestBase() {

    private fun withRhythmApp(
        reminderPlatformFactory: FakeReminderPlatformFactory = FakeReminderPlatformFactory(),
        block: ComposeUiTest.(RootComponent, AppGraph) -> Unit,
    ) {
        val dispatcher = UnconfinedTestDispatcher()
        runComposeUiTest(ComposeUiTestConfig(effectContext = dispatcher)) {
            val dataStoreScope = CoroutineScope(dispatcher + SupervisorJob())
            val graph = createGraphFactory<AppGraph.Factory>().create(
                driverFactory = createInMemoryDriverFactory(),
                preferencesDataStoreFactory = createTestPreferencesDataStoreFactory(dataStoreScope),
                dispatchers = CoroutineDispatchers(
                    io = dispatcher,
                    mainImmediate = dispatcher,
                    default = dispatcher,
                ),
                reminderPlatformFactory = reminderPlatformFactory,
            )
            val lifecycle = LifecycleRegistry()
            lifecycle.resume()
            try {
                val root = graph.rootComponentFactory.create(
                    componentContext = DefaultComponentContext(lifecycle = lifecycle),
                )
                setContent {
                    App(rootComponent = root)
                }
                waitForIdle()
                block(root, graph)
            } finally {
                lifecycle.destroy()
                dataStoreScope.cancel()
                graph.sqlDriver.close()
            }
        }
    }

    @Test
    fun createTaskStarAndViewInImportantTab() = withRhythmApp { root, _ ->
        onNodeWithText("Ритм").assertIsDisplayed()
        onNodeWithText("Мои задачи").assertIsDisplayed()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("С чего начнём?"))
        onNodeWithText("С чего начнём?").assertIsDisplayed()

        // Create a task via FAB -> TaskEditorDialog
        onNodeWithText("+").performClick()
        onNodeWithText("Новая задача").assertIsDisplayed()
        onNode(hasText("Название") and hasSetTextAction()).performTextInput("Купить кофе")
        onNode(hasText("Заметка") and hasSetTextAction()).performTextInput("Свежая обжарка")
        onNodeWithText("Сохранить").performClick()

        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Выполнено 0 из 1"))
        onNodeWithText("Выполнено 0 из 1").assertIsDisplayed()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Купить кофе"))
        onNodeWithText("Купить кофе").assertIsDisplayed()
        onNodeWithText("Свежая обжарка").assertIsDisplayed()

        // Scroll task above bottom-right FAB before tapping its star button
        onNodeWithTag("task_feed_list").performTouchInput { swipeUp() }
        val taskId = (root.childStack.value.active.instance as RootComponent.TabChild.Tasks)
            .component.state.value.items.first().task.id
        onNodeWithTag("task_star_$taskId").performClick()

        onNodeWithText("Важные").performClick()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Купить кофе"))
        onNodeWithText("Купить кофе").assertIsDisplayed()
        onNodeWithText("Мои задачи").assertIsDisplayed()
    }

    @Test
    fun createAndSwitchTaskListViaListsDialog() = withRhythmApp { _, _ ->
        onNodeWithText("Списки").performClick()
        onNodeWithText("Мои списки").assertIsDisplayed()

        onNode(hasText("Новый список") and hasSetTextAction()).performTextInput("Работа")
        onNodeWithText("Создать").performClick()

        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Работа").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Работа").assertIsDisplayed()
    }

    @Test
    fun subtaskCascadeDeleteAndUndoSnackbarRestoresBranch() = withRhythmApp { _, _ ->
        // Create root task
        onNodeWithText("+").performClick()
        onNode(hasText("Название") and hasSetTextAction()).performTextInput("Сделать релиз")
        onNodeWithText("Сохранить").performClick()

        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Сделать релиз").fetchSemanticsNodes().isNotEmpty()
        }

        // Open editor and add a subtask
        onNodeWithText("Сделать релиз").performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("+ Подзадача").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Изменить задачу").assertIsDisplayed()
        onNodeWithText("+ Подзадача").performScrollTo().performClick()

        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Новая подзадача").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Новая подзадача").assertIsDisplayed()
        onNode(hasText("Название") and hasSetTextAction()).performTextInput("Проверить iOS")
        onNodeWithText("Сохранить").performClick()

        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Проверить iOS"))
        onNodeWithText("Проверить iOS").assertIsDisplayed()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Сделать релиз"))
        onNodeWithText("↳ 0/1").assertIsDisplayed()

        // Delete parent task with confirmation
        onNodeWithText("Сделать релиз").performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Удалить").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Удалить").performScrollTo().performClick()
        onNodeWithText("Удалить задачу?").assertIsDisplayed()
        onAllNodesWithText("Удалить")[1].performClick()

        // Both parent and child removed, Undo snackbar shown
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Вернуть").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Сделать релиз").assertDoesNotExist()
        onNodeWithText("Проверить iOS").assertDoesNotExist()

        // Undo restores the whole branch
        onNodeWithText("Вернуть").performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Сделать релиз").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Сделать релиз").assertIsDisplayed()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Проверить iOS"))
        onNodeWithText("Проверить iOS").assertIsDisplayed()
    }

    @Test
    fun filtersSearchCalendarAndThemeToggleWorkInUi() = withRhythmApp { root, _ ->
        // Add a task and mark it completed
        onNodeWithText("+").performClick()
        onNode(hasText("Название") and hasSetTextAction()).performTextInput("Подготовить отчёт")
        onNode(hasText("Заметка") and hasSetTextAction()).performTextInput("квартальные метрики")
        onNodeWithText("Сохранить").performClick()

        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Подготовить отчёт").fetchSemanticsNodes().isNotEmpty()
        }

        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Подготовить отчёт"))
        val taskId = (root.childStack.value.active.instance as RootComponent.TabChild.Tasks)
            .component.state.value.items.first().task.id
        onNodeWithTag("task_checkbox_$taskId").performClick()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Всё готово!"))
        onNodeWithText("Всё готово!").assertIsDisplayed()

        // Active filter hides completed task
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Активные"))
        onNodeWithText("Активные").performClick()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Сбросить фильтры"))
        onNodeWithText("Совпадений нет").assertIsDisplayed()
        onNodeWithText("Сбросить фильтры").performClick()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Подготовить отчёт"))
        onNodeWithText("Подготовить отчёт").assertIsDisplayed()

        // Search matches note text
        onNodeWithText("Поиск").performClick()
        onNode(hasText("Поиск по названию или заметке") and hasSetTextAction())
            .performTextInput("квартальные")
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Подготовить отчёт"))
        onNodeWithText("Подготовить отчёт").assertIsDisplayed()

        // Switch to Calendar tab and verify week strip
        onNodeWithText("Календарь").performClick()
        onNodeWithTag("task_feed_list").performScrollToNode(hasText("Сегодня"))
        onNodeWithText("Сегодня").assertIsDisplayed()

        // Toggle dark theme persisted in DataStore
        onNodeWithText("Тёмная").performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Светлая").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Светлая").assertIsDisplayed()
    }

    @Test
    fun createTaskWithReminderShowsBadgeAndOpensFromNotificationDeepLink() {
        val scheduler = FakeTaskReminderScheduler()
        val permissions = FakeNotificationPermissionController(
            status = NotificationPermissionStatus.GRANTED,
            requestResult = NotificationPermissionStatus.GRANTED,
        )
        withRhythmApp(FakeReminderPlatformFactory(scheduler, permissions)) { _, graph ->
            onNodeWithText("+").performClick()
            onNode(hasText("Название") and hasSetTextAction()).performTextInput("Выпить воду")
            onNodeWithTag("reminder_switch").performScrollTo().performClick()
            onNodeWithText("Завтра 09:00").performScrollTo().performClick()
            onNodeWithText("Сохранить").performClick()

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Выпить воду").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("task_feed_list").performScrollToNode(hasText("Выпить воду"))
            onNodeWithText("🔔 Завтра, 09:00").assertIsDisplayed()

            val taskId = scheduler.scheduledTasks.single().id
            graph.pendingTaskNavigator.requestOpenTask(taskId)

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Изменить задачу").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Изменить задачу").assertIsDisplayed()
        }
    }

    @Test
    fun deniedNotificationPermissionShowsSettingsPromptInEditor() {
        val permissions = FakeNotificationPermissionController(
            status = NotificationPermissionStatus.DENIED_PERMANENTLY,
            requestResult = NotificationPermissionStatus.DENIED_PERMANENTLY,
        )
        withRhythmApp(FakeReminderPlatformFactory(permissionController = permissions)) { _, _ ->
            onNodeWithText("+").performClick()
            onNodeWithTag("reminder_switch").performScrollTo().performClick()

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Открыть настройки").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("open_notification_settings_dialog_button").performClick()
            kotlin.test.assertEquals(1, permissions.openNotificationSettingsCalls)
        }
    }
}
