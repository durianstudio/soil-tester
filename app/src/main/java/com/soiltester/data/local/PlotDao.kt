package com.soiltester.data.local

import androidx.room.*
import com.soiltester.data.model.Plot
import kotlinx.coroutines.flow.Flow

@Dao
interface PlotDao {
    @Insert
    suspend fun insert(plot: Plot): Long

    @Update
    suspend fun update(plot: Plot)

    @Delete
    suspend fun delete(plot: Plot)

    @Query("SELECT * FROM plots ORDER BY name COLLATE NOCASE")
    fun getAllFlow(): Flow<List<Plot>>

    @Query("SELECT * FROM plots")
    suspend fun getAll(): List<Plot>

    @Query("SELECT * FROM plots WHERE id = :id")
    suspend fun getById(id: Long): Plot?

    /** Names are matched ignoring case, like the plot list's sort, so "North bed" and "north bed" clash. */
    @Query("SELECT * FROM plots WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getByName(name: String): Plot?

    @Query("UPDATE plots SET retestDueAt = :dueAt WHERE id = :id")
    suspend fun setRetestDue(id: Long, dueAt: Long?)
}
