package com.pary.app.intelligence

import com.pary.app.data.Exam
import com.pary.app.data.Grade
import com.pary.app.data.Store
import com.pary.app.data.Task
import java.time.LocalDateTime

/**
 * The only bridge from app storage into intelligence.
 * Credentials, chat contents, and unrelated profile fields are intentionally excluded.
 */
class StoreIntelligenceRepository(
    private val tasks: () -> List<Task> = { Store.tasks },
    private val grades: () -> List<Grade> = { Store.grades },
    private val exams: () -> List<Exam> = { Store.exams },
) : IntelligenceRepository {
    override fun snapshot(now: LocalDateTime): StudentContext = StudentContext(
        now = now,
        tasks = tasks().toList(),
        grades = grades().toList(),
        exams = exams().toList(),
    )
}
