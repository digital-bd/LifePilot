package com.digitalbd.lifepilot.learning

import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Read-only Firestore implementation for the public learning catalogue.
 *
 * Every query includes the publication and language filters required by the
 * Firestore security rules and the canonical content schema.
 */
class FirestoreLearningContentDataSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : LearningContentDataSource {

    override suspend fun getCourses(request: ContentPageRequest): ContentPage<LearningCourse> =
        page("courses", request, emptyMap()) { document ->
            LearningCourse(
                id = document.id,
                title = document.requiredString("title"),
                level = enumValueOf(document.requiredString("level")),
                subject = document.requiredString("subject"),
                languageCode = document.requiredString("languageCode"),
                version = document.requiredInt("version")
            )
        }

    override suspend fun getLessons(
        courseId: String,
        request: ContentPageRequest
    ): ContentPage<LearningLesson> {
        require(courseId.isNotBlank()) { "Course ID is required." }
        return page("lessons", request, mapOf("courseId" to courseId)) { document ->
            LearningLesson(
                id = document.id,
                courseId = document.requiredString("courseId"),
                title = document.requiredString("title"),
                contentReference = document.requiredString("contentReference"),
                order = document.requiredInt("order"),
                languageCode = document.requiredString("languageCode"),
                version = document.requiredInt("version")
            )
        }
    }

    override suspend fun getTopics(request: ContentPageRequest): ContentPage<LearningTopic> =
        page("topics", request, emptyMap()) { document ->
            LearningTopic(
                id = document.id,
                subjectId = document.requiredString("subjectId"),
                parentTopicId = document.getString("parentTopicId"),
                title = document.requiredString("title"),
                order = document.requiredInt("order"),
                languageCode = document.requiredString("languageCode"),
                version = document.requiredInt("version")
            )
        }

    override suspend fun getExams(request: ContentPageRequest): ContentPage<CareerExam> =
        page("exams", request, emptyMap()) { document ->
            CareerExam(
                id = document.id,
                name = document.requiredString("name"),
                category = document.requiredString("category"),
                gradeRange = document.getString("gradeRange"),
                syllabusVersion = document.getString("syllabusVersion")
            )
        }

    override suspend fun getQuestions(
        topicId: String,
        request: ContentPageRequest
    ): ContentPage<CareerQuestion> {
        require(topicId.isNotBlank()) { "Topic ID is required." }
        return page(
            collection = "questions",
            request = request,
            filters = mapOf("topicId" to topicId, "reviewStatus" to listOf("APPROVED", "PUBLISHED"))
        ) { document ->
            val sourceType = enumValueOf<QuestionSourceType>(
                document.requiredString("sourceType")
            )
            val options = (document.get("options") as? List<*>)
                ?.map { it as? String ?: error("Question options must be strings.") }
                ?: error("Question options are missing.")
            CareerQuestion(
                id = document.id,
                topicId = document.requiredString("topicId"),
                examId = document.getString("examId"),
                sourceType = sourceType,
                sourceLabel = document.getString("sourceLabel"),
                examYear = document.getLong("examYear")?.toInt(),
                stem = document.requiredString("stem"),
                options = options,
                correctOptionIndex = document.requiredInt("correctOptionIndex"),
                explanation = document.requiredString("explanation"),
                languageCode = document.requiredString("languageCode"),
                difficulty = document.requiredInt("difficulty")
            ).also {
                require(it.isWellFormed()) { "Question document is invalid: ${document.id}" }
            }
        }
    }

    private suspend fun <T> page(
        collection: String,
        request: ContentPageRequest,
        filters: Map<String, Any>,
        mapper: (com.google.firebase.firestore.DocumentSnapshot) -> T
    ): ContentPage<T> {
        var query: Query = firestore.collection(collection)
            .whereEqualTo("publicationStatus", "PUBLISHED")
            .whereEqualTo("languageCode", request.languageCode)

        filters.forEach { (field, value) -> query = query.whereEqualTo(field, value) }
        request.updatedAfterVersion?.let {
            query = query.whereGreaterThan("version", it)
        }

        query = query.orderBy("version").orderBy(FieldPath.documentId())
        request.cursor?.let { encoded ->
            val cursor = CatalogueCursor.decode(encoded)
            query = query.startAfter(cursor.version, cursor.documentId)
        }

        val documents = query.limit((request.pageSize + 1).toLong()).get().await().documents
        val hasMore = documents.size > request.pageSize
        val pageDocuments = documents.take(request.pageSize)
        val items = pageDocuments.map(mapper)
        val nextCursor = if (hasMore) pageDocuments.lastOrNull()?.let {
            CatalogueCursor(it.getLong("version")?.toInt()
                ?: error("Catalogue version is missing: ${it.id}"), it.id).encode()
        } else null
        val contentVersion = pageDocuments.maxOfOrNull {
            it.getLong("version")?.toInt() ?: 0
        } ?: 0

        return ContentPage(
            items = items,
            nextCursor = nextCursor,
            contentVersion = contentVersion,
            hasMore = hasMore
        )
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.requiredString(field: String): String =
        getString(field)?.takeIf(String::isNotBlank)
            ?: error("Required field '$field' is missing: $id")

    private fun com.google.firebase.firestore.DocumentSnapshot.requiredInt(field: String): Int =
        getLong(field)?.takeIf { it >= Int.MIN_VALUE.toLong() && it <= Int.MAX_VALUE.toLong() }?.toInt()
            ?: error("Required integer field '$field' is missing: $id")
}

/** Stable cursor: version first, then document ID; IDs may themselves contain colons. */
internal data class CatalogueCursor(val version: Int, val documentId: String) {
    fun encode(): String {
        require(version >= 0 && documentId.isNotBlank())
        return "$version:$documentId"
    }

    companion object {
        fun decode(value: String): CatalogueCursor {
            val separator = value.indexOf(':')
            require(separator > 0 && separator < value.lastIndex) { "Invalid catalogue cursor." }
            val version = value.substring(0, separator).toIntOrNull()
                ?: throw IllegalArgumentException("Invalid catalogue cursor version.")
            val documentId = value.substring(separator + 1)
            require(version >= 0 && documentId.isNotBlank()) { "Invalid catalogue cursor." }
            return CatalogueCursor(version, documentId)
        }
    }
}
