package ru.tguproj.rhythm.ui.editor

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.coroutines.coroutineScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.domain.model.DeletedTaskBranch
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.repository.TaskRepository
import ru.tguproj.rhythm.domain.usecase.DeleteTaskUseCase
import ru.tguproj.rhythm.domain.usecase.SaveTaskParams
import ru.tguproj.rhythm.domain.usecase.SaveTaskUseCase

@Serializable
sealed interface TaskEditorConfig {
    @Serializable
    data class Create(
        val listId: String,
        val parentTaskId: String? = null,
        val initialDueDateIso: String? = null,
        val initialStarred: Boolean = false,
    ) : TaskEditorConfig

    @Serializable
    data class Edit(
        val taskId: String,
    ) : TaskEditorConfig
}

data class TaskEditorUiState(
    val isExisting: Boolean = false,
    val isSubtask: Boolean = false,
    val isLoaded: Boolean = false,
    val title: String = "",
    val note: String = "",
    val dueDate: LocalDate? = null,
    val isStarred: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val errorMessage: String? = null,
    val today: LocalDate,
) {
    val canSave: Boolean get() = isLoaded && title.isNotBlank()
    val canAddSubtask: Boolean get() = isLoaded && isExisting && !isSubtask
}

interface TaskEditorComponent {
    val state: StateFlow<TaskEditorUiState>
    fun onTitleChanged(title: String)
    fun onNoteChanged(note: String)
    fun onDueDateChanged(date: LocalDate?)
    fun onTodayQuickPick()
    fun onTomorrowQuickPick()
    fun onToggleStar()
    fun onSaveClick()
    fun onAddSubtaskClick()
    fun onRequestDelete()
    fun onDismissDeleteConfirmation()
    fun onConfirmDelete()
    fun onDismiss()
}

@AssistedInject
class DefaultTaskEditorComponent(
    @Assisted componentContext: ComponentContext,
    @Assisted private val config: TaskEditorConfig,
    @Assisted private val onSaved: (task: Task, isNew: Boolean) -> Unit,
    @Assisted private val onCreateSubtask: (parentTask: Task) -> Unit,
    @Assisted private val onDeleted: (DeletedTaskBranch) -> Unit,
    @Assisted private val onDismissed: () -> Unit,
    private val taskRepository: TaskRepository,
    private val saveTaskUseCase: SaveTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val timeProvider: TimeProvider,
    dispatchers: CoroutineDispatchers,
) : TaskEditorComponent, ComponentContext by componentContext {

    private val scope = coroutineScope(dispatchers.mainImmediate + SupervisorJob())

    private var targetListId: String = ""
    private var targetParentTaskId: String? = null
    private var targetTaskId: String? = null
    private var targetIsCompleted: Boolean = false

    private val _state = MutableStateFlow(initialState())
    override val state: StateFlow<TaskEditorUiState> = _state.asStateFlow()

    init {
        when (config) {
            is TaskEditorConfig.Create -> {
                targetListId = config.listId
                targetParentTaskId = config.parentTaskId
            }
            is TaskEditorConfig.Edit -> {
                scope.launch {
                    val existing = taskRepository.getById(config.taskId)
                    if (existing == null) {
                        onDismissed()
                        return@launch
                    }
                    targetTaskId = existing.id
                    targetListId = existing.listId
                    targetParentTaskId = existing.parentTaskId
                    targetIsCompleted = existing.isCompleted
                    _state.update {
                        it.copy(
                            isExisting = true,
                            isSubtask = existing.parentTaskId != null,
                            isLoaded = true,
                            title = existing.title,
                            note = existing.note,
                            dueDate = existing.dueDate,
                            isStarred = existing.isStarred,
                        )
                    }
                }
            }
        }
    }

    private fun initialState(): TaskEditorUiState {
        val today = timeProvider.today()
        return when (config) {
            is TaskEditorConfig.Create -> TaskEditorUiState(
                isExisting = false,
                isSubtask = config.parentTaskId != null,
                isLoaded = true,
                dueDate = config.initialDueDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                isStarred = config.initialStarred,
                today = today,
            )
            is TaskEditorConfig.Edit -> TaskEditorUiState(
                isExisting = true,
                isLoaded = false,
                today = today,
            )
        }
    }

    override fun onTitleChanged(title: String) {
        _state.update { it.copy(title = title, errorMessage = null) }
    }

    override fun onNoteChanged(note: String) {
        _state.update { it.copy(note = note) }
    }

    override fun onDueDateChanged(date: LocalDate?) {
        _state.update { it.copy(dueDate = date) }
    }

    override fun onTodayQuickPick() {
        _state.update { it.copy(dueDate = timeProvider.today()) }
    }

    override fun onTomorrowQuickPick() {
        _state.update { it.copy(dueDate = timeProvider.today().plus(1, DateTimeUnit.DAY)) }
    }

    override fun onToggleStar() {
        _state.update { it.copy(isStarred = !it.isStarred) }
    }

    override fun onSaveClick() {
        val current = _state.value
        if (!current.canSave) return
        scope.launch {
            saveCurrentTask(current)
                .onSuccess { saved -> onSaved(saved, config is TaskEditorConfig.Create) }
                .onFailure { error ->
                    _state.update { it.copy(errorMessage = error.message ?: "Не удалось сохранить задачу") }
                }
        }
    }

    override fun onAddSubtaskClick() {
        val current = _state.value
        if (!current.canAddSubtask || !current.canSave) return
        scope.launch {
            saveCurrentTask(current)
                .onSuccess { savedParent -> onCreateSubtask(savedParent) }
                .onFailure { error ->
                    _state.update { it.copy(errorMessage = error.message ?: "Не удалось сохранить задачу") }
                }
        }
    }

    override fun onRequestDelete() {
        if (!_state.value.isExisting) return
        _state.update { it.copy(showDeleteConfirmation = true) }
    }

    override fun onDismissDeleteConfirmation() {
        _state.update { it.copy(showDeleteConfirmation = false) }
    }

    override fun onConfirmDelete() {
        val id = targetTaskId ?: return
        scope.launch {
            val deleted = deleteTaskUseCase(id)
            _state.update { it.copy(showDeleteConfirmation = false) }
            if (deleted != null) {
                onDeleted(deleted)
            } else {
                onDismissed()
            }
        }
    }

    override fun onDismiss() {
        onDismissed()
    }

    private suspend fun saveCurrentTask(current: TaskEditorUiState): Result<Task> =
        saveTaskUseCase(
            SaveTaskParams(
                id = targetTaskId,
                listId = targetListId,
                parentTaskId = targetParentTaskId,
                title = current.title,
                note = current.note,
                isCompleted = targetIsCompleted,
                isStarred = current.isStarred,
                dueDate = current.dueDate,
            ),
        )

    @AssistedFactory
    fun interface Factory {
        fun create(
            componentContext: ComponentContext,
            config: TaskEditorConfig,
            onSaved: (task: Task, isNew: Boolean) -> Unit,
            onCreateSubtask: (parentTask: Task) -> Unit,
            onDeleted: (DeletedTaskBranch) -> Unit,
            onDismissed: () -> Unit,
        ): DefaultTaskEditorComponent
    }
}
