package com.dhikri.islamic

import com.dhikri.islamic.ui.screens.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PolishTest {
    @Test fun pageNumberSearch() {
        for (page in 1..604) assertEquals(page, mushafPageQuery(page.toString()))
        assertEquals(604, mushafPageQuery(" ٦٠٤ "))
        assertNull(mushafPageQuery("0"))
        assertNull(mushafPageQuery("605"))
        assertNull(mushafPageQuery("الفاتحة"))
    }
    @Test fun repeatedTapDoesNotConsumeTwoCounts() {
        val gate=DhikrTapGate()
        assertTrue(gate.accept(0))
        assertFalse(gate.accept(10))
        assertFalse(gate.accept(89))
        assertTrue(gate.accept(90))
        assertTrue(gate.accept(250))
    }
    @Test fun incompleteDownloadsAreRejected() {
        assertFalse(validRecitationLength(10001,20000))
        assertFalse(validRecitationLength(9999,9999))
        assertFalse(validRecitationLength(10001,0))
        assertTrue(validRecitationLength(10001,-1))
        assertTrue(validRecitationLength(10001,10001))
    }
    @Test fun rejectsHtmlInsteadOfAudio() {
        val f=File.createTempFile("dhikri", ".mp3")
        try {
            f.writeText("<html>Unavailable</html>")
            assertFalse(hasAudioHeader(f))
            f.writeText("ID3")
            assertTrue(hasAudioHeader(f))
            f.writeBytes(byteArrayOf(-1,-5,90))
            assertTrue(hasAudioHeader(f))
            f.writeBytes(ByteArray(208) + byteArrayOf(-1,-29,64))
            assertTrue(hasAudioHeader(f))
            f.writeBytes(byteArrayOf(-1))
            assertFalse(hasAudioHeader(f))
        } finally { f.delete() }
    }
}
