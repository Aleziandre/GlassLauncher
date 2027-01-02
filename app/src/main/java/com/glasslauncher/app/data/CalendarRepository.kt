package com.glasslauncher.app.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CalendarRepository(private val context: Context) {

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadNextUpcomingEvent(): CalendarEventPreview? =
        loadUpcomingEvents(limit = 1).firstOrNull()

    suspend fun loadUpcomingEvents(limit: Int = 4): List<CalendarEventPreview> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission() || limit <= 0) return@withContext emptyList()

        val now = System.currentTimeMillis()
        val endWindow = now + 7L * 24L * 60L * 60L * 1000L

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, now)
        ContentUris.appendId(uriBuilder, endWindow)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY
        )

        val todayCal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val todayYear = todayCal.get(java.util.Calendar.YEAR)
        val todayDayOfYear = todayCal.get(java.util.Calendar.DAY_OF_YEAR)

        val tomorrowCal = (todayCal.clone() as java.util.Calendar).apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        val tomorrowYear = tomorrowCal.get(java.util.Calendar.YEAR)
        val tomorrowDayOfYear = tomorrowCal.get(java.util.Calendar.DAY_OF_YEAR)

        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val weekdayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val results = ArrayList<CalendarEventPreview>(limit)

        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < limit) {
                    val title = cursor.getString(0)?.trim().orEmpty()
                    val begin = cursor.getLong(1)
                    val allDay = cursor.getInt(2) == 1
                    if (title.isBlank()) continue
                    if (!allDay && begin < now - 15 * 60 * 1000L) continue

                    val evCal = java.util.Calendar.getInstance().apply { timeInMillis = begin }
                    val evYear = evCal.get(java.util.Calendar.YEAR)
                    val evDay = evCal.get(java.util.Calendar.DAY_OF_YEAR)

                    val dayLabel = when {
                        allDay || (evYear == todayYear && evDay == todayDayOfYear) -> "Today"
                        evYear == tomorrowYear && evDay == tomorrowDayOfYear -> "Tomorrow"
                        else -> weekdayFmt.format(Date(begin))
                    }

                    val timeLabel = if (allDay) {
                        "All day"
                    } else {
                        timeFmt.format(Date(begin))
                    }

                    results.add(
                        CalendarEventPreview(
                            title = title,
                            timeLabel = timeLabel,
                            dayLabel = dayLabel,
                            startMillis = begin
                        )
                    )
                }
            }
        }
        results
    }
}

