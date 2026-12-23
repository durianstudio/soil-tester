package com.soiltester.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.soiltester.data.model.AppNotification
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {
    /** Ignored when a notification with the same dedupeKey already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(n: AppNotification): Long

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC LIMIT 100")
    fun getAllFlow(): Flow<List<AppNotification>>

    @Query("SELECT COUNT(*) FROM notifications WHERE read = 0")
    fun unreadCountFlow(): Flow<Int>

    @Query("UPDATE notifications SET read = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE notifications SET read = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notifications WHERE plotId = :plotId")
    suspend fun deleteForPlot(plotId: Long)

    @Query("DELETE FROM notifications WHERE createdAt < :before")
    suspend fun deleteOlderThan(before: Long)
}
