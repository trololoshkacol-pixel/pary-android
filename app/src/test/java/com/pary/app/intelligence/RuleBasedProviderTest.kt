package com.pary.app.intelligence

import com.pary.app.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class RuleBasedProviderTest {
    @Test
    fun providerDelegatesToDeterministicEngine() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val context = StudentContext(
            now = now,
            tasks = listOf(
                Task(id = 1, title = "Просрочено", due = now.minusHours(1)),
                Task(id = 2, title = "Сегодня", due = now.plusHours(2)),
            ),
        )

        val provider = RuleBasedProvider()

        assertEquals(IntelligenceEngine.analyze(context), provider.analyze(context))
        assertEquals(IntelligenceEngine.planTasks(context), provider.planTasks(context))
        assertEquals(
            listOf(1L, 2L),
            provider.planTasks(context).map { it.task.id },
        )
    }

    @Test
    fun repositoryContractCanProvideOnlyAnExplicitSnapshot() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val repository = IntelligenceRepository { requestedNow ->
            StudentContext(now = requestedNow)
        }

        val snapshot = repository.snapshot(now)

        assertEquals(now, snapshot.now)
        assertTrue(snapshot.tasks.isEmpty())
        assertTrue(snapshot.grades.isEmpty())
        assertTrue(snapshot.exams.isEmpty())
    }
}
