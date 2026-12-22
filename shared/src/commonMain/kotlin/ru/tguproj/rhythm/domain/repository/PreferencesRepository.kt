package ru.tguproj.rhythm.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.tguproj.rhythm.domain.model.AppPreferences

interface PreferencesRepository {
    fun observePreferences(): Flow<AppPreferences>
    suspend fun getPreferences(): AppPreferences
    suspend fun setActiveListId(listId: String)
    suspend fun setDarkTheme(isDark: Boolean)
}
