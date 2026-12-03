package com.ponto.clockin.domain

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.ScheduleConfig
import com.ponto.clockin.data.PunchType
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
     * Regra principal: só agenda notificação nos dias em que o usuário deu ENTRADA.
     * - Sem ENTRADA no dia -> null (não notifica em folgas/fins de semana)
     * - 1 batida (ENTRADA) -> notifica Saída (Intervalo) após firstShiftMinutes
     * - 2 batidas (ENTRADA, SAÍDA) -> notifica Entrada (Retorno) após lunchBreakMinutes
     * - 3 batidas (ENTRADA, SAÍDA, ENTRADA) -> notifica Saída (Fim do expediente) após secondShiftMinutes
     * - 4+ batidas terminando em SAÍDA -> expediente encerrado (null)
     * - 5+ batidas terminando em ENTRADA -> turno extra, notifica Saída após secondShiftMinutes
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

        val (offsetMinutes, expectedType, description) = when {
            count == 1 && lastPunch.punchType == PunchType.ENTRADA -> Triple(
                config.firstShiftMinutes,
                PunchType.SAIDA,
                "Hora de registrar a Saída (Intervalo)"
            )
            count == 2 && lastPunch.punchType == PunchType.SAIDA -> Triple(
                config.lunchBreakMinutes,
                PunchType.ENTRADA,
                "Hora de registrar a Entrada (Retorno)"
            )
            count == 3 && lastPunch.punchType == PunchType.ENTRADA -> Triple(
                config.secondShiftMinutes,
                PunchType.SAIDA,
                "Hora de registrar a Saída (Fim do expediente)"
            )
            count >= 4 && lastPunch.punchType == PunchType.SAIDA -> return null
            lastPunch.punchType == PunchType.ENTRADA -> Triple(
                config.secondShiftMinutes,
                PunchType.SAIDA,
                "Hora de registrar a próxima Saída"
            )
            else -> Triple(
                config.lunchBreakMinutes,
                PunchType.ENTRADA,
                "Hora de registrar a próxima Entrada"
            )
        }

        val targetTimeMillis = lastPunch.timestampMillis + offsetMinutes * 60_000L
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
