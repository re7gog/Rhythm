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
import ru.tguproj.rhythm.data.mapper.toDomain
import ru.tguproj.rhythm.domain.model.TaskList
import ru.tguproj.rhythm.domain.repository.TaskListRepository

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SqlDelightTaskListRepository(
    private val database: RhythmDatabase,
    private val dispatchers: CoroutineDispatchers,
) : TaskListRepository {

    private val queries get() = database.rhythmDatabaseQueries

    override fun observeLists(): Flow<List<TaskList>> =
        queries.selectAllTaskLists()
            .asFlow()
            .mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun getLists(): List<TaskList> = withContext(dispatchers.io) {
        queries.selectAllTaskLists().executeAsList().map { it.toDomain() }
    }

    override suspend fun getById(id: String): TaskList? = withContext(dispatchers.io) {
        queries.selectTaskListById(id).executeAsOneOrNull()?.toDomain()
    }

    override suspend fun createList(list: TaskList) {
        withContext(dispatchers.io) {
            database.transaction {
                if (queries.selectTaskListById(list.id).executeAsOneOrNull() != null) {
                    queries.updateTaskList(
                        title = list.title,
                        id = list.id,
                    )
                } else {
                    queries.insertTaskList(
                        id = list.id,
                        title = list.title,
                        created_at = list.createdAt,
                    )
                }
            }
        }
    }

    override suspend fun deleteList(id: String) {
        withContext(dispatchers.io) {
            queries.deleteTaskListById(id)
        }
    }
}
