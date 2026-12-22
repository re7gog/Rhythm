package ru.tguproj.rhythm.ui.lists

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
import ru.tguproj.rhythm.domain.model.TaskList
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository
import ru.tguproj.rhythm.domain.usecase.CreateTaskListUseCase

data class TaskListItemUi(
    val list: TaskList,
    val activeTasksCount: Int,
    val isSelected: Boolean,
)

data class TaskListsUiState(
    val lists: List<TaskListItemUi> = emptyList(),
    val newListTitle: String = "",
    val errorMessage: String? = null,
) {
    val canCreate: Boolean get() = newListTitle.isNotBlank()
}

interface TaskListsComponent {
    val state: StateFlow<TaskListsUiState>
    fun onSelectList(listId: String)
    fun onNewListTitleChanged(title: String)
    fun onCreateListClick()
    fun onDismiss()
}

@AssistedInject
class DefaultTaskListsComponent(
    @Assisted componentContext: ComponentContext,
    @Assisted private val onListActivated: () -> Unit,
    @Assisted private val onDismissed: () -> Unit,
    private val taskListRepository: TaskListRepository,
    private val taskRepository: TaskRepository,
    private val preferencesRepository: PreferencesRepository,
    private val createTaskListUseCase: CreateTaskListUseCase,
    dispatchers: CoroutineDispatchers,
) : TaskListsComponent, ComponentContext by componentContext {

    private data class DraftState(
        val newListTitle: String = "",
        val errorMessage: String? = null,
    )

    private val scope = coroutineScope(dispatchers.mainImmediate + SupervisorJob())
    private val draft = MutableStateFlow(DraftState())

    override val state: StateFlow<TaskListsUiState> = combine(
        taskListRepository.observeLists(),
        taskRepository.observeAllTasks(),
        preferencesRepository.observePreferences(),
        draft,
    ) { lists, tasks, prefs, currentDraft ->
        val completedIds = tasks.asSequence()
            .filter { it.isCompleted }
            .map { it.id }
            .toSet()

        val items = lists.map { list ->
            val activeCount = tasks.count { task ->
                task.listId == list.id &&
                    !task.isCompleted &&
                    task.parentTaskId !in completedIds
            }
            TaskListItemUi(
                list = list,
                activeTasksCount = activeCount,
                isSelected = list.id == prefs.activeListId,
            )
        }

        TaskListsUiState(
            lists = items,
            newListTitle = currentDraft.newListTitle,
            errorMessage = currentDraft.errorMessage,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = TaskListsUiState(),
    )

    override fun onSelectList(listId: String) {
        scope.launch {
            preferencesRepository.setActiveListId(listId)
            onListActivated()
        }
    }

    override fun onNewListTitleChanged(title: String) {
        draft.update { it.copy(newListTitle = title, errorMessage = null) }
    }

    override fun onCreateListClick() {
        val rawTitle = draft.value.newListTitle
        if (rawTitle.isBlank()) return
        scope.launch {
            createTaskListUseCase(rawTitle)
                .onSuccess {
                    draft.update { DraftState() }
                    onListActivated()
                }
                .onFailure { error ->
                    draft.update { it.copy(errorMessage = error.message ?: "Не удалось создать список") }
                }
        }
    }

    override fun onDismiss() {
        onDismissed()
    }

    @AssistedFactory
    fun interface Factory {
        fun create(
            componentContext: ComponentContext,
            onListActivated: () -> Unit,
            onDismissed: () -> Unit,
        ): DefaultTaskListsComponent
    }
}
