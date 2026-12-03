package com.ponto.clockin.notification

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
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = PontoDatabase.getInstance(context).timePunchDao()
                val prefs = SchedulePreferences(context)
                val scheduler = NextClockInScheduler(context)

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
}
