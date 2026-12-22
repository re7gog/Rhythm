package ru.tguproj.rhythm.domain.model

enum class PlannerTab {
    TASKS,
    CALENDAR,
    IMPORTANT,
}

enum class TaskFilter {
    ALL,
    ACTIVE,
    COMPLETED,
}

enum class TaskSort {
    DEFAULT,
    DUE_DATE,
    IMPORTANCE,
    TITLE,
}

/**
 * Projection of a [Task] ready for presentation, with hierarchy and context
 * metadata already computed by domain rules.
 */
data class TaskItem(
    val task: Task,
    val isSubtask: Boolean,
    val contextLabel: String?,
    val subtasksTotal: Int,
    val subtasksCompleted: Int,
)

data class VisibleTasksResult(
    val items: List<TaskItem>,
    val totalInScope: Int,
    val completedInScope: Int,
)

data class DeletedTaskBranch(
    val rootTask: Task,
    val subtasks: List<Task>,
) {
    val allTasks: List<Task> get() = listOf(rootTask) + subtasks
}
