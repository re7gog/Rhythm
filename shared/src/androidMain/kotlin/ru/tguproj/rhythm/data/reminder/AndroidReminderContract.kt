package ru.tguproj.rhythm.data.reminder

import android.content.Context
import android.content.Intent
import android.net.Uri
import ru.tguproj.rhythm.di.AppGraph

interface AndroidAppGraphProvider {
    val appGraph: AppGraph
    fun createOpenTaskIntent(context: Context, taskId: String): Intent
}

object AndroidReminderContract {
    const val CHANNEL_ID = "rhythm_task_reminders"
    const val CHANNEL_NAME = "Напоминания о задачах"
    const val CHANNEL_DESCRIPTION = "Уведомления о запланированных задачах"

    const val ACTION_FIRE_REMINDER = "ru.tguproj.rhythm.action.FIRE_REMINDER"
    const val ACTION_COMPLETE_TASK = "ru.tguproj.rhythm.action.COMPLETE_TASK"
    const val ACTION_OPEN_TASK = "ru.tguproj.rhythm.action.OPEN_TASK"

    const val EXTRA_TASK_ID = "ru.tguproj.rhythm.extra.TASK_ID"
    const val EXTRA_OPEN_TASK_ID = "ru.tguproj.rhythm.extra.OPEN_TASK_ID"

    const val NOTIFICATION_ID_TASK = 1001
    private const val MAX_TASK_ID_LENGTH = 128

    fun fireUri(taskId: String): Uri = Uri.parse("rhythm://reminder/fire/${Uri.encode(taskId)}")
    fun completeUri(taskId: String): Uri = Uri.parse("rhythm://reminder/complete/${Uri.encode(taskId)}")
    fun openUri(taskId: String): Uri = Uri.parse("rhythm://reminder/open/${Uri.encode(taskId)}")

    fun requestCode(taskId: String, salt: Int): Int = 31 * taskId.hashCode() + salt

    fun extractValidatedOpenTaskId(intent: Intent?): String? {
        if (intent == null || intent.action != ACTION_OPEN_TASK) return null
        val raw = intent.getStringExtra(EXTRA_OPEN_TASK_ID)?.trim() ?: return null
        if (raw.isEmpty() || raw.length > MAX_TASK_ID_LENGTH) return null
        return raw
    }

    fun extractValidatedTaskId(intent: Intent?): String? {
        val raw = intent?.getStringExtra(EXTRA_TASK_ID)?.trim() ?: return null
        if (raw.isEmpty() || raw.length > MAX_TASK_ID_LENGTH) return null
        return raw
    }
}
