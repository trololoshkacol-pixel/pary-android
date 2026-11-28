package com.pary.app.intelligence

import java.time.LocalDateTime

/** A complete, deterministic result for one point-in-time student snapshot. */
data class IntelligenceReport(
    val generatedAt: LocalDateTime,
    val insights: List<StudyInsight>,
    val plannedTasks: List<PlannedTask>,
)

/**
 * Application-facing orchestration boundary. Storage access and analysis remain
 * independently injectable, which keeps the feature testable and offline-first.
 */
class ParyIntelligence(
    private val repository: IntelligenceRepository,
    private val provider: IntelligenceProvider = RuleBasedProvider(),
) {
    fun analyze(now: LocalDateTime): IntelligenceReport {
        val snapshot = repository.snapshot(now)
        return IntelligenceReport(
            generatedAt = snapshot.now,
            insights = provider.analyze(snapshot),
            plannedTasks = provider.planTasks(snapshot),
        )
    }
}
