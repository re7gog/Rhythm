package ru.tguproj.rhythm.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import ru.tguproj.rhythm.data.local.db.RhythmDatabase

class AndroidDatabaseDriverFactory(
    private val context: Context,
) : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver = AndroidSqliteDriver(
        schema = RhythmDatabase.Schema,
        context = context.applicationContext,
        name = RHYTHM_DATABASE_NAME,
        callback = object : AndroidSqliteDriver.Callback(RhythmDatabase.Schema) {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.setForeignKeyConstraintsEnabled(true)
            }
        },
    )
}
