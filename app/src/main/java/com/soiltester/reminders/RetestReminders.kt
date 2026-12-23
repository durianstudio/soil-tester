package com.soiltester.reminders

import com.soiltester.L10n
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.soiltester.MainActivity
import com.soiltester.R
import com.soiltester.SoilTesterApp
import com.soiltester.data.model.Plot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * "Remind me to re-test" for a plot. Uses an inexact alarm (no exact-alarm permission needed;
 * a reminder landing within a few hours of the day is fine) and reschedules after reboot.
 */
object RetestReminders {

    private const val CHANNEL_ID = "retest_reminders"
    private const val EXTRA_PLOT_ID = "plot_id"
    private const val EXTRA_PLOT_NAME = "plot_name"

    fun schedule(context: Context, plot: Plot, dueAt: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.set(AlarmManager.RTC_WAKEUP, dueAt, pendingIntent(context, plot.id, plot.name))
    }

    fun cancel(context: Context, plotId: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(pendingIntent(context, plotId, null))
    }

    private fun pendingIntent(context: Context, plotId: Long, name: String?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_PLOT_ID, plotId)
            .putExtra(EXTRA_PLOT_NAME, name)
        // One alarm per plot: the request code is the plot id; extras don't affect matching.
        return PendingIntent.getBroadcast(
            context, plotId.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun notify(context: Context, plotId: Long, plotName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, L10n.s(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context, plotId.toInt(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(L10n.s(R.string.inbox_retest_title, plotName))
            .setContentText(L10n.s(R.string.reminder_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(("retest" + plotId).hashCode(), n)
    }

    class ReminderReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getLongExtra(EXTRA_PLOT_ID, -1)
            if (id <= 0) return
            val pending = goAsync()
            val app = context.applicationContext as SoilTesterApp
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val plot = app.database.plotDao().getById(id) ?: return@launch
                    if (plot.retestDueAt == null) return@launch // cancelled meanwhile
                    // Clear first: the alarm is spent even if notifications are turned off.
                    app.database.plotDao().setRetestDue(plot.id, null)
                    if (app.preferences.retestReminders.value) {
                        val latest = app.database.soilReadingDao().getLatestForPlot(plot.id)
                        app.inbox.retest(plot, latest)
                        notify(context, plot.id, plot.name)
                    }
                } finally {
                    pending.finish()
                }
            }
        }
    }

    /** Alarms don't survive a reboot; put back every pending reminder. */
    class BootReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
            val pending = goAsync()
            val app = context.applicationContext as SoilTesterApp
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    app.database.plotDao().getAll()
                        .filter { it.retestDueAt != null }
                        .forEach { schedule(context, it, it.retestDueAt!!.coerceAtLeast(System.currentTimeMillis() + 60_000)) }
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
