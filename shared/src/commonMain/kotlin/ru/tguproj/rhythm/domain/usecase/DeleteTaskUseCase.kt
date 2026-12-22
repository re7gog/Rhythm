package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import ru.tguproj.rhythm.domain.model.DeletedTaskBranch
import ru.tguproj.rhythm.domain.repository.TaskRepository

@Inject
class DeleteTaskUseCase(
    private val taskRepository: TaskRepository,
) {
    suspend operator fun invoke(taskId: String): DeletedTaskBranch? {
        val rootTask = taskRepository.getById(taskId) ?: return null
        val subtasks = taskRepository.getSubtasks(taskId)
        taskRepository.delete(taskId)
        return DeletedTaskBranch(
            rootTask = rootTask,
            subtasks = subtasks,
        )
    }
}
