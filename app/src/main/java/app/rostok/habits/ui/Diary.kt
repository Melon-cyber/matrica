package app.rostok.habits.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.Entry
import app.rostok.habits.data.MOODS
import app.rostok.habits.data.Media
import app.rostok.habits.system.VoicePlayer
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

fun dayTitle(day: LocalDate, today: LocalDate = LocalDate.now()): String = when (day) {
    today -> "Сегодня"
    today.minusDays(1) -> "Вчера"
    else -> day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "d MMMM, EEEE" else "d MMMM yyyy", RU))
}

/** Opens a diary video in the phone's own player. */
fun openVideo(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    try { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) } catch (_: ActivityNotFoundException) {}
}

@Composable fun DiaryScreen(model: HabitsViewModel, edit: (Entry) -> Unit, collage: () -> Unit) {
    val entries by model.entries.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    var viewing by remember { mutableStateOf<File?>(null) }
    viewing?.let { f -> PhotoViewer(f) { viewing = null } }
    val byDay = entries.sortedWith(compareByDescending<Entry> { it.date }.thenByDescending { it.created }).groupBy { it.day }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Дневник", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                if (entries.isNotEmpty()) TextButton(onClick = collage) { Icon(Icons.Rounded.AutoAwesomeMosaic, null); Text("  Коллаж") }
            }
        }
        if (entries.none { it.day == today }) item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).clip(RoundedCornerShape(22.dp)).background(Panel)
                .clickable { edit(Entry("", today.toString())) }.padding(20.dp)) {
                Text("Как прошёл день?", style = MaterialTheme.typography.titleLarge)
                Text(if (entries.isEmpty()) "Пиши пару строк, добавляй фото, видео и голосовые. В конце недели, месяца и года Матрица соберёт из них красивый коллаж."
                    else "Пара строк, фото или голосовое — нажми, чтобы записать.", color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                // A tap on a mood starts today's entry with it.
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MOODS.take(6).forEach { m -> Text(m, fontSize = 24.sp, modifier = Modifier.clip(CircleShape).clickable { edit(Entry("", today.toString(), mood = m)) }.padding(2.dp)) }
                }
            }
        }
        item { OnThisDayCard(model, entries, today, open = edit, photo = { viewing = it }) }
        byDay.forEach { (day, list) ->
            item(key = "d$day") { Text(dayTitle(day, today), style = MaterialTheme.typography.titleSmall, color = Muted, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp)) }
            items(list, key = { it.id }) { e -> EntryCard(model, e, open = { edit(e) }, photo = { viewing = it }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun EntryCard(model: HabitsViewModel, e: Entry, open: () -> Unit, photo: (File) -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(Panel).clickable(onClick = open).padding(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            if (e.mood.isNotEmpty()) Text(e.mood, fontSize = 26.sp, modifier = Modifier.padding(end = 10.dp))
            if (e.text.isNotBlank()) Text(e.text, style = MaterialTheme.typography.bodyLarge, maxLines = if (expanded) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clickable { expanded = !expanded })
        }
        val visuals = e.media.filter { it.type != Media.AUDIO }
        if (visuals.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 3) {
            visuals.forEach { m -> Thumb(model.diary.file(m), m, Modifier.weight(1f).aspectRatio(1f)) { if (m.type == Media.VIDEO) openVideo(context, model.diary.file(m)) else photo(model.diary.file(m)) } }
            repeat((3 - visuals.size % 3) % 3) { Box(Modifier.weight(1f)) }
        }
        e.media.filter { it.type == Media.AUDIO }.forEach { m -> VoiceChip(model.diary.file(m), m.durationMs) }
    }
}

@Composable fun Thumb(file: File, m: Media, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Elevated).clickable(onClick = onClick)
        .semantics { contentDescription = if (m.type == Media.VIDEO) "Видео ${clock(m.durationMs)}" else "Фото" }, contentAlignment = Alignment.Center) {
        AsyncImage(file, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (m.type == Media.VIDEO) Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White)
        }
    }
}

@Composable fun VoiceChip(file: File, length: Long) {
    val playing by VoicePlayer.playing.collectAsStateWithLifecycle()
    val on = playing == file.name
    Row(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(Elevated).clickable { VoicePlayer.toggle(file) }.padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (on) "Пауза" else "Слушать голосовое", tint = Accent, modifier = Modifier.size(20.dp))
        Text("  Голосовое · ${clock(length)}", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable fun PhotoViewer(file: File, close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = close), contentAlignment = Alignment.Center) {
            AsyncImage(file, "Фото", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            IconButton(onClick = close, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) { Icon(Icons.Rounded.Close, "Закрыть", tint = Color.White) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable fun EntryEditor(model: HabitsViewModel, start: Entry, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(start.text) }
    var mood by remember { mutableStateOf(start.mood) }
    var day by remember { mutableStateOf(start.day) }
    val media = remember { mutableStateListOf<Media>().apply { addAll(start.media) } }
    var recording by remember { mutableStateOf(false) }
    var recordStart by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(0L) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(recording) { while (recording) { now = System.currentTimeMillis(); delay(250) } }

    val add: (List<android.net.Uri>) -> Unit = { uris -> if (uris.isNotEmpty()) scope.launch { busy = true; media.addAll(model.importMedia(uris)); busy = false } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { add(it) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { add(it) }
    val toggleRecord = {
        if (recording) { model.stopVoice()?.let(media::add); recording = false }
        else if (model.startVoice()) { recording = true; recordStart = System.currentTimeMillis() }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) toggleRecord() else model.message("Без доступа к микрофону голосовое не записать") }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }; pickDate = false }) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Отмена") } }) { DatePicker(state) }
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Удалить запись?") },
        text = { Text("Текст, фото, видео и голосовые этой записи удалятся из Матрицы. Файлы в галерее телефона останутся.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; model.deleteEntry(start); close() }) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } })

    ModalBottomSheet(onDismissRequest = { if (recording) toggleRecord(); close() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Panel) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (start.id.isBlank()) "Новая запись" else "Запись", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                AssistChip(onClick = { pickDate = true }, label = { Text(dayTitle(day)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MOODS.forEach { m ->
                    Box(Modifier.size(32.dp).clip(CircleShape).background(if (m == mood) Accent.copy(alpha = .3f) else Color.Transparent).clickable { mood = if (mood == m) "" else m }
                        .semantics { contentDescription = "Настроение $m" }, contentAlignment = Alignment.Center) { Text(m, fontSize = 20.sp) }
                }
            }
            OutlinedTextField(text, { text = it }, placeholder = { Text("Что было сегодня? Что запомнилось?") }, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null) }, label = { Text("Фото и видео") })
                AssistChip(onClick = { files.launch(arrayOf("image/*", "video/*", "audio/*")) }, leadingIcon = { Icon(Icons.Rounded.AttachFile, null) }, label = { Text("Файлы") })
            }
            Button(onClick = {
                if (recording || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) toggleRecord()
                else mic.launch(Manifest.permission.RECORD_AUDIO)
            }, colors = ButtonDefaults.buttonColors(containerColor = if (recording) Color(0xFFFF8A80) else Elevated, contentColor = if (recording) Ink else SoftWhite), modifier = Modifier.fillMaxWidth()) {
                Icon(if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic, null)
                Text(if (recording) "  Остановить запись · ${clock(now - recordStart)}" else "  Записать голосовое")
            }
            if (busy) Text("Добавляем файлы…", color = Muted, style = MaterialTheme.typography.bodySmall)
            val visuals = media.filter { it.type != Media.AUDIO }
            if (visuals.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 4) {
                visuals.forEach { m ->
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        Thumb(model.diary.file(m), m, Modifier.fillMaxSize()) {}
                        Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(Color(0xAA000000)).clickable { media.remove(m) }
                            .semantics { contentDescription = "Убрать" }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                }
                repeat((4 - visuals.size % 4) % 4) { Box(Modifier.weight(1f)) }
            }
            media.filter { it.type == Media.AUDIO }.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { VoiceChip(model.diary.file(m), m.durationMs) }
                    IconButton(onClick = { media.remove(m) }) { Icon(Icons.Rounded.Close, "Убрать голосовое") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (start.id.isNotBlank()) TextButton(onClick = { confirmDelete = true }) { Text("Удалить", color = Color(0xFFFF8A80)) }
                Box(Modifier.weight(1f))
                OutlinedButton(onClick = { if (recording) toggleRecord(); close() }) { Text("Отмена") }
                Button(onClick = {
                    if (recording) toggleRecord()
                    model.saveEntry(start.copy(text = text, mood = mood, date = day.toString(), media = media.toList())); close()
                }, enabled = !busy && (text.isNotBlank() || media.isNotEmpty() || mood.isNotEmpty() || recording),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink), modifier = Modifier.padding(start = 8.dp)) { Text("Сохранить") }
            }
        }
    }
}
