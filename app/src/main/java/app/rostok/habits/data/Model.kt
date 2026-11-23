package app.rostok.habits.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class Schedule { DAILY, DAYS, WEEKLY }

/**
 * A habit. A "check" habit is done with one tap ([target] = 1); a "count" habit needs [target] taps a day,
 * for example 8 glasses of water.
 */
data class Habit(
    val id: String,
    val name: String,
    val emoji: String = "🌱",
    val color: Long = 0xFF6EE7A8,
    val schedule: Schedule = Schedule.DAILY,
    /** Days of the week for [Schedule.DAYS], 1 = Monday … 7 = Sunday. */
    val days: List<Int> = (1..7).toList(),
    /** How many days a week for [Schedule.WEEKLY]. */
    val perWeek: Int = 3,
    val target: Int = 1,
    val unit: String = "",
    /** Reminder time as "HH:mm", empty when off. */
    val reminder: String = "",
    val created: String = LocalDate.now().toString(),
    val archived: Boolean = false,
    val order: Int = 0,
) {
    val createdDate: LocalDate get() = runCatching { LocalDate.parse(created) }.getOrDefault(LocalDate.now())
    val isCount: Boolean get() = target > 1

    /** Whether the habit is planned for this day. A weekly habit can be done on any day. */
    fun plannedOn(day: LocalDate): Boolean = !day.isBefore(createdDate) && when (schedule) {
        Schedule.DAILY, Schedule.WEEKLY -> true
        Schedule.DAYS -> day.dayOfWeek.value in days
    }

    fun scheduleText(): String = when (schedule) {
        Schedule.DAILY -> "каждый день"
        Schedule.WEEKLY -> "$perWeek ${plural(perWeek, "раз", "раза", "раз")} в неделю"
        Schedule.DAYS -> if (days.size == 7) "каждый день" else if (days.sorted() == listOf(1, 2, 3, 4, 5)) "по будням"
            else if (days.sorted() == listOf(6, 7)) "по выходным" else days.sorted().joinToString(", ") { DAY_SHORT[it - 1] }
    }
}

/** Taps per day for each habit: habit id → ("2026-11-23" → count). */
typealias Marks = Map<String, Map<String, Int>>

fun Marks.count(habit: Habit, day: LocalDate): Int = this[habit.id]?.get(day.toString()) ?: 0
fun Marks.done(habit: Habit, day: LocalDate): Boolean = count(habit, day) >= habit.target

fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

fun Marks.daysDoneInWeek(habit: Habit, anyDay: LocalDate): Int {
    val start = weekStart(anyDay)
    return (0..6).count { done(habit, start.plusDays(it.toLong())) }
}

data class HabitStats(
    /** Days in a row (weeks in a row for a weekly habit). */
    val streak: Int,
    val best: Int,
    /** Share of planned days done in the last 30 days, 0..1. */
    val rate30: Float,
    val total: Int,
    val inWeeks: Boolean,
)

fun Marks.stats(habit: Habit, today: LocalDate = LocalDate.now()): HabitStats {
    val total = this[habit.id]?.count { (_, n) -> n >= habit.target } ?: 0
    val start = habit.createdDate.let { created -> this[habit.id]?.keys?.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }?.minOrNull()?.takeIf { it < created } ?: created }
    if (habit.schedule == Schedule.WEEKLY) {
        val thisWeek = weekStart(today)
        var week = if (daysDoneInWeek(habit, thisWeek) >= habit.perWeek) thisWeek else thisWeek.minusWeeks(1)
        var streak = 0
        while (!week.isBefore(weekStart(start)) && daysDoneInWeek(habit, week) >= habit.perWeek) { streak++; week = week.minusWeeks(1) }
        var best = 0; var run = 0
        week = weekStart(start)
        while (!week.isAfter(thisWeek)) {
            if (daysDoneInWeek(habit, week) >= habit.perWeek) { run++; best = maxOf(best, run) } else if (week != thisWeek) run = 0
            week = week.plusWeeks(1)
        }
        val weeks = (0..3).map { thisWeek.minusWeeks(it.toLong() + 1) }.filter { !it.plusDays(6).isBefore(habit.createdDate) }
        val rate = if (weeks.isEmpty()) (daysDoneInWeek(habit, thisWeek).toFloat() / habit.perWeek).coerceAtMost(1f)
            else weeks.count { daysDoneInWeek(habit, it) >= habit.perWeek }.toFloat() / weeks.size
        return HabitStats(streak, maxOf(best, streak), rate, total, inWeeks = true)
    }
    // A day not done yet today does not break the streak: the day is not over.
    var day = if (done(habit, today)) today else today.minusDays(1)
    var streak = 0
    var guard = 0
    while (!day.isBefore(start) && guard++ < 4000) {
        if (habit.plannedOn(day) || done(habit, day)) { if (done(habit, day)) streak++ else if (habit.plannedOn(day)) break }
        day = day.minusDays(1)
    }
    var best = 0; var run = 0
    day = start
    guard = 0
    while (!day.isAfter(today) && guard++ < 4000) {
        if (done(habit, day)) { run++; best = maxOf(best, run) } else if (habit.plannedOn(day) && day != today) run = 0
        day = day.plusDays(1)
    }
    val window = (0..29).map { today.minusDays(it.toLong()) }.filter { habit.plannedOn(it) && !(it == today && !done(habit, it)) }
    val rate = if (window.isEmpty()) 0f else window.count { done(habit, it) }.toFloat() / window.size
    return HabitStats(streak, maxOf(best, streak), rate, total, inWeeks = false)
}

/** Ready-made habits to start with one tap. */
val TEMPLATES = listOf(
    Habit("", "Пить воду", "💧", 0xFF7CC4FF, target = 8, unit = "стаканов"),
    Habit("", "Зарядка", "🤸", 0xFF6EE7A8),
    Habit("", "Читать 20 минут", "📖", 0xFFFFC266),
    Habit("", "Прогулка", "🚶", 0xFF5EEAD4),
    Habit("", "Без сладкого", "🍏", 0xFFD4F06A),
    Habit("", "Медитация", "🧘", 0xFFB69CFF),
    Habit("", "Лечь до 23:00", "🌙", 0xFF9AA8FF),
    Habit("", "Спорт", "🏋️", 0xFFFF8A80, schedule = Schedule.WEEKLY, perWeek = 3),
    Habit("", "Английский", "🇬🇧", 0xFFFF9ED2, schedule = Schedule.DAYS, days = listOf(1, 2, 3, 4, 5)),
)

val EMOJIS = listOf("🌱", "💧", "🤸", "📖", "🚶", "🏃", "🏋️", "🧘", "🍏", "🥗", "🌙", "😴", "🦷", "💊", "🧹", "💰", "✍️", "🎸", "🎨", "🧠", "🇬🇧", "📵", "🚭", "☀️", "❤️", "🐶", "🪴", "🙏")
val COLORS = listOf(0xFF6EE7A8, 0xFF7CC4FF, 0xFFFFC266, 0xFFFF8A80, 0xFFB69CFF, 0xFFFF9ED2, 0xFF5EEAD4, 0xFFD4F06A)
val DAY_SHORT = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

fun plural(n: Int, one: String, few: String, many: String): String {
    val m100 = n % 100; val m10 = n % 10
    return when { m100 in 11..14 -> many; m10 == 1 -> one; m10 in 2..4 -> few; else -> many }
}
