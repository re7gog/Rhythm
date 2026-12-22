package ru.tguproj.rhythm.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import okio.Path.Companion.toPath

fun interface PreferencesDataStoreFactory {
    fun createDataStore(): DataStore<Preferences>
}

internal const val PREFERENCES_DATASTORE_FILE_NAME = "rhythm.preferences_pb"

internal fun createPreferencesDataStore(
    scope: CoroutineScope? = null,
    producePath: () -> String,
): DataStore<Preferences> = if (scope != null) {
    PreferenceDataStoreFactory.createWithPath(
        scope = scope,
        produceFile = { producePath().toPath() },
    )
} else {
    PreferenceDataStoreFactory.createWithPath(
        produceFile = { producePath().toPath() },
    )
}
