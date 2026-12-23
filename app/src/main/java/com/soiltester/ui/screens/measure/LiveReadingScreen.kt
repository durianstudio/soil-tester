package com.soiltester.ui.screens.measure

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.PowerOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.Sensor
import com.soiltester.data.model.SensorFormat
import com.soiltester.reading.ProbeIssue
import com.soiltester.reading.ReadingPhase
import com.soiltester.reading.ReadingSession
import com.soiltester.reading.SensorState
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import kotlin.math.roundToInt

/** Screens 2 (Live reading), 8b (Reading paused) and 8c (Check the probe). */
@Composable
fun LiveReadingScreen(
    session: ReadingSession,
    connected: Boolean,
    useFahrenheit: Boolean,
    onClose: () -> Unit,
    onViewResults: () -> Unit,
    onReadAgain: () -> Unit,
    onRestart: () -> Unit
) {
    BackHandler(onBack = onClose)
    val phase = session.phase

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        Header(
            title = when (phase) {
                ReadingPhase.READING, ReadingPhase.DONE -> stringResource(R.string.live_reading_soil)
                ReadingPhase.PAUSED -> stringResource(R.string.live_paused_title)
                ReadingPhase.CHECK_PROBE -> stringResource(R.string.live_check_title)
            },
            subtitle = session.title,
            connected = connected,
            showPlug = phase == ReadingPhase.READING || phase == ReadingPhase.DONE,
            onClose = onClose
        )
        Spacer(Modifier.height(20.dp))

        when (phase) {
            ReadingPhase.READING, ReadingPhase.DONE -> {
                ProgressBlock(session.progress, done = phase == ReadingPhase.DONE, paused = false)
                Spacer(Modifier.height(28.dp))
                LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.ErrorOutline, null, tint = Linang.colors.fairAccent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(
                            stringResource(R.string.live_instructions),
                            fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                SensorList(session.sensors, useFahrenheit, paused = false)
                Spacer(Modifier.height(24.dp))
                if (phase == ReadingPhase.DONE) {
                    PrimaryButton(stringResource(R.string.view_results), onViewResults, trailingIcon = Icons.AutoMirrored.Filled.ArrowForward)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        TextLink(stringResource(R.string.read_again), onReadAgain)
                    }
                } else {
                    Text(
                        stringResource(R.string.live_hold_still),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp
                    )
                }
            }

            ReadingPhase.PAUSED -> {
                val pct = (session.progress * 100).roundToInt()
                Banner(
                    tone = Tone.FAIR,
                    icon = Icons.Outlined.PowerOff,
                    title = stringResource(R.string.live_disconnected_at, pct),
                    body = stringResource(R.string.live_disconnected_body)
                )
                Spacer(Modifier.height(28.dp))
                ProgressBlock(session.progress, done = false, paused = true)
                Spacer(Modifier.height(28.dp))
                SensorList(session.sensors, useFahrenheit, paused = true)
                Spacer(Modifier.height(24.dp))
                PrimaryButton(if (connected) stringResource(R.string.live_start_again) else stringResource(R.string.live_plugged_start_again), onRestart)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextLink(stringResource(R.string.live_cancel), onClose)
                }
            }

            ReadingPhase.CHECK_PROBE -> {
                Banner(
                    tone = Tone.CARE,
                    icon = Icons.Outlined.ErrorOutline,
                    title = stringResource(R.string.live_bad_title),
                    body = stringResource(R.string.live_bad_body)
                )
                Spacer(Modifier.height(16.dp))
                IssueList(session.issues, useFahrenheit)
                Spacer(Modifier.height(24.dp))
                SectionLabel(stringResource(R.string.try_this))
                Spacer(Modifier.height(8.dp))
                val tips = buildList {
                    add(stringResource(R.string.live_try1))
                    add(stringResource(R.string.live_try2))
                    if (session.issues.any { it.value == null }) add(stringResource(R.string.live_try3))
                }
                tips.forEach { tip ->
                    Row(Modifier.padding(vertical = 6.dp)) {
                        Icon(Icons.Filled.Check, null, tint = Linang.colors.good, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(tip, fontSize = 16.sp, lineHeight = 22.sp)
                    }
                }
                Spacer(Modifier.height(32.dp))
                PrimaryButton(stringResource(R.string.read_again), onReadAgain)
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String, connected: Boolean, showPlug: Boolean, onClose: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        CircleIconButton(Icons.Outlined.Close, stringResource(R.string.cd_close), onClose, Modifier.align(Alignment.CenterStart))
        Column(Modifier.align(Alignment.Center).padding(horizontal = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (showPlug) {
            Icon(
                if (connected) Icons.Outlined.Power else Icons.Outlined.PowerOff,
                if (connected) stringResource(R.string.probe_connected) else stringResource(R.string.probe_disconnected),
                tint = if (connected) Linang.colors.good else Linang.colors.fairAccent,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp).size(26.dp)
            )
        }
    }
}

@Composable
private fun ProgressBlock(progress: Float, done: Boolean, paused: Boolean) {
    val pct = (progress * 100).roundToInt()
    val color = if (paused) Linang.colors.fairAccent else Linang.colors.good
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        ProgressRing(progress, color, size = 180.dp, stroke = 14.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$pct%", fontSize = 46.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp)
                Text(
                    when {
                        paused -> stringResource(R.string.live_paused)
                        done -> stringResource(R.string.live_complete)
                        else -> stringResource(R.string.live_reading)
                    },
                    fontSize = 15.sp, lineHeight = 19.sp,
                    // Longer Filipino labels wrap onto two lines inside the ring instead of being cut off.
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.widthIn(max = 130.dp),
                    fontWeight = if (paused) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (paused) Linang.colors.fair else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SensorList(sensors: Map<Sensor, SensorState>, useFahrenheit: Boolean, paused: Boolean) {
    LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
        Sensor.entries.forEachIndexed { i, sensor ->
            if (i > 0) Hairline()
            val state = sensors[sensor] ?: SensorState()
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    state.settled -> Icon(
                        Icons.Outlined.CheckCircle, stringResource(R.string.cd_settled),
                        tint = if (paused) muted else Linang.colors.good,
                        modifier = Modifier.size(24.dp)
                    )
                    paused -> DashedCircle(muted)
                    else -> CircularProgressIndicator(Modifier.size(22.dp), color = Linang.colors.good, strokeWidth = 2.dp, trackColor = Linang.colors.track)
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    sensor.label, fontSize = 17.sp, modifier = Modifier.weight(1f),
                    color = if (paused) muted else MaterialTheme.colorScheme.onSurface
                )
                val text = when {
                    paused && !state.settled -> stringResource(R.string.live_not_read)
                    state.value != null -> SensorFormat.withUnit(sensor, state.value, useFahrenheit)
                    else -> "—"
                }
                Text(
                    text, fontFamily = ValueFont, fontSize = 17.sp,
                    color = when {
                        paused -> muted
                        state.settled -> MaterialTheme.colorScheme.onSurface
                        else -> muted
                    }
                )
            }
        }
    }
}

@Composable
private fun DashedCircle(color: Color) {
    Canvas(Modifier.size(24.dp)) {
        drawCircle(
            color, radius = size.minDimension / 2 - 1.5.dp.toPx(),
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f)))
        )
    }
}

@Composable
private fun IssueList(issues: List<ProbeIssue>, useFahrenheit: Boolean) {
    LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
        issues.forEachIndexed { i, issue ->
            if (i > 0) Hairline()
            Column(Modifier.padding(vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(issue.sensor.shortLabel, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (issue.value != null) {
                        Text(
                            SensorFormat.withUnit(issue.sensor, issue.value, useFahrenheit).let {
                                if (issue.sensor == Sensor.EC) SensorFormat.value(issue.sensor, issue.value) else it
                            },
                            fontFamily = ValueFont, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Linang.colors.care
                        )
                    } else {
                        Text(stringResource(R.string.live_no_steady), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Linang.colors.care)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(issue.explanation, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
