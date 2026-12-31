package com.dhikri.islamic

import com.dhikri.islamic.ui.components.Intro
import com.dhikri.islamic.ui.components.introFor
import com.dhikri.islamic.ui.screens.*
import com.dhikri.islamic.domain.util.PrayerTimeItem
import com.dhikri.islamic.widget.widgetTime
import org.junit.Assert.*
import org.junit.Test

class GuideWidgetTest {
    @Test fun firstRunOnly() {
        assertEquals(Intro.GUIDE, introFor(null, "5.5.0"))
        assertEquals(Intro.NONE, introFor("5.5.0", "5.5.0"))
        assertEquals(Intro.RELEASE_NOTES, introFor("5.4.9", "5.5.0"))
    }
    @Test fun guideContent() {
        val steps = tourSteps(Shortcut.decode(null))
        assertEquals(listOf("city","AUDIO","QURAN","ADHKAR","theme","MORE"), steps.map { it.key })
        assertTrue(steps.all { it.title.isNotBlank() && it.body.isNotBlank() })
        assertEquals("القائمة والأدوات", steps.last().title)
    }
    @Test fun customizedCards() {
        assertEquals(listOf("city","ADHKAR","QURAN","theme","MORE"),
            tourSteps(Shortcut.decode("MORE,ADHKAR,QURAN")).map { it.key })
        assertEquals(listOf("city","theme","MORE"), tourSteps(Shortcut.decode("")).map { it.key })
    }
    @Test fun tourScrollBounds() {
        assertEquals(0,tourScroll(30f,640,400,520))
        assertEquals(90,tourScroll(340f,640,90,520))
        assertEquals(520,tourScroll(1100f,640,0,520))
        assertEquals(294,tourScroll(450f,200,0,400))
    }
    @Test fun arabicTime() {
        fun at(h:Int,m:Int) = PrayerTimeItem("صلاة",h,m,0L).widgetTime()
        assertEquals("٦:٠٩ ص", at(6,9))
        assertEquals("١٢:٠٠ ص", at(0,0))
        assertEquals("١٢:٠٠ م", at(12,0))
        assertEquals("١١:٥٩ م", at(23,59))
    }
}
