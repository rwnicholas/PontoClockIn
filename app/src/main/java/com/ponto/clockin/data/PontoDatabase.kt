package com.ponto.clockin.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TimePunchEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PontoDatabase : RoomDatabase() {
    abstract fun timePunchDao(): TimePunchDao

    companion object {
        @Volatile
        private var INSTANCE: PontoDatabase? = null

        fun getInstance(context: Context): PontoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PontoDatabase::class.java,
                    "ponto_clockin.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
