package ru.tguproj.rhythm.di

import android.content.Context
import dev.zacsweers.metro.createGraphFactory
import ru.tguproj.rhythm.data.local.AndroidDatabaseDriverFactory
import ru.tguproj.rhythm.data.local.AndroidPreferencesDataStoreFactory
import ru.tguproj.rhythm.data.reminder.AndroidReminderPlatformFactory

fun createAppGraph(context: Context): AppGraph {
    val appContext = context.applicationContext
    return createGraphFactory<AppGraph.Factory>().create(
        driverFactory = AndroidDatabaseDriverFactory(appContext),
        preferencesDataStoreFactory = AndroidPreferencesDataStoreFactory(appContext),
        dispatchers = defaultCoroutineDispatchers(),
        reminderPlatformFactory = AndroidReminderPlatformFactory(appContext),
    )
}
