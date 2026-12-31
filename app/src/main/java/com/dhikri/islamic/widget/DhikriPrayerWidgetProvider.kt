package com.dhikri.islamic.widget

import android.app.AlarmManager
import android.os.Build
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.dhikri.islamic.MainActivity
import com.dhikri.islamic.R
import com.dhikri.islamic.domain.util.PrayerTimesCalculator

class DhikriPrayerWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val NEXT = "com.dhikri.islamic.widget.NEXT"
        private fun tick(context: Context) = PendingIntent.getBroadcast(context, 5102,
            Intent(context, DhikriPrayerWidgetProvider::class.java).setAction(NEXT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, DhikriPrayerWidgetProvider::class.java))
            if (ids.isNotEmpty()) DhikriPrayerWidgetProvider().onUpdate(context, manager, ids)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NEXT) refresh(context) else super.onReceive(context, intent)
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(tick(context))
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences("dhikri_prayer_alarm_prefs", Context.MODE_PRIVATE)
        val cityName = prefs.getString("city_name", "عمّان") ?: "عمّان"
        val schedule = runCatching {
            PrayerTimesCalculator.computeSchedule(cityName, System.currentTimeMillis(),
                com.dhikri.islamic.data.update.PreAdhanReminderWorker.readConfig(context))
        }.getOrNull()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            5101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // The launcher renders seconds. Only request a refresh at the prayer boundary.
        val alarms = context.getSystemService(AlarmManager::class.java)
        val precise = if (alarms != null && schedule != null) {
            val at = schedule.nextPrayer.timeMillis
            try {
                if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
                    alarms.setExact(AlarmManager.RTC, at, tick(context))
                    true
                } else {
                    alarms.set(AlarmManager.RTC, at, tick(context))
                    false
                }
            } catch (_: SecurityException) {
                alarms.set(AlarmManager.RTC, at, tick(context))
                false
            }
        } else false
        val views = prayerStrip(context, schedule, precise)
        views.setOnClickPendingIntent(R.id.widget_root, pi)
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }
}
