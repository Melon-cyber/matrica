package app.rostok.habits.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

data class CheckItem(val text: String, val done: Boolean = false)

/** A note: free text and/or a checklist, with a colour; it can be pinned and linked to a habit. */
data class Note(
    val id: String,
    val title: String = "",
    val text: String = "",
    val checklist: List<CheckItem> = emptyList(),
    val color: Long = 0,
    val pinned: Boolean = false,
    val habitId: String = "",
    val created: Long = System.currentTimeMillis(),
    val updated: Long = System.currentTimeMillis(),
) {
    val isEmpty: Boolean get() = title.isBlank() && text.isBlank() && checklist.none { it.text.isNotBlank() }
}

/** Soft note backgrounds on the dark theme; 0 means the plain panel colour. */
val NOTE_COLORS = listOf(0L, 0xFF2E4A3A, 0xFF2B3D55, 0xFF4A3A22, 0xFF4A2A33, 0xFF3A2F52, 0xFF24484A, 0xFF44462A)

class NotesStore(context: Context) {
    private val file = File(context.filesDir, "notes.json")
    private val gson = Gson()
    private val lock = Any()
    private val mNotes = MutableStateFlow(load())
    val notes: StateFlow<List<Note>> = mNotes.asStateFlow()

    fun save(n: Note): Note {
        val clean = n.copy(id = n.id.ifBlank { UUID.randomUUID().toString() }, title = n.title.trim(), text = n.text.trimEnd(),
            checklist = n.checklist.filter { it.text.isNotBlank() }, updated = System.currentTimeMillis())
        synchronized(lock) { mNotes.value = mNotes.value.filter { it.id != clean.id } + clean; write() }
        return clean
    }

    fun delete(id: String): Note? = synchronized(lock) {
        val old = mNotes.value.firstOrNull { it.id == id } ?: return null
        mNotes.value = mNotes.value.filter { it.id != id }; write(); old
    }

    fun exportJson(): String = gson.toJson(mNotes.value)

    /** Adds notes from a backup that are not here yet. Returns how many. */
    fun importJson(text: String): Int {
        val other = gson.fromJson<List<Note>>(text, object : TypeToken<List<Note>>() {}.type).orEmpty().filter { it?.id != null }
        var added = 0
        synchronized(lock) {
            val known = mNotes.value.map { it.id }.toSet()
            @Suppress("USELESS_ELVIS", "SENSELESS_COMPARISON")
            val fresh = other.filter { it.id !in known }.map { n -> n.copy(title = n.title ?: "", text = n.text ?: "", habitId = n.habitId ?: "", checklist = (n.checklist ?: emptyList()).filter { it?.text != null }) }
            added = fresh.size
            if (fresh.isNotEmpty()) { mNotes.value = mNotes.value + fresh; write() }
        }
        return added
    }

    fun restore(n: Note) = synchronized(lock) { mNotes.value = mNotes.value.filter { it.id != n.id } + n; write() }

    private fun load(): List<Note> = runCatching {
        gson.fromJson<List<Note>>(file.readText(), object : TypeToken<List<Note>>() {}.type)
    }.getOrNull().orEmpty().filter { it?.id != null }.map { n ->
        @Suppress("USELESS_ELVIS", "SENSELESS_COMPARISON")
        n.copy(title = n.title ?: "", text = n.text ?: "", habitId = n.habitId ?: "", checklist = (n.checklist ?: emptyList()).filter { it?.text != null })
    }

    private fun write() {
        val temp = File(file.parentFile, "notes.json.tmp")
        runCatching {
            temp.writeText(gson.toJson(mNotes.value))
            if (!temp.renameTo(file)) { file.delete(); temp.renameTo(file) }
        }
    }
}
