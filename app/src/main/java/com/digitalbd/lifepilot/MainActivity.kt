package com.digitalbd.lifepilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF172B4D)
private val Gold = Color(0xFFD5A52A)
private val Page = Color(0xFFF4F6FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as LifePilotApplication).repository
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize(), color = Page) {
                    LifePilotApp(repository)
                }
            }
        }
    }
}

private enum class AppSection(val label: String) {
    HOME("আজ"), TASKS("কাজ"), GOALS("লক্ষ্য")
}

@Composable
private fun LifePilotApp(repository: LifePilotRepository) {
    var section by remember { mutableStateOf(AppSection.HOME) }
    val tasks by repository.allTasks.collectAsState(initial = emptyList())
    val goals by repository.allGoals.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showTaskDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().background(Navy).padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Text("LifePilot", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("আপনার জীবন, আপনার পরিকল্পনা, আপনার অগ্রগতি", color = Color(0xFFE6EAF2))
            Spacer(Modifier.height(10.dp))
            Text(SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("bn", "BD")).format(Date()), color = Gold)
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppSection.entries.forEach { item ->
                if (section == item) Button(onClick = { section = item }, modifier = Modifier.weight(1f)) { Text(item.label) }
                else OutlinedButton(onClick = { section = item }, modifier = Modifier.weight(1f)) { Text(item.label) }
            }
        }
        when (section) {
            AppSection.HOME -> DashboardContent(tasks, goals, { section = AppSection.TASKS }, { section = AppSection.GOALS })
            AppSection.TASKS -> TasksContent(
                tasks,
                { showTaskDialog = true },
                { task -> scope.launch {
                    repository.updateTask(task.copy(
                        isCompleted = !task.isCompleted,
                        completedAt = if (!task.isCompleted) System.currentTimeMillis() else null
                    ))
                } },
                { task -> scope.launch { repository.deleteTask(task) } }
            )
            AppSection.GOALS -> GoalsContent(
                goals,
                { showGoalDialog = true },
                { goal -> scope.launch {
                    repository.updateGoal(goal.copy(
                        progress = (goal.progress + 10).coerceAtMost(100),
                        updatedAt = System.currentTimeMillis()
                    ))
                } },
                { goal -> scope.launch { repository.deleteGoal(goal) } }
            )
        }
    }

    if (showTaskDialog) AddItemDialog("নতুন কাজ", "কাজের নাম", { showTaskDialog = false }) { title ->
        scope.launch { repository.insertTask(TaskEntity(title = title.trim())) }
        showTaskDialog = false
    }
    if (showGoalDialog) AddItemDialog("নতুন লক্ষ্য", "লক্ষ্যের নাম", { showGoalDialog = false }) { title ->
        scope.launch { repository.insertGoal(GoalEntity(title = title.trim())) }
        showGoalDialog = false
    }
}

@Composable
private fun DashboardContent(
    tasks: List<TaskEntity>,
    goals: List<GoalEntity>,
    onTasks: () -> Unit,
    onGoals: () -> Unit
) {
    val completed = tasks.count { it.isCompleted }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("আপনার দিনটি গুছিয়ে নিন", color = Navy, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("ছোট ছোট অগ্রগতিই বড় পরিবর্তন আনে।", color = Color.DarkGray)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard("মোট কাজ", tasks.size.toString(), Modifier.weight(1f))
                SummaryCard("সম্পন্ন", completed.toString(), Modifier.weight(1f))
                SummaryCard("বাকি", (tasks.size - completed).toString(), Modifier.weight(1f))
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("আজকের কাজের অগ্রগতি", fontWeight = FontWeight.SemiBold, color = Navy)
                    Text(if (tasks.isEmpty()) "এখনো কোনো কাজ যোগ করা হয়নি।" else "আপনি ${tasks.size}টির মধ্যে ${completed}টি কাজ সম্পন্ন করেছেন।")
                    Text("অগ্রগতি: ${if (tasks.isEmpty()) 0 else completed * 100 / tasks.size}%")
                    Button(onClick = onTasks, modifier = Modifier.fillMaxWidth()) { Text("কাজগুলো দেখুন") }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("আপনার লক্ষ্য", fontWeight = FontWeight.SemiBold, color = Navy)
                    Text("সক্রিয় লক্ষ্য: ${goals.count { it.status == "চলমান" }}টি")
                    OutlinedButton(onClick = onGoals, modifier = Modifier.fillMaxWidth()) { Text("লক্ষ্য ব্যবস্থাপনা") }
                }
            }
        }
        item {
            Text("শুরু করার পরামর্শ", fontWeight = FontWeight.SemiBold, color = Navy)
            Text("১. আজকের সবচেয়ে গুরুত্বপূর্ণ একটি কাজ লিখুন।\n২. একটি বাস্তবসম্মত লক্ষ্য নির্ধারণ করুন।\n৩. কাজ শেষ হলে পাশে টিক দিন।")
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, color = Gold, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TasksContent(
    tasks: List<TaskEntity>,
    onAdd: () -> Unit,
    onToggle: (TaskEntity) -> Unit,
    onDelete: (TaskEntity) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("আমার কাজ", color = Navy, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(onClick = onAdd) { Text("+ কাজ") }
        }
        Spacer(Modifier.height(10.dp))
        if (tasks.isEmpty()) Text("কোনো কাজ নেই। + কাজ চাপ দিয়ে প্রথম কাজটি যোগ করুন।", color = Color.DarkGray)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tasks, key = { it.id }) { task ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = task.isCompleted, onCheckedChange = { onToggle(task) })
                        Column(Modifier.weight(1f)) {
                            Text(task.title, fontWeight = FontWeight.SemiBold, color = Navy)
                            Text(if (task.isCompleted) "সম্পন্ন" else "${task.category} • ${task.priority}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                        TextButton(onClick = { onDelete(task) }) { Text("মুছুন") }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsContent(
    goals: List<GoalEntity>,
    onAdd: () -> Unit,
    onProgress: (GoalEntity) -> Unit,
    onDelete: (GoalEntity) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("আমার লক্ষ্য", color = Navy, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(onClick = onAdd) { Text("+ লক্ষ্য") }
        }
        Spacer(Modifier.height(10.dp))
        if (goals.isEmpty()) Text("এখনো কোনো লক্ষ্য যোগ করা হয়নি। একটি লক্ষ্য লিখে শুরু করুন।", color = Color.DarkGray)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(goals, key = { it.id }) { goal ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(goal.title, color = Navy, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${goal.progress}%")
                        }
                        Text("অগ্রগতি বাড়াতে +১০% চাপুন")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onProgress(goal) }, enabled = goal.progress < 100) { Text("+১০%") }
                            TextButton(onClick = { onDelete(goal) }) { Text("মুছুন") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddItemDialog(title: String, label: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value, { value = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            TextButton(onClick = { if (value.isNotBlank()) onSave(value) }, enabled = value.isNotBlank()) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
