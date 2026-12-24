package com.chadgeist.frontieractivities.data

import android.content.Context
import com.chadgeist.frontieractivities.model.*
import org.json.JSONArray
import org.json.JSONObject

object ActivitiesSeedAndCodec {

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
                ChecklistTask("cf-2-$year", "Confirm outdoor site / camp facility reservation"),
                ChecklistTask("cf-3-$year", "Recruit Cub Scout Fall Event Lead & station volunteers"),
                ChecklistTask("cf-4-$year", "Send flyer & registration link to District Ambassador"),
                ChecklistTask("cf-5-$year", "Verify Scouting America SAFE pre-flight & medical officer"),
                ChecklistTask("cf-6-$year", "Log attendance & After-Action notes for Council report"),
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
                ChecklistTask("pw-2-$year", "Reserve gymnasium / hall with PA sound & pit tables"),
                ChecklistTask("pw-3-$year", "Confirm track, electronic timer & calibrated 5.0 oz scale"),
                ChecklistTask("pw-4-$year", "Publish official Frontier Pinewood rules to Packs & Ambassador"),
                ChecklistTask("pw-5-$year", "Order trophies, ribbons & patches within event budget"),
                ChecklistTask("pw-6-$year", "Staff inspection table, pit repair crew & race control"),
            ),
            runOfShow = listOf(
                RunOfShowBlock("pw-ros-1-$year", "7:30 AM", "Track Assembly & Timer Calibration", "Track Crew"),
                RunOfShowBlock("pw-ros-2-$year", "8:30 AM", "Weigh-In, Inspection & Car Impound", "Inspection Lead"),
                RunOfShowBlock("pw-ros-3-$year", "9:30 AM", "Opening Ceremony & Rank Heats Begin", "Race MC"),
                RunOfShowBlock("pw-ros-4-$year", "11:30 AM", "District Championship Finals & Design Awards", "Activities Lead"),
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
                ChecklistTask("fa-6-$year", "Prepare patrol ribbons/plaques & digital/printed score sheets"),
            ),
            runOfShow = listOf(
                RunOfShowBlock("fa-ros-1-$year", "7:45 AM", "Judge Briefing & Rubric Calibration", "Chief Judge"),
                RunOfShowBlock("fa-ros-2-$year", "8:30 AM", "Troop & Patrol Check-In + First-Aid Kit Check", "HQ Desk"),
                RunOfShowBlock("fa-ros-3-$year", "9:00 AM", "Opening & Scenario #1–#3 Timed Problems", "Floor Marshal"),
                RunOfShowBlock("fa-ros-4-$year", "11:00 AM", "Scenario #4–#5 & Mass-Casualty Tie-Breaker", "Judges"),
                RunOfShowBlock("fa-ros-5-$year", "12:00 PM", "Score Audit, Top Patrol Awards & Debrief", "Activities Lead"),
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

    fun createCleanBaselineState(): ActivitiesHubState {
        return ActivitiesHubState(
            schemaVersion = 1,
            updatedAtEpochMs = System.currentTimeMillis(),
            selectedCycleYear = 2027,
            privacyShieldActive = false,
            profile = ChairProfile(),
            leadershipContacts = listOf(
                LeadershipContact(
                    id = "council-activities-chair",
                    roleTitle = "Council Activities Chair",
                    relationship = "Responsible To & Supported By (HMC)",
                    personName = "",
                    notes = "18-month activity date approvals & Council Activities Committee alignment",
                ),
                LeadershipContact(
                    id = "district-vc-program",
                    roleTitle = "District Vice-Chair of Program",
                    relationship = "Responsible To & Supported By (Frontier)",
                    personName = "",
                    notes = "Frontier District program alignment & District Committee updates",
                ),
                LeadershipContact(
                    id = "district-executive",
                    roleTitle = "District Executive",
                    relationship = "Responsible To & Supported By (Frontier)",
                    personName = "Abby Wertman",
                    notes = "Council registration setup, facility reservations & accounting codes",
                ),
                LeadershipContact(
                    id = "district-ambassador",
                    roleTitle = "District Ambassador",
                    relationship = "Promotion & Attendance Partner",
                    personName = "",
                    notes = "Co-promotes flyers, social/email pushes & unit attendance drives",
                ),
                LeadershipContact(
                    id = "day-camp-lead",
                    roleTitle = "District Day Camp Lead",
                    relationship = "Day Camp Operations & Activities Partner",
                    personName = "",
                    notes = "Coordinates supplemental Day Camp operations, stations & volunteer asks",
                ),
                LeadershipContact(
                    id = "district-commissioner",
                    roleTitle = "District / Roundtable Commissioner",
                    relationship = "Roundtable Announcements Ally",
                    personName = "Andy Rimby",
                    notes = "2nd Wednesday Frontier Roundtable promo & Commissioner unit word-of-mouth",
                ),
            ),
            activities = buildActivitiesForYear(2027),
            teamMembers = emptyList(),
            firstAidMeet = FirstAidMeetState(),
            derbyAndCheckIn = DerbyAndCheckInState(),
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
        root.put("schemaVersion", state.schemaVersion)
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
                    put("dateLockStatus", a.dateLockStatus)
                    put("councilSubmittedDate", a.councilSubmittedDate)
                    put("venue", a.venue)
                    put("registrationUrl", a.registrationUrl)
                    put("feePerYouth", a.feePerYouth)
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
                    put("notes", m.notes)
                })
            }
        })

        root.put("firstAidMeet", JSONObject().apply {
            put("problemDurationSec", state.firstAidMeet.problemDurationSec)
            put("activeScenarioTitle", state.firstAidMeet.activeScenarioTitle)
            put("scenarios", JSONArray().apply {
                state.firstAidMeet.scenarios.forEach { put(it) }
            })
            put("patrolScores", JSONArray().apply {
                state.firstAidMeet.patrolScores.forEach { s ->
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
        })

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
                councilAddress = pObj.optString("councilAddress", baseline.profile.councilAddress),
                termYear = pObj.optString("termYear", baseline.profile.termYear),
                nominatingAppointedDate = pObj.optString("nominatingAppointedDate", ""),
            )
        } else {
            baseline.profile
        }

        val contacts = root.optJSONArray("leadershipContacts")?.let { arr ->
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
        }?.takeIf { it.isNotEmpty() } ?: baseline.leadershipContacts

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

                    add(
                        DistrictActivity(
                            id = o.optString("id", "act-$i"),
                            title = o.optString("title", "District Activity"),
                            track = o.optString("track", ActivityTrack.CUB_SCOUTS),
                            categoryKey = o.optString("categoryKey", "CUSTOM"),
                            cycleYear = o.optInt("cycleYear", 2027),
                            seasonLabel = o.optString("seasonLabel", "Fall"),
                            targetDate = o.optString("targetDate", ""),
                            dateLockStatus = o.optString("dateLockStatus", DateLockStatus.NEEDS_DATE),
                            councilSubmittedDate = o.optString("councilSubmittedDate", ""),
                            venue = o.optString("venue", ""),
                            registrationUrl = o.optString("registrationUrl", ""),
                            feePerYouth = o.optDouble("feePerYouth", 0.0),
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
                            notes = o.optString("notes", ""),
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

            val scores = faObj.optJSONArray("patrolScores")?.let { pArr ->
                buildList {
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
            } ?: emptyList()

            FirstAidMeetState(
                problemDurationSec = faObj.optInt("problemDurationSec", 720),
                activeScenarioTitle = faObj.optString("activeScenarioTitle", scenarios.first()),
                scenarios = scenarios,
                patrolScores = scores,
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

            DerbyAndCheckInState(
                carsPassedInspection = dcObj.optInt("carsPassedInspection", 0),
                carsInPitRepair = dcObj.optInt("carsInPitRepair", 0),
                heatsCompleted = dcObj.optInt("heatsCompleted", 0),
                currentHeatLabel = dcObj.optString("currentHeatLabel", "Scale & Inspection Open"),
                unitCheckIns = checkIns,
                lastWeatherHoldEpochMs = dcObj.optLong("lastWeatherHoldEpochMs", 0L),
            )
        } else {
            baseline.derbyAndCheckIn
        }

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
            schemaVersion = root.optInt("schemaVersion", 1),
            updatedAtEpochMs = root.optLong("updatedAtEpochMs", System.currentTimeMillis()),
            selectedCycleYear = root.optInt("selectedCycleYear", 2027),
            privacyShieldActive = root.optBoolean("privacyShieldActive", false),
            profile = profile,
            leadershipContacts = contacts,
            activities = activities,
            teamMembers = teamMembers,
            firstAidMeet = firstAidMeet,
            derbyAndCheckIn = derbyAndCheckIn,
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
