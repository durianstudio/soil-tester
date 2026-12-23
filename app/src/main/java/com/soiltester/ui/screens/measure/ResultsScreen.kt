package com.soiltester.ui.screens.measure

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.soiltester.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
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
import com.soiltester.reading.ReadingSession
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import java.util.Locale

/** Screen 3 · Results for the reading that just finished (not yet saved). */
@Composable
fun ResultsScreen(
    session: ReadingSession,
    useFahrenheit: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onOpenPh: () -> Unit,
    /** Set for a reading opened from History: replaces Save with Delete. */
    onDelete: (() -> Unit)? = null,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState()
) {
    BackHandler(onBack = onBack)
    val reading = session.result ?: return
    val eval = remember(reading, session.crop) { SoilScore.evaluate(reading, session.crop) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(horizontal = ScreenPadding)
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack, Modifier.align(Alignment.CenterStart))
            Text(stringResource(R.string.results_title), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            CircleIconButton(Icons.Outlined.IosShare, stringResource(R.string.cd_share_report), onShare, Modifier.align(Alignment.CenterEnd))
        }
        Spacer(Modifier.height(24.dp))
        Text(session.title, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            pluralStringResource(R.plurals.results_sub, Sensor.entries.size, Dates.withTime(reading.timestamp), Sensor.entries.size),
            fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        ScoreCard(eval)
        Spacer(Modifier.height(28.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.readings), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.targets_for, eval.crop.label), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Linang.colors.good)
        }
        Spacer(Modifier.height(14.dp))

        val tiles = listOf(
            Triple(Sensor.MOISTURE, Icons.Outlined.WaterDrop, Linang.colors.water),
            Triple(Sensor.PH, Icons.Outlined.Science, Linang.colors.heat),
            Triple(Sensor.TEMPERATURE, Icons.Outlined.Thermostat, Linang.colors.heat),
            Triple(Sensor.EC, Icons.Outlined.Bolt, Linang.colors.charge)
        )
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
                pair.forEach { (sensor, icon, tint) ->
                    ReadingTile(
                        eval.of(sensor), icon, tint, useFahrenheit, Modifier.weight(1f).fillMaxHeight(),
                        onClick = if (sensor == Sensor.PH) onOpenPh else null
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        NutrientsCard(eval)
        Spacer(Modifier.height(16.dp))

        if (eval.advice.isEmpty()) {
            AdviceCard(
                Icons.Outlined.CheckCircle, Tone.GOOD,
                stringResource(R.string.all_in_range_title),
                stringResource(R.string.results_good_body, eval.crop.label.lowercase())
            )
        } else {
            eval.advice.take(3).forEach { a ->
                AdviceCard(Icons.Outlined.ErrorOutline, Tone.FAIR, a.title, a.body)
                Spacer(Modifier.height(12.dp))
            }
        }
        Spacer(Modifier.height(20.dp))

        if (onDelete != null) {
            var confirm by remember { mutableStateOf(false) }
            TextLink(
                stringResource(R.string.delete_reading), { confirm = true },
                Modifier.align(Alignment.CenterHorizontally), color = Linang.colors.care
            )
            if (confirm) {
                AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text(stringResource(R.string.delete_reading_q)) },
                    text = { Text(stringResource(R.string.delete_reading_body)) },
                    confirmButton = { TextButton({ confirm = false; onDelete() }) { Text(stringResource(R.string.delete), color = Linang.colors.care) } },
                    dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.cancel)) } }
                )
            }
        } else {
            PrimaryButton(
                text = if (session.saved) stringResource(R.string.saving) else stringResource(R.string.save_to, session.plot ?: stringResource(R.string.snack_history)),
                onClick = onSave,
                enabled = !session.saved
            )
        }
    }
}


private fun gradeTone(g: Grade) = when (g) {
    Grade.GOOD -> Tone.GOOD
    Grade.FAIR -> Tone.FAIR
    Grade.NEEDS_CARE -> Tone.CARE
}

private fun statusTone(s: ValueStatus) = if (s == ValueStatus.OPTIMAL) Tone.GOOD else Tone.FAIR

@Composable
private fun ScoreCard(eval: Evaluation) {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val container = when (eval.grade) {
        Grade.GOOD -> MaterialTheme.colorScheme.primary
        Grade.FAIR -> Linang.colors.fairAccent
        Grade.NEEDS_CARE -> Linang.colors.care
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(container)
            .padding(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.soil_health_caps), color = onPrimary.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 52.sp, fontWeight = FontWeight.Bold)) { append("${eval.score}") }
                    withStyle(SpanStyle(fontSize = 18.sp)) { append(stringResource(R.string.score_grade, eval.grade.label)) }
                },
                color = onPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.results_in_range, eval.inRange, eval.results.size, eval.crop.label.lowercase()),
                color = onPrimary.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 21.sp
            )
        }
        Spacer(Modifier.width(16.dp))
        ProgressRing(
            progress = eval.score / 100f,
            color = onPrimary,
            size = 72.dp,
            stroke = 8.dp,
            trackColor = onPrimary.copy(alpha = 0.2f),
            fill = Color.Transparent
        )
    }
}

@Composable
private fun ReadingTile(
    r: SensorResult,
    icon: ImageVector,
    tint: Color,
    useFahrenheit: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    LinangCard(modifier, contentPadding = PaddingValues(18.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(r.sensor.shortLabel, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.weight(1f))
            if (onClick != null) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.cd_details), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = ValueFont)) {
                    append(SensorFormat.value(r.sensor, r.value, useFahrenheit))
                }
                withStyle(SpanStyle(fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(" ${SensorFormat.unit(r.sensor, useFahrenheit)}")
                }
            },
            maxLines = 1
        )
        Spacer(Modifier.height(8.dp))
        StatusPill(r.status.label, statusTone(r.status))
        Spacer(Modifier.height(12.dp))
        RangeBar(r.value, r.target.min, r.target.max, dotColor = dotColor(r.status))
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.target_range, SensorFormat.range(r.sensor, r.target, useFahrenheit)),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun dotColor(s: ValueStatus) =
    if (s == ValueStatus.OPTIMAL) MaterialTheme.colorScheme.onSurface else Linang.colors.fairAccent

@Composable
private fun NutrientsCard(eval: Evaluation) {
    LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nutrients_npk), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("ppm", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        listOf(Sensor.NITROGEN to "N", Sensor.PHOSPHORUS to "P", Sensor.POTASSIUM to "K").forEach { (sensor, letter) ->
            val r = eval.of(sensor)
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        append(sensor.shortLabel)
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(" $letter") }
                    },
                    fontSize = 17.sp, modifier = Modifier.weight(1f)
                )
                Text(SensorFormat.value(sensor, r.value), fontFamily = ValueFont, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                StatusPill(r.status.label, statusTone(r.status))
            }
            Spacer(Modifier.height(10.dp))
            RangeBar(r.value, r.target.min, r.target.max, dotColor = dotColor(r.status))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.target_range, SensorFormat.range(sensor, r.target)), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdviceCard(icon: ImageVector, tone: Tone, title: String, body: String) {
    LinangCard(contentPadding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(toneContainer(tone)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = toneColor(tone), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(body, fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
