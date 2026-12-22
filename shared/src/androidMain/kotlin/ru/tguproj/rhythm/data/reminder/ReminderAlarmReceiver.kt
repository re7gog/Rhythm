package ru.tguproj.rhythm.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Private non-exported receiver handling alarm triggers and notification actions.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != AndroidReminderContract.ACTION_FIRE_REMINDER &&
            action != AndroidReminderContract.ACTION_COMPLETE_TASK
        ) {
            return
        }

        val taskId = AndroidReminderContract.extractValidatedTaskId(intent) ?: return
        val provider = context.applicationContext as? AndroidAppGraphProvider ?: return
        val appGraph = provider.appGraph

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                when (action) {
                    AndroidReminderContract.ACTION_FIRE_REMINDER -> {
                        val task = appGraph.taskRepository.getById(taskId) ?: return@launch
                        val reminderAt = task.reminderAt ?: return@launch
                        if (task.isCompleted) return@launch

                        val timeProvider = appGraph.timeProvider
                        val triggerMillis = timeProvider.localDateTimeToEpochMillis(reminderAt)
                        val nowMillis = timeProvider.nowMillis()
                        if (triggerMillis > nowMillis + EARLY_FIRE_TOLERANCE_MILLIS) {
                            // Task reminder was rescheduled to a later time; ensure the updated alarm is set.
                            appGraph.taskReminderScheduler.schedule(task)
                            return@launch
                        }

                        AndroidNotificationDisplayer.showTaskReminder(context, task)
                    }

                    AndroidReminderContract.ACTION_COMPLETE_TASK -> {
                        appGraph.completeTaskFromNotificationUseCase(taskId)
                    }
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Error handling reminder broadcast for action=$action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ReminderAlarmReceiver"
        private const val EARLY_FIRE_TOLERANCE_MILLIS = 60_000L
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
