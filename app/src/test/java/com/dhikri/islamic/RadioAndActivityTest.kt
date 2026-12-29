package com.dhikri.islamic

import com.dhikri.islamic.data.podcast.PodcastPlaybackState
import com.dhikri.islamic.data.podcast.QuranRadio
import com.dhikri.islamic.domain.util.ActivityWeek
import java.net.URI
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class RadioAndActivityTest {
    @Test fun radioRetriesAreBounded() {
        assertEquals(listOf(1000L,3000L,6000L,null,null), (0..4).map(QuranRadio::retryDelay))
    }

    @Test fun onlyPinnedStreamsWithUniqueIds() {
        val stations = QuranRadio.stations
        assertEquals(22, stations.mapNotNull { it.country }.distinct().size)
        assertEquals(12, stations.count { it.country == null })
        assertNull(QuranRadio.find("radio_79"))
        assertNull(QuranRadio.find("radio_108"))
        assertEquals(stations.size, stations.distinctBy { it.trackId }.size)
        assertEquals(stations.size, stations.distinctBy { it.stream }.size)
        stations.forEach {
            val uri = URI(it.stream)
            assertEquals("https", uri.scheme)
            assertTrue(uri.host in setOf("backup.qurango.net","serverkw.quran-uni.com","jrtv-live.ercdn.net",
                "streaming.zaytonatube.com","awwabradio.com","audio.osina.cloud","l3.itworkscdn.net",
                "halo.streamerr.co","tijaniyyah.asuscomm.com","webradio1.tda.dz","stream.zeno.fm"))
            if (it.country == null) {
                assertEquals("backup.qurango.net", uri.host)
                assertTrue(uri.path.matches(Regex("/radio/[a-z_]+")))
                assertEquals("serverkw.quran-uni.com", URI(it.source(1)).host)
                assertEquals("https", URI(it.source(1)).scheme)
                assertEquals(it.stream, it.source(2))
            }
            assertSame(it, QuranRadio.find(it.trackId))
        }
        assertEquals("محمود خليل الحصري", QuranRadio.find("radio_74")?.name)
        assertNull(QuranRadio.find("https://example.com/stream"))
        assertNull(QuranRadio.find("quran_74"))
    }

    @Test fun liveIsSeparateFromRecitationsAndPodcasts() {
        val radio = PodcastPlaybackState(showId = QuranRadio.GROUP, episodeId = "radio_74")
        assertTrue(radio.isRadio)
        assertFalse(radio.copy(showId = "quran_74").isRadio)
        assertFalse(radio.copy(showId = "podcast").isRadio)
        assertFalse(PodcastPlaybackState().isRadio)
    }

    @Test fun localWeekAcrossYearBoundary() {
        val today = Calendar.getInstance(TimeZone.getTimeZone("Asia/Amman"), Locale.US).apply {
            clear()
            set(2027, Calendar.JANUARY, 1, 0, 1)
        }
        val dates = ActivityWeek.dates(today)
        assertEquals(7, dates.size)
        assertEquals("2027-01-01", dates.first())
        assertEquals("2026-12-26", dates.last())
        assertEquals(2027, today.get(Calendar.YEAR))
    }

    @Test fun samePageCountedOnlyOncePerDay() {
        var pages = emptySet<String>()
        for (p in listOf(0, 1, 1, 604, 605, -1, 604)) pages = ActivityWeek.includePage(pages, p)
        assertEquals(setOf("1", "604"), pages)
        val days = listOf("2026-12-29", "2026-12-28")
        val totals = ActivityWeek.summarize(days, days.associateWith { pages }, emptyMap(), emptyMap())
        assertEquals(listOf(2, 2), totals.map { it.pages })
    }

    @Test fun emptyDaysAndPastTotalsStaySeparate() {
        val days = listOf("2026-12-29", "2026-12-28", "2026-12-27")
        val week = ActivityWeek.summarize(days, emptyMap(), mapOf(days.first() to 2),
            mapOf(days.last() to 1234, "2026-12-01" to 7000))
        assertEquals(0, week.first().beads)
        assertEquals(2, week.first().cards)
        assertEquals(0, week[1].cards)
        assertEquals(1234, week.sumOf { it.beads })
        assertEquals(0, week.sumOf { it.pages })
    }
}
