package com.chadgeist.frontieractivities.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.chadgeist.frontieractivities.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// =========================================================================
// 1. ZERO-LOGIN VOLUNTEER SELF-SIGNUP & STATION SHIFT BOARD (?volunteerBoard=<CODE>)
// =========================================================================

data class VolunteerShiftSlot(
    val id: String,
    val roleTitle: String,
    val stationLabel: String,
    val timeWindow: String,
    val focusTrack: String = ActivityTrack.CUB_SCOUTS,
    val neededCount: Int = 1,
    val filledCount: Int = 0,
)

data class VolunteerShiftClaim(
    val id: String,
    val shiftId: String,
    val shiftTitle: String,
    val volunteerName: String,
    val unitAffiliation: String = "",
    val credentialTagsCsv: String = "YPT",
    val yptExpirationDate: String = "",
    val contactNote: String = "",
    val updatedAt: String = "",
    val approvedIntoTeam: Boolean = false,
)

data class VolunteerShiftBoardState(
    val boardCode: String = "",
    val isOpen: Boolean = false,
    val focusedActivityId: String = "",
    val lastSyncedIso: String = "",
    val shifts: List<VolunteerShiftSlot> = V700CommandSuite.defaultVolunteerShifts(),
    val pendingClaims: List<VolunteerShiftClaim> = emptyList(),
)

// =========================================================================
// 2. KLONDIKE DERBY / CAMPOREE & CUB SPRING REGATTA / ROCKET / FISHING ENGINES
// =========================================================================

data class KlondikePatrolRun(
    val id: String,
    val unitLabel: String, // e.g. "Troop 358" (Zero Youth PII)
    val patrolName: String, // e.g. "Raven Patrol" (Zero Youth PII)
    val sledInspectionPoints: Int = 28, // 14 items * 2 pts = 0..28
    val checkedSledItems: List<String> = V700CommandSuite.KLONDIKE_14_POINT_SLED_ITEMS.map { it.first },
    val townSkillPoints: Map<String, Int> = emptyMap(), // townName -> 0..20 pts
    val goldNuggetsBonus: Int = 0, // 0..25 spirit/teamwork nuggets
    val sledRaceElapsedSec: Int = 0, // Timed sled sprint in seconds (0 = not yet timed)
    val mayorNotes: String = "",
)

data class KlondikePatrolStanding(
    val rank: Int,
    val unitLabel: String,
    val patrolName: String,
    val sledPoints: Int,
    val townPoints: Int,
    val nuggetsBonus: Int,
    val sprintBonusPoints: Int,
    val totalPoints: Int,
    val sledRaceElapsedSec: Int,
    val townsCompleted: Int,
)

data class KlondikeDerbyState(
    val meetTitle: String = "Frontier District Klondike Derby & Camporee",
    val towns: List<String> = V700CommandSuite.defaultKlondikeTowns(),
    val patrolRuns: List<KlondikePatrolRun> = emptyList(),
)

object SpringEventMode {
    const val RAINGUTTER_REGATTA = "RAINGUTTER_REGATTA"
    const val SPACE_ROCKET_DERBY = "SPACE_ROCKET_DERBY"
    const val FISHING_DERBY = "FISHING_DERBY"

    val ordered = listOf(RAINGUTTER_REGATTA, SPACE_ROCKET_DERBY, FISHING_DERBY)

    fun label(mode: String): String = when (mode) {
        SPACE_ROCKET_DERBY -> "Space Rocket / Stomp Rocket Derby"
        FISHING_DERBY -> "Cub Catch-and-Release Fishing Derby"
        else -> "Raingutter Regatta (Double-Elimination)"
    }

    fun craftPrefix(mode: String): String = when (mode) {
        SPACE_ROCKET_DERBY -> "Rocket #"
        FISHING_DERBY -> "Angler Tag #"
        else -> "Boat #"
    }
}

data class SpringCraftEntry(
    val id: String,
    val craftNumber: String, // e.g. "B-101" or "R-204" — Strictly Zero Youth PII
    val unitLabel: String, // e.g. "Pack 307"
    val rankLabel: String = "Wolf",
    val wins: Int = 0,
    val losses: Int = 0,
    val bestMetric: Double = 0.0, // Fastest sec, altitude ft, or longest fish inches
) {
    val isEliminated: Boolean
        get() = losses >= 2
}

data class SpringBracketMatch(
    val matchNumber: Int,
    val roundNumber: Int,
    val bracketSide: String, // "WINNERS", "CONSOLATION", "CHAMPIONSHIP"
    val craftA: String,
    val craftB: String, // "BYE" if odd count
    val winnerCraft: String = "",
)

data class CubSpringDerbyState(
    val eventMode: String = SpringEventMode.RAINGUTTER_REGATTA,
    val entries: List<SpringCraftEntry> = emptyList(),
    val matches: List<SpringBracketMatch> = emptyList(),
)

// =========================================================================
// 3. TWO-WAY UNIT GATE CHECK-IN & INSTANT UNIT AAR SURVEY (?eventBoard=<CODE>)
// =========================================================================

object UnitBoardSubmissionType {
    const val GATE_CHECKIN = "GATE_CHECKIN"
    const val UNIT_AAR = "UNIT_AAR"
    const val LNT_CHECKOUT = "LNT_CHECKOUT"
}

data class UnitBoardSubmission(
    val id: String,
    val submissionType: String, // "GATE_CHECKIN" or "UNIT_AAR"
    val unitLabel: String, // "Pack 307" or "Troop 358" (Zero Youth PII)
    val youthCount: Int = 0,
    val adultCount: Int = 0,
    val dietarySummary: String = "",
    val ratingStars: Int = 0, // 0 for check-in, 1..5 for AAR
    val aarKeep: String = "",
    val aarFix: String = "",
    val updatedAt: String = "",
    val appliedToActivity: Boolean = false,
)

// =========================================================================
// 5. PIXEL WATCH 4 TACTICAL RADIO DISPATCH & KLONDIKE WRIST STOPWATCH
// =========================================================================

object TacticalDispatchKind {
    const val GENERAL_HQ = "GENERAL_HQ"
    const val MEDICAL_NEEDED = "MEDICAL_NEEDED"
    const val WATER_REFILL = "WATER_REFILL"
    const val TRACK_READY = "TRACK_READY"
    const val GATE_COMPLETE = "GATE_COMPLETE"
    const val KLONDIKE_SPRINT = "KLONDIKE_SPRINT"

    fun badge(kind: String): String = when (kind) {
        MEDICAL_NEEDED -> "🚑 MEDICAL ASSIST"
        WATER_REFILL -> "🧊 WATER REFILL"
        TRACK_READY -> "🏁 TRACK READY"
        GATE_COMPLETE -> "✅ GATE COMPLETE"
        KLONDIKE_SPRINT -> "🛷 SLED SPRINT"
        else -> "📻 HQ DISPATCH"
    }

    fun defaultSpeech(kind: String, zone: String): String = when (kind) {
        MEDICAL_NEEDED -> "Attention Event Health Officer on Channel 3 Medical: assistance requested at $zone."
        WATER_REFILL -> "Attention Quartermaster and Hospitality crew: potable water igloo refill needed at $zone."
        TRACK_READY -> "Attention Cubmasters and Racers: the track at $zone is clear and ready for the next rank heat!"
        GATE_COMPLETE -> "Attention Station Leads: trailhead gate check-in is complete. All registered Frontier units are on-site."
        KLONDIKE_SPRINT -> "Klondike Sled Sprint time recorded from $zone!"
        else -> "Frontier HQ radio dispatch from $zone."
    }
}

data class TacticalDispatchAlert(
    val id: String,
    val kind: String,
    val zoneLabel: String,
    val message: String,
    val timestampLabel: String,
    val epochMs: Long,
    val resolved: Boolean = false,
)

// =========================================================================
// 6. REAL-WORLD WGS84 TRAILHEAD, PARADE FIELD, PARKING & HOSPITAL ER GPS
// =========================================================================

data class VenueGpsMetadata(
    val venueId: String,
    val venueName: String,
    val hqLat: Double,
    val hqLon: Double,
    val parkingLat: Double,
    val parkingLon: Double,
    val erName: String,
    val erAddress: String,
    val erLat: Double,
    val erLon: Double,
    val spanLatDeg: Double = 0.0036,
    val spanLonDeg: Double = 0.0048,
)

object V700CommandSuite {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    val KLONDIKE_14_POINT_SLED_ITEMS: List<Pair<String, String>> = listOf(
        "sled-flag" to "1. Patrol Flag Mounted on Sled",
        "sled-fa" to "2. Patrol Trail First Aid Kit",
        "sled-map" to "3. Orienteering Compass & Camp Map",
        "sled-fire" to "4. Flint/Steel, Matches & Dry Tinder",
        "sled-water" to "5. 2+ Quarts Potable Water / Warm Thermos",
        "sled-tarp" to "6. Emergency Shelter Tarp & Ground Pad",
        "sled-rope" to "7. 50 ft Rescue / Lashing Rope",
        "sled-cook" to "8. Trail Lunch / Hot Soup Pot & Stove",
        "sled-splint" to "9. Rigid Splint & Cravat Triangular Bandages",
        "sled-whistle" to "10. Emergency Signal Whistle",
        "sled-warmth" to "11. Spare Dry Wool Socks, Hat & Winter Gloves",
        "sled-lnt" to "12. Leave No Trace Trash Bag",
        "sled-safety" to "13. Sled Runners, Harness & Hardware Safe",
        "sled-roster" to "14. Buddy System & Patrol Headcount Card (Zero PII)",
    )

    fun defaultKlondikeTowns(): List<String> = listOf(
        "Town 1: Skagway First Aid",
        "Town 2: Chilkoot Knots & Lashings",
        "Town 3: Dawson Fire-Building",
        "Town 4: Yukon Compass & Bearings",
        "Town 5: Whitehorse Emergency Shelter",
        "Town 6: Nome Team Problem Solving",
    )

    fun defaultVolunteerShifts(): List<VolunteerShiftSlot> = listOf(
        VolunteerShiftSlot(
            id = "sh-checkin",
            roleTitle = "Trailhead / Gym Check-In & Patch Table",
            stationLabel = "HQ Check-In",
            timeWindow = "7:45 AM – 9:30 AM",
            focusTrack = ActivityTrack.CUB_SCOUTS,
            neededCount = 2,
            filledCount = 0,
        ),
        VolunteerShiftSlot(
            id = "sh-scale",
            roleTitle = "Pinewood 5.00 oz Scale & 6-Point Inspector",
            stationLabel = "Inspection Impound",
            timeWindow = "8:00 AM – 9:45 AM",
            focusTrack = ActivityTrack.CUB_SCOUTS,
            neededCount = 2,
            filledCount = 0,
        ),
        VolunteerShiftSlot(
            id = "sh-fa-judge",
            roleTitle = "First Aid Meet Medical Judge (EMT / RN / WFA / Scouter)",
            stationLabel = "Stations 1–5",
            timeWindow = "8:30 AM – 12:30 PM",
            focusTrack = ActivityTrack.SCOUTS_BSA,
            neededCount = 5,
            filledCount = 0,
        ),
        VolunteerShiftSlot(
            id = "sh-range",
            roleTitle = "Certified Archery / BB Shooting Sports Rangemaster",
            stationLabel = "Range Bay",
            timeWindow = "9:00 AM – 2:00 PM",
            focusTrack = ActivityTrack.CUB_SCOUTS,
            neededCount = 2,
            filledCount = 0,
        ),
        VolunteerShiftSlot(
            id = "sh-health",
            roleTitle = "Designated Event Health Officer & First Aid Tent",
            stationLabel = "Ch 3 Medical HQ",
            timeWindow = "7:45 AM – 2:30 PM",
            focusTrack = ActivityTrack.SCOUTS_BSA,
            neededCount = 1,
            filledCount = 0,
        ),
        VolunteerShiftSlot(
            id = "sh-hosp",
            roleTitle = "Hospitality, Coffee & Allergy-Safe Hydration Lead",
            stationLabel = "Commissary / Pavilion",
            timeWindow = "8:00 AM – 1:00 PM",
            focusTrack = ActivityTrack.CUB_SCOUTS,
            neededCount = 2,
            filledCount = 0,
        ),
    )

    fun generateVolunteerBoardCode(): String = buildString {
        append("VB")
        repeat(8) {
            append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
        }
    }

    fun buildVolunteerBoardJoinUrl(baseUrl: String, boardCode: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val encodedCode = URLEncoder.encode(boardCode.trim().uppercase(Locale.US), "UTF-8")
        return "$cleanBase/?volunteerBoard=$encodedCode"
    }

    fun encodeVolunteerShiftsJson(shifts: List<VolunteerShiftSlot>): String {
        val arr = JSONArray()
        shifts.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("roleTitle", s.roleTitle.take(100))
                    .put("stationLabel", s.stationLabel.take(60))
                    .put("timeWindow", s.timeWindow.take(60))
                    .put("focusTrack", s.focusTrack)
                    .put("neededCount", s.neededCount.coerceIn(1, 30))
                    .put("filledCount", s.filledCount.coerceIn(0, 30))
            )
        }
        return arr.toString()
    }

    /**
     * Approves an incoming volunteer shift claim into the Ad-Hoc Support Team roster
     * (idempotently by claim ID) and increments the corresponding shift's filledCount.
     */
    fun approveVolunteerClaimIntoTeam(
        state: ActivitiesHubState,
        claim: VolunteerShiftClaim,
        targetActivityId: String,
    ): ActivitiesHubState {
        val memberId = "tm-claim-${claim.id}"
        val parsedTags = claim.credentialTagsCsv
            .split(",", ";", " ")
            .map { it.trim().uppercase(Locale.US) }
            .filter { it in AdultCredentialTag.allOrdered }
            .distinct()
            .ifEmpty { listOf(AdultCredentialTag.YPT) }

        val contact = claim.contactNote.trim()
        val email = if (contact.contains("@")) contact.substringBefore(" ").trim() else ""
        val phone = if (contact.any { it.isDigit() } && !contact.contains("@")) contact else ""

        val matchedShift = state.volunteerShiftBoard.shifts.firstOrNull { it.id == claim.shiftId }
        val arrival = matchedShift?.timeWindow?.substringBefore("–")?.substringBefore("-")?.trim()
            ?.takeIf { it.isNotBlank() } ?: "7:45 AM"
        val radio = if (claim.shiftTitle.contains("Health", true) || claim.shiftTitle.contains("Medical", true)) {
            "Ch 3 Medical"
        } else if (claim.shiftTitle.contains("Check-In", true) || claim.shiftTitle.contains("Gate", true)) {
            "Ch 5 Reg/Parking"
        } else {
            "Ch 7 Stations"
        }

        val newMember = SupportTeamMember(
            id = memberId,
            name = claim.volunteerName.trim().ifBlank { "Frontier Volunteer" },
            focusTrack = matchedShift?.focusTrack ?: ActivityTrack.CUB_SCOUTS,
            assignedActivityId = targetActivityId,
            roleTitle = claim.shiftTitle.trim().ifBlank { "Event Station Support" },
            phone = phone,
            email = email,
            stage = TeamMemberStage.CONFIRMED,
            radioChannel = radio,
            arrivalTime = arrival,
            stationGearNotes = if (claim.unitAffiliation.isNotBlank()) "Unit: ${claim.unitAffiliation}" else "Signed up via Roundtable QR",
            credentialTags = parsedTags,
            yptExpirationDate = claim.yptExpirationDate.trim(),
        )

        val alreadyInTeam = state.teamMembers.any { it.id == memberId }
        val updatedMembers = if (alreadyInTeam) {
            state.teamMembers.map { if (it.id == memberId) newMember else it }
        } else {
            state.teamMembers + newMember
        }

        val updatedShifts = state.volunteerShiftBoard.shifts.map { s ->
            if (s.id == claim.shiftId && !claim.approvedIntoTeam) {
                s.copy(filledCount = (s.filledCount + 1).coerceAtMost(s.neededCount.coerceAtLeast(1)))
            } else s
        }

        val updatedClaims = state.volunteerShiftBoard.pendingClaims.map { c ->
            if (c.id == claim.id) c.copy(approvedIntoTeam = true) else c
        }

        return state.copy(
            teamMembers = updatedMembers,
            volunteerShiftBoard = state.volunteerShiftBoard.copy(
                shifts = updatedShifts,
                pendingClaims = updatedClaims,
            ),
        )
    }

    // =========================================================================
    // KLONDIKE DERBY & CAMPOREE STANDINGS ENGINE (Zero Youth PII)
    // =========================================================================

    fun computeKlondikeStandings(runs: List<KlondikePatrolRun>): List<KlondikePatrolStanding> {
        if (runs.isEmpty()) return emptyList()
        val timedRuns = runs.filter { it.sledRaceElapsedSec > 0 }.sortedBy { it.sledRaceElapsedSec }
        val sprintRankBonusById = timedRuns.mapIndexed { index, r ->
            val bonus = when (index) {
                0 -> 15
                1 -> 12
                2 -> 10
                3 -> 8
                else -> 5
            }
            r.id to bonus
        }.toMap()

        val unsorted = runs.map { run ->
            val sledPts = run.sledInspectionPoints.coerceIn(0, 28)
            val townPts = run.townSkillPoints.values.sumOf { it.coerceIn(0, 20) }
            val nuggets = run.goldNuggetsBonus.coerceIn(0, 25)
            val sprintPts = sprintRankBonusById[run.id] ?: 0
            KlondikePatrolStanding(
                rank = 0,
                unitLabel = run.unitLabel,
                patrolName = run.patrolName,
                sledPoints = sledPts,
                townPoints = townPts,
                nuggetsBonus = nuggets,
                sprintBonusPoints = sprintPts,
                totalPoints = sledPts + townPts + nuggets + sprintPts,
                sledRaceElapsedSec = run.sledRaceElapsedSec,
                townsCompleted = run.townSkillPoints.count { it.value > 0 },
            )
        }

        return unsorted
            .sortedWith(
                compareByDescending<KlondikePatrolStanding> { it.totalPoints }
                    .thenByDescending { it.townPoints + it.sledPoints }
                    .thenBy { if (it.sledRaceElapsedSec > 0) it.sledRaceElapsedSec else Int.MAX_VALUE }
                    .thenBy { it.patrolName }
            )
            .mapIndexed { idx, st -> st.copy(rank = idx + 1) }
    }

    fun formatElapsedMmSs(totalSec: Int): String {
        if (totalSec <= 0) return "--:--"
        val m = totalSec / 60
        val s = totalSec % 60
        return "%02d:%02d".format(m, s)
    }

    // =========================================================================
    // CUB SPRING RAINGUTTER REGATTA / ROCKET / FISHING DOUBLE-ELIMINATION ENGINE
    // =========================================================================

    fun generateNextDoubleEliminationRound(state: CubSpringDerbyState): CubSpringDerbyState {
        val active = state.entries.filter { !it.isEliminated }
        if (active.size < 2) return state
        // Prevent generating a new round while uncompleted matches exist
        if (state.matches.any { it.winnerCraft.isBlank() && it.craftB != "BYE" }) return state

        val nextRound = (state.matches.maxOfOrNull { it.roundNumber } ?: 0) + 1
        var nextMatchNum = (state.matches.maxOfOrNull { it.matchNumber } ?: 0) + 1
        val newMatches = mutableListOf<SpringBracketMatch>()

        val undefeated = active.filter { it.losses == 0 }.sortedByDescending { it.wins }
        val oneLoss = active.filter { it.losses == 1 }.sortedByDescending { it.wins }

        if (undefeated.size == 1 && oneLoss.size == 1) {
            // Grand Championship Heat!
            newMatches += SpringBracketMatch(
                matchNumber = nextMatchNum,
                roundNumber = nextRound,
                bracketSide = "CHAMPIONSHIP",
                craftA = undefeated[0].craftNumber,
                craftB = oneLoss[0].craftNumber,
            )
        } else {
            fun pairGroup(list: List<SpringCraftEntry>, side: String) {
                var idx = 0
                while (idx < list.size) {
                    val a = list[idx]
                    val b = list.getOrNull(idx + 1)
                    if (b != null) {
                        newMatches += SpringBracketMatch(
                            matchNumber = nextMatchNum++,
                            roundNumber = nextRound,
                            bracketSide = side,
                            craftA = a.craftNumber,
                            craftB = b.craftNumber,
                        )
                    } else if (list.size > 1) {
                        newMatches += SpringBracketMatch(
                            matchNumber = nextMatchNum++,
                            roundNumber = nextRound,
                            bracketSide = side,
                            craftA = a.craftNumber,
                            craftB = "BYE",
                            winnerCraft = a.craftNumber,
                        )
                    }
                    idx += 2
                }
            }
            if (undefeated.size >= 2) pairGroup(undefeated, "WINNERS")
            if (oneLoss.size >= 2) pairGroup(oneLoss, "CONSOLATION")
            // Fallback cross-bracket pairing if e.g. 2 undefeated + 1 one-loss where one-loss waited
            if (newMatches.isEmpty() && active.size >= 2) {
                pairGroup(active, "CHAMPIONSHIP")
            }
        }

        return state.copy(matches = state.matches + newMatches)
    }

    fun recordSpringMatchWinner(
        state: CubSpringDerbyState,
        matchNumber: Int,
        winnerCraftNumber: String,
    ): CubSpringDerbyState {
        val target = state.matches.firstOrNull { it.matchNumber == matchNumber } ?: return state
        if (target.winnerCraft.isNotBlank()) return state // Already scored
        val loserCraftNumber = if (target.craftA == winnerCraftNumber) target.craftB else target.craftA

        val updatedMatches = state.matches.map { m ->
            if (m.matchNumber == matchNumber) m.copy(winnerCraft = winnerCraftNumber) else m
        }
        val updatedEntries = state.entries.map { e ->
            when (e.craftNumber) {
                winnerCraftNumber -> e.copy(wins = e.wins + 1)
                loserCraftNumber -> e.copy(losses = e.losses + 1)
                else -> e
            }
        }
        return state.copy(entries = updatedEntries, matches = updatedMatches)
    }

    fun computeSpringStandings(state: CubSpringDerbyState): List<SpringCraftEntry> {
        return if (state.eventMode == SpringEventMode.FISHING_DERBY || state.eventMode == SpringEventMode.SPACE_ROCKET_DERBY) {
            state.entries.sortedWith(
                compareByDescending<SpringCraftEntry> { it.bestMetric }
                    .thenByDescending { it.wins }
                    .thenBy { it.losses }
            )
        } else {
            state.entries.sortedWith(
                compareBy<SpringCraftEntry> { it.losses }
                    .thenByDescending { it.wins }
                    .thenBy { if (it.bestMetric > 0.0) it.bestMetric else Double.MAX_VALUE }
            )
        }
    }

    // =========================================================================
    // TWO-WAY UNIT LEADER CHECK-IN & UNIT AAR MERGE ENGINE (?eventBoard=<CODE>)
    // =========================================================================

    fun applyUnitBoardSubmissionToState(
        state: ActivitiesHubState,
        targetActivityId: String,
        sub: UnitBoardSubmission,
    ): ActivitiesHubState {
        if (state.unitBoardSubmissions.any { it.id == sub.id && it.appliedToActivity }) {
            return state
        }
        val normalizedUnit = sub.unitLabel.trim().ifBlank { "Frontier Unit" }
        val unitType = if (normalizedUnit.startsWith("Troop", ignoreCase = true)) "TROOP" else "PACK"

        val existingUnit = state.frontierUnits.firstOrNull {
            it.unitLabel.equals(normalizedUnit, ignoreCase = true)
        }
        val unitId = existingUnit?.id ?: "unit-${normalizedUnit.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-")}"
        val updatedUnits = if (existingUnit != null) {
            state.frontierUnits
        } else {
            state.frontierUnits + DistrictUnitEntry(id = unitId, unitLabel = normalizedUnit, unitType = unitType)
        }

        var updatedDerby = state.derbyAndCheckIn
        val updatedActivities = state.activities.map { act ->
            if (act.id != targetActivityId) return@map act
            if (sub.submissionType == UnitBoardSubmissionType.GATE_CHECKIN) {
                val existingCheckIns = updatedDerby.unitCheckIns.filterNot {
                    it.activityId == targetActivityId && it.unitLabel.equals(normalizedUnit, ignoreCase = true)
                }
                val newCheckIns = existingCheckIns + UnitEventCheckIn(
                    id = "uci-${sub.id}",
                    activityId = targetActivityId,
                    unitLabel = normalizedUnit,
                    youthCount = sub.youthCount.coerceAtLeast(0),
                    adultCount = sub.adultCount.coerceAtLeast(0),
                    paidVerified = true,
                    twoDeepVerified = sub.adultCount >= 2,
                )
                updatedDerby = updatedDerby.copy(unitCheckIns = newCheckIns)

                val actCheckIns = newCheckIns.filter { it.activityId == targetActivityId }
                val nextNotes = if (sub.dietarySummary.isNotBlank() && !act.promoNotes.contains(sub.dietarySummary)) {
                    (if (act.promoNotes.isBlank()) "" else "${act.promoNotes}\n") +
                        "Gate Allergy Note ($normalizedUnit): ${sub.dietarySummary}"
                } else act.promoNotes

                act.copy(
                    checkedInUnits = actCheckIns.size,
                    checkedInYouth = actCheckIns.sumOf { it.youthCount },
                    checkedInAdults = actCheckIns.sumOf { it.adultCount },
                    unitParticipation = act.unitParticipation + (unitId to UnitParticipationStage.CHECKED_IN),
                    promoNotes = nextNotes,
                )
            } else if (sub.submissionType == UnitBoardSubmissionType.LNT_CHECKOUT) {
                act
            } else {
                // UNIT_AAR Survey
                val stars = "★".repeat(sub.ratingStars.coerceIn(1, 5))
                val keepLine = sub.aarKeep.trim().takeIf { it.isNotBlank() }?.let { "[$normalizedUnit $stars] $it" }.orEmpty()
                val fixLine = sub.aarFix.trim().takeIf { it.isNotBlank() }?.let { "$it ($normalizedUnit)" }.orEmpty()

                val nextKeep = if (keepLine.isNotBlank() && !act.aarKeep.contains(keepLine)) {
                    listOf(act.aarKeep.trim(), keepLine).filter { it.isNotBlank() }.joinToString("\n")
                } else act.aarKeep

                val nextFix = if (fixLine.isNotBlank() && !act.aarFix.contains(fixLine)) {
                    listOf(act.aarFix.trim(), fixLine).filter { it.isNotBlank() }.joinToString("\n")
                } else act.aarFix

                act.copy(aarKeep = nextKeep, aarFix = nextFix)
            }
        }

        val markedSub = sub.copy(appliedToActivity = true)
        val updatedSubs = state.unitBoardSubmissions.filterNot { it.id == sub.id } + markedSub

        val baseState = state.copy(
            frontierUnits = updatedUnits,
            activities = updatedActivities,
            derbyAndCheckIn = updatedDerby,
            unitBoardSubmissions = updatedSubs,
        )
        return if (sub.submissionType == UnitBoardSubmissionType.LNT_CHECKOUT) {
            V1600CommandSuite.upsertLntCheckoutRequest(
                state = baseState,
                activityId = targetActivityId,
                unitLabel = normalizedUnit,
                siteOrTableZone = sub.dietarySummary.ifBlank { "Campsite / Pit Table" },
                patchCountRequested = (sub.youthCount.coerceAtLeast(0) + sub.adultCount.coerceAtLeast(0)),
                notes = sub.aarKeep,
                clockLabel = sub.updatedAt.takeLast(8).ifBlank { V1600CommandSuite.nowClockLabel() },
            )
        } else {
            baseState
        }
    }

    // =========================================================================
    // REAL-WORLD VENUE & EMERGENCY HOSPITAL ER GPS DIRECTORY + PIN INTERPOLATION
    // =========================================================================

    fun lookupVenueGps(venueIdOrName: String): VenueGpsMetadata {
        val key = venueIdOrName.lowercase(Locale.US)
        return when {
            key.contains("hmsr") || key.contains("hawk mountain scout reservation") || key.contains("blue mountain") ->
                VenueGpsMetadata(
                    venueId = "ven-hmsr",
                    venueName = "Hawk Mountain Scout Reservation (HMSR)",
                    hqLat = 40.5831,
                    hqLon = -76.0964,
                    parkingLat = 40.5818,
                    parkingLon = -76.0945,
                    erName = "Lehigh Valley Hospital–Schuylkill",
                    erAddress = "420 S Jackson St, Pottsville, PA 17901",
                    erLat = 40.6815,
                    erLon = -76.1916,
                )
            key.contains("oley") ->
                VenueGpsMetadata(
                    venueId = "ven-oley",
                    venueName = "Oley Valley Fairgrounds",
                    hqLat = 40.3895,
                    hqLon = -75.7924,
                    parkingLat = 40.3887,
                    parkingLon = -75.7912,
                    erName = "Reading Hospital – Tower Health",
                    erAddress = "420 S Fifth Ave, West Reading, PA 19611",
                    erLat = 40.3292,
                    erLon = -75.9482,
                )
            key.contains("beaver") || key.contains("5027 pottsville") || key.contains("ven-hmc") || key.contains("service center") ->
                VenueGpsMetadata(
                    venueId = "ven-hmc",
                    venueName = "Beaver Family Service Center (HMC)",
                    hqLat = 40.3982,
                    hqLon = -75.9522,
                    parkingLat = 40.3980,
                    parkingLon = -75.9519,
                    erName = "Reading Hospital – Tower Health",
                    erAddress = "420 S Fifth Ave, West Reading, PA 19611",
                    erLat = 40.3292,
                    erLon = -75.9482,
                )
            else ->
                VenueGpsMetadata(
                    venueId = "ven-gym",
                    venueName = "Frontier District Central Event Hub (Berks County)",
                    hqLat = 40.3750,
                    hqLon = -75.8350,
                    parkingLat = 40.3745,
                    parkingLon = -75.8342,
                    erName = "Reading Hospital – Tower Health",
                    erAddress = "420 S Fifth Ave, West Reading, PA 19611",
                    erLat = 40.3292,
                    erLon = -75.9482,
                )
        }
    }

    fun interpolatePinGps(meta: VenueGpsMetadata, xPct: Float, yPct: Float): Pair<Double, Double> {
        val normX = if (xPct <= 1.05f && yPct <= 1.05f) xPct.coerceIn(0f, 1f) else (xPct.coerceIn(0f, 100f) / 100f)
        val normY = if (xPct <= 1.05f && yPct <= 1.05f) yPct.coerceIn(0f, 1f) else (yPct.coerceIn(0f, 100f) / 100f)
        val dx = (normX - 0.5f).toDouble()
        val dy = (0.5f - normY).toDouble()
        val lat = meta.hqLat + dy * meta.spanLatDeg
        val lon = meta.hqLon + dx * meta.spanLonDeg
        return lat to lon
    }

    fun buildGoogleMapsSatelliteUrl(lat: Double, lon: Double, zoom: Int = 18): String {
        val latStr = "%.6f".format(Locale.US, lat)
        val lonStr = "%.6f".format(Locale.US, lon)
        return "https://www.google.com/maps/@?api=1&map_action=map&center=$latStr,$lonStr&zoom=$zoom&basemap=satellite"
    }

    fun buildGoogleMapsPinSearchUrl(lat: Double, lon: Double): String {
        val latStr = "%.6f".format(Locale.US, lat)
        val lonStr = "%.6f".format(Locale.US, lon)
        return "https://www.google.com/maps/search/?api=1&query=$latStr,$lonStr"
    }

    fun buildHospitalErTurnByTurnUrl(meta: VenueGpsMetadata): String {
        val orig = "${"%.6f".format(Locale.US, meta.hqLat)},${"%.6f".format(Locale.US, meta.hqLon)}"
        val dest = "${"%.6f".format(Locale.US, meta.erLat)},${"%.6f".format(Locale.US, meta.erLon)}"
        return "https://www.google.com/maps/dir/?api=1&origin=$orig&destination=$dest&travelmode=driving"
    }

    fun openSatelliteInGoogleMaps(context: Context, lat: Double, lon: Double) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(buildGoogleMapsSatelliteUrl(lat, lon))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchEmergencyErNavigation(context: Context, meta: VenueGpsMetadata) {
        val destLat = "%.6f".format(Locale.US, meta.erLat)
        val destLon = "%.6f".format(Locale.US, meta.erLon)
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$destLat,$destLon&mode=d")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(navIntent) }.isFailure) {
            val webFallback = Intent(Intent.ACTION_VIEW, Uri.parse(buildHospitalErTurnByTurnUrl(meta))).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(webFallback) }
        }
    }

    fun buildShareableParkingPinBrief(venue: VenuePlaybook, activity: DistrictActivity?): String {
        val meta = lookupVenueGps(venue.id.ifBlank { venue.name })
        val parkUrl = buildGoogleMapsPinSearchUrl(meta.parkingLat, meta.parkingLon)
        val satUrl = buildGoogleMapsSatelliteUrl(meta.hqLat, meta.hqLon)
        val parkCoord = "${"%.5f".format(Locale.US, meta.parkingLat)}, ${"%.5f".format(Locale.US, meta.parkingLon)}"
        return buildString {
            append("FRONTIER DISTRICT TRAILHEAD & PARKING GPS PIN\n")
            if (activity != null) {
                append("Event: ${activity.title} (${activity.targetDate.ifBlank { activity.seasonLabel }})\n")
            }
            append("Venue: ${venue.name}\n")
            append("Address: ${venue.address}\n")
            append("Parking Gate GPS: $parkCoord\n")
            append("Google Maps Parking Pin: $parkUrl\n")
            append("Satellite Parade/Station View: $satUrl\n")
            append("Rain Shelter: ${venue.rainBackup}\n")
            append("FRS Radio Net: Ch 5 Reg/Parking • Ch 1 HQ • Ch 3 Medical (${meta.erName})")
        }
    }

    // =========================================================================
    // 7. MASTER COUNCIL & 2ND-WEDNESDAY ROUNDTABLE BINDER COMPILER (DOCS / DRIVE / PDF)
    // =========================================================================

    fun buildMasterCouncilRoundtableBinder(
        state: ActivitiesHubState,
        focusedActivity: DistrictActivity,
        today: LocalDate = LocalDate.now(),
    ): String {
        val rt = V500CommandSuite.computeRoundtableSchedule(today)
        val feeCalc = ActivitiesDomainLogic.computeBreakEvenFee(
            fixedCost = focusedActivity.fixedCostEstimate,
            variablePerScout = focusedActivity.perScoutVariableCost,
            expectedYouth = focusedActivity.expectedYouthForBudget.coerceAtLeast(1),
        )
        val rotationSlots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
        val closeoutBody = V400CommandSuite.buildFinancialCloseoutPdfBody(
            activity = focusedActivity,
            allExpenses = state.expenseLedger,
            profile = state.profile,
        )
        val breakEvenFmt = "$%.2f".format(feeCalc.exactBreakEvenPerScout)
        val recFeeFmt = "$%.2f".format(feeCalc.recommendedFeeWithBuffer)
        val actualFeeFmt = if (focusedActivity.feePerYouth > 0.0) "$%.2f".format(focusedActivity.feePerYouth) else recFeeFmt

        return buildString {
            append("FRONTIER DISTRICT ACTIVITIES — MASTER COUNCIL & ROUNDTABLE BINDER (v7.0.0)\n")
            append("Prepared by: ${state.profile.name} (BSA ID ${state.profile.bsaId}) • ${state.profile.roleTitle}\n")
            append("Council HQ: ${state.profile.councilName} • Beaver Family Service Center • (610) 926-3406\n")
            append("Distribution: Abby Rose Wertman (DE, ext. 1233) • Randy Michael Harders (Chair) • Andrew Rimby (DC) • Mandy Diana Hinkel (VC) • Linda Preston (Accounting, ext. 1212)\n")
            append("Next 2nd-Wednesday Roundtable: ${rt.nextDate} (${rt.daysUntil} day(s))\n")
            append("=========================================================================\n\n")

            append("SECTION 1 — FOCUSED EVENT & ABBY'S DE REGISTRATION SETUP SHEET (ext. 1233)\n")
            append("• Activity: ${focusedActivity.title} (${ActivityTrack.label(focusedActivity.track)})\n")
            append("• Target Date: ${focusedActivity.targetDate.ifBlank { "Date TBD" }} | Lock Status: ${DateLockStatus.label(focusedActivity.dateLockStatus)}\n")
            append("• Venue: ${focusedActivity.venue.ifBlank { "Venue TBD" }}\n")
            append("• Scout Fee: $actualFeeFmt (Break-Even: $breakEvenFmt | 10% Buffered Rec: $recFeeFmt | Basis: ${focusedActivity.expectedYouthForBudget} Youth)\n")
            append("• Headcount Logged: ${focusedActivity.checkedInUnits} Units • ${focusedActivity.checkedInYouth} Youth • ${focusedActivity.checkedInAdults} Adults\n\n")

            append("SECTION 2 — STATION ROTATION BELL MATRIX (${state.rotationConfig.blockMinutes}m blocks + ${state.rotationConfig.passingMinutes}m pass)\n")
            rotationSlots.take(6).forEach { slot ->
                val pairs = slot.assignments.entries.take(4).joinToString(" | ") { "${it.key} -> ${it.value.substringAfter(": ")}" }
                append("• Period ${slot.periodNumber} (${slot.startClock}–${slot.endClock}): $pairs\n")
            }
            append("\n")

            append("SECTION 3 — SCOUTING AMERICA S·A·F·E PRE-FLIGHT & ADULT YPT READINESS\n")
            append("• SAFE & Permit Gates Verified: ${focusedActivity.safePreflightChecks.size}/${ActivitiesDomainLogic.SAFE_AND_PERMIT_ITEMS.size}\n")
            val eventDate = ActivitiesDomainLogic.parseIsoDate(focusedActivity.targetDate) ?: today.plusMonths(3)
            val confirmedStaff = state.teamMembers.filter {
                it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
            }
            append("• Confirmed / Appointed Ad-Hoc Support Team: ${confirmedStaff.size} Scouters\n")
            confirmedStaff.forEach { m ->
                val verdict = V500CommandSuite.evaluateMemberCredential(m, eventDate)
                append("  - ${m.name} (${m.roleTitle}, ${m.radioChannel}): ${verdict.badge}\n")
            }
            append("\n")

            append("SECTION 4 — 2ND-WEDNESDAY ROUNDTABLE PACKET & UNITS TO NUDGE\n")
            append(V500CommandSuite.buildTonightRoundtablePacket(state, today))
            append("\n\n")

            append("SECTION 5 — LINDA PRESTON ACCOUNTING & FINANCIAL CLOSEOUT LEDGER (ext. 1212)\n")
            append(closeoutBody)
        }
    }

    fun createTacticalDispatch(
        kind: String,
        zoneLabel: String,
        customNote: String = "",
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TacticalDispatchAlert {
        val clock = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val msg = customNote.trim().ifBlank { TacticalDispatchKind.defaultSpeech(kind, zoneLabel) }
        return TacticalDispatchAlert(
            id = "disp-$nowEpochMs",
            kind = kind,
            zoneLabel = zoneLabel,
            message = msg,
            timestampLabel = clock,
            epochMs = nowEpochMs,
            resolved = false,
        )
    }
}
