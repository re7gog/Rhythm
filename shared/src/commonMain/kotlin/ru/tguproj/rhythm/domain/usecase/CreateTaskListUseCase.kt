package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import ru.tguproj.rhythm.domain.model.IdGenerator
import ru.tguproj.rhythm.domain.model.TaskList
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository

@Inject
class CreateTaskListUseCase(
    private val taskListRepository: TaskListRepository,
    private val preferencesRepository: PreferencesRepository,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(rawTitle: String): Result<TaskList> {
        val title = rawTitle.trim()
        if (title.isEmpty()) {
            return Result.failure(IllegalArgumentException("Название списка не может быть пустым"))
        }

        val newList = TaskList(
            id = idGenerator.nextId(),
            title = title,
            createdAt = timeProvider.nowMillis(),
        )
        taskListRepository.createList(newList)
        preferencesRepository.setActiveListId(newList.id)
        return Result.success(newList)
    }
}
