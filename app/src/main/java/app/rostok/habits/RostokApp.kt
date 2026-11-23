package app.rostok.habits

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import app.rostok.habits.data.DiaryStore
import app.rostok.habits.data.NotesStore
import app.rostok.habits.data.Store
import app.rostok.habits.system.Reminders
import app.rostok.habits.system.TodayWidget

class RostokApp : Application(), ImageLoaderFactory {
    /** Every change refreshes the home-screen widget and the reminder alarms. */
    val store by lazy { Store(this) { TodayWidget.refresh(this); Reminders.scheduleAll(this) } }
    val diary by lazy { DiaryStore(this) }
    val notes by lazy { NotesStore(this) }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Reminders.CHANNEL, "Напоминания о привычках", NotificationManager.IMPORTANCE_DEFAULT))
        Reminders.scheduleAll(this)
        Thread { runCatching { diary.cleanUp() } }.start()
    }

    /** Images for the diary; video files show their first frame. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this).components { add(VideoFrameDecoder.Factory()) }.crossfade(true).build()
}
