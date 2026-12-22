package ru.tguproj.rhythm.ui.tasks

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
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.domain.model.PlannerTab
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TaskFilter
import ru.tguproj.rhythm.domain.model.TaskSort
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository
import ru.tguproj.rhythm.domain.usecase.EnsureDefaultListUseCase
import ru.tguproj.rhythm.domain.usecase.FilterAndSortTasksUseCase
import ru.tguproj.rhythm.domain.usecase.SaveTaskParams
import ru.tguproj.rhythm.domain.usecase.SaveTaskUseCase
import ru.tguproj.rhythm.ui.common.TaskFeedActions
import ru.tguproj.rhythm.ui.common.TaskFeedUiState

interface TasksComponent : TaskFeedActions {
    val state: StateFlow<TaskFeedUiState>
}

@AssistedInject
class DefaultTasksComponent(
    @Assisted componentContext: ComponentContext,
    @Assisted private val onOpenTaskEditor: (Task) -> Unit,
    @Assisted private val onCreateTask: () -> Unit,
    @Assisted private val onOpenLists: () -> Unit,
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val preferencesRepository: PreferencesRepository,
    private val filterAndSortTasksUseCase: FilterAndSortTasksUseCase,
    private val saveTaskUseCase: SaveTaskUseCase,
    private val timeProvider: TimeProvider,
    dispatchers: CoroutineDispatchers,
) : TasksComponent, ComponentContext by componentContext {

    private data class ControlsState(
        val filter: TaskFilter = TaskFilter.ALL,
        val sort: TaskSort = TaskSort.DEFAULT,
        val isSearchVisible: Boolean = false,
        val searchQuery: String = "",
    )

    private val scope = coroutineScope(dispatchers.mainImmediate + SupervisorJob())
    private val controls = MutableStateFlow(ControlsState())

    override val state: StateFlow<TaskFeedUiState> = combine(
        taskRepository.observeAllTasks(),
        taskListRepository.observeLists(),
        preferencesRepository.observePreferences(),
        controls,
    ) { tasks, lists, prefs, ctrl ->
        val today = timeProvider.today()
        val activeList = lists.firstOrNull { it.id == prefs.activeListId } ?: lists.firstOrNull()
        val visible = filterAndSortTasksUseCase(
            allTasks = tasks,
            lists = lists,
            tab = PlannerTab.TASKS,
            activeListId = activeList?.id,
            selectedDate = today,
            filter = ctrl.filter,
            sort = ctrl.sort,
            query = ctrl.searchQuery,
        )
        TaskFeedUiState(
            headerTitle = activeList?.title ?: EnsureDefaultListUseCase.DEFAULT_LIST_TITLE,
            totalCount = visible.totalInScope,
            completedCount = visible.completedInScope,
            items = visible.items,
            filter = ctrl.filter,
            sort = ctrl.sort,
            isSearchVisible = ctrl.isSearchVisible,
            searchQuery = ctrl.searchQuery,
            today = today,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = TaskFeedUiState(
            headerTitle = EnsureDefaultListUseCase.DEFAULT_LIST_TITLE,
            today = timeProvider.today(),
        ),
    )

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
        onOpenLists()
    }

    override fun onAddTaskClick() {
        onCreateTask()
    }

    @AssistedFactory
    fun interface Factory {
        fun create(
            componentContext: ComponentContext,
            onOpenTaskEditor: (Task) -> Unit,
            onCreateTask: () -> Unit,
            onOpenLists: () -> Unit,
        ): DefaultTasksComponent
    }
}
