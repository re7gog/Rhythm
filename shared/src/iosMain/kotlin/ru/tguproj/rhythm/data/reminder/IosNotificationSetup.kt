package ru.tguproj.rhythm.data.reminder

import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationDefaultActionIdentifier
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import ru.tguproj.rhythm.di.IosAppContainer

private class RhythmNotificationCenterDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {

    private val delegateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @ObjCSignatureOverride
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit,
    ) {
        withCompletionHandler(
            UNNotificationPresentationOptionBanner or
                UNNotificationPresentationOptionList or
                UNNotificationPresentationOptionSound,
        )
    }

    @ObjCSignatureOverride
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit,
    ) {
        val taskId = (didReceiveNotificationResponse.notification.request.content.userInfo[IosReminderConstants.USER_INFO_TASK_ID] as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        if (taskId == null) {
            withCompletionHandler()
            return
        }

        val appGraph = IosAppContainer.appGraph
        when (didReceiveNotificationResponse.actionIdentifier) {
            IosReminderConstants.ACTION_COMPLETE_TASK -> {
                delegateScope.launch {
                    try {
                        appGraph.completeTaskFromNotificationUseCase(taskId)
                    } finally {
                        dispatch_async(dispatch_get_main_queue()) {
                            withCompletionHandler()
                        }
                    }
                }
            }

            UNNotificationDefaultActionIdentifier -> {
                appGraph.pendingTaskNavigator.requestOpenTask(taskId)
                withCompletionHandler()
            }

            else -> {
                withCompletionHandler()
            }
        }
    }
}

private var installedDelegate: RhythmNotificationCenterDelegate? = null

fun initializeIosNotifications() {
    // Ensure AppGraph is initialized and delegate is retained strongly before launch finishes
    IosAppContainer.appGraph
    val center = UNUserNotificationCenter.currentNotificationCenter()
    IosReminderConstants.registerNotificationCategories(center)
    if (installedDelegate == null) {
        val delegate = RhythmNotificationCenterDelegate()
        installedDelegate = delegate
        center.delegate = delegate
    }
}

fun onIosAppDidBecomeActive() {
    IosAppContainer.appGraph.appForegroundSignals.notifyAppResumed()
}
