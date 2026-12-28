package com.dhikri.islamic.data.preferences

import android.content.Context
import androidx.annotation.MainThread
import com.dhikri.islamic.domain.util.ActivityWeek

/** Store only page numbers and completed card totals. Tasbih already has its own daily log. */
internal class ActivityJournal(context: Context) {
    private val prefs = context.getSharedPreferences("activity_week", Context.MODE_PRIVATE)

    @MainThread
    fun recordPage(page: Int) {
        val dates = ActivityWeek.dates()
        val key = "pages_${dates.first()}"
        val previous = prefs.getStringSet(key, emptySet()).orEmpty()
        val updated = ActivityWeek.includePage(previous, page)
        if (updated != previous) edit(dates).putStringSet(key, updated).apply()
    }

    @MainThread
    fun completeCard() {
        val dates = ActivityWeek.dates()
        val key = "cards_${dates.first()}"
        edit(dates).putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    private fun edit(dates: List<String>) = prefs.edit().apply {
        for (key in prefs.all.keys) {
            if (key.substringAfter('_') !in dates) remove(key)
        }
    }

    fun summary(dates: List<String>, tasbih: Map<String, Int>) = ActivityWeek.summarize(
        dates,
        dates.associateWith { prefs.getStringSet("pages_$it", emptySet()).orEmpty() },
        dates.associateWith { prefs.getInt("cards_$it", 0) },
        tasbih
    )
}
