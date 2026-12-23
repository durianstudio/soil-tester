package com.soiltester.ui

import com.soiltester.R
import com.soiltester.L10n
import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.location.Location
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.soiltester.SoilTesterApp
import com.soiltester.data.model.Calibration
import com.soiltester.data.model.Crop
import com.soiltester.data.model.Sensor
import com.soiltester.data.model.Plot
import com.soiltester.data.model.PlotSummary
import com.soiltester.reminders.RetestReminders
import com.soiltester.data.model.SoilReading
import com.soiltester.reading.ProbeCheck
import com.soiltester.reading.ReadingPhase
import com.soiltester.reading.ReadingSession
import com.soiltester.reading.SettleTracker
import com.soiltester.usb.DemoModbusReader
import com.soiltester.usb.ModbusReader
import com.soiltester.usb.UsbPermissionHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as SoilTesterApp).database.soilReadingDao()
    val modbusReader = ModbusReader(application)
    private val demoReader = DemoModbusReader()
    private val permissionHelper = UsbPermissionHelper(application)
    private val fusedLocation = LocationServices.getFusedLocationProviderClient(application)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    val readings = db.getRecentFlow(100)
    /** Every saved reading, newest first (History and Map). */
    val allReadings = db.getAllFlow()
    val totalCount = db.countFlow()
    private val plotDao = (application as SoilTesterApp).database.plotDao()
    private val _plotsReady = MutableStateFlow(false)
    /** True once plots have been read from the database at least once. */
    val plotsReady: StateFlow<Boolean> = _plotsReady.asStateFlow()

    val plots: StateFlow<List<Plot>> = plotDao.getAllFlow()
        .onEach { _plotsReady.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun selectedPlot(): Plot? =
        preferences.selectedPlotId.value?.let { id -> plots.value.firstOrNull { it.id == id } }

    /** Every plot with its readings, for the Plots tab and the plot picker. */
    val plotSummaries: Flow<List<PlotSummary>> = combine(plots, db.getAllWithPlotFlow()) { plots, readings ->
        val byPlot = readings.groupBy { it.plotId }
        plots.map { PlotSummary(it, byPlot[it.id].orEmpty()) }
    }

    private val preferences = (application as SoilTesterApp).preferences

    private val _session = MutableStateFlow<ReadingSession?>(null)
    /** The in-progress (or just-finished, unsaved) reading on the Measure tab. */
    val session: StateFlow<ReadingSession?> = _session.asStateFlow()
    private var sessionJob: Job? = null

    /** Saved readings for the plot of the current session (for trend charts on detail screens). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val plotHistory: Flow<List<SoilReading>> = _session
        .map { it?.plotId }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else db.getByPlotFlow(id) }
    private val probeLock = Mutex()

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                UsbManager.ACTION_USB_DEVICE_DETACHED -> onProbeDetached()
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> if (!_uiState.value.connected) connectDevice()
            }
        }
    }

    // ---- Inbox (15) and sync (14) ----

    private val app = application as SoilTesterApp
    private val notificationDao = app.database.notificationDao()
    val notifications = notificationDao.getAllFlow()
    val unreadNotifications = notificationDao.unreadCountFlow()
    /** Readings not yet backed up to the account, newest first. */
    val unsyncedReadings = db.getUnsyncedFlow()
    val online: StateFlow<Boolean> = app.connectivity.online
    val signedIn: StateFlow<Boolean> = app.preferences.authToken
        .map { it != null && com.soiltester.data.sync.ApiClient.enabled }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _showOffline = MutableStateFlow(false)
    /** Show the Offline screen (14) on Measure: set after saving a reading with no signal. */
    val showOffline: StateFlow<Boolean> = _showOffline.asStateFlow()
    fun dismissOffline() { _showOffline.value = false }

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    // ---- Account (0a / 0b) ----

    val accountName: StateFlow<String?> = app.preferences.accountName
    val accountEmail: StateFlow<String?> = app.preferences.accountEmail

    /** Returns an error message to show, or null once signed in. */
    suspend fun logIn(email: String, password: String, keep: Boolean): String? =
        signIn(com.soiltester.data.sync.ApiClient.login(email, password), keep)

    suspend fun register(name: String, email: String, password: String): String? =
        signIn(com.soiltester.data.sync.ApiClient.register(name, email, password), true)

    private fun signIn(r: com.soiltester.data.sync.ApiClient.Result<com.soiltester.data.sync.ApiClient.Account>, keep: Boolean, message: String? = null): String? =
        when (r) {
            is com.soiltester.data.sync.ApiClient.Result.Ok -> {
                app.preferences.setAccount(r.value.token, r.value.name, r.value.email, persist = keep)
                viewModelScope.launch { _snackbar.emit(message ?: L10n.s(R.string.snack_signed_in, r.value.name.ifBlank { r.value.email })) }
                syncNow(userAsked = false) // Back up everything already on the phone.
                null
            }
            is com.soiltester.data.sync.ApiClient.Result.Rejected -> when {
                // The server answers in English; translate the replies people actually see.
                r.status == 401 && r.message == "Invalid email or password" -> L10n.s(R.string.err_wrong_login)
                r.status == 409 -> L10n.s(R.string.err_email_taken)
                else -> r.message
            }
            is com.soiltester.data.sync.ApiClient.Result.Unreachable -> L10n.s(R.string.err_cant_reach)
        }

    /** Asks the server to email a reset code. Returns an error message, or null once sent. */
    suspend fun requestResetCode(email: String): String? =
        when (val r = com.soiltester.data.sync.ApiClient.forgotPassword(email, L10n.s(R.string.api_lang))) {
            is com.soiltester.data.sync.ApiClient.Result.Ok -> null
            is com.soiltester.data.sync.ApiClient.Result.Rejected -> when (r.status) {
                429 -> L10n.s(R.string.err_too_many_codes)
                502 -> L10n.s(R.string.err_email_failed)
                503 -> L10n.s(R.string.err_reset_unavailable)
                else -> r.message
            }
            is com.soiltester.data.sync.ApiClient.Result.Unreachable -> L10n.s(R.string.err_cant_reach)
        }

    /** Sets a new password with the emailed code and signs in. Returns an error message, or null on success. */
    suspend fun resetPassword(email: String, code: String, password: String): String? {
        val r = com.soiltester.data.sync.ApiClient.resetPassword(email, code, password)
        // Any 400 here means the code didn't work; the app already checks the password rules.
        if (r is com.soiltester.data.sync.ApiClient.Result.Rejected && r.status == 400) return L10n.s(R.string.err_code_wrong)
        if (r is com.soiltester.data.sync.ApiClient.Result.Rejected && r.status == 429) return L10n.s(R.string.err_too_many_tries)
        return signIn(r, keep = true, message = L10n.s(R.string.snack_password_changed))
    }

    /** Asks the server to email a sign-in link and code. Returns an error message, or null once sent. */
    suspend fun requestSignInLink(email: String): String? =
        when (val r = com.soiltester.data.sync.ApiClient.requestSignInLink(email, L10n.s(R.string.api_lang))) {
            is com.soiltester.data.sync.ApiClient.Result.Ok -> null
            is com.soiltester.data.sync.ApiClient.Result.Rejected -> when (r.status) {
                429 -> L10n.s(R.string.err_too_many_codes)
                502 -> L10n.s(R.string.err_email_failed)
                503 -> L10n.s(R.string.err_link_unavailable)
                else -> r.message
            }
            is com.soiltester.data.sync.ApiClient.Result.Unreachable -> L10n.s(R.string.err_cant_reach)
        }

    /** Signs in from the emailed link ([token]) or its code. Returns an error message, or null on success. */
    suspend fun signInWithEmail(token: String? = null, email: String = "", code: String = ""): String? {
        val r = if (token != null) com.soiltester.data.sync.ApiClient.signInWithLink(token)
            else com.soiltester.data.sync.ApiClient.signInWithCode(email, code)
        if (r is com.soiltester.data.sync.ApiClient.Result.Rejected && r.status == 400) return L10n.s(R.string.err_link_wrong)
        if (r is com.soiltester.data.sync.ApiClient.Result.Rejected && r.status == 429) return L10n.s(R.string.err_too_many_tries)
        return signIn(r, keep = true)
    }

    /**
     * Deletes the account on the server, then signs out. With [alsoLocal], also deletes the readings
     * on this phone. Returns an error message, or null once deleted.
     */
    suspend fun deleteAccount(password: String, alsoLocal: Boolean): String? {
        val token = app.preferences.authToken.value ?: return L10n.s(R.string.err_cant_reach)
        when (val r = com.soiltester.data.sync.ApiClient.deleteAccount(token, password)) {
            is com.soiltester.data.sync.ApiClient.Result.Ok -> {}
            is com.soiltester.data.sync.ApiClient.Result.Rejected -> return when (r.status) {
                403 -> L10n.s(R.string.err_wrong_password)
                429 -> L10n.s(R.string.err_too_many_tries)
                // Already gone (deleted on the website, say): just sign out below.
                401 -> null.also { finishAccountDeletion(alsoLocal) }
                else -> L10n.s(R.string.err_delete_failed, r.status)
            }
            is com.soiltester.data.sync.ApiClient.Result.Unreachable -> return L10n.s(R.string.err_cant_reach)
        }
        finishAccountDeletion(alsoLocal)
        return null
    }

    private suspend fun finishAccountDeletion(alsoLocal: Boolean) {
        app.preferences.setAccount(null, null, null)
        if (alsoLocal) db.deleteAll()
        _snackbar.emit(L10n.s(if (alsoLocal) R.string.snack_account_deleted_local else R.string.snack_account_deleted))
    }

    fun logOut() {
        app.preferences.setAccount(null, null, null)
        viewModelScope.launch { _snackbar.emit(L10n.s(R.string.snack_logged_out)) }
    }

    fun markNotificationRead(id: Long) = viewModelScope.launch { notificationDao.markRead(id) }
    fun markAllNotificationsRead() = viewModelScope.launch { notificationDao.markAllRead() }

    /** Re-adds date-based inbox entries (weekly summary, calibration due). */
    fun refreshInbox() = viewModelScope.launch {
        app.inbox.refresh(db.getAll(), plotDao.getAll(), preferences.calibration.value)
    }

    fun syncNow(userAsked: Boolean = true, afterOffline: Boolean = false) = viewModelScope.launch {
        if (_syncing.value) return@launch
        _syncing.value = true
        val outcome = try { app.sync.sync(afterOffline) } finally { _syncing.value = false }
        val restored = (outcome as? com.soiltester.data.sync.SyncManager.Outcome.Synced)?.restored ?: 0
        // Readings arriving on the phone are worth mentioning even when the sync ran by itself.
        if (!userAsked) {
            if (restored > 0) _snackbar.emit(L10n.p(R.plurals.snack_restored_account, restored, restored))
            return@launch
        }
        _snackbar.emit(
            when (outcome) {
                is com.soiltester.data.sync.SyncManager.Outcome.Synced ->
                    if (outcome.restored > 0) L10n.p(R.plurals.snack_restored_account, outcome.restored, outcome.restored)
                    else L10n.p(R.plurals.snack_synced, outcome.count)
                com.soiltester.data.sync.SyncManager.Outcome.NothingToSync -> L10n.s(R.string.snack_all_synced)
                com.soiltester.data.sync.SyncManager.Outcome.NotSignedIn -> L10n.s(R.string.snack_sign_in_to_back_up)
                is com.soiltester.data.sync.SyncManager.Outcome.Offline -> L10n.s(R.string.snack_still_offline)
                is com.soiltester.data.sync.SyncManager.Outcome.Failed -> L10n.s(R.string.snack_sync_failed, outcome.message)
            }
        )
    }

    init {
        // On opening the app, pick up anything uploaded from another phone on the same account.
        if (signedIn.value && online.value) syncNow(userAsked = false)
        // When the signal comes back, back up whatever was saved while offline.
        viewModelScope.launch {
            var wasOnline = online.value
            online.collect { now ->
                if (now && !wasOnline && signedIn.value) syncNow(userAsked = false, afterOffline = true)
                wasOnline = now
            }
        }
        refreshInbox()
        // Earlier builds stored the chosen plot by name; map it onto the migrated plot row.
        preferences.takeLegacySelectedPlotName()?.let { name ->
            viewModelScope.launch { plotDao.getByName(name)?.let { preferences.setSelectedPlotId(it.id) } }
        }
        ContextCompat.registerReceiver(
            application,
            usbReceiver,
            IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private var pollingJob: Job? = null
    private var usingDemo = false

    val isEmulator: Boolean = Build.FINGERPRINT.contains("generic")
            || Build.FINGERPRINT.contains("emulator")
            || Build.MODEL.contains("Emulator")
            || Build.MODEL.contains("Android SDK built for x86")
            || Build.MANUFACTURER.contains("Genymotion")
            || Build.PRODUCT.contains("sdk")
            || Build.HARDWARE.contains("goldfish")
            || Build.HARDWARE.contains("ranchu")

    data class UiState(
        val connected: Boolean = false,
        val deviceName: String? = null,
        val liveReading: SoilReading? = null,
        val error: String? = null,
        val isPolling: Boolean = false,
        val lastLocation: Location? = null,
        val demoMode: Boolean = false
    )

    fun connectDevice(onConnected: () -> Unit = {}) {
        if (_uiState.value.connected) {
            onConnected()
            return
        }
        val driver = modbusReader.findDevice()

        if (driver == null) {
            if (isEmulator) {
                connectDemo()
                onConnected()
            } else {
                _uiState.update { it.copy(error = L10n.s(R.string.err_no_sensor)) }
            }
            return
        }

        permissionHelper.requestPermission(driver.device) { granted ->
            if (granted) {
                val state = modbusReader.connect(driver)
                _uiState.update {
                    it.copy(
                        connected = state.connected,
                        deviceName = state.deviceName,
                        error = state.error,
                        demoMode = false
                    )
                }
                usingDemo = false
                if (state.connected) {
                    startPolling()
                    onConnected()
                }
            } else {
                _uiState.update { it.copy(error = L10n.s(R.string.err_usb_denied)) }
            }
        }
    }

    fun connectDemo() {
        val state = demoReader.connect()
        usingDemo = true
        _uiState.update {
            it.copy(
                connected = state.connected,
                deviceName = state.deviceName,
                error = null,
                demoMode = true
            )
        }
        startPolling()
    }

    fun disconnect() {
        pollingJob?.cancel()
        sessionJob?.cancel()
        if (usingDemo) demoReader.disconnect() else modbusReader.disconnect()
        _uiState.update { it.copy(connected = false, isPolling = false, liveReading = null, demoMode = false) }
        usingDemo = false
    }

    /** One probe read. Serialized so background polling and a reading session never share the port. */
    private suspend fun readProbe(): SoilReading? = readProbeRaw()?.let { preferences.calibration.value.apply(it) }

    /** Uncorrected probe values, for calibrating. */
    private suspend fun readProbeRaw(): SoilReading? = probeLock.withLock {
        val loc = _uiState.value.lastLocation
        if (usingDemo) demoReader.readSoil(loc?.latitude, loc?.longitude)
        else modbusReader.readSoil(loc?.latitude, loc?.longitude)
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            _uiState.update { it.copy(isPolling = true) }
            while (true) {
                val reading = readProbe()
                if (reading != null) {
                    _uiState.update { it.copy(liveReading = reading, error = null) }
                }
                delay(2000)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun updateLocation() {
        viewModelScope.launch {
            try {
                val loc: Location? = fusedLocation.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    CancellationTokenSource().token
                ).await() as? Location
                if (loc != null) {
                    _uiState.update { it.copy(lastLocation = loc) }
                }
            } catch (_: Exception) {}
        }
    }

    suspend fun getAllReadings(): List<SoilReading> = db.getAll()

    fun showSnackbar(message: String) {
        _snackbar.tryEmit(message)
    }

    fun deleteReading(reading: SoilReading) {
        viewModelScope.launch {
            db.delete(reading)
            _snackbar.emit(L10n.s(R.string.snack_reading_deleted))
        }
    }

    suspend fun importReadings(readings: List<SoilReading>): Int {
        val cleaned = readings.map { it.copy(id = 0) }
        db.insertAll(cleaned)
        return cleaned.size
    }

    fun deleteAllReadings() {
        viewModelScope.launch {
            db.deleteAll()
            _snackbar.emit(L10n.s(R.string.snack_all_deleted))
        }
    }

    // ---- Reading flow ----------------------------------------------------------------

    fun setMeasuringIn(plotId: Long?) {
        preferences.setSelectedPlotId(plotId)
    }

    /** Creates a plot, makes it the one being measured, and returns its id. */
    suspend fun addPlot(plot: Plot): Long {
        val id = plotDao.insert(plot.copy(name = plot.name.trim()))
        preferences.setSelectedPlotId(id)
        _snackbar.emit(L10n.s(R.string.snack_plot_added, plot.name.trim()))
        return id
    }

    /**
     * Saves changes to a plot. A new name is copied onto its readings, which carry it into reports,
     * the CSV and the account. A new crop applies to how the plot is scored from now on; each saved
     * reading keeps the crop it was judged against.
     */
    suspend fun updatePlot(old: Plot, edited: Plot) {
        val plot = edited.copy(id = old.id, name = edited.name.trim(), createdAt = old.createdAt, retestDueAt = old.retestDueAt)
        plotDao.update(plot)
        if (plot.name != old.name) {
            db.relabelPlot(plot.id, plot.name)
            queuePlotChange(com.soiltester.data.PlotChange(old.name, plot.name))
        }
        // The reminder's notification names the plot.
        plot.retestDueAt?.let { RetestReminders.schedule(getApplication(), plot, it) }
        _snackbar.emit(L10n.s(R.string.snack_plot_saved, plot.name))
    }

    /** Deletes a plot with its readings, reminder and inbox messages, here and (when signed in) on the account. */
    suspend fun deletePlot(plot: Plot) {
        RetestReminders.cancel(getApplication(), plot.id)
        db.deleteForPlot(plot.id)
        notificationDao.deleteForPlot(plot.id)
        plotDao.delete(plot)
        if (preferences.selectedPlotId.value == plot.id) preferences.setSelectedPlotId(null)
        queuePlotChange(com.soiltester.data.PlotChange(plot.name, null))
        _snackbar.emit(L10n.s(R.string.snack_plot_deleted, plot.name))
    }

    suspend fun countReadings(plot: Plot): Int = db.countForPlot(plot.id)

    /** Only an account needs to hear about it; sends it now when there's a signal. */
    private fun queuePlotChange(change: com.soiltester.data.PlotChange) {
        if (preferences.authToken.value == null) return
        preferences.pendingPlotChanges = preferences.pendingPlotChanges + change
        if (online.value) syncNow(userAsked = false)
    }

    fun skipPlotSetup() = preferences.setSkippedPlotSetup(true)

    fun setRetestReminder(plot: Plot, days: Int) {
        val due = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, days)
            set(java.util.Calendar.HOUR_OF_DAY, 8); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        viewModelScope.launch {
            plotDao.setRetestDue(plot.id, due)
            RetestReminders.schedule(getApplication(), plot, due)
            val date = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date(due))
            _snackbar.emit(L10n.s(R.string.snack_remind_on, plot.name, date))
        }
    }

    fun cancelRetestReminder(plot: Plot) {
        viewModelScope.launch {
            plotDao.setRetestDue(plot.id, null)
            RetestReminders.cancel(getApplication(), plot.id)
            _snackbar.emit(L10n.s(R.string.snack_reminder_cancelled))
        }
    }

    /** Starts a fresh reading for the selected plot. Stops background polling so only one reader talks to the probe. */
    fun startReading() {
        if (!_uiState.value.connected) return
        sessionJob?.cancel()
        pollingJob?.cancel()
        _uiState.update { it.copy(isPolling = false) }
        if (usingDemo) demoReader.jitterScale = 0.1f

        val plot = selectedPlot()
        _session.value = ReadingSession(plot = plot?.name, crop = plot?.cropInfo ?: Crop.GENERAL, plotId = plot?.id)

        val tracker = SettleTracker()
        sessionJob = viewModelScope.launch {
            var failures = 0
            while (isActive) {
                val reading = readProbe()
                if (reading == null) {
                    if (++failures >= 3) {
                        pauseReading()
                        return@launch
                    }
                } else {
                    failures = 0
                    tracker.add(reading)
                    _session.update {
                        it?.copy(progress = tracker.progress(), sensors = tracker.states())
                    }
                    if (tracker.allSettled || tracker.timedOut) {
                        finishReading(tracker, reading)
                        return@launch
                    }
                }
                delay(800)
            }
        }
    }

    private fun finishReading(tracker: SettleTracker, last: SoilReading) {
        val unsettled = tracker.unsettled()
        val result = tracker.result(last)
        val issues = ProbeCheck.issues(result, unsettled)
        _session.update {
            it?.copy(
                phase = if (issues.isEmpty()) ReadingPhase.DONE else ReadingPhase.CHECK_PROBE,
                progress = 1f,
                sensors = tracker.states(),
                result = result,
                issues = issues
            )
        }
        endSessionSampling()
    }

    private fun pauseReading() {
        sessionJob?.cancel()
        _session.update { s ->
            if (s?.phase == ReadingPhase.READING) s.copy(phase = ReadingPhase.PAUSED) else s
        }
    }

    private fun onProbeDetached() {
        if (usingDemo) return
        // The probe may not be the only USB device; only react if ours is gone.
        if (modbusReader.findDevice() != null) return
        pauseReading()
        modbusReader.disconnect()
        pollingJob?.cancel()
        _uiState.update { it.copy(connected = false, isPolling = false, liveReading = null, deviceName = null) }
    }

    /** "It's plugged in, start again": reconnect if needed, then read from scratch. */
    fun restartReading() {
        connectDevice(onConnected = { startReading() })
    }

    fun cancelReading() {
        sessionJob?.cancel()
        _session.value = null
        endSessionSampling()
    }

    fun showResults(show: Boolean) {
        _session.update { it?.copy(showingResults = show) }
    }

    fun saveSession() {
        val s = _session.value ?: return
        val result = s.result ?: return
        if (s.saved || s.phase != ReadingPhase.DONE) return
        _session.value = s.copy(saved = true)
        viewModelScope.launch {
            val id = db.insert(
                result.copy(
                    label = s.plot,
                    plotId = s.plotId,
                    crop = s.crop.id,
                    deviceName = _uiState.value.deviceName
                )
            )
            app.inbox.needsCare(s.plot, s.plotId, com.soiltester.data.model.SoilScore.evaluate(result, s.crop), id)
            _session.value = null
            when {
                !signedIn.value -> _snackbar.emit(L10n.s(R.string.snack_saved_to, s.plot ?: L10n.s(R.string.snack_history)))
                online.value -> {
                    _snackbar.emit(L10n.s(R.string.snack_saved_to, s.plot ?: L10n.s(R.string.snack_history)))
                    syncNow(userAsked = false)
                }
                else -> _showOffline.value = true // Saved on the phone; Offline screen explains.
            }
        }
    }

    // ---- Calibration (screen 12) ----

    val calibration: StateFlow<Calibration> get() = preferences.calibration

    /** Latest raw value of the sensor being calibrated; steady once the last 3 samples agree. */
    data class CalibrationSample(val value: Float, val steady: Boolean)

    private val _calibrationSample = MutableStateFlow<CalibrationSample?>(null)
    val calibrationSample: StateFlow<CalibrationSample?> = _calibrationSample.asStateFlow()
    private var calibrationJob: Job? = null

    /**
     * Samples [sensor] until [stopCalibrationSampling]. [solution] is the value of the solution the
     * probe is in; only the demo probe uses it, to pretend it's sitting in that solution.
     */
    fun startCalibrationSampling(sensor: Sensor, solution: Float) {
        calibrationJob?.cancel()
        pollingJob?.cancel()
        _uiState.update { it.copy(isPolling = false) }
        _calibrationSample.value = null
        if (usingDemo) demoReader.solution = if (sensor == Sensor.PH) solution to null else null to solution.toInt()
        calibrationJob = viewModelScope.launch {
            val window = ArrayDeque<Float>()
            while (isActive) {
                val r = readProbeRaw()
                if (r == null) {
                    window.clear()
                    _calibrationSample.value = null
                } else {
                    window.addLast(sensor.of(r))
                    if (window.size > SettleTracker.WINDOW) window.removeFirst()
                    val steady = window.size == SettleTracker.WINDOW && window.max() - window.min() <= sensor.tolerance
                    _calibrationSample.value = CalibrationSample(
                        if (steady) window.average().toFloat() else window.last(), steady
                    )
                }
                delay(800)
            }
        }
    }

    fun stopCalibrationSampling() {
        calibrationJob?.cancel()
        calibrationJob = null
        _calibrationSample.value = null
        demoReader.solution = null
        if (_session.value == null) endSessionSampling()
    }

    fun savePhCalibration(at7: Float, at4: Float) {
        preferences.setCalibration(
            preferences.calibration.value.copy(phAt7 = at7, phAt4 = at4, phCalibratedAt = System.currentTimeMillis())
        )
        viewModelScope.launch { _snackbar.emit(L10n.s(R.string.snack_ph_calibrated)) }
    }

    fun saveEcCalibration(measured: Int) {
        preferences.setCalibration(
            preferences.calibration.value.copy(
                ecFactor = Calibration.EC_STANDARD.toFloat() / measured,
                ecCalibratedAt = System.currentTimeMillis()
            )
        )
        viewModelScope.launch { _snackbar.emit(L10n.s(R.string.snack_ec_calibrated)) }
    }

    fun clearCalibration(sensor: Sensor) {
        val c = preferences.calibration.value
        preferences.setCalibration(
            if (sensor == Sensor.PH) c.copy(phAt7 = null, phAt4 = null, phCalibratedAt = null)
            else c.copy(ecFactor = null, ecCalibratedAt = null)
        )
        viewModelScope.launch { _snackbar.emit(L10n.s(if (sensor == Sensor.PH) R.string.snack_factory_ph else R.string.snack_factory_ec)) }
    }

    /** Turning reminders off also cancels every one already set. */
    fun setRetestReminders(on: Boolean) {
        preferences.setRetestReminders(on)
        if (on) return
        viewModelScope.launch {
            plotDao.getAll().filter { it.retestDueAt != null }.forEach {
                RetestReminders.cancel(getApplication(), it.id)
                plotDao.setRetestDue(it.id, null)
            }
        }
    }

    private fun endSessionSampling() {
        if (usingDemo) demoReader.jitterScale = 1f
        if (_uiState.value.connected && pollingJob?.isActive != true) startPolling()
    }

    override fun onCleared() {
        try { getApplication<Application>().unregisterReceiver(usbReceiver) } catch (_: IllegalArgumentException) {}
        disconnect()
        super.onCleared()
    }
}
