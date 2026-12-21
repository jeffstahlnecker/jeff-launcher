package dev.jeffstahlnecker.launcher.data.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class IcsParserTest {

    @Test
    fun `detects single and multi day all day vacation events including unfolded lines`() {
        val ics = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20261222
            DTEND;VALUE=DATE:20261225
            SUMMARY:Family Winter
              Urlaub
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20261228
            DTEND;VALUE=DATE:20261229
            SUMMARY:Dentist Appointment
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val keywords = listOf("Vacation", "Urlaub", "PTO")
        val zone = ZoneId.of("Europe/Berlin")

        assertNull(IcsParser.findVacationEventForDate(ics, LocalDate.of(2026, 12, 21), keywords, zone))
        assertEquals("Family Winter Urlaub", IcsParser.findVacationEventForDate(ics, LocalDate.of(2026, 12, 22), keywords, zone))
        assertEquals("Family Winter Urlaub", IcsParser.findVacationEventForDate(ics, LocalDate.of(2026, 12, 24), keywords, zone))
        // DTEND VALUE=DATE is exclusive in RFC 5545
        assertNull(IcsParser.findVacationEventForDate(ics, LocalDate.of(2026, 12, 25), keywords, zone))
        assertNull(IcsParser.findVacationEventForDate(ics, LocalDate.of(2026, 12, 28), keywords, zone))
    }
}
