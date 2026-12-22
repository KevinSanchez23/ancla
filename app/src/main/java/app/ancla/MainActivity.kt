package app.ancla

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.ancla.blocker.BlockerService
import app.ancla.ui.AnclaTheme
import app.ancla.ui.apps.AppsScreen
import app.ancla.ui.home.HomeScreen
import app.ancla.ui.schedules.SchedulesScreen
import app.ancla.ui.setup.SetupScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Screen { Home, Apps, Schedules }

class MainActivity : ComponentActivity() {
    private var serviceEnabled by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        serviceEnabled = BlockerService.isEnabled(this)
        lifecycleScope.launch {
            // El permiso cambia fuera de la app y Android puede tardar en conectar el servicio.
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    serviceEnabled = BlockerService.isEnabled(this@MainActivity)
                    delay(1_000)
                }
            }
        }
        setContent {
            AnclaTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.Home) }
                BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }
                when {
                    !serviceEnabled -> SetupScreen()
                    screen == Screen.Apps -> AppsScreen(onBack = { screen = Screen.Home })
                    screen == Screen.Schedules -> SchedulesScreen(onBack = { screen = Screen.Home })
                    else -> HomeScreen(
                        onChooseApps = { screen = Screen.Apps },
                        onSchedules = { screen = Screen.Schedules },
                    )
                }
            }
        }
    }
}
