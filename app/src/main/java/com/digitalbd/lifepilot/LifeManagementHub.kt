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
    var tab by remember { mutableStateOf("অভ্যাস") }
    var dialog by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var editingReminderId by remember { mutableIntStateOf(0) }
    var reminderDelayMinutes by remember { mutableStateOf("5") }
    var reminderRepeatType by remember { mutableStateOf("একবার") }
    var focusMinutes by remember { mutableIntStateOf(25) }
    LaunchedEffect(profile) { if (profile != null && tab == "প্রোফাইল") { title = profile!!.name; details = profile!!.profession } }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    val app = context.applicationContext as LifePilotApplication
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { LifePilotBackup.export(context, app.database, uri) } }
                .onSuccess { Toast.makeText(context, "ব্যাকআপ ফাইল সংরক্ষণ হয়েছে", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(context, "ব্যাকআপ ব্যর্থ: " + it.message, Toast.LENGTH_LONG).show() }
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
                val actualMs = (elapsedBeforePause + (completedAt - timerStartedAt - elapsedBeforePause.coerceAtMost(completedAt - timerStartedAt))).coerceAtLeast(0L)
                running = false
                repository.insertFocusSession(FocusSessionEntity(
                    plannedDurationMinutes = focusMinutes,
                    actualDurationSeconds = (focusMinutes * 60L).coerceAtMost(actualMs / 1000L).toInt(),
                    startedAt = timerStartedAt,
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
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Life Management",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onSurface)
        Text("অভ্যাস, রুটিন, রিমাইন্ডার ও ব্যক্তিগত অগ্রগতি")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            listOf("অভ্যাস","রুটিন","রিমাইন্ডার","জার্নাল","ফোকাস","দিনলিপি","প্রোফাইল","রিপোর্ট","সেটিংস").forEach {
                if(tab==it) Button(onClick={tab=it},contentPadding=PaddingValues(7.dp)){Text(it)}
                else TextButton(onClick={tab=it},contentPadding=PaddingValues(7.dp)){Text(it)}
            }
        }
        when(tab) {
            "অভ্যাস" -> {
                Row { Text("দৈনিক অভ্যাস",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";dialog="habit"}){Text("+ যোগ")} }
                LazyColumn { items(habits,key={it.id}) { h -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Row(Modifier.padding(8.dp)){Column(Modifier.weight(1f)){Text(h.title,color=MaterialTheme.colorScheme.onSurface);Text(h.frequency)};TextButton(onClick={scope.launch{val c=java.util.Calendar.getInstance();c.set(11,0);c.set(12,0);c.set(13,0);c.set(14,0);val start=c.timeInMillis;c.add(java.util.Calendar.DAY_OF_YEAR,1);val end=c.timeInMillis;val existing=repository.getHabitLogForDay(h.id,start,end);if(existing==null)repository.insertHabitLog(HabitLogEntity(habitId=h.id,date=start,completedCount=h.targetCount,isCompleted=true))else repository.insertHabitLog(existing.copy(completedCount=h.targetCount,isCompleted=true,updatedAt=System.currentTimeMillis()))}}){Text("আজ সম্পন্ন")};TextButton(onClick={scope.launch{repository.deleteHabit(h)}}){Text("মুছুন")}}} } }
            }
            "রুটিন" -> {
                Row { Text("রুটিন",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";dialog="routine"}){Text("+ যোগ")} }
                LazyColumn { items(routines,key={it.id}) { r -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Row(Modifier.padding(8.dp)){Column(Modifier.weight(1f)){Text(r.title,color=MaterialTheme.colorScheme.onSurface);Text(r.frequency+" "+r.timeOfDay)};TextButton(onClick={scope.launch{repository.updateRoutine(r.copy(isActive=!r.isActive,updatedAt=System.currentTimeMillis()))}}){Text(if(r.isActive)"বন্ধ" else "চালু")};TextButton(onClick={scope.launch{repository.deleteRoutine(r)}}){Text("মুছুন")}}} } }
            }
            "রিমাইন্ডার" -> {
                Row { Text("রিমাইন্ডার",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";editingReminderId=0;reminderDelayMinutes="5";reminderRepeatType="একবার";dialog="reminder"}){Text("+ যোগ") } }
                LazyColumn { items(reminders,key={it.id}) { r -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Column(Modifier.padding(8.dp)){Text(r.title,color=MaterialTheme.colorScheme.onSurface);Text(SimpleDateFormat("dd MMM, hh:mm a",Locale("bn","BD")).format(Date(r.snoozedUntil?:r.triggerAt)));Text("ধরন: "+r.repeatType);Row {TextButton(onClick={title=r.title;details=r.message;editingReminderId=r.id;reminderDelayMinutes="5";reminderRepeatType=r.repeatType;dialog="editReminder"}){Text("সম্পাদনা")};TextButton(onClick={scope.launch{val changed=r.copy(isEnabled=!r.isEnabled,updatedAt=System.currentTimeMillis());repository.updateReminder(changed);HubReminderWork.schedule(context,changed)}}){Text(if(r.isEnabled)"বন্ধ" else "চালু")};TextButton(onClick={scope.launch{val changed=r.copy(isCompleted=true,isEnabled=false,snoozedUntil=null,updatedAt=System.currentTimeMillis());repository.updateReminder(changed);HubReminderWork.cancel(context,r.id)}}){Text("সম্পন্ন")};TextButton(onClick={scope.launch{repository.deleteReminder(r);HubReminderWork.cancel(context,r.id)}}){Text("মুছুন")}};Row {listOf(5,10,30).forEach { m -> TextButton(onClick={scope.launch{val changed=r.copy(isEnabled=true,isCompleted=false,snoozedUntil=System.currentTimeMillis()+m*60000L,updatedAt=System.currentTimeMillis());repository.updateReminder(changed);HubReminderWork.schedule(context,changed)}}){Text("$m মিনিট পরে")}}}}} } }
            }
            "জার্নাল" -> {
                Row { Text("জার্নাল",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";dialog="journal"}){Text("+ লেখা")} }
                LazyColumn { items(journals,key={it.id}) { j -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Column(Modifier.padding(10.dp)){Text(j.title,color=MaterialTheme.colorScheme.onSurface);Text(j.content);TextButton(onClick={scope.launch{repository.deleteJournalEntry(j)}}){Text("মুছুন")}}} } }
            }
            "ফোকাস" -> {
                Text("ফোকাস টাইমার",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                Text("%02d:%02d".format(remaining/60000,(remaining%60000)/1000),style=MaterialTheme.typography.displayMedium)
                Row { listOf(25,45,60).forEach { m -> OutlinedButton(onClick={
                    if(!running) scope.launch {
                        focusMinutes=m
                        remaining=m*60000L
                        endAt=0L
                        timerStartedAt=0L
                        elapsedBeforePause=0L
                        saveTimerState(false,0L,remaining,0L,0L,m)
                    }
                },modifier=Modifier.padding(end=3.dp)){Text(m.toString()+" মিনিট")} } }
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
                            elapsedBeforePause=(now-timerStartedAt).coerceAtLeast(0L)
                            running=false
                            saveTimerState(false,0L,remaining,timerStartedAt,elapsedBeforePause,focusMinutes)
                        }
                    }){Text(if(running)"বিরতি" else if(remaining>0L)"আবার শুরু" else "শুরু")}
                    TextButton(onClick={
                        running=false
                        remaining=0L
                        endAt=0L
                        timerStartedAt=0L
                        elapsedBeforePause=0L
                        scope.launch { saveTimerState(false,0L,0L,0L,0L,focusMinutes) }
                    }){Text("রিসেট")}
                }
                Text("সম্পন্ন সেশন: "+sessions.count{it.isCompleted})
            }
            "দিনলিপি" -> {
                Row { Text("দৈনিক পর্যালোচনা",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);Button(onClick={title="";details="";dialog="review"}){Text("আজ লিখুন")} }
                LazyColumn { items(reviews,key={it.id}) { d -> Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Column(Modifier.padding(10.dp)){Text(d.localDate,color=MaterialTheme.colorScheme.onSurface);Text(d.highlights);Text("আগামীকাল: "+d.tomorrowPriority)}} } }
            }
            "প্রোফাইল" -> {
                Text("প্রোফাইল",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                OutlinedTextField(title,{title=it},label={Text("আপনার নাম")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(details,{details=it},label={Text("পেশা")},modifier=Modifier.fillMaxWidth())
                Button(onClick={scope.launch{repository.saveProfile((profile?:ProfileEntity()).copy(name=title,profession=details,updatedAt=System.currentTimeMillis()))}}){Text("সংরক্ষণ")}
            }
            "রিপোর্ট" -> {
                Text("আপনার অগ্রগতির সারাংশ",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                Card(Modifier.fillMaxWidth().padding(vertical=4.dp)){Column(Modifier.padding(12.dp)){Text("অভ্যাস: "+habits.size);Text("সক্রিয় রুটিন: "+routines.count{it.isActive});Text("রিমাইন্ডার: "+reminders.count{it.isEnabled});Text("জার্নাল লেখা: "+journals.size);Text("দৈনিক পর্যালোচনা: "+reviews.size);Text("সম্পন্ন ফোকাস সেশন: "+sessions.count{it.isCompleted});Text("ফোকাস সময়: "+sessions.filter{it.isCompleted}.sumOf{it.actualDurationSeconds}/60+" মিনিট")}}
                Text("এগুলো এই ডিভাইসে সংরক্ষিত তথ্যের ভিত্তিতে গণনা করা হয়েছে।")
            }
            "সেটিংস" -> {
                Text("অ্যাপ সেটিংস",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurface)
                Text("ভাষা")
                Row { listOf("বাংলা","English").forEach { v -> FilterChip(selected=(settings?.language?: "বাংলা")==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(language=v,updatedAt=System.currentTimeMillis()))}},label={Text(v)},modifier=Modifier.padding(end=6.dp)) } }
                Text("থিম")
                Row { listOf("system" to "সিস্টেম","light" to "লাইট","dark" to "ডার্ক").forEach { (v,label) -> FilterChip(selected=(settings?.themeMode?: "system")==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(themeMode=v,updatedAt=System.currentTimeMillis()))}},label={Text(label)},modifier=Modifier.padding(end=6.dp)) } }
                Text("ডিফল্ট রিমাইন্ডার")
                Row { listOf(5,10,15,30).forEach { v -> FilterChip(selected=(settings?.defaultReminderMinutes?:10)==v,onClick={scope.launch{repository.saveAppSettings((settings?:AppSettingsEntity()).copy(defaultReminderMinutes=v,updatedAt=System.currentTimeMillis()))}},label={Text("$v মিনিট")},modifier=Modifier.padding(end=4.dp)) } }
                Text("ফোকাস লক্ষ্য: ${settings?.dailyFocusGoalMinutes?:120} মিনিট/দিন")
                Text("পছন্দগুলো এই ডিভাইসে সংরক্ষিত হচ্ছে।")
                HorizontalDivider(Modifier.padding(vertical=10.dp))
                Text("ডেটা ব্যাকআপ ও পুনরুদ্ধার", style=MaterialTheme.typography.titleMedium)
                Text("আপনার কাজ, লক্ষ্য, পরিকল্পনা, অভ্যাস, রিমাইন্ডার, জার্নাল ও অন্যান্য Life Management তথ্য JSON ফাইলে সংরক্ষণ করুন।")
                Button(onClick={exportLauncher.launch("LifePilot-backup.json")}, modifier=Modifier.fillMaxWidth()) { Text("ব্যাকআপ ফাইল তৈরি করুন") }
                OutlinedButton(onClick={restoreLauncher.launch(arrayOf("application/json","text/json"))}, modifier=Modifier.fillMaxWidth()) { Text("ব্যাকআপ থেকে পুনরুদ্ধার") }
                Text("সতর্কতা: পুনরুদ্ধার করলে বর্তমান Life Management তথ্য ব্যাকআপের তথ্য দিয়ে প্রতিস্থাপিত হবে। আগে বর্তমান তথ্যের ব্যাকআপ রাখুন।", color=MaterialTheme.colorScheme.error, style=MaterialTheme.typography.bodySmall)
            }
        }
    }
    if(showRestoreConfirm) AlertDialog(
        onDismissRequest={showRestoreConfirm=false;pendingRestoreUri=null},
        title={Text("ব্যাকআপ পুনরুদ্ধার করবেন?")},
        text={Text("এতে এই ডিভাইসের বর্তমান Life Management তথ্য মুছে ব্যাকআপের তথ্য বসানো হবে। আপনি কি নিশ্চিত?")},
        confirmButton={TextButton(onClick={
            val uri=pendingRestoreUri
            showRestoreConfirm=false
            pendingRestoreUri=null
            if(uri!=null) scope.launch {
                val previousReminders = repository.allReminders.first()
                previousReminders.forEach { HubReminderWork.cancel(context, it.id) }
                runCatching {
                    withContext(Dispatchers.IO) { LifePilotBackup.restore(context, app.database, uri) }
                }.onSuccess { count ->
                    repository.allReminders.first().forEach { HubReminderWork.schedule(context, it) }
                    Toast.makeText(context, count.toString() + "টি রেকর্ড পুনরুদ্ধার হয়েছে", Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    previousReminders.forEach { HubReminderWork.schedule(context, it) }
                    Toast.makeText(context, "পুনরুদ্ধার ব্যর্থ: " + error.message, Toast.LENGTH_LONG).show()
                }
            }
        }){Text("হ্যাঁ, পুনরুদ্ধার করুন")}},
        dismissButton={TextButton(onClick={showRestoreConfirm=false;pendingRestoreUri=null}){Text("বাতিল")}}
    )
    if(dialog.isNotEmpty()) AlertDialog(
        onDismissRequest={dialog=""},
        title={Text(when(dialog){"habit"->"নতুন অভ্যাস";"routine"->"নতুন রুটিন";"reminder"->"নতুন রিমাইন্ডার";"editReminder"->"রিমাইন্ডার সম্পাদনা";"journal"->"জার্নাল লেখা";else->"আজকের পর্যালোচনা"})},
        text={Column { OutlinedTextField(title,{title=it},label={Text("শিরোনাম")});OutlinedTextField(details,{details=it},label={Text("বিবরণ")},minLines=3);if(dialog=="reminder"||dialog=="editReminder"){OutlinedTextField(reminderDelayMinutes,{reminderDelayMinutes=it.filter{ch->ch.isDigit()}},label={Text(if(dialog=="reminder")"কত মিনিট পরে" else "কত মিনিট পরে নতুন সময়")});Text("পুনরাবৃত্তি");Row { listOf("একবার","প্রতিদিন","প্রতি সপ্তাহে","প্রতি মাসে").forEach { kind -> FilterChip(selected=reminderRepeatType==kind,onClick={reminderRepeatType=kind},label={Text(kind)},modifier=Modifier.padding(end=4.dp)) } }}}},
        confirmButton={TextButton(onClick={
            if(title.isNotBlank()) scope.launch {
                when(dialog) {
                    "habit"->repository.insertHabit(HabitEntity(title=title,description=details))
                    "routine"->repository.insertRoutine(RoutineEntity(title=title,description=details))
                    "reminder"->{val minutes=reminderDelayMinutes.toLongOrNull()?.coerceIn(1,525600)?:5L;val at=System.currentTimeMillis()+minutes*60000L;val item=ReminderEntity(title=title,message=details,triggerAt=at,repeatType=reminderRepeatType);val id=repository.insertReminder(item).toInt();HubReminderWork.schedule(context,item.copy(id=id))}
                    "editReminder"->{val current=repository.getReminder(editingReminderId);if(current!=null){val minutes=reminderDelayMinutes.toLongOrNull()?.coerceIn(0,525600)?:0L;val changed=current.copy(title=title,message=details,triggerAt=System.currentTimeMillis()+minutes*60000L,repeatType=reminderRepeatType,snoozedUntil=null,updatedAt=System.currentTimeMillis());repository.updateReminder(changed);HubReminderWork.schedule(context,changed)}}
                    "journal"->repository.insertJournalEntry(JournalEntity(title=title,content=details))
                    "review"->{val date=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date());repository.saveDailyReview(DailyReviewEntity(localDate=date,highlights=title,challenges=details))}
                }
            }
            dialog=""
        }){Text("সংরক্ষণ")}},
        dismissButton={TextButton(onClick={dialog=""}){Text("বাতিল")}}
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
        if(notificationAllowed) {
            val manager=applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel("life_reminders","LifePilot রিমাইন্ডার",NotificationManager.IMPORTANCE_DEFAULT))
            val notification=NotificationCompat.Builder(applicationContext,"life_reminders").setSmallIcon(R.drawable.ic_notification).setContentTitle(item.title).setContentText(item.message.ifBlank{"নির্ধারিত সময় হয়েছে"}).setAutoCancel(true).build()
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
