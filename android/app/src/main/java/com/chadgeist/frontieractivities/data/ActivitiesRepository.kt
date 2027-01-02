package com.chadgeist.frontieractivities.data

import android.content.Context
import com.chadgeist.frontieractivities.model.*
import org.json.JSONArray
import org.json.JSONObject

object ActivitiesSeedAndCodec {

    fun defaultFrontierUnits(): List<DistrictUnitEntry> = listOf(
        DistrictUnitEntry("pack-307", "Pack 307", "PACK"),
        DistrictUnitEntry("pack-333", "Pack 333", "PACK"),
        DistrictUnitEntry("pack-358", "Pack 358", "PACK"),
        DistrictUnitEntry("pack-585", "Pack 585", "PACK"),
        DistrictUnitEntry("troop-358", "Troop 358", "TROOP"),
        DistrictUnitEntry("troop-585", "Troop 585", "TROOP"),
        DistrictUnitEntry("troop-377", "Troop 377", "TROOP"),
    )

    fun defaultGearTotes(): List<EventGearTote> = listOf(
        EventGearTote("tote-track", "District Pinewood Derby Track & Electronic Timer", "Pinewood Derby"),
        EventGearTote("tote-scale", "Calibrated 5.00 oz Digital Scale & Official Size Box", "Pinewood Derby"),
        EventGearTote("tote-fa-1", "First Aid Meet Scenario Packets, Splints & Moulage Totes", "First Aid Meet"),
        EventGearTote("tote-hq", "Frontier HQ Registration Canopy, Tablecloth & Banner", "All Events"),
        EventGearTote("tote-radios", "FRS/GMRS Walkie-Talkie 6-Pack & Chargers", "Safety & Comms"),
        EventGearTote("tote-awards", "Blank Ribbons, Clipboards & Patch Distribution Box", "Awards"),
    )

    fun buildActivitiesForYear(year: Int): List<DistrictActivity> = listOf(
        DistrictActivity(
            id = "cub-fall-$year",
            title = "Cub Scout Fall Event",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "CUB_FALL",
            cycleYear = year,
            seasonLabel = "Fall",
            dateLockStatus = DateLockStatus.NEEDS_DATE,
            checklist = listOf(
                ChecklistTask("cf-1-$year", "Select date ≥18 months ahead via Council Activities Committee"),
                ChecklistTask("cf-2-$year", "Confirm outdoor site / camp facility reservation & COI"),
                ChecklistTask("cf-3-$year", "Recruit Cub Scout Fall Event Lead & station volunteers"),
                ChecklistTask("cf-4-$year", "Submit DE registration & no-deficit budget sheet to Abby"),
                ChecklistTask("cf-5-$year", "Send flyer & registration link to District Ambassador"),
                ChecklistTask("cf-6-$year", "Verify Scouting America SAFE pre-flight & medical officer"),
                ChecklistTask("cf-7-$year", "Log attendance & After-Action notes for Council report"),
            ),
            runOfShow = listOf(
                RunOfShowBlock("cf-ros-1-$year", "8:00 AM", "Staff Arrival & Station Setup", "Activities Team"),
                RunOfShowBlock("cf-ros-2-$year", "9:00 AM", "Pack Check-In & HQ Welcome", "HQ Table"),
                RunOfShowBlock("cf-ros-3-$year", "9:30 AM", "Opening Flags & Safety Brief", "Event Lead"),
                RunOfShowBlock("cf-ros-4-$year", "9:45 AM", "Cub Activity Station Rotations", "Station Leads"),
                RunOfShowBlock("cf-ros-5-$year", "12:30 PM", "Closing Recognition & LNT Sweep", "Activities Lead"),
            ),
        ),
        DistrictActivity(
            id = "cub-pinewood-$year",
            title = "District Pinewood Derby",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "PINEWOOD_DERBY",
            cycleYear = year,
            seasonLabel = "Winter / Spring",
            dateLockStatus = DateLockStatus.NEEDS_DATE,
            checklist = listOf(
                ChecklistTask("pw-1-$year", "Lock date ≥18 months out with Council Activities Committee"),
                ChecklistTask("pw-2-$year", "Reserve gymnasium / hall with PA sound, pit tables & COI"),
                ChecklistTask("pw-3-$year", "Confirm track, electronic timer & calibrated 5.00 oz scale"),
                ChecklistTask("pw-4-$year", "Publish official Frontier Pinewood rules to Packs & Ambassador"),
                ChecklistTask("pw-5-$year", "Order trophies, ribbons & patches within break-even budget"),
                ChecklistTask("pw-6-$year", "Staff inspection table, pit repair crew & race control"),
            ),
            runOfShow = listOf(
                RunOfShowBlock("pw-ros-1-$year", "7:30 AM", "Track Assembly & Timer Calibration", "Track Crew"),
                RunOfShowBlock("pw-ros-2-$year", "8:30 AM", "Weigh-In, Inspection & Car Impound", "Inspection Lead"),
                RunOfShowBlock("pw-ros-3-$year", "9:30 AM", "Opening Ceremony & Rank Heats Begin", "Race MC"),
                RunOfShowBlock("pw-ros-4-$year", "11:45 AM", "District Championship Finals & Design Judging", "Activities Lead"),
                RunOfShowBlock("pw-ros-5-$year", "12:15 PM", "Trophy Presentation & Track Breakdown", "All Staff"),
            ),
        ),
        DistrictActivity(
            id = "cub-spring-$year",
            title = "Cub Scout Spring Event",
            track = ActivityTrack.CUB_SCOUTS,
            categoryKey = "CUB_SPRING",
            cycleYear = year,
            seasonLabel = "Spring",
            dateLockStatus = DateLockStatus.NEEDS_DATE,
            checklist = listOf(
                ChecklistTask("cs-1-$year", "Lock date ≥18 months ahead via Council Activities Committee"),
                ChecklistTask("cs-2-$year", "Reserve park / Hawk Mountain camp area & rain backup"),
                ChecklistTask("cs-3-$year", "Recruit Cub Spring Support Team Lead & program stations"),
                ChecklistTask("cs-4-$year", "Coordinate attendance push with District Ambassador at Roundtable"),
                ChecklistTask("cs-5-$year", "Verify SAFE pre-flight, water, first-aid & parking flow"),
                ChecklistTask("cs-6-$year", "Record unit turnout & AAR notes for next cycle"),
            ),
            runOfShow = listOf(
                RunOfShowBlock("cs-ros-1-$year", "8:00 AM", "Site Setup & Radio/Safety Check", "Activities Team"),
                RunOfShowBlock("cs-ros-2-$year", "9:00 AM", "Pack Check-In & Den Grouping", "Registration"),
                RunOfShowBlock("cs-ros-3-$year", "9:30 AM", "Opening Flags & Rotation Launch", "Event Lead"),
                RunOfShowBlock("cs-ros-4-$year", "12:00 PM", "Lunch / Fellowship & Closing Patch Handoff", "Activities Lead"),
            ),
        ),
        DistrictActivity(
            id = "bsa-first-aid-$year",
            title = "Scouts BSA First Aid Meet",
            track = ActivityTrack.SCOUTS_BSA,
            categoryKey = "FIRST_AID_MEET",
            cycleYear = year,
            seasonLabel = "Fall",
            dateLockStatus = DateLockStatus.NEEDS_DATE,
            checklist = listOf(
                ChecklistTask("fa-1-$year", "Lock Fall date ≥18 months ahead via Council Activities Committee"),
                ChecklistTask("fa-2-$year", "Reserve indoor/outdoor venue capable of spacing patrol bays"),
                ChecklistTask("fa-3-$year", "Draft 4–5 sealed medical scenarios & 100-pt judge rubrics"),
                ChecklistTask("fa-4-$year", "Recruit EMT / nurse / medical Scouter station judges"),
                ChecklistTask("fa-5-$year", "Drive Troop patrol sign-ups with District Ambassador & Roundtable"),
                ChecklistTask("fa-6-$year", "Prepare patrol ribbons/plaques & QR multi-station tabulation"),
            ),
            runOfShow = listOf(
                RunOfShowBlock("fa-ros-1-$year", "7:45 AM", "Judge Briefing & Rubric Calibration", "Chief Judge"),
                RunOfShowBlock("fa-ros-2-$year", "8:30 AM", "Troop & Patrol Check-In + First-Aid Kit Check", "HQ Desk"),
                RunOfShowBlock("fa-ros-3-$year", "9:00 AM", "Opening & Scenario #1–#3 Timed Problems", "Floor Marshal"),
                RunOfShowBlock("fa-ros-4-$year", "11:00 AM", "Scenario #4–#5 & QR Multi-Station Score Merge", "Judges"),
                RunOfShowBlock("fa-ros-5-$year", "12:00 PM", "Top Patrol Awards & Scenario Debrief", "Activities Lead"),
            ),
        ),
        DistrictActivity(
            id = "day-camp-ops-$year",
            title = "District Day Camp Operations & Support",
            track = ActivityTrack.DAY_CAMP,
            categoryKey = "DAY_CAMP_OPS",
            cycleYear = year,
            seasonLabel = "Summer",
            dateLockStatus = DateLockStatus.DAY_CAMP_COUNCIL,
            checklist = listOf(
                ChecklistTask("dc-1-$year", "Meet with District Day Camp Lead on needed operations & activities"),
                ChecklistTask("dc-2-$year", "Identify open Day Camp activity stations or volunteer positions"),
                ChecklistTask("dc-3-$year", "Recruit Day Camp Support Team member(s) & station helpers"),
                ChecklistTask("dc-4-$year", "Promote Day Camp attendance & volunteer needs at Roundtable"),
                ChecklistTask("dc-5-$year", "Support on-site Day Camp setup / activity operations as needed"),
            ),
            runOfShow = listOf(
                RunOfShowBlock("dc-ros-1-$year", "7:45 AM", "Day Camp Staff Huddle & Safety Check", "Day Camp Lead"),
                RunOfShowBlock("dc-ros-2-$year", "8:30 AM", "Camper Drop-Off & Den Walker Staging", "Operations"),
                RunOfShowBlock("dc-ros-3-$year", "9:00 AM", "Morning Activity Rotations", "Support Team"),
                RunOfShowBlock("dc-ros-4-$year", "3:30 PM", "Closing Flags & Safe Dismissal Check-Out", "Operations"),
            ),
        ),
    )

    fun defaultLeadershipContacts(): List<LeadershipContact> = listOf(
        // Frontier District Key 3 & Operating Committee Chairs
        LeadershipContact(
            id = "frontier-district-chair",
            roleTitle = "Frontier District Chair",
            relationship = "Frontier District Key 3",
            personName = "Randy Michael Harders",
            notes = "Frontier District Key 3 • District Committee & Nominating alignment",
        ),
        LeadershipContact(
            id = "district-executive",
            roleTitle = "Frontier District Executive",
            relationship = "Frontier District & Beaver Family Service Center",
            personName = "Abby Rose Wertman",
            phone = "(610) 926-3406 ext. 1233",
            notes = "Frontier Key 3 & DE • Registration setup, facility reservations, COI & accounting codes",
        ),
        LeadershipContact(
            id = "district-commissioner",
            roleTitle = "Frontier District Commissioner",
            relationship = "Frontier District Key 3",
            personName = "Andrew Rimby",
            notes = "Frontier Key 3 • 2nd Wednesday Roundtable announcements & Commissioner unit word-of-mouth",
        ),
        LeadershipContact(
            id = "district-vc-program",
            roleTitle = "Frontier District Vice-Chair",
            relationship = "Frontier District Leadership",
            personName = "Mandy Diana Hinkel",
            notes = "Responsible To & Supported By • Frontier District program & committee alignment",
        ),
        LeadershipContact(
            id = "frontier-activities-chair",
            roleTitle = "Activities Committee Chair",
            relationship = "Frontier District Committee Chair",
            personName = "Chad Geist",
            notes = "Frontier District Activities Lead (BSA ID 14690091) • Cubs, First Aid Meet & Day Camp",
        ),
        LeadershipContact(
            id = "frontier-camping-chair",
            roleTitle = "Camping Committee Chair",
            relationship = "Frontier District Committee Chair",
            personName = "Rudolph Clay Mayrhofer",
            notes = "Frontier outdoor camping partner, camporee & HMSR coordination",
        ),
        LeadershipContact(
            id = "frontier-advancement-chair",
            roleTitle = "Advancement Committee Chair",
            relationship = "Frontier District Committee Chair",
            personName = "Dudley Edward Snyder",
            notes = "Rank & First Aid merit badge tie-ins for district activities",
        ),
        LeadershipContact(
            id = "frontier-membership-chair",
            roleTitle = "Membership Committee Chair",
            relationship = "Frontier District Committee Chair",
            personName = "Elizabeth Jane Witters",
            notes = "Pack & Troop recruiting tie-ins and unit attendance outreach",
        ),
        LeadershipContact(
            id = "frontier-training-chair",
            roleTitle = "Training Committee Chair",
            relationship = "Frontier District Committee Chair",
            personName = "Andrew Clifford Heizmann",
            notes = "YPT, SAFE, BALOO, IOLS & Short-Term Camp Administrator training readiness",
        ),
        LeadershipContact(
            id = "district-ambassador",
            roleTitle = "District Ambassador",
            relationship = "Frontier District Promotion Partner",
            notes = "Co-promotes flyers, social/email pushes & unit attendance drives",
        ),
        LeadershipContact(
            id = "day-camp-lead",
            roleTitle = "District Day Camp Lead",
            relationship = "Frontier District Day Camp Partner",
            notes = "Coordinates supplemental Day Camp operations, stations & volunteer asks",
        ),

        // Hawk Mountain Council — Beaver Family Service Center @ (610) 926-3406
        LeadershipContact(
            id = "council-activities-chair",
            roleTitle = "Council Activities Chair",
            relationship = "Hawk Mountain Council Committee",
            notes = "18-month activity date approvals & Council Activities Committee alignment",
        ),
        LeadershipContact(
            id = "hmc-ceo",
            roleTitle = "CEO / Scout Executive",
            relationship = "Beaver Family Service Center Staff",
            personName = "Andrew Nam",
            phone = "(610) 926-3406 ext. 1225",
            notes = "Hawk Mountain Council Scout Executive; also Interim Outdoor Program Director (ext. 1225)",
        ),
        LeadershipContact(
            id = "hmc-outdoor-program",
            roleTitle = "Outdoor Program Director (Interim)",
            relationship = "Beaver Family Service Center Staff",
            personName = "Andrew Nam (interim)",
            phone = "(610) 926-3406 ext. 1225",
            notes = "Council outdoor program, camp properties & Council Activities support",
        ),
        LeadershipContact(
            id = "hmc-field-director",
            roleTitle = "Field Director",
            relationship = "Beaver Family Service Center Staff",
            personName = "Brennan Malenovitch",
            phone = "(610) 926-3406 ext. 1224",
            notes = "Field service leadership; also Interim Outreach Executive (ext. 1224)",
        ),
        LeadershipContact(
            id = "hmc-accounting",
            roleTitle = "Accounting Manager",
            relationship = "Beaver Family Service Center Staff",
            personName = "Linda Preston",
            phone = "(610) 926-3406 ext. 1212",
            notes = "Event budget accounting codes, receipts, reimbursements & no-deficit closeout",
        ),
        LeadershipContact(
            id = "hmc-camping-support",
            roleTitle = "Office Manager / Camping Support",
            relationship = "Beaver Family Service Center Staff",
            personName = "Cole Mitchell",
            phone = "(610) 926-3406 ext. 1218",
            notes = "HMSR & camp facility reservations, COI certificates & Beaver Family Service Center rooms",
        ),
        LeadershipContact(
            id = "hmc-scout-shop-reg",
            roleTitle = "Scout Shop Lead / Registration Support",
            relationship = "Beaver Family Service Center Staff",
            personName = "Victoria Krott",
            phone = "(610) 926-3406 ext. 1210",
            notes = "Black Pug / online registration setup, patches, ribbons, Pinewood kits & trophies",
        ),
        LeadershipContact(
            id = "hmc-unit-growth",
            roleTitle = "Unit Growth Executive",
            relationship = "Beaver Family Service Center Staff",
            personName = "Sarah Sechrist",
            phone = "(610) 926-3406 ext. 1221",
            notes = "Unit growth & membership support across Hawk Mountain Council",
        ),
        LeadershipContact(
            id = "hmc-summer-camp",
            roleTitle = "Black Rock DE / Summer Camp Director",
            relationship = "Beaver Family Service Center Staff",
            personName = "David McKeown",
            phone = "(610) 926-3406 ext. 1217",
            notes = "HMSR Summer Camp Director & Black Rock District Executive",
        ),
        LeadershipContact(
            id = "hmc-development",
            roleTitle = "Development Director",
            relationship = "Beaver Family Service Center Staff",
            personName = "Ann Brugger",
            phone = "(610) 926-3406 ext. 1216",
            notes = "Council development, sponsorships & community donor relations",
        ),
        LeadershipContact(
            id = "hmc-outreach",
            roleTitle = "Outreach Executive (Interim)",
            relationship = "Beaver Family Service Center Staff",
            personName = "Brennan Malenovitch (interim)",
            phone = "(610) 926-3406 ext. 1224",
            notes = "Council outreach initiatives & community partnerships",
        ),
    )

    fun mergeAndEnrichLeadershipContacts(savedList: List<LeadershipContact>): List<LeadershipContact> {
        val defaults = defaultLeadershipContacts()
        if (savedList.isEmpty()) return defaults
        val savedById = savedList.associateBy { it.id }
        val legacyNames = setOf("Abby Wertman", "Andy Rimby")
        val mergedDefaults = defaults.map { def ->
            val saved = savedById[def.id]
            if (saved == null) {
                def
            } else {
                val upgradedName = if (saved.personName.isBlank() || saved.personName in legacyNames) {
                    def.personName
                } else {
                    saved.personName
                }
                def.copy(
                    personName = upgradedName,
                    phone = saved.phone.ifBlank { def.phone },
                    email = saved.email.ifBlank { def.email },
                    notes = saved.notes.ifBlank { def.notes },
                )
            }
        }
        val defaultIds = defaults.map { it.id }.toSet()
        val customExtras = savedList.filter { it.id !in defaultIds }
        return mergedDefaults + customExtras
    }

    private val SEEDED_ACTIVITY_ID_REGEX =
        Regex("""^(cub-fall|cub-pinewood|cub-spring|bsa-first-aid|day-camp-ops)-\d{4}$""")
    private val LEGACY_SEEDED_UNIT_IDS = setOf(
        "pack-307",
        "pack-333",
        "pack-358",
        "pack-585",
        "troop-358",
        "troop-585",
        "troop-377",
    )
    private val LEGACY_SEEDED_TOTE_IDS = setOf(
        "tote-track",
        "tote-scale",
        "tote-fa-1",
        "tote-hq",
        "tote-radios",
        "tote-awards",
    )
    private val LEGACY_SEEDED_PROCUREMENT_IDS = setOf(
        "proc-fall-patch",
        "proc-derby-trophies",
        "proc-fa-ribbons",
        "proc-first-aid-awards",
        "proc-spring-patch",
    )
    private val LEGACY_SEEDED_DAY_CAMP_IDS = setOf("dc-sup-1", "dc-sup-2")
    private val LEGACY_SEEDED_ACTION_IDS = setOf("act-init-1", "act-init-2", "act-init-3")
    private val LEGACY_ROTATION_GROUPS = listOf(
        "Pack 307",
        "Pack 333",
        "Pack 358",
        "Pack 585",
        "Den Group E",
        "Den Group F",
    )

    fun isUntouchedSeededActivity(act: DistrictActivity): Boolean {
        if (!SEEDED_ACTIVITY_ID_REGEX.matches(act.id)) return false
        if (act.googleCalendarEventId.isNotBlank()) return false
        if (act.targetDate.isNotBlank() || act.councilSubmittedDate.isNotBlank()) return false
        if (act.venue.isNotBlank() || act.registrationUrl.isNotBlank()) return false
        if (act.feePerYouth != 0.0 || act.fixedCostEstimate != 0.0 || act.perScoutVariableCost != 0.0) return false
        if (act.leadMemberId.isNotBlank()) return false
        if (act.promoStage != PromoStage.NOT_STARTED || act.promoNotes.isNotBlank()) return false
        if (act.expectedUnits != 0 || act.checkedInUnits != 0 || act.checkedInYouth != 0 || act.checkedInAdults != 0) return false
        if (act.budgetIncome != 0.0 || act.budgetExpenses != 0.0 || act.budgetNotes.isNotBlank()) return false
        if (act.unitParticipation.values.any { it != UnitParticipationStage.NONE }) return false
        if (act.safePreflightChecks.isNotEmpty()) return false
        if (act.checklist.any { it.done } || act.runOfShow.any { it.done }) return false
        if (act.aarKeep.isNotBlank() || act.aarFix.isNotBlank() || act.aarNotes.isNotBlank()) return false
        if (act.dateLockStatus != DateLockStatus.NEEDS_DATE && act.dateLockStatus != DateLockStatus.DAY_CAMP_COUNCIL) {
            return false
        }
        return true
    }

    /**
     * Upgrades pre-v7.2.0 (schemaVersion < 6) workspaces to user-only v6:
     * strips untouched template events and sample units/totes/orders while 100% preserving
     * any custom events, Google Calendar events, or seeded events where the user entered data.
     */
    fun migrateToUserOnlyV6(state: ActivitiesHubState): ActivitiesHubState {
        val tombstones = state.deletedActivityIds.toMutableSet()
        if (state.schemaVersion >= 6) {
            val filtered = state.activities.filterNot { it.id in tombstones }
            return if (filtered.size == state.activities.size) state else state.copy(activities = filtered)
        }

        val survivingActivities = mutableListOf<DistrictActivity>()
        state.activities.forEach { act ->
            if (act.id in tombstones) {
                // Already deleted
            } else if (isUntouchedSeededActivity(act)) {
                tombstones += act.id
            } else {
                survivingActivities += act
            }
        }

        val referencedUnitIds = survivingActivities
            .flatMap { a -> a.unitParticipation.filterValues { it != UnitParticipationStage.NONE }.keys }
            .toSet()
        val referencedUnitLabels = buildSet {
            state.derbyAndCheckIn.unitCheckIns.forEach { add(it.unitLabel.trim().lowercase()) }
            state.derbyAndCheckIn.derbyCars.forEach { add(it.unitLabel.trim().lowercase()) }
            state.firstAidMeet.patrolScores.forEach { add(it.unitLabel.trim().lowercase()) }
            state.klondikeDerby.patrolRuns.forEach { add(it.unitLabel.trim().lowercase()) }
            state.cubSpringDerby.entries.forEach { add(it.unitLabel.trim().lowercase()) }
            state.unitBoardSubmissions.forEach { add(it.unitLabel.trim().lowercase()) }
        }

        val survivingUnits = state.frontierUnits.filter { u ->
            u.id !in LEGACY_SEEDED_UNIT_IDS ||
                u.id in referencedUnitIds ||
                u.unitLabel.trim().lowercase() in referencedUnitLabels
        }

        val survivingTotes = state.gearTotes.filterNot { t ->
            t.id in LEGACY_SEEDED_TOTE_IDS &&
                t.status == GearToteStatus.STORED_READY &&
                t.holderOrLocation.isBlank()
        }

        val survivingProcurement = state.procurementItems.filterNot { p ->
            p.id in LEGACY_SEEDED_PROCUREMENT_IDS &&
                p.neededQuantity == 0 &&
                p.onHandCarryover == 0 &&
                p.unitCost == 0.0 &&
                p.status == com.chadgeist.frontieractivities.util.ProcurementStatus.SPEC_DRAFT
        }

        val survivingDayCamp = state.dayCampSupport.filterNot { d ->
            d.id in LEGACY_SEEDED_DAY_CAMP_IDS &&
                d.filledCount == 0 &&
                d.assignedSummary.isBlank()
        }

        val survivingActions = state.actionItems.filterNot { a ->
            a.id in LEGACY_SEEDED_ACTION_IDS && !a.done && a.dueDate.isBlank()
        }

        val updatedRotation = if (state.rotationConfig.groupLabels == LEGACY_ROTATION_GROUPS) {
            state.rotationConfig.copy(
                groupLabels = com.chadgeist.frontieractivities.util.RotationMatrixConfig().groupLabels
            )
        } else {
            state.rotationConfig
        }

        return state.copy(
            schemaVersion = 6,
            deletedActivityIds = tombstones.toList(),
            frontierUnits = survivingUnits,
            activities = survivingActivities,
            gearTotes = survivingTotes,
            procurementItems = survivingProcurement,
            dayCampSupport = survivingDayCamp,
            actionItems = survivingActions,
            rotationConfig = updatedRotation,
        )
    }

    fun createCleanBaselineState(): ActivitiesHubState {
        return ActivitiesHubState(
            schemaVersion = 6,
            updatedAtEpochMs = System.currentTimeMillis(),
            selectedCycleYear = 2027,
            privacyShieldActive = false,
            deletedActivityIds = emptyList(),
            profile = ChairProfile(),
            leadershipContacts = defaultLeadershipContacts(),
            frontierUnits = emptyList(),
            activities = emptyList(),
            teamMembers = emptyList(),
            firstAidMeet = FirstAidMeetState(),
            derbyAndCheckIn = DerbyAndCheckInState(),
            gearTotes = emptyList(),
            medicalScenarios = com.chadgeist.frontieractivities.util.V300FieldSuite.defaultMedicalScenarios(),
            venueDirectory = com.chadgeist.frontieractivities.util.V300FieldSuite.defaultFrontierVenues(),
            rotationConfig = com.chadgeist.frontieractivities.util.RotationMatrixConfig(),
            procurementItems = emptyList(),
            venueMapPins = com.chadgeist.frontieractivities.util.V400CommandSuite.defaultVenueMapPins(),
            expenseLedger = emptyList(),
            publicEventBoard = com.chadgeist.frontieractivities.util.PublicEventBoardState(),
            safetyIncidents = emptyList(),
            dayCampSupport = emptyList(),
            meetingNotes = emptyList(),
            actionItems = emptyList(),
            termChecklist = listOf(
                TermChecklistItem("term-1", "Annual appointment confirmed via District Nominating Committee"),
                TermChecklistItem("term-2", "18-month Frontier activity dates submitted to Council Activities Committee"),
                TermChecklistItem("term-3", "Cub Scout Support Team leads recruited (Fall, Pinewood Derby, Spring)"),
                TermChecklistItem("term-4", "Scouts BSA Fall First Aid Meet Lead & medical judges recruited"),
                TermChecklistItem("term-5", "District Day Camp Lead operations & volunteer requests reviewed"),
                TermChecklistItem("term-6", "Support Team Members submitted for annual Nominating Committee appointment"),
                TermChecklistItem("term-7", "Program Kickoff & Roundtable promotion calendar aligned with District Ambassador"),
            ),
        )
    }

    fun buildSanitizedStarterTemplate(source: ActivitiesHubState): ActivitiesHubState {
        val clean = createCleanBaselineState()
        return clean.copy(
            selectedCycleYear = source.selectedCycleYear,
            frontierUnits = source.frontierUnits,
            profile = ChairProfile(
                name = "",
                bsaId = "",
                roleTitle = "District Activities Lead",
                districtName = source.profile.districtName,
                councilName = source.profile.councilName,
                councilAddress = source.profile.councilAddress,
                termYear = source.profile.termYear,
            ),
        )
    }

    fun encodeToJson(state: ActivitiesHubState): String {
        val root = JSONObject()
        root.put("schemaVersion", state.schemaVersion.coerceAtLeast(6))
        root.put("updatedAtEpochMs", state.updatedAtEpochMs)
        root.put("selectedCycleYear", state.selectedCycleYear)
        root.put("privacyShieldActive", state.privacyShieldActive)
        root.put("deletedActivityIds", JSONArray().apply {
            state.deletedActivityIds.distinct().forEach { if (it.isNotBlank()) put(it) }
        })

        root.put("profile", JSONObject().apply {
            put("name", state.profile.name)
            put("bsaId", state.profile.bsaId)
            put("roleTitle", state.profile.roleTitle)
            put("districtName", state.profile.districtName)
            put("councilName", state.profile.councilName)
            put("councilAddress", state.profile.councilAddress)
            put("termYear", state.profile.termYear)
            put("nominatingAppointedDate", state.profile.nominatingAppointedDate)
        })

        root.put("leadershipContacts", JSONArray().apply {
            state.leadershipContacts.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("roleTitle", c.roleTitle)
                    put("relationship", c.relationship)
                    put("personName", c.personName)
                    put("phone", c.phone)
                    put("email", c.email)
                    put("notes", c.notes)
                })
            }
        })

        root.put("frontierUnits", JSONArray().apply {
            state.frontierUnits.forEach { u ->
                put(JSONObject().apply {
                    put("id", u.id)
                    put("unitLabel", u.unitLabel)
                    put("unitType", u.unitType)
                })
            }
        })

        root.put("activities", JSONArray().apply {
            state.activities.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("track", a.track)
                    put("categoryKey", a.categoryKey)
                    put("cycleYear", a.cycleYear)
                    put("seasonLabel", a.seasonLabel)
                    put("targetDate", a.targetDate)
                    put("isOvernightEvent", a.isOvernightEvent)
                    put("dateLockStatus", a.dateLockStatus)
                    put("councilSubmittedDate", a.councilSubmittedDate)
                    put("venue", a.venue)
                    put("registrationUrl", a.registrationUrl)
                    put("feePerYouth", a.feePerYouth)
                    put("fixedCostEstimate", a.fixedCostEstimate)
                    put("perScoutVariableCost", a.perScoutVariableCost)
                    put("expectedYouthForBudget", a.expectedYouthForBudget)
                    put("leadMemberId", a.leadMemberId)
                    put("promoStage", a.promoStage)
                    put("promoNotes", a.promoNotes)
                    put("expectedUnits", a.expectedUnits)
                    put("checkedInUnits", a.checkedInUnits)
                    put("checkedInYouth", a.checkedInYouth)
                    put("checkedInAdults", a.checkedInAdults)
                    put("budgetIncome", a.budgetIncome)
                    put("budgetExpenses", a.budgetExpenses)
                    put("budgetNotes", a.budgetNotes)
                    put("aarKeep", a.aarKeep)
                    put("aarFix", a.aarFix)
                    put("aarNotes", a.aarNotes)
                    put("googleCalendarEventId", a.googleCalendarEventId)
                    put("deviceCalendarEventId", a.deviceCalendarEventId)
                    put("unitParticipation", JSONObject().apply {
                        a.unitParticipation.forEach { (k, v) -> put(k, v) }
                    })
                    put("safePreflightChecks", JSONArray().apply {
                        a.safePreflightChecks.forEach { put(it) }
                    })
                    put("checklist", JSONArray().apply {
                        a.checklist.forEach { t ->
                            put(JSONObject().apply {
                                put("id", t.id)
                                put("title", t.title)
                                put("done", t.done)
                            })
                        }
                    })
                    put("runOfShow", JSONArray().apply {
                        a.runOfShow.forEach { b ->
                            put(JSONObject().apply {
                                put("id", b.id)
                                put("timeLabel", b.timeLabel)
                                put("title", b.title)
                                put("ownerRole", b.ownerRole)
                                put("done", b.done)
                            })
                        }
                    })
                    put("advancementTags", JSONArray().apply {
                        a.advancementTags.forEach { put(it) }
                    })
                    put("packingListNotes", a.packingListNotes)
                    put("checkInLogisticsNotes", a.checkInLogisticsNotes)
                    put("coverPhotoKey", a.coverPhotoKey)
                    put("coverPhotoDataUrl", a.coverPhotoDataUrl)
                })
            }
        })

        root.put("teamMembers", JSONArray().apply {
            state.teamMembers.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("focusTrack", m.focusTrack)
                    put("assignedActivityId", m.assignedActivityId)
                    put("roleTitle", m.roleTitle)
                    put("phone", m.phone)
                    put("email", m.email)
                    put("stage", m.stage)
                    put("appointedDate", m.appointedDate)
                    put("radioChannel", m.radioChannel)
                    put("arrivalTime", m.arrivalTime)
                    put("stationGearNotes", m.stationGearNotes)
                    put("notes", m.notes)
                    put("eventsServedCount", m.eventsServedCount)
                    put("serviceHours", m.serviceHours)
                    put("credentialTags", JSONArray().apply { m.credentialTags.forEach { put(it) } })
                    put("yptExpirationDate", m.yptExpirationDate)
                    put("specialtyCertExpirationDate", m.specialtyCertExpirationDate)
                })
            }
        })

        root.put("firstAidMeet", JSONObject().apply {
            put("stationName", state.firstAidMeet.stationName)
            put("problemDurationSec", state.firstAidMeet.problemDurationSec)
            put("activeScenarioTitle", state.firstAidMeet.activeScenarioTitle)
            put("scenarios", JSONArray().apply {
                state.firstAidMeet.scenarios.forEach { put(it) }
            })
            put("patrolScores", encodeScoreArray(state.firstAidMeet.patrolScores))
            put("importedStationScores", JSONObject().apply {
                state.firstAidMeet.importedStationScores.forEach { (st, list) ->
                    put(st, encodeScoreArray(list))
                }
            })
            put("liveRoom", JSONObject().apply {
                put("roomCode", state.firstAidMeet.liveRoom.roomCode)
                put("isOpen", state.firstAidMeet.liveRoom.isOpen)
                put("meetTitle", state.firstAidMeet.liveRoom.meetTitle)
                put("lastSyncedIso", state.firstAidMeet.liveRoom.lastSyncedIso)
            })
        })

        root.put("derbyAndCheckIn", JSONObject().apply {
            put("carsPassedInspection", state.derbyAndCheckIn.carsPassedInspection)
            put("carsInPitRepair", state.derbyAndCheckIn.carsInPitRepair)
            put("heatsCompleted", state.derbyAndCheckIn.heatsCompleted)
            put("currentHeatLabel", state.derbyAndCheckIn.currentHeatLabel)
            put("lastWeatherHoldEpochMs", state.derbyAndCheckIn.lastWeatherHoldEpochMs)
            put("unitCheckIns", JSONArray().apply {
                state.derbyAndCheckIn.unitCheckIns.forEach { u ->
                    put(JSONObject().apply {
                        put("id", u.id)
                        put("activityId", u.activityId)
                        put("unitLabel", u.unitLabel)
                        put("youthCount", u.youthCount)
                        put("adultCount", u.adultCount)
                        put("paidVerified", u.paidVerified)
                        put("twoDeepVerified", u.twoDeepVerified)
                    })
                }
            })
            put("rankHeats", JSONArray().apply {
                state.derbyAndCheckIn.rankHeats.forEach { h ->
                    put(JSONObject().apply {
                        put("id", h.id)
                        put("rankLabel", h.rankLabel)
                        put("timeLabel", h.timeLabel)
                        put("status", h.status)
                    })
                }
            })
            put("awards", JSONArray().apply {
                state.derbyAndCheckIn.awards.forEach { aw ->
                    put(JSONObject().apply {
                        put("id", aw.id)
                        put("awardTitle", aw.awardTitle)
                        put("carNumber", aw.carNumber)
                        put("unitLabel", aw.unitLabel)
                    })
                }
            })
            put("derbyCars", JSONArray().apply {
                state.derbyAndCheckIn.derbyCars.forEach { car ->
                    put(JSONObject().apply {
                        put("id", car.id)
                        put("carNumber", car.carNumber)
                        put("unitLabel", car.unitLabel)
                        put("rankLabel", car.rankLabel)
                        put("weightOz", car.weightOz)
                        put("passedInspection", car.passedInspection)
                    })
                }
            })
            put("perfectNHeats", JSONArray().apply {
                state.derbyAndCheckIn.perfectNHeats.forEach { heat ->
                    put(JSONObject().apply {
                        put("heatNumber", heat.heatNumber)
                        put("completed", heat.completed)
                        put("lanes", JSONArray().apply {
                            heat.lanes.forEach { ln ->
                                put(JSONObject().apply {
                                    put("laneNumber", ln.laneNumber)
                                    put("carNumber", ln.carNumber)
                                    put("finishPlace", ln.finishPlace)
                                    put("elapsedSec", ln.elapsedSec)
                                })
                            }
                        })
                    })
                }
            })
        })

        root.put("gearTotes", JSONArray().apply {
            state.gearTotes.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("label", g.label)
                    put("category", g.category)
                    put("status", g.status)
                    put("holderOrLocation", g.holderOrLocation)
                    put("inspectionKind", g.inspectionKind)
                    put("lastInspectedDate", g.lastInspectedDate)
                    put("expirationOrCalibrationDate", g.expirationOrCalibrationDate)
                    put("inspectionNotes", g.inspectionNotes)
                })
            }
        })

        root.put("medicalScenarios", JSONArray().apply {
            state.medicalScenarios.forEach { sc ->
                put(JSONObject().apply {
                    put("id", sc.id)
                    put("title", sc.title)
                    put("prompt", sc.prompt)
                    put("moulage", sc.moulage)
                    put("supplies", sc.supplies)
                    put("rubricKey", sc.rubricKey)
                })
            }
        })

        root.put("venueDirectory", JSONArray().apply {
            state.venueDirectory.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("name", v.name)
                    put("address", v.address)
                    put("capacity", v.capacity)
                    put("rainBackup", v.rainBackup)
                    put("coiNotes", v.coiNotes)
                    put("nearestEr", v.nearestEr)
                    put("notes", v.notes)
                })
            }
        })

        root.put("rotationConfig", JSONObject().apply {
            put("stationNames", JSONArray().apply { state.rotationConfig.stationNames.forEach { put(it) } })
            put("groupLabels", JSONArray().apply { state.rotationConfig.groupLabels.forEach { put(it) } })
            put("startClock", state.rotationConfig.startClock)
            put("blockMinutes", state.rotationConfig.blockMinutes)
            put("passingMinutes", state.rotationConfig.passingMinutes)
            put("activePeriodNumber", state.rotationConfig.activePeriodNumber)
        })

        root.put("procurementItems", JSONArray().apply {
            state.procurementItems.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("activityCategory", p.activityCategory)
                    put("specNotes", p.specNotes)
                    put("neededQuantity", p.neededQuantity)
                    put("onHandCarryover", p.onHandCarryover)
                    put("unitCost", p.unitCost)
                    put("artworkCutoffDays", p.artworkCutoffDays)
                    put("status", p.status)
                })
            }
        })

        root.put("venueMapPins", JSONArray().apply {
            state.venueMapPins.forEach { pin ->
                put(JSONObject().apply {
                    put("id", pin.id)
                    put("venueId", pin.venueId)
                    put("label", pin.label)
                    put("category", pin.category)
                    put("xPct", pin.xPct.toDouble())
                    put("yPct", pin.yPct.toDouble())
                })
            }
        })

        root.put("expenseLedger", JSONArray().apply {
            state.expenseLedger.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("activityId", e.activityId)
                    put("date", e.date)
                    put("category", e.category)
                    put("description", e.description)
                    put("payee", e.payee)
                    put("amount", e.amount)
                    put("receiptRef", e.receiptRef)
                    put("reimbursed", e.reimbursed)
                    put("receiptThumbPath", e.receiptThumbPath)
                })
            }
        })

        root.put("publicEventBoard", JSONObject().apply {
            put("boardCode", state.publicEventBoard.boardCode)
            put("isLive", state.publicEventBoard.isLive)
            put("focusedActivityId", state.publicEventBoard.focusedActivityId)
            put("lastBroadcastIso", state.publicEventBoard.lastBroadcastIso)
        })

        root.put("safetyIncidents", JSONArray().apply {
            state.safetyIncidents.forEach { inc ->
                put(JSONObject().apply {
                    put("id", inc.id)
                    put("caseCode", inc.caseCode)
                    put("activityId", inc.activityId)
                    put("timestampLabel", inc.timestampLabel)
                    put("locationBay", inc.locationBay)
                    put("personGroup", inc.personGroup)
                    put("severity", inc.severity)
                    put("summary", inc.summary)
                    put("actionTaken", inc.actionTaken)
                    put("hazardResolved", inc.hazardResolved)
                })
            }
        })

        root.put("volunteerShiftBoard", JSONObject().apply {
            put("boardCode", state.volunteerShiftBoard.boardCode)
            put("isOpen", state.volunteerShiftBoard.isOpen)
            put("focusedActivityId", state.volunteerShiftBoard.focusedActivityId)
            put("lastSyncedIso", state.volunteerShiftBoard.lastSyncedIso)
            put("shifts", JSONArray().apply {
                state.volunteerShiftBoard.shifts.forEach { sh ->
                    put(JSONObject().apply {
                        put("id", sh.id)
                        put("roleTitle", sh.roleTitle)
                        put("stationLabel", sh.stationLabel)
                        put("timeWindow", sh.timeWindow)
                        put("focusTrack", sh.focusTrack)
                        put("neededCount", sh.neededCount)
                        put("filledCount", sh.filledCount)
                    })
                }
            })
            put("pendingClaims", JSONArray().apply {
                state.volunteerShiftBoard.pendingClaims.forEach { cl ->
                    put(JSONObject().apply {
                        put("id", cl.id)
                        put("shiftId", cl.shiftId)
                        put("shiftTitle", cl.shiftTitle)
                        put("volunteerName", cl.volunteerName)
                        put("unitAffiliation", cl.unitAffiliation)
                        put("credentialTagsCsv", cl.credentialTagsCsv)
                        put("yptExpirationDate", cl.yptExpirationDate)
                        put("contactNote", cl.contactNote)
                        put("updatedAt", cl.updatedAt)
                        put("approvedIntoTeam", cl.approvedIntoTeam)
                    })
                }
            })
        })

        root.put("klondikeDerby", JSONObject().apply {
            put("meetTitle", state.klondikeDerby.meetTitle)
            put("towns", JSONArray().apply { state.klondikeDerby.towns.forEach { put(it) } })
            put("patrolRuns", JSONArray().apply {
                state.klondikeDerby.patrolRuns.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("unitLabel", r.unitLabel)
                        put("patrolName", r.patrolName)
                        put("sledInspectionPoints", r.sledInspectionPoints)
                        put("checkedSledItems", JSONArray().apply { r.checkedSledItems.forEach { put(it) } })
                        put("townSkillPoints", JSONObject().apply {
                            r.townSkillPoints.forEach { (k, v) -> put(k, v) }
                        })
                        put("goldNuggetsBonus", r.goldNuggetsBonus)
                        put("sledRaceElapsedSec", r.sledRaceElapsedSec)
                        put("mayorNotes", r.mayorNotes)
                    })
                }
            })
        })

        root.put("cubSpringDerby", JSONObject().apply {
            put("eventMode", state.cubSpringDerby.eventMode)
            put("entries", JSONArray().apply {
                state.cubSpringDerby.entries.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("craftNumber", e.craftNumber)
                        put("unitLabel", e.unitLabel)
                        put("rankLabel", e.rankLabel)
                        put("wins", e.wins)
                        put("losses", e.losses)
                        put("bestMetric", e.bestMetric)
                    })
                }
            })
            put("matches", JSONArray().apply {
                state.cubSpringDerby.matches.forEach { m ->
                    put(JSONObject().apply {
                        put("matchNumber", m.matchNumber)
                        put("roundNumber", m.roundNumber)
                        put("bracketSide", m.bracketSide)
                        put("craftA", m.craftA)
                        put("craftB", m.craftB)
                        put("winnerCraft", m.winnerCraft)
                    })
                }
            })
        })

        root.put("unitBoardSubmissions", JSONArray().apply {
            state.unitBoardSubmissions.forEach { u ->
                put(JSONObject().apply {
                    put("id", u.id)
                    put("submissionType", u.submissionType)
                    put("unitLabel", u.unitLabel)
                    put("youthCount", u.youthCount)
                    put("adultCount", u.adultCount)
                    put("dietarySummary", u.dietarySummary)
                    put("ratingStars", u.ratingStars)
                    put("aarKeep", u.aarKeep)
                    put("aarFix", u.aarFix)
                    put("updatedAt", u.updatedAt)
                    put("appliedToActivity", u.appliedToActivity)
                })
            }
        })

        root.put("tacticalDispatches", JSONArray().apply {
            state.tacticalDispatches.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("kind", d.kind)
                    put("zoneLabel", d.zoneLabel)
                    put("message", d.message)
                    put("timestampLabel", d.timestampLabel)
                    put("epochMs", d.epochMs)
                    put("resolved", d.resolved)
                })
            }
        })

        root.put("lastFieldhouseSyncIso", state.lastFieldhouseSyncIso)

        root.put("dayCampSupport", JSONArray().apply {
            state.dayCampSupport.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("title", d.title)
                    put("category", d.category)
                    put("neededCount", d.neededCount)
                    put("filledCount", d.filledCount)
                    put("assignedSummary", d.assignedSummary)
                    put("status", d.status)
                    put("notes", d.notes)
                })
            }
        })

        root.put("meetingNotes", JSONArray().apply {
            state.meetingNotes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("cadenceType", n.cadenceType)
                    put("date", n.date)
                    put("summary", n.summary)
                    put("decisions", n.decisions)
                    put("followUp", n.followUp)
                })
            }
        })

        root.put("actionItems", JSONArray().apply {
            state.actionItems.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("ownerLabel", a.ownerLabel)
                    put("dueDate", a.dueDate)
                    put("done", a.done)
                })
            }
        })

        root.put("termChecklist", JSONArray().apply {
            state.termChecklist.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("done", t.done)
                })
            }
        })

        root.put("facilityRequests", JSONArray().apply {
            state.facilityRequests.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("activityId", r.activityId)
                    put("activityTitle", r.activityTitle)
                    put("eventDate", r.eventDate)
                    put("requestKind", r.requestKind)
                    put("facilityOrHolderName", r.facilityOrHolderName)
                    put("holderAddress", r.holderAddress)
                    put("setupWindow", r.setupWindow)
                    put("rangesAndAreas", r.rangesAndAreas)
                    put("estimatedHeadcount", r.estimatedHeadcount)
                    put("stcaOrRangeLead", r.stcaOrRangeLead)
                    put("status", r.status)
                    put("notes", r.notes)
                })
            }
        })

        root.put("gearLoans", JSONArray().apply {
            state.gearLoans.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("gearName", g.gearName)
                    put("borrowerUnit", g.borrowerUnit)
                    put("borrowerContactName", g.borrowerContactName)
                    put("borrowerPhone", g.borrowerPhone)
                    put("borrowerEmail", g.borrowerEmail)
                    put("checkoutDate", g.checkoutDate)
                    put("dueBackDate", g.dueBackDate)
                    put("returnedDate", g.returnedDate)
                    put("conditionNotes", g.conditionNotes)
                    put("photoDataUrl", g.photoDataUrl)
                })
            }
        })

        root.put("voiceFieldMemos", JSONArray().apply {
            state.voiceFieldMemos.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("transcript", m.transcript)
                    put("targetBucket", m.targetBucket)
                    put("orgSection", m.orgSection)
                    put("linkedActivityId", m.linkedActivityId)
                    put("sourceDevice", m.sourceDevice)
                    put("createdAtLabel", m.createdAtLabel)
                })
            }
        })

        root.put("customCompetitions", JSONArray().apply {
            state.customCompetitions.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("track", c.track)
                    put("linkedActivityId", c.linkedActivityId)
                    put("criteria", JSONArray().apply {
                        c.criteria.forEach { cr ->
                            put(JSONObject().apply {
                                put("id", cr.id)
                                put("label", cr.label)
                                put("maxPoints", cr.maxPoints)
                            })
                        }
                    })
                    put("entries", JSONArray().apply {
                        c.entries.forEach { e ->
                            put(JSONObject().apply {
                                put("id", e.id)
                                put("unitLabel", e.unitLabel)
                                put("teamOrDenName", e.teamOrDenName)
                                put("judgeNotes", e.judgeNotes)
                                put("scoresByCriterionId", JSONObject().apply {
                                    e.scoresByCriterionId.forEach { (k, v) -> put(k, v) }
                                })
                            })
                        }
                    })
                })
            }
        })

        root.put("lostAndFoundItems", JSONArray().apply {
            state.lostAndFoundItems.forEach { lf ->
                put(JSONObject().apply {
                    put("id", lf.id)
                    put("itemCode", lf.itemCode)
                    put("activityId", lf.activityId)
                    put("description", lf.description)
                    put("foundAtZone", lf.foundAtZone)
                    put("pickupLocation", lf.pickupLocation)
                    put("claimedByUnit", lf.claimedByUnit)
                    put("isClaimed", lf.isClaimed)
                    put("photoDataUrl", lf.photoDataUrl)
                })
            }
        })

        root.put("gateDeposits", JSONArray().apply {
            state.gateDeposits.forEach { gd ->
                put(JSONObject().apply {
                    put("id", gd.id)
                    put("activityId", gd.activityId)
                    put("prepaidBlackPugYouth", gd.prepaidBlackPugYouth)
                    put("prepaidBlackPugAdults", gd.prepaidBlackPugAdults)
                    put("prepaidBlackPugAmount", gd.prepaidBlackPugAmount)
                    put("walkInYouthCount", gd.walkInYouthCount)
                    put("walkInAdultCount", gd.walkInAdultCount)
                    put("walkInYouthFee", gd.walkInYouthFee)
                    put("walkInAdultFee", gd.walkInAdultFee)
                    put("cashBills20", gd.cashBills20)
                    put("cashBills10", gd.cashBills10)
                    put("cashBills5", gd.cashBills5)
                    put("cashBills1", gd.cashBills1)
                    put("cashCoinsTotal", gd.cashCoinsTotal)
                    put("preparerName", gd.preparerName)
                    put("verifierTwoDeepName", gd.verifierTwoDeepName)
                    put("envelopeSealCode", gd.envelopeSealCode)
                    put("notes", gd.notes)
                    put("closedOutAtIso", gd.closedOutAtIso)
                    put("checks", JSONArray().apply {
                        gd.checks.forEach { chk ->
                            put(JSONObject().apply {
                                put("id", chk.id)
                                put("unitLabel", chk.unitLabel)
                                put("checkNumber", chk.checkNumber)
                                put("amount", chk.amount)
                                put("memo", chk.memo)
                            })
                        }
                    })
                })
            }
        })

        root.put("csvImportSnapshots", JSONArray().apply {
            state.csvImportSnapshots.forEach { cs ->
                put(JSONObject().apply {
                    put("activityId", cs.activityId)
                    put("importedAtIso", cs.importedAtIso)
                    put("units", JSONArray().apply { cs.units.forEach { put(it) } })
                    put("unitHeadcounts", JSONObject().apply {
                        cs.unitHeadcounts.forEach { (k, v) -> put(k, v) }
                    })
                    put("youthCount", cs.youthCount)
                    put("adultCount", cs.adultCount)
                    put("dietaryFlags", JSONObject().apply {
                        cs.dietaryFlags.forEach { (k, v) -> put(k, v) }
                    })
                })
            }
        })

        root.put("orgCalendarRouting", JSONObject().apply {
            val r = state.orgCalendarRouting
            put("cubScoutsDeviceCalId", r.cubScoutsDeviceCalId)
            put("cubScoutsWebCalId", r.cubScoutsWebCalId)
            put("cubScoutsCalLabel", r.cubScoutsCalLabel)
            put("scoutsBsaDeviceCalId", r.scoutsBsaDeviceCalId)
            put("scoutsBsaWebCalId", r.scoutsBsaWebCalId)
            put("scoutsBsaCalLabel", r.scoutsBsaCalLabel)
            put("dayCampDeviceCalId", r.dayCampDeviceCalId)
            put("dayCampWebCalId", r.dayCampWebCalId)
            put("dayCampCalLabel", r.dayCampCalLabel)
            put("frontierDistrictDeviceCalId", r.frontierDistrictDeviceCalId)
            put("frontierDistrictWebCalId", r.frontierDistrictWebCalId)
            put("frontierDistrictCalLabel", r.frontierDistrictCalLabel)
        })

        root.put("safeRangeSignOffs", JSONArray().apply {
            state.safeRangeSignOffs.forEach { sr ->
                put(JSONObject().apply {
                    put("id", sr.id)
                    put("activityId", sr.activityId)
                    put("discipline", sr.discipline)
                    put("rangemasterOrLeadName", sr.rangemasterOrLeadName)
                    put("credentialOrCertNote", sr.credentialOrCertNote)
                    put("verifierTwoDeepName", sr.verifierTwoDeepName)
                    put("bayCount", sr.bayCount)
                    put("checkedItemKeys", JSONArray().apply { sr.checkedItemKeys.forEach { put(it) } })
                    put("notes", sr.notes)
                    put("signedOffAtIso", sr.signedOffAtIso)
                })
            }
        })

        root.put("shelterRollCalls", JSONArray().apply {
            state.shelterRollCalls.forEach { rc ->
                put(JSONObject().apply {
                    put("id", rc.id)
                    put("activityId", rc.activityId)
                    put("unitLabel", rc.unitLabel)
                    put("youthCount", rc.youthCount)
                    put("adultCount", rc.adultCount)
                    put("shelterZone", rc.shelterZone)
                    put("accountedFor", rc.accountedFor)
                    put("checkedAtLabel", rc.checkedAtLabel)
                    put("notes", rc.notes)
                })
            }
        })

        root.put("siteCapacityZones", JSONArray().apply {
            state.siteCapacityZones.forEach { z ->
                put(JSONObject().apply {
                    put("id", z.id)
                    put("activityId", z.activityId)
                    put("zoneName", z.zoneName)
                    put("zoneKind", z.zoneKind)
                    put("maxHeadcount", z.maxHeadcount)
                    put("notes", z.notes)
                    put("assignedUnits", JSONArray().apply {
                        z.assignedUnits.forEach { au ->
                            put(JSONObject().apply {
                                put("unitLabel", au.unitLabel)
                                put("headcount", au.headcount)
                                put("notes", au.notes)
                            })
                        }
                    })
                })
            }
        })

        root.put("eapCards", JSONArray().apply {
            state.eapCards.forEach { ep ->
                put(JSONObject().apply {
                    put("id", ep.id)
                    put("activityId", ep.activityId)
                    put("venueOverrideName", ep.venueOverrideName)
                    put("emsGateDropInstructions", ep.emsGateDropInstructions)
                    put("severeWeatherShelterZone", ep.severeWeatherShelterZone)
                    put("healthOfficerName", ep.healthOfficerName)
                    put("healthOfficerPhone", ep.healthOfficerPhone)
                    put("radioMedicalChannel", ep.radioMedicalChannel)
                    put("customNotes", ep.customNotes)
                })
            }
        })

        root.put("derbyPitQueue", JSONArray().apply {
            state.derbyPitQueue.forEach { p ->
                put(com.chadgeist.frontieractivities.util.V1200CommandSuite.encodeDerbyPitItemJson(p))
            }
        })

        root.put("orienteeringConfig", JSONObject().apply {
            val oc = state.orienteeringConfig
            put("courseTitle", oc.courseTitle)
            put("staggerIntervalMinutes", oc.staggerIntervalMinutes)
            put("totalCheckpoints", oc.totalCheckpoints)
            put("bonusSecPerCheckpoint", oc.bonusSecPerCheckpoint)
            put("penaltySecPerMiss", oc.penaltySecPerMiss)
        })

        root.put("orienteeringRuns", JSONArray().apply {
            state.orienteeringRuns.forEach { r ->
                put(com.chadgeist.frontieractivities.util.V1200CommandSuite.encodeOrienteeringRunJson(r))
            }
        })

        root.put("supplyBurnLog", JSONArray().apply {
            state.supplyBurnLog.forEach { sb ->
                put(JSONObject().apply {
                    put("id", sb.id)
                    put("activityId", sb.activityId)
                    put("itemName", sb.itemName)
                    put("category", sb.category)
                    put("unitOfMeasure", sb.unitOfMeasure)
                    put("qtyPacked", sb.qtyPacked)
                    put("qtyRemaining", sb.qtyRemaining)
                    put("unitCost", sb.unitCost)
                    put("notes", sb.notes)
                })
            }
        })

        root.put("coLeadBoard", com.chadgeist.frontieractivities.util.V1300CommandSuite.encodeCoLeadBoardJson(state.coLeadBoard))

        root.put("unitOutreachLogs", JSONArray().apply {
            state.unitOutreachLogs.forEach { uo ->
                put(com.chadgeist.frontieractivities.util.V1300CommandSuite.encodeOutreachLogJson(uo))
            }
        })

        root.put("crossoverBridges", JSONArray().apply {
            state.crossoverBridges.forEach { cb ->
                put(com.chadgeist.frontieractivities.util.V1300CommandSuite.encodeCrossoverBridgeJson(cb))
            }
        })

        root.put("patchQuoteSheets", com.chadgeist.frontieractivities.util.V1400CommandSuite.encodePatchQuotesArray(state.patchQuoteSheets))
        root.put("inKindSponsorships", com.chadgeist.frontieractivities.util.V1400CommandSuite.encodeInKindArray(state.inKindSponsorships))
        root.put("vehicleLoadManifest", com.chadgeist.frontieractivities.util.V1400CommandSuite.encodeVehicleLoadArray(state.vehicleLoadManifest))
        root.put("carryoverCredits", com.chadgeist.frontieractivities.util.V1400CommandSuite.encodeCarryoverArray(state.carryoverCredits))
        root.put("mileageLogs", com.chadgeist.frontieractivities.util.V1400CommandSuite.encodeMileageArray(state.mileageLogs))
        root.put("lntCheckouts", com.chadgeist.frontieractivities.util.V1600CommandSuite.encodeLntCheckoutsArray(state.lntCheckouts))
        root.put("parkingTraffic", com.chadgeist.frontieractivities.util.V1600CommandSuite.encodeParkingTrafficJson(state.parkingTraffic))
        root.put("gymTvSignage", com.chadgeist.frontieractivities.util.V1600CommandSuite.encodeGymTvSignageJson(state.gymTvSignage))
        root.put("vanityBaseUrl", state.vanityBaseUrl)
        root.put("crestStudio", com.chadgeist.frontieractivities.util.V1800CommandSuite.encodeCrestStudioJson(state.crestStudio))
        root.put("hallOfHonorArchives", com.chadgeist.frontieractivities.util.V1800CommandSuite.encodeHallOfHonorArray(state.hallOfHonorArchives))
        root.put("volunteerTimeclock", com.chadgeist.frontieractivities.util.V1810CommandSuite.encodeVolunteerTimeclockArray(state.volunteerTimeclock))
        root.put("fishingCatches", com.chadgeist.frontieractivities.util.V1820CommandSuite.encodeFishingCatchesArray(state.fishingCatches))
        root.put("midwayClassrooms", com.chadgeist.frontieractivities.util.V1820CommandSuite.encodeMidwayClassroomsArray(state.midwayClassrooms))
        root.put("campfireProgram", com.chadgeist.frontieractivities.util.V1820CommandSuite.encodeCampfireProgramArray(state.campfireProgram))
        root.put("conservationLogs", com.chadgeist.frontieractivities.util.V1820CommandSuite.encodeConservationArray(state.conservationLogs))
        root.put("dayCampWeekPlan", com.chadgeist.frontieractivities.util.V1830CommandSuite.encodeDayCampWeekPlanJson(state.dayCampWeekPlan))
        root.put("dayCampParityLogs", com.chadgeist.frontieractivities.util.V1830CommandSuite.encodeDayCampParityArray(state.dayCampParityLogs))
        root.put("hydrationBellConfig", com.chadgeist.frontieractivities.util.V1830CommandSuite.encodeHydrationBellJson(state.hydrationBellConfig))
        root.put("campSupplyRations", com.chadgeist.frontieractivities.util.V1830CommandSuite.encodeCampSupplyRationsArray(state.campSupplyRations))
        root.put("ncapReadiness", com.chadgeist.frontieractivities.util.V1830CommandSuite.encodeNcapReadinessJson(state.ncapReadiness))
        root.put("aiCoPilotDrafts", com.chadgeist.frontieractivities.util.V1900CommandSuite.encodeAiCoPilotDraftsArray(state.aiCoPilotDrafts))
        root.put("hqCommandRoom", com.chadgeist.frontieractivities.util.V1900CommandSuite.encodeHqCommandRoomJson(state.hqCommandRoom))
        root.put("offlineTrailMap", com.chadgeist.frontieractivities.util.V1900CommandSuite.encodeOfflineTrailMapJson(state.offlineTrailMap))
        root.put("liveCommandPill", com.chadgeist.frontieractivities.util.V1900CommandSuite.encodeLiveCommandPillJson(state.liveCommandPill))
        root.put("trackTimerAndBallot", com.chadgeist.frontieractivities.util.V1940CommandSuite.encodeTrackTimerAndBallotJson(state.trackTimerAndBallot))
        root.put("crossCommitteeSynergy", com.chadgeist.frontieractivities.util.V1940CommandSuite.encodeCrossCommitteeSynergyJson(state.crossCommitteeSynergy))
        root.put("fiscalForecastAndVault", com.chadgeist.frontieractivities.util.V1940CommandSuite.encodeFiscalForecastAndVaultJson(state.fiscalForecastAndVault))
        root.put("accessibilityAndCockpit", com.chadgeist.frontieractivities.util.V1940CommandSuite.encodeAccessibilityAndCockpitJson(state.accessibilityAndCockpit))
        root.put("councilFederation", com.chadgeist.frontieractivities.util.V2000CommandSuite.encodeCouncilFederationJson(state.councilFederation))
        root.put("rollingCheckpoints", com.chadgeist.frontieractivities.util.V2000CommandSuite.encodeRollingCheckpointsArray(state.rollingCheckpoints))
        root.put("showCleanEventPhotos", state.showCleanEventPhotos)
        root.put("rataRangeCommand", com.chadgeist.frontieractivities.util.V2110CommandSuite.encodeRataConfigJson(state.rataRangeCommand))

        return root.toString(2)
    }

    private fun encodeScoreArray(scores: List<FirstAidPatrolScore>): JSONArray = JSONArray().apply {
        scores.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id)
                put("unitLabel", s.unitLabel)
                put("patrolName", s.patrolName)
                put("scenarioTitle", s.scenarioTitle)
                put("sceneSafety20", s.sceneSafety20)
                put("primarySkill40", s.primarySkill40)
                put("teamwork20", s.teamwork20)
                put("emsTransport20", s.emsTransport20)
                put("judgeNotes", s.judgeNotes)
                put("scoredAtDate", s.scoredAtDate)
            })
        }
    }

    private fun decodeScoreArray(pArr: JSONArray?): List<FirstAidPatrolScore> {
        if (pArr == null) return emptyList()
        return buildList {
            for (i in 0 until pArr.length()) {
                val o = pArr.optJSONObject(i) ?: continue
                add(
                    FirstAidPatrolScore(
                        id = o.optString("id", "fa-score-$i"),
                        unitLabel = o.optString("unitLabel", ""),
                        patrolName = o.optString("patrolName", ""),
                        scenarioTitle = o.optString("scenarioTitle", ""),
                        sceneSafety20 = o.optInt("sceneSafety20", 0),
                        primarySkill40 = o.optInt("primarySkill40", 0),
                        teamwork20 = o.optInt("teamwork20", 0),
                        emsTransport20 = o.optInt("emsTransport20", 0),
                        judgeNotes = o.optString("judgeNotes", ""),
                        scoredAtDate = o.optString("scoredAtDate", ""),
                    )
                )
            }
        }
    }

    fun decodeFromJson(raw: String): ActivitiesHubState {
        val baseline = createCleanBaselineState()
        val root = JSONObject(raw)

        val pObj = root.optJSONObject("profile")
        val profile = if (pObj != null) {
            ChairProfile(
                name = pObj.optString("name", baseline.profile.name),
                bsaId = pObj.optString("bsaId", baseline.profile.bsaId),
                roleTitle = pObj.optString("roleTitle", baseline.profile.roleTitle),
                districtName = pObj.optString("districtName", baseline.profile.districtName),
                councilName = pObj.optString("councilName", baseline.profile.councilName),
                councilAddress = pObj.optString("councilAddress", baseline.profile.councilAddress).let { addr ->
                    if (addr == "5027 Pottsville Pike, Reading, PA 19605") baseline.profile.councilAddress else addr
                },
                termYear = pObj.optString("termYear", baseline.profile.termYear),
                nominatingAppointedDate = pObj.optString("nominatingAppointedDate", ""),
            )
        } else {
            baseline.profile
        }

        val rawContacts = root.optJSONArray("leadershipContacts")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        LeadershipContact(
                            id = o.optString("id", "leader-$i"),
                            roleTitle = o.optString("roleTitle", ""),
                            relationship = o.optString("relationship", ""),
                            personName = o.optString("personName", ""),
                            phone = o.optString("phone", ""),
                            email = o.optString("email", ""),
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }
        }.orEmpty()
        val contacts = mergeAndEnrichLeadershipContacts(rawContacts)

        val rawSchemaVersion = root.optInt("schemaVersion", 5)
        val deletedActivityIds = root.optJSONArray("deletedActivityIds")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i, "").trim()
                    if (id.isNotBlank()) add(id)
                }
            }
        } ?: emptyList()

        val frontierUnits = root.optJSONArray("frontierUnits")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        DistrictUnitEntry(
                            id = o.optString("id", "unit-$i"),
                            unitLabel = o.optString("unitLabel", ""),
                            unitType = o.optString("unitType", "PACK"),
                        )
                    )
                }
            }
        } ?: baseline.frontierUnits

        val activities = root.optJSONArray("activities")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val checklist = o.optJSONArray("checklist")?.let { cArr ->
                        buildList {
                            for (j in 0 until cArr.length()) {
                                val co = cArr.optJSONObject(j) ?: continue
                                add(
                                    ChecklistTask(
                                        id = co.optString("id", "chk-$i-$j"),
                                        title = co.optString("title", ""),
                                        done = co.optBoolean("done", false),
                                    )
                                )
                            }
                        }
                    } ?: emptyList()

                    val runOfShow = o.optJSONArray("runOfShow")?.let { rArr ->
                        buildList {
                            for (j in 0 until rArr.length()) {
                                val ro = rArr.optJSONObject(j) ?: continue
                                add(
                                    RunOfShowBlock(
                                        id = ro.optString("id", "ros-$i-$j"),
                                        timeLabel = ro.optString("timeLabel", ""),
                                        title = ro.optString("title", ""),
                                        ownerRole = ro.optString("ownerRole", ""),
                                        done = ro.optBoolean("done", false),
                                    )
                                )
                            }
                        }
                    } ?: emptyList()

                    val participation = mutableMapOf<String, String>()
                    o.optJSONObject("unitParticipation")?.let { uObj ->
                        val keys = uObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            participation[k] = uObj.optString(k, UnitParticipationStage.NONE)
                        }
                    }

                    val safeChecks = o.optJSONArray("safePreflightChecks")?.let { sArr ->
                        buildList {
                            for (j in 0 until sArr.length()) {
                                val v = sArr.optString(j, "")
                                if (v.isNotBlank()) add(v)
                            }
                        }
                    } ?: emptyList()

                    val advancementTags = o.optJSONArray("advancementTags")?.let { aArr ->
                        buildList {
                            for (j in 0 until aArr.length()) {
                                val v = aArr.optString(j, "").trim()
                                if (v.isNotBlank()) add(v)
                            }
                        }
                    } ?: emptyList()

                    add(
                        DistrictActivity(
                            id = o.optString("id", "act-$i"),
                            title = o.optString("title", "District Activity"),
                            track = o.optString("track", ActivityTrack.CUB_SCOUTS),
                            categoryKey = o.optString("categoryKey", "CUSTOM"),
                            cycleYear = o.optInt("cycleYear", 2027),
                            seasonLabel = o.optString("seasonLabel", "Fall"),
                            targetDate = o.optString("targetDate", ""),
                            isOvernightEvent = o.optBoolean("isOvernightEvent", false),
                            dateLockStatus = o.optString("dateLockStatus", DateLockStatus.NEEDS_DATE),
                            councilSubmittedDate = o.optString("councilSubmittedDate", ""),
                            venue = o.optString("venue", ""),
                            registrationUrl = o.optString("registrationUrl", ""),
                            feePerYouth = o.optDouble("feePerYouth", 0.0),
                            fixedCostEstimate = o.optDouble("fixedCostEstimate", 0.0),
                            perScoutVariableCost = o.optDouble("perScoutVariableCost", 0.0),
                            expectedYouthForBudget = o.optInt("expectedYouthForBudget", 40),
                            leadMemberId = o.optString("leadMemberId", ""),
                            promoStage = o.optString("promoStage", PromoStage.NOT_STARTED),
                            promoNotes = o.optString("promoNotes", ""),
                            expectedUnits = o.optInt("expectedUnits", 0),
                            checkedInUnits = o.optInt("checkedInUnits", 0),
                            checkedInYouth = o.optInt("checkedInYouth", 0),
                            checkedInAdults = o.optInt("checkedInAdults", 0),
                            budgetIncome = o.optDouble("budgetIncome", 0.0),
                            budgetExpenses = o.optDouble("budgetExpenses", 0.0),
                            budgetNotes = o.optString("budgetNotes", ""),
                            unitParticipation = participation,
                            safePreflightChecks = safeChecks,
                            checklist = checklist,
                            runOfShow = runOfShow,
                            advancementTags = advancementTags,
                            packingListNotes = o.optString("packingListNotes", ""),
                            checkInLogisticsNotes = o.optString("checkInLogisticsNotes", ""),
                            aarKeep = o.optString("aarKeep", ""),
                            aarFix = o.optString("aarFix", ""),
                            aarNotes = o.optString("aarNotes", ""),
                            googleCalendarEventId = o.optString("googleCalendarEventId", ""),
                            deviceCalendarEventId = o.optLong("deviceCalendarEventId", 0L),
                            coverPhotoKey = o.optString("coverPhotoKey", "AUTO"),
                            coverPhotoDataUrl = o.optString("coverPhotoDataUrl", ""),
                        )
                    )
                }
            }
        } ?: baseline.activities

        val teamMembers = root.optJSONArray("teamMembers")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SupportTeamMember(
                            id = o.optString("id", "tm-$i"),
                            name = o.optString("name", ""),
                            focusTrack = o.optString("focusTrack", ActivityTrack.CUB_SCOUTS),
                            assignedActivityId = o.optString("assignedActivityId", ""),
                            roleTitle = o.optString("roleTitle", ""),
                            phone = o.optString("phone", ""),
                            email = o.optString("email", ""),
                            stage = o.optString("stage", TeamMemberStage.PROSPECT),
                            appointedDate = o.optString("appointedDate", ""),
                            radioChannel = o.optString("radioChannel", "Ch 1 HQ"),
                            arrivalTime = o.optString("arrivalTime", "7:45 AM"),
                            stationGearNotes = o.optString("stationGearNotes", ""),
                            notes = o.optString("notes", ""),
                            eventsServedCount = o.optInt("eventsServedCount", 0),
                            serviceHours = o.optInt("serviceHours", 0),
                            credentialTags = o.optJSONArray("credentialTags")?.let { tArr ->
                                buildList {
                                    for (j in 0 until tArr.length()) {
                                        val tag = tArr.optString(j, "").trim()
                                        if (tag.isNotBlank()) add(tag)
                                    }
                                }
                            } ?: emptyList(),
                            yptExpirationDate = o.optString("yptExpirationDate", ""),
                            specialtyCertExpirationDate = o.optString("specialtyCertExpirationDate", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val faObj = root.optJSONObject("firstAidMeet")
        val firstAidMeet = if (faObj != null) {
            val scenarios = faObj.optJSONArray("scenarios")?.let { sArr ->
                buildList {
                    for (i in 0 until sArr.length()) {
                        val s = sArr.optString(i, "")
                        if (s.isNotBlank()) add(s)
                    }
                }
            }?.takeIf { it.isNotEmpty() } ?: baseline.firstAidMeet.scenarios

            val importedMap = linkedMapOf<String, List<FirstAidPatrolScore>>()
            faObj.optJSONObject("importedStationScores")?.let { impObj ->
                val keys = impObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    importedMap[k] = decodeScoreArray(impObj.optJSONArray(k))
                }
            }

            val lrObj = faObj.optJSONObject("liveRoom")
            val liveRoom = if (lrObj != null) {
                com.chadgeist.frontieractivities.util.LiveMeetRoomState(
                    roomCode = lrObj.optString("roomCode", ""),
                    isOpen = lrObj.optBoolean("isOpen", false),
                    meetTitle = lrObj.optString("meetTitle", "Frontier District Fall First Aid Meet"),
                    lastSyncedIso = lrObj.optString("lastSyncedIso", ""),
                )
            } else {
                com.chadgeist.frontieractivities.util.LiveMeetRoomState()
            }

            FirstAidMeetState(
                stationName = faObj.optString("stationName", "Station 1"),
                problemDurationSec = faObj.optInt("problemDurationSec", 720),
                activeScenarioTitle = faObj.optString("activeScenarioTitle", scenarios.first()),
                scenarios = scenarios,
                patrolScores = decodeScoreArray(faObj.optJSONArray("patrolScores")),
                importedStationScores = importedMap,
                liveRoom = liveRoom,
            )
        } else {
            baseline.firstAidMeet
        }

        val dcObj = root.optJSONObject("derbyAndCheckIn")
        val derbyAndCheckIn = if (dcObj != null) {
            val checkIns = dcObj.optJSONArray("unitCheckIns")?.let { uArr ->
                buildList {
                    for (i in 0 until uArr.length()) {
                        val o = uArr.optJSONObject(i) ?: continue
                        add(
                            UnitEventCheckIn(
                                id = o.optString("id", "uci-$i"),
                                activityId = o.optString("activityId", ""),
                                unitLabel = o.optString("unitLabel", ""),
                                youthCount = o.optInt("youthCount", 0),
                                adultCount = o.optInt("adultCount", 0),
                                paidVerified = o.optBoolean("paidVerified", false),
                                twoDeepVerified = o.optBoolean("twoDeepVerified", true),
                            )
                        )
                    }
                }
            } ?: emptyList()

            val rankHeats = dcObj.optJSONArray("rankHeats")?.let { hArr ->
                buildList {
                    for (i in 0 until hArr.length()) {
                        val o = hArr.optJSONObject(i) ?: continue
                        add(
                            DerbyRankHeat(
                                id = o.optString("id", "dh-$i"),
                                rankLabel = o.optString("rankLabel", ""),
                                timeLabel = o.optString("timeLabel", ""),
                                status = o.optString("status", "QUEUED"),
                            )
                        )
                    }
                }
            }?.takeIf { it.isNotEmpty() } ?: defaultDerbyRankHeats()

            val awards = dcObj.optJSONArray("awards")?.let { aArr ->
                buildList {
                    for (i in 0 until aArr.length()) {
                        val o = aArr.optJSONObject(i) ?: continue
                        add(
                            DerbyAwardEntry(
                                id = o.optString("id", "aw-$i"),
                                awardTitle = o.optString("awardTitle", ""),
                                carNumber = o.optString("carNumber", ""),
                                unitLabel = o.optString("unitLabel", ""),
                            )
                        )
                    }
                }
            }?.takeIf { it.isNotEmpty() } ?: defaultDerbyAwards()

            val derbyCars = dcObj.optJSONArray("derbyCars")?.let { cArr ->
                buildList {
                    for (i in 0 until cArr.length()) {
                        val o = cArr.optJSONObject(i) ?: continue
                        add(
                            com.chadgeist.frontieractivities.util.DerbyCarEntry(
                                id = o.optString("id", "car-$i"),
                                carNumber = o.optString("carNumber", ""),
                                unitLabel = o.optString("unitLabel", "Pack"),
                                rankLabel = o.optString("rankLabel", "Bear"),
                                weightOz = o.optDouble("weightOz", 5.0),
                                passedInspection = o.optBoolean("passedInspection", true),
                            )
                        )
                    }
                }
            } ?: emptyList()

            val perfectNHeats = dcObj.optJSONArray("perfectNHeats")?.let { pArr ->
                buildList {
                    for (i in 0 until pArr.length()) {
                        val o = pArr.optJSONObject(i) ?: continue
                        val lanes = o.optJSONArray("lanes")?.let { lArr ->
                            buildList {
                                for (j in 0 until lArr.length()) {
                                    val lo = lArr.optJSONObject(j) ?: continue
                                    add(
                                        com.chadgeist.frontieractivities.util.DerbyHeatLaneResult(
                                            laneNumber = lo.optInt("laneNumber", j + 1),
                                            carNumber = lo.optString("carNumber", ""),
                                            finishPlace = lo.optInt("finishPlace", 0),
                                            elapsedSec = lo.optDouble("elapsedSec", 0.0),
                                        )
                                    )
                                }
                            }
                        } ?: emptyList()
                        add(
                            com.chadgeist.frontieractivities.util.DerbyPerfectNHeat(
                                heatNumber = o.optInt("heatNumber", i + 1),
                                lanes = lanes,
                                completed = o.optBoolean("completed", false),
                            )
                        )
                    }
                }
            } ?: emptyList()

            DerbyAndCheckInState(
                carsPassedInspection = dcObj.optInt("carsPassedInspection", 0),
                carsInPitRepair = dcObj.optInt("carsInPitRepair", 0),
                heatsCompleted = dcObj.optInt("heatsCompleted", 0),
                currentHeatLabel = dcObj.optString("currentHeatLabel", "Scale & Inspection Open"),
                unitCheckIns = checkIns,
                rankHeats = rankHeats,
                awards = awards,
                derbyCars = derbyCars,
                perfectNHeats = perfectNHeats,
                lastWeatherHoldEpochMs = dcObj.optLong("lastWeatherHoldEpochMs", 0L),
            )
        } else {
            baseline.derbyAndCheckIn
        }

        val gearTotes = root.optJSONArray("gearTotes")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        EventGearTote(
                            id = o.optString("id", "tote-$i"),
                            label = o.optString("label", ""),
                            category = o.optString("category", "Gear"),
                            status = o.optString("status", GearToteStatus.STORED_READY),
                            holderOrLocation = o.optString("holderOrLocation", ""),
                            inspectionKind = o.optString("inspectionKind", ""),
                            lastInspectedDate = o.optString("lastInspectedDate", ""),
                            expirationOrCalibrationDate = o.optString("expirationOrCalibrationDate", ""),
                            inspectionNotes = o.optString("inspectionNotes", ""),
                        )
                    )
                }
            }
        } ?: baseline.gearTotes

        val medicalScenarios = root.optJSONArray("medicalScenarios")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.MedicalScenarioCard(
                            id = o.optString("id", "sc-${i + 1}"),
                            title = o.optString("title", ""),
                            prompt = o.optString("prompt", ""),
                            moulage = o.optString("moulage", ""),
                            supplies = o.optString("supplies", ""),
                            rubricKey = o.optString("rubricKey", ""),
                        )
                    )
                }
            }
        }?.takeIf { it.isNotEmpty() } ?: baseline.medicalScenarios

        val venueDirectory = root.optJSONArray("venueDirectory")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "ven-$i")
                    val rawName = o.optString("name", "")
                    val defaultHmc = baseline.venueDirectory.firstOrNull { it.id == "ven-hmc" }
                    if (id == "ven-hmc" && rawName == "Hawk Mountain Council Service Center" && defaultHmc != null) {
                        add(defaultHmc)
                    } else {
                        add(
                            com.chadgeist.frontieractivities.util.VenuePlaybook(
                                id = id,
                                name = rawName,
                                address = o.optString("address", ""),
                                capacity = o.optString("capacity", ""),
                                rainBackup = o.optString("rainBackup", ""),
                                coiNotes = o.optString("coiNotes", ""),
                                nearestEr = o.optString("nearestEr", ""),
                                notes = o.optString("notes", ""),
                            )
                        )
                    }
                }
            }
        }?.takeIf { it.isNotEmpty() } ?: baseline.venueDirectory

        val rotObj = root.optJSONObject("rotationConfig")
        val rotationConfig = if (rotObj != null) {
            val stNames = rotObj.optJSONArray("stationNames")?.let { sArr ->
                buildList {
                    for (i in 0 until sArr.length()) {
                        val s = sArr.optString(i, "").trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }?.takeIf { it.isNotEmpty() } ?: baseline.rotationConfig.stationNames

            val grpNames = rotObj.optJSONArray("groupLabels")?.let { gArr ->
                buildList {
                    for (i in 0 until gArr.length()) {
                        val g = gArr.optString(i, "").trim()
                        if (g.isNotBlank()) add(g)
                    }
                }
            }?.takeIf { it.isNotEmpty() } ?: baseline.rotationConfig.groupLabels

            com.chadgeist.frontieractivities.util.RotationMatrixConfig(
                stationNames = stNames,
                groupLabels = grpNames,
                startClock = rotObj.optString("startClock", "9:45 AM"),
                blockMinutes = rotObj.optInt("blockMinutes", 25),
                passingMinutes = rotObj.optInt("passingMinutes", 5),
                activePeriodNumber = rotObj.optInt("activePeriodNumber", 1),
            )
        } else {
            baseline.rotationConfig
        }

        val procurementItems = root.optJSONArray("procurementItems")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.ProcurementItem(
                            id = o.optString("id", "proc-$i"),
                            title = o.optString("title", ""),
                            activityCategory = o.optString("activityCategory", "ALL"),
                            specNotes = o.optString("specNotes", ""),
                            neededQuantity = o.optInt("neededQuantity", 0),
                            onHandCarryover = o.optInt("onHandCarryover", 0),
                            unitCost = o.optDouble("unitCost", 0.0),
                            artworkCutoffDays = o.optInt("artworkCutoffDays", 45),
                            status = o.optString("status", com.chadgeist.frontieractivities.util.ProcurementStatus.SPEC_DRAFT),
                        )
                    )
                }
            }
        } ?: baseline.procurementItems

        val venueMapPins = root.optJSONArray("venueMapPins")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.VenueMapPin(
                            id = o.optString("id", "pin-$i"),
                            venueId = o.optString("venueId", "ven-hmsr"),
                            label = o.optString("label", ""),
                            category = o.optString("category", "STATION"),
                            xPct = o.optDouble("xPct", 0.5).toFloat(),
                            yPct = o.optDouble("yPct", 0.5).toFloat(),
                        )
                    )
                }
            }
        }?.takeIf { it.isNotEmpty() } ?: baseline.venueMapPins

        val expenseLedger = root.optJSONArray("expenseLedger")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.ExpenseLedgerItem(
                            id = o.optString("id", "exp-$i"),
                            activityId = o.optString("activityId", ""),
                            date = o.optString("date", ""),
                            category = o.optString("category", "Program Supplies"),
                            description = o.optString("description", ""),
                            payee = o.optString("payee", ""),
                            amount = o.optDouble("amount", 0.0),
                            receiptRef = o.optString("receiptRef", ""),
                            reimbursed = o.optBoolean("reimbursed", false),
                            receiptThumbPath = o.optString("receiptThumbPath", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val pebObj = root.optJSONObject("publicEventBoard")
        val publicEventBoard = if (pebObj != null) {
            com.chadgeist.frontieractivities.util.PublicEventBoardState(
                boardCode = pebObj.optString("boardCode", ""),
                isLive = pebObj.optBoolean("isLive", false),
                focusedActivityId = pebObj.optString("focusedActivityId", ""),
                lastBroadcastIso = pebObj.optString("lastBroadcastIso", ""),
            )
        } else {
            com.chadgeist.frontieractivities.util.PublicEventBoardState()
        }

        val safetyIncidents = root.optJSONArray("safetyIncidents")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.SafetyIncidentEntry(
                            id = o.optString("id", "inc-$i"),
                            caseCode = o.optString("caseCode", "FA-0${i + 1}"),
                            activityId = o.optString("activityId", ""),
                            timestampLabel = o.optString("timestampLabel", ""),
                            locationBay = o.optString("locationBay", ""),
                            personGroup = o.optString("personGroup", "YOUTH"),
                            severity = o.optString("severity", com.chadgeist.frontieractivities.util.IncidentSeverity.FIRST_AID_ONLY),
                            summary = o.optString("summary", ""),
                            actionTaken = o.optString("actionTaken", ""),
                            hazardResolved = o.optBoolean("hazardResolved", true),
                        )
                    )
                }
            }
        } ?: emptyList()

        val vsbObj = root.optJSONObject("volunteerShiftBoard")
        val volunteerShiftBoard = if (vsbObj != null) {
            val shifts = vsbObj.optJSONArray("shifts")?.let { sArr ->
                buildList {
                    for (i in 0 until sArr.length()) {
                        val o = sArr.optJSONObject(i) ?: continue
                        add(
                            com.chadgeist.frontieractivities.util.VolunteerShiftSlot(
                                id = o.optString("id", "sh-$i"),
                                roleTitle = o.optString("roleTitle", ""),
                                stationLabel = o.optString("stationLabel", ""),
                                timeWindow = o.optString("timeWindow", ""),
                                focusTrack = o.optString("focusTrack", ActivityTrack.CUB_SCOUTS),
                                neededCount = o.optInt("neededCount", 1),
                                filledCount = o.optInt("filledCount", 0),
                            )
                        )
                    }
                }
            }?.takeIf { it.isNotEmpty() } ?: com.chadgeist.frontieractivities.util.V700CommandSuite.defaultVolunteerShifts()

            val claims = vsbObj.optJSONArray("pendingClaims")?.let { cArr ->
                buildList {
                    for (i in 0 until cArr.length()) {
                        val o = cArr.optJSONObject(i) ?: continue
                        add(
                            com.chadgeist.frontieractivities.util.VolunteerShiftClaim(
                                id = o.optString("id", "cl-$i"),
                                shiftId = o.optString("shiftId", ""),
                                shiftTitle = o.optString("shiftTitle", ""),
                                volunteerName = o.optString("volunteerName", ""),
                                unitAffiliation = o.optString("unitAffiliation", ""),
                                credentialTagsCsv = o.optString("credentialTagsCsv", "YPT"),
                                yptExpirationDate = o.optString("yptExpirationDate", ""),
                                contactNote = o.optString("contactNote", ""),
                                updatedAt = o.optString("updatedAt", ""),
                                approvedIntoTeam = o.optBoolean("approvedIntoTeam", false),
                            )
                        )
                    }
                }
            } ?: emptyList()

            com.chadgeist.frontieractivities.util.VolunteerShiftBoardState(
                boardCode = vsbObj.optString("boardCode", ""),
                isOpen = vsbObj.optBoolean("isOpen", false),
                focusedActivityId = vsbObj.optString("focusedActivityId", ""),
                lastSyncedIso = vsbObj.optString("lastSyncedIso", ""),
                shifts = shifts,
                pendingClaims = claims,
            )
        } else {
            com.chadgeist.frontieractivities.util.VolunteerShiftBoardState()
        }

        val klObj = root.optJSONObject("klondikeDerby")
        val klondikeDerby = if (klObj != null) {
            val towns = klObj.optJSONArray("towns")?.let { tArr ->
                buildList {
                    for (i in 0 until tArr.length()) {
                        val t = tArr.optString(i, "").trim()
                        if (t.isNotBlank()) add(t)
                    }
                }
            }?.takeIf { it.isNotEmpty() } ?: com.chadgeist.frontieractivities.util.V700CommandSuite.defaultKlondikeTowns()

            val runs = klObj.optJSONArray("patrolRuns")?.let { rArr ->
                buildList {
                    for (i in 0 until rArr.length()) {
                        val o = rArr.optJSONObject(i) ?: continue
                        val checkedItems = o.optJSONArray("checkedSledItems")?.let { ciArr ->
                            buildList {
                                for (j in 0 until ciArr.length()) {
                                    val cid = ciArr.optString(j, "")
                                    if (cid.isNotBlank()) add(cid)
                                }
                            }
                        } ?: emptyList()
                        val townMap = linkedMapOf<String, Int>()
                        o.optJSONObject("townSkillPoints")?.let { tm ->
                            val keys = tm.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                townMap[k] = tm.optInt(k, 0)
                            }
                        }
                        add(
                            com.chadgeist.frontieractivities.util.KlondikePatrolRun(
                                id = o.optString("id", "kl-$i"),
                                unitLabel = o.optString("unitLabel", "Troop"),
                                patrolName = o.optString("patrolName", "Patrol"),
                                sledInspectionPoints = o.optInt("sledInspectionPoints", checkedItems.size * 2),
                                checkedSledItems = checkedItems,
                                townSkillPoints = townMap,
                                goldNuggetsBonus = o.optInt("goldNuggetsBonus", 0),
                                sledRaceElapsedSec = o.optInt("sledRaceElapsedSec", 0),
                                mayorNotes = o.optString("mayorNotes", ""),
                            )
                        )
                    }
                }
            } ?: emptyList()

            com.chadgeist.frontieractivities.util.KlondikeDerbyState(
                meetTitle = klObj.optString("meetTitle", "Frontier District Klondike Derby & Camporee"),
                towns = towns,
                patrolRuns = runs,
            )
        } else {
            com.chadgeist.frontieractivities.util.KlondikeDerbyState()
        }

        val spObj = root.optJSONObject("cubSpringDerby")
        val cubSpringDerby = if (spObj != null) {
            val entries = spObj.optJSONArray("entries")?.let { eArr ->
                buildList {
                    for (i in 0 until eArr.length()) {
                        val o = eArr.optJSONObject(i) ?: continue
                        add(
                            com.chadgeist.frontieractivities.util.SpringCraftEntry(
                                id = o.optString("id", "sp-$i"),
                                craftNumber = o.optString("craftNumber", ""),
                                unitLabel = o.optString("unitLabel", "Pack"),
                                rankLabel = o.optString("rankLabel", "Wolf"),
                                wins = o.optInt("wins", 0),
                                losses = o.optInt("losses", 0),
                                bestMetric = o.optDouble("bestMetric", 0.0),
                            )
                        )
                    }
                }
            } ?: emptyList()

            val matches = spObj.optJSONArray("matches")?.let { mArr ->
                buildList {
                    for (i in 0 until mArr.length()) {
                        val o = mArr.optJSONObject(i) ?: continue
                        add(
                            com.chadgeist.frontieractivities.util.SpringBracketMatch(
                                matchNumber = o.optInt("matchNumber", i + 1),
                                roundNumber = o.optInt("roundNumber", 1),
                                bracketSide = o.optString("bracketSide", "WINNERS"),
                                craftA = o.optString("craftA", ""),
                                craftB = o.optString("craftB", ""),
                                winnerCraft = o.optString("winnerCraft", ""),
                            )
                        )
                    }
                }
            } ?: emptyList()

            com.chadgeist.frontieractivities.util.CubSpringDerbyState(
                eventMode = spObj.optString("eventMode", com.chadgeist.frontieractivities.util.SpringEventMode.RAINGUTTER_REGATTA),
                entries = entries,
                matches = matches,
            )
        } else {
            com.chadgeist.frontieractivities.util.CubSpringDerbyState()
        }

        val unitBoardSubmissions = root.optJSONArray("unitBoardSubmissions")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.UnitBoardSubmission(
                            id = o.optString("id", "ubs-$i"),
                            submissionType = o.optString("submissionType", "GATE_CHECKIN"),
                            unitLabel = o.optString("unitLabel", ""),
                            youthCount = o.optInt("youthCount", 0),
                            adultCount = o.optInt("adultCount", 0),
                            dietarySummary = o.optString("dietarySummary", ""),
                            ratingStars = o.optInt("ratingStars", 0),
                            aarKeep = o.optString("aarKeep", ""),
                            aarFix = o.optString("aarFix", ""),
                            updatedAt = o.optString("updatedAt", ""),
                            appliedToActivity = o.optBoolean("appliedToActivity", false),
                        )
                    )
                }
            }
        } ?: emptyList()

        val tacticalDispatches = root.optJSONArray("tacticalDispatches")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.TacticalDispatchAlert(
                            id = o.optString("id", "disp-$i"),
                            kind = o.optString("kind", "TRACK_READY"),
                            zoneLabel = o.optString("zoneLabel", "HQ"),
                            message = o.optString("message", ""),
                            timestampLabel = o.optString("timestampLabel", ""),
                            epochMs = o.optLong("epochMs", 0L),
                            resolved = o.optBoolean("resolved", false),
                        )
                    )
                }
            }
        } ?: emptyList()

        val lastFieldhouseSyncIso = root.optString("lastFieldhouseSyncIso", "")

        val dayCampSupport = root.optJSONArray("dayCampSupport")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        DayCampSupportItem(
                            id = o.optString("id", "dc-$i"),
                            title = o.optString("title", ""),
                            category = o.optString("category", "ACTIVITY_STATION"),
                            neededCount = o.optInt("neededCount", 1),
                            filledCount = o.optInt("filledCount", 0),
                            assignedSummary = o.optString("assignedSummary", ""),
                            status = o.optString("status", "OPEN"),
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }
        } ?: baseline.dayCampSupport

        val meetingNotes = root.optJSONArray("meetingNotes")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        MeetingNote(
                            id = o.optString("id", "mn-$i"),
                            cadenceType = o.optString("cadenceType", MeetingCadence.COUNCIL_ACTIVITIES),
                            date = o.optString("date", ""),
                            summary = o.optString("summary", ""),
                            decisions = o.optString("decisions", ""),
                            followUp = o.optString("followUp", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val actionItems = root.optJSONArray("actionItems")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        CommitteeActionItem(
                            id = o.optString("id", "ai-$i"),
                            title = o.optString("title", ""),
                            ownerLabel = o.optString("ownerLabel", "Chad Geist"),
                            dueDate = o.optString("dueDate", ""),
                            done = o.optBoolean("done", false),
                        )
                    )
                }
            }
        } ?: baseline.actionItems

        val termChecklist = root.optJSONArray("termChecklist")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        TermChecklistItem(
                            id = o.optString("id", "tc-$i"),
                            title = o.optString("title", ""),
                            done = o.optBoolean("done", false),
                        )
                    )
                }
            }
        }?.takeIf { it.isNotEmpty() } ?: baseline.termChecklist

        val facilityRequests = root.optJSONArray("facilityRequests")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.FacilityCoiRequestEntry(
                            id = o.optString("id", "fac-$i"),
                            activityId = o.optString("activityId", ""),
                            activityTitle = o.optString("activityTitle", ""),
                            eventDate = o.optString("eventDate", ""),
                            requestKind = o.optString("requestKind", com.chadgeist.frontieractivities.util.FacilityRequestKind.HMSR_CAMP_FACILITY),
                            facilityOrHolderName = o.optString("facilityOrHolderName", ""),
                            holderAddress = o.optString("holderAddress", ""),
                            setupWindow = o.optString("setupWindow", "7:00 AM – 3:00 PM"),
                            rangesAndAreas = o.optString("rangesAndAreas", ""),
                            estimatedHeadcount = o.optInt("estimatedHeadcount", 60),
                            stcaOrRangeLead = o.optString("stcaOrRangeLead", ""),
                            status = o.optString("status", com.chadgeist.frontieractivities.util.FacilityRequestStatus.DRAFT),
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val gearLoans = root.optJSONArray("gearLoans")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.GearLoanEntry(
                            id = o.optString("id", "gl-$i"),
                            gearName = o.optString("gearName", ""),
                            borrowerUnit = o.optString("borrowerUnit", ""),
                            borrowerContactName = o.optString("borrowerContactName", ""),
                            borrowerPhone = o.optString("borrowerPhone", ""),
                            borrowerEmail = o.optString("borrowerEmail", ""),
                            checkoutDate = o.optString("checkoutDate", ""),
                            dueBackDate = o.optString("dueBackDate", ""),
                            returnedDate = o.optString("returnedDate", ""),
                            conditionNotes = o.optString("conditionNotes", ""),
                            photoDataUrl = o.optString("photoDataUrl", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val voiceFieldMemos = root.optJSONArray("voiceFieldMemos")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.VoiceFieldMemo(
                            id = o.optString("id", "vm-$i"),
                            transcript = o.optString("transcript", ""),
                            targetBucket = o.optString("targetBucket", com.chadgeist.frontieractivities.util.VoiceMemoBucket.ACTION_ITEM),
                            orgSection = o.optString("orgSection", "FRONTIER_DISTRICT"),
                            linkedActivityId = o.optString("linkedActivityId", ""),
                            sourceDevice = o.optString("sourceDevice", "PIXEL_PHONE"),
                            createdAtLabel = o.optString("createdAtLabel", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val customCompetitions = root.optJSONArray("customCompetitions")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val crits = o.optJSONArray("criteria")?.let { cArr ->
                        buildList {
                            for (j in 0 until cArr.length()) {
                                val co = cArr.optJSONObject(j) ?: continue
                                add(
                                    com.chadgeist.frontieractivities.util.CustomCompCriterion(
                                        id = co.optString("id", "c${j + 1}"),
                                        label = co.optString("label", "Criterion ${j + 1}"),
                                        maxPoints = co.optInt("maxPoints", 25),
                                    )
                                )
                            }
                        }
                    }?.takeIf { it.isNotEmpty() } ?: com.chadgeist.frontieractivities.util.CustomCompetition("tmp", "").criteria

                    val entries = o.optJSONArray("entries")?.let { eArr ->
                        buildList {
                            for (j in 0 until eArr.length()) {
                                val eo = eArr.optJSONObject(j) ?: continue
                                val sMap = mutableMapOf<String, Int>()
                                eo.optJSONObject("scoresByCriterionId")?.let { sObj ->
                                    val ks = sObj.keys()
                                    while (ks.hasNext()) {
                                        val k = ks.next()
                                        sMap[k] = sObj.optInt(k, 0)
                                    }
                                }
                                add(
                                    com.chadgeist.frontieractivities.util.CustomCompEntry(
                                        id = eo.optString("id", "ce-$i-$j"),
                                        unitLabel = eo.optString("unitLabel", ""),
                                        teamOrDenName = eo.optString("teamOrDenName", ""),
                                        scoresByCriterionId = sMap,
                                        judgeNotes = eo.optString("judgeNotes", ""),
                                    )
                                )
                            }
                        }
                    } ?: emptyList()

                    add(
                        com.chadgeist.frontieractivities.util.CustomCompetition(
                            id = o.optString("id", "cc-$i"),
                            title = o.optString("title", "Frontier Competition"),
                            track = o.optString("track", ActivityTrack.SCOUTS_BSA),
                            linkedActivityId = o.optString("linkedActivityId", ""),
                            criteria = crits,
                            entries = entries,
                        )
                    )
                }
            }
        } ?: emptyList()

        val lostAndFoundItems = root.optJSONArray("lostAndFoundItems")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.LostAndFoundItem(
                            id = o.optString("id", "lf-$i"),
                            itemCode = o.optString("itemCode", "LF-${"%02d".format(i + 1)}"),
                            activityId = o.optString("activityId", ""),
                            description = o.optString("description", ""),
                            foundAtZone = o.optString("foundAtZone", "Station Area"),
                            pickupLocation = o.optString("pickupLocation", "HQ Check-In Canopy"),
                            claimedByUnit = o.optString("claimedByUnit", ""),
                            isClaimed = o.optBoolean("isClaimed", false),
                            photoDataUrl = o.optString("photoDataUrl", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val gateDeposits = root.optJSONArray("gateDeposits")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val checksList = o.optJSONArray("checks")?.let { cArr ->
                        buildList {
                            for (j in 0 until cArr.length()) {
                                val co = cArr.optJSONObject(j) ?: continue
                                add(
                                    com.chadgeist.frontieractivities.util.GateDepositCheckItem(
                                        id = co.optString("id", "chk-$i-$j"),
                                        unitLabel = co.optString("unitLabel", ""),
                                        checkNumber = co.optString("checkNumber", ""),
                                        amount = co.optDouble("amount", 0.0),
                                        memo = co.optString("memo", ""),
                                    )
                                )
                            }
                        }
                    } ?: emptyList()
                    add(
                        com.chadgeist.frontieractivities.util.EventGateDepositEnvelope(
                            id = o.optString("id", "dep-$i"),
                            activityId = o.optString("activityId", ""),
                            prepaidBlackPugYouth = o.optInt("prepaidBlackPugYouth", 0),
                            prepaidBlackPugAdults = o.optInt("prepaidBlackPugAdults", 0),
                            prepaidBlackPugAmount = o.optDouble("prepaidBlackPugAmount", 0.0),
                            walkInYouthCount = o.optInt("walkInYouthCount", 0),
                            walkInAdultCount = o.optInt("walkInAdultCount", 0),
                            walkInYouthFee = o.optDouble("walkInYouthFee", 0.0),
                            walkInAdultFee = o.optDouble("walkInAdultFee", 0.0),
                            cashBills20 = o.optInt("cashBills20", 0),
                            cashBills10 = o.optInt("cashBills10", 0),
                            cashBills5 = o.optInt("cashBills5", 0),
                            cashBills1 = o.optInt("cashBills1", 0),
                            cashCoinsTotal = o.optDouble("cashCoinsTotal", 0.0),
                            checks = checksList,
                            preparerName = o.optString("preparerName", "Chad D. Geist"),
                            verifierTwoDeepName = o.optString("verifierTwoDeepName", ""),
                            envelopeSealCode = o.optString("envelopeSealCode", ""),
                            notes = o.optString("notes", ""),
                            closedOutAtIso = o.optString("closedOutAtIso", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val csvImportSnapshots = root.optJSONArray("csvImportSnapshots")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uList = o.optJSONArray("units")?.let { uArr ->
                        buildList {
                            for (j in 0 until uArr.length()) {
                                val u = uArr.optString(j, "").trim()
                                if (u.isNotBlank()) add(u)
                            }
                        }
                    } ?: emptyList()
                    val hcMap = linkedMapOf<String, Int>()
                    o.optJSONObject("unitHeadcounts")?.let { hObj ->
                        val ks = hObj.keys()
                        while (ks.hasNext()) {
                            val k = ks.next()
                            hcMap[k] = hObj.optInt(k, 0)
                        }
                    }
                    val dfMap = linkedMapOf<String, Int>()
                    o.optJSONObject("dietaryFlags")?.let { dObj ->
                        val ks = dObj.keys()
                        while (ks.hasNext()) {
                            val k = ks.next()
                            dfMap[k] = dObj.optInt(k, 0)
                        }
                    }
                    add(
                        com.chadgeist.frontieractivities.util.CsvSnapshotHistory(
                            activityId = o.optString("activityId", ""),
                            importedAtIso = o.optString("importedAtIso", ""),
                            units = uList,
                            unitHeadcounts = hcMap,
                            youthCount = o.optInt("youthCount", 0),
                            adultCount = o.optInt("adultCount", 0),
                            dietaryFlags = dfMap,
                        )
                    )
                }
            }
        } ?: emptyList()

        val orgCalendarRouting = root.optJSONObject("orgCalendarRouting")?.let { ro ->
            com.chadgeist.frontieractivities.util.OrgCalendarRoutingConfig(
                cubScoutsDeviceCalId = ro.optLong("cubScoutsDeviceCalId", 0L),
                cubScoutsWebCalId = ro.optString("cubScoutsWebCalId", "primary"),
                cubScoutsCalLabel = ro.optString("cubScoutsCalLabel", ""),
                scoutsBsaDeviceCalId = ro.optLong("scoutsBsaDeviceCalId", 0L),
                scoutsBsaWebCalId = ro.optString("scoutsBsaWebCalId", "primary"),
                scoutsBsaCalLabel = ro.optString("scoutsBsaCalLabel", ""),
                dayCampDeviceCalId = ro.optLong("dayCampDeviceCalId", 0L),
                dayCampWebCalId = ro.optString("dayCampWebCalId", "primary"),
                dayCampCalLabel = ro.optString("dayCampCalLabel", ""),
                frontierDistrictDeviceCalId = ro.optLong("frontierDistrictDeviceCalId", 0L),
                frontierDistrictWebCalId = ro.optString("frontierDistrictWebCalId", "primary"),
                frontierDistrictCalLabel = ro.optString("frontierDistrictCalLabel", ""),
            )
        } ?: com.chadgeist.frontieractivities.util.OrgCalendarRoutingConfig()

        val safeRangeSignOffs = root.optJSONArray("safeRangeSignOffs")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val keys = o.optJSONArray("checkedItemKeys")?.let { kArr ->
                        buildList {
                            for (j in 0 until kArr.length()) {
                                val k = kArr.optString(j, "").trim()
                                if (k.isNotBlank()) add(k)
                            }
                        }
                    } ?: emptyList()
                    add(
                        com.chadgeist.frontieractivities.util.SafeRangePreflightRecord(
                            id = o.optString("id", "sr-$i"),
                            activityId = o.optString("activityId", ""),
                            discipline = o.optString("discipline", com.chadgeist.frontieractivities.util.SafeRangeDiscipline.ARCHERY),
                            rangemasterOrLeadName = o.optString("rangemasterOrLeadName", ""),
                            credentialOrCertNote = o.optString("credentialOrCertNote", ""),
                            verifierTwoDeepName = o.optString("verifierTwoDeepName", ""),
                            bayCount = o.optInt("bayCount", 8),
                            checkedItemKeys = keys,
                            notes = o.optString("notes", ""),
                            signedOffAtIso = o.optString("signedOffAtIso", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val shelterRollCalls = root.optJSONArray("shelterRollCalls")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val label = o.optString("unitLabel", "").trim()
                    if (label.isBlank()) continue
                    add(
                        com.chadgeist.frontieractivities.util.ShelterAccountabilityEntry(
                            id = o.optString("id", "shrc-$i"),
                            activityId = o.optString("activityId", ""),
                            unitLabel = label,
                            youthCount = o.optInt("youthCount", 0),
                            adultCount = o.optInt("adultCount", 0),
                            shelterZone = o.optString("shelterZone", "Main Shelter"),
                            accountedFor = o.optBoolean("accountedFor", false),
                            checkedAtLabel = o.optString("checkedAtLabel", ""),
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val siteCapacityZones = root.optJSONArray("siteCapacityZones")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val zName = o.optString("zoneName", "").trim()
                    if (zName.isBlank()) continue
                    val assigned = o.optJSONArray("assignedUnits")?.let { aArr ->
                        buildList {
                            for (j in 0 until aArr.length()) {
                                val ao = aArr.optJSONObject(j) ?: continue
                                val uLab = ao.optString("unitLabel", "").trim()
                                if (uLab.isBlank()) continue
                                add(
                                    com.chadgeist.frontieractivities.util.AssignedZoneUnit(
                                        unitLabel = uLab,
                                        headcount = ao.optInt("headcount", 0),
                                        notes = ao.optString("notes", ""),
                                    )
                                )
                            }
                        }
                    } ?: emptyList()
                    add(
                        com.chadgeist.frontieractivities.util.SiteCapacityZone(
                            id = o.optString("id", "zone-$i"),
                            activityId = o.optString("activityId", ""),
                            zoneName = zName,
                            zoneKind = o.optString("zoneKind", com.chadgeist.frontieractivities.util.SiteZoneKind.CAMPSITE),
                            maxHeadcount = o.optInt("maxHeadcount", 30),
                            assignedUnits = assigned,
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val eapCards = root.optJSONArray("eapCards")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        com.chadgeist.frontieractivities.util.EmergencyActionPlanConfig(
                            id = o.optString("id", "eap-$i"),
                            activityId = o.optString("activityId", ""),
                            venueOverrideName = o.optString("venueOverrideName", ""),
                            emsGateDropInstructions = o.optString("emsGateDropInstructions", ""),
                            severeWeatherShelterZone = o.optString("severeWeatherShelterZone", ""),
                            healthOfficerName = o.optString("healthOfficerName", ""),
                            healthOfficerPhone = o.optString("healthOfficerPhone", ""),
                            radioMedicalChannel = o.optString("radioMedicalChannel", "FRS/GMRS Ch 3 • Medical / Safety"),
                            customNotes = o.optString("customNotes", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val derbyPitQueue = root.optJSONArray("derbyPitQueue")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    com.chadgeist.frontieractivities.util.V1200CommandSuite.decodeDerbyPitItemJson(o, i)?.let { add(it) }
                }
            }
        } ?: emptyList()

        val orienteeringConfig = root.optJSONObject("orienteeringConfig")?.let { o ->
            com.chadgeist.frontieractivities.util.OrienteeringCourseConfig(
                courseTitle = o.optString("courseTitle", "Frontier Compass & Trail Orienteering Course"),
                staggerIntervalMinutes = o.optInt("staggerIntervalMinutes", 3).coerceIn(1, 30),
                totalCheckpoints = o.optInt("totalCheckpoints", 6).coerceIn(1, 30),
                bonusSecPerCheckpoint = o.optInt("bonusSecPerCheckpoint", 60).coerceIn(0, 600),
                penaltySecPerMiss = o.optInt("penaltySecPerMiss", 120).coerceIn(0, 900),
            )
        } ?: com.chadgeist.frontieractivities.util.OrienteeringCourseConfig()

        val orienteeringRuns = root.optJSONArray("orienteeringRuns")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    com.chadgeist.frontieractivities.util.V1200CommandSuite.decodeOrienteeringRunJson(o, i)?.let { add(it) }
                }
            }
        } ?: emptyList()

        val supplyBurnLog = root.optJSONArray("supplyBurnLog")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("itemName", "").trim()
                    if (name.isBlank()) continue
                    add(
                        com.chadgeist.frontieractivities.util.SupplyBurnRateItem(
                            id = o.optString("id", "sbr-$i"),
                            activityId = o.optString("activityId", ""),
                            itemName = name,
                            category = o.optString("category", com.chadgeist.frontieractivities.util.SupplyBurnCategory.GENERAL_STATION),
                            unitOfMeasure = o.optString("unitOfMeasure", "ea"),
                            qtyPacked = o.optInt("qtyPacked", 0).coerceAtLeast(0),
                            qtyRemaining = o.optInt("qtyRemaining", 0).coerceAtLeast(0),
                            unitCost = o.optDouble("unitCost", 0.0).coerceAtLeast(0.0),
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }
        } ?: emptyList()

        val coLeadBoard = com.chadgeist.frontieractivities.util.V1300CommandSuite.decodeCoLeadBoardJson(
            root.optJSONObject("coLeadBoard")
        )

        val unitOutreachLogs = root.optJSONArray("unitOutreachLogs")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    com.chadgeist.frontieractivities.util.V1300CommandSuite.decodeOutreachLogJson(o, i)?.let { add(it) }
                }
            }
        } ?: emptyList()

        val crossoverBridges = root.optJSONArray("crossoverBridges")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    com.chadgeist.frontieractivities.util.V1300CommandSuite.decodeCrossoverBridgeJson(o, i)?.let { add(it) }
                }
            }
        } ?: emptyList()

        val patchQuoteSheets = com.chadgeist.frontieractivities.util.V1400CommandSuite.decodePatchQuotesArray(
            root.optJSONArray("patchQuoteSheets")
        )
        val inKindSponsorships = com.chadgeist.frontieractivities.util.V1400CommandSuite.decodeInKindArray(
            root.optJSONArray("inKindSponsorships")
        )
        val vehicleLoadManifest = com.chadgeist.frontieractivities.util.V1400CommandSuite.decodeVehicleLoadArray(
            root.optJSONArray("vehicleLoadManifest")
        )
        val carryoverCredits = com.chadgeist.frontieractivities.util.V1400CommandSuite.decodeCarryoverArray(
            root.optJSONArray("carryoverCredits")
        )
        val mileageLogs = com.chadgeist.frontieractivities.util.V1400CommandSuite.decodeMileageArray(
            root.optJSONArray("mileageLogs")
        )
        val lntCheckouts = com.chadgeist.frontieractivities.util.V1600CommandSuite.decodeLntCheckoutsArray(
            root.optJSONArray("lntCheckouts")
        )
        val parkingTraffic = com.chadgeist.frontieractivities.util.V1600CommandSuite.decodeParkingTrafficJson(
            root.optJSONObject("parkingTraffic")
        )
        val gymTvSignage = com.chadgeist.frontieractivities.util.V1600CommandSuite.decodeGymTvSignageJson(
            root.optJSONObject("gymTvSignage")
        )

        val decodedRaw = ActivitiesHubState(
            schemaVersion = rawSchemaVersion,
            updatedAtEpochMs = root.optLong("updatedAtEpochMs", System.currentTimeMillis()),
            selectedCycleYear = root.optInt("selectedCycleYear", 2027),
            privacyShieldActive = root.optBoolean("privacyShieldActive", false),
            deletedActivityIds = deletedActivityIds,
            profile = profile,
            leadershipContacts = contacts,
            frontierUnits = frontierUnits,
            activities = activities,
            teamMembers = teamMembers,
            firstAidMeet = firstAidMeet,
            derbyAndCheckIn = derbyAndCheckIn,
            gearTotes = gearTotes,
            medicalScenarios = medicalScenarios,
            venueDirectory = venueDirectory,
            rotationConfig = rotationConfig,
            procurementItems = procurementItems,
            venueMapPins = venueMapPins,
            expenseLedger = expenseLedger,
            publicEventBoard = publicEventBoard,
            safetyIncidents = safetyIncidents,
            volunteerShiftBoard = volunteerShiftBoard,
            klondikeDerby = klondikeDerby,
            cubSpringDerby = cubSpringDerby,
            unitBoardSubmissions = unitBoardSubmissions,
            tacticalDispatches = tacticalDispatches,
            lastFieldhouseSyncIso = lastFieldhouseSyncIso,
            facilityRequests = facilityRequests,
            gearLoans = gearLoans,
            voiceFieldMemos = voiceFieldMemos,
            customCompetitions = customCompetitions,
            lostAndFoundItems = lostAndFoundItems,
            gateDeposits = gateDeposits,
            csvImportSnapshots = csvImportSnapshots,
            orgCalendarRouting = orgCalendarRouting,
            safeRangeSignOffs = safeRangeSignOffs,
            shelterRollCalls = shelterRollCalls,
            siteCapacityZones = siteCapacityZones,
            eapCards = eapCards,
            derbyPitQueue = derbyPitQueue,
            orienteeringConfig = orienteeringConfig,
            orienteeringRuns = orienteeringRuns,
            supplyBurnLog = supplyBurnLog,
            coLeadBoard = coLeadBoard,
            unitOutreachLogs = unitOutreachLogs,
            crossoverBridges = crossoverBridges,
            patchQuoteSheets = patchQuoteSheets,
            inKindSponsorships = inKindSponsorships,
            vehicleLoadManifest = vehicleLoadManifest,
            carryoverCredits = carryoverCredits,
            mileageLogs = mileageLogs,
            lntCheckouts = lntCheckouts,
            parkingTraffic = parkingTraffic,
            gymTvSignage = gymTvSignage,
            vanityBaseUrl = root.optString("vanityBaseUrl", ""),
            crestStudio = com.chadgeist.frontieractivities.util.V1800CommandSuite.decodeCrestStudioJson(
                root.optJSONObject("crestStudio")
            ),
            hallOfHonorArchives = com.chadgeist.frontieractivities.util.V1800CommandSuite.decodeHallOfHonorArray(
                root.optJSONArray("hallOfHonorArchives")
            ),
            volunteerTimeclock = com.chadgeist.frontieractivities.util.V1810CommandSuite.decodeVolunteerTimeclockArray(
                root.optJSONArray("volunteerTimeclock")
            ),
            fishingCatches = com.chadgeist.frontieractivities.util.V1820CommandSuite.decodeFishingCatchesArray(
                root.optJSONArray("fishingCatches")
            ),
            midwayClassrooms = com.chadgeist.frontieractivities.util.V1820CommandSuite.decodeMidwayClassroomsArray(
                root.optJSONArray("midwayClassrooms")
            ),
            campfireProgram = com.chadgeist.frontieractivities.util.V1820CommandSuite.decodeCampfireProgramArray(
                root.optJSONArray("campfireProgram")
            ),
            conservationLogs = com.chadgeist.frontieractivities.util.V1820CommandSuite.decodeConservationArray(
                root.optJSONArray("conservationLogs")
            ),
            dayCampWeekPlan = com.chadgeist.frontieractivities.util.V1830CommandSuite.decodeDayCampWeekPlanJson(
                root.optJSONObject("dayCampWeekPlan")
            ),
            dayCampParityLogs = com.chadgeist.frontieractivities.util.V1830CommandSuite.decodeDayCampParityArray(
                root.optJSONArray("dayCampParityLogs")
            ),
            hydrationBellConfig = com.chadgeist.frontieractivities.util.V1830CommandSuite.decodeHydrationBellJson(
                root.optJSONObject("hydrationBellConfig")
            ),
            campSupplyRations = com.chadgeist.frontieractivities.util.V1830CommandSuite.decodeCampSupplyRationsArray(
                root.optJSONArray("campSupplyRations")
            ),
            ncapReadiness = com.chadgeist.frontieractivities.util.V1830CommandSuite.decodeNcapReadinessJson(
                root.optJSONObject("ncapReadiness")
            ),
            aiCoPilotDrafts = com.chadgeist.frontieractivities.util.V1900CommandSuite.decodeAiCoPilotDraftsArray(
                root.optJSONArray("aiCoPilotDrafts")
            ),
            hqCommandRoom = com.chadgeist.frontieractivities.util.V1900CommandSuite.decodeHqCommandRoomJson(
                root.optJSONObject("hqCommandRoom")
            ),
            offlineTrailMap = com.chadgeist.frontieractivities.util.V1900CommandSuite.decodeOfflineTrailMapJson(
                root.optJSONObject("offlineTrailMap")
            ),
            liveCommandPill = com.chadgeist.frontieractivities.util.V1900CommandSuite.decodeLiveCommandPillJson(
                root.optJSONObject("liveCommandPill")
            ),
            trackTimerAndBallot = com.chadgeist.frontieractivities.util.V1940CommandSuite.decodeTrackTimerAndBallotJson(
                root.optJSONObject("trackTimerAndBallot")
            ),
            crossCommitteeSynergy = com.chadgeist.frontieractivities.util.V1940CommandSuite.decodeCrossCommitteeSynergyJson(
                root.optJSONObject("crossCommitteeSynergy")
            ),
            fiscalForecastAndVault = com.chadgeist.frontieractivities.util.V1940CommandSuite.decodeFiscalForecastAndVaultJson(
                root.optJSONObject("fiscalForecastAndVault")
            ),
            accessibilityAndCockpit = com.chadgeist.frontieractivities.util.V1940CommandSuite.decodeAccessibilityAndCockpitJson(
                root.optJSONObject("accessibilityAndCockpit")
            ),
            councilFederation = com.chadgeist.frontieractivities.util.V2000CommandSuite.decodeCouncilFederationJson(
                root.optJSONObject("councilFederation")
            ),
            rollingCheckpoints = com.chadgeist.frontieractivities.util.V2000CommandSuite.decodeRollingCheckpointsArray(
                root.optJSONArray("rollingCheckpoints")
            ),
            showCleanEventPhotos = root.optBoolean("showCleanEventPhotos", true),
            rataRangeCommand = com.chadgeist.frontieractivities.util.V2110CommandSuite.decodeRataConfigJson(
                root.optJSONObject("rataRangeCommand")
            ),
            dayCampSupport = dayCampSupport,
            meetingNotes = meetingNotes,
            actionItems = actionItems,
            termChecklist = termChecklist,
        )
        return migrateToUserOnlyV6(decodedRaw).copy(schemaVersion = 6)
    }
}

data class SnapshotSlot(
    val id: String,
    val label: String,
    val savedAtEpochMs: Long,
    val json: String,
)

class ActivitiesRepository(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "frontier_activities_hub_store"
        private const val KEY_STATE_JSON = "state_json_v1"
        private const val KEY_VAULT_JSON = "snapshot_vault_v1"
    }

    fun loadState(): ActivitiesHubState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STATE_JSON, null)
        if (raw.isNullOrBlank()) {
            val clean = ActivitiesSeedAndCodec.createCleanBaselineState()
            saveState(clean)
            return clean
        }
        val wasLegacyV5 = !raw.contains("\"schemaVersion\":6")
        return runCatching {
            val decoded = ActivitiesSeedAndCodec.decodeFromJson(raw)
            if (wasLegacyV5) saveState(decoded) else decoded
        }.getOrElse { ActivitiesSeedAndCodec.createCleanBaselineState() }
    }

    fun saveState(state: ActivitiesHubState): ActivitiesHubState {
        val stamped = state.copy(updatedAtEpochMs = System.currentTimeMillis())
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE_JSON, ActivitiesSeedAndCodec.encodeToJson(stamped))
            .apply()
        return stamped
    }

    fun resetToBaseline(): ActivitiesHubState {
        val fresh = ActivitiesSeedAndCodec.createCleanBaselineState()
        return saveState(fresh)
    }

    fun listSnapshots(): List<SnapshotSlot> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_VAULT_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SnapshotSlot(
                            id = o.optString("id", "snap-$i"),
                            label = o.optString("label", "Checkpoint"),
                            savedAtEpochMs = o.optLong("savedAtEpochMs", 0L),
                            json = o.optString("json", ""),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSnapshot(
        state: ActivitiesHubState,
        label: String = "Checkpoint",
        autoThrottleMinutes: Long = 0L,
    ) {
        val now = System.currentTimeMillis()
        val current = listSnapshots().toMutableList()
        if (autoThrottleMinutes > 0L && current.isNotEmpty()) {
            val newest = current.first()
            if (now - newest.savedAtEpochMs < autoThrottleMinutes * 60_000L) return
        }
        current.add(
            0,
            SnapshotSlot(
                id = "snap-$now",
                label = label,
                savedAtEpochMs = now,
                json = ActivitiesSeedAndCodec.encodeToJson(state),
            )
        )
        while (current.size > 5) {
            current.removeAt(current.lastIndex)
        }
        val arr = JSONArray().apply {
            current.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("label", s.label)
                    put("savedAtEpochMs", s.savedAtEpochMs)
                    put("json", s.json)
                })
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VAULT_JSON, arr.toString())
            .apply()
    }
}
