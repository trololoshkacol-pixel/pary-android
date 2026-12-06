package com.pary.app.intelligence

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ParyIntelligenceTest {
    @Test
    fun orchestrationUsesOneSnapshotForInsightsAndPlanning() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        var snapshotCalls = 0
        val task = IntelligenceTask(7, "Лабораторная", "Физика", now.plusHours(2), 2, false)
        val repository = IntelligenceRepository {
            snapshotCalls++
            StudentContext(now = it, tasks = listOf(task))
        }

        val report = ParyIntelligence(repository).analyze(now)

        assertEquals(1, snapshotCalls)
        assertEquals(now, report.generatedAt)
        assertEquals(listOf(7L), report.plannedTasks.map { it.task.id })
        assertEquals(1, report.insights.count { it.kind == InsightKind.TASKS_DUE_TODAY })
    }

    @Test
    fun customProviderCanBeInjectedWithoutChangingRepository() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val expectedInsight =
            StudyInsight(InsightKind.UPCOMING_EXAM, "Экзамен", "Скоро", priority = 5)
        val customProvider = object : IntelligenceProvider {
            override fun analyze(context: StudentContext) = listOf(expectedInsight)
            override fun planTasks(context: StudentContext) = emptyList<PlannedTask>()
        }

        val report = ParyIntelligence(
            repository = IntelligenceRepository { StudentContext(now = it) },
            provider = customProvider
        ).analyze(now)

        assertEquals(listOf(expectedInsight), report.insights)
        assertEquals(emptyList<PlannedTask>(), report.plannedTasks)
    }
}
