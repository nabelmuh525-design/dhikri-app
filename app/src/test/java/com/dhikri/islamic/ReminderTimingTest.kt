package com.dhikri.islamic

import com.dhikri.islamic.data.update.ReminderTiming
import com.dhikri.islamic.domain.util.PrayerCalculationConfig
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import org.junit.Assert.*
import org.junit.Test

class ReminderTimingTest {
    private val config = PrayerCalculationConfig()
    private val city = "عمّان"
    private val day = PrayerTimesCalculator.computeSchedule(city, 1798416000000L, config).prayers

    @Test fun beforeWindowSelectsCurrentPrayer() {
        for (p in day) assertEquals(p.timeMillis, ReminderTiming.next(city, p.timeMillis - 601000, config).timeMillis)
    }

    @Test fun openingDuringWindowSkipsToNextIncludingAfterIsha() {
        for (p in day) {
            val next = ReminderTiming.next(city, p.timeMillis - 300000, config)
            assertTrue(next.timeMillis > p.timeMillis)
        }
    }

    @Test fun rejectLateAndEarlyDelivery() {
        assertFalse(ReminderTiming.isBeforePrayer(1000, 999))
        assertTrue(ReminderTiming.isBeforePrayer(1000, 600999))
        assertFalse(ReminderTiming.isBeforePrayer(1000, 601000))
    }
}
