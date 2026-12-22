package ru.tguproj.rhythm.di

import app.cash.sqldelight.db.SqlDriver
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.data.local.DatabaseDriverFactory
import ru.tguproj.rhythm.data.local.db.RhythmDatabase
import ru.tguproj.rhythm.data.local.platformIoDispatcher
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository
import ru.tguproj.rhythm.ui.root.DefaultRootComponent

@DependencyGraph(AppScope::class)
interface AppGraph {
    val sqlDriver: SqlDriver
    val database: RhythmDatabase
    val taskListRepository: TaskListRepository
    val taskRepository: TaskRepository
    val preferencesRepository: PreferencesRepository
    val rootComponentFactory: DefaultRootComponent.Factory

    @Provides
    @SingleIn(AppScope::class)
    fun provideSqlDriver(driverFactory: DatabaseDriverFactory): SqlDriver =
        driverFactory.createDriver()

    @Provides
    @SingleIn(AppScope::class)
    fun provideRhythmDatabase(driver: SqlDriver): RhythmDatabase =
        RhythmDatabase(driver)

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides driverFactory: DatabaseDriverFactory,
            @Provides dispatchers: CoroutineDispatchers,
        ): AppGraph
    }
}

fun defaultCoroutineDispatchers(): CoroutineDispatchers = CoroutineDispatchers(
    io = platformIoDispatcher,
    mainImmediate = Dispatchers.Main.immediate,
    default = Dispatchers.Default,
)
