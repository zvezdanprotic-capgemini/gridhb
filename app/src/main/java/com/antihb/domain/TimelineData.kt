package com.antihb.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class TimelineItem(val entry: Entry, val start: Instant, val end: Instant)

object TimelineData {
    fun items(entries: List<Entry>, date: LocalDate, zone: ZoneId, now: Instant): List<TimelineItem> {
        val day = CalendarRules.day(date, zone)
        return entries.mapNotNull { entry ->
            if (entry.kind != EntryKind.HEARTBURN) {
                if (day.contains(entry.instant)) TimelineItem(entry, entry.instant, entry.instant) else null
            } else {
                val end = maxOf(entry.instant, entry.endInstant ?: now)
                if (end == entry.instant) {
                    if (day.contains(entry.instant)) TimelineItem(entry, entry.instant, end) else null
                } else if (entry.instant < day.end && end > day.start) {
                    TimelineItem(entry, maxOf(entry.instant, day.start), minOf(end, day.end))
                } else null
            }
        }.sortedWith(compareBy({ it.start }, { it.entry.start }, { it.entry.id }))
    }
}

data class TimelineTarget(val items: List<TimelineItem>, val left: Float, val right: Float)

object TimelineLayout {
    fun span(requestedMinutes: Float, dayMinutes: Float): Float = requestedMinutes.coerceIn(30f, dayMinutes)

    fun targets(items: List<TimelineItem>, dayStart: Instant, width: Float, dayMinutes: Float): List<TimelineTarget> {
        val targets = items.map {
            val left = (java.time.Duration.between(dayStart, it.start).toMinutes() / dayMinutes) * width
            val end = (java.time.Duration.between(dayStart, it.end).toMinutes() / dayMinutes) * width
            TimelineTarget(listOf(it), left - 24f, maxOf(left + 24f, end + 24f))
        }.sortedBy { it.left }
        val clusters = mutableListOf<TimelineTarget>()
        for (target in targets) {
            val last = clusters.lastOrNull()
            if (last != null && target.left <= last.right) {
                clusters[clusters.lastIndex] = TimelineTarget(last.items + target.items, last.left, maxOf(last.right, target.right))
            } else clusters += target
        }
        return clusters
    }
}
