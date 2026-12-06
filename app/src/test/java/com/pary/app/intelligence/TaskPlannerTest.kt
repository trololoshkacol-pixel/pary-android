package com.pary.app.intelligence

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPlannerTest {
    private val now = LocalDateTime.of(2026, 11, 28, 12, 0)

    @Test
    fun overdueAndUrgentDeadlinesOutrankUnscheduledTasks() {
        val tasks = listOf(
            IntelligenceTask(3, "Без срока", "", null, 2, false),
            IntelligenceTask(2, "Завтра", "", now.plusHours(12), 1, false),
            IntelligenceTask(1, "Просрочено", "", now.minusMinutes(30), 1, false)
        )

        val result = TaskPlanner.plan(tasks, now)

        assertEquals(listOf(1L, 2L, 3L), result.map { it.task.id })
        assertEquals("Срок уже прошёл", result.first().reason)
    }

    @Test
    fun priorityIsClampedConsistentlyForScoringAndExplanation() {
        val task = IntelligenceTask(1, "Важное", "", null, 99, false)

        val result = TaskPlanner.plan(listOf(task), now).single()

        assertEquals(80, result.score)
        assertEquals("Высокий приоритет", result.reason)
    }

    @Test
    fun deadlineAtCurrentTimeIsNotDescribedAsFuture() {
        val task = IntelligenceTask(1, "Срок сейчас", "", now, 1, false)

        val result = TaskPlanner.plan(listOf(task), now).single()

        assertEquals(240, result.score)
        assertEquals("Срок наступил сейчас", result.reason)
    }

    @Test
    fun completedTasksAreExcludedAndEqualScoresHaveStableOrder() {
        val tasks = listOf(
            IntelligenceTask(3, "Готово", "", now.plusHours(1), 2, true),
            IntelligenceTask(2, "Вторая", "", null, 1, false),
            IntelligenceTask(1, "Первая", "", null, 1, false)
        )

        val result = TaskPlanner.plan(tasks, now)

        assertEquals(listOf(1L, 2L), result.map { it.task.id })
    }

    @Test
    fun exactDeadlineBoundariesAreNotRounded() {
        val overdue = IntelligenceTask(1, "Просрочено", "", now.minusMinutes(1), 0, false)
        val tomorrowPlusHalfHour =
            IntelligenceTask(2, "Через 24:30", "", now.plusHours(24).plusMinutes(30), 0, false)

        val result = TaskPlanner.plan(listOf(overdue, tomorrowPlusHalfHour), now)

        assertEquals("Срок уже прошёл", result.first().reason)
        assertEquals(300, result.first().score)
        assertEquals("Срок наступит в ближайшие три дня", result.last().reason)
        assertEquals(120, result.last().score)
    }
}

class GradeAnalyzerTest {
    @Test
    fun averagesTrimAndGroupEquivalentSubjectNames() {
        val grades = listOf(
            IntelligenceGrade("Физика", 2, LocalDate.of(2026, 11, 1)),
            IntelligenceGrade(" Физика ", 3, LocalDate.of(2026, 11, 2)),
            IntelligenceGrade("", 1, LocalDate.of(2026, 11, 3))
        )

        assertEquals(mapOf("Физика" to 2.5), GradeAnalyzer.averageBySubject(grades))
    }

    @Test
    fun thresholdIsStrictAndNonFiniteThresholdProducesNoInsights() {
        val grades = listOf(
            IntelligenceGrade("Математика", 3, LocalDate.of(2026, 11, 1)),
            IntelligenceGrade("Физика", 2, LocalDate.of(2026, 11, 1))
        )

        val insights = GradeAnalyzer.analyze(grades, 3.0)

        assertEquals(listOf("Физика"), insights.map { it.subject })
        assertTrue(GradeAnalyzer.analyze(grades, Double.NaN).isEmpty())
    }
}
