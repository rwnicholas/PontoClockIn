package com.ponto.clockin

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.ScheduleConfig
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
            dailyWorkMinutes = 480,
            firstShiftMinutes = 240,
            lunchBreakMinutes = 60,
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

        // Após 2ª Entrada: agenda Saída para completar 8h (restam 4h)
        val p3 = TimePunchEntity(3, day, baseMillis + 300 * minuteMs, PunchType.ENTRADA.name)
        val plan3 = NextClockInCalculator.calculateNextPlan(listOf(p1, p2, p3), config, baseMillis + 301 * minuteMs)
        assertNotNull(plan3)
        assertEquals(PunchType.SAIDA, plan3!!.expectedType)
        assertEquals(baseMillis + 540 * minuteMs, plan3.targetTimeMillis)

        // Após 4 batidas (Saída final): encerra lembretes do dia
        val p4 = TimePunchEntity(4, day, baseMillis + 540 * minuteMs, PunchType.SAIDA.name)
        assertNull(NextClockInCalculator.calculateNextPlan(listOf(p1, p2, p3, p4), config, baseMillis + 541 * minuteMs))
    }

    @Test
    fun adjustsRemainingSecondShiftBasedOnDailyMinimum() {
        val config = ScheduleConfig(
            dailyWorkMinutes = 480,
            firstShiftMinutes = 240,
            lunchBreakMinutes = 60,
            advanceNotifyMinutes = 0,
            notificationsEnabled = true
        )

        // Trabalhou 5h (300min) antes do intervalo -> após retornar, devem faltar apenas 3h (180min)
        val longFirstIn = TimePunchEntity(1, day, baseMillis, PunchType.ENTRADA.name)
        val longFirstOut = TimePunchEntity(2, day, baseMillis + 300 * minuteMs, PunchType.SAIDA.name)
        val longSecondIn = TimePunchEntity(3, day, baseMillis + 360 * minuteMs, PunchType.ENTRADA.name)
        val planAfterLongFirst = NextClockInCalculator.calculateNextPlan(
            listOf(longFirstIn, longFirstOut, longSecondIn),
            config,
            baseMillis + 361 * minuteMs
        )
        assertNotNull(planAfterLongFirst)
        assertEquals(PunchType.SAIDA, planAfterLongFirst!!.expectedType)
        assertEquals(baseMillis + (360 + 180) * minuteMs, planAfterLongFirst.targetTimeMillis)

        // Trabalhou 3h (180min) antes do intervalo -> após retornar, devem faltar 5h (300min)
        val shortFirstIn = TimePunchEntity(1, day, baseMillis, PunchType.ENTRADA.name)
        val shortFirstOut = TimePunchEntity(2, day, baseMillis + 180 * minuteMs, PunchType.SAIDA.name)
        val shortSecondIn = TimePunchEntity(3, day, baseMillis + 240 * minuteMs, PunchType.ENTRADA.name)
        val planAfterShortFirst = NextClockInCalculator.calculateNextPlan(
            listOf(shortFirstIn, shortFirstOut, shortSecondIn),
            config,
            baseMillis + 241 * minuteMs
        )
        assertNotNull(planAfterShortFirst)
        assertEquals(PunchType.SAIDA, planAfterShortFirst!!.expectedType)
        assertEquals(baseMillis + (240 + 300) * minuteMs, planAfterShortFirst.targetTimeMillis)

        // Já cumpriu 8h (480min) direto no 1º turno -> não agenda retorno do intervalo
        val fullStraightOut = TimePunchEntity(2, day, baseMillis + 480 * minuteMs, PunchType.SAIDA.name)
        assertNull(
            NextClockInCalculator.calculateNextPlan(
                listOf(longFirstIn, fullStraightOut),
                config,
                baseMillis + 481 * minuteMs
            )
        )

        // Múltiplas pausas: 3h + 2h = 5h trabalhadas -> na 5ª batida faltam 3h (180min)
        val p1 = TimePunchEntity(1, day, baseMillis, PunchType.ENTRADA.name)
        val p2 = TimePunchEntity(2, day, baseMillis + 180 * minuteMs, PunchType.SAIDA.name)
        val p3 = TimePunchEntity(3, day, baseMillis + 240 * minuteMs, PunchType.ENTRADA.name)
        val p4 = TimePunchEntity(4, day, baseMillis + 360 * minuteMs, PunchType.SAIDA.name)
        val p5 = TimePunchEntity(5, day, baseMillis + 390 * minuteMs, PunchType.ENTRADA.name)
        val planMultiBreak = NextClockInCalculator.calculateNextPlan(
            listOf(p1, p2, p3, p4, p5),
            config,
            baseMillis + 391 * minuteMs
        )
        assertNotNull(planMultiBreak)
        assertEquals(PunchType.SAIDA, planMultiBreak!!.expectedType)
        assertEquals(baseMillis + (390 + 180) * minuteMs, planMultiBreak.targetTimeMillis)
    }
}
