package ru.tguproj.rhythm.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import ru.tguproj.rhythm.domain.model.NotificationPermissionStatus
import ru.tguproj.rhythm.ui.common.RussianDateFormatter

private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    component: TaskEditorComponent,
) {
    val state by component.state.collectAsState()
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showReminderDatePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }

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
                    TextButton(onClick = { showDueDatePicker = true }) {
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

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🔔 Напоминание",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = state.reminderAt != null,
                        onCheckedChange = component::onReminderToggled,
                        modifier = Modifier.testTag("reminder_switch"),
                    )
                }

                val reminderAt = state.reminderAt
                if (reminderAt != null) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(
                            onClick = { showReminderDatePicker = true },
                            modifier = Modifier.testTag("reminder_date_button"),
                        ) {
                            Text("Дата: ${RussianDateFormatter.formatDate(reminderAt.date, state.today)}")
                        }
                        TextButton(
                            onClick = { showReminderTimePicker = true },
                            modifier = Modifier.testTag("reminder_time_button"),
                        ) {
                            Text("Время: ${RussianDateFormatter.formatTime(reminderAt.time)}")
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(onClick = component::onReminderInOneMinuteQuickPick) {
                            Text("+1 мин")
                        }
                        TextButton(onClick = component::onReminderInOneHourQuickPick) {
                            Text("+1 час")
                        }
                        TextButton(onClick = component::onReminderTomorrowMorningQuickPick) {
                            Text("Завтра 09:00")
                        }
                    }

                    if (state.reminderErrorMessage != null) {
                        Text(
                            text = state.reminderErrorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    if (state.notificationPermissionStatus != NotificationPermissionStatus.GRANTED) {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Уведомления отключены — напоминание не сработает",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                if (state.notificationPermissionStatus == NotificationPermissionStatus.DENIED_PERMANENTLY) {
                                    TextButton(onClick = component::onOpenNotificationSettingsClick) {
                                        Text("Открыть настройки")
                                    }
                                } else {
                                    TextButton(onClick = component::onRequestNotificationPermissionClick) {
                                        Text("Разрешить уведомления")
                                    }
                                }
                            }
                        }
                    } else if (!state.canScheduleExactAlarms) {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Точные будильники отключены — возможна небольшая задержка",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = component::onOpenExactAlarmSettingsClick) {
                                    Text("Разрешить точное время")
                                }
                            }
                        }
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

    if (showDueDatePicker) {
        val initialDate = state.dueDate ?: state.today
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.toEpochDays() * MILLIS_PER_DAY,
        )
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            component.onDueDateChanged(LocalDate.fromEpochDays(millis / MILLIS_PER_DAY))
                        }
                        showDueDatePicker = false
                    },
                ) {
                    Text("Готово")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) {
                    Text("Отмена")
                }
            },
        ) {
            DatePicker(state = pickerState, showModeToggle = false, title = null, headline = null)
        }
    }

    if (showReminderDatePicker) {
        val initialDate = state.reminderAt?.date ?: state.dueDate ?: state.today
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.toEpochDays() * MILLIS_PER_DAY,
        )
        DatePickerDialog(
            onDismissRequest = { showReminderDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            component.onReminderDateChanged(LocalDate.fromEpochDays(millis / MILLIS_PER_DAY))
                        }
                        showReminderDatePicker = false
                    },
                ) {
                    Text("Готово")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderDatePicker = false }) {
                    Text("Отмена")
                }
            },
        ) {
            DatePicker(state = pickerState, showModeToggle = false, title = null, headline = null)
        }
    }

    if (showReminderTimePicker) {
        val currentTime = state.reminderAt?.time
        val timePickerState = rememberTimePickerState(
            initialHour = currentTime?.hour ?: 9,
            initialMinute = currentTime?.minute ?: 0,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text("Время напоминания") },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        component.onReminderTimeChanged(
                            hour = timePickerState.hour,
                            minute = timePickerState.minute,
                        )
                        showReminderTimePicker = false
                    },
                ) {
                    Text("Готово")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) {
                    Text("Отмена")
                }
            },
        )
    }

    if (state.showPermissionRationaleDialog) {
        AlertDialog(
            onDismissRequest = component::onDismissPermissionRationale,
            title = { Text("Разрешить уведомления?") },
            text = {
                Text("Разрешение нужно, чтобы Ритм вовремя присылал напоминания о ваших задачах.")
            },
            confirmButton = {
                TextButton(onClick = component::onConfirmPermissionRationale) {
                    Text("Разрешить")
                }
            },
            dismissButton = {
                TextButton(onClick = component::onDismissPermissionRationale) {
                    Text("Не сейчас")
                }
            },
        )
    }

    if (state.showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = component::onDismissPermissionDeniedDialog,
            title = { Text("Уведомления отключены") },
            text = {
                Text("Включите уведомления для Ритма в системных настройках, чтобы получать напоминания.")
            },
            confirmButton = {
                TextButton(
                    onClick = component::onOpenNotificationSettingsClick,
                    modifier = Modifier.testTag("open_notification_settings_dialog_button"),
                ) {
                    Text("Открыть настройки")
                }
            },
            dismissButton = {
                TextButton(onClick = component::onDismissPermissionDeniedDialog) {
                    Text("Позже")
                }
            },
        )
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
