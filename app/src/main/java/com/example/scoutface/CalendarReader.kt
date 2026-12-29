package com.example.scoutface

import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract
import com.example.scoutface.brain.ScoutCalendarDay
import java.util.Calendar

data class CalendarEvent(
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val allDay: Boolean
)

// Read-only calendar access for Calendar Awareness. Every method here does a single
// ContentResolver.query() against CalendarContract.Instances — never insert/update/delete.
// The projection below is the entire set of fields ever read: title, start, end, all-day.
// No description, attendees, location, or reminders are queried or stored anywhere.
class CalendarReader(private val context: Context) {

    private val projection = arrayOf(
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY
    )

    private fun hasPermission(): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.READ_CALENDAR
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** True when the last look failed, so an empty list must not be spoken as a free day. */
    var lastReadFailed = false
        private set

    fun eventsBetween(startMs: Long, endMs: Long): List<CalendarEvent> {
        lastReadFailed = true
        if (!hasPermission()) return emptyList()
        val out = mutableListOf<CalendarEvent>()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            // A day wider each way: all-day events are stored in UTC, and are sorted out below.
            ContentUris.appendId(this, startMs - DAY_MS)
            ContentUris.appendId(this, endMs + DAY_MS)
        }.build()
        try {
            context.contentResolver.query(
                uri, projection, null, null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                lastReadFailed = false
                while (cursor.moveToNext()) {
                    out.add(
                        CalendarEvent(
                            title = cursor.getString(0) ?: "Untitled event",
                            startMs = cursor.getLong(1),
                            endMs = cursor.getLong(2),
                            allDay = cursor.getInt(3) != 0
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Provider missing, malformed, or access revoked mid-query.
            lastReadFailed = true
        }
        return out
            .filter { ScoutCalendarDay.overlaps(it.startMs, it.endMs, it.allDay, startMs, endMs) }
            .sortedBy { ScoutCalendarDay.localMs(it.startMs, it.allDay) }
    }

    fun eventsToday(): List<CalendarEvent> = dayRange(0).let { eventsBetween(it.first, it.second) }

    fun eventsTomorrow(): List<CalendarEvent> = dayRange(1).let { eventsBetween(it.first, it.second) }

    // Events on an arbitrary date -- startOfDayMs must already be midnight for that date
    // (CalendarDateParser.parseDate() returns exactly that).
    fun eventsOnDate(startOfDayMs: Long): List<CalendarEvent> {
        val cal = Calendar.getInstance().apply { timeInMillis = startOfDayMs; add(Calendar.DAY_OF_YEAR, 1) }
        return eventsBetween(startOfDayMs, cal.timeInMillis)
    }

    fun eventsThisWeek(): List<CalendarEvent> {
        val start = startOfToday()
        val cal = Calendar.getInstance().apply { timeInMillis = start; add(Calendar.DAY_OF_YEAR, 7) }
        return eventsBetween(start, cal.timeInMillis)
    }

    // Soonest upcoming event from right now, searching up to [windowDays] ahead.
    fun nextEvent(windowDays: Int = 60): CalendarEvent? {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, windowDays) }
        return eventsBetween(now, cal.timeInMillis).firstOrNull()
    }

    // Title-substring search across an upcoming window — e.g. "Nick's vet appointment".
    fun findByTitle(keyword: String, windowDays: Int = 120): CalendarEvent? {
        val term = keyword.trim()
        if (term.isEmpty()) return null
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, windowDays) }
        return eventsBetween(now, cal.timeInMillis)
            .firstOrNull { it.title.contains(term, ignoreCase = true) }
    }

    private companion object { const val DAY_MS = 86_400_000L }

    private fun startOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun dayRange(offsetDays: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = startOfToday(); add(Calendar.DAY_OF_YEAR, offsetDays) }
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return start to cal.timeInMillis
    }
}
