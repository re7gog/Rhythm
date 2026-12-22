package ru.tguproj.rhythm.data.reminder

import android.content.Context
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.NotificationPermissionController
import ru.tguproj.rhythm.domain.reminder.ReminderPlatformFactory
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler

class AndroidReminderPlatformFactory(
    context: Context,
) : ReminderPlatformFactory {
    private val appContext = context.applicationContext

    override fun createScheduler(timeProvider: TimeProvider): TaskReminderScheduler =
        AndroidTaskReminderScheduler(appContext, timeProvider)

    override fun createPermissionController(): NotificationPermissionController =
        AndroidNotificationPermissionController(appContext)
}
