package ru.tguproj.rhythm.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.data.local.db.RhythmDatabase
import ru.tguproj.rhythm.data.mapper.toDbFlag
import ru.tguproj.rhythm.data.mapper.toDomain
import ru.tguproj.rhythm.domain.model.AppPreferences
import ru.tguproj.rhythm.domain.repository.PreferencesRepository

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SqlDelightPreferencesRepository(
    private val database: RhythmDatabase,
    private val dispatchers: CoroutineDispatchers,
) : PreferencesRepository {

    private val queries get() = database.rhythmDatabaseQueries

    override fun observePreferences(): Flow<AppPreferences> =
        queries.selectPreferences()
            .asFlow()
            .mapToOneOrNull(dispatchers.io)
            .map { row -> row?.toDomain() ?: AppPreferences() }

    override suspend fun getPreferences(): AppPreferences = withContext(dispatchers.io) {
        queries.selectPreferences().executeAsOneOrNull()?.toDomain() ?: AppPreferences()
    }

    override suspend fun setActiveListId(listId: String) = withContext(dispatchers.io) {
        database.transaction {
            val current = queries.selectPreferences().executeAsOneOrNull()
            queries.upsertPreferences(
                active_list_id = listId,
                is_dark_theme = current?.is_dark_theme ?: 0L,
            )
        }
    }

    override suspend fun setDarkTheme(isDark: Boolean) = withContext(dispatchers.io) {
        database.transaction {
            val current = queries.selectPreferences().executeAsOneOrNull()
            queries.upsertPreferences(
                active_list_id = current?.active_list_id,
                is_dark_theme = isDark.toDbFlag(),
            )
        }
    }
}
