package com.digitalbd.lifepilot.learning

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionEditorialRecordTest {
    private fun question(sourceType: QuestionSourceType) = CareerQuestion(
        id = "q-1",
        topicId = "bangla-grammar",
        examId = "grade-10-20",
        sourceType = sourceType,
        sourceLabel = if (sourceType == QuestionSourceType.VERIFIED_PAST_QUESTION) "Official paper" else null,
        examYear = if (sourceType == QuestionSourceType.VERIFIED_PAST_QUESTION) 2024 else null,
        stem = "নিচের কোনটি শুদ্ধ বানান?",
        options = listOf("পৃথিবী", "পৃথিবি", "পৃ্থিবী", "পৃথীবি"),
        correctOptionIndex = 0,
        explanation = "প্রমিত বানান: পৃথিবী।",
        languageCode = "bn",
        difficulty = 1
    )

    private val source = QuestionSourceReference(
        title = "Official syllabus / source page",
        url = "https://example.gov.bd/reference",
        sourceType = "government",
        accessedAtEpochMillis = 1_800_000_000_000
    )

    @Test fun aiAssistedQuestionCannotBePublishedWithoutHumanReview() {
        val record = QuestionEditorialRecord(
            question = question(QuestionSourceType.AI_GENERATED),
            provenance = QuestionProvenance.AI_ASSISTED_PRACTICE,
            sourceReferences = listOf(source),
            createdByUid = "editor-1",
            createdAtEpochMillis = 1_800_000_000_000,
            reviewStatus = ContentReviewStatus.NEEDS_REVIEW
        )
        assertFalse(record.isPublishable())
        assertTrue(record.publicationBlockers().any { it.contains("human reviewer") })
    }

    @Test fun approvedAiAssistedQuestionWithSourceAndAuditCanBePublished() {
        val record = QuestionEditorialRecord(
            question = question(QuestionSourceType.AI_GENERATED),
            provenance = QuestionProvenance.AI_ASSISTED_PRACTICE,
            sourceReferences = listOf(source),
            createdByUid = "editor-1",
            createdAtEpochMillis = 1_800_000_000_000,
            reviewStatus = ContentReviewStatus.APPROVED,
            reviewAudit = QuestionReviewAudit("reviewer-1", 1_800_000_000_100)
        )
        assertTrue(record.isPublishable())
    }

    @Test fun officialPastQuestionRequiresMatchingProvenanceAndSource() {
        val record = QuestionEditorialRecord(
            question = question(QuestionSourceType.VERIFIED_PAST_QUESTION),
            provenance = QuestionProvenance.VERIFIED_OFFICIAL_PAST_QUESTION,
            sourceReferences = listOf(source),
            createdByUid = "editor-1",
            createdAtEpochMillis = 1_800_000_000_000,
            reviewStatus = ContentReviewStatus.APPROVED,
            reviewAudit = QuestionReviewAudit("reviewer-1", 1_800_000_000_100)
        )
        assertTrue(record.isPublishable())
    }

    @Test fun publishedRecordRequiresPublicationTimestamp() {
        val record = QuestionEditorialRecord(
            question = question(QuestionSourceType.AI_GENERATED),
            provenance = QuestionProvenance.AI_ASSISTED_PRACTICE,
            sourceReferences = listOf(source),
            createdByUid = "editor-1",
            createdAtEpochMillis = 1_800_000_000_000,
            reviewStatus = ContentReviewStatus.PUBLISHED,
            reviewAudit = QuestionReviewAudit("reviewer-1", 1_800_000_000_100)
        )
        assertFalse(record.isPublishable())
    }
}
