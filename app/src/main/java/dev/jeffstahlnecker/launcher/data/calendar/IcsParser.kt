package dev.jeffstahlnecker.launcher.data.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class IcsEvent(
    val summary: String,
    val startDate: LocalDate,
    val endDateExclusive: LocalDate
)

object IcsParser {

    private val basicDateFmt = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val basicDateTimeFmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    fun findVacationEventForDate(
        icsContent: String,
        targetDate: LocalDate,
        keywords: List<String>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        val normalizedKeywords = keywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (normalizedKeywords.isEmpty()) return null
        val events = parseEvents(icsContent, zoneId)
        return events.firstOrNull { event ->
            val coversDate = !targetDate.isBefore(event.startDate) && targetDate.isBefore(event.endDateExclusive)
            val summaryLower = event.summary.lowercase()
            coversDate && normalizedKeywords.any { summaryLower.contains(it) }
        }?.summary
    }

    fun parseEvents(icsContent: String, zoneId: ZoneId = ZoneId.systemDefault()): List<IcsEvent> {
        val unfoldedLines = unfoldLines(icsContent)
        val events = mutableListOf<IcsEvent>()
        var inEvent = false
        var summary = ""
        var dtStartRaw: String? = null
        var dtEndRaw: String? = null
        var dtStartIsDateOnly = false

        for (line in unfoldedLines) {
            when {
                line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    summary = ""
                    dtStartRaw = null
                    dtEndRaw = null
                    dtStartIsDateOnly = false
                }

                line.equals("END:VEVENT", ignoreCase = true) -> {
                    if (inEvent && dtStartRaw != null) {
                        val startDate = parseDate(dtStartRaw, dtStartIsDateOnly, zoneId)
                        if (startDate != null) {
                            val endDate = dtEndRaw?.let { parseEndDate(it, dtStartIsDateOnly, startDate, zoneId) }
                                ?: startDate.plusDays(1)
                            events += IcsEvent(
                                summary = unescapeText(summary),
                                startDate = startDate,
                                endDateExclusive = if (endDate.isAfter(startDate)) endDate else startDate.plusDays(1)
                            )
                        }
                    }
                    inEvent = false
                }

                inEvent -> {
                    val colonIdx = line.indexOf(':')
                    if (colonIdx <= 0) continue
                    val propPart = line.substring(0, colonIdx)
                    val valuePart = line.substring(colonIdx + 1).trim()
                    val propName = propPart.substringBefore(';').uppercase()
                    when (propName) {
                        "SUMMARY" -> summary = valuePart
                        "DTSTART" -> {
                            dtStartRaw = valuePart
                            dtStartIsDateOnly = propPart.uppercase().contains("VALUE=DATE") &&
                                !propPart.uppercase().contains("VALUE=DATE-TIME")
                        }

                        "DTEND" -> dtEndRaw = valuePart
                    }
                }
            }
        }
        return events
    }

    private fun unfoldLines(raw: String): List<String> {
        val physical = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        val result = mutableListOf<String>()
        for (line in physical) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && result.isNotEmpty()) {
                result[result.lastIndex] = result.last() + line.drop(1)
            } else {
                result += line
            }
        }
        return result
    }

    private fun parseDate(raw: String, forceDateOnly: Boolean, zoneId: ZoneId): LocalDate? {
        return runCatching {
            when {
                forceDateOnly || (raw.length == 8 && raw.all { it.isDigit() }) ->
                    LocalDate.parse(raw.take(8), basicDateFmt)

                raw.endsWith("Z") && raw.length >= 16 -> {
                    val localDt = LocalDateTime.parse(raw.take(15), basicDateTimeFmt)
                    Instant.ofEpochSecond(localDt.toEpochSecond(java.time.ZoneOffset.UTC))
                        .atZone(zoneId)
                        .toLocalDate()
                }

                raw.length >= 15 && raw.contains('T') ->
                    LocalDateTime.parse(raw.take(15), basicDateTimeFmt).toLocalDate()

                else -> null
            }
        }.getOrNull()
    }

    private fun parseEndDate(
        raw: String,
        startWasDateOnly: Boolean,
        startDate: LocalDate,
        zoneId: ZoneId
    ): LocalDate? {
        val isDateOnly = startWasDateOnly || (raw.length == 8 && raw.all { it.isDigit() })
        val parsed = parseDate(raw, isDateOnly, zoneId) ?: return null
        return if (isDateOnly) {
            // Per RFC 5545, VALUE=DATE DTEND is exclusive.
            parsed
        } else {
            // Include the ending day for timed multi-day events.
            if (parsed.isBefore(startDate)) startDate.plusDays(1) else parsed.plusDays(1)
        }
    }

    private fun unescapeText(value: String): String =
        value.replace("\\,", ",").replace("\\;", ";").replace("\\n", " ").replace("\\\\", "\\")
}
