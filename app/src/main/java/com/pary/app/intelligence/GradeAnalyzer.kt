package com.pary.app.intelligence

import java.util.Locale

/** Grade aggregation is kept deterministic and separate from language generation. */
object GradeAnalyzer {
    fun averageBySubject(grades: List<IntelligenceGrade>): Map<String, Double> = grades.asSequence()
        .filter { it.subject.isNotBlank() }
        .groupBy { it.subject.trim() }
        .mapValues { (_, entries) -> entries.map { it.value }.average() }
        .toSortedMap()

    fun analyze(
        grades: List<IntelligenceGrade>,
        lowAverageThreshold: Double = 3.5
    ): List<StudyInsight> {
        if (!lowAverageThreshold.isFinite()) return emptyList()
        return averageBySubject(grades).mapNotNull { (subject, average) ->
            if (average >= lowAverageThreshold) return@mapNotNull null
            StudyInsight(
                kind = InsightKind.LOW_SUBJECT_AVERAGE,
                title = "Стоит уделить внимание предмету",
                description = "Средняя оценка по предмету «$subject» — ${"%.2f".format(
                    Locale.ROOT,
                    average
                )}.",
                subject = subject,
                priority = 1
            )
        }
    }
}
