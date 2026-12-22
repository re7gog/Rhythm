package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler
import ru.tguproj.rhythm.domain.repository.TaskRepository

@Inject
class SyncTaskRemindersUseCase(
    private val taskRepository: TaskRepository,
    private val taskReminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke() {
        val nowMillis = timeProvider.nowMillis()
        val activeFutureTasks = taskRepository.getAllTasks().filter { task ->
            val reminderAt = task.reminderAt
            !task.isCompleted &&
                reminderAt != null &&
                timeProvider.localDateTimeToEpochMillis(reminderAt) > nowMillis
        }
        taskReminderScheduler.rescheduleAll(activeFutureTasks)
    }
}
