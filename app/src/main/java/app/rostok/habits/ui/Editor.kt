package app.rostok.habits.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rostok.habits.data.COLORS
import app.rostok.habits.data.DAY_SHORT
import app.rostok.habits.data.EMOJIS
import app.rostok.habits.data.Habit
import app.rostok.habits.data.Schedule
import app.rostok.habits.system.Reminders

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable fun HabitEditor(start: Habit, close: () -> Unit, save: (Habit) -> Unit, delete: (() -> Unit)?) {
    var h by remember { mutableStateOf(start) }
    var timeDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isNew = start.id.isBlank()

    if (timeDialog) {
        val initial = Reminders.parseTime(h.reminder)
        val picker = rememberTimePickerState(initial?.hour ?: 9, initial?.minute ?: 0, is24Hour = true)
        AlertDialog(onDismissRequest = { timeDialog = false }, title = { Text("Время напоминания") },
            text = { TimePicker(picker) },
            confirmButton = { TextButton(onClick = { h = h.copy(reminder = "%02d:%02d".format(picker.hour, picker.minute)); timeDialog = false }) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { timeDialog = false }) { Text("Отмена") } })
    }
    if (confirmDelete && delete != null) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Удалить «${start.name}»?") },
        text = { Text("Пропадут все отметки этой привычки.") },
        confirmButton = { TextButton(onClick = delete) { Text("Удалить") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } })

    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Panel) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (isNew) "Новая привычка" else "Изменить привычку", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(h.name, { h = h.copy(name = it.take(60)) }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

            Label("Значок")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EMOJIS.forEach { e ->
                    val chosen = e == h.emoji
                    Box(Modifier.size(42.dp).clip(CircleShape).background(if (chosen) Color(h.color).copy(alpha = .3f) else Elevated).clickable { h = h.copy(emoji = e) }
                        .semantics { selected = chosen }, contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) }
                }
            }
            Label("Цвет")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                COLORS.forEachIndexed { i, c ->
                    val chosen = c == h.color
                    Box(Modifier.size(32.dp).clip(CircleShape).background(Color(c)).then(if (chosen) Modifier.border(3.dp, SoftWhite, CircleShape) else Modifier)
                        .clickable { h = h.copy(color = c) }.semantics { contentDescription = "Цвет ${i + 1}"; selected = chosen })
                }
            }

            Label("Как часто")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(Schedule.DAILY to "Каждый день", Schedule.DAYS to "По дням", Schedule.WEEKLY to "Раз в неделю").forEachIndexed { i, (s, label) ->
                    SegmentedButton(h.schedule == s, { h = h.copy(schedule = s) }, SegmentedButtonDefaults.itemShape(i, 3),
                        colors = SegmentedButtonDefaults.colors(activeContainerColor = Accent, activeContentColor = Ink)) { Text(label, maxLines = 1, fontSize = 12.sp) }
                }
            }
            when (h.schedule) {
                Schedule.DAYS -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DAY_SHORT.forEachIndexed { i, label ->
                        val day = i + 1
                        FilterChip(day in h.days, { h = h.copy(days = if (day in h.days) h.days - day else h.days + day) }, label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent, selectedLabelColor = Ink), modifier = Modifier.weight(1f))
                    }
                }
                Schedule.WEEKLY -> Stepper("Дней в неделю", h.perWeek, 1..7) { h = h.copy(perWeek = it) }
                Schedule.DAILY -> {}
            }

            Label("Цель на день")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(!h.isCount, { h = h.copy(target = 1) }, SegmentedButtonDefaults.itemShape(0, 2),
                    colors = SegmentedButtonDefaults.colors(activeContainerColor = Accent, activeContentColor = Ink)) { Text("Просто отметить") }
                SegmentedButton(h.isCount, { if (!h.isCount) h = h.copy(target = 8) }, SegmentedButtonDefaults.itemShape(1, 2),
                    colors = SegmentedButtonDefaults.colors(activeContainerColor = Accent, activeContentColor = Ink)) { Text("Несколько раз") }
            }
            if (h.isCount) {
                Stepper("Сколько раз", h.target, 2..99) { h = h.copy(target = it) }
                OutlinedTextField(h.unit, { h = h.copy(unit = it.take(20)) }, label = { Text("Чего (необязательно)") }, placeholder = { Text("стаканов, страниц, минут") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Напоминание", style = MaterialTheme.typography.titleMedium)
                    Text(if (h.reminder.isBlank()) "Выключено" else "Каждый день в ${h.reminder}, если ещё не сделано", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                if (h.reminder.isNotBlank()) TextButton(onClick = { timeDialog = true }) { Text(h.reminder) }
                Switch(h.reminder.isNotBlank(), { on -> if (on) timeDialog = true else h = h.copy(reminder = "") })
            }

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (delete != null) TextButton(onClick = { confirmDelete = true }) { Text("Удалить", color = Color(0xFFFF8A80)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = close) { Text("Отмена") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { save(h) }, enabled = h.name.isNotBlank() && (h.schedule != Schedule.DAYS || h.days.isNotEmpty()),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink)) { Text(if (isNew) "Добавить" else "Сохранить") }
            }
        }
    }
}

@Composable private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))

@Composable private fun Stepper(label: String, value: Int, range: IntRange, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Elevated).padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        IconButton(onClick = { change((value - 1).coerceIn(range)) }, enabled = value > range.first) { Icon(Icons.Rounded.Remove, "Меньше") }
        Text("$value", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = { change((value + 1).coerceIn(range)) }, enabled = value < range.last) { Icon(Icons.Rounded.Add, "Больше") }
    }
}
