package com.ponto.clockin.domain

import com.ponto.clockin.data.ScheduleConfig
import com.ponto.clockin.data.TimePunchEntity
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs

data class DayBankEntry(
    val date: LocalDate,
    val workedMillis: Long,
    val rawDiffMinutes: Long,
    val balanceMinutes: Long,
    val isWithinTolerance: Boolean,
    val isInProgress: Boolean
)

data class MonthlyHoursBank(
    val month: YearMonth,
    val dailyTargetMinutes: Int,
    val dailyToleranceMinutes: Int,
    val entries: List<DayBankEntry>,
    val countedDays: Int,
    val extraMinutes: Long,
    val missingMinutes: Long,
    val netBalanceMinutes: Long,
    val hasInProgressToday: Boolean
)

object HoursBankCalculator {

    /**
     * Calcula o saldo diário em minutos aplicando a tolerância diária.
     * Se a diferença absoluta em relação à jornada mínima diária for menor ou igual à tolerância,
     * o saldo contabilizado do dia é 0 (nem hora extra nem débito).
     */
    fun calculateDayBalanceMinutes(
        workedMillis: Long,
        dailyWorkMinutes: Int,
        dailyToleranceMinutes: Int
    ): Long {
        val workedMinutes = (workedMillis / 60_000L).coerceAtLeast(0L)
        val rawDiff = workedMinutes - dailyWorkMinutes.toLong()
        return if (abs(rawDiff) <= dailyToleranceMinutes.toLong()) 0L else rawDiff
    }

    /**
     * Calcula o banco de horas de um mês específico considerando apenas os dias com batidas registradas.
     * Dias sem registros são ignorados. Se o dia atual estiver em andamento (última batida = ENTRADA),
     * ele aparece na lista como "em andamento", mas não é somado ao saldo mensal até o encerramento.
     */
    fun calculateMonthlyBank(
        month: YearMonth,
        allPunches: List<TimePunchEntity>,
        config: ScheduleConfig,
        today: LocalDate = LocalDate.now(),
        nowMillis: Long = System.currentTimeMillis()
    ): MonthlyHoursBank {
        val punchesByDay = allPunches
            .groupBy { it.localDate() }
            .filterKeys { YearMonth.from(it) == month }
            .entries
            .sortedByDescending { it.key }

        var countedDays = 0
        var extraMinutes = 0L
        var missingMinutes = 0L
        var hasInProgressToday = false

        val entries = punchesByDay.map { (date, dayPunches) ->
            val sorted = dayPunches.sortedBy { it.timestampMillis }
            val inProgress = date == today && WorkdayCalculator.isCurrentlyWorking(sorted)
            val workedMillis = WorkdayCalculator.calculateWorkedMillis(
                dayPunchesSorted = sorted,
                ongoingNowMillis = if (inProgress) nowMillis else null
            )
            val workedMinutes = (workedMillis / 60_000L).coerceAtLeast(0L)
            val rawDiff = workedMinutes - config.dailyWorkMinutes.toLong()
            val withinTolerance = abs(rawDiff) <= config.dailyToleranceMinutes.toLong()
            val balance = if (inProgress || withinTolerance) 0L else rawDiff

            if (inProgress) {
                hasInProgressToday = true
            } else {
                countedDays++
                if (balance > 0L) {
                    extraMinutes += balance
                } else if (balance < 0L) {
                    missingMinutes += abs(balance)
                }
            }

            DayBankEntry(
                date = date,
                workedMillis = workedMillis,
                rawDiffMinutes = rawDiff,
                balanceMinutes = balance,
                isWithinTolerance = !inProgress && withinTolerance,
                isInProgress = inProgress
            )
        }

        return MonthlyHoursBank(
            month = month,
            dailyTargetMinutes = config.dailyWorkMinutes,
            dailyToleranceMinutes = config.dailyToleranceMinutes,
            entries = entries,
            countedDays = countedDays,
            extraMinutes = extraMinutes,
            missingMinutes = missingMinutes,
            netBalanceMinutes = extraMinutes - missingMinutes,
            hasInProgressToday = hasInProgressToday
        )
    }

    fun formatSignedMinutes(minutes: Long): String {
        val sign = when {
            minutes > 0L -> "+"
            minutes < 0L -> "-"
            else -> ""
        }
        val absMinutes = abs(minutes)
        val hours = absMinutes / 60L
        val mins = absMinutes % 60L
        return String.format(Locale.US, "%s%02dh %02dmin", sign, hours, mins)
    }
}
