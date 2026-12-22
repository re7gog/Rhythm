package ru.tguproj.rhythm.di

import app.cash.sqldelight.db.SqlDriver
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import ru.tguproj.rhythm.data.local.DatabaseDriverFactory
import ru.tguproj.rhythm.data.local.db.RhythmDatabase

@DependencyGraph(AppScope::class)
interface AppGraph : ViewModelGraph {
    val sqlDriver: SqlDriver
    val database: RhythmDatabase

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
        ): AppGraph
    }
}
