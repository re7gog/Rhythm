package ru.tguproj.rhythm.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import ru.tguproj.rhythm.data.reminder.FakeTaskReminderScheduler
import ru.tguproj.rhythm.domain.model.AppPreferences
import ru.tguproj.rhythm.domain.model.IdGenerator
import ru.tguproj.rhythm.domain.model.PlannerTab
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TaskFilter
import ru.tguproj.rhythm.domain.model.TaskList
import ru.tguproj.rhythm.domain.model.TaskSort
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository

class DomainUseCasesTest {

    private class FakeTimeProvider(
        private var currentMillis: Long = LocalDateTime(2026, 12, 22, 12, 0)
            .toInstant(TimeZone.UTC)
            .toEpochMilliseconds(),
        private val currentDate: LocalDate = LocalDate(2026, 12, 22),
    ) : TimeProvider {
        override fun nowMillis(): Long = currentMillis++
        override fun today(): LocalDate = currentDate
        override fun nowLocalDateTime(): LocalDateTime =
            Instant.fromEpochMilliseconds(currentMillis).toLocalDateTime(TimeZone.UTC)
        override fun localDateTimeToEpochMillis(dateTime: LocalDateTime): Long =
            dateTime.toInstant(TimeZone.UTC).toEpochMilliseconds()
        override fun epochMillisToLocalDateTime(epochMillis: Long): LocalDateTime =
            Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.UTC)
    }

    private class SequentialIdGenerator : IdGenerator {
        private var counter = 1
        override fun nextId(): String = "id-${counter++}"
    }

    private class FakeTaskListRepository(initial: List<TaskList> = emptyList()) : TaskListRepository {
        private val lists = MutableStateFlow(initial)
        override fun observeLists(): Flow<List<TaskList>> = lists
        override suspend fun getLists(): List<TaskList> = lists.value
        override suspend fun getById(id: String): TaskList? = lists.value.firstOrNull { it.id == id }
        override suspend fun createList(list: TaskList) {
            lists.value = lists.value.filterNot { it.id == list.id } + list
        }
        override suspend fun deleteList(id: String) {
            lists.value = lists.value.filterNot { it.id == id }
        }
    }

    private class FakeTaskRepository(initial: List<Task> = emptyList()) : TaskRepository {
        private val tasks = MutableStateFlow(initial)
        override fun observeAllTasks(): Flow<List<Task>> = tasks
        override suspend fun getAllTasks(): List<Task> = tasks.value
        override suspend fun getById(id: String): Task? = tasks.value.firstOrNull { it.id == id }
        override suspend fun getSubtasks(parentTaskId: String): List<Task> =
            tasks.value.filter { it.parentTaskId == parentTaskId }
        override suspend fun getNextOrder(): Int = (tasks.value.maxOfOrNull { it.order } ?: 0) + 1
        override suspend fun upsert(task: Task) {
            tasks.value = tasks.value.filterNot { it.id == task.id } + task
        }
        override suspend fun upsertAll(tasks: List<Task>) {
            tasks.forEach { upsert(it) }
        }
        override suspend fun delete(id: String) {
            tasks.value = tasks.value.filterNot { it.id == id || it.parentTaskId == id }
        }
    }

    private class FakePreferencesRepository : PreferencesRepository {
        private val prefs = MutableStateFlow(AppPreferences())
        override fun observePreferences(): Flow<AppPreferences> = prefs
        override suspend fun getPreferences(): AppPreferences = prefs.value
        override suspend fun setActiveListId(listId: String) {
            prefs.value = prefs.value.copy(activeListId = listId)
        }
        override suspend fun setDarkTheme(isDark: Boolean) {
            prefs.value = prefs.value.copy(isDarkTheme = isDark)
        }
    }

    @Test
    fun saveTaskValidatesTitleListAndSubtaskInvariants() = runTest {
        val listA = TaskList("list-a", "Личное", 1L)
        val listB = TaskList("list-b", "Работа", 2L)
        val listRepo = FakeTaskListRepository(listOf(listA, listB))
        val taskRepo = FakeTaskRepository()
        val scheduler = FakeTaskReminderScheduler()
        val saveTask = SaveTaskUseCase(taskRepo, listRepo, SequentialIdGenerator(), FakeTimeProvider(), scheduler)

        // Blank title rejected
        assertTrue(saveTask(SaveTaskParams(listId = listA.id, title = "   ")).isFailure)

        // Missing list rejected
        assertTrue(saveTask(SaveTaskParams(listId = "unknown", title = "Task")).isFailure)

        // Valid root task trimmed
        val root = saveTask(SaveTaskParams(listId = listA.id, title = "  Корневая  ")).getOrThrow()
        assertEquals("Корневая", root.title)

        // Cross-list parent rejected
        assertTrue(
            saveTask(
                SaveTaskParams(listId = listB.id, parentTaskId = root.id, title = "Чужая подзадача"),
            ).isFailure,
        )

        // Valid 1-level subtask
        val child = saveTask(
            SaveTaskParams(listId = listA.id, parentTaskId = root.id, title = "Подзадача"),
        ).getOrThrow()
        assertEquals(root.id, child.parentTaskId)

        // Depth > 1 rejected
        assertTrue(
            saveTask(
                SaveTaskParams(listId = listA.id, parentTaskId = child.id, title = "Внучка"),
            ).isFailure,
        )
    }

    @Test
    fun deleteAndRestoreEnforcesParentGuard() = runTest {
        val listA = TaskList("list-a", "Мои задачи", 1L)
        val root = Task(id = "root", listId = listA.id, title = "Parent", order = 1)
        val child = Task(id = "child", listId = listA.id, parentTaskId = root.id, title = "Child", order = 2)

        val listRepo = FakeTaskListRepository(listOf(listA))
        val taskRepo = FakeTaskRepository(listOf(root, child))
        val scheduler = FakeTaskReminderScheduler()
        val timeProvider = FakeTimeProvider()
        val deleteTask = DeleteTaskUseCase(taskRepo, scheduler)
        val restoreTasks = RestoreTasksUseCase(taskRepo, listRepo, scheduler, timeProvider)

        // Delete child first, then delete parent, then try restoring child -> blocked by parent guard
        val deletedChild = assertNotNull(deleteTask(child.id))
        assertNotNull(deleteTask(root.id))
        assertTrue(taskRepo.getAllTasks().isEmpty())
        assertFalse(restoreTasks(deletedChild))

        // Restore root branch succeeds
        val restoredRootRepo = FakeTaskRepository(listOf(root, child))
        val delete2 = DeleteTaskUseCase(restoredRootRepo, scheduler)
        val restore2 = RestoreTasksUseCase(restoredRootRepo, listRepo, scheduler, timeProvider)
        val deletedBranch = assertNotNull(delete2(root.id))
        assertEquals(2, deletedBranch.allTasks.size)
        assertTrue(restore2(deletedBranch))
        assertEquals(2, restoredRootRepo.getAllTasks().size)
    }

    @Test
    fun filterSortSearchAndHierarchyRules() {
        val useCase = FilterAndSortTasksUseCase()
        val today = LocalDate(2026, 12, 22)
        val tomorrow = LocalDate(2026, 12, 23)
        val lists = listOf(
            TaskList("l1", "Личное", 1L),
            TaskList("l2", "Работа", 2L),
        )
        val tasks = listOf(
            Task(id = "p1", listId = "l1", title = "Бета", isCompleted = true, order = 1),
            Task(id = "c1", listId = "l1", parentTaskId = "p1", title = "Подзадача выполненного", isCompleted = false, order = 2),
            Task(id = "p2", listId = "l1", title = "Альфа", note = "срочный релиз", isStarred = true, dueDate = tomorrow, order = 3),
            Task(id = "c2", listId = "l1", parentTaskId = "p2", title = "Деталь", note = "секретный тег", dueDate = today, order = 4),
            Task(id = "p3", listId = "l2", title = "Гамма", isStarred = true, dueDate = today, order = 5),
        )

        // ACTIVE hides incomplete subtask whose parent is completed
        val activeResult = useCase(
            allTasks = tasks,
            lists = lists,
            tab = PlannerTab.TASKS,
            activeListId = "l1",
            selectedDate = today,
            filter = TaskFilter.ACTIVE,
            sort = TaskSort.DEFAULT,
            query = "",
        )
        assertEquals(listOf("p2", "c2"), activeResult.items.map { it.task.id })
        assertEquals(4, activeResult.totalInScope)
        assertEquals(1, activeResult.completedInScope)
        assertEquals(1, activeResult.items.first().subtasksTotal)
        assertEquals(0, activeResult.items.first().subtasksCompleted)

        // Search in note matching only child displays parent title as contextLabel
        val searchResult = useCase(
            allTasks = tasks,
            lists = lists,
            tab = PlannerTab.TASKS,
            activeListId = "l1",
            selectedDate = today,
            filter = TaskFilter.ALL,
            sort = TaskSort.DEFAULT,
            query = "СЕКРЕТНЫЙ",
        )
        assertEquals(listOf("c2"), searchResult.items.map { it.task.id })
        assertEquals("Альфа", searchResult.items.first().contextLabel)

        // Calendar tab merges across all lists and shows list title for root tasks
        val calendarResult = useCase(
            allTasks = tasks,
            lists = lists,
            tab = PlannerTab.CALENDAR,
            activeListId = "l1",
            selectedDate = today,
            filter = TaskFilter.ALL,
            sort = TaskSort.TITLE,
            query = "",
        )
        assertEquals(listOf("p3", "c2"), calendarResult.items.map { it.task.id })
        assertEquals("Работа", calendarResult.items[0].contextLabel)
        assertEquals("Альфа", calendarResult.items[1].contextLabel)

        // Sort by DUE_DATE puts non-null dates before nulls
        val dueDateSorted = useCase(
            allTasks = tasks,
            lists = lists,
            tab = PlannerTab.TASKS,
            activeListId = "l1",
            selectedDate = today,
            filter = TaskFilter.ALL,
            sort = TaskSort.DUE_DATE,
            query = "",
        )
        assertEquals(listOf("p2", "c2", "p1", "c1"), dueDateSorted.items.map { it.task.id })

        // Important tab includes starred tasks from all lists
        val importantResult = useCase(
            allTasks = tasks,
            lists = lists,
            tab = PlannerTab.IMPORTANT,
            activeListId = "l1",
            selectedDate = today,
            filter = TaskFilter.ALL,
            sort = TaskSort.IMPORTANCE,
            query = "",
        )
        assertEquals(listOf("p2", "p3"), importantResult.items.map { it.task.id })
    }

    @Test
    fun ensureDefaultListCreatesAndSelectsDefaultList() = runTest {
        val listRepo = FakeTaskListRepository()
        val prefsRepo = FakePreferencesRepository()
        val ensureDefault = EnsureDefaultListUseCase(listRepo, prefsRepo, SequentialIdGenerator(), FakeTimeProvider())

        val created = ensureDefault()
        assertEquals(EnsureDefaultListUseCase.DEFAULT_LIST_TITLE, created.title)
        assertEquals(created.id, prefsRepo.getPreferences().activeListId)

        // Second call returns the existing list without duplicating
        val second = ensureDefault()
        assertEquals(created.id, second.id)
        assertEquals(1, listRepo.getLists().size)
    }

    @Test
    fun remindersScheduleCancelRestoreCompleteAndSyncCorrectly() = runTest {
        val listA = TaskList("list-a", "Мои задачи", 1L)
        val listRepo = FakeTaskListRepository(listOf(listA))
        val taskRepo = FakeTaskRepository()
        val scheduler = FakeTaskReminderScheduler()
        val timeProvider = FakeTimeProvider()
        val saveTask = SaveTaskUseCase(taskRepo, listRepo, SequentialIdGenerator(), timeProvider, scheduler)
        val deleteTask = DeleteTaskUseCase(taskRepo, scheduler)
        val restoreTasks = RestoreTasksUseCase(taskRepo, listRepo, scheduler, timeProvider)
        val completeFromNotification = CompleteTaskFromNotificationUseCase(taskRepo, scheduler, timeProvider)
        val syncReminders = SyncTaskRemindersUseCase(taskRepo, scheduler, timeProvider)

        val futureTime = LocalDateTime(LocalDate(2026, 12, 22), LocalTime(15, 30))
        val pastTime = LocalDateTime(LocalDate(2026, 12, 22), LocalTime(10, 0))

        // Future reminder schedules alarm
        val root = saveTask(
            SaveTaskParams(
                listId = listA.id,
                title = "Позвонить врачу",
                reminderAt = futureTime,
            ),
        ).getOrThrow()
        assertEquals(listOf(root.id), scheduler.scheduledTasks.map { it.id })

        // Past reminder cancels instead of scheduling
        val pastTask = saveTask(
            SaveTaskParams(
                listId = listA.id,
                title = "Старая задача",
                reminderAt = pastTime,
            ),
        ).getOrThrow()
        assertTrue(pastTask.id in scheduler.cancelledTaskIds)
        assertEquals(1, scheduler.scheduledTasks.size)

        // Subtask with future reminder
        val child = saveTask(
            SaveTaskParams(
                listId = listA.id,
                parentTaskId = root.id,
                title = "Взять полис",
                reminderAt = futureTime,
            ),
        ).getOrThrow()
        assertEquals(listOf(root.id, child.id), scheduler.scheduledTasks.map { it.id })

        // Sync only includes active tasks with future reminders
        syncReminders()
        assertEquals(listOf(root.id, child.id), scheduler.rescheduledBatches.last().map { it.id })

        // Delete parent cancels both parent and subtask reminders
        val deletedBranch = assertNotNull(deleteTask(root.id))
        assertTrue(root.id in scheduler.cancelledTaskIds)
        assertTrue(child.id in scheduler.cancelledTaskIds)

        // Restore reschedules both future reminders
        scheduler.scheduledTasks.clear()
        assertTrue(restoreTasks(deletedBranch))
        assertEquals(listOf(root.id, child.id), scheduler.scheduledTasks.map { it.id })

        // Completing from notification marks task completed and cancels its reminder
        scheduler.cancelledTaskIds.clear()
        assertTrue(completeFromNotification(root.id))
        assertTrue(assertNotNull(taskRepo.getById(root.id)).isCompleted)
        assertEquals(listOf(root.id), scheduler.cancelledTaskIds)

        // Sync after completion excludes completed root
        syncReminders()
        assertEquals(listOf(child.id), scheduler.rescheduledBatches.last().map { it.id })
    }
}
