package com.soiltester

import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Tune
import com.soiltester.ui.components.PulseIcon
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soiltester.data.BackupManager
import com.soiltester.data.CsvExporter
import com.soiltester.data.PdfReportGenerator
import com.soiltester.data.model.SoilReading
import com.soiltester.ui.MainViewModel
import com.soiltester.ui.screens.plots.AddPlotScreen
import com.soiltester.ui.screens.plots.PlotResultsScreen
import com.soiltester.ui.screens.plots.PlotsScreen
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.filled.Place
import com.soiltester.ui.screens.history.HistoryScreen
import com.soiltester.ui.screens.auth.LoginScreen
import com.soiltester.ui.screens.auth.ForgotPasswordScreen
import com.soiltester.ui.screens.auth.ResetPasswordScreen
import com.soiltester.ui.screens.auth.SignInCodeScreen
import com.soiltester.ui.screens.auth.SignInLinkScreen
import com.soiltester.ui.screens.auth.SignUpScreen
import com.soiltester.ui.screens.auth.WelcomeScreen
import com.soiltester.data.sync.ApiClient
import androidx.compose.runtime.saveable.rememberSaveable
import com.soiltester.ui.screens.inbox.NotificationsScreen
import com.soiltester.ui.screens.inbox.OfflineScreen
import com.soiltester.data.model.NotificationKind
import com.soiltester.ui.screens.history.TestEntry
import com.soiltester.ui.screens.map.MapScreen
import com.soiltester.ui.screens.measure.PhDetailScreen
import com.soiltester.ui.screens.measure.ResultsScreen
import com.soiltester.reading.ReadingPhase
import com.soiltester.reading.ReadingSession
import com.soiltester.ui.screens.measure.SamplingGuideScreen
import com.soiltester.ui.screens.settings.CalibrationScreen
import com.soiltester.ui.screens.settings.SettingsScreen
import com.soiltester.ui.screens.settings.DeleteAccountScreen
import com.soiltester.data.model.Sensor
import com.soiltester.ui.screens.measure.MeasureScreen
import com.soiltester.ui.theme.Linang
import com.soiltester.ui.theme.SoilTesterTheme
import kotlinx.coroutines.launch

enum class AuthStep { WELCOME, LOGIN, SIGNUP, FORGOT, RESET, LINK, LINK_CODE }

enum class Tab(
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    Measure(R.string.tab_measure, PulseIcon, PulseIcon),
    History(R.string.tab_history, Icons.Filled.History, Icons.Outlined.History),
    Map(R.string.tab_map, Icons.Filled.Place, Icons.Outlined.Place),
    Plots(R.string.tab_plots, Icons.Filled.Map, Icons.Outlined.Map),
    Settings(R.string.tab_settings, Icons.Filled.Tune, Icons.Outlined.Tune)
}

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(L10n.wrap(newBase))
    }

    private val viewModel: MainViewModel by viewModels()

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) {
            viewModel.updateLocation()
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }


    private val pickBackup = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val readings = BackupManager.parseBackup(this, uri)
            if (readings != null && readings.isNotEmpty()) {
                kotlinx.coroutines.MainScope().launch {
                    val count = viewModel.importReadings(readings)
                    viewModel.showSnackbar(L10n.p(R.plurals.snack_restored, count))
                }
            } else {
                viewModel.showSnackbar(L10n.s(R.string.snack_invalid_backup))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashStart = System.currentTimeMillis()
        installSplashScreen().setKeepOnScreenCondition {
            System.currentTimeMillis() - splashStart < 1500
        }
        super.onCreate(savedInstanceState)
        // Only on a fresh start: after a rotation or language switch the same intent comes back.
        if (savedInstanceState == null) takeSignInLink(intent)
        enableEdgeToEdge()
        requestLocationIfNeeded()
        requestNotificationPermission()

        val preferences = (application as SoilTesterApp).preferences

        setContent {
            val darkMode by preferences.darkMode.collectAsStateWithLifecycle()
            SoilTesterTheme(darkModeSetting = darkMode) {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val readings by viewModel.readings.collectAsStateWithLifecycle(emptyList())
                val totalCount by viewModel.totalCount.collectAsStateWithLifecycle(0)
                val session by viewModel.session.collectAsStateWithLifecycle()
                val plotSummaries by viewModel.plotSummaries.collectAsStateWithLifecycle(emptyList())
                val plotsLoaded by viewModel.plots.collectAsStateWithLifecycle()
                val plotsReady by viewModel.plotsReady.collectAsStateWithLifecycle()
                val plotHistory by viewModel.plotHistory.collectAsStateWithLifecycle(emptyList())
                val selectedPlotId by preferences.selectedPlotId.collectAsStateWithLifecycle()
                val skippedPlotSetup by preferences.skippedPlotSetup.collectAsStateWithLifecycle()
                val useFahrenheit by preferences.useFahrenheit.collectAsStateWithLifecycle()
                val allReadings by viewModel.allReadings.collectAsStateWithLifecycle(emptyList())
                val testEntries = remember(allReadings, plotsLoaded) { TestEntry.build(allReadings, plotsLoaded) }
                val notifications by viewModel.notifications.collectAsStateWithLifecycle(emptyList())
                val unreadNotifications by viewModel.unreadNotifications.collectAsStateWithLifecycle(0)
                val unsynced by viewModel.unsyncedReadings.collectAsStateWithLifecycle(emptyList())
                val online by viewModel.online.collectAsStateWithLifecycle()
                val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
                val accountName by viewModel.accountName.collectAsStateWithLifecycle()
                val accountEmail by viewModel.accountEmail.collectAsStateWithLifecycle()
                val showOffline by viewModel.showOffline.collectAsStateWithLifecycle()
                val syncing by viewModel.syncing.collectAsStateWithLifecycle()
                val unsyncedEntries = remember(unsynced, plotsLoaded) { TestEntry.build(unsynced, plotsLoaded) }
                val calibration by preferences.calibration.collectAsStateWithLifecycle()
                val calibrationSample by viewModel.calibrationSample.collectAsStateWithLifecycle()
                val gardenName by preferences.gardenName.collectAsStateWithLifecycle()
                val gardenPlace by preferences.gardenPlace.collectAsStateWithLifecycle()
                val retestReminders by preferences.retestReminders.collectAsStateWithLifecycle()
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }


                LaunchedEffect(Unit) {
                    viewModel.snackbar.collect { message ->
                        snackbarHostState.showSnackbar(message)
                    }
                }

                var selectedTab by rememberSaveable { mutableStateOf(Tab.Measure) } // survives the language switch
                // A saved reading opened from History or the Map, shown as Results (3).
                var detailReading by remember { mutableStateOf<SoilReading?>(null) }
                var detailPh by remember { mutableStateOf(false) }
                var showGuide by remember { mutableStateOf(false) }
                // Add a plot (9b): null = closed, otherwise whether it's the first-run variant.
                var addPlotFirstRun by remember { mutableStateOf<Boolean?>(null) }
                var openPlotId by remember { mutableStateOf<Long?>(null) }
                var editPlotId by remember { mutableStateOf<Long?>(null) }
                // Calibrate pH / conductivity (12): the sensor being calibrated, or null when closed.
                var calibrating by remember { mutableStateOf<Sensor?>(null) }
                // Opened from Settings: Notifications (15) and the sync list (14).
                var showNotifications by remember { mutableStateOf(false) }
                var showSync by remember { mutableStateOf(false) }
                var showDeleteAccount by remember { mutableStateOf(false) }
                // Welcome (0), Log in (0a), Sign up (0b). First launch starts at Welcome;
                // Settings opens Log in. "fromSettings" decides where Back and Skip go.
                var authStep by rememberSaveable {
                    mutableStateOf(if (preferences.hasSeenOnboarding) null else AuthStep.WELCOME)
                }
                var authFromSettings by rememberSaveable { mutableStateOf(false) }
                val accountsAvailable = ApiClient.enabled
                // Email the reset code was sent to (Forgot password → code screen).
                var resetEmail by rememberSaveable { mutableStateOf("") }
                // "Email me a sign-in link": where it was sent, and why it didn't work (shown on the next screen).
                var linkEmail by rememberSaveable { mutableStateOf("") }
                var linkError by remember { mutableStateOf<String?>(null) }
                val finishAuth = {
                    preferences.hasSeenOnboarding = true
                    authStep = null
                }
                val authBack: (() -> Unit)? = if (authFromSettings) ({ authStep = null })
                    else if (authStep != AuthStep.WELCOME) ({ authStep = AuthStep.WELCOME }) else null

                // A tapped sign-in link: sign in, wherever the app happens to be.
                val linkToken by pendingLinkToken
                LaunchedEffect(linkToken) {
                    val token = linkToken ?: return@LaunchedEffect
                    val err = viewModel.signInWithEmail(token = token)
                    // Cleared only now: clearing it first would restart this effect and cancel the sign-in.
                    pendingLinkToken.value = null
                    when {
                        err == null -> if (authStep != null) finishAuth()
                        authStep != null -> {
                            linkError = err
                            authStep = if (linkEmail.isNotEmpty()) AuthStep.LINK_CODE else AuthStep.LINK
                        }
                        else -> viewModel.showSnackbar(err)
                    }
                }

                when (authStep) {
                    AuthStep.WELCOME -> {
                        WelcomeScreen(
                            accountsAvailable = accountsAvailable,
                            onGetStarted = { if (accountsAvailable) authStep = AuthStep.SIGNUP else finishAuth() },
                            onLogIn = { authStep = AuthStep.LOGIN }
                        )
                        return@SoilTesterTheme
                    }
                    AuthStep.LOGIN -> {
                        LoginScreen(
                            onLogIn = { e, p, keep -> viewModel.logIn(e, p, keep).also { if (it == null) finishAuth() } },
                            onForgotPassword = { resetEmail = it; authStep = AuthStep.FORGOT },
                            onEmailLink = { e ->
                                linkEmail = e; linkError = null
                                // With an email already typed, send straight away; otherwise ask for it first.
                                if (e.contains('@')) scope.launch {
                                    val err = viewModel.requestSignInLink(e)
                                    linkError = err
                                    authStep = if (err == null) AuthStep.LINK_CODE else AuthStep.LINK
                                } else authStep = AuthStep.LINK
                            },
                            onCreateAccount = { authStep = AuthStep.SIGNUP },
                            onSkip = finishAuth,
                            onBack = authBack
                        )
                        return@SoilTesterTheme
                    }
                    AuthStep.SIGNUP -> {
                        SignUpScreen(
                            onCreate = { n, e, p -> viewModel.register(n, e, p).also { if (it == null) finishAuth() } },
                            onLogIn = { authStep = AuthStep.LOGIN },
                            onSkip = finishAuth,
                            onBack = authBack
                        )
                        return@SoilTesterTheme
                    }
                    AuthStep.FORGOT -> {
                        ForgotPasswordScreen(
                            initialEmail = resetEmail,
                            onSendCode = { e ->
                                viewModel.requestResetCode(e).also { if (it == null) { resetEmail = e; authStep = AuthStep.RESET } }
                            },
                            onRemembered = { authStep = AuthStep.LOGIN }
                        )
                        return@SoilTesterTheme
                    }
                    AuthStep.RESET -> {
                        ResetPasswordScreen(
                            email = resetEmail,
                            onReset = { code, p -> viewModel.resetPassword(resetEmail, code, p).also { if (it == null) finishAuth() } },
                            onResend = { viewModel.requestResetCode(resetEmail) },
                            onBack = { authStep = AuthStep.FORGOT }
                        )
                        return@SoilTesterTheme
                    }
                    AuthStep.LINK -> {
                        SignInLinkScreen(
                            initialEmail = linkEmail,
                            initialError = linkError,
                            onSend = { e ->
                                viewModel.requestSignInLink(e).also { if (it == null) { linkEmail = e; linkError = null; authStep = AuthStep.LINK_CODE } }
                            },
                            onBack = { linkError = null; authStep = AuthStep.LOGIN }
                        )
                        return@SoilTesterTheme
                    }
                    AuthStep.LINK_CODE -> {
                        SignInCodeScreen(
                            email = linkEmail,
                            linkError = linkError,
                            onSignIn = { code -> viewModel.signInWithEmail(email = linkEmail, code = code).also { if (it == null) finishAuth() } },
                            onResend = { viewModel.requestSignInLink(linkEmail) },
                            onBack = { linkError = null; authStep = AuthStep.LINK }
                        )
                        return@SoilTesterTheme
                    }
                    null -> {}
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        // The live reading is full-screen; Results keeps the tab bar like the design.
                        val readingFullScreen = selectedTab == Tab.Measure &&
                            session != null && session?.showingResults != true
                        if (!showGuide && !readingFullScreen && addPlotFirstRun == null && editPlotId == null && calibrating == null) {
                            Column {
                                HorizontalDivider(color = Linang.colors.hairline)
                                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                                    Tab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = selectedTab == tab,
                                            onClick = {
                                                // Re-tapping Plots goes back to the list.
                                                if (tab == Tab.Plots && selectedTab == Tab.Plots) openPlotId = null
                                                detailReading = null
                                                showNotifications = false
                                                showSync = false
                                                showDeleteAccount = false
                                                selectedTab = tab
                                            },
                                            icon = {
                                                Icon(
                                                    if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                                    stringResource(tab.label)
                                                )
                                            },
                                            label = { Text(stringResource(tab.label), maxLines = 1, softWrap = false) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = Color.Transparent,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { scaffoldPadding ->
                    Box(modifier = Modifier.padding(scaffoldPadding)) {
                        val calSensor = calibrating
                        if (showNotifications && calSensor == null) {
                            NotificationsScreen(
                                notifications = notifications,
                                onBack = { showNotifications = false },
                                onMarkAllRead = { viewModel.markAllNotificationsRead() },
                                onOpen = { n ->
                                    viewModel.markNotificationRead(n.id)
                                    showNotifications = false
                                    when (n.kindInfo) {
                                        NotificationKind.RETEST, NotificationKind.NEEDS_CARE -> {
                                            openPlotId = n.plotId?.takeIf { id -> plotsLoaded.any { it.id == id } }
                                            selectedTab = if (openPlotId != null) Tab.Plots else Tab.History
                                        }
                                        NotificationKind.SYNCED -> selectedTab = Tab.History
                                        NotificationKind.WEEKLY -> { openPlotId = null; selectedTab = Tab.Plots }
                                        NotificationKind.CALIBRATION ->
                                            // From the key, not the title: the title is in whatever language the app was in.
                                            calibrating = if (n.dedupeKey?.startsWith("cal-ph") == true) Sensor.PH else Sensor.EC
                                    }
                                }
                            )
                        } else if (showDeleteAccount && signedIn) {
                            DeleteAccountScreen(
                                email = accountEmail,
                                unsyncedCount = unsynced.size,
                                onDelete = { p, local -> viewModel.deleteAccount(p, local).also { if (it == null) showDeleteAccount = false } },
                                onBack = { showDeleteAccount = false }
                            )
                        } else if (showSync && calSensor == null) {
                            OfflineScreen(
                                online = online, waiting = unsyncedEntries, syncing = syncing,
                                onBack = { showSync = false },
                                onSync = { viewModel.syncNow() },
                                onTakeAnother = { showSync = false; selectedTab = Tab.Measure }
                            )
                        } else if (calSensor != null) {
                            CalibrationScreen(
                                sensor = calSensor,
                                connected = uiState.connected,
                                hasCalibration = if (calSensor == Sensor.PH) calibration.hasPh else calibration.hasEc,
                                sample = calibrationSample,
                                onConnect = { viewModel.connectDevice() },
                                onStartSampling = { viewModel.startCalibrationSampling(calSensor, it) },
                                onStopSampling = { viewModel.stopCalibrationSampling() },
                                onSavePh = { a7, a4 -> viewModel.savePhCalibration(a7, a4) },
                                onSaveEc = { viewModel.saveEcCalibration(it) },
                                onClear = { viewModel.clearCalibration(calSensor) },
                                onClose = { calibrating = null }
                            )
                        } else if (editPlotId != null && plotSummaries.any { it.plot.id == editPlotId }) {
                            val summary = plotSummaries.first { it.plot.id == editPlotId }
                            AddPlotScreen(
                                firstRun = false,
                                location = uiState.lastLocation,
                                onRefreshLocation = { viewModel.updateLocation() },
                                onClose = { editPlotId = null },
                                onSave = { edited ->
                                    scope.launch {
                                        viewModel.updatePlot(summary.plot, edited)
                                        editPlotId = null
                                    }
                                },
                                takenNames = plotsLoaded.filter { it.id != summary.plot.id }.mapTo(HashSet()) { it.name.lowercase() },
                                editing = summary.plot,
                                readingCount = summary.readings.size,
                                signedIn = signedIn,
                                onDelete = {
                                    scope.launch {
                                        viewModel.deletePlot(summary.plot)
                                        editPlotId = null
                                        openPlotId = null
                                    }
                                }
                            )
                        } else if (addPlotFirstRun != null) {
                            val firstRun = addPlotFirstRun == true
                            AddPlotScreen(
                                firstRun = firstRun,
                                location = uiState.lastLocation,
                                onRefreshLocation = { viewModel.updateLocation() },
                                onClose = { addPlotFirstRun = null },
                                takenNames = plotsLoaded.mapTo(HashSet()) { it.name.lowercase() },
                                onSave = { plot ->
                                    scope.launch {
                                        viewModel.addPlot(plot)
                                        addPlotFirstRun = null
                                        // From first run or the Measure picker, carry on to measuring.
                                        if (firstRun || selectedTab == Tab.Measure) selectedTab = Tab.Measure
                                    }
                                }
                            )
                        } else if (showGuide) {
                            BackHandler { showGuide = false }
                            SamplingGuideScreen(
                                onBack = { showGuide = false },
                                onCalibrate = { showGuide = false; calibrating = Sensor.PH }
                            )
                        } else if (detailReading != null) {
                            val r = detailReading!!
                            val entry = testEntries.firstOrNull { it.reading.id == r.id } ?: TestEntry.build(listOf(r), plotsLoaded).first()
                            val plotReadings = remember(allReadings, r) {
                                if (r.plotId == null) emptyList() else allReadings.filter { it.plotId == r.plotId && it.id != r.id && it.timestamp <= r.timestamp }
                            }
                            if (detailPh) {
                                PhDetailScreen(
                                    reading = r, crop = entry.crop, plot = entry.plotName,
                                    history = plotReadings, onBack = { detailPh = false }
                                )
                            } else {
                                ResultsScreen(
                                    session = ReadingSession(
                                        plot = entry.plotName, plotId = r.plotId, crop = entry.crop,
                                        phase = ReadingPhase.DONE, progress = 1f, result = r,
                                        showingResults = true, saved = true
                                    ),
                                    useFahrenheit = useFahrenheit,
                                    onBack = { detailReading = null },
                                    onSave = {},
                                    onShare = {
                                        PdfReportGenerator.generate(this@MainActivity, r, useFahrenheit)
                                            ?.let { startActivity(Intent.createChooser(it, L10n.s(R.string.chooser_share_report))) }
                                    },
                                    onOpenPh = { detailPh = true },
                                    onDelete = {
                                        viewModel.deleteReading(r)
                                        detailReading = null
                                    }
                                )
                            }
                        } else {
                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "tab"
                            ) { tab ->
                                when (tab) {
                                    Tab.Measure -> if (showOffline && session == null) OfflineScreen(
                                        online = online, waiting = unsyncedEntries, syncing = syncing,
                                        onBack = null,
                                        onSync = { viewModel.syncNow() },
                                        onTakeAnother = { viewModel.dismissOffline() }
                                    ) else MeasureScreen(
                                        uiState = uiState,
                                        session = session,
                                        plots = plotSummaries,
                                        selectedPlotId = selectedPlotId,
                                        // Wait until plots have loaded once so the setup screen doesn't flash.
                                        showPlotSetup = plotsReady && plotsLoaded.isEmpty() &&
                                            !skippedPlotSetup && session == null,
                                        plotHistory = plotHistory,
                                        useFahrenheit = useFahrenheit,
                                        onConnect = { viewModel.connectDevice() },
                                        onConnectDemo = { viewModel.connectDemo() },
                                        onSetMeasuringIn = { id -> viewModel.setMeasuringIn(id) },
                                        onAddPlot = { addPlotFirstRun = plotSummaries.isEmpty() },
                                        onSkipPlotSetup = { viewModel.skipPlotSetup() },
                                        onStartReading = { viewModel.startReading() },
                                        onRestartReading = { viewModel.restartReading() },
                                        onCancelReading = { viewModel.cancelReading() },
                                        onShowResults = { viewModel.showResults(it) },
                                        onSave = { viewModel.saveSession() },
                                        onShare = {
                                            val s = session
                                            val result = s?.result
                                            if (s != null && result != null) {
                                                val intent = PdfReportGenerator.generate(
                                                    this@MainActivity,
                                                    result.copy(label = s.plot, crop = s.crop.id, deviceName = uiState.deviceName),
                                                    useFahrenheit
                                                )
                                                if (intent != null) startActivity(Intent.createChooser(intent, L10n.s(R.string.chooser_share_report)))
                                            }
                                        },
                                        onOpenHelp = { showGuide = true },
                                        onViewHistory = { selectedTab = Tab.History }
                                    )
                                    Tab.History -> HistoryScreen(
                                        entries = testEntries,
                                        plots = plotsLoaded,
                                        gardenName = gardenName,
                                        onOpen = { detailPh = false; detailReading = it },
                                        onOpenMap = { selectedTab = Tab.Map },
                                        onTakeReading = { selectedTab = Tab.Measure }
                                    )
                                    Tab.Map -> MapScreen(
                                        entries = testEntries,
                                        plots = plotsLoaded,
                                        gardenName = gardenName,
                                        currentLocation = uiState.lastLocation,
                                        onListView = { latestPerPlot ->
                                            openPlotId = null
                                            selectedTab = if (latestPerPlot) Tab.Plots else Tab.History
                                        },
                                        onViewResults = { e ->
                                            val id = e.reading.plotId
                                            // A plot's latest test opens the plot's results (10); older ones open as Results (3).
                                            if (id != null && allReadings.firstOrNull { it.plotId == id }?.id == e.reading.id) {
                                                openPlotId = id
                                                selectedTab = Tab.Plots
                                            } else {
                                                detailPh = false
                                                detailReading = e.reading
                                            }
                                        },
                                        onTestHere = { id ->
                                            viewModel.setMeasuringIn(id)
                                            selectedTab = Tab.Measure
                                        }
                                    )
                                    Tab.Plots -> {
                                        val open = plotSummaries.firstOrNull { it.plot.id == openPlotId }
                                        if (open != null) {
                                            PlotResultsScreen(
                                                summary = open,
                                                useFahrenheit = useFahrenheit,
                                                onBack = { openPlotId = null },
                                                onShare = {
                                                    open.latest?.let { r ->
                                                        PdfReportGenerator.generate(this@MainActivity, r, useFahrenheit)
                                                            ?.let { startActivity(Intent.createChooser(it, L10n.s(R.string.chooser_share_report))) }
                                                    }
                                                },
                                                onEdit = { editPlotId = open.plot.id },
                                                remindersOn = retestReminders,
                                                onRemind = { days -> viewModel.setRetestReminder(open.plot, days) },
                                                onCancelReminder = { viewModel.cancelRetestReminder(open.plot) },
                                                onTestNow = {
                                                    viewModel.setMeasuringIn(open.plot.id)
                                                    openPlotId = null
                                                    selectedTab = Tab.Measure
                                                }
                                            )
                                        } else {
                                            PlotsScreen(
                                                summaries = plotSummaries,
                                                gardenName = gardenName,
                                                onAddPlot = { addPlotFirstRun = false },
                                                onOpenPlot = { openPlotId = it },
                                                onSeeOnMap = { selectedTab = Tab.Map }
                                            )
                                        }
                                    }
                                    Tab.Settings -> SettingsScreen(
                                        connected = uiState.connected,
                                        demoProbe = uiState.demoMode,
                                        deviceName = uiState.deviceName,
                                        calibration = calibration,
                                        gardenName = gardenName,
                                        gardenPlace = gardenPlace,
                                        useFahrenheit = useFahrenheit,
                                        darkMode = darkMode,
                                        language = remember { L10n.language(this@MainActivity) },
                                        retestReminders = retestReminders,
                                        unreadNotifications = unreadNotifications,
                                        unsyncedCount = if (signedIn) unsynced.size else null,
                                        onOpenNotifications = { showNotifications = true },
                                        accountsAvailable = accountsAvailable,
                                        signedIn = signedIn,
                                        accountName = accountName,
                                        accountEmail = accountEmail,
                                        onSignIn = { authFromSettings = true; authStep = AuthStep.LOGIN },
                                        onLogOut = { viewModel.logOut() },
                                        onOpenSync = { showSync = true },
                                        onDeleteAccount = { showDeleteAccount = true },
                                        onConnect = { viewModel.connectDevice() },
                                        onCalibratePh = { calibrating = Sensor.PH },
                                        onCalibrateEc = { calibrating = Sensor.EC },
                                        onSetGarden = { n, p -> preferences.setGarden(n, p) },
                                        onSetFahrenheit = { preferences.setUseFahrenheit(it) },
                                        onSetDarkMode = { preferences.setDarkMode(it) },
                                        onSetLanguage = {
                                            L10n.setLanguage(this@MainActivity, it)
                                            recreate() // reload every screen in the new language
                                        },
                                        onSetRetestReminders = { viewModel.setRetestReminders(it) },
                                        onBackup = {
                                            scope.launch {
                                                val all = viewModel.getAllReadings()
                                                if (all.isEmpty()) {
                                                    viewModel.showSnackbar(L10n.s(R.string.snack_nothing_to_back_up))
                                                    return@launch
                                                }
                                                val intent = BackupManager.exportBackup(this@MainActivity, all)
                                                if (intent != null) {
                                                    viewModel.showSnackbar(L10n.p(R.plurals.snack_backup_created, all.size))
                                                    startActivity(Intent.createChooser(intent, L10n.s(R.string.chooser_save_backup)))
                                                }
                                            }
                                        },
                                        onExportCsv = {
                                            scope.launch {
                                                val all = viewModel.getAllReadings()
                                                if (all.isEmpty()) {
                                                    viewModel.showSnackbar(L10n.s(R.string.snack_nothing_to_export))
                                                    return@launch
                                                }
                                                CsvExporter.export(this@MainActivity, all)
                                                    ?.let { startActivity(Intent.createChooser(it, L10n.s(R.string.chooser_export))) }
                                            }
                                        },
                                        onRestore = {
                                            pickBackup.launch("application/json")
                                        },
                                        onDeleteAll = { viewModel.deleteAllReadings() },
                                        totalCount = totalCount
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Token from a tapped "Email me a sign-in link" link (linang://signin?t=…), waiting to be used. */
    private val pendingLinkToken = mutableStateOf<String?>(null)

    private fun takeSignInLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "linang" && data.host == "signin") {
            data.getQueryParameter("t")?.takeIf { it.isNotBlank() }?.let { pendingLinkToken.value = it }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeSignInLink(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.updateLocation()
        viewModel.refreshInbox()
    }

    private fun requestLocationIfNeeded() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        if (fine != PackageManager.PERMISSION_GRANTED) {
            locationPermission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            viewModel.updateLocation()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            if (granted != PackageManager.PERMISSION_GRANTED) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
