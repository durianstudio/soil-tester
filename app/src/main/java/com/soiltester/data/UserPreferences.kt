package com.soiltester.data

import android.content.Context
import android.content.SharedPreferences
import com.soiltester.data.model.Calibration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class UserPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("soil_tester_prefs", Context.MODE_PRIVATE)

    private val _useFahrenheit = MutableStateFlow(prefs.getBoolean(KEY_USE_FAHRENHEIT, false))
    val useFahrenheit: StateFlow<Boolean> = _useFahrenheit.asStateFlow()

    var defaultBatchInterval: Int
        get() = prefs.getInt(KEY_BATCH_INTERVAL, 10)
        set(value) = prefs.edit().putInt(KEY_BATCH_INTERVAL, value).apply()

    var sensorAddress: Int
        get() = prefs.getInt(KEY_SENSOR_ADDRESS, 1)
        set(value) = prefs.edit().putInt(KEY_SENSOR_ADDRESS, value).apply()

    fun setUseFahrenheit(value: Boolean) {
        prefs.edit().putBoolean(KEY_USE_FAHRENHEIT, value).apply()
        _useFahrenheit.value = value
    }

    private val _darkMode = MutableStateFlow(prefs.getString(KEY_DARK_MODE, "system") ?: "system")
    val darkMode: StateFlow<String> = _darkMode.asStateFlow()

    fun setDarkMode(mode: String) {
        prefs.edit().putString(KEY_DARK_MODE, mode).apply()
        _darkMode.value = mode
    }

    var hasSeenOnboarding: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    private val _selectedPlotId = MutableStateFlow(prefs.getLong(KEY_SELECTED_PLOT_ID, -1L).takeIf { it > 0 })
    /** Plot the next reading will be saved to, or null for a reading not tied to a plot. */
    val selectedPlotId: StateFlow<Long?> = _selectedPlotId.asStateFlow()

    fun setSelectedPlotId(id: Long?) {
        prefs.edit().putLong(KEY_SELECTED_PLOT_ID, id ?: -1L).apply()
        _selectedPlotId.value = id
    }

    /** Plot name chosen before plots had ids (app version with the first reading-flow redesign). */
    fun takeLegacySelectedPlotName(): String? {
        val name = prefs.getString(KEY_LEGACY_SELECTED_PLOT, null)
        if (name != null) prefs.edit().remove(KEY_LEGACY_SELECTED_PLOT).remove(KEY_LEGACY_SELECTED_CROP).apply()
        return name
    }

    private val _skippedPlotSetup = MutableStateFlow(prefs.getBoolean(KEY_SKIPPED_PLOT_SETUP, false))
    /** User chose "Skip for now, just take a reading" on the first-run screen. */
    val skippedPlotSetup: StateFlow<Boolean> = _skippedPlotSetup.asStateFlow()

    fun setSkippedPlotSetup(value: Boolean) {
        prefs.edit().putBoolean(KEY_SKIPPED_PLOT_SETUP, value).apply()
        _skippedPlotSetup.value = value
    }

    private val _gardenName = MutableStateFlow(prefs.getString(KEY_GARDEN_NAME, null))
    val gardenName: StateFlow<String?> = _gardenName.asStateFlow()
    private val _gardenPlace = MutableStateFlow(prefs.getString(KEY_GARDEN_PLACE, null))
    val gardenPlace: StateFlow<String?> = _gardenPlace.asStateFlow()

    fun setGarden(name: String?, place: String?) {
        prefs.edit().putString(KEY_GARDEN_NAME, name).putString(KEY_GARDEN_PLACE, place).apply()
        _gardenName.value = name
        _gardenPlace.value = place
    }

    private val _retestReminders = MutableStateFlow(prefs.getBoolean(KEY_RETEST_REMINDERS, true))
    val retestReminders: StateFlow<Boolean> = _retestReminders.asStateFlow()

    fun setRetestReminders(on: Boolean) {
        prefs.edit().putBoolean(KEY_RETEST_REMINDERS, on).apply()
        _retestReminders.value = on
    }

    private val _calibration = MutableStateFlow(loadCalibration())
    val calibration: StateFlow<Calibration> = _calibration.asStateFlow()

    private fun loadCalibration() = Calibration(
        phAt7 = prefs.getFloat(KEY_CAL_PH7, Float.NaN).takeUnless { it.isNaN() },
        phAt4 = prefs.getFloat(KEY_CAL_PH4, Float.NaN).takeUnless { it.isNaN() },
        phCalibratedAt = prefs.getLong(KEY_CAL_PH_AT, -1L).takeIf { it > 0 },
        ecFactor = prefs.getFloat(KEY_CAL_EC, Float.NaN).takeUnless { it.isNaN() },
        ecCalibratedAt = prefs.getLong(KEY_CAL_EC_AT, -1L).takeIf { it > 0 }
    )

    fun setCalibration(c: Calibration) {
        prefs.edit().apply {
            fun putF(k: String, v: Float?) { if (v == null) remove(k) else putFloat(k, v) }
            fun putL(k: String, v: Long?) { if (v == null) remove(k) else putLong(k, v) }
            putF(KEY_CAL_PH7, c.phAt7); putF(KEY_CAL_PH4, c.phAt4); putL(KEY_CAL_PH_AT, c.phCalibratedAt)
            putF(KEY_CAL_EC, c.ecFactor); putL(KEY_CAL_EC_AT, c.ecCalibratedAt)
        }.apply()
        _calibration.value = c
    }

    // ---- Account (web/api). The token is a JWT from /api/auth; null = not signed in. ----

    private val _authToken = MutableStateFlow(prefs.getString(KEY_AUTH_TOKEN, null))
    val authToken: StateFlow<String?> = _authToken.asStateFlow()
    private val _accountName = MutableStateFlow(prefs.getString(KEY_ACCOUNT_NAME, null))
    val accountName: StateFlow<String?> = _accountName.asStateFlow()
    private val _accountEmail = MutableStateFlow(prefs.getString(KEY_ACCOUNT_EMAIL, null))
    val accountEmail: StateFlow<String?> = _accountEmail.asStateFlow()

    /** [persist] false = "Keep me logged in" unticked: signed in until the app is closed. */
    fun setAccount(token: String?, name: String?, email: String?, persist: Boolean = true) {
        // Plot changes waiting for the server belong to the account they were made under.
        if (email != null && !email.equals(prefs.getString(KEY_PLOT_CHANGES_EMAIL, null), ignoreCase = true)) {
            prefs.edit().remove(KEY_PLOT_CHANGES).putString(KEY_PLOT_CHANGES_EMAIL, email).apply()
        }
        // A new sign-in (or sign-out) starts downloads from scratch, so a new phone gets every reading.
        prefs.edit().putString(KEY_AUTH_TOKEN, token.takeIf { persist }).putString(KEY_ACCOUNT_NAME, name)
            .putString(KEY_ACCOUNT_EMAIL, email).putLong(KEY_LAST_DOWNLOAD, 0L).apply()
        _authToken.value = token
        _accountName.value = name
        _accountEmail.value = email
    }

    /**
     * Plot renames and deletions made while signed in that the server hasn't applied yet, oldest first.
     * The server only knows plots by the name stored on each reading, so these replay by name.
     */
    var pendingPlotChanges: List<PlotChange>
        get() = runCatching {
            val arr = org.json.JSONArray(prefs.getString(KEY_PLOT_CHANGES, "[]"))
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PlotChange(o.getString("name"), o.optString("to").ifEmpty { null })
            }
        }.getOrDefault(emptyList())
        set(value) {
            val arr = org.json.JSONArray()
            value.forEach { c -> arr.put(org.json.JSONObject().put("name", c.name).apply { c.renameTo?.let { put("to", it) } }) }
            prefs.edit().putString(KEY_PLOT_CHANGES, arr.toString()).apply()
        }

    /** Server time of the last completed download from the account; 0 = download everything. */
    var lastDownloadAt: Long
        get() = prefs.getLong(KEY_LAST_DOWNLOAD, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_DOWNLOAD, value).apply()

    /** When a sync last succeeded, or 0. */
    var lastSyncAt: Long
        get() = prefs.getLong(KEY_LAST_SYNC, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC, value).apply()

    companion object {
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_ACCOUNT_NAME = "account_name"
        private const val KEY_ACCOUNT_EMAIL = "account_email"
        private const val KEY_LAST_SYNC = "last_sync_at"
        private const val KEY_LAST_DOWNLOAD = "last_download_at"
        private const val KEY_GARDEN_NAME = "garden_name"
        private const val KEY_GARDEN_PLACE = "garden_place"
        private const val KEY_RETEST_REMINDERS = "retest_reminders"
        private const val KEY_CAL_PH7 = "cal_ph7"
        private const val KEY_CAL_PH4 = "cal_ph4"
        private const val KEY_CAL_PH_AT = "cal_ph_at"
        private const val KEY_CAL_EC = "cal_ec_factor"
        private const val KEY_CAL_EC_AT = "cal_ec_at"
        private const val KEY_SELECTED_PLOT_ID = "selected_plot_id"
        private const val KEY_SKIPPED_PLOT_SETUP = "skipped_plot_setup"
        private const val KEY_LEGACY_SELECTED_PLOT = "selected_plot"
        private const val KEY_LEGACY_SELECTED_CROP = "selected_crop"
        private const val KEY_USE_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_BATCH_INTERVAL = "default_batch_interval"
        private const val KEY_SENSOR_ADDRESS = "sensor_address"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_PLOT_CHANGES = "pending_plot_changes"
        private const val KEY_PLOT_CHANGES_EMAIL = "pending_plot_changes_email"
    }
}

/** A plot renamed to [renameTo], or deleted with its readings when [renameTo] is null. */
data class PlotChange(val name: String, val renameTo: String?)
