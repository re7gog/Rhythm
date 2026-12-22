package ru.tguproj.rhythm.data.system

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import ru.tguproj.rhythm.domain.model.IdGenerator
import ru.tguproj.rhythm.domain.model.TimeProvider

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

    override fun today(): LocalDate = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
}

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class UuidIdGenerator : IdGenerator {
    @OptIn(ExperimentalUuidApi::class)
    override fun nextId(): String = Uuid.random().toString()
}
