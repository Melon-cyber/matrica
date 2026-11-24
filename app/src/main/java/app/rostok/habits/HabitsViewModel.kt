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
import app.rostok.habits.data.Backup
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

    private val mBusy = MutableStateFlow(false)
    /** True while a backup is being saved or restored (photos and videos can take a while). */
    val busy = mBusy.asStateFlow()

    /** Saves everything (habits, diary with photos, videos and voice notes, notes) into one ZIP file. */
    fun export(uri: Uri) {
        if (mBusy.value) return
        mBusy.value = true
        message("Сохраняем копию…")
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { app.contentResolver.openOutputStream(uri)?.use { Backup.write(it, store, app.diary, app.notes) } != null }.getOrDefault(false)
            }
            mBusy.value = false
            message(if (ok) "Копия сохранена: привычки, дневник с фото и видео, заметки" else "Не удалось сохранить файл")
        }
    }

    fun import(uri: Uri) {
        if (mBusy.value) return
        mBusy.value = true
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val head = app.contentResolver.openInputStream(uri)?.use { s -> ByteArray(2).also { s.read(it) } } ?: return@runCatching null
                    if (Backup.isZip(head)) app.contentResolver.openInputStream(uri)?.use { Backup.read(it, store, app.diary, app.notes) }?.let { r ->
                        "Восстановлено: привычек ${r.habits}, записей ${r.entries}, заметок ${r.notes}"
                    } else app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }?.let { store.importJson(it) }?.let { "Восстановлено. Новых привычек: $it" }
                }.getOrNull()
            }
            mBusy.value = false
            message(text ?: "Это не копия Матрицы")
        }
    }
}
