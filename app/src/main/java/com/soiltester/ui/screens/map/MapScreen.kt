package com.soiltester.ui.screens.map

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.soiltester.R
import com.soiltester.L10n
import android.graphics.Point
import android.location.Location
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.soiltester.data.model.FixGuide
import com.soiltester.data.model.Grade
import com.soiltester.data.model.Plot
import com.soiltester.data.model.Sensor
import com.soiltester.data.model.SensorFormat
import com.soiltester.data.model.ValueStatus
import com.soiltester.ui.components.*
import com.soiltester.ui.screens.history.TestEntry
import com.soiltester.ui.screens.plots.gradeTone
import com.soiltester.ui.theme.Linang
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** A pin on screen: its tip and, when fanned out of a group, the group's shared spot. */
private data class Placed(val item: MapItem, val tip: Offset, val anchor: Offset?)

/** One pin: a reading at a place. */
private data class MapItem(val key: String, val entry: TestEntry, val point: GeoPoint)

/** Reports where things land on screen each time the map draws, so Compose can draw the pins. */
private class ProjectionOverlay(val onDraw: (MapView) -> Unit) : Overlay() {
    override fun draw(c: android.graphics.Canvas, osm: MapView, shadow: Boolean) {
        if (!shadow) onDraw(osm)
    }
}

/** Screen 6 · Map of test locations. */
@Composable
fun MapScreen(
    entries: List<TestEntry>,
    plots: List<Plot>,
    gardenName: String?,
    currentLocation: Location?,
    onListView: (latestPerPlot: Boolean) -> Unit,
    onViewResults: (TestEntry) -> Unit,
    onTestHere: (plotId: Long) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    LaunchedEffect(Unit) { Configuration.getInstance().userAgentValue = context.packageName }

    var allTests by rememberSaveable { mutableStateOf(false) }
    val located = remember(entries) {
        entries.filter { it.reading.latitude != null && it.reading.longitude != null }
    }
    val latestPerPlot = remember(entries, plots) {
        val byPlot = plots.associateBy { it.id }
        entries.filter { it.reading.plotId != null }
            .distinctBy { it.reading.plotId } // entries are newest first
            .mapNotNull { e ->
                val plot = byPlot[e.reading.plotId] ?: return@mapNotNull null
                // A pinned plot sits where it was pinned; otherwise where it was last tested.
                val lat = plot.latitude ?: e.reading.latitude ?: return@mapNotNull null
                val lng = plot.longitude ?: e.reading.longitude ?: return@mapNotNull null
                MapItem("p${plot.id}", e, GeoPoint(lat, lng))
            }
    }
    val allItems = remember(located) {
        located.map { MapItem("r${it.reading.id}", it, GeoPoint(it.reading.latitude!!, it.reading.longitude!!)) }
    }
    val items = if (allTests) allItems else latestPerPlot

    var selectedReadingId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Either card can be folded away to see more of the map.
    var topCollapsed by rememberSaveable { mutableStateOf(false) }
    var bottomCollapsed by rememberSaveable { mutableStateOf(false) }
    val selected = items.firstOrNull { it.entry.reading.id == selectedReadingId } ?: items.firstOrNull()

    var mapView by remember { mutableStateOf<MapView?>(null) }
    var screen by remember { mutableStateOf<Map<String, Offset>>(emptyMap()) }
    var myScreen by remember { mutableStateOf<Offset?>(null) }
    var topPx by remember { mutableIntStateOf(0) }
    var bottomPx by remember { mutableIntStateOf(0) }
    val itemsState = rememberUpdatedState(items)
    val locState = rememberUpdatedState(currentLocation)

    fun fit() {
        val map = mapView ?: return
        val pts = items.map { it.point }.ifEmpty {
            listOfNotNull(currentLocation?.let { GeoPoint(it.latitude, it.longitude) })
        }
        if (pts.isEmpty() || map.width == 0) return
        val box = BoundingBox.fromGeoPointsSafe(pts)
        if (pts.size == 1 || (box.latitudeSpan < 0.0005 && box.longitudeSpanWithDateLine < 0.0005)) {
            map.controller.setZoom(18.0)
            map.controller.setCenter(box.centerWithDateLine)
        } else {
            // Fit the points into the strip between the cards, leaving room for pins and fanned rows.
            // (zoomToBoundingBox's border applies to all four sides, which leaves no width here.)
            val pad = with(density) { 48.dp.roundToPx() }
            val pinRoom = with(density) { 150.dp.roundToPx() }
            val w = (map.width - 2 * pad).coerceAtLeast(1)
            // The strip can be very short on small phones; don't let that zoom out to city scale.
            val h = (map.height - topPx - bottomPx - pinRoom - pad).coerceAtLeast(w / 3)
            val zoom = MapView.getTileSystem().getBoundingBoxZoom(box, w, h)
            map.controller.setZoom(zoom.coerceIn(3.0, 18.0))
            map.controller.setCenter(box.centerWithDateLine)
        }
        // Centre the points in the strip between the top card and the bottom card, a little low
        // because pins (and fanned rows of pins) stand above their spot.
        val pinLift = with(density) { 84.dp.roundToPx() }
        map.post { map.scrollBy(0, (bottomPx - topPx) / 2 - pinLift) }
    }

    // Fit once the cards have been measured, and again when the pins change, but not when a card is
    // folded or unfolded: that would pull the map away from where the user has panned it.
    val measured = topPx > 0 && bottomPx > 0
    LaunchedEffect(mapView, allTests, items.size, measured) {
        if (measured) mapView?.post { fit() }
    }
    DisposableEffect(Unit) { onDispose { mapView?.onDetach() } }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                    isTilesScaledToDpi = true
                    controller.setZoom(16.0)
                    controller.setCenter(currentLocation?.let { GeoPoint(it.latitude, it.longitude) } ?: GeoPoint(7.0084, 125.0894))
                    setOnTouchListener { v, e ->
                        when (e.action) {
                            MotionEvent.ACTION_DOWN -> v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }
                    overlays.add(ProjectionOverlay { map ->
                        val p = Point()
                        val proj = map.projection
                        val next = itemsState.value.associate { item ->
                            proj.toPixels(item.point, p)
                            item.key to Offset(p.x.toFloat(), p.y.toFloat())
                        }
                        if (next != screen) screen = next
                        val me = locState.value?.let {
                            proj.toPixels(GeoPoint(it.latitude, it.longitude), p); Offset(p.x.toFloat(), p.y.toFloat())
                        }
                        if (me != myScreen) myScreen = me
                    })
                    mapView = this
                }
            },
            update = { it.invalidate() }
        )

        PinLayer(items, screen, myScreen, selected?.key, onSelect = {
            selectedReadingId = it.entry.reading.id
            bottomCollapsed = false // tapping a pin means they want its details
        })

        // Top card
        Surface(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .onSizeChanged { topPx = it.height + with(density) { 8.dp.roundToPx() } },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp
        ) {
            Column(Modifier.animateContentSize().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.test_locations), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        val count = if (allTests) {
                            pluralStringResource(R.plurals.tests_count, items.size, items.size)
                        } else pluralStringResource(R.plurals.plots_count, items.size, items.size)
                        Text(
                            listOfNotNull(gardenName, count).joinToString(" · "),
                            fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextLink(stringResource(R.string.list_view), { onListView(!allTests) })
                    FoldButton(collapsed = topCollapsed) { topCollapsed = !topCollapsed }
                }
                AnimatedVisibility(!topCollapsed) {
                    Column(Modifier.padding(end = 12.dp)) {
                        Spacer(Modifier.height(12.dp))
                        SegmentedToggle(
                            listOf(stringResource(R.string.latest_per_plot), stringResource(R.string.all_tests_n, allItems.size)),
                            if (allTests) 1 else 0, { allTests = it == 1 },
                            Modifier.fillMaxWidth(), fill = true
                        )
                        Spacer(Modifier.height(12.dp))
                        // Wraps onto a second line when the labels are long (Filipino).
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Legend(Linang.colors.good, stringResource(R.string.legend_good))
                            Legend(Linang.colors.fairAccent, stringResource(R.string.legend_fair))
                            Legend(Linang.colors.care, Grade.NEEDS_CARE.label)
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // Zoom and recentre
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 12.dp, top = 12.dp)
                .offset { IntOffset(0, topPx) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Column {
                    IconButton({ mapView?.controller?.zoomIn() }, Modifier.size(48.dp)) { Icon(Icons.Filled.Add, stringResource(R.string.cd_zoom_in)) }
                    Hairline(Modifier.width(48.dp))
                    IconButton({ mapView?.controller?.zoomOut() }, Modifier.size(48.dp)) { Icon(Icons.Filled.Remove, stringResource(R.string.cd_zoom_out)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                IconButton({ fit() }, Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.NearMe, stringResource(R.string.cd_show_all), tint = Linang.colors.water)
                }
            }
        }

        // Bottom card
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { bottomPx = it.height }
        ) {
            Text(
                stringResource(R.string.osm_credit),
                fontSize = 11.sp, color = Color(0xFF333333),
                modifier = Modifier
                    .padding(start = 16.dp, bottom = 4.dp)
                    .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
            Surface(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Column(Modifier.animateContentSize()) {
                    // Handle at the top: folds the card down to one line, or opens it again.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = stringResource(if (bottomCollapsed) R.string.cd_show_details else R.string.cd_hide_details)) {
                                bottomCollapsed = !bottomCollapsed
                            }
                            .padding(top = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (bottomCollapsed) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            stringResource(if (bottomCollapsed) R.string.cd_show_details else R.string.cd_hide_details),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    when {
                        bottomCollapsed && selected != null -> CollapsedCard(selected) { bottomCollapsed = false }
                        bottomCollapsed -> Spacer(Modifier.height(6.dp))
                        selected == null -> EmptyCard(currentLocation != null)
                        else -> SelectedCard(selected, onViewResults, onTestHere)
                    }
                }
            }
        }
    }
}

/** Chevron that folds the top card away to its title line, or opens it again. */
@Composable
private fun FoldButton(collapsed: Boolean, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(44.dp)) {
        Icon(
            // Up folds the card up out of the way; down brings it back.
            if (collapsed) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp,
            stringResource(if (collapsed) R.string.cd_show_details else R.string.cd_hide_details),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The bottom card folded to one line: score, plot and grade. Tapping it opens it again. */
@Composable
private fun CollapsedCard(item: MapItem, onExpand: () -> Unit) {
    val eval = item.entry.evaluation
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onExpand).padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(pinColor(eval.grade)), contentAlignment = Alignment.Center) {
            Text("${eval.score}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            item.entry.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        StatusPill(eval.grade.label, gradeTone(eval.grade))
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun pinColor(g: Grade) = when (g) {
    Grade.GOOD -> Linang.colors.good
    Grade.FAIR -> Linang.colors.fairAccent
    Grade.NEEDS_CARE -> Linang.colors.care
}

/**
 * Draws the pins. Pins whose points are too close to tell apart are fanned out in a row
 * above their shared spot, each joined to it by a thin line.
 */
@Composable
private fun PinLayer(
    items: List<MapItem>,
    screen: Map<String, Offset>,
    me: Offset?,
    selectedKey: String?,
    onSelect: (MapItem) -> Unit
) {
    val density = LocalDensity.current
    val near = with(density) { 40.dp.toPx() }
    val spacing = with(density) { 54.dp.toPx() }
    val lift = with(density) { 64.dp.toPx() }
    val rowGap = with(density) { 96.dp.toPx() }
    val zig = with(density) { 38.dp.toPx() }
    val edge = with(density) { 36.dp.toPx() }
    val rightEdge = with(density) { 84.dp.toPx() }
    var width by remember { mutableIntStateOf(0) }

    val pinHalfW = with(density) { 27.dp.toPx() }
    val pinH = with(density) { 68.dp.toPx() }
    val placed = remember(items, screen, width) {
        val clusters = mutableListOf<MutableList<Pair<MapItem, Offset>>>()
        items.forEach { item ->
            val pos = screen[item.key] ?: return@forEach
            val c = clusters.firstOrNull { cl -> cl.any { hypot(it.second.x - pos.x, it.second.y - pos.y) < near } }
            if (c != null) c += item to pos else clusters += mutableListOf(item to pos)
        }

        fun layout(cl: List<Pair<MapItem, Offset>>): List<Placed> {
            if (cl.size == 1) return listOf(Placed(cl[0].first, cl[0].second, null))
            val ax = cl.map { it.second.x }.average().toFloat()
            val ay = cl.map { it.second.y }.average().toFloat()
            val anchor = Offset(ax, ay)
            // A flat row if it fits across the screen; otherwise a zigzag (every other pin lower)
            // at a tighter spacing, then further rows stacked upwards. Rows stay on screen and
            // clear of the zoom buttons on the right.
            val room = if (width == 0) Float.MAX_VALUE else width - edge - rightEdge
            val zigzag = (cl.size - 1) * spacing > room
            val step = if (zigzag) spacing * 0.6f else spacing
            val perRow = if (width == 0) cl.size else (room / step).toInt().plus(1).coerceAtLeast(1)
            return cl.sortedBy { it.second.x }.chunked(perRow).flatMapIndexed { row, members ->
                val half = (members.size - 1) / 2f * step
                val cx = if (width == 0) ax else ax.coerceIn(edge + half, (width - rightEdge - half).coerceAtLeast(edge + half))
                members.mapIndexed { i, (item, _) ->
                    val drop = if (zigzag && i % 2 == 1) zig else 0f
                    Placed(item, Offset(cx + (i - (members.size - 1) / 2f) * step, ay - lift + drop - row * rowGap), anchor)
                }
            }
        }
        fun overlaps(a: Placed, b: Placed) =
            abs(a.tip.x - b.tip.x) < 2 * pinHalfW && abs(a.tip.y - b.tip.y) < pinH

        // Groups whose pins would land on each other are merged into one fan, until nothing overlaps.
        var layouts = clusters.map { layout(it) }
        while (true) {
            val pair = layouts.indices.flatMap { i -> (i + 1 until layouts.size).map { i to it } }
                .firstOrNull { (i, j) -> layouts[i].any { a -> layouts[j].any { b -> overlaps(a, b) } } } ?: break
            val (i, j) = pair
            clusters[i] += clusters[j]
            clusters.removeAt(j)
            layouts = clusters.map { layout(it) }
        }
        layouts.flatten()
    }

    val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val ink = MaterialTheme.colorScheme.onSurface
    val blue = Linang.colors.water
    Canvas(Modifier.fillMaxSize().onSizeChanged { width = it.width }) {
        placed.forEach { p -> p.anchor?.let { drawLine(lineColor, p.tip, it, 1.5.dp.toPx()) } }
        placed.mapNotNull { it.anchor }.distinct().forEach {
            drawCircle(Color.White, 7.dp.toPx(), it)
            drawCircle(ink, 5.dp.toPx(), it)
        }
        me?.let {
            drawCircle(blue.copy(alpha = 0.2f), 20.dp.toPx(), it)
            drawCircle(Color.White, 10.dp.toPx(), it)
            drawCircle(blue, 7.dp.toPx(), it)
        }
    }
    // Selected pin last so it sits on top.
    placed.sortedBy { it.item.key == selectedKey }.forEach { p ->
        Pin(p.item, p.tip, p.item.key == selectedKey, onClick = { onSelect(p.item) })
    }
}

@Composable
private fun Pin(item: MapItem, tip: Offset, selected: Boolean, onClick: () -> Unit) {
    val eval = item.entry.evaluation
    val fill = pinColor(eval.grade)
    val w = if (selected) 62.dp else 52.dp
    val h = if (selected) 82.dp else 68.dp
    val density = LocalDensity.current
    val outline = if (selected) MaterialTheme.colorScheme.onSurface else Color.White
    Box(
        Modifier
            .offset {
                IntOffset((tip.x - with(density) { w.toPx() } / 2).roundToInt(), (tip.y - with(density) { h.toPx() }).roundToInt())
            }
            .size(w, h)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val r = size.width / 2 - 3.dp.toPx()
            val cx = size.width / 2
            val cy = r + 3.dp.toPx()
            // Teardrop: circle plus a point down to the tip.
            val path = Path().apply {
                moveTo(cx, size.height - 1.dp.toPx())
                lineTo(cx - r * 0.72f, cy + r * 0.69f)
                arcTo(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r), 136f, 268f, false)
                close()
            }
            drawPath(path, fill)
            drawPath(path, outline, style = Stroke(if (selected) 3.5.dp.toPx() else 2.dp.toPx()))
        }
        Surface(
            onClick = onClick, color = Color.Transparent, shape = CircleShape,
            modifier = Modifier.align(Alignment.TopCenter).size(w)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("${eval.score}", color = Color.White, fontSize = if (selected) 21.sp else 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SelectedCard(item: MapItem, onViewResults: (TestEntry) -> Unit, onTestHere: (Long) -> Unit) {
    val e = item.entry
    val eval = e.evaluation
    val tone = gradeTone(eval.grade)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text(e.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(8.dp))
            StatusPill(eval.grade.label, tone)
        }
        Text(
            stringResource(R.string.tested_when, Dates.tested(e.reading.timestamp)),
            fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Place, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(
                String.format(
                    Locale.US, "%.5f° %s, %.5f° %s",
                    abs(item.point.latitude), if (item.point.latitude >= 0) "N" else "S",
                    abs(item.point.longitude), if (item.point.longitude >= 0) "E" else "W"
                ),
                fontFamily = ValueFont, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))

        // Score, pH, moisture, and whichever other reading is furthest off (nitrogen if all fine).
        val extra = eval.results
            .filter { it.sensor != Sensor.PH && it.sensor != Sensor.MOISTURE && it.status != ValueStatus.OPTIMAL }
            .maxByOrNull { it.severity }?.sensor ?: Sensor.NITROGEN
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Cell(stringResource(R.string.score), "${eval.score}", Modifier.weight(1f))
            Cell("pH", SensorFormat.value(Sensor.PH, e.reading.ph), Modifier.weight(1f))
            Cell(Sensor.MOISTURE.label, SensorFormat.withUnit(Sensor.MOISTURE, e.reading.moisture), Modifier.weight(1.2f))
            Cell(shortName(extra), SensorFormat.value(extra, extra.of(e.reading)), Modifier.weight(1.1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(FixGuide.summary(eval), fontSize = 15.sp, lineHeight = 20.sp, color = toneColor(tone), fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton(stringResource(R.string.map_view_results), { onViewResults(e) }, Modifier.weight(1f))
            e.reading.plotId?.let { id ->
                SecondaryButton(stringResource(R.string.test_here), { onTestHere(id) }, Modifier.weight(1f), icon = PulseIcon)
            }
        }
    }
}

private fun shortName(s: Sensor) = when (s) {
    Sensor.NITROGEN -> "N (ppm)"
    Sensor.PHOSPHORUS -> "P (ppm)"
    Sensor.POTASSIUM -> "K (ppm)"
    Sensor.EC -> "EC (mS/cm)"
    Sensor.TEMPERATURE -> L10n.s(R.string.temp_short)
    else -> s.shortLabel
}

@Composable
private fun Cell(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, fontFamily = ValueFont, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun EmptyCard(haveLocation: Boolean) {
    Column(Modifier.padding(20.dp)) {
        Text(stringResource(R.string.map_empty_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            if (haveLocation) stringResource(R.string.map_empty_loc)
            else stringResource(R.string.map_empty_noloc),
            fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
