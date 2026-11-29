package com.digitalbd.lifepilot

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

internal data class CloudSnapshotInfo(
    val deviceId: String,
    val snapshotId: String,
    val createdAtMillis: Long,
    val chunkCount: Int
)

/**
 * Versioned, compressed Firestore snapshots. Each installation keeps its own
 * snapshots so integer Room IDs and their relationships are never merged across devices.
 * Restore is allowed only when the local personal-data tables are empty.
 */
internal object FirebaseCloudBackup {
    private const val MAX_BACKUP_BYTES = 50L * 1024L * 1024L
    private const val CHUNK_CHARACTERS = 400_000
    private const val MAX_CHUNKS = 256
    private const val SNAPSHOTS_TO_KEEP = 5

    suspend fun findLatest(uid: String): CloudSnapshotInfo? = withContext(Dispatchers.IO) {
        requireVerifiedAccount(uid)
        val userRef = FirebaseFirestore.getInstance().collection("users").document(uid)
        val devices = Tasks.await(userRef.collection("devices").get())
        var latest: CloudSnapshotInfo? = null
        for (device in devices.documents) {
            val snapshots = Tasks.await(
                device.reference.collection("snapshots")
                    .whereEqualTo("status", "complete")
                    .get()
            )
            for (snapshot in snapshots.documents) {
                val created = snapshot.getLong("createdAtMillis") ?: continue
                val count = (snapshot.getLong("chunkCount") ?: continue).toInt()
                if (count !in 1..MAX_CHUNKS) continue
                val candidate = CloudSnapshotInfo(device.id, snapshot.id, created, count)
                if (latest == null || candidate.createdAtMillis > latest.createdAtMillis) {
                    latest = candidate
                }
            }
        }
        latest
    }

    suspend fun upload(context: Context, database: LifePilotDatabase, uid: String): CloudSnapshotInfo =
        withContext(Dispatchers.IO) {
            requireVerifiedAccount(uid)
            if (database.lifePilotDao().countPersonalRecords() == 0) {
                throw IOException("ব্যাকআপ করার মতো কোনো ব্যক্তিগত রেকর্ড নেই")
            }
            val json = LifePilotBackup.exportJson(database)
            val raw = json.toByteArray(Charsets.UTF_8)
            if (raw.size > MAX_BACKUP_BYTES) throw IOException("ক্লাউড ব্যাকআপ ৫০ MB সীমা অতিক্রম করেছে")

            val compressedOutput = ByteArrayOutputStream()
            GZIPOutputStream(compressedOutput).use { it.write(raw) }
            val encoded = Base64.encodeToString(compressedOutput.toByteArray(), Base64.NO_WRAP)
            val chunks = encoded.chunked(CHUNK_CHARACTERS)
            if (chunks.isEmpty() || chunks.size > MAX_CHUNKS) {
                throw IOException("ব্যাকআপের আকার Firestore সীমার বাইরে")
            }

            val now = System.currentTimeMillis()
            val deviceId = installationId(context)
            val firestore = FirebaseFirestore.getInstance()
            val userRef = firestore.collection("users").document(uid)
            val deviceRef = userRef.collection("devices").document(deviceId)
            Tasks.await(
                deviceRef.set(
                    mapOf(
                        "deviceId" to deviceId,
                        "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                        "lastSeenAtMillis" to now
                    ),
                    SetOptions.merge()
                )
            )

            val snapshotId = "${now}_${UUID.randomUUID().toString().take(8)}"
            val snapshotRef = deviceRef.collection("snapshots").document(snapshotId)
            Tasks.await(
                snapshotRef.set(
                    mapOf(
                        "status" to "uploading",
                        "snapshotId" to snapshotId,
                        "createdAtMillis" to now,
                        "schemaVersion" to 4,
                        "formatVersion" to 2,
                        "chunkCount" to chunks.size,
                        "encoding" to "gzip-base64"
                    )
                )
            )

            var batch = firestore.batch()
            var pendingWrites = 0
            chunks.forEachIndexed { index, payload ->
                batch.set(
                    snapshotRef.collection("chunks").document(index.toString()),
                    mapOf("index" to index, "payload" to payload)
                )
                pendingWrites++
                if (pendingWrites == 400) {
                    Tasks.await(batch.commit())
                    batch = firestore.batch()
                    pendingWrites = 0
                }
            }
            if (pendingWrites > 0) Tasks.await(batch.commit())
            Tasks.await(
                snapshotRef.update(
                    mapOf(
                        "status" to "complete",
                        "completedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            pruneOldSnapshots(deviceRef)
            CloudSnapshotInfo(deviceId, snapshotId, now, chunks.size)
        }

    suspend fun restore(
        database: LifePilotDatabase,
        uid: String,
        snapshot: CloudSnapshotInfo
    ): Int = withContext(Dispatchers.IO) {
        requireVerifiedAccount(uid)
        if (database.lifePilotDao().countPersonalRecords() > 0) {
            throw IOException("এই ফোনে আগে থেকেই ব্যক্তিগত ডেটা আছে। নিরাপত্তার জন্য ক্লাউড ব্যাকআপ দিয়ে তা প্রতিস্থাপন করা হয়নি।")
        }

        val snapshotRef = FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .collection("devices").document(snapshot.deviceId)
            .collection("snapshots").document(snapshot.snapshotId)
        val metadata = Tasks.await(snapshotRef.get())
        if (!metadata.exists() || metadata.getString("status") != "complete") {
            throw IOException("ক্লাউড ব্যাকআপটি সম্পূর্ণ নয় বা আর পাওয়া যাচ্ছে না")
        }
        val expectedChunks = (metadata.getLong("chunkCount") ?: -1L).toInt()
        if (expectedChunks !in 1..MAX_CHUNKS || expectedChunks != snapshot.chunkCount) {
            throw IOException("ক্লাউড ব্যাকআপের অংশসংখ্যা সঠিক নয়")
        }

        val chunkDocs = Tasks.await(
            snapshotRef.collection("chunks").orderBy("index", Query.Direction.ASCENDING).get()
        )
        if (chunkDocs.size() != expectedChunks) throw IOException("ক্লাউড ব্যাকআপের কিছু অংশ পাওয়া যায়নি")
        val encoded = buildString {
            chunkDocs.documents.forEachIndexed { index, document ->
                if ((document.getLong("index") ?: -1L).toInt() != index) {
                    throw IOException("ক্লাউড ব্যাকআপের অংশগুলোর ক্রম সঠিক নয়")
                }
                append(document.getString("payload") ?: throw IOException("ব্যাকআপের একটি অংশ খালি"))
                if (length.toLong() > 70L * 1024L * 1024L) throw IOException("ক্লাউড ব্যাকআপের আকার সীমা ছাড়িয়েছে")
            }
        }

        val compressed = try {
            Base64.decode(encoded, Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            throw IOException("ক্লাউড ব্যাকআপের এনকোডিং সঠিক নয়")
        }
        val jsonBytes = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(compressed)).use { input ->
            val buffer = ByteArray(8 * 1024)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_BACKUP_BYTES) throw IOException("ক্লাউড ব্যাকআপ ৫০ MB সীমা অতিক্রম করেছে")
                jsonBytes.write(buffer, 0, count)
            }
        }
        LifePilotBackup.restoreJson(database, jsonBytes.toString(Charsets.UTF_8.name()))
    }

    private fun requireVerifiedAccount(uid: String) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null || user.uid != uid || !user.isEmailVerified) {
            throw IOException("ক্লাউড ব্যাকআপের জন্য যাচাইকৃত অ্যাকাউন্টে লগইন থাকতে হবে")
        }
    }

    private fun installationId(context: Context): String {
        val prefs = context.getSharedPreferences("lifepilot_cloud", Context.MODE_PRIVATE)
        val existing = prefs.getString("installation_id", null)
        if (!existing.isNullOrBlank()) return existing
        // Random per-installation ID; avoid collecting a persistent hardware identifier.
        val created = UUID.randomUUID().toString()
        prefs.edit().putString("installation_id", created).apply()
        return created
    }

    private suspend fun pruneOldSnapshots(deviceRef: com.google.firebase.firestore.DocumentReference) {
        val snapshots = Tasks.await(
            deviceRef.collection("snapshots")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .get()
        )
        snapshots.documents
            .filter { it.getString("status") == "complete" }
            .drop(SNAPSHOTS_TO_KEEP)
            .forEach { old ->
                val chunks = Tasks.await(old.reference.collection("chunks").get())
                chunks.documents.forEach { Tasks.await(it.reference.delete()) }
                Tasks.await(old.reference.delete())
            }
    }
}

internal object FirebaseCloudBackupScheduler {
    fun schedule(context: Context, uid: String) {
        enqueuePeriodic(context, uid)
        enqueueImmediate(context, uid, ExistingWorkPolicy.KEEP, 0)
    }

    /** Debounce frequent edits so the latest local state is backed up after a short idle period. */
    fun scheduleSoon(context: Context, uid: String) {
        enqueuePeriodic(context, uid)
        enqueueImmediate(context, uid, ExistingWorkPolicy.REPLACE, 30)
    }

    private fun enqueuePeriodic(context: Context, uid: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val periodic = PeriodicWorkRequestBuilder<FirebaseCloudBackupWorker>(12, TimeUnit.HOURS)
            .setInputData(workDataOf("uid" to uid))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "lifepilot-cloud-backup-periodic-$uid",
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )
    }

    private fun enqueueImmediate(
        context: Context,
        uid: String,
        policy: ExistingWorkPolicy,
        delaySeconds: Long
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val immediate = OneTimeWorkRequestBuilder<FirebaseCloudBackupWorker>()
            .setInputData(workDataOf("uid" to uid))
            .setConstraints(constraints)
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "lifepilot-cloud-backup-now-$uid",
            policy,
            immediate
        )
    }
}

class FirebaseCloudBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = inputData.getString("uid") ?: return Result.failure()
        val user = FirebaseAuth.getInstance().currentUser ?: return Result.success()
        if (user.uid != uid || !user.isEmailVerified) return Result.success()
        val app = applicationContext as? LifePilotApplication ?: return Result.failure()
        return try {
            if (app.repository.countPersonalRecords() == 0) return Result.success()
            FirebaseCloudBackup.upload(applicationContext, app.database, uid)
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
