package com.ponto.clockin.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ClockInReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Próximo Clock-in"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Está na hora de registrar seu ponto."
        NotificationHelper.showNextClockInNotification(context, title, message)
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
    }
}
