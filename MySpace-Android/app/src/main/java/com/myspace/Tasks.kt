package com.myspace

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*

private val prioNames = listOf("Low", "Medium", "High")
private val remMins = listOf(-1, 0, 5, 10, 15, 30, 60)
private val remNames = listOf("None", "At time", "5 min", "10 min", "15 min", "30 min", "60 min")
private val repKeys = listOf("none", "daily", "weekly", "monthly")
private val repNames = listOf("Never", "Daily", "Weekly", "Monthly")

@Composable
fun Tabs(items: List<String>, sel: Int, onSel: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp)
    ) {
        items.forEachIndexed { i, s ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                    .background(if (i == sel) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { onSel(i) }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) { Text(s, fontWeight = if (i == sel) FontWeight.SemiBold else FontWeight.Normal) }
        }
    }
}

@Composable
fun Pick(opts: List<String>, sel: Int, onSel: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        opts.forEachIndexed { i, s ->
            Text(
                s, Modifier.clip(RoundedCornerShape(16.dp))
                    .background(if (i == sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSel(i) }.padding(horizontal = 12.dp, vertical = 7.dp),
                color = if (i == sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun NotesHome(vm: AppVm) {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Tabs(listOf("Notes", "Tasks"), tab) { tab = it }
        if (tab == 0) NotesScreen(vm) else TasksScreen(vm)
    }
}

private fun nextHour(): Long = Calendar.getInstance().apply {
    add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

@Composable
fun TasksScreen(vm: AppVm) {
    val tasks by vm.tasks.collectAsState()
    var editing by remember { mutableStateOf<Task?>(null) }
    val fmt = remember { SimpleDateFormat("EEE, d MMM · h:mm a", Locale.getDefault()) }
    val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
    val d0 = c.timeInMillis
    c.add(Calendar.DAY_OF_YEAR, 1); val d1 = c.timeInMillis
    val open = tasks.filter { !it.done }
    val groups = listOf(
        "Overdue" to open.filter { it.dueAt < d0 },
        "Today" to open.filter { it.dueAt in d0 until d1 },
        "Upcoming" to open.filter { it.dueAt >= d1 },
        "Completed" to tasks.filter { it.done }.sortedByDescending { it.completedAt ?: 0L }
    )
    Box(Modifier.fillMaxSize()) {
        if (tasks.isEmpty()) Empty("No tasks yet", "Tap + to add a task with a reminder.")
        else LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            groups.forEach { (h, l) ->
                if (l.isNotEmpty()) {
                    item(key = "h-$h") {
                        Text(h, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            color = if (h == "Overdue") Color(0xFFE03131) else MaterialTheme.colorScheme.primary)
                    }
                    items(l, key = { it.id }) { t -> TaskRow(t, fmt, { vm.toggleTask(t) }, { editing = t }) }
                }
            }
        }
        FloatingActionButton({ editing = Task(title = "", dueAt = nextHour(), reminderMin = 0) }, Modifier.align(Alignment.BottomEnd).padding(20.dp)) {
            Icon(Icons.Default.Add, "New task")
        }
    }
    editing?.let { t ->
        TaskDialog(t, tasks.any { it.id == t.id },
            onSave = { vm.saveTask(it); editing = null },
            onDelete = { vm.deleteTask(t.id); editing = null },
            onDismiss = { editing = null })
    }
}

@Composable
private fun TaskRow(t: Task, fmt: SimpleDateFormat, onToggle: () -> Unit, onClick: () -> Unit) {
    val overdue = !t.done && t.dueAt < System.currentTimeMillis()
    Card(Modifier.fillMaxWidth().clickable { onClick() }, border = BorderStroke(1.dp, Color(0x22000000))) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(t.done, { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium,
                    textDecoration = if (t.done) TextDecoration.LineThrough else null)
                if (t.description.isNotBlank()) Text(t.description, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Text(
                    fmt.format(Date(t.dueAt)) + (if (t.reminderMin >= 0) " · Reminder" else "") + (if (t.repeat != "none") " · Repeats" else ""),
                    color = if (overdue) Color(0xFFE03131) else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                prioNames[t.priority.coerceIn(0, 2)], style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp),
                color = if (t.priority == 2) Color(0xFFE03131) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TaskDialog(t: Task, exists: Boolean, onSave: (Task) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(t.title) }
    var desc by remember { mutableStateOf(t.description) }
    var cat by remember { mutableStateOf(t.category) }
    var due by remember { mutableLongStateOf(t.dueAt) }
    var pr by remember { mutableIntStateOf(t.priority) }
    var rem by remember { mutableIntStateOf(maxOf(0, remMins.indexOf(t.reminderMin))) }
    var rep by remember { mutableIntStateOf(maxOf(0, repKeys.indexOf(t.repeat))) }
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exists) "Edit task" else "New task") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(desc, { desc = it }, label = { Text("Description (optional)") }, maxLines = 3)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({
                        val c = Calendar.getInstance().apply { timeInMillis = due }
                        android.app.DatePickerDialog(ctx, { _, y, m, d ->
                            due = Calendar.getInstance().apply { timeInMillis = due; set(y, m, d) }.timeInMillis
                        }, c[Calendar.YEAR], c[Calendar.MONTH], c[Calendar.DAY_OF_MONTH]).show()
                    }) { Text(dateFmt.format(Date(due))) }
                    OutlinedButton({
                        val c = Calendar.getInstance().apply { timeInMillis = due }
                        android.app.TimePickerDialog(ctx, { _, h, m ->
                            due = Calendar.getInstance().apply { timeInMillis = due; set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0) }.timeInMillis
                        }, c[Calendar.HOUR_OF_DAY], c[Calendar.MINUTE], false).show()
                    }) { Text(timeFmt.format(Date(due))) }
                }
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                Pick(prioNames, pr) { pr = it }
                Text("Remind me", style = MaterialTheme.typography.labelMedium)
                Pick(remNames, rem) { rem = it }
                Text("Repeat", style = MaterialTheme.typography.labelMedium)
                Pick(repNames, rep) { rep = it }
                OutlinedTextField(cat, { cat = it }, label = { Text("Category (optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                onSave(t.copy(title = title.trim(), description = desc.trim(), category = cat.trim(), dueAt = due,
                    priority = pr, reminderMin = remMins[rem], repeat = repKeys[rep]))
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (exists) TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun ProgressScreen(vm: AppVm) {
    val tasks by vm.tasks.collectAsState()
    val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
    val d0 = c.timeInMillis
    c.add(Calendar.DAY_OF_YEAR, 1); val d1 = c.timeInMillis
    c.timeInMillis = d0; c.set(Calendar.DAY_OF_MONTH, 1); val m0 = c.timeInMillis
    c.add(Calendar.MONTH, 1); val m1 = c.timeInMillis
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Progress", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        ProgressCard("Today", tasks.filter { it.dueAt in d0 until d1 })
        ProgressCard("This month", tasks.filter { it.dueAt in m0 until m1 })
        if (tasks.isEmpty()) Empty("No activity yet", "Add tasks in Notes > Tasks to see your progress.")
    }
}

@Composable
fun ProgressCard(label: String, list: List<Task>) {
    val done = list.count { it.done }
    val pct = if (list.isEmpty()) 0f else done.toFloat() / list.size
    Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0x22000000))) {
        Column(Modifier.padding(16.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = { pct }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Text("$done of ${list.size} tasks completed", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("MySpace 0.3.0", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton({
            Reminders.notify(ctx, Task(title = "Test reminder", description = "Notifications are working", dueAt = System.currentTimeMillis()))
        }) { Text("Send test notification") }
        Text("Appearance follows your phone's light/dark setting.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
