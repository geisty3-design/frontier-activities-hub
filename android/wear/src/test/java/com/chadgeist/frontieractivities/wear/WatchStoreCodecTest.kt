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
        // v7.2.0: Watch starts with zero pre-seeded fake events and respects empty activities arrays
        assertTrue(def.activities.isEmpty())
        assertTrue(WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(def)).activities.isEmpty())

        val modified = def.copy(
            weatherHoldEpochMs = 1_700_000_000_000L,
            eventBoardCode = "EBWATCH400",
            derby = def.derby.copy(
                carsPassed = 32,
                onTrackHeatNumber = 4,
                onTrackLanes = "L1 #101 • L2 #104 • L3 #208 • L4 #312",
            ),
            activities = listOf(
                WatchActivityStub(
                    id = "gcal-fall-2027",
                    title = "Cub Scout Fall Event",
                    targetDate = "2027-10-16",
                    venue = "Hawk Mountain Scout Reservation",
                    dateLockStatus = "COUNCIL_LOCKED",
                    checkedInYouth = 48,
                    checkedInAdults = 14,
                ),
                // Untouched legacy template stub should be automatically stripped on decode
                WatchActivityStub(
                    id = "cub-spring-2027",
                    title = "Cub Scout Spring Event",
                    targetDate = "",
                    venue = "",
                    dateLockStatus = "NEEDS_DATE",
                    checkedInYouth = 0,
                    checkedInAdults = 0,
                ),
            ),
        )
        val json = WatchStoreAndSync.encodeSnapshot(modified)
        val decoded = WatchStoreAndSync.decodeSnapshot(json)

        assertEquals("EBWATCH400", decoded.eventBoardCode)
        assertEquals(32, decoded.derby.carsPassed)
        assertEquals(4, decoded.derby.onTrackHeatNumber)
        assertEquals(1, decoded.activities.size)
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
              "tag_name": "v7.2.0",
              "html_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/tag/v7.2.0",
              "body": "v7.2.0 User-Only Events & First-Class Google Calendar Sync across Pixel Phone, Pixel Watch 4, and Web HQ",
              "assets": [
                {
                  "name": "FrontierActivitiesHub-pixel10.apk",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v7.2.0/FrontierActivitiesHub-pixel10.apk"
                },
                {
                  "name": "FrontierActivitiesHub-pixelwatch4.apk",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v7.2.0/FrontierActivitiesHub-pixelwatch4.apk"
                },
                {
                  "name": "FrontierActivitiesHub.aab",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v7.2.0/FrontierActivitiesHub.aab"
                },
                {
                  "name": "FrontierActivitiesHub-wear.aab",
                  "browser_download_url": "https://github.com/geisty3-design/frontier-activities-hub/releases/download/v7.2.0/FrontierActivitiesHub-wear.aab"
                }
              ]
            }
        """.trimIndent()

        val updateFrom710 = WatchOtaUpdater.parseWatchReleaseFromGithubJson(sampleGithubJson, currentVersion = "7.1.0")
        assertEquals("v7.2.0", updateFrom710.tagName)
        assertEquals("7.2.0", updateFrom710.versionClean)
        assertTrue(updateFrom710.isNewer)
        assertTrue(updateFrom710.watchApkDownloadUrl.endsWith("FrontierActivitiesHub-pixelwatch4.apk"))
        assertFalse(updateFrom710.watchApkDownloadUrl.contains("pixel10.apk"))

        val currentOn720 = WatchOtaUpdater.parseWatchReleaseFromGithubJson(sampleGithubJson, currentVersion = "7.2.0")
        assertFalse(currentOn720.isNewer)

        val snapV8 = WatchStoreAndSync.defaultSnapshot(LocalDate.of(2026, 12, 25)).copy(
            klondikeSummary = "#1 Troop 415 • Raven Patrol (95 pts)",
            klondikePatrolNames = listOf("Troop 415 • Raven Patrol"),
            latestDispatchSummary = "🚑 MEDICAL ASSIST @ Station 2 (10:15 AM)",
            latestGateArrival = "Pack 412: 18Y / 5A ✓",
            chairBriefing = "Frontier District Activities briefing for Chad D. Geist. Next up is Winter Klondike in 19 days.",
            activeGearLoans = 2,
            customCompSummary = "Dutch Oven Cook-Off: #1 Troop 512 Timberwolf (95 pts)",
        )
        val decodedV8 = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snapV8))
        assertEquals("#1 Troop 415 • Raven Patrol (95 pts)", decodedV8.klondikeSummary)
        assertEquals(listOf("Troop 415 • Raven Patrol"), decodedV8.klondikePatrolNames)
        assertEquals("Pack 412: 18Y / 5A ✓", decodedV8.latestGateArrival)
        assertTrue(decodedV8.chairBriefing.contains("Winter Klondike"))
        assertEquals(2, decodedV8.activeGearLoans)
        assertTrue(decodedV8.customCompSummary.contains("Dutch Oven Cook-Off"))

        val snapV9 = decodedV8.copy(
            proactiveAlertCount = 3,
            overdueGearCount = 1,
            activities = listOf(
                WatchActivityStub(
                    id = "act-klondike-2027",
                    title = "Frontier Winter Klondike",
                    targetDate = "2027-01-25",
                    venue = "HMSR",
                    dateLockStatus = "COUNCIL_LOCKED",
                    checkedInYouth = 62,
                    checkedInAdults = 18,
                    track = "SCOUTS_BSA",
                    runOfShow = listOf(
                        WatchRunOfShowStub("ros-1", "8:00 AM", "Sled Check-In", "HQ", done = true),
                        WatchRunOfShowStub("ros-2", "9:00 AM", "Opening Flags", "Chair", done = false),
                    ),
                )
            ),
            customCompetitions = listOf(
                WatchCustomCompStub(
                    id = "cc-1",
                    title = "Klondike Chili Cook-Off",
                    track = "SCOUTS_BSA",
                    criteria = listOf(
                        WatchCustomCriterionStub("c1", "Taste", 50),
                        WatchCustomCriterionStub("c2", "Hygiene", 50),
                    ),
                    entries = listOf(
                        WatchCustomEntryStub(
                            id = "e1",
                            unitLabel = "Troop 415",
                            teamOrDenName = "Raven Patrol",
                            scoresByCriterionId = mapOf("c1" to 46, "c2" to 48),
                        )
                    ),
                )
            ),
        )
        val decodedV9 = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snapV9))
        assertEquals(3, decodedV9.proactiveAlertCount)
        assertEquals(1, decodedV9.overdueGearCount)
        assertEquals("SCOUTS_BSA", decodedV9.activities.first().track)
        assertEquals(2, decodedV9.activities.first().runOfShow.size)
        assertTrue(decodedV9.activities.first().runOfShow.first().done)
        assertEquals(1, decodedV9.customCompetitions.size)
        assertEquals(94, decodedV9.customCompetitions.first().entries.first().totalPoints)

        val snapV10 = decodedV9.copy(
            activities = decodedV9.activities.map {
                it.copy(
                    walkInYouthCount = 7,
                    walkInAdultCount = 2,
                    envelopeDepositDollars = 105.0,
                )
            }
        )
        val decodedV10 = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snapV10))
        assertEquals(7, decodedV10.activities.first().walkInYouthCount)
        assertEquals(2, decodedV10.activities.first().walkInAdultCount)
        assertEquals(105.0, decodedV10.activities.first().envelopeDepositDollars, 0.001)

        val snapV11 = decodedV10.copy(
            expiringToteCount = 2,
            shelterRollCalls = listOf(
                WatchShelterEntryStub(
                    id = "shrc-1",
                    activityId = "act-klondike-2027",
                    unitLabel = "Troop 415",
                    shelterZone = "HMSR Dining Hall",
                    accountedFor = true,
                ),
                WatchShelterEntryStub(
                    id = "shrc-2",
                    activityId = "act-klondike-2027",
                    unitLabel = "Troop 512",
                    shelterZone = "HMSR Dining Hall",
                    accountedFor = false,
                ),
            ),
        )
        val decodedV11 = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snapV11))
        assertEquals(2, decodedV11.expiringToteCount)
        assertEquals(2, decodedV11.shelterRollCalls.size)
        assertTrue(decodedV11.shelterRollCalls.first().accountedFor)
        assertEquals("Troop 512", decodedV11.shelterRollCalls[1].unitLabel)

        val snapV12 = decodedV11.copy(
            derbyPitQueue = listOf(
                WatchDerbyPitStub(
                    id = "pit-42",
                    carNumber = "42",
                    unitLabel = "Pack 412",
                    measuredWeightOz = 5.11,
                    status = "READY_FOR_REWEIGH",
                )
            ),
            orienteeringRuns = listOf(
                WatchOrienteeringRunStub(
                    id = "ort-1",
                    waveNumber = 1,
                    unitLabel = "Troop 415",
                    patrolOrTeamName = "Raven Patrol",
                    status = "ON_TRAIL",
                    netTimeLabel = "14:20",
                )
            ),
        )
        val decodedV12 = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snapV12))
        assertEquals(1, decodedV12.derbyPitQueue.size)
        assertEquals("42", decodedV12.derbyPitQueue.first().carNumber)
        assertEquals("READY_FOR_REWEIGH", decodedV12.derbyPitQueue.first().status)
        assertEquals(1, decodedV12.orienteeringRuns.size)
        assertEquals("Raven Patrol", decodedV12.orienteeringRuns.first().patrolOrTeamName)
    }

    @Test
    fun v1500FieldSuiteRoundTripAndParsers() {
        val base = WatchStoreAndSync.defaultSnapshot(LocalDate.of(2027, 1, 20))
        val snap = base.copy(
            venueWeather = WatchVenueWeatherStub(
                hasData = true,
                venueLabel = "HMSR Camp",
                tempF = 28,
                windChillF = 16,
                feelsLikeF = 16,
                feelsLikeKind = "WIND_CHILL",
                shortForecast = "Breezy Snow Flurries",
                activeAlert = "Wind Chill Advisory",
                severity = "CAUTION",
            ),
            gateUnits = listOf(
                WatchGateUnitStub(
                    unitId = "unit-412",
                    activityId = "act-kl",
                    unitLabel = "Pack 412",
                    unitType = "PACK",
                    participationStage = "CHECKED_IN",
                    youthCount = 18,
                    adultCount = 5,
                    shelterAccountedFor = true,
                )
            ),
            lostAndFoundItems = listOf(
                WatchLostAndFoundStub(
                    id = "lf-1",
                    itemCode = "LF-01",
                    description = "Green Nalgene water bottle",
                    foundAtZone = "Station 2",
                    isClaimed = false,
                )
            ),
        )
        val decoded = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snap))
        assertTrue(decoded.venueWeather.hasData)
        assertEquals(28, decoded.venueWeather.tempF)
        assertEquals(16, decoded.venueWeather.windChillF)
        assertEquals(1, decoded.gateUnits.size)
        assertEquals("Pack 412", decoded.gateUnits.first().unitLabel)
        assertTrue(decoded.gateUnits.first().shelterAccountedFor)
        assertEquals("LF-01", decoded.lostAndFoundItems.first().itemCode)

        val (shortTitle, shortVal, longVal) = WatchStoreAndSync.formatVenueWeatherComplicationSummary(decoded.venueWeather)
        assertEquals("⚠️ NWS", shortTitle)
        assertTrue(shortVal.contains("28"))
        assertTrue(longVal.contains("Wind Chill Advisory"))

        val parsedLf = WatchStoreAndSync.parseWristLostAndFoundSpeech(
            "Lost green water bottle at Station 2 call 610-555-0199"
        )
        assertNotNull(parsedLf)
        assertEquals("Green water bottle", parsedLf?.first)
        assertEquals("Station 2", parsedLf?.second)

        val ros = listOf(
            WatchRunOfShowStub("r1", "8:30 AM", "Gate Check-In", done = true),
            WatchRunOfShowStub("r2", "9:30 AM", "Opening Flags & Safety", done = false),
        )
        val next = WatchStoreAndSync.evaluateNextRunOfShowBlock(ros, java.time.LocalTime.of(9, 26))
        assertNotNull(next)
        assertEquals(4, next?.minutesUntil)
        assertTrue(next?.isWithinFiveMinWindow == true)

        val v16Snap = decoded.copy(
            parkingStatus = "OVERFLOW_FIELD_ACTIVE",
            lntPendingCount = 3,
        )
        val v16Decoded = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(v16Snap))
        assertEquals("OVERFLOW_FIELD_ACTIVE", v16Decoded.parkingStatus)
        assertEquals(3, v16Decoded.lntPendingCount)
        assertEquals("DROP_OFF_15M_ONLY", WatchStoreAndSync.nextParkingStatus(v16Decoded.parkingStatus))
    }

    @Test
    fun v2000AutonomousDirectorAndOfflineQueueRoundTrip() {
        val base = WatchStoreAndSync.defaultSnapshot(LocalDate.of(2027, 10, 16))
        val snap = base.copy(
            v20Autonomous = WatchV20AutonomousStub(
                autonomousLocked = true,
                warRoomEnabled = true,
                federationSummary = "🏆 Frontier Leads (25–15)",
                portalSlug = "hmc-joint-camporee",
                eapSummary = "Shelter: HMSR Dining Hall • Ch 3 Med",
                cachedRosBlockCount = 14,
                cachedUnitCount = 18,
                checkpointCount = 4,
            ),
        )
        val decoded = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snap))
        assertTrue(decoded.v20Autonomous.autonomousLocked)
        assertTrue(decoded.v20Autonomous.warRoomEnabled)
        assertEquals("🏆 Frontier Leads (25–15)", decoded.v20Autonomous.federationSummary)
        assertEquals("hmc-joint-camporee", decoded.v20Autonomous.portalSlug)
        assertEquals(14, decoded.v20Autonomous.cachedRosBlockCount)
        assertEquals(18, decoded.v20Autonomous.cachedUnitCount)
        assertEquals(4, decoded.v20Autonomous.checkpointCount)

        // Verify FIFO Offline Command Queue JSON helpers
        var qJson: String? = null
        qJson = WatchStoreAndSync.appendCommandToQueueJson(
            qJson,
            org.json.JSONObject().put("action", "ADVANCE_ROTATION_PERIOD"),
        )
        qJson = WatchStoreAndSync.appendCommandToQueueJson(
            qJson,
            org.json.JSONObject().put("action", "SAVE_WRIST_CHECKPOINT").put("label", "Ridge Offline"),
        )
        val parsedQueue = WatchStoreAndSync.parseQueuedCommandsJson(qJson)
        assertEquals(2, parsedQueue.size)
        assertEquals("ADVANCE_ROTATION_PERIOD", parsedQueue[0].getString("action"))
        assertEquals("SAVE_WRIST_CHECKPOINT", parsedQueue[1].getString("action"))
        assertEquals("Ridge Offline", parsedQueue[1].getString("label"))
    }

    @Test
    fun v2110RataRangeWatchSnapshotRoundTrip() {
        val base = WatchStoreAndSync.defaultSnapshot(LocalDate.of(2027, 6, 19))
        val snap = base.copy(
            v21Rata = WatchV21RataStub(
                disciplineLabel = "Archery",
                lineStatus = "CEASEFIRE_HOLD",
                ratioBadge = "CEASEFIRE HOLD",
                activeRelayNumber = 3,
                relayDurationMinutes = 15,
                relayEndEpochMs = 0L,
                onLineUnitSummary = "Relay #3: Pack 307 (Benches A–D)",
            ),
        )
        val decoded = WatchStoreAndSync.decodeSnapshot(WatchStoreAndSync.encodeSnapshot(snap))
        assertEquals("Archery", decoded.v21Rata.disciplineLabel)
        assertEquals("CEASEFIRE_HOLD", decoded.v21Rata.lineStatus)
        assertEquals(3, decoded.v21Rata.activeRelayNumber)
        assertEquals("Relay #3: Pack 307 (Benches A–D)", decoded.v21Rata.onLineUnitSummary)
    }
}




