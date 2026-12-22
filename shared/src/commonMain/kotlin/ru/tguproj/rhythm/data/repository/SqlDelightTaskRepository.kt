package ru.tguproj.rhythm.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.data.local.db.RhythmDatabase
import ru.tguproj.rhythm.data.mapper.toDbFlag
import ru.tguproj.rhythm.data.mapper.toDomain
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.repository.TaskRepository

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SqlDelightTaskRepository(
    private val database: RhythmDatabase,
    private val dispatchers: CoroutineDispatchers,
) : TaskRepository {

    private val queries get() = database.rhythmDatabaseQueries

    override fun observeAllTasks(): Flow<List<Task>> =
        queries.selectAllTasks()
            .asFlow()
            .mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun getAllTasks(): List<Task> = withContext(dispatchers.io) {
        queries.selectAllTasks().executeAsList().map { it.toDomain() }
    }

    override suspend fun getById(id: String): Task? = withContext(dispatchers.io) {
        queries.selectTaskById(id).executeAsOneOrNull()?.toDomain()
    }

    override suspend fun getSubtasks(parentTaskId: String): List<Task> = withContext(dispatchers.io) {
        queries.selectSubtasksByParentId(parentTaskId).executeAsList().map { it.toDomain() }
    }

    override suspend fun getNextOrder(): Int = withContext(dispatchers.io) {
        val currentMax = queries.selectMaxSortOrder().executeAsOneOrNull()?.MAX ?: 0L
        (currentMax + 1L).toInt()
    }

    override suspend fun upsert(task: Task) {
        withContext(dispatchers.io) {
            database.transaction {
                upsertTaskRow(task)
            }
        }
    }

    override suspend fun upsertAll(tasks: List<Task>) {
        withContext(dispatchers.io) {
            if (tasks.isEmpty()) return@withContext
            database.transaction {
                // Insert roots before subtasks so FK constraint on parent_task_id is always satisfied
                tasks.sortedBy { it.parentTaskId != null }.forEach { task ->
                    upsertTaskRow(task)
                }
            }
        }
    }

    override suspend fun delete(id: String) {
        withContext(dispatchers.io) {
            queries.deleteTaskById(id)
        }
    }

    private fun upsertTaskRow(task: Task) {
        val exists = queries.selectTaskById(task.id).executeAsOneOrNull() != null
        if (exists) {
            queries.updateTask(
                list_id = task.listId,
                parent_task_id = task.parentTaskId,
                title = task.title,
                note = task.note,
                is_completed = task.isCompleted.toDbFlag(),
                is_starred = task.isStarred.toDbFlag(),
                due_date = task.dueDate?.toString(),
                reminder_at = task.reminderAt?.toString(),
                sort_order = task.order.toLong(),
                updated_at = task.updatedAt,
                id = task.id,
            )
        } else {
            queries.insertTask(
                id = task.id,
                list_id = task.listId,
                parent_task_id = task.parentTaskId,
                title = task.title,
                note = task.note,
                is_completed = task.isCompleted.toDbFlag(),
                is_starred = task.isStarred.toDbFlag(),
                due_date = task.dueDate?.toString(),
                reminder_at = task.reminderAt?.toString(),
                sort_order = task.order.toLong(),
                created_at = task.createdAt,
                updated_at = task.updatedAt,
            )
        }
    }
}
