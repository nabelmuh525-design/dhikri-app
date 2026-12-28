package com.dhikri.islamic.data.update

import com.dhikri.islamic.domain.util.PrayerCalculationConfig
import com.dhikri.islamic.domain.util.PrayerTimesCalculator

internal object ReminderTiming {
    const val LEAD = 10 * 60_000L

    fun next(city: String, now: Long, config: PrayerCalculationConfig) =
        PrayerTimesCalculator.computeSchedule(city, now + LEAD, config).nextPrayer

    fun isBeforePrayer(trigger: Long, now: Long) = now in trigger until (trigger + LEAD)
}
