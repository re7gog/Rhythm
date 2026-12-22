package ru.tguproj.rhythm.data.local

import kotlinx.coroutines.CoroutineScope
import platform.Foundation.NSTemporaryDirectory

private var testPrefsCounter = 0

actual fun createTestPreferencesDataStoreFactory(
    scope: CoroutineScope,
): PreferencesDataStoreFactory = PreferencesDataStoreFactory {
    val path = "${NSTemporaryDirectory()}rhythm-test-${testPrefsCounter++}.preferences_pb"
    createPreferencesDataStore(scope = scope) { path }
}
