package app.rostok.habits

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.rostok.habits.ui.RostokRoot
import app.rostok.habits.ui.RostokTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.fragment.app.FragmentActivity
import app.rostok.habits.system.AppLock
import app.rostok.habits.system.LocalAppLock
import app.rostok.habits.system.Locked

class MainActivity : FragmentActivity() {
    private val model: HabitsViewModel by viewModels()
    private lateinit var lock: AppLock
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lock = AppLock(this, "Матрица")
        setContent { RostokTheme { CompositionLocalProvider(LocalAppLock provides lock) { Locked(lock) { RostokRoot(model) } } } }
    }
}
