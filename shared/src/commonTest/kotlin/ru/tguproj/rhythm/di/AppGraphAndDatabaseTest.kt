package ru.tguproj.rhythm.di

import dev.zacsweers.metro.createGraphFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import ru.tguproj.rhythm.data.local.createInMemoryDriverFactory

class AppGraphAndDatabaseTest {

    @Test
    fun createsGraphAndExecutesSqlDelightQueries() {
        val graph = createGraphFactory<AppGraph.Factory>().create(
            driverFactory = createInMemoryDriverFactory(),
        )
        try {
            assertSame(graph.sqlDriver, graph.sqlDriver)
            assertSame(graph.database, graph.database)
            assertNotNull(graph.metroViewModelFactory)

            val queries = graph.database.rhythmDatabaseQueries

            queries.insertTaskList(
                id = "list-default",
                title = "Мои задачи",
                created_at = 1_000L,
            )
            assertEquals(1, queries.selectAllTaskLists().executeAsList().size)

            queries.upsertTask(
                id = "task-root",
                list_id = "list-default",
                parent_task_id = null,
                title = "Подготовить проект",
                note = "Подключить Metro и SQLDelight",
                is_completed = 0L,
                is_starred = 1L,
                due_date = "2026-12-22",
                sort_order = 1L,
                created_at = 1_100L,
                updated_at = 1_100L,
            )
            queries.upsertTask(
                id = "task-child",
                list_id = "list-default",
                parent_task_id = "task-root",
                title = "Проверить тесты",
                note = "",
                is_completed = 0L,
                is_starred = 0L,
                due_date = null,
                sort_order = 2L,
                created_at = 1_200L,
                updated_at = 1_200L,
            )

            assertEquals(2, queries.selectTasksByListId("list-default").executeAsList().size)

            // Deleting parent cascades to child task via FK constraint
            queries.deleteTaskById("task-root")
            assertTrue(queries.selectAllTasks().executeAsList().isEmpty())

            queries.upsertPreferences(
                active_list_id = "list-default",
                is_dark_theme = 1L,
            )
            val prefs = queries.selectPreferences().executeAsOne()
            assertEquals("list-default", prefs.active_list_id)
            assertEquals(1L, prefs.is_dark_theme)
        } finally {
            graph.sqlDriver.close()
        }
    }
}
