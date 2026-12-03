package com.ponto.clockin.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ponto.clockin.domain.NextClockInPlan
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class NextClockInScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(plan: NextClockInPlan) {
        val formattedTime = Instant.ofEpochMilli(plan.targetTimeMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(TIME_FORMATTER)

        val title = "Próximo Clock-in: ${plan.expectedType.label} ($formattedTime)"
        val intent = Intent(context, ClockInReminderReceiver::class.java).apply {
            putExtra(ClockInReminderReceiver.EXTRA_TITLE, title)
            putExtra(ClockInReminderReceiver.EXTRA_MESSAGE, plan.description)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canScheduleExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                plan.triggerTimeMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                plan.triggerTimeMillis,
                pendingIntent
            )
        }
    }

    fun cancel() {
        val intent = Intent(context, ClockInReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    companion object {
        private const val REQUEST_CODE = 2026
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
