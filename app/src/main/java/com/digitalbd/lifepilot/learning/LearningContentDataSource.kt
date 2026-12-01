package com.digitalbd.lifepilot.learning

/**
 * Backend-neutral paging contract. The Android app consumes published content
 * through an implementation supplied by the chosen secured content API.
 * No Firebase/Cloudflare credentials or content catalogue are embedded here.
 */
data class ContentPageRequest(
    val pageSize: Int = 20,
    val cursor: String? = null,
    val languageCode: String = "bn",
    val updatedAfterVersion: Int? = null
) {
    init {
        require(pageSize in 1..100) { "Page size must be between 1 and 100." }
        require(cursor == null || cursor.isNotBlank()) { "Cursor cannot be blank." }
        require(languageCode.isNotBlank()) { "Language code is required." }
        require(updatedAfterVersion == null || updatedAfterVersion >= 0) {
            "Content version cannot be negative."
        }
    }
}

data class ContentPage<T>(
    val items: List<T>,
    val nextCursor: String?,
    val contentVersion: Int,
    val hasMore: Boolean
) {
    init {
        require(contentVersion >= 0) { "Content version cannot be negative." }
        require(nextCursor == null || nextCursor.isNotBlank()) {
            "Next cursor cannot be blank."
        }
        require(hasMore == (nextCursor != null)) {
            "A next cursor must be present exactly when another page exists."
        }
    }
}

/** Read-only published content boundary; user progress is stored in Room separately. */
interface LearningContentDataSource {
    suspend fun getCourses(request: ContentPageRequest): ContentPage<LearningCourse>
    suspend fun getLessons(courseId: String, request: ContentPageRequest): ContentPage<LearningLesson>
    suspend fun getExams(request: ContentPageRequest): ContentPage<CareerExam>
    suspend fun getTopics(request: ContentPageRequest): ContentPage<LearningTopic>
    suspend fun getQuestions(topicId: String, request: ContentPageRequest): ContentPage<CareerQuestion>
}
