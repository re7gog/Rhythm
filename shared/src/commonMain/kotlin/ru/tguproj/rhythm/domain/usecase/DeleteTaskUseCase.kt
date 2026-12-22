package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import ru.tguproj.rhythm.domain.model.DeletedTaskBranch
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler
import ru.tguproj.rhythm.domain.repository.TaskRepository

@Inject
class DeleteTaskUseCase(
    private val taskRepository: TaskRepository,
    private val taskReminderScheduler: TaskReminderScheduler,
) {
    suspend operator fun invoke(taskId: String): DeletedTaskBranch? {
        val rootTask = taskRepository.getById(taskId) ?: return null
        val subtasks = taskRepository.getSubtasks(taskId)
        taskRepository.delete(taskId)
        taskReminderScheduler.cancel(rootTask.id)
        subtasks.forEach { subtask ->
            taskReminderScheduler.cancel(subtask.id)
        }
        return DeletedTaskBranch(
            rootTask = rootTask,
            subtasks = subtasks,
        )
    }
}
