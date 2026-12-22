package app.ancla.data

import app.ancla.domain.ActiveBlock
import app.ancla.domain.Rules
import app.ancla.domain.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SessionRepository(private val dao: AnclaDao) {
    val blockedPackages: Flow<Set<String>> = dao.blockedPackages().map { it.toSet() }
    val schedules: Flow<List<ScheduleWithApps>> = dao.schedules()

    /** Todo lo que decide si una app se bloquea. */
    val rules: Flow<Rules> = combine(blockedPackages, dao.latestSession(), schedules, ::Rules)

    suspend fun setBlocked(packageName: String, blocked: Boolean) {
        if (blocked) dao.block(BlockedApp(packageName)) else dao.unblock(packageName)
    }

    suspend fun start(minutes: Int) {
        val now = System.currentTimeMillis()
        // Un doble toque no debe crear dos sesiones.
        if (dao.latestSession().first()?.isActive(now) == true) return
        dao.insert(Session(startedAt = now, endsAt = now + minutes * 60_000L))
    }

    /** Termina una sesión, o salta el horario solo hasta su próxima vez. */
    suspend fun end(block: ActiveBlock) {
        if (block.scheduleId == null) {
            dao.cancelActiveSession(System.currentTimeMillis())
        } else {
            dao.skipUntil(block.scheduleId, block.endsAt)
        }
    }

    suspend fun save(schedule: Schedule, packages: Set<String>) = dao.save(schedule, packages)

    suspend fun setEnabled(schedule: Schedule, enabled: Boolean) = dao.setEnabled(schedule.id, enabled)

    suspend fun deleteSchedule(id: Long) = dao.deleteSchedule(id)
}
