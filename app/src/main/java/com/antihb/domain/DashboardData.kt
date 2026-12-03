package com.antihb.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ChartRange(val first: LocalDate, val last: LocalDate)
data class DailyCounts(val date: LocalDate, val heartburn: Int, val food: Int, val drinks: Int)

object DashboardData {
    fun range(entries: List<Entry>, today: LocalDate, zone: ZoneId): ChartRange? {
        if (entries.isEmpty()) return null
        val dates = entries.flatMap { listOfNotNull(it.instant, it.endInstant) }.map { it.atZone(zone).toLocalDate() }
        return ChartRange(minOf(today, dates.min()), maxOf(today, dates.max()))
    }

    fun counts(entries: List<Entry>, first: LocalDate, days: Int, zone: ZoneId): List<DailyCounts> {
        require(days in 0..10000) { "Invalid chart window." }
        val grouped = entries.groupBy { it.instant.atZone(zone).toLocalDate() }
        return List(days) { index ->
            val day = first.plusDays(index.toLong())
            val events = grouped[day].orEmpty()
            DailyCounts(day, events.count { it.kind == EntryKind.HEARTBURN }, events.count { it.kind == EntryKind.FOOD }, events.count { it.kind == EntryKind.DRINK })
        }
    }
}

object OngoingAttackRule {
    fun active(entries: List<Entry>, now: Instant): Entry? =
        entries.find { it.kind == EntryKind.HEARTBURN && it.end == null && it.instant <= now }
}
