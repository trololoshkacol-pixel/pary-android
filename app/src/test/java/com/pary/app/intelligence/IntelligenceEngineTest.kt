package com.pary.app.intelligence

import com.pary.app.data.Exam
import com.pary.app.data.Grade
import com.pary.app.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class IntelligenceEngineTest {
    private val now = LocalDateTime.of(2026, 11, 28, 12, 0)

    @Test
    fun plannerRanksOverdueAndUrgentTasksBeforeUnscheduledTasks() {
        val overdue = Task(id = 1, title = "Просрочено", due = now.minusMinutes(30))
        val tomorrow = Task(id = 2, title = "Завтра", due = now.plusHours(12))
        val later = Task(id = 3, title = "Без срока", priority = 2)

        val result = IntelligenceEngine.planTasks(
            StudentContext(now = now, tasks = listOf(later, tomorrow, overdue)),
        )

        assertEquals(listOf(1L, 2L, 3L), result.map { it.task.id })
        assertEquals("Срок уже прошёл", result.first().reason)
    }


    @Test
    fun plannerDoesNotRoundRecentOverdueDeadlinesIntoTheFuture() {
        val overdue = Task(id = 10, title = "Опоздали на 30 минут", due = now.minusMinutes(30))
        val inOneDayAndHalfHour = Task(
            id = 11,
            title = "Через 24 часа 30 минут",
            due = now.plusHours(24).plusMinutes(30),
            priority = 0,
        )

        val result = IntelligenceEngine.planTasks(
            StudentContext(now = now, tasks = listOf(inOneDayAndHalfHour, overdue)),
        )

        assertEquals("Срок уже прошёл", result.first().reason)
        assertEquals(300, result.first().score)
        assertEquals("Срок наступит в ближайшие три дня", result.last().reason)
        assertEquals(120, result.last().score)
    }

    @Test
    fun analyzerSeparatesOverdueTasksFromRemainingTasksDueToday() {
        val context = StudentContext(
            now = now,
            tasks = listOf(
                Task(title = "Уже просрочено", due = now.minusHours(1)),
                Task(title = "Ещё предстоит", due = now.plusHours(2)),
            ),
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
                tasks = listOf(Task(id = 1, title = "Готово", done = true)),
            ),
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun analyzerReportsOverdueTasksAndExamWithinSevenDays() {
        val context = StudentContext(
            now = now,
            tasks = listOf(Task(title = "Домашняя работа", due = now.minusDays(1))),
            exams = listOf(Exam(subject = "Математика", at = now.plusDays(3))),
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
                Exam(subject = "История", at = now.plusDays(1), passed = true),
                Exam(subject = "Физика", at = now.plusDays(8)),
            ),
        )

        assertTrue(IntelligenceEngine.analyze(context).isEmpty())
    }

    @Test
    fun analyzerFlagsLowSubjectAverageAndIgnoresBlankSubject() {
        val context = StudentContext(
            now = now,
            grades = listOf(
                Grade(subject = "Физика", value = 2, date = LocalDate.now()),
                Grade(subject = "Физика", value = 3, date = LocalDate.now()),
                Grade(subject = "", value = 1, date = LocalDate.now()),
            ),
        )

        val insight = IntelligenceEngine.analyze(context).single()

        assertEquals(InsightKind.LOW_SUBJECT_AVERAGE, insight.kind)
        assertEquals("Физика", insight.subject)
    }
}
