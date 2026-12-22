package ru.tguproj.rhythm.di

import dev.zacsweers.metro.createGraphFactory
import ru.tguproj.rhythm.data.local.IosDatabaseDriverFactory
import ru.tguproj.rhythm.data.local.IosPreferencesDataStoreFactory

fun createAppGraph(): AppGraph =
    createGraphFactory<AppGraph.Factory>().create(
        driverFactory = IosDatabaseDriverFactory(),
        preferencesDataStoreFactory = IosPreferencesDataStoreFactory(),
        dispatchers = defaultCoroutineDispatchers(),
    )
