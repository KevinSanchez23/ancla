package app.ancla.data

import android.content.Context
import androidx.core.content.edit
import app.ancla.R
import app.ancla.domain.ALL_DAYS
import app.ancla.domain.WEEKDAYS
import app.ancla.repository
import kotlinx.coroutines.flow.first

private const val PREFERENCES = "ancla"
private const val DEFAULTS_ADDED = "default_schedules_added"

private val socialApps = listOf(
    "com.instagram.android",
    "com.facebook.katana",
    "com.zhiliaoapp.musically",
    "com.twitter.android",
    "com.instagram.barcelona",
    "com.snapchat.android",
    "com.reddit.frontpage",
    "com.pinterest",
)

private val videoApps = listOf(
    "com.google.android.youtube",
    "com.netflix.mediaclient",
    "tv.twitch.android.app",
)

/**
 * Agrega una sola vez los horarios de ejemplo, así que si se borran no regresan.
 * Vienen apagados para no bloquear nada sin que el usuario lo pida.
 */
suspend fun Context.addDefaultSchedules() {
    val preferences = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    if (preferences.getBoolean(DEFAULTS_ADDED, false)) return

    val social = socialApps.filterTo(mutableSetOf(), ::isLaunchable)
    val defaults = listOf(
        schedule(R.string.schedule_morning, 5 * 60, 8 * 60 + 30, ALL_DAYS, allExcept = true) to
            suggestedAllowedPackages(),
        schedule(R.string.schedule_work, 14 * 60, 16 * 60, WEEKDAYS, allExcept = false) to
            social + videoApps.filter(::isLaunchable),
        schedule(R.string.schedule_no_social, 22 * 60, 0, ALL_DAYS, allExcept = false) to social,
    )
    val existing = repository.schedules.first().map { it.schedule.name }
    defaults.filter { (schedule) -> schedule.name !in existing }
        .forEach { (schedule, packages) -> repository.save(schedule, packages) }
    preferences.edit { putBoolean(DEFAULTS_ADDED, true) }
}

private fun Context.schedule(name: Int, start: Int, end: Int, days: Int, allExcept: Boolean) =
    Schedule(
        name = getString(name),
        startMinute = start,
        endMinute = end,
        days = days,
        allExcept = allExcept,
        enabled = false,
    )
