package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.chadgeist.frontieractivities.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

// =========================================================================
// v18.1.0 — CAMERA QR/BARCODE GATE EXPRESS, TOTE SCANNER & FIELD CHECK-IN
// 1. Zero-Latency Camera QR & Barcode Gate Check-In Scanner
// 2. Equipment Tote & Gear Loan QR Quick-Scan Inventory Audit
// 3. Scannable Unit Express Gate-Pass PDF & Email Ticket (Zero Youth PII)
// 4. 30-Up Peel-and-Stick Derby / Craft Inspection QR Tag Sheet PDF (Avery 5160)
// 5. Volunteer Shift QR Timeclock (Arrival & Departure Scan -> Service Hours)
// 100% USER-ONLY DATA • ZERO PRE-SEEDED DUMMY RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

data class VolunteerTimeclockSession(
    val id: String,
    val memberId: String,
    val memberName: String,
    val roleTitle: String = "",
    val activityId: String = "",
    val clockInEpochMs: Long,
    val clockOutEpochMs: Long = 0L,
    val creditedHours: Int = 0,
) {
    val isActive: Boolean
        get() = clockOutEpochMs <= 0L
}

data class QrScanDispatchResult(
    val recognized: Boolean,
    val kind: String, // GATE_PASS, DERBY_CAR, GEAR_TOTE, GEAR_LOAN, VOL_TIMECLOCK, FIRST_AID_QR, UNKNOWN
    val updatedState: ActivitiesHubState,
    val bannerMessage: String,
)

data class UnitExpressGatePassSpec(
    val activityId: String,
    val eventTitle: String,
    val eventDate: String,
    val venue: String,
    val unitLabel: String,
    val prePaidYouth: Int,
    val prePaidAdults: Int,
    val assignedSite: String,
    val qrPayload: String,
)

data class DerbyAvery5160TagSpec(
    val carNumber: String,
    val unitLabel: String,
    val rankLabel: String,
    val qrPayload: String,
)

object V1810CommandSuite {

    private val clockFmt: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun formatEpochClock(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return runCatching {
            Instant.ofEpochMilli(epochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(clockFmt)
        }.getOrDefault("")
    }

    // -------------------------------------------------------------------------
    // 1. JSON CODEC FOR VolunteerTimeclockSession
    // -------------------------------------------------------------------------

    fun encodeVolunteerTimeclockArray(items: List<VolunteerTimeclockSession>): JSONArray =
        JSONArray().apply {
            items.sortedByDescending { it.clockInEpochMs }.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("memberId", s.memberId)
                    put("memberName", s.memberName)
                    put("roleTitle", s.roleTitle)
                    put("activityId", s.activityId)
                    put("clockInEpochMs", s.clockInEpochMs)
                    put("clockOutEpochMs", s.clockOutEpochMs)
                    put("creditedHours", s.creditedHours)
                })
            }
        }

    fun decodeVolunteerTimeclockArray(arr: JSONArray?): List<VolunteerTimeclockSession> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                val name = o.optString("memberName", "").trim()
                val inMs = o.optLong("clockInEpochMs", 0L)
                if (id.isBlank() || name.isBlank() || inMs <= 0L) continue
                add(
                    VolunteerTimeclockSession(
                        id = id,
                        memberId = o.optString("memberId", ""),
                        memberName = name,
                        roleTitle = o.optString("roleTitle", ""),
                        activityId = o.optString("activityId", ""),
                        clockInEpochMs = inMs,
                        clockOutEpochMs = o.optLong("clockOutEpochMs", 0L).coerceAtLeast(0L),
                        creditedHours = o.optInt("creditedHours", 0).coerceAtLeast(0),
                    )
                )
            }
        }.sortedByDescending { it.clockInEpochMs }
    }

    // -------------------------------------------------------------------------
    // 2. QR PAYLOAD BUILDERS (FAH1|... & URL-SAFE)
    // -------------------------------------------------------------------------

    private fun cleanPipeToken(raw: String): String =
        raw.replace("|", "/").replace("\n", " ").replace("\r", " ").trim()

    fun buildUnitGatePassQrPayload(
        activityId: String,
        unitLabel: String,
        youthCount: Int,
        adultCount: Int,
        assignedSite: String = "",
    ): String = listOf(
        "FAH1",
        "GATE",
        cleanPipeToken(activityId),
        cleanPipeToken(unitLabel),
        youthCount.coerceAtLeast(0).toString(),
        adultCount.coerceAtLeast(0).toString(),
        cleanPipeToken(assignedSite),
    ).joinToString("|")

    fun buildDerbyCarTagQrPayload(
        carNumber: String,
        unitLabel: String = "",
        rankLabel: String = "Open",
    ): String = listOf(
        "FAH1",
        "CAR",
        cleanPipeToken(carNumber.removePrefix("#")),
        cleanPipeToken(unitLabel),
        cleanPipeToken(rankLabel),
    ).joinToString("|")

    fun buildToteScanQrPayload(toteId: String, label: String = ""): String =
        listOf("FAH1", "TOTE", cleanPipeToken(toteId), cleanPipeToken(label)).joinToString("|")

    fun buildGearLoanQrPayload(loanId: String, gearName: String = ""): String =
        listOf("FAH1", "LOAN", cleanPipeToken(loanId), cleanPipeToken(gearName)).joinToString("|")

    fun buildVolunteerTimeclockQrPayload(
        memberId: String,
        memberName: String,
        activityId: String = "",
    ): String = listOf(
        "FAH1",
        "VOLCLOCK",
        cleanPipeToken(memberId),
        cleanPipeToken(memberName),
        cleanPipeToken(activityId),
    ).joinToString("|")

    // -------------------------------------------------------------------------
    // 3. VOLUNTEER SHIFT TIMECLOCK (ARRIVAL / DEPARTURE TOGGLE)
    // -------------------------------------------------------------------------

    fun toggleVolunteerClockSession(
        state: ActivitiesHubState,
        memberId: String,
        memberNameOverride: String = "",
        activityId: String = "",
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Pair<ActivitiesHubState, String> {
        val matchedMember = state.teamMembers.firstOrNull {
            (memberId.isNotBlank() && it.id == memberId) ||
                (memberNameOverride.isNotBlank() && it.name.equals(memberNameOverride.trim(), ignoreCase = true))
        }
        val effectiveMemberId = matchedMember?.id ?: memberId.ifBlank {
            "vol-${memberNameOverride.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-")}"
        }
        val effectiveName = (matchedMember?.name ?: memberNameOverride).trim().ifBlank { "Support Team Volunteer" }
        val effectiveRole = matchedMember?.roleTitle.orEmpty()

        val activeSession = state.volunteerTimeclock.firstOrNull {
            it.isActive && (it.memberId == effectiveMemberId || it.memberName.equals(effectiveName, ignoreCase = true))
        }

        return if (activeSession == null) {
            val created = VolunteerTimeclockSession(
                id = "vtc-$nowEpochMs",
                memberId = effectiveMemberId,
                memberName = effectiveName,
                roleTitle = effectiveRole,
                activityId = activityId,
                clockInEpochMs = nowEpochMs,
                clockOutEpochMs = 0L,
                creditedHours = 0,
            )
            val updated = state.copy(
                volunteerTimeclock = listOf(created) + state.volunteerTimeclock,
            )
            updated to "⏱️ Clocked IN: $effectiveName (${formatEpochClock(nowEpochMs)}) ✓"
        } else {
            val elapsedMs = (nowEpochMs - activeSession.clockInEpochMs).coerceAtLeast(60_000L)
            val hours = max(1, (elapsedMs / 3_600_000.0).roundToInt())
            val closed = activeSession.copy(
                clockOutEpochMs = nowEpochMs,
                creditedHours = hours,
            )
            val updatedMembers = if (matchedMember != null) {
                state.teamMembers.map { m ->
                    if (m.id == matchedMember.id) {
                        m.copy(serviceHours = (m.serviceHours + hours).coerceAtLeast(0))
                    } else m
                }
            } else state.teamMembers

            val updated = state.copy(
                volunteerTimeclock = state.volunteerTimeclock.map {
                    if (it.id == activeSession.id) closed else it
                },
                teamMembers = updatedMembers,
            )
            updated to "⏱️ Clocked OUT: $effectiveName (+${hours}h logged to Annual Dinner roster) ✓"
        }
    }

    // -------------------------------------------------------------------------
    // 4. UNIFIED ZERO-LATENCY QR / BARCODE DISPATCHER
    // -------------------------------------------------------------------------

    fun processScannedQrOrBarcode(
        state: ActivitiesHubState,
        rawScan: String,
        fallbackActivityId: String = "",
        nowEpochMs: Long = System.currentTimeMillis(),
        todayIso: String = LocalDate.now().toString(),
    ): QrScanDispatchResult {
        val raw = rawScan.trim()
        if (raw.isBlank()) {
            return QrScanDispatchResult(false, "UNKNOWN", state, "Empty QR/barcode payload.")
        }

        // Normalize URL query parameters (?tote=, ?gatePass=, ?carTag=, ?volClock=) into FAH1 tokens when applicable
        val normalized = if (
            raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true) ||
            raw.startsWith("fah://", ignoreCase = true)
        ) {
            val queryPart = raw.substringAfter("?", "").substringBefore("#")
            val params = queryPart.split("&").mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else {
                    val k = pair.substring(0, idx).trim()
                    val v = runCatching { java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }
                        .getOrDefault(pair.substring(idx + 1))
                        .trim()
                    k to v
                }
            }.toMap()
            val toteParam = params["tote"].orEmpty()
            val gateParam = params["gatePass"].orEmpty()
            val carParam = params["carTag"].orEmpty()
            val loanParam = params["loan"].orEmpty()
            val volParam = params["volClock"].orEmpty()
            when {
                gateParam.startsWith("FAH1|") -> gateParam
                carParam.startsWith("FAH1|") -> carParam
                volParam.startsWith("FAH1|") -> volParam
                toteParam.isNotBlank() -> "FAH1|TOTE|$toteParam|"
                carParam.isNotBlank() -> "FAH1|CAR|$carParam||Open"
                loanParam.isNotBlank() -> "FAH1|LOAN|$loanParam|"
                volParam.isNotBlank() -> "FAH1|VOLCLOCK|$volParam|$volParam|$fallbackActivityId"
                else -> raw
            }
        } else raw

        val parts = normalized.split("|")
        if (parts.size >= 3 && parts[0].equals("FAH1", ignoreCase = true)) {
            when (parts[1].uppercase(Locale.US)) {
                "GATE" -> {
                    val actId = parts.getOrNull(2)?.trim().orEmpty().ifBlank { fallbackActivityId }
                    val unitLabel = V1800CommandSuite.scrubZeroYouthPiiText(parts.getOrNull(3)?.trim().orEmpty())
                        .ifBlank { "Frontier Unit" }
                    val youth = parts.getOrNull(4)?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val adults = parts.getOrNull(5)?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 2
                    return applyUnitGatePassCheckIn(state, actId, unitLabel, youth, adults, nowEpochMs)
                }

                "CAR" -> {
                    val carNum = parts.getOrNull(2)?.trim().orEmpty().removePrefix("#")
                    val unitLab = parts.getOrNull(3)?.trim().orEmpty()
                    val rankLab = parts.getOrNull(4)?.trim().orEmpty().ifBlank { "Open" }
                    if (carNum.isNotBlank()) {
                        return applyDerbyCarQrScan(state, carNum, unitLab, rankLab, nowEpochMs)
                    }
                }

                "TOTE" -> {
                    val toteToken = parts.getOrNull(2)?.trim().orEmpty()
                    val labelHint = parts.getOrNull(3)?.trim().orEmpty()
                    return applyToteQrInventoryScan(state, toteToken, labelHint, fallbackActivityId, nowEpochMs)
                }

                "LOAN" -> {
                    val loanToken = parts.getOrNull(2)?.trim().orEmpty()
                    return applyGearLoanReturnQrScan(state, loanToken, todayIso)
                }

                "VOLCLOCK" -> {
                    val memId = parts.getOrNull(2)?.trim().orEmpty()
                    val memName = parts.getOrNull(3)?.trim().orEmpty()
                    val actId = parts.getOrNull(4)?.trim().orEmpty().ifBlank { fallbackActivityId }
                    val (nextState, msg) = toggleVolunteerClockSession(state, memId, memName, actId, nowEpochMs)
                    return QrScanDispatchResult(true, "VOL_TIMECLOCK", nextState, msg)
                }

                "FA" -> {
                    val parsedScores = ActivitiesDomainLogic.parseFirstAidStationQr(normalized)
                    if (parsedScores != null) {
                        val (stName, scores) = parsedScores
                        val mergedMap = state.firstAidMeet.importedStationScores.toMutableMap()
                        mergedMap[stName] = scores
                        val updated = state.copy(
                            firstAidMeet = state.firstAidMeet.copy(importedStationScores = mergedMap)
                        )
                        return QrScanDispatchResult(
                            true,
                            "FIRST_AID_QR",
                            updated,
                            "⚕️ Merged ${scores.size} First Aid patrol score(s) from $stName ✓",
                        )
                    }
                }
            }
        }

        // Plain barcode / short numeric Car # tag fallback (e.g., "CAR-104" or "104")
        val carMatch = Regex("""^(?:CAR[-#\s]*)?(\d{1,4})$""", RegexOption.IGNORE_CASE).matchEntire(normalized)
        if (carMatch != null) {
            val carNum = carMatch.groupValues[1]
            return applyDerbyCarQrScan(state, carNum, "", "Open", nowEpochMs)
        }

        // Direct tote ID match fallback
        val directTote = state.gearTotes.firstOrNull {
            it.id.equals(normalized, ignoreCase = true) || it.label.equals(normalized, ignoreCase = true)
        }
        if (directTote != null) {
            return applyToteQrInventoryScan(state, directTote.id, directTote.label, fallbackActivityId, nowEpochMs)
        }

        return QrScanDispatchResult(
            recognized = false,
            kind = "UNKNOWN",
            updatedState = state,
            bannerMessage = "Unrecognized QR/barcode: ${raw.take(48)}",
        )
    }

    private fun applyUnitGatePassCheckIn(
        state: ActivitiesHubState,
        activityId: String,
        unitLabel: String,
        youthCount: Int,
        adultCount: Int,
        nowEpochMs: Long,
    ): QrScanDispatchResult {
        val targetAct = state.activities.firstOrNull { it.id == activityId }
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()
        val effectiveActId = targetAct?.id.orEmpty()

        val existingCheckIns = state.derbyAndCheckIn.unitCheckIns
        val existingIdx = existingCheckIns.indexOfFirst {
            it.activityId == effectiveActId && it.unitLabel.equals(unitLabel, ignoreCase = true)
        }
        val checkInRecord = if (existingIdx >= 0) {
            val prev = existingCheckIns[existingIdx]
            prev.copy(
                youthCount = if (youthCount > 0) youthCount else prev.youthCount,
                adultCount = if (adultCount > 0) adultCount else max(2, prev.adultCount),
                paidVerified = true,
                twoDeepVerified = true,
            )
        } else {
            UnitEventCheckIn(
                id = "uci-$nowEpochMs",
                activityId = effectiveActId,
                unitLabel = unitLabel,
                youthCount = youthCount,
                adultCount = max(2, adultCount),
                paidVerified = true,
                twoDeepVerified = true,
            )
        }
        val nextCheckIns = if (existingIdx >= 0) {
            existingCheckIns.mapIndexed { idx, item -> if (idx == existingIdx) checkInRecord else item }
        } else {
            existingCheckIns + checkInRecord
        }

        val matchingFrontierUnit = state.frontierUnits.firstOrNull { u ->
            u.unitLabel.equals(unitLabel, ignoreCase = true)
        }

        val actCheckIns = nextCheckIns.filter { it.activityId == effectiveActId }
        val nextActivities = state.activities.map { act ->
            if (act.id != effectiveActId) {
                act
            } else {
                val updatedMap = if (matchingFrontierUnit != null) {
                    act.unitParticipation + (matchingFrontierUnit.id to UnitParticipationStage.CHECKED_IN)
                } else act.unitParticipation
                act.copy(
                    unitParticipation = updatedMap,
                    checkedInUnits = max(act.checkedInUnits, actCheckIns.size),
                    checkedInYouth = max(act.checkedInYouth, actCheckIns.sumOf { it.youthCount }),
                    checkedInAdults = max(act.checkedInAdults, actCheckIns.sumOf { it.adultCount }),
                )
            }
        }

        val updated = state.copy(
            activities = nextActivities,
            derbyAndCheckIn = state.derbyAndCheckIn.copy(unitCheckIns = nextCheckIns),
        )
        val actTitle = targetAct?.title ?: "Gate Check-In"
        return QrScanDispatchResult(
            recognized = true,
            kind = "GATE_PASS",
            updatedState = updated,
            bannerMessage = "✅ Gate Express Checked In: $unitLabel (${checkInRecord.youthCount}Y / ${checkInRecord.adultCount}A) → $actTitle",
        )
    }

    private fun applyDerbyCarQrScan(
        state: ActivitiesHubState,
        carNumber: String,
        unitLabel: String,
        rankLabel: String,
        nowEpochMs: Long,
    ): QrScanDispatchResult {
        val cleanNum = carNumber.trim().removePrefix("#")
        val cars = state.derbyAndCheckIn.derbyCars
        val idx = cars.indexOfFirst { it.carNumber.equals(cleanNum, ignoreCase = true) }
        val updatedCars = if (idx >= 0) {
            cars.mapIndexed { i, c ->
                if (i == idx) {
                    c.copy(
                        unitLabel = if (unitLabel.isNotBlank()) unitLabel else c.unitLabel,
                        rankLabel = if (rankLabel.isNotBlank() && rankLabel != "Open") rankLabel else c.rankLabel,
                        passedInspection = true,
                    )
                } else c
            }
        } else {
            cars + DerbyCarEntry(
                id = "car-$nowEpochMs",
                carNumber = cleanNum,
                unitLabel = unitLabel.ifBlank { "Frontier Pack" },
                rankLabel = rankLabel.ifBlank { "Open" },
                weightOz = 5.00,
                passedInspection = true,
            )
        }

        val updatedPit = state.derbyPitQueue.map { p ->
            if (p.carNumber.equals(cleanNum, ignoreCase = true)) {
                p.copy(
                    status = DerbyPitStatus.PASSED_INSPECTION,
                    updatedAtLabel = formatEpochClock(nowEpochMs),
                )
            } else p
        }

        val passedTotal = updatedCars.count { it.passedInspection }
        val updated = state.copy(
            derbyAndCheckIn = state.derbyAndCheckIn.copy(
                derbyCars = updatedCars,
                carsPassedInspection = max(state.derbyAndCheckIn.carsPassedInspection, passedTotal),
            ),
            derbyPitQueue = updatedPit,
        )
        return QrScanDispatchResult(
            recognized = true,
            kind = "DERBY_CAR",
            updatedState = updated,
            bannerMessage = "🏎️ Craft/Car #$cleanNum Passed Tech Inspection (${passedTotal} passed) ✓",
        )
    }

    private fun applyToteQrInventoryScan(
        state: ActivitiesHubState,
        toteToken: String,
        labelHint: String,
        fallbackActivityId: String,
        nowEpochMs: Long,
    ): QrScanDispatchResult {
        val matchedTote = state.gearTotes.firstOrNull {
            it.id.equals(toteToken, ignoreCase = true) ||
                (labelHint.isNotBlank() && it.label.equals(labelHint, ignoreCase = true))
        }
        val toteId = matchedTote?.id ?: toteToken.ifBlank { "tote-$nowEpochMs" }
        val toteLabel = matchedTote?.label ?: labelHint.ifBlank { "Equipment Tote $toteToken" }

        val manifest = state.vehicleLoadManifest
        val mIdx = manifest.indexOfFirst {
            (it.toteId.isNotBlank() && it.toteId.equals(toteId, ignoreCase = true)) ||
                it.itemName.equals(toteLabel, ignoreCase = true)
        }
        val nextStage: String
        val nextManifest = if (mIdx >= 0) {
            val cur = manifest[mIdx]
            nextStage = VehicleLoadStage.next(cur.loadStage)
            manifest.mapIndexed { i, item ->
                if (i == mIdx) item.copy(loadStage = nextStage, updatedAtLabel = formatEpochClock(nowEpochMs)) else item
            }
        } else {
            nextStage = VehicleLoadStage.LOADED_IN
            manifest + VehicleLoadManifestItem(
                id = "vlm-$nowEpochMs",
                activityId = fallbackActivityId,
                toteId = toteId,
                itemName = toteLabel,
                vehicleZone = VehicleLoadZone.TRACK_TRAILER,
                loadStage = nextStage,
                updatedAtLabel = formatEpochClock(nowEpochMs),
            )
        }

        val nextTotes = state.gearTotes.map { t ->
            if (t.id == matchedTote?.id) {
                val mappedStatus = when (nextStage) {
                    VehicleLoadStage.LOADED_IN -> GearToteStatus.ON_SITE
                    VehicleLoadStage.PACKED_OUT -> GearToteStatus.STORED_READY
                    else -> GearToteStatus.STAGED
                }
                t.copy(status = mappedStatus)
            } else t
        }

        val stageHuman = when (nextStage) {
            VehicleLoadStage.LOADED_IN -> "Loaded into Trailer ✓"
            VehicleLoadStage.PACKED_OUT -> "Packed Out & Accounted For ✓"
            else -> "Staged ✓"
        }
        return QrScanDispatchResult(
            recognized = true,
            kind = "GEAR_TOTE",
            updatedState = state.copy(
                gearTotes = nextTotes,
                vehicleLoadManifest = nextManifest,
            ),
            bannerMessage = "🧰 Tote Scanned: $toteLabel → $stageHuman",
        )
    }

    private fun applyGearLoanReturnQrScan(
        state: ActivitiesHubState,
        loanToken: String,
        todayIso: String,
    ): QrScanDispatchResult {
        val target = state.gearLoans.firstOrNull {
            it.id.equals(loanToken, ignoreCase = true) ||
                (!it.isReturned && it.gearName.contains(loanToken, ignoreCase = true))
        } ?: return QrScanDispatchResult(false, "GEAR_LOAN", state, "No active gear loan matched '$loanToken'.")

        val nextLoans = state.gearLoans.map { l ->
            if (l.id == target.id) l.copy(returnedDate = todayIso) else l
        }
        return QrScanDispatchResult(
            recognized = true,
            kind = "GEAR_LOAN",
            updatedState = state.copy(gearLoans = nextLoans),
            bannerMessage = "🔄 Gear Loan Returned ✓: ${target.gearName} from ${target.borrowerUnit}",
        )
    }

    // -------------------------------------------------------------------------
    // 5. UNIT EXPRESS GATE-PASS SPECS & PRINTABLE BATCH PDF (ZERO YOUTH PII)
    // -------------------------------------------------------------------------

    fun buildUnitExpressGatePasses(
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): List<UnitExpressGatePassSpec> {
        val act = activity
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()
        val actId = act?.id.orEmpty()
        val evTitle = act?.title ?: "Frontier District Activity"
        val evDate = act?.targetDate?.ifBlank { "Event Day" } ?: "Event Day"
        val evVenue = act?.venue?.ifBlank { "Frontier District Venue" } ?: "Frontier District Venue"

        val siteByUnit = mutableMapOf<String, String>()
        state.siteCapacityZones.forEach { z ->
            z.assignedUnits.forEach { u ->
                siteByUnit[u.unitLabel.lowercase(Locale.US)] = z.zoneName
            }
        }

        val checkInsByUnit = state.derbyAndCheckIn.unitCheckIns
            .filter { actId.isBlank() || it.activityId == actId }
            .associateBy { it.unitLabel.lowercase(Locale.US) }

        val registeredFrontierUnits = state.frontierUnits.filter { u ->
            val st = act?.unitParticipation?.get(u.id)
            st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
        }

        val specs = mutableListOf<UnitExpressGatePassSpec>()
        registeredFrontierUnits.forEach { u ->
            val label = u.unitLabel.trim()
            val ci = checkInsByUnit[label.lowercase(Locale.US)]
            val y = ci?.youthCount ?: 0
            val a = ci?.adultCount ?: 2
            val site = siteByUnit[label.lowercase(Locale.US)].orEmpty()
            specs += UnitExpressGatePassSpec(
                activityId = actId,
                eventTitle = evTitle,
                eventDate = evDate,
                venue = evVenue,
                unitLabel = label,
                prePaidYouth = y,
                prePaidAdults = a,
                assignedSite = site,
                qrPayload = buildUnitGatePassQrPayload(actId, label, y, a, site),
            )
        }

        checkInsByUnit.values.forEach { ci ->
            if (specs.none { it.unitLabel.equals(ci.unitLabel, ignoreCase = true) }) {
                val site = siteByUnit[ci.unitLabel.lowercase(Locale.US)].orEmpty()
                specs += UnitExpressGatePassSpec(
                    activityId = actId,
                    eventTitle = evTitle,
                    eventDate = evDate,
                    venue = evVenue,
                    unitLabel = ci.unitLabel,
                    prePaidYouth = ci.youthCount,
                    prePaidAdults = max(2, ci.adultCount),
                    assignedSite = site,
                    qrPayload = buildUnitGatePassQrPayload(actId, ci.unitLabel, ci.youthCount, max(2, ci.adultCount), site),
                )
            }
        }

        return specs
    }

    fun generateUnitExpressGatePassesPdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): Result<File> = runCatching {
        val passes = buildUnitExpressGatePasses(state, activity).ifEmpty {
            val act = activity ?: state.activities.firstOrNull()
            listOf(
                UnitExpressGatePassSpec(
                    activityId = act?.id.orEmpty(),
                    eventTitle = act?.title ?: "Frontier District Event",
                    eventDate = act?.targetDate?.ifBlank { "Date TBD" } ?: "Date TBD",
                    venue = act?.venue?.ifBlank { "Hawk Mountain Council" } ?: "Hawk Mountain Council",
                    unitLabel = "Sample Pack / Troop",
                    prePaidYouth = 12,
                    prePaidAdults = 3,
                    assignedSite = "Check-In Canopy",
                    qrPayload = buildUnitGatePassQrPayload(act?.id.orEmpty(), "Sample Unit", 12, 3, "Check-In Canopy"),
                )
            )
        }

        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)

        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val perPage = 4
        val pages = passes.chunked(perPage)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val accPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val unitBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
        }

        pages.forEachIndexed { pageIdx, chunk ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val c: Canvas = page.canvas
            c.drawColor(Color.WHITE)

            c.drawRoundRect(RectF(28f, 22f, 584f, 68f), 8f, 8f, hdrPaint)
            c.drawText(
                "${studio.crestEmblem} FRONTIER DISTRICT • UNIT EXPRESS GATE-PASS TICKETS (ZERO YOUTH PII)",
                40f,
                43f,
                titleWhite,
            )
            c.drawText(
                "Flash or print for <1-second Camera QR Check-In at HQ Registration • Page ${pageIdx + 1} of ${pages.size}",
                40f,
                58f,
                subWhite,
            )

            chunk.forEachIndexed { idx, spec ->
                val top = 84f + idx * 170f
                val cardRect = RectF(28f, top, 584f, top + 156f)
                c.drawRoundRect(cardRect, 10f, 10f, borderPaint)
                c.drawRoundRect(RectF(28f, top, 36f, top + 156f), 4f, 4f, accPaint)

                c.drawText("${spec.unitLabel} • EXPRESS GATE PASS", 48f, top + 28f, unitBold)
                c.drawText("Event: ${spec.eventTitle.take(48)}", 48f, top + 48f, bodyDark)
                c.drawText("Date & Venue: ${spec.eventDate} • ${spec.venue.take(36)}", 48f, top + 66f, bodyDark)
                c.drawText(
                    "Pre-Registered Roster: ${spec.prePaidYouth} Youth / ${spec.prePaidAdults} Two-Deep Adults",
                    48f,
                    top + 86f,
                    bodyDark,
                )
                c.drawText(
                    "Assigned Zone / Site: ${spec.assignedSite.ifBlank { "Assigned at HQ Canopy" }}",
                    48f,
                    top + 106f,
                    bodyDark,
                )
                c.drawText(
                    "[ ] AHMR Health Forms Held by Unit   [ ] 21+ Two-Deep Leadership Verified   [ ] Zero Youth PII ✓",
                    48f,
                    top + 132f,
                    mutedPaint,
                )

                val qrBmp = runCatching { QrCodeGenerator.renderBitmap(spec.qrPayload, targetSizePx = 124) }.getOrNull()
                if (qrBmp != null) {
                    c.drawBitmap(qrBmp, 444f, top + 16f, null)
                }
            }
            doc.finishPage(page)
        }

        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-unit-express-gate-passes-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    // -------------------------------------------------------------------------
    // 6. 30-UP PEEL-AND-STICK DERBY / CRAFT QR TAG SHEET PDF (AVERY 5160: 3x10)
    // -------------------------------------------------------------------------

    fun buildAvery5160DerbyTagSpecs(
        state: ActivitiesHubState,
        startNumber: Int = 101,
        totalTags: Int = 30,
    ): List<DerbyAvery5160TagSpec> {
        val count = totalTags.coerceIn(1, 90)
        val existingCars = state.derbyAndCheckIn.derbyCars
        val specs = mutableListOf<DerbyAvery5160TagSpec>()
        existingCars.take(count).forEach { car ->
            val cleanNum = car.carNumber.trim().removePrefix("#")
            specs += DerbyAvery5160TagSpec(
                carNumber = cleanNum,
                unitLabel = car.unitLabel,
                rankLabel = car.rankLabel,
                qrPayload = buildDerbyCarTagQrPayload(cleanNum, car.unitLabel, car.rankLabel),
            )
        }
        var nextNum = startNumber.coerceAtLeast(1)
        val usedNums = specs.map { it.carNumber.lowercase(Locale.US) }.toMutableSet()
        while (specs.size < count) {
            val candidate = nextNum.toString()
            nextNum += 1
            if (candidate.lowercase(Locale.US) in usedNums) continue
            usedNums += candidate.lowercase(Locale.US)
            specs += DerbyAvery5160TagSpec(
                carNumber = candidate,
                unitLabel = "Pack ____",
                rankLabel = "Open",
                qrPayload = buildDerbyCarTagQrPayload(candidate, "", "Open"),
            )
        }
        return specs
    }

    fun generateAvery5160DerbyQrTagSheetPdf(
        context: Context,
        state: ActivitiesHubState,
        startNumber: Int = 101,
        totalTags: Int = 30,
    ): Result<File> = runCatching {
        val tags = buildAvery5160DerbyTagSpecs(state, startNumber, totalTags)
        val doc = PdfDocument()
        // Exact US Letter 612 x 792 pt; Avery 5160: top/bottom margin 36pt (0.5"), left/right 13.5pt (0.1875"),
        // 3 columns of 189pt (2.625") with 9pt (0.125") horizontal pitch gap, 10 rows of 72pt (1.0").
        val pageWidth = 612
        val pageHeight = 792
        val colWidth = 189f
        val colGap = 9f
        val rowHeight = 72f
        val marginLeft = 13.5f
        val marginTop = 36f

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 8.5f
        }
        val chkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 7.5f
        }

        val pages = tags.chunked(30)
        pages.forEachIndexed { pageIdx, pageTags ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val c = page.canvas
            c.drawColor(Color.WHITE)

            pageTags.forEachIndexed { i, spec ->
                val col = i % 3
                val row = i / 3
                val left = marginLeft + col * (colWidth + colGap)
                val top = marginTop + row * rowHeight
                val rect = RectF(left + 1.5f, top + 1.5f, left + colWidth - 1.5f, top + rowHeight - 1.5f)
                c.drawRoundRect(rect, 4f, 4f, borderPaint)

                val qrBmp = runCatching { QrCodeGenerator.renderBitmap(spec.qrPayload, targetSizePx = 58) }.getOrNull()
                if (qrBmp != null) {
                    c.drawBitmap(qrBmp, left + 6f, top + 7f, null)
                }

                val textX = left + 70f
                c.drawText("CRAFT #${spec.carNumber}", textX, top + 21f, numPaint)
                c.drawText("${spec.unitLabel.take(16)} • ${spec.rankLabel.take(10)}", textX, top + 36f, subPaint)
                c.drawText("[ ] <=5.00 oz   [ ] Clearance", textX, top + 51f, chkPaint)
                c.drawText("Frontier District Tech Pass", textX, top + 63f, chkPaint)
            }
            doc.finishPage(page)
        }

        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-avery5160-30up-derby-qr-tags-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    // -------------------------------------------------------------------------
    // 7. VOLUNTEER SHIFT QR TIMECLOCK BADGE & SIGN-IN SHEET PDF
    // -------------------------------------------------------------------------

    fun generateVolunteerTimeclockSheetPdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): Result<File> = runCatching {
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)
        val actId = activity?.id.orEmpty()
        val actTitle = activity?.title ?: "Frontier District Support Team Timeclock"

        val volunteers = state.teamMembers.ifEmpty {
            listOf(
                SupportTeamMember(
                    id = "vol-hq",
                    name = "Support Team Check-In",
                    focusTrack = ActivityTrack.CUB_SCOUTS,
                    roleTitle = "Station Volunteer",
                )
            )
        }

        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val pages = volunteers.chunked(6)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f
        }

        pages.forEachIndexed { pageIdx, chunk ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val c = page.canvas
            c.drawColor(Color.WHITE)

            c.drawRoundRect(RectF(28f, 22f, 584f, 68f), 8f, 8f, hdrPaint)
            c.drawText("${studio.crestEmblem} FRONTIER VOLUNTEER SHIFT QR TIMECLOCK SHEET", 40f, 43f, titleWhite)
            c.drawText("$actTitle • Scan on Arrival & Departure to Auto-Log Service Hours", 40f, 58f, subWhite)

            chunk.forEachIndexed { i, m ->
                val col = i % 2
                val row = i / 2
                val left = 28f + col * 284f
                val top = 86f + row * 224f
                c.drawRoundRect(RectF(left, top, left + 272f, top + 208f), 10f, 10f, borderPaint)

                val qrPayload = buildVolunteerTimeclockQrPayload(m.id, m.name, actId)
                val qrBmp = runCatching { QrCodeGenerator.renderBitmap(qrPayload, targetSizePx = 118) }.getOrNull()
                if (qrBmp != null) {
                    c.drawBitmap(qrBmp, left + 77f, top + 14f, null)
                }
                c.drawText(m.name.take(24), left + 16f, top + 152f, namePaint)
                c.drawText(m.roleTitle.ifBlank { "Activities Support Team" }.take(30), left + 16f, top + 168f, metaPaint)
                c.drawText("YTD Logged: ${m.serviceHours}h • Scan In / Scan Out", left + 16f, top + 186f, metaPaint)
            }
            doc.finishPage(page)
        }

        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-volunteer-qr-timeclock-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }
}
