package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler
import ru.tguproj.rhythm.domain.repository.TaskRepository

@Inject
class CompleteTaskFromNotificationUseCase(
    private val taskRepository: TaskRepository,
    private val taskReminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(taskId: String): Boolean {
        if (taskId.isBlank()) return false
        taskReminderScheduler.cancel(taskId)
        val existing = taskRepository.getById(taskId) ?: return false
        if (existing.isCompleted) return true
        taskRepository.upsert(
            existing.copy(
                isCompleted = true,
                updatedAt = timeProvider.nowMillis(),
            ),
        )
        return true
    }
}
