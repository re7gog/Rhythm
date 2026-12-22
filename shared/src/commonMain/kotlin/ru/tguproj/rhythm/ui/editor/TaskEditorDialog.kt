package ru.tguproj.rhythm.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import ru.tguproj.rhythm.ui.common.RussianDateFormatter

private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorDialog(
    component: TaskEditorComponent,
) {
    val state by component.state.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }

    val dialogTitle = when {
        state.isExisting -> "Изменить задачу"
        state.isSubtask -> "Новая подзадача"
        else -> "Новая задача"
    }

    AlertDialog(
        onDismissRequest = component::onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dialogTitle,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = component::onToggleStar) {
                    Text(if (state.isStarred) "★ Важно" else "☆ Важно")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = component::onTitleChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Название") },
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

                OutlinedTextField(
                    value = state.note,
                    onValueChange = component::onNoteChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Заметка") },
                    minLines = 2,
                    maxLines = 4,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { showDatePicker = true }) {
                        val dateText = state.dueDate?.let {
                            RussianDateFormatter.formatDate(it, state.today)
                        } ?: "Выбрать дату"
                        Text("Срок: $dateText")
                    }
                    if (state.dueDate != null) {
                        TextButton(onClick = { component.onDueDateChanged(null) }) {
                            Text("✕")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = component::onTodayQuickPick) {
                        Text("Сегодня")
                    }
                    TextButton(onClick = component::onTomorrowQuickPick) {
                        Text("Завтра")
                    }
                }

                if (state.isExisting) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.canAddSubtask) {
                            TextButton(
                                onClick = component::onAddSubtaskClick,
                                enabled = state.canSave,
                            ) {
                                Text("+ Подзадача")
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = component::onRequestDelete) {
                            Text(
                                text = "Удалить",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = component::onSaveClick,
                enabled = state.canSave,
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = component::onDismiss) {
                Text("Отмена")
            }
        },
    )

    if (showDatePicker) {
        val initialDate = state.dueDate ?: state.today
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.toEpochDays() * MILLIS_PER_DAY,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            component.onDueDateChanged(LocalDate.fromEpochDays(millis / MILLIS_PER_DAY))
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Готово")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Отмена")
                }
            },
        ) {
            DatePicker(state = pickerState, showModeToggle = false, title = null, headline = null)
        }
    }

    if (state.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = component::onDismissDeleteConfirmation,
            title = { Text("Удалить задачу?") },
            text = {
                Text(
                    if (!state.isSubtask) {
                        "Подзадачи тоже будут удалены."
                    } else {
                        state.title
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = component::onConfirmDelete) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = component::onDismissDeleteConfirmation) {
                    Text("Отмена")
                }
            },
        )
    }
}
