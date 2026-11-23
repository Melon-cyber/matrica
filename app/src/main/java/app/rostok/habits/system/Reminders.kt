package app.rostok.habits.system

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.rostok.habits.MainActivity
import app.rostok.habits.R
import app.rostok.habits.RostokApp
import app.rostok.habits.data.Habit
import app.rostok.habits.data.Schedule
import app.rostok.habits.data.count
import app.rostok.habits.data.daysDoneInWeek
import app.rostok.habits.data.done
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Daily reminders. Each habit with a reminder time has one alarm for its next time; when it rings,
 * the notification appears only if the habit is planned today and not done yet, then the next day is set.
 */
object Reminders {
    const val CHANNEL = "reminders"
    private const val ACTION_REMIND = "app.rostok.habits.REMIND"
    const val ACTION_DONE = "app.rostok.habits.DONE"
    const val EXTRA_ID = "habit"

    fun scheduleAll(context: Context) {
        val store = (context.applicationContext as RostokApp).store
        val alarms = context.getSystemService(AlarmManager::class.java)
        for (habit in store.habits) {
            val pending = remindIntent(context, habit.id)
            alarms.cancel(pending)
            val time = parseTime(habit.reminder) ?: continue
            if (habit.archived) continue
            var at = LocalDate.now().atTime(time)
            if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
            val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            // Inexact on purpose: no special alarm permission is needed, and a few minutes do not matter for a habit.
            runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pending) }
        }
    }

    fun parseTime(text: String): LocalTime? = runCatching { if (text.isBlank()) null else LocalTime.parse(text) }.getOrNull()

    private fun remindIntent(context: Context, id: String): PendingIntent =
        PendingIntent.getBroadcast(context, id.hashCode(), Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun needsReminder(habit: Habit, marks: Map<String, Map<String, Int>>, today: LocalDate): Boolean = when {
        habit.archived || marks.done(habit, today) -> false
        habit.schedule == Schedule.WEEKLY -> marks.daysDoneInWeek(habit, today) < habit.perWeek
        else -> habit.plannedOn(today)
    }

    fun notify(context: Context, habit: Habit, progress: Int) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val done = PendingIntent.getBroadcast(context, habit.id.hashCode() + 1, Intent(context, ReminderReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_ID, habit.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val text = if (habit.isCount) "Сегодня $progress из ${habit.target} ${habit.unit}".trim() else "Не забудь сегодня"
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle("${habit.emoji} ${habit.name}").setContentText(text)
            .setContentIntent(open).setAutoCancel(true)
            .addAction(0, if (habit.isCount) "+1" else "Готово", done)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(habit.id.hashCode(), notification) }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = (context.applicationContext as RostokApp).store
        val id = intent.getStringExtra(Reminders.EXTRA_ID) ?: return
        val habit = store.habits.firstOrNull { it.id == id } ?: return
        val today = LocalDate.now()
        when (intent.action) {
            Reminders.ACTION_DONE -> {
                if (habit.isCount) store.setCount(id, today, store.marks.count(habit, today) + 1) else store.setCount(id, today, 1)
                val left = habit.isCount && store.marks.count(habit, today) < habit.target
                if (left) Reminders.notify(context, habit, store.marks.count(habit, today))
                else NotificationManagerCompat.from(context).cancel(habit.id.hashCode())
            }
            else -> {
                if (Reminders.needsReminder(habit, store.marks, today)) Reminders.notify(context, habit, store.marks.count(habit, today))
                Reminders.scheduleAll(context)
            }
        }
    }
}

/** Alarms are forgotten after a restart or a time change; set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.scheduleAll(context)
        TodayWidget.refresh(context)
    }
}
