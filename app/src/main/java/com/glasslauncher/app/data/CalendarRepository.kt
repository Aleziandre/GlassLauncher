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

    suspend fun loadNextUpcomingEvent(): CalendarEventPreview? = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext null

        val now = System.currentTimeMillis()
        val endWindow = now + 48L * 60L * 60L * 1000L

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, now)
        ContentUris.appendId(uriBuilder, endWindow)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY
        )

        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val title = cursor.getString(0)?.trim().orEmpty()
                    val begin = cursor.getLong(1)
                    val allDay = cursor.getInt(2) == 1
                    if (title.isBlank()) continue
                    if (!allDay && begin < now - 15 * 60 * 1000L) continue

                    val timeLabel = if (allDay) {
                        "All day"
                    } else {
                        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(begin))
                    }
                    return@runCatching CalendarEventPreview(
                        title = title,
                        timeLabel = timeLabel
                    )
                }
                null
            }
        }.getOrNull()
    }
}
