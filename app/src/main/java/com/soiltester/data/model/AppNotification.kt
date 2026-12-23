package com.soiltester.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** What a notification is about; decides its icon and where tapping it goes. */
enum class NotificationKind(val id: String) {
    RETEST("retest"),
    NEEDS_CARE("needs_care"),
    SYNCED("synced"),
    WEEKLY("weekly"),
    CALIBRATION("calibration");

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: WEEKLY
    }
}

/** An entry in the in-app inbox (screen 15). */
@Entity(tableName = "notifications", indices = [Index(value = ["dedupeKey"], unique = true)])
data class AppNotification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val title: String,
    val body: String,
    val createdAt: Long = System.currentTimeMillis(),
    val read: Boolean = false,
    val plotId: Long? = null,
    /** Stops the same notice being added twice, e.g. "weekly-2026-12-21". Null for one-offs. */
    val dedupeKey: String? = null
) {
    val kindInfo: NotificationKind get() = NotificationKind.fromId(kind)
}
