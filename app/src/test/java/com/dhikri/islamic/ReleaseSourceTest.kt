package com.dhikri.islamic

import com.dhikri.islamic.data.update.AppUpdater
import org.junit.Assert.*
import org.junit.Test

class ReleaseSourceTest {
    private val apk = "https://github.com/nabelmuh525-design/dhikri-app/releases/download/v5.3.5/DHIKRI-v5.3.5.apk"

    @Test fun upgradeFrom535() {
        val next = AppUpdater.releaseApk("5.4.0")
        assertTrue(AppUpdater.isNewerVersion("5.4.0", "5.3.5"))
        assertFalse(AppUpdater.isNewerVersion("5.4.0", "5.4.0"))
        assertTrue(AppUpdater.isVersionCodeAllowed(61L, 60L))
        assertTrue(AppUpdater.matchesRelease(next, "$next.sha256"))
        assertFalse(AppUpdater.matchesRelease(next, "$apk.sha256"))
    }

    @Test fun acceptsOfficialPairOnly() {
        assertEquals(apk, AppUpdater.releaseApk("5.3.5"))
        assertTrue(AppUpdater.matchesRelease(apk, "$apk.sha256"))
        assertFalse(AppUpdater.matchesRelease(apk, null))
        assertFalse(AppUpdater.matchesRelease(apk, AppUpdater.releaseApk("5.3.4") + ".sha256"))
    }
    @Test fun rejectsOtherSourcesAndFiles() {
        for (other in listOf(apk.replace("dhikri-app", "other"), apk.replace("https:", "http:"),
            apk.replace("DHIKRI-v5.3.5","preview"), apk.replace("/v5.3.5/","/v5.3.4/"))) {
            assertFalse(AppUpdater.matchesRelease(other,"$other.sha256"))
        }
    }
}
