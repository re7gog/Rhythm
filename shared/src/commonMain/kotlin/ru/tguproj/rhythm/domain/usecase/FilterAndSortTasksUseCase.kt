package ru.tguproj.rhythm.domain.usecase

import dev.zacsweers.metro.Inject
import kotlinx.datetime.LocalDate
import ru.tguproj.rhythm.domain.model.PlannerTab
import ru.tguproj.rhythm.domain.model.Task
import ru.tguproj.rhythm.domain.model.TaskFilter
import ru.tguproj.rhythm.domain.model.TaskItem
import ru.tguproj.rhythm.domain.model.TaskList
import ru.tguproj.rhythm.domain.model.TaskSort
import ru.tguproj.rhythm.domain.model.VisibleTasksResult

@Inject
class FilterAndSortTasksUseCase {

    operator fun invoke(
        allTasks: List<Task>,
        lists: List<TaskList>,
        tab: PlannerTab,
        activeListId: String?,
        selectedDate: LocalDate,
        filter: TaskFilter,
        sort: TaskSort,
        query: String,
    ): VisibleTasksResult {
        val completedIds = allTasks.asSequence()
            .filter { it.isCompleted }
            .map { it.id }
            .toSet()
        val tasksById = allTasks.associateBy { it.id }
        val listsById = lists.associateBy { it.id }
        val subtasksByParent = allTasks
            .filter { it.parentTaskId != null }
            .groupBy { it.parentTaskId!! }

        val scopeTasks = allTasks.filter { task ->
            when (tab) {
                PlannerTab.TASKS -> task.listId == activeListId
                PlannerTab.CALENDAR -> task.dueDate == selectedDate
                PlannerTab.IMPORTANT -> task.isStarred
            }
        }

        val comparator: Comparator<Task> = when (sort) {
            TaskSort.DUE_DATE -> compareBy<Task>({ it.dueDate == null }, { it.dueDate })
            TaskSort.IMPORTANCE -> compareBy { !it.isStarred }
            TaskSort.TITLE -> compareBy { it.title.lowercase() }
            TaskSort.DEFAULT -> compareBy({ it.isCompleted }, { !it.isStarred })
        }.thenBy { it.order }

        val normalizedQuery = query.trim()
        val matches = scopeTasks
            .filter { task ->
                val matchesQuery = normalizedQuery.isEmpty() ||
                    task.title.contains(normalizedQuery, ignoreCase = true) ||
                    task.note.contains(normalizedQuery, ignoreCase = true)
                val matchesStatus = when (filter) {
                    TaskFilter.ALL -> true
                    TaskFilter.ACTIVE -> !task.isCompleted && task.parentTaskId !in completedIds
                    TaskFilter.COMPLETED -> task.isCompleted
                }
                matchesQuery && matchesStatus
            }
            .sortedWith(comparator)

        val matchedIds = matches.mapTo(HashSet(matches.size)) { it.id }
        val matchedChildrenByParent = matches.groupBy { it.parentTaskId }
        val orderedTasks = matches
            .filter { it.parentTaskId !in matchedIds }
            .flatMap { task -> listOf(task) + matchedChildrenByParent[task.id].orEmpty() }

        val items = orderedTasks.map { task ->
            val parent = task.parentTaskId?.let { tasksById[it] }
            val contextLabel = when {
                parent != null && parent.id !in matchedIds -> parent.title
                tab != PlannerTab.TASKS -> listsById[task.listId]?.title
                else -> null
            }
            val kids = subtasksByParent[task.id].orEmpty()
            TaskItem(
                task = task,
                isSubtask = parent != null,
                contextLabel = contextLabel,
                subtasksTotal = kids.size,
                subtasksCompleted = kids.count { it.isCompleted },
            )
        }

        return VisibleTasksResult(
            items = items,
            totalInScope = scopeTasks.size,
            completedInScope = scopeTasks.count { it.isCompleted },
        )
    }
}
