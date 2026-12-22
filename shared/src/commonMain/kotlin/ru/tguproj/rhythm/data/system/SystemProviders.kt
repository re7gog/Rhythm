package ru.tguproj.rhythm.data.system

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import ru.tguproj.rhythm.domain.model.IdGenerator
import ru.tguproj.rhythm.domain.model.TimeProvider

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SystemTimeProvider : TimeProvider {
    private fun currentTimeZone() = TimeZoneContext.System.currentTimeZone()

    override fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

    override fun today(): LocalDate = Clock.System.todayIn(currentTimeZone())

    override fun nowLocalDateTime(): LocalDateTime = Clock.System.now().toLocalDateTime(currentTimeZone())

    override fun localDateTimeToEpochMillis(dateTime: LocalDateTime): Long =
        dateTime.toInstant(currentTimeZone(), TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()

    override fun epochMillisToLocalDateTime(epochMillis: Long): LocalDateTime =
        Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(currentTimeZone())
}

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class UuidIdGenerator : IdGenerator {
    @OptIn(ExperimentalUuidApi::class)
    override fun nextId(): String = Uuid.random().toString()
}
