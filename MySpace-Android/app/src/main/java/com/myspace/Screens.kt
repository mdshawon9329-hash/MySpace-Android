package com.myspace

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToLong

private val ink = Color(0xFF16162A)
private val palette = listOf(Color.White, Color(0xFFFFF1B8), Color(0xFFD5F5E3), Color(0xFFDCEBFF), Color(0xFFE4DDFB), Color(0xFFFFDDE1))

fun money(poisha: Long) = "৳ " + String.format(Locale.US, "%,.2f", poisha / 100.0)

@Composable
fun Empty(title: String, sub: String) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun InfoScreen(title: String, text: String) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------- Notes (Google Keep style) ----------
@Composable
fun NotesScreen(vm: AppVm) {
    val notes by vm.notes.collectAsState()
    var q by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Note?>(null) }
    val list = notes.filter { q.isBlank() || it.title.contains(q, true) || it.body.contains(q, true) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(28.dp),
                placeholder = { Text("Search your notes") }, leadingIcon = { Icon(Icons.Default.Search, null) }
            )
            Spacer(Modifier.height(12.dp))
            if (list.isEmpty()) Empty("No notes yet", "Tap + to capture your first note.")
            else LazyVerticalStaggeredGrid(
                StaggeredGridCells.Fixed(2), verticalItemSpacing = 10.dp,
                horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 90.dp)
            ) {
                items(list, key = { it.id }) { n ->
                    Card(
                        Modifier.fillMaxWidth().clickable { editing = n },
                        colors = CardDefaults.cardColors(containerColor = palette[n.color.coerceIn(0, palette.lastIndex)]),
                        border = BorderStroke(1.dp, Color(0x22000000))
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            if (n.pinned) Text("Pinned", color = Color(0xFF4F46E5), style = MaterialTheme.typography.labelSmall)
                            if (n.title.isNotBlank()) Text(n.title, color = ink, fontWeight = FontWeight.SemiBold)
                            if (n.body.isNotBlank()) Text(n.body, color = ink, maxLines = 8, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        FloatingActionButton({ editing = Note() }, Modifier.align(Alignment.BottomEnd).padding(20.dp)) {
            Icon(Icons.Default.Add, "New note")
        }
    }
    editing?.let { n ->
        NoteDialog(n, notes.any { it.id == n.id },
            onSave = { vm.saveNote(it); editing = null },
            onDelete = { vm.deleteNote(n.id); editing = null },
            onDismiss = { editing = null })
    }
}

@Composable
fun NoteDialog(n: Note, exists: Boolean, onSave: (Note) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var t by remember { mutableStateOf(n.title) }
    var b by remember { mutableStateOf(n.body) }
    var c by remember { mutableStateOf(n.color) }
    var p by remember { mutableStateOf(n.pinned) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exists) "Edit note" else "New note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(t, { t = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(b, { b = it }, label = { Text("Note") }, minLines = 4, maxLines = 8)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEachIndexed { i, col ->
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(col)
                                .border(if (i == c) 2.dp else 1.dp, if (i == c) MaterialTheme.colorScheme.primary else Color.LightGray, CircleShape)
                                .clickable { c = i }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(p, { p = it }); Text("Pin this note") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(n.copy(title = t.trim(), body = b.trim(), color = c, pinned = p)) },
                enabled = t.isNotBlank() || b.isNotBlank()) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (exists) TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

// ---------- Cash Flow ----------
@Composable
fun CashScreen(vm: AppVm) {
    val tx by vm.txns.collectAsState()
    val income = tx.filter { it.type == "income" }.sumOf { it.amount }
    val expense = tx.filter { it.type == "expense" }.sumOf { it.amount }
    var adding by remember { mutableStateOf<String?>(null) }
    val fmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Cash Flow", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0x22000000))) {
                Column(Modifier.padding(16.dp)) {
                    Text("Available balance", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(income - expense), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Income", money(income), Modifier.weight(1f))
                Stat("Expenses", money(expense), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button({ adding = "income" }, Modifier.weight(1f)) { Text("Add income") }
                OutlinedButton({ adding = "expense" }, Modifier.weight(1f)) { Text("Add expense") }
            }
        }
        item { Text("Recent transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        if (tx.isEmpty()) item { Empty("No transactions yet", "Record income or expenses to get started.") }
        else items(tx, key = { it.id }) { t ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.title, fontWeight = FontWeight.Medium)
                    Text("${t.category} · ${fmt.format(Date(t.date))}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    (if (t.type == "income") "+" else "-") + money(t.amount), fontWeight = FontWeight.SemiBold,
                    color = if (t.type == "income") Color(0xFF2B8A3E) else MaterialTheme.colorScheme.onSurface
                )
                IconButton({ vm.deleteTxn(t.id) }) { Icon(Icons.Default.Delete, "Delete transaction") }
            }
        }
    }
    adding?.let { type -> TxnDialog(type, { vm.saveTxn(it); adding = null }, { adding = null }) }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier, border = BorderStroke(1.dp, Color(0x22000000))) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun TxnDialog(type: String, onSave: (Txn) -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("") }
    val poisha = amount.toDoubleOrNull()?.let { (it * 100).roundToLong() } ?: 0L
    val label = if (type == "income") "Income" else "Expense"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $label") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (৳)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(cat, { cat = it }, label = { Text("Category") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = poisha > 0, onClick = {
                onSave(Txn(type = type, title = title.trim().ifBlank { label }, amount = poisha, category = cat.trim().ifBlank { "Other" }))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
