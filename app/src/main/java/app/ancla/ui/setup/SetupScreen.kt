package app.ancla.ui.setup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import app.ancla.R
import app.ancla.ui.Sea
import app.ancla.ui.StatusBarIcons
import app.ancla.ui.TURN
import app.ancla.ui.boat
import app.ancla.ui.rememberCycle
import app.ancla.ui.wave
import kotlin.math.sin

/** El barco sigue amarrado al muelle hasta que Ancla tenga su permiso. */
@Composable
fun SetupScreen() {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    val skyHeight = with(LocalDensity.current) { 180.dp.toPx() }
    val underSky by remember(scroll, skyHeight) { derivedStateOf { scroll.value < skyHeight } }
    var helping by rememberSaveable { mutableStateOf(false) }
    StatusBarIcons(dark = underSky)

    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints {
            Column(
                Modifier.verticalScroll(scroll).heightIn(min = maxHeight),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    // En pantallas altas, la escena ocupa el espacio que sobra.
                    Harbor(seaHeight = (this@BoxWithConstraints.maxHeight * 0.37f).coerceAtLeast(210.dp))
                    Steps(Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                }
                Column(
                    Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.setup_privacy), color = Sea.Foam, textAlign = TextAlign.Center)
                    Button(
                        onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        Modifier.padding(top = 20.dp, bottom = 4.dp).fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.setup_open_settings), style = MaterialTheme.typography.titleMedium) }
                    TextButton(
                        onClick = { helping = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = Sea.Sand),
                    ) { Text(stringResource(R.string.setup_help)) }
                }
            }
        }
    }

    if (helping) {
        AlertDialog(
            onDismissRequest = { helping = false },
            title = { Text(stringResource(R.string.setup_help)) },
            text = { Text(stringResource(R.string.setup_restricted), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(
                    onClick = {
                        helping = false
                        context.openAppInfo()
                    },
                ) { Text(stringResource(R.string.setup_open_app_info)) }
            },
            dismissButton = {
                TextButton(onClick = { helping = false }) { Text(stringResource(R.string.setup_close)) }
            },
            containerColor = Sea.Mid,
        )
    }
}

@Composable
private fun Harbor(seaHeight: Dp) {
    val cycle = rememberCycle(9_000)
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.matchParentSize()) {
            val phase = cycle.value * TURN
            val surface = size.height - 72.dp.toPx()
            val bob = sin(phase) * 3.dp.toPx()
            val boatX = size.width * 0.58f
            drawRect(Sea.Sky)
            drawCircle(Sea.Coral, 46.dp.toPx(), Offset(size.width * 0.78f, surface - 22.dp.toPx()))
            wave(surface, 6.dp.toPx(), phase, Sea.Shallow)
            dock(surface)
            boat(Offset(boatX, surface + bob), Sea.Wood)
            val rope = Path().apply {
                val bow = Offset(boatX - 38.dp.toPx(), surface + bob - 8.dp.toPx())
                moveTo(DOCK_POST.toPx(), surface - 34.dp.toPx())
                quadraticTo((DOCK_POST.toPx() + bow.x) / 2, surface + 4.dp.toPx(), bow.x, bow.y)
            }
            drawPath(rope, Sea.Sand, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            wave(surface + 22.dp.toPx(), 6.dp.toPx(), -phase + 1f, Color(0xFF17587B))
            wave(surface + 54.dp.toPx(), 5.dp.toPx(), phase + 2f, Sea.Deep)
        }
        Column(Modifier.statusBarsPadding().padding(horizontal = 24.dp)) {
            Text(
                stringResource(R.string.setup_title),
                Modifier.padding(top = 24.dp),
                color = Sea.Wood,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                stringResource(R.string.setup_subtitle),
                Modifier.padding(top = 4.dp),
                color = Sea.Wood,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(seaHeight))
        }
    }
}

private val DOCK_POST = 88.dp

private fun DrawScope.dock(surface: Float) {
    val wood = Color(0xFF7D4A30)
    val deck = surface - 22.dp.toPx()
    drawRect(wood, Offset(0f, deck), Size(100.dp.toPx(), 9.dp.toPx()))
    for (x in listOf(20.dp, 74.dp)) {
        drawRect(wood, Offset(x.toPx(), deck), Size(9.dp.toPx(), 60.dp.toPx()))
    }
    drawRect(wood, Offset(DOCK_POST.toPx() - 5.dp.toPx(), deck - 16.dp.toPx()), Size(10.dp.toPx(), 17.dp.toPx()))
}

@Composable
private fun Steps(modifier: Modifier) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Step("1", R.string.setup_find, R.string.setup_find_detail)
        Canvas(Modifier.padding(start = 19.dp).size(2.dp, 20.dp)) {
            drawLine(
                Sea.Sand,
                Offset(center.x, 0f),
                Offset(center.x, size.height),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
            )
        }
        Step("2", R.string.setup_enable, R.string.setup_enable_detail)
    }
}

@Composable
private fun Step(number: String, title: Int, detail: Int) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(Sea.Coral, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                number,
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Column {
            Text(stringResource(title), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(detail), color = Sea.Foam)
        }
    }
}

private fun Context.openAppInfo() = startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
)
