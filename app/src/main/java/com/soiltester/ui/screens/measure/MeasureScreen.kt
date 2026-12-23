package com.soiltester.ui.screens.measure

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.Plot
import com.soiltester.data.model.PlotSummary
import com.soiltester.ui.screens.plots.PlotSetupScreen
import androidx.compose.material.icons.filled.Add
import com.soiltester.data.model.SoilReading
import com.soiltester.reading.ReadingSession
import com.soiltester.ui.MainViewModel
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang

/**
 * Measure tab: routes between No probe (8a), Connect probe (1), the live reading (2, 8b, 8c)
 * and Results (3) based on connection and session state.
 */
@Composable
fun MeasureScreen(
    uiState: MainViewModel.UiState,
    session: ReadingSession?,
    plots: List<PlotSummary>,
    selectedPlotId: Long?,
    /** Show the first-run "set up your garden" screen (9a). */
    showPlotSetup: Boolean,
    plotHistory: List<SoilReading>,
    useFahrenheit: Boolean,
    onConnect: () -> Unit,
    onConnectDemo: () -> Unit,
    onSetMeasuringIn: (Long?) -> Unit,
    onAddPlot: () -> Unit,
    onSkipPlotSetup: () -> Unit,
    onStartReading: () -> Unit,
    onRestartReading: () -> Unit,
    onCancelReading: () -> Unit,
    onShowResults: (Boolean) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onOpenHelp: () -> Unit,
    onViewHistory: () -> Unit
) {
    // Try to pick up a probe that's already plugged in when the tab opens.
    LaunchedEffect(Unit) { if (!uiState.connected) onConnect() }

    // Detail screens and the Results scroll position belong to one finished reading.
    val resultKey = session?.result?.timestamp
    var phDetailOpen by remember(resultKey) { mutableStateOf(false) }
    val resultsScroll = remember(resultKey) { ScrollState(0) }

    when {
        session != null && session.showingResults && session.result != null && phDetailOpen -> PhDetailScreen(
            reading = session.result,
            crop = session.crop,
            plot = session.plot,
            history = plotHistory,
            onBack = { phDetailOpen = false }
        )
        session != null && session.showingResults && session.result != null -> ResultsScreen(
            session = session,
            useFahrenheit = useFahrenheit,
            onBack = { onShowResults(false) },
            onSave = onSave,
            onShare = onShare,
            onOpenPh = { phDetailOpen = true },
            scrollState = resultsScroll
        )
        session != null -> LiveReadingScreen(
            session = session,
            connected = uiState.connected,
            useFahrenheit = useFahrenheit,
            onClose = onCancelReading,
            onViewResults = { onShowResults(true) },
            onReadAgain = onStartReading,
            onRestart = onRestartReading
        )
        showPlotSetup -> PlotSetupScreen(onAddPlot = onAddPlot, onSkip = onSkipPlotSetup)
        uiState.connected -> ConnectProbeScreen(
            uiState = uiState,
            selected = plots.firstOrNull { it.plot.id == selectedPlotId }?.plot,
            plots = plots,
            onSetMeasuringIn = onSetMeasuringIn,
            onAddPlot = onAddPlot,
            onStart = onStartReading,
            onHelp = onOpenHelp
        )
        else -> NoProbeScreen(
            error = uiState.error,
            onTryAgain = onConnect,
            onUseDemo = onConnectDemo,
            onViewHistory = onViewHistory
        )
    }
}

@Composable
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 16.dp, bottom = 24.dp),
        content = content
    )
}

@Composable
private fun ScreenTitle(title: String, subtitle: String) {
    Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, lineHeight = 36.sp)
    Spacer(Modifier.height(8.dp))
    Text(subtitle, fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---- 8a · No probe ------------------------------------------------------------------

@Composable
private fun NoProbeScreen(
    error: String?,
    onTryAgain: () -> Unit,
    onUseDemo: () -> Unit,
    onViewHistory: () -> Unit
) {
    ScreenColumn {
        BrandMark()
        Spacer(Modifier.height(28.dp))
        ScreenTitle(stringResource(R.string.noprobe_title), stringResource(R.string.noprobe_sub))
        Spacer(Modifier.height(24.dp))
        ProbeIllustration(connected = false)
        Spacer(Modifier.height(20.dp))
        LinangCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(Linang.colors.fairAccent, Linang.colors.fairContainer)
                Spacer(Modifier.width(12.dp))
                Text(
                    if (error == stringResource(R.string.err_usb_denied)) stringResource(R.string.noprobe_declined) else stringResource(R.string.noprobe_none),
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(12.dp))
            listOf(
                stringResource(R.string.noprobe_tip1),
                stringResource(R.string.noprobe_tip2),
                stringResource(R.string.noprobe_tip3)
            ).forEachIndexed { i, tip -> NumberedTip(i + 1, tip) }
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(stringResource(R.string.try_again), onTryAgain)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink(stringResource(R.string.noprobe_past), onViewHistory)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink(stringResource(R.string.noprobe_demo), onUseDemo, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NumberedTip(n: Int, text: String) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(Linang.colors.track),
            contentAlignment = Alignment.Center
        ) {
            Text("$n", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ---- 1 · Connect probe ------------------------------------------------------------

@Composable
private fun ConnectProbeScreen(
    uiState: MainViewModel.UiState,
    selected: Plot?,
    plots: List<PlotSummary>,
    onSetMeasuringIn: (Long?) -> Unit,
    onAddPlot: () -> Unit,
    onStart: () -> Unit,
    onHelp: () -> Unit
) {
    var pickerOpen by remember { mutableStateOf(false) }

    ScreenColumn {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.weight(1f))
            CircleIconButton(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.cd_how_to_sample), onHelp)
        }
        Spacer(Modifier.height(24.dp))
        ScreenTitle(stringResource(R.string.connect_title), stringResource(R.string.connect_sub))
        Spacer(Modifier.height(24.dp))
        ProbeIllustration(connected = true)
        Spacer(Modifier.height(20.dp))
        LinangCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(Linang.colors.good, Linang.colors.goodContainer)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.probe_connected), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    if (uiState.demoMode) stringResource(R.string.probe_demo_badge) else "USB-C",
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Linang.colors.track)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    fontFamily = ValueFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
            Spacer(Modifier.height(16.dp))
            Row {
                Meta(stringResource(R.string.meta_model), uiState.deviceName ?: stringResource(R.string.meta_soil_probe), Modifier.weight(1f).padding(end = 12.dp))
                Meta(stringResource(R.string.meta_location), if (uiState.lastLocation != null) stringResource(R.string.meta_gps_fixed) else stringResource(R.string.meta_no_gps), Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Surface(
                onClick = { pickerOpen = true },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.measuring_in), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            selected?.let { stringResource(R.string.plot_crop, it.name, it.cropInfo.label) } ?: stringResource(R.string.no_plot_general),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.cd_change_plot))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(stringResource(R.string.start_reading), onStart, icon = PulseIcon)
    }

    if (pickerOpen) {
        PlotPickerSheet(
            selectedId = selected?.id,
            plots = plots,
            onDismiss = { pickerOpen = false },
            onPick = { id ->
                onSetMeasuringIn(id)
                pickerOpen = false
            },
            onAddPlot = {
                pickerOpen = false
                onAddPlot()
            }
        )
    }

}

@Composable
private fun Meta(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 17.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlotPickerSheet(
    selectedId: Long?,
    plots: List<PlotSummary>,
    onDismiss: () -> Unit,
    onPick: (Long?) -> Unit,
    onAddPlot: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 24.dp)
        ) {
            Text(stringResource(R.string.picker_title), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            LinangCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                val rows = plots.sortedByDescending { it.latest?.timestamp ?: it.plot.createdAt }
                rows.forEachIndexed { i, p ->
                    if (i > 0) Hairline(Modifier.padding(horizontal = 20.dp))
                    PickerRow(
                        title = p.plot.name,
                        subtitle = p.plot.subtitle,
                        selected = p.plot.id == selectedId,
                        onClick = { onPick(p.plot.id) }
                    )
                }
                if (rows.isNotEmpty()) Hairline(Modifier.padding(horizontal = 20.dp))
                PickerRow(
                    title = stringResource(R.string.no_plot),
                    subtitle = stringResource(R.string.picker_no_plot_sub),
                    selected = selectedId == null,
                    onClick = { onPick(null) }
                )
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.add_a_plot), onAddPlot, icon = Icons.Filled.Add)
        }
    }
}

@Composable
private fun PickerRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Filled.Check, stringResource(R.string.cd_selected), tint = Linang.colors.good)
    }
}
