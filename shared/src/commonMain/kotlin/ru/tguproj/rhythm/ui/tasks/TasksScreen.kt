package ru.tguproj.rhythm.ui.tasks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import ru.tguproj.rhythm.ui.common.TaskFeedPrototype

@Composable
fun TasksScreen(
    component: TasksComponent,
    modifier: Modifier = Modifier,
) {
    val state by component.state.collectAsState()

    TaskFeedPrototype(
        state = state,
        actions = component,
        emptyStateTitle = "С чего начнём?",
        modifier = modifier,
    )
}
