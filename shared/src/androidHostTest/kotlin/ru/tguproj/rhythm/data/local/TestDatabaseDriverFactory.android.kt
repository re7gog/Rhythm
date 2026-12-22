package ru.tguproj.rhythm.data.local

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.util.Properties
import ru.tguproj.rhythm.data.local.db.RhythmDatabase

actual fun createInMemoryDriverFactory(): DatabaseDriverFactory = DatabaseDriverFactory {
    val properties = Properties().apply {
        put("foreign_keys", "true")
    }
    val driver = JdbcSqliteDriver(
        url = JdbcSqliteDriver.IN_MEMORY,
        properties = properties,
    )
    RhythmDatabase.Schema.create(driver)
    driver
}
