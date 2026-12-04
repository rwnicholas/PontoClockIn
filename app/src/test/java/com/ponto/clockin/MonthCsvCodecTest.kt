package com.ponto.clockin

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.TimePunchEntity
import com.ponto.clockin.domain.MonthCsvCodec
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset

class MonthCsvCodecTest {

    private val utc = ZoneOffset.UTC

    private fun punch(date: LocalDate, time: LocalTime, type: PunchType, note: String = ""): TimePunchEntity {
        val millis = date.atTime(time).atZone(utc).toInstant().toEpochMilli()
        return TimePunchEntity(
            dateEpochDay = date.toEpochDay(),
            timestampMillis = millis,
            type = type.name,
            note = note
        )
    }

    @Test
    fun exportsMonthAndRoundTripsCleanly() {
        val dec1 = LocalDate.of(2026, 12, 1)
        val nov30 = LocalDate.of(2026, 11, 30)
        val punches = listOf(
            punch(dec1, LocalTime.of(12, 0), PunchType.SAIDA, "Almoço, fora"),
            punch(dec1, LocalTime.of(8, 0), PunchType.ENTRADA, "Turno \"A\""),
            punch(nov30, LocalTime.of(9, 0), PunchType.ENTRADA, "Outro mês")
        )

        val csv = MonthCsvCodec.exportMonth(YearMonth.of(2026, 12), punches, utc)
        val expected = buildString {
            appendLine("date,time,type,note")
            appendLine("2026-12-01,08:00,ENTRADA,\"Turno \"\"A\"\"\"")
            appendLine("2026-12-01,12:00,SAIDA,\"Almoço, fora\"")
        }
        assertEquals(expected, csv)

        val parsed = MonthCsvCodec.parse(csv, utc)
        assertEquals(0, parsed.invalidLineCount)
        assertEquals(2, parsed.punches.size)
        assertEquals(LocalTime.of(8, 0), parsed.punches[0].localTime(utc))
        assertEquals(PunchType.ENTRADA, parsed.punches[0].punchType)
        assertEquals("Turno \"A\"", parsed.punches[0].note)
        assertEquals(LocalTime.of(12, 0), parsed.punches[1].localTime(utc))
        assertEquals(PunchType.SAIDA, parsed.punches[1].punchType)
        assertEquals("Almoço, fora", parsed.punches[1].note)
    }

    @Test
    fun parsesExternalTemplateAliasesBomAndCountsInvalidRows() {
        val rawCsv = "\uFEFF" + listOf(
            "# exported from external app",
            "date,time,type,note",
            "2026-12-05,8:05,IN,Chegada",
            "2026-12-05,12:10:00,SAÍDA,\"Pausa, almoço\"",
            "2026-12-05,13:10,CLOCK_IN,",
            "2026-12-05,17:15,OUT,Fim",
            "bad-date,08:00,ENTRADA,Inválida",
            "2026-12-05,18:00,UNKNOWN,Inválida"
        ).joinToString("\r\n")

        val parsed = MonthCsvCodec.parse(rawCsv, utc)
        assertEquals(2, parsed.invalidLineCount)
        assertEquals(4, parsed.punches.size)
        assertEquals(PunchType.ENTRADA, parsed.punches[0].punchType)
        assertEquals(PunchType.SAIDA, parsed.punches[1].punchType)
        assertEquals("Pausa, almoço", parsed.punches[1].note)
        assertEquals(PunchType.ENTRADA, parsed.punches[2].punchType)
        assertEquals(PunchType.SAIDA, parsed.punches[3].punchType)
    }
}
