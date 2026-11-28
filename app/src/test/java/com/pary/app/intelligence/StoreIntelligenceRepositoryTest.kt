package com.pary.app.intelligence

import com.pary.app.data.Exam
import com.pary.app.data.Grade
import com.pary.app.data.Task
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StoreIntelligenceRepositoryTest {
    @Test
    fun snapshotCopiesOnlyTasksGradesAndExams() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val task = Task(id = 1, title = "Лабораторная")
        val grade = Grade(id = 2, subject = "Математика", value = 4)
        val exam = Exam(id = 3, subject = "Физика", at = now.plusDays(2))
        val sourceTasks = mutableListOf(task)
        val repository = StoreIntelligenceRepository(
            tasks = { sourceTasks },
            grades = { listOf(grade) },
            exams = { listOf(exam) },
        )

        val snapshot = repository.snapshot(now)
        sourceTasks.clear()

        assertEquals(now, snapshot.now)
        assertEquals(listOf(task), snapshot.tasks)
        assertEquals(listOf(grade), snapshot.grades)
        assertEquals(listOf(exam), snapshot.exams)
    }

    @Test
    fun emptyStorageProducesAnEmptySnapshot() {
        val repository = StoreIntelligenceRepository(
            tasks = { emptyList() },
            grades = { emptyList() },
            exams = { emptyList() },
        )

        assertEquals(
            StudentContext(now = LocalDate.of(2026, 11, 28).atStartOfDay()),
            repository.snapshot(LocalDate.of(2026, 11, 28).atStartOfDay()),
        )
    }
}
