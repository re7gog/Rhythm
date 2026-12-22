package ru.tguproj.rhythm.data.reminder

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.datetime.number
import platform.Foundation.NSDateComponents
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenNotificationSettingsURLString
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationAction
import platform.UserNotifications.UNNotificationActionOptionNone
import platform.UserNotifications.UNNotificationCategory
import platform.UserNotifications.UNNotificationCategoryOptionNone
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.domain.model.ReminderScheduleOutcome
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.NotificationPermissionController
import ru.tguproj.rhythm.domain.reminder.ReminderPlatformFactory
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler
import kotlin.coroutines.resume

internal object IosReminderConstants {
    const val CATEGORY_TASK_REMINDER = "RHYTHM_TASK_REMINDER"
    const val ACTION_COMPLETE_TASK = "RHYTHM_COMPLETE_TASK"
    const val USER_INFO_TASK_ID = "task_id"
    const val REQUEST_ID_PREFIX = "rhythm_task_"

    fun requestIdFor(taskId: String): String = "$REQUEST_ID_PREFIX$taskId"

    fun registerNotificationCategories(center: UNUserNotificationCenter = UNUserNotificationCenter.currentNotificationCenter()) {
        val completeAction = UNNotificationAction.actionWithIdentifier(
            identifier = ACTION_COMPLETE_TASK,
            title = "Выполнено",
            options = UNNotificationActionOptionNone,
        )
        val category = UNNotificationCategory.categoryWithIdentifier(
            identifier = CATEGORY_TASK_REMINDER,
            actions = listOf(completeAction),
            intentIdentifiers = emptyList<Any>(),
            options = UNNotificationCategoryOptionNone,
        )
        center.setNotificationCategories(setOf(category))
    }
}

class IosNotificationPermissionController : NotificationPermissionController {

    private val center: UNUserNotificationCenter
        get() = UNUserNotificationCenter.currentNotificationCenter()

    override suspend fun getPermissionStatus(): NotificationPermissionStatus =
        suspendCancellableCoroutine { continuation ->
            center.getNotificationSettingsWithCompletionHandler { settings ->
                val status = when (settings?.authorizationStatus) {
                    UNAuthorizationStatusAuthorized,
                    UNAuthorizationStatusProvisional,
                    UNAuthorizationStatusEphemeral,
                    -> NotificationPermissionStatus.GRANTED

                    UNAuthorizationStatusNotDetermined -> NotificationPermissionStatus.NOT_DETERMINED
                    UNAuthorizationStatusDenied -> NotificationPermissionStatus.DENIED_PERMANENTLY
                    else -> NotificationPermissionStatus.NOT_DETERMINED
                }
                if (continuation.isActive) {
                    continuation.resume(status)
                }
            }
        }

    override suspend fun requestPermission(): NotificationPermissionStatus {
        val current = getPermissionStatus()
        if (current == NotificationPermissionStatus.GRANTED ||
            current == NotificationPermissionStatus.DENIED_PERMANENTLY
        ) {
            return current
        }

        IosReminderConstants.registerNotificationCategories(center)
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        return suspendCancellableCoroutine { continuation ->
            center.requestAuthorizationWithOptions(options = options) { granted, _ ->
                if (continuation.isActive) {
                    continuation.resume(
                        if (granted) {
                            NotificationPermissionStatus.GRANTED
                        } else {
                            NotificationPermissionStatus.DENIED_PERMANENTLY
                        },
                    )
                }
            }
        }
    }

    override fun openNotificationSettings() {
        dispatch_async(dispatch_get_main_queue()) {
            val primaryUrl = NSURL.URLWithString(UIApplicationOpenNotificationSettingsURLString)
            val fallbackUrl = NSURL.URLWithString(UIApplicationOpenSettingsURLString)
            val targetUrl = primaryUrl ?: fallbackUrl ?: return@dispatch_async
            UIApplication.sharedApplication.openURL(
                url = targetUrl,
                options = emptyMap<Any?, Any>(),
                completionHandler = null,
            )
        }
    }

    override fun canScheduleExactAlarms(): Boolean = true
}

class IosTaskReminderScheduler(
    private val timeProvider: TimeProvider,
    private val permissionController: IosNotificationPermissionController,
) : TaskReminderScheduler {

    private val center: UNUserNotificationCenter
        get() = UNUserNotificationCenter.currentNotificationCenter()

    override suspend fun schedule(task: Task): ReminderScheduleOutcome {
        val reminderAt = task.reminderAt
        if (task.isCompleted || reminderAt == null) {
            cancel(task.id)
            return ReminderScheduleOutcome.SKIPPED_PAST_OR_INACTIVE
        }

        val triggerMillis = timeProvider.localDateTimeToEpochMillis(reminderAt)
        if (triggerMillis <= timeProvider.nowMillis()) {
            cancel(task.id)
            return ReminderScheduleOutcome.SKIPPED_PAST_OR_INACTIVE
        }

        if (permissionController.getPermissionStatus() != NotificationPermissionStatus.GRANTED) {
            return ReminderScheduleOutcome.PERMISSION_REQUIRED
        }

        IosReminderConstants.registerNotificationCategories(center)

        val content = UNMutableNotificationContent().apply {
            setTitle(task.title)
            setBody(task.note.trim().ifEmpty { "Напоминание о задаче" })
            setSound(UNNotificationSound.defaultSound())
            setCategoryIdentifier(IosReminderConstants.CATEGORY_TASK_REMINDER)
            setUserInfo(mapOf(IosReminderConstants.USER_INFO_TASK_ID to task.id))
        }

        val components = NSDateComponents().apply {
            year = reminderAt.year.toLong()
            month = reminderAt.month.number.toLong()
            day = reminderAt.day.toLong()
            hour = reminderAt.hour.toLong()
            minute = reminderAt.minute.toLong()
            second = reminderAt.second.toLong()
        }

        val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
            dateComponents = components,
            repeats = false,
        )
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = IosReminderConstants.requestIdFor(task.id),
            content = content,
            trigger = trigger,
        )

        return suspendCancellableCoroutine { continuation ->
            center.addNotificationRequest(request) { error ->
                if (continuation.isActive) {
                    continuation.resume(
                        if (error == null) {
                            ReminderScheduleOutcome.SCHEDULED_EXACT
                        } else {
                            ReminderScheduleOutcome.FAILED
                        },
                    )
                }
            }
        }
    }

    override suspend fun cancel(taskId: String) {
        val identifier = IosReminderConstants.requestIdFor(taskId)
        center.removePendingNotificationRequestsWithIdentifiers(listOf(identifier))
        center.removeDeliveredNotificationsWithIdentifiers(listOf(identifier))
    }

    override suspend fun rescheduleAll(activeFutureTasks: List<Task>) {
        if (permissionController.getPermissionStatus() != NotificationPermissionStatus.GRANTED) {
            return
        }
        center.removeAllPendingNotificationRequests()
        activeFutureTasks.forEach { task ->
            schedule(task)
        }
    }
}

class IosReminderPlatformFactory : ReminderPlatformFactory {
    private val permissionController = IosNotificationPermissionController()

    override fun createScheduler(timeProvider: TimeProvider): TaskReminderScheduler =
        IosTaskReminderScheduler(
            timeProvider = timeProvider,
            permissionController = permissionController,
        )

    override fun createPermissionController(): NotificationPermissionController =
        permissionController
}
