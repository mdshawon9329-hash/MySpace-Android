package com.myspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToLong

@Composable
fun CashScreen(vm: AppVm) {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Cash Flow", Modifier.padding(start = 20.dp, top = 16.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Tabs(listOf("Overview", "To receive", "To pay"), tab) { tab = it }
        when (tab) {
            0 -> CashOverview(vm) { tab = it }
            1 -> DebtList(vm, "receivable")
            else -> DebtList(vm, "payable")
        }
    }
}

@Composable
fun DebtList(vm: AppVm, kind: String) {
    val all by vm.debts.collectAsState()
    val pays by vm.payments.collectAsState()
    val list = all.filter { it.kind == kind }
    val receive = kind == "receivable"
    var adding by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Debt?>(null) }
    val fmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    fun paid(d: Debt) = pays.filter { it.debtId == d.id }.sumOf { it.amount }
    val outstanding = list.sumOf { maxOf(0L, it.amount - paid(it)) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0x22000000))) {
                Column(Modifier.padding(16.dp)) {
                    Text(if (receive) "Total to receive" else "Total to pay", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(outstanding), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Button({ adding = true }, Modifier.fillMaxWidth()) { Text(if (receive) "Add receivable" else "Add payable") } }
        if (list.isEmpty()) item {
            Empty(if (receive) "Nobody owes you yet" else "You owe nothing", "Add an entry to track it here.")
        } else items(list, key = { it.id }) { d ->
            val p = paid(d)
            val rem = d.amount - p
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0x22000000))) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.person, fontWeight = FontWeight.SemiBold)
                            if (d.note.isNotBlank()) Text(d.note, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton({ vm.deleteDebt(d.id) }) { Icon(Icons.Default.Delete, "Delete entry") }
                    }
                    Text(if (rem <= 0) "Settled · ${money(d.amount)}" else "Remaining ${money(rem)} of ${money(d.amount)}")
                    d.dueAt?.let { Text("Due ${fmt.format(Date(it))}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                    LinearProgressIndicator(progress = { (p.toFloat() / d.amount).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    if (rem > 0) OutlinedButton({ paying = d }) { Text(if (receive) "Record received" else "Record paid") }
                }
            }
        }
    }
    if (adding) DebtDialog(kind, { vm.saveDebt(it); adding = false }, { adding = false })
    paying?.let { d ->
        PayDialog(d.amount - paid(d), { vm.addPayment(DebtPayment(debtId = d.id, amount = it)); paying = null }, { paying = null })
    }
}

@Composable
fun DebtDialog(kind: String, onSave: (Debt) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var person by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var due by remember { mutableStateOf<Long?>(null) }
    val fmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val poisha = amount.toDoubleOrNull()?.let { (it * 100).roundToLong() } ?: 0L
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (kind == "receivable") "Money someone owes me" else "Money I owe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(person, { person = it }, label = { Text("Person or organization") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (৳)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(note, { note = it }, label = { Text("Description (optional)") }, singleLine = true)
                OutlinedButton({
                    val c = Calendar.getInstance().apply { timeInMillis = due ?: System.currentTimeMillis() }
                    android.app.DatePickerDialog(ctx, { _, y, m, d ->
                        due = Calendar.getInstance().apply { set(y, m, d, 9, 0, 0) }.timeInMillis
                    }, c[Calendar.YEAR], c[Calendar.MONTH], c[Calendar.DAY_OF_MONTH]).show()
                }) { Text(due?.let { "Due " + fmt.format(Date(it)) } ?: "Set due date (optional)") }
            }
        },
        confirmButton = {
            TextButton(enabled = person.isNotBlank() && poisha > 0, onClick = {
                onSave(Debt(kind = kind, person = person.trim(), amount = poisha, dueAt = due, note = note.trim()))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PayDialog(remaining: Long, onSave: (Long) -> Unit, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf(String.format(Locale.US, "%.2f", remaining / 100.0)) }
    val poisha = amount.toDoubleOrNull()?.let { (it * 100).roundToLong() } ?: 0L
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record payment") },
        text = {
            OutlinedTextField(amount, { amount = it }, label = { Text("Amount (৳), remaining ${money(remaining)}") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        },
        confirmButton = {
            TextButton(enabled = poisha > 0, onClick = { onSave(minOf(poisha, remaining)) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun monthStart(t: Long): Long = Calendar.getInstance().apply {
    timeInMillis = t; set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

@Composable
fun CashOverview(vm: AppVm, goTab: (Int) -> Unit) {
    val tx by vm.txns.collectAsState()
    val debts by vm.debts.collectAsState()
    val pays by vm.payments.collectAsState()
    var month by remember { mutableLongStateOf(monthStart(System.currentTimeMillis())) }
    var adding by remember { mutableStateOf<String?>(null) }
    fun shift(n: Int) { month = Calendar.getInstance().apply { timeInMillis = month; add(Calendar.MONTH, n) }.timeInMillis }
    val end = Calendar.getInstance().apply { timeInMillis = month; add(Calendar.MONTH, 1) }.timeInMillis
    val inMonth = tx.filter { it.date in month until end }
    val income = inMonth.filter { it.type == "income" }.sumOf { it.amount }
    val expense = inMonth.filter { it.type == "expense" }.sumOf { it.amount }
    val balance = tx.filter { it.type == "income" }.sumOf { it.amount } - tx.filter { it.type == "expense" }.sumOf { it.amount }
    fun outstanding(kind: String) = debts.filter { it.kind == kind }.sumOf { d ->
        maxOf(0L, d.amount - pays.filter { it.debtId == d.id }.sumOf { p -> p.amount })
    }
    val label = remember(month) { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(month)) }
    val fmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ shift(-1) }) { Text("‹", fontSize = 26.sp) }
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                TextButton({ shift(1) }) { Text("›", fontSize = 26.sp) }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0x22000000))) {
                Column(Modifier.padding(16.dp)) {
                    Text("Net this month", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(income - expense), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Available balance ${money(balance)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Monthly income", money(income), Modifier.weight(1f))
                Stat("Monthly expense", money(expense), Modifier.weight(1f))
            }
        }
        item { Text("Dues", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Others owe me", money(outstanding("receivable")), Modifier.weight(1f).clickable { goTab(1) })
                Stat("I owe others", money(outstanding("payable")), Modifier.weight(1f).clickable { goTab(2) })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button({ adding = "income" }, Modifier.weight(1f)) { Text("Add income") }
                OutlinedButton({ adding = "expense" }, Modifier.weight(1f)) { Text("Add expense") }
            }
        }
        item { Text("Transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        if (inMonth.isEmpty()) item { Empty("No transactions this month", "Record income or expenses to get started.") }
        else items(inMonth, key = { it.id }) { t ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.title, fontWeight = FontWeight.Medium)
                    Text("${t.category} · ${fmt.format(Date(t.date))}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Text((if (t.type == "income") "+" else "-") + money(t.amount), fontWeight = FontWeight.SemiBold,
                    color = if (t.type == "income") Color(0xFF2B8A3E) else MaterialTheme.colorScheme.onSurface)
                IconButton({ vm.deleteTxn(t.id) }) { Icon(Icons.Default.Delete, "Delete transaction") }
            }
        }
    }
    adding?.let { type -> TxnDialog(type, { vm.saveTxn(it); adding = null }, { adding = null }) }
}
