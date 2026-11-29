package com.digitalbd.lifepilot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private enum class AccountMode { SIGN_IN, REGISTER }

@Composable
internal fun FirebaseAccountGate(
    repository: LifePilotRepository,
    content: @Composable () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val profile by repository.profile.collectAsState(initial = null)
    val appSettings by repository.appSettings.collectAsState(initial = null)
    val isEnglish = LocalAppEnglish.current
    fun tr(bangla: String, english: String): String = if (isEnglish) english else bangla

    var user by remember { mutableStateOf(auth.currentUser) }
    var verified by remember { mutableStateOf(auth.currentUser?.isEmailVerified == true) }
    var mode by remember { mutableStateOf(AccountMode.REGISTER) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(auth.currentUser?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var cloudWarning by remember { mutableStateOf<String?>(null) }
    var checkedCloudBackup by remember { mutableStateOf(false) }
    var profileSyncUid by remember { mutableStateOf<String?>(null) }
    var accountProfileLoaded by remember { mutableStateOf(false) }
    var cloudSnapshot by remember { mutableStateOf<CloudSnapshotInfo?>(null) }
    var showCloudRestoreDialog by remember { mutableStateOf(false) }
    var cloudRestoreBusy by remember { mutableStateOf(false) }
    var cloudRestoreError by remember { mutableStateOf<String?>(null) }

    suspend fun syncAccountProfileFromCloud(account: FirebaseUser) = withContext(Dispatchers.IO) {
        val remote = Tasks.await(
            FirebaseFirestore.getInstance().collection("users").document(account.uid).get()
        )
        // Read local values after the network request so edits made while waiting are not overwritten.
        val localProfile = repository.profile.first() ?: ProfileEntity(createdAt = 0L, updatedAt = 0L)
        val localSettings = repository.appSettings.first() ?: AppSettingsEntity(updatedAt = 0L)
        val remoteUpdatedAt = remote.getLong("updatedAtMillis") ?: 0L
        val localUpdatedAt = maxOf(localProfile.updatedAt, localSettings.updatedAt)
        val remoteIsNewer = remote.exists() && remoteUpdatedAt >= localUpdatedAt

        val nextProfile = if (remoteIsNewer) {
            localProfile.copy(
                name = remote.getString("displayName") ?: localProfile.name,
                email = account.email.orEmpty(),
                profession = remote.getString("profession") ?: localProfile.profession,
                education = remote.getString("education") ?: localProfile.education,
                dailyWorkHours = (remote.getLong("dailyWorkHours") ?: localProfile.dailyWorkHours.toLong()).toInt(),
                dailyFocusGoalMinutes = (remote.getLong("dailyFocusGoalMinutes") ?: localProfile.dailyFocusGoalMinutes.toLong()).toInt(),
                language = remote.getString("language") ?: localProfile.language,
                themeMode = remote.getString("themeMode") ?: localProfile.themeMode,
                updatedAt = remoteUpdatedAt
            )
        } else {
            localProfile.copy(
                name = localProfile.name.ifBlank { account.displayName.orEmpty() },
                email = account.email.orEmpty(),
                updatedAt = if (localProfile.updatedAt > 0L) localProfile.updatedAt else System.currentTimeMillis()
            )
        }
        repository.saveProfile(nextProfile)

        if (remoteIsNewer) {
            repository.saveAppSettings(
                localSettings.copy(
                    language = remote.getString("language") ?: localSettings.language,
                    themeMode = remote.getString("themeMode") ?: localSettings.themeMode,
                    weekStartsOn = (remote.getLong("weekStartsOn") ?: localSettings.weekStartsOn.toLong()).toInt(),
                    defaultReminderMinutes = (remote.getLong("defaultReminderMinutes") ?: localSettings.defaultReminderMinutes.toLong()).toInt(),
                    focusWorkMinutes = (remote.getLong("focusWorkMinutes") ?: localSettings.focusWorkMinutes.toLong()).toInt(),
                    focusShortBreakMinutes = (remote.getLong("focusShortBreakMinutes") ?: localSettings.focusShortBreakMinutes.toLong()).toInt(),
                    focusLongBreakMinutes = (remote.getLong("focusLongBreakMinutes") ?: localSettings.focusLongBreakMinutes.toLong()).toInt(),
                    dailyFocusGoalMinutes = (remote.getLong("dailyFocusGoalMinutes") ?: localSettings.dailyFocusGoalMinutes.toLong()).toInt(),
                    updatedAt = remoteUpdatedAt
                )
            )
        }
    }

    fun showVerifiedAccount(account: FirebaseUser) {
        user = account
        verified = account.isEmailVerified
    }

    LaunchedEffect(user?.uid, verified) {
        val account = user
        if (account != null && verified && profileSyncUid != account.uid) {
            profileSyncUid = account.uid
            accountProfileLoaded = false
            scope.launch {
                runCatching { syncAccountProfileFromCloud(account) }
                    .onFailure { cloudWarning = it.localizedMessage ?: tr("ক্লাউড প্রোফাইল পড়া যায়নি।", "Could not load cloud profile.") }
                accountProfileLoaded = true
            }
        }
        if (account != null && verified && !checkedCloudBackup) {
            checkedCloudBackup = true
            scope.launch {
                runCatching {
                    if (repository.countPersonalRecords() > 0) {
                        FirebaseCloudBackupScheduler.schedule(context, account.uid)
                    } else {
                        val latest = FirebaseCloudBackup.findLatest(account.uid)
                        if (latest != null) {
                            cloudSnapshot = latest
                            showCloudRestoreDialog = true
                        } else {
                            FirebaseCloudBackupScheduler.schedule(context, account.uid)
                        }
                    }
                }.onFailure { error ->
                    cloudWarning = tr("ক্লাউড ব্যাকআপ পরীক্ষা করা যায়নি: ${error.localizedMessage ?: "সংযোগ সমস্যা"}", "Could not check cloud backup: ${error.localizedMessage ?: "connection error"}")
                    FirebaseCloudBackupScheduler.schedule(context, account.uid)
                }
            }
        }
    }

    LaunchedEffect(
        user?.uid, verified, accountProfileLoaded,
        profile?.name, profile?.profession, profile?.education, profile?.dailyWorkHours,
        profile?.dailyFocusGoalMinutes, profile?.language, profile?.themeMode,
        appSettings?.language, appSettings?.themeMode, appSettings?.weekStartsOn,
        appSettings?.defaultReminderMinutes, appSettings?.focusWorkMinutes,
        appSettings?.focusShortBreakMinutes, appSettings?.focusLongBreakMinutes,
        appSettings?.dailyFocusGoalMinutes
    ) {
        val account = user
        if (account != null && verified && accountProfileLoaded) {
            val local = profile
            val settings = appSettings
            val data = hashMapOf<String, Any>(
                "uid" to account.uid,
                "email" to account.email.orEmpty(),
                "displayName" to (local?.name?.takeIf { it.isNotBlank() } ?: account.displayName.orEmpty()),
                "profession" to (local?.profession.orEmpty()),
                "education" to (local?.education.orEmpty()),
                "dailyWorkHours" to (local?.dailyWorkHours ?: 8),
                "dailyFocusGoalMinutes" to (settings?.dailyFocusGoalMinutes ?: local?.dailyFocusGoalMinutes ?: 120),
                "language" to (settings?.language ?: local?.language ?: "বাংলা"),
                "themeMode" to (settings?.themeMode ?: local?.themeMode ?: "system"),
                "weekStartsOn" to (settings?.weekStartsOn ?: 7),
                "defaultReminderMinutes" to (settings?.defaultReminderMinutes ?: 10),
                "focusWorkMinutes" to (settings?.focusWorkMinutes ?: 25),
                "focusShortBreakMinutes" to (settings?.focusShortBreakMinutes ?: 5),
                "focusLongBreakMinutes" to (settings?.focusLongBreakMinutes ?: 15),
                "updatedAtMillis" to maxOf(local?.updatedAt ?: 0L, settings?.updatedAt ?: 0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(account.uid)
                .set(data, SetOptions.merge())
                .addOnFailureListener { cloudWarning = it.localizedMessage ?: "Cloud profile sync failed" }
                .addOnSuccessListener { cloudWarning = null }
        }
    }

    if (user != null && verified) {
        Column(Modifier.fillMaxSize()) {
            cloudWarning?.let {
                Text(
                    tr("ক্লাউড সিঙ্ক সতর্কতা: $it", "Cloud sync notice: $it"),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            content()
        }
        val snapshot = cloudSnapshot
        if (showCloudRestoreDialog && snapshot != null) {
            AlertDialog(
                onDismissRequest = {
                    if (!cloudRestoreBusy) {
                        showCloudRestoreDialog = false
                        FirebaseCloudBackupScheduler.schedule(context, user!!.uid)
                    }
                },
                title = { Text(tr("আগের ডিভাইসের ব্যাকআপ পাওয়া গেছে", "A backup from another device was found")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr(
                            "এই ফোনে এখনো কোনো কাজ, লক্ষ্য, অভ্যাস বা জার্নাল নেই। আগের ডিভাইসের সর্বশেষ ব্যাকআপ পুনরুদ্ধার করবেন?",
                            "This phone has no tasks, goals, habits or journal entries yet. Would you like to restore the latest backup from your previous device?"
                        ))
                        cloudRestoreError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (cloudRestoreBusy) CircularProgressIndicator()
                    }
                },
                confirmButton = {
                    TextButton(enabled = !cloudRestoreBusy, onClick = {
                        cloudRestoreBusy = true
                        cloudRestoreError = null
                        scope.launch {
                            runCatching {
                                val app = context.applicationContext as LifePilotApplication
                                FirebaseCloudBackup.restore(app.database, user!!.uid, snapshot)
                            }.onSuccess {
                                auth.currentUser?.let { account ->
                                    runCatching { syncAccountProfileFromCloud(account) }
                                        .onFailure { cloudWarning = it.localizedMessage ?: tr("ক্লাউড প্রোফাইল আপডেট হয়নি।", "Cloud profile refresh failed.") }
                                }
                                showCloudRestoreDialog = false
                                cloudRestoreBusy = false
                                cloudWarning = null
                                FirebaseCloudBackupScheduler.schedule(context, user!!.uid)
                            }.onFailure { error ->
                                cloudRestoreBusy = false
                                cloudRestoreError = tr(
                                    "পুনরুদ্ধার ব্যর্থ: ${error.localizedMessage ?: "অজানা সমস্যা"}",
                                    "Restore failed: ${error.localizedMessage ?: "unknown error"}"
                                )
                            }
                        }
                    }) { Text(if (cloudRestoreBusy) tr("অপেক্ষা করুন", "Please wait") else tr("ব্যাকআপ পুনরুদ্ধার", "Restore backup")) }
                },
                dismissButton = {
                    TextButton(enabled = !cloudRestoreBusy, onClick = {
                        showCloudRestoreDialog = false
                        FirebaseCloudBackupScheduler.schedule(context, user!!.uid)
                    }) { Text(tr("এখন নয়, নতুনভাবে শুরু", "Not now, start fresh")) }
                }
            )
        }
        return
    }

    Card(Modifier.fillMaxSize().padding(16.dp)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("LifePilot", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(
                if (user != null) tr("ইমেইল যাচাই করুন", "Verify your email")
                else if (mode == AccountMode.REGISTER) tr("নতুন অ্যাকাউন্ট তৈরি করুন", "Create your account")
                else tr("আপনার অ্যাকাউন্টে প্রবেশ করুন", "Sign in to LifePilot"),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(8.dp))

            if (user != null && !verified) {
                Text(tr(
                    "আপনার ইমেইল ঠিকানায় যাচাই লিংক পাঠানো হয়েছে। ইনবক্স ও স্প্যাম ফোল্ডার দেখুন।",
                    "A verification link has been sent to your email. Check your inbox and spam folder."
                ))
                Text(user?.email.orEmpty(), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        message = null
                        auth.currentUser?.reload()?.addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val refreshed = auth.currentUser
                                if (refreshed?.isEmailVerified == true) {
                                    // Refresh the ID token so Firestore security rules receive email_verified=true.
                                    refreshed.getIdToken(true).addOnCompleteListener { tokenTask ->
                                        busy = false
                                        if (tokenTask.isSuccessful) {
                                            showVerifiedAccount(refreshed)
                                            message = tr("ইমেইল যাচাই সফল হয়েছে।", "Email verified successfully.")
                                        } else {
                                            message = tokenTask.exception?.localizedMessage ?: tr("যাচাই টোকেন আপডেট হয়নি। আবার চেষ্টা করুন।", "Could not refresh the verified account token. Please retry.")
                                        }
                                    }
                                } else {
                                    busy = false
                                    message = tr("এখনো যাচাই হয়নি। ইমেইলের লিংকে ক্লিক করে আবার চেষ্টা করুন।", "Email is not verified yet. Open the email link and try again.")
                                }
                            } else {
                                busy = false
                                message = task.exception?.localizedMessage ?: tr("যাচাই অবস্থা দেখা যায়নি।", "Could not refresh verification status.")
                            }
                        } ?: run {
                            busy = false
                            message = tr("অ্যাকাউন্ট পাওয়া যায়নি। আবার লগইন করুন।", "Account session was not found. Please sign in again.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("যাচাই সম্পন্ন হয়েছে", "I've verified my email")) }
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        auth.currentUser?.sendEmailVerification()?.addOnCompleteListener { task ->
                            busy = false
                            message = if (task.isSuccessful) tr("নতুন যাচাই ইমেইল পাঠানো হয়েছে।", "A new verification email was sent.")
                            else task.exception?.localizedMessage ?: tr("ইমেইল পাঠানো যায়নি।", "Could not send verification email.")
                        } ?: run { busy = false }
                    }
                ) { Text(tr("আবার যাচাই ইমেইল পাঠান", "Resend verification email")) }
                TextButton(onClick = {
                    auth.signOut()
                    user = null
                    verified = false
                    checkedCloudBackup = false
                    profileSyncUid = null
                    accountProfileLoaded = false
                    cloudSnapshot = null
                    showCloudRestoreDialog = false
                    password = ""
                    message = null
                }) { Text(tr("অন্য অ্যাকাউন্ট ব্যবহার করুন", "Use another account")) }
            } else {
                if (mode == AccountMode.REGISTER) {
                    OutlinedTextField(
                        value = displayName, onValueChange = { displayName = it },
                        label = { Text(tr("আপনার নাম (ঐচ্ছিক)", "Your name (optional)")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = email, onValueChange = { email = it.trim() },
                    label = { Text(tr("ইমেইল / Gmail", "Email / Gmail")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text(tr("পাসওয়ার্ড", "Password")) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == AccountMode.REGISTER) {
                    OutlinedTextField(
                        value = confirmPassword, onValueChange = { confirmPassword = it },
                        label = { Text(tr("পাসওয়ার্ড নিশ্চিত করুন", "Confirm password")) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = !busy,
                    onClick = {
                        message = null
                        val cleanEmail = email.trim()
                        when {
                            cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() ->
                                message = tr("সঠিক ইমেইল ঠিকানা লিখুন।", "Enter a valid email address.")
                            password.length < 6 ->
                                message = tr("পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।", "Password must be at least 6 characters.")
                            mode == AccountMode.REGISTER && password != confirmPassword ->
                                message = tr("দুটি পাসওয়ার্ড মিলছে না।", "The passwords do not match.")
                            else -> {
                                busy = true
                                val operation = if (mode == AccountMode.REGISTER)
                                    auth.createUserWithEmailAndPassword(cleanEmail, password)
                                else auth.signInWithEmailAndPassword(cleanEmail, password)
                                operation.addOnCompleteListener { task ->
                                    if (!task.isSuccessful) {
                                        busy = false
                                        message = task.exception?.localizedMessage ?: tr("অ্যাকাউন্ট প্রক্রিয়া সম্পন্ন হয়নি।", "Account operation failed.")
                                    } else {
                                        val account = auth.currentUser
                                        if (account == null) {
                                            busy = false
                                            message = tr("অ্যাকাউন্ট পাওয়া যায়নি। আবার চেষ্টা করুন।", "Account session was not found. Please retry.")
                                        } else if (mode == AccountMode.REGISTER) {
                                            val sendVerification = {
                                                account.sendEmailVerification().addOnCompleteListener { verifyTask ->
                                                    busy = false
                                                    user = auth.currentUser
                                                    verified = false
                                                    message = if (verifyTask.isSuccessful)
                                                        tr("অ্যাকাউন্ট তৈরি হয়েছে। ইমেইল যাচাই করে এগিয়ে যান।", "Account created. Verify your email to continue.")
                                                    else verifyTask.exception?.localizedMessage ?: tr("অ্যাকাউন্ট তৈরি হয়েছে, তবে যাচাই ইমেইল পাঠানো যায়নি। আবার পাঠান।", "Account created, but verification email could not be sent. Resend it.")
                                                }
                                            }
                                            if (displayName.isNotBlank()) {
                                                account.updateProfile(
                                                    UserProfileChangeRequest.Builder().setDisplayName(displayName.trim()).build()
                                                ).addOnCompleteListener { sendVerification() }
                                            } else sendVerification()
                                        } else {
                                            if (account.isEmailVerified) {
                                                busy = false
                                                showVerifiedAccount(account)
                                            } else {
                                                account.sendEmailVerification().addOnCompleteListener {
                                                    busy = false
                                                    user = auth.currentUser
                                                    verified = false
                                                    message = tr("আপনার ইমেইল এখনো যাচাই হয়নি। যাচাই লিংক পাঠানো হয়েছে।", "Your email is not verified yet. A verification link has been sent.")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator()
                    else Text(if (mode == AccountMode.REGISTER) tr("রেজিস্টার করুন", "Create account") else tr("লগইন করুন", "Sign in"))
                }
                if (mode == AccountMode.SIGN_IN) {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            val cleanEmail = email.trim()
                            if (cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                message = tr("আগে সঠিক ইমেইল লিখুন।", "Enter a valid email first.")
                            } else {
                                busy = true
                                auth.sendPasswordResetEmail(cleanEmail).addOnCompleteListener { task ->
                                    busy = false
                                    message = if (task.isSuccessful) tr("পাসওয়ার্ড রিসেটের ইমেইল পাঠানো হয়েছে।", "Password reset email sent.")
                                    else task.exception?.localizedMessage ?: tr("রিসেট ইমেইল পাঠানো যায়নি।", "Could not send reset email.")
                                }
                            }
                        }
                    ) { Text(tr("পাসওয়ার্ড ভুলে গেছেন?", "Forgot password?")) }
                }
                TextButton(
                    enabled = !busy,
                    onClick = {
                        mode = if (mode == AccountMode.SIGN_IN) AccountMode.REGISTER else AccountMode.SIGN_IN
                        message = null
                    }
                ) {
                    Text(if (mode == AccountMode.SIGN_IN) tr("নতুন অ্যাকাউন্ট তৈরি করুন", "Create a new account") else tr("আগে অ্যাকাউন্ট আছে? লগইন করুন", "Already have an account? Sign in"))
                }
            }

            message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = if (it.contains("failed", true) || it.contains("হয়নি")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
            if (busy) {
                Spacer(Modifier.height(8.dp))
                CircularProgressIndicator()
            }
            Spacer(Modifier.height(12.dp))
            Text(
                tr("আপনার আগের স্থানীয় ডেটা এই রেজিস্ট্রেশন ধাপে মুছে ফেলা হয় না।", "Your existing on-device data is not deleted by this registration step."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
