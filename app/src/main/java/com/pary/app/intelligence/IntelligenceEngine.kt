package com.pary.app.intelligence

import com.pary.app.data.Exam
import com.pary.app.data.Grade
import com.pary.app.data.Task
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Immutable, privacy-minimized snapshot consumed by the intelligence layer.
 * Callers decide which personal fields are included; providers never read Store directly.
 */
data class StudentContext(
    val now: LocalDateTime,
    val tasks: List<Task> = emptyList(),
    val grades: List<Grade> = emptyList(),
    val exams: List<Exam> = emptyList(),
)

enum class InsightKind { OVERDUE_TASKS, TASKS_DUE_TODAY, UPCOMING_EXAM, LOW_SUBJECT_AVERAGE }

data class StudyInsight(
    val kind: InsightKind,
    val title: String,
    val description: String,
    val subject: String? = null,
    val priority: Int = 1,
)

data class PlannedTask(
    val task: Task,
    val score: Int,
    val reason: String,
)

/** Deterministic rules: predictable, testable and available without network access. */
object IntelligenceEngine {
    fun analyze(context: StudentContext, lowAverageThreshold: Double = 3.5): List<StudyInsight> {
        val openTasks = context.tasks.filterNot { it.done }
        val insights = mutableListOf<StudyInsight>()

        val overdue = openTasks.count { it.due?.isBefore(context.now) == true }
        if (overdue > 0) {
            insights += StudyInsight(
                kind = InsightKind.OVERDUE_TASKS,
                title = "Есть просроченные задания",
                description = "Просрочено заданий: $overdue. Проверь сроки и обнови план.",
                priority = 3,
            )
        }

        val dueToday = openTasks.count { task ->
            task.due?.let { it.toLocalDate() == context.now.toLocalDate() && !it.isBefore(context.now) } == true
        }
        if (dueToday > 0) {
            insights += StudyInsight(
                kind = InsightKind.TASKS_DUE_TODAY,
                title = "Задания на сегодня",
                description = "Сегодня нужно завершить заданий: $dueToday.",
                priority = 2,
            )
        }

        val nextExam = context.exams.asSequence()
            .filterNot { it.passed }
            .filter { !it.at.isBefore(context.now) && !it.at.isAfter(context.now.plusDays(7)) }
            .minByOrNull { it.at }
        if (nextExam != null) {
            insights += StudyInsight(
                kind = InsightKind.UPCOMING_EXAM,
                title = "Приближается экзамен",
                description = "Экзамен по предмету «${nextExam.subject}»: ${nextExam.at}.",
                subject = nextExam.subject,
                priority = 2,
            )
        }

        context.grades.groupBy { it.subject.trim() }
            .filterKeys { it.isNotEmpty() }
            .forEach { (subject, grades) ->
                val average = grades.map { it.value }.average()
                if (average < lowAverageThreshold) {
                    insights += StudyInsight(
                        kind = InsightKind.LOW_SUBJECT_AVERAGE,
                        title = "Стоит уделить внимание предмету",
                        description = "Средняя оценка по предмету «$subject» — ${"%.2f".format(java.util.Locale.ROOT, average)}.",
                        subject = subject,
                        priority = 1,
                    )
                }
            }

        return insights.sortedByDescending { it.priority }
    }

    fun planTasks(context: StudentContext): List<PlannedTask> =
        context.tasks.asSequence()
            .filterNot { it.done }
            .map { task ->
                val timeUntilDue = task.due?.let { Duration.between(context.now, it) }
                val deadlineScore = when {
                    timeUntilDue == null -> 0
                    timeUntilDue.isNegative -> 300
                    timeUntilDue <= Duration.ofHours(24) -> 200
                    timeUntilDue <= Duration.ofHours(72) -> 120
                    timeUntilDue <= Duration.ofHours(168) -> 60
                    else -> 0
                }
                val score = task.priority.coerceIn(0, 2) * 40 + deadlineScore
                val reason = when {
                    timeUntilDue?.isNegative == true -> "Срок уже прошёл"
                    timeUntilDue != null && timeUntilDue <= Duration.ofHours(24) -> "Срок наступит в течение суток"
                    task.priority == 2 -> "Высокий приоритет"
                    timeUntilDue != null && timeUntilDue <= Duration.ofHours(72) -> "Срок наступит в ближайшие три дня"
                    else -> "Можно запланировать позже"
                }
                PlannedTask(task, score, reason)
            }
            .sortedWith(compareByDescending<PlannedTask> { it.score }
                .thenBy { it.task.due ?: LocalDate.MAX.atStartOfDay() }
                .thenBy { it.task.id })
            .toList()
}
