package com.dhikri.islamic

import com.dhikri.islamic.data.update.AppUpdater
import com.dhikri.islamic.data.update.FloatingSlot
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import com.dhikri.islamic.ui.screens.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class PreviewCorrectionsTest {
    @Test fun officialUpdateOnlyForRelease() {
        assertTrue(AppUpdater.officialChannel("com.dhikri.islamic","release"))
        assertFalse(AppUpdater.officialChannel("com.dhikri.islamic","debug"))
        assertFalse(AppUpdater.officialChannel("com.dhikri.islamic.hometour","debug"))
        assertFalse(AppUpdater.officialChannel("com.dhikri.islamic.hometour","release"))
    }

    @Test fun tourTapsFollowTheirTargets() {
        assertEquals(TourAction.CITY, tourAction("city"))
        assertEquals(TourAction.THEME, tourAction("theme"))
        assertEquals(TourAction.TOOLS, tourAction("MORE"))
        assertEquals(TourAction.NEXT, tourAction("ADHKAR"))
    }

    @Test fun landscapeTourKeepsCardsInsideViewport() {
        for (height in listOf(180, 240, 280, 640)) {
            for (card in listOf(48, 120, 172)) {
                for (center in listOf(180f, 440f, 790f)) {
                    for (offset in 0..900 step 23) {
                        val dest = tourScroll(center, height, offset, 900, card.toFloat())
                        assertTrue(dest in 0..900)
                        assertTrue(center - dest - card / 2f >= 0)
                        assertTrue(center - dest + card / 2f <= height)
                    }
                }
            }
        }
    }

    @Test fun everyShortcutSelectionHasExactlyOneToolsStep() {
        for (mask in 0..255) {
            val cards = Shortcut.decode(Shortcut.entries.filter { mask and (1 shl it.ordinal) != 0 }
                .reversed().joinToString(",") { it.name })
            val keys = tourSteps(cards).map { it.key }
            assertEquals("city", keys.first())
            assertEquals("MORE", keys.last())
            assertEquals(keys.distinct(), keys)
            assertEquals(1,keys.count { it=="theme" })
            assertTrue(keys.all { key -> key=="city" || key=="theme" || cards.any { it.name==key } })
        }
    }

    @Test fun rapidMovesDoNotUseAStaleIndex() {
        val initial = Shortcut.entries.toList()
        val up = initial.moveCard(Shortcut.AUDIO, -1)
        assertEquals(Shortcut.AUDIO, up.first())
        assertEquals(up, up.moveCard(Shortcut.AUDIO, -1))
        assertEquals(initial, up.moveCard(Shortcut.AUDIO, 1))
        assertEquals(initial, initial.moveCard(Shortcut.MORE, 1))
        assertTrue(emptyList<Shortcut>().moveCard(Shortcut.QURAN, 1).isEmpty())
    }

    @Test fun aScheduledDhikrCannotCoverThePreview() = runBlocking {
        val slot = FloatingSlot()
        val running = launch(start = CoroutineStart.UNDISPATCHED) { slot.show { awaitCancellation() } }
        assertFalse(slot.show { error("duplicate overlay") })
        running.cancelAndJoin()
        assertTrue(slot.show { true })
    }

    @Test fun failedWindowDoesNotBlockTheNextDhikr() = runBlocking {
        val slot = FloatingSlot()
        assertFalse(slot.show { false })
        assertTrue(runCatching { slot.show { error("window failed") } }.isFailure)
        assertTrue(slot.show { true })
    }

    @Test fun countdownNeverReachesZeroBeforeDeadline() {
        fun display(millis:Long) = PrayerTimesCalculator.formatCountdown(millis)
        assertEquals(display(1000), display(1))
        assertEquals(display(60000), display(59999))
        assertNotEquals(display(1000), display(0))
        assertEquals(display(0), display(-1))
    }
}
