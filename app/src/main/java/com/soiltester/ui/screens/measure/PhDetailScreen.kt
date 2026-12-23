package com.soiltester.ui.screens.measure

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import com.soiltester.L10n
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.*
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import java.util.Locale
import kotlin.math.abs

private const val RECENT_COUNT = 7
private const val SEASON_DAYS = 180L

/** Screen 4 · Soil pH detail for the reading on the Results screen. */
@Composable
fun PhDetailScreen(
    reading: SoilReading,
    crop: Crop,
    plot: String?,
    /** Saved readings for the same plot, any order. The current (unsaved) reading is added here. */
    history: List<SoilReading>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showInfo by remember { mutableStateOf(false) }
    var range by remember { mutableIntStateOf(0) } // 0 = Recent, 1 = Season

    val target = crop.target(Sensor.PH)
    val result = remember(reading, crop) { SoilScore.evaluate(reading, crop).of(Sensor.PH) }
    // The reading on screen hasn't been saved yet, so it's never already in [history].
    val series = remember(history, reading) { (history + reading).sortedBy { it.timestamp } }
    val recent = series.takeLast(RECENT_COUNT)
    val shown = if (range == 0) recent else {
        val since = System.currentTimeMillis() - SEASON_DAYS * 24 * 60 * 60 * 1000
        series.filter { it.timestamp >= since }
    }
    val cropName = if (crop == Crop.GENERAL) stringResource(R.string.ph_most_crops) else crop.label.lowercase()
    val bandName = if (crop == Crop.GENERAL) stringResource(R.string.ph_band_target) else stringResource(R.string.ph_band_crop, crop.singular.lowercase())

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack, Modifier.align(Alignment.CenterStart))
            Text(stringResource(R.string.soil_ph), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            CircleIconButton(Icons.Outlined.Info, stringResource(R.string.cd_about_ph), { showInfo = true }, Modifier.align(Alignment.CenterEnd))
        }
        Spacer(Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.Top) {
            Text(
                SensorFormat.value(Sensor.PH, reading.ph),
                fontFamily = ValueFont, fontSize = 88.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-4).sp, lineHeight = 88.sp
            )
            Spacer(Modifier.width(12.dp))
            StatusPill(
                result.status.label,
                if (result.status == ValueStatus.OPTIMAL) Tone.GOOD else Tone.FAIR,
                Modifier.padding(top = 16.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(placement(result.status), phWords(reading.ph), cropName, SensorFormat.range(Sensor.PH, target)),
            fontSize = 18.sp, lineHeight = 25.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            listOfNotNull(plot, Dates.withTime(reading.timestamp)).joinToString(" · "),
            fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
            PhScale(reading.ph, target, if (crop == Crop.GENERAL) stringResource(R.string.ph_target) else stringResource(R.string.ph_crop_target, crop.singular, crop.singular.lowercase()))
        }
        Spacer(Modifier.height(16.dp))

        LinangCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ph_trend_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                SegmentedToggle(listOf(stringResource(R.string.recent), stringResource(R.string.season)), range, { range = it })
            }
            Spacer(Modifier.height(16.dp))
            TrendChart(
                points = shown.map { TrendPoint(it.timestamp, it.ph) },
                band = target,
                yLabel = { "%.1f".format(Locale.US, it) }
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (shown.size < 2) stringResource(R.string.ph_only_one, plot ?: stringResource(R.string.this_plot), bandName)
                else stringResource(R.string.ph_shaded, bandName),
                fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))

        LinangCard {
            Text(stringResource(R.string.what_this_means), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            val good = Linang.colors.good
            val warn = Linang.colors.fairAccent
            if (crop == Crop.GENERAL) {
                Point(Icons.Filled.Check, good, stringResource(R.string.ph_most_take_up, SensorFormat.value(Sensor.PH, target.min), SensorFormat.value(Sensor.PH, target.max)))
            } else {
                Point(Icons.Filled.Check, good, stringResource(R.string.ph_crop_take_up, crop.singular, SensorFormat.value(Sensor.PH, target.min), SensorFormat.value(Sensor.PH, target.max), crop.singular.lowercase()))
            }
            if (result.status != ValueStatus.OPTIMAL) {
                val advice = SoilScore.evaluate(reading, crop).advice.first { it.sensor == Sensor.PH }
                Point(Icons.Outlined.ErrorOutline, warn, advice.body)
            }
            val trend = trendLine(recent, target, plot, withAdvice = result.status == ValueStatus.OPTIMAL)
            Point(trend.icon, if (trend.icon == Icons.AutoMirrored.Outlined.TrendingFlat) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary, trend.text)
            Point(Icons.Outlined.Schedule, MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.ph_retest_rain))
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.got_it)) } },
            title = { Text(stringResource(R.string.ph_about_title)) },
            text = {
                Text(
                    stringResource(R.string.ph_about_body)
                )
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

@Composable
private fun Point(icon: ImageVector, tint: Color, text: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = tint, modifier = Modifier.padding(top = 1.dp).size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text, fontSize = 17.sp, lineHeight = 24.sp)
    }
}

private fun phWords(ph: Float): String = when {
    ph < 5.0f -> L10n.s(R.string.ph_strong_acid)
    ph < 5.6f -> L10n.s(R.string.ph_mod_acid)
    ph < 6.6f -> L10n.s(R.string.ph_slight_acid)
    ph <= 7.3f -> L10n.s(R.string.ph_neutral)
    ph < 7.9f -> L10n.s(R.string.ph_slight_alk)
    ph < 8.5f -> L10n.s(R.string.ph_mod_alk)
    else -> L10n.s(R.string.ph_strong_alk)
}

private fun placement(s: ValueStatus) = when (s) {
    ValueStatus.OPTIMAL -> R.string.ph_inside
    ValueStatus.LOW -> R.string.ph_below
    ValueStatus.HIGH -> R.string.ph_above
}


private data class Trend(val icon: ImageVector, val text: String)

/** One line about how pH has moved over the recent readings, with what to do about it. */
/** [withAdvice] is false when the out-of-range advice is already shown, so we don't repeat it. */
private fun trendLine(recent: List<SoilReading>, target: TargetRange, plot: String?, withAdvice: Boolean): Trend {
    if (recent.size < 2) {
        return Trend(
            Icons.AutoMirrored.Outlined.TrendingFlat,
            L10n.s(R.string.ph_first, plot ?: L10n.s(R.string.this_plot))
        )
    }
    val first = recent.first().ph
    val last = recent.last().ph
    val delta = last - first
    val n = recent.size
    val amount = "%.1f".format(Locale.US, abs(delta))
    return when {
        abs(delta) < 0.2f -> Trend(Icons.AutoMirrored.Outlined.TrendingFlat, L10n.s(R.string.ph_steady, n))
        delta > 0 -> Trend(
            Icons.AutoMirrored.Outlined.TrendingUp,
            L10n.s(R.string.ph_risen, amount, n) +
                if (!withAdvice) "" else L10n.s(if (last > target.max) R.string.ph_adv_stop_lime else R.string.ph_adv_hold_lime)
        )
        else -> Trend(
            Icons.AutoMirrored.Outlined.TrendingDown,
            L10n.s(R.string.ph_dropped, amount, n) +
                if (!withAdvice) "" else L10n.s(if (last < target.min) R.string.ph_adv_add_lime else R.string.ph_adv_easy)
        )
    }
}

// 0 → 14, red through yellow and green to deep blue, as in the design.
private val PhColors = listOf(
    0xFFC0441A, 0xFFD4581C, 0xFFE06E2A, 0xFFE8873F, 0xFFEDA25E, 0xFFF0C080, 0xFFEFD9A6,
    0xFFD3E2B5, 0xFFA9D6B8, 0xFF83C8B8, 0xFF5EAABD, 0xFF4686B4, 0xFF3A68A6, 0xFF344E94
).map { Color(it) }

/** 0–14 colour scale with the crop's target bracketed above and a marker at the reading. */
@Composable
private fun PhScale(ph: Float, target: TargetRange, targetLabel: String) {
    val ink = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val good = Linang.colors.good
    Column {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = maxWidth
            val centre = w * ((target.min + target.max) / 2f / 14f)
            Row(
                Modifier.offset(x = (centre - 60.dp).coerceIn(0.dp, w - 120.dp)).width(120.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(targetLabel, color = good, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(40.dp)) {
            val segH = 16.dp.toPx()
            val segY = size.height - segH - 4.dp.toPx()
            val gap = 3.dp.toPx()
            val segW = (size.width - gap * 13) / 14
            PhColors.forEachIndexed { i, c ->
                val x = i * (segW + gap)
                val r = if (i == 0 || i == 13) segH / 2 else 2.dp.toPx()
                drawRoundRect(c, Offset(x, segY), Size(segW, segH), CornerRadius(r, r))
            }
            fun xOf(v: Float) = (v / 14f).coerceIn(0f, 1f) * size.width
            // Target bracket
            val bx0 = xOf(target.min)
            val bx1 = xOf(target.max)
            val by = segY - 8.dp.toPx()
            val sw = 2.dp.toPx()
            drawLine(good, Offset(bx0, by), Offset(bx1, by), sw, StrokeCap.Round)
            drawLine(good, Offset(bx0, by), Offset(bx0, by + 6.dp.toPx()), sw, StrokeCap.Round)
            drawLine(good, Offset(bx1, by), Offset(bx1, by + 6.dp.toPx()), sw, StrokeCap.Round)
            // Marker
            val mx = xOf(ph)
            val mw = 6.dp.toPx()
            val mh = segH + 14.dp.toPx()
            val my = segY - 7.dp.toPx()
            drawRoundRect(surface, Offset(mx - mw / 2 - 2.dp.toPx(), my - 2.dp.toPx()), Size(mw + 4.dp.toPx(), mh + 4.dp.toPx()), CornerRadius(mw))
            drawRoundRect(ink, Offset(mx - mw / 2, my), Size(mw, mh), CornerRadius(mw / 2))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            val style = MaterialTheme.colorScheme.onSurfaceVariant
            Text(stringResource(R.string.ph_scale_acid), fontSize = 15.sp, color = style, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.ph_scale_neutral), fontSize = 15.sp, color = style)
            Text(stringResource(R.string.ph_scale_alk), fontSize = 15.sp, color = style, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
}
