package ru.tguproj.rhythm.ui.calendar

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.coroutines.coroutineScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.domain.model.PlannerTab
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TaskFilter
import ru.tguproj.rhythm.domain.model.TaskSort
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository
import ru.tguproj.rhythm.domain.usecase.FilterAndSortTasksUseCase
import ru.tguproj.rhythm.domain.usecase.SaveTaskParams
import ru.tguproj.rhythm.domain.usecase.SaveTaskUseCase
import ru.tguproj.rhythm.ui.common.RussianDateFormatter
import ru.tguproj.rhythm.ui.common.TaskFeedActions
import ru.tguproj.rhythm.ui.common.TaskFeedUiState

data class CalendarUiState(
    val feed: TaskFeedUiState,
    val selectedDate: LocalDate,
    val weekDays: List<LocalDate>,
)

interface CalendarComponent : TaskFeedActions {
    val state: StateFlow<CalendarUiState>
    val currentSelectedDate: LocalDate
    fun onDateSelected(date: LocalDate)
    fun onPreviousWeekClick()
    fun onNextWeekClick()
    fun onTodayClick()
}

@AssistedInject
class DefaultCalendarComponent(
    @Assisted componentContext: ComponentContext,
    @Assisted private val onOpenTaskEditor: (Task) -> Unit,
    @Assisted private val onCreateTaskForDate: (LocalDate) -> Unit,
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val filterAndSortTasksUseCase: FilterAndSortTasksUseCase,
    private val saveTaskUseCase: SaveTaskUseCase,
    private val timeProvider: TimeProvider,
    dispatchers: CoroutineDispatchers,
) : CalendarComponent, ComponentContext by componentContext {

    private data class ControlsState(
        val selectedDate: LocalDate,
        val filter: TaskFilter = TaskFilter.ALL,
        val sort: TaskSort = TaskSort.DEFAULT,
        val isSearchVisible: Boolean = false,
        val searchQuery: String = "",
    )

    private val scope = coroutineScope(dispatchers.mainImmediate + SupervisorJob())
    private val controls = MutableStateFlow(ControlsState(selectedDate = timeProvider.today()))

    override val currentSelectedDate: LocalDate
        get() = controls.value.selectedDate

    override val state: StateFlow<CalendarUiState> = combine(
        taskRepository.observeAllTasks(),
        taskListRepository.observeLists(),
        controls,
    ) { tasks, lists, ctrl ->
        val today = timeProvider.today()
        val visible = filterAndSortTasksUseCase(
            allTasks = tasks,
            lists = lists,
            tab = PlannerTab.CALENDAR,
            activeListId = null,
            selectedDate = ctrl.selectedDate,
            filter = ctrl.filter,
            sort = ctrl.sort,
            query = ctrl.searchQuery,
        )
        CalendarUiState(
            feed = TaskFeedUiState(
                headerTitle = RussianDateFormatter.formatDate(ctrl.selectedDate, today),
                totalCount = visible.totalInScope,
                completedCount = visible.completedInScope,
                items = visible.items,
                filter = ctrl.filter,
                sort = ctrl.sort,
                isSearchVisible = ctrl.isSearchVisible,
                searchQuery = ctrl.searchQuery,
                today = today,
            ),
            selectedDate = ctrl.selectedDate,
            weekDays = weekDaysFor(ctrl.selectedDate),
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = run {
            val today = timeProvider.today()
            CalendarUiState(
                feed = TaskFeedUiState(
                    headerTitle = RussianDateFormatter.formatDate(today, today),
                    today = today,
                ),
                selectedDate = today,
                weekDays = weekDaysFor(today),
            )
        },
    )

    override fun onDateSelected(date: LocalDate) {
        controls.update { it.copy(selectedDate = date) }
    }

    override fun onPreviousWeekClick() {
        controls.update { it.copy(selectedDate = it.selectedDate.minus(7, DateTimeUnit.DAY)) }
    }

    override fun onNextWeekClick() {
        controls.update { it.copy(selectedDate = it.selectedDate.plus(7, DateTimeUnit.DAY)) }
    }

    override fun onTodayClick() {
        controls.update { it.copy(selectedDate = timeProvider.today()) }
    }

    override fun onFilterSelected(filter: TaskFilter) {
        controls.update { it.copy(filter = filter) }
    }

    override fun onSortSelected(sort: TaskSort) {
        controls.update { it.copy(sort = sort) }
    }

    override fun onSearchToggled() {
        controls.update {
            if (it.isSearchVisible) {
                it.copy(isSearchVisible = false, searchQuery = "")
            } else {
                it.copy(isSearchVisible = true)
            }
        }
    }

    override fun onSearchQueryChanged(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    override fun onResetFilters() {
        controls.update {
            it.copy(
                filter = TaskFilter.ALL,
                isSearchVisible = false,
                searchQuery = "",
            )
        }
    }

    override fun onTaskClick(task: Task) {
        onOpenTaskEditor(task)
    }

    override fun onToggleComplete(task: Task) {
        scope.launch {
            saveTaskUseCase(
                SaveTaskParams(
                    id = task.id,
                    listId = task.listId,
                    parentTaskId = task.parentTaskId,
                    title = task.title,
                    note = task.note,
                    isCompleted = !task.isCompleted,
                    isStarred = task.isStarred,
                    dueDate = task.dueDate,
                    reminderAt = task.reminderAt,
                ),
            )
        }
    }

    override fun onToggleStar(task: Task) {
        scope.launch {
            saveTaskUseCase(
                SaveTaskParams(
                    id = task.id,
                    listId = task.listId,
                    parentTaskId = task.parentTaskId,
                    title = task.title,
                    note = task.note,
                    isCompleted = task.isCompleted,
                    isStarred = !task.isStarred,
                    dueDate = task.dueDate,
                    reminderAt = task.reminderAt,
                ),
            )
        }
    }

    override fun onHeaderClick() {
        onTodayClick()
    }

    override fun onAddTaskClick() {
        onCreateTaskForDate(controls.value.selectedDate)
    }

    private fun weekDaysFor(date: LocalDate): List<LocalDate> {
        val monday = date.minus(date.dayOfWeek.ordinal, DateTimeUnit.DAY)
        return List(7) { index -> monday.plus(index, DateTimeUnit.DAY) }
    }

    @AssistedFactory
    fun interface Factory {
        fun create(
            componentContext: ComponentContext,
            onOpenTaskEditor: (Task) -> Unit,
            onCreateTaskForDate: (LocalDate) -> Unit,
        ): DefaultCalendarComponent
    }
}
