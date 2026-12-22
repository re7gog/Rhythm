package ru.tguproj.rhythm.ui.common

import kotlinx.datetime.LocalDate
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TaskFilter
import ru.tguproj.rhythm.domain.model.TaskItem
import ru.tguproj.rhythm.domain.model.TaskSort

data class TaskFeedUiState(
    val headerTitle: String = "",
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val items: List<TaskItem> = emptyList(),
    val filter: TaskFilter = TaskFilter.ALL,
    val sort: TaskSort = TaskSort.DEFAULT,
    val isSearchVisible: Boolean = false,
    val searchQuery: String = "",
    val today: LocalDate,
)

interface TaskFeedActions {
    fun onFilterSelected(filter: TaskFilter)
    fun onSortSelected(sort: TaskSort)
    fun onSearchToggled()
    fun onSearchQueryChanged(query: String)
    fun onResetFilters()
    fun onTaskClick(task: Task)
    fun onToggleComplete(task: Task)
    fun onToggleStar(task: Task)
    fun onHeaderClick()
    fun onAddTaskClick()
}
