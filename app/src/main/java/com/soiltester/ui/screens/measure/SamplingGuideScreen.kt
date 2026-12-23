package com.soiltester.ui.screens.measure

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soiltester.R
import com.soiltester.data.model.Calibration
import com.soiltester.ui.components.*
import com.soiltester.ui.theme.Linang

/** Help from the (?) on Connect probe: how to take a reading you can trust, for this probe in a garden bed. */
@Composable
fun SamplingGuideScreen(onBack: () -> Unit, onCalibrate: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 16.dp, bottom = 32.dp)
    ) {
        CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.guide_title), fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.guide_sub), fontSize = 17.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        ProbeIllustration(connected = true)

        SectionLabel(stringResource(R.string.guide_steps_title), Modifier.padding(start = 4.dp, top = 28.dp, bottom = 12.dp))
        LinangCard {
            listOf(
                R.string.guide_s1 to R.string.guide_s1d,
                R.string.guide_s2 to R.string.guide_s2d,
                R.string.guide_s3 to R.string.guide_s3d,
                R.string.guide_s4 to R.string.guide_s4d
            ).forEachIndexed { i, (lead, detail) -> Step(i + 1, stringResource(lead), stringResource(detail)) }
        }

        SectionLabel(stringResource(R.string.guide_bed_title), Modifier.padding(start = 4.dp, top = 28.dp, bottom = 12.dp))
        LinangCard {
            ZigzagBed(Modifier.fillMaxWidth().height(150.dp))
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.guide_bed_body), fontSize = 16.sp, lineHeight = 22.sp)
        }

        SectionLabel(stringResource(R.string.guide_depth_title), Modifier.padding(start = 4.dp, top = 28.dp, bottom = 12.dp))
        LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
            listOf(
                R.string.guide_d1 to R.string.guide_d1v,
                R.string.guide_d2 to R.string.guide_d2v,
                R.string.guide_d3 to R.string.guide_d3v
            ).forEachIndexed { i, (k, v) ->
                if (i > 0) Hairline()
                InfoRow(Icons.Outlined.Straighten, stringResource(k), stringResource(v))
            }
        }

        SectionLabel(stringResource(R.string.guide_when_title), Modifier.padding(start = 4.dp, top = 28.dp, bottom = 12.dp))
        LinangCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
            listOf(
                R.string.guide_w1 to R.string.guide_w1v,
                R.string.guide_w2 to R.string.guide_w2v,
                R.string.guide_w3 to R.string.guide_w3v,
                R.string.guide_w4 to R.string.guide_w4v
            ).forEachIndexed { i, (k, v) ->
                if (i > 0) Hairline()
                InfoRow(Icons.Outlined.CalendarMonth, stringResource(k), stringResource(v))
            }
        }

        SectionLabel(stringResource(R.string.guide_care_title), Modifier.padding(start = 4.dp, top = 28.dp, bottom = 12.dp))
        LinangCard {
            listOf(
                stringResource(R.string.guide_c1),
                stringResource(R.string.guide_c2),
                stringResource(R.string.guide_c3, Calibration.DUE_MONTHS)
            ).forEach { tip ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Icon(Icons.Outlined.Build, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(tip, fontSize = 16.sp, lineHeight = 22.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            TextLink(stringResource(R.string.guide_calibrate), onCalibrate, Modifier.offset(x = (-12).dp))
        }
    }
}

@Composable
private fun Step(n: Int, lead: String, detail: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text("$n", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(lead) }
                append(" ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(detail) }
            },
            fontSize = 16.sp, lineHeight = 22.sp
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(value, fontSize = 15.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A bed seen from above, with five numbered test spots joined in a zigzag. */
@Composable
private fun ZigzagBed(modifier: Modifier) {
    val soil = Linang.colors.soilTop
    val edge = Linang.colors.soilDeep
    val line = MaterialTheme.colorScheme.primary
    val leaf = Linang.colors.goodBand
    val labelColor = MaterialTheme.colorScheme.onPrimary
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = labelColor)
    Canvas(modifier) {
        val inset = 6.dp.toPx()
        drawRoundRect(soil, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), CornerRadius(18.dp.toPx()))
        drawRoundRect(edge, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), CornerRadius(18.dp.toPx()), style = Stroke(3.dp.toPx()))
        // A few plants so it reads as a bed.
        listOf(0.18f to 0.5f, 0.5f to 0.22f, 0.82f to 0.5f, 0.5f to 0.78f, 0.34f to 0.35f, 0.66f to 0.65f).forEach { (fx, fy) ->
            drawCircle(leaf.copy(alpha = 0.55f), 9.dp.toPx(), Offset(size.width * fx, size.height * fy))
        }
        val pts = listOf(0.12f to 0.28f, 0.31f to 0.72f, 0.5f to 0.28f, 0.69f to 0.72f, 0.88f to 0.28f)
            .map { (fx, fy) -> Offset(size.width * fx, size.height * fy) }
        pts.zipWithNext { a, b ->
            drawLine(line, a, b, 2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        }
        pts.forEachIndexed { i, p ->
            drawCircle(Color.White, 15.dp.toPx(), p)
            drawCircle(line, 13.dp.toPx(), p)
            val t = measurer.measure("${i + 1}", labelStyle)
            drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
        }
    }
}
