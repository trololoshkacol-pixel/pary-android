package com.pary.app.intelligence

import java.time.Duration
import java.time.LocalDateTime

/** Deterministic task prioritization with exact duration boundaries. */
object TaskPlanner {
    fun plan(tasks: List<IntelligenceTask>, now: LocalDateTime): List<PlannedTask> =
        tasks.asSequence()
            .filterNot { it.done }
            .map { task ->
                val timeUntilDue = task.due?.let { Duration.between(now, it) }
                val priority = task.priority.coerceIn(0, 2)
                val deadlineScore = when {
                    timeUntilDue == null -> 0
                    timeUntilDue.isNegative -> 300
                    timeUntilDue <= Duration.ofHours(24) -> 200
                    timeUntilDue <= Duration.ofHours(72) -> 120
                    timeUntilDue <= Duration.ofHours(168) -> 60
                    else -> 0
                }
                val score = priority * 40 + deadlineScore
                val reason = when {
                    timeUntilDue?.isNegative == true -> "Срок уже прошёл"
                    timeUntilDue == Duration.ZERO -> "Срок наступил сейчас"
                    timeUntilDue != null &&
                        timeUntilDue <= Duration.ofHours(
                            24
                        ) -> "Срок наступит в течение суток"
                    priority == 2 -> "Высокий приоритет"
                    timeUntilDue != null &&
                        timeUntilDue <= Duration.ofHours(
                            72
                        ) -> "Срок наступит в ближайшие три дня"
                    else -> "Можно запланировать позже"
                }
                PlannedTask(task, score, reason)
            }
            .sortedWith(
                compareByDescending<PlannedTask> { it.score }
                    .thenBy { it.task.due ?: LocalDateTime.MAX }
                    .thenBy { it.task.id }
            )
            .toList()
}
