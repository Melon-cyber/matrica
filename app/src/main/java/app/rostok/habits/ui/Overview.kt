package app.rostok.habits.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.Habit
import app.rostok.habits.data.done
import app.rostok.habits.data.stats
import app.rostok.habits.data.weekStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable fun OverviewScreen(model: HabitsViewModel, open: (Habit) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val entries by model.entries.collectAsStateWithLifecycle()
    val active = state.habits.filter { !it.archived }.sortedBy { it.order }
    val archived = state.habits.filter { it.archived }
    // Share of planned habits done, week by week, for the last 8 weeks (the current week so far).
    val weeks = remember(state, today) {
        (7 downTo 0).map { back ->
            val start = weekStart(today).minusWeeks(back.toLong())
            var planned = 0; var done = 0
            for (d in 0..6) {
                val day = start.plusDays(d.toLong())
                if (day.isAfter(today)) break
                val (list, _) = dayList(active, state.marks, day)
                planned += list.size; done += list.count { state.marks.done(it, day) }
            }
            start to if (planned == 0) 0f else done.toFloat() / planned
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Text("Обзор", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.statusBarsPadding().padding(start = 20.dp, top = 12.dp, bottom = 8.dp)) }
        if (active.isEmpty() && archived.isEmpty()) item { Text("Здесь появится твой прогресс, когда добавишь привычки.", color = Muted, modifier = Modifier.padding(20.dp)) }
        if (active.isNotEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(Panel).padding(16.dp)) {
                Text("По неделям", style = MaterialTheme.typography.titleMedium)
                Text("Сколько запланированного сделано", color = Muted, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth().height(150.dp).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    weeks.forEach { (start, share) ->
                        Column(Modifier.weight(1f).semantics { contentDescription = "Неделя с ${start.dayOfMonth}.${start.monthValue}: ${(share * 100).toInt()}%" },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${(share * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = Muted)
                            Canvas(Modifier.fillMaxWidth().height(100.dp).padding(top = 4.dp)) {
                                val h = size.height * share.coerceAtLeast(.02f)
                                drawRoundRect(Line, size = size, cornerRadius = CornerRadius(10f, 10f))
                                drawRoundRect(if (start == weekStart(today)) Leaf else Accent, topLeft = Offset(0f, size.height - h), size = Size(size.width, h), cornerRadius = CornerRadius(10f, 10f))
                            }
                            Text(start.format(DateTimeFormatter.ofPattern("d.MM")), style = MaterialTheme.typography.labelSmall, color = Muted, fontSize = 9.sp, textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp), maxLines = 1)
                        }
                    }
                }
            }
        }
        item { MoodCard(entries, state.habits, state.marks, today) }
        if (active.isNotEmpty()) item { Text("За последние 30 дней", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp)) }
        items(active, key = { it.id }) { habit -> HabitRateRow(habit, state.marks, today) { open(habit) } }
        if (archived.isNotEmpty()) {
            item { Text("Архив", style = MaterialTheme.typography.titleMedium, color = Muted, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp)) }
            items(archived, key = { "a" + it.id }) { habit ->
                Row(Modifier.fillMaxWidth().clickable { open(habit) }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(habit.emoji, fontSize = 20.sp)
                    Text(habit.name, color = Muted, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { model.archive(habit, false) }) { Text("Вернуть") }
                }
            }
        }
    }
}

@Composable private fun HabitRateRow(habit: Habit, marks: Map<String, Map<String, Int>>, today: LocalDate, open: () -> Unit) {
    val stats = remember(marks, habit, today) { marks.stats(habit, today) }
    val color = habitColor(habit)
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(color.copy(alpha = .18f)), contentAlignment = Alignment.Center) { Text(habit.emoji, fontSize = 18.sp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row {
                Text(habit.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${(stats.rate30 * 100).toInt()}%", style = MaterialTheme.typography.titleSmall, color = color)
            }
            LinearProgressIndicator(progress = { stats.rate30 }, color = color, trackColor = Line, drawStopIndicator = {},
                modifier = Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(CircleShape))
        }
    }
}
