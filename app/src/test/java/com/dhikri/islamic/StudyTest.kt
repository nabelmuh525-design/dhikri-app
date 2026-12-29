package com.dhikri.islamic

import com.dhikri.islamic.ui.screens.*
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import com.dhikri.islamic.data.local.IslamicToolsData
import com.dhikri.islamic.data.preferences.UserSettings
import java.util.*
import org.junit.Assert.*
import org.junit.Test

class StudyTest {
    @Test fun optInAndCityTimes() {
        assertFalse(UserSettings().timedScene)
        val city=PrayerTimesCalculator.cities.first { it.nameArabic=="عمّان" }
        for(month in 0..11) {
            val cal=Calendar.getInstance(TimeZone.getTimeZone(city.timeZoneId)).apply {set(2026,month,15,12,0)}
            val times=PrayerTimesCalculator.computeForDate(city,cal,includeSunrise=true)
            assertEquals(5,PrayerTimesCalculator.computeForDate(city,cal).size)
            for((name,phase) in mapOf("الفجر" to "dawn","الشروق" to "day","المغرب" to "sunset","العشاء" to "night")) {
                assertEquals(phase,scenePhase(city,times.first{it.nameArabic==name}.timeMillis))
            }
        }
    }
    @Test fun namesHaveMeanings() {
        val names=IslamicToolsData.asmaUlHusna
        assertEquals(99,names.map{it.name}.distinct().size)
        assertTrue(names.all{it.meaning.isNotBlank()})
    }
    @Test fun reciterSources() {
        assertEquals(listOf("husary", "minshawy", "abdulbasit"), ayahReciters.map { it.id })
        ayahReciters.forEach {
            val urls=ayahAudioCandidates(it.id,"002","255",262)
            assertTrue(urls.all{u->u.startsWith("https://")})
            assertTrue(urls.any{u->u.endsWith("/002255.mp3")})
        }
    }
}
