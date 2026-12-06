package com.pary.app

import com.pary.app.data.Lesson
import com.pary.app.data.Logic
import com.pary.app.data.Parity
import com.pary.app.data.Secure
import com.pary.app.data.Task
import com.pary.app.data.TaskBucket
import com.pary.app.data.taskAlarmRequestCode
import com.pary.app.data.taskNotificationId
import com.pary.app.ui.screens.freeWindows
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LogicTest {

    @Test
    fun freshInstallDefaultsDoNotContainStudentSpecificData() {
        assertEquals("", com.pary.app.data.AppDefaults.profileGroup)
        assertEquals("", com.pary.app.data.AppDefaults.platonusUrl)
        assertEquals(false, com.pary.app.data.AppDefaults.watchChatsEnabled)
        assertEquals(emptyList<com.pary.app.data.Lesson>(), com.pary.app.data.AppDefaults.lessons)
    }

    @Test
    fun freeWindowsDoNotAppearInsideOverlappingLessons() {
        val lessons = listOf(
            Lesson(
                id = 1L,
                name = "Длинная пара",
                day = 0,
                start = LocalTime.of(9, 0),
                end = LocalTime.of(12, 0)
            ),
            Lesson(
                id = 2L,
                name = "Вложенная пара",
                day = 0,
                start = LocalTime.of(10, 0),
                end = LocalTime.of(10, 30)
            ),
            Lesson(
                id = 3L,
                name = "Ещё одна пара",
                day = 0,
                start = LocalTime.of(11, 0),
                end = LocalTime.of(11, 30)
            ),
            Lesson(
                id = 4L,
                name = "После",
                day = 0,
                start = LocalTime.of(13, 0),
                end = LocalTime.of(14, 0)
            )
        )

        assertEquals(1, freeWindows(lessons).size)
        assertEquals(LocalTime.of(12, 0), freeWindows(lessons).single().from)
        assertEquals(LocalTime.of(13, 0), freeWindows(lessons).single().to)
        assertEquals(60, freeWindows(lessons).single().minutes)
    }

    @Test
    fun legacySecretsAreMarkedForEncryptionMigration() {
        assertEquals(true, Secure.needsMigration("legacy-token"))
        assertEquals(true, Secure.needsMigration("plain:legacy-password"))
        assertEquals(false, Secure.needsMigration("enc:YWJj"))
        assertEquals(false, Secure.needsMigration(""))
    }

    private val anchor = LocalDate.of(2026, 11, 16) // понедельник

    @Test
    fun parityFlipsEveryWeek() {
        assertEquals(Parity.NUM, Logic.parityOn(anchor, Parity.NUM, anchor))
        assertEquals(Parity.NUM, Logic.parityOn(anchor, Parity.NUM, anchor.plusDays(6)))
        assertEquals(Parity.DEN, Logic.parityOn(anchor, Parity.NUM, anchor.plusDays(7)))
        assertEquals(Parity.NUM, Logic.parityOn(anchor, Parity.NUM, anchor.plusDays(14)))
        assertEquals(Parity.DEN, Logic.parityOn(anchor, Parity.DEN, anchor))
        assertEquals(Parity.NUM, Logic.parityOn(anchor, Parity.DEN, anchor.plusDays(7)))
    }

    @Test
    fun parityWorksForDatesBeforeAnchor() {
        assertEquals(Parity.DEN, Logic.parityOn(anchor, Parity.NUM, anchor.minusDays(7)))
        assertEquals(Parity.NUM, Logic.parityOn(anchor, Parity.NUM, anchor.minusDays(14)))
    }

    @Test
    fun lessonsAreFilteredByDayAndParity() {
        val lessons = listOf(
            Lesson(
                day = 0,
                parity = Parity.BOTH,
                start = LocalTime.of(15, 5),
                end = LocalTime.of(16, 50),
                name = "ИКТ"
            ),
            Lesson(
                day = 0,
                parity = Parity.NUM,
                start = LocalTime.of(13, 10),
                end = LocalTime.of(14, 55),
                name = "Физ-ра"
            ),
            Lesson(
                day = 0,
                parity = Parity.DEN,
                start = LocalTime.of(17, 0),
                end = LocalTime.of(18, 45),
                name = "Матан"
            ),
            Lesson(
                day = 1,
                parity = Parity.BOTH,
                start = LocalTime.of(9, 0),
                end = LocalTime.of(10, 45),
                name = "Сети"
            )
        )
        val monday = anchor
        val numDay = Logic.lessonsOn(lessons, monday, Parity.NUM)
        assertEquals(listOf("Физ-ра", "ИКТ"), numDay.map { it.name })
        val denDay = Logic.lessonsOn(lessons, monday, Parity.DEN)
        assertEquals(listOf("ИКТ", "Матан"), denDay.map { it.name })
    }

    @Test
    fun silentSpansMergeShortBreaks() {
        val lessons = listOf(
            Lesson(day = 0, start = LocalTime.of(9, 0), end = LocalTime.of(10, 30)),
            Lesson(day = 0, start = LocalTime.of(10, 40), end = LocalTime.of(12, 10)),
            Lesson(day = 0, start = LocalTime.of(13, 0), end = LocalTime.of(14, 30)),
            Lesson(day = 0, start = LocalTime.of(15, 0), end = LocalTime.of(16, 30), quiet = false)
        )
        val spans = Logic.silentSpans(lessons)
        assertEquals(2, spans.size)
        assertEquals(LocalTime.of(9, 0), spans[0].first)
        assertEquals(LocalTime.of(13, 0), spans[1].first)
        assertEquals(LocalTime.of(14, 30), spans[1].second)
    }

    @Test
    fun taskBucketsAreComputedCorrectly() {
        val now = LocalDateTime.of(2026, 11, 23, 12, 0)
        val overdue = Task(title = "a", due = now.minusHours(1))
        val today = Task(title = "b", due = now.plusHours(3))
        val tomorrow = Task(title = "c", due = now.plusDays(1))
        val later = Task(title = "d", due = now.plusDays(5))
        val noDue = Task(title = "e")
        val done = Task(title = "f", due = now.minusDays(2), done = true)

        assertEquals(TaskBucket.OVERDUE, Logic.bucketOf(overdue, now))
        assertEquals(TaskBucket.TODAY, Logic.bucketOf(today, now))
        assertEquals(TaskBucket.TOMORROW, Logic.bucketOf(tomorrow, now))
        assertEquals(TaskBucket.LATER, Logic.bucketOf(later, now))
        assertEquals(TaskBucket.LATER, Logic.bucketOf(noDue, now))
        assertEquals(TaskBucket.DONE, Logic.bucketOf(done, now))

        val sorted = Logic.sortedTasks(listOf(later, today, done, overdue, tomorrow, noDue), now)
        assertEquals(listOf("a", "b", "c", "d", "e", "f"), sorted.map { it.title })
    }

    @Test
    fun attendanceSummaryCombinesSourcesAndManualMarksTakePrecedence() {
        val imported = listOf(
            com.pary.app.data.PlatonusAttendance("2026-12-06@09:00", "Математика", true, "present"),
            com.pary.app.data.PlatonusAttendance("2026-12-06@11:00", "Математика", false, "absent")
        )
        val manual = listOf(
            com.pary.app.data.Att("2026-12-06@09:00", false, "Математика"),
            com.pary.app.data.Att("2026-12-06@13:00", true, "Физика")
        )

        val summary = Logic.attendanceSummary(manual, imported)

        assertEquals(3, summary.total)
        assertEquals(1, summary.present)
        assertEquals(2, summary.missed)
        assertEquals(33, summary.percent)
    }

    @Test
    fun attendanceSummaryHasNoPercentageWhenThereAreNoRecords() {
        val summary = Logic.attendanceSummary(emptyList(), emptyList())

        assertEquals(0, summary.total)
        assertEquals(null, summary.percent)
    }

    @Test
    fun attendanceTrendGroupsByDateAndKeepsEmptyDays() {
        val start = LocalDate.of(2026, 11, 20)
        val records = listOf(
            com.pary.app.data.Att(key = "2026-11-20@09:00", present = true, subject = "Math"),
            com.pary.app.data.Att(key = "2026-11-20@11:00", present = false, subject = "Math"),
            com.pary.app.data.Att(key = "2026-11-22@10:00", present = true, subject = "History"),
            com.pary.app.data.Att(key = "bad-key", present = false)
        )
        val trend = Logic.attendanceTrend(records, start, 3)
        assertEquals(3, trend.size)
        assertEquals(1, trend[0].present)
        assertEquals(1, trend[0].missed)
        assertEquals(50.0, trend[0].attendancePercent ?: 0.0, 0.001)
        assertEquals(0, trend[1].total)
        assertEquals(1, trend[2].present)
        assertEquals(
            emptyList<com.pary.app.data.AttendanceDayStats>(),
            Logic.attendanceTrend(records, start, 0)
        )
    }

    @Test
    fun averageAndHumanLeft() {
        assertEquals(4.5, Logic.average(listOf(5, 4)) ?: 0.0, 0.001)
        assertEquals(null, Logic.average(emptyList()))
        val now = LocalDateTime.of(2026, 11, 23, 12, 0)
        assertEquals("1 ч 30 мин", Logic.humanLeft(now.plusMinutes(90), now))
        assertEquals("2 д", Logic.humanLeft(now.plusDays(2), now))
    }

    @Test
    fun focusTimerRemainingTimeUsesDeadlineRatherThanTickCount() {
        assertEquals(25, Logic.timerRemainingSeconds(25_000L, 0L))
        assertEquals(10, Logic.timerRemainingSeconds(25_000L, 15_001L))
        assertEquals(1, Logic.timerRemainingSeconds(25_000L, 24_001L))
        assertEquals(0, Logic.timerRemainingSeconds(25_000L, 25_000L))
        assertEquals(0, Logic.timerRemainingSeconds(25_000L, 26_000L))
        assertEquals(0, Logic.timerRemainingSeconds(0L, 0L))
    }

    @Test
    fun importedLessonRefreshPreservesQuietSettingAndStableId() {
        val previous = Lesson(
            id = 42L,
            day = 1,
            parity = Parity.BOTH,
            start = LocalTime.of(9, 0),
            end = LocalTime.of(10, 0),
            name = "Математика",
            room = "101",
            teacher = "Иванов",
            quiet = false,
            source = "platonus"
        )
        val refreshed = previous.copy(
            id = 99L,
            room = "204",
            quiet = true
        )
        val manual = Lesson(id = 7L, name = "Физика", source = "manual")

        val result = Logic.mergeImportedLessons(
            listOf(previous, manual),
            listOf(refreshed),
            "platonus"
        )

        assertEquals(2, result.size)
        assertEquals(42L, result.first { it.source == "platonus" }.id)
        assertEquals(false, result.first { it.source == "platonus" }.quiet)
        assertEquals("204", result.first { it.source == "platonus" }.room)
        assertEquals(7L, result.first { it.source == "manual" }.id)
    }

    @Test
    fun importedLessonRefreshRetainsExistingDuplicateRulesForManualLessons() {
        val manual = Lesson(
            id = 5L,
            day = 1,
            start = LocalTime.of(9, 0),
            end = LocalTime.of(10, 0),
            name = "Математика",
            room = "101",
            source = "manual"
        )
        val imported = manual.copy(id = 6L, room = "204", source = "platonus")

        val result = Logic.mergeImportedLessons(listOf(manual), listOf(imported), "platonus")

        assertEquals(2, result.size)
        assertEquals(true, result.any { it.id == 5L && it.source == "manual" })
        assertEquals(true, result.any { it.id == 6L && it.source == "platonus" })
    }

    @Test
    fun importedLessonCanMatchUniqueClassAfterTimeChange() {
        val previous = Lesson(
            id = 11L,
            name = "Физика",
            teacher = "Петров",
            start = LocalTime.of(9, 0),
            quiet = false,
            source = "platonus"
        )
        val refreshed = previous.copy(id = 22L, start = LocalTime.of(10, 0), quiet = true)

        val result = Logic.mergeImportedLessons(listOf(previous), listOf(refreshed), "platonus")

        assertEquals(11L, result.single().id)
        assertEquals(false, result.single().quiet)
        assertEquals(LocalTime.of(10, 0), result.single().start)
    }

    @Test
    fun importedLessonDoesNotGuessAcrossAmbiguousSameTeacherClasses() {
        val first =
            Lesson(
                id = 1L,
                name = "Физика",
                teacher = "Петров",
                start = LocalTime.of(9, 0),
                quiet = false,
                source = "platonus"
            )
        val second =
            Lesson(
                id = 2L,
                name = "Физика",
                teacher = "Петров",
                start = LocalTime.of(11, 0),
                quiet = true,
                source = "platonus"
            )
        val refreshed =
            Lesson(
                id = 3L,
                name = "Физика",
                teacher = "Петров",
                start = LocalTime.of(13, 0),
                quiet = true,
                source = "platonus"
            )

        val result = Logic.mergeImportedLessons(
            listOf(first, second),
            listOf(refreshed),
            "platonus"
        )

        assertEquals(3L, result.single().id)
        assertEquals(true, result.single().quiet)
    }

    @Test
    fun platonusTaskRefreshPreservesLocalProgressAndReminderSettings() {
        val due = LocalDateTime.of(2026, 12, 10, 23, 59)
        val previous = Task(
            id = 42L,
            title = "Эссе",
            subject = "Английский",
            due = due,
            priority = 2,
            done = true,
            remindMin = 15,
            note = "Моя заметка",
            source = "platonus"
        )
        val refreshed = Task(
            id = 99L,
            title = "Эссе",
            subject = "Английский",
            due = due,
            priority = 1,
            done = false,
            remindMin = 60,
            note = "Описание с портала",
            source = "platonus"
        )

        val result = Logic.mergeImportedTasks(listOf(previous), listOf(refreshed), "platonus")

        assertEquals(1, result.size)
        assertEquals(42L, result.single().id)
        assertEquals(true, result.single().done)
        assertEquals(2, result.single().priority)
        assertEquals(15, result.single().remindMin)
        assertEquals("Моя заметка", result.single().note)
        assertEquals("Эссе", result.single().title)
    }

    @Test
    fun partialPlatonusTaskRefreshKeepsUnmatchedTasksAndManualTasks() {
        val first =
            Task(id = 1L, title = "Эссе", subject = "Английский", source = "platonus", done = true)
        val second = Task(id = 2L, title = "Тест", subject = "Математика", source = "platonus")
        val manual = Task(id = 3L, title = "Лабораторная", subject = "Физика", source = "manual")
        val refreshed = Task(id = 10L, title = "Эссе", subject = "Английский", source = "platonus")

        val result = Logic.mergeImportedTasks(
            listOf(first, second, manual),
            listOf(refreshed),
            "platonus"
        )

        assertEquals(setOf(1L, 2L, 3L), result.map { it.id }.toSet())
        assertEquals(true, result.first { it.id == 1L }.done)
        assertEquals("manual", result.first { it.id == 3L }.source)
    }

    @Test
    fun platonusTaskRefreshDoesNotGuessWhenDuplicateTitlesHaveChangedDeadlines() {
        val first =
            Task(
                id = 1L,
                title = "Тест",
                subject = "Математика",
                due = LocalDateTime.of(2026, 12, 10, 12, 0),
                done = true,
                source = "platonus"
            )
        val second =
            Task(
                id = 2L,
                title = "Тест",
                subject = "Математика",
                due = LocalDateTime.of(2026, 12, 11, 12, 0),
                source = "platonus"
            )
        val refreshed =
            Task(
                id = 3L,
                title = "Тест",
                subject = "Математика",
                due = LocalDateTime.of(2026, 12, 12, 12, 0),
                source = "platonus"
            )

        val result = Logic.mergeImportedTasks(listOf(first, second), listOf(refreshed), "platonus")

        assertEquals(setOf(1L, 2L, 3L), result.map { it.id }.toSet())
        assertEquals(true, result.first { it.id == 1L }.done)
    }

    @Test
    fun taskAlarmAndNotificationIdsDoNotRepeatEveryMillionOrBillionMilliseconds() {
        val firstId = 1_700_000_000_000L
        val secondId = firstId + 1_000_000L
        val thirdId = firstId + (1L shl 32)

        assertNotEquals(taskAlarmRequestCode(firstId), taskAlarmRequestCode(secondId))
        assertNotEquals(taskNotificationId(firstId), taskNotificationId(thirdId))
        assertNotEquals(taskNotificationId(firstId), taskNotificationId(secondId))
    }

    @Test
    fun nonQuietLessonBreaksSilentSpanEvenWhenQuietLessonsAreWithinMergeGap() {
        val lessons = listOf(
            Lesson(start = LocalTime.of(9, 0), end = LocalTime.of(10, 0), quiet = true),
            Lesson(start = LocalTime.of(10, 10), end = LocalTime.of(10, 30), quiet = false),
            Lesson(start = LocalTime.of(10, 40), end = LocalTime.of(11, 30), quiet = true)
        )

        assertEquals(
            listOf(
                LocalTime.of(9, 0) to LocalTime.of(10, 0),
                LocalTime.of(10, 40) to LocalTime.of(11, 30)
            ),
            Logic.silentSpans(lessons)
        )
    }

    @Test
    fun overlappingNonQuietLessonIsExcludedFromSilentSpans() {
        val lessons = listOf(
            Lesson(start = LocalTime.of(9, 0), end = LocalTime.of(10, 30), quiet = true),
            Lesson(start = LocalTime.of(10, 0), end = LocalTime.of(11, 0), quiet = false),
            Lesson(start = LocalTime.of(11, 10), end = LocalTime.of(12, 0), quiet = true)
        )
        assertEquals(
            listOf(
                LocalTime.of(9, 0) to LocalTime.of(10, 0),
                LocalTime.of(11, 10) to LocalTime.of(12, 0)
            ),
            Logic.silentSpans(lessons)
        )
    }

    @Test
    fun nonQuietLessonStartingBeforeQuietLessonClipsTheOverlap() {
        val lessons = listOf(
            Lesson(start = LocalTime.of(9, 0), end = LocalTime.of(10, 30), quiet = false),
            Lesson(start = LocalTime.of(9, 30), end = LocalTime.of(11, 0), quiet = true)
        )
        assertEquals(
            listOf(LocalTime.of(10, 30) to LocalTime.of(11, 0)),
            Logic.silentSpans(lessons)
        )
    }

    @Test
    fun overlappingQuietLessonsKeepTheLatestEnd() {
        val lessons = listOf(
            Lesson(start = LocalTime.of(9, 0), end = LocalTime.of(12, 0), quiet = true),
            Lesson(start = LocalTime.of(10, 0), end = LocalTime.of(11, 0), quiet = true)
        )
        assertEquals(listOf(LocalTime.of(9, 0) to LocalTime.of(12, 0)), Logic.silentSpans(lessons))
    }

    @Test
    fun currentLessonFindsEarliestMatchingLessonEvenWhenInputIsUnsorted() {
        val now = LocalDateTime.of(2026, 11, 23, 10, 15)
        val later = Lesson(start = LocalTime.of(11, 0), end = LocalTime.of(12, 30), name = "Позже")
        val current =
            Lesson(start = LocalTime.of(10, 0), end = LocalTime.of(11, 30), name = "Сейчас")
        val earlierEnded =
            Lesson(start = LocalTime.of(8, 0), end = LocalTime.of(9, 30), name = "Раньше")

        assertEquals("Сейчас", Logic.currentLesson(listOf(later, earlierEnded, current), now)?.name)
    }

    @Test
    fun nextLessonFindsNearestFutureLessonEvenWhenInputIsUnsorted() {
        val now = LocalDateTime.of(2026, 11, 23, 10, 15)
        val far = Lesson(start = LocalTime.of(14, 0), end = LocalTime.of(15, 30), name = "Далеко")
        val nearest =
            Lesson(start = LocalTime.of(11, 0), end = LocalTime.of(12, 30), name = "Ближайшая")
        val ended =
            Lesson(start = LocalTime.of(9, 0), end = LocalTime.of(10, 0), name = "Закончилась")

        assertEquals("Ближайшая", Logic.nextLesson(listOf(far, ended, nearest), now)?.name)
    }

    @Test
    fun lessonLookupRespectsStartInclusiveAndEndExclusiveBoundaries() {
        val lesson = Lesson(start = LocalTime.of(10, 0), end = LocalTime.of(11, 30), name = "Пара")
        val atStart = LocalDateTime.of(2026, 11, 23, 10, 0)
        val atEnd = LocalDateTime.of(2026, 11, 23, 11, 30)

        assertEquals("Пара", Logic.currentLesson(listOf(lesson), atStart)?.name)
        assertEquals(null, Logic.currentLesson(listOf(lesson), atEnd))
        assertEquals(null, Logic.nextLesson(listOf(lesson), atEnd))
    }

    @Test
    fun gradebookUsesWeightedR1R2AndExamScores() {
        val subject = com.pary.app.data.GradebookSubject(
            subject = "Математика",
            credits = 5,
            records = listOf(
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING1,
                    score = 80.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING2,
                    score = 90.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.EXAM,
                    score = 70.0
                )
            )
        )
        assertEquals(79.0, Logic.gradebookFinal(subject) ?: 0.0, 0.001)
    }

    @Test
    fun gradebookCurrentShowsProvisionalAverageUntilExamIsEntered() {
        val subject = com.pary.app.data.GradebookSubject(
            records = listOf(
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING1,
                    score = 80.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING2,
                    score = 90.0
                )
            )
        )
        assertEquals(85.0, Logic.gradebookCurrent(subject) ?: 0.0, 0.001)
        assertEquals(null, Logic.gradebookFinal(subject))
    }

    @Test
    fun requiredExamScoreAndCreditWeightedGpaAreCorrect() {
        val first = com.pary.app.data.GradebookSubject(
            subject = "Математика",
            credits = 5,
            records = listOf(
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING1,
                    score = 80.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING2,
                    score = 90.0
                )
            )
        )
        assertEquals(85.0, Logic.requiredExamPercent(first, 85.0) ?: 0.0, 0.001)
        val completed = first.copy(
            records =
            first.records +
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.EXAM,
                    score = 70.0
                )
        )
        val second = com.pary.app.data.GradebookSubject(
            subject = "История",
            credits = 2,
            records = listOf(
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING1,
                    score = 95.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING2,
                    score = 95.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.EXAM,
                    score = 95.0
                )
            )
        )
        assertEquals(3.05, Logic.weightedGpa(listOf(completed, second)) ?: 0.0, 0.001)
    }

    @Test
    fun assessmentAverageUsesTotalEarnedOverTotalPossiblePoints() {
        val records = listOf(
            com.pary.app.data.AssessmentRecord(
                kind = com.pary.app.data.AssessmentKind.RATING1,
                score = 8.0,
                maxScore = 10.0
            ),
            com.pary.app.data.AssessmentRecord(
                kind = com.pary.app.data.AssessmentKind.RATING1,
                score = 18.0,
                maxScore = 20.0
            )
        )
        assertEquals(
            86.6667,
            Logic.assessmentAverage(records, com.pary.app.data.AssessmentKind.RATING1) ?: 0.0,
            0.001
        )
    }

    @Test
    fun gradebookRejectsWeightsThatDoNotAddUpToOneHundred() {
        val subject = com.pary.app.data.GradebookSubject(
            rating1Weight = 30,
            rating2Weight = 30,
            examWeight = 30,
            records = listOf(
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING1,
                    score = 80.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING2,
                    score = 80.0
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.EXAM,
                    score = 80.0
                )
            )
        )
        assertEquals(null, Logic.gradebookFinal(subject))
        assertEquals(null, Logic.requiredExamPercent(subject, 80.0))
    }

    @Test
    fun gradebookGpaTrendUsesOnlyCompletedSubjectsAndDatedRecords() {
        val firstDate = LocalDate.of(2026, 11, 1)
        val finalDate = LocalDate.of(2026, 11, 15)

        fun completedSubject(name: String, credits: Int, score: Double, date: LocalDate) =
            com.pary.app.data.GradebookSubject(
                subject = name,
                credits = credits,
                records = com.pary.app.data.AssessmentKind.entries.map { kind ->
                    com.pary.app.data.AssessmentRecord(kind = kind, score = score, date = date)
                }
            )

        val first = completedSubject("Математика", 3, 80.0, firstDate)
        val second = completedSubject("История", 1, 95.0, finalDate)
        val unfinished = com.pary.app.data.GradebookSubject(
            subject = "Физика",
            credits = 8,
            records = listOf(
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING1,
                    score = 100.0,
                    date = firstDate
                ),
                com.pary.app.data.AssessmentRecord(
                    kind = com.pary.app.data.AssessmentKind.RATING2,
                    score = 100.0,
                    date = firstDate
                )
            )
        )

        val trend = Logic.gradebookGpaTrend(listOf(first, second, unfinished), finalDate, 3)
        assertEquals(3, trend.size)
        assertEquals(firstDate, trend.first().date)
        assertEquals(1, trend[0].completedSubjects)
        assertEquals(3, trend[0].credits)
        assertEquals(Logic.letterGrade(80.0).second, trend[0].gpa ?: -1.0, 0.001)
        assertEquals(1, trend[1].completedSubjects)
        assertEquals(2, trend[2].completedSubjects)
        assertEquals(4, trend[2].credits)
        val expectedWeightedGpa = (
            Logic.letterGrade(80.0).second * 3 + Logic.letterGrade(95.0).second
            ) / 4.0
        assertEquals(expectedWeightedGpa, trend[2].gpa ?: -1.0, 0.001)
        assertEquals(
            emptyList<com.pary.app.data.GpaTrendPoint>(),
            Logic.gradebookGpaTrend(listOf(first), finalDate, 0)
        )
    }

    @Test
    fun importedAssessmentScoresAreClampedToTheirMaximum() {
        val aboveMaximum = com.pary.app.data.AssessmentRecord.from(
            org.json.JSONObject().put("kind", "r1").put("score", 50.0).put("max", 20.0)
        )
        val negative = com.pary.app.data.AssessmentRecord.from(
            org.json.JSONObject().put("kind", "r1").put("score", -5.0).put("max", 20.0)
        )
        val invalidMaximum = com.pary.app.data.AssessmentRecord.from(
            org.json.JSONObject().put("kind", "r1").put("score", 50.0).put("max", 0.0)
        )

        assertEquals(20.0, aboveMaximum.score, 0.001)
        assertEquals(100.0, aboveMaximum.percent, 0.001)
        assertEquals(0.0, negative.score, 0.001)
        assertEquals(100.0, invalidMaximum.maxScore, 0.001)
        assertEquals(50.0, invalidMaximum.score, 0.001)
    }

    @Test
    fun importedOutOfRangeRecordCannotInflateAssessmentAverage() {
        val records = listOf(
            com.pary.app.data.AssessmentRecord(
                kind = com.pary.app.data.AssessmentKind.RATING1,
                score = 18.0,
                maxScore = 20.0
            ),
            com.pary.app.data.AssessmentRecord.from(
                org.json.JSONObject().put("kind", "r1").put("score", 50.0).put("max", 20.0)
            )
        )

        assertEquals(
            95.0,
            Logic.assessmentAverage(records, com.pary.app.data.AssessmentKind.RATING1) ?: 0.0,
            0.001
        )
    }

    @Test
    fun assessmentPercentNormalizesDifferentMaximumScores() {
        val record = com.pary.app.data.AssessmentRecord(score = 18.0, maxScore = 20.0)
        assertEquals(90.0, record.percent, 0.001)
        assertEquals("A-", Logic.letterGrade(92.0).first)
    }

    @Test
    fun backupCodecRoundTripsAllAcademicSectionsIncludingPlatonusData() {
        val backup = com.pary.app.data.StoreBackup(
            lessons = listOf(Lesson(day = 2, name = "Математика", room = "302")),
            tasks = listOf(Task(title = "Домашняя работа", subject = "Математика")),
            grades = listOf(com.pary.app.data.Grade(subject = "Физика", value = 4)),
            gradebook = listOf(
                com.pary.app.data.GradebookSubject(
                    subject = "Алгебра",
                    credits = 5,
                    records = listOf(
                        com.pary.app.data.AssessmentRecord(
                            kind = com.pary.app.data.AssessmentKind.RATING1,
                            score = 18.0,
                            maxScore = 20.0
                        )
                    )
                )
            ),
            exams = listOf(com.pary.app.data.Exam(subject = "История")),
            notes = listOf(com.pary.app.data.Note(subject = "Физика", text = "Формулы")),
            attendance = listOf(com.pary.app.data.Att("2026-12-01@09:00", true, "Математика")),
            focusSessions = listOf(
                com.pary.app.data.FocusSession(
                    id = 123L,
                    completedAt = LocalDateTime.of(2026, 12, 1, 12, 0),
                    minutes = 25
                )
            ),
            journal = listOf(
                com.pary.app.data.JournalSubject(
                    name = "Математика",
                    total = "87",
                    exams = listOf(com.pary.app.data.JournalExam("Экзамен", "20.12.2026", "90")),
                    remoteId = "subject-42"
                )
            ),
            platonusAttendance = listOf(
                com.pary.app.data.PlatonusAttendance(
                    key = "2026-12-01@09:00",
                    subject = "Математика",
                    present = false,
                    status = "Н"
                )
            ),
            journalAt = 1_796_123_456_000L
        )

        val restored = com.pary.app.data.StoreBackupCodec.decode(
            com.pary.app.data.StoreBackupCodec.encode(backup)
        )

        assertEquals(backup, restored)
    }

    @Test
    fun backupCodecSupportsVersionSixBackupsAndLegacyPayloadsWithoutVersion() {
        val versionSix = com.pary.app.data.StoreBackupCodec.decode(
            """{"version":6,"grades":[]}"""
        )
        val legacy = com.pary.app.data.StoreBackupCodec.decode(
            """{"grades":[]}"""
        )

        assertEquals(emptyList<com.pary.app.data.Grade>(), versionSix?.grades)
        assertEquals(emptyList<com.pary.app.data.Grade>(), legacy?.grades)
        org.junit.Assert.assertNull(versionSix?.journal)
    }

    @Test
    fun backupCodecRejectsFutureAndMalformedVersions() {
        assertEquals(
            null,
            com.pary.app.data.StoreBackupCodec.decode("""{"version":8,"grades":[]}""")
        )
        assertEquals(
            null,
            com.pary.app.data.StoreBackupCodec.decode("""{"version":"7","grades":[]}""")
        )
        assertEquals(
            null,
            com.pary.app.data.StoreBackupCodec.decode("""{"version":7.5,"grades":[]}""")
        )
        assertEquals(
            null,
            com.pary.app.data.StoreBackupCodec.decode("""{"version":0,"grades":[]}""")
        )
    }

    @Test
    fun backupCodecPreservesPartialAndIntentionallyEmptySections() {
        val restored = com.pary.app.data.StoreBackupCodec.decode("""{"gradebook":[]}""")

        assertEquals(emptyList<com.pary.app.data.GradebookSubject>(), restored?.gradebook)
        org.junit.Assert.assertNull(restored?.lessons)
        org.junit.Assert.assertNull(restored?.journal)
    }

    @Test
    fun backupCodecRejectsMalformedPresentSectionsInsteadOfClearingData() {
        assertEquals(
            null,
            com.pary.app.data.StoreBackupCodec.decode("""{"journal":"not-an-array"}""")
        )
    }
}
