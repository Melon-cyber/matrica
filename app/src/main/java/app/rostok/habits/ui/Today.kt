package app.rostok.habits.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.DAY_SHORT
import app.rostok.habits.data.Habit
import app.rostok.habits.data.Marks
import app.rostok.habits.data.Schedule
import app.rostok.habits.data.TEMPLATES
import app.rostok.habits.data.count
import app.rostok.habits.data.daysDoneInWeek
import app.rostok.habits.data.done
import app.rostok.habits.data.plural
import app.rostok.habits.data.stats
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import app.rostok.habits.system.LocalAppLock

val RU: Locale = Locale.forLanguageTag("ru")

fun habitColor(habit: Habit) = Color(habit.color)

/** Habits for a day: planned ones, plus weekly ones still needed this week or done that day. */
fun dayList(habits: List<Habit>, marks: Marks, day: LocalDate): Pair<List<Habit>, List<Habit>> {
    val planned = habits.filter { h ->
        h.plannedOn(day) && (h.schedule != Schedule.WEEKLY || marks.daysDoneInWeek(h, day) < h.perWeek || marks.done(h, day))
    }
    val rest = habits.filter { it !in planned && !day.isBefore(it.createdDate) }
    return planned to rest
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun TodayScreen(model: HabitsViewModel, open: (Habit) -> Unit, create: (Habit) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val day = selected?.let(LocalDate::parse)?.takeIf { !it.isAfter(today) && !it.isBefore(today.minusDays(6)) } ?: today
    val habits = state.habits.filter { !it.archived }.sortedBy { it.order }
    val (planned, rest) = dayList(habits, state.marks, day)
    val doneCount = planned.count { state.marks.done(it, day) }
    var menu by remember { mutableStateOf(false) }
    val lock = LocalAppLock.current
    val canLock = remember(lock) { lock?.possible() == true }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(model::export) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::import) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (day == today) "Сегодня" else if (day == today.minusDays(1)) "Вчера" else day.format(DateTimeFormatter.ofPattern("EEEE", RU)).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.headlineLarge)
                    Text(day.format(DateTimeFormatter.ofPattern(if (day == today) "EEEE, d MMMM" else "d MMMM", RU)), color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Ещё") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Сохранить копию") }, onClick = { menu = false; exporter.launch("matrix-${today}.zip") })
                        DropdownMenuItem(text = { Text("Восстановить из копии") }, onClick = { menu = false; importer.launch(arrayOf("application/zip", "application/json", "*/*")) })
                        if (lock != null) DropdownMenuItem(text = { Text("Вход по отпечатку") }, enabled = canLock,
                            trailingIcon = { if (lock.on) Icon(Icons.Rounded.Check, "Включено", tint = Accent) },
                            onClick = { menu = false; lock.toggle() })
                        Text("В копии всё: привычки, дневник с фото и видео, заметки. Сохрани её на Google Диск — в окне выбора места слева есть «Диск».",
                            style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).width(260.dp))
                    }
                }
            }
        }
        item { WeekStrip(habits, state.marks, today, day) { selected = if (it == today) null else it.toString() } }
        if (habits.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(20.dp).clip(RoundedCornerShape(22.dp)).background(Panel).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🌱", fontSize = 34.sp)
                    Text("Посади первую привычку", style = MaterialTheme.typography.titleLarge)
                    Text("Начни с одной-двух простых. Отмечай каждый день, и серия будет расти. Вот несколько идей:", color = Muted, style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TEMPLATES.forEach { t -> SuggestionChip(onClick = { create(t) }, label = { Text("${t.emoji} ${t.name}") }) }
                    }
                }
            }
        } else {
            item { DaySummary(doneCount, planned.size, day == today) }
            items(planned, key = { it.id }) { habit -> HabitCard(habit, state.marks, day, today, onTap = { model.tap(habit, day) }, onMinus = { model.setCount(habit, day, state.marks.count(habit, day) - 1) }, open = { open(habit) }) }
            if (rest.isNotEmpty()) {
                item { Text(if (day == today) "Не сегодня" else "Не по плану в этот день", style = MaterialTheme.typography.titleMedium, color = Muted, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp)) }
                items(rest, key = { "r" + it.id }) { habit -> HabitCard(habit, state.marks, day, today, dim = true, onTap = { model.tap(habit, day) }, onMinus = { model.setCount(habit, day, state.marks.count(habit, day) - 1) }, open = { open(habit) }) }
            }
        }
    }
}

@Composable private fun WeekStrip(habits: List<Habit>, marks: Marks, today: LocalDate, selected: LocalDate, pick: (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        (6 downTo 0).map { today.minusDays(it.toLong()) }.forEach { d ->
            val (planned, _) = dayList(habits, marks, d)
            val share = if (planned.isEmpty()) 0f else planned.count { marks.done(it, d) }.toFloat() / planned.size
            val isSelected = d == selected
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(if (isSelected) Elevated else Color.Transparent).clickable { pick(d) }.padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(DAY_SHORT[d.dayOfWeek.value - 1], style = MaterialTheme.typography.labelSmall, color = if (d == today) Accent else Muted)
                Box(Modifier.padding(top = 6.dp).size(34.dp), contentAlignment = Alignment.Center) {
                    Ring(share, 34.dp, 3.dp, Accent)
                    Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelMedium, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable fun Ring(share: Float, size: Dp, width: Dp, color: Color, track: Color = Line) {
    val animated by animateFloatAsState(share, label = "ring")
    Canvas(Modifier.size(size)) {
        val stroke = width.toPx()
        val inset = stroke / 2
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
        if (animated > 0f) drawArc(color, -90f, 360f * animated, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

@Composable private fun DaySummary(done: Int, total: Int, isToday: Boolean) {
    val text = when {
        total == 0 -> if (isToday) "Сегодня отдыхаешь" else "В этот день ничего не было по плану"
        done == total -> if (isToday) "Всё сделано. Так держать! 🌿" else "Всё было сделано"
        done == 0 -> if (isToday) "Начни с самого простого" else "Ничего не отмечено"
        else -> "Осталось ${total - done} ${plural(total - done, "привычка", "привычки", "привычек")}"
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp)).background(Panel).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            Ring(if (total == 0) 0f else done.toFloat() / total, 54.dp, 6.dp, Accent)
            Text("$done/$total", style = MaterialTheme.typography.labelLarge)
        }
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun HabitCard(habit: Habit, marks: Marks, day: LocalDate, today: LocalDate, dim: Boolean = false, onTap: () -> Unit, onMinus: () -> Unit, open: () -> Unit) {
    val count = marks.count(habit, day)
    val done = count >= habit.target
    val color = habitColor(habit)
    val haptics = LocalHapticFeedback.current
    val stats = remember(marks, habit, today) { marks.stats(habit, today) }
    val background by animateColorAsState(if (done) color.copy(alpha = .14f) else Panel, label = "card")
    val subtitle = buildList {
        if (habit.isCount) add("$count из ${habit.target} ${habit.unit}".trim())
        if (habit.schedule == Schedule.WEEKLY) add("${marks.daysDoneInWeek(habit, day)} из ${habit.perWeek} на неделе")
        if (stats.streak > 0) add("🔥 ${stats.streak} ${if (stats.inWeeks) plural(stats.streak, "неделя", "недели", "недель") else plural(stats.streak, "день", "дня", "дней")}")
        if (isEmpty()) add(habit.scheduleText())
    }.joinToString(" · ")
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(background).clickable(onClick = open).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(color.copy(alpha = if (dim) .10f else .18f)), contentAlignment = Alignment.Center) { Text(habit.emoji, fontSize = 22.sp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(habit.name, style = MaterialTheme.typography.titleMedium, color = if (dim && !done) Muted else SoftWhite, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val description = if (habit.isCount) "Добавить один" else if (done) "Снять отметку" else "Отметить"
        Box(Modifier.size(48.dp).clip(CircleShape)
            .then(if (done) Modifier.background(color) else Modifier.border(2.dp, if (dim) Line else color.copy(alpha = .7f), CircleShape))
            .combinedClickable(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onTap() }, onLongClick = { if (habit.isCount && count > 0) onMinus() })
            .semantics { contentDescription = "${habit.name}: $description"; stateDescription = if (done) "сделано" else if (habit.isCount) "$count из ${habit.target}" else "не сделано" },
            contentAlignment = Alignment.Center) {
            when {
                done -> Icon(Icons.Rounded.Check, null, tint = Ink, modifier = Modifier.size(28.dp))
                habit.isCount -> {
                    Ring(count.toFloat() / habit.target, 48.dp, 3.dp, color, Color.Transparent)
                    if (count == 0) Icon(Icons.Rounded.Add, null, tint = color) else Text("$count", style = MaterialTheme.typography.labelLarge, color = color)
                }
            }
        }
    }
    Spacer(Modifier.width(0.dp))
}
