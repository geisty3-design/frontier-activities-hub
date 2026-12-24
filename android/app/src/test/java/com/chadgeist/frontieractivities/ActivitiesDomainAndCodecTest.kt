package com.chadgeist.frontieractivities

import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.util.QrCodeGenerator
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ActivitiesDomainAndCodecTest {

    @Test
    fun cleanBaselineMatchesHawkMountainCouncilPdfTracks() {
        val state = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertEquals("Chad D. Geist", state.profile.name)
        assertEquals("14690091", state.profile.bsaId)
        assertEquals("District Activities Lead", state.profile.roleTitle)
        assertEquals(5, state.activities.size)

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

        // 1. Blank date -> URGENT
        val unscheduled = ActivitiesDomainLogic.evaluateEighteenMonthRule(base, today)
        assertEquals(HorizonVerdictTone.URGENT, unscheduled.tone)
        assertFalse(unscheduled.meetsEighteenMonthRule)

        // 2. Inside 18m window & not locked -> URGENT
        val inside = base.copy(targetDate = "2027-10-16", dateLockStatus = DateLockStatus.NEEDS_DATE)
        val insideEval = ActivitiesDomainLogic.evaluateEighteenMonthRule(inside, today)
        assertEquals(HorizonVerdictTone.URGENT, insideEval.tone)
        assertFalse(insideEval.meetsEighteenMonthRule)

        // 3. >= 18m out & ready to propose -> WARN
        val farOut = base.copy(targetDate = "2028-10-14", dateLockStatus = DateLockStatus.NEEDS_DATE)
        val farEval = ActivitiesDomainLogic.evaluateEighteenMonthRule(farOut, today)
        assertEquals(HorizonVerdictTone.WARN, farEval.tone)

        // 4. >= 18m out & Council Locked -> GOOD & meets rule
        val locked = farOut.copy(
            dateLockStatus = DateLockStatus.COUNCIL_LOCKED,
            councilSubmittedDate = "2026-12-23",
        )
        val lockedEval = ActivitiesDomainLogic.evaluateEighteenMonthRule(locked, today)
        assertEquals(HorizonVerdictTone.GOOD, lockedEval.tone)
        assertTrue(lockedEval.meetsEighteenMonthRule)
    }

    @Test
    fun runOfShowClockShiftHandles12HourRollover() {
        assertEquals("10:00 AM", ActivitiesDomainLogic.shiftClockLabel("9:30 AM", 30))
        assertEquals("12:15 PM", ActivitiesDomainLogic.shiftClockLabel("11:45 AM", 30))
        assertEquals("8:15 AM", ActivitiesDomainLogic.shiftClockLabel("8:30 AM", -15))
    }

    @Test
    fun jsonCodecRoundTripPreservesTeamScoresAndChecklists() {
        val initial = ActivitiesSeedAndCodec.createCleanBaselineState()
        val mutated = initial.copy(
            teamMembers = listOf(
                SupportTeamMember(
                    id = "tm-1",
                    name = "Alex Rivera",
                    focusTrack = ActivityTrack.SCOUTS_BSA,
                    roleTitle = "First Aid Meet Chief Judge",
                    stage = TeamMemberStage.APPOINTED,
                    appointedDate = "2027-01-15",
                )
            ),
            firstAidMeet = initial.firstAidMeet.copy(
                patrolScores = listOf(
                    FirstAidPatrolScore(
                        id = "fa-1",
                        unitLabel = "Troop 358",
                        patrolName = "Ravens",
                        scenarioTitle = "Scenario 1",
                        sceneSafety20 = 19,
                        primarySkill40 = 37,
                        teamwork20 = 18,
                        emsTransport20 = 18,
                    )
                )
            ),
        )

        val rawJson = ActivitiesSeedAndCodec.encodeToJson(mutated)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(rawJson)

        assertEquals(1, decoded.teamMembers.size)
        assertEquals("Alex Rivera", decoded.teamMembers.first().name)
        assertEquals(TeamMemberStage.APPOINTED, decoded.teamMembers.first().stage)
        assertEquals(92, decoded.firstAidMeet.patrolScores.first().totalScore)
    }

    @Test
    fun qrCodeGeneratorProducesValidSquareMatrix() {
        val matrix = QrCodeGenerator.encodeMatrix("https://hmc-bsa.org/frontier-first-aid-meet")
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix[0].size)
    }

    @Test
    fun otaVersionComparisonDetectsNewerReleases() {
        assertTrue(com.chadgeist.frontieractivities.network.AppUpdater.isRemoteVersionNewer("v1.1.0", "1.0.0"))
        assertTrue(com.chadgeist.frontieractivities.network.AppUpdater.isRemoteVersionNewer("1.2.0", "1.1.9"))
        assertFalse(com.chadgeist.frontieractivities.network.AppUpdater.isRemoteVersionNewer("v1.1.0", "1.1.0"))
        assertFalse(com.chadgeist.frontieractivities.network.AppUpdater.isRemoteVersionNewer("1.0.0", "1.1.0"))
    }
}
