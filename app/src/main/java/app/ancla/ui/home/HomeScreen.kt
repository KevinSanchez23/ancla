package app.ancla.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ancla.R
import app.ancla.domain.ActiveBlock
import app.ancla.domain.MAX_MINUTES
import app.ancla.domain.MIN_MINUTES
import app.ancla.domain.depthToMinutes
import app.ancla.domain.formatRemaining
import app.ancla.domain.minutesToDepth
import app.ancla.repository
import app.ancla.ui.Sea
import app.ancla.ui.SeaGeometry
import app.ancla.ui.StatusBarIcons
import app.ancla.ui.SurfaceScene
import app.ancla.ui.rememberNow
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val MARKS = listOf(15, 30, 60, 120, 180)

@Composable
fun HomeScreen(onChooseApps: () -> Unit, onSchedules: () -> Unit) {
    val repository = LocalContext.current.repository
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val rules by repository.rules.collectAsStateWithLifecycle(null)
    val now by rememberNow()
    val active = rules?.activeBlocks(now)?.firstOrNull()
    val night = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour !in 6..18
    StatusBarIcons(dark = !night)

    var minutes by rememberSaveable { mutableIntStateOf(30) }
    var dragged by remember { mutableStateOf<Float?>(null) }
    var controls by remember { mutableIntStateOf(0) }

    fun choose(newMinutes: Int) {
        if (newMinutes != minutes) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        minutes = newMinutes
    }

    // Sin sesión, la profundidad es la duración. Con sesión, es el tiempo que falta para subir.
    val depth by animateFloatAsState(
        targetValue = active?.remainingFraction(now) ?: dragged ?: minutesToDepth(minutes),
        animationSpec = if (dragged != null) snap() else tween(900),
        label = "profundidad",
    )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val geometry = SeaGeometry(constraints.maxHeight.toFloat(), controls.toFloat(), LocalDensity.current)
        SurfaceScene(
            depth = { depth },
            controls = { controls },
            night = night,
            marks = if (active == null) MARKS else emptyList(),
            modifier = Modifier.fillMaxSize(),
        )

        if (active == null) {
            val durationLabel = stringResource(R.string.home_duration)
            val minutesLabel = stringResource(R.string.home_minutes, minutes)
            Box(
                Modifier
                    .fillMaxSize()
                    .draggable(
                        state = rememberDraggableState { delta ->
                            val moved = ((dragged ?: minutesToDepth(minutes)) + delta / geometry.range).coerceIn(0f, 1f)
                            dragged = moved
                            choose(depthToMinutes(moved))
                        },
                        orientation = Orientation.Vertical,
                        onDragStopped = { dragged = null },
                    )
                    .semantics {
                        contentDescription = durationLabel
                        stateDescription = minutesLabel
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            minutes.toFloat(),
                            MIN_MINUTES.toFloat()..MAX_MINUTES.toFloat(),
                            steps = (MAX_MINUTES - MIN_MINUTES) / 5 - 1,
                        )
                        setProgress { target ->
                            choose(((target / 5).roundToInt() * 5).coerceIn(MIN_MINUTES, MAX_MINUTES))
                            true
                        }
                    },
            ) {
                Text(
                    stringResource(R.string.home_minutes_short, minutes),
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(104.dp.roundToPx(), geometry.anchorTop(depth).roundToInt() + 4.dp.roundToPx()) }
                        .clearAndSetSemantics {},
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        val onSky = if (night) Sea.Sand else Sea.Wood
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 24.dp, end = 12.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.app_name),
                color = onSky,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = onSchedules, colors = ButtonDefaults.textButtonColors(contentColor = onSky)) {
                Text(stringResource(R.string.schedules_title), style = MaterialTheme.typography.titleMedium)
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { controls = it.height }
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                rules == null -> Unit
                active == null -> NewSession(
                    blockedCount = rules?.blockedPackages.orEmpty().size,
                    onChooseApps = onChooseApps,
                    onStart = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        scope.launch { repository.start(minutes) }
                    },
                )
                // Al pasar de un bloqueo a otro, la confirmación empieza de cero.
                else -> key(active.scheduleId) {
                    ActiveSession(
                        title = active.name ?: stringResource(R.string.home_active),
                        remaining = active.endsAt - now,
                        onEnd = { scope.launch { repository.end(active) } },
                    )
                }
            }
        }
    }
}

private fun ActiveBlock.remainingFraction(now: Long): Float =
    ((endsAt - now).toFloat() / (endsAt - startsAt)).coerceIn(0f, 1f)

@Composable
private fun ColumnScope.NewSession(blockedCount: Int, onChooseApps: () -> Unit, onStart: () -> Unit) {
    if (blockedCount == 0) {
        Text(stringResource(R.string.home_no_apps), color = Sea.Foam, textAlign = TextAlign.Center)
        SeaButton(stringResource(R.string.home_choose_apps), onChooseApps)
    } else {
        TextButton(onClick = onChooseApps, colors = ButtonDefaults.textButtonColors(contentColor = Sea.Sand)) {
            Text(pluralStringResource(R.plurals.home_blocked_count, blockedCount, blockedCount))
        }
        SeaButton(stringResource(R.string.home_start), onStart)
    }
}

@Composable
private fun ColumnScope.ActiveSession(title: String, remaining: Long, onEnd: () -> Unit) {
    var ending by remember { mutableStateOf(false) }

    Text(title, color = Sea.Foam, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Text(formatRemaining(remaining), color = Color.White, style = MaterialTheme.typography.displayLarge)
    if (ending) {
        SeaButton(stringResource(R.string.home_keep_going)) { ending = false }
        TextButton(onClick = onEnd, colors = ButtonDefaults.textButtonColors(contentColor = Sea.Sand)) {
            Text(stringResource(R.string.home_confirm_end))
        }
    } else {
        TextButton(onClick = { ending = true }, colors = ButtonDefaults.textButtonColors(contentColor = Sea.Sand)) {
            Text(stringResource(R.string.home_end_early))
        }
    }
}

@Composable
private fun SeaButton(text: String, onClick: () -> Unit) {
    Button(onClick, Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 56.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
