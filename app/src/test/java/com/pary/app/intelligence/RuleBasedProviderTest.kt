package com.pary.app.intelligence

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleBasedProviderTest {
    @Test
    fun providerDelegatesToDeterministicEngine() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val context = StudentContext(
            now = now,
            tasks = listOf(
                IntelligenceTask(1, "Просрочено", "", now.minusHours(1), 1, false),
                IntelligenceTask(2, "Сегодня", "", now.plusHours(2), 1, false)
            )
        )

        val provider = RuleBasedProvider()

        assertEquals(IntelligenceEngine.analyze(context), provider.analyze(context))
        assertEquals(IntelligenceEngine.planTasks(context), provider.planTasks(context))
        assertEquals(listOf(1L, 2L), provider.planTasks(context).map { it.task.id })
    }

    @Test
    fun repositoryContractCanProvideAnExplicitSnapshot() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val repository =
            IntelligenceRepository { requestedNow -> StudentContext(now = requestedNow) }

        val snapshot = repository.snapshot(now)

        assertEquals(now, snapshot.now)
        assertTrue(snapshot.tasks.isEmpty())
        assertTrue(snapshot.grades.isEmpty())
        assertTrue(snapshot.exams.isEmpty())
    }
}
