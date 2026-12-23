package com.soiltester.data.sync

import com.soiltester.R
import com.soiltester.L10n
import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.soiltester.data.UserPreferences
import com.soiltester.data.local.SoilReadingDao
import com.soiltester.data.model.AppNotification
import com.soiltester.data.model.NotificationKind
import com.soiltester.data.local.NotificationDao
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Uploads readings saved on this phone to the signed-in account.
 * Readings are always saved locally first; this only backs them up.
 */
class SyncManager(
    private val context: Context,
    private val readings: SoilReadingDao,
    private val notifications: NotificationDao,
    private val prefs: UserPreferences
) {
    sealed interface Outcome {
        data class Synced(val count: Int) : Outcome
        data object NothingToSync : Outcome
        data object NotSignedIn : Outcome
        data class Offline(val reason: String) : Outcome
        data class Failed(val message: String) : Outcome
    }

    private val lock = Mutex()

    @SuppressLint("HardwareIds")
    private val deviceId: String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    /** [afterOffline]: the sync was triggered by the signal coming back, so say so in the inbox. */
    suspend fun sync(afterOffline: Boolean = false): Outcome = lock.withLock {
        val token = prefs.authToken.value ?: return Outcome.NotSignedIn
        val pending = readings.getUnsynced()
        if (pending.isEmpty()) return Outcome.NothingToSync
        var done = 0
        for (batch in pending.chunked(200)) {
            when (val r = ApiClient.uploadReadings(token, batch, deviceId)) {
                is ApiClient.Result.Ok -> {
                    readings.markSynced(batch.map { it.id })
                    done += batch.size
                }
                is ApiClient.Result.Unreachable -> return if (done > 0) finish(pending.take(done), afterOffline) else Outcome.Offline(r.cause)
                is ApiClient.Result.Rejected -> {
                    // An expired or revoked token can't be fixed by retrying; sign out so the app asks again.
                    if (r.status == 401) prefs.setAccount(null, null, null)
                    return Outcome.Failed(r.message)
                }
            }
        }
        finish(pending, afterOffline)
    }

    private suspend fun finish(synced: List<com.soiltester.data.model.SoilReading>, afterOffline: Boolean): Outcome {
        prefs.lastSyncAt = System.currentTimeMillis()
        if (afterOffline) {
            val names = synced.mapNotNull { it.label }.distinct()
            val body = when {
                names.isEmpty() -> L10n.s(R.string.sync_body_none)
                names.size == 1 -> L10n.s(R.string.sync_body_one, names[0])
                names.size == 2 -> L10n.s(R.string.sync_body_two, names[0], names[1])
                else -> L10n.s(R.string.sync_body_more, names[0], names[1], names.size - 2)
            }
            notifications.insert(
                AppNotification(
                    kind = NotificationKind.SYNCED.id,
                    title = L10n.p(R.plurals.sync_title, synced.size),
                    body = body
                )
            )
        }
        return Outcome.Synced(synced.size)
    }
}
