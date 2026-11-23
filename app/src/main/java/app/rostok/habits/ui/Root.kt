package app.rostok.habits.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rostok.habits.HabitsViewModel
import app.rostok.habits.data.Entry
import app.rostok.habits.data.Habit
import app.rostok.habits.data.Note

/** What the editor shows: a new habit (maybe from a template) or one to change. */
data class EditRequest(val habit: Habit)

@Composable fun RostokRoot(model: HabitsViewModel) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<EditRequest?>(null) }
    var entry by remember { mutableStateOf<Entry?>(null) }
    var note by remember { mutableStateOf<Note?>(null) }
    var collage by rememberSaveable { mutableStateOf(false) }
    val message by model.message.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(it); model.message(null) } }

    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) model.message("Без разрешения на уведомления напоминания не придут")
    }
    val askNotifications = {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    BackHandler(enabled = openId != null || tab != 0 || collage) { if (collage) collage = false else if (openId != null) openId = null else tab = 0 }
    entry?.let { e -> EntryEditor(model, e, close = { entry = null }) }
    note?.let { n -> NoteEditor(model, n, close = { note = null }) }

    editing?.let { request ->
        HabitEditor(request.habit, close = { editing = null }, save = { habit ->
            if (habit.reminder.isNotBlank()) askNotifications()
            model.save(habit); editing = null
        }, delete = if (request.habit.id.isNotBlank()) ({ model.delete(request.habit); editing = null; openId = null }) else null)
    }

    val open = state.habits.firstOrNull { it.id == openId }
    Scaffold(
        containerColor = Ink,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (open == null && tab == 0) ExtendedFloatingActionButton(onClick = { editing = EditRequest(Habit("", "")) }, containerColor = Accent, contentColor = Ink,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Привычка") })
            if (tab == 3 && open == null) ExtendedFloatingActionButton(onClick = { note = Note("") }, containerColor = Accent, contentColor = Ink,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Заметка") })
            if (tab == 2 && !collage && open == null) ExtendedFloatingActionButton(onClick = { entry = Entry("", java.time.LocalDate.now().toString()) }, containerColor = Accent, contentColor = Ink,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Запись") })
        },
        bottomBar = {
            if (open == null && !collage) NavigationBar(containerColor = Ink) {
                listOf("Сегодня" to Icons.Rounded.Today, "Обзор" to Icons.Rounded.Insights, "Дневник" to Icons.AutoMirrored.Rounded.MenuBook, "Заметки" to Icons.Rounded.EditNote).forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(icon, null) }, label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Ink, indicatorColor = Accent, selectedTextColor = SoftWhite, unselectedIconColor = Muted, unselectedTextColor = Muted))
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                open != null -> HabitScreen(model, open, back = { openId = null }, edit = { editing = EditRequest(open) }, note = { note = it })
                tab == 0 -> TodayScreen(model, open = { openId = it.id }, create = { editing = EditRequest(it) })
                tab == 1 -> OverviewScreen(model, open = { openId = it.id })
                tab == 3 -> NotesScreen(model, open = { note = it })
                collage -> CollageScreen(model, back = { collage = false })
                else -> DiaryScreen(model, edit = { entry = it }, collage = { collage = true })
            }
        }
    }
}
