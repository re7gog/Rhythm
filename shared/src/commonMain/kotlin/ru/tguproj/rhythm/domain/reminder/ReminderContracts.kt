package ru.tguproj.rhythm.domain.reminder

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.domain.model.ReminderScheduleOutcome
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider

interface TaskReminderScheduler {
    suspend fun schedule(task: Task): ReminderScheduleOutcome
    suspend fun cancel(taskId: String)
    suspend fun rescheduleAll(activeFutureTasks: List<Task>)
}

interface NotificationPermissionController {
    suspend fun getPermissionStatus(): NotificationPermissionStatus
    suspend fun requestPermission(): NotificationPermissionStatus
    fun openNotificationSettings()
    fun canScheduleExactAlarms(): Boolean = true
    fun openExactAlarmSettings() {}
}

interface ReminderPlatformFactory {
    fun createScheduler(timeProvider: TimeProvider): TaskReminderScheduler
    fun createPermissionController(): NotificationPermissionController
}

interface PendingTaskNavigator {
    val pendingTaskId: StateFlow<String?>
    fun requestOpenTask(taskId: String)
    fun consumePendingTask(taskId: String)
}

interface AppForegroundSignals {
    val resumed: Flow<Unit>
    fun notifyAppResumed()
}
