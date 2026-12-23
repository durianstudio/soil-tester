package com.soiltester.ui.screens.plots

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.soiltester.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.*
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang

/** Screen 10 · Results for a plot: its latest reading, focused on the biggest problem. */
@Composable
fun PlotResultsScreen(
    summary: PlotSummary,
    useFahrenheit: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    /** Re-test reminders are on in Settings; when off the reminder button is hidden. */
    remindersOn: Boolean,
    onRemind: (days: Int) -> Unit,
    onCancelReminder: () -> Unit,
    onTestNow: () -> Unit
) {
    BackHandler(onBack = onBack)
    val plot = summary.plot
    val crop = plot.cropInfo
    val reading = summary.latest
    val eval = summary.evaluation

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
            Text(stringResource(R.string.results_title), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (reading != null) CircleIconButton(Icons.Outlined.IosShare, stringResource(R.string.cd_share_report), onShare)
                CircleIconButton(Icons.Outlined.Edit, stringResource(R.string.edit_plot), onEdit)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.plot_crop, plot.name, crop.label), fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
        Spacer(Modifier.height(4.dp))

        if (reading == null || eval == null) {
            Text(plot.subtitle, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            LinangCard {
                Text(stringResource(R.string.not_tested_yet), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.plot_not_tested_body, crop.label.lowercase()),
                    fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.test_this_plot), onTestNow, icon = PulseIcon)
            return@Column
        }

        Text(
            pluralStringResource(R.plurals.results_sub, Sensor.entries.size, Dates.withTime(reading.timestamp), Sensor.entries.size),
            fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        val problems = eval.results.filter { it.status != ValueStatus.OPTIMAL }.sortedByDescending { it.severity }
        val worst = problems.firstOrNull()
        ScoreCard(eval, problems)
        Spacer(Modifier.height(16.dp))

        val fix = worst?.let {
            val npkFine = listOf(Sensor.NITROGEN, Sensor.PHOSPHORUS, Sensor.POTASSIUM)
                .all { s -> eval.of(s).status == ValueStatus.OPTIMAL }
            FixGuide.fix(it, npkFine)
        }
        if (worst != null && fix != null) {
            FocusCard(worst, crop, fix, summary.readings, useFahrenheit)
            Spacer(Modifier.height(16.dp))
            FixCard(fix)
        } else {
            LinangCard {
                Row(verticalAlignment = Alignment.Top) {
                    IconTile(Icons.Outlined.CheckCircle, Tone.GOOD)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(stringResource(R.string.all_in_range_title), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.plot_good_body, crop.label.lowercase()),
                            fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        OtherReadings(eval.results.filter { it.sensor != worst?.sensor }, useFahrenheit, if (worst == null) stringResource(R.string.readings) else stringResource(R.string.other_readings))
        Spacer(Modifier.height(20.dp))

        val due = plot.retestDueAt
        if (due == null && remindersOn) {
            PrimaryButton(stringResource(R.string.remind_retest), { onRemind(fix?.retestDays ?: FixGuide.ROUTINE_RETEST_DAYS) })
        } else if (due != null) {
            SecondaryButton(stringResource(R.string.reminder_set, Dates.day(due)), onCancelReminder, Modifier.fillMaxWidth())
        } else {
            // Reminders are off, so testing again is the main action.
            PrimaryButton(stringResource(R.string.test_this_plot_now), onTestNow)
            return@Column
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink(stringResource(R.string.test_this_plot_now), onTestNow)
        }
    }
}

private fun sensorIcon(s: Sensor): ImageVector = when (s) {
    Sensor.MOISTURE -> Icons.Outlined.WaterDrop
    Sensor.TEMPERATURE -> Icons.Outlined.Thermostat
    Sensor.PH -> Icons.Outlined.Science
    Sensor.EC -> Icons.Outlined.Bolt
    else -> Icons.Outlined.Eco
}

@Composable
private fun IconTile(icon: ImageVector, tone: Tone) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(toneContainer(tone)),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = toneColor(tone), modifier = Modifier.size(24.dp)) }
}

@Composable
private fun ScoreCard(eval: Evaluation, problems: List<SensorResult>) {
    val onColor = MaterialTheme.colorScheme.onPrimary
    val container = when (eval.grade) {
        Grade.GOOD -> MaterialTheme.colorScheme.primary
        Grade.FAIR -> Linang.colors.fairAccent
        Grade.NEEDS_CARE -> Linang.colors.care
    }
    val total = eval.results.size
    val sentence = when (problems.size) {
        0 -> stringResource(R.string.plot_all_fine, total, eval.crop.label.lowercase())
        1 -> stringResource(R.string.plot_one_problem, eval.inRange, total, problems[0].sensor.shortLabel, problems[0].sensor.inSentence)
        2 -> stringResource(R.string.plot_two_problems, eval.inRange, total, problems[0].sensor.shortLabel, problems[1].sensor.inSentence)
        else -> stringResource(R.string.plot_many_problems, eval.inRange, total, problems[0].sensor.shortLabel, problems[0].sensor.inSentence)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(container).padding(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.soil_health_caps), color = onColor.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 52.sp, fontWeight = FontWeight.Bold)) { append("${eval.score}") }
                    withStyle(SpanStyle(fontSize = 18.sp)) { append(stringResource(R.string.score_grade, eval.grade.label)) }
                },
                color = onColor
            )
            Spacer(Modifier.height(4.dp))
            Text(sentence, color = onColor.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 21.sp)
        }
        Spacer(Modifier.width(16.dp))
        ProgressRing(eval.score / 100f, onColor, size = 72.dp, stroke = 8.dp, trackColor = onColor.copy(alpha = 0.2f), fill = Color.Transparent)
    }
}

@Composable
private fun FocusCard(
    r: SensorResult,
    crop: Crop,
    fix: Fix,
    readings: List<SoilReading>,
    useFahrenheit: Boolean
) {
    val tone = if (r.severity > 0.25f) Tone.CARE else Tone.FAIR
    LinangCard {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(sensorIcon(r.sensor), tone)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(FixGuide.headline(r, crop), fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
                Spacer(Modifier.height(4.dp))
                val range = SensorFormat.range(r.sensor, r.target, useFahrenheit)
                Text(
                    if (crop == Crop.GENERAL) stringResource(R.string.most_crops_best, range, fix.why)
                    else stringResource(R.string.crop_best, crop.singular, range, fix.why, crop.singular.lowercase()),
                    fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        val isPh = r.sensor == Sensor.PH
        val lo = if (isPh) 4f else null
        val hi = if (isPh) 9f else null
        val dot = if (tone == Tone.CARE) Linang.colors.care else Linang.colors.fairAccent
        RangeBar(r.value, r.target.min, r.target.max, dot, domainMin = lo, domainMax = hi)
        Spacer(Modifier.height(8.dp))
        Row {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            if (isPh) Text(stringResource(R.string.scale_acidic_4), fontSize = 14.sp, color = muted)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.target_range, SensorFormat.range(r.sensor, r.target, useFahrenheit)), fontSize = 14.sp, color = muted)
            Spacer(Modifier.weight(1f))
            if (isPh) Text(stringResource(R.string.scale_alkaline_9), fontSize = 14.sp, color = muted)
        }

        // Last few tests of this sensor, oldest first.
        val history = readings.take(4).reversed().map { r.sensor.of(it) }
        if (history.size >= 2) {
            Spacer(Modifier.height(16.dp))
            val diffs = history.zipWithNext { a, b -> b - a }
            val (icon, word) = when {
                diffs.all { it < 0 } -> Icons.AutoMirrored.Outlined.TrendingDown to stringResource(R.string.trend_falling, history.size)
                diffs.all { it > 0 } -> Icons.AutoMirrored.Outlined.TrendingUp to stringResource(R.string.trend_rising, history.size)
                else -> Icons.AutoMirrored.Outlined.TrendingFlat to stringResource(R.string.trend_last, history.size)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, tint = toneColor(tone), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    buildAnnotatedString {
                        append("$word: ")
                        withStyle(SpanStyle(fontFamily = ValueFont, fontWeight = FontWeight.Bold)) {
                            append(history.joinToString(" → ") { SensorFormat.value(r.sensor, it, useFahrenheit) })
                        }
                    },
                    fontSize = 15.sp, lineHeight = 22.sp
                )
            }
        }
    }
}

@Composable
private fun FixCard(fix: Fix) {
    LinangCard {
        Text(stringResource(R.string.how_to_fix), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        fix.steps.forEachIndexed { i, step ->
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(step.lead) }
                        if (step.detail.isNotEmpty()) append(" ${step.detail}")
                    },
                    fontSize = 17.sp, lineHeight = 24.sp
                )
            }
        }
    }
}

@Composable
private fun OtherReadings(results: List<SensorResult>, useFahrenheit: Boolean, title: String) {
    LinangCard(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        results.forEach { r ->
            Hairline()
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.sensor.label, fontSize = 17.sp)
                    Text(
                        stringResource(R.string.target_range, SensorFormat.range(r.sensor, r.target, useFahrenheit)),
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    SensorFormat.withUnit(r.sensor, r.value, useFahrenheit).let {
                        if (r.sensor == Sensor.EC) SensorFormat.value(r.sensor, r.value) else it
                    },
                    fontFamily = ValueFont, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(10.dp))
                StatusPill(
                    if (r.status == ValueStatus.OPTIMAL) stringResource(R.string.ok) else r.status.label,
                    if (r.status == ValueStatus.OPTIMAL) Tone.GOOD else Tone.FAIR
                )
            }
        }
    }
}
