package dev.jeffstahlnecker.launcher.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import dev.jeffstahlnecker.launcher.domain.model.VacationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId

data class DeviceCalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String
)

class VacationDetector(private val context: Context) {

    private val icsCacheFile: File
        get() = File(context.filesDir, "vacation_ics_cache.ics")

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun listDeviceCalendars(): List<DeviceCalendarInfo> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyList()
        val result = mutableListOf<DeviceCalendarInfo>()
        runCatching {
            val projection = arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.ACCOUNT_NAME
            )
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    result += DeviceCalendarInfo(
                        id = cursor.getLong(0),
                        displayName = cursor.getString(1).orEmpty().ifBlank { "Calendar" },
                        accountName = cursor.getString(2).orEmpty()
                    )
                }
            }
        }
        result
    }

    suspend fun detectVacationToday(config: VacationConfig): String? = withContext(Dispatchers.IO) {
        if (!config.enabled) return@withContext null
        val today = LocalDate.now()
        val keywords = config.keywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (keywords.isEmpty()) return@withContext null

        // 1. Check user-selected local/synced calendars via CalendarContract (if permitted).
        if (hasCalendarPermission()) {
            val fromCalendar = queryCalendarContract(today, config.selectedCalendarIds, keywords)
            if (fromCalendar != null) return@withContext fromCalendar
        }

        // 2. Check optional ICS feed URL (e.g., private Outlook/Google/Nextcloud ICS link).
        val icsUrl = config.icsUrl.trim()
        if (icsUrl.isNotBlank()) {
            val icsText = fetchOrLoadCachedIcs(icsUrl)
            if (!icsText.isNullOrBlank()) {
                return@withContext IcsParser.findVacationEventForDate(
                    icsContent = icsText,
                    targetDate = today,
                    keywords = config.keywords,
                    zoneId = ZoneId.systemDefault()
                )
            }
        }

        null
    }

    private fun queryCalendarContract(
        today: LocalDate,
        selectedIds: Set<Long>,
        keywords: List<String>
    ): String? {
        return runCatching {
            val zone = ZoneId.systemDefault()
            val startMillis = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, startMillis)
            ContentUris.appendId(builder, endMillis)

            val projection = arrayOf(
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.TITLE
            )
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val calId = cursor.getLong(0)
                    if (selectedIds.isNotEmpty() && calId !in selectedIds) continue
                    val title = cursor.getString(1).orEmpty()
                    val lower = title.lowercase()
                    if (keywords.any { lower.contains(it) }) {
                        return@runCatching title
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun fetchOrLoadCachedIcs(rawUrl: String): String? {
        val fetched = runCatching {
            val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            try {
                if (conn.responseCode in 200..299) {
                    val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    icsCacheFile.writeText(text, Charsets.UTF_8)
                    text
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()

        return fetched ?: runCatching {
            if (icsCacheFile.exists()) icsCacheFile.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }
}
