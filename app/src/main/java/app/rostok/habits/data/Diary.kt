package app.rostok.habits.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** A photo, video or voice note kept inside the app's private folder. */
data class Media(val type: String, val file: String, val durationMs: Long = 0) {
    companion object { const val PHOTO = "photo"; const val VIDEO = "video"; const val AUDIO = "audio" }
}

/** One diary entry: words, a mood and any number of photos, videos and voice notes. */
data class Entry(
    val id: String,
    val date: String = LocalDate.now().toString(),
    val created: Long = System.currentTimeMillis(),
    val text: String = "",
    val mood: String = "",
    val media: List<Media> = emptyList(),
) {
    val day: LocalDate get() = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
}

val MOODS = listOf("😄", "🙂", "😐", "😔", "😢", "😡", "😴", "🤒", "🥳", "😍")

/** The diary: entries in one JSON file and media files next to it. Nothing leaves the phone. */
class DiaryStore(private val context: Context) {
    val dir = File(context.filesDir, "diary").apply { mkdirs() }
    private val file = File(context.filesDir, "diary.json")
    private val gson = Gson()
    private val lock = Any()
    private val mEntries = MutableStateFlow(load())
    val entries: StateFlow<List<Entry>> = mEntries.asStateFlow()

    fun file(media: Media) = File(dir, media.file)

    fun save(entry: Entry): Entry {
        val clean = entry.copy(id = entry.id.ifBlank { UUID.randomUUID().toString() }, text = entry.text.trim())
        synchronized(lock) {
            val old = mEntries.value.firstOrNull { it.id == clean.id }
            // Files dropped from the entry while editing are removed from the phone too.
            old?.media?.filter { m -> clean.media.none { it.file == m.file } }?.forEach { File(dir, it.file).delete() }
            mEntries.value = mEntries.value.filter { it.id != clean.id } + clean
            write()
        }
        return clean
    }

    fun delete(id: String) = synchronized(lock) {
        mEntries.value.firstOrNull { it.id == id }?.media?.forEach { File(dir, it.file).delete() }
        mEntries.value = mEntries.value.filter { it.id != id }
        write()
    }

    /** Copies a picked photo, video or audio file into the diary folder. */
    suspend fun import(uri: Uri): Media? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri).orEmpty()
            val type = when {
                mime.startsWith("image/") -> Media.PHOTO
                mime.startsWith("video/") -> Media.VIDEO
                mime.startsWith("audio/") -> Media.AUDIO
                else -> return@runCatching null
            }
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: when (type) { Media.PHOTO -> "jpg"; Media.VIDEO -> "mp4"; else -> "m4a" }
            val name = "${UUID.randomUUID()}.$ext"
            resolver.openInputStream(uri)?.use { input -> File(dir, name).outputStream().use { input.copyTo(it) } } ?: return@runCatching null
            Media(type, name, if (type == Media.PHOTO) 0 else duration(File(dir, name)))
        }.getOrNull()
    }

    fun exportJson(): String = gson.toJson(mEntries.value)

    /** Adds entries from a backup that are not here yet; their media files must already be in [dir]. Returns how many. */
    fun importJson(text: String): Int {
        val other = gson.fromJson<List<Entry>>(text, object : TypeToken<List<Entry>>() {}.type).orEmpty().filter { it?.id != null }
        var added = 0
        synchronized(lock) {
            val known = mEntries.value.map { it.id }.toSet()
            @Suppress("USELESS_ELVIS", "SENSELESS_COMPARISON")
            val fresh = other.filter { it.id !in known }.map { e ->
                e.copy(date = e.date ?: LocalDate.now().toString(), text = e.text ?: "", mood = e.mood ?: "",
                    media = (e.media ?: emptyList()).filter { it?.file != null && it.type != null && File(dir, it.file).isFile })
            }
            added = fresh.size
            if (fresh.isNotEmpty()) { mEntries.value = mEntries.value + fresh; write() }
        }
        return added
    }

    fun newVoiceFile(): File = File(dir, "${UUID.randomUUID()}.m4a")

    fun duration(f: File): Long = runCatching {
        MediaMetadataRetriever().run { setDataSource(f.absolutePath); val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0; release(); d }
    }.getOrDefault(0)

    /** Removes files that no entry uses any more, e.g. a voice note recorded but never saved. */
    fun cleanUp() {
        val used = mEntries.value.flatMap { e -> e.media.map { it.file } }.toSet()
        dir.listFiles()?.filter { it.name !in used && System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
    }

    private fun load(): List<Entry> = runCatching {
        gson.fromJson<List<Entry>>(file.readText(), object : TypeToken<List<Entry>>() {}.type)
    }.getOrNull().orEmpty().filter { it?.id != null }.map { e ->
        @Suppress("USELESS_ELVIS", "SENSELESS_COMPARISON")
        e.copy(date = e.date ?: LocalDate.now().toString(), text = e.text ?: "", mood = e.mood ?: "", media = (e.media ?: emptyList()).filter { it?.file != null && it.type != null })
    }

    private fun write() {
        val temp = File(file.parentFile, "diary.json.tmp")
        runCatching {
            temp.writeText(gson.toJson(mEntries.value))
            if (!temp.renameTo(file)) { file.delete(); temp.renameTo(file) }
        }
    }
}
