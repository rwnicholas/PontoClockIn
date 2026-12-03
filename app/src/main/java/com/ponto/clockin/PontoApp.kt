package com.ponto.clockin

import android.app.Application
import com.ponto.clockin.data.PontoDatabase
import com.ponto.clockin.data.PontoRepository
import com.ponto.clockin.data.SchedulePreferences
import com.ponto.clockin.notification.NextClockInScheduler
import com.ponto.clockin.notification.NotificationHelper

class PontoApp : Application() {

    lateinit var repository: PontoRepository
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
        val database = PontoDatabase.getInstance(this)
        val preferences = SchedulePreferences(this)
        val scheduler = NextClockInScheduler(this)
        repository = PontoRepository(
            dao = database.timePunchDao(),
            preferences = preferences,
            scheduler = scheduler
        )
    }
}
