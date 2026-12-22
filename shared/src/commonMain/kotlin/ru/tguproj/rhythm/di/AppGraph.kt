package ru.tguproj.rhythm.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.cash.sqldelight.db.SqlDriver
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import ru.tguproj.rhythm.data.local.CoroutineDispatchers
import ru.tguproj.rhythm.data.local.DatabaseDriverFactory
import ru.tguproj.rhythm.data.local.PreferencesDataStoreFactory
import ru.tguproj.rhythm.data.local.db.RhythmDatabase
import ru.tguproj.rhythm.data.local.platformIoDispatcher
import ru.tguproj.rhythm.domain.model.TimeProvider
import ru.tguproj.rhythm.domain.reminder.AppForegroundSignals
import ru.tguproj.rhythm.domain.reminder.NotificationPermissionController
import ru.tguproj.rhythm.domain.reminder.PendingTaskNavigator
import ru.tguproj.rhythm.domain.reminder.ReminderPlatformFactory
import ru.tguproj.rhythm.domain.reminder.TaskReminderScheduler
import ru.tguproj.rhythm.domain.repository.PreferencesRepository
import ru.tguproj.rhythm.domain.repository.TaskListRepository
import ru.tguproj.rhythm.domain.repository.TaskRepository
import ru.tguproj.rhythm.domain.usecase.CompleteTaskFromNotificationUseCase
import ru.tguproj.rhythm.domain.usecase.SyncTaskRemindersUseCase
import ru.tguproj.rhythm.ui.root.DefaultRootComponent

@DependencyGraph(AppScope::class)
interface AppGraph {
    val sqlDriver: SqlDriver
    val database: RhythmDatabase
    val preferencesDataStore: DataStore<Preferences>
    val taskListRepository: TaskListRepository
    val taskRepository: TaskRepository
    val preferencesRepository: PreferencesRepository
    val timeProvider: TimeProvider
    val taskReminderScheduler: TaskReminderScheduler
    val notificationPermissionController: NotificationPermissionController
    val pendingTaskNavigator: PendingTaskNavigator
    val appForegroundSignals: AppForegroundSignals
    val completeTaskFromNotificationUseCase: CompleteTaskFromNotificationUseCase
    val syncTaskRemindersUseCase: SyncTaskRemindersUseCase
    val rootComponentFactory: DefaultRootComponent.Factory

    @Provides
    @SingleIn(AppScope::class)
    fun provideSqlDriver(driverFactory: DatabaseDriverFactory): SqlDriver =
        driverFactory.createDriver()

    @Provides
    @SingleIn(AppScope::class)
    fun provideRhythmDatabase(driver: SqlDriver): RhythmDatabase =
        RhythmDatabase(driver)

    @Provides
    @SingleIn(AppScope::class)
    fun providePreferencesDataStore(
        preferencesDataStoreFactory: PreferencesDataStoreFactory,
    ): DataStore<Preferences> = preferencesDataStoreFactory.createDataStore()

    @Provides
    @SingleIn(AppScope::class)
    fun provideTaskReminderScheduler(
        reminderPlatformFactory: ReminderPlatformFactory,
        timeProvider: TimeProvider,
    ): TaskReminderScheduler = reminderPlatformFactory.createScheduler(timeProvider)

    @Provides
    @SingleIn(AppScope::class)
    fun provideNotificationPermissionController(
        reminderPlatformFactory: ReminderPlatformFactory,
    ): NotificationPermissionController = reminderPlatformFactory.createPermissionController()

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides driverFactory: DatabaseDriverFactory,
            @Provides preferencesDataStoreFactory: PreferencesDataStoreFactory,
            @Provides dispatchers: CoroutineDispatchers,
            @Provides reminderPlatformFactory: ReminderPlatformFactory,
        ): AppGraph
    }
}

fun defaultCoroutineDispatchers(): CoroutineDispatchers = CoroutineDispatchers(
    io = platformIoDispatcher,
    mainImmediate = Dispatchers.Main.immediate,
    default = Dispatchers.Default,
)
