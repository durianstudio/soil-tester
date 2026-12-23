package com.soiltester.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import androidx.core.content.FileProvider
import com.soiltester.L10n
import com.soiltester.R
import com.soiltester.SoilTesterApp
import com.soiltester.data.model.*
import com.soiltester.ui.components.Dates
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The report behind "Share report" on Results and plot results: one reading, judged against its
 * crop exactly as the app judges it (score, statuses, fix steps), in the app's language.
 */
object PdfReportGenerator {

    fun generate(context: Context, reading: SoilReading, useFahrenheit: Boolean = false): Intent? {
        val crop = Crop.fromId(reading.crop)
        val calibration = (context.applicationContext as SoilTesterApp).preferences.calibration.value
        val report = Report(reading, crop, SoilScore.evaluate(reading, crop), calibration, useFahrenheit)

        // Lay out once without drawing to count pages, so each footer can say "Page 1 of 2".
        val pages = report.render(null)
        val doc = PdfDocument()
        report.render(doc, pages)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(reading.timestamp))
        val name = (reading.label ?: "soil").lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "soil" }
        val file = File(dir, "linang_${name}_$stamp.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val title = listOfNotNull(reading.label, Dates.day(reading.timestamp)).joinToString(" · ")
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, L10n.s(R.string.pdf_subject, title))
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

// ---- Layout --------------------------------------------------------------------------------

private const val PAGE_W = 595 // A4 in points
private const val PAGE_H = 842
private const val M = 40f // margin
private const val CONTENT_W = PAGE_W - 2 * M
private const val FOOTER_TOP = PAGE_H - 58f

// The app's light theme.
private val FOREST = Color.rgb(0x1F, 0x5B, 0x3A)
private val INK = Color.rgb(0x18, 0x21, 0x1B)
private val MUTED = Color.rgb(0x5C, 0x65, 0x5E)
private val HAIRLINE = Color.rgb(0xE6, 0xE8, 0xE2)
private val GOOD_BG = Color.rgb(0xDD, 0xEF, 0xE3)
private val FAIR = Color.rgb(0x8F, 0x5B, 0x00)
private val FAIR_ACCENT = Color.rgb(0xC0, 0x7A, 0x10)
private val FAIR_BG = Color.rgb(0xFA, 0xEA, 0xCB)
private val CARE = Color.rgb(0xA5, 0x3A, 0x1C)
private val CARE_BG = Color.rgb(0xF7, 0xDD, 0xD3)

private val BOLD: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
private val REGULAR: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

private fun paint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size; this.color = color; typeface = if (bold) BOLD else REGULAR
}

private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

private class Report(
    val reading: SoilReading,
    val crop: Crop,
    val eval: Evaluation,
    val calibration: Calibration,
    val fahrenheit: Boolean
) {
    private var doc: PdfDocument? = null
    private var page: PdfDocument.Page? = null
    private var canvas: Canvas = Canvas()
    private var pageNo = 0
    private var totalPages = 1
    private var y = 0f
    private val scratch = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8))
    private val generated = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date())

    /** Draws into [target], or only measures when it's null. Returns the number of pages. */
    fun render(target: PdfDocument?, pages: Int = 1): Int {
        doc = target; totalPages = pages; pageNo = 0
        newPage()
        header()
        title()
        scoreCard()
        readingsTable()
        advice()
        finishPage()
        return pageNo
    }

    // ---- pages

    private fun newPage() {
        pageNo++
        val d = doc
        if (d != null) {
            page = d.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            canvas = page!!.canvas
        } else canvas = scratch
        y = M
        if (pageNo > 1) y += 8f
    }

    private fun finishPage() {
        footer()
        page?.let { doc?.finishPage(it) }
        page = null
    }

    /** Starts a new page if [h] points won't fit above the footer. */
    private fun ensure(h: Float) {
        if (y + h > FOOTER_TOP - 10f) {
            finishPage(); newPage()
        }
    }

    private fun layout(text: CharSequence, p: TextPaint, width: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, width.toInt())
            .setAlignment(align).setLineSpacing(0f, 1.1f).setIncludePad(false).build()

    private fun drawLayout(l: StaticLayout, x: Float, top: Float) {
        canvas.save(); canvas.translate(x, top); l.draw(canvas); canvas.restore()
    }

    // ---- sections

    private fun header() {
        val s = 26f
        canvas.drawRoundRect(RectF(M, y, M + s, y + s), 7f, 7f, fill(FOREST))
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 1.6f; strokeCap = Paint.Cap.ROUND }
        for (fy in floatArrayOf(0.5f, 0.62f, 0.74f)) canvas.drawLine(M + s * 0.27f, y + s * fy, M + s * 0.73f, y + s * fy, ink)
        canvas.drawLine(M + s * 0.5f, y + s * 0.42f, M + s * 0.5f, y + s * 0.24f, ink)
        canvas.drawLine(M + s * 0.42f, y + s * 0.31f, M + s * 0.5f, y + s * 0.24f, ink)
        canvas.drawLine(M + s * 0.58f, y + s * 0.31f, M + s * 0.5f, y + s * 0.24f, ink)
        canvas.drawText("Linang", M + s + 9f, y + 19f, paint(16f, INK, bold = true))
        val label = L10n.s(R.string.pdf_title)
        val lp = paint(11f, MUTED, bold = true)
        canvas.drawText(label.uppercase(), PAGE_W - M - lp.measureText(label.uppercase()), y + 17f, lp)
        y += s + 16f
    }

    private fun title() {
        val heading = listOfNotNull(reading.label, crop.label.takeIf { crop != Crop.GENERAL }).joinToString(" · ")
            .ifEmpty { L10n.s(R.string.pdf_title) }
        val hl = layout(heading, paint(22f, INK, bold = true), CONTENT_W)
        drawLayout(hl, M, y); y += hl.height + 6f
        val tested = SimpleDateFormat("d MMMM yyyy, h:mm a", Locale.getDefault()).format(Date(reading.timestamp))
        canvas.drawText(L10n.s(R.string.pdf_tested, tested), M, y + 11f, paint(11.5f, MUTED))
        y += 26f

        // Location · Probe · Calibration in three columns.
        val cal = if (calibration.phCalibratedAt == null && calibration.ecCalibratedAt == null) L10n.s(R.string.pdf_cal_none)
        else L10n.s(
            R.string.pdf_cal_value,
            calibration.phCalibratedAt?.let { Dates.day(it) } ?: "–",
            calibration.ecCalibratedAt?.let { Dates.day(it) } ?: "–"
        )
        val loc = if (reading.latitude != null && reading.longitude != null)
            String.format(Locale.US, "%.5f, %.5f", reading.latitude, reading.longitude) else "–"
        val cols = listOf(
            L10n.s(R.string.pdf_location) to loc,
            L10n.s(R.string.pdf_probe) to (reading.deviceName ?: "–"),
            L10n.s(R.string.pdf_calibration) to cal
        )
        val colW = CONTENT_W / 3
        var tallest = 0f
        cols.forEachIndexed { i, (k, v) ->
            val x = M + i * colW
            canvas.drawText(k, x, y + 9f, paint(9.5f, MUTED, bold = true))
            val vl = layout(v, paint(10.5f, INK), colW - 12f)
            drawLayout(vl, x, y + 14f)
            tallest = maxOf(tallest, 14f + vl.height)
        }
        y += tallest + 14f
    }

    private fun scoreCard() {
        val (bg, _) = gradeColors(eval.grade)
        val sentence = L10n.s(R.string.results_in_range, eval.inRange, eval.results.size,
            if (crop == Crop.GENERAL) L10n.s(R.string.ph_most_crops) else crop.label.lowercase())
        val textW = CONTENT_W - 140f
        val sl = layout(sentence, paint(11f, Color.argb(235, 255, 255, 255)), textW)
        val h = 76f + sl.height
        ensure(h)
        canvas.drawRoundRect(RectF(M, y, M + CONTENT_W, y + h), 16f, 16f, fill(bg))
        val x = M + 22f
        canvas.drawText(L10n.s(R.string.soil_health_caps), x, y + 22f, paint(9.5f, Color.argb(220, 255, 255, 255), bold = true))
        val big = paint(40f, Color.WHITE, bold = true)
        val score = "${eval.score}"
        canvas.drawText(score, x, y + 60f, big)
        canvas.drawText(L10n.s(R.string.score_grade, eval.grade.label), x + big.measureText(score) + 4f, y + 60f, paint(14f, Color.WHITE, bold = true))
        drawLayout(sl, x, y + 67f)
        // Score ring on the right, as on the Results screen.
        val r = 30f
        val cx = M + CONTENT_W - 22f - r
        val cy = y + h / 2
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND }
        ring.color = Color.argb(70, 255, 255, 255)
        canvas.drawCircle(cx, cy, r, ring)
        ring.color = Color.WHITE
        canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * eval.score / 100f, false, ring)
        y += h + 18f
    }

    private fun readingsTable() {
        ensure(60f)
        canvas.drawText(L10n.s(R.string.readings), M, y + 14f, paint(15f, INK, bold = true))
        val target = if (crop == Crop.GENERAL) L10n.s(R.string.general_targets) else L10n.s(R.string.targets_for, crop.label)
        val tp = paint(10.5f, FOREST, bold = true)
        canvas.drawText(target, PAGE_W - M - tp.measureText(target), y + 14f, tp)
        y += 28f

        val cName = M; val cValue = M + 190f; val cTarget = M + 300f; val cStatus = M + 410f
        val hp = paint(9f, MUTED, bold = true)
        canvas.drawText(L10n.s(R.string.pdf_col_reading).uppercase(), cName, y, hp)
        canvas.drawText(L10n.s(R.string.pdf_col_value).uppercase(), cValue, y, hp)
        canvas.drawText(L10n.s(R.string.pdf_col_target).uppercase(), cTarget, y, hp)
        canvas.drawText(L10n.s(R.string.pdf_col_status).uppercase(), cStatus, y, hp)
        y += 8f
        val line = Paint().apply { color = HAIRLINE; strokeWidth = 1f }
        canvas.drawLine(M, y, M + CONTENT_W, y, line)

        val rowH = 21f
        for (res in eval.results) {
            ensure(rowH)
            val base = y + 14.5f
            canvas.drawText(res.sensor.label, cName, base, paint(11f, INK))
            canvas.drawText(SensorFormat.withUnit(res.sensor, res.value, fahrenheit), cValue, base, paint(11f, INK, bold = true))
            canvas.drawText(SensorFormat.range(res.sensor, res.target, fahrenheit), cTarget, base, paint(11f, MUTED))
            pill(res.status.label, cStatus, y + 2.5f, statusColors(res.status))
            y += rowH
            canvas.drawLine(M, y, M + CONTENT_W, y, line)
        }
        y += 20f
    }

    private fun advice() {
        val worst = eval.results.filter { it.status != ValueStatus.OPTIMAL }.maxByOrNull { it.severity }
        ensure(70f)
        canvas.drawText(L10n.s(R.string.pdf_what_to_do), M, y + 14f, paint(15f, INK, bold = true))
        y += 26f

        if (worst == null) {
            val tl = layout(L10n.s(R.string.all_in_range_title), paint(13f, FOREST, bold = true), CONTENT_W)
            val bl = layout(L10n.s(R.string.results_good_body, crop.label.lowercase()), paint(11f, INK), CONTENT_W)
            ensure(tl.height + bl.height + 10f)
            drawLayout(tl, M, y); y += tl.height + 4f
            drawLayout(bl, M, y); y += bl.height + 18f
            return
        }

        val npkFine = eval.results.filter { it.sensor.isNutrient }.all { it.status == ValueStatus.OPTIMAL }
        val fix = FixGuide.fix(worst, npkFine)
        val (accent, _) = statusColors(worst.status)
        val head = layout(FixGuide.headline(worst, crop), paint(13f, accent, bold = true), CONTENT_W)
        val range = SensorFormat.range(worst.sensor, worst.target, fahrenheit)
        val why = if (crop == Crop.GENERAL) L10n.s(R.string.most_crops_best, range, fix.why)
            else L10n.s(R.string.crop_best, crop.singular, range, fix.why, crop.singular.lowercase())
        val whyL = layout(why, paint(11f, MUTED), CONTENT_W)
        ensure(head.height + whyL.height + 40f)
        drawLayout(head, M, y); y += head.height + 4f
        drawLayout(whyL, M, y); y += whyL.height + 12f

        // Numbered steps: circle, bold lead, then the detail.
        fix.steps.forEachIndexed { i, step ->
            val text = SpannableStringBuilder(step.lead).apply {
                setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (step.detail.isNotEmpty()) append(" ").append(step.detail)
            }
            val sl = layout(text, paint(11f, INK), CONTENT_W - 30f)
            ensure(maxOf(sl.height.toFloat(), 18f) + 6f)
            canvas.drawCircle(M + 9f, y + 8f, 9f, fill(FOREST))
            val np = paint(9.5f, Color.WHITE, bold = true)
            val n = "${i + 1}"
            canvas.drawText(n, M + 9f - np.measureText(n) / 2, y + 11.5f, np)
            drawLayout(sl, M + 28f, y + 1f)
            y += maxOf(sl.height.toFloat(), 18f) + 6f
        }
        y += 8f

        // The other readings that are off, with the short advice the Results screen shows.
        val others = eval.advice.filter { it.sensor != worst.sensor }.take(3)
        if (others.isNotEmpty()) {
            ensure(48f) // keep the heading with its first item
            canvas.drawText(L10n.s(R.string.pdf_also_check), M, y + 12f, paint(13f, INK, bold = true))
            y += 22f
            for (a in others) {
                val text = SpannableStringBuilder(a.title).apply {
                    setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    append(". ").append(a.body)
                }
                val al = layout(text, paint(10f, INK), CONTENT_W - 14f)
                ensure(al.height + 6f)
                canvas.drawCircle(M + 3f, y + 7f, 2.5f, fill(MUTED))
                drawLayout(al, M + 14f, y)
                y += al.height + 6f
            }
            y += 8f
        }
    }

    private fun footer() {
        val line = Paint().apply { color = HAIRLINE; strokeWidth = 1f }
        canvas.drawLine(M, FOOTER_TOP, M + CONTENT_W, FOOTER_TOP, line)
        // Disclaimer under the rule, then "Made with Linang" and the page number.
        val dl = layout(L10n.s(R.string.pdf_disclaimer), paint(8.5f, MUTED), CONTENT_W)
        drawLayout(dl, M, FOOTER_TOP + 7f)
        val fy = FOOTER_TOP + 7f + dl.height + 14f
        val fp = paint(9f, MUTED)
        canvas.drawText(L10n.s(R.string.pdf_footer, generated), M, fy, fp)
        if (totalPages > 1) {
            val pg = L10n.s(R.string.pdf_page, pageNo, totalPages)
            canvas.drawText(pg, PAGE_W - M - fp.measureText(pg), fy, fp)
        }
    }

    // ---- bits

    private fun pill(text: String, x: Float, top: Float, colors: Pair<Int, Int>) {
        val p = paint(9.5f, colors.first, bold = true)
        val w = p.measureText(text) + 16f
        canvas.drawRoundRect(RectF(x, top, x + w, top + 16f), 8f, 8f, fill(colors.second))
        canvas.drawText(text, x + 8f, top + 11.5f, p)
    }

    /** Text colour and background for a reading's status pill, as in the app. */
    private fun statusColors(s: ValueStatus) = when (s) {
        ValueStatus.OPTIMAL -> FOREST to GOOD_BG
        else -> FAIR to FAIR_BG
    }

    /** Score card background (and its pale version) for a grade. */
    private fun gradeColors(g: Grade) = when (g) {
        Grade.GOOD -> FOREST to GOOD_BG
        Grade.FAIR -> FAIR_ACCENT to FAIR_BG
        Grade.NEEDS_CARE -> CARE to CARE_BG
    }
}
