package com.chadgeist.frontieractivities.util

import android.graphics.Bitmap
import android.util.Base64
import com.chadgeist.frontieractivities.model.*
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// =========================================================================
// v8.0.0 FLAGSHIP SUITE (100% USER-ONLY DATA — ZERO PRE-SEEDED RECORDS)
// =========================================================================

object PlaybookTemplateKind {
    const val PINEWOOD_DERBY = "PINEWOOD_DERBY"
    const val FIRST_AID_MEET = "FIRST_AID_MEET"
    const val KLONDIKE_CAMPOREE = "KLONDIKE_CAMPOREE"
    const val CUB_OUTDOOR_FEST = "CUB_OUTDOOR_FEST"
    const val SHOOTING_SPORTS = "SHOOTING_SPORTS"
    const val DAY_CAMP_SUPPORT = "DAY_CAMP_SUPPORT"

    val allOrdered = listOf(
        PINEWOOD_DERBY to "🏁 Pinewood Derby",
        FIRST_AID_MEET to "🚑 First Aid Meet",
        KLONDIKE_CAMPOREE to "🛷 Klondike / Camporee",
        CUB_OUTDOOR_FEST to "🏕️ Cub Fall / Spring",
        SHOOTING_SPORTS to "🏹 Shooting Sports Range",
        DAY_CAMP_SUPPORT to "☀️ Day Camp Support",
    )
}

object FacilityRequestKind {
    const val HMSR_CAMP_FACILITY = "HMSR_CAMP_FACILITY"
    const val NON_COUNCIL_COI = "NON_COUNCIL_COI"

    fun label(kind: String): String = when (kind) {
        NON_COUNCIL_COI -> "Non-Council Venue & COI Request"
        else -> "HMSR / Council Camp & Range Reservation"
    }
}

object FacilityRequestStatus {
    const val DRAFT = "DRAFT"
    const val SENT_TO_COLE_ABBY = "SENT_TO_COLE_ABBY"
    const val CONFIRMED = "CONFIRMED"

    val ordered = listOf(DRAFT, SENT_TO_COLE_ABBY, CONFIRMED)

    fun label(status: String): String = when (status) {
        SENT_TO_COLE_ABBY -> "Sent to Cole (1218) & Abby (1233)"
        CONFIRMED -> "Confirmed & COI on File ✓"
        else -> "Draft Packet"
    }

    fun next(status: String): String {
        val idx = ordered.indexOf(status)
        return if (idx < 0) SENT_TO_COLE_ABBY else ordered[(idx + 1) % ordered.size]
    }
}

data class FacilityCoiRequestEntry(
    val id: String,
    val activityId: String = "",
    val activityTitle: String = "",
    val eventDate: String = "",
    val requestKind: String = FacilityRequestKind.HMSR_CAMP_FACILITY,
    val facilityOrHolderName: String,
    val holderAddress: String = "",
    val setupWindow: String = "7:00 AM – 3:00 PM",
    val rangesAndAreas: String = "",
    val estimatedHeadcount: Int = 60,
    val stcaOrRangeLead: String = "",
    val status: String = FacilityRequestStatus.DRAFT,
    val notes: String = "",
)

data class GearLoanEntry(
    val id: String,
    val gearName: String,
    val borrowerUnit: String,
    val borrowerContactName: String = "",
    val borrowerPhone: String = "",
    val borrowerEmail: String = "",
    val checkoutDate: String,
    val dueBackDate: String = "",
    val returnedDate: String = "",
    val conditionNotes: String = "",
    val photoDataUrl: String = "",
) {
    val isReturned: Boolean
        get() = returnedDate.isNotBlank()

    fun isOverdue(today: LocalDate = LocalDate.now()): Boolean {
        if (isReturned || dueBackDate.isBlank()) return false
        val due = ActivitiesDomainLogic.parseIsoDate(dueBackDate) ?: return false
        return due.isBefore(today)
    }
}

object VoiceMemoBucket {
    const val ACTION_ITEM = "ACTION_ITEM"
    const val EVENT_AAR_FIX = "EVENT_AAR_FIX"
    const val ROUNDTABLE_NOTE = "ROUNDTABLE_NOTE"

    val allOrdered = listOf(
        ACTION_ITEM to "Action Item",
        EVENT_AAR_FIX to "Event AAR Fix",
        ROUNDTABLE_NOTE to "Roundtable Note",
    )

    fun label(bucket: String): String = when (bucket) {
        EVENT_AAR_FIX -> "Event AAR Fix"
        ROUNDTABLE_NOTE -> "Roundtable Note"
        else -> "Action Item"
    }
}

data class VoiceFieldMemo(
    val id: String,
    val transcript: String,
    val targetBucket: String = VoiceMemoBucket.ACTION_ITEM,
    val orgSection: String = "FRONTIER_DISTRICT",
    val linkedActivityId: String = "",
    val sourceDevice: String = "PIXEL_PHONE",
    val createdAtLabel: String = "",
)

data class CustomCompCriterion(
    val id: String,
    val label: String,
    val maxPoints: Int = 25,
)

data class CustomCompEntry(
    val id: String,
    val unitLabel: String, // e.g. Pack or Troop # (Zero Youth PII)
    val teamOrDenName: String, // e.g. Patrol Name, Den, or Car/Crew # (Zero Youth PII)
    val scoresByCriterionId: Map<String, Int> = emptyMap(),
    val judgeNotes: String = "",
)

data class CustomCompetition(
    val id: String,
    val title: String,
    val track: String = ActivityTrack.SCOUTS_BSA,
    val linkedActivityId: String = "",
    val criteria: List<CustomCompCriterion> = listOf(
        CustomCompCriterion("c1", "Skill & Execution", 40),
        CustomCompCriterion("c2", "Teamwork & Scout Spirit", 30),
        CustomCompCriterion("c3", "Safety & Readiness", 30),
    ),
    val entries: List<CustomCompEntry> = emptyList(),
) {
    val maxPossiblePoints: Int
        get() = criteria.sumOf { it.maxPoints.coerceAtLeast(1) }
}

data class CustomCompStanding(
    val rank: Int,
    val entryId: String,
    val unitLabel: String,
    val teamOrDenName: String,
    val totalPoints: Int,
    val primaryCriterionPoints: Int,
    val maxPossiblePoints: Int,
    val breakdownSummary: String,
    val judgeNotes: String,
)

data class LostAndFoundItem(
    val id: String,
    val itemCode: String, // e.g. "LF-01" (Zero Youth PII)
    val activityId: String = "",
    val description: String,
    val foundAtZone: String = "Station Area",
    val pickupLocation: String = "HQ Check-In Canopy",
    val claimedByUnit: String = "",
    val isClaimed: Boolean = false,
    val photoDataUrl: String = "",
)

object V800CommandSuite {

    // =========================================================================
    // 1. 1-TAP PLAYBOOK TEMPLATE GENERATOR (ONLY APPLIED WHEN USER TAPS IT)
    // =========================================================================
    fun applyPlaybookTemplateToActivity(
        activity: DistrictActivity,
        templateKind: String,
    ): DistrictActivity {
        val ts = System.currentTimeMillis()
        val (tasks, ros, overnight) = when (templateKind) {
            PlaybookTemplateKind.PINEWOOD_DERBY -> Triple(
                listOf(
                    "Confirm 18-month date lock with Council Activities Committee",
                    "Reserve gymnasium / hall with PA sound, pit tables & COI (ext. 1218 / 1233)",
                    "Verify 4-lane track, electronic timer & calibrated 5.00 oz digital scale",
                    "Distribute official Frontier Pinewood Derby rules at 2nd-Wed Roundtable",
                    "Order speed trophies, design ribbons & patches (-45d cutoff, ext. 1210)",
                    "Staff inspection table, pit repair crew, race control & MC",
                    "Submit financial closeout & AAR notes to Linda Preston (ext. 1212)",
                ),
                listOf(
                    RunOfShowBlock("ros-1-$ts", "7:30 AM", "Track Assembly & Timer Calibration", "Track Crew"),
                    RunOfShowBlock("ros-2-$ts", "8:30 AM", "5.00 oz Weigh-In, Inspection & Car Impound", "Inspection Lead"),
                    RunOfShowBlock("ros-3-$ts", "9:30 AM", "Opening Flags & Perfect-N Heats Launch", "Race MC"),
                    RunOfShowBlock("ros-4-$ts", "11:45 AM", "Championship Standings & Design Judging", "Activities Chair"),
                    RunOfShowBlock("ros-5-$ts", "12:15 PM", "Trophy Ceremony & Track Pack-Out", "All Staff"),
                ),
                false,
            )

            PlaybookTemplateKind.FIRST_AID_MEET -> Triple(
                listOf(
                    "Confirm 18-month Fall date lock with Council Activities Committee",
                    "Reserve camp / hall capable of spacing 5 isolated medical scenario bays",
                    "Select 5 sealed medical scenarios & print judge rubrics + moulage cards",
                    "Recruit EMT / RN / WFA station judges & open Live Multi-Judge Room QR",
                    "Promote Troop patrol registration with District Commissioner & Ambassador",
                    "Stage patrol ribbons, top-3 plaques (-45d, ext. 1210) & First Aid totes",
                    "Complete accounting closeout (ext. 1212) & roll AAR improvements forward",
                ),
                listOf(
                    RunOfShowBlock("ros-1-$ts", "7:45 AM", "EMT / Judge Briefing & Rubric Calibration", "Chief Judge"),
                    RunOfShowBlock("ros-2-$ts", "8:30 AM", "Troop Patrol Check-In & Patrol Kit Inspection", "HQ Desk"),
                    RunOfShowBlock("ros-3-$ts", "9:00 AM", "Opening Flags & Timed Problems #1–#3", "Floor Marshal"),
                    RunOfShowBlock("ros-4-$ts", "10:45 AM", "Timed Problems #4–#5 & Multi-Judge Score Merge", "Station Judges"),
                    RunOfShowBlock("ros-5-$ts", "12:00 PM", "Top Patrol Awards & Clinical Debrief", "Activities Chair"),
                ),
                false,
            )

            PlaybookTemplateKind.KLONDIKE_CAMPOREE -> Triple(
                listOf(
                    "Confirm 18-month date lock & HMSR reservation with Cole Mitchell (ext. 1218)",
                    "Verify 5-Year Short-Term Camp Administrator (STCA) & NCAP compliance",
                    "Assign 6 Yukon Town Mayors & 14-point sled gear inspection crew",
                    "Designate Event Health Officer / EMT Tent & 30m Weather Hold shelter",
                    "Publish Klondike leader guide & sled equipment list at Roundtable",
                    "Order custom event patches & gold nugget tokens (-45d, ext. 1210)",
                    "Reconcile receipts with Linda Preston (ext. 1212) & log unit turnout",
                ),
                listOf(
                    RunOfShowBlock("ros-1-$ts", "7:30 AM", "Mayor Briefing & Yukon Town Trail Setup", "Camporee Lead"),
                    RunOfShowBlock("ros-2-$ts", "8:30 AM", "Patrol Gate Check-In & 14-Point Sled Inspection", "Trail Marshal"),
                    RunOfShowBlock("ros-3-$ts", "9:15 AM", "Opening Ceremony & Yukon Trail Rotations", "Town Mayors"),
                    RunOfShowBlock("ros-4-$ts", "1:30 PM", "Timed Sled Sprint Finals & Cracker Barrel", "Starter Crew"),
                    RunOfShowBlock("ros-5-$ts", "3:00 PM", "Awards Recognition & Leave No Trace Sweep", "Activities Chair"),
                ),
                true,
            )

            PlaybookTemplateKind.SHOOTING_SPORTS -> Triple(
                listOf(
                    "Reserve HMSR Archery / BB / Slingshot ranges via Cole Mitchell (ext. 1218)",
                    "Confirm current NRA / Scouting America Rangemaster credentials on Support Team",
                    "Verify Scouting America SAFE range ratios, safety briefing & eye/arm gear",
                    "Build conflict-free Den/Patrol rotation schedule & hydration igloos",
                    "Coordinate Black Pug registration & break-even fee with Abby (ext. 1233)",
                    "Submit post-event safety & financial closeout to Beaver Service Center",
                ),
                listOf(
                    RunOfShowBlock("ros-1-$ts", "7:45 AM", "Range Safety Inspection & Equipment Staging", "Rangemasters"),
                    RunOfShowBlock("ros-2-$ts", "8:45 AM", "Unit Check-In & Mandatory Range Safety Brief", "HQ & Range Officer"),
                    RunOfShowBlock("ros-3-$ts", "9:15 AM", "Period 1–4 Range & Scoutcraft Rotations", "Station Leads"),
                    RunOfShowBlock("ros-4-$ts", "12:15 PM", "Range Cold / Brass & Arrow Sweep + Patch Handoff", "All Staff"),
                ),
                false,
            )

            PlaybookTemplateKind.DAY_CAMP_SUPPORT -> Triple(
                listOf(
                    "Meet with District Day Camp Lead on needed supplemental stations & roles",
                    "Broadcast Volunteer Shift QR at Roundtable to fill open Day Camp slots",
                    "Verify adult YPT & Hazardous Weather training with Andrew Heizmann",
                    "Stage 5-gal hydration igloos, shade canopies & allergy-safe hospitality",
                    "Support camper drop-off, station bell rotations & safe dismissal",
                ),
                listOf(
                    RunOfShowBlock("ros-1-$ts", "7:45 AM", "Day Camp Staff Huddle & Radio Check", "Day Camp Lead"),
                    RunOfShowBlock("ros-2-$ts", "8:30 AM", "Camper Drop-Off & Den Walker Staging", "Operations"),
                    RunOfShowBlock("ros-3-$ts", "9:00 AM", "Morning Station Rotations & Hydration Sweeps", "Support Team"),
                    RunOfShowBlock("ros-4-$ts", "3:30 PM", "Closing Flags & Verified Dismissal Check-Out", "Operations"),
                ),
                false,
            )

            else -> Triple(
                listOf(
                    "Confirm 18-month date lock with Council Activities Committee",
                    "Reserve outdoor camp / pavilion & rain backup + COI (ext. 1218 / 1233)",
                    "Verify BALOO-trained Cub outdoor leadership & SAFE pre-flight",
                    "Build 6-station Den Rotation Matrix & recruit Support Team station leads",
                    "Order custom 3-inch event patches (-45d cutoff, Victoria Krott ext. 1210)",
                    "Drive Pack registrations at 2nd-Wed Roundtable & submit closeout (ext. 1212)",
                ),
                listOf(
                    RunOfShowBlock("ros-1-$ts", "8:00 AM", "Station Setup, Radios & Health Officer Check", "Support Team"),
                    RunOfShowBlock("ros-2-$ts", "9:00 AM", "Pack Gate Check-In & Den Grouping", "HQ Canopy"),
                    RunOfShowBlock("ros-3-$ts", "9:30 AM", "Opening Flags & Den Station Rotations", "Station Leads"),
                    RunOfShowBlock("ros-4-$ts", "12:15 PM", "Closing Patch Handoff & Leave No Trace Sweep", "Activities Chair"),
                ),
                false,
            )
        }

        val existingTitlesLower = activity.checklist.map { it.title.trim().lowercase() }.toSet()
        val addedChecklist = tasks
            .filterNot { it.trim().lowercase() in existingTitlesLower }
            .mapIndexed { idx, title ->
                ChecklistTask(
                    id = "tpl-$ts-$idx",
                    title = title,
                    done = false,
                )
            }

        return activity.copy(
            isOvernightEvent = activity.isOvernightEvent || overnight,
            checklist = activity.checklist + addedChecklist,
            runOfShow = if (activity.runOfShow.isEmpty()) ros else activity.runOfShow,
        )
    }

    // =========================================================================
    // 2. FACILITY, RANGE & COI REQUEST PACKET (COLE EXT. 1218 & ABBY EXT. 1233)
    // =========================================================================
    fun buildFacilityAndCoiPacketText(
        req: FacilityCoiRequestEntry,
        profile: ChairProfile,
    ): String = buildString {
        append("HAWK MOUNTAIN COUNCIL • FACILITY, RANGE & COI RESERVATION REQUEST\n")
        append("To: Cole Mitchell (Office Manager / Camping Support, ext. 1218) & Abby Rose Wertman (Frontier DE, ext. 1233)\n")
        append("CC: Rudolph Clay Mayrhofer (Frontier District Camping Committee Chair)\n")
        append("From: ${profile.name} (${profile.roleTitle}, ${profile.districtName} • BSA ID ${profile.bsaId})\n")
        append("Date Submitted: ${LocalDate.now()}\n")
        append("────────────────────────────────────────────\n\n")
        append("1. REQUEST TYPE & EVENT SUMMARY\n")
        append("• Request Type: ${FacilityRequestKind.label(req.requestKind)}\n")
        append("• District Event: ${req.activityTitle.ifBlank { "Frontier District Activity" }}\n")
        append("• Target Event Date: ${req.eventDate.ifBlank { "TBD (18m Planning)" }}\n")
        append("• Setup / Teardown Window: ${req.setupWindow.ifBlank { "7:00 AM – 3:00 PM" }}\n")
        append("• Estimated Total Headcount (Youth + Adults): ${req.estimatedHeadcount}\n\n")
        append("2. FACILITY / CERTIFICATE HOLDER & RANGE DETAILS\n")
        append("• Facility / Certificate Holder: ${req.facilityOrHolderName}\n")
        if (req.holderAddress.isNotBlank()) {
            append("• Certificate Holder Street Address: ${req.holderAddress}\n")
        }
        if (req.rangesAndAreas.isNotBlank()) {
            append("• Requested Areas / Pavilions / Ranges: ${req.rangesAndAreas}\n")
        }
        if (req.stcaOrRangeLead.isNotBlank()) {
            append("• Qualified Rangemaster / STCA / On-Site Safety Lead: ${req.stcaOrRangeLead}\n")
        }
        append("• Tracking Status: ${FacilityRequestStatus.label(req.status)}\n")
        if (req.notes.isNotBlank()) {
            append("\n3. SPECIAL LOGISTICS / COI INSTRUCTIONS\n")
            append("• ${req.notes}\n")
        }
    }

    // =========================================================================
    // 3. DISTRICT TRACK & GEAR LOAN SIGN-OUT HELPERS
    // =========================================================================
    fun buildGearLoanReturnSms(loan: GearLoanEntry, profile: ChairProfile): String {
        val duePart = if (loan.dueBackDate.isNotBlank()) " (due back ${loan.dueBackDate})" else ""
        return "Hi ${loan.borrowerContactName.ifBlank { "${loan.borrowerUnit} Leader" }} — friendly reminder from ${profile.name} (${profile.districtName} Activities) about returning the ${loan.gearName} borrowed by ${loan.borrowerUnit}$duePart. Let me know when works best for drop-off!"
    }

    // =========================================================================
    // 4. HANDS-FREE VOICE FIELD NOTES (PIXEL, PIXEL WATCH 4 & WEB HQ)
    // =========================================================================
    private val memoIdSeq = java.util.concurrent.atomic.AtomicLong(0L)

    fun fileVoiceFieldMemoIntoState(
        state: ActivitiesHubState,
        transcript: String,
        targetBucket: String = VoiceMemoBucket.ACTION_ITEM,
        orgSection: String = "FRONTIER_DISTRICT",
        linkedActivityId: String = "",
        sourceDevice: String = "PIXEL_PHONE",
        today: LocalDate = LocalDate.now(),
    ): Pair<ActivitiesHubState, String> {
        val clean = transcript.trim()
        if (clean.isBlank()) return state to "Voice memo was empty"
        val uid = "${System.currentTimeMillis()}-${memoIdSeq.incrementAndGet()}"
        val timeFmt = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val memo = VoiceFieldMemo(
            id = "vm-$uid",
            transcript = clean,
            targetBucket = targetBucket,
            orgSection = orgSection,
            linkedActivityId = linkedActivityId,
            sourceDevice = sourceDevice,
            createdAtLabel = "$today $timeFmt",
        )
        val updatedMemos = (listOf(memo) + state.voiceFieldMemos).take(60)

        return when (targetBucket) {
            VoiceMemoBucket.EVENT_AAR_FIX -> {
                val targetTrack = when (orgSection) {
                    "CUB_SCOUTS" -> ActivityTrack.CUB_SCOUTS
                    "SCOUTS_BSA" -> ActivityTrack.SCOUTS_BSA
                    "DAY_CAMP" -> ActivityTrack.DAY_CAMP
                    else -> null
                }
                val targetAct = state.activities.firstOrNull { it.id == linkedActivityId }
                    ?: state.activities.firstOrNull { targetTrack != null && it.track == targetTrack && it.cycleYear == state.selectedCycleYear }
                    ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
                    ?: state.activities.firstOrNull()

                if (targetAct != null) {
                    val existingFix = targetAct.aarFix.trim()
                    val nextFix = if (existingFix.isBlank()) "• $clean" else "$existingFix\n• $clean"
                    val nextActs = state.activities.map {
                        if (it.id == targetAct.id) it.copy(aarFix = nextFix) else it
                    }
                    state.copy(
                        activities = nextActs,
                        voiceFieldMemos = updatedMemos,
                    ) to "Filed voice note to ${targetAct.title} AAR Fixes"
                } else {
                    val fallbackAction = CommitteeActionItem(
                        id = "act-vm-$uid",
                        title = "[AAR Note] $clean",
                        ownerLabel = state.profile.name,
                    )
                    state.copy(
                        actionItems = listOf(fallbackAction) + state.actionItems,
                        voiceFieldMemos = updatedMemos,
                    ) to "No event created yet — saved voice note to Action Items"
                }
            }

            VoiceMemoBucket.ROUNDTABLE_NOTE -> {
                val rtDate = V500CommandSuite.computeRoundtableSchedule(today).nextDate.toString()
                val existingRt = state.meetingNotes.firstOrNull {
                    it.cadenceType == MeetingCadence.DISTRICT_RT && it.date == rtDate
                }
                val updatedNotes = if (existingRt != null) {
                    state.meetingNotes.map { n ->
                        if (n.id == existingRt.id) {
                            val merged = if (n.decisions.isBlank()) "• $clean" else "${n.decisions}\n• $clean"
                            n.copy(decisions = merged)
                        } else n
                    }
                } else {
                    listOf(
                        MeetingNote(
                            id = "mn-vm-$uid",
                            cadenceType = MeetingCadence.DISTRICT_RT,
                            date = rtDate,
                            summary = "Voice Field Memo (${sourceDevice.replace('_', ' ')})",
                            decisions = "• $clean",
                        )
                    ) + state.meetingNotes
                }
                state.copy(
                    meetingNotes = updatedNotes,
                    voiceFieldMemos = updatedMemos,
                ) to "Filed voice note to $rtDate Roundtable Notes"
            }

            else -> {
                val newItem = CommitteeActionItem(
                    id = "act-vm-$uid",
                    title = clean,
                    ownerLabel = state.profile.name,
                )
                state.copy(
                    actionItems = listOf(newItem) + state.actionItems,
                    voiceFieldMemos = updatedMemos,
                ) to "Added voice note to Action Items"
            }
        }
    }

    // =========================================================================
    // 5. CUSTOM COMPETITION SCORECARD ENGINE & OFFLINE JUDGE QR MERGE
    // =========================================================================
    fun computeCustomCompetitionStandings(comp: CustomCompetition): List<CustomCompStanding> {
        if (comp.entries.isEmpty()) return emptyList()
        val maxPts = comp.maxPossiblePoints
        val firstCritId = comp.criteria.firstOrNull()?.id.orEmpty()

        data class RawRow(
            val entry: CustomCompEntry,
            val total: Int,
            val primaryPts: Int,
            val breakdown: String,
        )

        val rows = comp.entries.map { entry ->
            var sum = 0
            val parts = comp.criteria.map { c ->
                val cap = c.maxPoints.coerceAtLeast(1)
                val v = (entry.scoresByCriterionId[c.id] ?: 0).coerceIn(0, cap)
                sum += v
                "${c.label}: $v/$cap"
            }
            val prim = (entry.scoresByCriterionId[firstCritId] ?: 0)
                .coerceIn(0, (comp.criteria.firstOrNull()?.maxPoints ?: 100).coerceAtLeast(1))
            RawRow(entry, sum, prim, parts.joinToString(" • "))
        }.sortedWith(
            compareByDescending<RawRow> { it.total }
                .thenByDescending { it.primaryPts }
                .thenBy { it.entry.unitLabel.lowercase() }
                .thenBy { it.entry.teamOrDenName.lowercase() }
        )

        return rows.mapIndexed { idx, r ->
            CustomCompStanding(
                rank = idx + 1,
                entryId = r.entry.id,
                unitLabel = r.entry.unitLabel,
                teamOrDenName = r.entry.teamOrDenName,
                totalPoints = r.total,
                primaryCriterionPoints = r.primaryPts,
                maxPossiblePoints = maxPts,
                breakdownSummary = r.breakdown,
                judgeNotes = r.entry.judgeNotes,
            )
        }
    }

    /**
     * Compact offline judge QR format (Zero Youth PII):
     * FAH1|CCOMP|<compTitle>|<unitLabel>~<teamName>~c1=35,c2=28;...
     */
    fun encodeCustomCompetitionQr(comp: CustomCompetition): String {
        val safeTitle = comp.title.replace("|", " ").replace(";", " ").trim()
        val encodedEntries = comp.entries.take(30).joinToString(";") { e ->
            val u = e.unitLabel.replace("~", " ").replace(";", " ").replace("|", " ").trim()
            val t = e.teamOrDenName.replace("~", " ").replace(";", " ").replace("|", " ").trim()
            val kv = e.scoresByCriterionId.entries.joinToString(",") { "${it.key}=${it.value}" }
            "$u~$t~$kv"
        }
        return "FAH1|CCOMP|$safeTitle|$encodedEntries"
    }

    fun mergeCustomCompetitionQrIntoComp(
        comp: CustomCompetition,
        qrPayload: String,
    ): Pair<CustomCompetition, Int>? {
        val parts = qrPayload.trim().split("|")
        if (parts.size < 4 || parts[0] != "FAH1" || parts[1] != "CCOMP") return null
        val rows = parts[3].split(";").filter { it.isNotBlank() }
        if (rows.isEmpty()) return comp to 0
        val current = comp.entries.toMutableList()
        var merged = 0

        rows.forEachIndexed { idx, row ->
            val segs = row.split("~")
            if (segs.size < 3) return@forEachIndexed
            val unitLbl = segs[0].trim()
            val teamLbl = segs[1].trim()
            if (unitLbl.isBlank() && teamLbl.isBlank()) return@forEachIndexed
            val scoreMap = segs[2].split(",")
                .mapNotNull { pair ->
                    val kv = pair.split("=")
                    if (kv.size == 2) kv[0].trim() to (kv[1].trim().toIntOrNull() ?: 0) else null
                }
                .toMap()
            val existingIdx = current.indexOfFirst {
                it.unitLabel.equals(unitLbl, ignoreCase = true) &&
                    it.teamOrDenName.equals(teamLbl, ignoreCase = true)
            }
            if (existingIdx >= 0) {
                val prev = current[existingIdx]
                current[existingIdx] = prev.copy(
                    scoresByCriterionId = prev.scoresByCriterionId + scoreMap,
                )
            } else {
                current += CustomCompEntry(
                    id = "cce-${System.currentTimeMillis()}-$idx",
                    unitLabel = unitLbl,
                    teamOrDenName = teamLbl,
                    scoresByCriterionId = scoreMap,
                )
            }
            merged += 1
        }
        return comp.copy(entries = current) to merged
    }

    fun buildCustomCompetitionAwardsPdfBody(
        comp: CustomCompetition,
        standings: List<CustomCompStanding>,
        profile: ChairProfile,
    ): String = buildString {
        append("${profile.districtName.uppercase()} • ${comp.title.uppercase()} OFFICIAL STANDINGS\n")
        append("Rubric (${comp.maxPossiblePoints} pts max): ${comp.criteria.joinToString(" • ") { "${it.label} (${it.maxPoints})" }}\n")
        append("Prepared by: ${profile.name} (${profile.roleTitle}) • Zero Youth PII\n")
        append("────────────────────────────────────────────\n\n")
        if (standings.isEmpty()) {
            append("• No teams/units scored yet.\n")
        } else {
            standings.forEach { s ->
                append("#${s.rank} ${s.unitLabel} — ${s.teamOrDenName}: ${s.totalPoints}/${s.maxPossiblePoints} pts\n")
                append("   ${s.breakdownSummary}\n")
                if (s.judgeNotes.isNotBlank()) {
                    append("   Note: ${s.judgeNotes}\n")
                }
                append("\n")
            }
        }
    }

    // =========================================================================
    // 6. LOST & FOUND COMPACT PHOTO THUMBNAIL (ZERO PII, < 7 KB FOR LIVE BOARD)
    // =========================================================================
    fun encodeCompactLostFoundPhotoDataUrl(bitmap: Bitmap, maxDimPx: Int = 160): String {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val scale = (maxDimPx.toFloat() / maxOf(w, h).toFloat()).coerceAtMost(1f)
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        val scaled = if (targetW == w && targetH == h) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 60, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }

    // =========================================================================
    // 7. 20-SECOND HANDS-FREE CHAIR AUDIO BRIEFING (100% USER-ONLY DATA)
    // =========================================================================
    fun buildChairMorningAudioBriefing(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val upcoming = state.activities
            .mapNotNull { act ->
                ActivitiesDomainLogic.parseIsoDate(act.targetDate)?.let { d -> act to d }
            }
            .filter { !it.second.isBefore(today) }
            .sortedBy { it.second }

        val rt = V500CommandSuite.computeRoundtableSchedule(today)
        val openActions = state.actionItems.count { !it.done }
        val activeLoans = state.gearLoans.count { !it.isReturned }
        val overdueLoans = state.gearLoans.count { it.isOverdue(today) }
        val pendingClaims = state.volunteerShiftBoard.pendingClaims.size

        return buildString {
            append("Frontier District Activities briefing for ${state.profile.name}. ")
            if (upcoming.isEmpty()) {
                append("You currently have zero upcoming events scheduled. ")
            } else {
                val next = upcoming.first()
                val days = ChronoUnit.DAYS.between(today, next.second)
                val whenPhrase = when (days) {
                    0L -> "today"
                    1L -> "tomorrow"
                    else -> "in $days days on ${next.first.targetDate}"
                }
                append("You have ${upcoming.size} upcoming scheduled event${if (upcoming.size == 1) "" else "s"}. ")
                append("Next up is ${next.first.title} $whenPhrase")
                if (next.first.venue.isNotBlank()) {
                    append(" at ${next.first.venue}")
                }
                append(". ")

                val nextGate = ActivitiesDomainLogic.computeAutoMilestones(next.first, today)
                    .firstOrNull { !it.isSatisfied }
                if (nextGate != null) {
                    append("Next milestone gate is ${nextGate.label}, due ${nextGate.dueDate}. ")
                }
            }

            if (openActions > 0) {
                append("You have $openActions open action item${if (openActions == 1) "" else "s"}. ")
            }
            if (overdueLoans > 0) {
                append("Alert: $overdueLoans district gear loan${if (overdueLoans == 1) " is" else "s are"} overdue for return. ")
            } else if (activeLoans > 0) {
                append("$activeLoans gear item${if (activeLoans == 1) " is" else "s are"} currently signed out to units. ")
            }
            if (pendingClaims > 0) {
                append("$pendingClaims volunteer shift claim${if (pendingClaims == 1) " is" else "s are"} waiting for approval. ")
            }

            val rtWhen = if (rt.daysUntil == 0L) "tonight" else "in ${rt.daysUntil} days on ${rt.nextDate}"
            append("Next second-Wednesday Frontier Roundtable is $rtWhen.")
        }
    }
}
