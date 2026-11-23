package app.rostok.habits.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import app.rostok.habits.MainActivity
import app.rostok.habits.R
import app.rostok.habits.RostokApp
import app.rostok.habits.data.Schedule
import app.rostok.habits.data.count
import app.rostok.habits.data.daysDoneInWeek
import app.rostok.habits.data.done
import java.time.LocalDate

/** Home-screen widget: today's habits, each marked with one tap right on the widget. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TAP) {
            intent.getStringExtra(Reminders.EXTRA_ID)?.let { (context.applicationContext as RostokApp).store.tap(it, LocalDate.now()) }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        private const val ACTION_TAP = "app.rostok.habits.WIDGET_TAP"
        private val rows = listOf(R.id.row0, R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5)

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return
            val store = (context.applicationContext as RostokApp).store
            val today = LocalDate.now()
            val marks = store.marks
            val list = store.active().filter { it.plannedOn(today) && (it.schedule != Schedule.WEEKLY || marks.daysDoneInWeek(it, today) < it.perWeek || marks.done(it, today)) }
            val done = list.count { marks.done(it, today) }
            val views = RemoteViews(context.packageName, R.layout.widget_today)
            views.setTextViewText(R.id.title, if (list.isEmpty()) "Сегодня свободно" else if (done == list.size) "Всё сделано 🌿" else "Сегодня $done из ${list.size}")
            views.setOnClickPendingIntent(R.id.title, PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            rows.forEachIndexed { i, row ->
                val habit = list.getOrNull(i)
                if (habit == null) { views.setViewVisibility(row, View.GONE); return@forEachIndexed }
                views.setViewVisibility(row, View.VISIBLE)
                val isDone = marks.done(habit, today)
                val progress = if (habit.isCount) "  ${marks.count(habit, today)}/${habit.target}" else ""
                views.setTextViewText(row, "${if (isDone) "✓" else "○"}  ${habit.emoji} ${habit.name}$progress")
                views.setTextColor(row, if (isDone) 0xFF6EE7A8.toInt() else 0xFFF2F5F1.toInt())
                val tap = Intent(context, TodayWidget::class.java).setAction(ACTION_TAP).putExtra(Reminders.EXTRA_ID, habit.id)
                views.setOnClickPendingIntent(row, PendingIntent.getBroadcast(context, habit.id.hashCode() + 7, tap, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            views.setViewVisibility(R.id.more, if (list.size > rows.size) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.more, "и ещё ${list.size - rows.size}")
            manager.updateAppWidget(ids, views)
        }
    }
}
