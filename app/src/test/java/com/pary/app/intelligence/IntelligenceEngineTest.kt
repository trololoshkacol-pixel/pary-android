package com.pary.app.intelligence

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntelligenceEngineTest {
    private val now = LocalDateTime.of(2026, 11, 28, 12, 0)

    @Test
    fun plannerRanksOverdueAndUrgentTasksBeforeUnscheduledTasks() {
        val overdue = IntelligenceTask(1, "Просрочено", "", now.minusMinutes(30), 1, false)
        val tomorrow = IntelligenceTask(2, "Завтра", "", now.plusHours(12), 1, false)
        val later = IntelligenceTask(3, "Без срока", "", null, 2, false)

        val result = IntelligenceEngine.planTasks(
            StudentContext(now = now, tasks = listOf(later, tomorrow, overdue))
        )

        assertEquals(listOf(1L, 2L, 3L), result.map { it.task.id })
        assertEquals("Срок уже прошёл", result.first().reason)
    }

    @Test
    fun plannerDoesNotRoundRecentOverdueDeadlinesIntoTheFuture() {
        val overdue =
            IntelligenceTask(10, "Опоздали на 30 минут", "", now.minusMinutes(30), 1, false)
        val inOneDayAndHalfHour = IntelligenceTask(
            11,
            "Через 24 часа 30 минут",
            "",
            now.plusHours(24).plusMinutes(30),
            0,
            false
        )

        val result = IntelligenceEngine.planTasks(
            StudentContext(now = now, tasks = listOf(inOneDayAndHalfHour, overdue))
        )

        assertEquals("Срок уже прошёл", result.first().reason)
        assertEquals(340, result.first().score)
        assertEquals("Срок наступит в ближайшие три дня", result.last().reason)
        assertEquals(120, result.last().score)
    }

    @Test
    fun analyzerSeparatesOverdueTasksFromRemainingTasksDueToday() {
        val context = StudentContext(
            now = now,
            tasks = listOf(
                IntelligenceTask(1, "Уже просрочено", "", now.minusHours(1), 1, false),
                IntelligenceTask(2, "Ещё предстоит", "", now.plusHours(2), 1, false)
            )
        )

        val insights = IntelligenceEngine.analyze(context)
        val overdue = insights.single { it.kind == InsightKind.OVERDUE_TASKS }
        val dueToday = insights.single { it.kind == InsightKind.TASKS_DUE_TODAY }

        assertTrue(overdue.description.contains("1"))
        assertTrue(dueToday.description.contains("1"))
    }

    @Test
    fun plannerExcludesCompletedTasks() {
        val result = IntelligenceEngine.planTasks(
            StudentContext(
                now = now,
                tasks = listOf(IntelligenceTask(1, "Готово", "", null, 1, true))
            )
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun analyzerReportsOverdueTasksAndExamWithinSevenDays() {
        val context = StudentContext(
            now = now,
            tasks = listOf(IntelligenceTask(1, "Домашняя работа", "", now.minusDays(1), 1, false)),
            exams = listOf(IntelligenceExam("Математика", now.plusDays(3), false))
        )

        val kinds = IntelligenceEngine.analyze(context).map { it.kind }

        assertTrue(InsightKind.OVERDUE_TASKS in kinds)
        assertTrue(InsightKind.UPCOMING_EXAM in kinds)
    }

    @Test
    fun analyzerDoesNotReportPassedOrDistantExams() {
        val context = StudentContext(
            now = now,
            exams = listOf(
                IntelligenceExam("История", now.plusDays(1), true),
                IntelligenceExam("Физика", now.plusDays(8), false)
            )
        )

        assertTrue(IntelligenceEngine.analyze(context).isEmpty())
    }

    @Test
    fun analyzerFlagsLowSubjectAverageAndIgnoresBlankSubject() {
        val context = StudentContext(
            now = now,
            grades = listOf(
                IntelligenceGrade("Физика", 2, LocalDate.now()),
                IntelligenceGrade("Физика", 3, LocalDate.now()),
                IntelligenceGrade("", 1, LocalDate.now())
            )
        )

        val insight = IntelligenceEngine.analyze(context).single()

        assertEquals(InsightKind.LOW_SUBJECT_AVERAGE, insight.kind)
        assertEquals("Физика", insight.subject)
    }
}
