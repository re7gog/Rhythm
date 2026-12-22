package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import ru.tguproj.rhythm.domain.model.IdGenerator
import ru.tguproj.rhythm.domain.model.TaskList
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository

@Inject
class EnsureDefaultListUseCase(
    private val taskListRepository: TaskListRepository,
    private val preferencesRepository: PreferencesRepository,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(): TaskList {
        val existingLists = taskListRepository.getLists()
        if (existingLists.isEmpty()) {
            val defaultList = TaskList(
                id = idGenerator.nextId(),
                title = DEFAULT_LIST_TITLE,
                createdAt = timeProvider.nowMillis(),
            )
            taskListRepository.createList(defaultList)
            preferencesRepository.setActiveListId(defaultList.id)
            return defaultList
        }

        val activeListId = preferencesRepository.getPreferences().activeListId
        val activeList = existingLists.firstOrNull { it.id == activeListId }
        if (activeList != null) {
            return activeList
        }

        val fallbackList = existingLists.first()
        preferencesRepository.setActiveListId(fallbackList.id)
        return fallbackList
    }

    companion object {
        const val DEFAULT_LIST_TITLE: String = "Мои задачи"
    }
}
