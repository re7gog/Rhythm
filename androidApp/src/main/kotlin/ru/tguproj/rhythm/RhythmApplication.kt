package ru.tguproj.rhythm

import android.app.Application
import android.content.Context
import android.content.Intent
import ru.tguproj.rhythm.data.reminder.AndroidAppGraphProvider
import ru.tguproj.rhythm.data.reminder.AndroidNotificationDisplayer
import ru.tguproj.rhythm.data.reminder.AndroidReminderContract
import ru.tguproj.rhythm.di.AppGraph
import ru.tguproj.rhythm.di.createAppGraph

class RhythmApplication : Application(), AndroidAppGraphProvider {
    override val appGraph: AppGraph by lazy(LazyThreadSafetyMode.NONE) {
        createAppGraph(this)
    }

    override fun onCreate() {
        super.onCreate()
        AndroidNotificationDisplayer.ensureChannel(this)
    }

    override fun createOpenTaskIntent(context: Context, taskId: String): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = AndroidReminderContract.ACTION_OPEN_TASK
            data = AndroidReminderContract.openUri(taskId)
            putExtra(AndroidReminderContract.EXTRA_OPEN_TASK_ID, taskId)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
}
