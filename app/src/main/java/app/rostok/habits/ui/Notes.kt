package app.rostok.habits.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.CheckItem
import app.rostok.habits.data.Habit
import app.rostok.habits.data.NOTE_COLORS
import app.rostok.habits.data.Note
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun noteColor(n: Note): Color = if (n.color == 0L) Panel else Color(n.color)

@Composable fun NotesScreen(model: HabitsViewModel, open: (Note) -> Unit) {
    val notes by model.notes.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val habits = state.habits.associateBy { it.id }
    val shown = notes.filter { n -> query.isBlank() || n.title.contains(query, true) || n.text.contains(query, true) || n.checklist.any { it.text.contains(query, true) } }
        .sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updated })
    LazyVerticalStaggeredGrid(StaggeredGridCells.Fixed(2), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalItemSpacing = 8.dp) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Column(Modifier.statusBarsPadding().padding(start = 6.dp, top = 12.dp)) {
                Text("Заметки", style = MaterialTheme.typography.headlineLarge)
                if (notes.size > 4) TextField(query, { query = it }, singleLine = true, placeholder = { Text("Найти в заметках") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    colors = TextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel, focusedIndicatorColor = Accent, unfocusedIndicatorColor = Line),
                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp, end = 6.dp))
            }
        }
        if (notes.isEmpty()) item(span = StaggeredGridItemSpan.FullLine) {
            Column(Modifier.fillMaxWidth().padding(6.dp).clip(RoundedCornerShape(22.dp)).background(Panel).padding(20.dp)) {
                Text("📝", fontSize = 30.sp)
                Text("Мысли, списки, планы", style = MaterialTheme.typography.titleLarge)
                Text("Записывай идеи, покупки, цели на месяц. Заметку с чек-листом удобно отмечать прямо в списке, а заметку можно привязать к привычке.",
                    color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            }
        }
        items(shown, key = { it.id }) { n -> NoteCard(model, n, habits[n.habitId], open = { open(n) }) }
    }
}

@Composable fun NoteCard(model: HabitsViewModel, n: Note, habit: Habit?, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(noteColor(n)).then(if (n.color == 0L) Modifier.border(1.dp, Line, RoundedCornerShape(18.dp)) else Modifier)
        .clickable(onClick = open).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            if (n.title.isNotBlank()) Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            else Box(Modifier.weight(1f))
            if (n.pinned) Icon(Icons.Rounded.PushPin, "Закреплена", tint = Accent, modifier = Modifier.size(16.dp))
        }
        if (n.text.isNotBlank()) Text(n.text, style = MaterialTheme.typography.bodyMedium, maxLines = 10, overflow = TextOverflow.Ellipsis)
        n.checklist.take(8).forEachIndexed { i, item ->
            Row(Modifier.clickable { model.saveNote(n.copy(checklist = n.checklist.mapIndexed { j, c -> if (j == i) c.copy(done = !c.done) else c })) }, verticalAlignment = Alignment.CenterVertically) {
                Icon(if (item.done) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, if (item.done) "Сделано" else "Не сделано", tint = if (item.done) Accent else Muted, modifier = Modifier.size(18.dp))
                Text(item.text, style = MaterialTheme.typography.bodyMedium, color = if (item.done) Muted else SoftWhite, textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (n.checklist.size > 8) Text("и ещё ${n.checklist.size - 8}", style = MaterialTheme.typography.labelSmall, color = Muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (habit != null) Text("${habit.emoji} ${habit.name}", style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            else Text(Instant.ofEpochMilli(n.updated).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("d MMM", RU)), style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NoteEditor(model: HabitsViewModel, start: Note, close: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf(start.title) }
    var text by remember { mutableStateOf(start.text) }
    val items = remember { mutableStateListOf<CheckItem>().apply { addAll(start.checklist) } }
    var color by remember { mutableStateOf(start.color) }
    var pinned by remember { mutableStateOf(start.pinned) }
    var habitId by remember { mutableStateOf(start.habitId) }
    var newItem by remember { mutableStateOf("") }
    var habitMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val current = { start.copy(title = title, text = text, checklist = items.toList() + listOfNotNull(newItem.takeIf { it.isNotBlank() }?.let { CheckItem(it) }), color = color, pinned = pinned, habitId = habitId) }
    // Leaving the editor saves what was written, the way paper notes work; an empty new note is simply dropped.
    val finish = { val n = current(); if (!n.isEmpty) model.saveNote(n) else if (start.id.isNotBlank()) model.deleteNote(start); close() }
    val fieldColors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)

    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Удалить заметку?") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; model.deleteNote(start); close() }) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } })

    ModalBottomSheet(onDismissRequest = finish, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = if (color == 0L) Panel else Color(color)) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextField(title, { title = it.take(120) }, placeholder = { Text("Заголовок") }, textStyle = MaterialTheme.typography.titleLarge, colors = fieldColors, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                IconButton(onClick = { pinned = !pinned }) { Icon(Icons.Rounded.PushPin, if (pinned) "Открепить" else "Закрепить", tint = if (pinned) Accent else Muted) }
            }
            TextField(text, { text = it }, placeholder = { Text("Заметка") }, colors = fieldColors, modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            items.forEachIndexed { i, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { items[i] = item.copy(done = !item.done) }) {
                        Icon(if (item.done) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, if (item.done) "Снять отметку" else "Отметить", tint = if (item.done) Accent else Muted)
                    }
                    TextField(item.text, { items[i] = item.copy(text = it) }, colors = fieldColors, singleLine = true, modifier = Modifier.weight(1f),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDecoration = if (item.done) TextDecoration.LineThrough else null, color = if (item.done) Muted else SoftWhite))
                    IconButton(onClick = { items.removeAt(i) }) { Icon(Icons.Rounded.Close, "Убрать пункт", tint = Muted) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Add, null, tint = Muted, modifier = Modifier.padding(horizontal = 12.dp))
                TextField(newItem, { newItem = it }, placeholder = { Text("Пункт списка") }, colors = fieldColors, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { if (newItem.isNotBlank()) { items.add(CheckItem(newItem.trim())); newItem = "" } }))
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NOTE_COLORS.forEachIndexed { i, c ->
                    Box(Modifier.size(28.dp).clip(CircleShape).background(if (c == 0L) Panel else Color(c)).border(if (c == color) 3.dp else 1.dp, if (c == color) SoftWhite else Line, CircleShape)
                        .clickable { color = c }.semantics { contentDescription = if (c == 0L) "Без цвета" else "Цвет ${i}"; selected = c == color })
                }
            }
            Box(Modifier.padding(horizontal = 4.dp)) {
                val habit = state.habits.firstOrNull { it.id == habitId }
                OutlinedButton(onClick = { habitMenu = true }) { Text(if (habit != null) "Привычка: ${habit.emoji} ${habit.name}" else "Привязать к привычке", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                DropdownMenu(habitMenu, { habitMenu = false }) {
                    DropdownMenuItem(text = { Text("Без привычки") }, onClick = { habitId = ""; habitMenu = false })
                    state.habits.filter { !it.archived }.sortedBy { it.order }.forEach { h -> DropdownMenuItem(text = { Text("${h.emoji} ${h.name}") }, onClick = { habitId = h.id; habitMenu = false }) }
                }
            }
            Row(Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (start.id.isNotBlank()) TextButton(onClick = { confirmDelete = true }) { Text("Удалить", color = Color(0xFFFF8A80)) }
                Box(Modifier.weight(1f))
                Button(onClick = finish, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink)) { Text("Готово") }
            }
        }
    }
}
