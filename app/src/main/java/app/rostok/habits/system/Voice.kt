package app.rostok.habits.system

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** Records voice notes for the diary (AAC in .m4a). */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var output: File? = null
    private var started = 0L

    fun start(file: File): Boolean = runCatching {
        stop()
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioEncodingBitRate(96_000)
        r.setAudioSamplingRate(44_100)
        r.setOutputFile(file.absolutePath)
        r.prepare(); r.start()
        recorder = r; output = file; started = System.currentTimeMillis()
        true
    }.getOrElse { recorder?.release(); recorder = null; false }

    /** Stops and returns the file with its length, or null if nothing usable was recorded. */
    fun stop(): Pair<File, Long>? {
        val r = recorder ?: return null
        val length = System.currentTimeMillis() - started
        val ok = runCatching { r.stop() }.isSuccess
        r.release(); recorder = null
        val f = output; output = null
        return if (ok && f != null && f.length() > 0 && length > 500) f to length else { f?.delete(); null }
    }
}

/** Plays one voice note at a time. */
object VoicePlayer {
    private var player: MediaPlayer? = null
    private val mPlaying = MutableStateFlow<String?>(null)
    /** File name of the note playing now. */
    val playing: StateFlow<String?> = mPlaying.asStateFlow()

    fun toggle(file: File) {
        if (mPlaying.value == file.name) { stop(); return }
        stop()
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { stop() }
                prepare(); start()
            }
        }.getOrNull()
        mPlaying.value = if (player != null) file.name else null
    }

    fun stop() {
        player?.runCatching { stop(); release() }
        player = null
        mPlaying.value = null
    }
}
