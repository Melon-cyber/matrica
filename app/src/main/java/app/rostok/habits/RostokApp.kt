package app.rostok.habits

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import app.rostok.habits.data.Store
import app.rostok.habits.system.Reminders
import app.rostok.habits.system.TodayWidget

class RostokApp : Application() {
    /** Every change refreshes the home-screen widget and the reminder alarms. */
    val store by lazy { Store(this) { TodayWidget.refresh(this); Reminders.scheduleAll(this) } }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Reminders.CHANNEL, "Напоминания о привычках", NotificationManager.IMPORTANCE_DEFAULT))
        Reminders.scheduleAll(this)
    }
}
