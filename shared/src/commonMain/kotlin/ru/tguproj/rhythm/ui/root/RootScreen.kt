package ru.tguproj.rhythm.ui.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import ru.tguproj.rhythm.domain.model.PlannerTab
import ru.tguproj.rhythm.ui.calendar.CalendarScreen
import ru.tguproj.rhythm.ui.editor.TaskEditorDialog
import ru.tguproj.rhythm.ui.important.ImportantScreen
import ru.tguproj.rhythm.ui.lists.TaskListsDialog
import ru.tguproj.rhythm.ui.tasks.TasksScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootScreen(
    component: RootComponent,
    modifier: Modifier = Modifier,
) {
    val rootState by component.state.collectAsState()
    val childStack by component.childStack.subscribeAsState()
    val editorSlot by component.taskEditorSlot.subscribeAsState()
    val listsSlot by component.taskListsSlot.subscribeAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(component) {
        component.events.collect { event ->
            when (event) {
                is RootEvent.TaskDeleted -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = "Задача удалена",
                        actionLabel = "Вернуть",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        component.onUndoDelete(event.branch)
                    }
                }

                RootEvent.NotificationsDisabled -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = "Задача сохранена, но уведомления выключены",
                        actionLabel = "Настройки",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        component.onOpenNotificationSettingsClick()
                    }
                }
            }
        }
    }

    val colorScheme = if (rootState.isDarkTheme) darkColorScheme() else lightColorScheme()
    val activeTab = childStack.active.instance.tab

    MaterialTheme(colorScheme = colorScheme) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Scaffold(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .imePadding(),
                topBar = {
                    TopAppBar(
                        title = { Text("Ритм") },
                        actions = {
                            TextButton(onClick = component::onOpenListsClick) {
                                Text("Списки")
                            }
                            TextButton(onClick = component::onSearchToggleClick) {
                                Text("Поиск")
                            }
                            TextButton(onClick = component::onToggleThemeClick) {
                                Text(if (rootState.isDarkTheme) "Светлая" else "Тёмная")
                            }
                        },
                    )
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    FloatingActionButton(onClick = component::onAddTaskClick) {
                        Text("+")
                    }
                },
                bottomBar = {
                    NavigationBar {
                        PlannerTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = tab == activeTab,
                                onClick = { component.onTabSelected(tab) },
                                icon = { Text(tabShortBadge(tab)) },
                                label = { Text(tabLabel(tab)) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Children(
                    stack = childStack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) { created ->
                    when (val child = created.instance) {
                        is RootComponent.TabChild.Tasks -> TasksScreen(child.component)
                        is RootComponent.TabChild.Calendar -> CalendarScreen(child.component)
                        is RootComponent.TabChild.Important -> ImportantScreen(child.component)
                    }
                }
            }
        }

        editorSlot.child?.instance?.let { editorComponent ->
            TaskEditorDialog(component = editorComponent)
        }

        listsSlot.child?.instance?.let { listsComponent ->
            TaskListsDialog(component = listsComponent)
        }
    }
}

private fun tabLabel(tab: PlannerTab): String = when (tab) {
    PlannerTab.TASKS -> "Задачи"
    PlannerTab.CALENDAR -> "Календарь"
    PlannerTab.IMPORTANT -> "Важные"
}

private fun tabShortBadge(tab: PlannerTab): String = when (tab) {
    PlannerTab.TASKS -> "≡"
    PlannerTab.CALENDAR -> "📅"
    PlannerTab.IMPORTANT -> "★"
}
