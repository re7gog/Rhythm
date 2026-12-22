package ru.tguproj.rhythm.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

interface TimeProvider {
    fun nowMillis(): Long
    fun today(): LocalDate
    fun nowLocalDateTime(): LocalDateTime
    fun localDateTimeToEpochMillis(dateTime: LocalDateTime): Long
    fun epochMillisToLocalDateTime(epochMillis: Long): LocalDateTime
}

fun interface IdGenerator {
    fun nextId(): String
}
