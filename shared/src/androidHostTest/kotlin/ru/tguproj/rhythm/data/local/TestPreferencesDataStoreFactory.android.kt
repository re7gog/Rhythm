package ru.tguproj.rhythm.data.local

import java.io.File
import kotlinx.coroutines.CoroutineScope

actual fun createTestPreferencesDataStoreFactory(
    scope: CoroutineScope,
): PreferencesDataStoreFactory = PreferencesDataStoreFactory {
    val file = File.createTempFile("rhythm-test-", ".preferences_pb").apply {
        delete()
        deleteOnExit()
    }
    createPreferencesDataStore(scope = scope) { file.absolutePath }
}
