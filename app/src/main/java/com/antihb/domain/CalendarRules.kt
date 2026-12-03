package com.antihb.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class ResolvedLocalTime(val instant: Instant, val localTime: LocalDateTime, val adjusted: Boolean)
data class DayInterval(val start: Instant, val end: Instant) {
    val duration: Duration get() = Duration.between(start, end)
    fun contains(instant: Instant): Boolean = instant >= start && instant < end
}

object CalendarRules {
    fun now(clock: Clock): Instant = clock.instant().truncatedTo(ChronoUnit.MINUTES)

    fun resolve(local: LocalDateTime, zone: ZoneId): ResolvedLocalTime {
        val minute = local.truncatedTo(ChronoUnit.MINUTES)
        val resolved = minute.atZone(zone)
        return ResolvedLocalTime(resolved.toInstant(), resolved.toLocalDateTime(), resolved.toLocalDateTime() != minute)
    }

    fun day(date: LocalDate, zone: ZoneId): DayInterval =
        DayInterval(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant())
}
