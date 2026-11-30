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
import kotlinx.coroutines.launch

@Composable
internal fun LearningCareerContent(repository: LifePilotRepository) {
    val notes by repository.studyNotes.collectAsState(initial = emptyList())
    val bookmarks by repository.studyBookmarks.collectAsState(initial = emptyList())
    val progress by repository.lessonProgress.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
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
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(T("Learning Center", "Learning Center"), fontWeight = FontWeight.SemiBold)
                    Text(T("অনলাইন কোর্স ও অধ্যায়ের তালিকা সংযোগের প্রস্তুতি চলছে। কনটেন্ট সার্ভার যুক্ত না হওয়া পর্যন্ত এখানে কোনো নমুনা প্রশ্ন বা ভুয়া কোর্স দেখানো হবে না।",
                        "The online course and lesson catalogue is being prepared. No sample questions or fake courses are shown before the content service is connected."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(T("পাঠের ধরন: প্রাথমিক • একাডেমিক • পরীক্ষাভিত্তিক",
                        "Study modes: Beginner • Academic • Exam Preparation"),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(T("Career & Job Preparation", "Career & Job Preparation"), fontWeight = FontWeight.SemiBold)
                    Text(T("BCS, ব্যাংক, প্রাথমিক শিক্ষক, NTRCA এবং ১০ম–২০তম গ্রেডের চাকরির সিলেবাস ও যাচাইকৃত প্রশ্নব্যাংক যুক্ত করার পর্ব পরবর্তী।",
                        "Exam catalogues and verified question banks for BCS, banks, primary teaching, NTRCA and grades 10–20 will be connected in the next stage."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(T("প্রশ্নের উৎস আলাদা করে দেখানো হবে—বিগত পরীক্ষার প্রশ্ন, সম্পাদিত অনুশীলনী ও AI-তৈরি প্রশ্ন।",
                        "Question provenance will be explicit: verified past papers, editorial practice and AI-generated items."),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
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
