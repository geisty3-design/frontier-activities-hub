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

    fun createCleanBaselineState(): ActivitiesHubState {
        return ActivitiesHubState(
            schemaVersion = 5,
            updatedAtEpochMs = System.currentTimeMillis(),
            selectedCycleYear = 2027,
            privacyShieldActive = false,
            profile = ChairProfile(),
            leadershipContacts = defaultLeadershipContacts(),
            frontierUnits = defaultFrontierUnits(),
            activities = buildActivitiesForYear(2027),
            teamMembers = emptyList(),
            firstAidMeet = FirstAidMeetState(),
            derbyAndCheckIn = DerbyAndCheckInState(),
            gearTotes = defaultGearTotes(),
            medicalScenarios = com.chadgeist.frontieractivities.util.V300FieldSuite.defaultMedicalScenarios(),
            venueDirectory = com.chadgeist.frontieractivities.util.V300FieldSuite.defaultFrontierVenues(),
            rotationConfig = com.chadgeist.frontieractivities.util.RotationMatrixConfig(),
            procurementItems = com.chadgeist.frontieractivities.util.V400CommandSuite.defaultProcurementItems(),
            venueMapPins = com.chadgeist.frontieractivities.util.V400CommandSuite.defaultVenueMapPins(),
            expenseLedger = emptyList(),
            publicEventBoard = com.chadgeist.frontieractivities.util.PublicEventBoardState(),
            safetyIncidents = emptyList(),
            dayCampSupport = listOf(
                DayCampSupportItem(
                    id = "dc-sup-1",
                    title = "Supplemental Activity Station Lead(s)",
                    category = "ACTIVITY_STATION",
                    neededCount = 2,
                    filledCount = 0,
                    status = "OPEN",
                    notes = "Coordinate with District Day Camp Lead on specialty stations needed",
                ),
                DayCampSupportItem(
                    id = "dc-sup-2",
                    title = "Day Camp Operations / Check-In Volunteers",
                    category = "OPERATIONS",
                    neededCount = 2,
                    filledCount = 0,
                    status = "OPEN",
                    notes = "Morning check-in, hydration run, or afternoon dismissal support",
                ),
            ),
            meetingNotes = emptyList(),
            actionItems = listOf(
                CommitteeActionItem(
                    id = "act-init-1",
                    title = "Confirm 18-month Frontier activity date proposals for Council Activities Committee",
                    ownerLabel = "Chad Geist",
                    done = false,
                ),
                CommitteeActionItem(
                    id = "act-init-2",
                    title = "Identify Ad-Hoc Support Team prospects across Cubs, First Aid Meet & Day Camp",
                    ownerLabel = "Chad Geist",
                    done = false,
                ),
                CommitteeActionItem(
                    id = "act-init-3",
                    title = "Sync upcoming promotion schedule with Frontier District Ambassador",
                    ownerLabel = "Chad Geist",
                    done = false,
                ),
            ),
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
        root.put("schemaVersion", 5)
        root.put("updatedAtEpochMs", state.updatedAtEpochMs)
        root.put("selectedCycleYear", state.selectedCycleYear)
        root.put("privacyShieldActive", state.privacyShieldActive)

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
        }?.takeIf { it.isNotEmpty() } ?: baseline.frontierUnits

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
                            aarKeep = o.optString("aarKeep", ""),
                            aarFix = o.optString("aarFix", ""),
                            aarNotes = o.optString("aarNotes", ""),
                        )
                    )
                }
            }
        }?.takeIf { it.isNotEmpty() } ?: baseline.activities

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
                        )
                    )
                }
            }
        }?.takeIf { it.isNotEmpty() } ?: baseline.gearTotes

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
        }?.takeIf { it.isNotEmpty() } ?: baseline.procurementItems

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
        }?.takeIf { it.isNotEmpty() } ?: baseline.dayCampSupport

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

        return ActivitiesHubState(
            schemaVersion = 5,
            updatedAtEpochMs = root.optLong("updatedAtEpochMs", System.currentTimeMillis()),
            selectedCycleYear = root.optInt("selectedCycleYear", 2027),
            privacyShieldActive = root.optBoolean("privacyShieldActive", false),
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
            dayCampSupport = dayCampSupport,
            meetingNotes = meetingNotes,
            actionItems = actionItems,
            termChecklist = termChecklist,
        )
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
        return runCatching { ActivitiesSeedAndCodec.decodeFromJson(raw) }
            .getOrElse { ActivitiesSeedAndCodec.createCleanBaselineState() }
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
