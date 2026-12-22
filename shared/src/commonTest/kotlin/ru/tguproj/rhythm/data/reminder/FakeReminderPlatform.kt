package ru.tguproj.rhythm.data.reminder

import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.domain.model.ReminderScheduleOutcome
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.NotificationPermissionController
import ru.tguproj.rhythm.domain.reminder.ReminderPlatformFactory
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler

class FakeTaskReminderScheduler(
    var nextOutcome: ReminderScheduleOutcome = ReminderScheduleOutcome.SCHEDULED_EXACT,
) : TaskReminderScheduler {
    val scheduledTasks = mutableListOf<Task>()
    val cancelledTaskIds = mutableListOf<String>()
    val rescheduledBatches = mutableListOf<List<Task>>()

    override suspend fun schedule(task: Task): ReminderScheduleOutcome {
        scheduledTasks += task
        return nextOutcome
    }

    override suspend fun cancel(taskId: String) {
        cancelledTaskIds += taskId
    }

    override suspend fun rescheduleAll(activeFutureTasks: List<Task>) {
        rescheduledBatches += activeFutureTasks
    }
}

class FakeNotificationPermissionController(
    var status: NotificationPermissionStatus = NotificationPermissionStatus.GRANTED,
    var requestResult: NotificationPermissionStatus = NotificationPermissionStatus.GRANTED,
    var exactAlarmsEnabled: Boolean = true,
) : NotificationPermissionController {
    var requestCalls = 0
    var openNotificationSettingsCalls = 0
    var openExactAlarmSettingsCalls = 0

    override suspend fun getPermissionStatus(): NotificationPermissionStatus = status

    override suspend fun requestPermission(): NotificationPermissionStatus {
        requestCalls++
        status = requestResult
        return status
    }

    override fun openNotificationSettings() {
        openNotificationSettingsCalls++
    }

    override fun canScheduleExactAlarms(): Boolean = exactAlarmsEnabled

    override fun openExactAlarmSettings() {
        openExactAlarmSettingsCalls++
    }
}

class FakeReminderPlatformFactory(
    val scheduler: FakeTaskReminderScheduler = FakeTaskReminderScheduler(),
    val permissionController: FakeNotificationPermissionController = FakeNotificationPermissionController(),
) : ReminderPlatformFactory {
    override fun createScheduler(timeProvider: TimeProvider): TaskReminderScheduler = scheduler
    override fun createPermissionController(): NotificationPermissionController = permissionController
}
