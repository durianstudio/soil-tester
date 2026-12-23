package com.soiltester.ui.components

import com.soiltester.R
import com.soiltester.L10n
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.data.model.TargetRange
import com.soiltester.ui.theme.Linang
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

data class TrendPoint(val timestamp: Long, val value: Float)

/**
 * Line chart of one sensor over time, with the crop's target range shaded behind it.
 * Points are spaced evenly (one slot per test) like the design, not by elapsed time.
 */
@Composable
fun TrendChart(
    points: List<TrendPoint>,
    band: TargetRange?,
    yLabel: (Float) -> String,
    modifier: Modifier = Modifier,
    /** Grid step; null picks 0.5 or 1 from the visible span. */
    step: Float? = null
) {
    val measurer = rememberTextMeasurer()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = Linang.colors.hairline
    val bandColor = Linang.colors.goodContainer
    val line = Linang.colors.good
    val surface = MaterialTheme.colorScheme.surface
    val axisStyle = TextStyle(fontFamily = ValueFont, fontSize = 13.sp, color = muted)
    val dateStyle = TextStyle(fontSize = 13.sp, color = muted)

    if (points.isEmpty()) return
    val values = points.map { it.value }
    val rawLo = minOf(values.min(), band?.min ?: values.min())
    val rawHi = maxOf(values.max(), band?.max ?: values.max())
    val span = (rawHi - rawLo).coerceAtLeast(0.5f)
    val gridStep = step ?: if (span >= 1.5f) 1f else 0.5f
    val lo = floor((rawLo - span * 0.15f) / gridStep) * gridStep
    val hi = ceil((rawHi + span * 0.15f) / gridStep) * gridStep
    val labels = dateLabels(points)

    Canvas(modifier.fillMaxWidth().height(220.dp)) {
        val left = 48.dp.toPx()
        val right = 14.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = 30.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        fun y(v: Float) = top + h * (1f - (v - lo) / (hi - lo))
        fun x(i: Int) = left + if (points.size == 1) w / 2 else w * i / (points.size - 1)

        if (band != null) {
            val y0 = y(band.max.coerceAtMost(hi))
            val y1 = y(band.min.coerceAtLeast(lo))
            drawRect(bandColor, Offset(left, y0), Size(w, y1 - y0))
        }

        var g = lo
        while (g <= hi + 0.001f) {
            val gy = y(g)
            drawLine(grid, Offset(left, gy), Offset(left + w, gy), 1.dp.toPx())
            val t = measurer.measure(yLabel(g), axisStyle)
            drawText(t, topLeft = Offset(0f, gy - t.size.height / 2f))
            g += gridStep
        }

        if (points.size > 1) {
            val path = Path()
            points.forEachIndexed { i, p ->
                if (i == 0) path.moveTo(x(i), y(p.value)) else path.lineTo(x(i), y(p.value))
            }
            drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val last = points.lastIndex
        drawCircle(surface, 9.dp.toPx(), Offset(x(last), y(points[last].value)))
        drawCircle(line, 7.dp.toPx(), Offset(x(last), y(points[last].value)))

        // Draw right-to-left so the latest date always shows; skip any label that would collide.
        var nextLeft = Float.MAX_VALUE
        labels.asReversed().forEach { (i, label) ->
            val t = measurer.measure(label, dateStyle)
            val lx = (x(i) - t.size.width / 2f).coerceIn(left - 8.dp.toPx(), size.width - t.size.width.toFloat())
            if (lx + t.size.width + 6.dp.toPx() <= nextLeft) {
                drawText(t, topLeft = Offset(lx, size.height - t.size.height))
                nextLeft = lx
            }
        }
    }
}

/** Every point gets a label when there are 7 or fewer; otherwise 5 evenly spread, always including the ends. */
private fun dateLabels(points: List<TrendPoint>): List<Pair<Int, String>> {
    val n = points.size
    val idx = if (n <= 7) (0 until n).toList()
    else (0 until 5).map { (it * (n - 1) / 4f).toInt() }.distinct()
    val fmt = SimpleDateFormat("d MMM", Locale.getDefault())
    val today = Calendar.getInstance()
    val all = idx.map { i ->
        val c = Calendar.getInstance().apply { timeInMillis = points[i].timestamp }
        val isToday = c.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            c.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
        i to if (isToday) L10n.s(R.string.chart_today) else fmt.format(Date(points[i].timestamp))
    }
    // Several tests on one day: label only the last of them.
    return all.filterIndexed { k, (_, label) -> k == all.lastIndex || all[k + 1].second != label }
}
