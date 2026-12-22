package ru.tguproj.rhythm.data.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.shared.R

object AndroidNotificationDisplayer {
    private const val TAG = "RhythmNotifications"
    private const val SALT_OPEN = 11
    private const val SALT_COMPLETE = 23

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            AndroidReminderContract.CHANNEL_ID,
            AndroidReminderContract.CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = AndroidReminderContract.CHANNEL_DESCRIPTION
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostNotifications(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    fun showTaskReminder(context: Context, task: Task) {
        if (!canPostNotifications(context)) return
        val appContext = context.applicationContext
        ensureChannel(appContext)

        val provider = appContext as? AndroidAppGraphProvider
        val openIntent = provider?.createOpenTaskIntent(appContext, task.id)
            ?: appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)?.apply {
                action = AndroidReminderContract.ACTION_OPEN_TASK
                data = AndroidReminderContract.openUri(task.id)
                putExtra(AndroidReminderContract.EXTRA_OPEN_TASK_ID, task.id)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }

        val contentPendingIntent = openIntent?.let { intent ->
            PendingIntent.getActivity(
                appContext,
                AndroidReminderContract.requestCode(task.id, SALT_OPEN),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val completeIntent = Intent(appContext, ReminderAlarmReceiver::class.java).apply {
            action = AndroidReminderContract.ACTION_COMPLETE_TASK
            data = AndroidReminderContract.completeUri(task.id)
            putExtra(AndroidReminderContract.EXTRA_TASK_ID, task.id)
        }
        val completePendingIntent = PendingIntent.getBroadcast(
            appContext,
            AndroidReminderContract.requestCode(task.id, SALT_COMPLETE),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val bodyText = task.note.trim().ifEmpty { "Напоминание о задаче" }
        val builder = NotificationCompat.Builder(appContext, AndroidReminderContract.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(task.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setShowWhen(true)
            .addAction(0, "Выполнено", completePendingIntent)

        if (contentPendingIntent != null) {
            builder.setContentIntent(contentPendingIntent)
        }

        try {
            NotificationManagerCompat.from(appContext).notify(
                task.id,
                AndroidReminderContract.NOTIFICATION_ID_TASK,
                builder.build(),
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to post notification: permission missing", e)
        }
    }

    fun cancelNotification(context: Context, taskId: String) {
        NotificationManagerCompat.from(context.applicationContext)
            .cancel(taskId, AndroidReminderContract.NOTIFICATION_ID_TASK)
    }
}
