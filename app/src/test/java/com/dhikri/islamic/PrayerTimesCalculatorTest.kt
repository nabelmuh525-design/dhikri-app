package com.dhikri.islamic

import com.dhikri.islamic.domain.util.*
import org.junit.Assert.*
import org.junit.Test
import com.dhikri.islamic.data.preferences.UserSettings
import com.dhikri.islamic.data.preferences.prayerConfig
import java.util.Calendar
import java.util.TimeZone

class PrayerTimesCalculatorTest {
    @Test fun ishaAfterMidnightStaysNextUntilItsOwnDeadline() {
        val city = PrayerTimesCalculator.cityByName("أوسلو")
        val evening = dateInCity(city, 2027, 6, 15)
        val nextDay = dateInCity(city, 2027, 6, 16)
        val isha = PrayerTimesCalculator.computeForDate(city, evening).last()
        val fajr = PrayerTimesCalculator.computeForDate(city, nextDay).first()
        assertEquals(0, isha.hour24)
        assertTrue(isha.minute > 0)
        val before = PrayerTimesCalculator.computeScheduleForCity(city, isha.timeMillis - 1L)
        assertEquals(isha, before.nextPrayer)
        assertEquals(1L, before.millisRemaining)
        assertEquals(fajr, before.prayers.first())
        assertEquals(fajr, PrayerTimesCalculator.computeScheduleForCity(city, isha.timeMillis).nextPrayer)
    }

    @Test fun midnightDoesNotRepeatAnAlreadyCompletedIsha() {
        val city = PrayerTimesCalculator.cityByName("عمّان")
        val midnight = dateInCity(city, 2027, 1, 1).apply { set(Calendar.HOUR_OF_DAY, 0) }
        val schedule = PrayerTimesCalculator.computeScheduleForCity(city, midnight.timeInMillis)
        assertEquals(schedule.prayers.first(), schedule.nextPrayer)
        assertEquals("الفجر", schedule.nextPrayer.nameArabic)
    }

    @Test fun prayerSettingsPreserveAllAdjustments() {
        val settings = UserSettings(asrMadhabKey = "hanafi", highLatitudeRuleKey = "middle_of_night",
            offsetFajrMin = -2, offsetDhuhrMin = 3, offsetAsrMin = -4,
            offsetMaghribMin = 5, offsetIshaMin = 6)
        val config = settings.prayerConfig()
        assertEquals(AsrMadhab.HANAFI, config.asrMadhab)
        assertEquals(HighLatitudeRule.MIDDLE_OF_THE_NIGHT, config.highLatitudeRule)
        assertEquals(PrayerOffsets(-2,3,-4,5,6), config.offsets)
        assertEquals(PrayerCalculationConfig(), UserSettings().prayerConfig())
    }

    @Test fun minuteCachePreservesNextPrayerAtTransition() {
        val city = PrayerTimesCalculator.cityByName("عمّان")
        val base = dateInCity(city, 2026, 12, 30).timeInMillis
        val boundary = PrayerTimesCalculator.computeSchedule(city.nameArabic, base).nextPrayer.timeMillis
        for (delta in listOf(-1L, 0L, 1L, 59_999L)) {
            val time = boundary + delta
            val exact = PrayerTimesCalculator.computeSchedule(city.nameArabic, time)
            val rounded = PrayerTimesCalculator.computeSchedule(city.nameArabic, time / 60000L * 60000L)
            assertEquals(exact.nextPrayer.timeMillis, rounded.nextPrayer.timeMillis)
        }
    }


    private fun dateInCity(city: PrayerCity, year: Int, month1Based: Int, day: Int): Calendar {
        return Calendar.getInstance(TimeZone.getTimeZone(city.timeZoneId)).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    @Test
    fun amman_jordanAwqaf_monotonicAndRealistic() {
        val city = PrayerTimesCalculator.cityByName("عمّان")
        val prayers = PrayerTimesCalculator.computeForDate(
            city,
            dateInCity(city, 2026, 3, 21),
            PrayerCalculationConfig(method = CalculationMethod.JORDAN_AWQAF)
        )
        assertEquals(5, prayers.size)
        for (i in 0 until 4) {
            assertTrue("Prayer ${prayers[i].nameArabic} must precede ${prayers[i + 1].nameArabic}",
                prayers[i].timeMillis < prayers[i + 1].timeMillis)
        }
        assertTrue("Amman Fajr in March should be between 4:00 and 6:00", prayers[0].hour24 in 4..5)
        assertTrue("Amman Dhuhr in March should be between 12:00 and 13:59", prayers[1].hour24 in 12..13)
    }

    @Test
    fun makkah_madinah_cairo_london_newYork_allValidAndMonotonic() {
        val testCities = listOf("مكة المكرمة", "المدينة المنورة", "القاهرة", "لندن", "نيويورك")
        testCities.forEach { name ->
            val city = PrayerTimesCalculator.cityByName(name)
            val prayers = PrayerTimesCalculator.computeForDate(
                city,
                dateInCity(city, 2026, 6, 21),
                PrayerCalculationConfig(method = city.defaultMethod)
            )
            assertEquals(5, prayers.size)
            for (i in 0 until 4) {
                assertTrue("$name ordering failed", prayers[i].timeMillis < prayers[i + 1].timeMillis)
            }
        }
    }

    @Test
    fun hanafiAsr_isLaterThanShafiAsr() {
        val city = PrayerTimesCalculator.cityByName("عمّان")
        val date = dateInCity(city, 2026, 6, 15)
        val shafi = PrayerTimesCalculator.computeForDate(city, date, PrayerCalculationConfig(asrMadhab = AsrMadhab.SHAFI))
        val hanafi = PrayerTimesCalculator.computeForDate(city, date, PrayerCalculationConfig(asrMadhab = AsrMadhab.HANAFI))
        assertTrue("Hanafi Asr must be later than Shafi Asr", hanafi[2].timeMillis > shafi[2].timeMillis)
    }

    @Test
    fun london_dstSummerVsWinter_shiftsDhuhrByApproxOneHour() {
        val london = PrayerTimesCalculator.cityByName("لندن")
        val winter = PrayerTimesCalculator.computeForDate(london, dateInCity(london, 2026, 1, 15))
        val summer = PrayerTimesCalculator.computeForDate(london, dateInCity(london, 2026, 7, 15))
        val winterDhuhrMin = winter[1].hour24 * 60 + winter[1].minute
        val summerDhuhrMin = summer[1].hour24 * 60 + summer[1].minute
        val diff = summerDhuhrMin - winterDhuhrMin
        assertTrue("London summer DST Dhuhr should be ~50-70 min later than winter (actual=$diff)", diff in 45..75)
    }

    @Test
    fun manualOffsets_shiftExactMinutes() {
        val city = PrayerTimesCalculator.cityByName("عمّان")
        val date = dateInCity(city, 2026, 4, 10)
        val base = PrayerTimesCalculator.computeForDate(city, date, PrayerCalculationConfig())
        val shifted = PrayerTimesCalculator.computeForDate(
            city,
            date,
            PrayerCalculationConfig(offsets = PrayerOffsets(fajr = 5, maghrib = -3))
        )
        assertEquals(5 * 60_000L, shifted[0].timeMillis - base[0].timeMillis)
        assertEquals(-3 * 60_000L, shifted[3].timeMillis - base[3].timeMillis)
    }

    @Test
    fun highLatitude_polarSummer_producesMonotonicNonNaNResults() {
        val oslo = PrayerCity("أوسلو", 59.9139, 10.7522, "Europe/Oslo", CalculationMethod.MWL)
        val tromso = PrayerCity("ترومسو", 69.6492, 18.9553, "Europe/Oslo", CalculationMethod.MWL)
        listOf(oslo, tromso).forEach { city ->
            val prayers = PrayerTimesCalculator.computeForDate(
                city,
                dateInCity(city, 2026, 6, 21),
                PrayerCalculationConfig(method = CalculationMethod.MWL, highLatitudeRule = HighLatitudeRule.ANGLE_BASED)
            )
            assertEquals(5, prayers.size)
            for (i in 0 until 4) {
                assertTrue("Polar monotonic ordering failed for ${city.nameArabic}", prayers[i].timeMillis < prayers[i + 1].timeMillis)
            }
        }
    }

    @Test
    fun midnightCrossing_selectsTomorrowFajr() {
        val city = PrayerTimesCalculator.cityByName("عمّان")
        val lateNight = Calendar.getInstance(TimeZone.getTimeZone(city.timeZoneId)).apply {
            set(2026, Calendar.MAY, 10, 23, 55, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val schedule = PrayerTimesCalculator.computeScheduleForCity(city, lateNight.timeInMillis)
        assertEquals("الفجر", schedule.nextPrayer.nameArabic)
        assertTrue("Next Fajr must be strictly in the future", schedule.nextPrayer.timeMillis > lateNight.timeInMillis)
    }
}
