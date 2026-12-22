package ru.tguproj.rhythm.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import ru.tguproj.rhythm.ui.common.RussianDateFormatter
import ru.tguproj.rhythm.ui.common.TaskFeedPrototype

@Composable
fun CalendarScreen(
    component: CalendarComponent,
    modifier: Modifier = Modifier,
) {
    val state by component.state.collectAsState()

    TaskFeedPrototype(
        state = state.feed,
        actions = component,
        emptyStateTitle = "День свободен",
        modifier = modifier,
        topContent = {
            WeekStripPrototype(
                selectedDate = state.selectedDate,
                today = state.feed.today,
                weekDays = state.weekDays,
                onPreviousWeek = component::onPreviousWeekClick,
                onNextWeek = component::onNextWeekClick,
                onTodayClick = component::onTodayClick,
                onDateSelected = component::onDateSelected,
            )
        },
    )
}

@Composable
private fun WeekStripPrototype(
    selectedDate: LocalDate,
    today: LocalDate,
    weekDays: List<LocalDate>,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onTodayClick: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPreviousWeek) { Text("←") }
            Text(
                text = RussianDateFormatter.formatDate(selectedDate, today),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onTodayClick) { Text("Сегодня") }
            TextButton(onClick = onNextWeek) { Text("→") }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            weekDays.forEachIndexed { index, date ->
                val isSelected = date == selectedDate
                val dayLabel = "${RussianDateFormatter.weekDayShortNames[index]}\n${date.day}"
                if (isSelected) {
                    Button(
                        onClick = { onDateSelected(date) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 2.dp),
                    ) {
                        Text(dayLabel, style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onDateSelected(date) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 2.dp),
                    ) {
                        Text(dayLabel, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
