package com.ponto.clockin.domain

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.ScheduleConfig
import com.ponto.clockin.data.TimePunchEntity

data class NextClockInPlan(
    val targetTimeMillis: Long,
    val triggerTimeMillis: Long,
    val expectedType: PunchType,
    val description: String
)

object NextClockInCalculator {

    /**
     * Calcula o agendamento do próximo lembrete de Clock-in para o dia atual.
     * Regra principal: só agenda notificação nos dias em que o usuário deu ENTRADA,
     * respeitando a jornada mínima diária total ([ScheduleConfig.dailyWorkMinutes]):
     * - Sem ENTRADA no dia -> null (não notifica em folgas/fins de semana)
     * - 1 batida (ENTRADA) -> notifica Saída (Intervalo) após firstShiftMinutes (limitado a dailyWorkMinutes)
     * - 2 batidas (ENTRADA, SAÍDA) -> se já cumpriu dailyWorkMinutes, null; senão notifica Retorno após lunchBreakMinutes
     * - 3+ batidas terminando em ENTRADA -> notifica Saída após o tempo restante para completar dailyWorkMinutes
     * - 4+ batidas terminando em SAÍDA -> expediente encerrado (null)
     */
    fun calculateNextPlan(
        todayPunchesSorted: List<TimePunchEntity>,
        config: ScheduleConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): NextClockInPlan? {
        if (!config.notificationsEnabled) return null
        if (todayPunchesSorted.none { it.punchType == PunchType.ENTRADA }) return null

        val lastPunch = todayPunchesSorted.lastOrNull() ?: return null
        val count = todayPunchesSorted.size
        val dailyTargetMillis = config.dailyWorkMinutes * 60_000L
        val workedSoFarMillis = WorkdayCalculator.calculateWorkedMillis(
            dayPunchesSorted = todayPunchesSorted,
            ongoingNowMillis = null
        )
        val remainingWorkMillis = (dailyTargetMillis - workedSoFarMillis).coerceAtLeast(0L)

        val (offsetMillis, expectedType, description) = when {
            count == 1 && lastPunch.punchType == PunchType.ENTRADA -> {
                val firstShiftMillis = config.firstShiftMinutes * 60_000L
                if (firstShiftMillis >= dailyTargetMillis) {
                    Triple(
                        dailyTargetMillis,
                        PunchType.SAIDA,
                        "Hora de registrar a Saída (Fim do expediente)"
                    )
                } else {
                    Triple(
                        firstShiftMillis,
                        PunchType.SAIDA,
                        "Hora de registrar a Saída (Intervalo)"
                    )
                }
            }
            count == 2 && lastPunch.punchType == PunchType.SAIDA -> {
                if (remainingWorkMillis <= 0L) return null
                Triple(
                    config.lunchBreakMinutes * 60_000L,
                    PunchType.ENTRADA,
                    "Hora de registrar a Entrada (Retorno)"
                )
            }
            count >= 4 && lastPunch.punchType == PunchType.SAIDA -> return null
            lastPunch.punchType == PunchType.ENTRADA -> {
                if (remainingWorkMillis <= 0L) return null
                val desc = if (count == 3) {
                    "Hora de registrar a Saída (Fim do expediente)"
                } else {
                    "Hora de registrar a próxima Saída"
                }
                Triple(
                    remainingWorkMillis,
                    PunchType.SAIDA,
                    desc
                )
            }
            else -> {
                if (remainingWorkMillis <= 0L) return null
                Triple(
                    config.lunchBreakMinutes * 60_000L,
                    PunchType.ENTRADA,
                    "Hora de registrar a próxima Entrada"
                )
            }
        }

        val targetTimeMillis = lastPunch.timestampMillis + offsetMillis
        val rawTriggerMillis = targetTimeMillis - config.advanceNotifyMinutes * 60_000L

        if (targetTimeMillis <= nowMillis) {
            return null
        }

        val triggerTimeMillis = maxOf(nowMillis + 5_000L, rawTriggerMillis)
        return NextClockInPlan(
            targetTimeMillis = targetTimeMillis,
            triggerTimeMillis = triggerTimeMillis,
            expectedType = expectedType,
            description = description
        )
    }
}
