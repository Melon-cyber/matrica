package app.rostok.habits.data

import android.content.Context
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** Saved state: the habits and every day's marks, in one small JSON file on the phone. */
data class Saved(val version: Int = 1, val habits: List<Habit> = emptyList(), val marks: Map<String, Map<String, Int>> = emptyMap())

class Store(context: Context, private val changed: () -> Unit = {}) {
    private val file = File(context.filesDir, "rostok.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val lock = Any()
    private val mState = MutableStateFlow(load())
    val state: StateFlow<Saved> = mState.asStateFlow()

    val habits get() = mState.value.habits
    val marks: Marks get() = mState.value.marks

    fun active(): List<Habit> = habits.filter { !it.archived }.sortedBy { it.order }

    fun save(habit: Habit): Habit {
        val id = habit.id.ifBlank { UUID.randomUUID().toString() }
        val order = if (habit.id.isBlank()) (habits.maxOfOrNull { it.order } ?: 0) + 1 else habit.order
        val clean = habit.copy(id = id, order = order, name = habit.name.trim().ifBlank { "Привычка" }, target = habit.target.coerceIn(1, 999),
            perWeek = habit.perWeek.coerceIn(1, 7), days = habit.days.distinct().sorted().ifEmpty { (1..7).toList() })
        edit { s -> s.copy(habits = s.habits.filter { it.id != id } + clean) }
        return clean
    }

    fun delete(id: String) = edit { s -> s.copy(habits = s.habits.filter { it.id != id }, marks = s.marks - id) }

    fun archive(id: String, archived: Boolean) = edit { s -> s.copy(habits = s.habits.map { if (it.id == id) it.copy(archived = archived) else it }) }

    fun move(id: String, delta: Int) = edit { s ->
        val list = s.habits.filter { !it.archived }.sortedBy { it.order }.toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return@edit s
        list.add(to, list.removeAt(from))
        val orders = list.mapIndexed { i, h -> h.id to i }.toMap()
        s.copy(habits = s.habits.map { h -> orders[h.id]?.let { h.copy(order = it) } ?: h })
    }

    fun setCount(id: String, day: LocalDate, count: Int) = edit { s ->
        val days = s.marks[id].orEmpty().toMutableMap()
        if (count <= 0) days.remove(day.toString()) else days[day.toString()] = count.coerceAtMost(999)
        s.copy(marks = s.marks + (id to days))
    }

    /** One tap: a check habit switches done/not done; a count habit adds one, and after the goal starts again from zero. */
    fun tap(id: String, day: LocalDate) {
        val habit = habits.firstOrNull { it.id == id } ?: return
        val now = marks.count(habit, day)
        setCount(id, day, if (habit.isCount) (if (now >= habit.target) 0 else now + 1) else if (now > 0) 0 else 1)
    }

    fun exportJson(): String = gson.toJson(mState.value)

    /** Adds habits and marks from a backup; days already marked here keep the larger count. Returns how many habits were added. */
    fun importJson(text: String): Int {
        val other = gson.fromJson(JsonParser.parseString(text), Saved::class.java)?.let(::repair) ?: return 0
        var added = 0
        edit { s ->
            val known = s.habits.map { it.id }.toSet()
            val newHabits = other.habits.filter { it.id !in known }.also { added = it.size }
            val marks = s.marks.toMutableMap()
            other.marks.forEach { (id, days) ->
                val mine = marks[id].orEmpty().toMutableMap()
                days.forEach { (d, n) -> mine[d] = maxOf(mine[d] ?: 0, n) }
                marks[id] = mine
            }
            s.copy(habits = s.habits + newHabits, marks = marks)
        }
        return added
    }

    private fun edit(change: (Saved) -> Saved): Saved = synchronized(lock) {
        val next = change(mState.value)
        if (next != mState.value) { mState.value = next; write(next) }
        next
    }.also { changed() }

    private fun load(): Saved = runCatching {
        file.takeIf { it.isFile }?.readText()?.let { gson.fromJson<Saved>(it, object : TypeToken<Saved>() {}.type) }
    }.getOrNull()?.let(::repair) ?: Saved()

    /** Older or hand-edited files may miss fields; fill them so the app never trips over a null. */
    @Suppress("SENSELESS_COMPARISON", "UNNECESSARY_SAFE_CALL")
    private fun repair(s: Saved): Saved = Saved(
        habits = (s.habits ?: emptyList()).filter { it?.id != null }.map { h ->
            h.copy(name = h.name ?: "Привычка", emoji = h.emoji ?: "🌱", schedule = h.schedule ?: Schedule.DAILY, days = h.days ?: (1..7).toList(),
                unit = h.unit ?: "", reminder = h.reminder ?: "", created = h.created ?: LocalDate.now().toString(), target = h.target.coerceAtLeast(1))
        },
        marks = s.marks ?: emptyMap(),
    )

    private fun write(s: Saved) {
        val temp = File(file.parentFile, "rostok.json.tmp")
        runCatching {
            temp.writeText(gson.toJson(s))
            if (!temp.renameTo(file)) { file.delete(); temp.renameTo(file) }
        }
    }
}
