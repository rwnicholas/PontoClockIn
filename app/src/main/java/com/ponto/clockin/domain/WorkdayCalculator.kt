package com.ponto.clockin.domain

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.TimePunchEntity
import java.util.Locale

object WorkdayCalculator {

    /**
     * Decide automaticamente se a próxima batida do dia é ENTRADA ou SAÍDA.
     * - Dia sem batidas -> ENTRADA
     * - Última batida foi ENTRADA -> SAÍDA
     * - Última batida foi SAÍDA -> ENTRADA
     */
    fun determineNextPunchType(dayPunchesSorted: List<TimePunchEntity>): PunchType {
        val last = dayPunchesSorted.lastOrNull() ?: return PunchType.ENTRADA
        return last.punchType.opposite()
    }

    /**
     * Calcula o tempo total trabalhado em milissegundos a partir dos pares ENTRADA -> SAÍDA.
     * Se [ongoingNowMillis] for informado e a última batida for ENTRADA, soma também o turno em andamento.
     */
    fun calculateWorkedMillis(
        dayPunchesSorted: List<TimePunchEntity>,
        ongoingNowMillis: Long? = null
    ): Long {
        var totalMillis = 0L
        var openEntryMillis: Long? = null

        for (punch in dayPunchesSorted) {
            when (punch.punchType) {
                PunchType.ENTRADA -> {
                    if (openEntryMillis == null) {
                        openEntryMillis = punch.timestampMillis
                    }
                }
                PunchType.SAIDA -> {
                    val start = openEntryMillis
                    if (start != null) {
                        totalMillis += (punch.timestampMillis - start).coerceAtLeast(0L)
                        openEntryMillis = null
                    }
                }
            }
        }

        if (openEntryMillis != null && ongoingNowMillis != null) {
            totalMillis += (ongoingNowMillis - openEntryMillis).coerceAtLeast(0L)
        }
        return totalMillis
    }

    fun isCurrentlyWorking(dayPunchesSorted: List<TimePunchEntity>): Boolean {
        return dayPunchesSorted.lastOrNull()?.punchType == PunchType.ENTRADA
    }

    fun formatDuration(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return String.format(Locale.US, "%02dh %02dmin", hours, minutes)
    }
}
