package com.chadgeist.frontieractivities

import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.util.ActivitiesWeatherService
import com.chadgeist.frontieractivities.util.QrCodeGenerator
import com.chadgeist.frontieractivities.util.V300FieldSuite
import com.chadgeist.frontieractivities.util.VenuePlaybook
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ActivitiesDomainAndCodecTest {

    @Test
    fun cleanBaselineMatchesHawkMountainCouncilPdfTracksAndV300Assets() {
        val state = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertEquals(3, state.schemaVersion)
        assertEquals("Chad D. Geist", state.profile.name)
        assertEquals("14690091", state.profile.bsaId)
        assertEquals("District Activities Lead", state.profile.roleTitle)
        assertEquals(5, state.activities.size)
        assertEquals(7, state.frontierUnits.size)
        assertEquals(6, state.gearTotes.size)
        assertEquals(12, state.medicalScenarios.size)
        assertEquals(4, state.venueDirectory.size)

        val cubEvents = state.activities.filter { it.track == ActivityTrack.CUB_SCOUTS }
        val bsaEvents = state.activities.filter { it.track == ActivityTrack.SCOUTS_BSA }
        val dayCampEvents = state.activities.filter { it.track == ActivityTrack.DAY_CAMP }

        assertEquals(3, cubEvents.size)
        assertEquals(1, bsaEvents.size)
        assertEquals(1, dayCampEvents.size)

        // Clean baseline: zero fake dates, zero fake scores
        assertTrue(state.activities.all { it.targetDate.isBlank() })
        assertTrue(state.firstAidMeet.patrolScores.isEmpty())
        assertTrue(state.teamMembers.isEmpty())
    }

    @Test
    fun eighteenMonthCouncilDateRuleClassifiesAccurately() {
        val today = LocalDate.of(2026, 12, 23)
        val base = ActivitiesSeedAndCodec.buildActivitiesForYear(2028).first()

        val unscheduled = ActivitiesDomainLogic.evaluateEighteenMonthRule(base, today)
        assertEquals(HorizonVerdictTone.URGENT, unscheduled.tone)
        assertFalse(unscheduled.meetsEighteenMonthRule)

        val inside = base.copy(targetDate = "2027-10-16", dateLockStatus = DateLockStatus.NEEDS_DATE)
        val insideEval = ActivitiesDomainLogic.evaluateEighteenMonthRule(inside, today)
        assertEquals(HorizonVerdictTone.URGENT, insideEval.tone)
        assertFalse(insideEval.meetsEighteenMonthRule)

        val farOut = base.copy(targetDate = "2028-10-14", dateLockStatus = DateLockStatus.NEEDS_DATE)
        val farEval = ActivitiesDomainLogic.evaluateEighteenMonthRule(farOut, today)
        assertEquals(HorizonVerdictTone.WARN, farEval.tone)

        val locked = farOut.copy(
            dateLockStatus = DateLockStatus.COUNCIL_LOCKED,
            councilSubmittedDate = "2026-12-23",
        )
        val lockedEval = ActivitiesDomainLogic.evaluateEighteenMonthRule(locked, today)
        assertEquals(HorizonVerdictTone.GOOD, lockedEval.tone)
        assertTrue(lockedEval.meetsEighteenMonthRule)
    }

    @Test
    fun autoMilestonesAndBreakEvenCalculatorComputeExpectedValues() {
        val today = LocalDate.of(2027, 8, 1)
        val act = ActivitiesSeedAndCodec.buildActivitiesForYear(2027).first().copy(
            targetDate = "2027-10-16",
            venue = "Hawk Mountain Scout Reservation",
        )
        val gates = ActivitiesDomainLogic.computeAutoMilestones(act, today)
        assertEquals(7, gates.size)
        val venueGate = gates.first { it.offsetDays == 90L }
        assertTrue(venueGate.isSatisfied)
        val regGate = gates.first { it.offsetDays == 60L }
        assertFalse(regGate.isSatisfied)

        // Break-even fee: $400 fixed + $5/Scout across 40 Scouts = $15.00 exact break-even -> $17.00 buffered (10%)
        val fee = ActivitiesDomainLogic.computeBreakEvenFee(
            fixedCost = 400.0,
            variablePerScout = 5.0,
            expectedYouth = 40,
        )
        assertEquals(15.0, fee.exactBreakEvenPerScout, 0.01)
        assertEquals(17.0, fee.recommendedFeeWithBuffer, 0.01)
        assertTrue(fee.projectedNetAtRecommended >= 0.0)
    }

    @Test
    fun multiJudgeFirstAidStationQrEncodesDecodesAndRanksWithClinicalTieBreak() {
        val station1 = listOf(
            FirstAidPatrolScore("1", "Troop 358", "Ravens", "S1", 18, 34, 18, 18), // 88, clinical 52
            FirstAidPatrolScore("2", "Troop 585", "Wolves", "S1", 19, 36, 15, 18), // 88, clinical 55
        )
        val qrPayload = ActivitiesDomainLogic.encodeFirstAidStationQr("Station 1", station1)
        val parsed = ActivitiesDomainLogic.parseFirstAidStationQr(qrPayload)
        assertNotNull(parsed)
        assertEquals("Station 1", parsed!!.first)
        assertEquals(2, parsed.second.size)

        val station2 = listOf(
            FirstAidPatrolScore("3", "Troop 358", "Ravens", "S2", 18, 35, 19, 18), // 90, clinical 53 -> total 178, clin 105
            FirstAidPatrolScore("4", "Troop 585", "Wolves", "S2", 19, 37, 16, 18), // 90, clinical 56 -> total 178, clin 111
        )
        val faState = FirstAidMeetState(
            stationName = "Station 1",
            patrolScores = station1,
            importedStationScores = mapOf("Station 2" to station2),
        )
        val standings = ActivitiesDomainLogic.computeMultiStationStandings(faState)
        assertEquals(2, standings.size)
        // Tied at 178 cumulative points, but Wolves win on higher clinical tie-break (111 vs 105)
        assertEquals("Wolves", standings[0].patrolName)
        assertEquals(178, standings[0].cumulativePoints)
        assertEquals(2, standings[0].stationsCompleted)
    }

    @Test
    fun runOfShowClockShiftAndOfflineSunsetWorkCleanly() {
        assertEquals("10:00 AM", ActivitiesDomainLogic.shiftClockLabel("9:30 AM", 30))
        assertEquals("12:15 PM", ActivitiesDomainLogic.shiftClockLabel("11:45 AM", 30))
        assertEquals("8:15 AM", ActivitiesDomainLogic.shiftClockLabel("8:30 AM", -15))

        val sunset = ActivitiesWeatherService.computeOfflineSunsetLabel(
            ActivitiesWeatherService.LOC_HMSR.lat,
            ActivitiesWeatherService.LOC_HMSR.lon,
            LocalDate.of(2027, 10, 16),
        )
        assertTrue(sunset.contains(":"))
    }

    @Test
    fun zeroPiiCsvImporterScrubsYouthNamesWhileExtractingUnitsCountsAndDietaryFlags() {
        val sampleCsv = """
            FirstName,LastName,DOB,Unit,ParticipantType,DietaryNotes
            Liam,SampleYouth,2015-04-12,Pack 307,Youth,Peanut Allergy
            Noah,SampleYouth,2014-09-01,Pack #412,Youth,Gluten Free
            Sarah,SampleParent,1984-02-19,Pack 307,Adult Leader,None
            Ethan,SampleScout,2011-07-22,Troop 358,Youth,Asthma Inhaler
        """.trimIndent()

        val outcome = V300FieldSuite.parseZeroPiiRegistrationCsv(sampleCsv)
        assertEquals(listOf("Pack 307", "Pack 412", "Troop 358"), outcome.units)
        assertEquals(3, outcome.youthCount)
        assertEquals(1, outcome.adultCount)
        assertTrue(outcome.dietarySummary.contains("1 Peanut"))
        assertTrue(outcome.dietarySummary.contains("1 Gluten"))
        assertTrue(outcome.dietarySummary.contains("1 Asthma"))
        assertFalse(outcome.dietarySummary.contains("Liam"))
        assertFalse(outcome.dietarySummary.contains("SampleYouth"))

        val base = ActivitiesSeedAndCodec.createCleanBaselineState()
        val targetId = base.activities.first().id
        val applied = V300FieldSuite.applyCsvOutcomeToState(base, targetId, outcome)
        assertTrue(applied.frontierUnits.any { it.unitLabel == "Pack 412" })
        val updatedAct = applied.activities.first { it.id == targetId }
        assertEquals(3, updatedAct.checkedInYouth)
        assertEquals(1, updatedAct.checkedInAdults)
        assertFalse(ActivitiesSeedAndCodec.encodeToJson(applied).contains("SampleYouth"))
    }

    @Test
    fun cloudSyncMergeAndJsonCodecV3RoundTripPreserveAllCollections() {
        val initial = ActivitiesSeedAndCodec.createCleanBaselineState()
        val customVenue = VenuePlaybook(
            id = "ven-kutztown",
            name = "Kutztown Park Pavilion",
            address = "Kutztown, PA",
            capacity = "180 Outdoor",
            rainBackup = "Covered Bandstand",
            coiNotes = "Borough COI 45d prior",
            nearestEr = "LVH-Cedar Crest",
        )
        val local = initial.copy(
            updatedAtEpochMs = 1_000L,
            venueDirectory = initial.venueDirectory + customVenue,
            firstAidMeet = initial.firstAidMeet.copy(
                patrolScores = listOf(
                    FirstAidPatrolScore("fa-local", "Troop 358", "Ravens", "S1", 19, 38, 18, 19)
                )
            ),
        )
        val remote = initial.copy(
            updatedAtEpochMs = 2_000L,
            teamMembers = listOf(
                SupportTeamMember(
                    id = "tm-remote",
                    name = "Alex Rivera",
                    focusTrack = ActivityTrack.SCOUTS_BSA,
                    roleTitle = "First Aid Meet Chief Judge",
                    stage = TeamMemberStage.APPOINTED,
                    radioChannel = "Ch 3 Medical",
                    arrivalTime = "7:30 AM",
                )
            ),
            firstAidMeet = initial.firstAidMeet.copy(
                importedStationScores = mapOf(
                    "Station 2" to listOf(
                        FirstAidPatrolScore("fa-2", "Troop 585", "Wolves", "Station 2", 18, 37, 18, 19)
                    )
                )
            ),
        )

        val merged = CloudSyncManager.mergeWorkspaces(local, remote)
        assertEquals(5, merged.venueDirectory.size)
        assertEquals(1, merged.teamMembers.size)
        assertEquals(1, merged.firstAidMeet.patrolScores.size)
        assertEquals(1, merged.firstAidMeet.importedStationScores.size)

        val rawJson = ActivitiesSeedAndCodec.encodeToJson(merged)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(rawJson)
        assertEquals(3, decoded.schemaVersion)
        assertEquals(5, decoded.venueDirectory.size)
        assertEquals(12, decoded.medicalScenarios.size)
        assertEquals("Ch 3 Medical", decoded.teamMembers.first().radioChannel)
        assertEquals(92, decoded.firstAidMeet.importedStationScores["Station 2"]!!.first().totalScore)

        val judgePdfBody = V300FieldSuite.buildScenarioJudgePdfBody(decoded.medicalScenarios.first())
        assertTrue(judgePdfBody.contains("VICTIM ACTING & MOULAGE STAGING"))
    }

    @Test
    fun beaverFamilyServiceCenterExtensionsAndFrontierRosterMigrateAndDialCleanly() {
        assertEquals("6109263406,1233", com.chadgeist.frontieractivities.util.FieldIntents.formatDialablePhone("(610) 926-3406 ext. 1233"))
        assertEquals("6109263406,1212", com.chadgeist.frontieractivities.util.FieldIntents.formatDialablePhone("(610) 926-3406 – ext. 1212"))
        assertTrue(com.chadgeist.frontieractivities.util.FieldIntents.hasExtension("(610) 926-3406 ext. 1218"))
        assertFalse(com.chadgeist.frontieractivities.util.FieldIntents.hasExtension("(610) 926-3406"))

        val legacyContacts = listOf(
            LeadershipContact(
                id = "district-executive",
                roleTitle = "District Executive",
                relationship = "Frontier",
                personName = "Abby Wertman",
                phone = "",
            ),
            LeadershipContact(
                id = "district-commissioner",
                roleTitle = "District Commissioner",
                relationship = "Frontier",
                personName = "Andy Rimby",
            ),
            LeadershipContact(
                id = "district-ambassador",
                roleTitle = "District Ambassador",
                relationship = "Frontier",
                personName = "Custom Ambassador",
                email = "ambassador@example.org",
            ),
        )
        val enriched = ActivitiesSeedAndCodec.mergeAndEnrichLeadershipContacts(legacyContacts)
        assertTrue(enriched.size >= 21)

        val abby = enriched.first { it.id == "district-executive" }
        assertEquals("Abby Rose Wertman", abby.personName)
        assertEquals("(610) 926-3406 ext. 1233", abby.phone)

        val chair = enriched.first { it.id == "frontier-district-chair" }
        assertEquals("Randy Michael Harders", chair.personName)

        val vc = enriched.first { it.id == "district-vc-program" }
        assertEquals("Mandy Diana Hinkel", vc.personName)

        val commish = enriched.first { it.id == "district-commissioner" }
        assertEquals("Andrew Rimby", commish.personName)

        val accounting = enriched.first { it.id == "hmc-accounting" }
        assertEquals("Linda Preston", accounting.personName)
        assertEquals("(610) 926-3406 ext. 1212", accounting.phone)

        val ambassador = enriched.first { it.id == "district-ambassador" }
        assertEquals("Custom Ambassador", ambassador.personName)
        assertEquals("ambassador@example.org", ambassador.email)
    }

    @Test
    fun qrCodeAndOtaVersionChecksWork() {
        val matrix = QrCodeGenerator.encodeMatrix("https://hmc-bsa.org/frontier-first-aid-meet")
        assertTrue(matrix.size >= 21)
        assertTrue(AppUpdater.isRemoteVersionNewer("v3.1.0", "3.0.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("v3.1.0", "3.1.0"))
    }
}
