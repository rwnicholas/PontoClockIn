package com.ponto.clockin.notification

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ponto.clockin.data.PontoDatabase
import com.ponto.clockin.data.SchedulePreferences
import com.ponto.clockin.domain.NextClockInCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESCHEDULE_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val dao = PontoDatabase.getInstance(appContext).timePunchDao()
                val prefs = SchedulePreferences(appContext)
                val scheduler = NextClockInScheduler(appContext)

                val todayEpochDay = LocalDate.now().toEpochDay()
                val todayPunches = dao.getPunchesForDay(todayEpochDay)
                val plan = NextClockInCalculator.calculateNextPlan(
                    todayPunchesSorted = todayPunches,
                    config = prefs.readConfig()
                )
                if (plan != null) {
                    scheduler.schedule(plan)
                } else {
                    scheduler.cancel()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }
}
