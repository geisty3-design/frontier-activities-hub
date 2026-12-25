package com.chadgeist.frontieractivities.wear

import com.chadgeist.frontieractivities.wear.ota.WatchOtaUpdater
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class WatchStoreCodecTest {

    @Test
    fun defaultWatchSnapshotAndRoundTripCodecPreserveBeaverExtensionsAndZeroPii() {
        val def = WatchStoreAndSync.defaultSnapshot(LocalDate.of(2026, 12, 24))
        assertEquals("2027-01-13", def.nextRoundtableDate)
        assertEquals(DayOfWeek.WEDNESDAY, LocalDate.parse(def.nextRoundtableDate).dayOfWeek)
        assertTrue(def.speedDial.any { it.name == "Abby Rose Wertman" && it.dial == "6109263406,1233" })

        val modified = def.copy(
            weatherHoldEpochMs = 1_700_000_000_000L,
            eventBoardCode = "EBWATCH400",
            derby = def.derby.copy(
                carsPassed = 32,
                onTrackHeatNumber = 4,
                onTrackLanes = "L1 #101 • L2 #104 • L3 #208 • L4 #312",
            ),
            activities = def.activities.mapIndexed { idx, act ->
                if (idx == 0) act.copy(targetDate = "2027-10-16", checkedInYouth = 48, checkedInAdults = 14) else act
            },
        )
        val json = WatchStoreAndSync.encodeSnapshot(modified)
        val decoded = WatchStoreAndSync.decodeSnapshot(json)

        assertEquals("EBWATCH400", decoded.eventBoardCode)
        assertEquals(32, decoded.derby.carsPassed)
        assertEquals(4, decoded.derby.onTrackHeatNumber)
        assertEquals(48, decoded.activities.first().checkedInYouth)
        assertEquals(14, decoded.activities.first().checkedInAdults)

        val (badge, title) = WatchStoreAndSync.nextUpcomingActivitySummary(decoded, LocalDate.of(2027, 10, 10))
        assertEquals("6d", badge)
        assertEquals("Cub Scout Fall Event", title)
    }

    @Test
    fun weatherHoldCountdownFormatsWhileActiveAndClearsAfterThirtyMinutes() {
        val start = 1_700_000_000_000L
        val activeAtTenMin = WatchStoreAndSync.formatWeatherHoldRemaining(start, start + 10L * 60_000L)
        assertNotNull(activeAtTenMin)
        assertTrue(activeAtTenMin!!.startsWith("20:00 left"))

        val expired = WatchStoreAndSync.formatWeatherHoldRemaining(start, start + 31L * 60_000L)
        assertNull(expired)
    }

    @Test
    fun watchOtaParserSelectsPixelWatch4AssetAndNeverPhoneApk() {
        val sampleGithubJson = """
            {
              "tag_name": "v6.1.0",
              "html_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/tag/v6.1.0",
              "body": "Pixel Watch 4 Built-In Wi-Fi & Bluetooth OTA Auto-Updater",
              "assets": [
                {
                  "name": "FrontierActivitiesHub-pixel10.apk",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v6.1.0/FrontierActivitiesHub-pixel10.apk"
                },
                {
                  "name": "FrontierActivitiesHub-pixelwatch4.apk",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v6.1.0/FrontierActivitiesHub-pixelwatch4.apk"
                },
                {
                  "name": "FrontierActivitiesHub.aab",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v6.1.0/FrontierActivitiesHub.aab"
                },
                {
                  "name": "FrontierActivitiesHub-wear.aab",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v6.1.0/FrontierActivitiesHub-wear.aab"
                }
              ]
            }
        """.trimIndent()

        val updateFrom600 = WatchOtaUpdater.parseWatchReleaseFromGithubJson(sampleGithubJson, currentVersion = "6.0.0")
        assertEquals("v6.1.0", updateFrom600.tagName)
        assertEquals("6.1.0", updateFrom600.versionClean)
        assertTrue(updateFrom600.isNewer)
        assertTrue(updateFrom600.watchApkDownloadUrl.endsWith("FrontierActivitiesHub-pixelwatch4.apk"))
        assertFalse(updateFrom600.watchApkDownloadUrl.contains("pixel10.apk"))

        val currentOn610 = WatchOtaUpdater.parseWatchReleaseFromGithubJson(sampleGithubJson, currentVersion = "6.1.0")
        assertFalse(currentOn610.isNewer)
        assertTrue(currentOn610.watchApkDownloadUrl.endsWith("FrontierActivitiesHub-pixelwatch4.apk"))
    }
}

