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
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.domain.model.DeletedTaskBranch
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.AppForegroundSignals
import ru.tguproj.rhythm.domain.reminder.NotificationPermissionController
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
    val reminderAt: LocalDateTime? = null,
    val isStarred: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val errorMessage: String? = null,
    val reminderErrorMessage: String? = null,
    val notificationPermissionStatus: NotificationPermissionStatus = NotificationPermissionStatus.NOT_DETERMINED,
    val canScheduleExactAlarms: Boolean = true,
    val showPermissionRationaleDialog: Boolean = false,
    val showPermissionDeniedDialog: Boolean = false,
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
    fun onReminderToggled(enabled: Boolean)
    fun onReminderDateChanged(date: LocalDate)
    fun onReminderTimeChanged(hour: Int, minute: Int)
    fun onReminderInOneMinuteQuickPick()
    fun onReminderInOneHourQuickPick()
    fun onReminderTomorrowMorningQuickPick()
    fun onRequestNotificationPermissionClick()
    fun onConfirmPermissionRationale()
    fun onDismissPermissionRationale()
    fun onDismissPermissionDeniedDialog()
    fun onOpenNotificationSettingsClick()
    fun onOpenExactAlarmSettingsClick()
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
    private val notificationPermissionController: NotificationPermissionController,
    private val appForegroundSignals: AppForegroundSignals,
    private val timeProvider: TimeProvider,
    dispatchers: CoroutineDispatchers,
) : TaskEditorComponent, ComponentContext by componentContext {

    private val scope = coroutineScope(dispatchers.mainImmediate + SupervisorJob())

    private var targetListId: String = ""
    private var targetParentTaskId: String? = null
    private var targetTaskId: String? = null
    private var targetIsCompleted: Boolean = false
    private var initialReminderAt: LocalDateTime? = null

    private val _state = MutableStateFlow(initialState())
    override val state: StateFlow<TaskEditorUiState> = _state.asStateFlow()

    init {
        scope.launch {
            refreshPermissionStatus()
        }
        scope.launch {
            appForegroundSignals.resumed.collect {
                refreshPermissionStatus()
            }
        }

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
                    initialReminderAt = existing.reminderAt
                    _state.update {
                        it.copy(
                            isExisting = true,
                            isSubtask = existing.parentTaskId != null,
                            isLoaded = true,
                            title = existing.title,
                            note = existing.note,
                            dueDate = existing.dueDate,
                            reminderAt = existing.reminderAt,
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
                canScheduleExactAlarms = notificationPermissionController.canScheduleExactAlarms(),
                today = today,
            )
            is TaskEditorConfig.Edit -> TaskEditorUiState(
                isExisting = true,
                isLoaded = false,
                canScheduleExactAlarms = notificationPermissionController.canScheduleExactAlarms(),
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

    override fun onReminderToggled(enabled: Boolean) {
        if (!enabled) {
            _state.update {
                it.copy(
                    reminderAt = null,
                    reminderErrorMessage = null,
                    showPermissionRationaleDialog = false,
                    showPermissionDeniedDialog = false,
                )
            }
            return
        }

        val defaultReminder = computeDefaultReminder()
        _state.update {
            it.copy(
                reminderAt = defaultReminder,
                reminderErrorMessage = null,
            )
        }

        scope.launch {
            ensureNotificationPermissionInteractive()
        }
    }

    override fun onReminderDateChanged(date: LocalDate) {
        _state.update { current ->
            val currentTime = current.reminderAt?.time ?: LocalTime(9, 0)
            current.copy(
                reminderAt = LocalDateTime(date, LocalTime(currentTime.hour, currentTime.minute)),
                reminderErrorMessage = null,
            )
        }
    }

    override fun onReminderTimeChanged(hour: Int, minute: Int) {
        _state.update { current ->
            val currentDate = current.reminderAt?.date ?: current.dueDate ?: timeProvider.today()
            current.copy(
                reminderAt = LocalDateTime(currentDate, LocalTime(hour, minute)),
                reminderErrorMessage = null,
            )
        }
    }

    override fun onReminderInOneMinuteQuickPick() {
        val target = timeProvider.epochMillisToLocalDateTime(timeProvider.nowMillis() + ONE_MINUTE_MILLIS)
        _state.update {
            it.copy(
                reminderAt = target,
                reminderErrorMessage = null,
            )
        }
    }

    override fun onReminderInOneHourQuickPick() {
        val target = timeProvider.epochMillisToLocalDateTime(timeProvider.nowMillis() + ONE_HOUR_MILLIS)
        _state.update {
            it.copy(
                reminderAt = LocalDateTime(target.date, LocalTime(target.hour, target.minute)),
                reminderErrorMessage = null,
            )
        }
    }

    override fun onReminderTomorrowMorningQuickPick() {
        val tomorrow = timeProvider.today().plus(1, DateTimeUnit.DAY)
        _state.update {
            it.copy(
                reminderAt = LocalDateTime(tomorrow, LocalTime(9, 0)),
                reminderErrorMessage = null,
            )
        }
    }

    override fun onRequestNotificationPermissionClick() {
        scope.launch {
            ensureNotificationPermissionInteractive()
        }
    }

    override fun onConfirmPermissionRationale() {
        _state.update { it.copy(showPermissionRationaleDialog = false) }
        scope.launch {
            requestPermissionAndUpdateState()
        }
    }

    override fun onDismissPermissionRationale() {
        _state.update { it.copy(showPermissionRationaleDialog = false) }
    }

    override fun onDismissPermissionDeniedDialog() {
        _state.update { it.copy(showPermissionDeniedDialog = false) }
    }

    override fun onOpenNotificationSettingsClick() {
        _state.update { it.copy(showPermissionDeniedDialog = false) }
        notificationPermissionController.openNotificationSettings()
    }

    override fun onOpenExactAlarmSettingsClick() {
        notificationPermissionController.openExactAlarmSettings()
    }

    override fun onToggleStar() {
        _state.update { it.copy(isStarred = !it.isStarred) }
    }

    override fun onSaveClick() {
        val current = _state.value
        if (!current.canSave) return

        val reminderAt = current.reminderAt
        val reminderChanged = reminderAt != initialReminderAt
        if (!targetIsCompleted &&
            reminderAt != null &&
            (config is TaskEditorConfig.Create || reminderChanged) &&
            timeProvider.localDateTimeToEpochMillis(reminderAt) <= timeProvider.nowMillis()
        ) {
            _state.update { it.copy(reminderErrorMessage = "Выберите время напоминания в будущем") }
            return
        }

        scope.launch {
            if (!targetIsCompleted && reminderAt != null) {
                val status = notificationPermissionController.getPermissionStatus()
                if (status == NotificationPermissionStatus.NOT_DETERMINED) {
                    val requested = notificationPermissionController.requestPermission()
                    _state.update {
                        it.copy(
                            notificationPermissionStatus = requested,
                            canScheduleExactAlarms = notificationPermissionController.canScheduleExactAlarms(),
                        )
                    }
                }
            }

            saveCurrentTask(_state.value)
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

    private fun computeDefaultReminder(): LocalDateTime {
        val today = timeProvider.today()
        val dueDate = _state.value.dueDate
        if (dueDate != null && dueDate > today) {
            return LocalDateTime(dueDate, LocalTime(9, 0))
        }
        val inOneHour = timeProvider.epochMillisToLocalDateTime(timeProvider.nowMillis() + ONE_HOUR_MILLIS)
        return LocalDateTime(inOneHour.date, LocalTime(inOneHour.hour, inOneHour.minute))
    }

    private suspend fun refreshPermissionStatus() {
        val status = notificationPermissionController.getPermissionStatus()
        val exactAlarms = notificationPermissionController.canScheduleExactAlarms()
        _state.update { current ->
            current.copy(
                notificationPermissionStatus = status,
                canScheduleExactAlarms = exactAlarms,
                showPermissionDeniedDialog = if (status == NotificationPermissionStatus.GRANTED) {
                    false
                } else {
                    current.showPermissionDeniedDialog
                },
            )
        }
    }

    private suspend fun ensureNotificationPermissionInteractive() {
        val status = notificationPermissionController.getPermissionStatus()
        val exactAlarms = notificationPermissionController.canScheduleExactAlarms()
        _state.update {
            it.copy(
                notificationPermissionStatus = status,
                canScheduleExactAlarms = exactAlarms,
            )
        }
        when (status) {
            NotificationPermissionStatus.GRANTED -> Unit
            NotificationPermissionStatus.NOT_DETERMINED -> requestPermissionAndUpdateState()
            NotificationPermissionStatus.DENIED -> {
                _state.update { it.copy(showPermissionRationaleDialog = true) }
            }
            NotificationPermissionStatus.DENIED_PERMANENTLY -> {
                _state.update { it.copy(showPermissionDeniedDialog = true) }
            }
        }
    }

    private suspend fun requestPermissionAndUpdateState() {
        val result = notificationPermissionController.requestPermission()
        val exactAlarms = notificationPermissionController.canScheduleExactAlarms()
        _state.update {
            it.copy(
                notificationPermissionStatus = result,
                canScheduleExactAlarms = exactAlarms,
                showPermissionRationaleDialog = false,
                showPermissionDeniedDialog = result == NotificationPermissionStatus.DENIED_PERMANENTLY,
            )
        }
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
                reminderAt = current.reminderAt,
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

    companion object {
        private const val ONE_MINUTE_MILLIS = 60_000L
        private const val ONE_HOUR_MILLIS = 3_600_000L
    }
}
