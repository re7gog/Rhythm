package ru.tguproj.rhythm.ui.root

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.slot.ChildSlot
import com.arkivanov.decompose.router.slot.SlotNavigation
import com.arkivanov.decompose.router.slot.activate
import com.arkivanov.decompose.router.slot.childSlot
import com.arkivanov.decompose.router.slot.dismiss
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.active
import com.arkivanov.decompose.router.stack.bringToFront
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.lifecycle.coroutines.coroutineScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.domain.model.DeletedTaskBranch
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.domain.model.PlannerTab
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.reminder.AppForegroundSignals
import ru.tguproj.rhythm.domain.reminder.NotificationPermissionController
import ru.tguproj.rhythm.domain.reminder.PendingTaskNavigator
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository
import ru.tguproj.rhythm.domain.usecase.EnsureDefaultListUseCase
import ru.tguproj.rhythm.domain.usecase.RestoreTasksUseCase
import ru.tguproj.rhythm.domain.usecase.SyncTaskRemindersUseCase
import ru.tguproj.rhythm.ui.calendar.CalendarComponent
import ru.tguproj.rhythm.ui.calendar.DefaultCalendarComponent
import ru.tguproj.rhythm.ui.editor.DefaultTaskEditorComponent
import ru.tguproj.rhythm.ui.editor.TaskEditorComponent
import ru.tguproj.rhythm.ui.editor.TaskEditorConfig
import ru.tguproj.rhythm.ui.important.DefaultImportantComponent
import ru.tguproj.rhythm.ui.important.ImportantComponent
import ru.tguproj.rhythm.ui.lists.DefaultTaskListsComponent
import ru.tguproj.rhythm.ui.lists.TaskListsComponent
import ru.tguproj.rhythm.ui.tasks.DefaultTasksComponent
import ru.tguproj.rhythm.ui.tasks.TasksComponent

data class RootUiState(
    val isDarkTheme: Boolean = false,
    val activeListId: String? = null,
    val activeListTitle: String = EnsureDefaultListUseCase.DEFAULT_LIST_TITLE,
)

sealed interface RootEvent {
    data class TaskDeleted(val branch: DeletedTaskBranch) : RootEvent
    data object NotificationsDisabled : RootEvent
}

interface RootComponent {
    val state: StateFlow<RootUiState>
    val events: Flow<RootEvent>
    val childStack: Value<ChildStack<*, TabChild>>
    val taskEditorSlot: Value<ChildSlot<*, TaskEditorComponent>>
    val taskListsSlot: Value<ChildSlot<*, TaskListsComponent>>

    fun onTabSelected(tab: PlannerTab)
    fun onOpenListsClick()
    fun onSearchToggleClick()
    fun onToggleThemeClick()
    fun onAddTaskClick()
    fun onUndoDelete(branch: DeletedTaskBranch)
    fun onOpenNotificationSettingsClick()

    sealed interface TabChild {
        val tab: PlannerTab

        data class Tasks(val component: TasksComponent) : TabChild {
            override val tab: PlannerTab = PlannerTab.TASKS
        }

        data class Calendar(val component: CalendarComponent) : TabChild {
            override val tab: PlannerTab = PlannerTab.CALENDAR
        }

        data class Important(val component: ImportantComponent) : TabChild {
            override val tab: PlannerTab = PlannerTab.IMPORTANT
        }
    }
}

@AssistedInject
class DefaultRootComponent(
    @Assisted componentContext: ComponentContext,
    private val tasksFactory: DefaultTasksComponent.Factory,
    private val calendarFactory: DefaultCalendarComponent.Factory,
    private val importantFactory: DefaultImportantComponent.Factory,
    private val taskEditorFactory: DefaultTaskEditorComponent.Factory,
    private val taskListsFactory: DefaultTaskListsComponent.Factory,
    private val taskListRepository: TaskListRepository,
    private val taskRepository: TaskRepository,
    private val preferencesRepository: PreferencesRepository,
    private val ensureDefaultListUseCase: EnsureDefaultListUseCase,
    private val restoreTasksUseCase: RestoreTasksUseCase,
    private val syncTaskRemindersUseCase: SyncTaskRemindersUseCase,
    private val pendingTaskNavigator: PendingTaskNavigator,
    private val appForegroundSignals: AppForegroundSignals,
    private val notificationPermissionController: NotificationPermissionController,
    dispatchers: CoroutineDispatchers,
) : RootComponent, ComponentContext by componentContext {

    @Serializable
    private sealed interface TabConfig {
        @Serializable
        data object Tasks : TabConfig

        @Serializable
        data object Calendar : TabConfig

        @Serializable
        data object Important : TabConfig
    }

    @Serializable
    private data object TaskListsConfig

    private val scope = coroutineScope(dispatchers.mainImmediate + SupervisorJob())
    private val stackNavigation = StackNavigation<TabConfig>()
    private val editorNavigation = SlotNavigation<TaskEditorConfig>()
    private val listsNavigation = SlotNavigation<TaskListsConfig>()

    private val _events = Channel<RootEvent>(Channel.BUFFERED)
    override val events: Flow<RootEvent> = _events.receiveAsFlow()

    override val state: StateFlow<RootUiState> = combine(
        preferencesRepository.observePreferences(),
        taskListRepository.observeLists(),
    ) { prefs, lists ->
        val activeList = lists.firstOrNull { it.id == prefs.activeListId } ?: lists.firstOrNull()
        RootUiState(
            isDarkTheme = prefs.isDarkTheme,
            activeListId = activeList?.id,
            activeListTitle = activeList?.title ?: EnsureDefaultListUseCase.DEFAULT_LIST_TITLE,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = RootUiState(),
    )

    override val childStack: Value<ChildStack<*, RootComponent.TabChild>> = childStack(
        source = stackNavigation,
        serializer = TabConfig.serializer(),
        initialConfiguration = TabConfig.Tasks,
        key = "TabStack",
        handleBackButton = true,
        childFactory = ::createTabChild,
    )

    override val taskEditorSlot: Value<ChildSlot<*, TaskEditorComponent>> = childSlot(
        source = editorNavigation,
        serializer = TaskEditorConfig.serializer(),
        key = "TaskEditorSlot",
        handleBackButton = true,
        childFactory = ::createTaskEditorChild,
    )

    override val taskListsSlot: Value<ChildSlot<*, TaskListsComponent>> = childSlot(
        source = listsNavigation,
        serializer = TaskListsConfig.serializer(),
        key = "TaskListsSlot",
        handleBackButton = true,
        childFactory = ::createTaskListsChild,
    )

    init {
        scope.launch {
            ensureDefaultListUseCase()
            syncTaskRemindersUseCase()
        }
        scope.launch {
            pendingTaskNavigator.pendingTaskId.collect { taskId ->
                if (taskId != null) {
                    val task = taskRepository.getById(taskId)
                    pendingTaskNavigator.consumePendingTask(taskId)
                    if (task != null) {
                        listsNavigation.dismiss()
                        editorNavigation.activate(TaskEditorConfig.Edit(taskId = task.id))
                    }
                }
            }
        }
        scope.launch {
            appForegroundSignals.resumed.collect {
                syncTaskRemindersUseCase()
            }
        }
    }

    private fun createTabChild(
        config: TabConfig,
        context: ComponentContext,
    ): RootComponent.TabChild = when (config) {
        TabConfig.Tasks -> RootComponent.TabChild.Tasks(
            tasksFactory.create(
                componentContext = context,
                onOpenTaskEditor = ::openEditTask,
                onCreateTask = { openCreateTask(initialDueDate = null, initialStarred = false) },
                onOpenLists = ::onOpenListsClick,
            ),
        )
        TabConfig.Calendar -> RootComponent.TabChild.Calendar(
            calendarFactory.create(
                componentContext = context,
                onOpenTaskEditor = ::openEditTask,
                onCreateTaskForDate = { selectedDate ->
                    openCreateTask(initialDueDate = selectedDate, initialStarred = false)
                },
            ),
        )
        TabConfig.Important -> RootComponent.TabChild.Important(
            importantFactory.create(
                componentContext = context,
                onOpenTaskEditor = ::openEditTask,
                onCreateImportantTask = { openCreateTask(initialDueDate = null, initialStarred = true) },
                onOpenLists = ::onOpenListsClick,
            ),
        )
    }

    private fun createTaskEditorChild(
        config: TaskEditorConfig,
        context: ComponentContext,
    ): TaskEditorComponent = taskEditorFactory.create(
        componentContext = context,
        config = config,
        onSaved = ::handleTaskSaved,
        onCreateSubtask = { parentTask ->
            editorNavigation.activate(
                TaskEditorConfig.Create(
                    listId = parentTask.listId,
                    parentTaskId = parentTask.id,
                ),
            )
        },
        onDeleted = { branch ->
            editorNavigation.dismiss()
            _events.trySend(RootEvent.TaskDeleted(branch))
        },
        onDismissed = { editorNavigation.dismiss() },
    )

    private fun createTaskListsChild(
        config: TaskListsConfig,
        context: ComponentContext,
    ): TaskListsComponent = taskListsFactory.create(
        componentContext = context,
        onListActivated = {
            listsNavigation.dismiss()
            stackNavigation.bringToFront(TabConfig.Tasks)
            resetActiveTabFilters()
        },
        onDismissed = { listsNavigation.dismiss() },
    )

    override fun onTabSelected(tab: PlannerTab) {
        val currentChild = childStack.active.instance
        if (tab == PlannerTab.TASKS && currentChild.tab == PlannerTab.TASKS) {
            onOpenListsClick()
            return
        }
        val targetConfig = when (tab) {
            PlannerTab.TASKS -> TabConfig.Tasks
            PlannerTab.CALENDAR -> TabConfig.Calendar
            PlannerTab.IMPORTANT -> TabConfig.Important
        }
        stackNavigation.bringToFront(targetConfig)
        resetActiveTabFilters()
    }

    override fun onOpenListsClick() {
        listsNavigation.activate(TaskListsConfig)
    }

    override fun onSearchToggleClick() {
        when (val active = childStack.active.instance) {
            is RootComponent.TabChild.Tasks -> active.component.onSearchToggled()
            is RootComponent.TabChild.Calendar -> active.component.onSearchToggled()
            is RootComponent.TabChild.Important -> active.component.onSearchToggled()
        }
    }

    override fun onToggleThemeClick() {
        scope.launch {
            preferencesRepository.setDarkTheme(!state.value.isDarkTheme)
        }
    }

    override fun onAddTaskClick() {
        when (val active = childStack.active.instance) {
            is RootComponent.TabChild.Tasks ->
                openCreateTask(initialDueDate = null, initialStarred = false)
            is RootComponent.TabChild.Calendar ->
                openCreateTask(
                    initialDueDate = active.component.currentSelectedDate,
                    initialStarred = false,
                )
            is RootComponent.TabChild.Important ->
                openCreateTask(initialDueDate = null, initialStarred = true)
        }
    }

    override fun onUndoDelete(branch: DeletedTaskBranch) {
        scope.launch {
            restoreTasksUseCase(branch)
        }
    }

    override fun onOpenNotificationSettingsClick() {
        notificationPermissionController.openNotificationSettings()
    }

    private fun openEditTask(task: Task) {
        editorNavigation.activate(TaskEditorConfig.Edit(taskId = task.id))
    }

    private fun openCreateTask(
        initialDueDate: LocalDate?,
        initialStarred: Boolean,
    ) {
        scope.launch {
            val listId = state.value.activeListId ?: ensureDefaultListUseCase().id
            editorNavigation.activate(
                TaskEditorConfig.Create(
                    listId = listId,
                    initialDueDateIso = initialDueDate?.toString(),
                    initialStarred = initialStarred,
                ),
            )
        }
    }

    private fun handleTaskSaved(task: Task, isNew: Boolean) {
        editorNavigation.dismiss()
        if (!task.isCompleted && task.reminderAt != null) {
            scope.launch {
                if (notificationPermissionController.getPermissionStatus() != NotificationPermissionStatus.GRANTED) {
                    _events.trySend(RootEvent.NotificationsDisabled)
                }
            }
        }
        if (!isNew) return

        val active = childStack.active.instance
        val shouldSwitchToTasksTab = when (active) {
            is RootComponent.TabChild.Calendar -> task.dueDate != active.component.currentSelectedDate
            is RootComponent.TabChild.Important -> !task.isStarred
            is RootComponent.TabChild.Tasks -> false
        }

        if (shouldSwitchToTasksTab) {
            scope.launch {
                preferencesRepository.setActiveListId(task.listId)
                stackNavigation.bringToFront(TabConfig.Tasks)
                resetActiveTabFilters()
            }
        } else {
            resetActiveTabFilters()
        }
    }

    private fun resetActiveTabFilters() {
        when (val active = childStack.active.instance) {
            is RootComponent.TabChild.Tasks -> active.component.onResetFilters()
            is RootComponent.TabChild.Calendar -> active.component.onResetFilters()
            is RootComponent.TabChild.Important -> active.component.onResetFilters()
        }
    }

    @AssistedFactory
    fun interface Factory {
        fun create(componentContext: ComponentContext): DefaultRootComponent
    }
}
