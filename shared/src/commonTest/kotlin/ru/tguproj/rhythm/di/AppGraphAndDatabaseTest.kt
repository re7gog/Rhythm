package ru.tguproj.rhythm.di

import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.decompose.router.stack.active
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.resume
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.data.local.createInMemoryDriverFactory
import ru.tguproj.rhythm.data.local.createTestPreferencesDataStoreFactory
import ru.tguproj.rhythm.data.reminder.FakeNotificationPermissionController
import ru.tguproj.rhythm.data.reminder.FakeReminderPlatformFactory
import ru.tguproj.rhythm.data.reminder.FakeTaskReminderScheduler
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.domain.model.PlannerTab
import ru.tguproj.rhythm.domain.usecase.EnsureDefaultListUseCase
import ru.tguproj.rhythm.ui.root.RootComponent
import ru.tguproj.rhythm.ui.root.RootEvent

@OptIn(ExperimentalCoroutinesApi::class)
class AppGraphAndDatabaseTest {

    @Test
    fun createsGraphAndPersistsInSqlDelightAndDataStore() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dataStoreScope = CoroutineScope(dispatcher + SupervisorJob())
        val reminderFactory = FakeReminderPlatformFactory()
        val graph = createGraphFactory<AppGraph.Factory>().create(
            driverFactory = createInMemoryDriverFactory(),
            preferencesDataStoreFactory = createTestPreferencesDataStoreFactory(dataStoreScope),
            dispatchers = CoroutineDispatchers(
                io = dispatcher,
                mainImmediate = dispatcher,
                default = dispatcher,
            ),
            reminderPlatformFactory = reminderFactory,
        )
        try {
            assertSame(graph.sqlDriver, graph.sqlDriver)
            assertSame(graph.database, graph.database)
            assertSame(graph.preferencesDataStore, graph.preferencesDataStore)

            val queries = graph.database.rhythmDatabaseQueries

            queries.insertTaskList(
                id = "list-default",
                title = "Мои задачи",
                created_at = 1_000L,
            )
            assertEquals(1, queries.selectAllTaskLists().executeAsList().size)

            queries.insertTask(
                id = "task-root",
                list_id = "list-default",
                parent_task_id = null,
                title = "Подготовить проект",
                note = "Подключить Metro, SQLDelight, DataStore и Decompose",
                is_completed = 0L,
                is_starred = 1L,
                due_date = "2026-12-22",
                reminder_at = "2026-12-22T18:30",
                sort_order = 1L,
                created_at = 1_100L,
                updated_at = 1_100L,
            )
            queries.insertTask(
                id = "task-child",
                list_id = "list-default",
                parent_task_id = "task-root",
                title = "Проверить тесты",
                note = "",
                is_completed = 0L,
                is_starred = 0L,
                due_date = null,
                reminder_at = null,
                sort_order = 2L,
                created_at = 1_200L,
                updated_at = 1_200L,
            )

            assertEquals(2, queries.selectTasksByListId("list-default").executeAsList().size)

            // Updating parent task must NOT cascade-delete its subtasks and preserves reminder_at
            val existingRoot = assertNotNull(graph.taskRepository.getById("task-root"))
            assertEquals(LocalDateTime(2026, 12, 22, 18, 30), existingRoot.reminderAt)
            graph.taskRepository.upsert(existingRoot.copy(isCompleted = true))
            assertEquals(2, graph.taskRepository.getAllTasks().size)

            queries.deleteTaskById("task-root")
            assertTrue(queries.selectAllTasks().executeAsList().isEmpty())

            // Preferences stored in DataStore Preferences
            val initialPrefs = graph.preferencesRepository.getPreferences()
            assertNull(initialPrefs.activeListId)
            assertFalse(initialPrefs.isDarkTheme)

            graph.preferencesRepository.setActiveListId("list-default")
            graph.preferencesRepository.setDarkTheme(true)

            val updatedPrefs = graph.preferencesRepository.getPreferences()
            assertEquals("list-default", updatedPrefs.activeListId)
            assertTrue(updatedPrefs.isDarkTheme)
        } finally {
            dataStoreScope.cancel()
            graph.sqlDriver.close()
        }
    }

    @Test
    fun rootComponentEndToEndFlowsWithSqlDelightDataStoreAndMetro() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dataStoreScope = CoroutineScope(dispatcher + SupervisorJob())
        val reminderFactory = FakeReminderPlatformFactory()
        val graph = createGraphFactory<AppGraph.Factory>().create(
            driverFactory = createInMemoryDriverFactory(),
            preferencesDataStoreFactory = createTestPreferencesDataStoreFactory(dataStoreScope),
            dispatchers = CoroutineDispatchers(
                io = dispatcher,
                mainImmediate = dispatcher,
                default = dispatcher,
            ),
            reminderPlatformFactory = reminderFactory,
        )
        val lifecycle = LifecycleRegistry()
        lifecycle.resume()
        try {
            val root = graph.rootComponentFactory.create(
                componentContext = DefaultComponentContext(lifecycle = lifecycle),
            )

            // Default list created automatically on startup
            assertEquals(EnsureDefaultListUseCase.DEFAULT_LIST_TITLE, root.state.value.activeListTitle)
            assertNotNull(root.state.value.activeListId)

            // Toggle theme via DataStore Preferences
            assertFalse(root.state.value.isDarkTheme)
            root.onToggleThemeClick()
            assertTrue(root.state.value.isDarkTheme)

            // Create a new list via TaskLists slot
            root.onOpenListsClick()
            val listsComponent = assertNotNull(root.taskListsSlot.value.child?.instance)
            listsComponent.onNewListTitleChanged("Работа")
            listsComponent.onCreateListClick()
            assertNull(root.taskListsSlot.value.child)
            assertEquals("Работа", root.state.value.activeListTitle)

            // Switch to Important tab, create starred task via TaskEditor slot
            root.onTabSelected(PlannerTab.IMPORTANT)
            assertEquals(PlannerTab.IMPORTANT, root.childStack.active.instance.tab)
            root.onAddTaskClick()
            val editor = assertNotNull(root.taskEditorSlot.value.child?.instance)
            assertTrue(editor.state.value.isStarred)
            editor.onTitleChanged("Сделать прототип")
            editor.onNoteChanged("Подключить Decompose")
            editor.onSaveClick()
            assertNull(root.taskEditorSlot.value.child)

            val importantChild = root.childStack.active.instance as RootComponent.TabChild.Important
            assertEquals(1, importantChild.component.state.value.items.size)
            val createdTask = importantChild.component.state.value.items.first().task

            // Add a subtask from parent editor
            importantChild.component.onTaskClick(createdTask)
            val parentEditor = assertNotNull(root.taskEditorSlot.value.child?.instance)
            assertTrue(parentEditor.state.value.canAddSubtask)
            parentEditor.onAddSubtaskClick()
            val subtaskEditor = assertNotNull(root.taskEditorSlot.value.child?.instance)
            assertTrue(subtaskEditor.state.value.isSubtask)
            subtaskEditor.onTitleChanged("Написать тесты")
            subtaskEditor.onSaveClick()
            assertEquals(2, graph.taskRepository.getAllTasks().size)

            // Delete parent task -> emits TaskDeleted event -> Undo restores branch
            importantChild.component.onTaskClick(createdTask)
            val deleteEditor = assertNotNull(root.taskEditorSlot.value.child?.instance)
            deleteEditor.onRequestDelete()
            deleteEditor.onConfirmDelete()
            assertTrue(graph.taskRepository.getAllTasks().isEmpty())

            val event = root.events.first() as RootEvent.TaskDeleted
            assertEquals(2, event.branch.allTasks.size)
            root.onUndoDelete(event.branch)
            assertEquals(2, graph.taskRepository.getAllTasks().size)

            // Creating task on Calendar with a different date redirects to Tasks tab
            root.onTabSelected(PlannerTab.CALENDAR)
            val calendarChild = root.childStack.active.instance as RootComponent.TabChild.Calendar
            val selectedDate = calendarChild.component.currentSelectedDate
            root.onAddTaskClick()
            val calEditor = assertNotNull(root.taskEditorSlot.value.child?.instance)
            assertEquals(selectedDate, calEditor.state.value.dueDate)
            calEditor.onTitleChanged("Перенесённая задача")
            calEditor.onDueDateChanged(selectedDate.plus(2, DateTimeUnit.DAY))
            calEditor.onSaveClick()
            assertEquals(PlannerTab.TASKS, root.childStack.active.instance.tab)
        } finally {
            lifecycle.destroy()
            dataStoreScope.cancel()
            graph.sqlDriver.close()
        }
    }

    @Test
    fun reminderPermissionFlowDeepLinkAndNotificationCompletionWorkEndToEnd() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dataStoreScope = CoroutineScope(dispatcher + SupervisorJob())
        val scheduler = FakeTaskReminderScheduler()
        val permissions = FakeNotificationPermissionController(
            status = NotificationPermissionStatus.NOT_DETERMINED,
            requestResult = NotificationPermissionStatus.GRANTED,
            exactAlarmsEnabled = false,
        )
        val graph = createGraphFactory<AppGraph.Factory>().create(
            driverFactory = createInMemoryDriverFactory(),
            preferencesDataStoreFactory = createTestPreferencesDataStoreFactory(dataStoreScope),
            dispatchers = CoroutineDispatchers(
                io = dispatcher,
                mainImmediate = dispatcher,
                default = dispatcher,
            ),
            reminderPlatformFactory = FakeReminderPlatformFactory(scheduler, permissions),
        )
        val lifecycle = LifecycleRegistry()
        lifecycle.resume()
        try {
            val root = graph.rootComponentFactory.create(
                componentContext = DefaultComponentContext(lifecycle = lifecycle),
            )

            // Open task editor and toggle reminder -> requests permission automatically
            root.onAddTaskClick()
            val editor = assertNotNull(root.taskEditorSlot.value.child?.instance)
            editor.onTitleChanged("Встреча с командой")
            editor.onReminderToggled(true)

            assertEquals(1, permissions.requestCalls)
            assertEquals(NotificationPermissionStatus.GRANTED, editor.state.value.notificationPermissionStatus)
            assertFalse(editor.state.value.canScheduleExactAlarms)
            assertNotNull(editor.state.value.reminderAt)

            // Setting a past reminder triggers validation error on save
            val pastYear = editor.state.value.today.year - 1
            editor.onReminderDateChanged(kotlinx.datetime.LocalDate(pastYear, 1, 1))
            editor.onReminderTimeChanged(8, 0)
            editor.onSaveClick()
            assertNotNull(editor.state.value.reminderErrorMessage)
            assertNotNull(root.taskEditorSlot.value.child)

            // Picking tomorrow 09:00 clears error and schedules reminder
            editor.onReminderTomorrowMorningQuickPick()
            assertEquals(LocalTime(9, 0), editor.state.value.reminderAt?.time)
            editor.onSaveClick()
            assertNull(root.taskEditorSlot.value.child)
            assertEquals(1, scheduler.scheduledTasks.size)

            val savedTask = scheduler.scheduledTasks.single()
            assertEquals("Встреча с командой", savedTask.title)

            // Returning from settings refreshes exact alarm status and resyncs reminders
            permissions.exactAlarmsEnabled = true
            graph.appForegroundSignals.notifyAppResumed()
            assertTrue(scheduler.rescheduledBatches.last().any { it.id == savedTask.id })

            // Tapping notification opens editor for the exact task and consumes pending id
            graph.pendingTaskNavigator.requestOpenTask(savedTask.id)
            assertNull(graph.pendingTaskNavigator.pendingTaskId.value)
            val deepLinkEditor = assertNotNull(root.taskEditorSlot.value.child?.instance)
            assertEquals("Встреча с командой", deepLinkEditor.state.value.title)
            assertTrue(deepLinkEditor.state.value.canScheduleExactAlarms)
            deepLinkEditor.onDismiss()

            // Completing task via notification action updates DB and cancels reminder
            assertTrue(graph.completeTaskFromNotificationUseCase(savedTask.id))
            val updated = assertNotNull(graph.taskRepository.getById(savedTask.id))
            assertTrue(updated.isCompleted)
            assertTrue(savedTask.id in scheduler.cancelledTaskIds)
        } finally {
            lifecycle.destroy()
            dataStoreScope.cancel()
            graph.sqlDriver.close()
        }
    }
}
