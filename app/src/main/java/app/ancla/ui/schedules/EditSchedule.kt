package app.ancla.ui.schedules

import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.ancla.R
import app.ancla.data.Schedule
import app.ancla.data.ScheduleWithApps
import app.ancla.data.suggestedAllowedPackages
import app.ancla.domain.ALL_DAYS
import app.ancla.domain.DAY_MINUTES
import app.ancla.domain.bit
import app.ancla.domain.skyToEnd
import app.ancla.domain.skyToStart
import app.ancla.ui.Sea
import app.ancla.ui.StatusBarIcons
import app.ancla.ui.TURN
import app.ancla.ui.apps.AppPicker
import app.ancla.ui.boat
import app.ancla.ui.rememberCycle
import app.ancla.ui.wave
import java.time.DayOfWeek
import java.time.format.TextStyle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_ICONS = 5
private val WATER = 44.dp

@Composable
internal fun EditSchedule(
    initial: ScheduleWithApps?,
    onClose: () -> Unit,
    onSave: (Schedule, Set<String>) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val context = LocalContext.current
    val defaultName = stringResource(R.string.schedule_default_name)
    val old = initial?.schedule
    var name by rememberSaveable { mutableStateOf(old?.name ?: defaultName) }
    var start by rememberSaveable { mutableIntStateOf(old?.startMinute ?: (5 * 60)) }
    var end by rememberSaveable { mutableIntStateOf(old?.endMinute ?: (8 * 60 + 30)) }
    var days by rememberSaveable { mutableIntStateOf(old?.days ?: ALL_DAYS) }
    var allExcept by rememberSaveable { mutableStateOf(old?.allExcept ?: true) }
    // Una lista por modo: las apps permitidas no deben convertirse en bloqueadas al cambiarlo.
    var allowed by rememberSaveable(stateSaver = packagesSaver) {
        mutableStateOf(initial?.packagesIf(allExcept = true) ?: context.suggestedAllowedPackages())
    }
    var blocked by rememberSaveable(stateSaver = packagesSaver) {
        mutableStateOf(initial?.packagesIf(allExcept = false) ?: emptySet())
    }
    var choosingApps by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()

    val packages = if (allExcept) allowed else blocked
    BackHandler { if (choosingApps) choosingApps = false else onClose() }

    if (choosingApps) {
        AppPicker(
            title = stringResource(if (allExcept) R.string.schedule_allowed_title else R.string.apps_title),
            selected = packages,
            onToggle = { app, checked ->
                val changed = if (checked) packages + app else packages - app
                if (allExcept) allowed = changed else blocked = changed
            },
            onBack = { choosingApps = false },
        )
        return
    }

    StatusBarIcons(dark = dayPart(start) != DayPart.Night)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.imePadding().verticalScroll(scroll)) {
            SkyHeader(start, end, onStart = { start = it }, onEnd = { end = it }, onClose)
            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.schedule_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                DayBuoys(days, onToggle = { days = days xor it.bit })
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(true to R.string.schedule_all_except, false to R.string.schedule_only)
                        .forEachIndexed { index, (value, label) ->
                            SegmentedButton(
                                selected = allExcept == value,
                                onClick = { allExcept = value },
                                shape = SegmentedButtonDefaults.itemShape(index, 2),
                                icon = {},
                            ) { Text(stringResource(label)) }
                        }
                }
                ChosenApps(packages, allExcept, onClick = { choosingApps = true })
                Button(
                    onClick = {
                        val base = old ?: Schedule(name = "", startMinute = 0, endMinute = 0, days = 0, allExcept = true)
                        onSave(
                            base.copy(
                                name = name.trim(),
                                startMinute = start,
                                endMinute = end,
                                days = days,
                                allExcept = allExcept,
                            ),
                            packages,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    enabled = name.isNotBlank() && start != end && days != 0 && (allExcept || packages.isNotEmpty()),
                ) { Text(stringResource(R.string.schedule_save), style = MaterialTheme.typography.titleMedium) }
                if (old != null) {
                    TextButton(
                        onClick = { onDelete(old.id) },
                        Modifier.align(Alignment.CenterHorizontally),
                        colors = ButtonDefaults.textButtonColors(contentColor = Sea.Foam),
                    ) { Text(stringResource(R.string.schedule_delete)) }
                }
            }
        }
    }
}

/** El cielo de un día completo: dos soles marcan cuándo empieza y cuándo termina. */
@Composable
private fun SkyHeader(start: Int, end: Int, onStart: (Int) -> Unit, onEnd: (Int) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val part = dayPart(start)
    val sky by animateColorAsState(part.sky, label = "cielo")
    val text by animateColorAsState(part.text, label = "texto")
    val cycle = rememberCycle(9_000)

    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.matchParentSize()) {
            val phase = cycle.value * TURN
            val surface = size.height - WATER.toPx()
            drawRect(sky)
            wave(surface, 5.dp.toPx(), phase, part.backWave)
            boat(Offset(center.x, surface + sin(phase) * 2.dp.toPx()), part.boat, scale = 0.6f)
            wave(surface + 13.dp.toPx(), 5.dp.toPx(), -phase + 1f, part.frontWave)
            wave(surface + 30.dp.toPx(), 4.dp.toPx(), phase + 2f, Sea.Deep)
        }
        Column(Modifier.statusBarsPadding()) {
            TextButton(
                onClick = onClose,
                Modifier.padding(horizontal = 8.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = text),
            ) { Text(stringResource(R.string.back)) }
            Box(Modifier.fillMaxWidth().height(240.dp)) {
                SunArc(start, end, text, onStart, onEnd, Modifier.matchParentSize())
                Column(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = WATER + 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TimeButton(R.string.schedule_start, start, text) { context.pickTime(start, onStart) }
                        TimeButton(R.string.schedule_end, end, text) { context.pickTime(end, onEnd) }
                    }
                    Text(durationLabel((end - start + DAY_MINUTES) % DAY_MINUTES), color = text)
                }
            }
        }
    }
}

@Composable
private fun TimeButton(label: Int, minute: Int, color: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(label), color = color, style = MaterialTheme.typography.labelLarge)
        Text(
            LocalContext.current.formatMinute(minute),
            color = color,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun durationLabel(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.home_minutes_short, minutes)
    minutes % 60 == 0 -> stringResource(R.string.schedule_hours, minutes / 60)
    else -> stringResource(R.string.schedule_hours_minutes, minutes / 60, minutes % 60)
}

/** Convierte entre un punto del arco y la parte del día, de 0 (medianoche) a 1 (la siguiente). */
private class ArcGeometry(width: Float, height: Float, density: Density) {
    val center = Offset(width / 2, height - with(density) { (WATER + 18.dp).toPx() })
    val radius = with(density) { Size(width / 2 - 34.dp.toPx(), center.y - 18.dp.toPx()) }

    fun point(fraction: Float): Offset {
        val angle = PI.toFloat() * (1 - fraction)
        return Offset(center.x + radius.width * cos(angle), center.y - radius.height * sin(angle))
    }

    fun fraction(point: Offset): Float {
        val x = (point.x - center.x) / radius.width
        // Por debajo del horizonte se queda en el extremo más cercano.
        val y = ((center.y - point.y) / radius.height).coerceAtLeast(0f)
        return 1 - atan2(y, x) / PI.toFloat()
    }
}

private fun startFraction(minute: Int) = minute.toFloat() / DAY_MINUTES

/** Terminar a medianoche es el final del día, no el principio. */
private fun endFraction(minute: Int) = if (minute == 0) 1f else minute.toFloat() / DAY_MINUTES

/** Solo para arrastrar: los botones de hora ofrecen lo mismo a los lectores de pantalla. */
@Composable
private fun SunArc(
    start: Int,
    end: Int,
    outline: Color,
    onStart: (Int) -> Unit,
    onEnd: (Int) -> Unit,
    modifier: Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val times by rememberUpdatedState(start to end)
    val setStart by rememberUpdatedState(onStart)
    val setEnd by rememberUpdatedState(onEnd)
    Canvas(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val arc = ArcGeometry(size.width.toFloat(), size.height.toFloat(), this)
                val toStart = (arc.point(startFraction(times.first)) - down.position).getDistance()
                val toEnd = (arc.point(endFraction(times.second)) - down.position).getDistance()
                // Fuera de los soles, el gesto sigue sirviendo para desplazar la pantalla.
                if (minOf(toStart, toEnd) > 36.dp.toPx()) return@awaitEachGesture
                down.consume()
                val movingStart = toStart <= toEnd
                drag(down.id) { change ->
                    change.consume()
                    val fraction = arc.fraction(change.position)
                    val minute = if (movingStart) skyToStart(fraction) else skyToEnd(fraction)
                    if (minute != times.first && minute != times.second) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        if (movingStart) setStart(minute) else setEnd(minute)
                    }
                }
            }
        },
    ) {
        val arc = ArcGeometry(size.width, size.height, this)
        val topLeft = Offset(arc.center.x - arc.radius.width, arc.center.y - arc.radius.height)
        val oval = Size(arc.radius.width * 2, arc.radius.height * 2)
        fun segment(from: Float, to: Float, color: Color, stroke: Stroke) =
            drawArc(color, 180 + 180 * from, 180 * (to - from), useCenter = false, topLeft, oval, style = stroke)

        val dashes = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 8.dp.toPx()))
        segment(0f, 1f, outline.copy(alpha = 0.6f), Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = dashes))

        val from = startFraction(start)
        val to = endFraction(end)
        val bar = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
        if (from < to) {
            segment(from, to, Sea.Ember, bar)
        } else {
            segment(from, 1f, Sea.Ember, bar)
            segment(0f, to, Sea.Ember, bar)
        }
        for ((fraction, color) in listOf(to to Sea.Sun, from to Sea.Coral)) {
            drawCircle(color, 14.dp.toPx(), arc.point(fraction))
            drawCircle(outline, 14.dp.toPx(), arc.point(fraction), style = Stroke(2.5.dp.toPx()))
        }
    }
}

@Composable
private fun DayBuoys(days: Int, onToggle: (DayOfWeek) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach { day ->
            val selected = days and day.bit != 0
            val fullName = day.getDisplayName(TextStyle.FULL, locale)
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .toggleable(selected, role = Role.Checkbox, onValueChange = { onToggle(day) })
                    .semantics(mergeDescendants = true) { contentDescription = fullName },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .background(if (selected) Sea.Sand else Color.Transparent, CircleShape)
                        .border(1.5.dp, if (selected) Sea.Sand else MaterialTheme.colorScheme.outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        day.getDisplayName(TextStyle.NARROW, locale),
                        color = if (selected) Sea.Deep else Sea.Foam,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChosenApps(packages: Set<String>, allExcept: Boolean, onClick: () -> Unit) {
    val packageManager = LocalContext.current.packageManager
    val icons by produceState(emptyList<ImageBitmap>(), packages) {
        value = withContext(Dispatchers.IO) { packages.take(MAX_ICONS).mapNotNull(packageManager::iconOrNull) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Sea.Mid)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val label = when {
            allExcept -> stringResource(R.string.schedule_allowed_apps, packages.size)
            packages.isEmpty() -> stringResource(R.string.schedule_choose_apps)
            else -> stringResource(R.string.schedule_blocked_apps, packages.size)
        }
        Text(label, color = Sea.Sand, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            icons.forEach { Image(it, contentDescription = null, Modifier.size(40.dp)) }
            Box(
                Modifier.size(40.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("+", color = Sea.Sand, style = MaterialTheme.typography.titleLarge) }
        }
    }
}

/** null si la app ya no está instalada. */
private fun PackageManager.iconOrNull(packageName: String): ImageBitmap? = try {
    getApplicationIcon(packageName).toBitmap(120, 120).asImageBitmap()
} catch (_: PackageManager.NameNotFoundException) {
    null
}

private val packagesSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

private fun ScheduleWithApps.packagesIf(allExcept: Boolean): Set<String>? =
    if (schedule.allExcept == allExcept) apps.mapTo(mutableSetOf()) { it.packageName } else null

private fun Context.pickTime(minute: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(
        this,
        { _, hour, minuteOfHour -> onPicked(hour * 60 + minuteOfHour) },
        minute / 60,
        minute % 60,
        DateFormat.is24HourFormat(this),
    ).show()
}
