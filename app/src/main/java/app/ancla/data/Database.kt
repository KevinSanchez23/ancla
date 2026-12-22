package app.ancla.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Apps que se bloquean en las sesiones manuales. */
@Entity(tableName = "blocked_apps")
data class BlockedApp(@PrimaryKey val packageName: String)

/** Las horas son milisegundos de reloj, para que la sesión sobreviva a un reinicio. */
@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endsAt: Long,
    val canceledAt: Long? = null,
)

@Entity(tableName = "schedules")
data class Schedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Minutos desde medianoche. Si el fin es menor que el inicio, termina al día siguiente. */
    val startMinute: Int,
    val endMinute: Int,
    /** Días en que empieza: bit 0 = lunes, bit 6 = domingo. */
    val days: Int,
    /** true: bloquea todo excepto las apps elegidas. false: bloquea solo las elegidas. */
    val allExcept: Boolean,
    val enabled: Boolean = true,
    /** Al terminar antes de tiempo, no vuelve a bloquear hasta este momento. */
    val skippedUntil: Long? = null,
)

@Entity(
    tableName = "schedule_apps",
    primaryKeys = ["scheduleId", "packageName"],
    foreignKeys = [
        ForeignKey(
            entity = Schedule::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ScheduleApp(val scheduleId: Long, val packageName: String)

data class ScheduleWithApps(
    @Embedded val schedule: Schedule,
    @Relation(parentColumn = "id", entityColumn = "scheduleId") val apps: List<ScheduleApp>,
)

@Dao
interface AnclaDao {
    @Query("SELECT packageName FROM blocked_apps")
    fun blockedPackages(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun block(app: BlockedApp)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun unblock(packageName: String)

    @Query("SELECT * FROM sessions ORDER BY id DESC LIMIT 1")
    fun latestSession(): Flow<Session?>

    @Insert
    suspend fun insert(session: Session)

    @Query("UPDATE sessions SET canceledAt = :now WHERE canceledAt IS NULL AND endsAt > :now")
    suspend fun cancelActiveSession(now: Long)

    @Transaction
    @Query("SELECT * FROM schedules ORDER BY startMinute, id")
    fun schedules(): Flow<List<ScheduleWithApps>>

    /** Devuelve el id nuevo, o -1 si actualizó uno existente. */
    @Upsert
    suspend fun upsert(schedule: Schedule): Long

    @Query("DELETE FROM schedule_apps WHERE scheduleId = :scheduleId")
    suspend fun clearApps(scheduleId: Long)

    @Insert
    suspend fun insertApps(apps: List<ScheduleApp>)

    @Transaction
    suspend fun save(schedule: Schedule, packages: Set<String>) {
        val newId = upsert(schedule)
        val id = if (newId == -1L) schedule.id else newId
        clearApps(id)
        insertApps(packages.map { ScheduleApp(id, it) })
    }

    @Query("UPDATE schedules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE schedules SET skippedUntil = :until WHERE id = :id")
    suspend fun skipUntil(id: Long, until: Long)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteSchedule(id: Long)
}

@Database(
    entities = [BlockedApp::class, Session::class, Schedule::class, ScheduleApp::class],
    version = 2,
    exportSchema = false,
)
abstract class AnclaDatabase : RoomDatabase() {
    abstract fun dao(): AnclaDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `startMinute` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, " +
                "`days` INTEGER NOT NULL, `allExcept` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                "`skippedUntil` INTEGER)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `schedule_apps` (`scheduleId` INTEGER NOT NULL, " +
                "`packageName` TEXT NOT NULL, PRIMARY KEY(`scheduleId`, `packageName`), " +
                "FOREIGN KEY(`scheduleId`) REFERENCES `schedules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
    }
}
