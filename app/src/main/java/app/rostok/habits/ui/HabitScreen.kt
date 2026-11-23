package app.rostok.habits.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.DAY_SHORT
import app.rostok.habits.data.Habit
import app.rostok.habits.data.count
import app.rostok.habits.data.plural
import app.rostok.habits.data.stats
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable fun HabitScreen(model: HabitsViewModel, habit: Habit, back: () -> Unit, edit: () -> Unit, note: (app.rostok.habits.data.Note) -> Unit = {}) {
    val notes by model.notes.collectAsStateWithLifecycle()
    val linked = notes.filter { it.habitId == habit.id }.sortedWith(compareByDescending<app.rostok.habits.data.Note> { it.pinned }.thenByDescending { it.updated })
    val state by model.state.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val stats = remember(state, today) { state.marks.stats(habit, today) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val color = habitColor(habit)

    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Удалить «${habit.name}»?") },
        text = { Text("Пропадут все отметки этой привычки. Если хочешь просто сделать паузу, лучше убери её в архив.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; back(); model.delete(habit) }) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } })

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад") }
                Row(Modifier.weight(1f)) {}
                IconButton(onClick = edit) { Icon(Icons.Rounded.Edit, "Изменить") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Ещё") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Выше в списке") }, onClick = { menu = false; model.move(habit, -1) })
                        DropdownMenuItem(text = { Text("Ниже в списке") }, onClick = { menu = false; model.move(habit, 1) })
                        DropdownMenuItem(text = { Text(if (habit.archived) "Вернуть из архива" else "Убрать в архив") }, onClick = { menu = false; if (!habit.archived) back(); model.archive(habit, !habit.archived) })
                        DropdownMenuItem(text = { Text("Удалить") }, onClick = { menu = false; confirmDelete = true })
                    }
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(color.copy(alpha = .2f)), contentAlignment = Alignment.Center) { Text(habit.emoji, fontSize = 32.sp) }
                Column(Modifier.padding(start = 16.dp)) {
                    Text(habit.name, style = MaterialTheme.typography.headlineSmall)
                    Text(buildString {
                        append(habit.scheduleText())
                        if (habit.isCount) append(" · цель ${habit.target} ${habit.unit}".trimEnd())
                        if (habit.reminder.isNotBlank()) append(" · ⏰ ${habit.reminder}")
                    }, color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            val unit = { n: Int -> if (stats.inWeeks) plural(n, "неделя", "недели", "недель") else plural(n, "день", "дня", "дней") }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp)) {
                StatTile("${stats.streak}", "${unit(stats.streak)} подряд", color, Modifier.weight(1f))
                StatTile("${stats.best}", "лучшая серия", color, Modifier.weight(1f))
                StatTile("${(stats.rate30 * 100).toInt()}%", "за 30 дней", color, Modifier.weight(1f))
                StatTile("${stats.total}", plural(stats.total, "раз", "раза", "раз") + " всего", color, Modifier.weight(1f))
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(22.dp)).background(Panel).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { month = month.minusMonths(1) }, enabled = month > YearMonth.from(today).minusMonths(24)) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Предыдущий месяц")
                    }
                    Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", RU)).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < YearMonth.from(today)) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Следующий месяц") }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    DAY_SHORT.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
                }
                val first = month.atDay(1)
                val offset = first.dayOfWeek.value - 1
                val cells = offset + month.lengthOfMonth()
                for (week in 0 until (cells + 6) / 7) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        for (col in 0..6) {
                            val index = week * 7 + col - offset
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                                if (index in 0 until month.lengthOfMonth()) {
                                    val day = month.atDay(index + 1)
                                    val count = state.marks.count(habit, day)
                                    val share = (count.toFloat() / habit.target).coerceAtMost(1f)
                                    val future = day.isAfter(today)
                                    val planned = habit.plannedOn(day)
                                    Box(Modifier.fillMaxSize().clip(CircleShape)
                                        .background(when { share >= 1f -> color; share > 0f -> color.copy(alpha = .25f + share * .4f); planned && !future -> Elevated; else -> Color.Transparent })
                                        .clickable(enabled = !future) { model.setCount(habit, day, if (count >= habit.target) 0 else habit.target) }
                                        .semantics { contentDescription = "${day.dayOfMonth} ${if (share >= 1f) "сделано" else "не сделано"}" },
                                        contentAlignment = Alignment.Center) {
                                        Text("${day.dayOfMonth}", style = MaterialTheme.typography.labelMedium,
                                            color = when { share >= 1f -> Ink; future -> Line; day == today -> Accent; else -> SoftWhite },
                                            fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal)
                                    }
                                }
                            }
                        }
                    }
                }
                Text("Нажми на день, чтобы отметить или снять отметку задним числом.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Заметки", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { note(app.rostok.habits.data.Note("", habitId = habit.id)) }) { Text("Добавить") }
            }
            if (linked.isEmpty()) Text("План, причины начать, мысли о прогрессе — заметки к этой привычке появятся здесь.", color = Muted, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 20.dp))
        }
        items(linked.size) { i -> Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) { NoteCard(model, linked[i], null) { note(linked[i]) } } }
    }
}

@Composable private fun StatTile(value: String, label: String, color: Color, modifier: Modifier) {
    Column(modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Muted, textAlign = TextAlign.Center, maxLines = 2)
    }
}
