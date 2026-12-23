package com.soiltester.data.local

import androidx.room.*
import com.soiltester.data.model.SoilReading
import kotlinx.coroutines.flow.Flow

@Dao
interface SoilReadingDao {

    @Insert
    suspend fun insert(reading: SoilReading): Long

    @Query("SELECT * FROM soil_readings ORDER BY timestamp DESC")
    fun getAllFlow(): Flow<List<SoilReading>>

    @Query("SELECT * FROM soil_readings ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentFlow(limit: Int): Flow<List<SoilReading>>

    @Query("SELECT * FROM soil_readings WHERE synced = 0 ORDER BY timestamp ASC")
    suspend fun getUnsynced(): List<SoilReading>

    @Query("UPDATE soil_readings SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("SELECT * FROM soil_readings WHERE id = :id")
    suspend fun getById(id: Long): SoilReading?

    @Query("SELECT * FROM soil_readings WHERE plotId = :plotId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestForPlot(plotId: Long): SoilReading?

    @Query("SELECT * FROM soil_readings WHERE plotId = :plotId ORDER BY timestamp ASC")
    fun getByPlotFlow(plotId: Long): Flow<List<SoilReading>>

    /** Every reading that belongs to a plot, newest first (for plot summaries). */
    @Query("SELECT * FROM soil_readings WHERE plotId IS NOT NULL ORDER BY timestamp DESC")
    fun getAllWithPlotFlow(): Flow<List<SoilReading>>

    @Query("SELECT * FROM soil_readings ORDER BY timestamp DESC")
    suspend fun getAll(): List<SoilReading>

    @Delete
    suspend fun delete(reading: SoilReading)

    @Query("SELECT COUNT(*) FROM soil_readings")
    fun countFlow(): Flow<Int>

    @Query("SELECT * FROM soil_readings WHERE synced = 0 ORDER BY timestamp DESC")
    fun getUnsyncedFlow(): Flow<List<SoilReading>>

    @Insert
    suspend fun insertAll(readings: List<SoilReading>)

    @Query("DELETE FROM soil_readings")
    suspend fun deleteAll()

    /** Readings keep their plot's name in [SoilReading.label] (reports, CSV, sync), so a rename updates them too. */
    @Query("UPDATE soil_readings SET label = :name WHERE plotId = :plotId")
    suspend fun relabelPlot(plotId: Long, name: String)

    @Query("UPDATE soil_readings SET label = :name, plotId = :plotId WHERE id IN (:ids)")
    suspend fun moveToPlot(ids: List<Long>, plotId: Long, name: String)

    @Query("DELETE FROM soil_readings WHERE plotId = :plotId")
    suspend fun deleteForPlot(plotId: Long)

    @Query("SELECT COUNT(*) FROM soil_readings WHERE plotId = :plotId")
    suspend fun countForPlot(plotId: Long): Int
}
