package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

// ============================================================================
// v19.4.0 — WAVES 6–9 NATIVE PIXEL COMMAND SUITE:
//   1. Electronic Pinewood Track Timer Bridge (MicroWizard/FastTrack/SmartLine),
//      Lane-Bias Diagnostic Monitor, Zero-PII Spectator People's Choice Ballot,
//      Finish-Line Judge Reticle, Speed MPH Keepsake PDF & Awards Showrunner
//   2. Cross-Committee Synergy (Kittatinny OA Lodge 2-Deep Youth Mayor Planner,
//      BALOO/IOLS/Rangemaster Camporee Co-Scheduler, Bring-a-Buddy Open-House
//      Kit, Commissioner "Missed You" Radar & Shared Cross-Chair Action Ledger)
//   3. Multi-Year Cost Inflation Forecaster (2026->2030+), 3-Tier Registration
//      Fee Simulator, Anonymous Campership Waivers, Duplicate/PA 6% Sales-Tax
//      Guard & Indexed Beaver Service Center Fiscal Audit Bundle PDF
//   4. Camp-Truck 4-Tile Hands-Free Audio Cockpit, Offline Bluetooth PA
//      Soundboard, Pixel Watch 4 Tactile Alert Signatures, Bilingual (EN/ES)
//      Family Guide PDF, Adaptive/Sensory-Quiet Zones & 14pt WCAG AAA Print
// ============================================================================

// --- Wave 6 Models ---

data class DerbyBallotVoteEntry(
    val voterToken: String = "hq-device",
    val category: String = "CRAFTSMANSHIP",
    val carNumber: String = "",
    val castAtIso: String = "",
)

data class TrackTimerAndBallotConfig(
    val trackLengthFt: Int = 42,
    val scaleFactor: Int = 25,
    val timerProtocol: String = "AUTO_DETECT",
    val laneBiasThresholdSec: Double = 0.035,
    val ballotCode: String = "",
    val ballotIsOpen: Boolean = false,
    val localBallotVotes: List<DerbyBallotVoteEntry> = emptyList(),
    val awardsRevealStep: Int = 0,
    val finishLineJudgeNote: String = "",
)

data class ParsedTimerLane(
    val laneNumber: Int,
    val elapsedSec: Double,
    val realMph: Double,
    val scaleMph: Double,
    val finishPlace: Int,
)

data class ParsedElectronicTimerFrame(
    val protocolDetected: String,
    val trackLengthFt: Int,
    val scaleFactor: Int,
    val lanes: List<ParsedTimerLane>,
)

data class LaneBiasRow(
    val laneNumber: Int,
    val runsCount: Int,
    val meanSec: Double,
    val bestSec: Double,
    val slowestSec: Double,
    val deltaSec: Double,
    val status: String,
    val tone: HorizonVerdictTone,
    val recommendation: String,
)

data class LaneBiasReport(
    val totalSamples: Int,
    val globalMeanSec: Double,
    val thresholdSec: Double,
    val flaggedSlowLanesCount: Int,
    val overallBadge: String,
    val tone: HorizonVerdictTone,
    val laneRows: List<LaneBiasRow>,
)

data class DerbyCarVoteCount(
    val carNumber: String,
    val votes: Int,
)

data class DerbyBallotTallyReport(
    val totalVotes: Int,
    val craftsmanship: List<DerbyCarVoteCount>,
    val scoutSpirit: List<DerbyCarVoteCount>,
    val design: List<DerbyCarVoteCount>,
)

data class DerbyCarSpeedStat(
    val carNumber: String,
    val unitLabel: String,
    val rankLabel: String,
    val heatsRun: Int,
    val points: Int,
    val bestSec: Double,
    val avgSec: Double,
    val bestScaleMph: Double,
)

data class AwardsRevealSlide(
    val step: Int,
    val badge: String,
    val headline: String,
    val rows: List<String>,
)

data class ClosingAwardsDeck(
    val slides: List<AwardsRevealSlide>,
    val scriptText: String,
)

// --- Wave 7 Models (Strictly Zero Youth PII) ---

data class OaYouthStaffBlock(
    val id: String,
    val stationOrCeremonyRole: String,
    val aggregateYouthArrowmenCount: Int = 4,
    val adultAdviserPrimary: String = "",
    val adultAdviserPartner: String = "",
    val yptVerified: Boolean = true,
)

data class EvaluatedOaYouthBlock(
    val block: OaYouthStaffBlock,
    val pairedAdultsCount: Int,
    val twoDeepCompliant: Boolean,
    val badge: String,
    val tone: HorizonVerdictTone,
)

data class OaTwoDeepEvaluation(
    val rows: List<EvaluatedOaYouthBlock>,
    val totalOaYouth: Int,
    val allCompliant: Boolean,
    val summaryBadge: String,
    val tone: HorizonVerdictTone,
)

data class LeaderTrainingBlock(
    val id: String,
    val courseCode: String = "BALOO",
    val targetDate: String = "",
    val instructorOrLocation: String = "HMSR Training Pavilion",
)

data class BringABuddyLogEntry(
    val id: String,
    val hostUnit: String = "Frontier Open House",
    val guestYouthCount: Int = 0,
    val guestParentCount: Int = 0,
    val joinInquiriesCount: Int = 0,
)

data class CrossChairActionEntry(
    val id: String,
    val pillar: String = "ACTIVITIES",
    val title: String,
    val dueDate: String = "",
    val done: Boolean = false,
)

data class CrossCommitteeSynergyConfig(
    val oaYouthStaffBlocks: List<OaYouthStaffBlock> = emptyList(),
    val leaderTrainingBlocks: List<LeaderTrainingBlock> = emptyList(),
    val bringABuddyLogs: List<BringABuddyLogEntry> = emptyList(),
    val crossChairActions: List<CrossChairActionEntry> = emptyList(),
)

data class CommissionerUnitRadarRow(
    val unitId: String,
    val unitLabel: String,
    val unitType: String,
    val attendedCount: Int,
    val relevantEventsCount: Int,
    val activeLoans: Int,
    val needsSupportiveOutreach: Boolean,
    val outreachBrief: String,
)

// --- Wave 8 Models ---

data class ThreeTierPricingModel(
    val fixedCost: Double = 350.0,
    val variablePerScout: Double = 7.5,
    val expectedYouth: Int = 100,
    val earlyFee: Double = 12.0,
    val regularFee: Double = 15.0,
    val walkInFee: Double = 18.0,
    val earlyPct: Int = 50,
    val regularPct: Int = 35,
    val walkInPct: Int = 15,
)

data class ThreeTierPricingSimulation(
    val earlyCount: Int,
    val regularCount: Int,
    val walkInCount: Int,
    val grossRevenue: Double,
    val totalCost: Double,
    val netMargin: Double,
    val blendedFeePerScout: Double,
    val uniformBreakEvenFee: Double,
    val isZeroDeficit: Boolean,
    val verdictBadge: String,
    val tone: HorizonVerdictTone,
)

data class MultiYearForecastRow(
    val year: Int,
    val projectedTotalCost: Double,
    val breakEvenPerScout: Double,
    val recommendedZeroDeficitFee: Int,
    val projectedSurplusBuffer: Double,
)

data class CampershipWaiverEntry(
    val id: String,
    val unitLabel: String,
    val youthSpotsCovered: Int = 1,
    val feeWaivedPerSpotUsd: Double = 15.0,
    val sponsorOrFundLabel: String = "Council Campership (ext. 1216)",
) {
    val lineOffsetUsd: Double
        get() = youthSpotsCovered.coerceAtLeast(1) * feeWaivedPerSpotUsd.coerceAtLeast(0.0)
}

data class ReceiptTaxAndDuplicateAudit(
    val totalReceiptsAudited: Int,
    val duplicateAlerts: List<String>,
    val paSalesTaxAlerts: List<String>,
    val isClean: Boolean,
    val badge: String,
    val tone: HorizonVerdictTone,
)

data class FiscalForecastAndVaultConfig(
    val annualInflationPct: Double = 4.0,
    val forecastThroughYear: Int = 2031,
    val threeTierModel: ThreeTierPricingModel = ThreeTierPricingModel(),
    val campershipWaivers: List<CampershipWaiverEntry> = emptyList(),
)

// --- Wave 9 Models ---

data class AdaptiveAccessibilityZone(
    val id: String,
    val zoneName: String,
    val wheelchairAccessible: Boolean = true,
    val isSensoryQuietZone: Boolean = false,
    val notes: String = "",
)

data class AccessibilityAndCockpitConfig(
    val largePrintPdfEnabled: Boolean = false,
    val bilingualSpanishNotes: String = "",
    val adaptiveZones: List<AdaptiveAccessibilityZone> = emptyList(),
    val lastTactileSignatureCode: String = "SCORE_SUBMITTED",
    val lastTactileFiredEpochMs: Long = 0L,
)

data class WatchTactileSignaturePreset(
    val code: String,
    val label: String,
    val patternMs: LongArray,
    val description: String,
)

object V1940CommandSuite {

    val DERBY_BALLOT_CATEGORIES = listOf(
        "CRAFTSMANSHIP" to "🛠️ Best Craftsmanship",
        "SCOUT_SPIRIT" to "⚜️ Most Scout Spirit",
        "DESIGN" to "🎨 Best Creative Design",
    )

    val LEADER_TRAINING_COURSES = listOf(
        "BALOO" to "🏕️ BALOO (Cub Outdoor)",
        "IOLS" to "🪓 IOLS (Troop Outdoor)",
        "RANGEMASTER" to "🏹 Shooting Sports Rangemaster",
        "WFA_CPR" to "🩺 Wilderness First Aid / CPR",
        "YPT_LIVE" to "🛡️ Youth Protection & SAFE",
    )

    val COMMITTEE_PILLARS = listOf(
        "ACTIVITIES" to "Activities (Chad Geist)",
        "CAMPING_OA" to "Camping & OA (Rudolph Mayrhofer)",
        "TRAINING" to "Training (Andrew Heizmann)",
        "MEMBERSHIP" to "Membership (Elizabeth Witters)",
        "ADVANCEMENT" to "Advancement (Dudley Snyder)",
        "COMMISSIONER" to "Commissioner (Andrew Rimby)",
        "KEY_3" to "Key 3 (Harders / Hinkel / Wertman)",
    )

    val PA_SOUNDBOARD_PRESETS = listOf(
        Triple(
            "OPENING_FLAGS",
            "🇺🇸 Opening Flags (5m)",
            "Attention all Frontier District Packs, Troops, and Volunteers: Opening Flag Ceremony begins in five minutes at the main flagpole. Please assemble by unit with your unit flags!",
        ),
        Triple(
            "PASSING_BELL_5M",
            "🔔 5-Min Passing Bell",
            "Attention all stations! Current rotation block is complete. Scouts and Den Walkers, you now have five minutes to hydrate and rotate to your next assigned station!",
        ),
        Triple(
            "LUNCH_WAVE",
            "🥪 Lunch & Hydration",
            "Attention Frontier District! Morning stations are now paused for lunch and mandatory water refill. Station Judges, hospitality and hot coffee are ready at Headquarters!",
        ),
        Triple(
            "SCALE_CLOSING_15M",
            "⚖️ 5.00 oz Scale (15m)",
            "Attention Pinewood Derby racers and Pack leaders: the official five-point-zero-zero ounce inspection scale and pit table will close in fifteen minutes!",
        ),
        Triple(
            "WEATHER_HOLD_30M",
            "⚡ 30m Weather Hold",
            "Attention all units! A thirty-minute Guide to Safe Scouting weather hold is now active. Move calmly to your designated hard-roof storm shelter and check in with Headquarters on Channel 1!",
        ),
        Triple(
            "LNT_PATCH_PICKUP",
            "🌲 LNT & Patch Pickup",
            "Attention Unit Leaders! Before departing, complete your Leave-No-Trace site inspection so Headquarters can release your unit event patches and speed keepsake cards. Travel home safely!",
        ),
    )

    fun buildPaSoundboardScript(presetCode: String): String =
        PA_SOUNDBOARD_PRESETS.firstOrNull { it.first == presetCode.trim().uppercase(Locale.US) }?.third
            ?: PA_SOUNDBOARD_PRESETS.first().third

    val WATCH4_TACTILE_SIGNATURES = listOf(
        WatchTactileSignaturePreset(
            code = "MEDICAL_CH3",
            label = "🚑 Medical Ch 3",
            patternMs = longArrayOf(0L, 180L, 90L, 180L, 90L, 420L),
            description = "SOS triple-pulse + long hold",
        ),
        WatchTactileSignaturePreset(
            code = "WEATHER_HOLD",
            label = "⚡ Weather Hold",
            patternMs = longArrayOf(0L, 450L, 160L, 450L),
            description = "Sustained double-surge alert",
        ),
        WatchTactileSignaturePreset(
            code = "SCORE_SUBMITTED",
            label = "🏅 Score Logged",
            patternMs = longArrayOf(0L, 75L, 65L, 95L),
            description = "Crisp double-tap confirmation",
        ),
        WatchTactileSignaturePreset(
            code = "TWO_MIN_WARNING",
            label = "⏰ 2-Min Warning",
            patternMs = longArrayOf(0L, 90L, 70L, 90L, 70L, 90L),
            description = "Staccato 3-tap passing warning",
        ),
    )

    // =========================================================================
    // WAVE 6: ELECTRONIC PINEWOOD TIMER, LANE-BIAS, BALLOT & AWARDS SHOWRUNNER
    // =========================================================================

    fun parseElectronicTrackTimerFrame(
        rawFrame: String,
        trackLengthFt: Int = 42,
        scaleFactor: Int = 25,
    ): ParsedElectronicTimerFrame {
        val text = rawFrame.trim()
        val safeLen = trackLengthFt.coerceIn(20, 80)
        val safeScale = scaleFactor.coerceIn(1, 64)
        if (text.isBlank()) {
            return ParsedElectronicTimerFrame("NONE", safeLen, safeScale, emptyList())
        }

        var protocol = "CSV_GENERIC"
        val byLane = linkedMapOf<Int, Double>()
        val keyedRegex = Regex("""(?i)\b(?:lane\s*|l)?([1-6A-F])\s*[:=\-]\s*(\d+(?:\.\d+)?)\s*s?\b""")
        keyedRegex.findAll(text).forEach { m ->
            val rawKey = m.groupValues[1].uppercase(Locale.US)
            val laneNum = rawKey.toIntOrNull() ?: (rawKey[0] - 'A' + 1)
            var sec = m.groupValues[2].toDoubleOrNull() ?: 0.0
            if (sec >= 100.0 && !m.groupValues[2].contains(".")) sec /= 1000.0
            if (laneNum in 1..6 && sec > 0.4 && sec < 30.0) {
                byLane[laneNum] = (sec * 1000.0).roundToInt() / 1000.0
                protocol = if (rawKey[0] in 'A'..'F') "MICROWIZARD_K1" else "FASTTRACK_SMARTLINE"
            }
        }

        if (byLane.isEmpty()) {
            val numRegex = Regex("""\d+(?:\.\d+)?""")
            numRegex.findAll(text).take(6).forEachIndexed { idx, m ->
                var sec = m.value.toDoubleOrNull() ?: 0.0
                if (sec >= 500.0 && !m.value.contains(".")) sec /= 1000.0
                if (sec > 0.4 && sec < 30.0) {
                    byLane[idx + 1] = (sec * 1000.0).roundToInt() / 1000.0
                }
            }
        }

        val sortedTimes = byLane.values.distinct().sorted()
        val lanes = byLane.entries.sortedBy { it.key }.map { (laneNum, sec) ->
            val realMph = (safeLen.toDouble() / sec) * 0.681818
            val scaleMph = ((realMph * safeScale) * 10.0).roundToInt() / 10.0
            ParsedTimerLane(
                laneNumber = laneNum,
                elapsedSec = sec,
                realMph = (realMph * 100.0).roundToInt() / 100.0,
                scaleMph = scaleMph,
                finishPlace = sortedTimes.indexOf(sec) + 1,
            )
        }

        return ParsedElectronicTimerFrame(protocol, safeLen, safeScale, lanes)
    }

    fun ingestTimerFrameIntoState(
        state: ActivitiesHubState,
        rawFrame: String,
        trackLengthFt: Int = state.trackTimerAndBallot.trackLengthFt,
        scaleFactor: Int = state.trackTimerAndBallot.scaleFactor,
    ): Pair<ActivitiesHubState, String> {
        val parsed = parseElectronicTrackTimerFrame(rawFrame, trackLengthFt, scaleFactor)
        if (parsed.lanes.isEmpty()) {
            return state to "Enter valid lane finish times (e.g. L1=3.041s L2=3.088s L3=3.112s L4=3.195s)."
        }
        val heats = state.derbyAndCheckIn.perfectNHeats
        val targetHeat = heats.firstOrNull { !it.completed } ?: heats.lastOrNull()
        val updatedHeats = if (targetHeat != null) {
            heats.map { h ->
                if (h.heatNumber != targetHeat.heatNumber) h
                else {
                    val nextLanes = h.lanes.map { ln ->
                        val hit = parsed.lanes.firstOrNull { it.laneNumber == ln.laneNumber }
                        if (hit != null) ln.copy(elapsedSec = hit.elapsedSec, finishPlace = hit.finishPlace) else ln
                    }
                    h.copy(lanes = nextLanes, completed = nextLanes.all { it.finishPlace > 0 })
                }
            }
        } else heats

        val nextState = state.copy(
            trackTimerAndBallot = state.trackTimerAndBallot.copy(
                trackLengthFt = parsed.trackLengthFt,
                scaleFactor = parsed.scaleFactor,
                timerProtocol = parsed.protocolDetected,
            ),
            derbyAndCheckIn = state.derbyAndCheckIn.copy(
                perfectNHeats = updatedHeats,
                heatsCompleted = updatedHeats.count { it.completed },
            ),
        )
        val winner = parsed.lanes.firstOrNull { it.finishPlace == 1 } ?: parsed.lanes.first()
        val msg = if (targetHeat != null) {
            "⚡ Heat #${targetHeat.heatNumber} (${parsed.protocolDetected}): Lane ${winner.laneNumber} won in ${"%.3f".format(Locale.US, winner.elapsedSec)}s (${winner.scaleMph} Scale MPH) ✓"
        } else {
            "⚡ Parsed ${parsed.lanes.size} lanes (${winner.scaleMph} Scale MPH) — build 4-Lane Perfect-N heats to auto-apply!"
        }
        return nextState to msg
    }

    fun computeTrackLaneBiasDiagnostics(
        heats: List<DerbyPerfectNHeat>,
        thresholdSec: Double = 0.035,
    ): LaneBiasReport {
        val safeThresh = thresholdSec.coerceAtLeast(0.01)
        val byLane = linkedMapOf<Int, MutableList<Double>>()
        var allSum = 0.0
        var totalSamples = 0

        heats.forEach { h ->
            h.lanes.forEach { ln ->
                if (ln.laneNumber in 1..6 && ln.elapsedSec > 0.4 && ln.elapsedSec < 30.0) {
                    byLane.getOrPut(ln.laneNumber) { mutableListOf() }.add(ln.elapsedSec)
                    allSum += ln.elapsedSec
                    totalSamples += 1
                }
            }
        }

        val globalMean = if (totalSamples > 0) (allSum / totalSamples * 1000.0).roundToInt() / 1000.0 else 0.0
        val rows = byLane.entries.sortedBy { it.key }.map { (laneNum, list) ->
            val mean = (list.average() * 1000.0).roundToInt() / 1000.0
            val delta = ((mean - globalMean) * 1000.0).roundToInt() / 1000.0
            val (status, tone, rec) = when {
                delta > safeThresh -> Triple(
                    "SLOW_RAIL",
                    HorizonVerdictTone.URGENT,
                    "Avg +${"%.3f".format(Locale.US, delta)}s slower — inspect Lane $laneNum guide rail & joint!",
                )
                delta < -safeThresh -> Triple(
                    "FAST_RAIL",
                    HorizonVerdictTone.WARN,
                    "Avg ${"%.3f".format(Locale.US, delta)}s faster — 4-lane Perfect-N neutralizes advantage.",
                )
                else -> Triple(
                    "BALANCED",
                    HorizonVerdictTone.GOOD,
                    "Rail alignment & joint friction nominal.",
                )
            }
            LaneBiasRow(
                laneNumber = laneNum,
                runsCount = list.size,
                meanSec = mean,
                bestSec = list.minOrNull() ?: 0.0,
                slowestSec = list.maxOrNull() ?: 0.0,
                deltaSec = delta,
                status = status,
                tone = tone,
                recommendation = rec,
            )
        }
        val slowCount = rows.count { it.status == "SLOW_RAIL" }
        val badge = when {
            totalSamples == 0 -> "Awaiting Timed Heats"
            slowCount > 0 -> "⚠️ $slowCount Slow Lane Joint Alert(s)"
            else -> "🟢 Lanes Balanced (±${"%.3f".format(Locale.US, safeThresh)}s)"
        }
        val overallTone = when {
            slowCount > 0 -> HorizonVerdictTone.URGENT
            totalSamples > 0 -> HorizonVerdictTone.GOOD
            else -> HorizonVerdictTone.NEUTRAL
        }
        return LaneBiasReport(
            totalSamples = totalSamples,
            globalMeanSec = globalMean,
            thresholdSec = safeThresh,
            flaggedSlowLanesCount = slowCount,
            overallBadge = badge,
            tone = overallTone,
            laneRows = rows,
        )
    }

    fun generateDerbyBallotCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..4).map { chars.random() }.joinToString("")
        return "VOTE-$suffix"
    }

    fun recordDerbyBallotVote(
        votes: List<DerbyBallotVoteEntry>,
        voterToken: String,
        category: String,
        carNumber: String,
    ): List<DerbyBallotVoteEntry> {
        val cleanVoter = voterToken.replace(Regex("[^A-Za-z0-9_-]"), "").take(48).ifBlank { "hq-device" }
        val cleanCat = if (DERBY_BALLOT_CATEGORIES.any { it.first == category }) category else "CRAFTSMANSHIP"
        val cleanCar = carNumber.removePrefix("#").replace(Regex("[^A-Za-z0-9-]"), "").take(12)
        if (cleanCar.isBlank()) return votes
        val filtered = votes.filterNot { it.voterToken == cleanVoter && it.category == cleanCat }
        return listOf(
            DerbyBallotVoteEntry(
                voterToken = cleanVoter,
                category = cleanCat,
                carNumber = cleanCar,
                castAtIso = LocalDate.now().toString(),
            ),
        ) + filtered
    }

    fun tallySpectatorDerbyBallots(votes: List<DerbyBallotVoteEntry>): DerbyBallotTallyReport {
        fun rankFor(cat: String): List<DerbyCarVoteCount> =
            votes.filter { it.category == cat && it.carNumber.isNotBlank() }
                .groupingBy { it.carNumber }
                .eachCount()
                .entries
                .map { DerbyCarVoteCount(it.key, it.value) }
                .sortedWith(compareByDescending<DerbyCarVoteCount> { it.votes }.thenBy { it.carNumber })

        val c = rankFor("CRAFTSMANSHIP")
        val s = rankFor("SCOUT_SPIRIT")
        val d = rankFor("DESIGN")
        return DerbyBallotTallyReport(
            totalVotes = c.sumOf { it.votes } + s.sumOf { it.votes } + d.sumOf { it.votes },
            craftsmanship = c,
            scoutSpirit = s,
            design = d,
        )
    }

    suspend fun syncBallotWithCloudServer(
        baseWebUrl: String,
        ballotCode: String,
        isOpen: Boolean,
        cars: List<DerbyCarEntry>,
    ): Result<DerbyBallotTallyReport> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseWebUrl.trim().trimEnd('/')
            val url = URL("$cleanBase/api/derby-ballot/${ballotCode.uppercase(Locale.US)}/sync")
            val body = JSONObject().apply {
                put("isOpen", isOpen)
                put(
                    "eligibleCars",
                    JSONArray().apply {
                        cars.forEach { c ->
                            put(
                                JSONObject().apply {
                                    put("carNumber", c.carNumber)
                                    put("unitLabel", c.unitLabel)
                                    put("rankLabel", c.rankLabel)
                                },
                            )
                        }
                    },
                )
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val obj = JSONObject(raw)
                val tallies = obj.optJSONObject("tallies") ?: JSONObject()
                fun parseCat(cat: String): List<DerbyCarVoteCount> {
                    val arr = tallies.optJSONArray(cat) ?: return emptyList()
                    return buildList {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val car = o.optString("carNumber", "")
                            if (car.isNotBlank()) add(DerbyCarVoteCount(car, o.optInt("votes", 0)))
                        }
                    }
                }
                val c = parseCat("CRAFTSMANSHIP")
                val s = parseCat("SCOUT_SPIRIT")
                val d = parseCat("DESIGN")
                DerbyBallotTallyReport(
                    totalVotes = c.sumOf { it.votes } + s.sumOf { it.votes } + d.sumOf { it.votes },
                    craftsmanship = c,
                    scoutSpirit = s,
                    design = d,
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    fun computeDerbyCarSpeedStats(state: ActivitiesHubState): List<DerbyCarSpeedStat> {
        val cfg = state.trackTimerAndBallot
        val lenFt = cfg.trackLengthFt.coerceAtLeast(20).toDouble()
        val scale = cfg.scaleFactor.coerceAtLeast(1).toDouble()
        val heats = state.derbyAndCheckIn.perfectNHeats

        return state.derbyAndCheckIn.derbyCars.map { car ->
            val times = mutableListOf<Double>()
            var pts = 0
            heats.forEach { h ->
                h.lanes.forEach { ln ->
                    if (ln.carNumber.trim() == car.carNumber.trim()) {
                        if (ln.finishPlace in 1..4) pts += (5 - ln.finishPlace)
                        if (ln.elapsedSec > 0.4) times.add(ln.elapsedSec)
                    }
                }
            }
            val bestSec = times.minOrNull() ?: 0.0
            val avgSec = if (times.isNotEmpty()) (times.average() * 1000.0).roundToInt() / 1000.0 else 0.0
            val bestScaleMph = if (bestSec > 0.0) (((lenFt / bestSec) * 0.681818 * scale) * 10.0).roundToInt() / 10.0 else 0.0
            DerbyCarSpeedStat(
                carNumber = car.carNumber,
                unitLabel = car.unitLabel,
                rankLabel = car.rankLabel,
                heatsRun = times.size,
                points = pts,
                bestSec = bestSec,
                avgSec = avgSec,
                bestScaleMph = bestScaleMph,
            )
        }.sortedWith(
            compareByDescending<DerbyCarSpeedStat> { it.points }
                .thenBy { if (it.avgSec > 0.0) it.avgSec else 99.0 },
        )
    }

    fun buildClosingAwardsDeckAndEmceeScript(
        state: ActivitiesHubState,
        cloudBallotOverride: DerbyBallotTallyReport? = null,
    ): ClosingAwardsDeck {
        val speedRows = computeDerbyCarSpeedStats(state)
        val ballot = cloudBallotOverride ?: tallySpectatorDerbyBallots(state.trackTimerAndBallot.localBallotVotes)
        val top1 = speedRows.getOrNull(0)
        val top2 = speedRows.getOrNull(1)
        val top3 = speedRows.getOrNull(2)
        val craftWin = ballot.craftsmanship.firstOrNull()
        val spiritWin = ballot.scoutSpirit.firstOrNull()
        val designWin = ballot.design.firstOrNull()

        val slides = listOf(
            AwardsRevealSlide(
                step = 0,
                badge = "SLIDE 1 OF 4 • PEOPLE'S CHOICE",
                headline = "🏅 Spectator People's Choice Awards (Car # Only)",
                rows = listOf(
                    "🛠️ Best Craftsmanship: ${craftWin?.let { "Car #${it.carNumber} (${it.votes} votes)" } ?: "Ballot Open"}",
                    "⚜️ Most Scout Spirit: ${spiritWin?.let { "Car #${it.carNumber} (${it.votes} votes)" } ?: "Ballot Open"}",
                    "🎨 Best Design: ${designWin?.let { "Car #${it.carNumber} (${it.votes} votes)" } ?: "Ballot Open"}",
                ),
            ),
            AwardsRevealSlide(
                step = 1,
                badge = "SLIDE 2 OF 4 • 3RD PLACE PODIUM",
                headline = top3?.let { "🥉 3rd Place — Car #${it.carNumber} (${it.unitLabel})" } ?: "🥉 3rd Place District Podium Reveal",
                rows = listOf(
                    top3?.let { "${it.points} pts • Avg ${"%.3f".format(Locale.US, it.avgSec)}s • ${it.bestScaleMph} Scale MPH" }
                        ?: "Applause for all participating Frontier units!",
                ),
            ),
            AwardsRevealSlide(
                step = 2,
                badge = "SLIDE 3 OF 4 • 2ND PLACE PODIUM",
                headline = top2?.let { "🥈 2nd Place — Car #${it.carNumber} (${it.unitLabel})" } ?: "🥈 2nd Place District Runner-Up Reveal",
                rows = listOf(
                    top2?.let { "${it.points} pts • Avg ${"%.3f".format(Locale.US, it.avgSec)}s • ${it.bestScaleMph} Scale MPH" }
                        ?: "Outstanding Scout Spirit across every lane!",
                ),
            ),
            AwardsRevealSlide(
                step = 3,
                badge = "SLIDE 4 OF 4 • GRAND CHAMPION",
                headline = top1?.let { "🏆 1st Place Champion — Car #${it.carNumber} (${it.unitLabel})" } ?: "🏆 Frontier District Grand Champion",
                rows = listOf(
                    top1?.let { "${it.points} pts • Avg ${"%.3f".format(Locale.US, it.avgSec)}s • ${it.bestScaleMph} Scale MPH (${it.rankLabel})" }
                        ?: "Congratulations to all Frontier District Scouts & Leaders!",
                ),
            ),
        )

        val script = buildString {
            appendLine("FRONTIER DISTRICT CLOSING CEREMONY & AWARDS EMCEE SCRIPT")
            appendLine("Emcee: ${state.profile.name}, ${state.profile.roleTitle}")
            appendLine("────────────────────────────────────────────────────")
            appendLine("1. VOLUNTEER APPLAUSE & LEAVE-NO-TRACE PATCH PICKUP:")
            appendLine("   \"Thank you to our Pit Crew, Scale Inspectors, Station Judges, and Health Officer! Unit Leaders: pick up your event patches and Official Track Speed MPH Cards at HQ once Leave-No-Trace check-out is verified.\"")
            appendLine("2. PEOPLE'S CHOICE AWARDS (${ballot.totalVotes} Spectator Votes — Car # Only):")
            appendLine("   • Best Craftsmanship: ${craftWin?.let { "Car #${it.carNumber} (${it.votes} votes)" } ?: "TBD"}")
            appendLine("   • Most Scout Spirit:  ${spiritWin?.let { "Car #${it.carNumber} (${it.votes} votes)" } ?: "TBD"}")
            appendLine("   • Best Design:        ${designWin?.let { "Car #${it.carNumber} (${it.votes} votes)" } ?: "TBD"}")
            appendLine("3. CHAMPIONSHIP PODIUM REVEAL (3rd -> 2nd -> 1st):")
            appendLine("   • 🥉 3rd Place: ${top3?.let { "Car #${it.carNumber} (${it.unitLabel} • ${it.bestScaleMph} Scale MPH)" } ?: "3rd Place Unit"}")
            appendLine("   • 🥈 2nd Place: ${top2?.let { "Car #${it.carNumber} (${it.unitLabel} • ${it.bestScaleMph} Scale MPH)" } ?: "2nd Place Unit"}")
            appendLine("   • 🏆 1st Place Champion: ${top1?.let { "Car #${it.carNumber} (${it.unitLabel} • ${it.bestScaleMph} Scale MPH)" } ?: "1st Place Champion"}")
        }
        return ClosingAwardsDeck(slides = slides, scriptText = script)
    }

    // =========================================================================
    // WAVE 7: CROSS-COMMITTEE SYNERGY (OA 2-DEEP, TRAINING, MEMBERSHIP, RIMBY)
    // =========================================================================

    fun evaluateOaYouthStaffTwoDeep(blocks: List<OaYouthStaffBlock>): OaTwoDeepEvaluation {
        val rows = blocks.map { b ->
            val adults = (if (b.adultAdviserPrimary.isNotBlank()) 1 else 0) +
                (if (b.adultAdviserPartner.isNotBlank()) 1 else 0)
            val ok = adults >= 2 && b.yptVerified
            EvaluatedOaYouthBlock(
                block = b.copy(
                    stationOrCeremonyRole = V1900CommandSuite.scrubTextForZeroPiiAi(b.stationOrCeremonyRole),
                    aggregateYouthArrowmenCount = b.aggregateYouthArrowmenCount.coerceAtLeast(1),
                ),
                pairedAdultsCount = adults,
                twoDeepCompliant = ok,
                badge = if (ok) "🟢 2-Deep SAFE ($adults Adults • ${b.aggregateYouthArrowmenCount} OA Youth)"
                else "🔴 Needs 2nd 21+ YPT Adviser ($adults/2)",
                tone = if (ok) HorizonVerdictTone.GOOD else HorizonVerdictTone.URGENT,
            )
        }
        val totalYouth = rows.sumOf { it.block.aggregateYouthArrowmenCount }
        val allOk = rows.all { it.twoDeepCompliant }
        return OaTwoDeepEvaluation(
            rows = rows,
            totalOaYouth = totalYouth,
            allCompliant = allOk,
            summaryBadge = when {
                rows.isEmpty() -> "0 OA Youth Crews"
                allOk -> "🟢 ${rows.size} Crew(s) • $totalYouth OA Youth (2-Deep ✓)"
                else -> "🔴 Two-Deep Adviser Gap"
            },
            tone = when {
                rows.isEmpty() -> HorizonVerdictTone.NEUTRAL
                allOk -> HorizonVerdictTone.GOOD
                else -> HorizonVerdictTone.URGENT
            },
        )
    }

    fun computeCommissionerMissedYouRadar(state: ActivitiesHubState): List<CommissionerUnitRadarRow> {
        return state.frontierUnits.map { u ->
            val isPack = u.unitType.equals("PACK", ignoreCase = true) || u.unitLabel.startsWith("Pack", ignoreCase = true)
            val relActs = state.activities.filter { a ->
                if (isPack) a.track == ActivityTrack.CUB_SCOUTS || a.track == ActivityTrack.DAY_CAMP
                else a.track == ActivityTrack.SCOUTS_BSA
            }
            val attended = relActs.count { a ->
                val st = a.unitParticipation[u.id]
                st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
            }
            val loans = state.gearLoans.count {
                it.returnedDate.isBlank() && it.borrowerUnit.equals(u.unitLabel, ignoreCase = true)
            }
            val missed = relActs.isNotEmpty() && attended == 0
            CommissionerUnitRadarRow(
                unitId = u.id,
                unitLabel = u.unitLabel,
                unitType = if (isPack) "PACK" else "TROOP",
                attendedCount = attended,
                relevantEventsCount = relActs.size,
                activeLoans = loans,
                needsSupportiveOutreach = missed,
                outreachBrief = if (missed) {
                    "Friendly check-in with ${u.unitLabel}: invite to ${relActs.firstOrNull()?.title ?: "upcoming Frontier event"} & offer District Track/Gear Tote loan."
                } else {
                    "Active ($attended/${relActs.size} event(s))"
                },
            )
        }
    }

    // =========================================================================
    // WAVE 8: MULTI-YEAR INFLATION FORECASTER, 3-TIER FEES, PA 6% TAX & VAULT
    // =========================================================================

    fun forecastMultiYearEventCosts(
        baseYearCostUsd: Double,
        startYear: Int,
        endYear: Int,
        annualInflationPct: Double = 4.0,
        expectedYouth: Int = 100,
    ): List<MultiYearForecastRow> {
        val safeBase = if (baseYearCostUsd > 0.0) baseYearCostUsd else 780.0
        val rate = (annualInflationPct.coerceIn(0.0, 25.0)) / 100.0
        val sYr = startYear.coerceAtLeast(2025)
        val eYr = endYear.coerceIn(sYr + 1, sYr + 8)
        val youth = expectedYouth.coerceAtLeast(1)

        return (sYr..eYr).map { yr ->
            val factor = (1.0 + rate).pow((yr - sYr).toDouble())
            val projCost = ((safeBase * factor) * 100.0).roundToInt() / 100.0
            val breakEven = ((projCost / youth.toDouble()) * 100.0).roundToInt() / 100.0
            val recFee = ceil(breakEven).toInt()
            MultiYearForecastRow(
                year = yr,
                projectedTotalCost = projCost,
                breakEvenPerScout = breakEven,
                recommendedZeroDeficitFee = recFee,
                projectedSurplusBuffer = ((recFee * youth - projCost) * 100.0).roundToInt() / 100.0,
            )
        }
    }

    fun simulateThreeTierRegistrationPricing(model: ThreeTierPricingModel): ThreeTierPricingSimulation {
        val youth = model.expectedYouth.coerceAtLeast(1)
        val pctSum = (model.earlyPct.coerceAtLeast(0) + model.regularPct.coerceAtLeast(0) + model.walkInPct.coerceAtLeast(0)).coerceAtLeast(1)
        val earlyCnt = ((youth * model.earlyPct.coerceAtLeast(0)).toDouble() / pctSum).roundToInt()
        val regCnt = ((youth * model.regularPct.coerceAtLeast(0)).toDouble() / pctSum).roundToInt()
        val walkCnt = (youth - earlyCnt - regCnt).coerceAtLeast(0)

        val gross = earlyCnt * model.earlyFee.coerceAtLeast(0.0) +
            regCnt * model.regularFee.coerceAtLeast(0.0) +
            walkCnt * model.walkInFee.coerceAtLeast(0.0)
        val totalCost = model.fixedCost.coerceAtLeast(0.0) + model.variablePerScout.coerceAtLeast(0.0) * youth
        val net = ((gross - totalCost) * 100.0).roundToInt() / 100.0
        val blended = ((gross / youth) * 100.0).roundToInt() / 100.0
        val uniformBe = ((totalCost / youth) * 100.0).roundToInt() / 100.0
        val ok = net >= 0.0
        return ThreeTierPricingSimulation(
            earlyCount = earlyCnt,
            regularCount = regCnt,
            walkInCount = walkCnt,
            grossRevenue = gross,
            totalCost = totalCost,
            netMargin = net,
            blendedFeePerScout = blended,
            uniformBreakEvenFee = uniformBe,
            isZeroDeficit = ok,
            verdictBadge = if (ok) {
                "🟢 ZERO-DEFICIT (+$${"%.2f".format(Locale.US, net)} • Blended $${"%.2f".format(Locale.US, blended)}/Scout)"
            } else {
                "🔴 DEFICIT RISK (-$${"%.2f".format(Locale.US, abs(net))} • Floor >= $${ceil(uniformBe).toInt()})"
            },
            tone = if (ok) HorizonVerdictTone.GOOD else HorizonVerdictTone.URGENT,
        )
    }

    fun auditReceiptsForDuplicatesAndPaTax(ledger: List<ExpenseLedgerItem>): ReceiptTaxAndDuplicateAudit {
        val seen = mutableSetOf<String>()
        val dups = mutableListOf<String>()
        val taxFlags = mutableListOf<String>()
        val taxRegex = Regex("""(?i)\b(?:pa\s*tax|sales\s*tax|6(?:\.0+)?%\s*tax|tax\s*included|paid\s*tax)\b""")

        ledger.forEach { item ->
            if (item.amount > 0.0) {
                val sig = "${item.date.trim()}|${"%.2f".format(Locale.US, item.amount)}|${item.payee.trim().lowercase(Locale.US)}"
                if (!seen.add(sig)) {
                    dups.add("Duplicate $${"%.2f".format(Locale.US, item.amount)} on ${item.date.ifBlank { "same date" }} (${item.description})")
                }
            }
            if (taxRegex.containsMatchIn(item.description)) {
                val estTax = item.amount - (item.amount / 1.06)
                taxFlags.add("6% PA sales tax (~$${"%.2f".format(Locale.US, estTax)}) on \"${item.description}\" — use HMC PA Tax-Exempt cert (ext. 1212)")
            }
        }
        val clean = dups.isEmpty() && taxFlags.isEmpty()
        return ReceiptTaxAndDuplicateAudit(
            totalReceiptsAudited = ledger.size,
            duplicateAlerts = dups,
            paSalesTaxAlerts = taxFlags,
            isClean = clean,
            badge = if (clean) "🟢 ${ledger.size} Audited • 0 Dup • Tax-Exempt Clean"
            else "⚠️ ${dups.size} Dup • ${taxFlags.size} PA Tax Alert(s)",
            tone = if (clean) HorizonVerdictTone.GOOD else HorizonVerdictTone.WARN,
        )
    }

    // =========================================================================
    // WAVE 9: CAMP-TRUCK COCKPIT, TACTILE SIGNATURES & 4 NATIVE PDF GENERATORS
    // =========================================================================

    fun buildCampTruckCockpitBriefing(state: ActivitiesHubState, today: LocalDate = LocalDate.now()): String {
        val sortedActs = state.activities.sortedBy { it.targetDate.ifBlank { "9999-99-99" } }
        val nextAct = sortedActs.firstOrNull {
            it.targetDate.isBlank() || it.targetDate >= today.toString()
        } ?: sortedActs.firstOrNull()
        val activeLoans = state.gearLoans.count { it.returnedDate.isBlank() }

        if (nextAct == null) {
            return "Camp-Truck Audio Cockpit ready for ${state.profile.name}. No upcoming events are scheduled yet — sync Google Calendar or tap Capture Voice Memo. Active gear loans out: $activeLoans. Key 3 DE Abby Wertman is at extension 1233; HMSR Camping Support Cole Mitchell is at extension 1218."
        }
        val openTasks = nextAct.checklist.filter { !it.done }
        val topTasks = if (openTasks.isNotEmpty()) {
            "Top open tasks: ${openTasks.take(3).joinToString("; ") { it.title }}."
        } else {
            "All playbook tasks are marked complete!"
        }
        return "Camp-Truck Staging Brief for ${nextAct.title}, scheduled ${nextAct.targetDate.ifBlank { "date T B D" }} at ${nextAct.venue.ifBlank { "venue T B D" }}. $topTasks Active district gear loans out: $activeLoans."
    }

    fun triggerPhoneHapticPreview(context: Context, signatureCode: String) {
        val preset = WATCH4_TACTILE_SIGNATURES.firstOrNull { it.code == signatureCode }
            ?: WATCH4_TACTILE_SIGNATURES.first()
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(preset.patternMs, -1))
        }
    }

    fun generateTrackSpeedKeepsakePdf(context: Context, state: ActivitiesHubState): File {
        val large = state.accessibilityAndCockpit.largePrintPdfEnabled
        val stats = computeDerbyCarSpeedStats(state).ifEmpty {
            listOf(DerbyCarSpeedStat("101", "Pack 412", "Wolf", 4, 14, 3.041, 3.079, 235.4))
        }
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val h1P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (large) 16f else 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cardTitleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 37, 48)
            textSize = if (large) 16f else 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mphP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(5, 150, 105)
            textSize = if (large) 22f else 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (large) 14f else 10.5f
        }

        canvas.drawRect(0f, 0f, 612f, 58f, navy)
        canvas.drawText("FRONTIER DISTRICT • OFFICIAL TRACK SPEED & SCALE MPH KEEPSAKES", 24f, 34f, h1P)

        stats.take(6).forEachIndexed { idx, row ->
            val col = idx % 2
            val r = idx / 2
            val left = if (col == 0) 24f else 314f
            val top = 76f + r * 224f
            val rect = RectF(left, top, left + 274f, top + 204f)
            canvas.drawRoundRect(rect, 12f, 12f, gold)
            canvas.drawText("CAR #${row.carNumber} • ${row.unitLabel}", left + 14f, top + 34f, cardTitleP)
            canvas.drawText("Division: ${row.rankLabel} (Zero Youth PII)", left + 14f, top + 58f, bodyP)
            val mphTxt = if (row.bestScaleMph > 0.0) "${"%.1f".format(Locale.US, row.bestScaleMph)} SCALE MPH" else "RACE INSPECTED ✓"
            canvas.drawText(mphTxt, left + 14f, top + 104f, mphP)
            canvas.drawText(
                "Best: ${if (row.bestSec > 0.0) "%.3fs".format(Locale.US, row.bestSec) else "—"}  •  Avg: ${if (row.avgSec > 0.0) "%.3fs".format(Locale.US, row.avgSec) else "—"}",
                left + 14f,
                top + 144f,
                bodyP,
            )
            canvas.drawText("Total Race Points: ${row.points} pts", left + 14f, top + 172f, bodyP)
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_Track_Speed_Keepsakes_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateBringABuddyWelcomePdf(context: Context, state: ActivitiesHubState): File {
        val large = state.accessibilityAndCockpit.largePrintPdfEnabled
        val logs = state.crossCommitteeSynergy.bringABuddyLogs
        val totalGuests = logs.sumOf { it.guestYouthCount }
        val totalLeads = logs.sumOf { it.joinInquiriesCount }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val h1P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (large) 16f else 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (large) 15f else 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (large) 14f else 11f
        }

        canvas.drawRect(0f, 0f, 612f, 62f, navy)
        canvas.drawText("FRONTIER DISTRICT • BRING-A-BUDDY OPEN HOUSE & BEASCOUT.ORG", 24f, 36f, h1P)

        var y = 96f
        canvas.drawText("Welcome Visiting Families! Join a Local Frontier Pack or Troop:", 24f, y, boldP)
        y += 26f
        canvas.drawText("• Official Unit Finder: https://beascout.scouting.org/ (Enter your Berks County ZIP)", 24f, y, bodyP)
        y += 22f
        canvas.drawText("• Membership Chair: Elizabeth Jane Witters", 24f, y, bodyP)
        y += 22f
        canvas.drawText("• Unit Growth Executive: Sarah Sechrist • (610) 926-3406 ext. 1221", 24f, y, bodyP)
        y += 22f
        canvas.drawText("• Beaver Family Service Center: 5027 Pottsville Pike, Reading, PA 19605", 24f, y, bodyP)
        y += 34f
        canvas.drawText("Cub Scouts (Grades K–5): Pinewood Derby, Regatta, Fishing, Day Camp & Family Campouts", 24f, y, boldP)
        y += 26f
        canvas.drawText("Scouts BSA (Ages 11–17): First Aid Meet, Klondike Sled Derby, HMSR Camporees & Eagle Trail", 24f, y, boldP)
        y += 36f
        canvas.drawText("Aggregate Open-House Turnout (Zero Youth PII): $totalGuests Guest Youth • $totalLeads Join Inquiries", 24f, y, bodyP)

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_Bring_A_Buddy_Welcome_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateIndexedCouncilFiscalAuditBundlePdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): File {
        val large = state.accessibilityAndCockpit.largePrintPdfEnabled
        val actTitle = activity?.title ?: "Frontier District Fiscal Closeout (${state.selectedCycleYear})"
        val ledger = state.expenseLedger.filter { activity == null || it.activityId.isBlank() || it.activityId == activity.id }
        val audit = auditReceiptsForDuplicatesAndPaTax(ledger)
        val waivers = state.fiscalForecastAndVault.campershipWaivers
        val totalWaived = waivers.sumOf { it.lineOffsetUsd }
        val totalExpenses = max(activity?.budgetExpenses ?: 0.0, ledger.sumOf { it.amount })
        val totalIncome = if ((activity?.budgetIncome ?: 0.0) > 0.0) {
            activity?.budgetIncome ?: 0.0
        } else {
            (activity?.checkedInYouth ?: activity?.expectedYouthForBudget ?: 0) * (activity?.feePerYouth ?: 0.0)
        }
        val net = totalIncome - totalExpenses

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val h1P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (large) 15f else 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 37, 48)
            textSize = if (large) 14.5f else 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (large) 13.5f else 10.5f
        }

        canvas.drawRect(0f, 0f, 612f, 62f, navy)
        canvas.drawText("BEAVER SERVICE CENTER • INDEXED COUNCIL FISCAL AUDIT BUNDLE", 24f, 28f, h1P)
        canvas.drawText("$actTitle • Accounting: Linda Preston (ext. 1212)", 24f, 48f, h1P)

        var y = 88f
        canvas.drawText("INDEX: §1 Budget Basis • §2 Campership Waivers (ext. 1216) • §3 Receipt & PA 6% Tax Audit • §4 Final P&L", 24f, y, bodyP)
        y += 26f
        canvas.drawText("§1. Council Budget Approval & Fee Basis", 24f, y, secP)
        y += 20f
        canvas.drawText(
            "Fixed: $${"%.2f".format(Locale.US, activity?.fixedCostEstimate ?: 0.0)} • Variable/Scout: $${"%.2f".format(Locale.US, activity?.perScoutVariableCost ?: 0.0)} • Youth Fee: $${"%.2f".format(Locale.US, activity?.feePerYouth ?: 0.0)}",
            24f,
            y,
            bodyP,
        )
        y += 28f
        canvas.drawText("§2. Anonymous Campership & Sponsor Offsets (Ann Brugger ext. 1216 • Zero Youth PII)", 24f, y, secP)
        y += 20f
        if (waivers.isEmpty()) {
            canvas.drawText("Zero campership fee-waiver offsets logged.", 24f, y, bodyP)
            y += 20f
        } else {
            waivers.take(5).forEach { w ->
                canvas.drawText(
                    "• ${w.unitLabel}: ${w.youthSpotsCovered} spot(s) x $${"%.2f".format(Locale.US, w.feeWaivedPerSpotUsd)} = $${"%.2f".format(Locale.US, w.lineOffsetUsd)} (${w.sponsorOrFundLabel})",
                    24f,
                    y,
                    bodyP,
                )
                y += 18f
            }
        }
        y += 10f
        canvas.drawText("§3. Itemized Receipt Ledger & PA Sales-Tax Audit (${audit.badge})", 24f, y, secP)
        y += 20f
        if (ledger.isEmpty()) {
            canvas.drawText("No itemized receipts logged yet.", 24f, y, bodyP)
            y += 20f
        } else {
            ledger.take(10).forEach { e ->
                canvas.drawText(
                    "• ${e.date} | ${e.category} | $${"%.2f".format(Locale.US, e.amount)} | ${e.description.take(38)}",
                    24f,
                    y,
                    bodyP,
                )
                y += 18f
            }
        }
        y += 12f
        canvas.drawText("§4. Final 30-Day Event Profit & Loss Summary", 24f, y, secP)
        y += 20f
        canvas.drawText(
            "Gross Income: $${"%.2f".format(Locale.US, totalIncome)} • Expenses: $${"%.2f".format(Locale.US, totalExpenses)} • Campership Offset: $${"%.2f".format(Locale.US, totalWaived)}",
            24f,
            y,
            bodyP,
        )
        y += 20f
        canvas.drawText(
            "Net Zero-Deficit Margin: ${if (net >= 0.0) "+$%.2f SURPLUS ✓".format(Locale.US, net) else "-$%.2f DEFICIT".format(Locale.US, abs(net))}",
            24f,
            y,
            secP,
        )
        y += 38f
        canvas.drawText("Prepared by: ${state.profile.name} (BSA ID ${state.profile.bsaId}) • Abby Wertman (ext. 1233) • Linda Preston (ext. 1212)", 24f, y, bodyP)

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_Council_Fiscal_Audit_Bundle_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateBilingualFamilyWelcomeGuidePdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): File {
        val large = state.accessibilityAndCockpit.largePrintPdfEnabled
        val title = activity?.title ?: "Frontier District Scouting Event"
        val date = activity?.targetDate?.ifBlank { "Date TBA / Fecha por confirmar" } ?: "Date TBA"
        val venue = activity?.venue?.ifBlank { "Frontier District • Hawk Mountain Council" } ?: "Frontier District"
        val zones = state.accessibilityAndCockpit.adaptiveZones
        val customEs = state.accessibilityAndCockpit.bilingualSpanishNotes

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val h1P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (large) 15f else 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 37, 48)
            textSize = if (large) 15f else 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (large) 14f else 10.8f
        }

        canvas.drawRect(0f, 0f, 612f, 62f, navy)
        canvas.drawText("BILINGUAL FAMILY WELCOME & PACKING GUIDE • GUÍA FAMILIAR", 24f, 28f, h1P)
        canvas.drawText("$title ($date) • Outreach: Brennan Malenovitch (ext. 1224)", 24f, 48f, h1P)

        var y = 92f
        canvas.drawText("ENGLISH — Family Welcome & Scout Essentials ($venue)", 24f, y, secP)
        y += 22f
        listOf(
            "• Refillable water bottle (potable 5-gal water stations on site)",
            "• Weather-appropriate layers, rain jacket & closed-toe trail shoes",
            "• Sun protection (hat/sunscreen) or insulated winter hat & gloves",
            "• Personal first-aid kit, flashlight/headlamp & Scout spirit!",
            "• Check in with your Pack/Troop leader at HQ Canopy (Two-Deep Leadership).",
        ).forEach { ln ->
            canvas.drawText(ln, 24f, y, bodyP)
            y += if (large) 22f else 18f
        }

        y += 14f
        canvas.drawText("ESPAÑOL — Bienvenida Familiar y Lista de Equipo ($venue)", 24f, y, secP)
        y += 22f
        listOf(
            "• Botella de agua recargable (estaciones de agua potable disponibles)",
            "• Ropa en capas según el clima, impermeable y calzado cerrado resistente",
            "• Protección solar (gorra/bloqueador) o abrigo térmico en invierno",
            "• Botiquín personal básico, linterna y entusiasmo Scout",
            "• Regístrese con el líder de su unidad en la carpa central (HQ) al llegar.",
        ).forEach { ln ->
            canvas.drawText(ln, 24f, y, bodyP)
            y += if (large) 22f else 18f
        }
        if (customEs.isNotBlank()) {
            canvas.drawText("Nota: ${customEs.take(78)}", 24f, y, bodyP)
            y += 22f
        }

        y += 14f
        canvas.drawText("Adaptive Mobility & Sensory-Quiet Hospitality / Accesibilidad y Zona Tranquila", 24f, y, secP)
        y += 22f
        if (zones.isEmpty()) {
            canvas.drawText("• Accessible parking, restroom routing & Sensory-Quiet Canopy available via HQ Ch 1.", 24f, y, bodyP)
        } else {
            zones.take(5).forEach { z ->
                val tag = buildString {
                    append("• ${z.zoneName}: ")
                    append(if (z.wheelchairAccessible) "Wheelchair Accessible / Accesible" else "Trail")
                    if (z.isSensoryQuietZone) append(" • Sensory-Quiet Zone / Zona Tranquila")
                }
                canvas.drawText(tag.take(86), 24f, y, bodyP)
                y += if (large) 21f else 17f
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_Bilingual_Family_Guide_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // =========================================================================
    // JSON CODECS (100% SYMMETRIC WITH WEB HQ v19.4.0)
    // =========================================================================

    fun encodeTrackTimerAndBallotJson(cfg: TrackTimerAndBallotConfig): JSONObject = JSONObject().apply {
        put("trackLengthFt", cfg.trackLengthFt)
        put("scaleFactor", cfg.scaleFactor)
        put("timerProtocol", cfg.timerProtocol)
        put("laneBiasThresholdSec", cfg.laneBiasThresholdSec)
        put("ballotCode", cfg.ballotCode)
        put("ballotIsOpen", cfg.ballotIsOpen)
        put("awardsRevealStep", cfg.awardsRevealStep)
        put("finishLineJudgeNote", cfg.finishLineJudgeNote)
        put(
            "localBallotVotes",
            JSONArray().apply {
                cfg.localBallotVotes.forEach { v ->
                    put(
                        JSONObject().apply {
                            put("voterToken", v.voterToken)
                            put("category", v.category)
                            put("carNumber", v.carNumber)
                            put("castAtIso", v.castAtIso)
                        },
                    )
                }
            },
        )
    }

    fun decodeTrackTimerAndBallotJson(obj: JSONObject?): TrackTimerAndBallotConfig {
        if (obj == null) return TrackTimerAndBallotConfig()
        val votes = obj.optJSONArray("localBallotVotes")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val car = o.optString("carNumber", "").trim()
                    if (car.isNotBlank()) {
                        add(
                            DerbyBallotVoteEntry(
                                voterToken = o.optString("voterToken", "hq-$i"),
                                category = o.optString("category", "CRAFTSMANSHIP"),
                                carNumber = car,
                                castAtIso = o.optString("castAtIso", ""),
                            ),
                        )
                    }
                }
            }
        } ?: emptyList()
        return TrackTimerAndBallotConfig(
            trackLengthFt = obj.optInt("trackLengthFt", 42).coerceIn(20, 80),
            scaleFactor = obj.optInt("scaleFactor", 25).coerceIn(1, 64),
            timerProtocol = obj.optString("timerProtocol", "AUTO_DETECT"),
            laneBiasThresholdSec = obj.optDouble("laneBiasThresholdSec", 0.035),
            ballotCode = obj.optString("ballotCode", ""),
            ballotIsOpen = obj.optBoolean("ballotIsOpen", false),
            localBallotVotes = votes,
            awardsRevealStep = obj.optInt("awardsRevealStep", 0).coerceIn(0, 3),
            finishLineJudgeNote = obj.optString("finishLineJudgeNote", ""),
        )
    }

    fun encodeCrossCommitteeSynergyJson(cfg: CrossCommitteeSynergyConfig): JSONObject = JSONObject().apply {
        put(
            "oaYouthStaffBlocks",
            JSONArray().apply {
                cfg.oaYouthStaffBlocks.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("stationOrCeremonyRole", b.stationOrCeremonyRole)
                            put("aggregateYouthArrowmenCount", b.aggregateYouthArrowmenCount)
                            put("adultAdviserPrimary", b.adultAdviserPrimary)
                            put("adultAdviserPartner", b.adultAdviserPartner)
                            put("yptVerified", b.yptVerified)
                        },
                    )
                }
            },
        )
        put(
            "leaderTrainingBlocks",
            JSONArray().apply {
                cfg.leaderTrainingBlocks.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("courseCode", b.courseCode)
                            put("targetDate", b.targetDate)
                            put("instructorOrLocation", b.instructorOrLocation)
                        },
                    )
                }
            },
        )
        put(
            "bringABuddyLogs",
            JSONArray().apply {
                cfg.bringABuddyLogs.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("hostUnit", b.hostUnit)
                            put("guestYouthCount", b.guestYouthCount)
                            put("guestParentCount", b.guestParentCount)
                            put("joinInquiriesCount", b.joinInquiriesCount)
                        },
                    )
                }
            },
        )
        put(
            "crossChairActions",
            JSONArray().apply {
                cfg.crossChairActions.forEach { a ->
                    put(
                        JSONObject().apply {
                            put("id", a.id)
                            put("pillar", a.pillar)
                            put("title", a.title)
                            put("dueDate", a.dueDate)
                            put("done", a.done)
                        },
                    )
                }
            },
        )
    }

    fun decodeCrossCommitteeSynergyJson(obj: JSONObject?): CrossCommitteeSynergyConfig {
        if (obj == null) return CrossCommitteeSynergyConfig()
        val oa = obj.optJSONArray("oaYouthStaffBlocks")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        OaYouthStaffBlock(
                            id = o.optString("id", "oa-$i"),
                            stationOrCeremonyRole = o.optString("stationOrCeremonyRole", "OA Crew"),
                            aggregateYouthArrowmenCount = o.optInt("aggregateYouthArrowmenCount", 4),
                            adultAdviserPrimary = o.optString("adultAdviserPrimary", ""),
                            adultAdviserPartner = o.optString("adultAdviserPartner", ""),
                            yptVerified = o.optBoolean("yptVerified", true),
                        ),
                    )
                }
            }
        } ?: emptyList()

        val trn = obj.optJSONArray("leaderTrainingBlocks")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        LeaderTrainingBlock(
                            id = o.optString("id", "trn-$i"),
                            courseCode = o.optString("courseCode", "BALOO"),
                            targetDate = o.optString("targetDate", ""),
                            instructorOrLocation = o.optString("instructorOrLocation", "HMSR"),
                        ),
                    )
                }
            }
        } ?: emptyList()

        val buddy = obj.optJSONArray("bringABuddyLogs")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        BringABuddyLogEntry(
                            id = o.optString("id", "bud-$i"),
                            hostUnit = o.optString("hostUnit", "Frontier Open House"),
                            guestYouthCount = o.optInt("guestYouthCount", 0),
                            guestParentCount = o.optInt("guestParentCount", 0),
                            joinInquiriesCount = o.optInt("joinInquiriesCount", 0),
                        ),
                    )
                }
            }
        } ?: emptyList()

        val actions = obj.optJSONArray("crossChairActions")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        add(
                            CrossChairActionEntry(
                                id = o.optString("id", "xact-$i"),
                                pillar = o.optString("pillar", "ACTIVITIES"),
                                title = title,
                                dueDate = o.optString("dueDate", ""),
                                done = o.optBoolean("done", false),
                            ),
                        )
                    }
                }
            }
        } ?: emptyList()

        return CrossCommitteeSynergyConfig(
            oaYouthStaffBlocks = oa,
            leaderTrainingBlocks = trn,
            bringABuddyLogs = buddy,
            crossChairActions = actions,
        )
    }

    fun encodeFiscalForecastAndVaultJson(cfg: FiscalForecastAndVaultConfig): JSONObject = JSONObject().apply {
        put("annualInflationPct", cfg.annualInflationPct)
        put("forecastThroughYear", cfg.forecastThroughYear)
        put(
            "threeTierModel",
            JSONObject().apply {
                put("fixedCost", cfg.threeTierModel.fixedCost)
                put("variablePerScout", cfg.threeTierModel.variablePerScout)
                put("expectedYouth", cfg.threeTierModel.expectedYouth)
                put("earlyFee", cfg.threeTierModel.earlyFee)
                put("regularFee", cfg.threeTierModel.regularFee)
                put("walkInFee", cfg.threeTierModel.walkInFee)
                put("earlyPct", cfg.threeTierModel.earlyPct)
                put("regularPct", cfg.threeTierModel.regularPct)
                put("walkInPct", cfg.threeTierModel.walkInPct)
            },
        )
        put(
            "campershipWaivers",
            JSONArray().apply {
                cfg.campershipWaivers.forEach { w ->
                    put(
                        JSONObject().apply {
                            put("id", w.id)
                            put("unitLabel", w.unitLabel)
                            put("youthSpotsCovered", w.youthSpotsCovered)
                            put("feeWaivedPerSpotUsd", w.feeWaivedPerSpotUsd)
                            put("sponsorOrFundLabel", w.sponsorOrFundLabel)
                        },
                    )
                }
            },
        )
    }

    fun decodeFiscalForecastAndVaultJson(obj: JSONObject?): FiscalForecastAndVaultConfig {
        if (obj == null) return FiscalForecastAndVaultConfig()
        val tm = obj.optJSONObject("threeTierModel")
        val model = if (tm != null) {
            ThreeTierPricingModel(
                fixedCost = tm.optDouble("fixedCost", 350.0),
                variablePerScout = tm.optDouble("variablePerScout", 7.5),
                expectedYouth = tm.optInt("expectedYouth", 100).coerceAtLeast(1),
                earlyFee = tm.optDouble("earlyFee", 12.0),
                regularFee = tm.optDouble("regularFee", 15.0),
                walkInFee = tm.optDouble("walkInFee", 18.0),
                earlyPct = tm.optInt("earlyPct", 50),
                regularPct = tm.optInt("regularPct", 35),
                walkInPct = tm.optInt("walkInPct", 15),
            )
        } else ThreeTierPricingModel()

        val waivers = obj.optJSONArray("campershipWaivers")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val u = o.optString("unitLabel", "").trim()
                    if (u.isNotBlank()) {
                        add(
                            CampershipWaiverEntry(
                                id = o.optString("id", "cw-$i"),
                                unitLabel = u,
                                youthSpotsCovered = o.optInt("youthSpotsCovered", 1).coerceAtLeast(1),
                                feeWaivedPerSpotUsd = o.optDouble("feeWaivedPerSpotUsd", 15.0),
                                sponsorOrFundLabel = o.optString("sponsorOrFundLabel", "Council Campership (ext. 1216)"),
                            ),
                        )
                    }
                }
            }
        } ?: emptyList()

        return FiscalForecastAndVaultConfig(
            annualInflationPct = obj.optDouble("annualInflationPct", 4.0),
            forecastThroughYear = obj.optInt("forecastThroughYear", 2031),
            threeTierModel = model,
            campershipWaivers = waivers,
        )
    }

    fun encodeAccessibilityAndCockpitJson(cfg: AccessibilityAndCockpitConfig): JSONObject = JSONObject().apply {
        put("largePrintPdfEnabled", cfg.largePrintPdfEnabled)
        put("bilingualSpanishNotes", cfg.bilingualSpanishNotes)
        put("lastTactileSignatureCode", cfg.lastTactileSignatureCode)
        put("lastTactileFiredEpochMs", cfg.lastTactileFiredEpochMs)
        put(
            "adaptiveZones",
            JSONArray().apply {
                cfg.adaptiveZones.forEach { z ->
                    put(
                        JSONObject().apply {
                            put("id", z.id)
                            put("zoneName", z.zoneName)
                            put("wheelchairAccessible", z.wheelchairAccessible)
                            put("isSensoryQuietZone", z.isSensoryQuietZone)
                            put("notes", z.notes)
                        },
                    )
                }
            },
        )
    }

    fun decodeAccessibilityAndCockpitJson(obj: JSONObject?): AccessibilityAndCockpitConfig {
        if (obj == null) return AccessibilityAndCockpitConfig()
        val zones = obj.optJSONArray("adaptiveZones")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val nm = o.optString("zoneName", "").trim()
                    if (nm.isNotBlank()) {
                        add(
                            AdaptiveAccessibilityZone(
                                id = o.optString("id", "az-$i"),
                                zoneName = nm,
                                wheelchairAccessible = o.optBoolean("wheelchairAccessible", true),
                                isSensoryQuietZone = o.optBoolean("isSensoryQuietZone", false),
                                notes = o.optString("notes", ""),
                            ),
                        )
                    }
                }
            }
        } ?: emptyList()

        return AccessibilityAndCockpitConfig(
            largePrintPdfEnabled = obj.optBoolean("largePrintPdfEnabled", false),
            bilingualSpanishNotes = obj.optString("bilingualSpanishNotes", ""),
            adaptiveZones = zones,
            lastTactileSignatureCode = obj.optString("lastTactileSignatureCode", "SCORE_SUBMITTED"),
            lastTactileFiredEpochMs = obj.optLong("lastTactileFiredEpochMs", 0L),
        )
    }
}
