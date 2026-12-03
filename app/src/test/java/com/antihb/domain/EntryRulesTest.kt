package com.antihb.domain

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryRulesTest {
    private val now = Instant.parse("2026-03-10T10:05:37Z")
    private val minute = Instant.parse("2026-03-10T10:05:00Z")

    @Test fun U01_U02_U03_U22_consumptionValidationAndTrimming() {
        val valid = EntryValidation.consumption(now, "  apple  ", "  large  ")
        assertEquals("apple", valid.value?.description)
        assertEquals("large", valid.value?.size)
        assertEquals(minute, valid.value?.occurredAt)
        assertTrue(EntryValidation.consumption(null, " ", "").errors.keys.containsAll(listOf("time", "description")))
        assertTrue(EntryValidation.consumption(now, "x".repeat(200), "y".repeat(100)).errors.isEmpty())
        assertTrue(EntryValidation.consumption(now, "x".repeat(201), "y".repeat(101)).errors.keys.containsAll(listOf("description", "size")))
    }

    @Test fun U04_U05_U06_U07_U08_U23_heartburnValidation() {
        assertTrue(EntryValidation.heartburn(now, null, 1, "").errors.isEmpty())
        assertTrue(EntryValidation.heartburn(now, minute, 10, "x".repeat(1000)).errors.isEmpty())
        assertEquals(minute, EntryValidation.heartburn(now, minute, 10, "").value?.start)
        for (severity in listOf(null, 0, 11)) {
            assertTrue("severity" in EntryValidation.heartburn(now, null, severity, "").errors)
        }
        assertTrue("description" in EntryValidation.heartburn(now, null, 1, "x".repeat(1001)).errors)
        assertTrue("start" in EntryValidation.heartburn(null, null, 1, "").errors)
        assertTrue("end" in EntryValidation.heartburn(now, minute.minusSeconds(60), 1, "").errors)
    }

    @Test fun U24_U25_overlapAndOpenEndedAttacks() {
        fun attack(id: Long, start: Long, end: Long?) = AttackInterval(id, minute.plusSeconds(start * 60), end?.let { minute.plusSeconds(it * 60) })
        val saved = attack(1, 0, 10)
        for (candidate in listOf(attack(2, 5, 15), attack(2, 2, 4), attack(2, -10, 20), attack(2, 0, 0))) {
            assertTrue(AttackOverlapRule.conflicts(candidate, saved))
        }
        assertFalse(AttackOverlapRule.conflicts(attack(2, 10, 12), saved))
        assertFalse(AttackOverlapRule.conflicts(attack(2, -10, 0), saved))
        assertFalse(AttackOverlapRule.conflicts(attack(1, 0, 12), saved))
        assertTrue(AttackOverlapRule.conflicts(
            AttackInterval(null, minute, null),
            AttackInterval(null, minute.plusSeconds(60), null),
        ))
        val ongoing = attack(3, 240, null)
        assertTrue(AttackOverlapRule.conflicts(attack(4, 300, 305), ongoing))
        assertTrue(AttackOverlapRule.conflicts(attack(4, 230, 250), ongoing))
        assertFalse(AttackOverlapRule.conflicts(attack(4, 230, 240), ongoing))
        assertTrue(AttackOverlapRule.conflicts(attack(4, 180, null), ongoing))
    }

    @Test fun U09_U23_nowUsesInjectedClockAndMinutes() {
        assertEquals(minute, CalendarRules.now(Clock.fixed(now, ZoneOffset.UTC)))
    }

    @Test fun U10_U11_U12_dstResolutionAndDayLength() {
        val zone = ZoneId.of("Europe/Belgrade")
        val spring = CalendarRules.resolve(LocalDateTime.of(2026, 3, 29, 2, 30), zone)
        assertEquals(LocalDateTime.of(2026, 3, 29, 3, 30), spring.localTime)
        assertTrue(spring.adjusted)
        val autumn = CalendarRules.resolve(LocalDateTime.of(2026, 10, 25, 2, 30), zone)
        assertEquals(ZoneOffset.ofHours(2), autumn.instant.atZone(zone).offset)
        assertFalse(autumn.adjusted)
        assertEquals(23, CalendarRules.day(LocalDate.of(2026, 3, 29), zone).duration.toHours())
        assertEquals(25, CalendarRules.day(LocalDate.of(2026, 10, 25), zone).duration.toHours())
    }

    @Test fun U19_U20_U26_groupingAndFixedFormats() {
        val instant = Instant.parse("2026-03-08T23:30:00Z")
        assertEquals(LocalDate.of(2026, 3, 9), instant.atZone(ZoneId.of("Europe/Belgrade")).toLocalDate())
        assertEquals(LocalDate.of(2026, 3, 8), instant.atZone(ZoneId.of("America/New_York")).toLocalDate())
        val day = CalendarRules.day(LocalDate.of(2026, 3, 9), ZoneId.of("Europe/Belgrade"))
        assertTrue(day.contains(day.start))
        assertFalse(day.contains(day.start.minusSeconds(60)))
        assertFalse(day.contains(day.end))
        val dateTime = LocalDateTime.of(2026, 12, 3, 14, 5)
        assertEquals("03.12.2026", DateTimeFormats.date(dateTime.toLocalDate()))
        assertEquals("14:05", DateTimeFormats.time(dateTime.toLocalTime()))
    }
}
