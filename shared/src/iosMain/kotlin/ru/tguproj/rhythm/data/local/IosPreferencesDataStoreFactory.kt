package ru.tguproj.rhythm.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

class IosPreferencesDataStoreFactory : PreferencesDataStoreFactory {
    @OptIn(ExperimentalForeignApi::class)
    override fun createDataStore(): DataStore<Preferences> = createPreferencesDataStore {
        val documentDirectory: NSURL? = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = false,
            error = null,
        )
        requireNotNull(documentDirectory?.path) + "/$PREFERENCES_DATASTORE_FILE_NAME"
    }
}
