package ru.tguproj.rhythm.di

import android.content.Context
import dev.zacsweers.metro.createGraphFactory
import ru.tguproj.rhythm.data.local.AndroidDatabaseDriverFactory

fun createAppGraph(context: Context): AppGraph =
    createGraphFactory<AppGraph.Factory>().create(
        driverFactory = AndroidDatabaseDriverFactory(context.applicationContext),
        dispatchers = defaultCoroutineDispatchers(),
    )
