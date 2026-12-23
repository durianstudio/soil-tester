package com.soiltester.ui.components

import com.soiltester.R
import com.soiltester.L10n
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Dates {
    /** Calendar days from [ts] to today: 0 = today, 1 = yesterday. */
    fun dayDiff(ts: Long): Int {
        fun noon(c: Calendar) = c.apply {
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val a = noon(Calendar.getInstance().apply { timeInMillis = ts })
        val b = noon(Calendar.getInstance())
        // Rounded, so a daylight-saving hour can't tip it either way.
        return Math.round((b - a) / 86_400_000.0).toInt()
    }

    private fun time(ts: Long) = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
    fun day(ts: Long): String = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ts))

    /** "Today, 7:42 AM", "Yesterday, 6:15 PM" or "26 Oct, 8:05 AM". */
    fun withTime(ts: Long): String = when (dayDiff(ts)) {
        0 -> L10n.s(R.string.date_today_time, time(ts))
        1 -> L10n.s(R.string.date_yesterday_time, time(ts))
        else -> L10n.s(R.string.date_day_time, day(ts), time(ts))
    }

    /** "today, 7:42 AM", "yesterday" or "26 Oct" — for "Tested …". */
    fun tested(ts: Long): String = when (dayDiff(ts)) {
        0 -> L10n.s(R.string.date_today_lower, time(ts))
        1 -> L10n.s(R.string.date_yesterday_lower)
        else -> day(ts)
    }
}
