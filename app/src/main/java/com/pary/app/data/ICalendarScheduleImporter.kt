package com.pary.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class ICalendarImportResult(
    val lessons: List<Lesson>,
    val skippedEvents: Int,
    val warnings: List<String>
) {
    val isUsable: Boolean get() = lessons.isNotEmpty()
}

/**
 * Imports recurring weekly VEVENTs into PARY's weekly timetable.
 * One-off events are intentionally skipped: mapping them to a weekly Lesson
 * would silently create false recurring classes.
 */
object ICalendarScheduleImporter {
    private const val MAX_INPUT_CHARS = 2_000_000
    private val localSeconds = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss")
    private val localMinutes = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmm")
    private val utcSeconds = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmssX")
    private val utcMinutes = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmX")

    private data class Property(
        val name: String,
        val parameters: Map<String, String>,
        val value: String
    )

    fun parse(
        input: String,
        anchor: LocalDate,
        anchorParity: Parity,
        deviceZone: ZoneId = ZoneId.systemDefault()
    ): ICalendarImportResult {
        require(input.length <= MAX_INPUT_CHARS) { "Файл календаря слишком большой." }
        val events = extractEvents(unfold(input))
        val lessons = mutableListOf<Lesson>()
        val warnings = mutableListOf<String>()
        var skipped = 0

        for (event in events) {
            val properties = event.mapNotNull(::parseProperty).groupBy { it.name }
            val startProperty = properties["DTSTART"]?.firstOrNull()
            val endProperty = properties["DTEND"]?.firstOrNull()
            val summary = properties["SUMMARY"]?.firstOrNull()?.value?.let(
                ::unescapeText
            ).orEmpty().trim()
            val location = properties["LOCATION"]?.firstOrNull()?.value?.let(
                ::unescapeText
            ).orEmpty().trim()
            val rule = properties["RRULE"]?.firstOrNull()?.value.orEmpty()

            val start = startProperty?.let { parseDateTime(it, deviceZone) }
            val end = endProperty?.let { parseDateTime(it, deviceZone) }
            if (start == null || end == null || summary.isBlank() || !end.isAfter(start)) {
                skipped++
                continue
            }

            val recurrence = parseWeeklyRule(rule, start.dayOfWeek)
            if (recurrence == null) {
                skipped++
                if (rule.isNotBlank()) {
                    warnings +=
                        "Правило повторения для «$summary» не поддерживается. Событие пропущено, чтобы не создавать неверное расписание."
                }
                continue
            }
            if (properties.containsKey("EXDATE") || properties.containsKey("RDATE")) {
                warnings +=
                    "Для «$summary» календарь содержит исключения или дополнительные даты, которые нельзя точно представить в недельном расписании."
            }

            val parity = if (recurrence.interval == 2) {
                parityFor(start.toLocalDate(), anchor, anchorParity)
            } else {
                Parity.BOTH
            }

            recurrence.days.forEach { day ->
                lessons += Lesson(
                    day = day.value - 1,
                    parity = parity,
                    start = start.toLocalTime(),
                    end = end.toLocalTime(),
                    name = summary,
                    room = location,
                    quiet = true,
                    source = "calendar"
                )
            }
        }

        val unique = lessons.distinctBy {
            listOf(
                it.day,
                it.parity.key,
                it.start,
                it.end,
                it.name.trim().lowercase(),
                it.room.trim().lowercase()
            )
                .joinToString("|")
        }.sortedWith(compareBy({ it.day }, { it.start }, { it.name }))
        if (events.isEmpty()) warnings += "В файле не найдено событий календаря."
        if (unique.isEmpty() && events.isNotEmpty()) {
            warnings +=
                "Не найдено повторяющихся еженедельных занятий. Разовые события не добавлялись в расписание."
        }
        return ICalendarImportResult(unique, skipped, warnings.distinct())
    }

    private data class WeeklyRule(val interval: Int, val days: List<DayOfWeek>)

    private fun parseWeeklyRule(raw: String, defaultDay: DayOfWeek): WeeklyRule? {
        if (raw.isBlank()) return null
        val fields = raw.split(';').mapNotNull { part ->
            val index = part.indexOf('=')
            if (index <=
                0
            ) {
                null
            } else {
                part.substring(0, index).uppercase() to part.substring(index + 1)
            }
        }.toMap()
        if (fields["FREQ"]?.uppercase() != "WEEKLY") return null
        // Lesson models repeat weekly without an end date. Do not turn a finite
        // RFC 5545 series into an infinite timetable entry.
        if ("COUNT" in fields || "UNTIL" in fields) return null
        val interval = fields["INTERVAL"]?.toIntOrNull() ?: 1
        if (interval !in 1..2) return null
        val rawDays = fields["BYDAY"]?.split(',')
        val days = if (rawDays == null) {
            listOf(defaultDay)
        } else {
            val parsedDays = rawDays.map(::parseDayCode)
            if (parsedDays.isEmpty() || parsedDays.any { it == null }) return null
            parsedDays.filterNotNull().distinct().sortedBy { it.value }
        }
        return WeeklyRule(interval, days)
    }

    private fun parseDayCode(raw: String): DayOfWeek? {
        val code = raw.trim().uppercase()
        return when (code) {
            "MO" -> DayOfWeek.MONDAY
            "TU" -> DayOfWeek.TUESDAY
            "WE" -> DayOfWeek.WEDNESDAY
            "TH" -> DayOfWeek.THURSDAY
            "FR" -> DayOfWeek.FRIDAY
            "SA" -> DayOfWeek.SATURDAY
            "SU" -> DayOfWeek.SUNDAY
            else -> null
        }
    }

    private fun parityFor(date: LocalDate, anchor: LocalDate, anchorParity: Parity): Parity {
        val anchorMonday = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val dateMonday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekOffset = ChronoUnit.WEEKS.between(anchorMonday, dateMonday)
        val sameParity = Math.floorMod(weekOffset, 2L) == 0L
        return when (anchorParity) {
            Parity.NUM -> if (sameParity) Parity.NUM else Parity.DEN
            Parity.DEN -> if (sameParity) Parity.DEN else Parity.NUM
            Parity.BOTH -> Parity.BOTH
        }
    }

    private fun parseDateTime(property: Property, deviceZone: ZoneId): LocalDateTime? {
        if (property.parameters["VALUE"]?.equals("DATE", ignoreCase = true) == true) return null
        val raw = property.value.trim()
        val zone =
            property.parameters["TZID"]?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                ?: deviceZone
        return runCatching {
            when {
                raw.endsWith("Z", ignoreCase = true) -> {
                    val instant = when (raw.length) {
                        16 -> utcSeconds.parse(raw, java.time.Instant::from)
                        14 -> utcMinutes.parse(raw, java.time.Instant::from)
                        else -> return null
                    }
                    LocalDateTime.ofInstant(instant, deviceZone)
                }
                raw.length == 15 -> LocalDateTime.parse(raw, localSeconds).atZone(zone)
                    .withZoneSameInstant(deviceZone).toLocalDateTime()
                raw.length == 13 -> LocalDateTime.parse(raw, localMinutes).atZone(zone)
                    .withZoneSameInstant(deviceZone).toLocalDateTime()
                else -> null
            }
        }.getOrNull()
    }

    private fun parseProperty(line: String): Property? {
        val separator = line.indexOf(':')
        if (separator <= 0) return null
        val header = line.substring(0, separator).split(';')
        val name = header.first().uppercase()
        val parameters = header.drop(1).mapNotNull { entry ->
            val index = entry.indexOf('=')
            if (index <= 0) {
                null
            } else {
                entry.substring(0, index).uppercase() to
                    entry.substring(index + 1).trim('"')
            }
        }.toMap()
        return Property(name, parameters, line.substring(separator + 1))
    }

    private fun extractEvents(lines: List<String>): List<List<String>> {
        val events = mutableListOf<List<String>>()
        var current: MutableList<String>? = null
        lines.forEach { line ->
            when (line.trim().uppercase()) {
                "BEGIN:VEVENT" -> current = mutableListOf()
                "END:VEVENT" -> {
                    current?.let(events::add)
                    current = null
                }
                else -> current?.add(line)
            }
        }
        return events
    }

    private fun unfold(input: String): List<String> {
        val result = mutableListOf<String>()
        input.replace("\r\n", "\n").replace('\r', '\n').lines().forEach { line ->
            if ((line.startsWith(' ') || line.startsWith('\t')) && result.isNotEmpty()) {
                result[result.lastIndex] = result.last() + line.drop(1)
            } else {
                result += line
            }
        }
        return result
    }

    private fun unescapeText(value: String): String = value
        .replace("\\n", "\n", ignoreCase = true)
        .replace("\\,", ",")
        .replace("\\;", ";")
        .replace("\\\\", "\\")
}
