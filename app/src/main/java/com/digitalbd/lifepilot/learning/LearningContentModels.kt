package com.digitalbd.lifepilot.learning

/** Backend-owned learning and career content contracts; no catalogue is bundled in the APK. */
enum class LearningLevel { SCHOOL, COLLEGE, UNIVERSITY, HONOURS_MASTERS, GENERAL }
enum class StudyMode { BEGINNER, ACADEMIC, EXAM_PREPARATION }
enum class QuestionSourceType { VERIFIED_PAST_QUESTION, EDITORIAL_PRACTICE, AI_GENERATED }

data class LearningCourse(val id: String, val title: String, val level: LearningLevel, val subject: String, val languageCode: String, val version: Int)
data class LearningLesson(val id: String, val courseId: String, val title: String, val contentReference: String, val order: Int, val languageCode: String, val version: Int)
data class LearningTopic(val id: String, val subjectId: String, val parentTopicId: String?, val title: String, val order: Int, val languageCode: String, val version: Int)
data class CareerExam(val id: String, val name: String, val category: String, val gradeRange: String? = null, val syllabusVersion: String? = null)

data class CareerQuestion(
    val id: String,
    val topicId: String,
    val examId: String?,
    val sourceType: QuestionSourceType,
    val sourceLabel: String?,
    val examYear: Int?,
    val stem: String,
    val options: List<String>,
    /** Zero-based index into options. */
    val correctOptionIndex: Int,
    val explanation: String,
    val languageCode: String,
    val difficulty: Int
) {
    fun isWellFormed(): Boolean =
        id.isNotBlank() && topicId.isNotBlank() && stem.isNotBlank() &&
            options.size >= 2 && options.all(String::isNotBlank) &&
            correctOptionIndex in options.indices && explanation.isNotBlank() &&
            languageCode.isNotBlank() && difficulty in 1..5 &&
            (sourceType != QuestionSourceType.VERIFIED_PAST_QUESTION ||
                (!examId.isNullOrBlank() && !sourceLabel.isNullOrBlank() &&
                    examYear != null && examYear > 0))
}

data class QuestionAttempt(val questionId: String, /** Null means skipped. */ val selectedOptionIndex: Int?)

data class PracticeResult(
    val totalQuestions: Int,
    val answeredQuestions: Int,
    val correctAnswers: Int,
    val incorrectAnswers: Int,
    val skippedQuestions: Int
) {
    val percentage: Int get() = if (totalQuestions == 0) 0 else (correctAnswers * 100) / totalQuestions
}
