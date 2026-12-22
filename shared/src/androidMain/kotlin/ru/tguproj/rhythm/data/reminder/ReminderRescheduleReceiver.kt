package ru.tguproj.rhythm.data.reminder

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reschedules active task reminders after system protected broadcasts
 * (boot completed, app update, system clock/timezone change, exact alarm permission change).
 */
class ReminderRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED_ACTIONS) return

        val provider = context.applicationContext as? AndroidAppGraphProvider ?: return
        val appGraph = provider.appGraph

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                appGraph.syncTaskRemindersUseCase()
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to reschedule reminders for action=$action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ReminderReschedule"
        private val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
