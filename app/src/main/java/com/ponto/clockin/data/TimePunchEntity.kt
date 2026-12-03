package com.ponto.clockin.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Entity(
    tableName = "time_punches",
    indices = [Index(value = ["dateEpochDay", "timestampMillis"])]
)
data class TimePunchEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dateEpochDay: Long,
    val timestampMillis: Long,
    val type: String,
    val note: String = ""
) {
    val punchType: PunchType
        get() = PunchType.fromString(type)

    fun localDate(): LocalDate = LocalDate.ofEpochDay(dateEpochDay)

    fun localTime(zoneId: ZoneId = ZoneId.systemDefault()): LocalTime =
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalTime()
}
