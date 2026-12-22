package app.ancla.ui.schedules

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ancla.R
import app.ancla.data.ScheduleWithApps
import app.ancla.data.addDefaultSchedules
import app.ancla.domain.ALL_DAYS
import app.ancla.domain.WEEKDAYS
import app.ancla.domain.bit
import app.ancla.repository
import app.ancla.ui.Sea
import app.ancla.ui.StatusBarIcons
import app.ancla.ui.TURN
import app.ancla.ui.boat
import app.ancla.ui.rememberCycle
import app.ancla.ui.wave
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.sin
import kotlinx.coroutines.launch

private const val NEW = 0L

@Composable
fun SchedulesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = context.repository
    val scope = rememberCoroutineScope()
    val schedules by repository.schedules.collectAsStateWithLifecycle(null)
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Se intentó activar un horario sin apps: se activa al guardarlo.
    var enableOnSave by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { context.applicationContext.addDefaultSchedules() }

    val editing = schedules?.find { it.schedule.id == editingId }
    if (editingId == NEW || editing != null) {
        EditSchedule(
            initial = editing,
            onClose = { editingId = null },
            onSave = { schedule, packages ->
                scope.launch {
                    repository.save(schedule.copy(enabled = schedule.enabled || enableOnSave), packages)
                }
                editingId = null
            },
            onDelete = { id ->
                scope.launch { repository.deleteSchedule(id) }
                editingId = null
            },
        )
        return
    }

    StatusBarIcons(dark = false)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            TextButton(onClick = onBack, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.back)) }
            // Fuera del desplazamiento, para que el botón siempre esté a la vista.
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.schedules_title),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineMedium,
                )
                val newLabel = stringResource(R.string.schedules_new)
                Button(
                    onClick = {
                        enableOnSave = false
                        editingId = NEW
                    },
                    Modifier.heightIn(min = 48.dp).semantics { contentDescription = newLabel },
                ) {
                    Text(stringResource(R.string.schedules_new_short), style = MaterialTheme.typography.titleMedium)
                }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
                if (schedules?.isEmpty() == true) {
                    Text(stringResource(R.string.schedules_empty), Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                }
                schedules?.forEach { item ->
                    SchedulePostcard(
                        item,
                        onEdit = {
                            enableOnSave = false
                            editingId = item.schedule.id
                        },
                        onEnabled = { enabled ->
                            if (enabled && item.blocksNothing) {
                                enableOnSave = true
                                editingId = item.schedule.id
                            } else {
                                scope.launch { repository.setEnabled(item.schedule, enabled) }
                            }
                        },
                    )
                }
            }
        }
    }
}

private val ScheduleWithApps.blocksNothing get() = !schedule.allExcept && apps.isEmpty()

/** Colores de la escena según la hora a la que empieza el horario. */
internal enum class DayPart(
    val sky: Color,
    val text: Color,
    val orb: Color,
    val boat: Color,
    val backWave: Color,
    val frontWave: Color,
) {
    Dawn(Sea.Sky, Sea.Wood, Sea.Coral, Sea.Wood, Sea.Shallow, Color(0xFF17587B)),
    Day(Color(0xFFBFE3EA), Sea.Deep, Sea.Sun, Sea.Wood, Sea.Shallow, Color(0xFF17587B)),
    Night(Color(0xFF071D35), Sea.Sand, Sea.Sand, Sea.Seabed, Sea.Water, Color(0xFF124266)),
}

internal fun dayPart(minute: Int): DayPart = when (minute / 60) {
    in 4..8 -> DayPart.Dawn
    in 9..18 -> DayPart.Day
    else -> DayPart.Night
}

/** Una postal del mar a la hora del horario. El agua solo se mueve si está activado. */
@Composable
private fun SchedulePostcard(item: ScheduleWithApps, onEdit: () -> Unit, onEnabled: (Boolean) -> Unit) {
    val context = LocalContext.current
    val schedule = item.schedule
    val part = dayPart(schedule.startMinute)
    val switchLabel = stringResource(R.string.schedule_enabled, schedule.name)
    val cycle = if (schedule.enabled) rememberCycle(9_000) else null
    var water by remember { mutableIntStateOf(0) }

    Card(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = part.sky, contentColor = part.text),
    ) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val phase = (cycle?.value ?: 0f) * TURN
                val surface = size.height - water
                drawCircle(
                    part.orb,
                    radius = (if (part == DayPart.Dawn) 24.dp else 11.dp).toPx(),
                    center = Offset(size.width * 0.58f, surface - (if (part == DayPart.Dawn) 0.dp else 20.dp).toPx()),
                )
                wave(surface, 5.dp.toPx(), phase, part.backWave)
                boat(Offset(size.width * 0.82f, surface + sin(phase) * 2.dp.toPx()), part.boat, scale = 0.6f)
                wave(surface + 14.dp.toPx(), 5.dp.toPx(), -phase + 1f, part.frontWave)
            }
            Column {
                Row(
                    Modifier.padding(start = 20.dp, end = 16.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        schedule.name,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = schedule.enabled,
                        onCheckedChange = onEnabled,
                        modifier = Modifier.semantics { contentDescription = switchLabel },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = part.sky,
                            checkedTrackColor = part.text,
                            uncheckedThumbColor = part.text,
                            uncheckedTrackColor = part.sky,
                            uncheckedBorderColor = part.text,
                        ),
                    )
                }
                val start = context.formatMinute(schedule.startMinute)
                val end = context.formatMinute(schedule.endMinute)
                Text(
                    "$start – $end",
                    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 36.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "${daysLabel(schedule.days)} · ${appsLabel(item)}",
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { water = it.height }
                        .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 14.dp),
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun daysLabel(days: Int): String = when (days) {
    ALL_DAYS -> stringResource(R.string.schedule_every_day)
    WEEKDAYS -> stringResource(R.string.schedule_weekdays)
    else -> {
        val locale = LocalConfiguration.current.locales[0]
        DayOfWeek.entries.filter { days and it.bit != 0 }
            .joinToString(" ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
}

@Composable
private fun appsLabel(item: ScheduleWithApps): String {
    if (item.blocksNothing) return stringResource(R.string.schedule_choose_apps)
    val summary = if (item.schedule.allExcept) R.plurals.schedule_summary_except else R.plurals.schedule_summary_only
    return pluralStringResource(summary, item.apps.size, item.apps.size)
}

internal fun Context.formatMinute(minute: Int): String {
    val pattern = if (DateFormat.is24HourFormat(this)) "H:mm" else "h:mm a"
    return LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern(pattern))
}
