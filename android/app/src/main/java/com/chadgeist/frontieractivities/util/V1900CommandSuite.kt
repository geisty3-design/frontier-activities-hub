package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.ChecklistTask
import com.chadgeist.frontieractivities.model.CommitteeActionItem
import com.chadgeist.frontieractivities.model.DateLockStatus
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.DistrictUnitEntry
import com.chadgeist.frontieractivities.model.GearToteStatus
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.PromoStage
import com.chadgeist.frontieractivities.model.TeamMemberStage
import com.chadgeist.frontieractivities.model.UnitEventCheckIn
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// =========================================================================
// WAVE 5 (v19.0.0) — ★ MAJOR PLATFORM UPGRADE I ★
// 1. Hybrid On-Device Gemini Nano & Deterministic Chair Co-Pilot (Zero-PII Guardrailed)
// 2. Real-Time Multi-Device HQ Command Room (Cloud SSE/REST + Local Hotspot LAN Server port 8787)
// 3. Interactive Offline GeoJSON / GPX Camp & Trail Map Engine (HMSR & Regional Venues + 11.5°W Compass)
// 4. Pixel Watch 4 Glanceable Tile v19 + RANGED_VALUE Complication + Wrist Wayfinder Snapshot
// 5. Android 16 Promoted Lock-Screen Event-Day Command Pill (POST_PROMOTED_NOTIFICATIONS)
// 6. Smart Document & Vendor Invoice ML Kit OCR Table Importer (ext. 1212 + Dates + Tasks)
// 7. 48-Hour Pre-Event "Dress Rehearsal" 25-Point Automated Readiness Simulator + Flight-Check PDF
// 100% USER-ONLY DATA • ZERO PRE-SEEDED DUMMY RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object AiCoPilotMode {
    const val SCENARIO_AND_THEME = "SCENARIO_AND_THEME"
    const val STATION_RUBRIC = "STATION_RUBRIC"
    const val PACKING_AND_TOTES = "PACKING_AND_TOTES"
    const val BUDGET_RISK_AUDIT = "BUDGET_RISK_AUDIT"
    const val COMMITTEE_MINUTES = "COMMITTEE_MINUTES"

    val ordered = listOf(
        SCENARIO_AND_THEME,
        STATION_RUBRIC,
        PACKING_AND_TOTES,
        BUDGET_RISK_AUDIT,
        COMMITTEE_MINUTES,
    )

    fun label(mode: String): String = when (mode) {
        STATION_RUBRIC -> "📋 100-Pt Station Rubric"
        PACKING_AND_TOTES -> "🧰 Tote & Supply Plan"
        BUDGET_RISK_AUDIT -> "💵 Zero-Deficit & SAFE Audit"
        COMMITTEE_MINUTES -> "📝 Committee & RT Brief"
        else -> "🏕️ Theme & Scenario Brief"
    }
}

data class AiCoPilotDraft(
    val id: String,
    val mode: String = AiCoPilotMode.SCENARIO_AND_THEME,
    val activityId: String = "",
    val activityTitle: String = "Frontier District Program",
    val promptFocus: String = "",
    val outputMarkdown: String = "",
    val engineLabel: String = "Deterministic Offline Scouting Co-Pilot (Zero-PII)",
    val createdAtLabel: String = "",
)

object HqRoomRole {
    const val CHAIR_HQ = "CHAIR_HQ"
    const val GATE_CHECKIN = "GATE_CHECKIN"
    const val DERBY_SCALE_5OZ = "DERBY_SCALE_5OZ"
    const val PIT_REPAIR_TABLE = "PIT_REPAIR_TABLE"
    const val CHIEF_JUDGE = "CHIEF_JUDGE"
    const val PARKING_TRAFFIC = "PARKING_TRAFFIC"
    const val GYM_TV_DISPLAY = "GYM_TV_DISPLAY"

    val ordered = listOf(
        CHAIR_HQ,
        GATE_CHECKIN,
        DERBY_SCALE_5OZ,
        PIT_REPAIR_TABLE,
        CHIEF_JUDGE,
        PARKING_TRAFFIC,
        GYM_TV_DISPLAY,
    )

    fun label(role: String): String = when (role) {
        GATE_CHECKIN -> "🎟️ Gate Check-In Table"
        DERBY_SCALE_5OZ -> "⚖️ 5.00 oz Inspection Scale"
        PIT_REPAIR_TABLE -> "🔧 Pit Repair Table"
        CHIEF_JUDGE -> "🏅 Chief Judge / Scoring"
        PARKING_TRAFFIC -> "🅿️ Parking & Traffic Marshal"
        GYM_TV_DISPLAY -> "📺 Gym-TV Leaderboard"
        else -> "⛺ Chair HQ Command"
    }
}

data class HqRoomPulse(
    val id: String,
    val roomCode: String = "",
    val senderRole: String = HqRoomRole.CHAIR_HQ,
    val senderLabel: String = "Chair HQ",
    val pulseKind: String = "HEARTBEAT",
    val summary: String = "",
    val payloadJson: String = "{}",
    val timestampLabel: String = "",
    val epochMs: Long = 0L,
)

data class HqCommandRoomConfig(
    val roomCode: String = "",
    val roomPin: String = "",
    val isLive: Boolean = false,
    val myRole: String = HqRoomRole.CHAIR_HQ,
    val myDeviceLabel: String = "Chad Pixel HQ",
    val cloudSyncEnabled: Boolean = true,
    val lanHostAddress: String = "",
    val connectedPeerCount: Int = 1,
    val recentPulses: List<HqRoomPulse> = emptyList(),
)

object TrailWaypointCategory {
    const val HQ = "HQ"
    const val MEDICAL = "MEDICAL"
    const val YUKON_TOWN = "YUKON_TOWN"
    const val ORIENTEERING = "ORIENTEERING"
    const val CAMPSITE = "CAMPSITE"
    const val WATER_SPIGOT = "WATER_SPIGOT"
    const val LATRINE = "LATRINE"
    const val SHELTER = "SHELTER"
    const val EMS_GATE = "EMS_GATE"
    const val RANGE = "RANGE"

    val ordered = listOf(
        HQ,
        MEDICAL,
        YUKON_TOWN,
        ORIENTEERING,
        CAMPSITE,
        WATER_SPIGOT,
        LATRINE,
        SHELTER,
        EMS_GATE,
        RANGE,
    )

    fun label(cat: String): String = when (cat) {
        MEDICAL -> "🚑 Health Lodge / EMT"
        YUKON_TOWN -> "🛷 Yukon Town / Station"
        ORIENTEERING -> "🧭 Orienteering Control"
        CAMPSITE -> "⛺ Unit Campsite"
        WATER_SPIGOT -> "💧 Potable Water"
        LATRINE -> "🚻 Latrine / Washstand"
        SHELTER -> "🏠 Hard-Top Storm Shelter"
        EMS_GATE -> "🚒 EMS Access Gate"
        RANGE -> "🏹 Shooting Sports Range"
        else -> "⛺ Event HQ"
    }
}

data class TrailLatLon(
    val lat: Double,
    val lon: Double,
)

data class TrailWaypoint(
    val id: String,
    val name: String,
    val category: String = TrailWaypointCategory.YUKON_TOWN,
    val lat: Double,
    val lon: Double,
    val elevationFt: Int = 0,
    val notes: String = "",
)

data class TrailPolyline(
    val id: String,
    val name: String,
    val colorHex: String = "#34D399",
    val points: List<TrailLatLon> = emptyList(),
)

data class GeodesicBearingResult(
    val distanceMeters: Double,
    val distanceYards: Int,
    val distanceMiles: Double,
    val trueBearingDeg: Int,
    val magneticBearingDeg: Int,
    val cardinalDirection: String,
    val summaryLabel: String,
)

data class OfflineTrailMapConfig(
    val venueTitle: String = "Hawk Mountain Scout Reservation (HMSR)",
    val magneticDeclinationDeg: Double = -11.5, // Berks / Schuylkill PA ~11.5° W
    val observerLat: Double = 40.6350,
    val observerLon: Double = -76.0280,
    val activeTargetWaypointId: String = "",
    val waypoints: List<TrailWaypoint> = emptyList(),
    val trails: List<TrailPolyline> = emptyList(),
)

data class LiveCommandPillConfig(
    val isActive: Boolean = false,
    val headlineLabel: String = "",
    val subStatusLabel: String = "",
    val countdownMinutes: Int = 25,
    val startedEpochMs: Long = 0L,
    val autoSyncRotation: Boolean = true,
)

data class SmartDocLineItem(
    val description: String,
    val quantity: Int = 1,
    val unitPrice: Double,
    val lineTotal: Double,
    val category: String = "Program Supplies",
)

data class SmartDocDateEntry(
    val isoDate: String,
    val title: String,
)

data class ParsedSmartDocTable(
    val vendorOrSource: String,
    val invoiceDate: String,
    val lineItems: List<SmartDocLineItem>,
    val detectedTotal: Double,
    val extractedDates: List<SmartDocDateEntry>,
    val extractedChecklistTasks: List<String>,
    val rawLineCount: Int,
)

data class DressRehearsalCheck(
    val id: String,
    val pillar: String,
    val title: String,
    val status: String, // "PASS", "WARN", "HOLD"
    val detail: String,
    val actionFix: String = "",
)

data class DressRehearsalReport(
    val activityTitle: String,
    val verdict: String, // "GO", "ACTION_NEEDED", "HOLD"
    val verdictBadge: String,
    val tone: HorizonVerdictTone,
    val passCount: Int,
    val warnCount: Int,
    val holdCount: Int,
    val totalChecks: Int,
    val readinessScorePct: Int,
    val checks: List<DressRehearsalCheck>,
)

object V1900LanHotspotServer {
    const val DEFAULT_PORT = 8787
    private val running = AtomicBoolean(false)
    @Volatile
    private var serverSocket: ServerSocket? = null
    private val recentLanPulses = CopyOnWriteArrayList<HqRoomPulse>()

    fun isRunning(): Boolean = running.get()

    fun localIpv4Address(): String {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.isNotBlank()) return ip
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    fun recordOutgoingPulse(pulse: HqRoomPulse) {
        if (recentLanPulses.none { it.id == pulse.id }) {
            recentLanPulses.add(0, pulse)
            while (recentLanPulses.size > 40) {
                recentLanPulses.removeAt(recentLanPulses.lastIndex)
            }
        }
    }

    fun startServer(
        port: Int = DEFAULT_PORT,
        expectedRoomCode: () -> String,
        expectedPin: () -> String,
        onPulseReceived: (HqRoomPulse) -> Unit,
    ): Boolean {
        if (running.get()) return true
        return runCatching {
            val sock = ServerSocket(port)
            serverSocket = sock
            running.set(true)
            Thread({
                while (running.get()) {
                    val client = runCatching { sock.accept() }.getOrNull() ?: break
                    Thread({
                        runCatching {
                            client.soTimeout = 4000
                            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
                            val reqLine = reader.readLine() ?: return@runCatching
                            val parts = reqLine.split(" ")
                            val method = parts.getOrNull(0).orEmpty()
                            val path = parts.getOrNull(1).orEmpty()
                            var contentLength = 0
                            var headerLine = reader.readLine()
                            while (!headerLine.isNullOrEmpty()) {
                                if (headerLine.startsWith("Content-Length:", ignoreCase = true)) {
                                    contentLength = headerLine.substringAfter(":").trim().toIntOrNull() ?: 0
                                }
                                headerLine = reader.readLine()
                            }
                            val body = if (contentLength in 1..65536) {
                                val buf = CharArray(contentLength)
                                var readTotal = 0
                                while (readTotal < contentLength) {
                                    val r = reader.read(buf, readTotal, contentLength - readTotal)
                                    if (r <= 0) break
                                    readTotal += r
                                }
                                String(buf, 0, readTotal)
                            } else ""

                            val responseJson = if (method == "POST" && path.startsWith("/hq-pulse")) {
                                val obj = JSONObject(body)
                                val reqPin = obj.optString("pin", "")
                                val curPin = expectedPin()
                                if (curPin.isNotBlank() && reqPin.isNotBlank() && reqPin != curPin) {
                                    JSONObject().put("ok", false).put("error", "PIN mismatch").toString()
                                } else {
                                    val pulseObj = obj.optJSONObject("pulse") ?: obj
                                    val pulse = V1900CommandSuite.decodeHqPulseJson(pulseObj)
                                    recordOutgoingPulse(pulse)
                                    onPulseReceived(pulse)
                                    JSONObject().put("ok", true).put("pulseId", pulse.id).toString()
                                }
                            } else {
                                val arr = JSONArray()
                                recentLanPulses
                                    .filter { expectedRoomCode().isBlank() || it.roomCode.equals(expectedRoomCode(), ignoreCase = true) }
                                    .take(30)
                                    .forEach { arr.put(V1900CommandSuite.encodeHqPulseJson(it)) }
                                JSONObject()
                                    .put("ok", true)
                                    .put("roomCode", expectedRoomCode())
                                    .put("pulses", arr)
                                    .toString()
                            }

                            val bytes = responseJson.toByteArray(Charsets.UTF_8)
                            val out = client.getOutputStream()
                            val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\nAccess-Control-Allow-Origin: *\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                            out.write(hdr.toByteArray(Charsets.UTF_8))
                            out.write(bytes)
                            out.flush()
                        }
                        runCatching { client.close() }
                    }, "FrontierHqLanClient").start()
                }
            }, "FrontierHqLanAccept").apply { isDaemon = true }.start()
            true
        }.getOrDefault(false)
    }

    fun stopServer() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}

object V1900CommandSuite {

    const val DEFAULT_CLOUD_HQ_BASE_URL = "https://frontier-activities-hub-160011858577.us-east1.run.app"
    private const val ROOM_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val rng = SecureRandom()

    fun generateHqRoomCode(): String = buildString {
        append("HQ-")
        repeat(6) { append(ROOM_CHARS[rng.nextInt(ROOM_CHARS.length)]) }
    }

    fun generateHqRoomPin(): String = "%04d".format(Locale.US, 1000 + rng.nextInt(9000))

    fun nowClockLabel(): String =
        LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))

    // =========================================================================
    // 1. HYBRID ON-DEVICE / DETERMINISTIC ZERO-PII CHAIR CO-PILOT
    // =========================================================================

    fun scrubTextForZeroPiiAi(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"""), "[REDACTED-EMAIL]")
            .replace(Regex("""\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b"""), "[REDACTED-PHONE]")
            .replace(Regex("""\b\d{3}-\d{2}-\d{4}\b"""), "[REDACTED-ID]")
            .replace(
                Regex("""(?i)\b\d{1,5}\s+[A-Za-z0-9.\s]{2,24}\s(?:Street|St|Road|Rd|Avenue|Ave|Drive|Dr|Lane|Ln|Pike|Blvd)\b"""),
                "[VENUE-ADDRESS]",
            )
            .trim()
    }

    fun buildCoPilotRubricCompetition(
        activity: DistrictActivity?,
        customFocus: String = "",
    ): CustomCompetition {
        val cleanFocus = scrubTextForZeroPiiAi(customFocus)
        val baseTitle = when {
            cleanFocus.isNotBlank() -> "${cleanFocus.take(36)} Scorecard"
            activity != null -> "${activity.title} Station Scorecard"
            else -> "Frontier Skill Station Scorecard"
        }
        return CustomCompetition(
            id = "comp-ai-${System.currentTimeMillis()}",
            title = baseTitle,
            track = activity?.track ?: ActivityTrack.SCOUTS_BSA,
            linkedActivityId = activity?.id.orEmpty(),
            criteria = listOf(
                CustomCompCriterion("c1", "Technical Skill & Execution", 35),
                CustomCompCriterion("c2", "Patrol / Den Teamwork & Leadership", 25),
                CustomCompCriterion("c3", "SAFE / Scene Safety & Readiness", 20),
                CustomCompCriterion("c4", "Scout Spirit & Leave No Trace", 20),
            ),
            entries = emptyList(),
        )
    }

    fun generateChairCoPilotDraft(
        state: ActivitiesHubState,
        activity: DistrictActivity?,
        mode: String,
        customFocus: String = "",
        engineLabel: String = "Deterministic Offline Scouting Co-Pilot (Zero-PII)",
        today: LocalDate = LocalDate.now(),
    ): AiCoPilotDraft {
        val safeFocus = scrubTextForZeroPiiAi(customFocus)
        val title = activity?.title ?: "Frontier District Activity (${state.selectedCycleYear})"
        val track = activity?.track ?: ActivityTrack.SCOUTS_BSA
        val venue = activity?.venue?.ifBlank { "Hawk Mountain Scout Reservation (HMSR)" }
            ?: "Hawk Mountain Scout Reservation (HMSR)"
        val dateStr = activity?.targetDate?.ifBlank { "Date TBD (18-Month Horizon Check)" } ?: "Date TBD"
        val headcount = (activity?.expectedYouthForBudget ?: 60).coerceAtLeast(20)

        val md = when (mode) {
            AiCoPilotMode.STATION_RUBRIC -> buildString {
                appendLine("# 100-Point Station Judging Rubric: $title")
                appendLine("- **Track:** ${ActivityTrack.label(track)} • **Venue:** $venue • **Target Date:** $dateStr")
                if (safeFocus.isNotBlank()) appendLine("- **Station Focus:** $safeFocus")
                appendLine("- **Privacy Guardrail:** Score by Unit # & Patrol/Den/Craft ID only — strictly zero youth names.")
                appendLine()
                appendLine("## Scoring Breakdown (100 Points Total)")
                appendLine("1. **Technical Skill & Method Execution (35 pts):** Demonstrates Scouting America handbook technique accurately under time limit.")
                appendLine("2. **Patrol / Den Teamwork & Youth Leadership (25 pts):** Youth leader delegates roles clearly; every Scout participates without adult takeover.")
                appendLine("3. **SAFE & Scene Safety Check (20 pts):** Verifies scene hazards, PPE/eye protection, two-deep adult boundary, and equipment readiness.")
                appendLine("4. **Scout Spirit & Leave No Trace (20 pts):** Patrol yell/cheer, sportsmanship, and station left cleaner than found.")
                appendLine()
                appendLine("## Tie-Breaker & Chief Judge Protocol")
                appendLine("- **Primary Tie-Breaker:** Highest score in Criterion #1 (*Technical Skill & Execution*, 35 pts).")
                appendLine("- **Secondary Tie-Breaker:** Fastest elapsed station completion time (`MM:SS`) recorded on Pixel Watch 4.")
            }

            AiCoPilotMode.PACKING_AND_TOTES -> buildString {
                appendLine("# Quartermaster Tote & Logistics Plan: $title")
                appendLine("- **Scaled Headcount:** $headcount Scouts • **Venue:** $venue")
                if (safeFocus.isNotBlank()) appendLine("- **Special Gear Focus:** $safeFocus")
                appendLine()
                appendLine("## Recommended Tote Loadout")
                appendLine("- **Tote A — HQ & Check-In Canopy:** Printed Unit Roster (Unit #s only), cash/check transmittal envelope (`ext. 1212`), FRS/GMRS radios (`Ch 1 HQ`, `Ch 3 EMT`), extra sharpies, zip-ties, duct tape.")
                appendLine("- **Tote B — Health Officer & Weather Safety:** First-aid trauma kit, unexpired AED pads, 5-gal potable water igloos (${max(2, (headcount + 24) / 25)} coolers), shade canopy stakes, lightning 30m hold horn.")
                if (track == ActivityTrack.CUB_SCOUTS) {
                    appendLine("- **Tote C — Cub Track / Midway Ops:** Certified 5.00 oz inspection scale + calibration weight, pit repair graphite/glue station, lane masking tape, Den rotation signs.")
                } else {
                    appendLine("- **Tote C — Trail / Station Ops:** Station boundary flags, laminated 100-pt judge rubrics, moulage/props kit, orienteering punches, Leave No Trace trash bags.")
                }
                appendLine("- **Tote D — Recognition & Closeout:** Event patches (${(headcount * 1.10).roundToInt()} pcs incl. 10% buffer via Victoria Krott `ext. 1210`), unit ribbons, participation certificates.")
            }

            AiCoPilotMode.BUDGET_RISK_AUDIT -> {
                val fixed = activity?.fixedCostEstimate ?: 150.0
                val variable = activity?.perScoutVariableCost ?: 6.50
                val fee = activity?.feePerYouth ?: 0.0
                val breakEven = ActivitiesDomainLogic.computeBreakEvenFee(fixed, variable, headcount)
                buildString {
                    appendLine("# Zero-Deficit Fiscal & SAFE Risk Audit: $title")
                    appendLine("- **Assumed Attendance:** $headcount Youth • **Fixed Costs:** ${"$%.2f".format(fixed)} • **Per-Scout Variable:** ${"$%.2f".format(variable)}")
                    appendLine("- **Exact Break-Even:** ${"$%.2f".format(breakEven.exactBreakEvenPerScout)}/Scout • **Recommended (+10% Contingency):** ${"$%.2f".format(breakEven.recommendedFeeWithBuffer)}/Scout")
                    if (fee > 0.0) {
                        val delta = fee - breakEven.exactBreakEvenPerScout
                        appendLine("- **Current Published Fee (${"$%.2f".format(fee)}):** ${if (delta >= 0) "SURPLUS +${"$%.2f".format(delta)}/Scout ✓" else "DEFICIT RISK ${"$%.2f".format(delta)}/Scout — Raise fee or trim fixed cost!"}")
                    } else {
                        appendLine("- **Action Needed:** Set Youth Fee to at least **${"$%.2f".format(breakEven.recommendedFeeWithBuffer)}** before sending registration setup to Abby Wertman (`ext. 1233`).")
                    }
                    appendLine()
                    appendLine("## Top Council & SAFE Preflight Mitigations")
                    appendLine("1. **45-Day Patch & Award Artwork Cutoff:** Lock patch count with Victoria Krott (`ext. 1210`) early to avoid rush freight.")
                    appendLine("2. **Facility / COI Filing:** Confirm HMSR reservation or non-council COI via Cole Mitchell (`ext. 1218`).")
                    appendLine("3. **Accounting Transmittal:** Submit itemized receipts & gate transmittal to Linda Preston (`ext. 1212`) within 5 business days.")
                }
            }

            AiCoPilotMode.COMMITTEE_MINUTES -> {
                val lockedCount = state.activities.count {
                    it.track != ActivityTrack.DAY_CAMP && it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED
                }
                val confirmedTeam = state.teamMembers.count {
                    it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
                }
                buildString {
                    appendLine("# Frontier District Activities Chair Briefing ($today)")
                    appendLine("- **Prepared By:** ${state.profile.name} (${state.profile.roleTitle}) • ${state.profile.districtName}")
                    appendLine("- **Leadership Distribution:** Randy Harders (Chair), Mandy Hinkel (Vice-Chair), Abby Wertman (DE `ext. 1233`), Andrew Rimby (Commissioner)")
                    if (safeFocus.isNotBlank()) appendLine("- **Special Agenda Topic:** $safeFocus")
                    appendLine()
                    appendLine("## 1. 18-Month Horizon & Calendar Status")
                    appendLine("- **Council-Locked District Dates:** $lockedCount locked • Focused Event: **$title** ($dateStr @ $venue).")
                    appendLine("## 2. Ad-Hoc Support Team & Volunteer Pipeline")
                    appendLine("- **Confirmed / Appointed Support Team:** $confirmedTeam active adult volunteers (${state.teamMembers.size} total tracked).")
                    appendLine("## 3. 2-Minute Roundtable Unit Call-to-Action")
                    appendLine("- Ask every Pack & Troop representative to lock unit headcounts 14 days out and lend 1 adult judge or station helper for a single half-day shift.")
                }
            }

            else -> buildString {
                appendLine("# Theme, Scenario & Run-of-Show Concept: $title")
                appendLine("- **Program Track:** ${ActivityTrack.label(track)} • **Venue:** $venue • **Date:** $dateStr")
                if (safeFocus.isNotBlank()) appendLine("- **Creative Brief:** $safeFocus")
                appendLine()
                appendLine("## Narrative Hook & Scout Spirit Challenge")
                if (track == ActivityTrack.CUB_SCOUTS) {
                    appendLine("- **Frontier Trailblazer Midway:** Dens rotate through 25-minute hands-on stations with 5-minute passing bells, earning instant Passport stamps toward their rank adventure.")
                } else if (track == ActivityTrack.DAY_CAMP) {
                    appendLine("- **5-Day Frontier Expedition:** Daily morning flag opener, color-coded Den-Walker loops, 30-minute Heat-Index hydration bells, and Friday family closing campfire.")
                } else {
                    appendLine("- **Backcountry Patrol Dispatch:** Patrols check in at HQ (`Ch 1`) with emergency sled/daypack gear, navigate 4–6 timed tactical stations, and earn bonus points for youth-led communication.")
                }
                appendLine()
                appendLine("## Suggested Event-Day Run-of-Show Skeleton")
                appendLine("- **07:30 AM:** Support Team & Health Officer radio check (`Ch 1 HQ` / `Ch 3 EMT`) + SAFE range walk.")
                appendLine("- **08:15 AM:** Unit Leader single-table gate check-in (aggregate Youth/Adult headcount & two-deep verification).")
                appendLine("- **08:50 AM:** Opening Flag Ceremony, Safety & 30m Thunder-Hold Briefing.")
                appendLine("- **09:05 AM:** Morning Station Rotations / Heats (tracked via Android 16 Lock-Screen Command Pill & Watch 4 Tile).")
                appendLine("- **12:15 PM:** Lunch / Cracker-Barrel & Chief Judge score audit.")
                appendLine("- **01:30 PM:** Finals / Closing Awards, Leave No Trace sweep & patch release.")
            }
        }

        return AiCoPilotDraft(
            id = "ai-${System.currentTimeMillis()}",
            mode = mode,
            activityId = activity?.id.orEmpty(),
            activityTitle = title,
            promptFocus = safeFocus,
            outputMarkdown = md.trim(),
            engineLabel = engineLabel,
            createdAtLabel = "$today ${nowClockLabel()}",
        )
    }

    fun generateChairCoPilotPdf(
        context: Context,
        state: ActivitiesHubState,
        draft: AiCoPilotDraft,
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(217, 119, 6) }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            textSize = 9.5f
        }
        val h2P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 37, 48)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
        }

        canvas.drawRect(0f, 0f, 612f, 74f, navy)
        canvas.drawRect(0f, 71f, 612f, 74f, gold)
        canvas.drawText("FRONTIER DISTRICT • CHAIR AI CO-PILOT BRIEFING (v19.0)", 32f, 30f, titleP)
        canvas.drawText(
            "${AiCoPilotMode.label(draft.mode)} • ${draft.activityTitle} • ${draft.engineLabel}",
            32f,
            48f,
            subP,
        )
        canvas.drawText(
            "Prepared for ${state.profile.name} (${state.profile.districtName} • ${state.profile.councilName}) • Zero-PII Verified",
            32f,
            63f,
            subP,
        )

        var y = 100f
        draft.outputMarkdown.lines().forEach { rawLine ->
            if (y > 748f) return@forEach
            val line = rawLine.trim()
            if (line.isBlank()) {
                y += 7f
                return@forEach
            }
            val isHeading = line.startsWith("#")
            val clean = line.removePrefix("###").removePrefix("##").removePrefix("#").replace("**", "").trim()
            val paint = if (isHeading) h2P else bodyP
            val wrapped = wrapPdfText(clean, paint, 546f)
            wrapped.forEach { seg ->
                if (y <= 752f) {
                    canvas.drawText(seg, 32f, y, paint)
                    y += if (isHeading) 16f else 13.5f
                }
            }
            if (isHeading) y += 3f
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_CoPilot_Brief_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // =========================================================================
    // 2. REAL-TIME MULTI-DEVICE HQ COMMAND ROOM (CLOUD SSE/REST + HOTSPOT LAN)
    // =========================================================================

    fun createHqPulse(
        config: HqCommandRoomConfig,
        pulseKind: String,
        summary: String,
        payload: JSONObject = JSONObject(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): HqRoomPulse = HqRoomPulse(
        id = "hqp-$nowEpochMs-${(100 + rng.nextInt(899))}",
        roomCode = config.roomCode,
        senderRole = config.myRole,
        senderLabel = config.myDeviceLabel.ifBlank { HqRoomRole.label(config.myRole) },
        pulseKind = pulseKind,
        summary = scrubTextForZeroPiiAi(summary),
        payloadJson = payload.toString(),
        timestampLabel = nowClockLabel(),
        epochMs = nowEpochMs,
    )

    fun applyHqRoomPulseToState(
        state: ActivitiesHubState,
        pulse: HqRoomPulse,
    ): ActivitiesHubState {
        if (state.hqCommandRoom.recentPulses.any { it.id == pulse.id }) {
            return state
        }
        val payload = runCatching { JSONObject(pulse.payloadJson) }.getOrDefault(JSONObject())
        var next = state

        when (pulse.pulseKind) {
            "GATE_UNIT_CHECKIN" -> {
                val unitLabel = payload.optString("unitLabel", "").trim()
                val youth = payload.optInt("youthCount", 0).coerceAtLeast(0)
                val adults = payload.optInt("adultCount", 0).coerceAtLeast(0)
                val actId = payload.optString("activityId", "")
                if (unitLabel.isNotBlank()) {
                    val targetAct = next.activities.firstOrNull { it.id == actId }
                        ?: next.activities.firstOrNull { it.cycleYear == next.selectedCycleYear }
                    val existingUnit = next.frontierUnits.firstOrNull {
                        it.unitLabel.equals(unitLabel, ignoreCase = true)
                    }
                    val unitId = existingUnit?.id ?: "unit-hq-${unitLabel.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-")}"
                    val nextUnits = if (existingUnit == null) {
                        next.frontierUnits + DistrictUnitEntry(
                            id = unitId,
                            unitLabel = unitLabel,
                            unitType = if (unitLabel.startsWith("Troop", ignoreCase = true)) "TROOP" else "PACK",
                        )
                    } else next.frontierUnits

                    val nextCheckIns = next.derbyAndCheckIn.unitCheckIns
                        .filterNot { it.unitLabel.equals(unitLabel, ignoreCase = true) && (targetAct == null || it.activityId == targetAct.id) } +
                        UnitEventCheckIn(
                            id = "uci-${pulse.epochMs}",
                            activityId = targetAct?.id.orEmpty(),
                            unitLabel = unitLabel,
                            youthCount = youth,
                            adultCount = adults,
                            paidVerified = true,
                            twoDeepVerified = adults >= 2,
                        )
                    val nextActs = next.activities.map { a ->
                        if (targetAct != null && a.id == targetAct.id) {
                            val actCheckIns = nextCheckIns.filter { it.activityId == a.id }
                            a.copy(
                                unitParticipation = a.unitParticipation + (unitId to UnitParticipationStage.CHECKED_IN),
                                checkedInUnits = actCheckIns.size,
                                checkedInYouth = actCheckIns.sumOf { it.youthCount },
                                checkedInAdults = actCheckIns.sumOf { it.adultCount },
                            )
                        } else a
                    }
                    next = next.copy(
                        frontierUnits = nextUnits,
                        activities = nextActs,
                        derbyAndCheckIn = next.derbyAndCheckIn.copy(unitCheckIns = nextCheckIns),
                    )
                }
            }

            "DERBY_SCALE_PASS" -> {
                val carNum = payload.optString("carNumber", "").trim()
                val unitLabel = payload.optString("unitLabel", "Pack").trim()
                val weightOz = payload.optDouble("weightOz", 5.00).coerceIn(0.5, 9.99)
                if (carNum.isNotBlank()) {
                    val existingCars = next.derbyAndCheckIn.derbyCars
                    val updatedCars = if (existingCars.any { it.carNumber == carNum }) {
                        existingCars.map {
                            if (it.carNumber == carNum) it.copy(weightOz = weightOz, passedInspection = weightOz <= 5.00) else it
                        }
                    } else {
                        existingCars + DerbyCarEntry(
                            id = "car-${pulse.epochMs}",
                            carNumber = carNum,
                            unitLabel = unitLabel,
                            rankLabel = "District",
                            weightOz = weightOz,
                            passedInspection = weightOz <= 5.00,
                        )
                    }
                    val nextPit = next.derbyPitQueue.filterNot { it.carNumber == carNum }
                    next = next.copy(
                        derbyAndCheckIn = next.derbyAndCheckIn.copy(
                            derbyCars = updatedCars,
                            carsPassedInspection = updatedCars.count { it.passedInspection },
                        ),
                        derbyPitQueue = nextPit,
                    )
                }
            }

            "PIT_REPAIR_QUEUE" -> {
                val carNum = payload.optString("carNumber", "").trim()
                val unitLabel = payload.optString("unitLabel", "Pack").trim()
                val weightOz = payload.optDouble("weightOz", 5.12)
                val issue = payload.optString("issueNote", "Over 5.00 oz — trim weight at Pit Table")
                if (carNum.isNotBlank()) {
                    val item = DerbyPitRepairItem(
                        id = "pit-${pulse.epochMs}",
                        carNumber = carNum,
                        unitLabel = unitLabel,
                        measuredWeightOz = weightOz,
                        defectTags = listOf(DerbyPitDefectTag.OVER_WEIGHT_5OZ),
                        status = DerbyPitStatus.IN_PIT_REPAIR,
                        pitNotes = issue,
                        updatedAtLabel = pulse.timestampLabel,
                        updatedAtEpochMs = pulse.epochMs,
                    )
                    next = next.copy(
                        derbyPitQueue = listOf(item) + next.derbyPitQueue.filterNot { it.carNumber == carNum },
                    )
                }
            }

            "ADVANCE_ROTATION" -> {
                val slots = V400CommandSuite.generateStationRotationGrid(next.rotationConfig)
                val total = max(1, slots.size)
                val targetPeriod = payload.optInt(
                    "periodNumber",
                    (next.rotationConfig.activePeriodNumber % total) + 1,
                ).coerceIn(1, total)
                next = next.copy(
                    rotationConfig = next.rotationConfig.copy(activePeriodNumber = targetPeriod),
                    liveCommandPill = if (next.liveCommandPill.isActive) {
                        next.liveCommandPill.copy(
                            headlineLabel = "Period $targetPeriod/$total Active",
                            startedEpochMs = pulse.epochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        )
                    } else next.liveCommandPill,
                )
            }

            "WEATHER_HOLD" -> {
                val active = payload.optBoolean("active", true)
                next = next.copy(
                    derbyAndCheckIn = next.derbyAndCheckIn.copy(
                        lastWeatherHoldEpochMs = if (active) (pulse.epochMs.takeIf { it > 0L } ?: System.currentTimeMillis()) else 0L,
                    ),
                )
            }

            "PARKING_STATUS" -> {
                val lotStatus = payload.optString("status", ParkingTrafficStatus.OVERFLOW_FIELD_ACTIVE)
                next = next.copy(
                    parkingTraffic = next.parkingTraffic.copy(status = lotStatus),
                )
            }
        }

        val mergedPulses = (listOf(pulse) + next.hqCommandRoom.recentPulses.filterNot { it.id == pulse.id }).take(40)
        val distinctRoles = mergedPulses.map { "${it.senderRole}:${it.senderLabel}" }.toSet().size.coerceAtLeast(1)
        return next.copy(
            hqCommandRoom = next.hqCommandRoom.copy(
                connectedPeerCount = max(next.hqCommandRoom.connectedPeerCount, distinctRoles),
                recentPulses = mergedPulses,
            ),
        )
    }

    suspend fun postPulseToCloudOrLanRoom(
        config: HqCommandRoomConfig,
        pulse: HqRoomPulse,
        cloudBaseUrl: String = DEFAULT_CLOUD_HQ_BASE_URL,
    ): Boolean = withContext(Dispatchers.IO) {
        V1900LanHotspotServer.recordOutgoingPulse(pulse)
        var delivered = false
        val bodyJson = JSONObject()
            .put("pin", config.roomPin)
            .put("pulse", encodeHqPulseJson(pulse))
            .toString()
        val bytes = bodyJson.toByteArray(Charsets.UTF_8)

        if (config.cloudSyncEnabled && config.roomCode.isNotBlank()) {
            val cloudOk = runCatching {
                val codeEnc = URLEncoder.encode(config.roomCode.trim().uppercase(Locale.US), "UTF-8")
                val conn = (URL("${cloudBaseUrl.trimEnd('/')}/api/hq-room/$codeEnc/events").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4500
                    readTimeout = 4500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    conn.outputStream.use { it.write(bytes) }
                    conn.responseCode in 200..299
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(false)
            if (cloudOk) delivered = true
        }

        if (config.lanHostAddress.isNotBlank()) {
            val lanTarget = config.lanHostAddress.trim().let {
                if (it.startsWith("http://") || it.startsWith("https://")) it.trimEnd('/')
                else if (it.contains(":")) "http://$it"
                else "http://$it:${V1900LanHotspotServer.DEFAULT_PORT}"
            }
            val lanOk = runCatching {
                val conn = (URL("$lanTarget/hq-pulse").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2500
                    readTimeout = 2500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    conn.outputStream.use { it.write(bytes) }
                    conn.responseCode in 200..299
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(false)
            if (lanOk) delivered = true
        }
        delivered
    }

    suspend fun fetchPulsesFromCloudOrLanRoom(
        config: HqCommandRoomConfig,
        cloudBaseUrl: String = DEFAULT_CLOUD_HQ_BASE_URL,
    ): Pair<Int, List<HqRoomPulse>> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<HqRoomPulse>()
        var peerCount = 1

        if (config.cloudSyncEnabled && config.roomCode.isNotBlank()) {
            runCatching {
                val codeEnc = URLEncoder.encode(config.roomCode.trim().uppercase(Locale.US), "UTF-8")
                val pinEnc = URLEncoder.encode(config.roomPin.trim(), "UTF-8")
                val conn = (URL("${cloudBaseUrl.trimEnd('/')}/api/hq-room/$codeEnc/snapshot?pin=$pinEnc").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4500
                    readTimeout = 4500
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val txt = conn.inputStream.bufferedReader().use { it.readText() }
                        val obj = JSONObject(txt)
                        peerCount = max(peerCount, obj.optInt("connectedClients", 1))
                        val arr = obj.optJSONArray("pulses") ?: obj.optJSONArray("events")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val po = arr.optJSONObject(i) ?: continue
                                collected.add(decodeHqPulseJson(po))
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

        if (config.lanHostAddress.isNotBlank()) {
            val lanTarget = config.lanHostAddress.trim().let {
                if (it.startsWith("http://") || it.startsWith("https://")) it.trimEnd('/')
                else if (it.contains(":")) "http://$it"
                else "http://$it:${V1900LanHotspotServer.DEFAULT_PORT}"
            }
            runCatching {
                val conn = (URL("$lanTarget/hq-snapshot").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 2500
                    readTimeout = 2500
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val txt = conn.inputStream.bufferedReader().use { it.readText() }
                        val obj = JSONObject(txt)
                        val arr = obj.optJSONArray("pulses")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val po = arr.optJSONObject(i) ?: continue
                                val p = decodeHqPulseJson(po)
                                if (collected.none { it.id == p.id }) collected.add(p)
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

        peerCount to collected.sortedBy { it.epochMs }
    }

    // =========================================================================
    // 3. INTERACTIVE OFFLINE GEOJSON / GPX CAMP & TRAIL MAP ENGINE
    // =========================================================================

    fun buildHmsrPresetTrailPack(): OfflineTrailMapConfig {
        val wps = listOf(
            TrailWaypoint("wp-hmsr-hq", "HMSR Camp Office & Event HQ", TrailWaypointCategory.HQ, 40.6350, -76.0280, 760, "Ch 1 HQ • Check-In Canopy"),
            TrailWaypoint("wp-hmsr-med", "Health Lodge & EMT Post", TrailWaypointCategory.MEDICAL, 40.6358, -76.0268, 772, "Ch 3 Medical • AED On-Site"),
            TrailWaypoint("wp-hmsr-dh", "Main Dining Hall Storm Shelter", TrailWaypointCategory.SHELTER, 40.6365, -76.0276, 780, "Hard-top lightning hold shelter"),
            TrailWaypoint("wp-hmsr-parade", "Parade Field & Yukon Town 1", TrailWaypointCategory.YUKON_TOWN, 40.6373, -76.0292, 785, "Opening Flag & Sled Inspection"),
            TrailWaypoint("wp-hmsr-range", "Archery & Rifle Range Gate", TrailWaypointCategory.RANGE, 40.6386, -76.0315, 812, "SAFE Range RSO Sign-Off Required"),
            TrailWaypoint("wp-hmsr-lake", "Waterfront & Fishing Pier", TrailWaypointCategory.ORIENTEERING, 40.6338, -76.0252, 735, "Orienteering Control #4 / Angler Check"),
            TrailWaypoint("wp-hmsr-ems", "Route 895 Emergency EMS Gate", TrailWaypointCategory.EMS_GATE, 40.6326, -76.0296, 728, "Keep clear 24/7 for EMS ingress"),
        )
        val mainLoop = TrailPolyline(
            id = "tr-hmsr-klondike",
            name = "HMSR Klondike & Camporee Main Loop",
            colorHex = "#34D399",
            points = listOf(
                TrailLatLon(40.6350, -76.0280),
                TrailLatLon(40.6365, -76.0276),
                TrailLatLon(40.6373, -76.0292),
                TrailLatLon(40.6386, -76.0315),
                TrailLatLon(40.6361, -76.0301),
                TrailLatLon(40.6338, -76.0252),
                TrailLatLon(40.6350, -76.0280),
            ),
        )
        return OfflineTrailMapConfig(
            venueTitle = "Hawk Mountain Scout Reservation (HMSR)",
            magneticDeclinationDeg = -11.5,
            observerLat = 40.6350,
            observerLon = -76.0280,
            activeTargetWaypointId = "wp-hmsr-parade",
            waypoints = wps,
            trails = listOf(mainLoop),
        )
    }

    fun computeGeodesicBearingAndDistance(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double,
        magneticDeclinationDeg: Double = -11.5,
    ): GeodesicBearingResult {
        val rMeters = 6_371_000.0
        val phi1 = Math.toRadians(fromLat)
        val phi2 = Math.toRadians(toLat)
        val dPhi = Math.toRadians(toLat - fromLat)
        val dLam = Math.toRadians(toLon - fromLon)

        val a = sin(dPhi / 2).pow(2) + cos(phi1) * cos(phi2) * sin(dLam / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        val meters = rMeters * c
        val yards = (meters * 1.0936133).roundToInt()
        val miles = meters / 1609.344

        val y = sin(dLam) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLam)
        val trueBrg = ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).roundToInt() % 360
        // Magnetic Bearing = True Bearing - West Declination (-11.5° => +11.5° magnetic)
        val magBrg = (((trueBrg - magneticDeclinationDeg) % 360.0 + 360.0) % 360.0).roundToInt() % 360
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val card = dirs[((magBrg + 22.5) / 45.0).toInt() % 8]
        val distText = if (yards >= 1760) "%.2f mi (%d yd)".format(Locale.US, miles, yards) else "$yards yd"

        return GeodesicBearingResult(
            distanceMeters = meters,
            distanceYards = yards,
            distanceMiles = miles,
            trueBearingDeg = trueBrg,
            magneticBearingDeg = magBrg,
            cardinalDirection = card,
            summaryLabel = "${magBrg}°M $card ($trueBrg°T) • $distText",
        )
    }

    fun parseGeoJsonTrailMap(
        rawJson: String,
        baseConfig: OfflineTrailMapConfig = OfflineTrailMapConfig(),
    ): OfflineTrailMapConfig {
        val root = JSONObject(rawJson)
        val features = root.optJSONArray("features") ?: JSONArray()
        val newWps = baseConfig.waypoints.toMutableList()
        val newTrails = baseConfig.trails.toMutableList()

        for (i in 0 until features.length()) {
            val feat = features.optJSONObject(i) ?: continue
            val geom = feat.optJSONObject("geometry") ?: continue
            val props = feat.optJSONObject("properties") ?: JSONObject()
            val gType = geom.optString("type", "")
            val name = scrubTextForZeroPiiAi(
                props.optString("name", "").ifBlank { props.optString("title", "Waypoint ${i + 1}") },
            )
            if (gType.equals("Point", ignoreCase = true)) {
                val coords = geom.optJSONArray("coordinates") ?: continue
                if (coords.length() >= 2) {
                    val lon = coords.optDouble(0, 0.0)
                    val lat = coords.optDouble(1, 0.0)
                    val elevFt = if (coords.length() >= 3) (coords.optDouble(2, 0.0) * 3.28084).roundToInt() else props.optInt("elevationFt", 0)
                    val cat = props.optString("category", TrailWaypointCategory.YUKON_TOWN).uppercase(Locale.US)
                        .let { if (it in TrailWaypointCategory.ordered) it else TrailWaypointCategory.YUKON_TOWN }
                    newWps.add(
                        TrailWaypoint(
                            id = "wp-gj-${System.currentTimeMillis()}-$i",
                            name = name,
                            category = cat,
                            lat = lat,
                            lon = lon,
                            elevationFt = elevFt,
                            notes = scrubTextForZeroPiiAi(props.optString("notes", props.optString("description", ""))),
                        ),
                    )
                }
            } else if (gType.equals("LineString", ignoreCase = true)) {
                val coords = geom.optJSONArray("coordinates") ?: continue
                val pts = buildList {
                    for (j in 0 until coords.length()) {
                        val pt = coords.optJSONArray(j) ?: continue
                        if (pt.length() >= 2) {
                            add(TrailLatLon(lat = pt.optDouble(1, 0.0), lon = pt.optDouble(0, 0.0)))
                        }
                    }
                }
                if (pts.size >= 2) {
                    newTrails.add(
                        TrailPolyline(
                            id = "tr-gj-${System.currentTimeMillis()}-$i",
                            name = name.ifBlank { "Trail ${newTrails.size + 1}" },
                            colorHex = props.optString("stroke", "#34D399").ifBlank { "#34D399" },
                            points = pts,
                        ),
                    )
                }
            }
        }

        val firstHq = newWps.firstOrNull { it.category == TrailWaypointCategory.HQ } ?: newWps.firstOrNull()
        return baseConfig.copy(
            observerLat = firstHq?.lat ?: baseConfig.observerLat,
            observerLon = firstHq?.lon ?: baseConfig.observerLon,
            activeTargetWaypointId = baseConfig.activeTargetWaypointId.ifBlank { newWps.lastOrNull()?.id.orEmpty() },
            waypoints = newWps,
            trails = newTrails,
        )
    }

    fun exportTrailMapToGeoJson(config: OfflineTrailMapConfig): String {
        val features = JSONArray()
        config.waypoints.forEach { wp ->
            features.put(
                JSONObject().apply {
                    put("type", "Feature")
                    put(
                        "properties",
                        JSONObject().apply {
                            put("id", wp.id)
                            put("name", wp.name)
                            put("category", wp.category)
                            put("elevationFt", wp.elevationFt)
                            put("notes", wp.notes)
                        },
                    )
                    put(
                        "geometry",
                        JSONObject().apply {
                            put("type", "Point")
                            put("coordinates", JSONArray().put(wp.lon).put(wp.lat))
                        },
                    )
                },
            )
        }
        config.trails.forEach { tr ->
            features.put(
                JSONObject().apply {
                    put("type", "Feature")
                    put(
                        "properties",
                        JSONObject().apply {
                            put("id", tr.id)
                            put("name", tr.name)
                            put("stroke", tr.colorHex)
                        },
                    )
                    put(
                        "geometry",
                        JSONObject().apply {
                            put("type", "LineString")
                            put(
                                "coordinates",
                                JSONArray().apply {
                                    tr.points.forEach { pt -> put(JSONArray().put(pt.lon).put(pt.lat)) }
                                },
                            )
                        },
                    )
                },
            )
        }
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("name", config.venueTitle)
            .put("features", features)
            .toString(2)
    }

    fun parseGpxTrailMap(
        rawXml: String,
        baseConfig: OfflineTrailMapConfig = OfflineTrailMapConfig(),
    ): OfflineTrailMapConfig {
        val newWps = baseConfig.waypoints.toMutableList()
        val newTrails = baseConfig.trails.toMutableList()

        val wptRegex = Regex("""(?is)<wpt\b[^>]*lat=["']([+-]?\d+(?:\.\d+)?)["'][^>]*lon=["']([+-]?\d+(?:\.\d+)?)["'][^>]*>(.*?)</wpt>""")
        val nameRegex = Regex("""(?is)<name>(.*?)</name>""")
        val descRegex = Regex("""(?is)<desc>(.*?)</desc>""")
        val typeRegex = Regex("""(?is)<type>(.*?)</type>""")

        wptRegex.findAll(rawXml).forEachIndexed { idx, m ->
            val lat = m.groupValues[1].toDoubleOrNull() ?: return@forEachIndexed
            val lon = m.groupValues[2].toDoubleOrNull() ?: return@forEachIndexed
            val body = m.groupValues[3]
            val name = scrubTextForZeroPiiAi(nameRegex.find(body)?.groupValues?.getOrNull(1)?.trim() ?: "GPX Waypoint ${idx + 1}")
            val desc = scrubTextForZeroPiiAi(descRegex.find(body)?.groupValues?.getOrNull(1)?.trim().orEmpty())
            val rawCat = typeRegex.find(body)?.groupValues?.getOrNull(1)?.trim()?.uppercase(Locale.US).orEmpty()
            val cat = if (rawCat in TrailWaypointCategory.ordered) rawCat else TrailWaypointCategory.ORIENTEERING
            newWps.add(
                TrailWaypoint(
                    id = "wp-gpx-${System.currentTimeMillis()}-$idx",
                    name = name,
                    category = cat,
                    lat = lat,
                    lon = lon,
                    notes = desc,
                ),
            )
        }

        val trkRegex = Regex("""(?is)<trk\b[^>]*>(.*?)</trk>""")
        val trkPtRegex = Regex("""(?is)<trkpt\b[^>]*lat=["']([+-]?\d+(?:\.\d+)?)["'][^>]*lon=["']([+-]?\d+(?:\.\d+)?)["']""")
        trkRegex.findAll(rawXml).forEachIndexed { idx, tm ->
            val tbody = tm.groupValues[1]
            val tName = scrubTextForZeroPiiAi(nameRegex.find(tbody)?.groupValues?.getOrNull(1)?.trim() ?: "GPX Trail ${idx + 1}")
            val pts = trkPtRegex.findAll(tbody).mapNotNull { pm ->
                val lat = pm.groupValues[1].toDoubleOrNull() ?: return@mapNotNull null
                val lon = pm.groupValues[2].toDoubleOrNull() ?: return@mapNotNull null
                TrailLatLon(lat, lon)
            }.toList()
            if (pts.size >= 2) {
                newTrails.add(
                    TrailPolyline(
                        id = "tr-gpx-${System.currentTimeMillis()}-$idx",
                        name = tName,
                        points = pts,
                    ),
                )
            }
        }

        return baseConfig.copy(
            activeTargetWaypointId = baseConfig.activeTargetWaypointId.ifBlank { newWps.lastOrNull()?.id.orEmpty() },
            waypoints = newWps,
            trails = newTrails,
        )
    }

    fun exportTrailMapToGpx(config: OfflineTrailMapConfig): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<gpx version="1.1" creator="FrontierActivitiesHub-v19.0" xmlns="http://www.topografix.com/GPX/1/1">""")
        appendLine("  <metadata><name>${escapeXml(config.venueTitle)}</name></metadata>")
        config.waypoints.forEach { wp ->
            appendLine("""  <wpt lat="${"%.6f".format(Locale.US, wp.lat)}" lon="${"%.6f".format(Locale.US, wp.lon)}">""")
            appendLine("    <name>${escapeXml(wp.name)}</name>")
            appendLine("    <type>${escapeXml(wp.category)}</type>")
            if (wp.notes.isNotBlank()) appendLine("    <desc>${escapeXml(wp.notes)}</desc>")
            appendLine("  </wpt>")
        }
        config.trails.forEach { tr ->
            appendLine("  <trk>")
            appendLine("    <name>${escapeXml(tr.name)}</name>")
            appendLine("    <trkseg>")
            tr.points.forEach { pt ->
                appendLine("""      <trkpt lat="${"%.6f".format(Locale.US, pt.lat)}" lon="${"%.6f".format(Locale.US, pt.lon)}" />""")
            }
            appendLine("    </trkseg>")
            appendLine("  </trk>")
        }
        appendLine("</gpx>")
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun generateOfflineCampTrailMapPdf(
        context: Context,
        state: ActivitiesHubState,
    ): File {
        val cfg = state.offlineTrailMap
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(792, 612, 1).create() // Landscape Vector Map Sheet
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(217, 119, 6) }
        val mapBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 248, 245) }
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 224, 214)
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val trailP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(5, 150, 105)
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        val pinP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(180, 83, 9) }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            textSize = 9.5f
        }
        val boldP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.5f
        }

        canvas.drawRect(0f, 0f, 792f, 64f, navy)
        canvas.drawRect(0f, 61f, 792f, 64f, gold)
        canvas.drawText("FRONTIER DISTRICT • OFFLINE VECTOR CAMP & TRAIL MAP", 28f, 27f, titleP)
        canvas.drawText(
            "${cfg.venueTitle} • Declination ${cfg.magneticDeclinationDeg}° (${if (cfg.magneticDeclinationDeg < 0) "West" else "East"}) • HQ (${"%.4f".format(Locale.US, cfg.observerLat)}, ${"%.4f".format(Locale.US, cfg.observerLon)})",
            28f,
            46f,
            subP,
        )

        val mapRect = RectF(28f, 80f, 470f, 576f)
        canvas.drawRoundRect(mapRect, 10f, 10f, mapBg)
        canvas.drawRoundRect(mapRect, 10f, 10f, gridP)

        for (g in 1..4) {
            val gx = mapRect.left + (mapRect.width() * g / 5f)
            val gy = mapRect.top + (mapRect.height() * g / 5f)
            canvas.drawLine(gx, mapRect.top, gx, mapRect.bottom, gridP)
            canvas.drawLine(mapRect.left, gy, mapRect.right, gy, gridP)
        }

        // Compass Rose top-right of map box
        canvas.drawText("N ↑ (${cfg.magneticDeclinationDeg}°M)", mapRect.right - 88f, mapRect.top + 20f, boldP)

        val allLats = cfg.waypoints.map { it.lat } + cfg.trails.flatMap { t -> t.points.map { it.lat } } + cfg.observerLat
        val allLons = cfg.waypoints.map { it.lon } + cfg.trails.flatMap { t -> t.points.map { it.lon } } + cfg.observerLon
        val minLat = (allLats.minOrNull() ?: 40.630) - 0.0008
        val maxLat = (allLats.maxOrNull() ?: 40.640) + 0.0008
        val minLon = (allLons.minOrNull() ?: -76.033) - 0.0008
        val maxLon = (allLons.maxOrNull() ?: -76.023) + 0.0008

        fun projectX(lon: Double): Float {
            val ratio = ((lon - minLon) / (maxLon - minLon).coerceAtLeast(0.0001)).toFloat().coerceIn(0f, 1f)
            return mapRect.left + 24f + ratio * (mapRect.width() - 48f)
        }

        fun projectY(lat: Double): Float {
            val ratio = ((lat - minLat) / (maxLat - minLat).coerceAtLeast(0.0001)).toFloat().coerceIn(0f, 1f)
            return mapRect.bottom - 24f - ratio * (mapRect.height() - 48f)
        }

        cfg.trails.forEach { tr ->
            if (tr.points.size >= 2) {
                val path = Path()
                tr.points.forEachIndexed { idx, pt ->
                    val px = projectX(pt.lon)
                    val py = projectY(pt.lat)
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, trailP)
            }
        }

        cfg.waypoints.forEachIndexed { idx, wp ->
            val px = projectX(wp.lat.let { wp.lon })
            val py = projectY(wp.lat)
            pinP.color = when (wp.category) {
                TrailWaypointCategory.MEDICAL, TrailWaypointCategory.EMS_GATE -> Color.rgb(220, 38, 38)
                TrailWaypointCategory.HQ, TrailWaypointCategory.SHELTER -> Color.rgb(11, 37, 48)
                else -> Color.rgb(180, 83, 9)
            }
            canvas.drawCircle(px, py, 5.5f, pinP)
            canvas.drawText("#${idx + 1} ${wp.name.take(18)}", (px + 8f).coerceAtMost(mapRect.right - 95f), py + 3f, rowP)
        }

        // Right-hand Geodesic Bearing & Waypoint Coordinate Table
        var ty = 94f
        canvas.drawText("WAYPOINT & MAGNETIC COMPASS TABLE (FROM HQ)", 486f, ty, boldP)
        ty += 16f
        if (cfg.waypoints.isEmpty()) {
            canvas.drawText("No waypoints plotted yet. Add pins or load GeoJSON/GPX.", 486f, ty, rowP)
        } else {
            cfg.waypoints.take(18).forEachIndexed { idx, wp ->
                val brg = computeGeodesicBearingAndDistance(
                    cfg.observerLat,
                    cfg.observerLon,
                    wp.lat,
                    wp.lon,
                    cfg.magneticDeclinationDeg,
                )
                canvas.drawText(
                    "#${idx + 1} ${wp.name.take(26)} [${wp.category}]",
                    486f,
                    ty,
                    boldP,
                )
                ty += 12f
                canvas.drawText(
                    "   ${"%.4f".format(Locale.US, wp.lat)}, ${"%.4f".format(Locale.US, wp.lon)} • ${brg.summaryLabel}",
                    486f,
                    ty,
                    rowP,
                )
                ty += 15f
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_Offline_Trail_Map_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // =========================================================================
    // 6. SMART DOCUMENT & VENDOR INVOICE ML KIT OCR TABLE IMPORTER
    // =========================================================================

    private val MONTH_LOOKUP = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
    )

    fun parseSmartDocumentOcrTable(
        rawText: String,
        today: LocalDate = LocalDate.now(),
    ): ParsedSmartDocTable {
        val cleanLines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val vendor = cleanLines.firstOrNull { line ->
            !line.startsWith("invoice", ignoreCase = true) &&
                !line.startsWith("receipt", ignoreCase = true) &&
                !line.startsWith("date", ignoreCase = true) &&
                line.any { it.isLetter() }
        }?.let { scrubTextForZeroPiiAi(it).take(48) } ?: "Vendor / Flyer Import"

        val extractedDates = mutableListOf<SmartDocDateEntry>()
        val isoRegex = Regex("""\b(202[6-9]|203[0-5])-(\d{2})-(\d{2})\b""")
        val slashRegex = Regex("""\b(\d{1,2})/(\d{1,2})/(202[6-9]|203[0-5]|\d{2})\b""")
        val monthNameRegex = Regex("""(?i)\b(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\s+(\d{1,2})(?:st|nd|rd|th)?,?\s*(202[6-9]|203[0-5])?\b""")

        cleanLines.forEach { ln ->
            var matchedIso = ""
            isoRegex.find(ln)?.let { matchedIso = it.value }
            if (matchedIso.isBlank()) {
                slashRegex.find(ln)?.let { m ->
                    val mo = m.groupValues[1].toIntOrNull() ?: 1
                    val da = m.groupValues[2].toIntOrNull() ?: 1
                    val yrRaw = m.groupValues[3].toIntOrNull() ?: today.year
                    val yr = if (yrRaw < 100) 2000 + yrRaw else yrRaw
                    if (mo in 1..12 && da in 1..31) {
                        matchedIso = "%04d-%02d-%02d".format(Locale.US, yr, mo, da)
                    }
                }
            }
            if (matchedIso.isBlank()) {
                monthNameRegex.find(ln)?.let { m ->
                    val mo = MONTH_LOOKUP[m.groupValues[1].take(3).lowercase(Locale.US)] ?: 1
                    val da = m.groupValues[2].toIntOrNull() ?: 1
                    val yr = m.groupValues[3].toIntOrNull() ?: today.year
                    if (da in 1..31) {
                        matchedIso = "%04d-%02d-%02d".format(Locale.US, yr, mo, da)
                    }
                }
            }
            if (matchedIso.isNotBlank() && extractedDates.none { it.isoDate == matchedIso }) {
                val label = scrubTextForZeroPiiAi(
                    ln.replace(matchedIso, "").replace(Regex("""^[-•:\s]+"""), "").trim(),
                ).ifBlank { vendor }
                extractedDates.add(SmartDocDateEntry(isoDate = matchedIso, title = label.take(60)))
            }
        }

        val invoiceDate = extractedDates.firstOrNull()?.isoDate ?: today.toString()
        val lineItems = mutableListOf<SmartDocLineItem>()
        var explicitTotal = 0.0
        val moneyLineRegex = Regex("""^(.+?)\s+\$?\s*(\d{1,5}(?:,\d{3})*\.\d{2})\s*$""")
        val qtyPrefixRegex = Regex("""^(\d{1,4})\s*[xX@]\s*(.+)$""")

        cleanLines.forEach { ln ->
            val m = moneyLineRegex.find(ln) ?: return@forEach
            val rawDesc = m.groupValues[1].trim().trimEnd('.', ':', '-')
            val amount = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return@forEach
            if (amount <= 0.0) return@forEach
            val lower = rawDesc.lowercase(Locale.US)
            if (
                lower == "total" || lower.endsWith(" total") || lower.startsWith("total ") ||
                lower.contains("grand total") || lower.contains("amount due") || lower.contains("balance due")
            ) {
                explicitTotal = max(explicitTotal, amount)
                return@forEach
            }
            if (lower == "subtotal" || lower == "sub-total" || lower == "tax" || lower == "sales tax") {
                return@forEach
            }
            val qMatch = qtyPrefixRegex.find(rawDesc)
            val qty = qMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val desc = scrubTextForZeroPiiAi(qMatch?.groupValues?.getOrNull(2)?.trim() ?: rawDesc).take(64)
            val cat = when {
                lower.contains("patch") || lower.contains("trophy") || lower.contains("ribbon") || lower.contains("medal") -> "Patches/Awards"
                lower.contains("camp") || lower.contains("pavilion") || lower.contains("rental") || lower.contains("coi") -> "Venue/COI"
                lower.contains("bandage") || lower.contains("gauze") || lower.contains("splint") || lower.contains("first aid") -> "Medical/Moulage"
                lower.contains("broth") || lower.contains("cocoa") || lower.contains("coffee") || lower.contains("donut") || lower.contains("food") -> "Hospitality"
                else -> "Program Supplies"
            }
            lineItems.add(
                SmartDocLineItem(
                    description = desc,
                    quantity = qty,
                    unitPrice = if (qty > 0) amount / qty.toDouble() else amount,
                    lineTotal = amount,
                    category = cat,
                ),
            )
        }

        val tasks = mutableListOf<String>()
        val taskPrefixRegex = Regex("""^(?:[-*•]|\[\s*\]|\d+[.)])\s*(.{6,90})$""")
        cleanLines.forEach { ln ->
            if (moneyLineRegex.matches(ln)) return@forEach
            val tm = taskPrefixRegex.find(ln)
            val candidate = when {
                tm != null -> tm.groupValues[1]
                ln.contains("deadline", ignoreCase = true) ||
                    ln.contains("submit", ignoreCase = true) ||
                    ln.contains("reserve", ignoreCase = true) ||
                    ln.contains("confirm", ignoreCase = true) ||
                    ln.contains("bring", ignoreCase = true) -> ln
                else -> ""
            }.let { scrubTextForZeroPiiAi(it) }
            if (candidate.length >= 6 && tasks.none { it.equals(candidate, ignoreCase = true) }) {
                tasks.add(candidate.take(88))
            }
        }

        val sumItems = lineItems.sumOf { it.lineTotal }
        return ParsedSmartDocTable(
            vendorOrSource = vendor,
            invoiceDate = invoiceDate,
            lineItems = lineItems,
            detectedTotal = if (sumItems > 0.0) sumItems else explicitTotal,
            extractedDates = extractedDates,
            extractedChecklistTasks = tasks.take(12),
            rawLineCount = cleanLines.size,
        )
    }

    fun importSmartDocIntoState(
        state: ActivitiesHubState,
        parsed: ParsedSmartDocTable,
        targetActivityId: String,
        importExpenses: Boolean = true,
        importDates: Boolean = true,
        importTasks: Boolean = true,
    ): Pair<ActivitiesHubState, String> {
        val now = System.currentTimeMillis()
        var next = state
        val targetAct = next.activities.firstOrNull { it.id == targetActivityId }
            ?: next.activities.firstOrNull { it.cycleYear == next.selectedCycleYear }

        var addedExpenses = 0
        if (importExpenses && parsed.lineItems.isNotEmpty()) {
            val newEntries = parsed.lineItems.mapIndexed { idx, li ->
                ExpenseLedgerItem(
                    id = "exp-ocr-$now-$idx",
                    activityId = targetAct?.id.orEmpty(),
                    date = parsed.invoiceDate,
                    category = li.category,
                    description = if (li.quantity > 1) "${li.quantity}x ${li.description}" else li.description,
                    payee = parsed.vendorOrSource,
                    amount = li.lineTotal,
                    receiptRef = "OCR-v19",
                )
            }
            addedExpenses = newEntries.size
            next = next.copy(expenseLedger = newEntries + next.expenseLedger)
        }

        var addedTasks = 0
        if (importTasks && parsed.extractedChecklistTasks.isNotEmpty()) {
            if (targetAct != null) {
                val extraTasks = parsed.extractedChecklistTasks.mapIndexed { idx, t ->
                    ChecklistTask(id = "chk-ocr-$now-$idx", title = t, done = false)
                }
                addedTasks = extraTasks.size
                next = next.copy(
                    activities = next.activities.map { a ->
                        if (a.id == targetAct.id) a.copy(checklist = a.checklist + extraTasks) else a
                    },
                )
            } else {
                val extraActions = parsed.extractedChecklistTasks.mapIndexed { idx, t ->
                    CommitteeActionItem(
                        id = "act-ocr-$now-$idx",
                        title = t,
                        ownerLabel = state.profile.name,
                        dueDate = parsed.invoiceDate,
                    )
                }
                addedTasks = extraActions.size
                next = next.copy(actionItems = extraActions + next.actionItems)
            }
        }

        var updatedDateNote = ""
        if (importDates && parsed.extractedDates.isNotEmpty() && targetAct != null && targetAct.targetDate.isBlank()) {
            val firstIso = parsed.extractedDates.first().isoDate
            next = next.copy(
                activities = next.activities.map { a ->
                    if (a.id == targetAct.id) a.copy(targetDate = firstIso) else a
                },
            )
            updatedDateNote = " • Set event date $firstIso"
        }

        val summary = "Imported $addedExpenses ledger item(s) (${"$%.2f".format(parsed.detectedTotal)}) & $addedTasks playbook task(s)$updatedDateNote"
        return next to summary
    }

    // =========================================================================
    // 7. 48-HOUR PRE-EVENT "DRESS REHEARSAL" 25-POINT READINESS SIMULATOR
    // =========================================================================

    fun runDressRehearsalSimulator(
        state: ActivitiesHubState,
        activity: DistrictActivity?,
        today: LocalDate = LocalDate.now(),
    ): DressRehearsalReport {
        val title = activity?.title ?: "Frontier District Next Event (${state.selectedCycleYear})"
        val safeSet = activity?.safePreflightChecks?.toSet().orEmpty()
        val confirmedVolunteers = state.teamMembers.filter {
            it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
        }
        val activeTotes = state.gearTotes
        val expiringTotes = V1100CommandSuite.evaluateGearToteExpirations(activeTotes, today)
            .count { it.tone == HorizonVerdictTone.URGENT }

        fun mk(
            id: String,
            pillar: String,
            checkTitle: String,
            status: String,
            detail: String,
            fix: String = "",
        ) = DressRehearsalCheck(id, pillar, checkTitle, status, detail, fix)

        val checks = mutableListOf<DressRehearsalCheck>()

        // PILLAR 1: GOVERNANCE & CALENDAR (5 Gates)
        val hasDate = !activity?.targetDate.isNullOrBlank()
        checks.add(
            mk(
                "g1", "1. Governance & Horizon", "Target Event Date Assigned",
                if (hasDate) "PASS" else "HOLD",
                if (hasDate) "Scheduled for ${activity?.targetDate}" else "No target ISO date set on focused activity",
                "Assign target date in Stage 1 -> Plan & Schedule.",
            ),
        )
        val isLocked = activity?.track == ActivityTrack.DAY_CAMP ||
            activity?.dateLockStatus == DateLockStatus.COUNCIL_LOCKED
        checks.add(
            mk(
                "g2", "1. Governance & Horizon", "18-Month Council Date Lock",
                when {
                    isLocked -> "PASS"
                    activity?.dateLockStatus == DateLockStatus.PROPOSED_TO_COUNCIL -> "WARN"
                    else -> "HOLD"
                },
                if (isLocked) "Council Activities Committee locked ✓" else "Date status: ${DateLockStatus.label(activity?.dateLockStatus.orEmpty())}",
                "Confirm date lock with Abby Wertman (ext. 1233) & Council Activities Committee.",
            ),
        )
        val hasVenue = !activity?.venue.isNullOrBlank()
        checks.add(
            mk(
                "g3", "1. Governance & Horizon", "Venue & Rain-Backup Assigned",
                if (hasVenue) "PASS" else "HOLD",
                if (hasVenue) "Venue: ${activity?.venue}" else "Venue blank on activity record",
                "Set HMSR camp site or community facility + rain backup.",
            ),
        )
        val hasFacilityOrCoi = state.facilityRequests.any {
            (activity == null || it.activityId == activity.id || it.activityId.isBlank()) &&
                it.status == FacilityRequestStatus.CONFIRMED
        } || (activity?.venue?.contains("HMSR", ignoreCase = true) == true && "permit-coi" in safeSet)
        checks.add(
            mk(
                "g4", "1. Governance & Horizon", "HMSR Reservation / Non-Council COI Confirmed",
                if (hasFacilityOrCoi) "PASS" else "WARN",
                if (hasFacilityOrCoi) "Facility reservation / COI verified ✓" else "No confirmed Facility/COI packet linked yet",
                "Verify camp permit or COI with Cole Mitchell (ext. 1218).",
            ),
        )
        val promoReady = activity != null && activity.promoStage != PromoStage.NOT_STARTED
        checks.add(
            mk(
                "g5", "1. Governance & Horizon", "Roundtable & Ambassador Promo Dispatched",
                if (promoReady) "PASS" else "WARN",
                if (promoReady) "Promo stage: ${PromoStage.label(activity?.promoStage.orEmpty())}" else "Promo stage still Not Started",
                "Send blurb & registration link to District Ambassador & Roundtable.",
            ),
        )

        // PILLAR 2: SAFE, NCAP & CREDENTIALS (5 Gates)
        val twoDeepOk = "safe-supervision" in safeSet || confirmedVolunteers.size >= 2
        checks.add(
            mk(
                "s1", "2. SAFE, NCAP & Credentials", "Two-Deep 21+ Leadership & Supervision",
                if (twoDeepOk) "PASS" else "HOLD",
                if (twoDeepOk) "${confirmedVolunteers.size} confirmed Support Team adult(s) + SAFE Supervision" else "Fewer than 2 confirmed Support Team adults / SAFE check unchecked",
                "Confirm at least 2 registered YPT-current 21+ leaders.",
            ),
        )
        val expiredYpt = confirmedVolunteers.count { m ->
            ActivitiesDomainLogic.parseIsoDate(m.yptExpirationDate)?.isBefore(today) == true
        }
        checks.add(
            mk(
                "s2", "2. SAFE, NCAP & Credentials", "Support Team YPT Currency Audit",
                if (expiredYpt == 0 && confirmedVolunteers.isNotEmpty()) "PASS" else if (expiredYpt > 0) "HOLD" else "WARN",
                if (expiredYpt > 0) "$expiredYpt confirmed volunteer(s) show expired YPT!" else "Zero expired YPT dates among confirmed volunteers",
                "Renew any expired YPT before event check-in.",
            ),
        )
        val hasMedOfficer = "permit-emt" in safeSet || confirmedVolunteers.any { m ->
            m.roleTitle.contains("EMT", ignoreCase = true) ||
                m.roleTitle.contains("Medic", ignoreCase = true) ||
                m.roleTitle.contains("Health", ignoreCase = true) ||
                m.credentialTags.any { it.contains("EMT", true) || it.contains("RN", true) || it.contains("WFA", true) }
        }
        checks.add(
            mk(
                "s3", "2. SAFE, NCAP & Credentials", "Qualified Event Health Officer / EMT Designated",
                if (hasMedOfficer) "PASS" else "HOLD",
                if (hasMedOfficer) "Health Officer / Ch 3 Medical post designated ✓" else "No Health Officer / EMT tagged or checked in SAFE preflight",
                "Designate an EMT/RN/MD/WFA Health Officer on Ch 3 Medical.",
            ),
        )
        val hasEap = state.eapCards.isNotEmpty() || "permit-radio" in safeSet
        checks.add(
            mk(
                "s4", "2. SAFE, NCAP & Credentials", "Emergency Action Plan (EAP) & Hospital Escalation",
                if (hasEap) "PASS" else "WARN",
                if (hasEap) "EAP / Radio Escalation verified ✓" else "No 1-page EAP card saved yet",
                "Generate 1-page Venue EAP & EMS Route Card in Stage 2.",
            ),
        )
        val ncapEval = V1830CommandSuite.evaluateNcapReadiness(state.ncapReadiness)
        val overnightOk = activity?.isOvernightEvent != true && activity?.track != ActivityTrack.DAY_CAMP ||
            "permit-stca" in safeSet || ncapEval.pctReady >= 80
        checks.add(
            mk(
                "s5", "2. SAFE, NCAP & Credentials", "Overnight / Day Camp NCAP & STCA Check",
                if (overnightOk) "PASS" else "WARN",
                if (activity?.isOvernightEvent == true || activity?.track == ActivityTrack.DAY_CAMP) {
                    "NCAP Vault ${ncapEval.pctReady}% ready"
                } else "Single-day district event (no overnight STCA required) ✓",
                "Verify 5-yr STCA certificate & Cole/Andrew Nam sign-off (ext. 1218 / 1225).",
            ),
        )

        // PILLAR 3: FIELD OPS, MAPS & RUBRICS (5 Gates)
        val rosCount = activity?.runOfShow?.size ?: 0
        checks.add(
            mk(
                "f1", "3. Field Ops, Maps & Rubrics", "Minute-by-Minute Run-of-Show Timeline",
                if (rosCount >= 3) "PASS" else "WARN",
                if (rosCount >= 3) "$rosCount timed Run-of-Show blocks ready ✓" else "Only $rosCount Run-of-Show block(s) configured",
                "Add or generate Run-of-Show blocks (Co-Pilot or Playbook Cloner).",
            ),
        )
        val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
        checks.add(
            mk(
                "f2", "3. Field Ops, Maps & Rubrics", "Station Rotation Bell Matrix",
                if (slots.isNotEmpty()) "PASS" else "WARN",
                "${slots.size} rotation period(s) × ${state.rotationConfig.blockMinutes}m blocks",
                "Configure station names & block duration in Rotation Matrix.",
            ),
        )
        val mapReady = state.offlineTrailMap.waypoints.isNotEmpty() || state.venueMapPins.isNotEmpty()
        checks.add(
            mk(
                "f3", "3. Field Ops, Maps & Rubrics", "Offline Vector Trail / Venue Map Plotted",
                if (mapReady) "PASS" else "WARN",
                if (mapReady) "${state.offlineTrailMap.waypoints.size} GPS waypoints & ${state.venueMapPins.size} pins cached offline ✓" else "No offline GPS trail waypoints or venue pins plotted yet",
                "Load GeoJSON/GPX or HMSR preset in Offline Vector Trail Map.",
            ),
        )
        val scoringReady = state.customCompetitions.isNotEmpty() ||
            state.firstAidMeet.scenarios.isNotEmpty() ||
            state.derbyAndCheckIn.rankHeats.isNotEmpty()
        checks.add(
            mk(
                "f4", "3. Field Ops, Maps & Rubrics", "Scoring Rubrics / Heat Brackets Armed",
                if (scoringReady) "PASS" else "WARN",
                "Scorecards & tie-breakers armed (${state.customCompetitions.size} custom rubrics)",
                "Adopt a 100-pt rubric from Chair AI Co-Pilot if needed.",
            ),
        )
        val hqRoomReady = state.hqCommandRoom.roomCode.isNotBlank() || state.publicEventBoard.boardCode.isNotBlank()
        checks.add(
            mk(
                "f5", "3. Field Ops, Maps & Rubrics", "Multi-Device HQ Room / Live Board Code Ready",
                if (hqRoomReady) "PASS" else "WARN",
                if (hqRoomReady) "HQ Room ${state.hqCommandRoom.roomCode.ifBlank { state.publicEventBoard.boardCode }} ready" else "No Multi-Device HQ Room code generated yet",
                "Generate an HQ-XXXXXX Room Code for Gate, Scale & Judges.",
            ),
        )

        // PILLAR 4: WEATHER, HYDRATION & SHELTER (5 Gates)
        val safeAssess = "safe-assessment" in safeSet && "safe-equipment" in safeSet
        checks.add(
            mk(
                "w1", "4. Weather, Hydration & Shelter", "SAFE Hazard & Weather Backup Assessment",
                if (safeAssess) "PASS" else "WARN",
                if (safeAssess) "SAFE Assessment & Equipment/Environment verified ✓" else "Check SAFE Assessment & Equipment items after site walk",
                "Complete SAFE site hazard & weather backup walk.",
            ),
        )
        val shelterZones = state.shelterRollCalls.isNotEmpty() ||
            state.offlineTrailMap.waypoints.any { it.category == TrailWaypointCategory.SHELTER }
        checks.add(
            mk(
                "w2", "4. Weather, Hydration & Shelter", "Hard-Topped 30m Lightning Hold Shelter Mapped",
                if (shelterZones) "PASS" else "WARN",
                if (shelterZones) "Hard-top shelter roll-call / GPS pin mapped ✓" else "Map hard-top shelter pin or sync unit shelter roll-call",
                "Add a SHELTER waypoint or sync Shelter Roll-Call roster.",
            ),
        )
        val hydEval = V1830CommandSuite.evaluateHeatIndexHydrationTier(
            state.hydrationBellConfig.observedTempF,
            state.hydrationBellConfig.observedHumidityPct,
        )
        checks.add(
            mk(
                "w3", "4. Weather, Hydration & Shelter", "Heat-Index / Wind-Chill Hydration Cadence",
                "PASS",
                "${hydEval.badge} (${state.hydrationBellConfig.intervalMinutes}m water bell interval)",
            ),
        )
        checks.add(
            mk(
                "w4", "4. Weather, Hydration & Shelter", "Parking & EMS Ingress Traffic Plan",
                "PASS",
                "Lot status: ${state.parkingTraffic.status} • Keep EMS gate clear",
            ),
        )
        val regUnits = activity?.unitParticipation?.values?.count {
            it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
        } ?: state.frontierUnits.size
        checks.add(
            mk(
                "w5", "4. Weather, Hydration & Shelter", "Registered Unit Roster Ready for Gate Check-In",
                if (regUnits > 0) "PASS" else "WARN",
                if (regUnits > 0) "$regUnits Frontier unit(s) staged for 1-tap gate arrival" else "0 units marked Registered on focused event",
                "Mark registered Packs/Troops so Gate & Shelter Roll-Call auto-populate.",
            ),
        )

        // PILLAR 5: TOTES, PATCHES & ZERO-DEFICIT FISCAL (5 Gates)
        val totesHealthy = activeTotes.isNotEmpty() && expiringTotes == 0
        checks.add(
            mk(
                "t1", "5. Totes & Zero-Deficit Fiscal", "Quartermaster Gear Totes & AED/Med Dates",
                when {
                    expiringTotes > 0 -> "HOLD"
                    activeTotes.isNotEmpty() -> "PASS"
                    else -> "WARN"
                },
                when {
                    expiringTotes > 0 -> "$expiringTotes tote(s) have expired medical/calibration dates!"
                    activeTotes.isNotEmpty() -> "${activeTotes.size} tote(s) tracked • 0 expired medical items ✓"
                    else -> "No gear totes logged yet"
                },
                "Inspect totes & replace any expired first-aid/calibration items.",
            ),
        )
        val overdueLoans = state.gearLoans.count { !it.isReturned && it.isOverdue(today) }
        checks.add(
            mk(
                "t2", "5. Totes & Zero-Deficit Fiscal", "Borrowed District Gear Returned to HQ",
                if (overdueLoans == 0) "PASS" else "WARN",
                if (overdueLoans == 0) "0 overdue borrowed gear items ✓" else "$overdueLoans loaned gear item(s) overdue for return!",
                "Recall overdue district gear before trailer load-out.",
            ),
        )
        val loadReady = state.vehicleLoadManifest.isNotEmpty() || activeTotes.any {
            it.status == GearToteStatus.STAGED || it.status == GearToteStatus.ON_SITE
        }
        checks.add(
            mk(
                "t3", "5. Totes & Zero-Deficit Fiscal", "Trailer / Vehicle Load Manifest Staged",
                if (loadReady) "PASS" else "WARN",
                if (loadReady) "Load manifest / staged totes verified ✓" else "No trailer load manifest items staged yet",
                "Stage totes in Trailer & Vehicle Load Manifest.",
            ),
        )
        val patchReady = state.procurementItems.any { it.status == ProcurementStatus.ORDERED || it.status == ProcurementStatus.IN_TOTE } ||
            state.carryoverCredits.isNotEmpty()
        checks.add(
            mk(
                "t4", "5. Totes & Zero-Deficit Fiscal", "Patches, Ribbons & Recognition Stock (ext. 1210)",
                if (patchReady) "PASS" else "WARN",
                if (patchReady) "Recognition patches/awards ordered or in tote ✓" else "No ordered patch/award line item logged yet",
                "Confirm patch count with Victoria Krott (Scout Shop ext. 1210).",
            ),
        )
        val feeOk = if (activity != null && (activity.fixedCostEstimate > 0.0 || activity.perScoutVariableCost > 0.0)) {
            val be = ActivitiesDomainLogic.computeBreakEvenFee(
                activity.fixedCostEstimate,
                activity.perScoutVariableCost,
                activity.expectedYouthForBudget.coerceAtLeast(10),
            )
            activity.feePerYouth >= be.exactBreakEvenPerScout
        } else true
        checks.add(
            mk(
                "t5", "5. Totes & Zero-Deficit Fiscal", "Zero-Deficit Break-Even Youth Fee Verification",
                if (feeOk) "PASS" else "HOLD",
                if (feeOk) "Event budget meets zero-deficit break-even policy ✓" else "Published youth fee is below break-even cost!",
                "Adjust youth fee or costs in Budget Simulator (Linda Preston ext. 1212).",
            ),
        )

        val passCount = checks.count { it.status == "PASS" }
        val warnCount = checks.count { it.status == "WARN" }
        val holdCount = checks.count { it.status == "HOLD" }
        val scorePct = (((passCount * 1.0 + warnCount * 0.5) / checks.size.coerceAtLeast(1)) * 100.0).roundToInt()

        val (verdict, badge, tone) = when {
            holdCount > 0 -> Triple("HOLD", "🛑 HOLD ($holdCount Blocker${if (holdCount == 1) "" else "s"} • $scorePct%)", HorizonVerdictTone.URGENT)
            warnCount > 3 -> Triple("ACTION_NEEDED", "⚠️ ACTION NEEDED ($warnCount Punch Items • $scorePct%)", HorizonVerdictTone.WARN)
            else -> Triple("GO", "🟢 GO FOR LAUNCH ($passCount/${checks.size} Gates • $scorePct%)", HorizonVerdictTone.GOOD)
        }

        return DressRehearsalReport(
            activityTitle = title,
            verdict = verdict,
            verdictBadge = badge,
            tone = tone,
            passCount = passCount,
            warnCount = warnCount,
            holdCount = holdCount,
            totalChecks = checks.size,
            readinessScorePct = scorePct,
            checks = checks,
        )
    }

    fun generateDressRehearsalPdf(
        context: Context,
        state: ActivitiesHubState,
        report: DressRehearsalReport,
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(217, 119, 6) }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            textSize = 9.5f
        }
        val rowBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.2f
        }

        canvas.drawRect(0f, 0f, 612f, 70f, navy)
        canvas.drawRect(0f, 67f, 612f, 70f, gold)
        canvas.drawText("FRONTIER DISTRICT • 48-HOUR DRESS REHEARSAL FLIGHT CHECK", 28f, 28f, titleP)
        canvas.drawText("${report.activityTitle} • ${report.verdictBadge}", 28f, 46f, subP)
        canvas.drawText(
            "Chair: ${state.profile.name} • PASS ${report.passCount} • WARN ${report.warnCount} • HOLD ${report.holdCount}",
            28f,
            60f,
            subP,
        )

        var y = 90f
        var lastPillar = ""
        report.checks.forEach { chk ->
            if (y > 760f) return@forEach
            if (chk.pillar != lastPillar) {
                lastPillar = chk.pillar
                rowBold.color = Color.rgb(11, 37, 48)
                canvas.drawText(chk.pillar.uppercase(Locale.US), 28f, y, rowBold)
                y += 13f
            }
            val tag = when (chk.status) {
                "PASS" -> "[PASS]"
                "HOLD" -> "[HOLD]"
                else -> "[WARN]"
            }
            rowBold.color = when (chk.status) {
                "PASS" -> Color.rgb(5, 122, 85)
                "HOLD" -> Color.rgb(185, 28, 28)
                else -> Color.rgb(180, 83, 9)
            }
            canvas.drawText("$tag ${chk.title}", 32f, y, rowBold)
            canvas.drawText("— ${chk.detail.take(62)}", 245f, y, rowSub)
            y += 12f
            if (chk.status != "PASS" && chk.actionFix.isNotBlank()) {
                canvas.drawText("   Fix: ${chk.actionFix.take(92)}", 36f, y, rowSub)
                y += 11f
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_48Hr_Dress_Rehearsal_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun wrapPdfText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var cur = words.first()
        for (i in 1 until words.size) {
            val cand = "$cur ${words[i]}"
            if (paint.measureText(cand) <= maxWidth) {
                cur = cand
            } else {
                lines.add(cur)
                cur = words[i]
            }
        }
        lines.add(cur)
        return lines
    }

    // =========================================================================
    // JSON ENCODE / DECODE CODECS (1:1 PARITY WITH WEB v19.0.0)
    // =========================================================================

    fun encodeAiCoPilotDraftsArray(list: List<AiCoPilotDraft>): JSONArray = JSONArray().apply {
        list.take(30).forEach { d ->
            put(
                JSONObject().apply {
                    put("id", d.id)
                    put("mode", d.mode)
                    put("activityId", d.activityId)
                    put("activityTitle", d.activityTitle)
                    put("promptFocus", d.promptFocus)
                    put("outputMarkdown", d.outputMarkdown)
                    put("engineLabel", d.engineLabel)
                    put("createdAtLabel", d.createdAtLabel)
                },
            )
        }
    }

    fun decodeAiCoPilotDraftsArray(arr: JSONArray?): List<AiCoPilotDraft> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    AiCoPilotDraft(
                        id = o.optString("id", "ai-$i"),
                        mode = o.optString("mode", AiCoPilotMode.SCENARIO_AND_THEME),
                        activityId = o.optString("activityId", ""),
                        activityTitle = o.optString("activityTitle", "Frontier District Program"),
                        promptFocus = o.optString("promptFocus", ""),
                        outputMarkdown = o.optString("outputMarkdown", ""),
                        engineLabel = o.optString("engineLabel", "Deterministic Offline Scouting Co-Pilot"),
                        createdAtLabel = o.optString("createdAtLabel", ""),
                    ),
                )
            }
        }
    }

    fun encodeHqPulseJson(p: HqRoomPulse): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("roomCode", p.roomCode)
        put("senderRole", p.senderRole)
        put("senderLabel", p.senderLabel)
        put("pulseKind", p.pulseKind)
        put("summary", p.summary)
        put("payloadJson", p.payloadJson)
        put("timestampLabel", p.timestampLabel)
        put("epochMs", p.epochMs)
    }

    fun decodeHqPulseJson(o: JSONObject): HqRoomPulse = HqRoomPulse(
        id = o.optString("id", "hqp-${System.currentTimeMillis()}"),
        roomCode = o.optString("roomCode", ""),
        senderRole = o.optString("senderRole", HqRoomRole.CHAIR_HQ),
        senderLabel = o.optString("senderLabel", "Chair HQ"),
        pulseKind = o.optString("pulseKind", "HEARTBEAT"),
        summary = o.optString("summary", ""),
        payloadJson = when {
            o.has("payloadJson") -> o.optString("payloadJson", "{}")
            o.optJSONObject("payload") != null -> o.optJSONObject("payload")!!.toString()
            else -> "{}"
        },
        timestampLabel = o.optString("timestampLabel", ""),
        epochMs = o.optLong("epochMs", 0L),
    )

    fun encodeHqCommandRoomJson(cfg: HqCommandRoomConfig): JSONObject = JSONObject().apply {
        put("roomCode", cfg.roomCode)
        put("roomPin", cfg.roomPin)
        put("isLive", cfg.isLive)
        put("myRole", cfg.myRole)
        put("myDeviceLabel", cfg.myDeviceLabel)
        put("cloudSyncEnabled", cfg.cloudSyncEnabled)
        put("lanHostAddress", cfg.lanHostAddress)
        put("connectedPeerCount", cfg.connectedPeerCount)
        put("recentPulses", JSONArray().apply { cfg.recentPulses.take(40).forEach { put(encodeHqPulseJson(it)) } })
    }

    fun decodeHqCommandRoomJson(o: JSONObject?): HqCommandRoomConfig {
        if (o == null) return HqCommandRoomConfig()
        val pulses = buildList {
            val arr = o.optJSONArray("recentPulses")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val po = arr.optJSONObject(i) ?: continue
                    add(decodeHqPulseJson(po))
                }
            }
        }
        return HqCommandRoomConfig(
            roomCode = o.optString("roomCode", ""),
            roomPin = o.optString("roomPin", ""),
            isLive = o.optBoolean("isLive", false),
            myRole = o.optString("myRole", HqRoomRole.CHAIR_HQ),
            myDeviceLabel = o.optString("myDeviceLabel", "Chad Pixel HQ"),
            cloudSyncEnabled = o.optBoolean("cloudSyncEnabled", true),
            lanHostAddress = o.optString("lanHostAddress", ""),
            connectedPeerCount = o.optInt("connectedPeerCount", 1).coerceAtLeast(1),
            recentPulses = pulses,
        )
    }

    fun encodeOfflineTrailMapJson(cfg: OfflineTrailMapConfig): JSONObject = JSONObject().apply {
        put("venueTitle", cfg.venueTitle)
        put("magneticDeclinationDeg", cfg.magneticDeclinationDeg)
        put("observerLat", cfg.observerLat)
        put("observerLon", cfg.observerLon)
        put("activeTargetWaypointId", cfg.activeTargetWaypointId)
        put(
            "waypoints",
            JSONArray().apply {
                cfg.waypoints.forEach { wp ->
                    put(
                        JSONObject().apply {
                            put("id", wp.id)
                            put("name", wp.name)
                            put("category", wp.category)
                            put("lat", wp.lat)
                            put("lon", wp.lon)
                            put("elevationFt", wp.elevationFt)
                            put("notes", wp.notes)
                        },
                    )
                }
            },
        )
        put(
            "trails",
            JSONArray().apply {
                cfg.trails.forEach { tr ->
                    put(
                        JSONObject().apply {
                            put("id", tr.id)
                            put("name", tr.name)
                            put("colorHex", tr.colorHex)
                            put(
                                "points",
                                JSONArray().apply {
                                    tr.points.forEach { pt ->
                                        put(JSONObject().put("lat", pt.lat).put("lon", pt.lon))
                                    }
                                },
                            )
                        },
                    )
                }
            },
        )
    }

    fun decodeOfflineTrailMapJson(o: JSONObject?): OfflineTrailMapConfig {
        if (o == null) return OfflineTrailMapConfig()
        val wps = buildList {
            val arr = o.optJSONArray("waypoints")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val wo = arr.optJSONObject(i) ?: continue
                    add(
                        TrailWaypoint(
                            id = wo.optString("id", "wp-$i"),
                            name = wo.optString("name", "Waypoint ${i + 1}"),
                            category = wo.optString("category", TrailWaypointCategory.YUKON_TOWN),
                            lat = wo.optDouble("lat", 40.6350),
                            lon = wo.optDouble("lon", -76.0280),
                            elevationFt = wo.optInt("elevationFt", 0),
                            notes = wo.optString("notes", ""),
                        ),
                    )
                }
            }
        }
        val trails = buildList {
            val arr = o.optJSONArray("trails")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val to = arr.optJSONObject(i) ?: continue
                    val pts = buildList {
                        val pa = to.optJSONArray("points")
                        if (pa != null) {
                            for (j in 0 until pa.length()) {
                                val po = pa.optJSONObject(j) ?: continue
                                add(TrailLatLon(po.optDouble("lat", 40.6350), po.optDouble("lon", -76.0280)))
                            }
                        }
                    }
                    add(
                        TrailPolyline(
                            id = to.optString("id", "tr-$i"),
                            name = to.optString("name", "Trail ${i + 1}"),
                            colorHex = to.optString("colorHex", "#34D399"),
                            points = pts,
                        ),
                    )
                }
            }
        }
        return OfflineTrailMapConfig(
            venueTitle = o.optString("venueTitle", "Hawk Mountain Scout Reservation (HMSR)"),
            magneticDeclinationDeg = o.optDouble("magneticDeclinationDeg", -11.5),
            observerLat = o.optDouble("observerLat", 40.6350),
            observerLon = o.optDouble("observerLon", -76.0280),
            activeTargetWaypointId = o.optString("activeTargetWaypointId", ""),
            waypoints = wps,
            trails = trails,
        )
    }

    fun encodeLiveCommandPillJson(cfg: LiveCommandPillConfig): JSONObject = JSONObject().apply {
        put("isActive", cfg.isActive)
        put("headlineLabel", cfg.headlineLabel)
        put("subStatusLabel", cfg.subStatusLabel)
        put("countdownMinutes", cfg.countdownMinutes)
        put("startedEpochMs", cfg.startedEpochMs)
        put("autoSyncRotation", cfg.autoSyncRotation)
    }

    fun decodeLiveCommandPillJson(o: JSONObject?): LiveCommandPillConfig {
        if (o == null) return LiveCommandPillConfig()
        return LiveCommandPillConfig(
            isActive = o.optBoolean("isActive", false),
            headlineLabel = o.optString("headlineLabel", ""),
            subStatusLabel = o.optString("subStatusLabel", ""),
            countdownMinutes = o.optInt("countdownMinutes", 25).coerceIn(1, 240),
            startedEpochMs = o.optLong("startedEpochMs", 0L),
            autoSyncRotation = o.optBoolean("autoSyncRotation", true),
        )
    }
}
