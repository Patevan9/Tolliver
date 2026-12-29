package com.example.scoutface.brain

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutCalendarDayTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val newYork = TimeZone.getTimeZone("America/New_York")
    private val tokyo = TimeZone.getTimeZone("Asia/Tokyo")

    private fun at(zone: TimeZone, day: Int, hour: Int = 0): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, Calendar.DECEMBER, day, hour, 0) }.timeInMillis

    private fun allDayOn(day: Int, from: Int, zone: TimeZone) =
        ScoutCalendarDay.overlaps(at(utc, day), at(utc, day + 1), true, at(zone, from), at(zone, from + 1), zone)

    @Test fun `an all-day event belongs to its own day only`() {
        for (zone in listOf(newYork, tokyo, utc)) {
            assertFalse(allDayOn(29, 28, zone))
            assertTrue(allDayOn(29, 29, zone))
            assertFalse(allDayOn(29, 30, zone))
        }
    }

    @Test fun `an all-day event starts at local midnight of its date`() {
        assertEquals(at(newYork, 29), ScoutCalendarDay.localMs(at(utc, 29), true, newYork))
    }

    @Test fun `a noon event is found on its day and its time is untouched`() {
        val noon = at(newYork, 29, 12)
        assertEquals(noon, ScoutCalendarDay.localMs(noon, false, newYork))
        assertTrue(ScoutCalendarDay.overlaps(noon, noon + 1_800_000, false, at(newYork, 29), at(newYork, 30), newYork))
        assertFalse(ScoutCalendarDay.overlaps(noon, noon + 1_800_000, false, at(newYork, 30), at(newYork, 31), newYork))
    }

    @Test fun `an event ending at midnight is not on the next day`() {
        assertFalse(ScoutCalendarDay.overlaps(at(newYork, 28, 22), at(newYork, 29), false, at(newYork, 29), at(newYork, 30), newYork))
    }

    @Test fun `an event with no length still counts at midnight`() {
        assertTrue(ScoutCalendarDay.overlaps(at(newYork, 29), at(newYork, 29), false, at(newYork, 29), at(newYork, 30), newYork))
    }
}
