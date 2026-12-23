package com.soiltester.ui.screens.inbox

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import com.soiltester.L10n
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.AppNotification
import com.soiltester.data.model.NotificationKind
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Screen 15 · Notifications. */
@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onOpen: (AppNotification) -> Unit
) {
    BackHandler(onBack = onBack)
    val unread = notifications.filter { !it.read }
    val earlier = notifications.filter { it.read }

    val newLabel = stringResource(R.string.new_label)
    val earlierLabel = stringResource(R.string.earlier)
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 12.dp, bottom = 24.dp)
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack, Modifier.align(Alignment.CenterStart))
                Text(stringResource(R.string.notifications), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (unread.isEmpty()) stringResource(R.string.no_new_notifs) else stringResource(R.string.n_new, unread.size),
                    fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
                )
                if (unread.isNotEmpty()) TextLink(stringResource(R.string.mark_all_read), onMarkAllRead)
            }
        }
        if (notifications.isEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                LinangCard {
                    Text(stringResource(R.string.all_caught_up), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.notifs_empty_body),
                        fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        listOf(newLabel to unread, earlierLabel to earlier).forEach { (label, list) ->
            if (list.isEmpty()) return@forEach
            item(key = label) {
                SectionLabel(label, Modifier.padding(start = 4.dp, top = 24.dp, bottom = 12.dp))
                LinangCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
                    list.forEachIndexed { i, n ->
                        if (i > 0) Hairline()
                        Row(n, onClick = { onOpen(n) })
                    }
                }
            }
        }
    }
}

private data class KindStyle(val icon: ImageVector, val tint: Color, val container: Color)

@Composable
private fun style(kind: NotificationKind) = when (kind) {
    NotificationKind.RETEST -> KindStyle(Icons.Outlined.Schedule, Linang.colors.water, Linang.colors.water.copy(alpha = 0.12f))
    NotificationKind.NEEDS_CARE -> KindStyle(Icons.Outlined.ErrorOutline, Linang.colors.care, Linang.colors.careContainer)
    NotificationKind.SYNCED -> KindStyle(Icons.Outlined.CloudDone, Linang.colors.good, Linang.colors.goodContainer)
    NotificationKind.WEEKLY -> KindStyle(Icons.Outlined.BarChart, MaterialTheme.colorScheme.onSurface, Linang.colors.track)
    NotificationKind.CALIBRATION -> KindStyle(Icons.Outlined.Science, Linang.colors.fair, Linang.colors.fairContainer)
}

@Composable
private fun Row(n: AppNotification, onClick: () -> Unit) {
    val st = style(n.kindInfo)
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(st.container),
                contentAlignment = Alignment.Center
            ) { Icon(st.icon, null, tint = st.tint, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        n.title, fontSize = 18.sp, lineHeight = 23.sp,
                        fontWeight = if (n.read) FontWeight.SemiBold else FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(whenText(n.createdAt), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    if (!n.read) {
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.padding(top = 7.dp).size(9.dp).clip(CircleShape).background(Linang.colors.water))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(n.body, fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** "8:00 AM" today, "Yesterday", a weekday within the week, otherwise "2 Dec". */
private fun whenText(ts: Long): String {
    val days = com.soiltester.ui.components.Dates.dayDiff(ts)
    val loc = Locale.getDefault()
    return when {
        days <= 0 -> SimpleDateFormat("h:mm a", loc).format(Date(ts))
        days == 1 -> L10n.s(R.string.date_yesterday)
        days < 7 -> SimpleDateFormat("EEE", loc).format(Date(ts))
        else -> SimpleDateFormat("d MMM", loc).format(Date(ts))
    }
}
