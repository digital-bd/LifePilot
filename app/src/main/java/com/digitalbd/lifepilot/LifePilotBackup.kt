package com.digitalbd.lifepilot

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Shared JSON serialization and validated restore for local and cloud backups. */
object LifePilotBackup {
    private val tables = listOf(
        "tasks", "goals", "planner_items", "habits", "habit_logs",
        "journal_entries", "focus_sessions", "user_profile", "milestones",
        "routines", "routine_logs", "reminders", "daily_reviews", "app_settings",
        "lesson_progress", "study_bookmarks", "study_notes", "question_attempts"
    )

    suspend fun exportJson(database: LifePilotDatabase): String {
        val root = database.withTransaction {
            val backup = JSONObject()
                .put("format", "LifePilotBackup")
                .put("version", 3)
                .put("createdAt", System.currentTimeMillis())
            val data = JSONObject()
            val db = database.openHelper.readableDatabase
            for (table in tables) {
                val rows = JSONArray()
                db.query("SELECT * FROM `$table`").use { cursor ->
                    while (cursor.moveToNext()) {
                        val row = JSONObject()
                        for (i in 0 until cursor.columnCount) {
                            val name = cursor.getColumnName(i)
                            when (cursor.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> row.put(name, JSONObject.NULL)
                                Cursor.FIELD_TYPE_INTEGER -> row.put(name, cursor.getLong(i))
                                Cursor.FIELD_TYPE_FLOAT -> row.put(name, cursor.getDouble(i))
                                Cursor.FIELD_TYPE_STRING -> row.put(name, cursor.getString(i))
                                Cursor.FIELD_TYPE_BLOB -> throw IOException("ব্যাকআপে অসমর্থিত ডেটা পাওয়া গেছে: $table")
                            }
                        }
                        rows.put(row)
                    }
                }
                data.put(table, rows)
            }
            backup.put("tables", data)
            backup
        }
        return root.toString()
    }

    suspend fun export(context: Context, database: LifePilotDatabase, uri: Uri) {
        val json = exportJson(database)
        val output = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("ব্যাকআপ ফাইল তৈরি করা যায়নি")
        output.bufferedWriter(Charsets.UTF_8).use { it.write(JSONObject(json).toString(2)) }
    }

    suspend fun restore(context: Context, database: LifePilotDatabase, uri: Uri): Int {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("নির্বাচিত ফাইলটি পড়া যাচ্ছে না")
        val bytes = ByteArrayOutputStream()
        input.use { stream ->
            val buffer = ByteArray(8 * 1024)
            var total = 0L
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > 50L * 1024L * 1024L) throw IOException("ব্যাকআপ ফাইল ৫০ MB-এর বেশি; ছোট ফাইল নির্বাচন করুন")
                bytes.write(buffer, 0, count)
            }
        }
        return restoreJson(database, bytes.toString(Charsets.UTF_8.name()))
    }

    suspend fun restoreJson(database: LifePilotDatabase, json: String): Int {
        if (json.toByteArray(Charsets.UTF_8).size > 50L * 1024L * 1024L) throw IOException("ব্যাকআপ ফাইল ৫০ MB-এর বেশি")
        val root = runCatching { JSONObject(json) }.getOrElse { throw IOException("ব্যাকআপ ফাইলটি সঠিক JSON নয়") }
        val backupVersion = root.optInt("version", -1)
        if (root.optString("format") != "LifePilotBackup" || backupVersion !in 1..3) {
            throw IOException("এটি সমর্থিত LifePilot ব্যাকআপ ফাইল নয়")
        }
        val data = root.optJSONObject("tables") ?: throw IOException("ব্যাকআপে প্রয়োজনীয় তথ্য নেই")
        if (backupVersion < 2 && data.optJSONArray("routine_logs") == null) data.put("routine_logs", JSONArray())
        if (backupVersion < 3) {
            listOf("lesson_progress", "study_bookmarks", "study_notes", "question_attempts").forEach {
                if (data.optJSONArray(it) == null) data.put(it, JSONArray())
            }
        }
        for (table in tables) {
            if (data.optJSONArray(table) == null) throw IOException("ব্যাকআপ অসম্পূর্ণ: $table টেবিল পাওয়া যায়নি")
        }

        // Validate all tables and rows before modifying the current database.
        val readableDb = database.openHelper.readableDatabase
        for (table in tables) {
            val allowed = mutableSetOf<String>()
            readableDb.query("PRAGMA table_info(`$table`)").use { cursor ->
                while (cursor.moveToNext()) allowed.add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
            }
            if (allowed.isEmpty()) throw IOException("ডেটাবেসে প্রয়োজনীয় টেবিল নেই: $table")
            val rows = data.getJSONArray(table)
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: throw IOException("ব্যাকআপে ভুল সারি পাওয়া গেছে: $table #$i")
                val keys = row.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key !in allowed) throw IOException("ব্যাকআপে অচেনা কলাম পাওয়া গেছে: $table.$key")
                    val value = row.get(key)
                    if (value != JSONObject.NULL && value !is String && value !is Boolean &&
                        value !is Int && value !is Long && value !is Double) {
                        throw IOException("ব্যাকআপে ভুল ডেটা পাওয়া গেছে: $table.$key")
                    }
                }
            }
        }

        var restored = 0
        database.withTransaction {
            val db = database.openHelper.writableDatabase
            tables.asReversed().forEach { table -> db.delete(table, null, null) }
            for (table in tables) {
                val rows = data.getJSONArray(table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val values = ContentValues()
                    val keys = row.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = row.get(key)
                        when {
                            value == JSONObject.NULL -> values.putNull(key)
                            value is String -> values.put(key, value)
                            value is Boolean -> values.put(key, if (value) 1 else 0)
                            value is Int -> values.put(key, value)
                            value is Long -> values.put(key, value)
                            value is Double -> values.put(key, value)
                            else -> throw IOException("ব্যাকআপে ভুল ডেটা পাওয়া গেছে: $table.$key")
                        }
                    }
                    val result = db.insert(table, SQLiteDatabase.CONFLICT_REPLACE, values)
                    if (result == -1L) throw IOException("তথ্য পুনরুদ্ধার ব্যর্থ: $table")
                    restored++
                }
            }
        }
        return restored
    }
}
