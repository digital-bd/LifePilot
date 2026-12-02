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
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

private const val LEARNING_ADMIN_EMAIL = "replace-with-admin-email@example.com"
private val adminCollections = listOf("courses", "lessons", "exams", "subjects", "topics", "questions", "content_assets")

@Composable
internal fun LearningAdminPanel() {
    val scope = rememberCoroutineScope()
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    var authorized by remember { mutableStateOf<Boolean?>(null) }
    var selectedCollection by remember { mutableStateOf("courses") }
    var records by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var recordId by remember { mutableStateOf("") }
    var jsonText by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Map<String, Any?>?>(null) }

    fun loadRecords() {
        busy = true
        message = null
        scope.launch {
            try {
                val snapshot = db.collection(selectedCollection)
                    .orderBy("version")
                    .limit(100)
                    .get().await()
                records = snapshot.documents.map { document ->
                    (document.data ?: emptyMap()).toMutableMap().also { it["id"] = document.id }
                }
                message = "তালিকা হালনাগাদ হয়েছে।"
            } catch (e: Exception) {
                message = "তালিকা আনা যায়নি: ${e.localizedMessage ?: "অজানা সমস্যা"}"
            } finally { busy = false }
        }
    }

    suspend fun writeAudit(action: String, id: String, version: Any? = null) {
        val user = auth.currentUser ?: error("সাইন ইন প্রয়োজন।")
        db.collection("admin_audit_logs").add(
            mapOf(
                "actorUid" to user.uid,
                "actorEmail" to user.email,
                "action" to action,
                "collection" to selectedCollection,
                "documentId" to id,
                "timestamp" to FieldValue.serverTimestamp(),
                "newVersion" to version
            )
        ).await()
    }

    LaunchedEffect(Unit) {
        authorized = try {
            val user = auth.currentUser
            user != null && user.isEmailVerified &&
                user.email.equals(LEARNING_ADMIN_EMAIL, ignoreCase = true)
        } catch (_: Exception) { false }
    }

    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Admin Panel", style = MaterialTheme.typography.titleLarge)
        when (authorized) {
            null -> Text("অ্যাডমিন অনুমতি যাচাই হচ্ছে…")
            false -> Text("এই অ্যাকাউন্টে অ্যাডমিন অনুমতি নেই।")
            true -> {
                Text("ফ্রি Firebase Firestore দিয়ে কনটেন্ট পরিচালনা করুন। স্থায়ী মুছে ফেলার আগে আর্কাইভ করুন।")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        selectedCollection = adminCollections[(adminCollections.indexOf(selectedCollection) + 1) % adminCollections.size]
                        records = emptyList()
                        loadRecords()
                    }) { Text("বিভাগ: $selectedCollection") }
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
                            message = "JSON সঠিক নয়: ${e.localizedMessage}"; null
                        }
                        if (parsed != null) scope.launch {
                            busy = true
                            try {
                                val id = recordId.trim()
                                require(!id.contains("/")) { "ডকুমেন্ট ID-তে / ব্যবহার করা যাবে না।" }
                                validateAdminContent(selectedCollection, parsed)
                                val ref = db.collection(selectedCollection).document(id)
                                val before = ref.get().await()
                                val now = System.currentTimeMillis()
                                val content = parsed.toMutableMap().apply {
                                    put("updatedAt", FieldValue.serverTimestamp())
                                    if (!before.exists()) {
                                        put("createdAt", FieldValue.serverTimestamp())
                                        put("createdBy", auth.currentUser?.uid.orEmpty())
                                    }
                                    put("updatedBy", auth.currentUser?.uid.orEmpty())
                                    if (get("publicationStatus") == "PUBLISHED") put("publishedAt", FieldValue.serverTimestamp())
                                }
                                ref.set(content).await()
                                writeAudit(if (before.exists()) "UPDATE" else "CREATE", id, content["version"])
                                message = "কনটেন্ট সংরক্ষণ হয়েছে।"
                                recordId = ""
                                jsonText = ""
                                loadRecords()
                            } catch (e: Exception) {
                                message = "সংরক্ষণ ব্যর্থ: ${e.localizedMessage ?: "অনুমতি বা ডেটা যাচাই করুন"}"
                            } finally { busy = false }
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
                                Text("ID: $id · Status: ${item["publicationStatus"] ?: "—"} · ${if (item["contentOrigin"] == "DEMO") "ডেমো কনটেন্ট" else "মূল কনটেন্ট"}")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        recordId = id
                                        jsonText = JSONObject(item.filterKeys { it !in setOf("id", "createdAt", "updatedAt", "publishedAt", "archivedAt", "createdBy", "updatedBy") }).toString(2)
                                    }) { Text("সম্পাদনা") }
                                    TextButton(onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                db.collection(selectedCollection).document(id).update(
                                                    mapOf("publicationStatus" to "ARCHIVED", "archivedAt" to FieldValue.serverTimestamp(), "updatedBy" to auth.currentUser?.uid.orEmpty())
                                                ).await()
                                                writeAudit("ARCHIVE", id, item["version"])
                                                message = "রেকর্ড আর্কাইভ হয়েছে।"
                                                loadRecords()
                                            } catch (e: Exception) { message = "আর্কাইভ ব্যর্থ: ${e.localizedMessage}" }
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
                            db.collection(selectedCollection).document(id).delete().await()
                            writeAudit("DELETE", id, item["version"])
                            message = "রেকর্ড মুছে ফেলা হয়েছে।"
                            loadRecords()
                        } catch (e: Exception) { message = "মুছে ফেলা ব্যর্থ: ${e.localizedMessage}" }
                        finally { busy = false }
                    }
                }) { Text("হ্যাঁ, মুছুন", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("বাতিল") } }
        )
    }
}

private fun validateAdminContent(collection: String, data: Map<String, Any?>) {
    require(data["languageCode"] in listOf("bn", "en")) { "languageCode bn অথবা en হতে হবে।" }
    require(data["publicationStatus"] in listOf("DRAFT", "NEEDS_REVIEW", "APPROVED", "PUBLISHED", "REJECTED", "ARCHIVED")) { "publicationStatus সঠিক নয়।" }
    require(data["contentOrigin"] in listOf("DEMO", "EDITORIAL", "VERIFIED_SOURCE")) { "contentOrigin সঠিক নয়।" }
    require((data["version"] as? Number)?.toInt()?.let { it >= 1 } == true) { "version কমপক্ষে ১ হতে হবে।" }
    if (collection == "questions") {
        val options = data["options"] as? List<*> ?: error("প্রশ্নের options দিতে হবে।")
        val answer = (data["correctOptionIndex"] as? Number)?.toInt() ?: error("সঠিক উত্তর নির্বাচন করুন।")
        require(options.size >= 2 && answer in options.indices) { "প্রশ্নের অপশন বা সঠিক উত্তর সঠিক নয়।" }
        require(data["sourceType"] in listOf("VERIFIED_PAST_QUESTION", "EDITORIAL_PRACTICE", "AI_GENERATED")) { "প্রশ্নের উৎস সঠিক নয়।" }
        require(!(data["contentOrigin"] == "DEMO" && data["sourceType"] == "VERIFIED_PAST_QUESTION")) { "ডেমো প্রশ্নকে বিগত বছরের প্রশ্ন বলা যাবে না।" }
        if (data["publicationStatus"] == "PUBLISHED") {
            require(data["reviewStatus"] in listOf("APPROVED", "PUBLISHED")) { "প্রকাশের আগে সম্পাদকীয় অনুমোদন প্রয়োজন।" }
        }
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
            is JSONArray -> value.toList()
            else -> value
        }
    }
    return result
}

private fun JSONArray.toList(): List<Any?> =
    (0 until length()).map { index ->
        when (val value = get(index)) {
            JSONObject.NULL -> null
            is JSONObject -> value.toMap()
            is JSONArray -> value.toList()
            else -> value
        }
    }
