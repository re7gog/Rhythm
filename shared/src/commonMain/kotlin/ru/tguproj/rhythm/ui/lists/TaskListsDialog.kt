package ru.tguproj.rhythm.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun TaskListsDialog(
    component: TaskListsComponent,
) {
    val state by component.state.collectAsState()

    AlertDialog(
        onDismissRequest = component::onDismiss,
        title = { Text("Мои списки") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.lists.forEach { item ->
                    TextButton(
                        onClick = { component.onSelectList(item.list.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = item.list.title,
                                modifier = Modifier.weight(1f),
                            )
                            val countText = if (item.isSelected) {
                                "✓ ${item.activeTasksCount}"
                            } else {
                                item.activeTasksCount.toString()
                            }
                            Text(text = countText)
                        }
                    }
                }

                OutlinedTextField(
                    value = state.newListTitle,
                    onValueChange = component::onNewListTitleChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Новый список") },
                    singleLine = true,
                    isError = state.errorMessage != null,
                )

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = component::onCreateListClick,
                enabled = state.canCreate,
            ) {
                Text("Создать")
            }
        },
        dismissButton = {
            TextButton(onClick = component::onDismiss) {
                Text("Закрыть")
            }
        },
    )
}
