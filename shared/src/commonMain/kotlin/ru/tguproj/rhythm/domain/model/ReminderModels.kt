package ru.tguproj.rhythm.domain.model

enum class NotificationPermissionStatus {
    GRANTED,
    NOT_DETERMINED,
    DENIED,
    DENIED_PERMANENTLY,
}

enum class ReminderScheduleOutcome {
    SCHEDULED_EXACT,
    SCHEDULED_INEXACT,
    SKIPPED_PAST_OR_INACTIVE,
    PERMISSION_REQUIRED,
    FAILED,
}
