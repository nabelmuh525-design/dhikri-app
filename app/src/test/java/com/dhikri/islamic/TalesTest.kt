package com.dhikri.islamic

import com.dhikri.islamic.ui.screens.tales
import org.junit.Assert.*
import org.junit.Test

class TalesTest {
    @Test fun independentProgress() {
        assertTrue(tales.size >= 48)
        assertEquals(tales.size,tales.map{it.mark}.distinct().size)
        assertEquals("story_12",tales.first{it.id==12}.mark)
    }
    @Test fun referencesAreComplete() {
        tales.forEach {
            assertTrue(it.range.first > 0 && !it.range.isEmpty())
            assertTrue(it.chapter.isNotBlank() && it.heading.isNotBlank() && it.paragraphs.size >= 3 && it.paragraphs.none(String::isBlank))
            assertTrue(it.reference.contains(it.range.last.toString()))
        }
    }
}
