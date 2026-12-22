package ru.tguproj.rhythm.data.mapper

import kotlinx.datetime.LocalDate
import ru.tguproj.rhythm.data.local.db.App_preferences
import ru.tguproj.rhythm.data.local.db.Task as DbTask
import ru.tguproj.rhythm.data.local.db.Task_list
import ru.tguproj.rhythm.domain.model.AppPreferences
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TaskList

internal fun Task_list.toDomain(): TaskList = TaskList(
    id = id,
    title = title,
    createdAt = created_at,
)

internal fun DbTask.toDomain(): Task = Task(
    id = id,
    listId = list_id,
    parentTaskId = parent_task_id,
    title = title,
    note = note,
    isCompleted = is_completed != 0L,
    isStarred = is_starred != 0L,
    dueDate = due_date?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    order = sort_order.toInt(),
    createdAt = created_at,
    updatedAt = updated_at,
)

internal fun App_preferences.toDomain(): AppPreferences = AppPreferences(
    activeListId = active_list_id,
    isDarkTheme = is_dark_theme != 0L,
)

internal fun Boolean.toDbFlag(): Long = if (this) 1L else 0L
