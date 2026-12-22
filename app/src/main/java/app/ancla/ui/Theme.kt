package app.ancla.ui

import android.graphics.Color.TRANSPARENT
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.delay

/** Paleta del mar, de la superficie al fondo. */
object Sea {
    val Sand = Color(0xFFF7E9D3)
    val Sky = Color(0xFFF7D9B5)
    val NightSky = Color(0xFF0A2540)
    val Coral = Color(0xFFF08A5B)
    val Sun = Color(0xFFF6C35B)
    val Ember = Color(0xFFD9541F)
    val Wood = Color(0xFF5A2E1C)
    val Shallow = Color(0xFF3E93AE)
    val Water = Color(0xFF21698C)
    val Mid = Color(0xFF154E74)
    val Deep = Color(0xFF0D3657)
    val Abyss = Color(0xFF082440)
    val Foam = Color(0xFFB9DCE8)
    val Seabed = Color(0xFFC9A878)
}

private val colors = darkColorScheme(
    primary = Sea.Coral,
    onPrimary = Color(0xFF3B1608),
    secondaryContainer = Sea.Water,
    onSecondaryContainer = Color.White,
    background = Sea.Deep,
    onBackground = Sea.Sand,
    surface = Sea.Deep,
    onSurface = Sea.Sand,
    surfaceVariant = Sea.Mid,
    onSurfaceVariant = Sea.Foam,
    surfaceContainerHighest = Sea.Mid,
    outline = Color(0xFF7FB9CD),
    outlineVariant = Color(0xFF7FB9CD),
)

@Composable
fun AnclaTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)

/**
 * Íconos oscuros en la barra de estado solo cuando el fondo de arriba es claro.
 * Usa enableEdgeToEdge para que Android conserve el estilo si cambia la configuración.
 */
@Composable
fun StatusBarIcons(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val configuration = LocalConfiguration.current
    LaunchedEffect(activity, dark, configuration) {
        activity.enableEdgeToEdge(
            statusBarStyle = if (dark) {
                SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
            } else {
                SystemBarStyle.dark(TRANSPARENT)
            },
            navigationBarStyle = SystemBarStyle.dark(TRANSPARENT),
        )
    }
}

/** Hora actual, actualizada mientras la pantalla está visible. */
@Composable
fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(250)
    }
}
