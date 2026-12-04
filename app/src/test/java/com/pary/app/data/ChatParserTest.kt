package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ChatParserTest {
    private val now = LocalDateTime.of(2026, 11, 28, 12, 0)

    @Test
    fun numericDateWithFourDigitYearUsesTheSpecifiedYear() {
        assertEquals(
            LocalDateTime.of(2025, 12, 25, 20, 0),
            ChatParser.dueFrom("Сдать до 25.12.2025", now),
        )
    }

    @Test
    fun numericDateWithTwoDigitYearUsesTheTwentyFirstCentury() {
        assertEquals(
            LocalDateTime.of(2027, 3, 2, 20, 0),
            ChatParser.dueFrom("Дедлайн 02/03/27", now),
        )
    }

    @Test
    fun numericDateWithoutYearStillUsesTheNextOccurrence() {
        assertEquals(
            LocalDateTime.of(2027, 1, 5, 20, 0),
            ChatParser.dueFrom("Сдать 05.01", now),
        )
    }

    @Test
    fun explicitYearUsesRealCalendarDatesIncludingLeapYears() {
        assertEquals(
            LocalDateTime.of(2024, 2, 29, 20, 0),
            ChatParser.dueFrom("Сдать до 29.02.2024", now),
        )
        assertEquals(null, ChatParser.dueFrom("Сдать до 31.02.2025", now))
        assertEquals(null, ChatParser.dueFrom("Сдать до 29.02.2025", now))
    }

    @Test
    fun numericDateRejectsExtraDigitsInsteadOfParsingAValidLookingSuffix() {
        assertEquals(null, ChatParser.dueFrom("Сдать до 123.12.2025", now))
        assertEquals(null, ChatParser.dueFrom("Сдать до 25.12.202", now))
    }
}
