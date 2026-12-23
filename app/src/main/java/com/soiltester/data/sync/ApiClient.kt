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
                put("device_id", deviceId)
            })
        }
        return when (val res = post("/api/readings", arr, token)) {
            is Result.Ok -> Result.Ok(res.value.optInt("inserted", readings.size))
            is Result.Rejected -> res
            is Result.Unreachable -> res
        }
    }

    private suspend fun post(path: String, body: Any, token: String?): Result<JSONObject> = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext Result.Unreachable(L10n.s(R.string.api_not_set_up))
        try {
            val conn = (URL(BuildConfig.API_BASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                token?.let { setRequestProperty("Authorization", "Bearer $it") }
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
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
