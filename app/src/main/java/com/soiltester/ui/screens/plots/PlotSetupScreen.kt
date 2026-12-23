package com.soiltester.ui.screens.plots

import androidx.compose.ui.res.stringResource
import com.soiltester.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang

/** Screen 9a · First run, no plots yet. */
@Composable
fun PlotSetupScreen(onAddPlot: () -> Unit, onSkip: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 16.dp, bottom = 24.dp)
    ) {
        BrandMark()
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.setup_title), fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.setup_sub),
            fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        EmptyBedIllustration()
        Spacer(Modifier.height(20.dp))
        LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)) {
            Step(1, stringResource(R.string.setup_step1), stringResource(R.string.setup_step1_sub), current = true)
            Hairline()
            Step(2, stringResource(R.string.setup_step2), stringResource(R.string.setup_step2_sub), current = false)
            Hairline()
            Step(3, stringResource(R.string.setup_step3), stringResource(R.string.setup_step3_sub), current = false)
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(stringResource(R.string.setup_step1), onAddPlot, icon = Icons.Filled.Add)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink(stringResource(R.string.setup_skip), onSkip)
        }
    }
}

@Composable
private fun Step(n: Int, title: String, subtitle: String, current: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        val primary = MaterialTheme.colorScheme.primary
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .then(
                    if (current) Modifier.background(primary)
                    else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "$n", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                color = if (current) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(subtitle, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (current) StatusPill(stringResource(R.string.next), Tone.GOOD)
    }
}

/** Dashed empty bed with a plus and a sprouting leaf. */
@Composable
private fun EmptyBedIllustration() {
    val soil = Linang.colors.soilDeep
    val fill = Linang.colors.soilTop.copy(alpha = 0.25f)
    val leaf = Linang.colors.goodBand
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    LinangCard(contentPadding = PaddingValues(0.dp)) {
        Canvas(Modifier.fillMaxWidth().height(190.dp)) {
            val w = size.width * 0.62f
            val h = size.height * 0.44f
            val x = (size.width - w) / 2
            val y = size.height * 0.32f
            val r = CornerRadius(14.dp.toPx())
            drawRoundRect(fill, Offset(x, y), Size(w, h), r)
            drawRoundRect(
                soil, Offset(x, y), Size(w, h), r,
                style = Stroke(2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
            )
            val c = Offset(size.width / 2, y + h / 2)
            drawCircle(primary, 26.dp.toPx(), c)
            val arm = 10.dp.toPx()
            drawLine(onPrimary, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), 3.dp.toPx())
            drawLine(onPrimary, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), 3.dp.toPx())
            // Leaf
            val lx = x + w * 0.14f
            val ly = y - 2.dp.toPx()
            val p = Path().apply {
                moveTo(lx, ly)
                quadraticBezierTo(lx - 4.dp.toPx(), ly - 22.dp.toPx(), lx + 16.dp.toPx(), ly - 36.dp.toPx())
                quadraticBezierTo(lx + 20.dp.toPx(), ly - 12.dp.toPx(), lx, ly)
                close()
            }
            drawPath(p, leaf)
        }
    }
}
