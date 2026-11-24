package app.rostok.habits.data

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** What came back from a backup. */
data class Restored(val habits: Int, val entries: Int, val notes: Int)

/**
 * A full copy of Матрица in one ZIP file: habits with their marks, the diary with every photo,
 * video and voice note, and the notes. It can be saved anywhere, Google Drive included.
 */
object Backup {
    private const val HABITS = "rostok.json"
    private const val DIARY = "diary.json"
    private const val NOTES = "notes.json"
    private const val MEDIA = "diary/"

    fun write(out: OutputStream, store: Store, diary: DiaryStore, notes: NotesStore) {
        ZipOutputStream(out.buffered()).use { zip ->
            fun text(name: String, value: String) { zip.putNextEntry(ZipEntry(name)); zip.write(value.toByteArray()); zip.closeEntry() }
            text(HABITS, store.exportJson())
            text(DIARY, diary.exportJson())
            text(NOTES, notes.exportJson())
            // Photos and videos are already compressed; storing them as they are is much faster.
            val used = diary.entries.value.flatMap { e -> e.media.map { it.file } }.toSet()
            diary.dir.listFiles()?.filter { it.isFile && it.name in used }?.forEach { f ->
                zip.putNextEntry(ZipEntry(MEDIA + f.name))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** True when the stream starts like a ZIP file (older copies are plain JSON with habits only). */
    fun isZip(head: ByteArray) = head.size >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()

    /** Adds everything from a backup to what is on the phone; nothing here is replaced or removed. */
    fun read(input: InputStream, store: Store, diary: DiaryStore, notes: NotesStore): Restored {
        var habitsJson: String? = null; var diaryJson: String? = null; var notesJson: String? = null
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                when {
                    e.isDirectory -> {}
                    e.name == HABITS -> habitsJson = zip.readBytes().toString(Charsets.UTF_8)
                    e.name == DIARY -> diaryJson = zip.readBytes().toString(Charsets.UTF_8)
                    e.name == NOTES -> notesJson = zip.readBytes().toString(Charsets.UTF_8)
                    e.name.startsWith(MEDIA) -> {
                        val name = e.name.removePrefix(MEDIA)
                        // Only plain file names: nothing from the archive may land outside the diary folder.
                        if (name.isNotEmpty() && '/' !in name && '\\' !in name && !name.startsWith(".")) {
                            val target = File(diary.dir, name)
                            if (!target.exists()) {
                                val temp = File(diary.dir, "$name.part")
                                temp.outputStream().use { zip.copyTo(it) }
                                temp.renameTo(target)
                            }
                        }
                    }
                }
                zip.closeEntry()
            }
        }
        return Restored(
            habits = habitsJson?.let { runCatching { store.importJson(it) }.getOrNull() } ?: 0,
            entries = diaryJson?.let { runCatching { diary.importJson(it) }.getOrNull() } ?: 0,
            notes = notesJson?.let { runCatching { notes.importJson(it) }.getOrNull() } ?: 0,
        )
    }
}
