package ru.tguproj.rhythm.data.local

import app.cash.sqldelight.db.SqlDriver

fun interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

internal const val RHYTHM_DATABASE_NAME = "rhythm.db"
