package com.pary.app.intelligence

import com.pary.app.data.Store
import java.time.LocalDateTime

/**
 * The only bridge from app storage into intelligence.
 * Only allow-listed fields are copied; notes, credentials, chat contents,
 * and unrelated profile fields never enter the provider context.
 */
class StoreIntelligenceRepository(
    private val tasks: () -> List<com.pary.app.data.Task> = { Store.tasks },
    private val grades: () -> List<com.pary.app.data.Grade> = { Store.grades },
    private val exams: () -> List<com.pary.app.data.Exam> = { Store.exams },
) : IntelligenceRepository {
    override fun snapshot(now: LocalDateTime): StudentContext = StudentContext(
        now = now,
        tasks = tasks().map {
            IntelligenceTask(
                id = it.id,
                title = it.title,
                subject = it.subject,
                due = it.due,
                priority = it.priority,
                done = it.done,
            )
        },
        grades = grades().map { IntelligenceGrade(it.subject, it.value, it.date) },
        exams = exams().map { IntelligenceExam(it.subject, it.at, it.passed) },
    )
}
