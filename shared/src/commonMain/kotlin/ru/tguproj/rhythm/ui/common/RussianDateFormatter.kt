package ru.tguproj.rhythm.ui.common

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

object RussianDateFormatter {
    private val monthsGenitive = listOf(
        "января",
        "февраля",
        "марта",
        "апреля",
        "мая",
        "июня",
        "июля",
        "августа",
        "сентября",
        "октября",
        "ноября",
        "декабря",
    )

    val weekDayShortNames: List<String> = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    fun formatDate(date: LocalDate, today: LocalDate): String {
        val monthName = monthsGenitive[date.month.number - 1]
        return if (date.year != today.year) {
            "${date.day} $monthName ${date.year}"
        } else {
            "${date.day} $monthName"
        }
    }

    fun formatDayHeader(date: LocalDate, today: LocalDate): String {
        val dayShort = weekDayShortNames[date.dayOfWeek.ordinal].uppercase()
        return "$dayShort / ${formatDate(date, today).uppercase()}"
    }

    fun formatDueDateLabel(date: LocalDate, today: LocalDate): String =
        if (date == today) "Сегодня" else formatDate(date, today)
}
