package com.dhikri.islamic

import com.dhikri.islamic.data.update.AppUpdater
import com.dhikri.islamic.domain.util.PrayerCalculationConfig
import com.dhikri.islamic.domain.util.PrayerOffsets
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PodcastStorageAndUpdaterTest {
    @Test
    fun permissionReturnContinuesOnlyAfterGrantWithoutLoop() {
        assertEquals(AppUpdater.InstallStep.SETTINGS, AppUpdater.nextInstallStep(false, false))
        assertEquals(AppUpdater.InstallStep.STOP, AppUpdater.nextInstallStep(false, true))
        assertEquals(AppUpdater.InstallStep.DOWNLOAD, AppUpdater.nextInstallStep(true, true))
        assertEquals(AppUpdater.InstallStep.DOWNLOAD, AppUpdater.nextInstallStep(true, false))
    }


    @Test
    fun appUpdater_constantTimeSha256_acceptsValidAndRejectsTampered() {
        val sample = "dhikri-release-apk-bytes".toByteArray(Charsets.UTF_8)
        val digest = AppUpdater.sha256Hex(sample)
        assertEquals(64, digest.length)
        assertTrue(AppUpdater.constantTimeDigestEquals(digest, digest.uppercase()))

        val tampered = if (digest.endsWith("0")) digest.dropLast(1) + "1" else digest.dropLast(1) + "0"
        assertFalse(AppUpdater.constantTimeDigestEquals(digest, tampered))
        assertFalse(AppUpdater.constantTimeDigestEquals("not-a-sha256", digest))
    }

    @Test
    fun appUpdater_versionCodeGuard_blocksDowngrades() {
        assertTrue(AppUpdater.isVersionCodeAllowed(candidateCode = 51L, installedCode = 50L))
        assertFalse(AppUpdater.isVersionCodeAllowed(candidateCode = 50L, installedCode = 50L))
        assertFalse(AppUpdater.isVersionCodeAllowed(candidateCode = 49L, installedCode = 50L))
        assertFalse(AppUpdater.isVersionCodeAllowed(candidateCode = 0L, installedCode = 0L))
    }

    @Test
    fun appUpdater_parseSha256Token_handlesSha256SumOutput() {
        val valid = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        assertEquals(valid, AppUpdater.parseSha256Token("$valid  DHIKRI-v4.4.3.apk\n"))
        assertNull(AppUpdater.parseSha256Token("corrupted output"))
    }

    @Test
    fun appUpdater_rejectsUntrustedHostsAndHttp() {
        assertFalse(AppUpdater.isTrustedHttpsUrl("http://github.com/nabelmuh525-design/dhikri-app/releases/download/v4.4.3/app.apk"))
        assertFalse(AppUpdater.isTrustedHttpsUrl("https://evil.example.com/DHIKRI-v4.4.3.apk"))
        assertTrue(AppUpdater.isTrustedHttpsUrl("https://github.com/nabelmuh525-design/dhikri-app/releases/download/v4.4.3/DHIKRI-v4.4.3.apk"))
        assertTrue(AppUpdater.isTrustedHttpsUrl("https://objects.githubusercontent.com/some/asset.apk"))
    }

    @Test
    fun prayerTimes_extremeManualOffsets_doNotCrashEmptyCoerceRange() {
        val city = PrayerTimesCalculator.cityByName("عمّان")
        val cal = Calendar.getInstance(TimeZone.getTimeZone(city.timeZoneId)).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val extremeOffsets = PrayerOffsets(fajr = 120, dhuhr = 180, asr = 0, maghrib = -300, isha = -240)
        val prayers = PrayerTimesCalculator.computeForDate(
            city,
            cal,
            PrayerCalculationConfig(offsets = extremeOffsets)
        )
        assertEquals(5, prayers.size)
        for (i in 0 until 4) {
            assertTrue(
                "Monotonic ordering must hold even under extreme offsets",
                prayers[i].timeMillis < prayers[i + 1].timeMillis
            )
        }
    }

    @org.junit.Test
    fun release52IsOfferedOnlyToOlderInstallations() {
        assertTrue(AppUpdater.isNewerVersion("5.2.0", "5.1.0"))
        assertTrue(AppUpdater.isNewerVersion("5.2.0", "5.0.0"))
        assertFalse(AppUpdater.isNewerVersion("5.2.0", "5.2.0"))
        assertFalse(AppUpdater.isNewerVersion("5.1.0", "5.2.0"))
        assertTrue(AppUpdater.isVersionCodeAllowed(54L, 53L))
        assertFalse(AppUpdater.isVersionCodeAllowed(54L, 54L))
    }
}
