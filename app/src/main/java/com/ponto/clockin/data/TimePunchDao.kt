package com.ponto.clockin.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TimePunchDao {

    @Query("SELECT * FROM time_punches WHERE dateEpochDay = :dateEpochDay ORDER BY timestampMillis ASC")
    fun observePunchesForDay(dateEpochDay: Long): Flow<List<TimePunchEntity>>

    @Query("SELECT * FROM time_punches WHERE dateEpochDay = :dateEpochDay ORDER BY timestampMillis ASC")
    suspend fun getPunchesForDay(dateEpochDay: Long): List<TimePunchEntity>

    @Query("SELECT * FROM time_punches ORDER BY dateEpochDay DESC, timestampMillis ASC")
    fun observeAllPunches(): Flow<List<TimePunchEntity>>

    @Query("SELECT * FROM time_punches WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY dateEpochDay ASC, timestampMillis ASC")
    suspend fun getPunchesInRange(startEpochDay: Long, endEpochDay: Long): List<TimePunchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(punch: TimePunchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(punches: List<TimePunchEntity>)

    @Update
    suspend fun update(punch: TimePunchEntity)

    @Delete
    suspend fun delete(punch: TimePunchEntity)
}
