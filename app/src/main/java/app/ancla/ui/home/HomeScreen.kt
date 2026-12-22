package app.ancla.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ancla.R
import app.ancla.domain.formatRemaining
import app.ancla.repository
import app.ancla.ui.rememberNow
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(onChooseApps: () -> Unit, onSchedules: () -> Unit) {
    val repository = LocalContext.current.repository
    val scope = rememberCoroutineScope()
    val rules by repository.rules.collectAsStateWithLifecycle(null)
    val blocked by repository.blockedPackages.collectAsStateWithLifecycle(emptySet())
    val now by rememberNow()
    val active = rules?.activeBlocks(now)?.firstOrNull()

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (active != null) {
                // Al pasar de un bloqueo a otro, la confirmación empieza de cero.
                key(active.scheduleId) {
                    ActiveSession(
                        title = active.name ?: stringResource(R.string.home_active),
                        remaining = active.endsAt - now,
                        onEnd = { scope.launch { repository.end(active) } },
                    )
                }
            } else {
                NewSession(
                    blockedCount = blocked.size,
                    onChooseApps = onChooseApps,
                    onStart = { minutes -> scope.launch { repository.start(minutes) } },
                    onSchedules = onSchedules,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.NewSession(
    blockedCount: Int,
    onChooseApps: () -> Unit,
    onStart: (Int) -> Unit,
    onSchedules: () -> Unit,
) {
    var minutes by rememberSaveable { mutableIntStateOf(30) }
    val durationLabel = stringResource(R.string.home_duration)

    Text(stringResource(R.string.home_ready), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.home_minutes, minutes), style = MaterialTheme.typography.displaySmall)
    Slider(
        value = minutes.toFloat(),
        onValueChange = { minutes = (it / 5).roundToInt() * 5 },
        valueRange = 5f..180f,
        steps = 34,
        modifier = Modifier.semantics { contentDescription = durationLabel },
    )
    OutlinedButton(onClick = onChooseApps) { Text(stringResource(R.string.home_choose_apps)) }
    Text(
        if (blockedCount == 0) {
            stringResource(R.string.home_no_apps)
        } else {
            pluralStringResource(R.plurals.home_blocked_count, blockedCount, blockedCount)
        },
    )
    Button(onClick = { onStart(minutes) }, enabled = blockedCount > 0) {
        Text(stringResource(R.string.home_start))
    }
    TextButton(onClick = onSchedules) { Text(stringResource(R.string.schedules_title)) }
}

@Composable
private fun ColumnScope.ActiveSession(title: String, remaining: Long, onEnd: () -> Unit) {
    var ending by remember { mutableStateOf(false) }

    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text(formatRemaining(remaining), style = MaterialTheme.typography.displayLarge)
    if (ending) {
        OutlinedButton(onClick = onEnd) { Text(stringResource(R.string.home_confirm_end)) }
        Button(onClick = { ending = false }) { Text(stringResource(R.string.home_keep_going)) }
    } else {
        TextButton(onClick = { ending = true }) { Text(stringResource(R.string.home_end_early)) }
    }
}
