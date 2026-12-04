package com.ponto.clockin

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.ScheduleConfig
import com.ponto.clockin.data.TimePunchEntity
import com.ponto.clockin.domain.HoursBankCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HoursBankCalculatorTest {

    private val minuteMs = 60_000L
    private val baseMillis = 1_700_000_000_000L

    @Test
    fun appliesDailyToleranceForExtraAndMissingTime() {
        // Meta 8h (480min), tolerância ±10min
        assertEquals(0L, HoursBankCalculator.calculateDayBalanceMinutes(480 * minuteMs, 480, 10))
        assertEquals(0L, HoursBankCalculator.calculateDayBalanceMinutes(490 * minuteMs, 480, 10))
        assertEquals(0L, HoursBankCalculator.calculateDayBalanceMinutes(470 * minuteMs, 480, 10))
        assertEquals(11L, HoursBankCalculator.calculateDayBalanceMinutes(491 * minuteMs, 480, 10))
        assertEquals(-15L, HoursBankCalculator.calculateDayBalanceMinutes(465 * minuteMs, 480, 10))

        // Tolerância 0: qualquer minuto conta
        assertEquals(1L, HoursBankCalculator.calculateDayBalanceMinutes(481 * minuteMs, 480, 0))
        assertEquals(-1L, HoursBankCalculator.calculateDayBalanceMinutes(479 * minuteMs, 480, 0))
    }

    @Test
    fun calculatesMonthlyBankIgnoringUnloggedDaysAndOtherMonths() {
        val config = ScheduleConfig(
            dailyWorkMinutes = 480,
            dailyToleranceMinutes = 10
        )
        val month = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 10)

        fun dayPunches(date: LocalDate, workedMinutes: Long, idBase: Long): List<TimePunchEntity> {
            val epoch = date.toEpochDay()
            return listOf(
                TimePunchEntity(idBase, epoch, baseMillis, PunchType.ENTRADA.name),
                TimePunchEntity(idBase + 1, epoch, baseMillis + workedMinutes * minuteMs, PunchType.SAIDA.name)
            )
        }

        val punches = buildList {
            // 01/12: 8h 08min -> dentro da tolerância (±10min) -> 0
            addAll(dayPunches(LocalDate.of(2026, 12, 1), 488, 1))
            // 02/12: 8h 30min -> +30min extras
            addAll(dayPunches(LocalDate.of(2026, 12, 2), 510, 10))
            // 03/12: 7h 40min -> -20min a compensar
            addAll(dayPunches(LocalDate.of(2026, 12, 3), 460, 20))
            // 04/12..09/12: dias sem batidas -> NÃO contabilizados
            // 10/12 (hoje): em andamento (1 ENTRADA há 2h) -> não contabilizado no saldo ainda
            add(TimePunchEntity(30, today.toEpochDay(), baseMillis, PunchType.ENTRADA.name))
            // Mês anterior (novembro): ignorado no cálculo de dezembro
            addAll(dayPunches(LocalDate.of(2026, 11, 28), 600, 40))
        }

        val bank = HoursBankCalculator.calculateMonthlyBank(
            month = month,
            allPunches = punches,
            config = config,
            today = today,
            nowMillis = baseMillis + 120 * minuteMs
        )

        assertEquals(month, bank.month)
        assertEquals(3, bank.countedDays) // 01/12, 02/12, 03/12 (hoje em andamento excluído)
        assertEquals(4, bank.entries.size) // 3 fechados + hoje em andamento
        assertTrue(bank.hasInProgressToday)
        assertEquals(30L, bank.extraMinutes)
        assertEquals(20L, bank.missingMinutes)
        assertEquals(10L, bank.netBalanceMinutes)

        val todayEntry = bank.entries.first { it.date == today }
        assertTrue(todayEntry.isInProgress)
        assertEquals(0L, todayEntry.balanceMinutes)

        val tolEntry = bank.entries.first { it.date == LocalDate.of(2026, 12, 1) }
        assertTrue(tolEntry.isWithinTolerance)
        assertFalse(tolEntry.isInProgress)
        assertEquals(0L, tolEntry.balanceMinutes)
    }

    @Test
    fun formatsSignedMinutesProperly() {
        assertEquals("+01h 35min", HoursBankCalculator.formatSignedMinutes(95))
        assertEquals("-00h 15min", HoursBankCalculator.formatSignedMinutes(-15))
        assertEquals("00h 00min", HoursBankCalculator.formatSignedMinutes(0))
    }
}
