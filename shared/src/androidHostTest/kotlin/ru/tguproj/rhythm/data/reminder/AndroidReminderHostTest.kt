package ru.tguproj.rhythm.data.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import ru.tguproj.rhythm.domain.model.ReminderScheduleOutcome
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.TIRAMISU])
class AndroidReminderHostTest {

    private class FixedTimeProvider(
        private val now: LocalDateTime = LocalDateTime(2026, 12, 22, 12, 0),
    ) : TimeProvider {
        override fun nowMillis(): Long = now.toInstant(TimeZone.UTC).toEpochMilliseconds()
        override fun today(): LocalDate = now.date
        override fun nowLocalDateTime(): LocalDateTime = now
        override fun localDateTimeToEpochMillis(dateTime: LocalDateTime): Long =
            dateTime.toInstant(TimeZone.UTC).toEpochMilliseconds()
        override fun epochMillisToLocalDateTime(epochMillis: Long): LocalDateTime =
            Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.UTC)
    }

    @Test
    fun androidReminderContractValidatesOpenTaskIntents() {
        val validIntent = Intent(AndroidReminderContract.ACTION_OPEN_TASK).apply {
            putExtra(AndroidReminderContract.EXTRA_OPEN_TASK_ID, "task-42")
        }
        assertEquals("task-42", AndroidReminderContract.extractValidatedOpenTaskId(validIntent))

        val wrongAction = Intent(Intent.ACTION_VIEW).apply {
            putExtra(AndroidReminderContract.EXTRA_OPEN_TASK_ID, "task-42")
        }
        assertNull(AndroidReminderContract.extractValidatedOpenTaskId(wrongAction))

        val blankId = Intent(AndroidReminderContract.ACTION_OPEN_TASK).apply {
            putExtra(AndroidReminderContract.EXTRA_OPEN_TASK_ID, "   ")
        }
        assertNull(AndroidReminderContract.extractValidatedOpenTaskId(blankId))

        val oversizedId = Intent(AndroidReminderContract.ACTION_OPEN_TASK).apply {
            putExtra(AndroidReminderContract.EXTRA_OPEN_TASK_ID, "a".repeat(200))
        }
        assertNull(AndroidReminderContract.extractValidatedOpenTaskId(oversizedId))
    }

    @Test
    fun androidTaskReminderSchedulerSchedulesExactFallbackAndCancelsAlarm() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val timeProvider = FixedTimeProvider()
        val scheduler = AndroidTaskReminderScheduler(context, timeProvider)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = shadowOf(alarmManager)

        val task = Task(
            id = "task-1",
            listId = "list-1",
            title = "Зарядить часы",
            reminderAt = LocalDateTime(2026, 12, 22, 14, 0),
        )

        // Exact alarm permitted -> SCHEDULED_EXACT
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val exactOutcome = scheduler.schedule(task)
        assertEquals(ReminderScheduleOutcome.SCHEDULED_EXACT, exactOutcome)
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
        assertEquals(
            timeProvider.localDateTimeToEpochMillis(task.reminderAt!!),
            shadowAlarmManager.scheduledAlarms.single().triggerAtMs,
        )

        // Cancel removes scheduled alarm
        scheduler.cancel(task.id)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // Exact alarm denied -> graceful fallback to SCHEDULED_INEXACT
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val inexactOutcome = scheduler.schedule(task)
        assertEquals(ReminderScheduleOutcome.SCHEDULED_INEXACT, inexactOutcome)
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
    }

    @Test
    fun androidNotificationDisplayerPostsNotificationWithCompleteActionAndCancelsByTag() {
        val context = RuntimeEnvironment.getApplication()
        val app = shadowOf(context)
        app.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val shadowNotificationManager = shadowOf(notificationManager)
        shadowNotificationManager.setNotificationsEnabled(true)

        val task = Task(
            id = "task-notify-1",
            listId = "list-1",
            title = "Отправить отчёт",
            note = "Не забыть графики",
            reminderAt = LocalDateTime(2026, 12, 22, 14, 0),
        )

        AndroidNotificationDisplayer.showTaskReminder(context, task)

        val posted = shadowNotificationManager.getNotification(
            task.id,
            AndroidReminderContract.NOTIFICATION_ID_TASK,
        )
        assertNotNull(posted)
        assertEquals("Отправить отчёт", posted.extras.getString("android.title"))
        assertEquals("Не забыть графики", posted.extras.getString("android.text"))
        assertEquals(1, posted.actions.size)
        assertEquals("Выполнено", posted.actions.first().title.toString())

        AndroidNotificationDisplayer.cancelNotification(context, task.id)
        assertNull(
            shadowNotificationManager.getNotification(
                task.id,
                AndroidReminderContract.NOTIFICATION_ID_TASK,
            ),
        )
    }
}
