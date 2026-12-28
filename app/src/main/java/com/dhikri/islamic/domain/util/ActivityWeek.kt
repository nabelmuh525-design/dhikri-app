package com.dhikri.islamic.domain.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal data class ActivityDay(
    val iso: String,
    val pages: Int,
    val cards: Int,
    val beads: Int
)

internal object ActivityWeek {
    const val VIEW_TIME_MS = 5_000L

    // Local calendar days, including when the UTC offset changes during the week.
    fun dates(now: Calendar = Calendar.getInstance()): List<String> {
        val calendar = now.clone() as Calendar
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = calendar.timeZone }
        return List(7) {
            format.format(calendar.time).also { calendar.add(Calendar.DAY_OF_MONTH, -1) }
        }
    }

    fun includePage(pages: Set<String>, page: Int): Set<String> =
        if (page in 1..604) pages + page.toString() else pages

    fun summarize(
        days: List<String>,
        pages: Map<String, Set<String>>,
        cards: Map<String, Int>,
        beads: Map<String, Int>
    ) = days.map { day ->
        ActivityDay(day, pages[day].orEmpty().size, cards[day] ?: 0, beads[day] ?: 0)
    }
}
