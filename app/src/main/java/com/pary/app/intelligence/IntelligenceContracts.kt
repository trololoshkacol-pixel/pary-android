package com.pary.app.intelligence

import java.time.LocalDateTime

/**
 * Supplies a privacy-minimized snapshot. Implementations own data access;
 * intelligence providers never read the app Store or platform APIs.
 */
fun interface IntelligenceRepository {
    fun snapshot(now: LocalDateTime): StudentContext
}

/** Pluggable analysis backend. Remote or local language models can implement this later. */
interface IntelligenceProvider {
    fun analyze(context: StudentContext): List<StudyInsight>
    fun planTasks(context: StudentContext): List<PlannedTask>
}

/** Deterministic offline implementation; all calculations remain in Kotlin. */
class RuleBasedProvider : IntelligenceProvider {
    override fun analyze(context: StudentContext): List<StudyInsight> =
        IntelligenceEngine.analyze(context)

    override fun planTasks(context: StudentContext): List<PlannedTask> =
        IntelligenceEngine.planTasks(context)
}
