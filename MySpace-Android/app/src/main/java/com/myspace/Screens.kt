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

// ---------- Cash Flow ----------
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
