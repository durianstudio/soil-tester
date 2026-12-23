package com.soiltester.data.sync

import com.soiltester.R
import com.soiltester.L10n
import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.soiltester.data.UserPreferences
import com.soiltester.data.local.PlotDao
import com.soiltester.data.local.SoilReadingDao
import com.soiltester.data.model.Crop
import com.soiltester.data.model.Plot
import com.soiltester.data.model.SoilReading
import com.soiltester.data.model.AppNotification
import com.soiltester.data.model.NotificationKind
import com.soiltester.data.local.NotificationDao
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps this phone and the signed-in account in step:
 * uploads readings saved on the phone, then downloads readings the account has that the phone
 * doesn't (from another phone, or everything after signing in on a new one).
 * Readings are always saved locally first.
 */
class SyncManager(
    private val context: Context,
    private val readings: SoilReadingDao,
    private val plots: PlotDao,
    private val notifications: NotificationDao,
    private val prefs: UserPreferences
) {
    sealed interface Outcome {
        /** [count] readings uploaded, [restored] downloaded onto this phone. */
        data class Synced(val count: Int, val restored: Int = 0) : Outcome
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
        var done = 0
        for (batch in pending.chunked(200)) {
            when (val r = ApiClient.uploadReadings(token, batch, deviceId)) {
                is ApiClient.Result.Ok -> {
                    readings.markSynced(batch.map { it.id })
                    done += batch.size
                }
                is ApiClient.Result.Unreachable -> return if (done > 0) finish(pending.take(done), 0, afterOffline) else Outcome.Offline(r.cause)
                is ApiClient.Result.Rejected -> return rejected(r)
            }
        }
        val restored = when (val r = download(token)) {
            is ApiClient.Result.Ok -> r.value
            // The upload still counts; the download is tried again next time.
            is ApiClient.Result.Unreachable -> if (done > 0) 0 else return Outcome.Offline(r.cause)
            is ApiClient.Result.Rejected -> return rejected(r)
        }
        if (done == 0 && restored == 0) {
            prefs.lastSyncAt = System.currentTimeMillis()
            return Outcome.NothingToSync
        }
        finish(pending.take(done), restored, afterOffline)
    }

    private fun rejected(r: ApiClient.Result.Rejected): Outcome {
        // An expired or revoked token can't be fixed by retrying; sign out so the app asks again.
        if (r.status == 401) prefs.setAccount(null, null, null)
        return Outcome.Failed(r.message)
    }

    /**
     * Fetches readings uploaded since the last download, page by page, and saves the ones this phone
     * doesn't have. Plots are recreated from the readings' plot names and crops when missing.
     * Returns how many readings were added.
     */
    private suspend fun download(token: String): ApiClient.Result<Int> {
        val since = prefs.lastDownloadAt
        // Readings already here (including this phone's own uploads, which come back too).
        val have = readings.getAll().mapTo(HashSet()) { key(it.timestamp, it.label) }
        val byName = plots.getAll().associateByTo(HashMap()) { it.name }
        var offset = 0
        var serverTime: Long? = null
        var added = 0
        while (true) {
            val page = when (val r = ApiClient.downloadReadings(token, since, offset, PAGE)) {
                is ApiClient.Result.Ok -> r.value
                is ApiClient.Result.Rejected -> return r
                is ApiClient.Result.Unreachable -> return r
            }
            if (serverTime == null) serverTime = page.serverTime
            val fresh = page.readings.filter { have.add(key(it.timestamp, it.label)) }
            val rows = fresh.map { remote ->
                val plot = remote.label?.let { name ->
                    byName[name] ?: Plot(
                        name = name,
                        crop = Crop.fromId(remote.crop).id,
                        latitude = remote.latitude,
                        longitude = remote.longitude,
                        createdAt = remote.timestamp
                    ).let { p -> p.copy(id = plots.insert(p)) }.also { byName[name] = it }
                }
                SoilReading(
                    timestamp = remote.timestamp,
                    moisture = remote.moisture, temperature = remote.temperature, ec = remote.ec, ph = remote.ph,
                    nitrogen = remote.nitrogen, phosphorus = remote.phosphorus, potassium = remote.potassium,
                    latitude = remote.latitude, longitude = remote.longitude,
                    label = remote.label, deviceName = remote.deviceName,
                    crop = remote.crop ?: plot?.crop,
                    plotId = plot?.id,
                    synced = true // it came from the account, so there's nothing to upload
                )
            }
            if (rows.isNotEmpty()) readings.insertAll(rows)
            added += rows.size
            if (page.readings.size < PAGE) break
            offset += page.readings.size
        }
        serverTime?.let { prefs.lastDownloadAt = it }
        return ApiClient.Result.Ok(added)
    }

    private fun key(timestamp: Long, label: String?) = "$timestamp|${label.orEmpty()}"

    private suspend fun finish(synced: List<SoilReading>, restored: Int, afterOffline: Boolean): Outcome {
        prefs.lastSyncAt = System.currentTimeMillis()
        if (afterOffline && synced.isNotEmpty()) {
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
        return Outcome.Synced(synced.size, restored)
    }

    private companion object {
        const val PAGE = 500
    }
}
