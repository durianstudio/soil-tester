package com.soiltester.data.sync

import com.soiltester.R
import com.soiltester.L10n
import com.soiltester.BuildConfig
import com.soiltester.data.model.SoilReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Talks to web/api. Plain HttpURLConnection so the app needs no networking library. */
object ApiClient {

    val enabled: Boolean get() = BuildConfig.API_BASE_URL.isNotBlank()

    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        /** The server answered with an error (bad password, expired token, …). */
        data class Rejected(val status: Int, val message: String) : Result<Nothing>
        /** Couldn't reach the server: no signal, server down, or syncing is off in this build. */
        data class Unreachable(val cause: String) : Result<Nothing>
    }

    data class Account(val token: String, val name: String, val email: String)

    suspend fun login(email: String, password: String): Result<Account> =
        account(post("/api/auth/login", JSONObject().put("email", email).put("password", password), null))

    suspend fun register(name: String, email: String, password: String): Result<Account> =
        account(post("/api/auth/register", JSONObject().put("name", name).put("email", email).put("password", password), null))

    /** Emails a 6-digit reset code. The server answers OK whether or not the account exists. */
    suspend fun forgotPassword(email: String, lang: String): Result<Unit> =
        when (val r = post("/api/auth/forgot", JSONObject().put("email", email).put("lang", lang), null)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Rejected -> r
            is Result.Unreachable -> r
        }

    /** Sets a new password with the emailed code; signs in on success. */
    suspend fun resetPassword(email: String, code: String, password: String): Result<Account> =
        account(post("/api/auth/reset", JSONObject().put("email", email).put("code", code).put("password", password), null))

    /** Emails a sign-in link and code. The server answers OK whether or not the account exists. */
    suspend fun requestSignInLink(email: String, lang: String): Result<Unit> =
        when (val r = post("/api/auth/link", JSONObject().put("email", email).put("lang", lang), null)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Rejected -> r
            is Result.Unreachable -> r
        }

    /** Signs in with the token from the emailed link. */
    suspend fun signInWithLink(token: String): Result<Account> =
        account(post("/api/auth/link/verify", JSONObject().put("token", token), null))

    /** Signs in with the 6-digit code from the same email. */
    suspend fun signInWithCode(email: String, code: String): Result<Account> =
        account(post("/api/auth/link/verify", JSONObject().put("email", email).put("code", code), null))

    private fun account(r: Result<JSONObject>): Result<Account> = when (r) {
        is Result.Ok -> {
            val user = r.value.getJSONObject("user")
            Result.Ok(Account(r.value.getString("token"), user.optString("name"), user.optString("email")))
        }
        is Result.Rejected -> r
        is Result.Unreachable -> r
    }

    /** Deletes the signed-in account and everything stored under it on the server. */
    suspend fun deleteAccount(token: String, password: String): Result<Unit> =
        when (val r = post("/api/auth/account/delete", JSONObject().put("password", password), token)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Rejected -> r
            is Result.Unreachable -> r
        }

    /** Uploads readings; the server stores them under the token's account. */
    suspend fun uploadReadings(token: String, readings: List<SoilReading>, deviceId: String): Result<Int> {
        val arr = JSONArray()
        readings.forEach { r ->
            arr.put(JSONObject().apply {
                put("timestamp", r.timestamp)
                put("moisture", r.moisture.toDouble())
                put("temperature", r.temperature.toDouble())
                put("ec", r.ec)
                put("ph", r.ph.toDouble())
                put("nitrogen", r.nitrogen)
                put("phosphorus", r.phosphorus)
                put("potassium", r.potassium)
                r.latitude?.let { put("latitude", it) }
                r.longitude?.let { put("longitude", it) }
                r.label?.let { put("label", it) }
                r.deviceName?.let { put("device_name", it) }
                r.crop?.let { put("crop", it) }
                put("device_id", deviceId)
            })
        }
        return when (val res = post("/api/readings", arr, token)) {
            is Result.Ok -> Result.Ok(res.value.optInt("inserted", readings.size))
            is Result.Rejected -> res
            is Result.Unreachable -> res
        }
    }

    /** Moves the account's readings from plot [from] to plot [to] (readings know their plot by name). */
    suspend fun renamePlot(token: String, from: String, to: String): Result<Unit> =
        when (val r = post("/api/readings/plot/rename", JSONObject().put("from", from).put("to", to), token)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Rejected -> r
            is Result.Unreachable -> r
        }

    /** Deletes the account's readings for plot [name]. */
    suspend fun deletePlot(token: String, name: String): Result<Unit> =
        when (val r = post("/api/readings/plot/delete", JSONObject().put("name", name), token)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Rejected -> r
            is Result.Unreachable -> r
        }

    /** A reading as stored on the server, for restoring onto this phone. */
    data class RemoteReading(
        val timestamp: Long, val moisture: Float, val temperature: Float, val ec: Int, val ph: Float,
        val nitrogen: Int, val phosphorus: Int, val potassium: Int,
        val latitude: Double?, val longitude: Double?, val label: String?, val deviceName: String?, val crop: String?
    )

    data class Page(val readings: List<RemoteReading>, val serverTime: Long)

    /**
     * Readings uploaded to the account after [since] (server time), oldest first, [offset] into the list.
     * Pass the first page's serverTime as the next [since].
     */
    suspend fun downloadReadings(token: String, since: Long, offset: Int, limit: Int): Result<Page> =
        when (val r = request("GET", "/api/readings/sync?last_sync=$since&offset=$offset&limit=$limit", null, token)) {
            is Result.Ok -> {
                val arr = r.value.optJSONArray("readings") ?: JSONArray()
                fun JSONObject.dbl(k: String) = if (isNull(k) || !has(k)) null else optDouble(k)
                fun JSONObject.str(k: String) = if (isNull(k) || !has(k)) null else optString(k).ifBlank { null }
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    RemoteReading(
                        timestamp = o.getLong("recordedAt"),
                        moisture = o.getDouble("moisture").toFloat(),
                        temperature = o.getDouble("temperature").toFloat(),
                        ec = Math.round(o.getDouble("ec")).toInt(),
                        ph = o.getDouble("ph").toFloat(),
                        nitrogen = Math.round(o.getDouble("nitrogen")).toInt(),
                        phosphorus = Math.round(o.getDouble("phosphorus")).toInt(),
                        potassium = Math.round(o.getDouble("potassium")).toInt(),
                        latitude = o.dbl("latitude"), longitude = o.dbl("longitude"),
                        label = o.str("label"), deviceName = o.str("deviceName"), crop = o.str("crop")
                    )
                }
                Result.Ok(Page(list, r.value.optLong("serverTime", System.currentTimeMillis())))
            }
            is Result.Rejected -> r
            is Result.Unreachable -> r
        }

    private suspend fun post(path: String, body: Any, token: String?): Result<JSONObject> = request("POST", path, body, token)

    private suspend fun request(method: String, path: String, body: Any?, token: String?): Result<JSONObject> = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext Result.Unreachable(L10n.s(R.string.api_not_set_up))
        try {
            val conn = (URL(BuildConfig.API_BASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = body != null
                setRequestProperty("Content-Type", "application/json")
                token?.let { setRequestProperty("Authorization", "Bearer $it") }
            }
            try {
                if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray()) }
                val status = conn.responseCode
                val text = (if (status in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
                if (status in 200..299) Result.Ok(json)
                else Result.Rejected(status, json.optString("error").ifEmpty { L10n.s(R.string.api_error, status) })
            } finally {
                conn.disconnect()
            }
        } catch (e: IOException) {
            Result.Unreachable(L10n.s(R.string.api_no_connection))
        }
    }
}
