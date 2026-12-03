package com.antihb.domain

import com.antihb.testing.Datasets
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DashboardTimelineTest {
    private val zone = Datasets.zone
    private val today = LocalDate.of(2026, 3, 10)
    private fun items(day: Int, entries: List<Entry> = Datasets.ds1, now: Instant = Datasets.clock.instant()) =
        TimelineData.items(entries, LocalDate.of(2026, 3, day), zone, now)

    @Test fun U13_ds1Counts() {
        assertEquals(ChartRange(today.minusDays(2), today.plusDays(2)), DashboardData.range(Datasets.ds1, today, zone))
        assertEquals(
            listOf(Triple(1, 2, 1), Triple(2, 1, 1), Triple(0, 0, 0), Triple(0, 0, 0), Triple(0, 1, 0)),
            DashboardData.counts(Datasets.ds1, today.minusDays(2), 5, zone).map { Triple(it.heartburn, it.food, it.drinks) },
        )
    }

    @Test fun U14_emptyAndFutureOnly() {
        assertNull(DashboardData.range(emptyList(), today, zone))
        assertEquals(ChartRange(today, today.plusDays(2)), DashboardData.range(listOf(Datasets.ds1.last()), today, zone))
    }

    @Test fun U15_U21_endDateAndWindow() {
        val attack = Datasets.ds1[3].copy(end = Datasets.time("2026-03-12T00:00"))
        assertEquals(today.plusDays(2), DashboardData.range(listOf(attack), today, zone)?.last)
        assertEquals(listOf(1, 0, 0, 0, 0), DashboardData.counts(listOf(attack), today.minusDays(2), 5, zone).map { it.heartburn })
        val entries = listOf(Datasets.ds1.first().copy(start = Datasets.time("2024-01-01T00:00")), Datasets.ds1.last().copy(start = Datasets.time("2027-01-01T00:00")))
        assertEquals(7, DashboardData.counts(entries, today, 7, zone).size)
        assertTrue(DashboardData.counts(entries, today, 7, zone).all { it.food == 0 })
    }

    @Test fun U16_overnightClipped() {
        assertEquals(5, Duration.between(items(8).last().start, items(8).last().end).toMinutes())
        val first = items(9).first()
        assertEquals(4L, first.entry.id)
        assertEquals(5, Duration.between(first.start, first.end).toMinutes())
    }

    @Test fun U17_midnightAndPoint() {
        val attack = Datasets.ds1[3].copy(end = Datasets.time("2026-03-09T00:00"))
        assertTrue(items(9, listOf(attack)).isEmpty())
        val point = attack.copy(start = attack.end!!, end = attack.end)
        assertEquals(1, items(9, listOf(point)).size)
        assertEquals(items(9, listOf(point)).first().start, items(9, listOf(point)).first().end)
    }

    @Test fun U18_U27_ongoingAndFutureMarkers() {
        val ongoing = items(10).single()
        assertEquals(720, Duration.between(ongoing.start, ongoing.end).toMinutes())
        assertTrue(items(11).isEmpty())
        val future = items(12, Datasets.ds2).single()
        assertEquals(future.start, future.end)
        val later = Instant.ofEpochMilli(Datasets.time("2026-03-12T15:02"))
        val started = items(12, Datasets.ds2, later).single()
        assertEquals(2, Duration.between(started.start, started.end).toMinutes())
        assertNull(OngoingAttackRule.active(Datasets.ds2, Datasets.clock.instant()))
        assertEquals(10L, OngoingAttackRule.active(Datasets.ds2, later)?.id)
        assertEquals(8L, OngoingAttackRule.active(Datasets.ds1, Datasets.clock.instant())?.id)
    }

    @Test fun U28_targetsAndZoom() {
        val events = listOf(Datasets.ds1[4], Datasets.ds1[5].copy(start = Datasets.ds1[4].start))
        val day = CalendarRules.day(today.minusDays(1), zone)
        val targets = TimelineLayout.targets(items(9, events), day.start, 1440f, 1440f)
        assertEquals(1, targets.size)
        assertEquals(2, targets.single().items.size)
        assertTrue(targets.single().right - targets.single().left >= 48)
        assertEquals(30f, TimelineLayout.span(1f, 1440f))
        assertEquals(1440f, TimelineLayout.span(3000f, 1440f))
    }
}
