package app.rostok.habits.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.Entry
import app.rostok.habits.data.Media
import app.rostok.habits.data.done
import app.rostok.habits.data.plural
import app.rostok.habits.data.weekStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class Period(val label: String) { WEEK("Неделя"), MONTH("Месяц"), YEAR("Год") }

/** First and last day of the period that contains [anchor]. */
fun range(period: Period, anchor: LocalDate): Pair<LocalDate, LocalDate> = when (period) {
    Period.WEEK -> weekStart(anchor).let { it to it.plusDays(6) }
    Period.MONTH -> anchor.withDayOfMonth(1).let { it to it.plusMonths(1).minusDays(1) }
    Period.YEAR -> anchor.withDayOfYear(1).let { it to it.plusYears(1).minusDays(1) }
}

fun periodTitle(period: Period, from: LocalDate, to: LocalDate): String = when (period) {
    Period.WEEK -> if (from.month == to.month) "${from.dayOfMonth}–${to.format(DateTimeFormatter.ofPattern("d MMMM", RU))}"
        else "${from.format(DateTimeFormatter.ofPattern("d MMM", RU))} – ${to.format(DateTimeFormatter.ofPattern("d MMM", RU))}"
    Period.MONTH -> from.format(DateTimeFormatter.ofPattern("LLLL yyyy", RU)).replaceFirstChar { it.uppercase() }
    Period.YEAR -> "${from.year} год"
}

private data class Summary(val entries: List<Entry>, val visuals: List<Media>, val voices: Int, val words: Int, val moods: List<Pair<LocalDate, String>>, val habitShare: Float?, val quotes: List<Entry>)

private fun summarize(entries: List<Entry>, model: HabitsViewModel, from: LocalDate, to: LocalDate): Summary {
    val inRange = entries.filter { !it.day.isBefore(from) && !it.day.isAfter(to) }.sortedBy { it.date }
    val habits = model.state.value.habits.filter { !it.archived }
    val marks = model.state.value.marks
    var planned = 0; var done = 0
    var d = from
    val last = minOf(to, LocalDate.now())
    while (!d.isAfter(last)) {
        val (list, _) = dayList(habits, marks, d)
        planned += list.size; done += list.count { marks.done(it, d) }
        d = d.plusDays(1)
    }
    return Summary(
        entries = inRange,
        visuals = inRange.flatMap { e -> e.media.filter { it.type != Media.AUDIO } },
        voices = inRange.sumOf { e -> e.media.count { it.type == Media.AUDIO } },
        words = inRange.sumOf { e -> e.text.split(Regex("\\s+")).count { it.isNotBlank() } },
        moods = inRange.filter { it.mood.isNotEmpty() }.map { it.day to it.mood },
        habitShare = if (planned > 0) done.toFloat() / planned else null,
        quotes = inRange.filter { it.text.length >= 20 }.sortedByDescending { it.text.length.coerceAtMost(220) + it.media.size * 40 }.take(4).sortedBy { it.date },
    )
}

private fun quote(text: String): String = text.lines().firstOrNull { it.isNotBlank() }.orEmpty().let { if (it.length > 160) it.take(157).trimEnd() + "…" else it }

@Composable fun CollageScreen(model: HabitsViewModel, back: () -> Unit) {
    val entries by model.entries.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    var anchorText by rememberSaveable { mutableStateOf(today.toString()) }
    val anchor = LocalDate.parse(anchorText)
    val (from, to) = range(period, anchor)
    val s = remember(entries, period, anchorText) { summarize(entries, model, from, to) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var viewing by remember { mutableStateOf<File?>(null) }
    var sharing by remember { mutableStateOf(false) }
    viewing?.let { f -> PhotoViewer(f) { viewing = null } }
    val step = { n: Long -> anchorText = when (period) { Period.WEEK -> anchor.plusWeeks(n); Period.MONTH -> anchor.plusMonths(n); Period.YEAR -> anchor.plusYears(n) }.toString() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад") }
                Text("Коллаж", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (s.entries.isNotEmpty()) IconButton(onClick = {
                    if (!sharing) { sharing = true; scope.launch { shareCollage(context, model, s, periodTitle(period, from, to)); sharing = false } }
                }) { Icon(Icons.Rounded.Share, "Поделиться картинкой") }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Period.entries.forEach { p -> FilterChip(period == p, { period = p }, label = { Text(p.label) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent, selectedLabelColor = Ink)) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { step(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Раньше") }
                Text(periodTitle(period, from, to), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(onClick = { step(1) }, enabled = to.isBefore(today)) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Позже") }
            }
        }
        if (s.entries.isEmpty()) item { Text("В это время записей нет. Коллаж соберётся из текста, фото, видео и голосовых дневника.", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp)) }
        else {
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("${s.entries.size}", plural(s.entries.size, "запись", "записи", "записей"))
                    if (s.visuals.isNotEmpty()) Stat("${s.visuals.size}", "фото и видео")
                    if (s.voices > 0) Stat("${s.voices}", plural(s.voices, "голосовое", "голосовых", "голосовых"))
                    if (s.words > 0) Stat("${s.words}", plural(s.words, "слово", "слова", "слов"))
                    s.habitShare?.let { Stat("${(it * 100).toInt()}%", "привычек сделано") }
                }
            }
            if (s.moods.isNotEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).clip(RoundedCornerShape(20.dp)).background(Panel).padding(14.dp)) {
                    Text("Настроение", style = MaterialTheme.typography.titleSmall, color = Muted)
                    if (period == Period.YEAR) {
                        val top = s.moods.groupingBy { it.second }.eachCount().entries.sortedByDescending { it.value }.take(5)
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) { top.forEach { (m, n) -> Text("$m $n", fontSize = 20.sp) } }
                    } else Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.moods.forEach { (d, m) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(m, fontSize = 22.sp); Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = Muted) } }
                    }
                }
            }
            // Photos in alternating rows: one big with two small, then three equal; quotes between the rows.
            val rows = s.visuals.chunked(3)
            rows.forEachIndexed { i, row ->
                item(key = "row$i") { MosaicRow(model, row, big = i % 2 == 0, flip = i % 4 == 2, open = { m -> if (m.type == Media.VIDEO) openVideo(context, model.diary.file(m)) else viewing = model.diary.file(m) }) }
                s.quotes.getOrNull(i)?.let { q -> item(key = "q$i") { Quote(q) } }
            }
            s.quotes.drop(rows.size).forEachIndexed { i, q -> item(key = "qq$i") { Quote(q) } }
        }
    }
}

@Composable private fun Stat(value: String, label: String) {
    Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Panel).padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Accent)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}

@Composable private fun Quote(e: Entry) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).clip(RoundedCornerShape(20.dp)).background(Panel).padding(16.dp)) {
        Text("«${quote(e.text)}»", style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), maxLines = 5, overflow = TextOverflow.Ellipsis)
        Text("${e.mood} ${e.day.format(DateTimeFormatter.ofPattern("d MMMM", RU))}".trim(), style = MaterialTheme.typography.labelMedium, color = Muted, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable private fun MosaicRow(model: HabitsViewModel, row: List<Media>, big: Boolean, flip: Boolean, open: (Media) -> Unit) {
    val gap = 6.dp
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
        if (big && row.size == 3) {
            val bigOne = @Composable { Thumb(model.diary.file(row[0]), row[0], Modifier.weight(2f).aspectRatio(1f)) { open(row[0]) } }
            val small = @Composable {
                Column(Modifier.weight(1f).aspectRatio(.5f), verticalArrangement = Arrangement.spacedBy(gap)) {
                    row.drop(1).forEach { m -> Box(Modifier.weight(1f).fillMaxWidth()) { Thumb(model.diary.file(m), m, Modifier.fillMaxSize()) { open(m) } } }
                }
            }
            if (flip) { small(); bigOne() } else { bigOne(); small() }
        } else {
            row.forEach { m -> Thumb(model.diary.file(m), m, Modifier.weight(1f).aspectRatio(if (row.size == 1) 1.6f else 1f)) { open(m) } }
            if (row.size == 2) Box(Modifier.weight(0.001f).fillMaxHeight())
        }
    }
}

/** Draws the collage into one picture (1080 px wide) and opens the share sheet. */
private suspend fun shareCollage(context: Context, model: HabitsViewModel, s: Summary, title: String) {
    val file = withContext(Dispatchers.IO) {
        runCatching {
            val width = 1080; val pad = 56; val gap = 12
            val photos = s.visuals.take(12)
            val cols = 3
            val cell = (width - pad * 2 - gap * (cols - 1)) / cols
            val gridRows = (photos.size + cols - 1) / cols
            val quotes = s.quotes.take(2)
            val height = pad + 120 + 70 + (if (s.moods.isNotEmpty()) 90 else 0) + gridRows * (cell + gap) + quotes.size * 170 + 110
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Ink.toArgb())
            val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SoftWhite.toArgb(); textSize = 72f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Muted.toArgb(); textSize = 36f }
            val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Accent.toArgb(); textSize = 38f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            var y = pad + 72f
            c.drawText(title, pad.toFloat(), y, bold)
            y += 70f
            val stats = buildList {
                add("${s.entries.size} ${plural(s.entries.size, "запись", "записи", "записей")}")
                if (s.visuals.isNotEmpty()) add("${s.visuals.size} фото и видео")
                s.habitShare?.let { add("привычки ${(it * 100).toInt()}%") }
            }.joinToString("  ·  ")
            c.drawText(stats, pad.toFloat(), y, accent)
            y += 40f
            if (s.moods.isNotEmpty()) {
                val emoji = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 56f }
                c.drawText(s.moods.map { it.second }.take(14).joinToString(" "), pad.toFloat(), y + 60f, emoji)
                y += 90f
            }
            y += 20f
            photos.forEachIndexed { i, m ->
                val left = pad + (i % cols) * (cell + gap); val top = y.toInt() + (i / cols) * (cell + gap)
                thumbBitmap(model.diary.file(m), m.type == Media.VIDEO, cell)?.let { b ->
                    val side = minOf(b.width, b.height)
                    val src = Rect((b.width - side) / 2, (b.height - side) / 2, (b.width + side) / 2, (b.height + side) / 2)
                    c.save(); val path = android.graphics.Path().apply { addRoundRect(RectF(left.toFloat(), top.toFloat(), (left + cell).toFloat(), (top + cell).toFloat()), 24f, 24f, android.graphics.Path.Direction.CW) }
                    c.clipPath(path); c.drawBitmap(b, src, Rect(left, top, left + cell, top + cell), Paint(Paint.FILTER_BITMAP_FLAG)); c.restore()
                    b.recycle()
                }
            }
            y += gridRows * (cell + gap) + 30f
            val quotePaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = SoftWhite.toArgb(); textSize = 38f; typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC) }
            quotes.forEach { q ->
                val text = android.text.TextUtils.ellipsize("«${quote(q.text)}»", quotePaint, (width - pad * 2) * 2.6f, android.text.TextUtils.TruncateAt.END).toString()
                val layout = android.text.StaticLayout.Builder.obtain(text, 0, text.length, quotePaint, width - pad * 2).setMaxLines(3).build()
                c.save(); c.translate(pad.toFloat(), y); layout.draw(c); c.restore()
                y += 170f
            }
            c.drawText("Матрица · дневник", pad.toFloat(), height - pad.toFloat() + 10f, small)
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            File(dir, "collage.png").also { out -> out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }; bmp.recycle() }
        }.getOrNull()
    } ?: run { model.message("Не удалось собрать картинку"); return }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    runCatching {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Поделиться коллажем"))
    }
}

/** A small decoded copy of a photo, or the first frame of a video, at least [size] px on the short side. */
private fun thumbBitmap(file: File, video: Boolean, size: Int): Bitmap? = runCatching {
    if (video) MediaMetadataRetriever().run { setDataSource(file.absolutePath); val b = getFrameAtTime(0); release(); b }
    else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= size) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        // Phone cameras store the turn of the photo separately; apply it so the picture is upright.
        val degrees = when (android.media.ExifInterface(file.absolutePath).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f || bitmap == null) bitmap
        else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, android.graphics.Matrix().apply { postRotate(degrees) }, true).also { if (it !== bitmap) bitmap.recycle() }
    }
}.getOrNull()
