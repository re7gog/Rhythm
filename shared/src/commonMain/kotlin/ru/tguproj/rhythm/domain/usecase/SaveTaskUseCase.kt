package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import ru.tguproj.rhythm.domain.model.IdGenerator
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository

data class SaveTaskParams(
    val id: String? = null,
    val listId: String,
    val parentTaskId: String? = null,
    val title: String,
    val note: String = "",
    val isCompleted: Boolean = false,
    val isStarred: Boolean = false,
    val dueDate: LocalDate? = null,
    val reminderAt: LocalDateTime? = null,
)

@Inject
class SaveTaskUseCase(
    private val taskRepository: TaskRepository,
    private val taskListRepository: TaskListRepository,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val taskReminderScheduler: TaskReminderScheduler,
) {
    suspend operator fun invoke(params: SaveTaskParams): Result<Task> {
        val trimmedTitle = params.title.trim()
        if (trimmedTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Название задачи не может быть пустым"))
        }

        if (taskListRepository.getById(params.listId) == null) {
            return Result.failure(IllegalArgumentException("Список задач не найден: ${params.listId}"))
        }

        val existing = params.id?.let { taskRepository.getById(it) }

        if (params.parentTaskId != null) {
            if (params.id != null && params.id == params.parentTaskId) {
                return Result.failure(IllegalArgumentException("Задача не может быть родителем самой себя"))
            }
            val parent = taskRepository.getById(params.parentTaskId)
                ?: return Result.failure(IllegalArgumentException("Родительская задача не найдена"))
            if (parent.parentTaskId != null) {
                return Result.failure(IllegalArgumentException("Максимальная глубина подзадач — 1"))
            }
            if (parent.listId != params.listId) {
                return Result.failure(IllegalArgumentException("Подзадача должна находиться в том же списке, что и родитель"))
            }
            if (existing != null && taskRepository.getSubtasks(existing.id).isNotEmpty()) {
                return Result.failure(IllegalArgumentException("Нельзя сделать подзадачей задачу, у которой уже есть подзадачи"))
            }
        }

        val now = timeProvider.nowMillis()
        val task = if (existing != null) {
            existing.copy(
                listId = params.listId,
                parentTaskId = params.parentTaskId,
                title = trimmedTitle,
                note = params.note,
                isCompleted = params.isCompleted,
                isStarred = params.isStarred,
                dueDate = params.dueDate,
                reminderAt = params.reminderAt,
                updatedAt = now,
            )
        } else {
            Task(
                id = params.id?.takeIf { it.isNotBlank() } ?: idGenerator.nextId(),
                listId = params.listId,
                parentTaskId = params.parentTaskId,
                title = trimmedTitle,
                note = params.note,
                isCompleted = params.isCompleted,
                isStarred = params.isStarred,
                dueDate = params.dueDate,
                reminderAt = params.reminderAt,
                order = taskRepository.getNextOrder(),
                createdAt = now,
                updatedAt = now,
            )
        }

        taskRepository.upsert(task)

        val reminderAt = task.reminderAt
        val shouldSchedule = !task.isCompleted &&
            reminderAt != null &&
            timeProvider.localDateTimeToEpochMillis(reminderAt) > now
        if (shouldSchedule) {
            taskReminderScheduler.schedule(task)
        } else {
            taskReminderScheduler.cancel(task.id)
        }

        return Result.success(task)
    }
}
