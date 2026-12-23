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
        when (val r = sendPlotChanges(token)) {
            is ApiClient.Result.Ok -> Unit
            is ApiClient.Result.Rejected -> return rejected(r)
            is ApiClient.Result.Unreachable -> return Outcome.Offline(r.cause)
        }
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
     * Sends plot renames and deletions made on this phone, oldest first, so a restore doesn't bring
     * back an old name or a deleted plot. Changes the server can't take yet stay queued.
     */
    private suspend fun sendPlotChanges(token: String): ApiClient.Result<Unit> {
        var queue = prefs.pendingPlotChanges
        while (queue.isNotEmpty()) {
            val c = queue.first()
            val r = if (c.renameTo != null) ApiClient.renamePlot(token, c.name, c.renameTo) else ApiClient.deletePlot(token, c.name)
            when (r) {
                is ApiClient.Result.Ok -> {
                    queue = queue.drop(1)
                    prefs.pendingPlotChanges = queue
                }
                // Keep the rest for next time; readings still upload in the meantime.
                is ApiClient.Result.Rejected -> return if (r.status == 401) r else ApiClient.Result.Ok(Unit)
                is ApiClient.Result.Unreachable -> return r
            }
        }
        return ApiClient.Result.Ok(Unit)
    }

    /**
     * Fetches readings uploaded or changed since the last download, page by page, and saves the ones
     * this phone doesn't have. Plots are recreated from the readings' plot names and crops when missing.
     * A reading the phone already has but under another plot name was moved on another phone
     * (a renamed plot), so it moves here too. Returns how many readings were added.
     */
    private suspend fun download(token: String): ApiClient.Result<Int> {
        val since = prefs.lastDownloadAt
        // Readings already here (including this phone's own uploads, which come back too), by their values:
        // the plot name can change, so it isn't part of a reading's identity.
        val have = readings.getAll().associateByTo(HashMap()) { key(it) }
        val byName = plots.getAll().associateByTo(HashMap()) { it.name.lowercase() }
        val byId = byName.values.associateByTo(HashMap()) { it.id }
        val created = HashMap<String, Plot>() // made by this download; they take the newest reading's crop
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
            val rows = ArrayList<SoilReading>()
            for (remote in page.readings) {
                var incoming = SoilReading(
                    timestamp = remote.timestamp,
                    moisture = remote.moisture, temperature = remote.temperature, ec = remote.ec, ph = remote.ph,
                    nitrogen = remote.nitrogen, phosphorus = remote.phosphorus, potassium = remote.potassium,
                    latitude = remote.latitude, longitude = remote.longitude,
                    label = remote.label, deviceName = remote.deviceName,
                    crop = remote.crop,
                    synced = true // it came from the account, so there's nothing to upload
                )
                val local = have[key(incoming)]
                if (local == null) {
                    val plot = remote.label?.let { plotNamed(it, remote, byName, byId, created) }
                    incoming = incoming.copy(plotId = plot?.id, crop = remote.crop ?: plot?.crop)
                    rows += incoming
                    have[key(incoming)] = incoming
                    continue
                }
                // Already here. Under another name, it was moved on another phone (a renamed plot).
                // A first download (new phone, new sign-in) keeps this phone's names: the server's may be stale.
                val name = remote.label ?: continue
                if (since == 0L) continue
                val current = local.plotId?.let { byId[it] }
                if (current?.name == name) continue
                val target = byName[name.lowercase()]
                if (current != null && (target == null || target.id == current.id)) {
                    // The plot itself was renamed: keep its crop, size and reminder.
                    val renamed = current.copy(name = name)
                    plots.update(renamed)
                    readings.relabelPlot(current.id, name)
                    byName.remove(current.name.lowercase()); byName[name.lowercase()] = renamed; byId[current.id] = renamed
                    if (created.remove(current.name.lowercase()) != null) created[name.lowercase()] = renamed
                } else {
                    val to = target ?: plotNamed(name, remote, byName, byId, created)
                    readings.moveToPlot(listOf(local.id), to.id, to.name)
                    have[key(local)] = local.copy(plotId = to.id, label = to.name)
                }
            }
            if (rows.isNotEmpty()) readings.insertAll(rows)
            added += rows.size
            if (page.readings.size < PAGE) break
            offset += page.readings.size
        }
        created.values.forEach { plots.update(it) }
        serverTime?.let { prefs.lastDownloadAt = it }
        return ApiClient.Result.Ok(added)
    }

    /** The plot called [name], made from [remote] if this phone has none. */
    private suspend fun plotNamed(
        name: String, remote: ApiClient.RemoteReading,
        byName: HashMap<String, Plot>, byId: HashMap<Long, Plot>, created: HashMap<String, Plot>
    ): Plot {
        val k = name.lowercase()
        created[k]?.let { p ->
            // Readings come oldest first, so the last one seen sets the crop and place.
            val newer = p.copy(
                crop = remote.crop?.let { Crop.fromId(it).id } ?: p.crop,
                latitude = remote.latitude ?: p.latitude, longitude = remote.longitude ?: p.longitude
            )
            created[k] = newer; byName[k] = newer; byId[p.id] = newer
            return newer
        }
        byName[k]?.let { return it }
        val p = Plot(
            name = name,
            crop = Crop.fromId(remote.crop).id,
            latitude = remote.latitude,
            longitude = remote.longitude,
            createdAt = remote.timestamp
        )
        val saved = p.copy(id = plots.insert(p))
        byName[k] = saved; byId[saved.id] = saved; created[k] = saved
        return saved
    }

    /** A reading's identity: when it was taken and what it measured. */
    private fun key(r: SoilReading) =
        "${r.timestamp}|${r.moisture}|${r.temperature}|${r.ec}|${r.ph}|${r.nitrogen}|${r.phosphorus}|${r.potassium}"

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
