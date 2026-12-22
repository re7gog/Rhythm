package ru.tguproj.rhythm.data.reminder

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.tguproj.rhythm.domain.reminder.AppForegroundSignals
import ru.tguproj.rhythm.domain.reminder.PendingTaskNavigator

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class DefaultPendingTaskNavigator : PendingTaskNavigator {
    private val _pendingTaskId = MutableStateFlow<String?>(null)
    override val pendingTaskId: StateFlow<String?> = _pendingTaskId.asStateFlow()

    override fun requestOpenTask(taskId: String) {
        if (taskId.isNotBlank()) {
            _pendingTaskId.value = taskId
        }
    }

    override fun consumePendingTask(taskId: String) {
        _pendingTaskId.compareAndSet(taskId, null)
    }
}

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class DefaultAppForegroundSignals : AppForegroundSignals {
    private val _resumed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val resumed: Flow<Unit> = _resumed.asSharedFlow()

    override fun notifyAppResumed() {
        _resumed.tryEmit(Unit)
    }
}
