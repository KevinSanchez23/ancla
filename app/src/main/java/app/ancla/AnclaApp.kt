package app.ancla

import android.app.Application
import android.content.Context
import androidx.room.Room
import app.ancla.data.AnclaDatabase
import app.ancla.data.MIGRATION_1_2
import app.ancla.data.SessionRepository

class AnclaApp : Application() {
    val repository by lazy {
        val database = Room.databaseBuilder(this, AnclaDatabase::class.java, "ancla.db")
            .addMigrations(MIGRATION_1_2)
            .build()
        SessionRepository(database.dao())
    }
}

val Context.repository: SessionRepository
    get() = (applicationContext as AnclaApp).repository
