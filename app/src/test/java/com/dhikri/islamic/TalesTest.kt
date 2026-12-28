package com.dhikri.islamic

import com.dhikri.islamic.ui.screens.tales
import org.junit.Assert.*
import org.junit.Test

class TalesTest {
    @Test fun independentProgress() {
        assertTrue(tales.size >= 36)
        assertEquals(tales.size,tales.map{it.mark}.distinct().size)
        assertEquals("story_12",tales.first{it.id==12}.mark)
    }
    @Test fun referencesAreComplete() {
        tales.forEach {
            assertTrue(it.range.first > 0 && !it.range.isEmpty())
            assertTrue(it.chapter.isNotBlank() && it.summary.isNotBlank())
            assertTrue(it.reference.contains(it.range.last.toString()))
        }
    }
}
