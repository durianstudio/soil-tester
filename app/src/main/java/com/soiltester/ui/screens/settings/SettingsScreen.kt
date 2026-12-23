package com.soiltester.ui.screens.settings

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.soiltester.R
import com.soiltester.L10n
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.soiltester.data.model.Calibration
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang
import java.util.Calendar

/** Screen 11 · Settings. */
@Composable
fun SettingsScreen(
    connected: Boolean,
    demoProbe: Boolean,
    deviceName: String?,
    calibration: Calibration,
    gardenName: String?,
    gardenPlace: String?,
    useFahrenheit: Boolean,
    darkMode: String,
    /** [L10n.SYSTEM], [L10n.ENGLISH] or [L10n.FILIPINO]. */
    language: String,
    retestReminders: Boolean,
    totalCount: Int,
    unreadNotifications: Int,
    /** Readings not yet backed up; null when not signed in (sync doesn't apply). */
    unsyncedCount: Int?,
    onOpenNotifications: () -> Unit,
    /** This build can reach the web/api; otherwise the account card is hidden. */
    accountsAvailable: Boolean,
    signedIn: Boolean,
    accountName: String?,
    accountEmail: String?,
    onSignIn: () -> Unit,
    onLogOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onOpenSync: () -> Unit,
    onConnect: () -> Unit,
    onCalibratePh: () -> Unit,
    onCalibrateEc: () -> Unit,
    onSetGarden: (name: String?, place: String?) -> Unit,
    onSetFahrenheit: (Boolean) -> Unit,
    onSetDarkMode: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetRetestReminders: (Boolean) -> Unit,
    onBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onRestore: () -> Unit,
    onDeleteAll: () -> Unit
) {
    var editGarden by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLogOut by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // Re-checked on resume, so it updates after the user changes it in system settings.
    var notificationsAllowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 16.dp, bottom = 24.dp)
    ) {
        Text(stringResource(R.string.settings_title), fontSize = 32.sp, fontWeight = FontWeight.Bold)
        if (accountsAvailable) {
            Spacer(Modifier.height(20.dp))
            AccountCard(signedIn, accountName, accountEmail, onSignIn)
        }

        Section(stringResource(R.string.probe))
        SettingsCard {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusDot(
                    if (connected) Linang.colors.good else MaterialTheme.colorScheme.outline,
                    if (connected) Linang.colors.goodContainer else Color.Transparent,
                    Modifier.size(14.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    when {
                        !connected -> stringResource(R.string.not_connected)
                        demoProbe -> stringResource(R.string.demo_probe)
                        else -> stringResource(R.string.connected_usb)
                    },
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (connected) {
                        Text(
                            if (demoProbe) stringResource(R.string.simulated) else deviceName.orEmpty(), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else TextLink(stringResource(R.string.connect), onConnect)
                }
            }
            Hairline()
            NavRow(stringResource(R.string.calibrate_ph), calibrationStatus(calibration.phCalibratedAt), onCalibratePh)
            Hairline()
            NavRow(stringResource(R.string.calibrate_ec), calibrationStatus(calibration.ecCalibratedAt), onCalibrateEc)
        }

        Section(stringResource(R.string.garden_and_units))
        SettingsCard {
            val addName = stringResource(R.string.add_a_name)
            val garden = listOfNotNull(gardenName, gardenPlace).joinToString(" · ").ifEmpty { addName }
            NavRow(stringResource(R.string.garden), null, { editGarden = true }, value = garden)
            Hairline()
            ToggleRow(stringResource(R.string.temperature), listOf("°C", "°F"), if (useFahrenheit) 1 else 0) { onSetFahrenheit(it == 1) }
            Hairline()
            val modes = listOf("system", "light", "dark")
            ToggleRow(stringResource(R.string.theme), listOf(stringResource(R.string.auto), stringResource(R.string.light), stringResource(R.string.dark)), modes.indexOf(darkMode).coerceAtLeast(0)) { onSetDarkMode(modes[it]) }
            Hairline()
            // Language names are written in their own language so anyone can find theirs.
            val langs = listOf(L10n.SYSTEM, L10n.ENGLISH, L10n.FILIPINO)
            ToggleRow(stringResource(R.string.language), listOf(stringResource(R.string.auto), "English", "Filipino"), langs.indexOf(language).coerceAtLeast(0)) { onSetLanguage(langs[it]) }
        }

        Section(stringResource(R.string.alerts_and_sync))
        SettingsCard {
            SwitchRow(
                stringResource(R.string.retest_reminders),
                when {
                    retestReminders && !notificationsAllowed -> stringResource(R.string.notifs_off)
                    else -> stringResource(R.string.retest_reminders_sub)
                },
                retestReminders, onSetRetestReminders,
                subtitleColor = if (retestReminders && !notificationsAllowed) Linang.colors.fair else null
            )
            Hairline()
            NavRow(stringResource(R.string.see_all_notifs), null, onOpenNotifications, badge = {
                if (unreadNotifications > 0) CountBadge("$unreadNotifications", filled = true)
            })
            if (unsyncedCount != null) {
                Hairline()
                NavRow(stringResource(R.string.waiting_to_sync), null, onOpenSync, badge = {
                    CountBadge("$unsyncedCount", filled = false)
                })
            }
        }

        Section(stringResource(R.string.your_readings))
        SettingsCard {
            NavRow(stringResource(R.string.back_up), stringResource(R.string.back_up_sub), onBackup)
            Hairline()
            NavRow(stringResource(R.string.export_csv), stringResource(R.string.export_csv_sub), onExportCsv)
            Hairline()
            NavRow(stringResource(R.string.restore), stringResource(R.string.restore_sub), onRestore)
            if (totalCount > 0) {
                Hairline()
                NavRow(
                    stringResource(R.string.delete_all),
                    pluralStringResource(R.plurals.readings_on_phone, totalCount, totalCount),
                    { confirmDelete = true }, titleColor = Linang.colors.care
                )
            }
        }

        if (signedIn) {
            Spacer(Modifier.height(20.dp))
            LinangCard(onClick = { confirmLogOut = true }, contentPadding = PaddingValues(vertical = 20.dp)) {
                Text(
                    stringResource(R.string.log_out), color = Linang.colors.care, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            Spacer(Modifier.height(8.dp))
            TextLink(
                stringResource(R.string.delete_my_account), onDeleteAccount,
                Modifier.align(Alignment.CenterHorizontally), color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(28.dp))
        Text(
            version?.let { stringResource(R.string.version, it) } ?: "Linang",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    if (editGarden) {
        GardenDialog(gardenName, gardenPlace, onDismiss = { editGarden = false }) { n, p ->
            onSetGarden(n, p)
            editGarden = false
        }
    }

    if (confirmLogOut) {
        AlertDialog(
            onDismissRequest = { confirmLogOut = false },
            title = { Text(stringResource(R.string.log_out_q)) },
            text = { Text(stringResource(R.string.log_out_body)) },
            confirmButton = { TextButton({ confirmLogOut = false; onLogOut() }) { Text(stringResource(R.string.log_out), color = Linang.colors.care) } },
            dismissButton = { TextButton({ confirmLogOut = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_all_q)) },
            text = { Text(stringResource(R.string.delete_all_body, totalCount)) },
            confirmButton = {
                TextButton({ confirmDelete = false; onDeleteAll() }) { Text(stringResource(R.string.delete_all_btn), color = Linang.colors.care) }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun AccountCard(signedIn: Boolean, name: String?, email: String?, onSignIn: () -> Unit) {
    LinangCard(onClick = if (signedIn) null else onSignIn, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).background(Linang.colors.goodContainer, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Person, null, tint = Linang.colors.good, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(if (signedIn) name?.ifBlank { null } ?: stringResource(R.string.your_account) else stringResource(R.string.back_up_your_readings), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (signedIn) email.orEmpty() else stringResource(R.string.log_in_or_create),
                    fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!signedIn) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Last done 12 Oct · next due 12 Jan", "Due since 12 Jan" or "Not calibrated yet". */
private fun calibrationStatus(at: Long?): String {
    if (at == null) return L10n.s(R.string.not_calibrated)
    val due = Calendar.getInstance().apply { timeInMillis = at; add(Calendar.MONTH, Calibration.DUE_MONTHS) }.timeInMillis
    return if (due < System.currentTimeMillis()) L10n.s(R.string.cal_due_since, Dates.day(due))
    else L10n.s(R.string.cal_last_next, Dates.day(at), Dates.day(due))
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(28.dp))
    SectionLabel(title, Modifier.padding(start = 4.dp, bottom = 12.dp))
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), content = content)
}

@Composable
private fun NavRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    value: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    badge: (@Composable () -> Unit)? = null
) {
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(12.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(if (value == null) Modifier.weight(1f) else Modifier) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
                if (subtitle != null) {
                    Text(subtitle, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (value != null) {
                Spacer(Modifier.width(16.dp))
                Text(
                    value, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f)
                )
            }
            badge?.invoke()
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/** Number on a green disc (unread) or in amber text (waiting). */
@Composable
private fun CountBadge(text: String, filled: Boolean) {
    if (filled) {
        Box(
            Modifier.size(30.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(text, color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
    } else {
        Text(text, color = Linang.colors.fair, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ToggleRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // Long option names (e.g. "Maliwanag / Madilim" in Filipino) don't fit beside the title; put them underneath.
    if (options.sumOf { it.length } > 16) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            SegmentedToggle(options, selected, onSelect, Modifier.fillMaxWidth(), fill = true)
        }
    } else Row(Modifier.fillMaxWidth().heightIn(min = 76.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
        SegmentedToggle(options, selected, onSelect)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    subtitleColor: Color? = null
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 15.sp, color = subtitleColor ?: MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun GardenDialog(name: String?, place: String?, onDismiss: () -> Unit, onSave: (String?, String?) -> Unit) {
    var n by remember { mutableStateOf(name.orEmpty()) }
    var p by remember { mutableStateOf(place.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.your_garden)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    n, { n = it.take(40) }, label = { Text(stringResource(R.string.garden_name)) }, placeholder = { Text(stringResource(R.string.garden_name_hint)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                OutlinedTextField(
                    p, { p = it.take(40) }, label = { Text(stringResource(R.string.town_or_barangay)) }, placeholder = { Text(stringResource(R.string.optional)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
            }
        },
        confirmButton = {
            TextButton({ onSave(n.trim().ifEmpty { null }, p.trim().ifEmpty { null }) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
