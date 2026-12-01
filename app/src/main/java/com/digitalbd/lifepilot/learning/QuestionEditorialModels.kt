package com.digitalbd.lifepilot.learning

/**
 * Editorial metadata for Firestore question documents.
 *
 * This is a client-side data contract only. Firestore security rules and a trusted
 * publisher must enforce who may change reviewStatus or publish content.
 */
enum class ContentReviewStatus {
    DRAFT,
    NEEDS_REVIEW,
    APPROVED,
    PUBLISHED,
    REJECTED,
    ARCHIVED
}

enum class QuestionProvenance {
    VERIFIED_OFFICIAL_PAST_QUESTION,
    EDITORIAL_PRACTICE,
    AI_ASSISTED_PRACTICE
}

data class QuestionSourceReference(
    val title: String,
    val url: String,
    val sourceType: String,
    val accessedAtEpochMillis: Long
) {
    fun isValid(): Boolean =
        title.isNotBlank() &&
            url.startsWith("https://") &&
            sourceType.isNotBlank() &&
            accessedAtEpochMillis > 0
}

data class QuestionReviewAudit(
    val reviewerUid: String,
    val reviewedAtEpochMillis: Long,
    val decisionNote: String? = null
) {
    fun isValid(): Boolean =
        reviewerUid.isNotBlank() && reviewedAtEpochMillis > 0
}

data class QuestionEditorialRecord(
    val question: CareerQuestion,
    val provenance: QuestionProvenance,
    val sourceReferences: List<QuestionSourceReference> = emptyList(),
    val createdByUid: String,
    val createdAtEpochMillis: Long,
    val reviewStatus: ContentReviewStatus = ContentReviewStatus.DRAFT,
    val reviewAudit: QuestionReviewAudit? = null,
    val publishedAtEpochMillis: Long? = null,
    val version: Int = 1
) {
    /**
     * Returns human-readable blockers before a record may become public.
     * A valid source link alone never substitutes for human review.
     */
    fun publicationBlockers(): List<String> = buildList {
        if (!question.isWellFormed()) add("Question content is incomplete or invalid.")
        if (createdByUid.isBlank() || createdAtEpochMillis <= 0) add("Creator and creation timestamp are required.")
        if (version < 1) add("Content version must be at least 1.")
        if (reviewStatus != ContentReviewStatus.APPROVED && reviewStatus != ContentReviewStatus.PUBLISHED) {
            add("A human reviewer must approve the question before publication.")
        }
        if (reviewAudit?.isValid() != true) add("A valid human review audit is required.")
        if (provenance != QuestionProvenance.EDITORIAL_PRACTICE && sourceReferences.isEmpty()) {
            add("Source references are required for past-paper and AI-assisted questions.")
        }
        if (sourceReferences.any { !it.isValid() }) add("One or more source references are invalid.")
        if (provenance == QuestionProvenance.VERIFIED_OFFICIAL_PAST_QUESTION &&
            question.sourceType != QuestionSourceType.VERIFIED_PAST_QUESTION
        ) {
            add("Past-paper provenance does not match the question source type.")
        }
        if (provenance == QuestionProvenance.AI_ASSISTED_PRACTICE &&
            question.sourceType != QuestionSourceType.AI_GENERATED
        ) {
            add("AI-assisted provenance does not match the question source type.")
        }
        if (reviewStatus == ContentReviewStatus.PUBLISHED &&
            (publishedAtEpochMillis == null || publishedAtEpochMillis <= 0)
        ) {
            add("Published content requires a publication timestamp.")
        }
    }

    fun isPublishable(): Boolean = publicationBlockers().isEmpty()
}
