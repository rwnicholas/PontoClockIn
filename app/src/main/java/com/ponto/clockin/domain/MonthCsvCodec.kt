package com.ponto.clockin.domain

import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.TimePunchEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

data class CsvParseResult(
    val punches: List<TimePunchEntity>,
    val invalidLineCount: Int
)

object MonthCsvCodec {

    const val HEADER = "date,time,type,note"

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIME_EXPORT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val TIME_PARSE_FORMATTERS: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ofPattern("H:mm"),
        DateTimeFormatter.ofPattern("H:mm:ss")
    )

    /**
     * Exporta as batidas do mês informado no formato CSV padrão (`date,time,type,note`),
     * compatível com `templates/worked-days-template.csv`.
     */
    fun exportMonth(
        month: YearMonth,
        punches: List<TimePunchEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val monthPunches = punches
            .filter { YearMonth.from(it.localDate()) == month }
            .sortedWith(compareBy<TimePunchEntity> { it.dateEpochDay }.thenBy { it.timestampMillis })

        val sb = StringBuilder()
        sb.append(HEADER).append('\n')
        for (punch in monthPunches) {
            val dateStr = punch.localDate().format(DATE_FORMATTER)
            val timeStr = punch.localTime(zoneId).format(TIME_EXPORT_FORMATTER)
            val typeStr = punch.punchType.name
            val noteStr = escapeCsvField(punch.note)
            sb.append(dateStr)
                .append(',')
                .append(timeStr)
                .append(',')
                .append(typeStr)
                .append(',')
                .append(noteStr)
                .append('\n')
        }
        return sb.toString()
    }

    /**
     * Lê um arquivo CSV no formato do template (`date,time,type,note`) e converte em [TimePunchEntity].
     * Ignora linhas vazias, comentários iniciados por `#` e a linha de cabeçalho.
     */
    fun parse(
        csvContent: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CsvParseResult {
        val cleaned = csvContent.removePrefix("\uFEFF")
        val lines = cleaned.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
            .toList()

        if (lines.isEmpty()) {
            return CsvParseResult(emptyList(), 0)
        }

        val punches = mutableListOf<TimePunchEntity>()
        var invalidCount = 0

        lines.forEachIndexed { index, rawLine ->
            val fields = parseCsvLine(rawLine)
            if (index == 0 && isHeaderRow(fields)) {
                return@forEachIndexed
            }

            if (fields.size < 3) {
                invalidCount++
                return@forEachIndexed
            }

            val date = parseDate(fields[0].trim())
            val time = parseTime(fields[1].trim())
            val type = parsePunchType(fields[2].trim())
            val note = fields.getOrNull(3)?.trim() ?: ""

            if (date == null || time == null || type == null) {
                invalidCount++
                return@forEachIndexed
            }

            val millis = date.atTime(time)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()

            punches += TimePunchEntity(
                dateEpochDay = date.toEpochDay(),
                timestampMillis = millis,
                type = type.name,
                note = note
            )
        }

        return CsvParseResult(
            punches = punches.sortedWith(compareBy<TimePunchEntity> { it.dateEpochDay }.thenBy { it.timestampMillis }),
            invalidLineCount = invalidCount
        )
    }

    private fun isHeaderRow(fields: List<String>): Boolean {
        if (fields.size < 3) return false
        return fields[0].trim().equals("date", ignoreCase = true) &&
            fields[1].trim().equals("time", ignoreCase = true) &&
            fields[2].trim().equals("type", ignoreCase = true)
    }

    private fun parseDate(raw: String): LocalDate? = try {
        LocalDate.parse(raw, DATE_FORMATTER)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun parseTime(raw: String): LocalTime? {
        for (formatter in TIME_PARSE_FORMATTERS) {
            try {
                return LocalTime.parse(raw, formatter)
            } catch (_: DateTimeParseException) {
                // try next
            }
        }
        return null
    }

    private fun parsePunchType(raw: String): PunchType? = when (raw.uppercase()) {
        "ENTRADA", "IN", "CLOCK_IN", "ENTRY" -> PunchType.ENTRADA
        "SAIDA", "SAÍDA", "OUT", "CLOCK_OUT", "EXIT" -> PunchType.SAIDA
        else -> null
    }

    private fun escapeCsvField(value: String): String {
        val sanitized = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        return if (sanitized.contains(',') || sanitized.contains('"')) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < line.length) {
            val ch = line[i]
            when {
                inQuotes && ch == '"' -> {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                }
                !inQuotes && ch == '"' -> inQuotes = true
                !inQuotes && ch == ',' -> {
                    result += current.toString()
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString()
        return result
    }
}
