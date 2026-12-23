package com.soiltester.data

import com.soiltester.R
import com.soiltester.L10n
import com.soiltester.data.local.NotificationDao
import com.soiltester.data.model.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Writes entries into the in-app notification inbox (screen 15). */
class Inbox(private val dao: NotificationDao) {

    /** A just-saved reading that needs care. */
    suspend fun needsCare(plotName: String?, plotId: Long?, eval: Evaluation, readingId: Long) {
        if (eval.grade != Grade.NEEDS_CARE) return
        val worst = eval.results.filter { it.status != ValueStatus.OPTIMAL }.maxByOrNull { it.severity } ?: return
        dao.insert(
            AppNotification(
                kind = NotificationKind.NEEDS_CARE.id,
                title = L10n.s(R.string.inbox_care_title, plotName ?: L10n.s(R.string.inbox_care_your_soil)),
                body = L10n.s(R.string.inbox_care_body, FixGuide.headline(worst, eval.crop)),
                plotId = plotId,
                dedupeKey = "care-$readingId"
            )
        )
    }

    /** A re-test reminder came due. */
    suspend fun retest(plot: Plot, latest: SoilReading?) {
        val body = if (latest == null) L10n.s(R.string.inbox_retest_never)
        else {
            val days = ((System.currentTimeMillis() - latest.timestamp) / 86_400_000L).toInt()
            val eval = SoilScore.evaluate(latest, plot.cropInfo)
            val worst = eval.results.filter { it.status != ValueStatus.OPTIMAL }.maxByOrNull { it.severity }
            val since = L10n.p(R.plurals.inbox_retest_since, days, days)
            if (worst == null) L10n.s(R.string.inbox_retest_ok, since)
            else L10n.s(R.string.inbox_retest_check, since, worst.sensor.inSentence)
        }
        dao.insert(AppNotification(kind = NotificationKind.RETEST.id, title = L10n.s(R.string.inbox_retest_title, plot.name), body = body, plotId = plot.id))
    }

    /**
     * Adds the notices that depend on the date: last week's summary (dated Monday 8 AM)
     * and calibration coming due (two weeks ahead). Safe to call often; duplicates are ignored.
     */
    suspend fun refresh(readings: List<SoilReading>, plots: List<Plot>, calibration: Calibration, now: Long = System.currentTimeMillis()) {
        dao.deleteOlderThan(now - 90L * 86_400_000L)
        weekly(readings, plots, now)
        calibration.phCalibratedAt?.let { due("ph", it, now) }
        calibration.ecCalibratedAt?.let { due("ec", it, now) }
    }

    private suspend fun weekly(readings: List<SoilReading>, plots: List<Plot>, now: Long) {
        val monday = Calendar.getInstance().apply {
            timeInMillis = now
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 8); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis > now) add(Calendar.WEEK_OF_YEAR, -1)
        }
        val weekEnd = (monday.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 0) }.timeInMillis
        val weekStart = weekEnd - 7 * 86_400_000L
        val byId = plots.associateBy { it.id }
        // Latest test per plot during the week.
        val latest = readings.filter { it.timestamp in weekStart until weekEnd && it.plotId in byId }
            .sortedByDescending { it.timestamp }.distinctBy { it.plotId }
        if (latest.isEmpty()) return
        val scored = latest.map { r -> byId.getValue(r.plotId!!) to SoilScore.evaluate(r, byId.getValue(r.plotId).cropInfo).score }
        val avg = scored.map { it.second }.average().toInt()
        val best = scored.maxBy { it.second }.first
        val body = if (scored.size == 1) L10n.s(R.string.inbox_weekly_one, avg, best.name)
        else L10n.s(R.string.inbox_weekly_many, avg, scored.size, best.name)
        dao.insert(
            AppNotification(
                kind = NotificationKind.WEEKLY.id, title = L10n.s(R.string.inbox_weekly_title), body = body,
                createdAt = monday.timeInMillis,
                dedupeKey = "weekly-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(weekStart))
            )
        )
    }

    private suspend fun due(key: String, calibratedAt: Long, now: Long) {
        val due = Calendar.getInstance().apply { timeInMillis = calibratedAt; add(Calendar.MONTH, Calibration.DUE_MONTHS) }.timeInMillis
        val notifyAt = due - 14L * 86_400_000L
        if (now < notifyAt) return
        val day = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(due))
        dao.insert(
            AppNotification(
                kind = NotificationKind.CALIBRATION.id,
                title = L10n.s(R.string.inbox_cal_title, if (key == "ph") "pH" else Sensor.EC.shortLabel, day),
                body = L10n.s(if (key == "ph") R.string.inbox_cal_body_ph else R.string.inbox_cal_body_ec, Calibration.DUE_MONTHS),
                createdAt = notifyAt,
                dedupeKey = "cal-$key-$due"
            )
        )
    }
}
