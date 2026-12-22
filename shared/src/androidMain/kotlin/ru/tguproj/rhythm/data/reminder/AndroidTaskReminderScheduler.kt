package ru.tguproj.rhythm.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import ru.tguproj.rhythm.domain.model.ReminderScheduleOutcome
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler

class AndroidTaskReminderScheduler(
    context: Context,
    private val timeProvider: TimeProvider,
) : TaskReminderScheduler {

    private val appContext = context.applicationContext

    override suspend fun schedule(task: Task): ReminderScheduleOutcome {
        val reminderAt = task.reminderAt
        if (task.isCompleted || reminderAt == null) {
            cancel(task.id)
            return ReminderScheduleOutcome.SKIPPED_PAST_OR_INACTIVE
        }

        val triggerAtMillis = timeProvider.localDateTimeToEpochMillis(reminderAt)
        if (triggerAtMillis <= timeProvider.nowMillis()) {
            cancel(task.id)
            return ReminderScheduleOutcome.SKIPPED_PAST_OR_INACTIVE
        }

        val alarmManager = appContext.getSystemService(AlarmManager::class.java)
            ?: return ReminderScheduleOutcome.FAILED

        AndroidNotificationDisplayer.ensureChannel(appContext)
        val pendingIntent = createAlarmPendingIntent(task.id, createIfMissing = true)
            ?: return ReminderScheduleOutcome.FAILED

        return if (canUseExactAlarms(alarmManager)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
                ReminderScheduleOutcome.SCHEDULED_EXACT
            } catch (e: SecurityException) {
                Log.w(TAG, "Exact alarm denied at runtime; falling back to inexact alarm", e)
                scheduleInexact(alarmManager, triggerAtMillis, pendingIntent)
            }
        } else {
            scheduleInexact(alarmManager, triggerAtMillis, pendingIntent)
        }
    }

    override suspend fun cancel(taskId: String) {
        val alarmManager = appContext.getSystemService(AlarmManager::class.java)
        val existing = createAlarmPendingIntent(taskId, createIfMissing = false)
        if (existing != null) {
            alarmManager?.cancel(existing)
            existing.cancel()
        }
        AndroidNotificationDisplayer.cancelNotification(appContext, taskId)
    }

    override suspend fun rescheduleAll(activeFutureTasks: List<Task>) {
        activeFutureTasks.forEach { task ->
            schedule(task)
        }
    }

    private fun scheduleInexact(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
    ): ReminderScheduleOutcome = try {
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
        ReminderScheduleOutcome.SCHEDULED_INEXACT
    } catch (e: SecurityException) {
        Log.e(TAG, "Failed to schedule inexact alarm", e)
        ReminderScheduleOutcome.FAILED
    }

    private fun canUseExactAlarms(alarmManager: AlarmManager): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

    private fun createAlarmPendingIntent(taskId: String, createIfMissing: Boolean): PendingIntent? {
        val intent = Intent(appContext, ReminderAlarmReceiver::class.java).apply {
            action = AndroidReminderContract.ACTION_FIRE_REMINDER
            data = AndroidReminderContract.fireUri(taskId)
            putExtra(AndroidReminderContract.EXTRA_TASK_ID, taskId)
        }
        val baseFlag = if (createIfMissing) {
            PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_NO_CREATE
        }
        return PendingIntent.getBroadcast(
            appContext,
            AndroidReminderContract.requestCode(taskId, SALT_FIRE),
            intent,
            baseFlag or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val TAG = "AndroidReminderSched"
        private const val SALT_FIRE = 7
    }
}
