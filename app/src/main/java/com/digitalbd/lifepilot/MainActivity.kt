package com.digitalbd.lifepilot

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF172B4D)
private val Gold = Color(0xFFD5A52A)
private val Page = Color(0xFFF4F6FA)
internal val LocalAppEnglish = staticCompositionLocalOf { false }

@Composable
internal fun T(bangla: String, english: String): String = if (LocalAppEnglish.current) english else bangla

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    override fun onStart() {
        super.onStart()
        FirebaseAuth.getInstance().currentUser
            ?.takeIf { it.isEmailVerified }
            ?.let { FirebaseCloudBackupScheduler.schedule(this, it.uid) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val repository = (application as LifePilotApplication).repository
        setContent {
            val appSettings by repository.appSettings.collectAsState(initial = null)
            val darkMode = when(appSettings?.themeMode ?: "system") {
                "dark" -> true
                "light" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val scheme = if(darkMode) darkColorScheme(
                primary = Color(0xFFB7C8E8),
                secondary = Gold,
                background = Color(0xFF101827),
                surface = Color(0xFF1B2638),
                onBackground = Color(0xFFF2F4F8),
                onSurface = Color(0xFFF2F4F8)
            ) else lightColorScheme(
                primary = Navy,
                secondary = Gold,
                background = Page,
                surface = Color.White
            )
            CompositionLocalProvider(LocalAppEnglish provides (appSettings?.language == "English")) {
                MaterialTheme(colorScheme = scheme) {
                    Surface(Modifier.fillMaxSize(), color = scheme.background) {
                        FirebaseAccountGate(repository) { LifePilotApp(repository, this) }
                    }
                }
            }
        }
    }
}

private enum class AppSection { HOME, TASKS, GOALS, PLANNER, LEARNING, MORE }

@Composable
private fun LifePilotApp(repository: LifePilotRepository, activity: MainActivity) {
    var section by remember { mutableStateOf(AppSection.HOME) }
    val tasks by repository.allTasks.collectAsState(initial = emptyList())
    val goals by repository.allGoals.collectAsState(initial = emptyList())
    val planner by repository.allPlannerItems.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showTaskDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showPlannerDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text("LifePilot", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(T("আপনার জীবন, আপনার পরিকল্পনা, আপনার অগ্রগতি","Your life, your plans, your progress"), color = Color(0xFFE6EAF2))
            Spacer(Modifier.height(8.dp))
            Text(SimpleDateFormat("EEEE, dd MMMM yyyy", if (LocalAppEnglish.current) Locale.US else Locale("bn", "BD")).format(Date()), color = Gold)
        }
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 6.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AppSection.entries.forEach { item ->
                if (section == item) Button(onClick = { section = item }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)) { Text(when(item){AppSection.HOME->T("আজ","Today");AppSection.TASKS->T("কাজ","Tasks");AppSection.GOALS->T("লক্ষ্য","Goals");AppSection.PLANNER->T("পরিকল্পনা","Planner");AppSection.LEARNING->T("শেখা","Learn");AppSection.MORE->T("আরও","More")}) }
                else TextButton(onClick = { section = item }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)) { Text(when(item){AppSection.HOME->T("আজ","Today");AppSection.TASKS->T("কাজ","Tasks");AppSection.GOALS->T("লক্ষ্য","Goals");AppSection.PLANNER->T("পরিকল্পনা","Planner");AppSection.LEARNING->T("শেখা","Learn");AppSection.MORE->T("আরও","More")}, color = MaterialTheme.colorScheme.onSurface) }
            }
        }
        when (section) {
            AppSection.HOME -> DashboardContent(tasks, goals, planner, { section = AppSection.TASKS }, { section = AppSection.GOALS }, { section = AppSection.PLANNER })
            AppSection.TASKS -> TasksContent(tasks, { showTaskDialog = true }, { task -> scope.launch { repository.updateTask(task.copy(isCompleted = !task.isCompleted, completedAt = if (!task.isCompleted) System.currentTimeMillis() else null)) } }, { task -> scope.launch { repository.deleteTask(task) } })
            AppSection.GOALS -> GoalsContent(goals = goals, repository = repository, onAdd = { showGoalDialog = true }, onDelete = { goal -> scope.launch { repository.deleteGoal(goal) } })
            AppSection.PLANNER -> PlannerContent(planner, { showPlannerDialog = true }, { item -> scope.launch { val changed = item.copy(isCompleted = !item.isCompleted); repository.updatePlannerItem(changed); if (changed.isCompleted) PlannerReminderScheduler.cancel(activity, item.id) else if (item.reminderMinutes != null) PlannerReminderScheduler.schedule(activity, item.id, item.startAt - item.reminderMinutes * 60_000L) } }, { item -> scope.launch { repository.deletePlannerItem(item); PlannerReminderScheduler.cancel(activity, item.id) } })
            AppSection.LEARNING -> LearningCareerContent(repository)
            AppSection.MORE -> LifeManagementHub(repository, activity)
        }
    }
    if (showTaskDialog) AddItemDialog(T("নতুন কাজ","New task"), T("কাজের নাম","Task name"), { showTaskDialog = false }) { title -> scope.launch { repository.insertTask(TaskEntity(title = title.trim())) }; showTaskDialog = false }
    if (showGoalDialog) AddItemDialog(T("নতুন লক্ষ্য","New goal"), T("লক্ষ্যের নাম","Goal name"), { showGoalDialog = false }) { title -> scope.launch { repository.insertGoal(GoalEntity(title = title.trim())) }; showGoalDialog = false }
    if (showPlannerDialog) AddPlannerDialog(activity, { showPlannerDialog = false }) { title, description, startAt, reminder ->
        scope.launch {
            val id = repository.insertPlannerItem(PlannerEntity(title = title.trim(), description = description.trim(), startAt = startAt, reminderMinutes = reminder)).toInt()
            if (reminder >= 0) {
                activity.requestNotificationPermissionIfNeeded()
                PlannerReminderScheduler.schedule(activity, id, startAt - reminder * 60_000L)
            }
        }
        showPlannerDialog = false
    }
}

@Composable
private fun DashboardContent(tasks: List<TaskEntity>, goals: List<GoalEntity>, planner: List<PlannerEntity>, onTasks: () -> Unit, onGoals: () -> Unit, onPlanner: () -> Unit) {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
    val dayStart = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, 1)
    val dayEnd = cal.timeInMillis
    val todayTasks = tasks.filter { (it.dueDate ?: it.createdAt) in dayStart until dayEnd }
    val completed = todayTasks.count { it.isCompleted }
    val todayPlans = planner.filter { it.startAt in dayStart until dayEnd }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text(T("আপনার দিনটি গুছিয়ে নিন","Organize your day"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(T("ছোট ছোট অগ্রগতিই বড় পরিবর্তন আনে।","Small steps lead to big changes."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SummaryCard(T("আজকের কাজ","Today’s tasks"), todayTasks.size.toString(), Modifier.weight(1f)); SummaryCard(T("সম্পন্ন","Completed"), completed.toString(), Modifier.weight(1f)); SummaryCard(T("বাকি","Remaining"), (todayTasks.size-completed).toString(), Modifier.weight(1f)) } }
        item { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(T("আজকের কাজের অগ্রগতি","Today’s task progress"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface); Text(if (todayTasks.isEmpty()) T("আজকের জন্য কোনো কাজ নেই।","No tasks scheduled for today.") else T("আপনি ${todayTasks.size}টির মধ্যে ${completed}টি কাজ সম্পন্ন করেছেন।","You completed ${completed} of ${todayTasks.size} tasks.")); Text(T("অগ্রগতি: ${if (todayTasks.isEmpty()) 0 else completed * 100 / todayTasks.size}%","Progress: ${if (todayTasks.isEmpty()) 0 else completed * 100 / todayTasks.size}%")); Button(onClick = onTasks, modifier = Modifier.fillMaxWidth()) { Text(T("কাজগুলো দেখুন","View tasks")) } } } }
        item { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(T("আপনার লক্ষ্য","Your goals"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface); Text(T("সক্রিয় লক্ষ্য: ${goals.count { it.status == "চলমান" }}টি","Active goals: ${goals.count { it.status == "চলমান" }}")); OutlinedButton(onClick = onGoals, modifier = Modifier.fillMaxWidth()) { Text(T("লক্ষ্য ব্যবস্থাপনা","Manage goals")) } } } }
        item { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(T("আজকের পরিকল্পনা","Today’s plan"), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold); Text(T("${todayPlans.size}টি নির্ধারিত বিষয়","${todayPlans.size} scheduled items")); OutlinedButton(onClick = onPlanner, modifier = Modifier.fillMaxWidth()) { Text(T("পরিকল্পনা দেখুন","View planner")) } } } }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(value, color = Gold, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(label, color = Color.White, style = MaterialTheme.typography.bodySmall) } }
}

@Composable
private fun TasksContent(tasks: List<TaskEntity>, onAdd: () -> Unit, onToggle: (TaskEntity) -> Unit, onDelete: (TaskEntity) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) { Text(T("আমার কাজ","My tasks"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Button(onClick = onAdd) { Text(T("+ কাজ","+ Task")) } }
        Spacer(Modifier.height(10.dp))
        if (tasks.isEmpty()) Text(T("কোনো কাজ নেই। + কাজ চাপ দিয়ে প্রথম কাজটি যোগ করুন।","No tasks yet. Tap + Task to add your first one."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(tasks, key = { it.id }) { task -> Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = task.isCompleted, onCheckedChange = { onToggle(task) }); Column(Modifier.weight(1f)) { Text(task.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface); Text(if (task.isCompleted) T("সম্পন্ন","Completed") else "${task.category} • ${task.priority}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; TextButton(onClick = { onDelete(task) }) { Text(T("মুছুন","Delete")) } } } } }
    }
}

@Composable
private fun GoalsContent(goals: List<GoalEntity>, repository: LifePilotRepository, onAdd: () -> Unit, onDelete: (GoalEntity) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(T("আমার লক্ষ্য","My goals"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(onClick = onAdd) { Text(T("+ লক্ষ্য","+ Goal")) }
        }
        Spacer(Modifier.height(10.dp))
        if (goals.isEmpty()) Text(T("এখনো কোনো লক্ষ্য যোগ করা হয়নি। একটি লক্ষ্য লিখে শুরু করুন।","No goals yet. Add a goal to get started."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(goals, key = { it.id }) { goal -> GoalCard(goal, repository, { onDelete(goal) }) } }
    }
}

@Composable
private fun GoalCard(goal: GoalEntity, repository: LifePilotRepository, onDelete: () -> Unit) {
    val milestones by repository.observeMilestones(goal.id).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showMilestoneDialog by remember { mutableStateOf(false) }
    var milestoneTitle by remember { mutableStateOf("") }
    var milestoneDescription by remember { mutableStateOf("") }
    val completedCount = milestones.count { it.isCompleted }
    val progress = if (milestones.isEmpty()) goal.progress else completedCount * 100 / milestones.size
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(goal.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Text("$progress%") }
            LinearProgressIndicator(progress = { progress.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth())
            if (milestones.isNotEmpty()) {
                Text(T("মাইলফলক: $completedCount/${milestones.size}টি সম্পন্ন","Milestones: $completedCount of ${milestones.size} completed"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                milestones.forEach { milestone ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = milestone.isCompleted, onCheckedChange = { checked -> scope.launch { repository.updateMilestone(milestone.copy(isCompleted = checked, completedAt = if (checked) System.currentTimeMillis() else null)) } })
                        Text(milestone.title, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                        TextButton(onClick = { scope.launch { repository.deleteMilestone(milestone) } }) { Text(T("মুছুন","Delete")) }
                    }
                }
            } else Text(T("ছোট ধাপে ভাগ করতে মাইলফলক যোগ করুন।","Break this goal into smaller milestones."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { milestoneTitle = ""; milestoneDescription = ""; showMilestoneDialog = true }) { Text(T("+ মাইলফলক","+ Milestone")) }
                TextButton(onClick = onDelete) { Text(T("লক্ষ্য মুছুন","Delete goal")) }
            }
        }
    }
    if (showMilestoneDialog) AlertDialog(
        onDismissRequest = { showMilestoneDialog = false },
        title = { Text(T("নতুন মাইলফলক","New milestone")) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(milestoneTitle, { milestoneTitle = it }, label = { Text(T("মাইলফলকের নাম","Milestone name")) }, singleLine = true)
            OutlinedTextField(milestoneDescription, { milestoneDescription = it }, label = { Text(T("বিবরণ (ঐচ্ছিক)","Description (optional)")) }, minLines = 2)
        } },
        confirmButton = { TextButton(enabled = milestoneTitle.isNotBlank(), onClick = { scope.launch { repository.insertMilestone(MilestoneEntity(goalId = goal.id, title = milestoneTitle.trim(), description = milestoneDescription.trim(), sortOrder = milestones.size)) }; showMilestoneDialog = false }) { Text(T("সংরক্ষণ","Save")) } },
        dismissButton = { TextButton(onClick = { showMilestoneDialog = false }) { Text(T("বাতিল","Cancel")) } }
    )
}

private fun localDayStart(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

@Composable
private fun PlannerContent(items: List<PlannerEntity>, onAdd: () -> Unit, onToggle: (PlannerEntity) -> Unit, onDelete: (PlannerEntity) -> Unit) {
    var selectedDay by remember { mutableLongStateOf(localDayStart(System.currentTimeMillis())) }
    var visibleMonth by remember {
        mutableLongStateOf(Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis)
    }
    val month = Calendar.getInstance().apply { timeInMillis = visibleMonth }
    val monthTitle = SimpleDateFormat("MMMM yyyy", if (LocalAppEnglish.current) Locale.US else Locale("bn", "BD")).format(Date(visibleMonth))
    val firstDay = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val offset = firstDay.get(Calendar.DAY_OF_WEEK) % 7
    val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells: List<Int?> = List(offset) { null } + (1..daysInMonth).map { it }
    val weeks = cells.chunked(7).map { row -> row + List(7 - row.size) { null } }
    val selectedItems = items.filter { localDayStart(it.startAt) == selectedDay }.sortedBy { it.startAt }
    val selectedLabel = SimpleDateFormat("EEEE, dd MMMM yyyy", if (LocalAppEnglish.current) Locale.US else Locale("bn", "BD")).format(Date(selectedDay))
    val weekLabels = if (LocalAppEnglish.current) listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri") else listOf("শনি", "রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র")
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(T("পরিকল্পনা ও ক্যালেন্ডার", "Planner & calendar"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(onClick = onAdd) { Text(T("+ যোগ", "+ Add")) }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                val c = Calendar.getInstance().apply { timeInMillis = visibleMonth; add(Calendar.MONTH, -1) }
                visibleMonth = c.timeInMillis
                selectedDay = localDayStart(c.timeInMillis)
            }) { Text("‹ " + T("আগের", "Prev")) }
            Text(monthTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = {
                val c = Calendar.getInstance().apply { timeInMillis = visibleMonth; add(Calendar.MONTH, 1) }
                visibleMonth = c.timeInMillis
                selectedDay = localDayStart(c.timeInMillis)
            }) { Text(T("পরের", "Next") + " ›") }
        }
        Row(Modifier.fillMaxWidth()) {
            weekLabels.forEach { label -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    val dayTimestamp = day?.let {
                        Calendar.getInstance().apply { timeInMillis = visibleMonth; set(Calendar.DAY_OF_MONTH, it) }.timeInMillis
                    }
                    val count = dayTimestamp?.let { stamp -> items.count { localDayStart(it.startAt) == localDayStart(stamp) } } ?: 0
                    val selected = dayTimestamp != null && localDayStart(dayTimestamp) == selectedDay
                    Box(Modifier.weight(1f).height(42.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            Surface(
                                onClick = { selectedDay = localDayStart(dayTimestamp!!) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ) {
                                Column(Modifier.fillMaxSize().padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text(day.toString(), color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                                    if (count > 0) Text("•", color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(selectedLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
            Text("\${selectedItems.size} " + T("টি পরিকল্পনা", "items"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selectedItems.isEmpty()) {
            Text(T("এই দিনে কোনো পরিকল্পনা নেই।", "No plans for this day."), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(selectedItems, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = item.isCompleted, onCheckedChange = { onToggle(item) })
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                Text(SimpleDateFormat("hh:mm a", if (LocalAppEnglish.current) Locale.US else Locale("bn", "BD")).format(Date(item.startAt)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                Text(if (item.isCompleted) T("সম্পন্ন", "Completed") else T("রিমাইন্ডার: \${item.reminderMinutes ?: 0} মিনিট আগে", "Reminder: \${item.reminderMinutes ?: 0} minutes before"), style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { onDelete(item) }) { Text(T("মুছুন", "Delete")) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPlannerDialog(activity: MainActivity, onDismiss: () -> Unit, onSave: (String, String, Long, Int) -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startAt by remember { mutableLongStateOf(System.currentTimeMillis() + 3_600_000L) }
    var reminder by remember { mutableIntStateOf(10) }
    val dateText = SimpleDateFormat("dd MMM yyyy", if (LocalAppEnglish.current) Locale.US else Locale("bn", "BD")).format(Date(startAt))
    val timeText = SimpleDateFormat("hh:mm a", if (LocalAppEnglish.current) Locale.US else Locale("bn", "BD")).format(Date(startAt))
    AlertDialog(onDismissRequest = onDismiss, title = { Text(T("নতুন পরিকল্পনা","New plan")) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text(T("কাজ/অনুষ্ঠানের নাম","Task or event name")) }, singleLine = true)
            OutlinedTextField(description, { description = it }, label = { Text(T("বিবরণ (ঐচ্ছিক)","Description (optional)")) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val c = Calendar.getInstance().apply { timeInMillis = startAt }
                    DatePickerDialog(activity, { _, y, m, d -> c.set(y,m,d); startAt = c.timeInMillis }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                }) { Text(dateText) }
                OutlinedButton(onClick = {
                    val c = Calendar.getInstance().apply { timeInMillis = startAt }
                    TimePickerDialog(activity, { _, h, m -> c.set(Calendar.HOUR_OF_DAY,h); c.set(Calendar.MINUTE,m); c.set(Calendar.SECOND,0); startAt = c.timeInMillis }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
                }) { Text(timeText) }
            }
            Text(T("রিমাইন্ডার কত আগে?","How early should the reminder be?"), color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0, 5, 10, 30, 60).forEach { min -> if (reminder == min) Button(onClick = { reminder = min }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(if (min == 0) T("সময়মতো","At time") else "${min}m") } else OutlinedButton(onClick = { reminder = min }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(if (min == 0) T("সময়মতো","At time") else "${min}m") } }
            }
        }
    }, confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onSave(title, description, startAt, reminder) }, enabled = title.isNotBlank()) { Text(T("সংরক্ষণ","Save")) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(T("বাতিল","Cancel")) } })
}

@Composable
private fun AddItemDialog(title: String, label: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(value, { value = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }, confirmButton = { TextButton(onClick = { if (value.isNotBlank()) onSave(value) }, enabled = value.isNotBlank()) { Text(T("সংরক্ষণ","Save")) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(T("বাতিল","Cancel")) } })
}