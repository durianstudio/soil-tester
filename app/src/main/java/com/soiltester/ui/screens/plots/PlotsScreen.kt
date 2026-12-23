package com.soiltester.ui.screens.plots

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.soiltester.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.Grade
import com.soiltester.data.model.PlotSummary
import com.soiltester.data.model.SoilScore
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang

/** Screen 7 · Plots. */
@Composable
fun PlotsScreen(
    summaries: List<PlotSummary>,
    gardenName: String?,
    onAddPlot: () -> Unit,
    onOpenPlot: (Long) -> Unit,
    onSeeOnMap: () -> Unit
) {
    var sort by rememberSaveable { mutableIntStateOf(0) } // 0 = recently tested, 1 = needs care first
    val needsCare = summaries.filter { it.evaluation?.grade == Grade.NEEDS_CARE }
    val sorted = remember(summaries, sort) {
        if (sort == 0) summaries.sortedWith(compareByDescending<PlotSummary> { it.latest?.timestamp ?: Long.MIN_VALUE })
        else summaries.sortedWith(compareBy<PlotSummary> { it.evaluation?.score ?: Int.MAX_VALUE }.thenBy { it.plot.name })
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.plots_title), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(gardenName, pluralStringResource(R.plurals.plots_count, summaries.size, summaries.size)).joinToString(" · "),
                        fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FloatingActionButton(
                    onClick = onAddPlot,
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier.size(56.dp)
                ) { Icon(Icons.Filled.Add, stringResource(R.string.add_a_plot)) }
            }
        }

        if (summaries.isEmpty()) {
            item { EmptyPlots(onAddPlot) }
            return@LazyColumn
        }

        if (needsCare.isNotEmpty()) {
            item { NeedsCareBanner(needsCare, onSeeOnMap) }
        }

        item {
            SegmentedToggle(
                listOf(stringResource(R.string.recently_tested), stringResource(R.string.needs_care_first)), sort, { sort = it },
                Modifier.fillMaxWidth(), fill = true
            )
        }

        items(sorted, key = { it.plot.id }) { s -> PlotCard(s, onClick = { onOpenPlot(s.plot.id) }) }
    }
}

@Composable
private fun NeedsCareBanner(needsCare: List<PlotSummary>, onSeeOnMap: () -> Unit) {
    val fg = Linang.colors.care
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Linang.colors.careContainer)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = fg, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                pluralStringResource(R.plurals.plots_need_care, needsCare.size, needsCare.size),
                color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold
            )
            Text(
                if (needsCare.size == 1) {
                    val s = needsCare.first()
                    stringResource(R.string.plot_crop, s.plot.name, SoilScore.headline(s.evaluation!!))
                } else needsCare.joinToString(", ") { it.plot.name },
                color = fg, fontSize = 15.sp, maxLines = 2
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.see_on_map), color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onSeeOnMap).padding(6.dp)
        )
    }
}

@Composable
fun gradeTone(g: Grade?) = when (g) {
    Grade.GOOD -> Tone.GOOD
    Grade.FAIR -> Tone.FAIR
    Grade.NEEDS_CARE -> Tone.CARE
    null -> Tone.NEUTRAL
}

@Composable
private fun PlotCard(s: PlotSummary, onClick: () -> Unit) {
    val eval = s.evaluation
    val tone = gradeTone(eval?.grade)
    LinangCard(onClick = onClick, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
        Row {
            Column(Modifier.weight(1f)) {
                Text(s.plot.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(s.plot.subtitle, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (eval != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("${eval.score}", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    StatusPill(eval.grade.label, tone)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                val latest = s.latest
                Text(
                    if (latest != null) stringResource(R.string.tested_when, Dates.tested(latest.timestamp)) else stringResource(R.string.not_tested_yet),
                    fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    when {
                        eval != null -> SoilScore.headline(eval)
                        else -> stringResource(R.string.tap_to_test)
                    },
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    color = if (eval != null) toneColor(tone) else MaterialTheme.colorScheme.primary
                )
                s.plot.retestDueAt?.let {
                    Text(stringResource(R.string.retest_due, Dates.day(it)), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ScoreBars(s.recentScores(), tone)
        }
    }
}

/** Last few scores as bars, oldest first; only the newest is coloured. */
@Composable
private fun ScoreBars(scores: List<Int>, tone: Tone) {
    if (scores.isEmpty()) return
    val old = Linang.colors.goodBand.copy(alpha = 0.55f)
    val latest = when (tone) {
        Tone.FAIR -> Linang.colors.fairAccent
        else -> toneColor(tone)
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        scores.forEachIndexed { i, score ->
            val h = (20 + 32 * (score / 100f)).dp
            Box(
                Modifier
                    .width(14.dp)
                    .height(h)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (i == scores.lastIndex) latest else old)
            )
        }
    }
}

@Composable
private fun EmptyPlots(onAddPlot: () -> Unit) {
    LinangCard {
        Text(stringResource(R.string.no_plots_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.no_plots_body),
            fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(stringResource(R.string.add_a_plot), onAddPlot, icon = Icons.Filled.Add)
    }
}
