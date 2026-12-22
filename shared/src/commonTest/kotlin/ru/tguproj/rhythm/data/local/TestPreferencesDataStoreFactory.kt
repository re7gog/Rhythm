package ru.tguproj.rhythm.data.local

import kotlinx.coroutines.CoroutineScope

expect fun createTestPreferencesDataStoreFactory(scope: CoroutineScope): PreferencesDataStoreFactory
