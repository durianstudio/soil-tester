package com.soiltester.ui.screens.settings

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import com.soiltester.L10n
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.UsbOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.Calibration
import com.soiltester.data.model.Sensor
import com.soiltester.ui.MainViewModel.CalibrationSample
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface CalStep {
    data object Rinse : CalStep
    /** Probe sits in a solution of [value] until the reading is steady. */
    data class Solution(val value: Float, val eyebrow: String, val title: String, val body: String) : CalStep
    data object Result : CalStep
}

private fun stepsFor(sensor: Sensor): List<CalStep> = if (sensor == Sensor.PH) listOf(
    CalStep.Rinse,
    CalStep.Solution(
        Calibration.PH_HIGH, L10n.s(R.string.cal_solution_1), L10n.s(R.string.cal_dip_ph7),
        L10n.s(R.string.cal_dip_ph7_body)
    ),
    CalStep.Solution(
        Calibration.PH_LOW, L10n.s(R.string.cal_solution_2), L10n.s(R.string.cal_dip_ph4),
        L10n.s(R.string.cal_dip_ph4_body)
    ),
    CalStep.Result
) else listOf(
    CalStep.Rinse,
    CalStep.Solution(
        Calibration.EC_STANDARD.toFloat(), L10n.s(R.string.cal_solution), L10n.s(R.string.cal_dip_ec, Calibration.EC_STANDARD),
        L10n.s(R.string.cal_dip_ec_body)
    ),
    CalStep.Result
)

private fun fmt(sensor: Sensor, v: Float) =
    if (sensor == Sensor.PH) String.format(Locale.US, "%.1f", v) else "${v.roundToInt()}"

/** Screen 12 · Calibrate pH (and the same flow for conductivity). */
@Composable
fun CalibrationScreen(
    sensor: Sensor,
    connected: Boolean,
    hasCalibration: Boolean,
    sample: CalibrationSample?,
    onConnect: () -> Unit,
    onStartSampling: (solution: Float) -> Unit,
    onStopSampling: () -> Unit,
    onSavePh: (at7: Float, at4: Float) -> Unit,
    onSaveEc: (measured: Int) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val steps = remember(sensor) { stepsFor(sensor) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    // Raw value recorded at each solution step, by step index.
    var recorded by rememberSaveable { mutableStateOf(mapOf<Int, Float>()) }
    val step = steps[index]
    val isPh = sensor == Sensor.PH

    BackHandler { if (index > 0 && step != CalStep.Result) index-- else onClose() }

    // Sample only while a solution step is showing and the probe is plugged in.
    LaunchedEffect(index, connected) {
        if (step is CalStep.Solution && connected) onStartSampling(step.value) else onStopSampling()
    }
    DisposableEffect(Unit) { onDispose { onStopSampling() } }

    val problem: String? = if (step == CalStep.Result) {
        if (isPh) Calibration.phProblem(recorded.getValue(1), recorded.getValue(2))
        else Calibration.ecProblem(recorded.getValue(1).roundToInt())
    } else null

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(top = 12.dp, bottom = 16.dp)
        ) {
            Box(Modifier.fillMaxWidth()) {
                CircleIconButton(Icons.Outlined.Close, stringResource(R.string.cd_close), onClose, Modifier.align(Alignment.CenterStart))
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (isPh) stringResource(R.string.calibrate_ph_short) else stringResource(R.string.calibrate_ec), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.step_n_of_m, index + 1, steps.size), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))
            StepBar(steps.size, index)
            Spacer(Modifier.height(20.dp))

            LinangCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (step) {
                        CalStep.Rinse -> StepText(
                            { BeakerIllustration(probeIn = false) }, stringResource(R.string.cal_get_ready), stringResource(R.string.cal_rinse_title),
                            stringResource(R.string.cal_rinse_body)
                        )
                        is CalStep.Solution -> StepText({ BeakerIllustration(probeIn = true) }, step.eyebrow, step.title, step.body)
                        CalStep.Result -> if (problem == null) StepText(
                            { ResultBadge(ok = true) }, stringResource(R.string.done), stringResource(R.string.cal_looks_good),
                            resultText(sensor, recorded)
                        ) else StepText({ ResultBadge(ok = false) }, stringResource(R.string.try_again), stringResource(R.string.cal_didnt_look_right), problem)
                    }
                }
            }

            if (step is CalStep.Solution) {
                Spacer(Modifier.height(16.dp))
                if (!connected) {
                    Banner(Tone.FAIR, Icons.Outlined.UsbOff, stringResource(R.string.probe_not_connected), stringResource(R.string.cal_plug_in))
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { TextLink(stringResource(R.string.connect_probe), onConnect) }
                } else {
                    LiveValue(sensor, sample)
                }
            }

            if (step == CalStep.Rinse && hasCalibration) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextLink(stringResource(R.string.cal_factory), { onClear(); onClose() }, color = Linang.colors.care)
                }
            }
        }

        Column(Modifier.padding(horizontal = ScreenPadding).padding(bottom = 16.dp)) {
            when (step) {
                CalStep.Rinse -> PrimaryButton(stringResource(R.string.next), { index++ })
                is CalStep.Solution -> PrimaryButton(
                    if (sample?.steady == true) stringResource(R.string.cal_record, solutionLabel(sensor, step.value)) else stringResource(R.string.cal_waiting),
                    onClick = {
                        sample?.let { recorded = recorded + (index to it.value) }
                        // Drop this value now, so the next step can't show or record it.
                        onStopSampling()
                        index++
                    },
                    enabled = connected && sample?.steady == true
                )
                CalStep.Result -> if (problem == null) PrimaryButton(stringResource(R.string.cal_save), {
                    if (isPh) onSavePh(recorded.getValue(1), recorded.getValue(2))
                    else onSaveEc(recorded.getValue(1).roundToInt())
                    onClose()
                }) else PrimaryButton(stringResource(R.string.start_over), { recorded = emptyMap(); index = 0 })
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when (step) {
                    CalStep.Rinse -> if (isPh) stringResource(R.string.cal_need_ph)
                    else stringResource(R.string.cal_need_ec, Calibration.EC_STANDARD)
                    is CalStep.Solution -> stringResource(R.string.cal_leave_in)
                    CalStep.Result -> if (problem == null) stringResource(R.string.cal_recalibrate, Calibration.DUE_MONTHS)
                    else stringResource(R.string.cal_nothing_changed)
                },
                fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun solutionLabel(sensor: Sensor, v: Float) =
    if (sensor == Sensor.PH) "pH ${fmt(sensor, v)}" else "${fmt(sensor, v)} µS/cm"

private fun resultText(sensor: Sensor, recorded: Map<Int, Float>): String = if (sensor == Sensor.PH) {
    val at7 = recorded.getValue(1)
    val at4 = recorded.getValue(2)
    val c = Calibration(phAt7 = at7, phAt4 = at4)
    L10n.s(R.string.cal_result_ph, fmt(sensor, at7), fmt(sensor, at4), fmt(sensor, c.correctPh(6.5f)))
} else {
    val m = recorded.getValue(1).roundToInt()
    val c = Calibration(ecFactor = Calibration.EC_STANDARD.toFloat() / m)
    L10n.s(R.string.cal_result_ec, m, Calibration.EC_STANDARD, String.format(Locale.US, "%.2f", c.correctEc(1000) / 1000f))
}

@Composable
private fun StepText(illustration: @Composable () -> Unit, eyebrow: String, title: String, body: String) {
    illustration()
    Spacer(Modifier.height(24.dp))
    SectionLabel(eyebrow)
    Spacer(Modifier.height(10.dp))
    Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 32.sp)
    Spacer(Modifier.height(12.dp))
    Text(
        body, fontSize = 17.sp, lineHeight = 25.sp, textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun StepBar(count: Int, current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            )
        }
    }
}

@Composable
private fun LiveValue(sensor: Sensor, sample: CalibrationSample?) {
    LinangCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.probe_reads), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        sample?.let { fmt(sensor, it.value) } ?: "–",
                        fontFamily = ValueFont, fontSize = 34.sp, fontWeight = FontWeight.Bold
                    )
                    if (sensor == Sensor.EC) {
                        Text(" µS/cm", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                    }
                }
            }
            when {
                sample == null -> StatusPill(stringResource(R.string.starting), Tone.NEUTRAL)
                sample.steady -> StatusPill(stringResource(R.string.steady), Tone.GOOD)
                else -> StatusPill(stringResource(R.string.settling), Tone.FAIR)
            }
        }
    }
}

/** Light blue disc with a jar of solution; the probe hangs above it or sits in it. */
@Composable
private fun BeakerIllustration(probeIn: Boolean) {
    val disc = Linang.colors.water.copy(alpha = 0.12f)
    val liquid = Linang.colors.water.copy(alpha = 0.22f)
    val ink = MaterialTheme.colorScheme.onSurface
    val probe = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(120.dp)) {
        drawCircle(disc)
        val w = size.width * 0.26f
        val h = size.height * 0.36f
        val x = (size.width - w) / 2
        val y = size.height * 0.36f
        val r = CornerRadius(7.dp.toPx())
        val stroke = 3.dp.toPx()
        // Liquid fills the lower part of the jar.
        drawRoundRect(liquid, Offset(x, y + h * 0.3f), Size(w, h * 0.7f), r)
        drawRoundRect(ink, Offset(x, y), Size(w, h), r, style = Stroke(stroke))
        // Rim
        drawLine(ink, Offset(x, y + h * 0.2f), Offset(x + w, y + h * 0.2f), stroke)
        // Probe
        val pw = 7.dp.toPx()
        val top = size.height * 0.2f
        val bottom = if (probeIn) y + h * 0.66f else y - 4.dp.toPx()
        drawRoundRect(probe, Offset(size.width / 2 - pw / 2, top), Size(pw, bottom - top), CornerRadius(pw / 2))
    }
}

@Composable
private fun ResultBadge(ok: Boolean) {
    val tone = if (ok) Tone.GOOD else Tone.CARE
    Box(
        Modifier.size(120.dp).clip(CircleShape).background(toneContainer(tone)),
        contentAlignment = Alignment.Center
    ) {
        if (ok) {
            val c = toneColor(tone)
            Canvas(Modifier.size(48.dp)) {
                val s = size.width
                drawLine(c, Offset(s * 0.12f, s * 0.52f), Offset(s * 0.4f, s * 0.8f), 6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(c, Offset(s * 0.4f, s * 0.8f), Offset(s * 0.9f, s * 0.22f), 6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        } else {
            Icon(Icons.Outlined.ErrorOutline, null, tint = toneColor(tone), modifier = Modifier.size(52.dp))
        }
    }
}
