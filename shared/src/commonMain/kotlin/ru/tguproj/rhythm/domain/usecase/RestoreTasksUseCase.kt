package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import ru.tguproj.rhythm.domain.model.DeletedTaskBranch
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository

@Inject
class RestoreTasksUseCase(
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
) {
    suspend operator fun invoke(branch: DeletedTaskBranch): Boolean {
        val root = branch.rootTask
        if (taskListRepository.getById(root.listId) == null) {
            return false
        }
        val parentId = root.parentTaskId
        if (parentId != null && taskRepository.getById(parentId) == null) {
            return false
        }
        taskRepository.upsertAll(branch.allTasks)
        return true
    }
}
