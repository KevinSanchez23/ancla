package app.ancla.domain

import app.ancla.data.Schedule
import app.ancla.data.ScheduleWithApps
import app.ancla.data.Session
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.sqrt

const val ALL_DAYS = 0b1111111
const val WEEKDAYS = 0b0011111
const val DAY_MINUTES = 24 * 60
const val MIN_MINUTES = 5
const val MAX_MINUTES = 180

/** Profundidad del ancla de 0 a 1. Es una raíz para dar más recorrido a las duraciones cortas. */
fun minutesToDepth(minutes: Int): Float =
    sqrt((minutes - MIN_MINUTES).toFloat() / (MAX_MINUTES - MIN_MINUTES))

fun depthToMinutes(depth: Float): Int =
    ((MIN_MINUTES + (MAX_MINUTES - MIN_MINUTES) * depth * depth) / 5).roundToInt() * 5

/** Pasa la posición en el cielo, de 0 a 1, a una hora de inicio en pasos de 5 minutos. */
fun skyToStart(fraction: Float): Int = skyToMinute(fraction).coerceIn(0, DAY_MINUTES - 5)

/** Igual, para la hora de fin: el extremo derecho es la medianoche siguiente, que se guarda como 0. */
fun skyToEnd(fraction: Float): Int = skyToMinute(fraction).coerceIn(5, DAY_MINUTES) % DAY_MINUTES

private fun skyToMinute(fraction: Float): Int = (fraction * DAY_MINUTES / 5).roundToInt() * 5

val DayOfWeek.bit: Int get() = 1 shl (value - 1)

/** Un bloqueo en curso: la sesión manual o un horario. */
data class ActiveBlock(
    val scheduleId: Long?,
    val name: String?,
    val startsAt: Long,
    val endsAt: Long,
    val packages: Set<String>,
    val allExcept: Boolean,
) {
    fun blocks(packageName: String): Boolean = (packageName in packages) != allExcept
}

data class Rules(
    val blockedPackages: Set<String>,
    val session: Session?,
    val schedules: List<ScheduleWithApps>,
) {
    fun activeBlocks(now: Long, zone: ZoneId = ZoneId.systemDefault()): List<ActiveBlock> = buildList {
        if (session != null && session.isActive(now)) {
            add(ActiveBlock(null, null, session.startedAt, session.endsAt, blockedPackages, allExcept = false))
        }
        for ((schedule, apps) in schedules) {
            val window = schedule.activeWindow(now, zone) ?: continue
            val packages = apps.mapTo(mutableSetOf()) { it.packageName }
            add(
                ActiveBlock(
                    schedule.id,
                    schedule.name,
                    window.startsAt,
                    window.endsAt,
                    packages,
                    schedule.allExcept,
                ),
            )
        }
    }
}

fun Session.isActive(now: Long): Boolean = canceledAt == null && now < endsAt

data class Window(val startsAt: Long, val endsAt: Long)

/** Inicio y fin del horario si está en curso, o null si no lo está. */
fun Schedule.activeWindow(now: Long, zone: ZoneId): Window? {
    if (!enabled || (skippedUntil != null && now < skippedUntil)) return null
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    // Un horario nocturno pudo haber empezado ayer.
    for (day in listOf(today, today.minusDays(1))) {
        if (days and day.dayOfWeek.bit == 0) continue
        val endDay = if (endMinute > startMinute) day else day.plusDays(1)
        val start = day.atTime(startMinute / 60, startMinute % 60).atZone(zone).toInstant().toEpochMilli()
        val end = endDay.atTime(endMinute / 60, endMinute % 60).atZone(zone).toInstant().toEpochMilli()
        if (now in start until end) return Window(start, end)
    }
    return null
}

/** Tiempo restante como m:ss o h:mm:ss, redondeado hacia arriba para no mostrar 0:00 antes de tiempo. */
fun formatRemaining(millis: Long): String {
    val total = (millis.coerceAtLeast(0) + 999) / 1000
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val seconds = (total % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
}
