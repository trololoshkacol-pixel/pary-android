package com.pary.app.data

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ICalendarScheduleImporterTest {
    private val monday = LocalDate.of(2026, 9, 7)

    @Test
    fun importsWeeklyEventsAndUnfoldsLongSummary() {
        val ics = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            DTSTART;TZID=Asia/Almaty:20260907T090000
            DTEND;TZID=Asia/Almaty:20260907T103000
            RRULE:FREQ=WEEKLY;BYDAY=MO,WE
            SUMMARY:Высшая математика с дополнительным 
             продолжением названия
            LOCATION:Аудитория 204
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val result = ICalendarScheduleImporter.parse(
            ics,
            monday,
            Parity.NUM,
            ZoneId.of("Asia/Almaty")
        )
        assertEquals(2, result.lessons.size)
        assertEquals(
            "Высшая математика с дополнительным продолжением названия",
            result.lessons.first().name
        )
        assertEquals("Аудитория 204", result.lessons.first().room)
        assertTrue(result.lessons.all { it.parity == Parity.BOTH })
        assertTrue(result.lessons.all { it.source == "calendar" })
    }

    @Test
    fun mapsBiweeklyEventsToCurrentNumeratorDenominatorAnchor() {
        val ics = """
            BEGIN:VEVENT
            DTSTART;TZID=Asia/Almaty:20260914T110000
            DTEND;TZID=Asia/Almaty:20260914T123000
            RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO
            SUMMARY:Физика
            END:VEVENT
        """.trimIndent()

        val result = ICalendarScheduleImporter.parse(
            ics,
            monday,
            Parity.NUM,
            ZoneId.of("Asia/Almaty")
        )
        assertEquals(1, result.lessons.size)
        assertEquals(Parity.DEN, result.lessons.single().parity)
    }

    @Test
    fun skipsOneOffAndAllDayEventsInsteadOfMakingThemWeekly() {
        val ics = """
            BEGIN:VEVENT
            DTSTART;TZID=Asia/Almaty:20260907T090000
            DTEND;TZID=Asia/Almaty:20260907T100000
            SUMMARY:Разовая консультация
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20260908
            DTEND;VALUE=DATE:20260909
            RRULE:FREQ=WEEKLY
            SUMMARY:Каникулы
            END:VEVENT
        """.trimIndent()

        val result = ICalendarScheduleImporter.parse(
            ics,
            monday,
            Parity.NUM,
            ZoneId.of("Asia/Almaty")
        )
        assertTrue(result.lessons.isEmpty())
        assertEquals(2, result.skippedEvents)
        assertTrue(result.warnings.any { it.contains("Разовые события") })
    }

    @Test
    fun importsUtcTimesIntoDeviceZone() {
        val ics = """
            BEGIN:VEVENT
            DTSTART:20260907T040000Z
            DTEND:20260907T053000Z
            RRULE:FREQ=WEEKLY;BYDAY=MO
            SUMMARY:UTC class
            END:VEVENT
        """.trimIndent()

        val result = ICalendarScheduleImporter.parse(
            ics,
            monday,
            Parity.NUM,
            ZoneId.of("Asia/Almaty")
        )
        assertEquals(1, result.lessons.size)
        assertEquals(java.time.LocalTime.of(9, 0), result.lessons.single().start)
    }

    @Test
    fun skipsFiniteWeeklyRecurrencesInsteadOfCreatingEndlessLessons() {
        val ics = """
            BEGIN:VEVENT
            DTSTART;TZID=Asia/Almaty:20260907T090000
            DTEND;TZID=Asia/Almaty:20260907T100000
            RRULE:FREQ=WEEKLY;COUNT=5;BYDAY=MO
            SUMMARY:Limited semester course
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;TZID=Asia/Almaty:20260908T090000
            DTEND;TZID=Asia/Almaty:20260908T100000
            RRULE:FREQ=WEEKLY;UNTIL=20261001T000000Z;BYDAY=TU
            SUMMARY:Course with end date
            END:VEVENT
        """.trimIndent()

        val result = ICalendarScheduleImporter.parse(
            ics,
            monday,
            Parity.NUM,
            ZoneId.of("Asia/Almaty")
        )
        assertTrue(result.lessons.isEmpty())
        assertEquals(2, result.skippedEvents)
        assertTrue(result.warnings.any { it.contains("не поддерживается") })
    }

    @Test
    fun skipsInvalidByDayInsteadOfSilentlyUsingStartDate() {
        val ics = """
            BEGIN:VEVENT
            DTSTART;TZID=Asia/Almaty:20260907T090000
            DTEND;TZID=Asia/Almaty:20260907T100000
            RRULE:FREQ=WEEKLY;BYDAY=XX
            SUMMARY:Invalid weekday
            END:VEVENT
        """.trimIndent()

        val result = ICalendarScheduleImporter.parse(
            ics,
            monday,
            Parity.NUM,
            ZoneId.of("Asia/Almaty")
        )
        assertTrue(result.lessons.isEmpty())
        assertEquals(1, result.skippedEvents)
        assertTrue(result.warnings.any { it.contains("не поддерживается") })
    }

    @Test
    fun malformedEventsAreSkippedWithoutFailingTheWholeImport() {
        val ics = """
            BEGIN:VEVENT
            DTSTART:not-a-date
            DTEND:not-a-date
            RRULE:FREQ=WEEKLY
            SUMMARY:Broken
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;TZID=Asia/Almaty:20260907T090000
            DTEND;TZID=Asia/Almaty:20260907T100000
            RRULE:FREQ=WEEKLY
            SUMMARY:Valid
            END:VEVENT
        """.trimIndent()

        val result = ICalendarScheduleImporter.parse(
            ics,
            monday,
            Parity.NUM,
            ZoneId.of("Asia/Almaty")
        )
        assertEquals(1, result.lessons.size)
        assertEquals(1, result.skippedEvents)
    }
}
