package com.ponto.clockin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScheduleConfig(
    val firstShiftMinutes: Int = 240,    // 4h até saída do almoço
    val lunchBreakMinutes: Int = 60,     // 1h de intervalo
    val secondShiftMinutes: Int = 240,   // 4h até saída final
    val advanceNotifyMinutes: Int = 0,   // 0 = na hora exata
    val notificationsEnabled: Boolean = true
)

class SchedulePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<ScheduleConfig> = _configFlow.asStateFlow()

    fun readConfig(): ScheduleConfig = ScheduleConfig(
        firstShiftMinutes = prefs.getInt(KEY_FIRST_SHIFT, 240).coerceIn(15, 720),
        lunchBreakMinutes = prefs.getInt(KEY_LUNCH_BREAK, 60).coerceIn(10, 240),
        secondShiftMinutes = prefs.getInt(KEY_SECOND_SHIFT, 240).coerceIn(15, 720),
        advanceNotifyMinutes = prefs.getInt(KEY_ADVANCE_NOTIFY, 0).coerceIn(0, 60),
        notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
    )

    fun saveConfig(config: ScheduleConfig) {
        prefs.edit()
            .putInt(KEY_FIRST_SHIFT, config.firstShiftMinutes.coerceIn(15, 720))
            .putInt(KEY_LUNCH_BREAK, config.lunchBreakMinutes.coerceIn(10, 240))
            .putInt(KEY_SECOND_SHIFT, config.secondShiftMinutes.coerceIn(15, 720))
            .putInt(KEY_ADVANCE_NOTIFY, config.advanceNotifyMinutes.coerceIn(0, 60))
            .putBoolean(KEY_NOTIFICATIONS_ENABLED, config.notificationsEnabled)
            .apply()
        _configFlow.value = readConfig()
    }

    companion object {
        private const val PREFS_NAME = "ponto_schedule_prefs"
        private const val KEY_FIRST_SHIFT = "first_shift_minutes"
        private const val KEY_LUNCH_BREAK = "lunch_break_minutes"
        private const val KEY_SECOND_SHIFT = "second_shift_minutes"
        private const val KEY_ADVANCE_NOTIFY = "advance_notify_minutes"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    }
}
