package com.soiltester.ui.screens.plots

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.soiltester.R
import android.location.Location
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsNotFixed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.Crop
import com.soiltester.data.model.Plot
import com.soiltester.data.model.Sensor
import com.soiltester.data.model.SensorFormat
import com.soiltester.data.model.SizeUnit
import com.soiltester.ui.components.*
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Screen 9b · Add a plot. [firstRun] shows "Step 1 of 3" and the connect-probe wording.
 * With [editing] it edits that plot instead, keeps its saved pin unless asked to refresh it,
 * and offers Delete ([onDelete]; [readingCount] and [signedIn] word the warning).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddPlotScreen(
    firstRun: Boolean,
    location: Location?,
    onRefreshLocation: () -> Unit,
    onClose: () -> Unit,
    onSave: (Plot) -> Unit,
    /** Other plots' names, lowercased: two plots can't share one. */
    takenNames: Set<String> = emptySet(),
    editing: Plot? = null,
    readingCount: Int = 0,
    signedIn: Boolean = false,
    onDelete: () -> Unit = {}
) {
    BackHandler(onBack = onClose)
    var name by rememberSaveable { mutableStateOf(editing?.name ?: "") }
    var cropId by rememberSaveable { mutableStateOf(editing?.crop ?: Crop.TOMATOES.id) }
    var size by rememberSaveable { mutableStateOf(editing?.size?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() } ?: "") }
    var unitId by rememberSaveable { mutableStateOf(editing?.sizeUnit ?: SizeUnit.M2.id) }
    var pinLocation by rememberSaveable { mutableStateOf(editing == null || editing.latitude != null) }
    // Editing keeps the pin where the plot is, not where the phone is now, until Refresh.
    var useSaved by rememberSaveable { mutableStateOf(editing?.latitude != null && editing.longitude != null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val crop = Crop.fromId(cropId)
    val savedLocation = remember(editing) {
        if (editing?.latitude == null || editing.longitude == null) null
        else Location("saved").apply { latitude = editing.latitude; longitude = editing.longitude }
    }
    val shownLocation = if (useSaved) savedLocation else location
    val nameTaken = name.trim().lowercase().let { it.isNotEmpty() && it in takenNames }

    LaunchedEffect(Unit) { if (editing == null) onRefreshLocation() }

    // Keep the Save bar above the keyboard. The scaffold already pads for the navigation bar,
    // so only the part of the keyboard above it is added here.
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(top = 12.dp, bottom = 24.dp)
        ) {
            Box(Modifier.fillMaxWidth()) {
                CircleIconButton(Icons.Outlined.Close, stringResource(R.string.cd_close), onClose, Modifier.align(Alignment.CenterStart))
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(if (editing != null) R.string.edit_plot else R.string.add_a_plot), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    if (firstRun) Text(stringResource(R.string.step_1_of_3), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(24.dp))

            FieldLabel(stringResource(R.string.plot_name))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                placeholder = { Text(stringResource(R.string.plot_name_hint)) },
                isError = nameTaken,
                supportingText = if (nameTaken) {{ Text(stringResource(R.string.plot_name_taken, name.trim())) }} else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors()
            )
            Spacer(Modifier.height(20.dp))

            FieldLabel(stringResource(R.string.whats_growing))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // "Other" uses the general targets.
                (Crop.entries - Crop.GENERAL + Crop.GENERAL).forEach { c ->
                    FilterChip(
                        selected = c == crop,
                        onClick = { cropId = c.id },
                        label = {
                            Text(
                                if (c == Crop.GENERAL) stringResource(R.string.crop_other) else c.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                            )
                        },
                        shape = RoundedCornerShape(50),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = c == crop,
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
            Spacer(Modifier.height(20.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.size))
                    OutlinedTextField(
                        value = size,
                        onValueChange = { v -> if (v.length <= 8 && v.all { it.isDigit() || it == '.' }) size = v },
                        placeholder = { Text(stringResource(R.string.optional)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors()
                    )
                }
                Column(Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.unit))
                    var open by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
                        OutlinedTextField(
                            value = SizeUnit.fromId(unitId).label,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors()
                        )
                        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            SizeUnit.entries.forEach { u ->
                                DropdownMenuItem(text = { Text(u.label) }, onClick = { unitId = u.id; open = false })
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))

            FieldLabel(stringResource(R.string.location))
            LocationCard(
                shownLocation, saved = useSaved, pin = pinLocation,
                onRefresh = { useSaved = false; onRefreshLocation() },
                onToggle = {
                    pinLocation = !pinLocation
                    if (pinLocation && shownLocation == null) onRefreshLocation()
                }
            )
            Spacer(Modifier.height(16.dp))

            LinangCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (crop == Crop.GENERAL) stringResource(R.string.general_targets) else stringResource(R.string.targets_for_crop, crop.label.lowercase()),
                        fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                    )
                    Text(stringResource(R.string.set_by_crop), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    TargetCell("pH", SensorFormat.range(Sensor.PH, crop.target(Sensor.PH)), Modifier.weight(1f))
                    TargetCell(Sensor.MOISTURE.label, SensorFormat.range(Sensor.MOISTURE, crop.target(Sensor.MOISTURE)), Modifier.weight(1f))
                    TargetCell(stringResource(R.string.n_ppm), SensorFormat.range(Sensor.NITROGEN, crop.target(Sensor.NITROGEN)), Modifier.weight(1f))
                }
            }

            if (editing != null) {
                Spacer(Modifier.height(20.dp))
                TextButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.delete_plot), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                Hairline()
                PrimaryButton(
                    when {
                        editing != null -> stringResource(R.string.save_changes)
                        firstRun -> stringResource(R.string.save_plot_connect)
                        else -> stringResource(R.string.save_plot)
                    },
                    onClick = {
                        val pinned = shownLocation?.takeIf { pinLocation }
                        onSave(
                            (editing ?: Plot(name = "", crop = crop.id)).copy(
                                name = name.trim(),
                                crop = crop.id,
                                size = size.toDoubleOrNull(),
                                sizeUnit = unitId,
                                latitude = pinned?.latitude,
                                longitude = pinned?.longitude
                            )
                        )
                    },
                    enabled = name.isNotBlank() && !nameTaken,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp)
                )
            }
        }
    }
    if (confirmDelete && editing != null) {
        DeletePlotDialog(editing.name, readingCount, signedIn, onConfirm = { confirmDelete = false; onDelete() }, onDismiss = { confirmDelete = false })
    }
}

@Composable
private fun DeletePlotDialog(name: String, readingCount: Int, signedIn: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_plot_title, name)) },
        text = {
            Text(
                when {
                    readingCount == 0 -> stringResource(R.string.delete_plot_body_empty)
                    signedIn -> pluralStringResource(R.plurals.delete_plot_body_account, readingCount, readingCount)
                    else -> pluralStringResource(R.plurals.delete_plot_body, readingCount, readingCount)
                },
                fontSize = 16.sp, lineHeight = 22.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(R.string.delete), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline
)

@Composable
private fun TargetCell(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = ValueFont, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LocationCard(location: Location?, saved: Boolean, pin: Boolean, onRefresh: () -> Unit, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (location != null && pin) Icons.Outlined.GpsFixed else Icons.Outlined.GpsNotFixed, null,
                tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                when {
                    !pin -> {
                        Text(stringResource(R.string.not_pinned), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.not_pinned_sub), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    location == null -> {
                        Text(stringResource(R.string.finding_location), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.turn_on_location), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> {
                        Text(stringResource(if (saved) R.string.saved_location else R.string.using_location), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "%.5f° %s, %.5f° %s".format(
                                Locale.US,
                                kotlin.math.abs(location.latitude), if (location.latitude >= 0) "N" else "S",
                                kotlin.math.abs(location.longitude), if (location.longitude >= 0) "E" else "W"
                            ) + (if (location.hasAccuracy()) " · ±%d m".format(Locale.US, location.accuracy.roundToInt()) else ""),
                            fontFamily = ValueFont, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (pin) TextLink(stringResource(R.string.refresh), onRefresh)
                TextLink(if (pin) stringResource(R.string.dont_pin) else stringResource(R.string.pin_it), onToggle)
            }
        }
    }
}
