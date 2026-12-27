package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.ChecklistTask
import com.chadgeist.frontieractivities.model.DateLockStatus
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.SupportTeamMember
import com.chadgeist.frontieractivities.model.TeamMemberStage
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

// =========================================================================
// v13.0.0 — UNIT LEADER GUIDES, ADVANCEMENT TIE-INS & COMMITTEE CO-PILOTS
// 100% USER-ONLY DATA • ZERO PRE-SEEDED RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object AdvancementRequirementCatalog {
    val cubScoutsPresets: List<String> = listOf(
        "Race Time Adventure (Pinewood / Regatta)",
        "Bobcat Character & Leadership",
        "Paws on the Path / Cub Outdoors",
        "Range & Target Activities (Archery / BB / Slingshot)",
        "Let's Go Fishing Adventure",
        "STEM / Modular Design & Rocketry",
        "Summertime Fun Elective",
    )

    val scoutsBsaPresets: List<String> = listOf(
        "First Aid MB (Reqs 1–7 Practical Triage)",
        "Tenderfoot–First Class First Aid Skills",
        "Emergency Preparedness MB Tie-In",
        "Orienteering MB (Compass & Staggered Course)",
        "Camping MB (Patrol Site & Gear Readiness)",
        "Pioneering & Knots / Lashings",
        "Wilderness Survival Shelter & Fire",
    )

    val dayCampPresets: List<String> = listOf(
        "Cub Archery Shooting Sports Award",
        "Cub BB Gun Shooting Sports Award",
        "Cub Slingshot / Wrist Rocket Pin",
        "Nature, Leave No Trace & Trail Conservation",
        "Scoutcraft Knots & Camp Gadgets",
        "First Aid & Outdoor Hydration Safety",
    )

    fun presetsForTrack(track: String): List<String> = when (track) {
        ActivityTrack.SCOUTS_BSA -> scoutsBsaPresets
        ActivityTrack.DAY_CAMP -> dayCampPresets
        else -> cubScoutsPresets
    }
}

object CoLeadProposalKind {
    const val CHECKLIST_TOGGLE = "CHECKLIST_TOGGLE"
    const val NEW_TASK = "NEW_TASK"
    const val ROS_DONE = "ROS_DONE"
    const val FIELD_NOTE = "FIELD_NOTE"

    fun label(kind: String): String = when (kind) {
        CHECKLIST_TOGGLE -> "Checklist Update"
        NEW_TASK -> "Suggested Task"
        ROS_DONE -> "Run-of-Show Checkoff"
        else -> "Co-Lead Note"
    }
}

object CoLeadProposalStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val DISMISSED = "DISMISSED"
}

data class CoLeadProposalItem(
    val id: String,
    val activityId: String = "",
    val coLeadName: String,
    val itemKind: String = CoLeadProposalKind.FIELD_NOTE,
    val targetItemId: String = "",
    val summaryText: String,
    val proposedDone: Boolean = true,
    val status: String = CoLeadProposalStatus.PENDING,
    val updatedAtIso: String = "",
)

data class CoLeadShareBoardState(
    val boardCode: String = "",
    val focusedActivityId: String = "",
    val coLeadRoleLabel: String = "Event Co-Lead",
    val isOpen: Boolean = false,
    val lastSyncedIso: String = "",
    val pendingUpdates: List<CoLeadProposalItem> = emptyList(),
)

object OutreachTouchChannel {
    const val ROUNDTABLE = "ROUNDTABLE"
    const val PHONE_SMS = "PHONE_SMS"
    const val EMAIL = "EMAIL"
    const val IN_PERSON = "IN_PERSON"

    val ordered = listOf(ROUNDTABLE, PHONE_SMS, EMAIL, IN_PERSON)

    fun label(code: String): String = when (code) {
        ROUNDTABLE -> "2nd-Wed Roundtable"
        PHONE_SMS -> "Phone / SMS"
        EMAIL -> "Email"
        else -> "In-Person Visit"
    }
}

object OutreachTouchOutcome {
    const val CHECKED_IN_RT = "CHECKED_IN_RT"
    const val LEFT_FLYER = "LEFT_FLYER"
    const val VERBAL_COMMIT = "VERBAL_COMMIT"
    const val NEEDS_FOLLOWUP = "NEEDS_FOLLOWUP"

    val ordered = listOf(CHECKED_IN_RT, VERBAL_COMMIT, LEFT_FLYER, NEEDS_FOLLOWUP)

    fun label(code: String): String = when (code) {
        CHECKED_IN_RT -> "Checked In @ RT ✓"
        VERBAL_COMMIT -> "Verbal Event Commit"
        LEFT_FLYER -> "Shared Leader Guide"
        else -> "Needs Commissioner Nudge"
    }

    fun tone(code: String): HorizonVerdictTone = when (code) {
        CHECKED_IN_RT, VERBAL_COMMIT -> HorizonVerdictTone.GOOD
        LEFT_FLYER -> HorizonVerdictTone.NEUTRAL
        else -> HorizonVerdictTone.WARN
    }
}

data class UnitOutreachTouchpoint(
    val id: String,
    val unitLabel: String, // Strictly Pack/Troop # only — zero youth PII
    val channel: String = OutreachTouchChannel.ROUNDTABLE,
    val outcome: String = OutreachTouchOutcome.CHECKED_IN_RT,
    val activityId: String = "",
    val loggedDate: String = "",
    val notes: String = "",
)

object CrossoverBridgeStatus {
    const val INVITED = "INVITED"
    const val PAIRED = "PAIRED"
    const val CONFIRMED = "CONFIRMED"
    const val ATTENDED = "ATTENDED"

    val ordered = listOf(INVITED, PAIRED, CONFIRMED, ATTENDED)

    fun label(code: String): String = when (code) {
        PAIRED -> "Paired w/ Host Troop"
        CONFIRMED -> "Confirmed for Event ✓"
        ATTENDED -> "Attended & Hosted ✓"
        else -> "Invitation Sent"
    }

    fun next(code: String): String = when (code) {
        INVITED -> PAIRED
        PAIRED -> CONFIRMED
        CONFIRMED -> ATTENDED
        else -> INVITED
    }

    fun tone(code: String): HorizonVerdictTone = when (code) {
        CONFIRMED, ATTENDED -> HorizonVerdictTone.GOOD
        PAIRED -> HorizonVerdictTone.NEUTRAL
        else -> HorizonVerdictTone.WARN
    }
}

data class WebelosCrossoverBridgeEntry(
    val id: String,
    val packLabel: String, // Strictly Pack # only — zero youth PII
    val hostTroopLabel: String, // Strictly Troop # only — zero youth PII
    val activityId: String = "",
    val denCount: Int = 1,
    val estimatedWebelosYouth: Int = 6,
    val estimatedAdults: Int = 2,
    val status: String = CrossoverBridgeStatus.INVITED,
    val campingNotes: String = "",
    val updatedDate: String = "",
)

data class UnitOutreachRadarRow(
    val unitId: String,
    val unitLabel: String,
    val unitType: String,
    val lastTouchDate: String,
    val daysSinceTouch: Long?,
    val lastOutcome: String,
    val needsPersonalInvite: Boolean,
)

data class VolunteerThankYouDraft(
    val memberId: String,
    val volunteerName: String,
    val email: String,
    val phone: String,
    val roleTitle: String,
    val serviceHours: Int,
    val eventsServedCount: Int,
    val subject: String,
    val body: String,
)

data class WidescreenSlideSpec(
    val slideNumber: Int,
    val eyebrow: String,
    val title: String,
    val bullets: List<String>,
    val footerNote: String,
)

object V1300CommandSuite {
    private val secureRng = SecureRandom()
    private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateCoLeadBoardCode(): String {
        val sb = StringBuilder("CL")
        repeat(8) {
            sb.append(CODE_CHARS[secureRng.nextInt(CODE_CHARS.length)])
        }
        return sb.toString()
    }

    fun defaultPackingListForTrack(track: String, isOvernight: Boolean): List<String> = when {
        track == ActivityTrack.SCOUTS_BSA && isOvernight -> listOf(
            "Scout Ten Essentials, filled water bottle (1L+) & rain gear",
            "Patrol First Aid Kit, compass, headlamp & extra batteries",
            "Season-rated sleeping bag, ground pad & dry wool/fleece layers",
            "Unit roster (headcount only at HQ) + AHMR Parts A & B held by unit leader",
            "Patrol flag, clipboard, pencil & waterproof bag for station scorecard",
        )
        track == ActivityTrack.SCOUTS_BSA -> listOf(
            "Field Uniform / Activity Uniform + weather-appropriate outer layers",
            "Patrol First Aid Trauma/Splinting Kit (gauze, cravats, SAM/board splints, blankets)",
            "Filled water bottle, trail snack/lunch & compass",
            "Patrol flag & clipboard for 5-station rotation",
            "Unit Two-Deep Leadership & AHMR Parts A & B held on-site by unit leader",
        )
        track == ActivityTrack.DAY_CAMP -> listOf(
            "Closed-toe athletic shoes (strictly no sandals/crocs on camp trails or ranges)",
            "Labeled refillable water bottle, sunscreen, hat & packed nut-aware lunch",
            "Rain poncho & daypack",
            "Den walking totem / flag & buddy tags",
            "Unit / Camp AHMR Parts A & B verified at morning check-in",
        )
        else -> listOf(
            "Cub Scout Six Essentials (water bottle, first aid kit, sun protection, whistle, light, snack)",
            "Closed-toe shoes & weather-ready jacket/hat",
            "Inspected car / regatta craft (if racing — <= 5.00 oz dry graphite only)",
            "Pack check-in summary (Youth + Adult headcounts) & AHMR Parts A & B with Cubmaster",
            "Folding camp chair (optional for family spectators)",
        )
    }

    // -------------------------------------------------------------------------
    // JSON Codec Helpers (ActivitiesRepository <-> Firestore <-> .fahbackup)
    // -------------------------------------------------------------------------

    fun encodeCoLeadBoardJson(board: CoLeadShareBoardState): JSONObject = JSONObject().apply {
        put("boardCode", board.boardCode)
        put("focusedActivityId", board.focusedActivityId)
        put("coLeadRoleLabel", board.coLeadRoleLabel)
        put("isOpen", board.isOpen)
        put("lastSyncedIso", board.lastSyncedIso)
        put("pendingUpdates", JSONArray().apply {
            board.pendingUpdates.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("activityId", p.activityId)
                    put("coLeadName", p.coLeadName)
                    put("itemKind", p.itemKind)
                    put("targetItemId", p.targetItemId)
                    put("summaryText", p.summaryText)
                    put("proposedDone", p.proposedDone)
                    put("status", p.status)
                    put("updatedAtIso", p.updatedAtIso)
                })
            }
        })
    }

    fun decodeCoLeadBoardJson(obj: JSONObject?): CoLeadShareBoardState {
        if (obj == null) return CoLeadShareBoardState()
        val updates = obj.optJSONArray("pendingUpdates")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val summary = o.optString("summaryText", "").trim()
                    if (summary.isBlank()) continue
                    add(
                        CoLeadProposalItem(
                            id = o.optString("id", "clp-$i"),
                            activityId = o.optString("activityId", ""),
                            coLeadName = o.optString("coLeadName", "Event Co-Lead").ifBlank { "Event Co-Lead" },
                            itemKind = o.optString("itemKind", CoLeadProposalKind.FIELD_NOTE),
                            targetItemId = o.optString("targetItemId", ""),
                            summaryText = summary,
                            proposedDone = o.optBoolean("proposedDone", true),
                            status = o.optString("status", CoLeadProposalStatus.PENDING),
                            updatedAtIso = o.optString("updatedAtIso", ""),
                        )
                    )
                }
            }
        } ?: emptyList()
        return CoLeadShareBoardState(
            boardCode = obj.optString("boardCode", ""),
            focusedActivityId = obj.optString("focusedActivityId", ""),
            coLeadRoleLabel = obj.optString("coLeadRoleLabel", "Event Co-Lead").ifBlank { "Event Co-Lead" },
            isOpen = obj.optBoolean("isOpen", false),
            lastSyncedIso = obj.optString("lastSyncedIso", ""),
            pendingUpdates = updates,
        )
    }

    fun encodeOutreachLogJson(item: UnitOutreachTouchpoint): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("unitLabel", item.unitLabel)
        put("channel", item.channel)
        put("outcome", item.outcome)
        put("activityId", item.activityId)
        put("loggedDate", item.loggedDate)
        put("notes", item.notes)
    }

    fun decodeOutreachLogJson(obj: JSONObject, idx: Int): UnitOutreachTouchpoint? {
        val u = obj.optString("unitLabel", "").trim()
        if (u.isBlank()) return null
        return UnitOutreachTouchpoint(
            id = obj.optString("id", "uot-$idx"),
            unitLabel = u,
            channel = obj.optString("channel", OutreachTouchChannel.ROUNDTABLE),
            outcome = obj.optString("outcome", OutreachTouchOutcome.CHECKED_IN_RT),
            activityId = obj.optString("activityId", ""),
            loggedDate = obj.optString("loggedDate", ""),
            notes = obj.optString("notes", ""),
        )
    }

    fun encodeCrossoverBridgeJson(item: WebelosCrossoverBridgeEntry): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("packLabel", item.packLabel)
        put("hostTroopLabel", item.hostTroopLabel)
        put("activityId", item.activityId)
        put("denCount", item.denCount)
        put("estimatedWebelosYouth", item.estimatedWebelosYouth)
        put("estimatedAdults", item.estimatedAdults)
        put("status", item.status)
        put("campingNotes", item.campingNotes)
        put("updatedDate", item.updatedDate)
    }

    fun decodeCrossoverBridgeJson(obj: JSONObject, idx: Int): WebelosCrossoverBridgeEntry? {
        val pack = obj.optString("packLabel", "").trim()
        val troop = obj.optString("hostTroopLabel", "").trim()
        if (pack.isBlank() && troop.isBlank()) return null
        return WebelosCrossoverBridgeEntry(
            id = obj.optString("id", "wcb-$idx"),
            packLabel = pack.ifBlank { "Pack" },
            hostTroopLabel = troop.ifBlank { "Troop" },
            activityId = obj.optString("activityId", ""),
            denCount = obj.optInt("denCount", 1).coerceIn(1, 20),
            estimatedWebelosYouth = obj.optInt("estimatedWebelosYouth", 6).coerceIn(0, 250),
            estimatedAdults = obj.optInt("estimatedAdults", 2).coerceIn(0, 100),
            status = obj.optString("status", CrossoverBridgeStatus.INVITED),
            campingNotes = obj.optString("campingNotes", ""),
            updatedDate = obj.optString("updatedDate", ""),
        )
    }

    // -------------------------------------------------------------------------
    // Scoped Single-Event Co-Lead Share Payload & Approval Application
    // -------------------------------------------------------------------------

    fun buildPublicCoLeadPlanJson(activity: DistrictActivity?): String {
        val root = JSONObject()
        if (activity == null) {
            root.put("checklist", JSONArray())
            root.put("runOfShow", JSONArray())
            root.put("advancementTags", JSONArray())
            return root.toString()
        }
        root.put("activityId", activity.id)
        root.put("track", activity.track)
        root.put("checklist", JSONArray().apply {
            activity.checklist.take(40).forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title.take(180))
                    put("done", c.done)
                })
            }
        })
        root.put("runOfShow", JSONArray().apply {
            activity.runOfShow.take(30).forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("timeLabel", r.timeLabel.take(40))
                    put("title", r.title.take(160))
                    put("ownerRole", r.ownerRole.take(80))
                    put("done", r.done)
                })
            }
        })
        root.put("advancementTags", JSONArray().apply {
            activity.advancementTags.take(20).forEach { put(it.take(120)) }
        })
        return root.toString().take(39_500)
    }

    fun applyApprovedCoLeadProposal(
        state: ActivitiesHubState,
        proposalId: String,
    ): ActivitiesHubState {
        val target = state.coLeadBoard.pendingUpdates.firstOrNull { it.id == proposalId } ?: return state
        val actId = target.activityId.ifBlank { state.coLeadBoard.focusedActivityId }
        val updatedActivities = state.activities.map { act ->
            if (act.id != actId) {
                act
            } else {
                when (target.itemKind) {
                    CoLeadProposalKind.CHECKLIST_TOGGLE -> act.copy(
                        checklist = act.checklist.map { ck ->
                            if (ck.id == target.targetItemId) ck.copy(done = target.proposedDone) else ck
                        }
                    )
                    CoLeadProposalKind.NEW_TASK -> {
                        val exists = act.checklist.any { it.title.equals(target.summaryText, ignoreCase = true) }
                        if (exists) act
                        else act.copy(
                            checklist = act.checklist + ChecklistTask(
                                id = "cl-task-${System.currentTimeMillis()}",
                                title = target.summaryText.take(180),
                                done = false,
                            )
                        )
                    }
                    CoLeadProposalKind.ROS_DONE -> act.copy(
                        runOfShow = act.runOfShow.map { rb ->
                            if (rb.id == target.targetItemId) rb.copy(done = target.proposedDone) else rb
                        }
                    )
                    else -> {
                        val stamped = "[Co-Lead ${target.coLeadName}] ${target.summaryText}"
                        val nextNotes = listOf(act.promoNotes.trim(), stamped).filter { it.isNotBlank() }.joinToString("\n")
                        act.copy(promoNotes = nextNotes)
                    }
                }
            }
        }
        val updatedQueue = state.coLeadBoard.pendingUpdates.map { p ->
            if (p.id == proposalId) p.copy(status = CoLeadProposalStatus.APPROVED) else p
        }
        return state.copy(
            activities = updatedActivities,
            coLeadBoard = state.coLeadBoard.copy(pendingUpdates = updatedQueue),
        )
    }

    fun dismissCoLeadProposal(
        state: ActivitiesHubState,
        proposalId: String,
    ): ActivitiesHubState = state.copy(
        coLeadBoard = state.coLeadBoard.copy(
            pendingUpdates = state.coLeadBoard.pendingUpdates.map { p ->
                if (p.id == proposalId) p.copy(status = CoLeadProposalStatus.DISMISSED) else p
            }
        )
    )

    // -------------------------------------------------------------------------
    // Advancement Brief (Dudley Edward Snyder)
    // -------------------------------------------------------------------------

    fun buildAdvancementBriefForDudley(
        state: ActivitiesHubState,
        trackScope: String? = null,
    ): String {
        val acts = state.activities
            .filter { it.cycleYear == state.selectedCycleYear }
            .filter { trackScope == null || it.track == trackScope }
        return buildString {
            appendLine("FRONTIER DISTRICT ADVANCEMENT & MERIT BADGE TIE-IN BRIEF (${state.selectedCycleYear})")
            appendLine("To: Dudley Edward Snyder, Frontier Advancement Committee Chair")
            appendLine("From: ${state.profile.name}, ${state.profile.roleTitle}")
            appendLine("────────────────────────────────────────────────────")
            if (acts.isEmpty()) {
                appendLine("• No ${state.selectedCycleYear} events entered in this track yet.")
            } else {
                acts.forEach { act ->
                    val tags = act.advancementTags
                    appendLine("• ${act.title} (${act.targetDate.ifBlank { "Date TBD" }} @ ${act.venue.ifBlank { "Venue TBD" }}):")
                    if (tags.isEmpty()) {
                        appendLine("  - No requirements tagged yet.")
                    } else {
                        tags.forEach { t -> appendLine("  ✓ $t") }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Unit Outreach Radar (Andrew Rimby — District Commissioner)
    // -------------------------------------------------------------------------

    fun computeUnitOutreachRadar(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): List<UnitOutreachRadarRow> {
        val logsByUnit = state.unitOutreachLogs.groupBy { it.unitLabel.trim().lowercase() }
        return state.frontierUnits
            .sortedWith(compareBy({ it.unitType }, { it.unitLabel }))
            .map { u ->
                val matches = logsByUnit[u.unitLabel.trim().lowercase()].orEmpty()
                    .sortedByDescending { it.loggedDate }
                val latest = matches.firstOrNull()
                val parsed = latest?.loggedDate?.let { ActivitiesDomainLogic.parseIsoDate(it) }
                val days = parsed?.let { ChronoUnit.DAYS.between(it, today).coerceAtLeast(0L) }
                val needsInvite = latest == null ||
                    latest.outcome == OutreachTouchOutcome.NEEDS_FOLLOWUP ||
                    (days != null && days >= 30L)
                UnitOutreachRadarRow(
                    unitId = u.id,
                    unitLabel = u.unitLabel,
                    unitType = u.unitType,
                    lastTouchDate = latest?.loggedDate.orEmpty(),
                    daysSinceTouch = days,
                    lastOutcome = latest?.outcome.orEmpty(),
                    needsPersonalInvite = needsInvite,
                )
            }
    }

    fun buildCommissionerOutreachBrief(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val radar = computeUnitOutreachRadar(state, today)
        val checkedInRecent = radar.filter { !it.needsPersonalInvite }
        val needsTouch = radar.filter { it.needsPersonalInvite }
        return buildString {
            appendLine("FRONTIER DISTRICT ROUNDTABLE & UNIT OUTREACH PULSE ($today)")
            appendLine("To: Andrew Rimby, Frontier District Commissioner")
            appendLine("From: ${state.profile.name}, ${state.profile.roleTitle}")
            appendLine("────────────────────────────────────────────────────")
            appendLine("RECENTLY CONNECTED UNITS (${checkedInRecent.size}):")
            if (checkedInRecent.isEmpty()) {
                appendLine("• None logged in the last 30 days.")
            } else {
                checkedInRecent.forEach { r ->
                    appendLine("• ${r.unitLabel}: ${OutreachTouchOutcome.label(r.lastOutcome)} (${r.lastTouchDate})")
                }
            }
            appendLine()
            appendLine("UNITS NEEDING COMMISSIONER / ACTIVITIES PERSONAL INVITE (${needsTouch.size}):")
            if (needsTouch.isEmpty()) {
                appendLine("• 100% of listed Frontier Packs & Troops reached in the last 30 days!")
            } else {
                needsTouch.forEach { r ->
                    val statusNote = if (r.lastTouchDate.isBlank()) "No touchpoint logged yet"
                    else "Last touch ${r.lastTouchDate} (${r.daysSinceTouch ?: "?"}d ago)"
                    appendLine("• ${r.unitLabel} ($statusNote)")
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Webelos / Arrow of Light Crossover Camporee Bridge (Elizabeth Witters & Sarah Sechrist ext. 1221)
    // -------------------------------------------------------------------------

    fun buildCrossoverBridgeBrief(state: ActivitiesHubState): String = buildString {
        appendLine("FRONTIER WEBELOS / ARROW OF LIGHT CROSSOVER CAMPOREE BRIDGE (${state.selectedCycleYear})")
        appendLine("To: Elizabeth Jane Witters (Membership Chair) & Sarah Sechrist (Unit Growth Exec, ext. 1221)")
        appendLine("From: ${state.profile.name}, ${state.profile.roleTitle}")
        appendLine("Strictly Aggregate Pack <-> Troop Pairings • Zero Youth PII")
        appendLine("────────────────────────────────────────────────────")
        if (state.crossoverBridges.isEmpty()) {
            appendLine("• No Pack-to-Troop crossover camporee pairings logged yet.")
        } else {
            val totalYouth = state.crossoverBridges.sumOf { it.estimatedWebelosYouth }
            val totalDens = state.crossoverBridges.sumOf { it.denCount }
            appendLine("Summary: ${state.crossoverBridges.size} Pairing(s) • $totalDens Den(s) • $totalYouth Est. Webelos/AOL Scouts")
            appendLine()
            state.crossoverBridges.forEach { b ->
                val evTitle = state.activities.firstOrNull { it.id == b.activityId }?.title ?: "District Outdoor Event"
                appendLine("• ${b.packLabel} -> Hosted by ${b.hostTroopLabel} @ $evTitle [${CrossoverBridgeStatus.label(b.status)}]")
                appendLine("  ${b.denCount} Den(s) • ${b.estimatedWebelosYouth} Youth / ${b.estimatedAdults} Adults${if (b.campingNotes.isNotBlank()) " • ${b.campingNotes}" else ""}")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Post-Event Volunteer Thank-You & Logged Hours Batch Dispatcher
    // -------------------------------------------------------------------------

    fun buildVolunteerThankYouDrafts(
        state: ActivitiesHubState,
        activity: DistrictActivity? = null,
    ): List<VolunteerThankYouDraft> {
        val eligible = state.teamMembers.filter { m ->
            m.stage == TeamMemberStage.CONFIRMED ||
                m.stage == TeamMemberStage.APPOINTED ||
                m.serviceHours > 0 ||
                m.eventsServedCount > 0
        }
        val eventName = activity?.title ?: "${state.profile.districtName} Youth Activities (${state.selectedCycleYear})"
        val eventDate = activity?.targetDate?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return eligible.map { m ->
            val hrs = m.serviceHours.coerceAtLeast(4)
            val evCnt = m.eventsServedCount.coerceAtLeast(1)
            val subject = "Thank You for Serving Frontier District Scouts — $eventName!"
            val body = buildString {
                appendLine("Hi ${m.name},")
                appendLine()
                appendLine("Thank you so much for volunteering on our Frontier District Ad-Hoc Activities Support Team for $eventName$eventDate as ${m.roleTitle}!")
                appendLine()
                appendLine("OFFICIAL VOLUNTEER SERVICE SUMMARY")
                appendLine("• Role Served: ${m.roleTitle} (${ActivityTrack.label(m.focusTrack)})")
                appendLine("• Logged Frontier Service Hours: ${m.serviceHours} hr(s) across ${m.eventsServedCount} event(s) (+" +
                    "${if (m.serviceHours == 0) "$hrs est. event hours ready to log" else "verified in District binder"})")
                appendLine("• District & Council: ${state.profile.districtName} • ${state.profile.councilName}")
                appendLine()
                appendLine("Scouts and unit leaders across Frontier District had a safe, memorable experience thanks to your time and leadership.")
                appendLine()
                appendLine("Yours in Scouting,")
                appendLine(state.profile.name)
                appendLine("${state.profile.roleTitle}, ${state.profile.districtName}")
            }
            VolunteerThankYouDraft(
                memberId = m.id,
                volunteerName = m.name,
                email = m.email,
                phone = m.phone,
                roleTitle = m.roleTitle,
                serviceHours = m.serviceHours,
                eventsServedCount = evCnt,
                subject = subject,
                body = body,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Widescreen Roundtable & Committee Slide Deck Specs + Landscape PDF Export
    // -------------------------------------------------------------------------

    fun buildWidescreenSlideDeckSpecs(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): List<WidescreenSlideSpec> {
        val rt = V500CommandSuite.computeRoundtableSchedule(today)
        val yr = state.selectedCycleYear
        val yrActs = state.activities
            .filter { it.cycleYear == yr }
            .sortedBy { it.targetDate.ifBlank { "9999-99-99" } }
        val totalYouth = yrActs.sumOf { it.checkedInYouth }
        val totalUnits = state.frontierUnits.size
        val confirmedTeam = state.teamMembers.count {
            it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
        }
        val totalHours = state.teamMembers.sumOf { it.serviceHours }
        val outreachRadar = computeUnitOutreachRadar(state, today)
        val activeBridges = state.crossoverBridges

        val slide1Bullets = if (yrActs.isEmpty()) {
            listOf(
                "No $yr events added yet — sync Google Calendar or tap + Add Event.",
                "Next 2nd-Wednesday Frontier Roundtable: ${rt.nextDate}",
                "Submit proposed district dates >= 18 months ahead to Abby Rose Wertman (ext. 1233).",
            )
        } else {
            yrActs.take(6).map { a ->
                val fee = if (a.feePerYouth > 0.0) " • $${String.format(Locale.US, "%.2f", a.feePerYouth)}/Scout" else ""
                "[${ActivityTrack.label(a.track)}] ${a.title} — ${a.targetDate.ifBlank { "Date TBA" }} @ ${a.venue.ifBlank { "Venue TBA" }}$fee"
            }
        }

        val advLines = yrActs.filter { it.advancementTags.isNotEmpty() }.take(5).map { a ->
            "${a.title}: ${a.advancementTags.take(3).joinToString(" • ")}"
        }.ifEmpty {
            listOf("Tag Cub Adventures & Scouts BSA Merit Badge tie-ins in 1. Plan & Schedule (with Dudley Edward Snyder).")
        }

        val outreachLines = buildList {
            add("Listed Frontier Units: $totalUnits • Reached in Last 30d: ${outreachRadar.count { !it.needsPersonalInvite }}/${outreachRadar.size}")
            add("Checked-In Youth Across $yr Events: $totalYouth Scouts (Zero Youth PII)")
            if (activeBridges.isNotEmpty()) {
                val bridgeYouth = activeBridges.sumOf { it.estimatedWebelosYouth }
                add("Webelos / AOL Crossover Bridges: ${activeBridges.size} Pack<->Troop pairing(s) ($bridgeYouth Webelos/AOL)")
                activeBridges.take(3).forEach { b ->
                    add("  • ${b.packLabel} hosted by ${b.hostTroopLabel} (${CrossoverBridgeStatus.label(b.status)})")
                }
            } else {
                add("Webelos / AOL Crossover Camporee Bridge ready for Pack <-> Troop guest pairings (ext. 1221).")
            }
        }

        val volunteerLines = buildList {
            add("Confirmed / Appointed Support Team: $confirmedTeam Volunteer(s) • $totalHours Service Hours Logged")
            if (state.volunteerShiftBoard.isOpen && state.volunteerShiftBoard.boardCode.isNotBlank()) {
                val openSlots = state.volunteerShiftBoard.shifts.sumOf { (it.neededCount - it.filledCount).coerceAtLeast(0) }
                add("Volunteer Shift Signup Portal Code: ${state.volunteerShiftBoard.boardCode} ($openSlots open station slot(s))")
            }
            if (state.publicEventBoard.isLive && state.publicEventBoard.boardCode.isNotBlank()) {
                add("Unit Leader Live Event Board Code: ${state.publicEventBoard.boardCode}")
            }
            if (state.coLeadBoard.isOpen && state.coLeadBoard.boardCode.isNotBlank()) {
                add("Active Co-Lead Share Portal: ${state.coLeadBoard.boardCode} (${state.coLeadBoard.coLeadRoleLabel})")
            }
            add("Beaver Family Service Center: (610) 926-3406 • DE Abby ext. 1233 • Shop Victoria ext. 1210 • Acct Linda ext. 1212")
        }

        return listOf(
            WidescreenSlideSpec(
                slideNumber = 1,
                eyebrow = "FRONTIER DISTRICT ACTIVITIES • HAWK MOUNTAIN COUNCIL",
                title = "$yr District Activities Schedule & Roundtable Update",
                bullets = slide1Bullets,
                footerNote = "Lead: ${state.profile.name} • Next 2nd-Wed Roundtable: ${rt.nextDate}",
            ),
            WidescreenSlideSpec(
                slideNumber = 2,
                eyebrow = "ADVANCEMENT & PROGRAM VALUE • DUDLEY EDWARD SNYDER",
                title = "Rank, Adventure & Merit Badge Requirements Fulfilled",
                bullets = advLines,
                footerNote = "Unit leaders can download the 2-Page Event Guide PDF for full packing lists & schedules.",
            ),
            WidescreenSlideSpec(
                slideNumber = 3,
                eyebrow = "COMMISSIONER OUTREACH & WEBELOS/AOL CROSSOVER",
                title = "Unit Participation, Roundtable Check-Ins & Troop Hosting",
                bullets = outreachLines,
                footerNote = "With Andrew Rimby (Commissioner), Elizabeth Jane Witters (Membership) & Sarah Sechrist (ext. 1221)",
            ),
            WidescreenSlideSpec(
                slideNumber = 4,
                eyebrow = "AD-HOC SUPPORT TEAM & LIVE QR PORTALS",
                title = "Volunteer Shifts, Station Leadership & Council Contacts",
                bullets = volunteerLines,
                footerNote = "5027 Pottsville Pike, Reading, PA 19605 • Strictly Zero Youth PII",
            ),
        )
    }

    suspend fun exportWidescreenSlideDeckPdf(
        context: Context,
        state: ActivitiesHubState,
        webBaseUrl: String,
    ): File = withContext(Dispatchers.IO) {
        val slides = buildWidescreenSlideDeckSpecs(state)
        val doc = PdfDocument()
        val width = 960
        val height = 540

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(8, 26, 33) }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 42, 52) }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 185, 129) }
        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 231, 183)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bulletPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(232, 245, 248)
            textSize = 17f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(155, 186, 196)
            textSize = 13f
        }
        val qrWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val qrDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 24, 30) }

        val qrUrl = when {
            state.volunteerShiftBoard.isOpen && state.volunteerShiftBoard.boardCode.isNotBlank() ->
                "${webBaseUrl.trimEnd('/')}/?volunteerBoard=${state.volunteerShiftBoard.boardCode}"
            state.publicEventBoard.isLive && state.publicEventBoard.boardCode.isNotBlank() ->
                "${webBaseUrl.trimEnd('/')}/?eventBoard=${state.publicEventBoard.boardCode}"
            else -> webBaseUrl
        }

        slides.forEach { sl ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, sl.slideNumber).create())
            val c = page.canvas
            c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
            c.drawRect(0f, 0f, width.toFloat(), 8f, accentPaint)

            c.drawText(sl.eyebrow, 48f, 54f, eyebrowPaint)
            c.drawText(sl.title.take(64), 48f, 94f, titlePaint)

            val contentRight = if (sl.slideNumber == 4) 710f else 912f
            c.drawRoundRect(RectF(44f, 118f, contentRight, 470f), 16f, 16f, cardPaint)

            var y = 158f
            val maxChars = if (sl.slideNumber == 4) 68 else 90
            sl.bullets.forEach { b ->
                wrapLines(b, maxChars).take(2).forEachIndexed { idx, ln ->
                    if (y <= 452f) {
                        val prefix = if (idx == 0) "• " else "   "
                        c.drawText(prefix + ln, 66f, y, bulletPaint)
                        y += 28f
                    }
                }
                y += 6f
            }

            if (sl.slideNumber == 4) {
                val matrix = QrCodeGenerator.encodeMatrix(qrUrl)
                val qrBox = 176f
                val qrLeft = 742f
                val qrTop = 148f
                c.drawRoundRect(RectF(qrLeft - 10f, qrTop - 10f, qrLeft + qrBox + 10f, qrTop + qrBox + 10f), 12f, 12f, qrWhite)
                val quiet = 2
                val grid = (matrix.size + quiet * 2).coerceAtLeast(1)
                val cell = qrBox / grid.toFloat()
                for (r in matrix.indices) {
                    for (col in matrix[r].indices) {
                        if (matrix[r][col]) {
                            val lx = qrLeft + (col + quiet) * cell
                            val ly = qrTop + (r + quiet) * cell
                            c.drawRect(lx, ly, lx + cell + 0.35f, ly + cell + 0.35f, qrDark)
                        }
                    }
                }
                c.drawText("Scan Live Portal", qrLeft + 18f, qrTop + qrBox + 34f, eyebrowPaint)
            }

            c.drawText("${sl.footerNote}  •  Slide ${sl.slideNumber}/${slides.size}", 48f, 506f, footerPaint)
            doc.finishPage(page)
        }

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "Frontier_Roundtable_Committee_Slides_${state.selectedCycleYear}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    // -------------------------------------------------------------------------
    // 2-Page Ready-to-Send "Unit Leader & Parent Event Guide" PDF Compiler
    // -------------------------------------------------------------------------

    suspend fun exportTwoPageLeaderGuidePdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity,
        webBaseUrl: String,
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 46, 58) }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(243, 248, 250) }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 216, 223)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(167, 243, 208)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 68, 84)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 36, 42)
            textSize = 11f
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 28, 34)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(92, 112, 122)
            textSize = 10f
        }
        val qrDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(12, 24, 30) }

        val venueGps = V700CommandSuite.lookupVenueGps(activity.venue)
        val matchedVenue = state.venueDirectory.firstOrNull {
            activity.venue.contains(it.name, ignoreCase = true) || it.name.contains(activity.venue, ignoreCase = true)
        }
        val qrTarget = when {
            activity.registrationUrl.isNotBlank() -> activity.registrationUrl
            state.publicEventBoard.isLive && state.publicEventBoard.boardCode.isNotBlank() ->
                "${webBaseUrl.trimEnd('/')}/?eventBoard=${state.publicEventBoard.boardCode}"
            else -> webBaseUrl
        }
        val parsedDate = ActivitiesDomainLogic.parseIsoDate(activity.targetDate)
        val earlyCutoff = parsedDate?.minusDays(21)?.toString() ?: "-21 days"
        val regClose = parsedDate?.minusDays(5)?.toString() ?: "-5 days"
        val feeText = if (activity.feePerYouth > 0.0) {
            String.format(Locale.US, "$%.2f / Scout", activity.feePerYouth)
        } else {
            "See Black Pug / Council Registration Link"
        }

        // ==================== PAGE 1: OVERVIEW, GPS, ADVANCEMENT & QR ====================
        val p1 = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val c1 = p1.canvas
        c1.drawRect(0f, 0f, pageWidth.toFloat(), 108f, headerBg)
        c1.drawText("HAWK MOUNTAIN COUNCIL • FRONTIER DISTRICT LEADER & PARENT GUIDE", 36f, 34f, whiteSub)
        c1.drawText(activity.title.take(44), 36f, 64f, whiteBold)
        whiteSub.color = Color.rgb(220, 238, 244)
        c1.drawText(
            "${ActivityTrack.label(activity.track)} • ${activity.seasonLabel} ${activity.cycleYear} • ${if (activity.isOvernightEvent) "Overnight Short-Term Camp" else "Single-Day District Event"}",
            36f,
            88f,
            whiteSub,
        )

        // Box 1: Key Event Facts + QR Code
        val factsRect = RectF(36f, 126f, 576f, 314f)
        c1.drawRoundRect(factsRect, 10f, 10f, boxFill)
        c1.drawRoundRect(factsRect, 10f, 10f, boxBorder)
        c1.drawText("1. EVENT SNAPSHOT, VENUE GPS & REGISTRATION", 50f, 148f, secTitle)

        c1.drawText("Event Date:", 50f, 172f, boldBody)
        c1.drawText("${activity.targetDate.ifBlank { "Date TBA" }} (${DateLockStatus.label(activity.dateLockStatus)})", 136f, 172f, bodyPaint)
        c1.drawText("Venue:", 50f, 194f, boldBody)
        c1.drawText(activity.venue.ifBlank { "Frontier District Venue TBA" }.take(44), 136f, 194f, bodyPaint)
        c1.drawText("WGS84 GPS:", 50f, 216f, boldBody)
        c1.drawText(
            String.format(Locale.US, "%.4f, %.4f  •  Parking: %.4f, %.4f", venueGps.hqLat, venueGps.hqLon, venueGps.parkingLat, venueGps.parkingLon),
            136f,
            216f,
            bodyPaint,
        )
        c1.drawText("Youth Fee:", 50f, 238f, boldBody)
        c1.drawText(feeText, 136f, 238f, bodyPaint)
        c1.drawText("Deadlines:", 50f, 260f, boldBody)
        c1.drawText("Early-Bird: $earlyCutoff  •  Reg Closes: $regClose", 136f, 260f, bodyPaint)
        c1.drawText("Rain Backup:", 50f, 282f, boldBody)
        c1.drawText((matchedVenue?.rainBackup ?: "Designated Pavilion / Indoor Hall").take(42), 136f, 282f, bodyPaint)

        // Vector QR inside Box 1 right side
        val matrix = QrCodeGenerator.encodeMatrix(qrTarget)
        val qrSize = 128f
        val qrLeft = 432f
        val qrTop = 148f
        val quiet = 2
        val grid = (matrix.size + quiet * 2).coerceAtLeast(1)
        val cell = qrSize / grid.toFloat()
        c1.drawRoundRect(RectF(qrLeft - 6f, qrTop - 6f, qrLeft + qrSize + 6f, qrTop + qrSize + 6f), 8f, 8f, boxBorder)
        for (r in matrix.indices) {
            for (col in matrix[r].indices) {
                if (matrix[r][col]) {
                    val lx = qrLeft + (col + quiet) * cell
                    val ly = qrTop + (r + quiet) * cell
                    c1.drawRect(lx, ly, lx + cell + 0.3f, ly + cell + 0.3f, qrDark)
                }
            }
        }
        c1.drawText("Scan Reg / Live Board", qrLeft + 6f, qrTop + qrSize + 18f, mutedPaint)

        // Box 2: Advancement & Merit Badge Value
        val advRect = RectF(36f, 332f, 576f, 498f)
        c1.drawRoundRect(advRect, 10f, 10f, boxFill)
        c1.drawRoundRect(advRect, 10f, 10f, boxBorder)
        c1.drawText("2. ADVANCEMENT, ADVENTURES & MERIT BADGE VALUE", 50f, 354f, secTitle)
        val advList = activity.advancementTags.ifEmpty {
            AdvancementRequirementCatalog.presetsForTrack(activity.track).take(4)
        }
        var ay = 378f
        advList.take(6).forEach { tag ->
            if (ay <= 480f) {
                c1.drawText("✓  ${tag.take(78)}", 54f, ay, bodyPaint)
                ay += 19f
            }
        }

        // Box 3: Check-In Logistics & Promo Notes
        val notesRect = RectF(36f, 516f, 576f, 736f)
        c1.drawRoundRect(notesRect, 10f, 10f, boxFill)
        c1.drawRoundRect(notesRect, 10f, 10f, boxBorder)
        c1.drawText("3. UNIT CHECK-IN, PARKING & LEADER BRIEFING", 50f, 538f, secTitle)
        val logisticsLines = buildList {
            if (activity.checkInLogisticsNotes.isNotBlank()) {
                activity.checkInLogisticsNotes.lines().filter { it.isNotBlank() }.forEach { add(it.trim()) }
            } else {
                add("Check in ONE adult unit leader at Frontier HQ Canopy with aggregate Youth + Adult headcounts.")
                add("Strictly Zero Youth PII collected at District HQ — keep AHMR Medical Forms Parts A & B with your unit.")
                add("Unload gear/trailers in designated drop zone, then park personal vehicles in main lot.")
            }
            if (activity.promoNotes.isNotBlank()) {
                activity.promoNotes.lines().filter { it.isNotBlank() }.take(4).forEach { add(it.trim()) }
            }
        }
        var ly = 562f
        logisticsLines.forEach { ln ->
            wrapLines(ln, 78).take(2).forEach { w ->
                if (ly <= 720f) {
                    c1.drawText("•  $w", 54f, ly, bodyPaint)
                    ly += 19f
                }
            }
        }

        c1.drawText(
            "Page 1 of 2 • Frontier District Activities (${state.profile.name}) • Hawk Mountain Council (610) 926-3406",
            36f,
            764f,
            mutedPaint,
        )
        doc.finishPage(p1)

        // ==================== PAGE 2: PACKING LIST, RUN-OF-SHOW & SAFETY ====================
        val p2 = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 2).create())
        val c2 = p2.canvas
        c2.drawRect(0f, 0f, pageWidth.toFloat(), 84f, headerBg)
        whiteSub.color = Color.rgb(167, 243, 208)
        c2.drawText("PAGE 2 • PACKING LIST, SCHEDULE & SCOUTING AMERICA SAFE PROTOCOL", 36f, 32f, whiteSub)
        c2.drawText("${activity.title.take(44)} — Event-Day Schedule & Gear", 36f, 60f, whiteBold)

        // Box 4: Packing & Unit Gear Checklist
        val packRect = RectF(36f, 104f, 576f, 294f)
        c2.drawRoundRect(packRect, 10f, 10f, boxFill)
        c2.drawRoundRect(packRect, 10f, 10f, boxBorder)
        c2.drawText("4. SCOUT & UNIT PACKING CHECKLIST", 50f, 126f, secTitle)
        val packItems = activity.packingListNotes
            .lines()
            .map { it.trim().removePrefix("-").removePrefix("•").trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { defaultPackingListForTrack(activity.track, activity.isOvernightEvent) }
        var py = 150f
        packItems.take(7).forEach { item ->
            wrapLines(item, 76).take(2).forEachIndexed { idx, w ->
                if (py <= 278f) {
                    val mark = if (idx == 0) "[  ]  " else "       "
                    c2.drawText(mark + w, 54f, py, bodyPaint)
                    py += 19f
                }
            }
        }

        // Box 5: Event-Day Run-of-Show Schedule
        val rosRect = RectF(36f, 312f, 576f, 546f)
        c2.drawRoundRect(rosRect, 10f, 10f, boxFill)
        c2.drawRoundRect(rosRect, 10f, 10f, boxBorder)
        c2.drawText("5. EVENT-DAY RUN-OF-SHOW TIMELINE", 50f, 334f, secTitle)
        val rosLines = if (activity.runOfShow.isNotEmpty()) {
            activity.runOfShow.map { b ->
                val role = if (b.ownerRole.isNotBlank()) " (${b.ownerRole})" else ""
                "${b.timeLabel.ifBlank { "TBD" }}  —  ${b.title}$role"
            }
        } else {
            listOf(
                "7:45 AM  —  Volunteer Support Team Arrival & SAFE Range/Station Pre-Flight",
                "8:15 AM  —  HQ Unit Leader Check-In & Patch/Scorecard Packet Pickup",
                "8:50 AM  —  Opening Flags, Safety Briefing & Rotation Bell Check",
                "9:05 AM  —  Morning Program Stations / Heats Begin",
                "12:15 PM —  Scorecard Turn-In, Lunch / Cracker-Barrel & Chief Judge Audit",
                "1:00 PM  —  Closing Flags, Participation Streamers, Awards & Leave-No-Trace",
            )
        }
        var ry = 358f
        rosLines.take(9).forEach { rln ->
            if (ry <= 530f) {
                c2.drawText(rln.take(80), 54f, ry, bodyPaint)
                ry += 20f
            }
        }

        // Box 6: Scouting America SAFE, Weather Hold & Emergency Contacts
        val safeRect = RectF(36f, 564f, 576f, 736f)
        c2.drawRoundRect(safeRect, 10f, 10f, boxFill)
        c2.drawRoundRect(safeRect, 10f, 10f, boxBorder)
        c2.drawText("6. SCOUTING AMERICA SAFE, WEATHER HOLD & EMERGENCY CONTACTS", 50f, 586f, secTitle)
        val safeLines = listOf(
            "Two-Deep Leadership & YPT: Registered 21+ two-deep adult leadership & no 1-on-1 contact enforced at all bays.",
            "30-Minute GTSS Weather Hold: On thunder/lightning, outdoor stations pause 30 min; muster by unit at Rain Shelter.",
            "Event Radio Net: FRS/GMRS Ch 1 = Event HQ  •  Ch 3 = Medical / First Aid Tent  •  Emergency: Dial 911 first.",
            "Nearest Hospital ER: ${(venueGps.erName).take(58)}",
            "District Activities Lead: ${state.profile.name} (${state.profile.roleTitle})",
            "Beaver Family Service Center: (610) 926-3406 • Frontier DE Abby Rose Wertman ext. 1233 • Program ext. 1225",
        )
        var sy = 610f
        safeLines.forEach { sl ->
            if (sy <= 724f) {
                c2.drawText("•  ${sl.take(82)}", 54f, sy, bodyPaint)
                sy += 20f
            }
        }

        c2.drawText(
            "Page 2 of 2 • Ready-to-Send Unit Leader & Parent Event Guide • Strictly Zero Youth PII",
            36f,
            764f,
            mutedPaint,
        )
        doc.finishPage(p2)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeSlug = activity.title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Event" }
        val outFile = File(outDir, "Frontier_Leader_Guide_${safeSlug}_${activity.cycleYear}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun wrapLines(text: String, maxChars: Int): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        if (words.isEmpty()) return listOf("")
        val out = mutableListOf<String>()
        var cur = StringBuilder()
        for (w in words) {
            if (cur.isEmpty()) {
                cur.append(w)
            } else if (cur.length + 1 + w.length <= maxChars) {
                cur.append(' ').append(w)
            } else {
                out += cur.toString()
                cur = StringBuilder(w)
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }
}
