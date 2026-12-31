package com.dhikri.islamic.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import com.dhikri.islamic.R
import com.dhikri.islamic.domain.util.DailyPrayerSchedule
import com.dhikri.islamic.domain.util.PrayerTimeItem
import java.util.Locale

internal fun PrayerTimeItem.widgetTime(): String =
    String.format(Locale.forLanguageTag("ar-JO-u-nu-arab"), "%d:%02d", (hour24 + 11) % 12 + 1, minute) +
        if (hour24 < 12) " ص" else " م"

internal fun prayerStrip(context: Context, schedule: DailyPrayerSchedule?, precise: Boolean): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_dhikri_prayer)
    val next = schedule?.nextPrayer
    val timed = precise && next != null
    val density = context.resources.displayMetrics.density
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = ResourcesCompat.getFont(context, R.font.naskh_reading)
    }
    fun caption(id: Int, text: String, size: Float) {
        pen.textSize = size * density
        val bounds = Rect()
        pen.getTextBounds(text, 0, text.length, bounds)
        val inset = density.coerceAtLeast(1f)
        val image = Bitmap.createBitmap((bounds.width() + 2 * inset).toInt(),
            (bounds.height() + 2 * inset).toInt(), Bitmap.Config.ARGB_8888)
        Canvas(image).drawText(text, inset - bounds.left, inset - bounds.top, pen)
        views.setImageViewBitmap(id, image)
        views.setContentDescription(id, text)
    }
    views.setViewVisibility(R.id.widget_sample_name, View.GONE)
    views.setViewVisibility(R.id.widget_sample_time, View.GONE)
    caption(R.id.widget_prayer_name, next?.nameArabic ?: context.getString(R.string.app_name), 22f)
    caption(R.id.widget_city, schedule?.city?.nameArabic ?: context.getString(R.string.widget_city), 16f)
    caption(R.id.widget_prayer_time, next?.widgetTime() ?: "--:--", 21f)
    caption(R.id.widget_label, context.getString(if (timed) R.string.widget_remaining else R.string.widget_no_timer), 15f)
    views.setViewVisibility(R.id.widget_countdown, if (timed) View.VISIBLE else View.GONE)
    if (timed) {
        val deadline = SystemClock.elapsedRealtime() + next.timeMillis - System.currentTimeMillis()
        views.setChronometerCountDown(R.id.widget_countdown, true)
        views.setChronometer(R.id.widget_countdown, deadline, null, true)
    } else {
        views.setChronometer(R.id.widget_countdown, 0L, null, false)
    }
    return views
}
