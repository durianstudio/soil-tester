package com.soiltester.ui.screens.history

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import com.soiltester.L10n
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.Crop
import com.soiltester.data.model.Evaluation
import com.soiltester.data.model.Grade
import com.soiltester.data.model.Plot
import com.soiltester.data.model.SoilReading
import com.soiltester.data.model.SoilScore
import com.soiltester.ui.components.*
import com.soiltester.ui.screens.plots.gradeTone
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** A saved reading with the plot and crop it was judged against. */
data class TestEntry(val reading: SoilReading, val plotName: String?, val crop: Crop) {
    val evaluation: Evaluation by lazy { SoilScore.evaluate(reading, crop) }
    val title: String get() = (plotName ?: L10n.s(R.string.no_plot)).let { if (crop == Crop.GENERAL) it else L10n.s(R.string.plot_crop, it, crop.label) }

    companion object {
        /** Joins readings to their plots. The reading's own crop wins: it's what it was judged against when saved. */
        fun build(readings: List<SoilReading>, plots: List<Plot>): List<TestEntry> {
            val byId = plots.associateBy { it.id }
            return readings.map { r ->
                val plot = r.plotId?.let { byId[it] }
                TestEntry(r, plot?.name ?: r.label, r.crop?.let { Crop.fromId(it) } ?: plot?.cropInfo ?: Crop.GENERAL)
            }
        }
    }
}

/** Screen 5 · History. */
@Composable
fun HistoryScreen(
    entries: List<TestEntry>,
    plots: List<Plot>,
    gardenName: String?,
    onOpen: (SoilReading) -> Unit,
    onOpenMap: () -> Unit,
    onTakeReading: () -> Unit
) {
    // "all", "none" (readings not tied to a plot) or a plot id.
    var filter by rememberSaveable { mutableStateOf("all") }
    val allLabel = stringResource(R.string.all)
    val noPlotLabel = stringResource(R.string.no_plot)
    val chips = remember(entries, plots, allLabel) {
        val tested = entries.mapNotNull { it.reading.plotId }.distinct() // newest first
        buildList {
            add("all" to allLabel)
            tested.forEach { id -> plots.firstOrNull { it.id == id }?.let { add("$id" to it.name) } }
            if (entries.any { it.reading.plotId == null }) add("none" to noPlotLabel)
        }
    }
    // A plot whose readings were all deleted drops out of the chips; fall back to All.
    val active = if (chips.any { it.first == filter }) filter else "all"
    val shown = remember(entries, active) {
        when (active) {
            "all" -> entries
            "none" -> entries.filter { it.reading.plotId == null }
            else -> entries.filter { it.reading.plotId == active.toLongOrNull() }
        }
    }
    val groups = remember(shown) { shown.groupBy { periodOf(it.reading.timestamp) }.toList() }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item {
            Row(Modifier.padding(horizontal = ScreenPadding), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.history), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(gardenName, stringResource(R.string.all_soil_tests)).joinToString(" · "),
                        fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CircleIconButton(Icons.Outlined.Place, stringResource(R.string.cd_show_on_map), onOpenMap, Modifier.size(56.dp))
            }
        }

        if (entries.isEmpty()) {
            item {
                LinangCard(Modifier.padding(horizontal = ScreenPadding).padding(top = 20.dp)) {
                    Text(stringResource(R.string.no_tests_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.no_tests_body),
                        fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(stringResource(R.string.take_a_reading), onTakeReading, icon = PulseIcon)
                }
            }
            return@LazyColumn
        }

        item { Stats(shown, Modifier.padding(horizontal = ScreenPadding).padding(top = 20.dp)) }

        if (chips.size > 2) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ScreenPadding),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 20.dp)
                ) {
                    items(chips, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = active == key,
                            onClick = { filter = key },
                            label = {
                                Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp))
                            },
                            shape = RoundedCornerShape(50),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true, selected = active == key,
                                borderColor = MaterialTheme.colorScheme.outline, selectedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        groups.forEach { (period, list) ->
            item(key = "h-$period") {
                SectionLabel(period, Modifier.padding(start = ScreenPadding + 4.dp, top = 28.dp, bottom = 12.dp))
            }
            item(key = "g-$period") {
                LinangCard(
                    Modifier.padding(horizontal = ScreenPadding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    list.forEachIndexed { i, e ->
                        if (i > 0) Hairline()
                        TestRow(e, onClick = { onOpen(e.reading) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Stats(shown: List<TestEntry>, modifier: Modifier) {
    LinangCard(modifier, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
        Row {
            Stat(stringResource(R.string.tests_shown), "${shown.size}", Modifier.weight(1f))
            Stat(
                stringResource(R.string.avg_score),
                if (shown.isEmpty()) "–" else "${shown.map { it.evaluation.score }.average().toInt()}",
                Modifier.weight(1f)
            )
            Stat(
                stringResource(R.string.last_test),
                shown.firstOrNull()?.let { Dates.tested(it.reading.timestamp).substringBefore(",").replaceFirstChar { c -> c.uppercase() } } ?: "–",
                Modifier.weight(1f), big = false
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, big: Boolean = true) {
    Column(modifier) {
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = if (big) 30.sp else 20.sp, fontWeight = FontWeight.Bold, modifier = if (big) Modifier else Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun TestRow(e: TestEntry, onClick: () -> Unit) {
    val eval = e.evaluation
    val tone = gradeTone(eval.grade)
    Surface(onClick = onClick, color = androidx.compose.ui.graphics.Color.Transparent, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(eval.score, eval.grade)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(e.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append(Dates.withTime(e.reading.timestamp) + " · ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = toneColor(tone), fontWeight = FontWeight.Medium))
                        append(SoilScore.headline(eval))
                        pop()
                    },
                    fontSize = 16.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ScoreRing(score: Int, grade: Grade, size: androidx.compose.ui.unit.Dp = 60.dp) {
    val color = when (grade) {
        Grade.FAIR -> com.soiltester.ui.theme.Linang.colors.fairAccent
        else -> toneColor(gradeTone(grade))
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = 3.5.dp.toPx()
            drawCircle(color, radius = this.size.minDimension / 2 - w / 2, style = Stroke(w))
        }
        Text("$score", fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

/** "This week", "Last week", "Earlier in October", then "September", or "December 2025" for older years. */
private fun periodOf(ts: Long): String {
    val now = Calendar.getInstance()
    val weekStart = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
        if (after(now)) add(Calendar.WEEK_OF_YEAR, -1)
    }
    val lastWeekStart = (weekStart.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, -1) }
    val t = Calendar.getInstance().apply { timeInMillis = ts }
    val month = SimpleDateFormat("MMMM", Locale.getDefault()).format(Date(ts))
    return when {
        ts >= weekStart.timeInMillis -> L10n.s(R.string.this_week)
        ts >= lastWeekStart.timeInMillis -> L10n.s(R.string.last_week)
        t.get(Calendar.YEAR) == now.get(Calendar.YEAR) && t.get(Calendar.MONTH) == now.get(Calendar.MONTH) -> L10n.s(R.string.earlier_in, month)
        t.get(Calendar.YEAR) == now.get(Calendar.YEAR) -> month
        else -> "$month ${t.get(Calendar.YEAR)}"
    }
}
