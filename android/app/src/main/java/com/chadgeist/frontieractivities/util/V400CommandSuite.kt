package com.chadgeist.frontieractivities.util

import com.chadgeist.frontieractivities.model.*
import java.net.URLEncoder
import java.security.SecureRandom
import java.time.LocalDate
import kotlin.math.max

data class LiveMeetRoomState(
    val roomCode: String = "",
    val isOpen: Boolean = false,
    val meetTitle: String = "Frontier District Fall First Aid Meet",
    val lastSyncedIso: String = "",
)

data class DerbyCarEntry(
    val id: String,
    val carNumber: String,
    val unitLabel: String,
    val rankLabel: String = "Bear",
    val weightOz: Double = 5.00,
    val passedInspection: Boolean = true,
)

data class DerbyHeatLaneResult(
    val laneNumber: Int,
    val carNumber: String,
    val finishPlace: Int = 0, // 1..4 (0 = unscored)
    val elapsedSec: Double = 0.0, // optional electronic timer reading e.g. 3.041
)

data class DerbyPerfectNHeat(
    val heatNumber: Int,
    val lanes: List<DerbyHeatLaneResult>,
    val completed: Boolean = false,
)

data class DerbyCarStanding(
    val carNumber: String,
    val unitLabel: String,
    val rankLabel: String,
    val heatsRun: Int,
    val points: Int,
    val averageSec: Double,
    val bestSec: Double,
)

data class RotationMatrixConfig(
    val stationNames: List<String> = listOf(
        "Station 1: Archery Range",
        "Station 2: BB / Slingshot",
        "Station 3: Scoutcraft & Knots",
        "Station 4: Nature & Trail Lore",
        "Station 5: First Aid Relay",
        "Station 6: Frontier Field Games",
    ),
    val groupLabels: List<String> = listOf(
        "Pack 307",
        "Pack 333",
        "Pack 358",
        "Pack 585",
        "Den Group E",
        "Den Group F",
    ),
    val startClock: String = "9:45 AM",
    val blockMinutes: Int = 25,
    val passingMinutes: Int = 5,
    val activePeriodNumber: Int = 1,
)

data class RotationPeriodSlot(
    val periodNumber: Int,
    val startClock: String,
    val endClock: String,
    val assignments: Map<String, String>, // groupLabel -> stationName
)

object ProcurementStatus {
    const val SPEC_DRAFT = "SPEC_DRAFT"
    const val QUOTED = "QUOTED"
    const val ORDERED = "ORDERED"
    const val IN_TOTE = "IN_TOTE"

    val ordered = listOf(SPEC_DRAFT, QUOTED, ORDERED, IN_TOTE)

    fun label(status: String): String = when (status) {
        QUOTED -> "Quoted"
        ORDERED -> "Ordered (-45d)"
        IN_TOTE -> "In Tote ✓"
        else -> "Spec Draft"
    }

    fun next(status: String): String {
        val idx = ordered.indexOf(status)
        return if (idx < 0) QUOTED else ordered[(idx + 1) % ordered.size]
    }
}

data class ProcurementItem(
    val id: String,
    val title: String,
    val activityCategory: String,
    val specNotes: String,
    val neededQuantity: Int = 0,
    val onHandCarryover: Int = 0,
    val unitCost: Double = 0.0,
    val artworkCutoffDays: Int = 45,
    val status: String = ProcurementStatus.SPEC_DRAFT,
) {
    val netToOrder: Int
        get() = max(0, neededQuantity - onHandCarryover)

    val estimatedOrderCost: Double
        get() = netToOrder * unitCost

    fun formatSummarySubtitle(): String =
        "$specNotes • Net Order: $netToOrder (${"$%.2f".format(estimatedOrderCost)})"
}

data class VenueMapPin(
    val id: String,
    val venueId: String,
    val label: String,
    val category: String = "STATION", // HQ, MEDICAL, STATION, TRACK, PARKING, SHELTER
    val xPct: Float,
    val yPct: Float,
)

data class ExpenseLedgerItem(
    val id: String,
    val activityId: String,
    val date: String,
    val category: String, // Patches/Awards, Venue/COI, Program Supplies, Medical/Moulage, Hospitality
    val description: String,
    val payee: String,
    val amount: Double,
    val receiptRef: String = "",
    val reimbursed: Boolean = false,
    val receiptThumbPath: String = "",
)

data class CycleYearAnalyticsPoint(
    val cycleYear: Int,
    val activeUnitsCount: Int,
    val totalYouth: Int,
    val totalAdults: Int,
    val totalIncome: Double,
    val totalExpense: Double,
    val netSurplus: Double,
)

object V400CommandSuite {

    private const val ROOM_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRng = SecureRandom()

    val CUB_RANKS = listOf("Lion", "Tiger", "Wolf", "Bear", "Webelos", "Arrow of Light")

    // =========================================================================
    // 1. LIVE MULTI-JUDGE ROOM CODE & GUEST BROWSER QR URL
    // =========================================================================
    fun generateLiveRoomCode(): String = buildString {
        append("FM")
        repeat(8) {
            append(ROOM_ALPHABET[secureRng.nextInt(ROOM_ALPHABET.length)])
        }
    }

    fun buildGuestJudgeJoinUrl(
        baseWebUrl: String,
        roomCode: String,
        stationName: String,
    ): String {
        val cleanBase = baseWebUrl.trim().trimEnd('/')
        val encRoom = URLEncoder.encode(roomCode.trim().uppercase(), "UTF-8")
        val encStation = URLEncoder.encode(stationName.trim(), "UTF-8")
        return "$cleanBase/?judgeRoom=$encRoom&station=$encStation"
    }

    // =========================================================================
    // 2. PINEWOOD DERBY "PERFECT-N" BALANCED LANE-ROTATION ENGINE (ZERO PII)
    // =========================================================================
    fun generatePerfectNHeats(
        cars: List<DerbyCarEntry>,
        laneCount: Int = 4,
    ): List<DerbyPerfectNHeat> {
        val safeLanes = laneCount.coerceIn(2, 6)
        val eligible = cars
            .filter { it.passedInspection && it.carNumber.isNotBlank() }
            .distinctBy { it.carNumber.trim().lowercase() }
        val n = eligible.size
        if (n == 0) return emptyList()

        // Small-field fallback (1..laneCount-1 cars): run `safeLanes` heats rotating every car across every lane
        if (n < safeLanes) {
            return (0 until safeLanes).map { h ->
                val laneMap = mutableMapOf<Int, String>()
                eligible.forEachIndexed { idx, car ->
                    val lane = ((idx + h) % safeLanes) + 1
                    laneMap[lane] = car.carNumber.trim()
                }
                DerbyPerfectNHeat(
                    heatNumber = h + 1,
                    lanes = (1..safeLanes).mapNotNull { ln ->
                        laneMap[ln]?.let { carNum -> DerbyHeatLaneResult(laneNumber = ln, carNumber = carNum) }
                    },
                )
            }
        }

        // Standard Perfect-N / Golomb-offset cyclic schedule for n >= safeLanes:
        // Guarantees: (a) 4 distinct cars per heat, (b) every car runs ONCE in EVERY lane (1..safeLanes).
        val golombCandidate = listOf(0, 1, 3, 6, 10, 15).take(safeLanes)
        val offsets = if (golombCandidate.map { it % n }.distinct().size == safeLanes) {
            golombCandidate
        } else {
            (0 until safeLanes).toList()
        }

        return (0 until n).map { h ->
            DerbyPerfectNHeat(
                heatNumber = h + 1,
                lanes = (0 until safeLanes).map { laneIdx ->
                    val car = eligible[(h + offsets[laneIdx]) % n]
                    DerbyHeatLaneResult(
                        laneNumber = laneIdx + 1,
                        carNumber = car.carNumber.trim(),
                    )
                },
            )
        }
    }

    /**
     * Parses an electronic track timer output line such as "3.041, 3.088, 3.112, 3.195"
     * and auto-ranks 1st..4th finish places by ascending elapsed seconds.
     */
    fun applyElectronicTimerLineToHeat(
        heat: DerbyPerfectNHeat,
        rawTimerLine: String,
    ): DerbyPerfectNHeat? {
        val nums = Regex("""\d+\.\d+""")
            .findAll(rawTimerLine)
            .mapNotNull { it.value.toDoubleOrNull() }
            .filter { it > 0.5 && it < 30.0 }
            .toList()
        if (nums.isEmpty()) return null

        val withTimes = heat.lanes.mapIndexed { idx, lane ->
            val sec = nums.getOrNull(idx) ?: lane.elapsedSec
            lane.copy(elapsedSec = sec)
        }
        val rankedPositive = withTimes
            .filter { it.elapsedSec > 0.0 }
            .sortedBy { it.elapsedSec }
        val finalLanes = withTimes.map { ln ->
            if (ln.elapsedSec <= 0.0) {
                ln
            } else {
                val place = rankedPositive.indexOfFirst { it.laneNumber == ln.laneNumber } + 1
                ln.copy(finishPlace = place.coerceAtLeast(1))
            }
        }
        return heat.copy(
            lanes = finalLanes,
            completed = finalLanes.any { it.finishPlace > 0 },
        )
    }

    fun computePerfectNDerbyStandings(
        cars: List<DerbyCarEntry>,
        heats: List<DerbyPerfectNHeat>,
    ): List<DerbyCarStanding> {
        if (cars.isEmpty()) return emptyList()
        val maxLanes = heats.maxOfOrNull { it.lanes.size }?.coerceAtLeast(4) ?: 4
        val carLookup = cars.associateBy { it.carNumber.trim().lowercase() }

        val runsByCar = linkedMapOf<String, MutableList<DerbyHeatLaneResult>>()
        cars.forEach { c ->
            runsByCar.getOrPut(c.carNumber.trim().lowercase()) { mutableListOf() }
        }

        heats.forEach { heat ->
            // Auto-derive places if elapsedSec was entered without explicit finishPlace
            val positiveTimes = heat.lanes.filter { it.elapsedSec > 0.0 }.sortedBy { it.elapsedSec }
            heat.lanes.forEach { ln ->
                val effectivePlace = when {
                    ln.finishPlace > 0 -> ln.finishPlace
                    ln.elapsedSec > 0.0 -> positiveTimes.indexOfFirst { it.laneNumber == ln.laneNumber } + 1
                    else -> 0
                }
                if (effectivePlace > 0 || ln.elapsedSec > 0.0) {
                    runsByCar.getOrPut(ln.carNumber.trim().lowercase()) { mutableListOf() }
                        .add(ln.copy(finishPlace = effectivePlace))
                }
            }
        }

        return runsByCar.mapNotNull { (carKey, results) ->
            val meta = carLookup[carKey] ?: DerbyCarEntry(
                id = "car-$carKey",
                carNumber = results.firstOrNull()?.carNumber ?: carKey,
                unitLabel = "Pack",
            )
            val scoredRuns = results.filter { it.finishPlace > 0 }
            val pts = scoredRuns.sumOf { (maxLanes - it.finishPlace + 1).coerceAtLeast(1) }
            val timedRuns = results.map { it.elapsedSec }.filter { it > 0.0 }
            val avgSec = if (timedRuns.isNotEmpty()) timedRuns.average() else 0.0
            val bestSec = timedRuns.minOrNull() ?: 0.0
            DerbyCarStanding(
                carNumber = meta.carNumber,
                unitLabel = meta.unitLabel,
                rankLabel = meta.rankLabel,
                heatsRun = scoredRuns.size,
                points = pts,
                averageSec = avgSec,
                bestSec = bestSec,
            )
        }.sortedWith(
            compareByDescending<DerbyCarStanding> { it.points }
                .thenBy { if (it.averageSec > 0.0) it.averageSec else Double.MAX_VALUE }
                .thenBy { if (it.bestSec > 0.0) it.bestSec else Double.MAX_VALUE }
                .thenBy { it.carNumber }
        )
    }

    // =========================================================================
    // 3. CUB EVENT & DAY CAMP STATION ROTATION MATRIX ("BELL SCHEDULE BUILDER")
    // =========================================================================
    fun generateStationRotationGrid(config: RotationMatrixConfig): List<RotationPeriodSlot> {
        val stations = config.stationNames.map { it.trim() }.filter { it.isNotBlank() }
        val groups = config.groupLabels.map { it.trim() }.filter { it.isNotBlank() }
        if (stations.isEmpty() || groups.isEmpty()) return emptyList()

        val blockMin = config.blockMinutes.coerceIn(10, 120)
        val passMin = config.passingMinutes.coerceIn(0, 30)
        val stride = blockMin + passMin
        val periodCount = stations.size

        return (0 until periodCount).map { p ->
            val pStart = ActivitiesDomainLogic.shiftClockLabel(config.startClock, p * stride)
            val pEnd = ActivitiesDomainLogic.shiftClockLabel(pStart, blockMin)
            val map = linkedMapOf<String, String>()
            groups.forEachIndexed { gIdx, grp ->
                // Cyclic Latin-square assignment: zero collisions when groups.size <= stations.size
                val st = stations[(gIdx + p) % stations.size]
                map[grp] = st
            }
            RotationPeriodSlot(
                periodNumber = p + 1,
                startClock = pStart,
                endClock = pEnd,
                assignments = map,
            )
        }
    }

    fun buildRotationMatrixPdfBody(
        config: RotationMatrixConfig,
        slots: List<RotationPeriodSlot>,
    ): String = buildString {
        append("STATION ROTATION BELL SCHEDULE (${config.blockMinutes}m Stations + ${config.passingMinutes}m Transition)\n")
        append("────────────────────────────────────────────\n\n")
        slots.forEach { slot ->
            append("PERIOD ${slot.periodNumber} (${slot.startClock} – ${slot.endClock})\n")
            slot.assignments.forEach { (grp, st) ->
                append("• $grp → $st\n")
            }
            append("\n")
        }
    }

    // =========================================================================
    // 4. COUNCIL PATCH, RIBBON, TROPHY & SCOUT SHOP PROCUREMENT VAULT
    // =========================================================================
    fun defaultProcurementItems(): List<ProcurementItem> = listOf(
        ProcurementItem(
            id = "proc-fall-patch",
            title = "Cub Scout Fall Event 3\" Embroidered Patch",
            activityCategory = "CUB_FALL",
            specNotes = "3.0\" round, 100% embroidered, merrowed border, plastic backing",
        ),
        ProcurementItem(
            id = "proc-derby-trophies",
            title = "District Pinewood Derby Speed Trophies & Design Ribbons",
            activityCategory = "PINEWOOD_DERBY",
            specNotes = "1st-3rd District Speed + 3 Design Awards + Participation Patches",
        ),
        ProcurementItem(
            id = "proc-first-aid-awards",
            title = "First Aid Meet Patrol Flag Streamers & Top-3 Plaques",
            activityCategory = "FIRST_AID_MEET",
            specNotes = "Troop/Patrol flag ribbon streamers + 1st/2nd/3rd engraved plaques",
        ),
        ProcurementItem(
            id = "proc-spring-patch",
            title = "Cub Scout Spring Event 3\" Activity Crest",
            activityCategory = "CUB_SPRING",
            specNotes = "3.0\" custom Frontier District outdoor crest • -45d artwork cutoff",
        ),
    )

    fun buildScoutShopProcurementPdfBody(
        items: List<ProcurementItem>,
        profile: ChairProfile,
        cycleYear: Int,
    ): String {
        val totalNetQty = items.sumOf { it.netToOrder }
        val totalEstCost = items.sumOf { it.estimatedOrderCost }
        return buildString {
            append("BEAVER FAMILY SERVICE CENTER • SCOUT SHOP & AWARDS PROCUREMENT SHEET ($cycleYear)\n")
            append("To: Victoria Krott (Scout Shop Lead / Registration, ext. 1210) • Linda Preston (Accounting, ext. 1212)\n")
            append("CC: Abby Rose Wertman (Frontier DE, ext. 1233)\n")
            append("Submitted by: ${profile.name} (${profile.roleTitle}, ${profile.districtName})\n")
            append("────────────────────────────────────────────\n\n")
            items.forEach { item ->
                append("${item.title.uppercase()} [${ProcurementStatus.label(item.status)}]\n")
                append("• Spec: ${item.specNotes} (Cutoff: -${item.artworkCutoffDays}d)\n")
                append("• Needed: ${item.neededQuantity} | Carryover in Tote: ${item.onHandCarryover} | NET TO ORDER: ${item.netToOrder}\n")
                append("• Unit Cost: $%.2f | Line Estimate: $%.2f\n\n".format(item.unitCost, item.estimatedOrderCost))
            }
            append("PROCUREMENT SUMMARY\n")
            append("• Total Net Items to Order (after tote carryover): $totalNetQty\n")
            append("• Total Estimated Procurement Cost: $%.2f\n".format(totalEstCost))
        }
    }

    // =========================================================================
    // 5. INTERACTIVE VENUE TACTICAL SITE-MAP PINBOARD DEFAULTS
    // =========================================================================
    fun defaultVenueMapPins(): List<VenueMapPin> = listOf(
        VenueMapPin("pin-hmsr-hq", "ven-hmsr", "Frontier HQ & Check-In", "HQ", 0.22f, 0.26f),
        VenueMapPin("pin-hmsr-med", "ven-hmsr", "EMT / Health Officer", "MEDICAL", 0.36f, 0.30f),
        VenueMapPin("pin-hmsr-s1", "ven-hmsr", "Station Bays 1–3", "STATION", 0.58f, 0.44f),
        VenueMapPin("pin-hmsr-s2", "ven-hmsr", "Station Bays 4–5", "STATION", 0.76f, 0.62f),
        VenueMapPin("pin-hmsr-rain", "ven-hmsr", "Dining Hall Rain Shelter", "SHELTER", 0.45f, 0.74f),

        VenueMapPin("pin-oley-hq", "ven-oley", "HQ Registration Desk", "HQ", 0.20f, 0.30f),
        VenueMapPin("pin-oley-track", "ven-oley", "4-Lane Pinewood Track & Timer", "TRACK", 0.52f, 0.50f),
        VenueMapPin("pin-oley-pit", "ven-oley", "5.00 oz Scale & Pit Repair", "STATION", 0.34f, 0.66f),
        VenueMapPin("pin-oley-park", "ven-oley", "Track Trailer Unload & Parking", "PARKING", 0.82f, 0.28f),

        VenueMapPin("pin-hmc-hq", "ven-hmc", "Conference Room Check-In", "HQ", 0.30f, 0.40f),
        VenueMapPin("pin-hmc-shop", "ven-hmc", "Scout Shop (ext. 1210)", "STATION", 0.70f, 0.55f),

        VenueMapPin("pin-gym-hq", "ven-gym", "Gym Lobby Check-In & Scale", "HQ", 0.22f, 0.48f),
        VenueMapPin("pin-gym-track", "ven-gym", "Center-Court Derby Track", "TRACK", 0.54f, 0.50f),
        VenueMapPin("pin-gym-tv", "ven-gym", "Gym-TV Live Leaderboard", "STATION", 0.80f, 0.32f),
    )

    // =========================================================================
    // 6. VOLUNTEER APPRECIATION & YEAR-END NOMINATING / AWARD DOSSIER
    // =========================================================================
    fun buildThankYouNote(member: SupportTeamMember, profile: ChairProfile): String =
        "Thank you, ${member.name}, for serving on our ${profile.districtName} Ad-Hoc Activities Support Team as ${member.roleTitle} (${ActivityTrack.label(member.focusTrack)})! Scouts across ${profile.districtName} had an unforgettable event thanks to your leadership. — ${profile.name}, ${profile.roleTitle}"

    fun buildNominatingAndAwardsDossier(state: ActivitiesHubState): String {
        val totalHours = state.teamMembers.sumOf { it.serviceHours }
        val totalEventsServed = state.teamMembers.sumOf { it.eventsServedCount }
        return buildString {
            append("FRONTIER DISTRICT • ANNUAL NOMINATING & VOLUNTEER RECOGNITION DOSSIER (${state.selectedCycleYear})\n")
            append("To: Randy Michael Harders (District Chair) & Mandy Diana Hinkel (District Vice-Chair)\n")
            append("CC: Abby Rose Wertman (Frontier DE, ext. 1233) & District Nominating Committee\n")
            append("Prepared by: ${state.profile.name} (${state.profile.roleTitle}, BSA ID ${state.profile.bsaId})\n")
            append("Date: ${LocalDate.now()}\n")
            append("────────────────────────────────────────────\n\n")
            append("1. AD-HOC SUPPORT TEAM SERVICE SUMMARY\n")
            append("• Active Support Team Roster: ${state.teamMembers.size} Scouter(s)\n")
            append("• Cumulative Events Supported: $totalEventsServed • Logged Volunteer Hours: $totalHours hrs\n\n")
            append("2. INDIVIDUAL RE-APPOINTMENT & DISTRICT DINNER RECOGNITION SLATE\n")
            if (state.teamMembers.isEmpty()) {
                append("• No Support Team members logged yet.\n")
            } else {
                state.teamMembers.sortedByDescending { it.serviceHours }.forEach { m ->
                    append("• ${m.name} — ${m.roleTitle} (${ActivityTrack.label(m.focusTrack)})\n")
                    append("  Stage: ${TeamMemberStage.label(m.stage)} | Events Served: ${m.eventsServedCount} | Hours: ${m.serviceHours}h\n")
                }
            }
        }
    }

    // =========================================================================
    // 7. MULTI-YEAR TURNOUT, UNIT RETENTION & BUDGET TREND ANALYTICS
    // =========================================================================
    fun computeMultiYearAnalytics(state: ActivitiesHubState): List<CycleYearAnalyticsPoint> {
        val years = (state.activities.map { it.cycleYear } + state.selectedCycleYear).distinct().sorted()
        return years.map { yr ->
            val acts = state.activities.filter { it.cycleYear == yr }
            val activeUnitIds = acts.flatMap { a ->
                a.unitParticipation.filterValues {
                    it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                }.keys
            }.toSet()
            val youth = acts.sumOf { it.checkedInYouth }
            val adults = acts.sumOf { it.checkedInAdults }
            val income = acts.sumOf { a ->
                if (a.budgetIncome > 0.0) a.budgetIncome else (a.checkedInYouth * a.feePerYouth)
            }
            val expense = acts.sumOf { a ->
                val actLedger = state.expenseLedger.filter { it.activityId == a.id }.sumOf { it.amount }
                if (actLedger > 0.0) max(a.budgetExpenses, actLedger) else a.budgetExpenses
            }
            CycleYearAnalyticsPoint(
                cycleYear = yr,
                activeUnitsCount = activeUnitIds.size,
                totalYouth = youth,
                totalAdults = adults,
                totalIncome = income,
                totalExpense = expense,
                netSurplus = income - expense,
            )
        }
    }

    fun findAtRiskInactiveUnits(
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
    ): List<DistrictUnitEntry> {
        val yearActs = state.activities.filter { it.cycleYear == cycleYear }
        return state.frontierUnits.filter { unit ->
            yearActs.none { act ->
                val st = act.unitParticipation[unit.id] ?: UnitParticipationStage.NONE
                st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
            }
        }
    }

    // =========================================================================
    // 8. PIXEL QUICK-CAPTURE RECEIPT & FINANCIAL CLOSEOUT LEDGER (EXT. 1212)
    // =========================================================================
    fun buildFinancialCloseoutPdfBody(
        activity: DistrictActivity,
        allExpenses: List<ExpenseLedgerItem>,
        profile: ChairProfile,
    ): String {
        val items = allExpenses.filter { it.activityId == activity.id }
        val ledgerSum = items.sumOf { it.amount }
        val manualExp = activity.budgetExpenses
        val effectiveExpense = if (items.isNotEmpty()) ledgerSum else manualExp
        val effectiveIncome = if (activity.budgetIncome > 0.0) {
            activity.budgetIncome
        } else {
            activity.checkedInYouth * activity.feePerYouth
        }
        val net = effectiveIncome - effectiveExpense
        val pendingReimb = items.filter { !it.reimbursed }.sumOf { it.amount }

        return buildString {
            append("HAWK MOUNTAIN COUNCIL • EVENT FINANCIAL CLOSEOUT & RECEIPT LEDGER\n")
            append("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406\n")
            append("To: Linda Preston (Accounting Manager, ext. 1212) & Abby Rose Wertman (Frontier DE, ext. 1233)\n")
            append("Activity: ${activity.title} (${activity.cycleYear}) • Date: ${activity.targetDate.ifBlank { "TBD" }}\n")
            append("Submitted by: ${profile.name} (${profile.roleTitle})\n")
            append("────────────────────────────────────────────\n\n")
            append("1. ATTENDANCE & REVENUE RECONCILIATION (ZERO YOUTH PII)\n")
            append("• Participating Units: ${activity.checkedInUnits} | Youth: ${activity.checkedInYouth} | Adults: ${activity.checkedInAdults}\n")
            append("• Fee per Youth: $%.2f | Total Gross Revenue: $%.2f\n\n".format(activity.feePerYouth, effectiveIncome))
            append("2. ITEMIZED EXPENSE & RECEIPT LEDGER (${items.size} Line Item(s))\n")
            if (items.isEmpty()) {
                append("• Summary Expense Logged: $%.2f (no individual receipts itemized yet)\n".format(manualExp))
            } else {
                items.forEach { e ->
                    val reimbTag = if (e.reimbursed) "Reimbursed ✓" else "Reimburse: ${e.payee.ifBlank { "Council Direct" }}"
                    val refTag = if (e.receiptRef.isNotBlank()) " [Ref #${e.receiptRef}]" else ""
                    val amtFormatted = "$%.2f".format(e.amount)
                    append("• ${e.date} | ${e.category}: ${e.description}$refTag — $amtFormatted ($reimbTag)\n")
                }
            }
            append("\n3. NO-DEFICIT CLOSEOUT VERDICT\n")
            append("• Total Expenses: $%.2f | Pending Volunteer Reimbursements: $%.2f\n".format(effectiveExpense, pendingReimb))
            append("• NET SURPLUS / (DEFICIT): %s$%.2f\n".format(if (net >= 0.0) "+" else "-", kotlin.math.abs(net)))
        }
    }
}
