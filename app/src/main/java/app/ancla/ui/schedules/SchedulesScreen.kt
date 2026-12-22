package app.ancla.ui.schedules

import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ancla.R
import app.ancla.data.Schedule
import app.ancla.data.ScheduleWithApps
import app.ancla.data.suggestedAllowedPackages
import app.ancla.domain.ALL_DAYS
import app.ancla.domain.bit
import app.ancla.repository
import app.ancla.ui.apps.AppPicker
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

private const val NEW = 0L

@Composable
fun SchedulesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = context.repository
    val scope = rememberCoroutineScope()
    val schedules by repository.schedules.collectAsStateWithLifecycle(emptyList())
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    val editing = schedules.find { it.schedule.id == editingId }
    if (editingId == NEW || editing != null) {
        EditSchedule(
            initial = editing,
            onClose = { editingId = null },
            onSave = { schedule, packages ->
                scope.launch { repository.save(schedule, packages) }
                editingId = null
            },
            onDelete = { id ->
                scope.launch { repository.deleteSchedule(id) }
                editingId = null
            },
        )
        return
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())) {
            TextButton(onClick = onBack, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.back)) }
            Text(
                stringResource(R.string.schedules_title),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
            if (schedules.isEmpty()) {
                Text(stringResource(R.string.schedules_empty), Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            schedules.forEach { (schedule) ->
                val switchLabel = stringResource(R.string.schedule_enabled, schedule.name)
                ListItem(
                    headlineContent = { Text(schedule.name) },
                    supportingContent = {
                        val start = context.formatMinute(schedule.startMinute)
                        val end = context.formatMinute(schedule.endMinute)
                        Text("$start – $end · ${formatDays(schedule.days)}")
                    },
                    trailingContent = {
                        Switch(
                            checked = schedule.enabled,
                            onCheckedChange = { scope.launch { repository.setEnabled(schedule, it) } },
                            modifier = Modifier.semantics { contentDescription = switchLabel },
                        )
                    },
                    modifier = Modifier.clickable { editingId = schedule.id },
                )
            }
            Button(onClick = { editingId = NEW }, Modifier.padding(20.dp)) {
                Text(stringResource(R.string.schedules_new))
            }
        }
    }
}

@Composable
private fun EditSchedule(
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

    val locale = LocalConfiguration.current.locales[0]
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

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onClose) { Text(stringResource(R.string.back)) }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.schedule_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { context.pickTime(start) { start = it } }) {
                    Text(stringResource(R.string.schedule_start, context.formatMinute(start)))
                }
                OutlinedButton(onClick = { context.pickTime(end) { end = it } }) {
                    Text(stringResource(R.string.schedule_end, context.formatMinute(end)))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { day ->
                    val fullName = day.getDisplayName(TextStyle.FULL, locale)
                    FilterChip(
                        selected = days and day.bit != 0,
                        onClick = { days = days xor day.bit },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                        modifier = Modifier.semantics { contentDescription = fullName },
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(allExcept, { allExcept = true }, { Text(stringResource(R.string.schedule_all_except)) })
                FilterChip(!allExcept, { allExcept = false }, { Text(stringResource(R.string.schedule_only)) })
            }
            OutlinedButton(onClick = { choosingApps = true }) {
                val label = if (allExcept) R.string.schedule_allowed_apps else R.string.schedule_blocked_apps
                Text(stringResource(label, packages.size))
            }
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
                enabled = name.isNotBlank() && start != end && days != 0 && (allExcept || packages.isNotEmpty()),
            ) { Text(stringResource(R.string.schedule_save)) }
            if (old != null) {
                TextButton(onClick = { onDelete(old.id) }) { Text(stringResource(R.string.schedule_delete)) }
            }
        }
    }
}

private val packagesSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

private fun ScheduleWithApps.packagesIf(allExcept: Boolean): Set<String>? =
    if (schedule.allExcept == allExcept) apps.mapTo(mutableSetOf()) { it.packageName } else null

private fun Context.formatMinute(minute: Int): String {
    val pattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"
    return LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern(pattern))
}

private fun Context.pickTime(minute: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(
        this,
        { _, hour, minuteOfHour -> onPicked(hour * 60 + minuteOfHour) },
        minute / 60,
        minute % 60,
        DateFormat.is24HourFormat(this),
    ).show()
}

private fun formatDays(days: Int): String =
    DayOfWeek.entries.filter { days and it.bit != 0 }
        .joinToString(" ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
