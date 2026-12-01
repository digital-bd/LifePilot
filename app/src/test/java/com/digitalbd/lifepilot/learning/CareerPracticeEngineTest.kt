package com.digitalbd.lifepilot.learning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerPracticeEngineTest {
    private fun question(id: String, correct: Int = 1) = CareerQuestion(
        id, "topic-1", "exam-1", QuestionSourceType.VERIFIED_PAST_QUESTION,
        "Public exam paper", 2024, "Sample question $id?", listOf("A", "B", "C", "D"),
        correct, "Explanation", "en", 2
    )

    @Test fun scoreSeparatesCorrectIncorrectAndSkipped() {
        val result = CareerPracticeEngine.score(
            listOf(question("q1"), question("q2"), question("q3")),
            listOf(QuestionAttempt("q1", 1), QuestionAttempt("q2", 0), QuestionAttempt("q3", null))
        )
        assertEquals(3, result.totalQuestions)
        assertEquals(2, result.answeredQuestions)
        assertEquals(1, result.correctAnswers)
        assertEquals(1, result.incorrectAnswers)
        assertEquals(1, result.skippedQuestions)
        assertEquals(33, result.percentage)
    }

    @Test fun emptyPracticeHasZeroPercentage() {
        val result = CareerPracticeEngine.score(emptyList(), emptyList())
        assertEquals(0, result.percentage)
    }

    @Test fun rejectsDuplicateQuestionIds() {
        assertThrows(IllegalArgumentException::class.java) {
            CareerPracticeEngine.score(listOf(question("q1"), question("q1")), emptyList())
        }
    }

    @Test fun rejectsUnknownQuestionAndInvalidOption() {
        assertThrows(IllegalArgumentException::class.java) {
            CareerPracticeEngine.score(listOf(question("q1")), listOf(QuestionAttempt("other", 0)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CareerPracticeEngine.score(listOf(question("q1")), listOf(QuestionAttempt("q1", 8)))
        }
    }

    @Test fun verifiedPastQuestionRequiresExamIdentityAndProvenance() {
        assertFalse(question("q1").copy(examId = null).isWellFormed())
        assertFalse(question("q1").copy(sourceLabel = null).isWellFormed())
        assertFalse(question("q1").copy(examYear = null).isWellFormed())
    }

    @Test fun everyQuestionRequiresAnExplanation() {
        assertFalse(question("q1").copy(explanation = "  ").isWellFormed())
        assertTrue(question("q1").isWellFormed())
    }
}
