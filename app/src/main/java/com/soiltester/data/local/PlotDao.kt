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

    @Query("SELECT * FROM plots ORDER BY name COLLATE NOCASE")
    fun getAllFlow(): Flow<List<Plot>>

    @Query("SELECT * FROM plots")
    suspend fun getAll(): List<Plot>

    @Query("SELECT * FROM plots WHERE id = :id")
    suspend fun getById(id: Long): Plot?

    @Query("SELECT * FROM plots WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): Plot?

    @Query("UPDATE plots SET retestDueAt = :dueAt WHERE id = :id")
    suspend fun setRetestDue(id: Long, dueAt: Long?)
}
