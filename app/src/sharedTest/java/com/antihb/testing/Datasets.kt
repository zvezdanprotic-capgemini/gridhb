package com.antihb.testing

import com.antihb.domain.Entry
import com.antihb.domain.EntryKind
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

object Datasets {
    val zone: ZoneId = ZoneId.of("Europe/Belgrade")
    fun time(value: String): Long = LocalDateTime.parse(value).atZone(zone).toInstant().toEpochMilli()
    val clock: Clock = Clock.fixed(LocalDateTime.parse("2026-03-10T12:00").atZone(zone).toInstant(), zone)
    val ds1 = listOf(
        Entry(1, EntryKind.FOOD, time("2026-03-08T08:15"), description = "F1"),
        Entry(2, EntryKind.FOOD, time("2026-03-08T21:00"), description = "F2"),
        Entry(3, EntryKind.DRINK, time("2026-03-08T09:00"), description = "D1"),
        Entry(4, EntryKind.HEARTBURN, time("2026-03-08T23:55"), time("2026-03-09T00:05"), "H1", severity = 5),
        Entry(5, EntryKind.FOOD, time("2026-03-09T12:00"), description = "F3"),
        Entry(6, EntryKind.DRINK, time("2026-03-09T13:00"), description = "D2"),
        Entry(7, EntryKind.HEARTBURN, time("2026-03-09T13:15"), time("2026-03-09T13:20"), "H2", severity = 5),
        Entry(8, EntryKind.HEARTBURN, time("2026-03-09T14:00"), description = "H3", severity = 5),
        Entry(9, EntryKind.FOOD, time("2026-03-12T10:00"), description = "F4"),
    )
    val ds2 = listOf(Entry(10, EntryKind.HEARTBURN, time("2026-03-12T15:00"), severity = 5))
}
