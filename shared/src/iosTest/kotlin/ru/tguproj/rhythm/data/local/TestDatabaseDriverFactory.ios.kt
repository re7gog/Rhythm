package ru.tguproj.rhythm.data.local

import app.cash.sqldelight.driver.native.NativeSqliteDriver
import ru.tguproj.rhythm.data.local.db.RhythmDatabase

private var testDbCounter = 0

actual fun createInMemoryDriverFactory(): DatabaseDriverFactory = DatabaseDriverFactory {
    val dbName = "rhythm-test-${testDbCounter++}.db"
    NativeSqliteDriver(
        schema = RhythmDatabase.Schema,
        name = dbName,
        onConfiguration = { config ->
            config.copy(
                inMemory = true,
                extendedConfig = config.extendedConfig.copy(
                    foreignKeyConstraints = true,
                ),
            )
        },
    )
}
