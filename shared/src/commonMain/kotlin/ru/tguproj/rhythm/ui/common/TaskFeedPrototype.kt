package ru.tguproj.rhythm.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import ru.tguproj.rhythm.domain.model.TaskFilter
import ru.tguproj.rhythm.domain.model.TaskItem
import ru.tguproj.rhythm.domain.model.TaskSort

/**
 * Unstyled wireframe task feed shared by Tasks, Calendar, and Important screens.
 * Replace visual styling here (or per-screen) without changing Decompose/domain contracts.
 */
@Composable
fun TaskFeedPrototype(
    state: TaskFeedUiState,
    actions: TaskFeedActions,
    emptyStateTitle: String,
    modifier: Modifier = Modifier,
    topContent: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (state.isSearchVisible) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = actions::onSearchQueryChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Поиск по названию или заметке") },
                singleLine = true,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("task_feed_list"),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!state.isSearchVisible) {
                item(key = "header") {
                    HeaderPlaceholder(
                        title = state.headerTitle,
                        today = state.today,
                        completedCount = state.completedCount,
                        totalCount = state.totalCount,
                        onClick = actions::onHeaderClick,
                    )
                }
            }

            if (topContent != null) {
                item(key = "top_content") {
                    topContent()
                }
            }

            item(key = "controls") {
                FilterAndSortRow(
                    selectedFilter = state.filter,
                    selectedSort = state.sort,
                    onFilterSelected = actions::onFilterSelected,
                    onSortSelected = actions::onSortSelected,
                )
            }

            if (state.items.isEmpty()) {
                item(key = "empty") {
                    EmptyStatePlaceholder(
                        hasActiveFilters = state.isSearchVisible || state.filter != TaskFilter.ALL,
                        defaultTitle = emptyStateTitle,
                        onResetFilters = actions::onResetFilters,
                        onAddTask = actions::onAddTaskClick,
                    )
                }
            } else {
                items(items = state.items, key = { it.task.id }) { item ->
                    TaskRowPrototype(
                        item = item,
                        today = state.today,
                        onClick = { actions.onTaskClick(item.task) },
                        onToggleComplete = { actions.onToggleComplete(item.task) },
                        onToggleStar = { actions.onToggleStar(item.task) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderPlaceholder(
    title: String,
    today: LocalDate,
    completedCount: Int,
    totalCount: Int,
    onClick: () -> Unit,
) {
    val progress = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val statusText = when {
        totalCount == 0 -> "План пока свободен"
        completedCount == totalCount -> "Всё готово!"
        else -> "Выполнено $completedCount из $totalCount"
    }

    // Placeholder for future Vista header illustration
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = RussianDateFormatter.formatDayHeader(today, today),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FilterAndSortRow(
    selectedFilter: TaskFilter,
    selectedSort: TaskSort,
    onFilterSelected: (TaskFilter) -> Unit,
    onSortSelected: (TaskSort) -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TaskFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selectedFilter,
                onClick = { onFilterSelected(filter) },
                label = { Text(filterLabel(filter)) },
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Box {
            TextButton(onClick = { sortMenuExpanded = true }) {
                Text(if (selectedSort == TaskSort.DEFAULT) "Сорт." else "Сорт.*")
            }
            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
            ) {
                TaskSort.entries.forEach { sort ->
                    DropdownMenuItem(
                        text = {
                            val prefix = if (sort == selectedSort) "✓ " else ""
                            Text(prefix + sortLabel(sort))
                        },
                        onClick = {
                            onSortSelected(sort)
                            sortMenuExpanded = false
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskRowPrototype(
    item: TaskItem,
    today: LocalDate,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onToggleStar: () -> Unit,
) {
    val task = item.task

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (item.isSubtask) 24.dp else 0.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { onToggleComplete() },
                modifier = Modifier.testTag("task_checkbox_${task.id}"),
            )

            Spacer(modifier = Modifier.width(4.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (item.contextLabel != null) {
                    Text(
                        text = item.contextLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = task.title,
                    style = if (item.isSubtask) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (task.note.isNotBlank()) {
                    Text(
                        text = task.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (task.dueDate != null || task.reminderAt != null || item.subtasksTotal > 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        task.dueDate?.let { dueDate ->
                            val isOverdue = dueDate < today && !task.isCompleted
                            Text(
                                text = RussianDateFormatter.formatDueDateLabel(dueDate, today),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdue) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                        task.reminderAt?.let { reminderAt ->
                            Text(
                                text = "🔔 ${RussianDateFormatter.formatReminderLabel(reminderAt, today)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (task.isCompleted) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                            )
                        }
                        if (item.subtasksTotal > 0) {
                            Text(
                                text = "↳ ${item.subtasksCompleted}/${item.subtasksTotal}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = onToggleStar,
                modifier = Modifier.testTag("task_star_${task.id}"),
            ) {
                Text(if (task.isStarred) "★" else "☆")
            }
        }
    }
}

@Composable
private fun EmptyStatePlaceholder(
    hasActiveFilters: Boolean,
    defaultTitle: String,
    onResetFilters: () -> Unit,
    onAddTask: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = if (hasActiveFilters) "Совпадений нет" else defaultTitle,
            style = MaterialTheme.typography.titleMedium,
        )
        if (hasActiveFilters) {
            TextButton(onClick = onResetFilters) {
                Text("Сбросить фильтры")
            }
        } else {
            TextButton(onClick = onAddTask) {
                Text("+ Добавить задачу")
            }
        }
    }
}

private fun filterLabel(filter: TaskFilter): String = when (filter) {
    TaskFilter.ALL -> "Все"
    TaskFilter.ACTIVE -> "Активные"
    TaskFilter.COMPLETED -> "Выполненные"
}

private fun sortLabel(sort: TaskSort): String = when (sort) {
    TaskSort.DEFAULT -> "По умолчанию"
    TaskSort.DUE_DATE -> "По сроку"
    TaskSort.IMPORTANCE -> "По важности"
    TaskSort.TITLE -> "По названию"
}
