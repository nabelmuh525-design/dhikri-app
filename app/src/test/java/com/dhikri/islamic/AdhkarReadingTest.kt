package com.dhikri.islamic

import com.dhikri.islamic.domain.util.AdhkarReading
import org.junit.Assert.*
import org.junit.Test

class AdhkarReadingTest {
    @Test fun morningAndEveningKeepLateEntries() {
        val morning = (1..24).filter { AdhkarReading.include(27, it, "morning") }
        val evening = (1..24).filter { AdhkarReading.include(27, it, "evening") }
        assertEquals((1..24).toList() - 23, morning)
        assertEquals((1..24).toList() - (19..21).toSet(), evening)
        assertTrue(AdhkarReading.include(27, 23, "all"))
    }

    @Test fun countersMatchDirections() {
        assertEquals(listOf(7, 3, 3, 7), listOf(9,124,135,153).map { AdhkarReading.count(it,1) })
        assertEquals(100, AdhkarReading.count(17,100))
        assertEquals(10, AdhkarReading.count(18,10))
    }

    @Test fun sharedWordingIsNotTruncated() {
        val s = "((أَصْبَحْنَا وَأَصْبَحَ الملك لله، رَبِّ أَسْأَلُكَ خير هذا اليوم، رَبِّ أَعُوذُ بك)) [وإذا أمسى قال: رب أسألك خير هذه الليلة.]"
        val evening = AdhkarReading.wording(27,3,"evening",s)
        assertTrue(evening.startsWith("((أَمْسَيْنَا"))
        assertTrue(evening.contains("هذه الليلة"))
        assertTrue(evening.endsWith("رَبِّ أَعُوذُ بك))"))
        assertEquals(s.substringBefore(" ["),AdhkarReading.wording(27,3,"morning",s))
        assertEquals(s,AdhkarReading.wording(27,3,"all",s))
    }
}
