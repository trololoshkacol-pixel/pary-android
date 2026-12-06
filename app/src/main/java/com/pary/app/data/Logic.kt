package com.pary.app.data

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Пара с отметкой посещаемости: ключ — «дата@HH:MM». */
data class Att(
    val key: String = "",
    val present: Boolean = true,
    val subject: String = "",
) {
    val date: LocalDate? get() = key.substringBefore("@").let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val time: LocalTime? get() = key.substringAfter("@", "").let { runCatching { LocalTime.parse(it) }.getOrNull() }
}

data class AttendanceDayStats(val date: LocalDate, val present: Int, val missed: Int) {
    val total: Int get() = present + missed
    val attendancePercent: Double? get() = if (total == 0) null else present * 100.0 / total
}

data class AttendanceSummaryStats(val present: Int, val missed: Int) {
    val total: Int get() = present + missed
    val percent: Int? get() = if (total == 0) null else present * 100 / total
}

/** GPA snapshots reconstructed from assessment dates, not historical app-state captures. */
data class GpaTrendPoint(
    val date: LocalDate,
    val gpa: Double?,
    val completedSubjects: Int,
    val credits: Int,
)

enum class TaskBucket { OVERDUE, TODAY, TOMORROW, LATER, DONE }

/** Чистая логика без Android — её проверяют unit-тесты. */
object Logic {

    fun flip(p: Parity): Parity = when (p) {
        Parity.NUM -> Parity.DEN
        Parity.DEN -> Parity.NUM
        Parity.BOTH -> Parity.BOTH
    }

    /** Неделя считается от понедельника-якоря, чётность меняется каждые 7 дней. */
    fun parityOn(anchor: LocalDate, anchorParity: Parity, date: LocalDate): Parity {
        val base = if (anchorParity == Parity.BOTH) Parity.NUM else anchorParity
        val weeks = Math.floorDiv(ChronoUnit.DAYS.between(anchor, date), 7L)
        return if (Math.floorMod(weeks, 2L) == 0L) base else flip(base)
    }

    fun lessonsOn(all: List<Lesson>, date: LocalDate, parity: Parity): List<Lesson> =
        all.filter { it.day == date.dayOfWeek.value - 1 && (it.parity == Parity.BOTH || it.parity == parity) }
            .sortedWith(compareBy({ it.start }, { it.end }))

    /** Непрерывные «тихие» отрезки дня: короткие перерывы между парами не растягивают тишину. */
    fun silentSpans(day: List<Lesson>, gapMin: Long = 40): List<Pair<LocalTime, LocalTime>> {
        val quietLessons = day.filter { it.quiet && it.start.isBefore(it.end) }.sortedBy { it.start }
        val nonQuietLessons = day.filter { !it.quiet && it.start.isBefore(it.end) }.sortedBy { it.start }

        // Merge nearby quiet lessons only when no non-quiet lesson occupies the gap.
        val merged = mutableListOf<Pair<LocalTime, LocalTime>>()
        for (lesson in quietLessons) {
            val last = merged.lastOrNull()
            val blockedGap = last != null && nonQuietLessons.any { blocker ->
                blocker.start.isBefore(lesson.start) && blocker.end.isAfter(last.second)
            }
            if (last != null && !blockedGap &&
                Duration.between(last.second, lesson.start).toMinutes() <= gapMin
            ) {
                merged[merged.lastIndex] = last.first to maxOf(last.second, lesson.end)
            } else {
                merged.add(lesson.start to lesson.end)
            }
        }

        // Subtract non-quiet intervals even when they start before a quiet lesson.
        var result = merged
        for (blocker in nonQuietLessons) {
            val remaining = mutableListOf<Pair<LocalTime, LocalTime>>()
            for ((start, end) in result) {
                if (!blocker.start.isBefore(end) || !blocker.end.isAfter(start)) {
                    remaining.add(start to end)
                    continue
                }
                if (blocker.start.isAfter(start)) remaining.add(start to minOf(blocker.start, end))
                if (blocker.end.isBefore(end)) remaining.add(maxOf(blocker.end, start) to end)
            }
            result = remaining
        }
        return result.filter { it.first.isBefore(it.second) }
    }

    fun currentLesson(day: List<Lesson>, now: LocalDateTime): Lesson? {
        val time = now.toLocalTime()
        return day.asSequence()
            .filter { !it.start.isAfter(time) && time.isBefore(it.end) }
            .minByOrNull { it.start }
    }

    fun nextLesson(day: List<Lesson>, now: LocalDateTime): Lesson? =
        day.asSequence()
            .filter { it.start.isAfter(now.toLocalTime()) }
            .minByOrNull { it.start }

    fun subjects(all: List<Lesson>): List<String> =
        all.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted()

    /** subject → (был, пропустил). */
    fun subjectStats(att: Collection<Att>): Map<String, Pair<Int, Int>> {
        val out = linkedMapOf<String, Pair<Int, Int>>()
        for (a in att) {
            val s = a.subject.ifBlank { "Без предмета" }
            val cur = out[s] ?: (0 to 0)
            out[s] = if (a.present) cur.first + 1 to cur.second else cur.first to cur.second + 1
        }
        return out
    }

    /**
     * Combines manual and Platonus attendance. If the same lesson exists in both sources,
     * the user's manual mark takes precedence.
     */
    /**
     * Merges manual and imported attendance by lesson identity.
     * A manual mark always overrides the matching Platonus record.
     */
    fun combinedAttendance(
        manual: Collection<Att>,
        imported: Collection<PlatonusAttendance>,
    ): List<Att> {
        val byLesson = linkedMapOf<Pair<String, String>, Att>()
        imported.forEach { record ->
            byLesson[record.key to record.subject] = Att(
                key = record.key,
                present = record.present,
                subject = record.subject,
            )
        }
        manual.forEach { record -> byLesson[record.key to record.subject] = record }
        return byLesson.values.toList()
    }

    fun attendanceSummary(
        manual: Collection<Att>,
        imported: Collection<PlatonusAttendance>,
    ): AttendanceSummaryStats {
        val records = combinedAttendance(manual, imported)
        return AttendanceSummaryStats(
            present = records.count { it.present },
            missed = records.count { !it.present },
        )
    }

    /** Статистика по календарным дням; пустые дни сохраняются, некорректные ключи игнорируются. */
    fun attendanceTrend(attendance: Collection<Att>, from: LocalDate, days: Int): List<AttendanceDayStats> {
        if (days <= 0) return emptyList()
        val grouped = attendance.mapNotNull { record -> record.date?.let { it to record } }.groupBy({ it.first }, { it.second })
        return (0 until days).map { offset ->
            val date = from.plusDays(offset.toLong())
            val records = grouped[date].orEmpty()
            AttendanceDayStats(date, records.count { it.present }, records.count { !it.present })
        }
    }

    /** Remaining whole seconds derived from an absolute deadline, resilient to delayed UI frames. */
    fun timerRemainingSeconds(deadlineAtMillis: Long, nowMillis: Long): Int {
        if (deadlineAtMillis <= nowMillis) return 0
        val remainingMillis = deadlineAtMillis - nowMillis
        return ((remainingMillis + 999L) / 1000L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    fun average(values: List<Int>): Double? =
        if (values.isEmpty()) null else values.sum().toDouble() / values.size

    fun bucketOf(t: Task, now: LocalDateTime): TaskBucket {
        if (t.done) return TaskBucket.DONE
        val due = t.due ?: return TaskBucket.LATER
        val today = now.toLocalDate()
        return when {
            due.isBefore(now) -> TaskBucket.OVERDUE
            due.toLocalDate() == today -> TaskBucket.TODAY
            due.toLocalDate() == today.plusDays(1) -> TaskBucket.TOMORROW
            else -> TaskBucket.LATER
        }
    }

    fun sortedTasks(tasks: List<Task>, now: LocalDateTime): List<Task> {
        val order = mapOf(
            TaskBucket.OVERDUE to 0, TaskBucket.TODAY to 1,
            TaskBucket.TOMORROW to 2, TaskBucket.LATER to 3, TaskBucket.DONE to 4,
        )
        return tasks.sortedWith(
            compareBy<Task> { order[bucketOf(it, now)] ?: 5 }
                .thenByDescending { it.priority }
                .thenBy { it.due ?: LocalDateTime.MAX }
        )
    }

    /**
     * Refreshes provider-owned task fields while retaining local progress and identity.
     * Missing provider rows are kept because absence is not explicit deletion evidence.
     */
    fun mergeImportedTasks(existing: List<Task>, incoming: List<Task>, source: String): List<Task> {
        val previous = existing.filter { it.source == source }
        val refreshedInput = incoming.distinctBy(::taskIdentityKey)
        val previousByIdentity = previous.groupBy(::taskIdentityKey)
        val previousByTitle = previous.groupBy(::taskTitleSubjectKey)
        val incomingByTitle = refreshedInput.groupBy(::taskTitleSubjectKey)
        val matchedIds = mutableSetOf<Long>()

        val refreshed = refreshedInput.map { task ->
            val exactCandidates = previousByIdentity[taskIdentityKey(task)].orEmpty()
                .filterNot { it.id in matchedIds }
            val previousTask = when {
                exactCandidates.size == 1 -> exactCandidates.single()
                exactCandidates.isNotEmpty() -> null
                previousByTitle[taskTitleSubjectKey(task)].orEmpty().size == 1 &&
                    incomingByTitle[taskTitleSubjectKey(task)].orEmpty().size == 1 ->
                    previousByTitle[taskTitleSubjectKey(task)]?.singleOrNull()
                        ?.takeIf { it.id !in matchedIds }
                else -> null
            }

            if (previousTask == null) {
                task.copy(source = source)
            } else {
                matchedIds += previousTask.id
                task.copy(
                    id = previousTask.id,
                    priority = previousTask.priority,
                    done = previousTask.done,
                    remindMin = previousTask.remindMin,
                    note = previousTask.note.ifBlank { task.note },
                    source = source,
                )
            }
        }

        val retainedUnmatched = previous.filterNot { it.id in matchedIds }
        val otherTasks = existing.filterNot { it.source == source }
        return otherTasks + refreshed + retainedUnmatched
    }

    /** Refreshes provider schedule fields without resetting a user's per-lesson quiet setting. */
    fun mergeImportedLessons(existing: List<Lesson>, incoming: List<Lesson>, source: String): List<Lesson> {
        val otherLessons = existing.filterNot { it.source == source }
        val existingKeys = otherLessons.map(::lessonDuplicateKey).toSet()
        val previous = existing.filter { it.source == source }
        val refreshedInput = incoming.distinctBy(::lessonDuplicateKey)
            .filterNot { lessonDuplicateKey(it) in existingKeys }
        val previousByFallback = previous.groupBy(::lessonFallbackKey)
        val incomingByFallback = refreshedInput.groupBy(::lessonFallbackKey)
        val previousByIdentity = previous.groupBy(::lessonIdentityKey)
        val matchedIds = mutableSetOf<Long>()

        val refreshed = refreshedInput.map { lesson ->
            val exactCandidates = previousByIdentity[lessonIdentityKey(lesson)].orEmpty()
                .filterNot { it.id in matchedIds }
            val previousLesson = when {
                exactCandidates.size == 1 -> exactCandidates.single()
                exactCandidates.isNotEmpty() -> null
                previousByFallback[lessonFallbackKey(lesson)].orEmpty().size == 1 &&
                    incomingByFallback[lessonFallbackKey(lesson)].orEmpty().size == 1 ->
                    previousByFallback[lessonFallbackKey(lesson)]?.singleOrNull()
                        ?.takeIf { it.id !in matchedIds }
                else -> null
            }

            if (previousLesson == null) {
                lesson.copy(source = source)
            } else {
                matchedIds += previousLesson.id
                lesson.copy(id = previousLesson.id, quiet = previousLesson.quiet, source = source)
            }
        }

        return otherLessons + refreshed
    }

    private fun lessonIdentityKey(lesson: Lesson): String = listOf(
        lesson.day.toString(),
        lesson.parity.key,
        lesson.start.toString(),
        lesson.name.trim().lowercase(),
    ).joinToString("|")

    private fun lessonDuplicateKey(lesson: Lesson): String = listOf(
        lesson.day.toString(),
        lesson.parity.key,
        lesson.start.toString(),
        lesson.end.toString(),
        lesson.name.trim().lowercase(),
        lesson.room.trim().lowercase(),
    ).joinToString("|")

    private fun lessonFallbackKey(lesson: Lesson): String = listOf(
        lesson.name.trim().lowercase(),
        lesson.teacher.trim().lowercase(),
    ).joinToString("|")

    private fun taskIdentityKey(task: Task): String = listOf(
        task.title.trim().lowercase(),
        task.subject.trim().lowercase(),
        task.due?.toString().orEmpty(),
    ).joinToString("|")

    private fun taskTitleSubjectKey(task: Task): String = listOf(
        task.title.trim().lowercase(),
        task.subject.trim().lowercase(),
    ).joinToString("|")

    fun humanLeft(target: LocalDateTime, now: LocalDateTime): String {
        val mins = Duration.between(now, target).toMinutes()
        if (mins <= 0) return "сейчас"
        val d = mins / 1440
        val h = (mins % 1440) / 60
        val m = mins % 60
        return when {
            d > 0 && h > 0 -> "$d д $h ч"
            d > 0 -> "$d д"
            h > 0 && m > 0 -> "$h ч $m мин"
            h > 0 -> "$h ч"
            else -> "$m мин"
        }
    }

    fun dur(min: Int): String = when {
        min >= 60 && min % 60 == 0 -> "${min / 60} ч"
        min >= 60 -> "${min / 60} ч ${min % 60} мин"
        else -> "$min мин"
    }


    // ---------- кредитный журнал и расчёт итогов ----------

    fun assessmentAverage(records: List<AssessmentRecord>, kind: AssessmentKind): Double? {
        val selected = records.filter { it.kind == kind && it.maxScore > 0.0 }
        if (selected.isEmpty()) return null
        val earned = selected.sumOf { it.score }
        val possible = selected.sumOf { it.maxScore }
        return if (possible <= 0.0) null else (earned / possible * 100.0).coerceIn(0.0, 100.0)
    }

    /** Текущий процент с перенормировкой только уже заполненных компонентов. */
    fun gradebookCurrent(subject: GradebookSubject): Double? {
        val parts = listOf(
            assessmentAverage(subject.records, AssessmentKind.RATING1) to subject.rating1Weight,
            assessmentAverage(subject.records, AssessmentKind.RATING2) to subject.rating2Weight,
            assessmentAverage(subject.records, AssessmentKind.EXAM) to subject.examWeight,
        ).filter { it.first != null && it.second > 0 }
        val weight = parts.sumOf { it.second }
        if (weight == 0) return null
        return parts.sumOf { it.first!! * it.second } / weight
    }

    /** Итог доступен только после заполнения всех компонентов с ненулевым весом. */
    fun gradebookFinal(subject: GradebookSubject): Double? {
        val weights = listOf(
            AssessmentKind.RATING1 to subject.rating1Weight,
            AssessmentKind.RATING2 to subject.rating2Weight,
            AssessmentKind.EXAM to subject.examWeight,
        )
        if (weights.sumOf { it.second } != 100) return null
        val parts = weights.map { (kind, weight) ->
            val avg = assessmentAverage(subject.records, kind)
            if (weight > 0 && avg == null) return null
            (avg ?: 0.0) * weight
        }
        return parts.sum() / 100.0
    }

    fun requiredExamPercent(subject: GradebookSubject, targetPercent: Double): Double? {
        if (subject.examWeight <= 0 || subject.rating1Weight + subject.rating2Weight + subject.examWeight != 100) return null
        val r1 = assessmentAverage(subject.records, AssessmentKind.RATING1)
        val r2 = assessmentAverage(subject.records, AssessmentKind.RATING2)
        if ((subject.rating1Weight > 0 && r1 == null) || (subject.rating2Weight > 0 && r2 == null)) return null
        val earned = (r1 ?: 0.0) * subject.rating1Weight + (r2 ?: 0.0) * subject.rating2Weight
        return ((targetPercent.coerceIn(0.0, 100.0) * 100.0 - earned) / subject.examWeight).coerceAtLeast(0.0)
    }

    /** Типовая буквенная шкала 4.0; пороги подлежат настройке под регламент вуза. */
    fun letterGrade(percent: Double): Pair<String, Double> {
        val p = percent.coerceIn(0.0, 100.0)
        return when {
            p >= 95.0 -> "A" to 4.0
            p >= 90.0 -> "A-" to 3.67
            p >= 85.0 -> "B+" to 3.33
            p >= 80.0 -> "B" to 3.0
            p >= 75.0 -> "B-" to 2.67
            p >= 70.0 -> "C+" to 2.33
            p >= 65.0 -> "C" to 2.0
            p >= 60.0 -> "C-" to 1.67
            p >= 55.0 -> "D+" to 1.33
            p >= 50.0 -> "D" to 1.0
            else -> "F" to 0.0
        }
    }

    /** GPA взвешивается по кредитам, а не по количеству предметов. */
    fun weightedGpa(subjects: List<GradebookSubject>): Double? {
        val completed = subjects.mapNotNull { subject ->
            gradebookFinal(subject)?.let { subject to it }
        }
        val credits = completed.sumOf { it.first.credits }
        if (credits <= 0) return null
        return completed.sumOf { (subject, percent) -> letterGrade(percent).second * subject.credits } / credits
    }

    /**
     * Rebuilds weekly GPA snapshots from dated assessments. Only records on or before
     * each snapshot date participate; unfinished subjects never contribute to GPA.
     */
    fun gradebookGpaTrend(
        subjects: List<GradebookSubject>,
        endDate: LocalDate,
        weeks: Int,
    ): List<GpaTrendPoint> {
        if (weeks <= 0) return emptyList()
        return (weeks - 1 downTo 0).map { weeksBack ->
            val date = endDate.minusWeeks(weeksBack.toLong())
            val asOfSubjects = subjects.map { subject ->
                subject.copy(records = subject.records.filter { !it.date.isAfter(date) })
            }
            val completed = asOfSubjects.filter { gradebookFinal(it) != null }
            val credits = completed.sumOf { it.credits.coerceAtLeast(0) }
            GpaTrendPoint(
                date = date,
                gpa = weightedGpa(asOfSubjects),
                completedSubjects = completed.size,
                credits = credits,
            )
        }
    }
}
