package com.digitalbd.lifepilot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.digitalbd.lifepilot.learning.StudyNoteEntity
import com.digitalbd.lifepilot.learning.ContentPage
import com.digitalbd.lifepilot.learning.ContentPageRequest
import com.digitalbd.lifepilot.learning.CareerExam
import com.digitalbd.lifepilot.learning.CareerQuestion
import com.digitalbd.lifepilot.learning.FirestoreLearningContentDataSource
import com.digitalbd.lifepilot.learning.LearningCourse
import com.digitalbd.lifepilot.learning.LearningLesson
import kotlinx.coroutines.launch

@Composable
internal fun LearningCareerContent(repository: LifePilotRepository) {
    val notes by repository.studyNotes.collectAsState(initial = emptyList())
    val bookmarks by repository.studyBookmarks.collectAsState(initial = emptyList())
    val progress by repository.lessonProgress.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val catalogue = remember { FirestoreLearningContentDataSource() }
    val noteSavedText = T("নোট সংরক্ষণ হয়েছে।", "Note saved.")
    val noteDeletedText = T("নোট মুছে ফেলা হয়েছে।", "Note deleted.")
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(T("শেখা ও ক্যারিয়ার প্রস্তুতি", "Learning & Career Preparation"),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(T("নিজের পড়াশোনা, নোট ও পরীক্ষার প্রস্তুতি এক জায়গায় গুছিয়ে রাখুন।",
                "Organize your learning, notes and exam preparation in one place."),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryTile(T("পাঠের অগ্রগতি", "Lessons"), progress.count { it.completed }.toString(), Modifier.weight(1f))
                SummaryTile(T("বুকমার্ক", "Bookmarks"), bookmarks.size.toString(), Modifier.weight(1f))
                SummaryTile(T("নিজের নোট", "My notes"), notes.size.toString(), Modifier.weight(1f))
            }
        }
        item { OnlineCatalogueSection(catalogue) }
        item { LearningAdminPanel() }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (editingId == null) T("নিজের পড়ার নোট", "Personal study note") else T("নোট সম্পাদনা", "Edit note"),
                        fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = noteTitle, onValueChange = { noteTitle = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(T("নোটের শিরোনাম", "Note title")) }
                    )
                    OutlinedTextField(
                        value = noteBody, onValueChange = { noteBody = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 3,
                        label = { Text(T("আপনার নোট লিখুন", "Write your note")) }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = noteTitle.isNotBlank() && noteBody.isNotBlank(),
                            onClick = {
                                val title = noteTitle.trim()
                                val body = noteBody.trim()
                                scope.launch {
                                    val id = editingId
                                    if (id == null) repository.saveStudyNote(StudyNoteEntity(contentId = "personal:${System.currentTimeMillis()}", title = title, body = body))
                                    else repository.updateStudyNote(StudyNoteEntity(id = id, contentId = notes.firstOrNull { it.id == id }?.contentId ?: "personal", title = title, body = body))
                                    noteTitle = ""; noteBody = ""; editingId = null
                                    message = noteSavedText
                                }
                            }
                        ) { Text(T("সংরক্ষণ", "Save")) }
                        if (editingId != null) OutlinedButton(onClick = { editingId = null; noteTitle = ""; noteBody = "" }) {
                            Text(T("বাতিল", "Cancel"))
                        }
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
        if (notes.isEmpty()) item {
            Text(T("এখনো কোনো নোট নেই। উপরের ঘরে প্রথম নোটটি লিখুন।", "No notes yet. Create your first note above."),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(notes, key = { it.id }) { note ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(note.title, fontWeight = FontWeight.SemiBold)
                    Text(note.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { editingId = note.id; noteTitle = note.title; noteBody = note.body; message = null }) {
                            Text(T("সম্পাদনা", "Edit"))
                        }
                        TextButton(onClick = { scope.launch { repository.deleteStudyNote(note); message = noteDeletedText } }) {
                            Text(T("মুছুন", "Delete"))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(10.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}


@Composable
private fun OnlineCatalogueSection(dataSource: FirestoreLearningContentDataSource) {
    val scope = rememberCoroutineScope()
    var courses by remember { mutableStateOf<ContentPage<LearningCourse>?>(null) }
    var exams by remember { mutableStateOf<ContentPage<CareerExam>?>(null) }
    var topics by remember { mutableStateOf<ContentPage<com.digitalbd.lifepilot.learning.LearningTopic>?>(null) }
    var lessons by remember { mutableStateOf<ContentPage<LearningLesson>?>(null) }
    var questions by remember { mutableStateOf<ContentPage<CareerQuestion>?>(null) }
    var courseLoading by remember { mutableStateOf(false) }
    var examLoading by remember { mutableStateOf(false) }
    var topicLoading by remember { mutableStateOf(false) }
    var lessonLoading by remember { mutableStateOf(false) }
    var questionLoading by remember { mutableStateOf(false) }
    var courseError by remember { mutableStateOf<String?>(null) }
    var examError by remember { mutableStateOf<String?>(null) }
    var topicError by remember { mutableStateOf<String?>(null) }
    var lessonError by remember { mutableStateOf<String?>(null) }
    var questionError by remember { mutableStateOf<String?>(null) }
    var selectedCourseId by remember { mutableStateOf<String?>(null) }
    var selectedTopicId by remember { mutableStateOf<String?>(null) }
    // Request generations prevent stale network responses replacing a newer selection.
    var lessonRequestId by remember { mutableStateOf(0) }
    var questionRequestId by remember { mutableStateOf(0) }

    fun loadCourses(reset: Boolean = false) {
        if (courseLoading) return
        courseLoading = true; courseError = null
        scope.launch {
            try {
                val previous = if (reset) null else courses
                val page = dataSource.getCourses(ContentPageRequest(cursor = previous?.nextCursor))
                courses = if (previous == null) page else previous.copy(items = previous.items + page.items, nextCursor = page.nextCursor, contentVersion = maxOf(previous.contentVersion, page.contentVersion), hasMore = page.hasMore)
            } catch (error: Exception) { courseError = error.message ?: "Unable to load courses." }
            finally { courseLoading = false }
        }
    }
    fun loadTopics(reset: Boolean = false) {
        if (topicLoading) return
        topicLoading = true; topicError = null
        scope.launch {
            try {
                val previous = if (reset) null else topics
                val page = dataSource.getTopics(ContentPageRequest(cursor = previous?.nextCursor))
                topics = if (previous == null) page else previous.copy(items = previous.items + page.items, nextCursor = page.nextCursor, contentVersion = maxOf(previous.contentVersion, page.contentVersion), hasMore = page.hasMore)
            } catch (error: Exception) { topicError = error.message ?: "Unable to load topics." }
            finally { topicLoading = false }
        }
    }
    fun loadExams(reset: Boolean = false) {
        if (examLoading) return
        examLoading = true; examError = null
        scope.launch {
            try {
                val previous = if (reset) null else exams
                val page = dataSource.getExams(ContentPageRequest(cursor = previous?.nextCursor))
                exams = if (previous == null) page else previous.copy(items = previous.items + page.items, nextCursor = page.nextCursor, contentVersion = maxOf(previous.contentVersion, page.contentVersion), hasMore = page.hasMore)
            } catch (error: Exception) { examError = error.message ?: "Unable to load exams." }
            finally { examLoading = false }
        }
    }
    fun loadLessons(courseId: String, reset: Boolean = true) {
        if (lessonLoading && !reset) return
        val requestId = lessonRequestId + 1
        lessonRequestId = requestId
        lessonLoading = true
        lessonError = null
        scope.launch {
            try {
                val previous = if (reset) null else lessons
                val page = dataSource.getLessons(courseId, ContentPageRequest(cursor = previous?.nextCursor))
                if (requestId == lessonRequestId && selectedCourseId == courseId) {
                    lessons = if (previous == null) page else previous.copy(items = previous.items + page.items, nextCursor = page.nextCursor, contentVersion = maxOf(previous.contentVersion, page.contentVersion), hasMore = page.hasMore)
                }
            } catch (error: Exception) {
                if (requestId == lessonRequestId) lessonError = error.message ?: "Unable to load lessons."
            } finally {
                if (requestId == lessonRequestId) lessonLoading = false
            }
        }
    }
    fun loadQuestions(reset: Boolean = true) {
        val topicId = selectedTopicId?.takeIf(String::isNotBlank) ?: return
        if (questionLoading && !reset) return
        val requestId = questionRequestId + 1
        questionRequestId = requestId
        questionLoading = true
        questionError = null
        scope.launch {
            try {
                val previous = if (reset) null else questions
                val page = dataSource.getQuestions(topicId, ContentPageRequest(cursor = previous?.nextCursor))
                if (requestId == questionRequestId && selectedTopicId == topicId) {
                    questions = if (previous == null) page else previous.copy(items = previous.items + page.items, nextCursor = page.nextCursor, contentVersion = maxOf(previous.contentVersion, page.contentVersion), hasMore = page.hasMore)
                }
            } catch (error: Exception) {
                if (requestId == questionRequestId) questionError = error.message ?: "Unable to load questions."
            } finally {
                if (requestId == questionRequestId) questionLoading = false
            }
        }
    }
    LaunchedEffect(Unit) { loadCourses(); loadExams(); loadTopics() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Learning Center", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Text(T("প্রকাশিত অনলাইন কোর্স", "Published online courses"), fontWeight = FontWeight.Medium)
        when {
            courseLoading && courses == null -> Text(T("কোর্স লোড হচ্ছে…", "Loading courses…"))
            courseError != null -> Column {
                Text(T("কোর্স লোড করা যায়নি: ", "Could not load courses: ") + courseError!!, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { loadCourses(reset = true) }) { Text(T("আবার চেষ্টা করুন", "Retry")) }
            }
            courses?.items.isNullOrEmpty() -> Text(T("এখনো কোনো প্রকাশিত কোর্স নেই।", "No published courses are available yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        courses?.items?.forEach { course ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(course.title, fontWeight = FontWeight.SemiBold)
                    Text("\${course.subject} · \${course.level}", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { selectedCourseId = course.id; lessons = null; lessonError = null; loadLessons(course.id, reset = true) }) { Text(T("অধ্যায় দেখুন", "View lessons")) }
                }
            }
        }
        if (courses?.hasMore == true) OutlinedButton(onClick = { loadCourses() }, enabled = !courseLoading) { Text(T("আরও কোর্স", "More courses")) }

        selectedCourseId?.let { courseId ->
            Text(T("কোর্সের অধ্যায়", "Course lessons"), fontWeight = FontWeight.Medium)
            when {
                lessonLoading && lessons == null -> Text(T("অধ্যায় লোড হচ্ছে…", "Loading lessons…"))
                lessonError != null -> Column {
                    Text(T("অধ্যায় লোড করা যায়নি: ", "Could not load lessons: ") + lessonError!!, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { loadLessons(courseId) }) { Text(T("আবার চেষ্টা করুন", "Retry")) }
                }
                lessons?.items.isNullOrEmpty() -> Text(T("এই কোর্সে এখনো প্রকাশিত অধ্যায় নেই।", "No published lessons for this course yet."))
            }
            lessons?.items?.forEach { lesson -> Text("\${lesson.order}. \${lesson.title}") }
            if (lessons?.hasMore == true) OutlinedButton(onClick = { loadLessons(courseId, reset = false) }, enabled = !lessonLoading) { Text(T("আরও অধ্যায়", "More lessons")) }
        }

        Text(T("ক্যারিয়ার ও চাকরির পরীক্ষা", "Career and job exams"), fontWeight = FontWeight.Medium)
        when {
            examLoading && exams == null -> Text(T("পরীক্ষার তালিকা লোড হচ্ছে…", "Loading exam catalogue…"))
            examError != null -> Column {
                Text(T("পরীক্ষার তালিকা লোড করা যায়নি: ", "Could not load exams: ") + examError!!, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { loadExams(reset = true) }) { Text(T("আবার চেষ্টা করুন", "Retry")) }
            }
            exams?.items.isNullOrEmpty() -> Text(T("এখনো কোনো প্রকাশিত পরীক্ষার তালিকা নেই।", "No published exams are available yet."))
        }
        exams?.items?.forEach { exam -> Text("\${exam.name} · \${exam.category}") }
        if (exams?.hasMore == true) OutlinedButton(onClick = { loadExams() }, enabled = !examLoading) { Text(T("আরও পরীক্ষা", "More exams")) }

        Text(T("প্রশ্ন অনুশীলন", "Question practice"), fontWeight = FontWeight.Medium)
        when {
            topicLoading && topics == null -> Text(T("বিষয়/টপিক লোড হচ্ছে…", "Loading subjects and topics…"))
            topicError != null -> Column {
                Text(T("টপিক লোড করা যায়নি: ", "Could not load topics: ") + topicError!!, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { loadTopics(reset = true) }) { Text(T("আবার চেষ্টা করুন", "Retry")) }
            }
            topics?.items.isNullOrEmpty() -> Text(T("এখনো কোনো প্রকাশিত টপিক নেই।", "No published topics are available yet."))
        }
        topics?.items?.forEach { topic ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(topic.title, modifier = Modifier.weight(1f))
                if (selectedTopicId == topic.id) {
                    Text(T("নির্বাচিত", "Selected"), color = MaterialTheme.colorScheme.primary)
                } else {
                    TextButton(onClick = { selectedTopicId = topic.id; questionRequestId += 1; questionLoading = false; questions = null; questionError = null }) {
                        Text(T("নির্বাচন", "Select"))
                    }
                }
            }
        }
        if (topics?.hasMore == true) OutlinedButton(onClick = { loadTopics() }, enabled = !topicLoading) { Text(T("আরও টপিক", "More topics")) }
        Button(onClick = { questions = null; loadQuestions() }, enabled = selectedTopicId != null && !questionLoading) { Text(if (questionLoading) T("প্রশ্ন লোড হচ্ছে…", "Loading questions…") else T("প্রশ্ন লোড করুন", "Load questions")) }
        when {
            questionError != null -> Column {
                Text(T("প্রশ্ন লোড করা যায়নি: ", "Could not load questions: ") + questionError!!, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { loadQuestions() }) { Text(T("আবার চেষ্টা করুন", "Retry")) }
            }
            questions != null && questions!!.items.isEmpty() -> Text(T("এই টপিকে কোনো প্রকাশিত প্রশ্ন নেই।", "No published questions for this topic."))
        }
        questions?.items?.forEachIndexed { index, question ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("\${index + 1}. \${question.stem}", fontWeight = FontWeight.Medium)
                    question.options.forEachIndexed { optionIndex, option -> Text("\${optionIndex + 1}. $option") }
                    Text(T("উৎস: ", "Source: ") + (question.sourceLabel ?: question.sourceType.name), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (questions?.hasMore == true) OutlinedButton(onClick = { loadQuestions(reset = false) }, enabled = !questionLoading) { Text(T("আরও প্রশ্ন", "More questions")) }
    }
}
