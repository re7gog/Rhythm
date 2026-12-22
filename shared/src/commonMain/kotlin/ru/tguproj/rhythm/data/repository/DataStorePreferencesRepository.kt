package ru.tguproj.rhythm.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.tguproj.rhythm.domain.model.AppPreferences
import ru.tguproj.rhythm.domain.repository.PreferencesRepository

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class DataStorePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    override fun observePreferences(): Flow<AppPreferences> =
        dataStore.data.map { prefs ->
            AppPreferences(
                activeListId = prefs[ACTIVE_LIST_ID],
                isDarkTheme = prefs[IS_DARK_THEME] ?: false,
            )
        }

    override suspend fun getPreferences(): AppPreferences =
        observePreferences().first()

    override suspend fun setActiveListId(listId: String) {
        dataStore.edit { prefs ->
            prefs[ACTIVE_LIST_ID] = listId
        }
    }

    override suspend fun setDarkTheme(isDark: Boolean) {
        dataStore.edit { prefs ->
            prefs[IS_DARK_THEME] = isDark
        }
    }

    private companion object {
        val ACTIVE_LIST_ID = stringPreferencesKey("active_list_id")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
    }
}
