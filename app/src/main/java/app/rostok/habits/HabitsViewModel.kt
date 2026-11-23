package app.rostok.habits

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.rostok.habits.data.Entry
import app.rostok.habits.data.Habit
import app.rostok.habits.data.Media
import app.rostok.habits.data.Note
import app.rostok.habits.system.VoicePlayer
import app.rostok.habits.system.VoiceRecorder
import app.rostok.habits.data.Saved
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class HabitsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RostokApp
    private val store = app.store
    val state: StateFlow<Saved> = store.state

    private val mToday = MutableStateFlow(LocalDate.now())
    /** The date changes by itself after midnight while the app stays open. */
    val today = mToday.asStateFlow()
    private val mMessage = MutableStateFlow<String?>(null)
    val message = mMessage.asStateFlow()

    init {
        viewModelScope.launch { while (isActive) { delay(30_000); LocalDate.now().let { if (it != mToday.value) mToday.value = it } } }
    }

    fun message(text: String?) { mMessage.value = text }

    // ---- Diary ----
    val diary = app.diary
    val entries = app.diary.entries
    private val recorder = VoiceRecorder(application)
    private var recording: java.io.File? = null

    fun saveEntry(e: Entry) = diary.save(e)
    fun deleteEntry(e: Entry) { diary.delete(e.id); message("Запись удалена") }

    // ---- Notes ----
    val notes = app.notes.notes
    fun saveNote(n: Note) = app.notes.save(n)
    fun deleteNote(n: Note) { app.notes.delete(n.id); message("Заметка удалена") }
    suspend fun importMedia(uris: List<android.net.Uri>): List<Media> = uris.mapNotNull { diary.import(it) }.also {
        if (it.size < uris.size) message("Некоторые файлы не удалось добавить")
    }
    fun startVoice(): Boolean { val f = diary.newVoiceFile(); recording = f; return recorder.start(f).also { if (!it) message("Не удалось включить микрофон") } }
    fun stopVoice(): Media? = recorder.stop()?.let { (f, length) -> Media(Media.AUDIO, f.name, length) }.also { recording = null }
    override fun onCleared() { recorder.stop(); VoicePlayer.stop() }
    fun tap(habit: Habit, day: LocalDate) = store.tap(habit.id, day)
    fun setCount(habit: Habit, day: LocalDate, count: Int) = store.setCount(habit.id, day, count)
    fun save(habit: Habit): Habit = store.save(habit)
    fun delete(habit: Habit) { store.delete(habit.id); message("Привычка «${habit.name}» удалена") }
    fun archive(habit: Habit, archived: Boolean) { store.archive(habit.id, archived); message(if (archived) "«${habit.name}» в архиве. Вернуть можно в «Обзоре»." else "«${habit.name}» снова в списке") }
    fun move(habit: Habit, delta: Int) = store.move(habit.id, delta)

    fun export(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { app.contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson().toByteArray()) } != null }.getOrDefault(false) }
            message(if (ok) "Копия сохранена" else "Не удалось сохранить файл")
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull() }
            val added = text?.let { runCatching { store.importJson(it) }.getOrNull() }
            message(if (added == null) "Это не копия Матрицы" else "Восстановлено. Новых привычек: $added")
        }
    }
}
