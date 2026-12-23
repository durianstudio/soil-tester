package com.soiltester.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.ui.theme.Linang

/** Monospace style for sensor values, matching the design's tabular numbers. */
val ValueFont = FontFamily.Monospace

val ScreenPadding = 24.dp

enum class Tone { GOOD, FAIR, CARE, NEUTRAL }

@Composable
fun toneColor(tone: Tone): Color = when (tone) {
    Tone.GOOD -> Linang.colors.good
    Tone.FAIR -> Linang.colors.fair
    Tone.CARE -> Linang.colors.care
    Tone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun toneContainer(tone: Tone): Color = when (tone) {
    Tone.GOOD -> Linang.colors.goodContainer
    Tone.FAIR -> Linang.colors.fairContainer
    Tone.CARE -> Linang.colors.careContainer
    Tone.NEUTRAL -> Linang.colors.track
}

@Composable
fun LinangCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = border
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = border
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

/** Two-or-more option pill toggle ("Recent | Season", "Recently tested | Needs care first"). */
@Composable
fun SegmentedToggle(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Stretch options to share the full width equally. */
    fill: Boolean = false
) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Linang.colors.track)
            .padding(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val isSel = i == selected
            Surface(
                onClick = { onSelect(i) },
                modifier = if (fill) Modifier.weight(1f) else Modifier,
                shape = RoundedCornerShape(12.dp),
                color = if (isSel) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (isSel) 1.dp else 0.dp
            ) {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = if (fill) 6.dp else 16.dp, vertical = if (fill) 12.dp else 8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (trailingIcon != null) {
            Spacer(Modifier.width(12.dp))
            Icon(trailingIcon, null, Modifier.size(22.dp))
        }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text, color = color, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun CircleIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(toneContainer(tone))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = toneColor(tone),
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
}

/** Small-caps section label ("THIS WEEK", "TRY THIS"). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp
    )
}

/** Tinted message box used for warnings and errors. */
@Composable
fun Banner(
    tone: Tone,
    icon: ImageVector,
    title: String?,
    body: String,
    modifier: Modifier = Modifier
) {
    val fg = toneColor(tone)
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(toneContainer(tone))
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(22.dp), tint = fg)
        Spacer(Modifier.width(14.dp))
        Column {
            if (title != null) {
                Text(title, color = fg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
            }
            Text(body, color = fg, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

/**
 * Horizontal track with the target range shaded and a dot for the value.
 * The visible domain extends one range-width either side of the target.
 */
@Composable
fun RangeBar(
    value: Float,
    min: Float,
    max: Float,
    dotColor: Color,
    modifier: Modifier = Modifier,
    /** Axis ends; default to one range-width either side of the target. */
    domainMin: Float? = null,
    domainMax: Float? = null
) {
    val track = Linang.colors.track
    val band = Linang.colors.goodBand
    val surface = MaterialTheme.colorScheme.surface
    val width = (max - min).coerceAtLeast(0.0001f)
    val lo = domainMin ?: (min - width).coerceAtLeast(0f)
    val hi = domainMax ?: (max + width)
    fun x(v: Float, w: Float) = ((v - lo) / (hi - lo)).coerceIn(0f, 1f) * w

    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val h = 8.dp.toPx()
        val y = (size.height - h) / 2
        val r = CornerRadius(h / 2, h / 2)
        drawRoundRect(track, Offset(0f, y), Size(size.width, h), r)
        val bx0 = x(min, size.width)
        val bx1 = x(max, size.width)
        drawRoundRect(band, Offset(bx0, y), Size(bx1 - bx0, h), r)
        val cx = x(value, size.width).coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
        drawCircle(surface, 7.dp.toPx(), Offset(cx, size.height / 2))
        drawCircle(dotColor, 5.5.dp.toPx(), Offset(cx, size.height / 2))
    }
}

@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    stroke: Dp = 14.dp,
    trackColor: Color = Linang.colors.track,
    fill: Color = MaterialTheme.colorScheme.surface,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val s = stroke.toPx()
            val inset = s / 2
            val arcSize = Size(this.size.width - s, this.size.height - s)
            drawCircle(fill, radius = this.size.minDimension / 2 - s / 2)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(s))
            drawArc(
                color, -90f, 360f * animated, false, Offset(inset, inset), arcSize,
                style = Stroke(s, cap = if (animated >= 1f) StrokeCap.Butt else StrokeCap.Round)
            )
        }
        content()
    }
}

/** App mark: rounded square with stacked lines and an up-tick, plus the "Linang" wordmark. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, inverted: Boolean = false) {
    val tile = if (inverted) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary
    val ink = if (inverted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tile)
        ) {
            val w = size.width
            val sw = 2.dp.toPx()
            listOf(0.5f, 0.62f, 0.74f).forEach { fy ->
                drawLine(ink, Offset(w * 0.27f, w * fy), Offset(w * 0.73f, w * fy), sw, StrokeCap.Round)
            }
            drawLine(ink, Offset(w * 0.5f, w * 0.42f), Offset(w * 0.5f, w * 0.24f), sw, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.42f, w * 0.31f), Offset(w * 0.5f, w * 0.24f), sw, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.58f, w * 0.31f), Offset(w * 0.5f, w * 0.24f), sw, StrokeCap.Round)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            "Linang",
            style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = if (inverted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
        )
    }
}

/**
 * Phone + cable + probe illustration for the connect screens.
 * When [connected] is false the cable is drawn unplugged with a marker at the port.
 */
@Composable
fun ProbeIllustration(connected: Boolean, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val screen = MaterialTheme.colorScheme.surfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    val primary = Linang.colors.good
    val soil = Linang.colors.soilTop
    val leg = Linang.colors.probeLeg
    val pebble = Linang.colors.soilDeep
    val warn = Linang.colors.fairAccent
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    LinangCard(modifier, contentPadding = PaddingValues(0.dp)) {
        Canvas(Modifier.fillMaxWidth().height(180.dp).padding(horizontal = 24.dp, vertical = 16.dp)) {
            val w = size.width
            val h = size.height
            val sw = 2.5.dp.toPx()

            val groundY = h * 0.72f
            if (connected) {
                drawRoundRect(soil, Offset(0f, groundY), Size(w, h - groundY), CornerRadius(8.dp.toPx()))
                listOf(0.12f to 0.85f, 0.38f to 0.9f, 0.6f to 0.82f, 0.87f to 0.9f).forEach { (fx, fy) ->
                    drawCircle(pebble, 2.5.dp.toPx(), Offset(w * fx, h * fy))
                }
            }

            // Phone
            val pw = w * 0.24f
            val ph = h * 0.78f
            val px = w * 0.16f
            val py = if (connected) groundY - ph - 4.dp.toPx() else h * 0.06f
            drawRoundRect(surface, Offset(px, py), Size(pw, ph), CornerRadius(14.dp.toPx()))
            drawRoundRect(ink, Offset(px, py), Size(pw, ph), CornerRadius(14.dp.toPx()), style = Stroke(sw))
            val inset = 7.dp.toPx()
            drawRoundRect(screen, Offset(px + inset, py + inset), Size(pw - inset * 2, ph - inset * 2), CornerRadius(8.dp.toPx()))
            val portY = py + ph
            drawLine(ink, Offset(px + pw * 0.38f, portY), Offset(px + pw * 0.62f, portY), 4.dp.toPx(), StrokeCap.Round)

            if (connected) {
                // Mini dashboard on the screen
                val sx = px + inset * 2
                val sWidth = pw - inset * 4
                drawRoundRect(ink, Offset(sx, py + inset * 2.2f), Size(sWidth * 0.6f, 3.dp.toPx()), CornerRadius(2.dp.toPx()))
                drawRoundRect(primary, Offset(sx, py + inset * 3.4f), Size(sWidth, ph * 0.13f), CornerRadius(4.dp.toPx()))
                val tile = (sWidth - 4.dp.toPx()) / 2
                for (row in 0..1) for (col in 0..1) {
                    drawRoundRect(
                        surface,
                        Offset(sx + col * (tile + 4.dp.toPx()), py + inset * 3.4f + ph * 0.17f + row * (ph * 0.17f)),
                        Size(tile, ph * 0.13f),
                        CornerRadius(4.dp.toPx())
                    )
                }
            } else {
                val c = Offset(px + pw / 2, py + ph * 0.4f)
                drawCircle(muted, pw * 0.2f, c, style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
                drawLine(muted, Offset(c.x - pw * 0.08f, c.y), Offset(c.x + pw * 0.08f, c.y), 2.dp.toPx(), StrokeCap.Round)
            }

            // Probe
            val bw = w * 0.07f
            val bh = h * 0.42f
            val bx = w * 0.7f
            val by = if (connected) groundY - bh * 0.95f else h * 0.22f
            val legTop = by + bh - 4.dp.toPx()
            val legBottom = if (connected) h * 0.98f else legTop + h * 0.22f
            drawLine(leg, Offset(bx + bw * 0.3f, legTop), Offset(bx + bw * 0.3f, legBottom), 3.dp.toPx(), StrokeCap.Round)
            drawLine(leg, Offset(bx + bw * 0.7f, legTop), Offset(bx + bw * 0.7f, legBottom), 3.dp.toPx(), StrokeCap.Round)
            drawRoundRect(primary, Offset(bx, by), Size(bw, bh), CornerRadius(8.dp.toPx()))
            drawRoundRect(surface.copy(alpha = 0.5f), Offset(bx + bw * 0.22f, by + bh * 0.12f), Size(bw * 0.56f, 3.dp.toPx()), CornerRadius(2.dp.toPx()))

            // Cable
            val cable = Path()
            if (connected) {
                cable.moveTo(px + pw * 0.5f, portY)
                cable.cubicTo(px + pw * 1.3f, portY, bx - bw * 1.5f, by - h * 0.2f, bx + bw / 2, by)
            } else {
                val plugX = px + pw + w * 0.06f
                cable.moveTo(plugX + 10.dp.toPx(), portY)
                cable.cubicTo(plugX + w * 0.15f, portY, bx - bw, by + bh * 0.1f, bx, by + bh * 0.12f)
                drawRoundRect(ink, Offset(plugX, portY - 4.dp.toPx()), Size(12.dp.toPx(), 8.dp.toPx()), CornerRadius(3.dp.toPx()))
                // "x" marker under the port
                val mx = px + pw * 0.85f
                val my = portY + 10.dp.toPx()
                val m = 4.dp.toPx()
                drawLine(warn, Offset(mx - m, my - m), Offset(mx + m, my + m), 2.dp.toPx(), StrokeCap.Round)
                drawLine(warn, Offset(mx - m, my + m), Offset(mx + m, my - m), 2.dp.toPx(), StrokeCap.Round)
            }
            drawPath(cable, ink, style = Stroke(sw, cap = StrokeCap.Round))
        }
    }
}

/** Thin divider used between list rows inside cards. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Linang.colors.hairline))
}

/** Outlined chip-style circle used for "settled" / "not read" markers. */
@Composable
fun StatusDot(color: Color, halo: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(halo),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color).border(0.dp, color, CircleShape))
    }
}

/** Pulse/activity line used for the Measure tab and "Start reading", as in the design. */
val PulseIcon: ImageVector by lazy {
    ImageVector.Builder("Pulse", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser()
                .parsePathString("M2,12 H6 L9,4 L15,20 L18,12 H22").toNodes(),
            fill = null,
            stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
        )
    }.build()
}
