package com.chadgeist.frontieractivities

import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.util.ActivitiesWeatherService
import com.chadgeist.frontieractivities.util.QrCodeGenerator
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ActivitiesDomainAndCodecTest {

    @Test
    fun cleanBaselineMatchesHawkMountainCouncilPdfTracksAndV200Assets() {
        val state = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertEquals("Chad D. Geist", state.profile.name)
        assertEquals("14690091", state.profile.bsaId)
        assertEquals("District Activities Lead", state.profile.roleTitle)
        assertEquals(5, state.activities.size)
        assertEquals(7, state.frontierUnits.size)
        assertEquals(6, state.gearTotes.size)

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
    fun jsonCodecV2RoundTripPreservesUnitsTotesImportedStationsAndDerbyAwards() {
        val initial = ActivitiesSeedAndCodec.createCleanBaselineState()
        val updatedAct = initial.activities.first().copy(
            targetDate = "2027-10-16",
            isOvernightEvent = true,
            fixedCostEstimate = 350.0,
            perScoutVariableCost = 4.5,
            unitParticipation = mapOf("pack-307" to UnitParticipationStage.REGISTERED),
            safePreflightChecks = listOf("safe-supervision", "permit-coi"),
        )
        val mutated = initial.copy(
            activities = listOf(updatedAct) + initial.activities.drop(1),
            teamMembers = listOf(
                SupportTeamMember(
                    id = "tm-1",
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
                        FirstAidPatrolScore("fa-2", "Troop 358", "Ravens", "Station 2", 19, 38, 18, 19)
                    )
                )
            ),
        )

        val rawJson = ActivitiesSeedAndCodec.encodeToJson(mutated)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(rawJson)

        assertEquals(UnitParticipationStage.REGISTERED, decoded.activities.first().unitParticipation["pack-307"])
        assertTrue(decoded.activities.first().isOvernightEvent)
        assertEquals("Ch 3 Medical", decoded.teamMembers.first().radioChannel)
        assertEquals(94, decoded.firstAidMeet.importedStationScores["Station 2"]!!.first().totalScore)

        val multiIcs = ActivitiesDomainLogic.buildMultiEventDistrictIcs(decoded.activities, "Frontier District")
        assertTrue(multiIcs.contains("BEGIN:VEVENT"))
    }

    @Test
    fun qrCodeAndOtaVersionChecksWork() {
        val matrix = QrCodeGenerator.encodeMatrix("https://hmc-bsa.org/frontier-first-aid-meet")
        assertTrue(matrix.size >= 21)
        assertTrue(AppUpdater.isRemoteVersionNewer("v2.0.0", "1.1.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("v2.0.0", "2.0.0"))
    }
}
