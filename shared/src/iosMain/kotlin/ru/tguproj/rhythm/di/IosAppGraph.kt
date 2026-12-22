package ru.tguproj.rhythm.di

import dev.zacsweers.metro.createGraphFactory
import ru.tguproj.rhythm.data.local.IosDatabaseDriverFactory

fun createAppGraph(): AppGraph =
    createGraphFactory<AppGraph.Factory>().create(
        driverFactory = IosDatabaseDriverFactory(),
        dispatchers = defaultCoroutineDispatchers(),
    )
