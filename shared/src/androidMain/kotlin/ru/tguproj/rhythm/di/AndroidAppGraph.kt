package ru.tguproj.rhythm.di

import android.content.Context
import dev.zacsweers.metro.createGraphFactory
import ru.tguproj.rhythm.data.local.AndroidDatabaseDriverFactory
import ru.tguproj.rhythm.data.local.AndroidPreferencesDataStoreFactory

fun createAppGraph(context: Context): AppGraph {
    val appContext = context.applicationContext
    return createGraphFactory<AppGraph.Factory>().create(
        driverFactory = AndroidDatabaseDriverFactory(appContext),
        preferencesDataStoreFactory = AndroidPreferencesDataStoreFactory(appContext),
        dispatchers = defaultCoroutineDispatchers(),
    )
}
