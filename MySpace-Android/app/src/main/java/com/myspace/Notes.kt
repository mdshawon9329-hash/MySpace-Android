package com.myspace

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val ink = Color(0xFF16162A)
private val palette = listOf(Color.White, Color(0xFFFFF1B8), Color(0xFFD5F5E3), Color(0xFFDCEBFF), Color(0xFFE4DDFB), Color(0xFFFFDDE1))

@Composable
fun NotesScreen(vm: AppVm) {
    val notes by vm.notes.collectAsState()
    var q by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Note?>(null) }
    val list = notes.filter { q.isBlank() || it.title.contains(q, true) || it.body.contains(q, true) }
    val pinned = list.filter { it.pinned }
    val others = list.filter { !it.pinned }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(28.dp),
            placeholder = { Text("Search your notes") }, leadingIcon = { Icon(Icons.Default.Search, null) }
        )
        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth().clickable { editing = Note() }, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0x22000000))) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Take a note…", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
                Icon(Icons.Default.Add, "New note")
            }
        }
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) Empty("No notes yet", "Tap \"Take a note…\" to capture your first idea.")
        else LazyVerticalStaggeredGrid(
            StaggeredGridCells.Fixed(2), verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (pinned.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine) { Label("PINNED") }
            items(pinned, key = { it.id }) { NoteCard(it) { editing = it } }
            if (pinned.isNotEmpty() && others.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine) { Label("OTHERS") }
            items(others, key = { it.id }) { NoteCard(it) { editing = it } }
        }
    }
    editing?.let { n ->
        NoteEditor(n, notes.any { it.id == n.id },
            onSave = { vm.saveNote(it); editing = null },
            onDelete = { vm.deleteNote(n.id); editing = null },
            onClose = { editing = null })
    }
}

@Composable
private fun Label(s: String) = Text(s, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)

@Composable
private fun NoteCard(n: Note, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable { onClick() }, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette[n.color.coerceIn(0, palette.lastIndex)]),
        border = BorderStroke(1.dp, Color(0x22000000))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (n.title.isNotBlank()) Text(n.title, color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (n.body.isNotBlank()) Text(n.body, color = ink, fontSize = 16.sp, lineHeight = 22.sp, maxLines = 12, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Full-screen editor like Google Keep. Closing (back) saves automatically; an empty note is discarded. */
@Composable
fun NoteEditor(n: Note, exists: Boolean, onSave: (Note) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    var t by remember { mutableStateOf(n.title) }
    var b by remember { mutableStateOf(n.body) }
    var c by remember { mutableIntStateOf(n.color) }
    var p by remember { mutableStateOf(n.pinned) }
    fun finish() {
        if (t.isNotBlank() || b.isNotBlank()) onSave(n.copy(title = t.trim(), body = b.trim(), color = c, pinned = p))
        else if (exists) onDelete() else onClose()
    }
    val tf = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = ink
    )
    Dialog({ finish() }, DialogProperties(usesPlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = palette[c.coerceIn(0, palette.lastIndex)]) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ finish() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Save and close", tint = ink) }
                    Spacer(Modifier.weight(1f))
                    TextButton({ p = !p }) { Text(if (p) "Unpin" else "Pin") }
                    if (exists) IconButton(onDelete) { Icon(Icons.Default.Delete, "Delete note", tint = ink) }
                }
                TextField(t, { t = it }, Modifier.fillMaxWidth(), colors = tf,
                    textStyle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ink),
                    placeholder = { Text("Title", fontSize = 24.sp) })
                TextField(b, { b = it }, Modifier.fillMaxWidth().weight(1f), colors = tf,
                    textStyle = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, color = ink),
                    placeholder = { Text("Note", fontSize = 18.sp) })
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    palette.forEachIndexed { i, col ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(col)
                                .border(if (i == c) 3.dp else 1.dp, if (i == c) Color(0xFF4F46E5) else Color.Gray, CircleShape)
                                .clickable { c = i }
                        )
                    }
                }
            }
        }
    }
}
