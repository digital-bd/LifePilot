package com.digitalbd.lifepilot

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

private val HubNavy = Color(0xFF172B4D)
@Composable
private fun ReportMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
    }
}

private fun isSameLocalDay(timestamp: Long, other: Long): Boolean {
    val a = Calendar.getInstance().apply { timeInMillis = timestamp }
    val b = Calendar.getInstance().apply { timeInMillis = other }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

private fun calculateHabitStreak(logs: List<HabitLogEntity>, frequency: String, now: Long = System.currentTimeMillis()): Int {
    val completedDays = logs.filter { it.isCompleted }.map { log ->
        Calendar.getInstance().apply { timeInMillis = log.date }.let {
            it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR)
        }
    }.toSet()
    val today = Calendar.getInstance().apply { timeInMillis = now }
    if (frequency != "প্রতিদিন") {
        val week = (today.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.SATURDAY
            set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        var streak = 0
        repeat(520) {
            val weekStart = week.timeInMillis
            val weekEnd = (week.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7) }.timeInMillis
            val hasCompletion = logs.any { it.isCompleted && it.date >= weekStart && it.date < weekEnd }
            if (hasCompletion) streak++ else return streak
            week.add(Calendar.DAY_OF_YEAR, -7)
        }
        return streak
    }
    val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    val todayKey = today.get(Calendar.YEAR) * 1000 + today.get(Calendar.DAY_OF_YEAR)
    val yesterdayKey = yesterday.get(Calendar.YEAR) * 1000 + yesterday.get(Calendar.DAY_OF_YEAR)
    var cursor = if (todayKey in completedDays) today else if (yesterdayKey in completedDays) yesterday else return 0
    var streak = 0
    while (true) {
        val key = cursor.get(Calendar.YEAR) * 1000 + cursor.get(Calendar.DAY_OF_YEAR)
        if (key !in completedDays) break
        streak++
        cursor.add(Calendar.DAY_OF_YEAR, -1)
    }
    return streak
}


@Composable
fun LifeManagementHub(repository: LifePilotRepository, context: Context) {
    val scope = rememberCoroutineScope()
    val habits by repository.allHabits.collectAsState(initial = emptyList())
    val routines by repository.allRoutines.collectAsState(initial = emptyList())
    val reminders by repository.allReminders.collectAsState(initial = emptyList())
    val journals by repository.allJournalEntries.collectAsState(initial = emptyList())
    val reviews by repository.allDailyReviews.collectAsState(initial = emptyList())
    val sessions by repository.allFocusSessions.collectAsState(initial = emptyList())
    val profile by repository.profile.collectAsState(initial = null)
    val settings by repository.appSettings.collectAsState(initial = null)
    var dialog by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var editingReminderId by remember { mutableIntStateOf(0) }
    var editingJournalId by remember { mutableIntStateOf(0) }
    var journalCategory by remember { mutableStateOf("ব্যক্তিগত নোট") }
    var journalMood by remember { mutableStateOf("") }
    var journalTags by remember { mutableStateOf("") }
    var editingRoutineId by remember { mutableIntStateOf(0) }
    var editingHabitId by remember { mutableIntStateOf(0) }
    var habitCategory by remember { mutableStateOf("ব্যক্তিগত") }
    var habitFrequency by remember { mutableStateOf("প্রতিদিন") }
    var habitTargetCount by remember { mutableIntStateOf(1) }
    var editingReviewId by remember { mutableIntStateOf(0) }
    var gratitude by remember { mutableStateOf("") }
    var tomorrowPriority by remember { mutableStateOf("") }
    var reviewMood by remember { mutableStateOf("") }
    var profileName by remember { mutableStateOf("") }
    var profileProfession by remember { mutableStateOf("") }
    var profileEmail by remember { mutableStateOf("") }
    var profileEducation by remember { mutableStateOf("") }
    var profileWorkHours by remember { mutableIntStateOf(8) }
    var profileFocusGoal by remember { mutableIntStateOf(120) }
    var reminderDelayMinutes by remember { mutableStateOf("5") }
    var reminderRepeatType by remember { mutableStateOf("একবার") }
    var routineFrequency by remember { mutableStateOf("প্রতিদিন") }
    var routineDays by remember { mutableStateOf(setOf<Int>()) }
    var routineTime by remember { mutableStateOf("08:00") }
    var focusMinutes by remember { mutableIntStateOf(25) }
    LaunchedEffect(routines) { routines.forEach { RoutineReminderScheduler.schedule(context, it) } }
    LaunchedEffect(reminders) { reminders.forEach { HubReminderWork.schedule(context, it) } }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    val app = context.applicationContext as LifePilotApplication
    val isEnglish = LocalAppEnglish.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { LifePilotBackup.export(context, app.database, uri) } }
                .onSuccess { Toast.makeText(context, if (isEnglish) "Backup saved" else "ব্যাকআপ ফাইল সংরক্ষণ হয়েছে", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(context, (if (isEnglish) "Backup failed: " else "ব্যাকআপ ব্যর্থ: ") + (it.message ?: ""), Toast.LENGTH_LONG).show() }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pendingRestoreUri = uri; showRestoreConfirm = true }
    }
    var remaining by remember { mutableLongStateOf(0L) }
    var endAt by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var timerStartedAt by remember { mutableLongStateOf(0L) }
    var elapsedBeforePause by remember { mutableLongStateOf(0L) }
    var timerLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.updatedAt) {
        profileName = profile?.name.orEmpty()
        profileProfession = profile?.profession.orEmpty()
        profileEmail = profile?.email.orEmpty()
        profileEducation = profile?.education.orEmpty()
        profileWorkHours = profile?.dailyWorkHours ?: 8
        profileFocusGoal = profile?.dailyFocusGoalMinutes ?: 120
    }

    LaunchedEffect(settings) {
        val saved = settings
        if (!timerLoaded && saved != null) {
            focusMinutes = saved.focusTimerPlannedMinutes.coerceIn(1, 240)
            timerStartedAt = saved.focusTimerStartedAt
            elapsedBeforePause = saved.focusTimerElapsedBeforeMs
            remaining = if (saved.focusTimerRunning) {
                (saved.focusTimerEndAt - System.currentTimeMillis()).coerceAtLeast(0L)
            } else saved.focusTimerRemainingMs.coerceAtLeast(0L)
            endAt = saved.focusTimerEndAt
            running = saved.focusTimerRunning
            timerLoaded = true
        }
    }

    suspend fun saveTimerState(
        isRunning: Boolean,
        timerEndAt: Long,
        remainingMs: Long,
        startedAt: Long,
        elapsedMs: Long,
        plannedMinutes: Int
    ) {
        val current = settings ?: AppSettingsEntity()
        repository.saveAppSettings(current.copy(
            focusTimerRunning = isRunning,
            focusTimerEndAt = timerEndAt,
            focusTimerRemainingMs = remainingMs,
            focusTimerStartedAt = startedAt,
            focusTimerElapsedBeforeMs = elapsedMs,
            focusTimerPlannedMinutes = plannedMinutes,
            updatedAt = System.currentTimeMillis()
        ))
    }

    LaunchedEffect(running, endAt, timerLoaded) {
        while (running && timerLoaded) {
            remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remaining == 0L) {
                val completedAt = System.currentTimeMillis()
                running = false
                val actualSeconds = ((elapsedBeforePause + (completedAt - timerStartedAt).coerceAtLeast(0L)) / 1000L)
                    .coerceAtMost(focusMinutes * 60L).toInt()
                repository.insertFocusSession(FocusSessionEntity(
                    plannedDurationMinutes = focusMinutes,
                    actualDurationSeconds = actualSeconds,
                    startedAt = (completedAt - actualSeconds * 1000L).coerceAtLeast(0L),
                    completedAt = completedAt,
                    isCompleted = true
                ))
                saveTimerState(false, 0L, 0L, 0L, 0L, focusMinutes)
                timerStartedAt = 0L
                elapsedBeforePause = 0L
            }
            delay(500)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Text(T("Life Management","Life Management"),style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onSurface)
        Text(T("অভ্যাস, রুটিন, রিমাইন্ডার ও ব্যক্তিগত অগ্রগতি","Habits, routines, reminders and personal progress"))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("অভ্যাস","অভ্যাস"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Row { Text(T("দৈনিক অভ্যাস","Daily habits"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";editingHabitId=0;habitCategory="ব্যক্তিগত";habitFrequency="প্রতিদিন";habitTargetCount=1;dialog="habit"}){Text(T("+ যোগ","+ Add"))} }
                if (habits.isEmpty()) Text(T("নতুন অভ্যাস যোগ করে প্রতিদিনের অগ্রগতি লিখে রাখুন।","Add a habit to track your daily progress."))
                Column { habits.forEach { h ->
                    val logs by repository.observeHabitLogs(h.id).collectAsState(initial=emptyList())
                    val streak = calculateHabitStreak(logs, h.frequency)
                    val todayDone = logs.any { it.isCompleted && isSameLocalDay(it.date,System.currentTimeMillis()) }
                    Card(Modifier.fillMaxWidth().padding(vertical=4.dp)) {
                        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(h.title,color=MaterialTheme.colorScheme.onSurface); Text(h.category+" • "+h.frequency,style=MaterialTheme.typography.bodySmall) }
                                Text("🔥 $streak "+if(h.frequency=="প্রতিদিন")T("দিন","days") else T("সপ্তাহ","weeks"),style=MaterialTheme.typography.labelLarge)
                            }
                            Text(T("মোট সম্পন্ন: ${logs.count { it.isCompleted }} দিন","Total completed: ${logs.count { it.isCompleted }} days"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                Button(enabled=h.isActive && !todayDone,onClick={scope.launch{
                                    val cal=Calendar.getInstance();cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0)
                                    val start=cal.timeInMillis;cal.add(Calendar.DAY_OF_YEAR,1);val end=cal.timeInMillis
                                    val existing=repository.getHabitLogForDay(h.id,start,end)
                                    if(existing==null)repository.insertHabitLog(HabitLogEntity(habitId=h.id,date=start,completedCount=h.targetCount,isCompleted=true))
                                    else repository.insertHabitLog(existing.copy(completedCount=h.targetCount,isCompleted=true,updatedAt=System.currentTimeMillis()))
                                }}) { Text(if(todayDone)T("আজ সম্পন্ন","Done today") else T("আজ সম্পন্ন করুন","Complete today")) }
                                TextButton(onClick={scope.launch{repository.updateHabit(h.copy(isActive=!h.isActive))}}){Text(if(h.isActive)T("বন্ধ","Pause") else T("চালু","Enable"))}
                                TextButton(onClick={habitCategory=h.category;habitFrequency=h.frequency;habitTargetCount=h.targetCount;title=h.title;details=h.description;editingHabitId=h.id;dialog="editHabit"}){Text(T("সম্পাদনা","Edit"))}
                                TextButton(onClick={scope.launch{repository.deleteHabit(h)}}){Text(T("মুছুন","Delete"))}
                            }
                        } } } }
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("রুটিন","রুটিন"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Row { Text(T("রুটিন","Routines"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";routineFrequency="প্রতিদিন";routineDays=emptySet();routineTime="08:00";dialog="routine"}){Text(T("+ যোগ","+ Add"))} }
                if (routines.isEmpty()) Text(T("এখনো কোনো রুটিন নেই। নিয়মিত কাজ যোগ করুন।","No routines yet. Add a recurring activity."))
                Column { routines.forEach { item ->
                    val logs by repository.observeRoutineLogs(item.id).collectAsState(initial=emptyList())
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    val completedToday = logs.any { it.localDate == today }
                    val dayLabel = item.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }.joinToString("، ") { day -> listOf("","রবি","সোম","মঙ্গল","বুধ","বৃহস্পতি","শুক্র","শনি").getOrElse(day) { "" } }
                    Card(Modifier.fillMaxWidth().padding(vertical=4.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(item.title,color=MaterialTheme.colorScheme.onSurface); Text(item.frequency+" • "+item.timeOfDay+(if(dayLabel.isNotBlank())" • "+dayLabel else ""),style=MaterialTheme.typography.bodySmall) }
                                Text("${logs.size} "+T("বার","times"),style=MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                Button(enabled=item.isActive && !completedToday,onClick={scope.launch{repository.saveRoutineLog(RoutineLogEntity(routineId=item.id,localDate=today))}}) { Text(if(completedToday)T("আজ সম্পন্ন","Done today") else T("আজ সম্পন্ন করুন","Complete today")) }
                                TextButton(onClick={title=item.title;details=item.description;editingRoutineId=item.id;routineFrequency=item.frequency;routineDays=item.daysOfWeek.split(",").mapNotNull{it.toIntOrNull()}.toSet();routineTime=item.timeOfDay;dialog="editRoutine"}){Text(T("সম্পাদনা","Edit"))}
                                TextButton(onClick={scope.launch{repository.updateRoutine(item.copy(isActive=!item.isActive,updatedAt=System.currentTimeMillis())).also { RoutineReminderScheduler.schedule(context,item.copy(isActive=!item.isActive)) }}}){Text(if(item.isActive)T("বন্ধ","Pause") else T("চালু","Enable"))}
                                TextButton(onClick={scope.launch{repository.deleteRoutine(item);RoutineReminderScheduler.cancel(context,item.id)}}){Text(T("মুছুন","Delete"))}
                            }
                            if(logs.isNotEmpty()) Text(T("সর্বশেষ: ","Latest: ")+logs.take(5).joinToString(" • "){it.localDate},style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        } } } }
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("রিমাইন্ডার","রিমাইন্ডার"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Row { Text(T("রিমাইন্ডার","Reminders"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";editingReminderId=0;reminderDelayMinutes=(settings?.defaultReminderMinutes?:10).toString();reminderRepeatType="একবার";dialog="reminder"}){Text(T("+ যোগ","+ Add")) } }
                Column { reminders.forEach { r -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Column(Modifier.padding(8.dp)){Text(r.title,color=MaterialTheme.colorScheme.onSurface);Text(SimpleDateFormat("dd MMM, hh:mm a",if(LocalAppEnglish.current) Locale.US else Locale("bn","BD")).format(Date(r.snoozedUntil?:r.triggerAt)));Text(T("ধরন: ","Repeat: ")+if(r.repeatType=="একবার")T("একবার","Once") else if(r.repeatType=="প্রতিদিন")T("প্রতিদিন","Daily") else if(r.repeatType=="প্রতি সপ্তাহে")T("সাপ্তাহিক","Weekly") else T("মাসিক","Monthly"));Row {TextButton(onClick={title=r.title;details=r.message;editingReminderId=r.id;reminderDelayMinutes=((((r.snoozedUntil?:r.triggerAt)-System.currentTimeMillis()).coerceAtLeast(60_000L)+59_999L)/60_000L).toString();reminderRepeatType=r.repeatType;dialog="editReminder"}){Text(T("সম্পাদনা","Edit"))};TextButton(onClick={scope.launch{val changed=r.copy(isEnabled=!r.isEnabled,updatedAt=System.currentTimeMillis());repository.updateReminder(changed);HubReminderWork.schedule(context,changed)}}){Text(if(r.isEnabled)T("বন্ধ","Pause") else T("চালু","Enable"))};TextButton(onClick={scope.launch{val changed=r.copy(isCompleted=true,isEnabled=false,snoozedUntil=null,updatedAt=System.currentTimeMillis());repository.updateReminder(changed);HubReminderWork.cancel(context,r.id)}}){Text(T("সম্পন্ন","Done"))};TextButton(onClick={scope.launch{repository.deleteReminder(r);HubReminderWork.cancel(context,r.id)}}){Text(T("মুছুন","Delete"))}};Row {listOf(5,10,30).forEach { m -> TextButton(onClick={scope.launch{val changed=r.copy(isEnabled=true,isCompleted=false,snoozedUntil=System.currentTimeMillis()+m*60000L,updatedAt=System.currentTimeMillis());repository.updateReminder(changed);HubReminderWork.schedule(context,changed)}}){Text("$m "+T("মিনিট পরে","min later"))}}}} } } }
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("জার্নাল","জার্নাল"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Row { Text(T("ব্যক্তিগত নোট ও জার্নাল","Personal notes & journal"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";editingJournalId=0;journalCategory="ব্যক্তিগত নোট";journalMood="";journalTags="";dialog="journal"}){Text(T("+ লেখা","+ Write"))} }
                Column { journals.forEach { j -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Column(Modifier.padding(10.dp)){Text(j.title,color=MaterialTheme.colorScheme.onSurface);Text(j.category,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary);Text(j.content);if(j.mood.isNotBlank())Text(T("মনের অবস্থা: ","Mood: ")+j.mood,style=MaterialTheme.typography.bodySmall);if(j.tags.isNotBlank())Text("#"+j.tags.replace(",", " #"),style=MaterialTheme.typography.bodySmall);Row { TextButton(onClick={title=j.title;details=j.content;journalCategory=j.category;journalMood=j.mood;journalTags=j.tags;editingJournalId=j.id;dialog="editJournal"}){Text(T("সম্পাদনা","Edit"))};TextButton(onClick={scope.launch{repository.deleteJournalEntry(j)}}){Text(T("মুছুন","Delete"))} }} } } }
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("ফোকাস","ফোকাস"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Text(T("ফোকাস টাইমার","Focus timer"),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                Text("%02d:%02d".format(remaining/60000,(remaining%60000)/1000),style=MaterialTheme.typography.displayMedium)
                Row { listOf(settings?.focusWorkMinutes ?: 25,45,60).distinct().forEach { m -> OutlinedButton(onClick={
                    if(!running) scope.launch {
                        focusMinutes=m
                        remaining=m*60000L
                        endAt=0L
                        timerStartedAt=0L
                        elapsedBeforePause=0L
                        saveTimerState(false,0L,remaining,0L,0L,m)
                    }
                },modifier=Modifier.padding(end=3.dp)){Text(m.toString()+" "+T("মিনিট","min"))} } }
                Row {
                    Button(onClick={
                        if(!running) scope.launch {
                            val now=System.currentTimeMillis()
                            if(remaining<=0L) {
                                remaining=focusMinutes*60000L
                                timerStartedAt=now
                                elapsedBeforePause=0L
                            } else if(timerStartedAt==0L) timerStartedAt=now
                            endAt=now+remaining
                            running=true
                            saveTimerState(true,endAt,remaining,timerStartedAt,elapsedBeforePause,focusMinutes)
                        } else scope.launch {
                            val now=System.currentTimeMillis()
                            remaining=(endAt-now).coerceAtLeast(0L)
                            elapsedBeforePause += (now-timerStartedAt).coerceAtLeast(0L)
                            timerStartedAt=0L
                            running=false
                            saveTimerState(false,0L,remaining,0L,elapsedBeforePause,focusMinutes)
                        }
                    }){Text(if(running)T("বিরতি","Pause") else if(remaining>0L)T("আবার শুরু","Resume") else T("শুরু","Start"))}
                    TextButton(onClick={
                        running=false
                        remaining=0L
                        endAt=0L
                        timerStartedAt=0L
                        elapsedBeforePause=0L
                        scope.launch { saveTimerState(false,0L,0L,0L,0L,focusMinutes) }
                    }){Text(T("রিসেট","Reset"))}
                }
                Text(T("সম্পন্ন সেশন: ","Completed sessions: ")+sessions.count{it.isCompleted})
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("দিনলিপি","দিনলিপি"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Row { Text(T("দৈনিক পর্যালোচনা","Daily review"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={scope.launch{val date=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date());val existing=repository.getDailyReview(date);editingReviewId=existing?.id?:0;title=existing?.highlights.orEmpty();details=existing?.challenges.orEmpty();gratitude=existing?.gratitude.orEmpty();tomorrowPriority=existing?.tomorrowPriority.orEmpty();reviewMood=existing?.mood.orEmpty();dialog="review"}}){Text(T("আজ লিখুন","Write today"))} }
                Column { reviews.forEach { d -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Column(Modifier.padding(10.dp)){Text(d.localDate,color=MaterialTheme.colorScheme.onSurface);Text(T("আজকের ভালো দিক: ","Highlights: ")+d.highlights);Text(T("চ্যালেঞ্জ: ","Challenges: ")+d.challenges);Text(T("কৃতজ্ঞতা: ","Gratitude: ")+d.gratitude);Text(T("আগামীকাল: ","Tomorrow: ")+d.tomorrowPriority);if(d.mood.isNotBlank())Text(T("মনের অবস্থা: ","Mood: ")+d.mood);TextButton(onClick={scope.launch{editingReviewId=d.id;title=d.highlights;details=d.challenges;gratitude=d.gratitude;tomorrowPriority=d.tomorrowPriority;reviewMood=d.mood;dialog="review"}}){Text(T("সম্পাদনা","Edit"))}} } } }
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("প্রোফাইল","প্রোফাইল"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("প্রোফাইল","Profile"),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                OutlinedTextField(profileName,{profileName=it},label={Text(T("আপনার নাম","Your name"))},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(profileProfession,{profileProfession=it},label={Text(T("পেশা","Profession"))},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(profileEmail,{profileEmail=it},label={Text(T("ইমেইল (ঐচ্ছিক)","Email (optional)"))},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(profileEducation,{profileEducation=it},label={Text(T("শিক্ষাগত যোগ্যতা","Education"))},modifier=Modifier.fillMaxWidth())
                Text(T("দৈনিক কাজের সময়: $profileWorkHours ঘণ্টা","Daily work hours: $profileWorkHours hours"))
                Row { listOf(4,6,8,10,12).forEach { h -> FilterChip(selected=profileWorkHours==h,onClick={profileWorkHours=h},label={Text("$h")},modifier=Modifier.padding(end=4.dp)) } }
                Text(T("দৈনিক ফোকাস লক্ষ্য: $profileFocusGoal মিনিট","Daily focus goal: $profileFocusGoal minutes"))
                Row { listOf(60,90,120,180,240).forEach { m -> FilterChip(selected=profileFocusGoal==m,onClick={profileFocusGoal=m},label={Text("$m")},modifier=Modifier.padding(end=4.dp)) } }
                Button(onClick={
                    val name = profileName.trim()
                    if (name.isBlank()) Toast.makeText(context, if (isEnglish) "Enter your name" else "আপনার নাম লিখুন", Toast.LENGTH_SHORT).show()
                    else scope.launch {
                        runCatching { repository.saveProfile((profile ?: ProfileEntity()).copy(name=name, profession=profileProfession.trim(), email=profileEmail.trim(), education=profileEducation.trim(), dailyWorkHours=profileWorkHours, dailyFocusGoalMinutes=profileFocusGoal, updatedAt=System.currentTimeMillis())) }
                            .onSuccess { Toast.makeText(context, if (isEnglish) "Profile saved" else "প্রোফাইল সংরক্ষণ হয়েছে", Toast.LENGTH_SHORT).show() }
                            .onFailure { error -> Toast.makeText(context, (if (isEnglish) "Profile save failed: " else "প্রোফাইল সংরক্ষণ হয়নি: ") + (error.message ?: ""), Toast.LENGTH_LONG).show() }
                    }
                }){Text(T("সংরক্ষণ","Save"))}
                }
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("রিপোর্ট","রিপোর্ট"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                var reportPeriod by remember { mutableStateOf("সপ্তাহ") }
                val range = remember(reportPeriod) {
                    val end = Calendar.getInstance()
                    val start = (end.clone() as Calendar).apply {
                        if (reportPeriod == "মাস") add(Calendar.DAY_OF_YEAR, -29)
                        else add(Calendar.DAY_OF_YEAR, -6)
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }
                    start.timeInMillis to end.timeInMillis
                }
                val tasksDone by repository.completedTasksBetween(range.first, range.second).collectAsState(initial = 0)
                val habitDays by repository.completedHabitDaysBetween(range.first, range.second).collectAsState(initial = 0)
                val focusSeconds by repository.focusSecondsBetween(range.first, range.second).collectAsState(initial = 0L)
                Text(T("আপনার অগ্রগতির সারাংশ","Your progress summary"),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf("সপ্তাহ","মাস").forEach { period ->
                        FilterChip(selected=reportPeriod==period,onClick={reportPeriod=period},label={Text(if(period=="সপ্তাহ")T("গত ৭ দিন","Last 7 days") else T("গত ৩০ দিন","Last 30 days"))})
                    }
                }
                Card(Modifier.fillMaxWidth().padding(vertical=4.dp)) {
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(T("সময়ের ভিত্তিতে অগ্রগতি","Progress over time"),style=MaterialTheme.typography.titleMedium)
                        ReportMetric(T("সম্পন্ন কাজ","Completed tasks"),tasksDone.toString())
                        ReportMetric(T("সম্পন্ন অভ্যাস-দিন","Completed habit-days"),habitDays.toString())
                        ReportMetric(T("ফোকাস সময়","Focus time"),if(LocalAppEnglish.current)(focusSeconds/3600).toString()+"h "+((focusSeconds%3600)/60)+"m" else (focusSeconds/3600).toString()+" ঘণ্টা "+((focusSeconds%3600)/60)+" মিনিট")
                        Divider()
                        Text(T("সামগ্রিক অবস্থা","Overall summary"),style=MaterialTheme.typography.titleMedium)
                        ReportMetric(T("মোট অভ্যাস","Total habits"),habits.size.toString())
                        ReportMetric(T("সক্রিয় রুটিন","Active routines"),routines.count{it.isActive}.toString())
                        ReportMetric(T("সক্রিয় রিমাইন্ডার","Active reminders"),reminders.count{it.isEnabled}.toString())
                        ReportMetric(T("জার্নাল লেখা","Journal entries"),journals.size.toString())
                        ReportMetric(T("দৈনিক পর্যালোচনা","Daily reviews"),reviews.size.toString())
                        ReportMetric(T("সম্পন্ন ফোকাস সেশন","Completed focus sessions"),sessions.count{it.isCompleted}.toString())
                    }
                }
                Text(T("সময়ভিত্তিক হিসাব স্থানীয়ভাবে সংরক্ষিত কাজ, অভ্যাস ও ফোকাস সেশনের তথ্য থেকে তৈরি।","Time-based metrics are calculated from tasks, habits and focus sessions stored on this device."))
            
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("সেটিংস","সেটিংস"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T("অ্যাপ সেটিংস","App settings"),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                Text(T("ভাষা","Language"))
                Row { listOf("বাংলা","English").forEach { v -> FilterChip(selected=(settings?.language?: "বাংলা")==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(language=v,updatedAt=System.currentTimeMillis()))}},label={Text(v)},modifier=Modifier.padding(end=6.dp)) } }
                Text(T("থিম","Theme"))
                Row { listOf("system" to T("সিস্টেম","System"),"light" to T("লাইট","Light"),"dark" to T("ডার্ক","Dark")).forEach { (v,label) -> FilterChip(selected=(settings?.themeMode?: "system")==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(themeMode=v,updatedAt=System.currentTimeMillis()))}},label={Text(label)},modifier=Modifier.padding(end=6.dp)) } }
                Text(T("ডিফল্ট রিমাইন্ডার","Default reminder"))
                Row { listOf(5,10,15,30).forEach { v -> FilterChip(selected=(settings?.defaultReminderMinutes?:10)==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(defaultReminderMinutes=v,updatedAt=System.currentTimeMillis()))}},label={Text("$v "+T("মিনিট","minutes"))},modifier=Modifier.padding(end=4.dp)) } }
                Text(T("দৈনিক ফোকাস লক্ষ্য","Daily focus goal"))
                Row { listOf(60,90,120,180,240).forEach { v -> FilterChip(selected=(settings?.dailyFocusGoalMinutes?:120)==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(dailyFocusGoalMinutes=v,updatedAt=System.currentTimeMillis()))}},label={Text("$v "+T("মিনিট","min"))},modifier=Modifier.padding(end=4.dp)) } }
                Text(T("ফোকাস সেশনের সময়","Focus session length"))
                Row { listOf(25,30,45,60).forEach { v -> FilterChip(selected=(settings?.focusWorkMinutes?:25)==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(focusWorkMinutes=v,updatedAt=System.currentTimeMillis()))}},label={Text("$v "+T("মিনিট","min"))},modifier=Modifier.padding(end=4.dp)) } }
                Text(T("পছন্দগুলো এই ডিভাইসে সংরক্ষিত হচ্ছে।","Your preferences are saved on this device."))
                HorizontalDivider(Modifier.padding(vertical=10.dp))
                Text(T("ডেটা ব্যাকআপ ও পুনরুদ্ধার","Data backup and restore"), style=MaterialTheme.typography.titleMedium)
                Text(T("আপনার কাজ, লক্ষ্য, পরিকল্পনা, অভ্যাস, রিমাইন্ডার, জার্নাল ও অন্যান্য Life Management তথ্য JSON ফাইলে সংরক্ষণ করুন।","Save your tasks, goals, plans, habits, reminders, journal and other Life Management data in a JSON file."))
                Button(onClick={exportLauncher.launch("LifePilot-backup.json")}, modifier=Modifier.fillMaxWidth()) { Text(T("ব্যাকআপ ফাইল তৈরি করুন","Create backup file")) }
                OutlinedButton(onClick={restoreLauncher.launch(arrayOf("application/json","text/json"))}, modifier=Modifier.fillMaxWidth()) { Text(T("ব্যাকআপ থেকে পুনরুদ্ধার","Restore from backup")) }
                Text(T("সতর্কতা: পুনরুদ্ধার করলে বর্তমান Life Management তথ্য ব্যাকআপের তথ্য দিয়ে প্রতিস্থাপিত হবে। আগে বর্তমান তথ্যের ব্যাকআপ রাখুন।","Warning: Restoring replaces current Life Management data with the backup. Back up your current data first."), color=MaterialTheme.colorScheme.error, style=MaterialTheme.typography.bodySmall)
                }
            
            }
        }

    }
    if(showRestoreConfirm) AlertDialog(
        onDismissRequest={showRestoreConfirm=false;pendingRestoreUri=null},
        title={Text(T("ব্যাকআপ পুনরুদ্ধার করবেন?","Restore backup?"))},
        text={Text(T("এতে এই ডিভাইসের বর্তমান Life Management তথ্য মুছে ব্যাকআপের তথ্য বসানো হবে। আপনি কি নিশ্চিত?","This will replace the current Life Management data on this device with the backup. Continue?"))},
        confirmButton={TextButton(onClick={
            val uri=pendingRestoreUri
            showRestoreConfirm=false
            pendingRestoreUri=null
            if(uri!=null) scope.launch {
                val previousReminders = repository.allReminders.first()
                val previousRoutines = repository.allRoutines.first()
                previousReminders.forEach { HubReminderWork.cancel(context, it.id) }
                previousRoutines.forEach { RoutineReminderScheduler.cancel(context, it.id) }
                runCatching {
                    withContext(Dispatchers.IO) { LifePilotBackup.restore(context, app.database, uri) }
                }.onSuccess { count ->
                    repository.allReminders.first().forEach { HubReminderWork.schedule(context, it) }
                    repository.allRoutines.first().forEach { RoutineReminderScheduler.schedule(context, it) }
                    Toast.makeText(context, count.toString() + if (isEnglish) " records restored" else "টি রেকর্ড পুনরুদ্ধার হয়েছে", Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    previousReminders.forEach { HubReminderWork.schedule(context, it) }
                    previousRoutines.forEach { RoutineReminderScheduler.schedule(context, it) }
                    Toast.makeText(context, (if (isEnglish) "Restore failed: " else "পুনরুদ্ধার ব্যর্থ: ") + (error.message ?: ""), Toast.LENGTH_LONG).show()
                }
            }
        }){Text(T("হ্যাঁ, পুনরুদ্ধার করুন","Yes, restore"))}},
        dismissButton={TextButton(onClick={showRestoreConfirm=false;pendingRestoreUri=null}){Text(T("বাতিল","Cancel"))}}
    )
    if(dialog.isNotEmpty()) AlertDialog(
        onDismissRequest={dialog=""},
        title={Text(when(dialog){"habit"->T("নতুন অভ্যাস","New habit");"editHabit"->T("অভ্যাস সম্পাদনা","Edit habit");"routine"->T("নতুন রুটিন","New routine");"editRoutine"->T("রুটিন সম্পাদনা","Edit routine");"reminder"->T("নতুন রিমাইন্ডার","New reminder");"editReminder"->T("রিমাইন্ডার সম্পাদনা","Edit reminder");"journal"->T("জার্নাল লেখা","Journal entry");"editJournal"->T("জার্নাল সম্পাদনা","Edit journal entry");else->T("আজকের পর্যালোচনা","Today’s review")})},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title,{title=it},label={Text(T("শিরোনাম","Title"))})
            OutlinedTextField(details,{details=it},label={Text(T("বিবরণ","Description"))},minLines=3)
            if(dialog=="habit" || dialog=="editHabit") {
                Text(T("অভ্যাসের বিভাগ","Habit category"))
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("ব্যক্তিগত","স্বাস্থ্য","পড়াশোনা","কর্মজীবন","ইবাদত","অন্যান্য").forEach { v -> FilterChip(selected=habitCategory==v,onClick={habitCategory=v},label={Text(v)}) } }
                Text(T("পুনরাবৃত্তি","Frequency"))
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("প্রতিদিন","সাপ্তাহিক").forEach { v -> FilterChip(selected=habitFrequency==v,onClick={habitFrequency=v},label={Text(if(v=="প্রতিদিন")T("প্রতিদিন","Daily") else T("সাপ্তাহিক","Weekly"))}) } }
                Text(T("লক্ষ্যমাত্রা: $habitTargetCount","Target count: $habitTargetCount"))
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf(1,2,3,5,10).forEach { v -> FilterChip(selected=habitTargetCount==v,onClick={habitTargetCount=v},label={Text(v.toString())}) } }
            }
            if(dialog=="review") {
                OutlinedTextField(gratitude,{gratitude=it},label={Text(T("আজ কিসের জন্য কৃতজ্ঞ?","What are you grateful for?"))},minLines=2)
                OutlinedTextField(tomorrowPriority,{tomorrowPriority=it},label={Text(T("আগামীকালের অগ্রাধিকার","Tomorrow’s priority"))},minLines=2)
                OutlinedTextField(reviewMood,{reviewMood=it},label={Text(T("আজকের মনের অবস্থা","Today’s mood"))},singleLine=true)
            }
            if(dialog=="routine" || dialog=="editRoutine") {
                Text(T("রুটিনের ধরন","Routine frequency"))
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("প্রতিদিন","সাপ্তাহিক").forEach { v -> FilterChip(selected=routineFrequency==v,onClick={routineFrequency=v},label={Text(if(v=="প্রতিদিন")T("প্রতিদিন","Daily") else T("সাপ্তাহিক","Weekly"))}) } }
                if(routineFrequency=="সাপ্তাহিক") {
                    Text(T("যে দিনগুলোতে করবেন","Days of the week"))
                    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) { listOf("রবি","সোম","মঙ্গল","বুধ","বৃহস্পতি","শুক্র","শনি").forEachIndexed { index,day -> FilterChip(selected=(index+1) in routineDays,onClick={routineDays=if((index+1) in routineDays) routineDays-(index+1) else routineDays+(index+1)},label={Text(if(LocalAppEnglish.current) listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat")[index] else day)}) } }
                }
                OutlinedTextField(routineTime,{v-> if(v.length<=5) routineTime=v},label={Text(T("সময় (২৪ ঘণ্টা, যেমন 08:30)","Time (24-hour format, e.g. 08:30)"))},singleLine=true)
            }
            if(dialog=="journal"||dialog=="editJournal") {
                Text(T("নোটের ধরন","Note category"))
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("ব্যক্তিগত নোট","আইডিয়া","কাজ","পড়াশোনা","স্মরণীয়").forEach { v -> FilterChip(selected=journalCategory==v,onClick={journalCategory=v},label={Text(v)}) } }
                OutlinedTextField(details,{details=it},label={Text(T("লেখা","Entry"))},minLines=5)
                OutlinedTextField(journalMood,{journalMood=it},label={Text(T("মনের অবস্থা (ঐচ্ছিক)","Mood (optional)"))},singleLine=true)
                OutlinedTextField(journalTags,{journalTags=it},label={Text(T("ট্যাগ (কমা দিয়ে আলাদা করুন)","Tags (comma separated)"))},singleLine=true)
            }
            if(dialog=="reminder"||dialog=="editReminder") {
                OutlinedTextField(reminderDelayMinutes,{reminderDelayMinutes=it.filter{ch->ch.isDigit()}},label={Text(if(dialog=="reminder")T("কত মিনিট পরে","Minutes from now") else T("কত মিনিট পরে নতুন সময়","Minutes until new time"))})
                Text(T("পুনরাবৃত্তি","Repeat"))
                Row { listOf("একবার","প্রতিদিন","প্রতি সপ্তাহে","প্রতি মাসে").forEach { kind -> FilterChip(selected=reminderRepeatType==kind,onClick={reminderRepeatType=kind},label={Text(when(kind){"একবার"->T("একবার","Once");"প্রতিদিন"->T("প্রতিদিন","Daily");"প্রতি সপ্তাহে"->T("প্রতি সপ্তাহে","Weekly");else->T("প্রতি মাসে","Monthly")})},modifier=Modifier.padding(end=4.dp)) } }
            }
        }},
        confirmButton={TextButton(onClick={
            val action = dialog
            val savedTitle = title.trim()
            val savedDetails = details
            val savedGratitude = gratitude
            val savedTomorrowPriority = tomorrowPriority
            val savedMood = reviewMood
            val savedHabitCategory = habitCategory
            val savedHabitFrequency = habitFrequency
            val savedHabitTargetCount = habitTargetCount
            val savedHabitId = editingHabitId
            val savedRoutineFrequency = routineFrequency
            val savedRoutineDays = routineDays.toSet()
            val savedRoutineTime = routineTime
            val savedReminderMinutes = reminderDelayMinutes.toLongOrNull()
            val savedReminderRepeat = reminderRepeatType
            val savedReminderId = editingReminderId
            val savedJournalId = editingJournalId
            val savedJournalCategory = journalCategory
            val savedJournalMood = journalMood
            val savedJournalTags = journalTags
            val savedRoutineId = editingRoutineId
            val savedReviewId = editingReviewId
            val isReviewValid = action == "review" && (savedTitle.isNotBlank() || savedDetails.isNotBlank() || savedGratitude.isNotBlank() || savedTomorrowPriority.isNotBlank() || savedMood.isNotBlank())
            if (savedTitle.isBlank() && !isReviewValid) {
                Toast.makeText(context, if (isEnglish) "Please enter a title" else "শিরোনাম লিখুন", Toast.LENGTH_SHORT).show()
                return@TextButton
            }
            scope.launch {
                runCatching {
                    when (action) {
                        "habit" -> repository.insertHabit(HabitEntity(title=savedTitle, description=savedDetails, category=savedHabitCategory, frequency=savedHabitFrequency, targetCount=savedHabitTargetCount))
                        "editHabit" -> {
                            val current = habits.firstOrNull { it.id == savedHabitId } ?: throw IllegalStateException("Habit not found")
                            repository.updateHabit(current.copy(title=savedTitle, description=savedDetails, category=savedHabitCategory, frequency=savedHabitFrequency, targetCount=savedHabitTargetCount))
                        }
                        "routine", "editRoutine" -> {
                            val validTime = Regex("^(?:[01]?[0-9]|2[0-3]):[0-5][0-9]$").matches(savedRoutineTime)
                            if (!validTime || (savedRoutineFrequency != "প্রতিদিন" && savedRoutineDays.isEmpty())) throw IllegalArgumentException(if (isEnglish) "Enter a valid time and select at least one weekday" else "সময় ঠিকভাবে দিন এবং সাপ্তাহিক হলে অন্তত একটি দিন নির্বাচন করুন")
                            val days = if (savedRoutineFrequency == "সাপ্তাহিক") savedRoutineDays.sorted().joinToString(",") else ""
                            val current = routines.firstOrNull { it.id == savedRoutineId }
                            if (action == "editRoutine" && current != null) {
                                val changed = current.copy(title=savedTitle, description=savedDetails, frequency=savedRoutineFrequency, daysOfWeek=days, timeOfDay=savedRoutineTime, updatedAt=System.currentTimeMillis())
                                repository.updateRoutine(changed); RoutineReminderScheduler.schedule(context, changed)
                            } else {
                                val newRoutine = RoutineEntity(title=savedTitle, description=savedDetails, frequency=savedRoutineFrequency, daysOfWeek=days, timeOfDay=savedRoutineTime)
                                val id = repository.insertRoutine(newRoutine).toInt()
                                if (Build.VERSION.SDK_INT >= 33 && context is MainActivity) context.requestNotificationPermissionIfNeeded()
                                RoutineReminderScheduler.schedule(context, newRoutine.copy(id=id))
                            }
                        }
                        "reminder" -> {
                            val minutes = (savedReminderMinutes ?: 5L).coerceIn(1, 525600)
                            val item = ReminderEntity(title=savedTitle, message=savedDetails, triggerAt=System.currentTimeMillis()+minutes*60000L, repeatType=savedReminderRepeat)
                            val id = repository.insertReminder(item).toInt()
                            if (Build.VERSION.SDK_INT >= 33 && context is MainActivity) context.requestNotificationPermissionIfNeeded()
                            HubReminderWork.schedule(context, item.copy(id=id))
                        }
                        "editReminder" -> {
                            val current = repository.getReminder(savedReminderId) ?: throw IllegalStateException("Reminder not found")
                            val minutes = (savedReminderMinutes ?: 0L).coerceIn(0, 525600)
                            val changed = current.copy(title=savedTitle, message=savedDetails, triggerAt=System.currentTimeMillis()+minutes*60000L, repeatType=savedReminderRepeat, isEnabled=true, isCompleted=false, snoozedUntil=null, updatedAt=System.currentTimeMillis())
                            repository.updateReminder(changed); HubReminderWork.schedule(context, changed)
                        }
                        "journal" -> repository.insertJournalEntry(JournalEntity(title=savedTitle, content=savedDetails, category=savedJournalCategory, mood=savedJournalMood.trim(), tags=savedJournalTags.trim()))
                        "editJournal" -> {
                            val current = journals.firstOrNull { it.id == savedJournalId } ?: throw IllegalStateException("Journal entry not found")
                            repository.updateJournalEntry(current.copy(title=savedTitle, content=savedDetails, category=savedJournalCategory, mood=savedJournalMood.trim(), tags=savedJournalTags.trim(), updatedAt=System.currentTimeMillis()))
                        }
                        "review" -> {
                            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            val current = reviews.firstOrNull { it.id == savedReviewId }
                            repository.saveDailyReview((current ?: DailyReviewEntity(localDate=date)).copy(localDate=date, highlights=savedTitle, challenges=savedDetails, gratitude=savedGratitude, tomorrowPriority=savedTomorrowPriority, mood=savedMood, updatedAt=System.currentTimeMillis()))
                        }
                        else -> throw IllegalStateException("Unknown save action: $action")
                    }
                }.onSuccess {
                    dialog = ""
                    Toast.makeText(context, if (isEnglish) "Saved successfully" else "সফলভাবে সংরক্ষণ হয়েছে", Toast.LENGTH_SHORT).show()
                }.onFailure { error ->
                    Toast.makeText(context, (if (isEnglish) "Save failed: " else "সংরক্ষণ হয়নি: ") + (error.message ?: "অজানা সমস্যা"), Toast.LENGTH_LONG).show()
                }
            }
        }){Text(T("সংরক্ষণ","Save"))}},
        dismissButton={TextButton(onClick={dialog=""}){Text(T("বাতিল","Cancel"))}}
    )
}

private object HubReminderWork {
    fun schedule(context:Context,item:ReminderEntity) {
        if(!item.isEnabled||item.isCompleted){cancel(context,item.id);return}
        val delayMs=((item.snoozedUntil?:item.triggerAt)-System.currentTimeMillis()).coerceAtLeast(0L)
        val request=OneTimeWorkRequestBuilder<HubReminderWorker>().setInputData(workDataOf("reminderId" to item.id)).setInitialDelay(delayMs,TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("life-reminder-"+item.id,ExistingWorkPolicy.REPLACE,request)
    }
    fun cancel(context:Context,id:Int){WorkManager.getInstance(context).cancelUniqueWork("life-reminder-"+id)}
}

class HubReminderWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result {
        val id=inputData.getInt("reminderId",-1);if(id<1)return Result.failure()
        val app=applicationContext as LifePilotApplication
        val item=app.repository.getReminder(id)?:return Result.success()
        if(!item.isEnabled||item.isCompleted)return Result.success()
        val notificationAllowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(applicationContext,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
        if (!notificationAllowed) {
            // Do not mark a one-time reminder complete if Android has blocked its notification.
            return Result.retry()
        }
        if(notificationAllowed) {
            val english = app.repository.appSettings.first()?.language == "English"
            val manager=applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if(Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(
                NotificationChannel("life_reminders", if(english) "LifePilot reminders" else "LifePilot রিমাইন্ডার", NotificationManager.IMPORTANCE_DEFAULT)
            )
            val notification=NotificationCompat.Builder(applicationContext,"life_reminders")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(item.title)
                .setContentText(item.message.ifBlank { if(english) "It’s time for your scheduled reminder" else "নির্ধারিত সময় হয়েছে" })
                .setAutoCancel(true).build()
            manager.notify(100000+id,notification)
        }
        val nextAt = when(item.repeatType) {
            "প্রতিদিন" -> Calendar.getInstance().apply {
                timeInMillis = item.triggerAt
                do { add(Calendar.DAY_OF_YEAR, 1) } while (timeInMillis <= System.currentTimeMillis())
            }.timeInMillis
            "প্রতি সপ্তাহে" -> Calendar.getInstance().apply {
                timeInMillis = item.triggerAt
                do { add(Calendar.WEEK_OF_YEAR, 1) } while (timeInMillis <= System.currentTimeMillis())
            }.timeInMillis
            "প্রতি মাসে" -> Calendar.getInstance().apply {
                timeInMillis = item.triggerAt
                do { add(Calendar.MONTH, 1) } while (timeInMillis <= System.currentTimeMillis())
            }.timeInMillis
            else -> null
        }
        if(nextAt!=null) {
            val next=item.copy(triggerAt=nextAt,snoozedUntil=null,updatedAt=System.currentTimeMillis())
            app.repository.updateReminder(next)
            HubReminderWork.schedule(applicationContext,next)
        } else {
            app.repository.updateReminder(item.copy(isEnabled=false,isCompleted=true,updatedAt=System.currentTimeMillis()))
        }
        return Result.success()
    }
}
