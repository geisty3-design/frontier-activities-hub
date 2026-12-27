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
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.FirstAidPatrolScore
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.UnitEventCheckIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

// =========================================================================
// WAVE 4 (v12.0.0) ZERO-CELL-SIGNAL P2P MESH SYNC & CHIEF JUDGE FIELD TOOLS
// 100% USER-ONLY DATA • ZERO PRE-SEEDED RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object DerbyPitDefectTag {
    const val OVER_WEIGHT_5OZ = "OVER_WEIGHT_5OZ"
    const val LOW_CLEARANCE = "LOW_CLEARANCE"
    const val LOOSE_AXLE_WHEEL = "LOOSE_AXLE_WHEEL"
    const val WET_LUBE_GRAPHITE = "WET_LUBE_GRAPHITE"
    const val OVER_DIMENSIONS = "OVER_DIMENSIONS"
    const val NOSE_STARTING_PIN = "NOSE_STARTING_PIN"

    val ordered = listOf(
        OVER_WEIGHT_5OZ,
        LOW_CLEARANCE,
        LOOSE_AXLE_WHEEL,
        WET_LUBE_GRAPHITE,
        OVER_DIMENSIONS,
        NOSE_STARTING_PIN,
    )

    fun label(code: String): String = when (code) {
        OVER_WEIGHT_5OZ -> "⚖️ Over 5.00 oz"
        LOW_CLEARANCE -> "📏 Under 3/8\" Clearance"
        LOOSE_AXLE_WHEEL -> "🛞 Loose Axle / Wheel"
        WET_LUBE_GRAPHITE -> "💧 Wet Lube / Graphite"
        OVER_DIMENSIONS -> "📐 Over 7\" x 2.75\""
        NOSE_STARTING_PIN -> "🏁 Nose / Starting Pin"
        else -> "🔧 Pit Adjustment"
    }
}

object DerbyPitStatus {
    const val IN_PIT_REPAIR = "IN_PIT_REPAIR"
    const val READY_FOR_REWEIGH = "READY_FOR_REWEIGH"
    const val PASSED_INSPECTION = "PASSED_INSPECTION"

    val ordered = listOf(IN_PIT_REPAIR, READY_FOR_REWEIGH, PASSED_INSPECTION)

    fun label(code: String): String = when (code) {
        READY_FOR_REWEIGH -> "⚖️ Ready for Re-Weigh"
        PASSED_INSPECTION -> "✅ Passed Inspection"
        else -> "🔧 In Pit Repair"
    }

    fun tone(code: String): HorizonVerdictTone = when (code) {
        PASSED_INSPECTION -> HorizonVerdictTone.GOOD
        READY_FOR_REWEIGH -> HorizonVerdictTone.WARN
        else -> HorizonVerdictTone.URGENT
    }

    fun next(code: String): String = when (code) {
        IN_PIT_REPAIR -> READY_FOR_REWEIGH
        READY_FOR_REWEIGH -> PASSED_INSPECTION
        else -> IN_PIT_REPAIR
    }
}

data class DerbyPitRepairItem(
    val id: String,
    val activityId: String = "",
    val carNumber: String, // Strictly Car # only — zero Scout names / Youth PII
    val unitLabel: String = "", // e.g. "Pack 412"
    val rankLabel: String = "", // e.g. "Bear"
    val measuredWeightOz: Double = 5.08,
    val defectTags: List<String> = listOf(DerbyPitDefectTag.OVER_WEIGHT_5OZ),
    val status: String = DerbyPitStatus.IN_PIT_REPAIR,
    val pitNotes: String = "",
    val updatedAtLabel: String = "",
    val updatedAtEpochMs: Long = 0L,
)

data class OrienteeringCourseConfig(
    val courseTitle: String = "Frontier Compass & Trail Orienteering Course",
    val staggerIntervalMinutes: Int = 3,
    val totalCheckpoints: Int = 6,
    val bonusSecPerCheckpoint: Int = 60,
    val penaltySecPerMiss: Int = 120,
)

object OrienteeringRunStatus {
    const val STAGED = "STAGED"
    const val ON_TRAIL = "ON_TRAIL"
    const val FINISHED = "FINISHED"
}

data class OrienteeringTrailRun(
    val id: String,
    val activityId: String = "",
    val waveNumber: Int = 1,
    val unitLabel: String, // e.g. "Troop 415" (Zero Youth PII)
    val patrolOrTeamName: String, // e.g. "Raven Patrol" (Zero Youth PII)
    val scheduledOffsetSec: Int = 0,
    val startEpochMs: Long = 0L,
    val finishEpochMs: Long = 0L,
    val manualRawElapsedSec: Int = 0,
    val checkpointsPunched: Int = 0,
    val missedOrHintCount: Int = 0,
    val notes: String = "",
    val updatedAtEpochMs: Long = 0L,
) {
    val status: String
        get() = when {
            manualRawElapsedSec > 0 || (startEpochMs > 0L && finishEpochMs > startEpochMs) -> OrienteeringRunStatus.FINISHED
            startEpochMs > 0L -> OrienteeringRunStatus.ON_TRAIL
            else -> OrienteeringRunStatus.STAGED
        }

    fun computeRawElapsedSec(nowEpochMs: Long = System.currentTimeMillis()): Int = when {
        manualRawElapsedSec > 0 -> manualRawElapsedSec
        startEpochMs > 0L && finishEpochMs > startEpochMs ->
            ((finishEpochMs - startEpochMs) / 1000L).toInt().coerceAtLeast(1)
        startEpochMs > 0L && nowEpochMs > startEpochMs ->
            ((nowEpochMs - startEpochMs) / 1000L).toInt().coerceAtLeast(0)
        else -> 0
    }
}

data class OrienteeringStandingEntry(
    val rank: Int, // 0 if not yet finished
    val run: OrienteeringTrailRun,
    val status: String,
    val rawElapsedSec: Int,
    val bonusCreditSec: Int,
    val penaltyAddedSec: Int,
    val netAdjustedSec: Int,
)

object SupplyBurnCategory {
    const val FIRST_AID_MOULAGE = "FIRST_AID_MOULAGE"
    const val SHOOTING_SPORTS = "SHOOTING_SPORTS"
    const val DERBY_TRACK = "DERBY_TRACK"
    const val COMMISSARY_CUPS = "COMMISSARY_CUPS"
    const val PATCHES_AWARDS = "PATCHES_AWARDS"
    const val GENERAL_STATION = "GENERAL_STATION"

    val ordered = listOf(
        FIRST_AID_MOULAGE,
        SHOOTING_SPORTS,
        DERBY_TRACK,
        COMMISSARY_CUPS,
        PATCHES_AWARDS,
        GENERAL_STATION,
    )

    fun label(code: String): String = when (code) {
        FIRST_AID_MOULAGE -> "🩹 First Aid & Moulage"
        SHOOTING_SPORTS -> "🏹 Range Targets, BBs & Arrows"
        DERBY_TRACK -> "🏎️ Derby Scale, Numbers & Lube"
        COMMISSARY_CUPS -> "☕ Commissary, Cocoa & Cups"
        PATCHES_AWARDS -> "🏅 Patches, Ribbons & Certs"
        else -> "🧰 General Station Consumables"
    }

    fun procurementCategoryLabel(code: String): String = when (code) {
        FIRST_AID_MOULAGE -> "First Aid Meet"
        SHOOTING_SPORTS -> "Shooting Sports / Range"
        DERBY_TRACK -> "Pinewood Derby"
        COMMISSARY_CUPS -> "Commissary / Camporee"
        PATCHES_AWARDS -> "Patches & Awards"
        else -> "Event Station Supplies"
    }
}

data class SupplyBurnRateItem(
    val id: String,
    val activityId: String = "",
    val itemName: String,
    val category: String = SupplyBurnCategory.GENERAL_STATION,
    val unitOfMeasure: String = "ea",
    val qtyPacked: Int = 0,
    val qtyRemaining: Int = 0,
    val unitCost: Double = 0.0,
    val notes: String = "",
) {
    val qtyBurned: Int
        get() = (qtyPacked - qtyRemaining).coerceAtLeast(0)

    val burnPct: Int
        get() = if (qtyPacked > 0) {
            ((qtyBurned * 100.0) / qtyPacked).roundToInt().coerceIn(0, 100)
        } else 0

    val burnedTotalCost: Double
        get() = qtyBurned * unitCost
}

object ChiefJudgeAuditScope {
    const val FIRST_AID_MEET = "FIRST_AID_MEET"
    const val KLONDIKE_DERBY = "KLONDIKE_DERBY"
    const val CUSTOM_COMPETITION = "CUSTOM_COMPETITION"

    val ordered = listOf(FIRST_AID_MEET, KLONDIKE_DERBY, CUSTOM_COMPETITION)

    fun label(code: String): String = when (code) {
        KLONDIKE_DERBY -> "🛷 Klondike Derby Towns"
        CUSTOM_COMPETITION -> "🏆 Custom Competition Rubric"
        else -> "🩹 First Aid Meet Stations"
    }
}

data class StationSpreadAuditRow(
    val stationOrCriterionLabel: String,
    val subtitle: String,
    val maxPossiblePoints: Int,
    val entriesScored: Int,
    val meanPoints: Double,
    val minPoints: Int,
    val maxPoints: Int,
    val stdDevPoints: Double,
    val deltaFromGlobalMeanPct: Double, // percentage-point delta vs meet-wide mean %
    val calibrationBadge: String,
    val calibrationAdvice: String,
    val tone: HorizonVerdictTone,
)

data class TieBreakerAuditCard(
    val rankSlotLabel: String, // e.g. "1st / 2nd Place Tie" or "Photo-Finish Margin (1 pt)"
    val contenderA: String,
    val contenderB: String,
    val primaryPointsA: Int,
    val primaryPointsB: Int,
    val isExactTie: Boolean,
    val resolvedWinnerLabel: String,
    val explanationSteps: List<String>,
)

data class ChiefJudgeAuditReport(
    val scope: String,
    val competitionTitle: String,
    val totalTeamsEvaluated: Int,
    val globalMeanPct: Double,
    val outlierCount: Int,
    val stationRows: List<StationSpreadAuditRow>,
    val tieBreakerCards: List<TieBreakerAuditCard>,
    val overallVerdictBadge: String,
    val overallTone: HorizonVerdictTone,
)

data class StationPlacardSpec(
    val stationNumber: Int,
    val stationTitle: String,
    val eventTitle: String,
    val eventDateAndVenue: String,
    val radioChannelLabel: String,
    val rubricSummaryLines: List<String>,
    val qrTargetUrl: String,
    val qrCaption: String,
)

object MeshPeerRole {
    const val HQ_CHIEF_JUDGE = "HQ_CHIEF_JUDGE"
    const val STATION_JUDGE = "STATION_JUDGE"
    const val GATE_PIT_DESK = "GATE_PIT_DESK"
    const val TRAIL_STARTER = "TRAIL_STARTER"

    val ordered = listOf(HQ_CHIEF_JUDGE, STATION_JUDGE, GATE_PIT_DESK, TRAIL_STARTER)

    fun label(code: String): String = when (code) {
        STATION_JUDGE -> "📋 Station / Town Judge"
        GATE_PIT_DESK -> "🏎️ Gate & Derby Pit Desk"
        TRAIL_STARTER -> "🧭 Trail Starter / Finish"
        else -> "👑 HQ Chief Judge / Chair"
    }
}

data class MeshMergeOutcome(
    val updatedState: ActivitiesHubState,
    val stateChanged: Boolean,
    val acceptedRecordsCount: Int,
    val senderNodeName: String,
    val senderRole: String,
    val summaryLine: String,
)

object V1200CommandSuite {

    const val MESH_PACKET_FORMAT = "FAH_NEARBY_MESH_V12"
    const val NEARBY_SERVICE_ID = "com.chadgeist.frontieractivities.NEARBY_MESH_V12"

    private val seqGen = AtomicLong(0L)
    fun nextWave4Id(prefix: String): String =
        "$prefix-${System.currentTimeMillis()}-${seqGen.incrementAndGet()}"

    // =========================================================================
    // 1. ZERO-CELL-SIGNAL P2P MESH PACKET ENCODER & IDEMPOTENT MERGER (< 32 KB)
    // =========================================================================

    fun encodeMeshSyncPacket(
        state: ActivitiesHubState,
        senderNodeName: String,
        senderRole: String = MeshPeerRole.HQ_CHIEF_JUDGE,
        focusedActivityId: String = "",
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val root = JSONObject()
        root.put("format", MESH_PACKET_FORMAT)
        root.put("version", "12.0.0")
        root.put("senderNodeName", senderNodeName.trim().ifBlank { state.profile.name.ifBlank { "Frontier Peer" } })
        root.put("senderRole", senderRole)
        root.put("activityId", focusedActivityId)
        root.put("stationName", state.firstAidMeet.stationName)
        root.put("sentAtEpochMs", nowEpochMs)

        // 1A. First Aid Meet Station Scores (local station + imported stations)
        val faMap = JSONObject()
        if (state.firstAidMeet.patrolScores.isNotEmpty()) {
            faMap.put(
                state.firstAidMeet.stationName.ifBlank { "Station 1" },
                encodeFirstAidScoreArray(state.firstAidMeet.patrolScores.take(40)),
            )
        }
        state.firstAidMeet.importedStationScores.forEach { (stName, list) ->
            if (list.isNotEmpty() && !faMap.has(stName)) {
                faMap.put(stName, encodeFirstAidScoreArray(list.take(40)))
            }
        }
        root.put("firstAidByStation", faMap)

        // 1B. Klondike Derby Patrol Runs
        root.put("klondikeRuns", JSONArray().apply {
            state.klondikeDerby.patrolRuns.take(40).forEach { run ->
                put(JSONObject().apply {
                    put("id", run.id)
                    put("unitLabel", run.unitLabel)
                    put("patrolName", run.patrolName)
                    put("sledInspectionPoints", run.sledInspectionPoints)
                    put("checkedSledItems", JSONArray().apply { run.checkedSledItems.forEach { put(it) } })
                    put("townSkillPoints", JSONObject().apply {
                        run.townSkillPoints.forEach { (k, v) -> put(k, v) }
                    })
                    put("goldNuggetsBonus", run.goldNuggetsBonus)
                    put("sledRaceElapsedSec", run.sledRaceElapsedSec)
                    put("mayorNotes", run.mayorNotes)
                })
            }
        })

        // 1C. Custom Competition Scores
        root.put("customCompetitions", JSONArray().apply {
            state.customCompetitions.take(6).forEach { comp ->
                put(JSONObject().apply {
                    put("id", comp.id)
                    put("title", comp.title)
                    put("track", comp.track)
                    put("linkedActivityId", comp.linkedActivityId)
                    put("criteria", JSONArray().apply {
                        comp.criteria.forEach { c ->
                            put(JSONObject().put("id", c.id).put("label", c.label).put("maxPoints", c.maxPoints))
                        }
                    })
                    put("entries", JSONArray().apply {
                        comp.entries.take(40).forEach { e ->
                            put(JSONObject().apply {
                                put("id", e.id)
                                put("unitLabel", e.unitLabel)
                                put("teamOrDenName", e.teamOrDenName)
                                put("judgeNotes", e.judgeNotes)
                                put("scores", JSONObject().apply {
                                    e.scoresByCriterionId.forEach { (cid, pts) -> put(cid, pts) }
                                })
                            })
                        }
                    })
                })
            }
        })

        // 1D. Gate Unit Check-Ins
        root.put("unitCheckIns", JSONArray().apply {
            state.derbyAndCheckIn.unitCheckIns.take(50).forEach { ci ->
                put(JSONObject().apply {
                    put("id", ci.id)
                    put("activityId", ci.activityId)
                    put("unitLabel", ci.unitLabel)
                    put("youthCount", ci.youthCount)
                    put("adultCount", ci.adultCount)
                    put("paidVerified", ci.paidVerified)
                    put("twoDeepVerified", ci.twoDeepVerified)
                })
            }
        })

        // 1E. Pinewood Derby Pit-Repair Queue (Car # Only)
        root.put("derbyPitQueue", JSONArray().apply {
            state.derbyPitQueue.take(50).forEach { p ->
                put(encodeDerbyPitItemJson(p))
            }
        })

        // 1F. Timed Orienteering / Trail Course Runs (merges startEpochMs from Trailhead + finishEpochMs from Finish!)
        root.put("orienteeringRuns", JSONArray().apply {
            state.orienteeringRuns.take(50).forEach { r ->
                put(encodeOrienteeringRunJson(r))
            }
        })

        // 1G. Tactical Radio Dispatches
        root.put("tacticalDispatches", JSONArray().apply {
            state.tacticalDispatches.take(20).forEach { d ->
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

        return root.toString()
    }

    private fun encodeFirstAidScoreArray(scores: List<FirstAidPatrolScore>): JSONArray =
        JSONArray().apply {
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

    private fun decodeFirstAidScoreArray(arr: JSONArray?): List<FirstAidPatrolScore> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val unit = o.optString("unitLabel", "").trim()
                val patrol = o.optString("patrolName", "").trim()
                if (unit.isBlank() && patrol.isBlank()) continue
                add(
                    FirstAidPatrolScore(
                        id = o.optString("id", nextWave4Id("fas")),
                        unitLabel = unit,
                        patrolName = patrol,
                        scenarioTitle = o.optString("scenarioTitle", "Station Scenario"),
                        sceneSafety20 = o.optInt("sceneSafety20", 0).coerceIn(0, 20),
                        primarySkill40 = o.optInt("primarySkill40", 0).coerceIn(0, 40),
                        teamwork20 = o.optInt("teamwork20", 0).coerceIn(0, 20),
                        emsTransport20 = o.optInt("emsTransport20", 0).coerceIn(0, 20),
                        judgeNotes = o.optString("judgeNotes", ""),
                        scoredAtDate = o.optString("scoredAtDate", ""),
                    )
                )
            }
        }
    }

    fun encodeDerbyPitItemJson(p: DerbyPitRepairItem): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("activityId", p.activityId)
        put("carNumber", p.carNumber)
        put("unitLabel", p.unitLabel)
        put("rankLabel", p.rankLabel)
        put("measuredWeightOz", p.measuredWeightOz)
        put("defectTags", JSONArray().apply { p.defectTags.forEach { put(it) } })
        put("status", p.status)
        put("pitNotes", p.pitNotes)
        put("updatedAtLabel", p.updatedAtLabel)
        put("updatedAtEpochMs", p.updatedAtEpochMs)
    }

    fun decodeDerbyPitItemJson(o: JSONObject, idxFallback: Int = 0): DerbyPitRepairItem? {
        val carNum = o.optString("carNumber", "").trim()
        if (carNum.isBlank()) return null
        val tags = o.optJSONArray("defectTags")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val t = arr.optString(i, "").trim()
                    if (t.isNotBlank()) add(t)
                }
            }
        }?.ifEmpty { listOf(DerbyPitDefectTag.OVER_WEIGHT_5OZ) }
            ?: listOf(DerbyPitDefectTag.OVER_WEIGHT_5OZ)
        return DerbyPitRepairItem(
            id = o.optString("id", "pit-$idxFallback-$carNum"),
            activityId = o.optString("activityId", ""),
            carNumber = carNum,
            unitLabel = o.optString("unitLabel", ""),
            rankLabel = o.optString("rankLabel", ""),
            measuredWeightOz = o.optDouble("measuredWeightOz", 5.05),
            defectTags = tags,
            status = o.optString("status", DerbyPitStatus.IN_PIT_REPAIR),
            pitNotes = o.optString("pitNotes", ""),
            updatedAtLabel = o.optString("updatedAtLabel", ""),
            updatedAtEpochMs = o.optLong("updatedAtEpochMs", 0L),
        )
    }

    fun encodeOrienteeringRunJson(r: OrienteeringTrailRun): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("activityId", r.activityId)
        put("waveNumber", r.waveNumber)
        put("unitLabel", r.unitLabel)
        put("patrolOrTeamName", r.patrolOrTeamName)
        put("scheduledOffsetSec", r.scheduledOffsetSec)
        put("startEpochMs", r.startEpochMs)
        put("finishEpochMs", r.finishEpochMs)
        put("manualRawElapsedSec", r.manualRawElapsedSec)
        put("checkpointsPunched", r.checkpointsPunched)
        put("missedOrHintCount", r.missedOrHintCount)
        put("notes", r.notes)
        put("updatedAtEpochMs", r.updatedAtEpochMs)
    }

    fun decodeOrienteeringRunJson(o: JSONObject, idxFallback: Int = 0): OrienteeringTrailRun? {
        val unit = o.optString("unitLabel", "").trim()
        val patrol = o.optString("patrolOrTeamName", "").trim()
        if (unit.isBlank() && patrol.isBlank()) return null
        return OrienteeringTrailRun(
            id = o.optString("id", "ort-$idxFallback"),
            activityId = o.optString("activityId", ""),
            waveNumber = o.optInt("waveNumber", idxFallback + 1).coerceAtLeast(1),
            unitLabel = unit,
            patrolOrTeamName = patrol,
            scheduledOffsetSec = o.optInt("scheduledOffsetSec", 0).coerceAtLeast(0),
            startEpochMs = o.optLong("startEpochMs", 0L),
            finishEpochMs = o.optLong("finishEpochMs", 0L),
            manualRawElapsedSec = o.optInt("manualRawElapsedSec", 0).coerceAtLeast(0),
            checkpointsPunched = o.optInt("checkpointsPunched", 0).coerceAtLeast(0),
            missedOrHintCount = o.optInt("missedOrHintCount", 0).coerceAtLeast(0),
            notes = o.optString("notes", ""),
            updatedAtEpochMs = o.optLong("updatedAtEpochMs", 0L),
        )
    }

    fun mergeMeshSyncPacket(
        state: ActivitiesHubState,
        rawPacketJson: String,
    ): MeshMergeOutcome {
        val trimmed = rawPacketJson.trim()
        if (trimmed.isBlank()) {
            return MeshMergeOutcome(state, false, 0, "Unknown", "", "Empty mesh packet")
        }
        val root = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return MeshMergeOutcome(state, false, 0, "Unknown", "", "Invalid mesh packet JSON")
        if (root.optString("format", "") != MESH_PACKET_FORMAT) {
            return MeshMergeOutcome(state, false, 0, "Unknown", "", "Unsupported mesh format")
        }

        val senderName = root.optString("senderNodeName", "Nearby Peer").ifBlank { "Nearby Peer" }
        val senderRole = root.optString("senderRole", MeshPeerRole.STATION_JUDGE)
        var accepted = 0

        // 1. Merge First Aid Meet station scores into importedStationScores (or local station)
        val mergedImportedFa = state.firstAidMeet.importedStationScores.toMutableMap()
        var mergedLocalFa = state.firstAidMeet.patrolScores
        root.optJSONObject("firstAidByStation")?.let { faObj ->
            val keys = faObj.keys()
            while (keys.hasNext()) {
                val stKey = keys.next()
                val incoming = decodeFirstAidScoreArray(faObj.optJSONArray(stKey))
                if (incoming.isEmpty()) continue
                if (stKey.equals(state.firstAidMeet.stationName, ignoreCase = true)) {
                    val existingMap = mergedLocalFa.associateBy {
                        "${it.unitLabel.trim().lowercase()}::${it.patrolName.trim().lowercase()}::${it.scenarioTitle.trim().lowercase()}"
                    }.toMutableMap()
                    incoming.forEach { sc ->
                        val k = "${sc.unitLabel.trim().lowercase()}::${sc.patrolName.trim().lowercase()}::${sc.scenarioTitle.trim().lowercase()}"
                        if (existingMap[k] != sc) {
                            existingMap[k] = sc
                            accepted++
                        }
                    }
                    mergedLocalFa = existingMap.values.toList()
                } else {
                    val curList = mergedImportedFa[stKey].orEmpty()
                    val existingMap = curList.associateBy {
                        "${it.unitLabel.trim().lowercase()}::${it.patrolName.trim().lowercase()}::${it.scenarioTitle.trim().lowercase()}"
                    }.toMutableMap()
                    incoming.forEach { sc ->
                        val k = "${sc.unitLabel.trim().lowercase()}::${sc.patrolName.trim().lowercase()}::${sc.scenarioTitle.trim().lowercase()}"
                        if (existingMap[k] != sc) {
                            existingMap[k] = sc
                            accepted++
                        }
                    }
                    mergedImportedFa[stKey] = existingMap.values.toList()
                }
            }
        }

        // 2. Merge Klondike Patrol Runs (combine per-town scores from individual Town Mayors!)
        val klondikeByKey = state.klondikeDerby.patrolRuns.associateBy {
            "${it.unitLabel.trim().lowercase()}::${it.patrolName.trim().lowercase()}"
        }.toMutableMap()
        root.optJSONArray("klondikeRuns")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uLab = o.optString("unitLabel", "").trim()
                val pLab = o.optString("patrolName", "").trim()
                if (uLab.isBlank() && pLab.isBlank()) continue
                val key = "${uLab.lowercase()}::${pLab.lowercase()}"
                val inTowns = mutableMapOf<String, Int>()
                o.optJSONObject("townSkillPoints")?.let { to ->
                    val tk = to.keys()
                    while (tk.hasNext()) {
                        val town = tk.next()
                        inTowns[town] = to.optInt(town, 0).coerceIn(0, 20)
                    }
                }
                val inItems = o.optJSONArray("checkedSledItems")?.let { ia ->
                    buildList {
                        for (j in 0 until ia.length()) {
                            val s = ia.optString(j, "").trim()
                            if (s.isNotBlank()) add(s)
                        }
                    }
                }.orEmpty()
                val inSledPts = o.optInt("sledInspectionPoints", 0)
                val inNuggets = o.optInt("goldNuggetsBonus", 0)
                val inSledSec = o.optInt("sledRaceElapsedSec", 0)
                val inNotes = o.optString("mayorNotes", "")

                val existing = klondikeByKey[key]
                val nextRun = if (existing == null) {
                    KlondikePatrolRun(
                        id = o.optString("id", nextWave4Id("kl")),
                        unitLabel = uLab,
                        patrolName = pLab,
                        sledInspectionPoints = inSledPts,
                        checkedSledItems = inItems,
                        townSkillPoints = inTowns,
                        goldNuggetsBonus = inNuggets,
                        sledRaceElapsedSec = inSledSec,
                        mayorNotes = inNotes,
                    )
                } else {
                    val combinedTowns = existing.townSkillPoints.toMutableMap()
                    inTowns.forEach { (t, pts) ->
                        combinedTowns[t] = max(combinedTowns[t] ?: 0, pts)
                    }
                    val bestSec = when {
                        existing.sledRaceElapsedSec <= 0 -> inSledSec
                        inSledSec <= 0 -> existing.sledRaceElapsedSec
                        else -> minOf(existing.sledRaceElapsedSec, inSledSec)
                    }
                    existing.copy(
                        sledInspectionPoints = max(existing.sledInspectionPoints, inSledPts),
                        checkedSledItems = (existing.checkedSledItems + inItems).distinct(),
                        townSkillPoints = combinedTowns,
                        goldNuggetsBonus = max(existing.goldNuggetsBonus, inNuggets),
                        sledRaceElapsedSec = bestSec,
                        mayorNotes = existing.mayorNotes.ifBlank { inNotes },
                    )
                }
                if (existing != nextRun) {
                    klondikeByKey[key] = nextRun
                    accepted++
                }
            }
        }

        // 3. Merge Custom Competitions
        val compsById = state.customCompetitions.associateBy { it.id }.toMutableMap()
        root.optJSONArray("customCompetitions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val cid = o.optString("id", "").trim()
                val title = o.optString("title", "").trim()
                if (cid.isBlank() || title.isBlank()) continue
                val criteria = o.optJSONArray("criteria")?.let { ca ->
                    buildList {
                        for (j in 0 until ca.length()) {
                            val co = ca.optJSONObject(j) ?: continue
                            add(
                                CustomCompCriterion(
                                    id = co.optString("id", "c${j + 1}"),
                                    label = co.optString("label", "Criterion ${j + 1}"),
                                    maxPoints = co.optInt("maxPoints", 25),
                                )
                            )
                        }
                    }
                }.orEmpty()
                val incomingEntries = o.optJSONArray("entries")?.let { ea ->
                    buildList {
                        for (j in 0 until ea.length()) {
                            val eo = ea.optJSONObject(j) ?: continue
                            val uLab = eo.optString("unitLabel", "").trim()
                            val tLab = eo.optString("teamOrDenName", "").trim()
                            if (uLab.isBlank() && tLab.isBlank()) continue
                            val scMap = mutableMapOf<String, Int>()
                            eo.optJSONObject("scores")?.let { so ->
                                val sk = so.keys()
                                while (sk.hasNext()) {
                                    val k = sk.next()
                                    scMap[k] = so.optInt(k, 0)
                                }
                            }
                            add(
                                CustomCompEntry(
                                    id = eo.optString("id", nextWave4Id("cce")),
                                    unitLabel = uLab,
                                    teamOrDenName = tLab,
                                    scoresByCriterionId = scMap,
                                    judgeNotes = eo.optString("judgeNotes", ""),
                                )
                            )
                        }
                    }
                }.orEmpty()
                val existingComp = compsById[cid]
                val nextComp = if (existingComp == null) {
                    CustomCompetition(
                        id = cid,
                        title = title,
                        track = o.optString("track", ActivityTrack.SCOUTS_BSA),
                        linkedActivityId = o.optString("linkedActivityId", ""),
                        criteria = criteria.ifEmpty {
                            listOf(CustomCompCriterion("c1", "Overall", 100))
                        },
                        entries = incomingEntries,
                    )
                } else {
                    val entryByKey = existingComp.entries.associateBy {
                        "${it.unitLabel.trim().lowercase()}::${it.teamOrDenName.trim().lowercase()}"
                    }.toMutableMap()
                    incomingEntries.forEach { ie ->
                        val ek = "${ie.unitLabel.trim().lowercase()}::${ie.teamOrDenName.trim().lowercase()}"
                        val prev = entryByKey[ek]
                        if (prev == null || ie.scoresByCriterionId.values.sum() >= prev.scoresByCriterionId.values.sum()) {
                            entryByKey[ek] = ie
                        }
                    }
                    existingComp.copy(entries = entryByKey.values.toList())
                }
                if (existingComp != nextComp) {
                    compsById[cid] = nextComp
                    accepted++
                }
            }
        }

        // 4. Merge Gate Unit Check-Ins
        val checkInsByKey = state.derbyAndCheckIn.unitCheckIns.associateBy {
            "${it.activityId}::${it.unitLabel.trim().lowercase()}"
        }.toMutableMap()
        root.optJSONArray("unitCheckIns")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uLab = o.optString("unitLabel", "").trim()
                if (uLab.isBlank()) continue
                val actId = o.optString("activityId", "")
                val key = "$actId::${uLab.lowercase()}"
                val inc = UnitEventCheckIn(
                    id = o.optString("id", nextWave4Id("ci")),
                    activityId = actId,
                    unitLabel = uLab,
                    youthCount = o.optInt("youthCount", 0),
                    adultCount = o.optInt("adultCount", 0),
                    paidVerified = o.optBoolean("paidVerified", false),
                    twoDeepVerified = o.optBoolean("twoDeepVerified", true),
                )
                val prev = checkInsByKey[key]
                val merged = if (prev == null) inc else prev.copy(
                    youthCount = max(prev.youthCount, inc.youthCount),
                    adultCount = max(prev.adultCount, inc.adultCount),
                    paidVerified = prev.paidVerified || inc.paidVerified,
                    twoDeepVerified = prev.twoDeepVerified && inc.twoDeepVerified,
                )
                if (prev != merged) {
                    checkInsByKey[key] = merged
                    accepted++
                }
            }
        }

        // 5. Merge Pinewood Derby Pit-Repair Queue (latest updatedAtEpochMs wins per Car #)
        val pitByCar = state.derbyPitQueue.associateBy { it.carNumber.trim().lowercase() }.toMutableMap()
        root.optJSONArray("derbyPitQueue")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val inc = decodeDerbyPitItemJson(o, i) ?: continue
                val key = inc.carNumber.trim().lowercase()
                val prev = pitByCar[key]
                if (prev == null || inc.updatedAtEpochMs > prev.updatedAtEpochMs) {
                    if (prev != inc) {
                        pitByCar[key] = inc
                        accepted++
                    }
                }
            }
        }

        // 6. Merge Timed Orienteering / Trail Course Runs (combines Start phone + Finish phone timestamps!)
        val trailByKey = state.orienteeringRuns.associateBy {
            "${it.activityId}::${it.unitLabel.trim().lowercase()}::${it.patrolOrTeamName.trim().lowercase()}"
        }.toMutableMap()
        root.optJSONArray("orienteeringRuns")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val inc = decodeOrienteeringRunJson(o, i) ?: continue
                val key = "${inc.activityId}::${inc.unitLabel.trim().lowercase()}::${inc.patrolOrTeamName.trim().lowercase()}"
                val prev = trailByKey[key]
                val merged = if (prev == null) {
                    inc
                } else {
                    val startMs = when {
                        prev.startEpochMs > 0L && inc.startEpochMs > 0L -> minOf(prev.startEpochMs, inc.startEpochMs)
                        prev.startEpochMs > 0L -> prev.startEpochMs
                        else -> inc.startEpochMs
                    }
                    val finishMs = max(prev.finishEpochMs, inc.finishEpochMs)
                    prev.copy(
                        startEpochMs = startMs,
                        finishEpochMs = finishMs,
                        manualRawElapsedSec = max(prev.manualRawElapsedSec, inc.manualRawElapsedSec),
                        checkpointsPunched = max(prev.checkpointsPunched, inc.checkpointsPunched),
                        missedOrHintCount = max(prev.missedOrHintCount, inc.missedOrHintCount),
                        notes = prev.notes.ifBlank { inc.notes },
                        updatedAtEpochMs = max(prev.updatedAtEpochMs, inc.updatedAtEpochMs),
                    )
                }
                if (prev != merged) {
                    trailByKey[key] = merged
                    accepted++
                }
            }
        }

        // 7. Merge Tactical Radio Dispatches
        val dispById = state.tacticalDispatches.associateBy { it.id }.toMutableMap()
        root.optJSONArray("tacticalDispatches")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                val msg = o.optString("message", "").trim()
                if (id.isBlank() || msg.isBlank()) continue
                val inc = TacticalDispatchAlert(
                    id = id,
                    kind = o.optString("kind", TacticalDispatchKind.GENERAL_HQ),
                    zoneLabel = o.optString("zoneLabel", "Field"),
                    message = msg,
                    timestampLabel = o.optString("timestampLabel", ""),
                    epochMs = o.optLong("epochMs", 0L),
                    resolved = o.optBoolean("resolved", false),
                )
                val prev = dispById[id]
                val nextDisp = if (prev == null) inc else prev.copy(resolved = prev.resolved || inc.resolved)
                if (prev != nextDisp) {
                    dispById[id] = nextDisp
                    accepted++
                }
            }
        }

        val nextPitList = pitByCar.values.sortedBy { it.carNumber.padStart(6, '0') }
        val activeInPitCount = nextPitList.count { it.status != DerbyPitStatus.PASSED_INSPECTION }
        val updatedState = state.copy(
            firstAidMeet = state.firstAidMeet.copy(
                patrolScores = mergedLocalFa,
                importedStationScores = mergedImportedFa,
            ),
            klondikeDerby = state.klondikeDerby.copy(
                patrolRuns = klondikeByKey.values.toList(),
            ),
            customCompetitions = compsById.values.toList(),
            derbyAndCheckIn = state.derbyAndCheckIn.copy(
                unitCheckIns = checkInsByKey.values.toList(),
                carsInPitRepair = activeInPitCount,
            ),
            derbyPitQueue = nextPitList,
            orienteeringRuns = trailByKey.values.sortedBy { it.waveNumber },
            tacticalDispatches = dispById.values.sortedByDescending { it.epochMs }.take(30),
        )

        val changed = updatedState != state
        val summary = if (accepted > 0) {
            "Mesh Sync from $senderName: merged $accepted new/updated field record(s) ✓"
        } else {
            "Mesh Sync from $senderName: already in sync (0 diffs)"
        }
        return MeshMergeOutcome(
            updatedState = updatedState,
            stateChanged = changed,
            acceptedRecordsCount = accepted,
            senderNodeName = senderName,
            senderRole = senderRole,
            summaryLine = summary,
        )
    }

    // =========================================================================
    // 2. CHIEF JUDGE SCORE-SPREAD AUDIT & RUBRIC TIE-BREAKER ASSISTANT
    // =========================================================================

    fun auditCompetitionScoreSpreadAndTies(
        state: ActivitiesHubState,
        scope: String = ChiefJudgeAuditScope.FIRST_AID_MEET,
        customCompId: String = "",
    ): ChiefJudgeAuditReport {
        return when (scope) {
            ChiefJudgeAuditScope.KLONDIKE_DERBY -> auditKlondikeSpreadAndTies(state)
            ChiefJudgeAuditScope.CUSTOM_COMPETITION -> auditCustomCompSpreadAndTies(state, customCompId)
            else -> auditFirstAidSpreadAndTies(state)
        }
    }

    private fun computeStdDev(values: List<Int>): Double {
        if (values.size <= 1) return 0.0
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size.toDouble()
        return sqrt(variance)
    }

    private fun classifyStationDelta(
        deltaPctPts: Double,
        entriesCount: Int,
        minPts: Int,
        maxPts: Int,
        maxPossible: Int,
    ): Triple<String, String, HorizonVerdictTone> {
        val rangePct = if (maxPossible > 0) ((maxPts - minPts) * 100.0) / maxPossible else 0.0
        return when {
            entriesCount >= 2 && deltaPctPts <= -8.0 -> Triple(
                "Harsh Outlier (${String.format(Locale.US, "%.1f", deltaPctPts)}%)",
                "Scoring ${String.format(Locale.US, "%.1f", abs(deltaPctPts))} percentage pts below meet mean — verify rubric deductions with table judge before awards.",
                HorizonVerdictTone.URGENT,
            )
            entriesCount >= 2 && deltaPctPts >= 8.0 -> Triple(
                "Lenient Outlier (+${String.format(Locale.US, "%.1f", deltaPctPts)}%)",
                "Scoring +${String.format(Locale.US, "%.1f", deltaPctPts)} percentage pts above meet mean — check for ceiling compression across patrols.",
                HorizonVerdictTone.WARN,
            )
            entriesCount >= 3 && rangePct <= 4.0 -> Triple(
                "Tight Spread (${maxPts - minPts} pt range)",
                "Very narrow ${minPts}–${maxPts} pt clustering — rely on clinical/primary tie-breaker rules if needed.",
                HorizonVerdictTone.WARN,
            )
            else -> Triple(
                "Calibrated ✓",
                "Balanced station spread within ±8% of meet average.",
                HorizonVerdictTone.GOOD,
            )
        }
    }

    private fun auditFirstAidSpreadAndTies(state: ActivitiesHubState): ChiefJudgeAuditReport {
        val allByStation = linkedMapOf<String, List<FirstAidPatrolScore>>()
        if (state.firstAidMeet.patrolScores.isNotEmpty()) {
            allByStation[state.firstAidMeet.stationName.ifBlank { "Station 1" }] = state.firstAidMeet.patrolScores
        }
        state.firstAidMeet.importedStationScores.forEach { (st, list) ->
            if (list.isNotEmpty()) {
                allByStation[st] = (allByStation[st].orEmpty() + list).distinctBy {
                    "${it.unitLabel.trim().lowercase()}::${it.patrolName.trim().lowercase()}::${it.scenarioTitle.trim().lowercase()}"
                }
            }
        }
        val flatScores = allByStation.values.flatten()
        if (flatScores.isEmpty()) {
            return ChiefJudgeAuditReport(
                scope = ChiefJudgeAuditScope.FIRST_AID_MEET,
                competitionTitle = state.firstAidMeet.liveRoom.meetTitle.ifBlank { "First Aid Meet" },
                totalTeamsEvaluated = 0,
                globalMeanPct = 0.0,
                outlierCount = 0,
                stationRows = emptyList(),
                tieBreakerCards = emptyList(),
                overallVerdictBadge = "Awaiting Station Scores",
                overallTone = HorizonVerdictTone.NEUTRAL,
            )
        }

        val globalMean = flatScores.map { it.totalScore }.average()
        val stationRows = allByStation.map { (stName, scores) ->
            val totals = scores.map { it.totalScore }
            val mean = totals.average()
            val minP = totals.minOrNull() ?: 0
            val maxP = totals.maxOrNull() ?: 0
            val sd = computeStdDev(totals)
            val delta = if (allByStation.size >= 2) mean - globalMean else 0.0
            val (badge, advice, tone) = classifyStationDelta(delta, totals.size, minP, maxP, 100)
            StationSpreadAuditRow(
                stationOrCriterionLabel = stName,
                subtitle = scores.firstOrNull()?.scenarioTitle.orEmpty(),
                maxPossiblePoints = 100,
                entriesScored = totals.size,
                meanPoints = mean,
                minPoints = minP,
                maxPoints = maxP,
                stdDevPoints = sd,
                deltaFromGlobalMeanPct = delta,
                calibrationBadge = badge,
                calibrationAdvice = advice,
                tone = tone,
            )
        }

        val standings = ActivitiesDomainLogic.computeMultiStationStandings(state.firstAidMeet)
        val perPatrolScores = flatScores.groupBy {
            "${it.unitLabel.trim().lowercase()}::${it.patrolName.trim().lowercase()}"
        }
        val tieCards = mutableListOf<TieBreakerAuditCard>()
        for (i in 0 until minOf(standings.size - 1, 5)) {
            val a = standings[i]
            val b = standings[i + 1]
            val diff = a.cumulativePoints - b.cumulativePoints
            if (diff <= 2) {
                val keyA = "${a.unitLabel.trim().lowercase()}::${a.patrolName.trim().lowercase()}"
                val keyB = "${b.unitLabel.trim().lowercase()}::${b.patrolName.trim().lowercase()}"
                val peakA = perPatrolScores[keyA].orEmpty().maxOfOrNull { it.totalScore } ?: 0
                val peakB = perPatrolScores[keyB].orEmpty().maxOfOrNull { it.totalScore } ?: 0
                val safetyA = perPatrolScores[keyA].orEmpty().sumOf { it.sceneSafety20 }
                val safetyB = perPatrolScores[keyB].orEmpty().sumOf { it.sceneSafety20 }
                val sdA = computeStdDev(perPatrolScores[keyA].orEmpty().map { it.totalScore })
                val sdB = computeStdDev(perPatrolScores[keyB].orEmpty().map { it.totalScore })

                val labelA = "${a.unitLabel} • ${a.patrolName}".trim(' ', '•')
                val labelB = "${b.unitLabel} • ${b.patrolName}".trim(' ', '•')
                val steps = buildList {
                    if (diff == 0) {
                        add("Cumulative Total Tied at ${a.cumulativePoints} pts across ${a.stationsCompleted} station(s).")
                    } else {
                        add("Photo-Finish Margin: $labelA leads $labelB by $diff pt (${a.cumulativePoints} vs ${b.cumulativePoints}).")
                    }
                    add("Rule 1 — Clinical & EMS Execution (Primary 40 + EMS 20): $labelA = ${a.tieBreakerClinicalPoints} pts vs $labelB = ${b.tieBreakerClinicalPoints} pts.")
                    add("Rule 2 — Scene Safety & Triage Total (20-pt pillar): $labelA = $safetyA pts vs $labelB = $safetyB pts.")
                    add("Rule 3 — Peak Single-Station Score & Consistency: $labelA peak $peakA (σ=${String.format(Locale.US, "%.1f", sdA)}) vs $labelB peak $peakB (σ=${String.format(Locale.US, "%.1f", sdB)}).")
                }
                val winner = when {
                    a.cumulativePoints != b.cumulativePoints -> if (a.cumulativePoints > b.cumulativePoints) labelA else labelB
                    a.tieBreakerClinicalPoints != b.tieBreakerClinicalPoints -> if (a.tieBreakerClinicalPoints > b.tieBreakerClinicalPoints) labelA else labelB
                    safetyA != safetyB -> if (safetyA > safetyB) labelA else labelB
                    peakA != peakB -> if (peakA > peakB) labelA else labelB
                    else -> if (sdA <= sdB) "$labelA (Consistency)" else "$labelB (Consistency)"
                }
                tieCards += TieBreakerAuditCard(
                    rankSlotLabel = if (diff == 0) "Exact Tie (#${i + 1} / #${i + 2})" else "Photo-Finish (#${i + 1} vs #${i + 2})",
                    contenderA = labelA,
                    contenderB = labelB,
                    primaryPointsA = a.cumulativePoints,
                    primaryPointsB = b.cumulativePoints,
                    isExactTie = diff == 0,
                    resolvedWinnerLabel = winner,
                    explanationSteps = steps,
                )
            }
        }

        val outliers = stationRows.count { it.tone == HorizonVerdictTone.URGENT || it.calibrationBadge.contains("Outlier") }
        val overallTone = when {
            outliers > 0 -> HorizonVerdictTone.WARN
            tieCards.any { it.isExactTie } -> HorizonVerdictTone.WARN
            else -> HorizonVerdictTone.GOOD
        }
        val overallBadge = when {
            outliers > 0 -> "$outliers Station Outlier(s) Flagged"
            tieCards.any { it.isExactTie } -> "Calibrated • ${tieCards.count { it.isExactTie }} Exact Tie Resolved"
            else -> "All Stations Calibrated ✓"
        }
        return ChiefJudgeAuditReport(
            scope = ChiefJudgeAuditScope.FIRST_AID_MEET,
            competitionTitle = state.firstAidMeet.liveRoom.meetTitle.ifBlank { "Frontier First Aid Meet" },
            totalTeamsEvaluated = standings.size,
            globalMeanPct = globalMean,
            outlierCount = outliers,
            stationRows = stationRows,
            tieBreakerCards = tieCards,
            overallVerdictBadge = overallBadge,
            overallTone = overallTone,
        )
    }

    private fun auditKlondikeSpreadAndTies(state: ActivitiesHubState): ChiefJudgeAuditReport {
        val runs = state.klondikeDerby.patrolRuns
        if (runs.isEmpty()) {
            return ChiefJudgeAuditReport(
                scope = ChiefJudgeAuditScope.KLONDIKE_DERBY,
                competitionTitle = state.klondikeDerby.meetTitle,
                totalTeamsEvaluated = 0,
                globalMeanPct = 0.0,
                outlierCount = 0,
                stationRows = emptyList(),
                tieBreakerCards = emptyList(),
                overallVerdictBadge = "Awaiting Klondike Town Scores",
                overallTone = HorizonVerdictTone.NEUTRAL,
            )
        }
        val allTownNames = (state.klondikeDerby.towns + runs.flatMap { it.townSkillPoints.keys }).distinct()
        val allTownPercentages = allTownNames.flatMap { town ->
            runs.mapNotNull { r -> r.townSkillPoints[town]?.let { (it * 100.0) / 20.0 } }
        }
        val globalMeanPct = if (allTownPercentages.isNotEmpty()) allTownPercentages.average() else 0.0

        val rows = allTownNames.mapNotNull { town ->
            val ptsList = runs.mapNotNull { it.townSkillPoints[town] }
            if (ptsList.isEmpty()) return@mapNotNull null
            val meanPts = ptsList.average()
            val meanPct = (meanPts * 100.0) / 20.0
            val minP = ptsList.minOrNull() ?: 0
            val maxP = ptsList.maxOrNull() ?: 0
            val deltaPct = if (allTownNames.size >= 2) meanPct - globalMeanPct else 0.0
            val (badge, advice, tone) = classifyStationDelta(deltaPct, ptsList.size, minP, maxP, 20)
            StationSpreadAuditRow(
                stationOrCriterionLabel = town,
                subtitle = "20-pt Town Challenge",
                maxPossiblePoints = 20,
                entriesScored = ptsList.size,
                meanPoints = meanPts,
                minPoints = minP,
                maxPoints = maxP,
                stdDevPoints = computeStdDev(ptsList),
                deltaFromGlobalMeanPct = deltaPct,
                calibrationBadge = badge,
                calibrationAdvice = advice,
                tone = tone,
            )
        }

        val standings = V700CommandSuite.computeKlondikeStandings(runs)
        val tieCards = mutableListOf<TieBreakerAuditCard>()
        for (i in 0 until minOf(standings.size - 1, 5)) {
            val a = standings[i]
            val b = standings[i + 1]
            val diff = a.totalPoints - b.totalPoints
            if (diff <= 2) {
                val labelA = "${a.unitLabel} • ${a.patrolName}".trim(' ', '•')
                val labelB = "${b.unitLabel} • ${b.patrolName}".trim(' ', '•')
                val secA = if (a.sledRaceElapsedSec > 0) V700CommandSuite.formatElapsedMmSs(a.sledRaceElapsedSec) else "Untimed"
                val secB = if (b.sledRaceElapsedSec > 0) V700CommandSuite.formatElapsedMmSs(b.sledRaceElapsedSec) else "Untimed"
                val steps = listOf(
                    if (diff == 0) "Total Klondike Points Tied at ${a.totalPoints} pts." else "Photo-Finish Margin: $diff pt (${a.totalPoints} vs ${b.totalPoints}).",
                    "Rule 1 — Town Skill Points Total: $labelA = ${a.townPoints} pts vs $labelB = ${b.townPoints} pts.",
                    "Rule 2 — Timed Sled Sprint: $labelA = $secA vs $labelB = $secB.",
                    "Rule 3 — 14-Point Sled Inspection & Gold Nuggets: $labelA = ${a.sledPoints}+${a.nuggetsBonus} vs $labelB = ${b.sledPoints}+${b.nuggetsBonus}.",
                )
                tieCards += TieBreakerAuditCard(
                    rankSlotLabel = if (diff == 0) "Exact Tie (#${i + 1} / #${i + 2})" else "Photo-Finish (#${i + 1} vs #${i + 2})",
                    contenderA = labelA,
                    contenderB = labelB,
                    primaryPointsA = a.totalPoints,
                    primaryPointsB = b.totalPoints,
                    isExactTie = diff == 0,
                    resolvedWinnerLabel = labelA,
                    explanationSteps = steps,
                )
            }
        }
        val outliers = rows.count { it.calibrationBadge.contains("Outlier") }
        return ChiefJudgeAuditReport(
            scope = ChiefJudgeAuditScope.KLONDIKE_DERBY,
            competitionTitle = state.klondikeDerby.meetTitle,
            totalTeamsEvaluated = standings.size,
            globalMeanPct = globalMeanPct,
            outlierCount = outliers,
            stationRows = rows,
            tieBreakerCards = tieCards,
            overallVerdictBadge = if (outliers > 0) "$outliers Town Outlier(s) Flagged" else "All Klondike Towns Calibrated ✓",
            overallTone = if (outliers > 0 || tieCards.any { it.isExactTie }) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
        )
    }

    private fun auditCustomCompSpreadAndTies(
        state: ActivitiesHubState,
        customCompId: String,
    ): ChiefJudgeAuditReport {
        val comp = state.customCompetitions.firstOrNull { it.id == customCompId }
            ?: state.customCompetitions.firstOrNull()
            ?: return ChiefJudgeAuditReport(
                scope = ChiefJudgeAuditScope.CUSTOM_COMPETITION,
                competitionTitle = "Custom Competition",
                totalTeamsEvaluated = 0,
                globalMeanPct = 0.0,
                outlierCount = 0,
                stationRows = emptyList(),
                tieBreakerCards = emptyList(),
                overallVerdictBadge = "No Custom Scorecard Created Yet",
                overallTone = HorizonVerdictTone.NEUTRAL,
            )
        if (comp.entries.isEmpty()) {
            return ChiefJudgeAuditReport(
                scope = ChiefJudgeAuditScope.CUSTOM_COMPETITION,
                competitionTitle = comp.title,
                totalTeamsEvaluated = 0,
                globalMeanPct = 0.0,
                outlierCount = 0,
                stationRows = emptyList(),
                tieBreakerCards = emptyList(),
                overallVerdictBadge = "Awaiting Entries",
                overallTone = HorizonVerdictTone.NEUTRAL,
            )
        }
        val critPctAll = comp.criteria.flatMap { c ->
            val maxP = c.maxPoints.coerceAtLeast(1)
            comp.entries.map { e -> ((e.scoresByCriterionId[c.id] ?: 0) * 100.0) / maxP }
        }
        val globalMeanPct = if (critPctAll.isNotEmpty()) critPctAll.average() else 0.0
        val rows = comp.criteria.map { c ->
            val maxP = c.maxPoints.coerceAtLeast(1)
            val pts = comp.entries.map { (it.scoresByCriterionId[c.id] ?: 0).coerceIn(0, maxP) }
            val meanPts = pts.average()
            val meanPct = (meanPts * 100.0) / maxP
            val minP = pts.minOrNull() ?: 0
            val maxVal = pts.maxOrNull() ?: 0
            val deltaPct = if (comp.criteria.size >= 2) meanPct - globalMeanPct else 0.0
            val (badge, advice, tone) = classifyStationDelta(deltaPct, pts.size, minP, maxVal, maxP)
            StationSpreadAuditRow(
                stationOrCriterionLabel = c.label,
                subtitle = "Max $maxP pts",
                maxPossiblePoints = maxP,
                entriesScored = pts.size,
                meanPoints = meanPts,
                minPoints = minP,
                maxPoints = maxVal,
                stdDevPoints = computeStdDev(pts),
                deltaFromGlobalMeanPct = deltaPct,
                calibrationBadge = badge,
                calibrationAdvice = advice,
                tone = tone,
            )
        }
        val standings = V800CommandSuite.computeCustomCompetitionStandings(comp)
        val entryById = comp.entries.associateBy { it.id }
        val firstCrit = comp.criteria.firstOrNull()
        val secondCrit = comp.criteria.getOrNull(1)
        val tieCards = mutableListOf<TieBreakerAuditCard>()
        for (i in 0 until minOf(standings.size - 1, 5)) {
            val a = standings[i]
            val b = standings[i + 1]
            val diff = a.totalPoints - b.totalPoints
            if (diff <= 2) {
                val ea = entryById[a.entryId]
                val eb = entryById[b.entryId]
                val c1A = firstCrit?.let { ea?.scoresByCriterionId?.get(it.id) ?: 0 } ?: 0
                val c1B = firstCrit?.let { eb?.scoresByCriterionId?.get(it.id) ?: 0 } ?: 0
                val c2A = secondCrit?.let { ea?.scoresByCriterionId?.get(it.id) ?: 0 } ?: 0
                val c2B = secondCrit?.let { eb?.scoresByCriterionId?.get(it.id) ?: 0 } ?: 0
                val labelA = "${a.unitLabel} • ${a.teamOrDenName}".trim(' ', '•')
                val labelB = "${b.unitLabel} • ${b.teamOrDenName}".trim(' ', '•')
                val winner = when {
                    a.totalPoints != b.totalPoints -> labelA
                    c1A != c1B -> if (c1A > c1B) labelA else labelB
                    c2A != c2B -> if (c2A > c2B) labelA else labelB
                    else -> labelA
                }
                val steps = buildList {
                    add(if (diff == 0) "Total Rubric Tied at ${a.totalPoints}/${comp.maxPossiblePoints} pts." else "Photo-Finish Margin: $diff pt (${a.totalPoints} vs ${b.totalPoints}).")
                    if (firstCrit != null) {
                        add("Rule 1 — Primary Pillar (${firstCrit.label}): $labelA = $c1A/${firstCrit.maxPoints} vs $labelB = $c1B/${firstCrit.maxPoints}.")
                    }
                    if (secondCrit != null) {
                        add("Rule 2 — Secondary Pillar (${secondCrit.label}): $labelA = $c2A/${secondCrit.maxPoints} vs $labelB = $c2B/${secondCrit.maxPoints}.")
                    }
                }
                tieCards += TieBreakerAuditCard(
                    rankSlotLabel = if (diff == 0) "Exact Tie (#${i + 1} / #${i + 2})" else "Photo-Finish (#${i + 1} vs #${i + 2})",
                    contenderA = labelA,
                    contenderB = labelB,
                    primaryPointsA = a.totalPoints,
                    primaryPointsB = b.totalPoints,
                    isExactTie = diff == 0,
                    resolvedWinnerLabel = winner,
                    explanationSteps = steps,
                )
            }
        }
        val outliers = rows.count { it.calibrationBadge.contains("Outlier") }
        return ChiefJudgeAuditReport(
            scope = ChiefJudgeAuditScope.CUSTOM_COMPETITION,
            competitionTitle = comp.title,
            totalTeamsEvaluated = standings.size,
            globalMeanPct = globalMeanPct,
            outlierCount = outliers,
            stationRows = rows,
            tieBreakerCards = tieCards,
            overallVerdictBadge = if (outliers > 0) "$outliers Criterion Outlier(s)" else "Rubric Calibrated ✓",
            overallTone = if (outliers > 0 || tieCards.any { it.isExactTie }) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
        )
    }

    fun buildChiefJudgeAuditBriefText(report: ChiefJudgeAuditReport): String = buildString {
        append("FRONTIER DISTRICT • CHIEF JUDGE SCORE-SPREAD & TIE-BREAKER AUDIT\n")
        append("Competition: ${report.competitionTitle}\n")
        append("Teams Evaluated: ${report.totalTeamsEvaluated} • Global Mean: ${String.format(Locale.US, "%.1f", report.globalMeanPct)}% • Verdict: ${report.overallVerdictBadge}\n\n")
        append("STATION / PILLAR CALIBRATION:\n")
        report.stationRows.forEach { r ->
            append("• ${r.stationOrCriterionLabel}: avg ${String.format(Locale.US, "%.1f", r.meanPoints)}/${r.maxPossiblePoints} (range ${r.minPoints}–${r.maxPoints}, n=${r.entriesScored}) -> ${r.calibrationBadge}\n")
        }
        if (report.tieBreakerCards.isNotEmpty()) {
            append("\nTIE-BREAKER & PHOTO-FINISH AUDIT:\n")
            report.tieBreakerCards.forEach { tc ->
                append("• ${tc.rankSlotLabel}: ${tc.contenderA} (${tc.primaryPointsA}) vs ${tc.contenderB} (${tc.primaryPointsB}) -> Winner: ${tc.resolvedWinnerLabel}\n")
                tc.explanationSteps.forEach { s -> append("   - $s\n") }
            }
        }
    }

    // =========================================================================
    // 3. PINEWOOD DERBY PIT-REPAIR QUEUE & RE-INSPECTION BOARD (CAR # ONLY)
    // =========================================================================

    fun upsertDerbyPitRepairItem(
        state: ActivitiesHubState,
        item: DerbyPitRepairItem,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ActivitiesHubState {
        val stamp = item.updatedAtLabel.ifBlank {
            LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        }
        val normalized = item.copy(
            carNumber = item.carNumber.trim(),
            updatedAtLabel = stamp,
            updatedAtEpochMs = if (item.updatedAtEpochMs > 0L) item.updatedAtEpochMs else nowEpochMs,
        )
        val existingIdx = state.derbyPitQueue.indexOfFirst {
            it.id == normalized.id || it.carNumber.equals(normalized.carNumber, ignoreCase = true)
        }
        val nextQueue = if (existingIdx >= 0) {
            state.derbyPitQueue.toMutableList().apply { set(existingIdx, normalized) }
        } else {
            state.derbyPitQueue + normalized
        }

        // Sync DerbyAndCheckInState counters & DerbyCarEntry pass status when a car passes re-inspection!
        val activePitCount = nextQueue.count { it.status != DerbyPitStatus.PASSED_INSPECTION }
        val updatedCars = if (normalized.status == DerbyPitStatus.PASSED_INSPECTION) {
            val foundCar = state.derbyAndCheckIn.derbyCars.any {
                it.carNumber.equals(normalized.carNumber, ignoreCase = true)
            }
            if (foundCar) {
                state.derbyAndCheckIn.derbyCars.map { c ->
                    if (c.carNumber.equals(normalized.carNumber, ignoreCase = true)) {
                        c.copy(
                            passedInspection = true,
                            weightOz = normalized.measuredWeightOz.coerceAtMost(5.00),
                        )
                    } else c
                }
            } else if (normalized.unitLabel.isNotBlank()) {
                state.derbyAndCheckIn.derbyCars + DerbyCarEntry(
                    id = "car-${normalized.carNumber.lowercase()}",
                    carNumber = normalized.carNumber,
                    unitLabel = normalized.unitLabel,
                    rankLabel = normalized.rankLabel.ifBlank { "Cub" },
                    weightOz = normalized.measuredWeightOz.coerceAtMost(5.00),
                    passedInspection = true,
                )
            } else {
                state.derbyAndCheckIn.derbyCars
            }
        } else {
            state.derbyAndCheckIn.derbyCars
        }
        val passedCarsTotal = max(
            state.derbyAndCheckIn.carsPassedInspection,
            updatedCars.count { it.passedInspection },
        )
        return state.copy(
            derbyPitQueue = nextQueue,
            derbyAndCheckIn = state.derbyAndCheckIn.copy(
                derbyCars = updatedCars,
                carsInPitRepair = activePitCount,
                carsPassedInspection = passedCarsTotal,
            ),
        )
    }

    // =========================================================================
    // 4. TIMED ORIENTEERING / TRAIL COURSE STAGGERED-START STOPWATCH ENGINE
    // =========================================================================

    fun computeOrienteeringStandings(
        runs: List<OrienteeringTrailRun>,
        config: OrienteeringCourseConfig,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<OrienteeringStandingEntry> {
        val rawEntries = runs.map { r ->
            val st = r.status
            val rawSec = r.computeRawElapsedSec(nowEpochMs)
            val bonusSec = r.checkpointsPunched.coerceAtLeast(0) * config.bonusSecPerCheckpoint.coerceAtLeast(0)
            val penSec = r.missedOrHintCount.coerceAtLeast(0) * config.penaltySecPerMiss.coerceAtLeast(0)
            val netSec = if (st == OrienteeringRunStatus.FINISHED) {
                (rawSec - bonusSec + penSec).coerceAtLeast(1)
            } else {
                rawSec
            }
            OrienteeringStandingEntry(
                rank = 0,
                run = r,
                status = st,
                rawElapsedSec = rawSec,
                bonusCreditSec = bonusSec,
                penaltyAddedSec = penSec,
                netAdjustedSec = netSec,
            )
        }
        val finishedSorted = rawEntries
            .filter { it.status == OrienteeringRunStatus.FINISHED }
            .sortedWith(
                compareBy<OrienteeringStandingEntry> { it.netAdjustedSec }
                    .thenByDescending { it.run.checkpointsPunched }
                    .thenBy { it.rawElapsedSec }
            )
            .mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }

        val activeOrStaged = rawEntries
            .filter { it.status != OrienteeringRunStatus.FINISHED }
            .sortedWith(
                compareBy<OrienteeringStandingEntry> {
                    if (it.status == OrienteeringRunStatus.ON_TRAIL) 0 else 1
                }.thenBy { it.run.waveNumber }
            )
        return finishedSorted + activeOrStaged
    }

    fun formatDurationMmSs(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    // =========================================================================
    // 5. EVENT CONSUMABLES BURN-RATE LOG -> 1-TAP PROCUREMENT AUTO-RESTOCK
    // =========================================================================

    fun pushBurnRateRestockToProcurement(
        state: ActivitiesHubState,
        activityId: String = "",
        safetyBufferPct: Int = 10,
    ): Pair<ActivitiesHubState, Int> {
        val scoped = state.supplyBurnLog.filter {
            (activityId.isBlank() || it.activityId.isBlank() || it.activityId == activityId) &&
                it.qtyBurned > 0
        }
        if (scoped.isEmpty()) return state to 0

        val nextProc = state.procurementItems.toMutableList()
        var pushedCount = 0
        scoped.forEach { burn ->
            val restockNeeded = ceil(burn.qtyBurned * (1.0 + safetyBufferPct.coerceIn(0, 100) / 100.0)).toInt()
            val totalTarget = burn.qtyRemaining.coerceAtLeast(0) + restockNeeded
            val actCat = SupplyBurnCategory.procurementCategoryLabel(burn.category)
            val specNote = "Auto-restock from burn log: used ${burn.qtyBurned}/${burn.qtyPacked} ${burn.unitOfMeasure} (+$safetyBufferPct% buffer)"

            val idx = nextProc.indexOfFirst {
                it.title.equals(burn.itemName, ignoreCase = true) &&
                    it.activityCategory.equals(actCat, ignoreCase = true)
            }
            if (idx >= 0) {
                val cur = nextProc[idx]
                nextProc[idx] = cur.copy(
                    neededQuantity = totalTarget,
                    onHandCarryover = burn.qtyRemaining.coerceAtLeast(0),
                    unitCost = if (burn.unitCost > 0.0) burn.unitCost else cur.unitCost,
                    specNotes = specNote,
                )
            } else {
                nextProc += ProcurementItem(
                    id = nextWave4Id("proc-burn"),
                    title = burn.itemName,
                    activityCategory = actCat,
                    specNotes = specNote,
                    neededQuantity = totalTarget,
                    onHandCarryover = burn.qtyRemaining.coerceAtLeast(0),
                    unitCost = burn.unitCost,
                    artworkCutoffDays = 30,
                    status = ProcurementStatus.SPEC_DRAFT,
                )
            }
            pushedCount++
        }
        return state.copy(procurementItems = nextProc) to pushedCount
    }

    // =========================================================================
    // 6. BATCH PRINTABLE WEATHERPROOF STATION PLACARD & QR DOOR-SIGN PDF PACK
    // =========================================================================

    fun buildStationPlacardSpecs(
        state: ActivitiesHubState,
        focusedActivity: DistrictActivity?,
        mode: String = "AUTO", // AUTO, FIRST_AID, KLONDIKE, ROTATIONS, CUSTOM_COMP
        webBaseUrl: String = "https://frontier-activities-hub-160011858577.us-east1.run.app",
    ): List<StationPlacardSpec> {
        val eventTitle = focusedActivity?.title?.ifBlank { null }
            ?: "Frontier District Field Event (${state.selectedCycleYear})"
        val dateVenue = listOfNotNull(
            focusedActivity?.targetDate?.takeIf { it.isNotBlank() },
            focusedActivity?.venue?.takeIf { it.isNotBlank() } ?: "Hawk Mountain Council • Frontier District",
        ).joinToString(" • ")

        val cleanBase = webBaseUrl.trim().trimEnd('/')
        val liveBoardUrl = if (state.publicEventBoard.boardCode.isNotBlank()) {
            "$cleanBase/?eventBoard=${state.publicEventBoard.boardCode}"
        } else {
            cleanBase
        }
        val judgeRoomUrl = if (state.firstAidMeet.liveRoom.roomCode.isNotBlank()) {
            "$cleanBase/?judgeRoom=${state.firstAidMeet.liveRoom.roomCode}"
        } else {
            liveBoardUrl
        }

        val resolvedMode = when {
            mode != "AUTO" -> mode
            focusedActivity?.categoryKey?.contains("FIRST_AID", ignoreCase = true) == true -> "FIRST_AID"
            focusedActivity?.categoryKey?.contains("KLONDIKE", ignoreCase = true) == true -> "KLONDIKE"
            else -> "ROTATIONS"
        }

        return when (resolvedMode) {
            "FIRST_AID" -> state.firstAidMeet.scenarios.mapIndexed { idx, scen ->
                StationPlacardSpec(
                    stationNumber = idx + 1,
                    stationTitle = scen,
                    eventTitle = eventTitle,
                    eventDateAndVenue = dateVenue,
                    radioChannelLabel = "FRS/GMRS Ch 4 • Station Judges  |  Ch 3 • Emergency Medical",
                    rubricSummaryLines = listOf(
                        "100-Point Patrol Rubric • Problem Clock: ${state.firstAidMeet.problemDurationSec / 60} Minutes",
                        "• Scene Safety, BSI & Triage Survey — 20 pts",
                        "• Primary First Aid Clinical Treatment — 40 pts",
                        "• Patrol Leadership, Calmness & Teamwork — 20 pts",
                        "• 911 / EMS Handoff & Transport Readiness — 20 pts",
                    ),
                    qrTargetUrl = judgeRoomUrl,
                    qrCaption = if (state.firstAidMeet.liveRoom.roomCode.isNotBlank()) {
                        "Scan for Live Judge Portal • Room ${state.firstAidMeet.liveRoom.roomCode}"
                    } else {
                        "Scan for Frontier Live Event Board & Standings"
                    },
                )
            }

            "KLONDIKE" -> state.klondikeDerby.towns.mapIndexed { idx, town ->
                StationPlacardSpec(
                    stationNumber = idx + 1,
                    stationTitle = town,
                    eventTitle = state.klondikeDerby.meetTitle.ifBlank { eventTitle },
                    eventDateAndVenue = dateVenue,
                    radioChannelLabel = "FRS/GMRS Ch 4 • Town Mayors  |  Ch 3 • Medical / Warming Tent",
                    rubricSummaryLines = listOf(
                        "20-Point Klondike Town Challenge + Gold Nugget Spirit Bonus",
                        "• Patrol Leader Check-In & Sled Readiness Verification",
                        "• Scoutcraft Skill Execution & Patrol Participation (0–20 pts)",
                        "• Scout Spirit, Patrol Method & Gold Nuggets Awarded",
                        "• Cold-Weather Buddy Check before departing to next Town",
                    ),
                    qrTargetUrl = liveBoardUrl,
                    qrCaption = if (state.publicEventBoard.boardCode.isNotBlank()) {
                        "Scan for Live Klondike Map & Standings • ${state.publicEventBoard.boardCode}"
                    } else {
                        "Scan for Frontier Klondike Web HQ"
                    },
                )
            }

            "CUSTOM_COMP" -> {
                val comp = state.customCompetitions.firstOrNull {
                    focusedActivity == null || it.linkedActivityId.isBlank() || it.linkedActivityId == focusedActivity.id
                } ?: state.customCompetitions.firstOrNull()
                if (comp != null) {
                    listOf(
                        StationPlacardSpec(
                            stationNumber = 1,
                            stationTitle = comp.title,
                            eventTitle = eventTitle,
                            eventDateAndVenue = dateVenue,
                            radioChannelLabel = "FRS/GMRS Ch 1 • Event HQ  |  Ch 4 • Judges",
                            rubricSummaryLines = listOf("Max Score: ${comp.maxPossiblePoints} Points") +
                                comp.criteria.map { c -> "• ${c.label} — up to ${c.maxPoints} pts" },
                            qrTargetUrl = liveBoardUrl,
                            qrCaption = "Scan for Live Event Standings & Schedule",
                        )
                    )
                } else emptyList()
            }

            else -> {
                val periods = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
                state.rotationConfig.stationNames.mapIndexed { idx, stName ->
                    val periodLines = periods.take(4).map { slot ->
                        val visiting = slot.assignments.entries.firstOrNull { it.value == stName }?.key ?: "Open"
                        "• Period ${slot.periodNumber} (${slot.startClock}–${slot.endClock}): $visiting"
                    }
                    StationPlacardSpec(
                        stationNumber = idx + 1,
                        stationTitle = stName,
                        eventTitle = eventTitle,
                        eventDateAndVenue = dateVenue,
                        radioChannelLabel = "FRS/GMRS Ch 1 • HQ Bell  |  Ch 3 • Safety / First Aid",
                        rubricSummaryLines = listOf(
                            "${state.rotationConfig.blockMinutes}m Activity Block + ${state.rotationConfig.passingMinutes}m Passing Bell",
                        ) + periodLines,
                        qrTargetUrl = liveBoardUrl,
                        qrCaption = if (state.publicEventBoard.boardCode.isNotBlank()) {
                            "Scan for Live Bell Schedule & Map • ${state.publicEventBoard.boardCode}"
                        } else {
                            "Scan for Frontier Live Event Board"
                        },
                    )
                }
            }
        }
    }

    suspend fun generateWeatherproofStationPlacardsPdf(
        context: Context,
        placards: List<StationPlacardSpec>,
    ): File = withContext(Dispatchers.IO) {
        val safePlacards = placards.ifEmpty {
            listOf(
                StationPlacardSpec(
                    stationNumber = 1,
                    stationTitle = "Station 1 • HQ Check-In",
                    eventTitle = "Frontier District Event",
                    eventDateAndVenue = "Hawk Mountain Council • (610) 926-3406",
                    radioChannelLabel = "Ch 1 HQ • Ch 3 Medical",
                    rubricSummaryLines = listOf("Two-Deep Leadership & SAFE Pre-Flight Verified"),
                    qrTargetUrl = "https://frontier-activities-hub-160011858577.us-east1.run.app",
                    qrCaption = "Scan for Frontier Activities Hub",
                )
            )
        }

        val doc = PdfDocument()
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 58, 45)
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 58, 45)
            style = Paint.Style.FILL
        }
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.FILL
        }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(243, 247, 245)
            style = Paint.Style.FILL
        }
        val qrDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 23, 28)
            style = Paint.Style.FILL
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 14f
        }
        val giantNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 34f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 32, 26)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 26f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 75, 68)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 13f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 38, 32)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 14f
        }

        safePlacards.forEachIndexed { idx, spec ->
            val pageInfo = PdfDocument.PageInfo.Builder(612, 792, idx + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            // Outer weatherproof placard frame
            c.drawRoundRect(RectF(24f, 24f, 588f, 768f), 16f, 16f, borderPaint)

            // Forest header banner
            c.drawRoundRect(RectF(36f, 36f, 576f, 118f), 12f, 12f, headerFill)
            c.drawText("FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL • STATION PLACARD", 52f, 64f, whiteBold)
            whiteBold.textSize = 18f
            c.drawText(spec.eventTitle.take(48), 52f, 92f, whiteBold)
            whiteBold.textSize = 12f
            c.drawText(spec.eventDateAndVenue.take(72), 52f, 110f, whiteBold)
            whiteBold.textSize = 14f

            // Giant Station Number Pill + Station Title
            c.drawRoundRect(RectF(42f, 136f, 210f, 204f), 14f, 14f, badgeFill)
            c.drawText("STATION ${spec.stationNumber}", 56f, 182f, giantNumPaint)

            val cleanTitle = spec.stationTitle.replace(Regex("^Station\\s*\\d+:\\s*", RegexOption.IGNORE_CASE), "")
            val titleLines = wrapPlacardLine(cleanTitle, 26)
            var ty = 166f
            titleLines.take(2).forEach { ln ->
                c.drawText(ln, 226f, ty, titlePaint)
                ty += 30f
            }

            // Radio & Emergency Strip
            c.drawRoundRect(RectF(42f, 220f, 570f, 262f), 10f, 10f, boxFill)
            c.drawText("📻 ${spec.radioChannelLabel.take(70)}", 56f, 246f, subPaint)

            // Rubric / Schedule Box
            c.drawRoundRect(RectF(42f, 278f, 570f, 470f), 12f, 12f, boxFill)
            subPaint.textSize = 15f
            c.drawText("ACTIVE STATION RUBRIC / SCHEDULE & SAFETY CHECKPOINTS", 58f, 304f, subPaint)
            subPaint.textSize = 13f
            var ry = 332f
            spec.rubricSummaryLines.take(6).forEach { line ->
                wrapPlacardLine(line, 66).take(2).forEach { wln ->
                    if (ry <= 456f) {
                        c.drawText(wln, 58f, ry, bodyPaint)
                        ry += 21f
                    }
                }
            }

            // Vector QR Code Box (crisp vector rectangles from QrCodeGenerator.encodeMatrix)
            val matrix = QrCodeGenerator.encodeMatrix(spec.qrTargetUrl)
            val qrBoxSize = 186f
            val qrLeft = 64f
            val qrTop = 496f
            val quiet = 2
            val grid = (matrix.size + quiet * 2).coerceAtLeast(1)
            val cell = qrBoxSize / grid.toFloat()
            c.drawRoundRect(RectF(qrLeft - 8f, qrTop - 8f, qrLeft + qrBoxSize + 8f, qrTop + qrBoxSize + 8f), 10f, 10f, borderPaint)
            for (r in matrix.indices) {
                for (col in matrix[r].indices) {
                    if (matrix[r][col]) {
                        val lx = qrLeft + (col + quiet) * cell
                        val ly = qrTop + (r + quiet) * cell
                        c.drawRect(lx, ly, lx + cell + 0.35f, ly + cell + 0.35f, qrDark)
                    }
                }
            }

            // Right-side QR instructions & Emergency Contacts
            val rx = 276f
            titlePaint.textSize = 18f
            c.drawText("SCAN FOR LIVE SCORING & SCHEDULE", rx, 524f, titlePaint)
            titlePaint.textSize = 26f
            wrapPlacardLine(spec.qrCaption, 38).take(2).forEachIndexed { lineIdx, s ->
                c.drawText(s, rx, 552f + lineIdx * 20f, subPaint)
            }
            bodyPaint.textSize = 12f
            c.drawText(spec.qrTargetUrl.take(46), rx, 598f, bodyPaint)
            c.drawText("• Emergency / Injury: Call 911 + Radio Ch 3 Medical", rx, 632f, bodyPaint)
            c.drawText("• Beaver Service Center: (610) 926-3406", rx, 652f, bodyPaint)
            c.drawText("• DE Abby Wertman ext. 1233 • Program ext. 1225", rx, 672f, bodyPaint)
            c.drawText("• Strictly Zero Youth PII on public/station boards", rx, 692f, bodyPaint)
            bodyPaint.textSize = 14f

            // Footer
            c.drawText(
                "Page ${idx + 1} of ${safePlacards.size} • Frontier Activities Hub v12.0.0 • Weatherproof Clipboard / Door Placard",
                52f,
                748f,
                subPaint,
            )
            doc.finishPage(page)
        }

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "Frontier_Station_Placards_QR_Pack_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        outFile
    }

    private fun wrapPlacardLine(text: String, maxChars: Int): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        if (words.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            if (current.isEmpty()) {
                current.append(w)
            } else if (current.length + 1 + w.length <= maxChars) {
                current.append(' ').append(w)
            } else {
                lines += current.toString()
                current = StringBuilder(w)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }
}
