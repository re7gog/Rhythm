package ru.tguproj.rhythm.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

class AndroidPreferencesDataStoreFactory(
    private val context: Context,
) : PreferencesDataStoreFactory {
    override fun createDataStore(): DataStore<Preferences> = createPreferencesDataStore {
        context.applicationContext.filesDir.resolve(PREFERENCES_DATASTORE_FILE_NAME).absolutePath
    }
}
