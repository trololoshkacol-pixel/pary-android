package com.pary.app

import com.pary.app.data.AssessmentKind
import com.pary.app.data.AssessmentRecord
import com.pary.app.data.GradebookSubject
import com.pary.app.data.Logic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Edge cases of the credit gradebook: weights, empty and zero scores, different maximums, required exam score. */
class GradebookLogicTest {

    private fun record(kind: AssessmentKind, score: Double, max: Double = 100.0) =
        AssessmentRecord(kind = kind, score = score, maxScore = max)

    private fun subject(
        r1: Double? = null,
        r2: Double? = null,
        exam: Double? = null,
        w1: Int = 30,
        w2: Int = 30,
        we: Int = 40,
        credits: Int = 3,
    ) = GradebookSubject(
        credits = credits,
        rating1Weight = w1,
        rating2Weight = w2,
        examWeight = we,
        records = listOfNotNull(
            r1?.let { record(AssessmentKind.RATING1, it) },
            r2?.let { record(AssessmentKind.RATING2, it) },
            exam?.let { record(AssessmentKind.EXAM, it) },
        ),
    )

    // ---------- required exam score ----------

    @Test
    fun requiredExamIsRoundedUpSoTheShownScoreReachesTheTarget() {
        // Exact need is 81.04%. Rounding to nearest (81.0) would give a final of 69.98 < 70.
        val base = subject(r1 = 62.64, r2 = 62.64)
        val needed = Logic.requiredExamPercent(base, 70.0)
        assertNotNull(needed)
        assertEquals(81.1, needed!!, 1e-9)

        val withExam = base.copy(records = base.records + record(AssessmentKind.EXAM, needed))
        assertTrue((Logic.gradebookFinal(withExam) ?: 0.0) >= 70.0)
    }

    @Test
    fun requiredExamKeepsExactTargetsDespiteBinaryNoise() {
        // 33.3 * 30 + 66.7 * 30 is not exactly 3000 in binary; the answer must stay 75.0, not 75.1.
        val s = subject(r1 = 33.3, r2 = 66.7)
        assertEquals(75.0, Logic.requiredExamPercent(s, 60.0) ?: -1.0, 1e-9)
    }

    @Test
    fun requiredExamIsZeroWhenTargetIsAlreadySecured() {
        val s = subject(r1 = 100.0, r2 = 100.0)
        assertEquals(0.0, Logic.requiredExamPercent(s, 50.0) ?: -1.0, 1e-9)
        assertEquals(0.0, Logic.requiredExamPercent(s, 60.0) ?: -1.0, 1e-9)
    }

    @Test
    fun requiredExamAboveHundredMeansTheTargetIsUnattainable() {
        val s = subject(r1 = 50.0, r2 = 50.0)
        assertEquals(150.0, Logic.requiredExamPercent(s, 90.0) ?: -1.0, 1e-9)
    }

    @Test
    fun requiredExamClampsTargetToZeroAndOneHundred() {
        val s = subject(r1 = 100.0, r2 = 100.0)
        assertEquals(100.0, Logic.requiredExamPercent(s, 150.0) ?: -1.0, 1e-9)
        assertEquals(0.0, Logic.requiredExamPercent(s, -20.0) ?: -1.0, 1e-9)
    }

    @Test
    fun requiredExamRejectsNonFiniteTarget() {
        val s = subject(r1 = 80.0, r2 = 80.0)
        assertNull(Logic.requiredExamPercent(s, Double.NaN))
        assertNull(Logic.requiredExamPercent(s, Double.POSITIVE_INFINITY))
    }

    @Test
    fun requiredExamDoesNotNeedRecordsForRatingWithZeroWeight() {
        val s = subject(r2 = 80.0, w1 = 0, w2 = 60, we = 40)
        assertEquals(80.0, Logic.requiredExamPercent(s, 80.0) ?: -1.0, 1e-9)
    }

    @Test
    fun requiredExamIsUnknownWhileARatingWithPositiveWeightIsMissing() {
        assertNull(Logic.requiredExamPercent(subject(r1 = 80.0), 70.0))
        assertNull(Logic.requiredExamPercent(subject(r2 = 80.0), 70.0))
    }

    @Test
    fun requiredExamIsUnknownWhenExamHasNoWeight() {
        val s = subject(r1 = 80.0, r2 = 80.0, w1 = 50, w2 = 50, we = 0)
        assertNull(Logic.requiredExamPercent(s, 70.0))
        // The final is still available because the exam does not count.
        assertEquals(80.0, Logic.gradebookFinal(s) ?: -1.0, 1e-9)
    }

    // ---------- final, current, empty and zero values ----------

    @Test
    fun finalTreatsAnEnteredZeroAsAScoreNotAsMissing() {
        val s = subject(r1 = 100.0, r2 = 100.0, exam = 0.0)
        assertEquals(60.0, Logic.gradebookFinal(s) ?: -1.0, 1e-9)
    }

    @Test
    fun finalIsUnavailableWhileAnyWeightedComponentIsMissing() {
        assertNull(Logic.gradebookFinal(subject(r1 = 90.0, r2 = 90.0)))
        assertNull(Logic.gradebookFinal(subject(r1 = 90.0, exam = 90.0)))
        assertNull(Logic.gradebookFinal(subject()))
    }

    @Test
    fun currentRenormalizesOnlyFilledComponents() {
        assertEquals(90.0, Logic.gradebookCurrent(subject(exam = 90.0)) ?: -1.0, 1e-9)
        assertEquals(80.0, Logic.gradebookCurrent(subject(r1 = 80.0)) ?: -1.0, 1e-9)
        assertEquals(
            (80.0 * 30 + 100.0 * 40) / 70.0,
            Logic.gradebookCurrent(subject(r1 = 80.0, exam = 100.0)) ?: -1.0,
            1e-9,
        )
        assertNull(Logic.gradebookCurrent(subject()))
    }

    @Test
    fun currentIsUnavailableWhenEveryWeightIsZero() {
        val s = subject(r1 = 80.0, w1 = 0, w2 = 0, we = 0)
        assertNull(Logic.gradebookCurrent(s))
        assertNull(Logic.gradebookFinal(s))
    }

    @Test
    fun assessmentAverageDistinguishesZeroScoreFromNoRecords() {
        val zero = listOf(record(AssessmentKind.RATING1, 0.0, 20.0))
        assertEquals(0.0, Logic.assessmentAverage(zero, AssessmentKind.RATING1) ?: -1.0, 1e-9)
        assertNull(Logic.assessmentAverage(zero, AssessmentKind.RATING2))
        assertNull(Logic.assessmentAverage(emptyList(), AssessmentKind.EXAM))
    }

    @Test
    fun assessmentAverageIgnoresRecordsWithoutAPositiveMaximum() {
        val broken = listOf(AssessmentRecord(kind = AssessmentKind.RATING1, score = 5.0, maxScore = 0.0))
        assertNull(Logic.assessmentAverage(broken, AssessmentKind.RATING1))

        val mixed = broken + record(AssessmentKind.RATING1, 9.0, 10.0)
        assertEquals(90.0, Logic.assessmentAverage(mixed, AssessmentKind.RATING1) ?: -1.0, 1e-9)
    }

    @Test
    fun differentMaximumsAreWeightedByPointsNotByRecordCount() {
        // 1/1 and 0/9 -> 1 point out of 10, not the mean of 100% and 0%.
        val records = listOf(
            record(AssessmentKind.RATING1, 1.0, 1.0),
            record(AssessmentKind.RATING1, 0.0, 9.0),
        )
        assertEquals(10.0, Logic.assessmentAverage(records, AssessmentKind.RATING1) ?: -1.0, 1e-9)
    }

    // ---------- letter grade and GPA ----------

    @Test
    fun letterGradeBoundariesAreInclusiveOnTheLowerEdge() {
        assertEquals("A", Logic.letterGrade(95.0).first)
        assertEquals("A-", Logic.letterGrade(94.99).first)
        assertEquals("A-", Logic.letterGrade(90.0).first)
        assertEquals("B+", Logic.letterGrade(89.99).first)
        assertEquals("D", Logic.letterGrade(50.0).first)
        assertEquals("F", Logic.letterGrade(49.99).first)
    }

    @Test
    fun letterGradeClampsOutOfRangePercent() {
        assertEquals("A", Logic.letterGrade(120.0).first)
        assertEquals("F", Logic.letterGrade(-5.0).first)
    }

    @Test
    fun weightedGpaUsesCreditsAndSkipsUnfinishedSubjects() {
        val strong = subject(r1 = 85.0, r2 = 85.0, exam = 85.0, credits = 4) // B+ = 3.33
        val weak = subject(r1 = 50.0, r2 = 50.0, exam = 50.0, credits = 1) // D = 1.0
        val unfinished = subject(r1 = 100.0, r2 = 100.0, credits = 10)

        val expected = (3.33 * 4 + 1.0 * 1) / 5.0
        assertEquals(expected, Logic.weightedGpa(listOf(strong, weak, unfinished)) ?: -1.0, 1e-9)
    }

    @Test
    fun weightedGpaIsUnavailableWithoutCompletedSubjects() {
        assertNull(Logic.weightedGpa(emptyList()))
        assertNull(Logic.weightedGpa(listOf(subject(r1 = 90.0, r2 = 90.0))))
    }
}
