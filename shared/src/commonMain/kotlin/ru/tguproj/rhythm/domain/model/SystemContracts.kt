package ru.tguproj.rhythm.domain.model

import kotlinx.datetime.LocalDate

interface TimeProvider {
    fun nowMillis(): Long
    fun today(): LocalDate
}

fun interface IdGenerator {
    fun nextId(): String
}
