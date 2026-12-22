package ru.tguproj.rhythm.di

import dev.zacsweers.metro.createGraphFactory
import ru.tguproj.rhythm.data.local.IosDatabaseDriverFactory
import ru.tguproj.rhythm.data.local.IosPreferencesDataStoreFactory
import ru.tguproj.rhythm.data.reminder.IosReminderPlatformFactory

object IosAppContainer {
    val appGraph: AppGraph by lazy { createAppGraph() }
}

fun createAppGraph(): AppGraph =
    createGraphFactory<AppGraph.Factory>().create(
        driverFactory = IosDatabaseDriverFactory(),
        preferencesDataStoreFactory = IosPreferencesDataStoreFactory(),
        dispatchers = defaultCoroutineDispatchers(),
        reminderPlatformFactory = IosReminderPlatformFactory(),
    )
