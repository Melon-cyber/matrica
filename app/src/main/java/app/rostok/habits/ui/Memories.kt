package app.rostok.habits.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.Entry
import app.rostok.habits.data.Habit
import app.rostok.habits.data.Marks
import app.rostok.habits.data.Media
import app.rostok.habits.data.moodByDay
import app.rostok.habits.data.moodLinks
import app.rostok.habits.data.onThisDay
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun yearsAgo(n: Int) = when {
    n == 1 -> "Год назад"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "$n года назад"
    else -> "$n лет назад"
}

/** "В этот день": what was written on this date in earlier years, and a month ago. */
@Composable fun OnThisDayCard(model: HabitsViewModel, entries: List<Entry>, today: LocalDate, open: (Entry) -> Unit, photo: (File) -> Unit) {
    val memories = onThisDay(entries, today).map { (n, list) -> yearsAgo(n) to list } +
        listOfNotNull(entries.filter { it.day == today.minusMonths(1) }.takeIf { it.isNotEmpty() }?.let { "Месяц назад" to it.sortedBy { e -> e.created } })
    if (memories.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(Panel).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("В этот день", style = MaterialTheme.typography.titleMedium, color = Accent)
        memories.forEach { (label, list) ->
            val first = list.first()
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { open(first) }) {
                Text("$label · ${first.day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", RU))}", style = MaterialTheme.typography.labelLarge, color = Muted)
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                    val mood = list.firstOrNull { it.mood.isNotEmpty() }?.mood
                    if (mood != null) Text(mood, fontSize = 24.sp, modifier = Modifier.padding(end = 10.dp))
                    val text = list.map { it.text }.filter { it.isNotBlank() }.joinToString("\n")
                    Text(text.ifBlank { "Без текста" }, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis,
                        color = if (text.isBlank()) Muted else SoftWhite, modifier = Modifier.weight(1f))
                }
                val visuals = list.flatMap { it.media }.filter { it.type != Media.AUDIO }.take(4)
                if (visuals.isNotEmpty()) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    visuals.forEach { m ->
                        Thumb(model.diary.file(m), m, Modifier.size(72.dp)) { if (m.type == Media.PHOTO) photo(model.diary.file(m)) else open(first) }
                    }
                }
            }
        }
    }
}

/** Mood over the last 30 days and which habits go with better days. */
@Composable fun MoodCard(entries: List<Entry>, habits: List<Habit>, marks: Marks, today: LocalDate) {
    val moods = moodByDay(entries)
    val days = (29 downTo 0).map { today.minusDays(it.toLong()) }
    val points = days.mapIndexedNotNull { i, d -> moods[d]?.let { i to it } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(Panel).padding(16.dp)) {
        Text("Настроение", style = MaterialTheme.typography.titleMedium)
        if (points.size < 2) {
            Text("Выбирай смайлик настроения в записях дневника. Через несколько дней здесь появится график, а потом — какие привычки делают дни лучше.",
                color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            return@Column
        }
        Text("За 30 дней · в среднем ${moodWord(points.map { it.second }.average().toFloat())}", color = Muted, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.height(110.dp), verticalArrangement = Arrangement.SpaceBetween) { Text("😄", fontSize = 14.sp); Text("😐", fontSize = 14.sp); Text("😢", fontSize = 14.sp) }
            Canvas(Modifier.weight(1f).height(110.dp).padding(start = 8.dp, top = 8.dp, bottom = 8.dp).semantics { contentDescription = "График настроения за 30 дней" }) {
                fun at(i: Int, v: Float) = Offset(size.width * i / 29f, size.height * (5f - v) / 4f)
                for (level in 1..5) drawLine(Line, Offset(0f, size.height * (5 - level) / 4f), Offset(size.width, size.height * (5 - level) / 4f), 1f)
                val path = Path().apply { points.forEachIndexed { k, (i, v) -> at(i, v).let { if (k == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
                drawPath(path, Accent.copy(alpha = .6f), style = Stroke(width = 4f, cap = StrokeCap.Round))
                points.forEach { (i, v) -> drawCircle(Accent, 7f, at(i, v)) }
            }
        }
        val links = moodLinks(habits.filter { !it.archived }, marks, moods).filter { kotlin.math.abs(it.difference) >= .3f }.take(4)
        if (links.isNotEmpty()) {
            Text("Что связано с настроением", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            links.forEach { l ->
                val better = l.difference > 0
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(l.habit.emoji, fontSize = 20.sp, modifier = Modifier.padding(end = 10.dp))
                    Text(l.habit.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (better) "лучше на ${"%.1f".format(RU, l.difference)}" else "хуже на ${"%.1f".format(RU, -l.difference)}",
                        style = MaterialTheme.typography.labelLarge, color = if (better) Accent else Warm)
                }
            }
            Text("Сравниваю настроение в дни, когда привычка сделана и когда нет. Это совпадение, а не доказательство — но подсказка хорошая.",
                color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

private fun moodWord(v: Float) = when {
    v >= 4.5f -> "отлично 😄"
    v >= 3.5f -> "хорошо 🙂"
    v >= 2.5f -> "так себе 😐"
    v >= 1.5f -> "грустно 😔"
    else -> "тяжело 😢"
}
