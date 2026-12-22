package app.ancla.domain

import app.ancla.data.Schedule
import app.ancla.data.ScheduleApp
import app.ancla.data.ScheduleWithApps
import app.ancla.data.Session
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockRulesTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val session = Session(id = 1, startedAt = 1_000, endsAt = 61_000)
    private val morning = Schedule(1, "Mañana", 5 * 60, 8 * 60 + 30, ALL_DAYS, allExcept = true)

    // 2026-12-21 es lunes.
    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun Schedule.activeUntil(now: Long, zone: ZoneId) = activeWindow(now, zone)?.endsAt

    private fun blocks(rules: Rules, packageName: String, now: Long) =
        rules.activeBlocks(now, zone).any { it.blocks(packageName) }

    @Test
    fun `la sesion bloquea solo las apps elegidas y mientras dura`() {
        val rules = Rules(setOf("social"), session, emptyList())
        assertTrue(blocks(rules, "social", 60_999))
        assertFalse(blocks(rules, "mapas", 60_999))
        assertFalse(blocks(rules, "social", 61_000))
        assertFalse(blocks(rules.copy(session = session.copy(canceledAt = 5_000)), "social", 6_000))
        assertFalse(blocks(rules.copy(session = null), "social", 2_000))
    }

    @Test
    fun `el horario empieza y termina en punto`() {
        assertNull(morning.activeUntil(at(21, 5) - 1, zone))
        assertEquals(at(21, 8, 30), morning.activeUntil(at(21, 5), zone))
        assertEquals(at(21, 8, 30), morning.activeUntil(at(21, 8, 30) - 1, zone))
        assertNull(morning.activeUntil(at(21, 8, 30), zone))
    }

    @Test
    fun `respeta los dias y el interruptor`() {
        val monday = morning.copy(days = DayOfWeek.MONDAY.bit)
        assertEquals(at(21, 8, 30), monday.activeUntil(at(21, 6), zone))
        assertNull(monday.activeUntil(at(22, 6), zone))
        assertNull(morning.copy(enabled = false).activeUntil(at(21, 6), zone))
    }

    @Test
    fun `un horario nocturno sigue al dia siguiente`() {
        val night = morning.copy(startMinute = 23 * 60, endMinute = 6 * 60, days = DayOfWeek.SUNDAY.bit)
        assertEquals(at(21, 6), night.activeUntil(at(20, 23, 30), zone))
        assertEquals(at(21, 6), night.activeUntil(at(21, 2), zone))
        assertEquals(at(20, 23), night.activeWindow(at(21, 2), zone)?.startsAt)
        assertNull(night.activeUntil(at(21, 23, 30), zone))
        assertNull(night.activeUntil(at(20, 2), zone))
    }

    @Test
    fun `terminar antes solo salta esa vez`() {
        val skipped = morning.copy(skippedUntil = at(21, 8, 30))
        assertNull(skipped.activeUntil(at(21, 6), zone))
        assertEquals(at(22, 8, 30), skipped.activeUntil(at(22, 6), zone))
    }

    @Test
    fun `todo excepto permite solo las apps elegidas`() {
        val rules = Rules(emptySet(), null, listOf(ScheduleWithApps(morning, listOf(ScheduleApp(1, "reloj")))))
        assertFalse(blocks(rules, "reloj", at(21, 6)))
        assertTrue(blocks(rules, "social", at(21, 6)))
        assertFalse(blocks(rules, "social", at(21, 9)))
    }

    @Test
    fun `cada duracion tiene su profundidad`() {
        assertEquals(0f, minutesToDepth(5))
        assertEquals(1f, minutesToDepth(180))
        for (minutes in 5..180 step 5) assertEquals(minutes, depthToMinutes(minutesToDepth(minutes)))
    }

    @Test
    fun `los soles cubren el dia completo`() {
        assertEquals(5 * 60, skyToStart(5f / 24))
        assertEquals(0, skyToStart(0f))
        assertEquals(23 * 60 + 55, skyToStart(1f))
        assertEquals(5, skyToEnd(0f))
        assertEquals(0, skyToEnd(1f))
    }

    @Test
    fun `formatea el tiempo restante`() {
        assertEquals("0:00", formatRemaining(-5))
        assertEquals("0:01", formatRemaining(1))
        assertEquals("25:00", formatRemaining(25 * 60_000L))
        assertEquals("1:05:09", formatRemaining(3_909_000))
    }
}
