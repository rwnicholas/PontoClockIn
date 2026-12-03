package com.ponto.clockin

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.ScheduleConfig
import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.TimePunchEntity
import com.ponto.clockin.domain.NextClockInCalculator
import com.ponto.clockin.domain.WorkdayCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WorkdayAndNextClockInTest {

    private val day = LocalDate.of(2026, 12, 3).toEpochDay()
    private val baseMillis = 1_700_000_000_000L
    private val minuteMs = 60_000L

    @Test
    fun determinesAlternatingEntradaAndSaida() {
        assertEquals(PunchType.ENTRADA, WorkdayCalculator.determineNextPunchType(emptyList()))

        val first = TimePunchEntity(1, day, baseMillis, PunchType.ENTRADA.name)
        assertEquals(PunchType.SAIDA, WorkdayCalculator.determineNextPunchType(listOf(first)))

        val second = TimePunchEntity(2, day, baseMillis + 240 * minuteMs, PunchType.SAIDA.name)
        assertEquals(PunchType.ENTRADA, WorkdayCalculator.determineNextPunchType(listOf(first, second)))
    }

    @Test
    fun calculatesWorkedDurationAcrossMultiplePairs() {
        val punches = listOf(
            TimePunchEntity(1, day, baseMillis, PunchType.ENTRADA.name),
            TimePunchEntity(2, day, baseMillis + 240 * minuteMs, PunchType.SAIDA.name),
            TimePunchEntity(3, day, baseMillis + 300 * minuteMs, PunchType.ENTRADA.name),
            TimePunchEntity(4, day, baseMillis + 540 * minuteMs, PunchType.SAIDA.name)
        )
        assertEquals(480 * minuteMs, WorkdayCalculator.calculateWorkedMillis(punches))
        assertEquals("08h 00min", WorkdayCalculator.formatDuration(480 * minuteMs))
    }

    @Test
    fun schedulesNextClockInOnlyWhenDayHasEntrada() {
        val config = ScheduleConfig(
            firstShiftMinutes = 240,
            lunchBreakMinutes = 60,
            secondShiftMinutes = 240,
            advanceNotifyMinutes = 0,
            notificationsEnabled = true
        )

        // Dia sem batidas: sem notificação
        assertNull(NextClockInCalculator.calculateNextPlan(emptyList(), config, baseMillis))

        // Após 1ª Entrada: agenda Saída (+4h)
        val p1 = TimePunchEntity(1, day, baseMillis, PunchType.ENTRADA.name)
        val plan1 = NextClockInCalculator.calculateNextPlan(listOf(p1), config, baseMillis + 1_000L)
        assertNotNull(plan1)
        assertEquals(PunchType.SAIDA, plan1!!.expectedType)
        assertEquals(baseMillis + 240 * minuteMs, plan1.targetTimeMillis)

        // Após Saída do almoço: agenda Entrada (+1h)
        val p2 = TimePunchEntity(2, day, baseMillis + 240 * minuteMs, PunchType.SAIDA.name)
        val plan2 = NextClockInCalculator.calculateNextPlan(listOf(p1, p2), config, baseMillis + 241 * minuteMs)
        assertNotNull(plan2)
        assertEquals(PunchType.ENTRADA, plan2!!.expectedType)
        assertEquals(baseMillis + 300 * minuteMs, plan2.targetTimeMillis)

        // Após 4 batidas (Saída final): encerra lembretes do dia
        val p3 = TimePunchEntity(3, day, baseMillis + 300 * minuteMs, PunchType.ENTRADA.name)
        val p4 = TimePunchEntity(4, day, baseMillis + 540 * minuteMs, PunchType.SAIDA.name)
        assertNull(NextClockInCalculator.calculateNextPlan(listOf(p1, p2, p3, p4), config, baseMillis + 541 * minuteMs))
    }
}
