package com.soiltester.ui.screens.inbox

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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.ui.components.*
import com.soiltester.ui.screens.history.ScoreRing
import com.soiltester.ui.screens.history.TestEntry
import com.soiltester.ui.theme.Linang

/** Screen 14 · Offline: readings saved on the phone, waiting to sync. */
@Composable
fun OfflineScreen(
    online: Boolean,
    waiting: List<TestEntry>,
    syncing: Boolean,
    /** Shown with a back button when opened from Settings; null on Measure after saving. */
    onBack: (() -> Unit)?,
    onSync: () -> Unit,
    onTakeAnother: () -> Unit
) {
    if (onBack != null) BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        if (onBack != null) {
            Box(Modifier.fillMaxWidth()) {
                CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack, Modifier.align(Alignment.CenterStart))
                Text(stringResource(R.string.sync), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            }
            Spacer(Modifier.height(16.dp))
        }

        // Status banner
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (online) Linang.colors.goodContainer else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.Top
        ) {
            val fg = if (online) Linang.colors.good else MaterialTheme.colorScheme.onSurface
            Icon(if (online) Icons.Outlined.Cloud else Icons.Outlined.CloudOff, null, tint = fg, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(if (online) stringResource(R.string.youre_online) else stringResource(R.string.youre_offline), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = fg)
                Text(
                    when {
                        !online -> stringResource(R.string.offline_body)
                        waiting.isEmpty() -> stringResource(R.string.online_all_backed)
                        else -> stringResource(R.string.online_will_sync)
                    },
                    fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(24.dp))

        Text(
            when (waiting.size) {
                0 -> stringResource(R.string.all_readings_synced)
                else -> pluralStringResource(R.plurals.readings_waiting, waiting.size, waiting.size)
            },
            fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp
        )
        Spacer(Modifier.height(16.dp))

        if (waiting.isNotEmpty()) {
            LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
                waiting.take(20).forEachIndexed { i, e ->
                    if (i > 0) Hairline()
                    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        ScoreRing(e.evaluation.score, e.evaluation.grade)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.title, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(Dates.withTime(e.reading.timestamp), fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(stringResource(R.string.on_phone), Tone.NEUTRAL)
                    }
                }
                if (waiting.size > 20) {
                    Hairline()
                    Text(
                        stringResource(R.string.and_n_more, waiting.size - 20), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        LinangCard {
            Text(stringResource(R.string.works_without_signal), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Bullet(Icons.Outlined.Check, Linang.colors.good, stringResource(R.string.offline_b1))
            Bullet(Icons.Outlined.Check, Linang.colors.good, stringResource(R.string.offline_b2))
            Bullet(Icons.Outlined.Schedule, MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.offline_b3))
        }
        Spacer(Modifier.height(20.dp))

        if (waiting.isNotEmpty()) {
            PrimaryButton(
                when {
                    syncing -> stringResource(R.string.syncing)
                    online -> stringResource(R.string.sync_now)
                    else -> stringResource(R.string.try_sync_now)
                },
                onSync, enabled = !syncing
            )
            Spacer(Modifier.height(4.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink(stringResource(R.string.take_another), onTakeAnother)
        }
    }
}

@Composable
private fun Bullet(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, text: String) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = tint, modifier = Modifier.padding(top = 2.dp).size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
