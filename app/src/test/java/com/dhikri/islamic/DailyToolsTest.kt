package com.dhikri.islamic

import com.dhikri.islamic.ui.screens.*
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import org.junit.Assert.*
import org.junit.Test

class DailyToolsTest {
    @Test fun uninterruptedReading() {
        for (total in 29..30) {
            val pages = (1..total).flatMap { portion(it,total).toList() }
            assertEquals((1..604).toList(), pages)
            for (done in 0..603) {
                val next = (1..total).map { portion(it,total) }.first { it.last > done }
                assertTrue(done+1 in next)
            }
        }
    }
    @Test fun hidingAndRestoring() {
        assertEquals(Shortcut.entries.toList(),Shortcut.decode(null))
        assertEquals(listOf(Shortcut.MORE),Shortcut.decode(""))
        assertEquals(listOf(Shortcut.AUDIO,Shortcut.QURAN,Shortcut.MORE),Shortcut.decode("AUDIO,QURAN,AUDIO,old"))
        assertEquals(Shortcut.entries.reversed(),Shortcut.decode(Shortcut.entries.reversed().joinToString(","){it.name}))
    }
    @Test fun references() {
        assertEquals(setOf("daily/SUNNAH","daily/PILGRIM","daily/WIDGET","daily/FLOATING","daily/TAJWEED","daily/RAMADAN"), DailyPage.entries.map{it.route}.toSet())
        val rows = umrah + hajj + practices
        rows.forEach {
            assertTrue(it.title.isNotBlank() && it.text.isNotBlank())
            assertTrue(it.source.any(Char::isDigit))
        }
        assertEquals(4,umrah.size)
        assertEquals(8,hajj.size)
        assertEquals(7,practices.size)
    }
    @Test fun tajweedExamples() {
        assertEquals(listOf(13 to 33,99 to 7,2 to 5,2 to 27,113 to 2,108 to 1,112 to 3,112 to 1),
            lessons.map { it.surah to it.verse })
        assertTrue(lessons.all{it.hint.contains("«") && it.hint.contains("»")})
    }
    @Test fun savedAudio() {
        val saved = savedTracks(setOf("husr:1","ayyub:114","missing:1","husr:115","husr:0","husr:other"))
        assertEquals(setOf("husr:1","ayyub:114"),saved.map{it.first}.toSet())
        assertTrue(saved.single{it.third==1}.second.contains("الحصري"))
    }
    @Test fun radioSections() {
        val all = com.dhikri.islamic.data.podcast.QuranRadio.stations
        val groups = listOf(0,1,3).map { tab -> all.filter { it.inRadioTab(tab,emptySet()) } }
        assertEquals(listOf(12,19,3),groups.map { it.size })
        assertEquals(all.toSet(),groups.flatten().toSet())
        assertTrue(groups[1].none { it.regional })
        assertEquals(listOf(all.last()),all.filter { it.inRadioTab(2,setOf(all.last().trackId)) })
    }
    @Test fun boundaryAndFastingTimes() {
        for (city in PrayerTimesCalculator.cities) {
            val s = PrayerTimesCalculator.computeScheduleForCity(city,1800000000000L)
            assertTrue(s.prayers.single { it.nameArabic=="الفجر" }.timeMillis < s.prayers.single { it.nameArabic=="المغرب" }.timeMillis)
            for (p in s.prayers) {
                val next = PrayerTimesCalculator.computeScheduleForCity(city,p.timeMillis)
                assertTrue(next.nextPrayer.timeMillis > p.timeMillis)
                assertNotEquals(p.nameArabic,next.nextPrayer.nameArabic)
            }
        }
    }
}
