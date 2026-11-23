package app.rostok.habits

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.rostok.habits.ui.RostokRoot
import app.rostok.habits.ui.RostokTheme

class MainActivity : ComponentActivity() {
    private val model: HabitsViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RostokTheme { RostokRoot(model) } }
    }
}
