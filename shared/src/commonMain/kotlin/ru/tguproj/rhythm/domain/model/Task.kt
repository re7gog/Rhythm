package ru.tguproj.rhythm.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

data class Task(
    val id: String,
    val listId: String,
    val parentTaskId: String? = null,
    val title: String,
    val note: String = "",
    val isCompleted: Boolean = false,
    val isStarred: Boolean = false,
    val dueDate: LocalDate? = null,
    val reminderAt: LocalDateTime? = null,
    val order: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)
