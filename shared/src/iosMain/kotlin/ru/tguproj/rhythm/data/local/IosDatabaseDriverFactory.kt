package ru.tguproj.rhythm.data.local

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import ru.tguproj.rhythm.data.local.db.RhythmDatabase

class IosDatabaseDriverFactory : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver = NativeSqliteDriver(
        schema = RhythmDatabase.Schema,
        name = RHYTHM_DATABASE_NAME,
        onConfiguration = { config ->
            config.copy(
                extendedConfig = config.extendedConfig.copy(
                    foreignKeyConstraints = true,
                ),
            )
        },
    )
}
