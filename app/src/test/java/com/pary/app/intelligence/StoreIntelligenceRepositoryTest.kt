package com.pary.app.intelligence

import com.pary.app.data.Exam
import com.pary.app.data.Grade
import com.pary.app.data.Task
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class StoreIntelligenceRepositoryTest {
    @Test
    fun snapshotCopiesOnlyAllowListedFields() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val task =
            Task(
                id = 1,
                title = "Лабораторная",
                subject = "Физика",
                due = now.plusDays(1),
                note = "личная заметка"
            )
        val grade = Grade(id = 2, subject = "Математика", value = 4, note = "комментарий")
        val exam =
            Exam(id = 3, subject = "Физика", at = now.plusDays(2), note = "личная информация")
        val sourceTasks = mutableListOf(task)
        val repository = StoreIntelligenceRepository(
            tasks = { sourceTasks },
            grades = { listOf(grade) },
            exams = { listOf(exam) }
        )

        val snapshot = repository.snapshot(now)
        sourceTasks.clear()

        assertEquals(now, snapshot.now)
        assertEquals(
            listOf(IntelligenceTask(1, "Лабораторная", "Физика", now.plusDays(1), 1, false)),
            snapshot.tasks
        )
        assertEquals(listOf(IntelligenceGrade("Математика", 4, grade.date)), snapshot.grades)
        assertEquals(listOf(IntelligenceExam("Физика", now.plusDays(2), false)), snapshot.exams)
    }

    @Test
    fun emptyStorageProducesAnEmptySnapshot() {
        val repository = StoreIntelligenceRepository(
            tasks = { emptyList() },
            grades = { emptyList() },
            exams = { emptyList() }
        )
        val now = LocalDate.of(2026, 11, 28).atStartOfDay()

        assertEquals(StudentContext(now = now), repository.snapshot(now))
    }
}
