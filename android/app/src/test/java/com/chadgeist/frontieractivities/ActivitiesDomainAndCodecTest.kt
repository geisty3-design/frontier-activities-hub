package com.chadgeist.frontieractivities

import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.network.FieldhouseBridgeManager
import com.chadgeist.frontieractivities.util.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ActivitiesDomainAndCodecTest {

    @Test
    fun cleanBaselineMatchesHawkMountainCouncilPdfTracksAndV400Assets() {
        val state = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertEquals(6, state.schemaVersion)
        assertEquals("Chad D. Geist", state.profile.name)
        assertEquals("14690091", state.profile.bsaId)
        assertEquals("District Activities Lead", state.profile.roleTitle)

        // v7.2.0 User-Only Baseline: zero pre-seeded events, units, gear totes, orders, day camp roles, or actions
        assertTrue(state.activities.isEmpty())
        assertTrue(state.frontierUnits.isEmpty())
        assertTrue(state.gearTotes.isEmpty())
        assertTrue(state.procurementItems.isEmpty())
        assertTrue(state.dayCampSupport.isEmpty())
        assertTrue(state.actionItems.isEmpty())
        assertTrue(state.deletedActivityIds.isEmpty())

        // Official reference directories & leadership contacts remain ready
        assertTrue(state.leadershipContacts.size >= 21)
        assertEquals(12, state.medicalScenarios.size)
        assertEquals(4, state.venueDirectory.size)
        assertTrue(state.venueMapPins.size >= 14)

        assertTrue(state.firstAidMeet.patrolScores.isEmpty())
        assertTrue(state.derbyAndCheckIn.derbyCars.isEmpty())
        assertTrue(state.derbyAndCheckIn.perfectNHeats.isEmpty())
        assertTrue(state.expenseLedger.isEmpty())
        assertTrue(state.teamMembers.isEmpty())
        assertTrue(state.safetyIncidents.isEmpty())
        assertFalse(state.publicEventBoard.isLive)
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

        val userAct = DistrictActivity(
            id = "custom-fall-2027",
            title = "Frontier Cub Fall Rally",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "CUSTOM",
            cycleYear = 2027,
            seasonLabel = "Fall",
            targetDate = "2027-10-16",
        )
        val base = ActivitiesSeedAndCodec.createCleanBaselineState().copy(
            activities = listOf(userAct),
        )
        val targetId = userAct.id
        val applied = V300FieldSuite.applyCsvOutcomeToState(base, targetId, outcome)
        assertTrue(applied.frontierUnits.any { it.unitLabel == "Pack 412" })
        val updatedAct = applied.activities.first { it.id == targetId }
        assertEquals(3, updatedAct.checkedInYouth)
        assertEquals(1, updatedAct.checkedInAdults)
        assertFalse(ActivitiesSeedAndCodec.encodeToJson(applied).contains("SampleYouth"))
    }

    @Test
    fun perfectNDerbyEngineBalancesFourLanesAndRanksElectronicTimerInputs() {
        val cars = (1..8).map { idx ->
            DerbyCarEntry(
                id = "c-$idx",
                carNumber = "${100 + idx}",
                unitLabel = "Pack ${300 + idx}",
                rankLabel = "Bear",
                weightOz = 5.00,
                passedInspection = true,
            )
        }
        val heats = V400CommandSuite.generatePerfectNHeats(cars, laneCount = 4)
        assertEquals(8, heats.size)

        // Every heat must have 4 distinct cars across Lanes 1..4
        heats.forEach { heat ->
            assertEquals(4, heat.lanes.size)
            assertEquals(4, heat.lanes.map { it.carNumber }.distinct().size)
            assertEquals(listOf(1, 2, 3, 4), heat.lanes.map { it.laneNumber })
        }

        // Every car must run 4 times total — once in each of Lanes 1, 2, 3, and 4!
        cars.forEach { car ->
            val lanesRun = heats.flatMap { it.lanes }
                .filter { it.carNumber == car.carNumber }
                .map { it.laneNumber }
                .sorted()
            assertEquals(listOf(1, 2, 3, 4), lanesRun)
        }

        // Electronic timer parsing & auto-ranking
        val timedHeat1 = V400CommandSuite.applyElectronicTimerLineToHeat(
            heats[0],
            "3.140, 3.021, 3.088, 3.219",
        )
        assertNotNull(timedHeat1)
        assertTrue(timedHeat1!!.completed)
        // Lane 2 (3.021s) should win 1st place; Lane 3 (3.088s) 2nd; Lane 1 (3.140s) 3rd; Lane 4 (3.219s) 4th
        assertEquals(1, timedHeat1.lanes.first { it.laneNumber == 2 }.finishPlace)
        assertEquals(2, timedHeat1.lanes.first { it.laneNumber == 3 }.finishPlace)
        assertEquals(3, timedHeat1.lanes.first { it.laneNumber == 1 }.finishPlace)
        assertEquals(4, timedHeat1.lanes.first { it.laneNumber == 4 }.finishPlace)

        val standings = V400CommandSuite.computePerfectNDerbyStandings(
            cars = cars,
            heats = listOf(timedHeat1) + heats.drop(1),
        )
        assertEquals(timedHeat1.lanes.first { it.laneNumber == 2 }.carNumber, standings.first().carNumber)
        assertEquals(4, standings.first().points)
        assertEquals(3.021, standings.first().averageSec, 0.001)
    }

    @Test
    fun stationRotationMatrixProducesZeroCollisionsAndFullStationCoverage() {
        val cfg = RotationMatrixConfig()
        val slots = V400CommandSuite.generateStationRotationGrid(cfg)
        assertEquals(6, slots.size)
        assertEquals("9:45 AM", slots[0].startClock)
        assertEquals("10:10 AM", slots[0].endClock)
        assertEquals("10:15 AM", slots[1].startClock)

        // Zero station collisions in every period (6 distinct stations assigned to 6 groups)
        slots.forEach { slot ->
            assertEquals(6, slot.assignments.values.toSet().size)
        }

        // Every Pack/Den cohort visits all 6 stations across the 6 periods
        cfg.groupLabels.forEach { grp ->
            val visited = slots.mapNotNull { it.assignments[grp] }.toSet()
            assertEquals(6, visited.size)
        }
    }

    @Test
    fun procurementCarryoverAnalyticsAndCloudSyncV4RoundTripWorkCleanly() {
        val item = ProcurementItem(
            id = "proc-test",
            title = "Fall Crest",
            activityCategory = "CUB_FALL",
            specNotes = "3 inch",
            neededQuantity = 150,
            onHandCarryover = 35,
            unitCost = 2.00,
            status = ProcurementStatus.ORDERED,
        )
        assertEquals(115, item.netToOrder)
        assertEquals(230.0, item.estimatedOrderCost, 0.01)

        val code = V400CommandSuite.generateLiveRoomCode()
        assertTrue(code.matches(Regex("^[A-Z0-9]{10}$")))
        val joinUrl = V400CommandSuite.buildGuestJudgeJoinUrl(
            "https://frontier-activities-hub-160011858577.us-east1.run.app/",
            code,
            "Station 2",
        )
        assertTrue(joinUrl.contains("judgeRoom=$code"))
        assertTrue(joinUrl.contains("station=Station+2"))

        val fallAct = DistrictActivity(
            id = "custom-fall-2027",
            title = "Cub Scout Fall Event",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "CUB_FALL",
            cycleYear = 2027,
            seasonLabel = "Fall",
        )
        val initial = ActivitiesSeedAndCodec.createCleanBaselineState().copy(
            frontierUnits = ActivitiesSeedAndCodec.defaultFrontierUnits(),
            activities = listOf(fallAct),
        )
        val local = initial.copy(
            updatedAtEpochMs = 1_000L,
            activities = initial.activities.map {
                if (it.id == fallAct.id) {
                    it.copy(
                        checkedInUnits = 2,
                        checkedInYouth = 40,
                        feePerYouth = 15.0,
                        unitParticipation = mapOf("pack-307" to UnitParticipationStage.REGISTERED),
                    )
                } else it
            },
            derbyAndCheckIn = initial.derbyAndCheckIn.copy(
                derbyCars = listOf(DerbyCarEntry("car-42", "42", "Pack 307", "Wolf", 4.98, true))
            ),
            expenseLedger = listOf(
                ExpenseLedgerItem("exp-1", fallAct.id, "2027-10-16", "Patches/Awards", "Fall Patches", "Chad D. Geist", 210.0, "INV-99", false)
            ),
        )
        val remote = initial.copy(
            updatedAtEpochMs = 2_000L,
            firstAidMeet = initial.firstAidMeet.copy(
                liveRoom = LiveMeetRoomState(roomCode = code, isOpen = true, meetTitle = "Frontier Meet", lastSyncedIso = "2027-10-16T12:00:00Z")
            ),
            teamMembers = listOf(
                SupportTeamMember(
                    id = "tm-remote",
                    name = "Alex Rivera",
                    focusTrack = ActivityTrack.SCOUTS_BSA,
                    roleTitle = "First Aid Meet Chief Judge",
                    stage = TeamMemberStage.APPOINTED,
                    radioChannel = "Ch 3 Medical",
                    arrivalTime = "7:30 AM",
                    eventsServedCount = 3,
                    serviceHours = 12,
                )
            ),
        )

        val merged = CloudSyncManager.mergeWorkspaces(local, remote)
        val rawJson = ActivitiesSeedAndCodec.encodeToJson(merged)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(rawJson)

        assertEquals(6, decoded.schemaVersion)
        assertEquals(code, decoded.firstAidMeet.liveRoom.roomCode)
        assertTrue(decoded.firstAidMeet.liveRoom.isOpen)
        assertEquals(1, decoded.derbyAndCheckIn.derbyCars.size)
        assertEquals("42", decoded.derbyAndCheckIn.derbyCars.first().carNumber)
        assertEquals(1, decoded.expenseLedger.size)
        assertEquals(12, decoded.teamMembers.first().serviceHours)

        val analytics = V400CommandSuite.computeMultiYearAnalytics(decoded)
        val yrPt = analytics.first { it.cycleYear == decoded.selectedCycleYear }
        assertEquals(1, yrPt.activeUnitsCount)
        assertEquals(600.0, yrPt.totalIncome, 0.01)
        assertEquals(210.0, yrPt.totalExpense, 0.01)
        assertEquals(390.0, yrPt.netSurplus, 0.01)

        val atRisk = V400CommandSuite.findAtRiskInactiveUnits(decoded)
        assertEquals(6, atRisk.size) // 7 units minus Pack 307 = 6 inactive

        val closeoutPdf = V400CommandSuite.buildFinancialCloseoutPdfBody(
            decoded.activities.first { it.id == fallAct.id },
            decoded.expenseLedger,
            decoded.profile,
        )
        assertTrue(closeoutPdf.contains("Linda Preston"))
        assertTrue(closeoutPdf.contains("INV-99"))
    }

    @Test
    fun beaverFamilyServiceCenterExtensionsAndFrontierRosterMigrateAndDialCleanly() {
        assertEquals("6109263406,1233", FieldIntents.formatDialablePhone("(610) 926-3406 ext. 1233"))
        assertEquals("6109263406,1212", FieldIntents.formatDialablePhone("(610) 926-3406 – ext. 1212"))
        assertTrue(FieldIntents.hasExtension("(610) 926-3406 ext. 1218"))
        assertFalse(FieldIntents.hasExtension("(610) 926-3406"))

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
        assertEquals("Abby Rose Wertman", enriched.first { it.id == "district-executive" }.personName)
        assertEquals("Randy Michael Harders", enriched.first { it.id == "frontier-district-chair" }.personName)
        assertEquals("Mandy Diana Hinkel", enriched.first { it.id == "district-vc-program" }.personName)
        assertEquals("Andrew Rimby", enriched.first { it.id == "district-commissioner" }.personName)
        assertEquals("Linda Preston", enriched.first { it.id == "hmc-accounting" }.personName)
    }

    @Test
    fun percentCharacterInProcurementSpecsAndReceiptDescriptionsNeverCrashesFormatter() {
        val defaults = V400CommandSuite.defaultProcurementItems()
        assertTrue(defaults.any { it.specNotes.contains("100% embroidered") })
        defaults.forEach { item ->
            val subtitle = item.formatSummarySubtitle()
            assertTrue(subtitle.contains("Net Order:"))
        }

        val state = ActivitiesSeedAndCodec.createCleanBaselineState()
        val act = ActivitiesSeedAndCodec.buildActivitiesForYear(2027).first()
        val pdfBody = V400CommandSuite.buildFinancialCloseoutPdfBody(
            activity = act,
            allExpenses = listOf(
                ExpenseLedgerItem(
                    id = "exp-pct",
                    activityId = act.id,
                    date = "2027-10-16",
                    category = "Patches/Awards",
                    description = "50% deposit on 100% embroidered patches",
                    payee = "Chad D. Geist (100% reimb)",
                    amount = 125.50,
                    receiptRef = "INV%100",
                    reimbursed = false,
                )
            ),
            profile = state.profile,
        )
        assertTrue(pdfBody.contains("50% deposit on 100% embroidered patches"))
        assertTrue(pdfBody.contains("$125.50"))
    }

    @Test
    fun unitLeaderLiveEventBoardProducesZeroPiiBulletinAndValidJoinUrl() {
        val boardCode = V500CommandSuite.generateEventBoardCode()
        assertTrue(boardCode.startsWith("EB"))
        assertTrue(boardCode.matches(Regex("^[A-Z0-9]{10}$")))
        val url = V500CommandSuite.buildEventBoardJoinUrl(
            "https://frontier-activities-hub-160011858577.us-east1.run.app/",
            boardCode,
        )
        assertEquals("https://frontier-activities-hub-160011858577.us-east1.run.app/?eventBoard=$boardCode", url)

        val userAct = ActivitiesSeedAndCodec.buildActivitiesForYear(2027).first().copy(id = "custom-board-act")
        val base = ActivitiesSeedAndCodec.createCleanBaselineState().copy(activities = listOf(userAct))
        val withPrivateVolunteerContact = base.copy(
            teamMembers = listOf(
                SupportTeamMember(
                    id = "tm-priv",
                    name = "Volunteer Scouter",
                    focusTrack = ActivityTrack.CUB_SCOUTS,
                    roleTitle = "Archery Rangemaster",
                    phone = "610-555-9876",
                    email = "private-volunteer@example.org",
                )
            ),
            derbyAndCheckIn = base.derbyAndCheckIn.copy(
                derbyCars = listOf(DerbyCarEntry("c-1", "104", "Pack 307", "Wolf", 4.99, true)),
                perfectNHeats = V400CommandSuite.generatePerfectNHeats(
                    listOf(DerbyCarEntry("c-1", "104", "Pack 307", "Wolf", 4.99, true)),
                    laneCount = 4,
                ),
            ),
        )
        val boardJson = V500CommandSuite.buildPublicEventBoardJson(
            state = withPrivateVolunteerContact,
            focusedActivity = withPrivateVolunteerContact.activities.first(),
            activeWeatherHoldBanner = "⚡ 30m Weather Hold",
        )
        assertTrue(boardJson.contains("104"))
        assertTrue(boardJson.contains("activeRotation"))
        assertFalse(boardJson.contains("610-555-9876"))
        assertFalse(boardJson.contains("private-volunteer@example.org"))
    }

    @Test
    fun paVoiceScriptsHospitalityAllergyPlanAndAdultYptRadarComputeAccurately() {
        val cars = (1..4).map { DerbyCarEntry("c-$it", "${200 + it}", "Pack 307", "Bear", 5.0, true) }
        val heats = V400CommandSuite.generatePerfectNHeats(cars, 4)
        val derbyPa = V500CommandSuite.buildDerbyHeatPaAnnouncement(heats)
        assertTrue(derbyPa.contains("Heat 1 is now on track"))
        assertTrue(derbyPa.contains("On deck at the staging table for Heat 2"))

        val faStartPa = V500CommandSuite.buildFirstAidPaAnnouncement("Station 1", "1. Compound Tibia Fracture", 720)
        val faTwoMinPa = V500CommandSuite.buildFirstAidPaAnnouncement("Station 1", "1. Compound Tibia Fracture", 120)
        val faEndPa = V500CommandSuite.buildFirstAidPaAnnouncement("Station 1", "1. Compound Tibia Fracture", 0)
        assertTrue(faStartPa.contains("12 minutes"))
        assertTrue(faTwoMinPa.contains("Two-minute warning"))
        assertTrue(faEndPa.contains("Time is up"))

        val slot = V400CommandSuite.generateStationRotationGrid(RotationMatrixConfig()).first()
        val rotPa = V500CommandSuite.buildRotationBellPaAnnouncement(slot)
        assertTrue(rotPa.contains("Period 1"))
        assertTrue(V500CommandSuite.buildWeatherHoldPaAnnouncement().contains("30-minute"))

        val hosp = V500CommandSuite.computeHospitalityPlan(
            youthCount = 45,
            adultAndStaffCount = 15,
            dietaryNotesSource = "Aggregate CSV: 2 Peanut, 3 Gluten, 1 Dairy",
            eventHours = 4,
        )
        assertEquals(60, hosp.totalParticipants)
        assertTrue(hosp.waterGallons >= 30)
        assertTrue(hosp.fiveGalIgloosNeeded >= 6)
        assertEquals(24, hosp.adultCoffeeCups)
        assertEquals(6, hosp.dedicatedAllergySafePacks)
        assertEquals(2, hosp.allergyBreakdown["Peanut"])
        assertEquals(3, hosp.allergyBreakdown["Gluten"])

        val eventDate = LocalDate.of(2027, 10, 16)
        val expiredMember = SupportTeamMember(
            id = "m-exp",
            name = "Pat Scouter",
            focusTrack = ActivityTrack.SCOUTS_BSA,
            roleTitle = "Station 2 Judge",
            credentialTags = listOf(AdultCredentialTag.YPT, AdultCredentialTag.EMT_WFA),
            yptExpirationDate = "2027-09-01",
        )
        val validMember = expiredMember.copy(id = "m-ok", yptExpirationDate = "2028-06-30")
        assertEquals(HorizonVerdictTone.URGENT, V500CommandSuite.evaluateMemberCredential(expiredMember, eventDate).tone)
        assertEquals(HorizonVerdictTone.GOOD, V500CommandSuite.evaluateMemberCredential(validMember, eventDate).tone)
    }

    @Test
    fun secondWednesdayRoundtableCountdownAarCarryForwardAndV5CodecRoundTripWork() {
        val rt = V500CommandSuite.computeRoundtableSchedule(LocalDate.of(2026, 12, 24))
        assertEquals(6, rt.upcomingSixDates.size)
        rt.upcomingSixDates.forEach { d ->
            assertEquals(java.time.DayOfWeek.WEDNESDAY, d.dayOfWeek)
            assertTrue(d.dayOfMonth in 8..14)
        }
        assertEquals(LocalDate.of(2027, 1, 13), rt.nextDate)

        val base = ActivitiesSeedAndCodec.createCleanBaselineState()
        val packet = V500CommandSuite.buildTonightRoundtablePacket(base, LocalDate.of(2026, 12, 24))
        assertTrue(packet.contains("Andrew Rimby"))
        assertTrue(packet.contains("Elizabeth Jane Witters"))

        val src = ActivitiesSeedAndCodec.buildActivitiesForYear(2027).first().copy(
            id = "custom-fall-2027",
            venue = "Hawk Mountain Scout Reservation (HMSR)",
            feePerYouth = 16.0,
            checkedInYouth = 52,
            aarFix = "Order 30 extra event patches\nAdd second water igloo at Archery",
        )
        val baseWithSrc = base.copy(activities = listOf(src))
        val (carriedState, nextYrAct) = V500CommandSuite.carryForwardActivityToNextYear(baseWithSrc, src)
        assertEquals(2028, carriedState.selectedCycleYear)
        assertEquals(2028, nextYrAct.cycleYear)
        assertEquals("Hawk Mountain Scout Reservation (HMSR)", nextYrAct.venue)
        assertEquals(16.0, nextYrAct.feePerYouth, 0.01)
        assertEquals(0, nextYrAct.checkedInYouth)
        assertTrue(nextYrAct.checklist.any { it.title.contains("Order 30 extra event patches") })
        assertTrue(nextYrAct.checklist.any { it.title.contains("Add second water igloo at Archery") })

        val v5State = carriedState.copy(
            publicEventBoard = PublicEventBoardState(
                boardCode = "EBTEST2027",
                isLive = true,
                focusedActivityId = nextYrAct.id,
                lastBroadcastIso = "2027-10-16T13:00:00Z",
            ),
            safetyIncidents = listOf(
                SafetyIncidentEntry(
                    id = "inc-1",
                    caseCode = "CASE-01",
                    activityId = src.id,
                    timestampLabel = "10:15 AM",
                    locationBay = "Station 1 Archery",
                    personGroup = "YOUTH",
                    severity = IncidentSeverity.FIRST_AID_ONLY,
                    summary = "Minor finger blister",
                    actionTaken = "Bandage applied",
                    hazardResolved = true,
                )
            ),
            teamMembers = listOf(
                SupportTeamMember(
                    id = "tm-v5",
                    name = "Jordan Medic",
                    focusTrack = ActivityTrack.SCOUTS_BSA,
                    roleTitle = "Health Officer",
                    credentialTags = listOf(AdultCredentialTag.YPT, AdultCredentialTag.EMT_WFA),
                    yptExpirationDate = "2028-11-30",
                    specialtyCertExpirationDate = "2029-05-01",
                )
            ),
        )
        val safetyPdf = V500CommandSuite.buildCouncilIncidentPdfBody(v5State.safetyIncidents, v5State.profile, 2027)
        assertTrue(safetyPdf.contains("CASE-01"))
        assertTrue(safetyPdf.contains("Abby Rose Wertman"))

        val merged = CloudSyncManager.mergeWorkspaces(base, v5State.copy(updatedAtEpochMs = base.updatedAtEpochMs + 5000L))
        val encoded = ActivitiesSeedAndCodec.encodeToJson(merged)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals(6, decoded.schemaVersion)
        assertEquals("EBTEST2027", decoded.publicEventBoard.boardCode)
        assertTrue(decoded.publicEventBoard.isLive)
        assertEquals(1, decoded.safetyIncidents.size)
        assertEquals("CASE-01", decoded.safetyIncidents.first().caseCode)
        assertEquals(listOf("YPT", "EMT_WFA"), decoded.teamMembers.first().credentialTags)
        assertEquals("2028-11-30", decoded.teamMembers.first().yptExpirationDate)
    }

    @Test
    fun pixelWatch4SnapshotAndTwoWayWristCommandsWorkCleanly() {
        val userAct = DistrictActivity(
            id = "gcal-derby-2027",
            title = "Frontier Pinewood Derby",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "PINEWOOD_DERBY",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-02-20",
        )
        val base = ActivitiesSeedAndCodec.createCleanBaselineState().copy(
            activities = listOf(userAct),
        )
        val cars = (1..4).map { idx ->
            DerbyCarEntry("c-$idx", "${300 + idx}", "Pack 307", "Wolf", 4.99, true)
        }
        val heats = V400CommandSuite.generatePerfectNHeats(cars, 4)
        val seeded = base.copy(
            derbyAndCheckIn = base.derbyAndCheckIn.copy(
                carsPassedInspection = 4,
                derbyCars = cars,
                perfectNHeats = heats,
            ),
            teamMembers = listOf(
                SupportTeamMember(
                    id = "tm-sec",
                    name = "Volunteer",
                    focusTrack = ActivityTrack.CUB_SCOUTS,
                    roleTitle = "Station Lead",
                    email = "do-not-expose@example.org",
                )
            ),
        )

        val watchJson = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.buildWatchSnapshotJson(
            seeded,
            LocalDate.of(2026, 12, 24),
        )
        assertTrue(watchJson.contains("6109263406,1233"))
        assertTrue(watchJson.contains("2027-01-13"))
        assertTrue(watchJson.contains("#301"))
        assertFalse(watchJson.contains("do-not-expose@example.org"))

        // 1. Trigger & Clear 30m Weather Hold from wrist
        val holdOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            seeded,
            """{"action":"TRIGGER_WEATHER_HOLD","speakPa":true}""",
            nowEpochMs = 1_750_000_000_000L,
        )
        assertTrue(holdOut.stateChanged)
        assertEquals(1_750_000_000_000L, holdOut.updatedState.derbyAndCheckIn.lastWeatherHoldEpochMs)
        assertNotNull(holdOut.paAnnouncementToSpeak)

        val clearOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            holdOut.updatedState,
            """{"action":"CLEAR_WEATHER_HOLD"}""",
        )
        assertEquals(0L, clearOut.updatedState.derbyAndCheckIn.lastWeatherHoldEpochMs)

        // 2. Advance Station Rotation Period + PA Bell from wrist
        val rotOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            seeded,
            """{"action":"ADVANCE_ROTATION_PERIOD","speakPa":true}""",
        )
        assertTrue(rotOut.stateChanged)
        assertEquals(2, rotOut.updatedState.rotationConfig.activePeriodNumber)
        assertTrue(rotOut.paAnnouncementToSpeak!!.contains("Period 2"))

        // 3. Complete active Pinewood Derby heat + PA callout for Heat 2
        val heatOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            seeded,
            """{"action":"COMPLETE_ACTIVE_DERBY_HEAT","speakPa":true}""",
        )
        assertTrue(heatOut.stateChanged)
        assertEquals(1, heatOut.updatedState.derbyAndCheckIn.heatsCompleted)
        assertTrue(heatOut.paAnnouncementToSpeak!!.contains("Heat 2 is now on track"))

        // 4. Trailhead Gate Headcount Clicker (+5 Youth, +1 Adult, -1 Youth)
        val firstActId = seeded.activities.first().id
        val hc1 = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            seeded,
            """{"action":"ADJUST_HEADCOUNT","activityId":"$firstActId","youthDelta":5,"adultDelta":1}""",
        )
        val hc2 = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            hc1.updatedState,
            """{"action":"ADJUST_HEADCOUNT","activityId":"$firstActId","youthDelta":-1,"adultDelta":0}""",
        )
        val updatedAct = hc2.updatedState.activities.first { it.id == firstActId }
        assertEquals(4, updatedAct.checkedInYouth)
        assertEquals(1, updatedAct.checkedInAdults)

        // 5. Remote Bluetooth PA & Dial on Phone
        val paOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            seeded,
            """{"action":"SPEAK_PA","paKind":"FIRST_AID_2MIN"}""",
        )
        assertFalse(paOut.stateChanged)
        assertTrue(paOut.paAnnouncementToSpeak!!.contains("Two-minute warning"))

        val dialOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            seeded,
            """{"action":"DIAL_ON_PHONE","phone":"(610) 926-3406 ext. 1233"}""",
        )
        assertEquals("(610) 926-3406 ext. 1233", dialOut.phoneToDial)

        // 6. Request Phone -> Watch Bluetooth OTA APK stream from wrist
        val btOtaOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            seeded,
            """{"action":"REQUEST_BLUETOOTH_OTA"}""",
        )
        assertFalse(btOtaOut.stateChanged)
        assertTrue(btOtaOut.requestBluetoothWatchOta)
    }

    @Test
    fun qrCodeAndOtaVersionChecksWork() {
        val matrix = QrCodeGenerator.encodeMatrix("https://hmc-bsa.org/frontier-first-aid-meet")
        assertTrue(matrix.size >= 21)
        assertTrue(AppUpdater.isRemoteVersionNewer("v7.2.0", "7.1.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("v7.2.0", "7.2.0"))
    }

    @Test
    fun v700FlagshipEnginesOcrMapsFieldhouseAndWatchDispatchWorkCleanly() {
        val fallAct = DistrictActivity(
            id = "custom-fall-2027",
            title = "Cub Scout Fall Event",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "CUB_FALL",
            cycleYear = 2027,
            seasonLabel = "Fall",
            targetDate = "2027-10-16",
        )
        val base = ActivitiesSeedAndCodec.createCleanBaselineState().copy(
            activities = listOf(fallAct),
        )

        // 1. Volunteer Shift Board & 1-Tap Claim Approval into Ad-Hoc Support Team
        val vbCode = V700CommandSuite.generateVolunteerBoardCode()
        assertTrue(vbCode.startsWith("VB") && vbCode.length == 10)
        val vbUrl = V700CommandSuite.buildVolunteerBoardJoinUrl(
            "https://frontier-activities-hub-160011858577.us-east1.run.app/",
            vbCode,
        )
        assertEquals("https://frontier-activities-hub-160011858577.us-east1.run.app/?volunteerBoard=$vbCode", vbUrl)

        val claim = VolunteerShiftClaim(
            id = "cl-101",
            shiftId = "sh-health",
            shiftTitle = "Designated Event Health Officer & First Aid Tent",
            volunteerName = "Casey Medic",
            unitAffiliation = "Troop 358",
            credentialTagsCsv = "YPT, EMT_WFA",
            yptExpirationDate = "2028-10-31",
            contactNote = "casey.medic@example.org",
        )
        val withClaimState = base.copy(
            volunteerShiftBoard = base.volunteerShiftBoard.copy(
                boardCode = vbCode,
                isOpen = true,
                pendingClaims = listOf(claim),
            )
        )
        val approvedState = V700CommandSuite.approveVolunteerClaimIntoTeam(withClaimState, claim, fallAct.id)
        val addedMember = approvedState.teamMembers.first { it.name == "Casey Medic" }
        assertEquals("Ch 3 Medical", addedMember.radioChannel)
        assertTrue(addedMember.credentialTags.contains("EMT_WFA"))
        assertEquals(1, approvedState.volunteerShiftBoard.shifts.first { it.id == "sh-health" }.filledCount)

        // 2. Klondike Derby 14-Point Sled + Town Checkpoints + Sprint Bonus Standings
        val klRuns = listOf(
            KlondikePatrolRun(
                id = "kl-1",
                unitLabel = "Troop 358",
                patrolName = "Raven Patrol",
                sledInspectionPoints = 28,
                townSkillPoints = mapOf("Town 1: Skagway First Aid" to 19, "Town 2: Chilkoot Knots & Lashings" to 18),
                goldNuggetsBonus = 15,
                sledRaceElapsedSec = 132,
            ),
            KlondikePatrolRun(
                id = "kl-2",
                unitLabel = "Troop 585",
                patrolName = "Timberwolf Patrol",
                sledInspectionPoints = 26,
                townSkillPoints = mapOf("Town 1: Skagway First Aid" to 17, "Town 2: Chilkoot Knots & Lashings" to 16),
                goldNuggetsBonus = 12,
                sledRaceElapsedSec = 155,
            ),
        )
        val klStandings = V700CommandSuite.computeKlondikeStandings(klRuns)
        assertEquals("Raven Patrol", klStandings.first().patrolName)
        assertEquals(95, klStandings.first().totalPoints) // 28 + 37 + 15 + 15 sprint 1st-place bonus
        assertEquals("02:12", V700CommandSuite.formatElapsedMmSs(132))

        // 3. Cub Spring Raingutter Regatta Double-Elimination Bracket Engine
        val regattaInit = CubSpringDerbyState(
            eventMode = SpringEventMode.RAINGUTTER_REGATTA,
            entries = (1..4).map { idx ->
                SpringCraftEntry("sp-$idx", "B-10$idx", "Pack 307", "Wolf")
            },
        )
        val r1 = V700CommandSuite.generateNextDoubleEliminationRound(regattaInit)
        assertEquals(2, r1.matches.size)
        val r1Scored = V700CommandSuite.recordSpringMatchWinner(
            V700CommandSuite.recordSpringMatchWinner(r1, 1, "B-101"),
            2,
            "B-103",
        )
        val r2 = V700CommandSuite.generateNextDoubleEliminationRound(r1Scored)
        assertEquals(4, r2.matches.size) // 1 Winners match (101 vs 103) + 1 Consolation match (102 vs 104)
        assertTrue(r2.matches.any { it.bracketSide == "CONSOLATION" })

        // 4. Two-Way Unit Gate Check-In & Post-Event Unit AAR Survey
        val gateSub = UnitBoardSubmission(
            id = "sub-gate-1",
            submissionType = UnitBoardSubmissionType.GATE_CHECKIN,
            unitLabel = "Pack 307",
            youthCount = 18,
            adultCount = 5,
            dietarySummary = "2 Gluten-Free",
        )
        val aarSub = UnitBoardSubmission(
            id = "sub-aar-1",
            submissionType = UnitBoardSubmissionType.UNIT_AAR,
            unitLabel = "Pack 307",
            ratingStars = 5,
            aarKeep = "Scouts loved Archery & BB stations",
            aarFix = "Open second check-in lane at 8:00 AM",
        )
        val afterGate = V700CommandSuite.applyUnitBoardSubmissionToState(approvedState, fallAct.id, gateSub)
        val afterAar = V700CommandSuite.applyUnitBoardSubmissionToState(afterGate, fallAct.id, aarSub)
        val updatedFall = afterAar.activities.first { it.id == fallAct.id }
        assertEquals(18, updatedFall.checkedInYouth)
        assertEquals(5, updatedFall.checkedInAdults)
        assertTrue(updatedFall.aarKeep.contains("Pack 307 ★★★★★"))
        assertTrue(updatedFall.aarFix.contains("Open second check-in lane"))

        // 5. Offline On-Device Receipt & Scorecard OCR Parsers
        val sampleReceiptText = """
            HAWK MOUNTAIN SCOUT SHOP
            5027 Pottsville Pike, Reading PA
            Date: 10/14/2027
            Invoice #INV-4821
            150x Fall Event Patches   225.00
            SUBTOTAL                  225.00
            TAX                         0.00
            GRAND TOTAL              $225.00
        """.trimIndent()
        val ocrReceipt = OcrReceiptAndScoreScanner.parseReceiptOcrText(sampleReceiptText)
        assertEquals("HAWK MOUNTAIN SCOUT SHOP", ocrReceipt.merchantPayee)
        assertEquals("2027-10-14", ocrReceipt.isoDate)
        assertEquals(225.00, ocrReceipt.amountUsd, 0.01)
        assertEquals("INV-4821", ocrReceipt.receiptRef)
        assertEquals("Patches/Awards", ocrReceipt.suggestedCategory)

        val sampleTimerText = "Heat 4 Lanes: 3.041  3.089  3.115  3.204"
        val ocrTimer = OcrReceiptAndScoreScanner.parseScorecardOcrText(sampleTimerText)
        assertEquals("DERBY_TIMER", ocrTimer.detectedMode)
        assertEquals("3.041, 3.089, 3.115, 3.204", ocrTimer.formattedDerbyTimerLine)

        // 6. Real-World Trailhead GPS, Satellite URL & Emergency ER Navigation
        val hmsrGps = V700CommandSuite.lookupVenueGps("ven-hmsr")
        assertEquals(40.5831, hmsrGps.hqLat, 0.001)
        val (pinLat, pinLon) = V700CommandSuite.interpolatePinGps(hmsrGps, 0.50f, 0.50f)
        assertEquals(hmsrGps.hqLat, pinLat, 0.0001)
        assertEquals(hmsrGps.hqLon, pinLon, 0.0001)
        assertTrue(V700CommandSuite.buildGoogleMapsSatelliteUrl(pinLat, pinLon).contains("basemap=satellite"))
        assertTrue(V700CommandSuite.buildHospitalErTurnByTurnUrl(hmsrGps).contains("travelmode=driving"))

        // 7. Master Council & Roundtable Binder + Two-Way Frontier Fieldhouse Bridge + Codec Round-Trip
        val binder = V700CommandSuite.buildMasterCouncilRoundtableBinder(afterAar, updatedFall, LocalDate.of(2026, 12, 25))
        assertTrue(binder.contains("SECTION 1"))
        assertTrue(binder.contains("Linda Preston"))

        val sampleFieldhouseJson = """
            {
              "schemaVersion": 3,
              "frontierOnlyFilter": true,
              "units": [
                {"id": "pack-999", "name": "Pack 999", "unitType": "Pack"}
              ],
              "districtActivities": [],
              "milestones": []
            }
        """.trimIndent()
        val fhMerged = FieldhouseBridgeManager.mergeWithFieldhousePayload(
            afterAar.copy(klondikeDerby = afterAar.klondikeDerby.copy(patrolRuns = klRuns), cubSpringDerby = r2),
            sampleFieldhouseJson,
        )
        assertTrue(fhMerged.updatedActivitiesState.frontierUnits.any { it.unitLabel == "Pack 999" })
        assertTrue(fhMerged.updatedFieldhousePayloadJson.contains("fah-sync-cub_fall-2027"))

        // 8. Watch v7.0.0 Tactical Dispatch & Klondike Wrist Stopwatch Commands + Full JSON Round-Trip
        val dispCmd = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            fhMerged.updatedActivitiesState,
            """{"action":"SEND_TACTICAL_DISPATCH","kind":"MEDICAL_NEEDED","zone":"Station 2","speakPa":true}""",
        )
        assertTrue(dispCmd.stateChanged)
        assertEquals(1, dispCmd.updatedState.tacticalDispatches.size)
        assertTrue(dispCmd.paAnnouncementToSpeak!!.contains("Channel 3 Medical"))

        val klCmd = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            dispCmd.updatedState,
            """{"action":"LOG_KLONDIKE_SPRINT","elapsedSec":118,"patrolLabel":"Troop 585 • Timberwolf Patrol"}""",
        )
        assertEquals(118, klCmd.updatedState.klondikeDerby.patrolRuns.first { it.patrolName == "Timberwolf Patrol" }.sledRaceElapsedSec)

        val encoded = ActivitiesSeedAndCodec.encodeToJson(klCmd.updatedState)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals(2, decoded.klondikeDerby.patrolRuns.size)
        assertEquals(4, decoded.cubSpringDerby.matches.size)
        assertEquals(1, decoded.tacticalDispatches.size)
        assertEquals(vbCode, decoded.volunteerShiftBoard.boardCode)
    }

    @Test
    fun v720UserOnlyMigrationTombstonesAndGoogleCalendarSyncWorkCleanly() {
        // 1. Simulate a pre-v7.2.0 (schemaVersion = 5) workspace with 5 seeded events where user only edited 1 + added 1 custom event
        val legacySeeded = ActivitiesSeedAndCodec.buildActivitiesForYear(2027).map { act ->
            if (act.id == "cub-pinewood-2027") {
                act.copy(targetDate = "2027-02-20", venue = "Hamburg Fieldhouse")
            } else {
                act
            }
        }
        val customUserEvent = DistrictActivity(
            id = "custom-999",
            title = "Frontier OA Ice Cream Social",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "CUSTOM",
            cycleYear = 2027,
            seasonLabel = "Summer",
            targetDate = "2027-07-14",
        )
        val legacyV5 = ActivitiesSeedAndCodec.createCleanBaselineState().copy(
            schemaVersion = 5,
            activities = legacySeeded + customUserEvent,
            frontierUnits = ActivitiesSeedAndCodec.defaultFrontierUnits(),
            gearTotes = ActivitiesSeedAndCodec.defaultGearTotes(),
            procurementItems = V400CommandSuite.defaultProcurementItems(),
        )

        val migrated = ActivitiesSeedAndCodec.migrateToUserOnlyV6(legacyV5)
        assertEquals(6, migrated.schemaVersion)
        // Untouched 4 seeded events stripped; user-edited cub-pinewood-2027 + custom-999 preserved!
        assertEquals(listOf("cub-pinewood-2027", "custom-999"), migrated.activities.map { it.id })
        assertTrue(migrated.frontierUnits.isEmpty())
        assertTrue(migrated.gearTotes.isEmpty())
        assertTrue(migrated.procurementItems.isEmpty())
        assertTrue(migrated.deletedActivityIds.contains("cub-fall-2027"))

        // 2. Empty activities array survives JSON encode -> decode without resurrecting defaults
        val cleared = migrated.copy(
            activities = emptyList(),
            deletedActivityIds = (migrated.deletedActivityIds + listOf("cub-pinewood-2027", "custom-999")).distinct(),
        )
        val decodedEmpty = ActivitiesSeedAndCodec.decodeFromJson(ActivitiesSeedAndCodec.encodeToJson(cleared))
        assertTrue(decodedEmpty.activities.isEmpty())

        // 3. Tombstones prevent CloudSyncManager.mergeWorkspaces from resurrecting deleted events
        val mergedAfterDelete = CloudSyncManager.mergeWorkspaces(
            local = decodedEmpty.copy(updatedAtEpochMs = 5_000L),
            remote = migrated.copy(updatedAtEpochMs = 4_000L),
        )
        assertTrue(mergedAfterDelete.activities.isEmpty())

        // 4. Google Calendar .ics parser + deduplicating sync engine
        val sampleIcs = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:frontier-derby-2027@google.com
            DTSTART;VALUE=DATE:20270306
            SUMMARY:Frontier District Pinewood Derby
            LOCATION:Kutztown Elementary Gym
            DESCRIPTION:Weigh-in starts at 8:30 AM
            END:VEVENT
            BEGIN:VEVENT
            UID:frontier-fa-2027@google.com
            DTSTART:20271016T130000Z
            SUMMARY:Scouts BSA Fall First Aid
              Meet
            LOCATION:Hawk Mountain Scout Reservation
            END:VEVENT
            BEGIN:VEVENT
            UID:frontier-dc-2027@google.com
            DTSTART;VALUE=DATE:20270621
            SUMMARY:Frontier Twilight Day Camp
            LOCATION:Cabela's Field
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val parsedIcs = GoogleCalendarSyncHelper.parseIcsEvents(sampleIcs)
        assertEquals(3, parsedIcs.size)
        assertEquals(ActivityTrack.CUB_SCOUTS, parsedIcs[0].suggestedTrack)
        assertEquals("2027-03-06", parsedIcs[0].startIsoDate)
        assertEquals(ActivityTrack.DAY_CAMP, parsedIcs[1].suggestedTrack)
        assertEquals("Scouts BSA Fall First Aid Meet", parsedIcs[2].title)
        assertEquals(ActivityTrack.SCOUTS_BSA, parsedIcs[2].suggestedTrack)

        val (syncedOnce, count1) = GoogleCalendarSyncHelper.syncCalendarEventsIntoState(decodedEmpty, parsedIcs)
        assertEquals(3, count1)
        assertEquals(3, syncedOnce.activities.size)

        // Mark a checklist item done on synced event, then re-sync: no duplicates, zero-diff idempotence & user edits preserved!
        val withCheckedTask = syncedOnce.copy(
            activities = syncedOnce.activities.mapIndexed { idx, act ->
                if (idx == 0) act.copy(checkedInYouth = 44) else act
            }
        )
        val (syncedTwice, count2) = GoogleCalendarSyncHelper.syncCalendarEventsIntoState(withCheckedTask, parsedIcs)
        assertEquals(0, count2)
        assertEquals(3, syncedTwice.activities.size)
        assertEquals(44, syncedTwice.activities.first().checkedInYouth)

        // v7.2.1: Background auto-sync (respectTombstones = true) never resurrects user-deleted calendar events
        val deletedId = syncedTwice.activities.first().id
        val userDeletedOne = syncedTwice.copy(
            activities = syncedTwice.activities.drop(1),
            deletedActivityIds = syncedTwice.deletedActivityIds + deletedId,
        )
        val (autoSynced, autoCount) = GoogleCalendarSyncHelper.syncCalendarEventsIntoState(
            state = userDeletedOne,
            events = parsedIcs,
            respectTombstones = true,
        )
        assertEquals(0, autoCount)
        assertEquals(2, autoSynced.activities.size)

        // v7.2.1: Two distinct Google Calendar UIDs with the same title on the same date never collide or flip-flop
        val sameDayTwinEvents = listOf(
            com.chadgeist.frontieractivities.util.ExternalCalendarEvent(
                uid = "uid-morning@google.com::2027-04-10",
                title = "Frontier Pack Rally",
                startIsoDate = "2027-04-10",
                location = "North Pavilion",
            ),
            com.chadgeist.frontieractivities.util.ExternalCalendarEvent(
                uid = "uid-afternoon@google.com::2027-04-10",
                title = "Frontier Pack Rally",
                startIsoDate = "2027-04-10",
                location = "South Pavilion",
            ),
        )
        assertTrue(GoogleCalendarSyncHelper.isLikelyScoutingEvent(sameDayTwinEvents.first()))
        val (twinPass1, twinCount1) = GoogleCalendarSyncHelper.syncCalendarEventsIntoState(decodedEmpty, sameDayTwinEvents)
        assertEquals(2, twinCount1)
        assertEquals(2, twinPass1.activities.size)
        val (twinPass2, twinCount2) = GoogleCalendarSyncHelper.syncCalendarEventsIntoState(twinPass1, sameDayTwinEvents)
        assertEquals(0, twinCount2)
        assertEquals(twinPass1.activities, twinPass2.activities)
    }

    @Test
    fun v800PlaybookTemplatesVoiceMemosGearLoansCustomCompAndBriefingWorkCleanly() {
        val today = LocalDate.of(2027, 2, 1)
        val clean = ActivitiesSeedAndCodec.createCleanBaselineState()

        // 0. Strictly zero pre-seeded records on baseline
        assertTrue(clean.activities.isEmpty())
        assertTrue(clean.facilityRequests.isEmpty())
        assertTrue(clean.gearLoans.isEmpty())
        assertTrue(clean.voiceFieldMemos.isEmpty())
        assertTrue(clean.customCompetitions.isEmpty())
        assertTrue(clean.lostAndFoundItems.isEmpty())

        // 1. 1-Tap Playbook Template Loader (only merges when explicitly called on a user event)
        val userEvent = DistrictActivity(
            id = "usr-camporee-2027",
            title = "Frontier Winter Klondike",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "CUSTOM",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-02-20",
            venue = "Hawk Mountain Scout Reservation",
            deviceCalendarEventId = 987654L,
        )
        val templatedOnce = com.chadgeist.frontieractivities.util.V800CommandSuite.applyPlaybookTemplateToActivity(
            userEvent,
            com.chadgeist.frontieractivities.util.PlaybookTemplateKind.KLONDIKE_CAMPOREE,
        )
        assertTrue(templatedOnce.isOvernightEvent)
        assertTrue(templatedOnce.checklist.size >= 7)
        assertEquals(5, templatedOnce.runOfShow.size)
        // Applying same template a second time must never duplicate checklist items
        val templatedTwice = com.chadgeist.frontieractivities.util.V800CommandSuite.applyPlaybookTemplateToActivity(
            templatedOnce,
            com.chadgeist.frontieractivities.util.PlaybookTemplateKind.KLONDIKE_CAMPOREE,
        )
        assertEquals(templatedOnce.checklist.size, templatedTwice.checklist.size)

        // 2. Hands-Free Voice Field Notes across all 3 buckets + Watch ADD_VOICE_MEMO command
        val stateWithEvent = clean.copy(activities = listOf(templatedOnce))
        val (s1, _) = com.chadgeist.frontieractivities.util.V800CommandSuite.fileVoiceFieldMemoIntoState(
            state = stateWithEvent,
            transcript = "Order 25 extra Klondike patches from Victoria",
            targetBucket = com.chadgeist.frontieractivities.util.VoiceMemoBucket.ACTION_ITEM,
            today = today,
        )
        assertEquals(1, s1.actionItems.size)
        assertEquals(1, s1.voiceFieldMemos.size)

        val (s2, _) = com.chadgeist.frontieractivities.util.V800CommandSuite.fileVoiceFieldMemoIntoState(
            state = s1,
            transcript = "Add 2nd hot chocolate station at Town 3",
            targetBucket = com.chadgeist.frontieractivities.util.VoiceMemoBucket.EVENT_AAR_FIX,
            orgSection = "SCOUTS_BSA",
            linkedActivityId = templatedOnce.id,
            today = today,
        )
        assertTrue(s2.activities.first().aarFix.contains("Add 2nd hot chocolate station at Town 3"))

        val watchMemoOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            s2,
            """{"action":"ADD_VOICE_MEMO","transcript":"Announce Klondike sled check-in at 8:15 AM","bucket":"ROUNDTABLE_NOTE","orgSection":"FRONTIER_DISTRICT"}""",
        )
        assertTrue(watchMemoOut.stateChanged)
        assertEquals(3, watchMemoOut.updatedState.voiceFieldMemos.size)
        assertTrue(watchMemoOut.updatedState.meetingNotes.any { it.decisions.contains("8:15 AM") })

        // 3. Custom Competition Scorecard Engine + Offline Judge QR Merge
        val comp = com.chadgeist.frontieractivities.util.CustomCompetition(
            id = "cc-cookoff-27",
            title = "Cast-Iron Dutch Oven Cook-Off",
            track = ActivityTrack.SCOUTS_BSA,
            linkedActivityId = templatedOnce.id,
            criteria = listOf(
                com.chadgeist.frontieractivities.util.CustomCompCriterion("c1", "Taste & Texture", 50),
                com.chadgeist.frontieractivities.util.CustomCompCriterion("c2", "Presentation & Cleanliness", 50),
            ),
            entries = listOf(
                com.chadgeist.frontieractivities.util.CustomCompEntry(
                    id = "ce-1",
                    unitLabel = "Troop 415",
                    teamOrDenName = "Falcon Patrol",
                    scoresByCriterionId = mapOf("c1" to 44, "c2" to 42),
                )
            ),
        )
        val secondJudgeComp = comp.copy(
            entries = listOf(
                com.chadgeist.frontieractivities.util.CustomCompEntry(
                    id = "ce-2",
                    unitLabel = "Troop 512",
                    teamOrDenName = "Timberwolf Patrol",
                    scoresByCriterionId = mapOf("c1" to 48, "c2" to 47),
                )
            )
        )
        val qrForSecondTeam = com.chadgeist.frontieractivities.util.V800CommandSuite.encodeCustomCompetitionQr(secondJudgeComp)
        val mergeOutcome = com.chadgeist.frontieractivities.util.V800CommandSuite.mergeCustomCompetitionQrIntoComp(comp, qrForSecondTeam)
        assertNotNull(mergeOutcome)
        val (mergedComp, mergedCount) = mergeOutcome!!
        assertEquals(1, mergedCount)
        val standings = com.chadgeist.frontieractivities.util.V800CommandSuite.computeCustomCompetitionStandings(mergedComp)
        assertEquals(2, standings.size)
        assertEquals("Troop 512", standings[0].unitLabel)
        assertEquals(95, standings[0].totalPoints)
        val awardsPdf = com.chadgeist.frontieractivities.util.V800CommandSuite.buildCustomCompetitionAwardsPdfBody(
            mergedComp,
            standings,
            clean.profile,
        )
        assertTrue(awardsPdf.contains("Timberwolf Patrol"))

        // 4. Facility/COI Packet, Gear Loan Overdue/SMS, Lost & Found Board & 20s Audio Briefing
        val facReq = com.chadgeist.frontieractivities.util.FacilityCoiRequestEntry(
            id = "fac-1",
            activityId = templatedOnce.id,
            activityTitle = templatedOnce.title,
            eventDate = templatedOnce.targetDate,
            requestKind = com.chadgeist.frontieractivities.util.FacilityRequestKind.HMSR_CAMP_FACILITY,
            facilityOrHolderName = "Hawk Mountain Scout Reservation (HMSR)",
            rangesAndAreas = "Parade Field & North Pavilions",
            estimatedHeadcount = 110,
            stcaOrRangeLead = "Chad D. Geist",
            status = com.chadgeist.frontieractivities.util.FacilityRequestStatus.SENT_TO_COLE_ABBY,
        )
        val facPacket = com.chadgeist.frontieractivities.util.V800CommandSuite.buildFacilityAndCoiPacketText(facReq, clean.profile)
        assertTrue(facPacket.contains("Cole Mitchell"))
        assertTrue(facPacket.contains("1218"))
        assertTrue(facPacket.contains("Rudolph Clay Mayrhofer"))

        val overdueLoan = com.chadgeist.frontieractivities.util.GearLoanEntry(
            id = "gl-1",
            gearName = "4-Lane Pinewood Track & Timer",
            borrowerUnit = "Pack 412",
            borrowerContactName = "Alex Leader",
            borrowerPhone = "610-555-0199",
            checkoutDate = "2027-01-15",
            dueBackDate = "2027-01-25",
        )
        assertTrue(overdueLoan.isOverdue(today))
        assertTrue(
            com.chadgeist.frontieractivities.util.V800CommandSuite.buildGearLoanReturnSms(overdueLoan, clean.profile)
                .contains("4-Lane Pinewood Track & Timer")
        )

        val lfItem = com.chadgeist.frontieractivities.util.LostAndFoundItem(
            id = "lf-1",
            itemCode = "LF-01",
            activityId = templatedOnce.id,
            description = "Green Fleece Hat w/ First Class Pin",
            foundAtZone = "Town 2 Lashings",
            pickupLocation = "HQ Canopy",
        )

        val fullV8State = watchMemoOut.updatedState.copy(
            facilityRequests = listOf(facReq),
            gearLoans = listOf(overdueLoan),
            customCompetitions = listOf(mergedComp),
            lostAndFoundItems = listOf(lfItem),
            updatedAtEpochMs = clean.updatedAtEpochMs + 10_000L,
        )

        val briefing = com.chadgeist.frontieractivities.util.V800CommandSuite.buildChairMorningAudioBriefing(fullV8State, today)
        assertTrue(briefing.contains("Frontier Winter Klondike"))
        assertTrue(briefing.contains("overdue"))

        val watchBriefOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            fullV8State,
            """{"action":"SPEAK_PA","paKind":"CHAIR_BRIEFING"}""",
        )
        assertTrue(watchBriefOut.paAnnouncementToSpeak!!.contains("Frontier District Activities briefing"))

        // 5. Public Event Board JSON embeds Custom Competition & Lost & Found without mid-JSON truncation
        val boardJson = V500CommandSuite.buildPublicEventBoardJson(
            state = fullV8State,
            focusedActivity = templatedOnce,
            activeWeatherHoldBanner = null,
        )
        val parsedBoard = org.json.JSONObject(boardJson)
        assertEquals(1, parsedBoard.getJSONArray("customCompetitions").length())
        assertEquals(1, parsedBoard.getJSONArray("lostAndFound").length())

        // 6. Full JSON Codec & CloudSyncManager Merge Round-Trip
        val cloudMerged = CloudSyncManager.mergeWorkspaces(clean, fullV8State)
        val encoded = ActivitiesSeedAndCodec.encodeToJson(cloudMerged)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals(987654L, decoded.activities.first().deviceCalendarEventId)
        assertEquals(1, decoded.facilityRequests.size)
        assertEquals("Hawk Mountain Scout Reservation (HMSR)", decoded.facilityRequests.first().facilityOrHolderName)
        assertEquals(1, decoded.gearLoans.size)
        assertEquals("Pack 412", decoded.gearLoans.first().borrowerUnit)
        assertEquals(3, decoded.voiceFieldMemos.size)
        assertEquals(1, decoded.customCompetitions.size)
        assertEquals(2, decoded.customCompetitions.first().entries.size)
        assertEquals(1, decoded.lostAndFoundItems.size)
        assertEquals("LF-01", decoded.lostAndFoundItems.first().itemCode)
    }

    @Test
    fun v900Wave1NwsGtssBreakEvenSimulatorFahBackupAlertsAndWatchCommandsWorkCleanly() {
        val today = LocalDate.of(2027, 1, 15)
        val clean = ActivitiesSeedAndCodec.createCleanBaselineState()

        // 0. Clean baseline produces zero false-positive proactive alerts (100% user-only data)
        assertTrue(V900CommandSuite.evaluateProactiveAlerts(clean, today).isEmpty())

        // 1. Live NWS GTSS Heat-Index, Venue GPS Resolver & Severe-Weather 30m Hold Evaluator
        val hiSummer = V900CommandSuite.computeHeatIndexF(92, 70)
        assertTrue(hiSummer >= 105)

        val hmsrAct = DistrictActivity(
            id = "act-klondike-2027",
            title = "Frontier Winter Klondike",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "KLONDIKE",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-01-25", // 10 days out -> -14d / -7d gates active
            venue = "Hawk Mountain Scout Reservation",
            fixedCostEstimate = 420.0,
            perScoutVariableCost = 5.0,
            expectedYouthForBudget = 60,
            runOfShow = listOf(
                RunOfShowBlock("ros-1", "8:00 AM", "HQ Check-In & Sled Inspection", "HQ Crew", done = false),
                RunOfShowBlock("ros-2", "9:00 AM", "Opening Flags & Safety Brief", "Activities Chair", done = false),
            ),
        )
        val resolvedHmsr = V900CommandSuite.resolveEventVenueLocation(hmsrAct)
        assertEquals(40.6350, resolvedHmsr.lat, 0.001)

        val stormAssess = V900CommandSuite.evaluateGtssWeatherSafety(
            venueLabel = resolvedHmsr.shortName,
            lat = resolvedHmsr.lat,
            lon = resolvedHmsr.lon,
            temperatureF = 74,
            relativeHumidityPct = 82,
            windSpeedMph = 18,
            windLabel = "18 mph SW",
            precipChancePct = 90,
            shortForecast = "Scattered Thunderstorms",
            sunsetLabel = "7:45 PM",
            activeAlert = "Severe Thunderstorm Warning",
        )
        assertEquals(GtssWeatherSeverity.HOLD_RECOMMENDED, stormAssess.severity)
        assertTrue(stormAssess.recommendThirtyMinHold)

        val klondikeColdAssess = V900CommandSuite.evaluateGtssWeatherSafety(
            venueLabel = "HMSR Parade Field",
            lat = resolvedHmsr.lat,
            lon = resolvedHmsr.lon,
            temperatureF = 18,
            relativeHumidityPct = 45,
            windSpeedMph = 15,
            windLabel = "15 mph NW",
            precipChancePct = 10,
            shortForecast = "Breezy and Cold",
            sunsetLabel = "5:05 PM",
            activeAlert = null,
        )
        assertEquals(GtssWeatherSeverity.CAUTION, klondikeColdAssess.severity)
        assertFalse(klondikeColdAssess.recommendThirtyMinHold)
        assertTrue(klondikeColdAssess.windChillF <= 10)

        // 2. Interactive What-If Rain-Turnout & Break-Even Simulator
        val sim = V900CommandSuite.simulateWhatIfTurnout(
            fixedCost = 420.0,
            variablePerScout = 5.0,
            simulatedYouth = 60,
            rainTurnoutPct = 70, // 42 Scouts in rain
            candidateFeePerYouth = 13.0,
        )
        assertEquals(42, sim.rainYouth)
        // Clear day: 60 * $13 = $780 rev vs $420 + $300 = $720 cost -> +$60 net
        assertEquals(60.0, sim.netAtSimulated, 0.01)
        // Rain day: 42 * $13 = $546 rev vs $420 + $210 = $630 cost -> -$84 deficit risk!
        assertEquals(-84.0, sim.netAtRain, 0.01)
        // Rain-safe fee at 42 Scouts: ceil((630 / 42) * 1.05) = ceil(15.75) = $16.00
        assertEquals(16.0, sim.rainSafeRecommendedFee, 0.01)
        // Min youth to break even at $13 fee ($8 margin on $420 fixed): ceil(420 / 8) = 53 Scouts
        assertEquals(53, sim.minYouthToBreakEvenAtFee)

        // 3. Proactive Milestone & Overdue Gear Loan Evaluator
        val overdueLoan = GearLoanEntry(
            id = "gl-scale-1",
            gearName = "5.00 oz Digital Derby Scale",
            borrowerUnit = "Pack 412",
            borrowerContactName = "Cubmaster",
            checkoutDate = "2027-01-02",
            dueBackDate = "2027-01-10",
        )
        val customComp = CustomCompetition(
            id = "cc-cookoff",
            title = "Klondike Chili Cook-Off",
            track = ActivityTrack.SCOUTS_BSA,
            criteria = listOf(
                CustomCompCriterion("c1", "Taste", 50),
                CustomCompCriterion("c2", "Camp Hygiene", 50),
            ),
            entries = listOf(
                CustomCompEntry(
                    id = "ent-1",
                    unitLabel = "Troop 415",
                    teamOrDenName = "Raven Patrol",
                    scoresByCriterionId = mapOf("c1" to 40, "c2" to 42),
                )
            ),
        )
        val populated = clean.copy(
            activities = listOf(hmsrAct),
            gearLoans = listOf(overdueLoan),
            customCompetitions = listOf(customComp),
        )
        val alerts = V900CommandSuite.evaluateProactiveAlerts(populated, today)
        assertTrue(alerts.any { it.category == "GEAR_OVERDUE" && it.daysDelta == -5L })
        assertTrue(alerts.any { it.category == "MILESTONE" && it.activityId == "act-klondike-2027" })

        // 4. .fahbackup Snapshot Envelope Encode & Decode + Sheets CSV + Roundtable Brief
        val fahBundle = V900CommandSuite.encodeFahBackupBundle(populated, appVersion = "9.0.0")
        val inspected = V900CommandSuite.inspectAndDecodeFahBackup(fahBundle)
        assertTrue(inspected.isValid)
        assertEquals(V900CommandSuite.BACKUP_FORMAT_V9, inspected.formatVersion)
        assertEquals(1, inspected.activityCount)
        assertEquals(1, inspected.customCompCount)
        assertEquals(1, inspected.gearLoanCount)
        assertEquals("Frontier Winter Klondike", inspected.restoredState!!.activities.first().title)

        val sheetsCsv = V900CommandSuite.buildGoogleSheetsCloseoutCsvBundle(populated)
        assertTrue(sheetsCsv.contains("EVENT_BUDGET"))
        assertTrue(sheetsCsv.contains("Frontier Winter Klondike"))

        val rtBrief = V900CommandSuite.buildRoundtableProjectorBrief(populated, today)
        assertTrue(rtBrief.contains("TONIGHT AT FRONTIER DISTRICT ROUNDTABLE"))
        assertTrue(rtBrief.contains("Frontier Winter Klondike"))

        // 5. Pixel Watch 4 Wrist Run-of-Show Checkoff & Custom Scorecard Quick-Judge Commands
        val watchJson = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.buildWatchSnapshotJson(populated, today)
        val watchRoot = org.json.JSONObject(watchJson)
        assertEquals(1, watchRoot.getInt("overdueGearCount"))
        assertEquals(2, watchRoot.getJSONArray("activities").getJSONObject(0).getJSONArray("runOfShow").length())
        assertEquals(1, watchRoot.getJSONArray("customCompetitions").length())

        val rosToggleOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            populated,
            """{"action":"TOGGLE_RUN_OF_SHOW_BLOCK","activityId":"act-klondike-2027","blockId":"ros-1","done":true}""",
        )
        assertTrue(rosToggleOut.stateChanged)
        assertTrue(rosToggleOut.updatedState.activities.first().runOfShow.first { it.id == "ros-1" }.done)

        val scoreCompOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            rosToggleOut.updatedState,
            """{"action":"SCORE_CUSTOM_COMP_ENTRY","compId":"cc-cookoff","entryId":"ent-1","unitLabel":"Troop 415","teamOrDenName":"Raven Patrol","scores":{"c1":48,"c2":47}}""",
        )
        assertTrue(scoreCompOut.stateChanged)
        val updatedEntry = scoreCompOut.updatedState.customCompetitions.first().entries.first()
        assertEquals(95, updatedEntry.scoresByCriterionId.values.sum())
    }

    @Test
    fun v1000Wave2DepositCsvDeltaCommissaryCommsRoutingAndWatchWalkInWorkCleanly() {
        val clean = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertTrue(clean.gateDeposits.isEmpty())
        assertTrue(clean.csvImportSnapshots.isEmpty())
        assertEquals(0L, clean.orgCalendarRouting.cubScoutsDeviceCalId)

        val act = DistrictActivity(
            id = "act-fa-2027",
            title = "Frontier Fall First Aid Meet",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "BSA_FIRST_AID",
            cycleYear = 2027,
            seasonLabel = "Fall",
            targetDate = "2027-10-16",
            venue = "Hawk Mountain Scout Reservation",
            feePerYouth = 15.0,
        )
        val team = listOf(
            SupportTeamMember(
                id = "tm-med",
                name = "Dr. Sarah Kline",
                focusTrack = ActivityTrack.SCOUTS_BSA,
                assignedActivityId = act.id,
                roleTitle = "Event EMT & Medical Officer",
                phone = "610-555-0191",
                email = "emt@example.org",
                stage = TeamMemberStage.CONFIRMED,
                radioChannel = "Ch 3 Medical",
            ),
            SupportTeamMember(
                id = "tm-judge",
                name = "Mark Weber",
                focusTrack = ActivityTrack.SCOUTS_BSA,
                assignedActivityId = act.id,
                roleTitle = "Station 2 Splinting Judge",
                phone = "610-555-0192",
                email = "judge@example.org",
                stage = TeamMemberStage.APPOINTED,
                radioChannel = "Ch 4 Judges",
            ),
        )
        var working = clean.copy(activities = listOf(act), teamMembers = team)

        // 1. First CSV Import + Second Friday-Night CSV Delta Diff (Zero Youth PII)
        val csv1 = """
            Unit,Role,Dietary
            Troop 415,Youth,Gluten
            Troop 415,Youth,None
            Troop 415,Adult Leader,None
        """.trimIndent()
        val diff1 = com.chadgeist.frontieractivities.util.V1000CommandSuite.computeCsvDeltaDiff(working, act.id, csv1)
        assertEquals(listOf("Troop 415"), diff1.newlyAddedUnits)
        assertEquals(2, diff1.newYouthCount)
        assertEquals(1, diff1.newAdultCount)
        working = com.chadgeist.frontieractivities.util.V1000CommandSuite.applyCsvDeltaToState(working, diff1)
        assertEquals(1, working.csvImportSnapshots.size)

        val csv2 = """
            Unit,Role,Dietary
            Troop 415,Youth,Gluten
            Troop 415,Youth,Peanut
            Troop 415,Youth,None
            Troop 415,Adult Leader,None
            Troop 512,Youth,Dairy
            Troop 512,Adult Scoutmaster,None
        """.trimIndent()
        val diff2 = com.chadgeist.frontieractivities.util.V1000CommandSuite.computeCsvDeltaDiff(working, act.id, csv2)
        assertEquals(listOf("Troop 512"), diff2.newlyAddedUnits)
        assertEquals(2, diff2.youthDelta)
        assertEquals(1, diff2.adultDelta)
        assertTrue(diff2.headcountChanges.any { it.unitLabel == "Troop 415" && it.previousCount == 3 && it.newCount == 4 })
        assertEquals(1, diff2.newOrIncreasedDietaryFlags["Peanut"])
        assertEquals(1, diff2.newOrIncreasedDietaryFlags["Dairy"])
        working = com.chadgeist.frontieractivities.util.V1000CommandSuite.applyCsvDeltaToState(working, diff2)

        // 2. Closing-Flags Certificate Recipients Resolver
        val certUnits = com.chadgeist.frontieractivities.util.V1000CommandSuite
            .resolveCheckedInUnitsForCertificates(working, working.activities.first())
        assertEquals(2, certUnits.size)

        // 3. Gate Cash & Check Deposit Envelope Tally + Transmittal Brief
        val env = com.chadgeist.frontieractivities.util.V1000CommandSuite
            .findOrCreateDepositEnvelope(working, working.activities.first())
            .copy(
                prepaidBlackPugYouth = 4,
                prepaidBlackPugAdults = 2,
                prepaidBlackPugAmount = 60.0,
                walkInYouthCount = 3,
                walkInYouthFee = 15.0,
                cashBills20 = 1,
                cashBills10 = 1,
                checks = listOf(
                    com.chadgeist.frontieractivities.util.GateDepositCheckItem(
                        id = "chk-1",
                        unitLabel = "Troop 512",
                        checkNumber = "1042",
                        amount = 15.0,
                    )
                ),
                verifierTwoDeepName = "Andrew Rimby",
            )
        assertEquals(30.0, env.totalCashCollected, 0.001)
        assertEquals(15.0, env.totalChecksCollected, 0.001)
        assertEquals(45.0, env.totalEnvelopeDeposit, 0.001)
        assertEquals(0.0, env.cashOverShortVariance, 0.001)
        assertEquals(105.0, env.grandTotalGrossRevenue, 0.001)
        working = com.chadgeist.frontieractivities.util.V1000CommandSuite.upsertDepositEnvelope(working, env)
        val transmittalBrief = com.chadgeist.frontieractivities.util.V1000CommandSuite
            .buildDepositTransmittalTextBrief(working.activities.first(), env, working.profile)
        assertTrue(transmittalBrief.contains("Linda Preston (ext. 1212)"))
        assertTrue(transmittalBrief.contains("Check #1042"))

        // 4. Multi-Day Camporee Commissary & Cracker-Barrel Scaler
        val commPlan = com.chadgeist.frontieractivities.util.V1000CommandSuite.computeCommissaryShoppingPlan(
            youthCount = 65,
            adultCount = 18,
            mealProfile = com.chadgeist.frontieractivities.util.CommissaryMealProfile.WEEKEND_CAMPOREE_STAFF,
            nightsCount = 2,
            dietarySourceText = "2 Gluten, 1 Peanut, 2 Vegetarian",
        )
        assertEquals(83, commPlan.totalParticipants)
        assertTrue(commPlan.coolers48QtNeeded >= 3)
        assertTrue(commPlan.items.any { it.allergyNote.contains("GF", ignoreCase = true) || it.allergyNote.contains("Vegetarian", ignoreCase = true) })

        // 5. Support Team Channel Blast Filter + Per-Org Calendar Routing Codec Round-Trip + Watch 4 Walk-In Command
        val medOnly = com.chadgeist.frontieractivities.util.V1000CommandSuite.filterSupportTeamForBlast(
            state = working,
            scopeKey = com.chadgeist.frontieractivities.util.CommsBlastScope.CH3_MEDICAL_SAFETY,
        )
        assertEquals(1, medOnly.size)
        assertEquals("Dr. Sarah Kline", medOnly.first().name)

        val routed = working.copy(
            orgCalendarRouting = com.chadgeist.frontieractivities.util.OrgCalendarRoutingConfig(
                cubScoutsDeviceCalId = 101L,
                cubScoutsCalLabel = "Frontier Cub Calendar",
                scoutsBsaDeviceCalId = 202L,
                scoutsBsaCalLabel = "Frontier BSA Calendar",
            )
        )
        assertEquals(ActivityTrack.CUB_SCOUTS, routed.orgCalendarRouting.trackForDeviceCalId(101L))
        assertEquals(ActivityTrack.SCOUTS_BSA, routed.orgCalendarRouting.trackForDeviceCalId(202L))

        val roundTripped = ActivitiesSeedAndCodec.decodeFromJson(ActivitiesSeedAndCodec.encodeToJson(routed))
        assertEquals(1, roundTripped.gateDeposits.size)
        assertEquals(45.0, roundTripped.gateDeposits.first().totalEnvelopeDeposit, 0.001)
        assertEquals(1, roundTripped.csvImportSnapshots.size)
        assertEquals(202L, roundTripped.orgCalendarRouting.scoutsBsaDeviceCalId)

        val watchWalkIn = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            roundTripped,
            """{"action":"ADJUST_WALK_IN_TALLY","activityId":"act-fa-2027","youthDelta":2,"adultDelta":1}""",
        )
        assertTrue(watchWalkIn.stateChanged)
        assertEquals(5, watchWalkIn.updatedState.gateDeposits.first().walkInYouthCount)
        assertEquals(1, watchWalkIn.updatedState.gateDeposits.first().walkInAdultCount)
    }

    @Test
    fun wave3SafeRangeThroughputShelterRollCallSiteCapacityAndToteExpirationRoundTrip() {
        val baseline = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertTrue(baseline.safeRangeSignOffs.isEmpty())
        assertTrue(baseline.shelterRollCalls.isEmpty())
        assertTrue(baseline.siteCapacityZones.isEmpty())
        assertTrue(baseline.eapCards.isEmpty())
        assertTrue(baseline.gearTotes.isEmpty())

        // 1. Shooting Sports Rangemaster Ratio & Hourly Throughput
        val archeryOk = com.chadgeist.frontieractivities.util.V1100CommandSuite.computeShootingSportsThroughput(
            discipline = com.chadgeist.frontieractivities.util.SafeRangeDiscipline.ARCHERY,
            firingBays = 10,
            relayMinutes = 15,
            rotationBlockMinutes = 45,
            operatingHours = 5.0,
            expectedYouth = 120,
        )
        assertEquals(2, archeryOk.requiredCertifiedRangemasters) // ceil(10 / 8) = 2
        assertEquals(3, archeryOk.relaysPerBlock)
        assertEquals(30, archeryOk.maxYouthPerRotationBlock)
        assertEquals(40, archeryOk.scoutsPerHour)
        assertEquals(200, archeryOk.maxDailyCapacity)
        assertEquals(HorizonVerdictTone.GOOD, archeryOk.tone)

        val bbOver = com.chadgeist.frontieractivities.util.V1100CommandSuite.computeShootingSportsThroughput(
            discipline = com.chadgeist.frontieractivities.util.SafeRangeDiscipline.BB_GUN,
            firingBays = 4,
            relayMinutes = 20,
            rotationBlockMinutes = 40,
            operatingHours = 3.0,
            expectedYouth = 90,
        )
        assertEquals(HorizonVerdictTone.URGENT, bbOver.tone)

        // 2. SAFE Range Sign-Off Compliance & Site Capacity Overbooking
        val act = DistrictActivity(
            id = "act-camporee-2027",
            title = "Frontier Spring Shooting Sports & Camporee",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "CAMPOREE",
            cycleYear = 2027,
            seasonLabel = "Spring",
            targetDate = "2027-05-15",
            venue = "Hawk Mountain Scout Reservation (HMSR)",
        )
        val archKeys = com.chadgeist.frontieractivities.util.V1100CommandSuite
            .checklistItemsForDiscipline(com.chadgeist.frontieractivities.util.SafeRangeDiscipline.ARCHERY)
            .map { it.first }
        val signOff = com.chadgeist.frontieractivities.util.SafeRangePreflightRecord(
            id = "sr-arch-1",
            activityId = act.id,
            discipline = com.chadgeist.frontieractivities.util.SafeRangeDiscipline.ARCHERY,
            rangemasterOrLeadName = "Rudolph Clay Mayrhofer",
            credentialOrCertNote = "USA Archery L1 / BSA Rangemaster",
            verifierTwoDeepName = "Chad D. Geist",
            bayCount = 8,
            checkedItemKeys = archKeys,
            signedOffAtIso = "2027-05-15T07:45:00Z",
        )
        assertTrue(signOff.isSignedAndCompliant)

        val zone = com.chadgeist.frontieractivities.util.SiteCapacityZone(
            id = "zone-hmsr-1",
            activityId = act.id,
            zoneName = "HMSR Campsite Delaware",
            zoneKind = com.chadgeist.frontieractivities.util.SiteZoneKind.CAMPSITE,
            maxHeadcount = 30,
            assignedUnits = listOf(
                com.chadgeist.frontieractivities.util.AssignedZoneUnit("Troop 415", 18),
                com.chadgeist.frontieractivities.util.AssignedZoneUnit("Troop 512", 16),
            ),
        )
        assertEquals(34, zone.usedHeadcount)
        assertTrue(zone.isOverbooked)

        // 3. Shelter Roll-Call sync strictly from real checked-in units
        var working = baseline.copy(
            activities = listOf(act),
            safeRangeSignOffs = listOf(signOff),
            siteCapacityZones = listOf(zone),
            eapCards = listOf(
                com.chadgeist.frontieractivities.util.EmergencyActionPlanConfig(
                    id = "eap-1",
                    activityId = act.id,
                    severeWeatherShelterZone = "HMSR Dining Hall",
                    healthOfficerName = "Dr. Sarah Kline",
                )
            ),
            derbyAndCheckIn = baseline.derbyAndCheckIn.copy(
                unitCheckIns = listOf(
                    UnitEventCheckIn("ci-1", act.id, "Troop 415", 14, 4),
                    UnitEventCheckIn("ci-2", act.id, "Troop 512", 12, 4),
                )
            ),
            gearTotes = listOf(
                EventGearTote(
                    id = "tote-user-scale",
                    label = "District 5.00 oz Digital Scale",
                    category = "Derby Tech",
                    holderOrLocation = "Chad's Garage",
                    inspectionKind = com.chadgeist.frontieractivities.util.ToteInspectionKind.SCALE_5OZ_CALIBRATION,
                    lastInspectedDate = "2026-01-10",
                    expirationOrCalibrationDate = "2026-12-20",
                )
            ),
        )
        val syncedRoll = com.chadgeist.frontieractivities.util.V1100CommandSuite
            .syncShelterRollCallFromEventUnits(working, act, "HMSR Dining Hall")
        assertEquals(2, syncedRoll.size)
        assertEquals("HMSR Campsite Delaware", syncedRoll.first().shelterZone)
        working = working.copy(
            shelterRollCalls = syncedRoll.mapIndexed { idx, r ->
                if (idx == 0) r.copy(accountedFor = true, checkedAtLabel = "14:05") else r
            }
        )
        val rollSum = com.chadgeist.frontieractivities.util.V1100CommandSuite
            .summarizeShelterAccountability(working.shelterRollCalls, act.id)
        assertEquals(2, rollSum.totalUnits)
        assertEquals(1, rollSum.accountedUnits)
        assertFalse(rollSum.allClear)

        // 4. Gear Tote Expiration Radar + Proactive Alerts integration + boardJson + Codec Round-Trip
        val today = LocalDate.of(2026, 12, 26)
        val toteEval = com.chadgeist.frontieractivities.util.V1100CommandSuite
            .evaluateGearToteExpirations(working.gearTotes, today)
        assertEquals(HorizonVerdictTone.URGENT, toteEval.first().tone)
        val proactive = com.chadgeist.frontieractivities.util.V900CommandSuite.evaluateProactiveAlerts(working, today)
        assertTrue(proactive.any { it.category == "TOTE_EXPIRATION" && it.daysDelta == -6L })

        val boardJson = V500CommandSuite.buildPublicEventBoardJson(working, act, "⚡ 30m Weather Hold")
        assertTrue(boardJson.contains("siteAssignments"))
        assertTrue(boardJson.contains("HMSR Campsite Delaware"))
        assertTrue(boardJson.contains("shelterRollCall"))

        val decoded = ActivitiesSeedAndCodec.decodeFromJson(ActivitiesSeedAndCodec.encodeToJson(working))
        assertEquals(1, decoded.safeRangeSignOffs.size)
        assertTrue(decoded.safeRangeSignOffs.first().isSignedAndCompliant)
        assertEquals(2, decoded.shelterRollCalls.size)
        assertEquals(1, decoded.siteCapacityZones.size)
        assertEquals(1, decoded.eapCards.size)
        assertEquals("2026-12-20", decoded.gearTotes.first().expirationOrCalibrationDate)

        val watchShelter = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            decoded,
            """{"action":"TOGGLE_SHELTER_UNIT","unitLabel":"Troop 512","accountedFor":true}""",
        )
        assertTrue(watchShelter.stateChanged)
        assertTrue(
            com.chadgeist.frontieractivities.util.V1100CommandSuite
                .summarizeShelterAccountability(watchShelter.updatedState.shelterRollCalls, act.id)
                .allClear
        )
    }

    @Test
    fun wave4MeshSyncChiefJudgeAuditPitQueueOrienteeringSupplyBurnAndPlacardsRoundTrip() {
        val baseline = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertTrue(baseline.derbyPitQueue.isEmpty())
        assertTrue(baseline.orienteeringRuns.isEmpty())
        assertTrue(baseline.supplyBurnLog.isEmpty())

        // 1. Two-Phone Offline Nearby Mesh Sync (Station 1 HQ + Station 2 Judge + Trailhead Start + Trail Finish)
        val phoneA = baseline.copy(
            firstAidMeet = baseline.firstAidMeet.copy(
                stationName = "Station 1",
                patrolScores = listOf(
                    FirstAidPatrolScore("fa-a1", "Troop 415", "Raven", "Scenario 1", 19, 38, 19, 19), // 95
                    FirstAidPatrolScore("fa-a2", "Troop 512", "Wolf", "Scenario 1", 18, 37, 19, 19), // 93
                ),
            ),
            orienteeringRuns = listOf(
                com.chadgeist.frontieractivities.util.OrienteeringTrailRun(
                    id = "ort-w1",
                    waveNumber = 1,
                    unitLabel = "Troop 415",
                    patrolOrTeamName = "Raven",
                    startEpochMs = 1_000_000L,
                    finishEpochMs = 0L,
                    checkpointsPunched = 2,
                    updatedAtEpochMs = 1_000_000L,
                )
            ),
        )

        val phoneB = baseline.copy(
            firstAidMeet = baseline.firstAidMeet.copy(
                stationName = "Station 2",
                patrolScores = listOf(
                    // Harsh station judge (-17.5 pts below Station 1!) + creates exact 165 vs 165 cumulative tie!
                    FirstAidPatrolScore("fa-b1", "Troop 415", "Raven", "Scenario 2", 14, 28, 14, 14), // 70 -> cum 165 (clinical 38+19+28+14 = 99)
                    FirstAidPatrolScore("fa-b2", "Troop 512", "Wolf", "Scenario 2", 14, 31, 13, 14), // 72 -> cum 165 (clinical 37+19+31+14 = 101!)
                ),
            ),
            derbyPitQueue = listOf(
                com.chadgeist.frontieractivities.util.DerbyPitRepairItem(
                    id = "pit-77",
                    carNumber = "77",
                    unitLabel = "Pack 412",
                    measuredWeightOz = 5.14,
                    defectTags = listOf(com.chadgeist.frontieractivities.util.DerbyPitDefectTag.OVER_WEIGHT_5OZ),
                    status = com.chadgeist.frontieractivities.util.DerbyPitStatus.IN_PIT_REPAIR,
                    updatedAtEpochMs = 2_000_000L,
                )
            ),
            orienteeringRuns = listOf(
                com.chadgeist.frontieractivities.util.OrienteeringTrailRun(
                    id = "ort-w1",
                    waveNumber = 1,
                    unitLabel = "Troop 415",
                    patrolOrTeamName = "Raven",
                    startEpochMs = 0L,
                    finishEpochMs = 2_500_000L, // 1500 sec (25m00s) raw elapsed once combined!
                    checkpointsPunched = 6,
                    missedOrHintCount = 1,
                    updatedAtEpochMs = 2_500_000L,
                )
            ),
        )

        val packetFromB = com.chadgeist.frontieractivities.util.V1200CommandSuite.encodeMeshSyncPacket(
            state = phoneB,
            senderNodeName = "Station 2 & Finish Judge",
            senderRole = com.chadgeist.frontieractivities.util.MeshPeerRole.STATION_JUDGE,
        )
        val meshOutcome = com.chadgeist.frontieractivities.util.V1200CommandSuite.mergeMeshSyncPacket(phoneA, packetFromB)
        assertTrue(meshOutcome.stateChanged)
        assertTrue(meshOutcome.acceptedRecordsCount >= 3)
        var merged = meshOutcome.updatedState

        // Verify idempotency: re-merging identical packet produces 0 diffs
        val repeatOutcome = com.chadgeist.frontieractivities.util.V1200CommandSuite.mergeMeshSyncPacket(merged, packetFromB)
        assertFalse(repeatOutcome.stateChanged)
        assertEquals(0, repeatOutcome.acceptedRecordsCount)

        // 2. Chief Judge Score-Spread Audit & Rubric Tie-Breaker Assistant
        val audit = com.chadgeist.frontieractivities.util.V1200CommandSuite.auditCompetitionScoreSpreadAndTies(
            state = merged,
            scope = com.chadgeist.frontieractivities.util.ChiefJudgeAuditScope.FIRST_AID_MEET,
        )
        assertEquals(2, audit.totalTeamsEvaluated)
        assertTrue(audit.outlierCount >= 1) // Station 1 (avg 94) vs Station 2 (avg 71) -> >8% outlier flagged!
        assertEquals(1, audit.tieBreakerCards.size)
        assertTrue(audit.tieBreakerCards.first().isExactTie) // Both tied at 165 pts!
        assertTrue(audit.tieBreakerCards.first().resolvedWinnerLabel.contains("Troop 512")) // Clinical 101 > 99!

        // 3. Timed Orienteering Combined Start + Finish Stopwatch Math
        val trailStandings = com.chadgeist.frontieractivities.util.V1200CommandSuite.computeOrienteeringStandings(
            runs = merged.orienteeringRuns,
            config = merged.orienteeringConfig,
        )
        assertEquals(1, trailStandings.size)
        assertEquals(com.chadgeist.frontieractivities.util.OrienteeringRunStatus.FINISHED, trailStandings.first().status)
        assertEquals(1500, trailStandings.first().rawElapsedSec) // (2_500_000 - 1_000_000) / 1000 = 1500s
        // Net: 1500 - (6 * 60) + (1 * 120) = 1500 - 360 + 120 = 1260s (21:00)
        assertEquals(1260, trailStandings.first().netAdjustedSec)

        // 4. Supply Burn-Rate Log -> 1-Tap Push Restock (+10% Buffer) to Procurement
        merged = merged.copy(
            supplyBurnLog = listOf(
                com.chadgeist.frontieractivities.util.SupplyBurnRateItem(
                    id = "sbr-gauze",
                    itemName = "4-Inch Sterile Roller Gauze",
                    category = com.chadgeist.frontieractivities.util.SupplyBurnCategory.FIRST_AID_MOULAGE,
                    unitOfMeasure = "rolls",
                    qtyPacked = 40,
                    qtyRemaining = 10, // 30 burned -> +10% buffer = 33 restock + 10 onHand = 43 neededQuantity
                    unitCost = 1.25,
                )
            )
        )
        val (withProc, pushedCount) = com.chadgeist.frontieractivities.util.V1200CommandSuite
            .pushBurnRateRestockToProcurement(merged, safetyBufferPct = 10)
        assertEquals(1, pushedCount)
        val procItem = withProc.procurementItems.first { it.title == "4-Inch Sterile Roller Gauze" }
        assertEquals(10, procItem.onHandCarryover)
        assertEquals(33, procItem.netToOrder)

        // 5. Placard Specs, boardJson, Codec Round-Trip & Watch 4 Pit/Trail Commands
        val placards = com.chadgeist.frontieractivities.util.V1200CommandSuite.buildStationPlacardSpecs(
            state = withProc,
            focusedActivity = null,
            mode = "FIRST_AID",
        )
        assertEquals(5, placards.size)

        val boardJson = V500CommandSuite.buildPublicEventBoardJson(withProc, null, null)
        assertTrue(boardJson.contains("pitRepairQueue"))
        assertTrue(boardJson.contains("orienteeringStandings"))

        val roundTripped = ActivitiesSeedAndCodec.decodeFromJson(ActivitiesSeedAndCodec.encodeToJson(withProc))
        assertEquals(1, roundTripped.derbyPitQueue.size)
        assertEquals(1, roundTripped.orienteeringRuns.size)
        assertEquals(1, roundTripped.supplyBurnLog.size)

        // Watch 4 command advances Car #77 from IN_PIT_REPAIR -> READY_FOR_REWEIGH -> PASSED_INSPECTION
        val w1 = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            roundTripped,
            """{"action":"ADVANCE_DERBY_PIT_CAR","carNumber":"77","nextStatus":"READY_FOR_REWEIGH"}""",
            nowEpochMs = 3_000_000L,
        )
        assertTrue(w1.stateChanged)
        assertEquals("READY_FOR_REWEIGH", w1.updatedState.derbyPitQueue.first().status)

        val w2 = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            w1.updatedState,
            """{"action":"ADVANCE_DERBY_PIT_CAR","carNumber":"77","nextStatus":"PASSED_INSPECTION"}""",
            nowEpochMs = 3_100_000L,
        )
        assertTrue(w2.stateChanged)
        assertEquals("PASSED_INSPECTION", w2.updatedState.derbyPitQueue.first().status)
        assertTrue(w2.updatedState.derbyAndCheckIn.derbyCars.any { it.carNumber == "77" && it.passedInspection })
    }

    @Test
    fun v1500WatchVoiceLostFoundAndGateCheckInTest() {
        val act = com.chadgeist.frontieractivities.model.DistrictActivity(
            id = "act-2027-kl",
            title = "2027 Frontier Klondike",
            track = com.chadgeist.frontieractivities.model.ActivityTrack.SCOUTS_BSA,
            categoryKey = "KLONDIKE",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-01-23",
            venue = "HMSR Camp",
            runOfShow = listOf(
                com.chadgeist.frontieractivities.model.RunOfShowBlock("ros-1", "9:15 AM", "Yukon Trail Launch"),
            ),
        )
        val unit = com.chadgeist.frontieractivities.model.DistrictUnitEntry(
            id = "u-troop-415",
            unitLabel = "Troop 415",
            unitType = "TROOP",
        )
        val state0 = com.chadgeist.frontieractivities.model.ActivitiesHubState(
            selectedCycleYear = 2027,
            activities = listOf(act),
            frontierUnits = listOf(unit),
        )

        val lfCmd = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            state0,
            """{"action":"POST_VOICE_LOST_AND_FOUND","transcript":"Lost green water bottle at Station 2 test@example.com 610-555-1234"}""",
            nowEpochMs = 4_000_000L,
        )
        assertTrue(lfCmd.stateChanged)
        assertEquals(1, lfCmd.updatedState.lostAndFoundItems.size)
        val lf = lfCmd.updatedState.lostAndFoundItems.first()
        assertEquals("LF-01", lf.itemCode)
        assertEquals("Green water bottle", lf.description)
        assertEquals("Station 2", lf.foundAtZone)

        val gateCmd = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            lfCmd.updatedState,
            """{"action":"UNIT_GATE_CHECKIN","activityId":"act-2027-kl","unitId":"u-troop-415","unitLabel":"Troop 415","arrived":true,"youthDelta":12,"adultDelta":3}""",
            nowEpochMs = 4_100_000L,
        )
        assertTrue(gateCmd.stateChanged)
        val updatedAct = gateCmd.updatedState.activities.first()
        assertEquals("CHECKED_IN", updatedAct.unitParticipation["u-troop-415"])
        assertEquals(12, updatedAct.checkedInYouth)
        assertEquals(3, updatedAct.checkedInAdults)

        val snapJson = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.buildWatchSnapshotJson(gateCmd.updatedState)
        assertTrue(snapJson.contains("gateUnits"))
        assertTrue(snapJson.contains("LF-01"))
        assertTrue(snapJson.contains("venueWeather"))

        val rosNext = V1500CommandSuite.evaluateNextRunOfShowCountdown(
            act.runOfShow,
            java.time.LocalTime.of(9, 11),
        )
        assertNotNull(rosNext)
        assertEquals(4, rosNext?.minutesUntil)
        assertTrue(rosNext?.isWithinFiveMinAlertWindow == true)
    }

    @Test
    fun v1600LntParkingPocketPassAndCodecTest() {
        val act = com.chadgeist.frontieractivities.model.DistrictActivity(
            id = "act-2027-camporee",
            title = "2027 Frontier Spring Camporee",
            track = com.chadgeist.frontieractivities.model.ActivityTrack.SCOUTS_BSA,
            categoryKey = "CAMPOREE",
            cycleYear = 2027,
            seasonLabel = "Spring",
            targetDate = "2027-04-24",
            venue = "HMSR Camp",
            runOfShow = listOf(
                com.chadgeist.frontieractivities.model.RunOfShowBlock("r1", "8:30 AM", "Trailhead Check-In"),
                com.chadgeist.frontieractivities.model.RunOfShowBlock("r2", "9:30 AM", "Period 1 Rotations"),
            ),
        )
        val initial = com.chadgeist.frontieractivities.model.ActivitiesHubState(
            selectedCycleYear = 2027,
            activities = listOf(act),
            publicEventBoard = com.chadgeist.frontieractivities.util.PublicEventBoardState(
                boardCode = "CAMP2027A",
                isLive = true,
                focusedActivityId = act.id,
            ),
        )

        // 1. Incoming ?eventBoard=<CODE> LNT_CHECKOUT unit submission merges into lntCheckouts
        val sub = com.chadgeist.frontieractivities.util.UnitBoardSubmission(
            id = "sub-lnt-1",
            submissionType = com.chadgeist.frontieractivities.util.UnitBoardSubmissionType.LNT_CHECKOUT,
            unitLabel = "Troop 415",
            youthCount = 14,
            adultCount = 3,
            dietarySummary = "Campsite 4 Ridge",
            ratingStars = 0,
            aarKeep = "Trash packed out & fire ring cold",
            updatedAt = "2027-04-25T10:30:00Z",
        )
        val afterSub = com.chadgeist.frontieractivities.util.V700CommandSuite
            .applyUnitBoardSubmissionToState(initial, act.id, sub)
        assertEquals(1, afterSub.lntCheckouts.size)
        val entry = afterSub.lntCheckouts.first()
        assertEquals("Troop 415", entry.unitLabel)
        assertEquals("Campsite 4 Ridge", entry.siteOrTableZone)
        assertEquals(17, entry.patchCountRequested)
        assertEquals(com.chadgeist.frontieractivities.util.LntCheckoutStatus.REQUESTED, entry.status)

        // 2. HQ advances REQUESTED -> LNT_VERIFIED -> PATCHES_RELEASED
        val verified = com.chadgeist.frontieractivities.util.V1600CommandSuite
            .advanceLntCheckoutStatus(afterSub, entry.id, verifierName = "Chad D. Geist", clockLabel = "10:42 AM")
        assertEquals(com.chadgeist.frontieractivities.util.LntCheckoutStatus.LNT_VERIFIED, verified.lntCheckouts.first().status)
        val released = com.chadgeist.frontieractivities.util.V1600CommandSuite
            .advanceLntCheckoutStatus(verified, entry.id, verifierName = "Chad D. Geist", clockLabel = "10:45 AM")
        assertEquals(com.chadgeist.frontieractivities.util.LntCheckoutStatus.PATCHES_RELEASED, released.lntCheckouts.first().status)

        // 3. Wrist CYCLE_PARKING_STATUS command & full JSON codec round-trip
        val parkOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            released,
            """{"action":"CYCLE_PARKING_STATUS"}""",
        )
        assertTrue(parkOut.stateChanged)
        assertEquals(
            com.chadgeist.frontieractivities.util.ParkingTrafficStatus.OVERFLOW_FIELD_ACTIVE,
            parkOut.updatedState.parkingTraffic.status,
        )

        val encoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.encodeToJson(parkOut.updatedState)
        val decoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals(1, decoded.lntCheckouts.size)
        assertEquals(
            com.chadgeist.frontieractivities.util.LntCheckoutStatus.PATCHES_RELEASED,
            decoded.lntCheckouts.first().status,
        )
        assertEquals(
            com.chadgeist.frontieractivities.util.ParkingTrafficStatus.OVERFLOW_FIELD_ACTIVE,
            decoded.parkingTraffic.status,
        )

        // 4. 8-Up Pocket Trail-Pass content & PublicEventBoard payload
        val pocket = com.chadgeist.frontieractivities.util.V1600CommandSuite.buildPocketTrailPassContent(decoded, act)
        assertTrue(pocket.eventTitle.contains("Spring Camporee"))
        assertTrue(pocket.qrUrl.contains("CAMP2027A"))
        val boardJson = com.chadgeist.frontieractivities.util.V500CommandSuite.buildPublicEventBoardJson(decoded, act, null)
        assertTrue(boardJson.contains("OVERFLOW_FIELD_ACTIVE"))
        assertTrue(boardJson.contains("PATCHES_RELEASED"))
    }

    @Test
    fun v1700CoPilotNlCommandAarAndMatcherTest() {
        val base = com.chadgeist.frontieractivities.model.ActivitiesHubState(
            selectedCycleYear = 2027,
            teamMembers = listOf(
                com.chadgeist.frontieractivities.model.SupportTeamMember(
                    id = "tm-1",
                    name = "Sarah Medic",
                    focusTrack = com.chadgeist.frontieractivities.model.ActivityTrack.CUB_SCOUTS,
                    roleTitle = "Event Health Officer",
                    stage = com.chadgeist.frontieractivities.model.TeamMemberStage.CONFIRMED,
                    credentialTags = listOf("YPT", "EMT_WFA", "HAZ_WX"),
                    yptExpirationDate = "2028-06-01",
                )
            ),
        )

        // 1. Natural-Language Quick-Command Bar: Add Event + Sign Out Gear Loan + Log Receipt
        val r1 = com.chadgeist.frontieractivities.util.V1700CommandSuite.executeNaturalLanguageCommand(
            state = base,
            rawInput = "Add Cub Fall Fest Oct 16 at HMSR",
            today = java.time.LocalDate.of(2027, 1, 15),
        )
        assertTrue(r1.recognized)
        assertEquals("ADD_EVENT", r1.intentKind)
        assertEquals(1, r1.updatedState.activities.size)
        assertEquals("2027-10-16", r1.updatedState.activities.first().targetDate)
        assertEquals("HMSR", r1.updatedState.activities.first().venue)

        val r2 = com.chadgeist.frontieractivities.util.V1700CommandSuite.executeNaturalLanguageCommand(
            state = r1.updatedState,
            rawInput = "Sign out 5oz scale to Pack 412 due March 20",
            today = java.time.LocalDate.of(2027, 1, 15),
        )
        assertTrue(r2.recognized)
        assertEquals("GEAR_LOAN", r2.intentKind)
        assertEquals("Pack 412", r2.updatedState.gearLoans.first().borrowerUnit)
        assertEquals("2027-03-20", r2.updatedState.gearLoans.first().dueBackDate)

        // 2. Smart Date-Conflict Detector: 2nd-Wed Frontier Roundtable & 18-Month Window
        val rtConflicts = com.chadgeist.frontieractivities.util.V1700CommandSuite.analyzeDateConflictsForProposedDate(
            state = r2.updatedState,
            proposedDateStr = "2027-02-10", // 2nd Wednesday of Feb 2027
            proposedTitle = "Test Event",
            today = java.time.LocalDate.of(2027, 1, 15),
        )
        assertTrue(rtConflicts.any { it.conflictKind == "ROUNDTABLE" })

        // 3. Multi-Year AAR Pattern Analyzer
        val withAar = r2.updatedState.copy(
            activities = r2.updatedState.activities.map {
                it.copy(aarFix = "Need second water igloo near parking lot and faster check-in line")
            }
        )
        val aar = com.chadgeist.frontieractivities.util.V1700CommandSuite.analyzeMultiYearAarPatterns(withAar)
        assertTrue(aar.topThemes.isNotEmpty())

        // 4. Credential-to-Station Matcher, Monthly Committee Brief & Vanity URL Codec Round-Trip
        val matches = com.chadgeist.frontieractivities.util.V1700CommandSuite.matchCredentialsToOpenStations(
            state = withAar,
            activity = withAar.activities.first(),
            today = java.time.LocalDate.of(2027, 1, 15),
        )
        assertTrue(matches.any { it.requiredTag == "EMT_WFA" && it.isCovered })

        val stateWithVanity = withAar.copy(vanityBaseUrl = "https://frontier-activities-hub.cloud.run")
        val brief = com.chadgeist.frontieractivities.util.V1700CommandSuite.buildMonthlyDistrictCommitteeBrief(
            state = stateWithVanity,
            today = java.time.LocalDate.of(2027, 1, 15),
        )
        assertTrue(brief.contains("Randy Michael Harders"))
        assertTrue(brief.contains("Mandy Diana Hinkel"))

        val encoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.encodeToJson(stateWithVanity)
        val decoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals("https://frontier-activities-hub.cloud.run", decoded.vanityBaseUrl)
    }

    @Test
    fun v1800ContinuityHandoverHallOfHonorTemplateAndCrestTest() {
        val act = com.chadgeist.frontieractivities.model.DistrictActivity(
            id = "act-kl-2027",
            title = "Frontier Winter Klondike Derby",
            track = com.chadgeist.frontieractivities.model.ActivityTrack.SCOUTS_BSA,
            categoryKey = "KLONDIKE_CAMPOREE",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-01-23",
            venue = "HMSR",
            checkedInUnits = 9,
            checkedInYouth = 112,
            checkedInAdults = 28,
            checklist = listOf(
                com.chadgeist.frontieractivities.model.ChecklistTask("c1", "Reserve HMSR Yukon Towns", true),
            ),
            runOfShow = listOf(
                com.chadgeist.frontieractivities.model.RunOfShowBlock("r1", "8:30 AM", "14-Point Sled Inspection", "Trail Marshal", true),
            ),
        )
        val base = com.chadgeist.frontieractivities.model.ActivitiesHubState(
            selectedCycleYear = 2027,
            activities = listOf(act),
            teamMembers = listOf(
                com.chadgeist.frontieractivities.model.SupportTeamMember(
                    id = "tm-kl",
                    name = "Andrew Mayor",
                    focusTrack = com.chadgeist.frontieractivities.model.ActivityTrack.SCOUTS_BSA,
                    roleTitle = "Yukon Town Mayor",
                    phone = "610-555-0199",
                    email = "mayor@example.org",
                    serviceHours = 14,
                )
            ),
            crestStudio = com.chadgeist.frontieractivities.util.EventCrestStudioConfig(
                crestEmblem = "🏔️",
                accentPalette = com.chadgeist.frontieractivities.util.CrestPalettePreset.PINE_EMERALD,
                headerTitleOverride = "FRONTIER DISTRICT • KLONDIKE",
            ),
        )

        // 1. Snapshot 2027 into Zero-PII Multi-Year Hall-of-Honor Archive
        val archived = com.chadgeist.frontieractivities.util.V1800CommandSuite.snapshotYearIntoHallOfHonor(
            state = base,
            cycleYear = 2027,
            highlightNotes = "9 Troops braved snow at HMSR call 610-555-0123",
            customHonorLine = "Honor Sled: Troop 358 — Raven Patrol",
            todayIso = "2027-02-01",
        )
        assertEquals(1, archived.hallOfHonorArchives.size)
        val yrRec = archived.hallOfHonorArchives.first()
        assertEquals(112, yrRec.totalYouthServed)
        assertEquals(14, yrRec.totalVolunteerHours)
        assertTrue(!yrRec.highlightNotes.contains("610-555-0123"))

        // 2. Sanitized Cross-District Playbook Template (.fahtemplate) strips ALL unit attendance & volunteer PII
        val tplJson = com.chadgeist.frontieractivities.util.V1800CommandSuite.exportSanitizedCrossDistrictTemplateJson(archived, act)
        assertTrue(!tplJson.contains("mayor@example.org"))
        assertTrue(!tplJson.contains("112"))
        val importedTpl = com.chadgeist.frontieractivities.util.V1800CommandSuite.importCrossDistrictTemplateIntoState(
            state = com.chadgeist.frontieractivities.model.ActivitiesHubState(selectedCycleYear = 2028),
            rawJson = tplJson,
            targetCycleYear = 2028,
        )
        assertTrue(importedTpl.ok)
        assertEquals(1, importedTpl.updatedState.activities.size)
        assertEquals(2028, importedTpl.updatedState.activities.first().cycleYear)
        assertEquals(0, importedTpl.updatedState.activities.first().checkedInYouth)

        // 3. Handover Capsule (.fahhandover) + Full JSON Codec Round-Trip
        val capsuleJson = com.chadgeist.frontieractivities.util.V1800CommandSuite.encodeHandoverCapsuleJson(
            state = archived,
            incomingLeadName = "Future Activities Vice-Chair",
            handoverNotes = "Reserve HMSR 18 months ahead with Cole ext. 1218",
        )
        val mergedHo = com.chadgeist.frontieractivities.util.V1800CommandSuite.importHandoverCapsuleIntoState(
            state = com.chadgeist.frontieractivities.model.ActivitiesHubState(selectedCycleYear = 2027),
            rawJson = capsuleJson,
        )
        assertTrue(mergedHo.ok)
        assertEquals(1, mergedHo.updatedState.activities.size)
        assertEquals(1, mergedHo.updatedState.hallOfHonorArchives.size)
        assertEquals("🏔️", mergedHo.updatedState.crestStudio.crestEmblem)

        val fullEncoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.encodeToJson(archived)
        val fullDecoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.decodeFromJson(fullEncoded)
        assertEquals(com.chadgeist.frontieractivities.util.CrestPalettePreset.PINE_EMERALD, fullDecoded.crestStudio.accentPalette)
        assertEquals(1, fullDecoded.hallOfHonorArchives.size)
    }

    @Test
    fun v1810QrGateExpressToteScannerAvery5160AndTimeclockTest() {
        val act = com.chadgeist.frontieractivities.model.DistrictActivity(
            id = "act-pwd-2027",
            title = "Frontier District Pinewood Derby",
            track = com.chadgeist.frontieractivities.model.ActivityTrack.CUB_SCOUTS,
            categoryKey = "PINEWOOD_DERBY",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-03-06",
            venue = "Gymnasium",
            unitParticipation = mapOf("u-412" to com.chadgeist.frontieractivities.model.UnitParticipationStage.REGISTERED),
        )
        val tote = com.chadgeist.frontieractivities.model.EventGearTote(
            id = "tote-scale-1",
            label = "5.00 oz Digital Scale Tote",
            category = "Derby",
        )
        val loan = com.chadgeist.frontieractivities.util.GearLoanEntry(
            id = "loan-track-1",
            gearName = "District 4-Lane Aluminum Track",
            borrowerUnit = "Pack 412",
            checkoutDate = "2027-02-20",
            dueBackDate = "2027-03-01",
        )
        val vol = com.chadgeist.frontieractivities.model.SupportTeamMember(
            id = "tm-scale",
            name = "Mandy Diana Hinkel",
            focusTrack = com.chadgeist.frontieractivities.model.ActivityTrack.CUB_SCOUTS,
            roleTitle = "District Vice-Chair",
            serviceHours = 5,
        )
        var st = com.chadgeist.frontieractivities.model.ActivitiesHubState(
            selectedCycleYear = 2027,
            activities = listOf(act),
            frontierUnits = listOf(
                com.chadgeist.frontieractivities.model.DistrictUnitEntry("u-412", "Pack 412", "PACK"),
            ),
            gearTotes = listOf(tote),
            gearLoans = listOf(loan),
            teamMembers = listOf(vol),
        )

        // 1. Unit Express Gate-Pass QR scan checks in Pack 412 (Zero Youth PII)
        val passes = com.chadgeist.frontieractivities.util.V1810CommandSuite.buildUnitExpressGatePasses(st, act)
        assertEquals(1, passes.size)
        val gatePayload = com.chadgeist.frontieractivities.util.V1810CommandSuite.buildUnitGatePassQrPayload(
            activityId = act.id,
            unitLabel = "Pack 412",
            youthCount = 18,
            adultCount = 4,
            assignedSite = "Pit Table B",
        )
        val gateRes = com.chadgeist.frontieractivities.util.V1810CommandSuite.processScannedQrOrBarcode(
            state = st,
            rawScan = gatePayload,
            fallbackActivityId = act.id,
            nowEpochMs = 1_000_000L,
        )
        assertTrue(gateRes.recognized)
        assertEquals("GATE_PASS", gateRes.kind)
        st = gateRes.updatedState
        assertEquals(18, st.activities.first().checkedInYouth)
        assertEquals(
            com.chadgeist.frontieractivities.model.UnitParticipationStage.CHECKED_IN,
            st.activities.first().unitParticipation["u-412"],
        )

        // 2. 30-Up Avery 5160 Derby Car QR Tag generation & tech-inspection scan
        val tags = com.chadgeist.frontieractivities.util.V1810CommandSuite.buildAvery5160DerbyTagSpecs(st, startNumber = 101, totalTags = 30)
        assertEquals(30, tags.size)
        val carRes = com.chadgeist.frontieractivities.util.V1810CommandSuite.processScannedQrOrBarcode(
            state = st,
            rawScan = tags.first().qrPayload,
            nowEpochMs = 1_001_000L,
        )
        assertTrue(carRes.recognized)
        assertEquals("DERBY_CAR", carRes.kind)
        st = carRes.updatedState
        assertEquals(1, st.derbyAndCheckIn.derbyCars.count { it.passedInspection })

        // 3. v17.0 URL Tote QR sticker (?tote=tote-scale-1) & Gear Loan return QR
        val toteRes = com.chadgeist.frontieractivities.util.V1810CommandSuite.processScannedQrOrBarcode(
            state = st,
            rawScan = "https://frontier-activities-hub.cloud.run/?tote=tote-scale-1",
            fallbackActivityId = act.id,
            nowEpochMs = 1_002_000L,
        )
        assertTrue(toteRes.recognized)
        assertEquals("GEAR_TOTE", toteRes.kind)
        st = toteRes.updatedState
        assertEquals(1, st.vehicleLoadManifest.size)

        val loanQr = com.chadgeist.frontieractivities.util.V1810CommandSuite.buildGearLoanQrPayload(loan.id, loan.gearName)
        val loanRes = com.chadgeist.frontieractivities.util.V1810CommandSuite.processScannedQrOrBarcode(
            state = st,
            rawScan = loanQr,
            todayIso = "2027-03-07",
        )
        assertTrue(loanRes.recognized)
        st = loanRes.updatedState
        assertTrue(st.gearLoans.first().isReturned)

        // 4. Volunteer Shift QR Timeclock (Arrival -> Departure +3h service credit + JSON codec roundtrip)
        val volQr = com.chadgeist.frontieractivities.util.V1810CommandSuite.buildVolunteerTimeclockQrPayload(vol.id, vol.name, act.id)
        val clockInRes = com.chadgeist.frontieractivities.util.V1810CommandSuite.processScannedQrOrBarcode(
            state = st,
            rawScan = volQr,
            nowEpochMs = 10_000_000L,
        )
        assertTrue(clockInRes.recognized)
        st = clockInRes.updatedState
        assertEquals(1, st.volunteerTimeclock.count { it.isActive })

        val clockOutRes = com.chadgeist.frontieractivities.util.V1810CommandSuite.processScannedQrOrBarcode(
            state = st,
            rawScan = volQr,
            nowEpochMs = 10_000_000L + 3L * 3_600_000L,
        )
        st = clockOutRes.updatedState
        assertEquals(0, st.volunteerTimeclock.count { it.isActive })
        assertEquals(8, st.teamMembers.first().serviceHours) // 5 + 3h credited

        val encoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.encodeToJson(st)
        val decoded = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals(1, decoded.volunteerTimeclock.size)
        assertEquals(3, decoded.volunteerTimeclock.first().creditedHours)
    }

    @Test
    fun v1820BracketFishingMidwayCampfireAndConservationTest() {
        // 1. Double-Elimination Regatta / Space Derby Bracket Auto-Advance
        var spring = com.chadgeist.frontieractivities.util.CubSpringDerbyState(
            entries = listOf(
                com.chadgeist.frontieractivities.util.SpringCraftEntry("e1", "B-101", "Pack 412", "Wolf"),
                com.chadgeist.frontieractivities.util.SpringCraftEntry("e2", "B-102", "Pack 307", "Bear"),
                com.chadgeist.frontieractivities.util.SpringCraftEntry("e3", "B-103", "Pack 412", "Webelos"),
            ),
        )
        spring = com.chadgeist.frontieractivities.util.V700CommandSuite.generateNextDoubleEliminationRound(spring)
        val firstMatch = spring.matches.first { it.winnerCraft.isBlank() }
        spring = com.chadgeist.frontieractivities.util.V1820CommandSuite.recordAndAutoAdvanceSpringBracket(
            spring,
            firstMatch.matchNumber,
            firstMatch.craftA,
        )
        val podium = com.chadgeist.frontieractivities.util.V1820CommandSuite.computeSpringBracketPodium(spring)
        assertTrue(podium.activeMatches.isNotEmpty())

        // 2. Fishing Derby Catch-and-Release Leaderboards (0.25" precision, Zero Youth PII)
        val catches = listOf(
            com.chadgeist.frontieractivities.util.FishingCatchEntry("f1", "act1", "Pack 412", "A-11", "Largemouth Bass", 14.26, true),
            com.chadgeist.frontieractivities.util.FishingCatchEntry("f2", "act1", "Pack 307", "A-22", "Bluegill / Sunfish", 7.50, true),
            com.chadgeist.frontieractivities.util.FishingCatchEntry("f3", "act1", "Pack 307", "A-22", "Yellow Perch", 8.75, true),
        )
        val fishBoards = com.chadgeist.frontieractivities.util.V1820CommandSuite.computeFishingDerbyLeaderboards(catches)
        assertEquals(3, fishBoards.totalCatches)
        assertEquals(100, fishBoards.liveReleasePct)
        assertEquals("A-11", fishBoards.byLongestFish.first().anglerBibNumber)
        assertEquals("A-22", fishBoards.byMostCaught.first().anglerBibNumber)
        assertEquals(2, fishBoards.bySpeciesVariety.first().distinctSpeciesCount)

        // 3. Merit Badge / Adventure Midway Matrix + Campfire Reorder + Conservation Impact + Full JSON Roundtrip
        var classroom = com.chadgeist.frontieractivities.util.MidwayClassroomEntry(
            id = "mid-fa",
            track = com.chadgeist.frontieractivities.model.ActivityTrack.SCOUTS_BSA,
            badgeOrAdventureTitle = "First Aid Merit Badge",
            capacitySeats = 12,
        )
        classroom = com.chadgeist.frontieractivities.util.V1820CommandSuite.allocateMidwayUnitSeats(classroom, "Troop 358", 5)
        assertEquals(5, classroom.filledSeats)
        assertEquals(7, classroom.openSeats)

        var campfire = listOf(
            com.chadgeist.frontieractivities.util.CampfireProgramItem("cf1", orderIndex = 1, title = "Opening Flame"),
            com.chadgeist.frontieractivities.util.CampfireProgramItem("cf2", orderIndex = 2, unitLabel = "Troop 358", title = "Invisible Bench Skit"),
        )
        campfire = com.chadgeist.frontieractivities.util.V1820CommandSuite.moveCampfireProgramItem(campfire, "cf2", -1)
        assertEquals("cf2", campfire.first().id)

        val cons = listOf(
            com.chadgeist.frontieractivities.util.ConservationServiceEntry(
                id = "c1",
                projectTitle = "HMSR Trail Clearing",
                unitLabel = "Troop 358",
                trailFeetCleared = 450,
                trashLbsRemoved = 32.5,
                treesPlanted = 12,
                volunteerHours = 24,
            )
        )
        val impact = com.chadgeist.frontieractivities.util.V1820CommandSuite.computeConservationImpact(cons)
        assertEquals(450, impact.totalTrailFeet)
        assertEquals(24, impact.totalVolunteerHours)

        val fullState = com.chadgeist.frontieractivities.model.ActivitiesHubState(
            cubSpringDerby = spring,
            fishingCatches = catches,
            midwayClassrooms = listOf(classroom),
            campfireProgram = campfire,
            conservationLogs = cons,
        )
        val raw = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.encodeToJson(fullState)
        val dec = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.decodeFromJson(raw)
        assertEquals(3, dec.fishingCatches.size)
        assertEquals(14.25, dec.fishingCatches.first().lengthInches, 0.01)
        assertEquals(1, dec.midwayClassrooms.size)
        assertEquals(5, dec.midwayClassrooms.first().filledSeats)
        assertEquals(2, dec.campfireProgram.size)
        assertEquals(1, dec.conservationLogs.size)
    }

    @Test
    fun v1830DayCampWeekParityHydrationRationsAndNcapTest() {
        var week = com.chadgeist.frontieractivities.util.DayCampWeekPlanConfig(
            campTitle = "Frontier Twilight & Day Camp",
            activeDayCode = com.chadgeist.frontieractivities.util.CampWeekday.WED,
        )
        val wedPlan = week.planFor("WED").copy(
            dailyTheme = "Archery & Rocket Pioneers",
            denWalkerAssignments = listOf(
                com.chadgeist.frontieractivities.util.DenWalkerAssignment(
                    id = "dw-1",
                    denGroupLabel = "Den 1 (Wolves • Pack 412)",
                    walkerAdultName = "Mandy Diana Hinkel",
                    twoDeepPartnerName = "Elizabeth Jane Witters",
                    yptVerified = true,
                )
            ),
        )
        week = com.chadgeist.frontieractivities.util.V1830CommandSuite.upsertDayPlan(week, wedPlan)
        assertEquals("Archery & Rocket Pioneers", week.planFor("WED").dailyTheme)
        assertEquals(1, week.planFor("WED").denWalkerAssignments.size)

        // Daily Den Headcount Parity (Morning == Early Release + Afternoon Dismissal)
        val parityRows = listOf(
            com.chadgeist.frontieractivities.util.DailyDenParityRecord(
                id = "p1",
                dayCode = "WED",
                denOrPackLabel = "Den 1 • Pack 412",
                morningYouthCount = 14,
                morningAdultCount = 3,
                earlyReleaseYouthCount = 2,
                earlyReleaseLogNote = "1:45 PM Parent Sign-Out @ HQ",
                afternoonDismissedYouthCount = 12,
                afternoonAdultsPresent = 3,
                healthOfficerVerified = true,
            )
        )
        val parityEval = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateDailyDenParity(parityRows, "WED")
        assertTrue(parityEval.allAccountedFor)
        assertEquals(12, parityEval.totalExpectedAfternoonYouth)

        // NOAA Heat Index & GTSS Hydration Tier (88°F @ 50% RH = ~91°F HI -> AMBER_90F)
        val amberEval = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateHeatIndexHydrationTier(88, 50)
        assertTrue(amberEval.heatIndexF in 90..94)
        assertEquals(
            com.chadgeist.frontieractivities.util.HeatHydrationTier.AMBER_90F,
            amberEval.tier,
        )
        val redEval = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateHeatIndexHydrationTier(92, 65)
        assertEquals(
            com.chadgeist.frontieractivities.util.HeatHydrationTier.RED_95F,
            redEval.tier,
        )

        // 5-Day Supply Rationing Overburn Guardrail
        var bbItem = com.chadgeist.frontieractivities.util.DailySupplyRationItem(
            id = "rat-bb",
            itemName = "Copperhead BBs",
            category = com.chadgeist.frontieractivities.util.SupplyRationCategory.RANGE_AMMO,
            unitOfMeasure = "boxes",
            totalWeekStock = 50, // 10/day
        )
        bbItem = com.chadgeist.frontieractivities.util.V1830CommandSuite.recordDailyRationUsage(bbItem, "MON", 18)
        val evalRations = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateWeeklySupplyRations(listOf(bbItem), "MON")
        assertTrue(evalRations.first().isEarlyWeekOverburn)
        assertEquals(32, evalRations.first().remainingStock)
        assertEquals(8, evalRations.first().safeRemainingPerFutureDay) // 32 / 4 remaining days (Tue-Fri)

        // NCAP Short-Term Camp Readiness
        val ncapCfg = com.chadgeist.frontieractivities.util.NcapShortTermCampConfig(
            stcaLeadName = "Chad D. Geist",
            stcaCertNumber = "STCA-2027-HMC",
            campHealthOfficerName = "Volunteer EMT Lead",
            councilAuthorizationStatus = com.chadgeist.frontieractivities.util.NcapAuthStatus.COUNCIL_AUTHORIZED,
            checkedStandardIds = com.chadgeist.frontieractivities.util.V1830CommandSuite.NCAP_SHORT_TERM_STANDARDS.map { it.id },
        )
        val ncapEval = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateNcapReadiness(ncapCfg)
        assertTrue(ncapEval.isFullyReadyForCouncilSignOff)
        assertEquals(100, ncapEval.pctReady)

        // Full State JSON Round-Trip
        val fullState = com.chadgeist.frontieractivities.model.ActivitiesHubState(
            dayCampWeekPlan = week,
            dayCampParityLogs = parityRows,
            hydrationBellConfig = com.chadgeist.frontieractivities.util.HydrationBellConfig(
                observedTempF = 88,
                observedHumidityPct = 60,
                bellsLoggedToday = 3,
            ),
            campSupplyRations = listOf(bbItem),
            ncapReadiness = ncapCfg,
        )
        val raw = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.encodeToJson(fullState)
        val dec = com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec.decodeFromJson(raw)
        assertEquals("Archery & Rocket Pioneers", dec.dayCampWeekPlan.planFor("WED").dailyTheme)
        assertEquals(1, dec.dayCampParityLogs.size)
        assertEquals(3, dec.hydrationBellConfig.bellsLoggedToday)
        assertEquals(18, dec.campSupplyRations.first().consumedByDay["MON"])
        assertEquals(10, dec.ncapReadiness.checkedStandardIds.size)
    }

    @Test
    fun v1900Wave5MajorUpgradeAiCoPilotHqRoomOfflineTrailMapsOcrAndDressRehearsalRoundTrip() {
        val today = LocalDate.of(2027, 1, 15)
        val clean = ActivitiesSeedAndCodec.createCleanBaselineState()
        assertTrue(clean.aiCoPilotDrafts.isEmpty())
        assertTrue(clean.offlineTrailMap.waypoints.isEmpty())
        assertFalse(clean.hqCommandRoom.isLive)
        assertFalse(clean.liveCommandPill.isActive)

        // 1. Zero-PII AI Scrubber & Chair Co-Pilot + 100-Pt Rubric Generator
        val scrubbed = V1900CommandSuite.scrubTextForZeroPiiAi(
            "Contact parent@example.com or 610-555-1234 at 142 Oak Street for station notes",
        )
        assertFalse(scrubbed.contains("parent@example.com"))
        assertFalse(scrubbed.contains("610-555-1234"))
        assertTrue(scrubbed.contains("[REDACTED-EMAIL]"))
        assertTrue(scrubbed.contains("[REDACTED-PHONE]"))

        val act = DistrictActivity(
            id = "act-klondike-v19",
            title = "Frontier Winter Klondike",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "KLONDIKE",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-02-13",
            dateLockStatus = DateLockStatus.COUNCIL_LOCKED,
            venue = "Hawk Mountain Scout Reservation (HMSR)",
            feePerYouth = 16.0,
            fixedCostEstimate = 300.0,
            perScoutVariableCost = 6.0,
            expectedYouthForBudget = 60,
            promoStage = PromoStage.ANNOUNCED_AT_RT,
            safePreflightChecks = listOf("safe-supervision", "safe-assessment", "safe-equipment", "permit-coi", "permit-emt", "permit-radio"),
            runOfShow = listOf(
                RunOfShowBlock("r1", "8:00 AM", "Gate Open", "Gate"),
                RunOfShowBlock("r2", "9:00 AM", "Flags", "Chair"),
                RunOfShowBlock("r3", "9:30 AM", "Town Rotations", "Judges"),
            ),
        )
        val rubricComp = V1900CommandSuite.buildCoPilotRubricCompetition(act, "Yukon Ice Rescue")
        assertEquals(100, rubricComp.maxPossiblePoints)
        val aiDraft = V1900CommandSuite.generateChairCoPilotDraft(
            state = clean,
            activity = act,
            mode = AiCoPilotMode.STATION_RUBRIC,
            customFocus = "Yukon Ice Rescue",
            today = today,
        )
        assertTrue(aiDraft.outputMarkdown.contains("100 Points Total"))

        // 2. Real-Time Multi-Device HQ Command Room Conflict-Free Pulse Merge
        val roomCfg = HqCommandRoomConfig(
            roomCode = "HQ-TEST19",
            roomPin = "1927",
            isLive = true,
            myRole = HqRoomRole.GATE_CHECKIN,
            myDeviceLabel = "Gate Canopy Tablet",
        )
        var working = clean.copy(
            activities = listOf(act),
            aiCoPilotDrafts = listOf(aiDraft),
            customCompetitions = listOf(rubricComp),
            hqCommandRoom = roomCfg,
            liveCommandPill = LiveCommandPillConfig(
                isActive = true,
                headlineLabel = "Period 1/6 Active",
                countdownMinutes = 25,
                startedEpochMs = 1_700_000_000_000L,
            ),
        )
        val gatePulse = V1900CommandSuite.createHqPulse(
            config = roomCfg,
            pulseKind = "GATE_UNIT_CHECKIN",
            summary = "Troop 515 Checked In (14 Youth / 3 Adults)",
            payload = org.json.JSONObject().put("unitLabel", "Troop 515").put("youthCount", 14).put("adultCount", 3),
            nowEpochMs = 1_700_000_010_000L,
        )
        working = V1900CommandSuite.applyHqRoomPulseToState(working, gatePulse)
        assertEquals(1, working.derbyAndCheckIn.unitCheckIns.size)
        assertEquals(14, working.activities.first().checkedInYouth)

        val pitPulse = V1900CommandSuite.createHqPulse(
            config = roomCfg.copy(myRole = HqRoomRole.DERBY_SCALE_5OZ),
            pulseKind = "PIT_REPAIR_QUEUE",
            summary = "Car #208 -> Pit Repair (5.14 oz)",
            payload = org.json.JSONObject().put("carNumber", "208").put("unitLabel", "Pack 412").put("weightOz", 5.14),
            nowEpochMs = 1_700_000_020_000L,
        )
        working = V1900CommandSuite.applyHqRoomPulseToState(working, pitPulse)
        assertEquals(1, working.derbyPitQueue.size)
        assertEquals("208", working.derbyPitQueue.first().carNumber)

        // 3. Offline GeoJSON / GPX Camp & Trail Map + 11.5°W Magnetic Compass Bearing
        val hmsrPack = V1900CommandSuite.buildHmsrPresetTrailPack()
        assertEquals(7, hmsrPack.waypoints.size)
        assertEquals(1, hmsrPack.trails.size)
        val geoJsonStr = V1900CommandSuite.exportTrailMapToGeoJson(hmsrPack)
        val reParsedGeo = V1900CommandSuite.parseGeoJsonTrailMap(geoJsonStr)
        assertEquals(7, reParsedGeo.waypoints.size)
        assertEquals(1, reParsedGeo.trails.size)
        val gpxStr = V1900CommandSuite.exportTrailMapToGpx(hmsrPack)
        val reParsedGpx = V1900CommandSuite.parseGpxTrailMap(gpxStr)
        assertEquals(7, reParsedGpx.waypoints.size)
        assertEquals(1, reParsedGpx.trails.size)

        val brg = V1900CommandSuite.computeGeodesicBearingAndDistance(
            40.6350, -76.0280, 40.6386, -76.0315, -11.5,
        )
        assertTrue(brg.distanceYards in 450..620)
        assertTrue(brg.magneticBearingDeg in 0..359)
        working = working.copy(offlineTrailMap = hmsrPack)

        // 4. Smart Document & Vendor Invoice OCR Table Importer
        val invoiceSample = """
            Crown Trophy Reading PA
            Invoice Date: 2027-01-20
            150 x Embroidered Klondike Patches 285.00
            3 x Patrol Champion Ribbons 45.00
            Total 330.00
            - Submit final patch count to Victoria ext. 1210
            - Confirm camp gate key with Cole ext. 1218
        """.trimIndent()
        val parsedDoc = V1900CommandSuite.parseSmartDocumentOcrTable(invoiceSample, today)
        assertEquals(2, parsedDoc.lineItems.size)
        assertEquals(330.0, parsedDoc.detectedTotal, 0.01)
        assertEquals("2027-01-20", parsedDoc.invoiceDate)
        assertEquals(2, parsedDoc.extractedChecklistTasks.size)
        val (afterImport, _) = V1900CommandSuite.importSmartDocIntoState(working, parsedDoc, act.id)
        working = afterImport
        assertEquals(2, working.expenseLedger.size)
        assertEquals(2, working.activities.first().checklist.size)

        // 5. 48-Hour 25-Point Dress Rehearsal Simulator
        val teamReady = listOf(
            SupportTeamMember("tm1", "Chad Geist", ActivityTrack.SCOUTS_BSA, act.id, "Chair", stage = TeamMemberStage.APPOINTED, yptExpirationDate = "2028-05-01"),
            SupportTeamMember("tm2", "Sarah EMT", ActivityTrack.SCOUTS_BSA, act.id, "Event EMT", stage = TeamMemberStage.CONFIRMED, credentialTags = listOf("EMT"), yptExpirationDate = "2028-05-01"),
        )
        working = working.copy(
            teamMembers = teamReady,
            gearTotes = listOf(EventGearTote("t1", "HQ Tote", "HQ", GearToteStatus.STAGED)),
        )
        val rehearsal = V1900CommandSuite.runDressRehearsalSimulator(working, working.activities.first(), today)
        assertEquals(25, rehearsal.totalChecks)
        assertEquals(0, rehearsal.holdCount)
        assertEquals("GO", rehearsal.verdict)

        // 6. Pixel Watch 4 v19Command Snapshot & Wrist Wayfinder / HQ Pulse Commands + Codec Round-Trip
        val watchJson = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.buildWatchSnapshotJson(working, today)
        val watchObj = org.json.JSONObject(watchJson)
        val v19Watch = watchObj.getJSONObject("v19Command")
        assertEquals("HQ-TEST19", v19Watch.getString("hqRoomCode"))
        assertTrue(v19Watch.getInt("wayfinderYards") > 0)
        assertEquals("GO", v19Watch.getString("dressRehearsalVerdict"))

        val cycledOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            working,
            """{"action":"CYCLE_WAYFINDER_TARGET"}""",
        )
        assertTrue(cycledOut.stateChanged)
        assertNotEquals(
            working.offlineTrailMap.activeTargetWaypointId,
            cycledOut.updatedState.offlineTrailMap.activeTargetWaypointId,
        )

        val encoded = ActivitiesSeedAndCodec.encodeToJson(cycledOut.updatedState)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals(1, decoded.aiCoPilotDrafts.size)
        assertEquals("HQ-TEST19", decoded.hqCommandRoom.roomCode)
        assertEquals(7, decoded.offlineTrailMap.waypoints.size)
        assertTrue(decoded.liveCommandPill.isActive)
    }

    @Test
    fun v1940Waves6To9TimerBallotSynergyFiscalAndAccessibilityWorkCleanly() {
        val today = LocalDate.of(2027, 1, 20)
        val seed = ActivitiesSeedAndCodec.createCleanBaselineState()
        val act = DistrictActivity(
            id = "act-v1940",
            title = "2027 Frontier Spring Pinewood & Camporee",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "PINEWOOD_DERBY",
            cycleYear = 2027,
            seasonLabel = "Spring",
            targetDate = "2027-04-17",
            venue = "Hawk Mountain Scout Reservation",
            dateLockStatus = DateLockStatus.COUNCIL_LOCKED,
            feePerYouth = 15.0,
            fixedCostEstimate = 350.0,
            perScoutVariableCost = 7.5,
            expectedYouthForBudget = 100,
            budgetIncome = 1440.0,
            budgetExpenses = 1150.0,
            checkedInYouth = 96,
            checkedInAdults = 24,
        )
        val cars = listOf(
            DerbyCarEntry("c1", "101", "Pack 112", passedInspection = true),
            DerbyCarEntry("c2", "102", "Pack 215", passedInspection = true),
            DerbyCarEntry("c3", "103", "Pack 318", passedInspection = true),
            DerbyCarEntry("c4", "104", "Pack 402", passedInspection = true),
        )
        var working = seed.copy(
            selectedCycleYear = 2027,
            activities = listOf(act),
            derbyAndCheckIn = seed.derbyAndCheckIn.copy(
                derbyCars = cars,
                perfectNHeats = V400CommandSuite.generatePerfectNHeats(cars, laneCount = 4),
            ),
        )

        // Wave 6: Electronic Pinewood Track Timer Bridge, Lane-Bias Diagnostics & Zero-PII People's Choice Ballot
        val timerFrame = V1940CommandSuite.parseElectronicTrackTimerFrame(
            "L1=3.012s L2=3.028s L3=3.055s L4=3.140s",
            trackLengthFt = 42,
            scaleFactor = 25,
        )
        assertEquals(4, timerFrame.lanes.size)
        assertEquals(1, timerFrame.lanes.first { it.laneNumber == 1 }.finishPlace)
        assertEquals(4, timerFrame.lanes.first { it.laneNumber == 4 }.finishPlace)
        assertTrue(timerFrame.lanes.first { it.laneNumber == 1 }.scaleMph > 200.0)

        working = V1940CommandSuite.ingestTimerFrameIntoState(working, "1=3.010 2=3.020 3=3.030 4=3.160").first
        working = V1940CommandSuite.ingestTimerFrameIntoState(working, "1=3.015 2=3.025 3=3.035 4=3.175").first
        working = V1940CommandSuite.ingestTimerFrameIntoState(working, "1=3.012 2=3.022 3=3.032 4=3.168").first
        val laneDiag = V1940CommandSuite.computeTrackLaneBiasDiagnostics(working.derbyAndCheckIn.perfectNHeats)
        assertTrue(laneDiag.flaggedSlowLanesCount > 0)
        assertEquals("SLOW_RAIL", laneDiag.laneRows.first { it.laneNumber == 4 }.status)

        // Spectator ballot deduplicates per voterToken + category (Zero Youth PII: Car # only)
        var votes = working.trackTimerAndBallot.localBallotVotes
        votes = V1940CommandSuite.recordDerbyBallotVote(votes, "dev-alpha", "CRAFTSMANSHIP", "101")
        votes = V1940CommandSuite.recordDerbyBallotVote(votes, "dev-alpha", "CRAFTSMANSHIP", "103") // replaces dev-alpha vote
        votes = V1940CommandSuite.recordDerbyBallotVote(votes, "dev-beta", "CRAFTSMANSHIP", "103")
        votes = V1940CommandSuite.recordDerbyBallotVote(votes, "dev-alpha", "SCOUT_SPIRIT", "102")
        working = working.copy(trackTimerAndBallot = working.trackTimerAndBallot.copy(localBallotVotes = votes))
        val ballotReport = V1940CommandSuite.tallySpectatorDerbyBallots(working.trackTimerAndBallot.localBallotVotes)
        assertEquals(3, ballotReport.totalVotes)
        assertEquals("103", ballotReport.craftsmanship.first().carNumber)
        assertEquals(2, ballotReport.craftsmanship.first().votes)
        val awardsDeck = V1940CommandSuite.buildClosingAwardsDeckAndEmceeScript(working)
        assertTrue(awardsDeck.scriptText.contains("Car #103"))
        assertEquals(4, awardsDeck.slides.size)

        // Wave 7: Cross-Committee District Synergy & OA Chapter Youth Staff 2-Deep Ratio Planner (Zero Youth PII)
        val oaNonCompliant = V1940CommandSuite.evaluateOaYouthStaffTwoDeep(
            listOf(
                OaYouthStaffBlock(
                    id = "oa-gap",
                    stationOrCeremonyRole = "Campfire Call-Out Crew",
                    aggregateYouthArrowmenCount = 6,
                    adultAdviserPrimary = "Rudolph Clay Mayrhofer",
                    adultAdviserPartner = "",
                ),
            ),
        )
        assertFalse(oaNonCompliant.allCompliant)

        val oaCompliantBlocks = listOf(
            OaYouthStaffBlock(
                id = "oa-ok",
                stationOrCeremonyRole = "Klondike Yukon Town Mayors",
                aggregateYouthArrowmenCount = 6,
                adultAdviserPrimary = "Rudolph Clay Mayrhofer",
                adultAdviserPartner = "Chad Geist",
                yptVerified = true,
            ),
        )
        val oaCompliant = V1940CommandSuite.evaluateOaYouthStaffTwoDeep(oaCompliantBlocks)
        assertTrue(oaCompliant.allCompliant)
        assertEquals(6, oaCompliant.totalOaYouth)
        working = working.copy(
            crossCommitteeSynergy = working.crossCommitteeSynergy.copy(
                oaYouthStaffBlocks = oaCompliantBlocks,
                leaderTrainingBlocks = listOf(
                    LeaderTrainingBlock("tr-1", "IOLS", "2027-04-17", "HMSR Pavilion"),
                ),
                bringABuddyLogs = listOf(
                    BringABuddyLogEntry("bb-1", "Pack 112", 5, 5, 3),
                ),
                crossChairActions = listOf(
                    CrossChairActionEntry("cc-1", "CAMPING_OA", "Reserve HMSR Winter Cabins", "2027-02-15", false),
                ),
            ),
        )

        // Wave 8: Multi-Year Inflation Forecaster, 3-Tier Pricing & Duplicate / PA 6% Sales-Tax Auditor
        val forecast = V1940CommandSuite.forecastMultiYearEventCosts(
            baseYearCostUsd = 1000.0,
            startYear = 2027,
            endYear = 2031,
            annualInflationPct = 4.0,
            expectedYouth = 100,
        )
        assertEquals(5, forecast.size)
        assertTrue(forecast.last().projectedTotalCost > forecast.first().projectedTotalCost)

        val tierSim = V1940CommandSuite.simulateThreeTierRegistrationPricing(
            ThreeTierPricingModel(
                fixedCost = 350.0,
                variablePerScout = 8.0,
                expectedYouth = 100,
                earlyFee = 13.0,
                regularFee = 16.0,
                walkInFee = 20.0,
                earlyPct = 50,
                regularPct = 35,
                walkInPct = 15,
            ),
        )
        assertTrue(tierSim.isZeroDeficit)
        assertTrue(tierSim.netMargin >= 0.0)

        working = working.copy(
            expenseLedger = listOf(
                ExpenseLedgerItem(
                    id = "e1",
                    activityId = act.id,
                    date = "2027-04-01",
                    category = "Patches/Awards",
                    description = "Patches + 6% Tax paid by mistake",
                    payee = "Crown Trophy",
                    amount = 254.40,
                    receiptRef = "INV-77",
                ),
                ExpenseLedgerItem(
                    id = "e2",
                    activityId = act.id,
                    date = "2027-04-01",
                    category = "Patches/Awards",
                    description = "Duplicate scan",
                    payee = "Crown Trophy",
                    amount = 254.40,
                    receiptRef = "INV-77",
                ),
            ),
            fiscalForecastAndVault = working.fiscalForecastAndVault.copy(
                campershipWaivers = listOf(
                    CampershipWaiverEntry("cw-1", "Pack 112", 2, 15.0, "Council Campership (ext. 1216)"),
                ),
            ),
        )
        val receiptAudit = V1940CommandSuite.auditReceiptsForDuplicatesAndPaTax(working.expenseLedger)
        assertFalse(receiptAudit.isClean)
        assertEquals(1, receiptAudit.duplicateAlerts.size)
        assertEquals(1, receiptAudit.paSalesTaxAlerts.size)

        // Wave 9: Camp-Truck Audio Briefing, Adaptive Zones, PA Soundboard, Watch 4 Tactile & 14pt Print Mode
        working = working.copy(
            accessibilityAndCockpit = working.accessibilityAndCockpit.copy(
                largePrintPdfEnabled = true,
                lastTactileSignatureCode = "MEDICAL_CH3",
                lastTactileFiredEpochMs = 1777000123L,
                adaptiveZones = listOf(
                    AdaptiveAccessibilityZone("az-1", "HMSR Quiet Cabin", true, true, "Ear defenders stocked"),
                ),
            ),
        )
        val truckBrief = V1940CommandSuite.buildCampTruckCockpitBriefing(working, today)
        assertTrue(truckBrief.contains("Camp-Truck Staging Brief"))

        // Watch Snapshot + Wrist PA Soundboard & Tactile Commands
        val watchSnapJson = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.buildWatchSnapshotJson(working, today)
        val watchV19 = org.json.JSONObject(watchSnapJson).getJSONObject("v19Command")
        assertTrue(watchV19.getBoolean("laneBiasNeedsAttention"))
        assertTrue(watchV19.getBoolean("largePrint14pt"))
        assertEquals("MEDICAL_CH3", watchV19.getString("tactileSignatureCode"))
        assertTrue(watchV19.getString("ballotSummary").contains("Car #103"))

        val paOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            working,
            """{"action":"SPEAK_PA","paKind":"SCALE_CLOSING_15M"}""",
        )
        assertTrue(paOut.paAnnouncementToSpeak.orEmpty().contains("five-point-zero-zero ounce"))

        val tactileOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            working,
            """{"action":"TRIGGER_WRIST_TACTILE_SIGNATURE","signatureCode":"SCORE_SUBMITTED"}""",
            nowEpochMs = 1777000999L,
        )
        assertTrue(tactileOut.stateChanged)
        assertEquals("SCORE_SUBMITTED", tactileOut.updatedState.accessibilityAndCockpit.lastTactileSignatureCode)
        assertEquals(1777000999L, tactileOut.updatedState.accessibilityAndCockpit.lastTactileFiredEpochMs)

        // Full JSON Codec + CloudSync Merge Round-Trip
        val encoded = ActivitiesSeedAndCodec.encodeToJson(tactileOut.updatedState)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals(3, decoded.trackTimerAndBallot.localBallotVotes.size)
        assertEquals(1, decoded.crossCommitteeSynergy.oaYouthStaffBlocks.size)
        assertEquals(1, decoded.fiscalForecastAndVault.campershipWaivers.size)
        assertTrue(decoded.accessibilityAndCockpit.largePrintPdfEnabled)
        assertEquals("SCORE_SUBMITTED", decoded.accessibilityAndCockpit.lastTactileSignatureCode)
        assertEquals(1777000999L, decoded.accessibilityAndCockpit.lastTactileFiredEpochMs)

        val merged = com.chadgeist.frontieractivities.network.CloudSyncManager.mergeWorkspaces(
            seed,
            decoded.copy(updatedAtEpochMs = seed.updatedAtEpochMs + 1000L),
        )
        assertEquals(3, merged.trackTimerAndBallot.localBallotVotes.size)
        assertEquals(1, merged.crossCommitteeSynergy.leaderTrainingBlocks.size)
        assertEquals(1, merged.fiscalForecastAndVault.campershipWaivers.size)
        assertEquals(1, merged.accessibilityAndCockpit.adaptiveZones.size)
    }

    @Test
    fun v2000Wave10MajorFlagshipFederationPortalRolloverCapsuleAndWatchAutonomousWorkCleanly() {
        val seed = ActivitiesSeedAndCodec.createCleanBaselineState()
        val today = LocalDate.of(2027, 2, 1)

        // 1. Multi-District Federation Cost Split & Council Cup Scoreboard
        val fedCfg = com.chadgeist.frontieractivities.util.CouncilFederationHubConfig(
            jointEventTitle = "2027 Hawk Mountain Council Joint Fall Camporee",
            jointTargetDate = "2027-10-16",
            jointVenue = "Hawk Mountain Scout Reservation (HMSR)",
            frontierExpectedYouth = 100,
            blackRockExpectedYouth = 80,
            councilAtLargeYouth = 20,
            sharedBudgetUsd = 2000.0,
            frontierCupPoints = 30,
            blackRockCupPoints = 20,
            subCampAssignments = listOf(
                com.chadgeist.frontieractivities.util.FederationSubCampAssignment(
                    id = "sc-1",
                    subCampName = "North Ridge Sub-Camp",
                    hostDistrict = "Frontier District",
                    leadOwner = "Chad D. Geist",
                ),
                com.chadgeist.frontieractivities.util.FederationSubCampAssignment(
                    id = "sc-2",
                    subCampName = "Rifle & Archery Valley",
                    hostDistrict = "Black Rock District",
                    leadOwner = "David McKeown (ext. 1217)",
                ),
            ),
            portalSlug = "hmc-joint-camporee",
            portalPublished = true,
            warRoomDualPaneEnabled = true,
            watchWeekendAutonomousLocked = false,
        )
        val split = com.chadgeist.frontieractivities.util.V2000CommandSuite.computeFederationJointSplit(fedCfg)
        assertEquals(200, split.totalYouth)
        assertEquals(10.0, split.perYouthCostUsd, 0.01)
        assertEquals(1000.0, split.frontierShareUsd, 0.01)
        assertEquals(800.0, split.blackRockShareUsd, 0.01)
        assertEquals(200.0, split.councilShareUsd, 0.01)
        assertTrue(split.cupLeaderBadge.contains("Frontier Leads"))

        // 2. Zero-PII Public Event Micro-Site Payload Scrubbing
        val derby2027 = DistrictActivity(
            id = "act-derby-2027",
            title = "2027 Frontier District Pinewood Derby",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "PINEWOOD_DERBY",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-02-13", // 2nd Saturday of Feb 2027
            venue = "Schuylkill Valley Middle School Gym",
            dateLockStatus = DateLockStatus.COUNCIL_LOCKED,
            feePerYouth = 12.0,
            checkedInUnits = 8,
            checkedInYouth = 75,
            checkedInAdults = 24,
            budgetIncome = 960.0,
            budgetExpenses = 710.0,
            unitParticipation = mapOf("u-pack-101" to UnitParticipationStage.CHECKED_IN),
            packingListNotes = "Official 5.00 oz Pinewood car\nContact chad@example.com or 610-555-0199",
            aarFix = "Order extra graphite towel station; Open pit scale 30m earlier",
            runOfShow = listOf(
                RunOfShowBlock("ros-1", "8:30 AM", "5.00 oz Scale Inspection", "Pit Lead", done = true),
            ),
        )
        var working = seed.copy(
            selectedCycleYear = 2027,
            frontierUnits = listOf(DistrictUnitEntry("u-pack-101", "Pack 101", "PACK")),
            activities = listOf(derby2027),
            councilFederation = fedCfg.copy(portalLinkedActivityId = derby2027.id),
            volunteerTimeclock = listOf(
                com.chadgeist.frontieractivities.util.VolunteerTimeclockSession(
                    id = "vt-1",
                    memberId = "m-1",
                    memberName = "Chad D. Geist",
                    roleTitle = "Derby Chair",
                    clockInEpochMs = 1_770_000_000_000L,
                    clockOutEpochMs = 1_770_028_800_000L,
                    creditedHours = 8,
                ),
            ),
            conservationLogs = listOf(
                com.chadgeist.frontieractivities.util.ConservationServiceEntry(
                    id = "cs-1",
                    unitLabel = "Troop 415",
                    projectTitle = "HMSR Trail Clearing",
                    volunteerHours = 24,
                    trashLbsRemoved = 42.5,
                    trailFeetCleared = 600,
                ),
            ),
        )
        val portalPayload = com.chadgeist.frontieractivities.util.V2000CommandSuite
            .buildPublicEventPortalPayloadJson(working, derby2027.id, "Frontier Derby 2027!", true)
        assertEquals("frontier-derby-2027", portalPayload.getString("slug"))
        assertFalse(portalPayload.toString().contains("chad@example.com"))
        assertFalse(portalPayload.toString().contains("610-555-0199"))

        // 3. Executive Year-in-Review Boardroom Report Math
        val execRep = com.chadgeist.frontieractivities.util.V2000CommandSuite.computeExecutiveYearInReview(working, 2027)
        assertEquals(1, execRep.eventCount)
        assertEquals(1, execRep.lockedCount)
        assertEquals(75, execRep.totalYouth)
        assertEquals(24, execRep.totalAdults)
        assertEquals(1, execRep.activeUnitsReached)
        assertEquals(250.0, execRep.netSurplus, 0.01)
        assertTrue(execRep.isZeroDeficit)
        assertEquals(32, execRep.totalVolunteerHours)
        assertEquals(600, execRep.trailFeetCleared)

        // 4. 1-Click "Roll Forward Full Year" (2027 -> 2028 Matching Nth Weekday + AAR Fix Promotion)
        // 2027-02-13 is the 2nd Saturday of Feb 2027 -> 2nd Saturday of Feb 2028 is 2028-02-12!
        assertEquals(
            "2028-02-12",
            com.chadgeist.frontieractivities.util.V2000CommandSuite
                .shiftIsoDateToMatchingNthWeekdayInYear("2027-02-13", 2028),
        )
        val rollOut = com.chadgeist.frontieractivities.util.V2000CommandSuite
            .rollForwardFullYearProgram(working, fromYear = 2027, toYear = 2028)
        assertEquals(1, rollOut.createdCount)
        assertEquals(2, rollOut.aarTasksFoldedCount)
        working = rollOut.updatedState
        assertEquals(2028, working.selectedCycleYear)
        val rolled2028 = working.activities.first { it.cycleYear == 2028 }
        assertEquals("2028 Frontier District Pinewood Derby", rolled2028.title)
        assertEquals("2028-02-12", rolled2028.targetDate)
        assertEquals(0, rolled2028.checkedInYouth)
        assertEquals(0.0, rolled2028.budgetIncome, 0.001)
        assertTrue(rolled2028.checklist.any { it.title.contains("[From 2027 AAR] Order extra graphite towel station") })
        assertEquals(1, working.rollingCheckpoints.size) // Auto pre-rollover checkpoint recorded!

        // 5. SHA-256 Verified .fahcapsule Export, Tamper Rejection & 10-Point Rolling Checkpoints
        val capsuleJson = com.chadgeist.frontieractivities.util.V2000CommandSuite
            .createSha256FahCapsule(working, "Wave 10 Flagship Vault")
        val verifiedOk = com.chadgeist.frontieractivities.util.V2000CommandSuite
            .verifyAndUnpackSha256FahCapsule(capsuleJson)
        assertTrue(verifiedOk.ok)
        assertEquals(2, verifiedOk.restoredState!!.activities.size)

        val tamperedJson = capsuleJson.replace("Pinewood Derby", "Tampered Derby")
        val verifiedBad = com.chadgeist.frontieractivities.util.V2000CommandSuite
            .verifyAndUnpackSha256FahCapsule(tamperedJson)
        assertFalse(verifiedBad.ok)
        assertTrue(verifiedBad.errorMessage.contains("SHA-256"))

        // Verify 10-checkpoint ring buffer cap & checkpoint restore
        var ringState = working
        repeat(12) { idx ->
            ringState = ringState.copy(
                rollingCheckpoints = com.chadgeist.frontieractivities.util.V2000CommandSuite
                    .recordRollingCheckpoint(ringState, "Checkpoint #$idx"),
            )
        }
        assertEquals(10, ringState.rollingCheckpoints.size)
        val newestCkptId = ringState.rollingCheckpoints.first().id
        val ckptRestore = com.chadgeist.frontieractivities.util.V2000CommandSuite
            .restoreRollingCheckpoint(ringState, newestCkptId)
        assertTrue(ckptRestore.ok)

        // 6. Pixel Watch 4 v20Autonomous Snapshot + Wrist Autonomous Lock & Checkpoint Commands
        val lockOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            ringState,
            """{"action":"TOGGLE_WATCH_WEEKEND_AUTONOMOUS","locked":true}""",
        )
        assertTrue(lockOut.stateChanged)
        assertTrue(lockOut.updatedState.councilFederation.watchWeekendAutonomousLocked)

        val wristCkptOut = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            lockOut.updatedState,
            """{"action":"SAVE_WRIST_CHECKPOINT","label":"HMSR Ridge Wrist Save"}""",
        )
        assertTrue(wristCkptOut.stateChanged)
        assertEquals("HMSR Ridge Wrist Save", wristCkptOut.updatedState.rollingCheckpoints.first().label)

        val watchJson = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
            .buildWatchSnapshotJson(wristCkptOut.updatedState, today)
        val watchV20 = org.json.JSONObject(watchJson).getJSONObject("v20Autonomous")
        assertTrue(watchV20.getBoolean("autonomousLocked"))
        assertTrue(watchV20.getBoolean("warRoomEnabled"))
        assertEquals("hmc-joint-camporee", watchV20.getString("portalSlug"))
        assertEquals(10, watchV20.getInt("checkpointCount"))

        // 7. Full JSON Codec & CloudSync Merge Round-Trip
        val encoded = ActivitiesSeedAndCodec.encodeToJson(wristCkptOut.updatedState)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertEquals("2027 Hawk Mountain Council Joint Fall Camporee", decoded.councilFederation.jointEventTitle)
        assertEquals(2, decoded.councilFederation.subCampAssignments.size)
        assertTrue(decoded.councilFederation.watchWeekendAutonomousLocked)
        assertEquals(10, decoded.rollingCheckpoints.size)

        val cloudMerged = com.chadgeist.frontieractivities.network.CloudSyncManager.mergeWorkspaces(
            seed,
            decoded.copy(updatedAtEpochMs = seed.updatedAtEpochMs + 5000L),
        )
        assertEquals(2, cloudMerged.councilFederation.subCampAssignments.size)
        assertEquals(10, cloudMerged.rollingCheckpoints.size)
    }

    @Test
    fun v2110CleanPhotosAndRataRangeCommandSuite() {
        val seed = ActivitiesSeedAndCodec.createCleanBaselineState()

        // 1. Clean Seasonal & Event Cover Photography inference
        val klondikeAct = DistrictActivity(
            id = "kl-2027",
            title = "Frontier Winter Klondike Derby",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "KLONDIKE",
            cycleYear = 2027,
            seasonLabel = "Winter",
            targetDate = "2027-01-23",
            coverPhotoKey = "AUTO",
        )
        assertEquals(
            "klondike_sled",
            com.chadgeist.frontieractivities.util.CleanCoverPhotoCatalog.inferPresetKeyForActivity(klondikeAct),
        )

        // 2. RATA GTSS Ratio & Age-Restriction Verifier
        val restrictedCubShotgun = com.chadgeist.frontieractivities.util.RataRangeCommandConfig(
            activeDiscipline = com.chadgeist.frontieractivities.util.RataDiscipline.SHOTGUN,
            activeTrackContext = ActivityTrack.CUB_SCOUTS,
            activeFiringBenches = 2,
            certifiedRsoOrRangemasters = 1,
            certifiedInstructorsOrCoaches = 2,
        )
        val restrictedEval = com.chadgeist.frontieractivities.util.V2110CommandSuite.evaluateRataRatio(restrictedCubShotgun)
        assertFalse(restrictedEval.isCompliant)
        assertEquals("Cub Track Restricted", restrictedEval.badge)

        val validBsaShotgun = restrictedCubShotgun.copy(
            activeTrackContext = ActivityTrack.SCOUTS_BSA,
            activeFiringBenches = 2,
            certifiedRsoOrRangemasters = 1,
            certifiedInstructorsOrCoaches = 2,
            relays = listOf(
                com.chadgeist.frontieractivities.util.RataRelaySlot("r1", 1, "9:00 AM", "Troop 358", "Pads 1–2", 2, "ON_LINE"),
                com.chadgeist.frontieractivities.util.RataRelaySlot("r2", 2, "9:20 AM", "Troop 585", "Pads 1–2", 2, "STAGED"),
            ),
            armorerLots = listOf(
                com.chadgeist.frontieractivities.util.RataArmorerLotEntry("l1", "20ga Target Loads", "WIN-27", 100, 25, 75, true),
            ),
            postalScores = listOf(
                com.chadgeist.frontieractivities.util.RataPostalQualifierScore("p1", "SHOTGUN", "Troop 358", "R-102", 44, 1),
                com.chadgeist.frontieractivities.util.RataPostalQualifierScore("p2", "SHOTGUN", "Troop 585", "R-109", 47, 3),
            ),
        )
        val validEval = com.chadgeist.frontieractivities.util.V2110CommandSuite.evaluateRataRatio(validBsaShotgun)
        assertTrue(validEval.isCompliant)
        assertEquals(0, validBsaShotgun.armorerLots.first().varianceQty)

        val ranked = com.chadgeist.frontieractivities.util.V2110CommandSuite.rankPostalScores(validBsaShotgun.postalScores)
        assertEquals("R-109", ranked.first().shooterBib)

        // 3. Pixel Watch 4 Ceasefire Hold & Relay Advance Commands + Full JSON Round-Trip
        val withRata = seed.copy(
            activities = listOf(klondikeAct.copy(coverPhotoKey = "hmsr_camp")),
            showCleanEventPhotos = false,
            rataRangeCommand = validBsaShotgun,
        )
        val holdCmd = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            withRata,
            """{"action":"TRIGGER_RATA_CEASEFIRE_HOLD","hold":true}""",
        )
        assertTrue(holdCmd.stateChanged)
        assertEquals("CEASEFIRE_HOLD", holdCmd.updatedState.rataRangeCommand.lineStatus)

        val nextRelCmd = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.applyWatchCommandToState(
            holdCmd.updatedState,
            """{"action":"ADVANCE_RATA_RELAY"}""",
        )
        assertEquals(2, nextRelCmd.updatedState.rataRangeCommand.activeRelayNumber)
        assertEquals("ON_LINE", nextRelCmd.updatedState.rataRangeCommand.relays.first { it.relayNumber == 2 }.status)

        val encoded = ActivitiesSeedAndCodec.encodeToJson(nextRelCmd.updatedState)
        val decoded = ActivitiesSeedAndCodec.decodeFromJson(encoded)
        assertFalse(decoded.showCleanEventPhotos)
        assertEquals("hmsr_camp", decoded.activities.first().coverPhotoKey)
        assertEquals(2, decoded.rataRangeCommand.relays.size)
        assertEquals(1, decoded.rataRangeCommand.armorerLots.size)
        assertEquals(2, decoded.rataRangeCommand.postalScores.size)
    }
}



