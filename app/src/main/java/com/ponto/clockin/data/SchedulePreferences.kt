package com.ponto.clockin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScheduleConfig(
    val dailyWorkMinutes: Int = 480,      // 8h mínimas trabalhadas no dia
    val firstShiftMinutes: Int = 240,     // 4h até saída do intervalo
    val lunchBreakMinutes: Int = 60,      // 1h de intervalo
    val dailyToleranceMinutes: Int = 10,  // ±10min/dia não conta no banco de horas
    val advanceNotifyMinutes: Int = 0,    // 0 = na hora exata
    val notificationsEnabled: Boolean = true
)

class SchedulePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<ScheduleConfig> = _configFlow.asStateFlow()

    fun readConfig(): ScheduleConfig {
        val firstShift = prefs.getInt(KEY_FIRST_SHIFT, 240).coerceIn(15, 720)
        val legacyDefaultDaily = firstShift + prefs.getInt(KEY_LEGACY_SECOND_SHIFT, 240)
        return ScheduleConfig(
            dailyWorkMinutes = prefs.getInt(KEY_DAILY_WORK, legacyDefaultDaily).coerceIn(30, 1440),
            firstShiftMinutes = firstShift,
            lunchBreakMinutes = prefs.getInt(KEY_LUNCH_BREAK, 60).coerceIn(10, 240),
            dailyToleranceMinutes = prefs.getInt(KEY_DAILY_TOLERANCE, 10).coerceIn(0, 60),
            advanceNotifyMinutes = prefs.getInt(KEY_ADVANCE_NOTIFY, 0).coerceIn(0, 60),
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        )
    }

    fun saveConfig(config: ScheduleConfig) {
        prefs.edit()
            .putInt(KEY_DAILY_WORK, config.dailyWorkMinutes.coerceIn(30, 1440))
            .putInt(KEY_FIRST_SHIFT, config.firstShiftMinutes.coerceIn(15, 720))
            .putInt(KEY_LUNCH_BREAK, config.lunchBreakMinutes.coerceIn(10, 240))
            .putInt(KEY_DAILY_TOLERANCE, config.dailyToleranceMinutes.coerceIn(0, 60))
            .putInt(KEY_ADVANCE_NOTIFY, config.advanceNotifyMinutes.coerceIn(0, 60))
            .putBoolean(KEY_NOTIFICATIONS_ENABLED, config.notificationsEnabled)
            .apply()
        _configFlow.value = readConfig()
    }

    companion object {
        private const val PREFS_NAME = "ponto_schedule_prefs"
        private const val KEY_DAILY_WORK = "daily_work_minutes"
        private const val KEY_FIRST_SHIFT = "first_shift_minutes"
        private const val KEY_LUNCH_BREAK = "lunch_break_minutes"
        private const val KEY_DAILY_TOLERANCE = "daily_tolerance_minutes"
        private const val KEY_LEGACY_SECOND_SHIFT = "second_shift_minutes"
        private const val KEY_ADVANCE_NOTIFY = "advance_notify_minutes"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    }
}
