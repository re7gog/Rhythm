package ru.tguproj.rhythm.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.tguproj.rhythm.domain.model.TaskList

interface TaskListRepository {
    fun observeLists(): Flow<List<TaskList>>
    suspend fun getLists(): List<TaskList>
    suspend fun getById(id: String): TaskList?
    suspend fun createList(list: TaskList)
    suspend fun deleteList(id: String)
}
