package com.example.scoutface.brain

import java.util.Calendar
import java.util.TimeZone

/**
 * Which day an event really belongs to. Android stores an all-day event as midnight UTC, so
 * read as a normal time it lands on the evening before in the Americas.
 */
object ScoutCalendarDay {

    /** The local moment an event starts or ends: midnight of the intended date when all-day. */
    fun localMs(rawMs: Long, allDay: Boolean, zone: TimeZone = TimeZone.getDefault()): Long {
        if (!allDay) return rawMs
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = rawMs }
        return Calendar.getInstance(zone).apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** True when the event touches [fromMs, toMs). An event that ends as the day begins does not. */
    fun overlaps(
        startMs: Long, endMs: Long, allDay: Boolean,
        fromMs: Long, toMs: Long, zone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val start = localMs(startMs, allDay, zone)
        val end = localMs(endMs, allDay, zone)
        return start < toMs && (end > fromMs || start >= fromMs)
    }
}
