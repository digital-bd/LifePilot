package com.digitalbd.lifepilot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

private val adminCollections = listOf("courses", "lessons", "exams", "subjects", "topics", "questions", "content_assets")

@Composable
internal fun LearningAdminPanel() {
    val scope = rememberCoroutineScope()
    var authorized by remember { mutableStateOf<Boolean?>(null) }
    var selectedCollection by remember { mutableStateOf("courses") }
    var records by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var recordId by remember { mutableStateOf("") }
    var jsonText by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Map<String, Any?>?>(null) }
    val functions = remember { FirebaseFunctions.getInstance() }

    fun loadRecords() {
        if (busy) return
        busy = true; message = null
        scope.launch {
            try {
                val result = functions.getHttpsCallable("adminListContent")
                    .call(mapOf("collection" to selectedCollection)).await()
                val data = result.data as? Map<*, *> ?: emptyMap<Any, Any>()
                records = (data["items"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
                message = "তালিকা হালনাগাদ হয়েছে।"
            } catch (e: Exception) {
                message = "তালিকা আনা যায়নি: ${e.message ?: "অজানা সমস্যা"}"
            } finally { busy = false }
        }
    }

    LaunchedEffect(Unit) {
        authorized = try {
            val user = FirebaseAuth.getInstance().currentUser
            user != null && user.getIdToken(true).await().claims["admin"] == true
        } catch (_: Exception) { false }
    }

    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Admin Panel", style = MaterialTheme.typography.titleLarge)
        when (authorized) {
            null -> Text("অ্যাডমিন অনুমতি যাচাই হচ্ছে…")
            false -> Text("এই অংশটি শুধু অনুমোদিত অ্যাডমিনের জন্য।", color = MaterialTheme.colorScheme.error)
            true -> {
                Text("কনটেন্ট বিভাগ নির্বাচন করুন। প্রকাশিত কনটেন্ট সম্পাদনায় সতর্ক থাকুন; স্থায়ী মুছে ফেলার আগে আর্কাইভ করুন।")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { selectedCollection = adminCollections[(adminCollections.indexOf(selectedCollection) + 1) % adminCollections.size]; records = emptyList(); loadRecords() }) {
                        Text("বিভাগ: $selectedCollection")
                    }
                    Button(onClick = { loadRecords() }, enabled = !busy) { Text(if (busy) "লোড হচ্ছে…" else "তালিকা দেখুন") }
                }
                OutlinedTextField(value = recordId, onValueChange = { recordId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("ডকুমেন্ট ID") }, singleLine = true)
                OutlinedTextField(
                    value = jsonText, onValueChange = { jsonText = it }, modifier = Modifier.fillMaxWidth(),
                    minLines = 8, label = { Text("কনটেন্ট JSON") },
                    supportingText = { Text("প্রয়োজনীয় ফিল্ডসহ JSON দিন। নতুন কনটেন্টের জন্য নতুন ID ব্যবহার করুন।") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy && recordId.isNotBlank() && jsonText.isNotBlank(), onClick = {
                        val parsed = try { JSONObject(jsonText).toMap() } catch (e: Exception) {
                            message = "JSON সঠিক নয়: ${e.message}"; null
                        }
                        if (parsed != null) scope.launch {
                            busy = true
                            try {
                                functions.getHttpsCallable("adminSaveContent").call(
                                    mapOf("collection" to selectedCollection, "id" to recordId.trim(), "content" to parsed)
                                ).await()
                                message = "কনটেন্ট সংরক্ষণ হয়েছে।"
                                loadRecords()
                            } catch (e: Exception) { message = "সংরক্ষণ ব্যর্থ: ${e.message}" }
                            finally { busy = false }
                        }
                    }) { Text("সংরক্ষণ") }
                    OutlinedButton(onClick = { recordId = ""; jsonText = "" }) { Text("ফর্ম খালি করুন") }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Text("রেকর্ডসমূহ (${records.size})", style = MaterialTheme.typography.titleMedium)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(records, key = { it["id"]?.toString() ?: it.hashCode().toString() }) { item ->
                        val id = item["id"]?.toString().orEmpty()
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item["title"]?.toString() ?: item["name"]?.toString() ?: item["stem"]?.toString() ?: id, style = MaterialTheme.typography.titleSmall)
                                Text("ID: $id · Status: ${item["publicationStatus"] ?: "—"}")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        recordId = id
                                        jsonText = JSONObject(item.filterKeys { it != "id" }).toString(2)
                                    }) { Text("সম্পাদনা") }
                                    TextButton(onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                functions.getHttpsCallable("adminArchiveOrDeleteContent").call(mapOf("collection" to selectedCollection, "id" to id, "action" to "ARCHIVE")).await()
                                                message = "রেকর্ড আর্কাইভ হয়েছে।"; loadRecords()
                                            } catch (e: Exception) { message = "আর্কাইভ ব্যর্থ: ${e.message}" }
                                            finally { busy = false }
                                        }
                                    }) { Text("আর্কাইভ") }
                                    TextButton(onClick = { confirmDelete = item }) { Text("স্থায়ী মুছুন", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    confirmDelete?.let { item ->
        val id = item["id"]?.toString().orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("স্থায়ীভাবে মুছবেন?") },
            text = { Text("এই কাজ ফিরিয়ে আনা যাবে না। প্রথমে আর্কাইভ করাই নিরাপদ।") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    scope.launch {
                        busy = true
                        try {
                            functions.getHttpsCallable("adminArchiveOrDeleteContent").call(
                                mapOf("collection" to selectedCollection, "id" to id, "action" to "DELETE", "confirmId" to id)
                            ).await()
                            message = "রেকর্ড মুছে ফেলা হয়েছে।"; loadRecords()
                        } catch (e: Exception) { message = "মুছে ফেলা ব্যর্থ: ${e.message}" }
                        finally { busy = false }
                    }
                }) { Text("হ্যাঁ, মুছুন", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("বাতিল") } }
        )
    }
}

private fun JSONObject.toMap(): Map<String, Any?> {
    val result = mutableMapOf<String, Any?>()
    val keys = keys()
    while (keys.hasNext()) {
        val key = keys.next()
        val value = get(key)
        result[key] = when (value) {
            JSONObject.NULL -> null
            is JSONObject -> value.toMap()
            else -> value
        }
    }
    return result
}
