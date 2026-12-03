package com.ponto.clockin.data

import com.ponto.clockin.domain.NextClockInCalculator
import com.ponto.clockin.domain.NextClockInPlan
import com.ponto.clockin.domain.WorkdayCalculator
import com.ponto.clockin.notification.NextClockInScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class PontoRepository(
    private val dao: TimePunchDao,
    private val preferences: SchedulePreferences,
    private val scheduler: NextClockInScheduler
) {

    val scheduleConfig: StateFlow<ScheduleConfig> = preferences.configFlow

    fun observePunchesForDay(date: LocalDate): Flow<List<TimePunchEntity>> =
        dao.observePunchesForDay(date.toEpochDay())

    fun observeAllPunches(): Flow<List<TimePunchEntity>> =
        dao.observeAllPunches()

    /**
     * Registra imediatamente a hora atual e decide automaticamente se é ENTRADA ou SAÍDA.
     */
    suspend fun quickClockInNow(): TimePunchEntity {
        val nowMillis = System.currentTimeMillis()
        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val todayPunches = dao.getPunchesForDay(todayEpochDay)
        val decidedType = WorkdayCalculator.determineNextPunchType(todayPunches)

        val entity = TimePunchEntity(
            dateEpochDay = todayEpochDay,
            timestampMillis = nowMillis,
            type = decidedType.name
        )
        val id = dao.insert(entity)
        syncTodayNotification()
        return entity.copy(id = id)
    }

    suspend fun addManualPunch(
        date: LocalDate,
        time: LocalTime,
        type: PunchType,
        note: String = ""
    ) {
        val millis = date.atTime(time)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        dao.insert(
            TimePunchEntity(
                dateEpochDay = date.toEpochDay(),
                timestampMillis = millis,
                type = type.name,
                note = note.trim()
            )
        )
        if (date == LocalDate.now()) {
            syncTodayNotification()
        }
    }

    suspend fun updatePunch(
        original: TimePunchEntity,
        newTime: LocalTime,
        newType: PunchType,
        newNote: String
    ) {
        val date = original.localDate()
        val millis = date.atTime(newTime)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        dao.update(
            original.copy(
                timestampMillis = millis,
                type = newType.name,
                note = newNote.trim()
            )
        )
        if (date == LocalDate.now()) {
            syncTodayNotification()
        }
    }

    suspend fun deletePunch(punch: TimePunchEntity) {
        dao.delete(punch)
        if (punch.localDate() == LocalDate.now()) {
            syncTodayNotification()
        }
    }

    suspend fun updateScheduleConfig(config: ScheduleConfig) {
        preferences.saveConfig(config)
        syncTodayNotification()
    }

    suspend fun syncTodayNotification(): NextClockInPlan? {
        val todayPunches = dao.getPunchesForDay(LocalDate.now().toEpochDay())
        val plan = NextClockInCalculator.calculateNextPlan(
            todayPunchesSorted = todayPunches,
            config = preferences.readConfig()
        )
        if (plan != null) {
            scheduler.schedule(plan)
        } else {
            scheduler.cancel()
        }
        return plan
    }
}
