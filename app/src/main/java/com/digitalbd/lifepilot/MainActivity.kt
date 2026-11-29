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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF172B4D)
private val Gold = Color(0xFFD5A52A)
private val Page = Color(0xFFF4F6FA)

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = scheme.background) { LifePilotApp(repository, this) }
            }
        }
    }
}

private enum class AppSection(val label: String) { HOME("আজ"), TASKS("কাজ"), GOALS("লক্ষ্য"), PLANNER("পরিকল্পনা"), MORE("আরও") }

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
            Text("আপনার জীবন, আপনার পরিকল্পনা, আপনার অগ্রগতি", color = Color(0xFFE6EAF2))
            Spacer(Modifier.height(8.dp))
            Text(SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("bn", "BD")).format(Date()), color = Gold)
        }
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 6.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AppSection.entries.forEach { item ->
                if (section == item) Button(onClick = { section = item }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)) { Text(item.label) }
                else TextButton(onClick = { section = item }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)) { Text(item.label, color = MaterialTheme.colorScheme.onSurface) }
            }
        }
        when (section) {
            AppSection.HOME -> DashboardContent(tasks, goals, planner, { section = AppSection.TASKS }, { section = AppSection.GOALS }, { section = AppSection.PLANNER })
            AppSection.TASKS -> TasksContent(tasks, { showTaskDialog = true }, { task -> scope.launch { repository.updateTask(task.copy(isCompleted = !task.isCompleted, completedAt = if (!task.isCompleted) System.currentTimeMillis() else null)) } }, { task -> scope.launch { repository.deleteTask(task) } })
            AppSection.GOALS -> GoalsContent(goals = goals, repository = repository, onAdd = { showGoalDialog = true }, onDelete = { goal -> scope.launch { repository.deleteGoal(goal) } })
            AppSection.PLANNER -> PlannerContent(planner, { showPlannerDialog = true }, { item -> scope.launch { repository.updatePlannerItem(item.copy(isCompleted = !item.isCompleted)); if (!item.isCompleted) PlannerReminderScheduler.cancel(activity, item.id) } }, { item -> scope.launch { repository.deletePlannerItem(item); PlannerReminderScheduler.cancel(activity, item.id) } })
            AppSection.MORE -> LifeManagementHub(repository, activity)
        }
    }
    if (showTaskDialog) AddItemDialog("নতুন কাজ", "কাজের নাম", { showTaskDialog = false }) { title -> scope.launch { repository.insertTask(TaskEntity(title = title.trim())) }; showTaskDialog = false }
    if (showGoalDialog) AddItemDialog("নতুন লক্ষ্য", "লক্ষ্যের নাম", { showGoalDialog = false }) { title -> scope.launch { repository.insertGoal(GoalEntity(title = title.trim())) }; showGoalDialog = false }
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
        item { Text("আপনার দিনটি গুছিয়ে নিন", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text("ছোট ছোট অগ্রগতিই বড় পরিবর্তন আনে।", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SummaryCard("আজকের কাজ", todayTasks.size.toString(), Modifier.weight(1f)); SummaryCard("সম্পন্ন", completed.toString(), Modifier.weight(1f)); SummaryCard("বাকি", (todayTasks.size-completed).toString(), Modifier.weight(1f)) } }
        item { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("আজকের কাজের অগ্রগতি", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface); Text(if (todayTasks.isEmpty()) "আজকের জন্য কোনো কাজ নেই।" else "আপনি ${todayTasks.size}টির মধ্যে ${completed}টি কাজ সম্পন্ন করেছেন।"); Text("অগ্রগতি: ${if (todayTasks.isEmpty()) 0 else completed * 100 / todayTasks.size}%"); Button(onClick = onTasks, modifier = Modifier.fillMaxWidth()) { Text("কাজগুলো দেখুন") } } } }
        item { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("আপনার লক্ষ্য", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface); Text("সক্রিয় লক্ষ্য: ${goals.count { it.status == "চলমান" }}টি"); OutlinedButton(onClick = onGoals, modifier = Modifier.fillMaxWidth()) { Text("লক্ষ্য ব্যবস্থাপনা") } } } }
        item { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("আজকের পরিকল্পনা", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold); Text("${todayPlans.size}টি নির্ধারিত বিষয়"); OutlinedButton(onClick = onPlanner, modifier = Modifier.fillMaxWidth()) { Text("পরিকল্পনা দেখুন") } } } }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(value, color = Gold, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(label, color = Color.White, style = MaterialTheme.typography.bodySmall) } }
}

@Composable
private fun TasksContent(tasks: List<TaskEntity>, onAdd: () -> Unit, onToggle: (TaskEntity) -> Unit, onDelete: (TaskEntity) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) { Text("আমার কাজ", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Button(onClick = onAdd) { Text("+ কাজ") } }
        Spacer(Modifier.height(10.dp))
        if (tasks.isEmpty()) Text("কোনো কাজ নেই। + কাজ চাপ দিয়ে প্রথম কাজটি যোগ করুন।", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(tasks, key = { it.id }) { task -> Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = task.isCompleted, onCheckedChange = { onToggle(task) }); Column(Modifier.weight(1f)) { Text(task.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface); Text(if (task.isCompleted) "সম্পন্ন" else "${task.category} • ${task.priority}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; TextButton(onClick = { onDelete(task) }) { Text("মুছুন") } } } } }
    }
}

@Composable
private fun GoalsContent(goals: List<GoalEntity>, repository: LifePilotRepository, onAdd: () -> Unit, onDelete: (GoalEntity) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("আমার লক্ষ্য", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(onClick = onAdd) { Text("+ লক্ষ্য") }
        }
        Spacer(Modifier.height(10.dp))
        if (goals.isEmpty()) Text("এখনো কোনো লক্ষ্য যোগ করা হয়নি। একটি লক্ষ্য লিখে শুরু করুন।", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text("মাইলফলক: $completedCount/${milestones.size}টি সম্পন্ন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                milestones.forEach { milestone ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = milestone.isCompleted, onCheckedChange = { checked -> scope.launch { repository.updateMilestone(milestone.copy(isCompleted = checked, completedAt = if (checked) System.currentTimeMillis() else null)) } })
                        Text(milestone.title, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                        TextButton(onClick = { scope.launch { repository.deleteMilestone(milestone) } }) { Text("মুছুন") }
                    }
                }
            } else Text("ছোট ধাপে ভাগ করতে মাইলফলক যোগ করুন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { milestoneTitle = ""; milestoneDescription = ""; showMilestoneDialog = true }) { Text("+ মাইলফলক") }
                TextButton(onClick = onDelete) { Text("লক্ষ্য মুছুন") }
            }
        }
    }
    if (showMilestoneDialog) AlertDialog(
        onDismissRequest = { showMilestoneDialog = false },
        title = { Text("নতুন মাইলফলক") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(milestoneTitle, { milestoneTitle = it }, label = { Text("মাইলফলকের নাম") }, singleLine = true)
            OutlinedTextField(milestoneDescription, { milestoneDescription = it }, label = { Text("বিবরণ (ঐচ্ছিক)") }, minLines = 2)
        } },
        confirmButton = { TextButton(enabled = milestoneTitle.isNotBlank(), onClick = { scope.launch { repository.insertMilestone(MilestoneEntity(goalId = goal.id, title = milestoneTitle.trim(), description = milestoneDescription.trim(), sortOrder = milestones.size)) }; showMilestoneDialog = false }) { Text("সংরক্ষণ") } },
        dismissButton = { TextButton(onClick = { showMilestoneDialog = false }) { Text("বাতিল") } }
    )
}

@Composable
private fun PlannerContent(items: List<PlannerEntity>, onAdd: () -> Unit, onToggle: (PlannerEntity) -> Unit, onDelete: (PlannerEntity) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) { Text("পরিকল্পনা ও রিমাইন্ডার", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Button(onClick = onAdd) { Text("+ যোগ") } }
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) Text("এখনো কোনো পরিকল্পনা নেই। সময় নির্ধারণ করে রিমাইন্ডার যোগ করুন।", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) { items(items, key = { it.id }) { item -> Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(item.isCompleted, { onToggle(item) }); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(item.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold); Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("bn", "BD")).format(Date(item.startAt)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall); Text(if (item.isCompleted) "সম্পন্ন" else "রিমাইন্ডার: ${item.reminderMinutes ?: 0} মিনিট আগে", style = MaterialTheme.typography.bodySmall) }; TextButton(onClick = { onDelete(item) }) { Text("মুছুন") } } } } }
    }
}

@Composable
private fun AddPlannerDialog(activity: MainActivity, onDismiss: () -> Unit, onSave: (String, String, Long, Int) -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startAt by remember { mutableLongStateOf(System.currentTimeMillis() + 3_600_000L) }
    var reminder by remember { mutableIntStateOf(10) }
    val dateText = SimpleDateFormat("dd MMM yyyy", Locale("bn", "BD")).format(Date(startAt))
    val timeText = SimpleDateFormat("hh:mm a", Locale("bn", "BD")).format(Date(startAt))
    AlertDialog(onDismissRequest = onDismiss, title = { Text("নতুন পরিকল্পনা") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("কাজ/অনুষ্ঠানের নাম") }, singleLine = true)
            OutlinedTextField(description, { description = it }, label = { Text("বিবরণ (ঐচ্ছিক)") })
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
            Text("রিমাইন্ডার কত আগে?", color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0, 5, 10, 30, 60).forEach { min -> if (reminder == min) Button(onClick = { reminder = min }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(if (min == 0) "সময়মতো" else "${min}মি") } else OutlinedButton(onClick = { reminder = min }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(if (min == 0) "সময়মতো" else "${min}মি") } }
            }
        }
    }, confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onSave(title, description, startAt, reminder) }, enabled = title.isNotBlank()) { Text("সংরক্ষণ") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } })
}

@Composable
private fun AddItemDialog(title: String, label: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(value, { value = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }, confirmButton = { TextButton(onClick = { if (value.isNotBlank()) onSave(value) }, enabled = value.isNotBlank()) { Text("সংরক্ষণ") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } })
}