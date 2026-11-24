package app.rostok.habits.data

import java.time.LocalDate

/** How good each diary mood is, from 1 (bad) to 5 (great). */
val MOOD_SCORE = mapOf("😄" to 5, "🥳" to 5, "😍" to 5, "🙂" to 4, "😐" to 3, "😴" to 3, "😔" to 2, "🤒" to 2, "😢" to 1, "😡" to 1)

/** The average mood of each day that has one in the diary. */
fun moodByDay(entries: List<Entry>): Map<LocalDate, Float> =
    entries.mapNotNull { e -> MOOD_SCORE[e.mood]?.let { e.day to it } }.groupBy({ it.first }, { it.second }).mapValues { (_, v) -> v.average().toFloat() }

/** How a habit goes with mood: average mood on days it was done and on days it was not. */
data class MoodLink(val habit: Habit, val withHabit: Float, val without: Float, val days: Int) {
    val difference get() = withHabit - without
}

/**
 * For each habit, compares the mood on planned days it was done with planned days it was skipped.
 * Habits need at least [minDays] days with a mood on each side, so a couple of days do not make a rule.
 */
fun moodLinks(habits: List<Habit>, marks: Marks, moods: Map<LocalDate, Float>, minDays: Int = 4): List<MoodLink> = habits.mapNotNull { h ->
    val planned = moods.keys.filter { h.plannedOn(it) || marks.count(h, it) > 0 }
    val done = planned.filter { marks.done(h, it) }.mapNotNull { moods[it] }
    val skipped = planned.filter { !marks.done(h, it) }.mapNotNull { moods[it] }
    if (done.size < minDays || skipped.size < minDays) null else MoodLink(h, done.average().toFloat(), skipped.average().toFloat(), done.size + skipped.size)
}.sortedByDescending { kotlin.math.abs(it.difference) }

/** Diary entries from the same day of the month in earlier years, newest first. */
fun onThisDay(entries: List<Entry>, today: LocalDate): List<Pair<Int, List<Entry>>> =
    entries.filter { it.day.year < today.year && it.day.monthValue == today.monthValue && it.day.dayOfMonth == today.dayOfMonth }
        .groupBy { today.year - it.day.year }.toSortedMap().map { (years, list) -> years to list.sortedBy { it.created } }
