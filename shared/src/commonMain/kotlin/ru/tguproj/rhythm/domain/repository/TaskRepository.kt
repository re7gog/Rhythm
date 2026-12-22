package ru.tguproj.rhythm.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.tguproj.rhythm.domain.model.Task

interface TaskRepository {
    fun observeAllTasks(): Flow<List<Task>>
    suspend fun getAllTasks(): List<Task>
    suspend fun getById(id: String): Task?
    suspend fun getSubtasks(parentTaskId: String): List<Task>
    suspend fun getNextOrder(): Int
    suspend fun upsert(task: Task)
    suspend fun upsertAll(tasks: List<Task>)
    suspend fun delete(id: String)
}
