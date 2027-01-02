package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ChecklistTask
import com.chadgeist.frontieractivities.model.DateLockStatus
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.PromoStage
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ============================================================================
// v20.0.0 — WAVE 10 ★ MAJOR FLAGSHIP UPGRADE II ★ NATIVE PIXEL SUITE:
//   1. Hawk Mountain Council Multi-District & Joint-Camporee Federation Hub
//      (Frontier + Black Rock DE David McKeown ext. 1217 + Field Dir. Brennan
//       Malenovitch ext. 1224 + CEO / Outdoor Program Andrew Nam ext. 1225)
//   2. Zero-PII Public Event Micro-Site Publisher (?portal=<EVENT_SLUG>)
//   3. 1-Click "Roll Forward Full Year" Annual Program Blueprint Engine
//      (2027 -> 2028+ matching Nth weekday + AAR-Fix -> Checklist promotion)
//   4. Executive Year-in-Review Annual Report Publisher (Native Print PDF)
//   5. SHA-256 Verified .fahcapsule Vault & 10-Point Rolling Restore Checkpoints
//   6. Adaptive Dual-Pane "HQ War-Room" Command Desk (Foldables/Tablets/Phones)
//   7. Pixel Watch 4 v20 Full-Weekend Autonomous Offline Event-Director Mode
// ============================================================================

data class FederationSubCampAssignment(
    val id: String,
    val subCampName: String,
    val hostDistrict: String = "Frontier District",
    val leadOwner: String = "",
)

data class CouncilFederationHubConfig(
    val jointEventTitle: String = "",
    val jointTargetDate: String = "",
    val jointVenue: String = "Hawk Mountain Scout Reservation (HMSR)",
    val frontierExpectedYouth: Int = 90,
    val blackRockExpectedYouth: Int = 75,
    val councilAtLargeYouth: Int = 15,
    val sharedBudgetUsd: Double = 1800.0,
    val frontierCupPoints: Int = 0,
    val blackRockCupPoints: Int = 0,
    val subCampAssignments: List<FederationSubCampAssignment> = emptyList(),
    val portalSlug: String = "",
    val portalPublished: Boolean = false,
    val portalLinkedActivityId: String = "",
    val warRoomDualPaneEnabled: Boolean = false,
    val watchWeekendAutonomousLocked: Boolean = false,
)

data class FederationJointSplitReport(
    val frontierYouth: Int,
    val blackRockYouth: Int,
    val councilYouth: Int,
    val totalYouth: Int,
    val sharedBudgetUsd: Double,
    val perYouthCostUsd: Double,
    val frontierPct: Double,
    val blackRockPct: Double,
    val councilPct: Double,
    val frontierShareUsd: Double,
    val blackRockShareUsd: Double,
    val councilShareUsd: Double,
    val frontierCupPoints: Int,
    val blackRockCupPoints: Int,
    val cupLeaderBadge: String,
    val tone: HorizonVerdictTone,
)

data class RollingWorkspaceCheckpoint(
    val id: String,
    val createdAtIso: String,
    val label: String,
    val activityCount: Int,
    val unitCount: Int,
    val sha256Hex: String,
    val payloadJson: String,
)

data class FullYearRolloverOutcome(
    val createdCount: Int,
    val aarTasksFoldedCount: Int,
    val targetYear: Int,
    val updatedState: ActivitiesHubState,
    val summaryMessage: String,
)

data class ExecutiveYearInReviewReport(
    val cycleYear: Int,
    val eventCount: Int,
    val lockedCount: Int,
    val totalYouth: Int,
    val totalAdults: Int,
    val activeUnitsReached: Int,
    val totalTrackedUnits: Int,
    val grossIncome: Double,
    val totalExpenses: Double,
    val campershipOffsetUsd: Double,
    val netSurplus: Double,
    val isZeroDeficit: Boolean,
    val totalVolunteerHours: Int,
    val trashLbsRemoved: Double,
    val trailFeetCleared: Int,
    val events: List<DistrictActivity>,
)

data class CapsuleVerificationResult(
    val ok: Boolean,
    val sha256Hex: String = "",
    val label: String = "",
    val exportedAtIso: String = "",
    val restoredState: ActivitiesHubState? = null,
    val errorMessage: String = "",
)

object V2000CommandSuite {

    const val FAHCAPSULE_FORMAT_V20 = "FAHCAPSULE_SHA256_V20"

    val HOST_DISTRICTS = listOf(
        "Frontier District",
        "Black Rock District",
        "Council Outdoor Staff",
    )

    // =========================================================================
    // 1. HAWK MOUNTAIN COUNCIL MULTI-DISTRICT & JOINT-CAMPOREE FEDERATION HUB
    // =========================================================================

    fun computeFederationJointSplit(cfg: CouncilFederationHubConfig): FederationJointSplitReport {
        val fY = cfg.frontierExpectedYouth.coerceAtLeast(0)
        val brY = cfg.blackRockExpectedYouth.coerceAtLeast(0)
        val cY = cfg.councilAtLargeYouth.coerceAtLeast(0)
        val totalY = (fY + brY + cY).coerceAtLeast(1)
        val budget = cfg.sharedBudgetUsd.coerceAtLeast(0.0)

        val fPct = ((fY.toDouble() / totalY) * 1000.0).roundToInt() / 10.0
        val brPct = ((brY.toDouble() / totalY) * 1000.0).roundToInt() / 10.0
        val cPct = max(0.0, ((100.0 - fPct - brPct) * 10.0).roundToInt() / 10.0)

        val fUsd = ((budget * (fY.toDouble() / totalY)) * 100.0).roundToInt() / 100.0
        val brUsd = ((budget * (brY.toDouble() / totalY)) * 100.0).roundToInt() / 100.0
        val cUsd = max(0.0, ((budget - fUsd - brUsd) * 100.0).roundToInt() / 100.0)
        val perYouth = ((budget / totalY) * 100.0).roundToInt() / 100.0

        val fPts = cfg.frontierCupPoints.coerceAtLeast(0)
        val brPts = cfg.blackRockCupPoints.coerceAtLeast(0)
        val (badge, tone) = when {
            fPts == 0 && brPts == 0 -> "Council Cup Tied (0–0)" to HorizonVerdictTone.NEUTRAL
            fPts > brPts -> "🏆 Frontier Leads ($fPts–$brPts)" to HorizonVerdictTone.GOOD
            brPts > fPts -> "🏆 Black Rock Leads ($brPts–$fPts)" to HorizonVerdictTone.WARN
            else -> "🤝 Tied ($fPts–$brPts)" to HorizonVerdictTone.GOOD
        }

        return FederationJointSplitReport(
            frontierYouth = fY,
            blackRockYouth = brY,
            councilYouth = cY,
            totalYouth = totalY,
            sharedBudgetUsd = budget,
            perYouthCostUsd = perYouth,
            frontierPct = fPct,
            blackRockPct = brPct,
            councilPct = cPct,
            frontierShareUsd = fUsd,
            blackRockShareUsd = brUsd,
            councilShareUsd = cUsd,
            frontierCupPoints = fPts,
            blackRockCupPoints = brPts,
            cupLeaderBadge = badge,
            tone = tone,
        )
    }

    fun generateJointFederationCompactPdf(context: Context, state: ActivitiesHubState): File {
        val large = state.accessibilityAndCockpit.largePrintPdfEnabled
        val fed = state.councilFederation
        val split = computeFederationJointSplit(fed)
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
            textSize = if (large) 13.5f else 10.8f
        }

        canvas.drawRect(0f, 0f, 612f, 64f, navy)
        canvas.drawText("HAWK MOUNTAIN COUNCIL • MULTI-DISTRICT FEDERATION COMPACT", 24f, 28f, h1P)
        canvas.drawText(
            "${fed.jointEventTitle.ifBlank { "Joint Council Camporee & Championship" }} (${fed.jointTargetDate.ifBlank { "Date TBA" }})",
            24f,
            49f,
            h1P,
        )

        var y = 92f
        canvas.drawText("Council Partners: Abby Wertman (1233) • David McKeown (1217) • Brennan Malenovitch (1224) • Andrew Nam (1225)", 24f, y, bodyP)
        y += 28f
        canvas.drawText("1. Proportional District Turnout & Shared Budget Allocation ($${"%.2f".format(Locale.US, split.perYouthCostUsd)}/Scout)", 24f, y, secP)
        y += 22f
        canvas.drawText(
            "• Frontier District: ${split.frontierYouth} Youth (${split.frontierPct}%) -> $${"%.2f".format(Locale.US, split.frontierShareUsd)} | Cup: ${split.frontierCupPoints} pts",
            24f,
            y,
            bodyP,
        )
        y += 20f
        canvas.drawText(
            "• Black Rock District: ${split.blackRockYouth} Youth (${split.blackRockPct}%) -> $${"%.2f".format(Locale.US, split.blackRockShareUsd)} | Cup: ${split.blackRockCupPoints} pts",
            24f,
            y,
            bodyP,
        )
        y += 20f
        canvas.drawText(
            "• Council At-Large / Crews: ${split.councilYouth} Youth (${split.councilPct}%) -> $${"%.2f".format(Locale.US, split.councilShareUsd)}",
            24f,
            y,
            bodyP,
        )
        y += 28f
        canvas.drawText("2. Sub-Camp, Range & Station Ownership (${fed.subCampAssignments.size} Assigned)", 24f, y, secP)
        y += 22f
        if (fed.subCampAssignments.isEmpty()) {
            canvas.drawText("• Assign sub-camps, ranges & Yukon towns across Frontier and Black Rock in Event HQ.", 24f, y, bodyP)
        } else {
            fed.subCampAssignments.take(12).forEach { sc ->
                canvas.drawText("• ${sc.subCampName} -> ${sc.hostDistrict} (${sc.leadOwner.ifBlank { "District Lead" }})", 24f, y, bodyP)
                y += if (large) 21f else 18f
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "HMC_Multi_District_Federation_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // =========================================================================
    // 2. ZERO-PII PUBLIC EVENT MICRO-SITE PUBLISHER (?portal=<EVENT_SLUG>)
    // =========================================================================

    fun sanitizeEventPortalSlug(raw: String): String {
        val cleaned = raw.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-')
            .take(40)
        return cleaned.ifBlank { "frontier-camporee" }
    }

    fun computePortalCountdownBadge(targetDateIso: String, today: LocalDate = LocalDate.now()): String {
        val parsed = runCatching { LocalDate.parse(targetDateIso.trim()) }.getOrNull() ?: return "📅 Date TBA"
        val days = ChronoUnit.DAYS.between(today, parsed)
        return when {
            days == 0L -> "🟢 EVENT DAY LIVE TODAY"
            days > 0L -> "⏳ T-$days Day${if (days == 1L) "" else "s"} ($targetDateIso)"
            else -> "✅ Completed ($targetDateIso)"
        }
    }

    fun buildPublicEventPortalPayloadJson(
        state: ActivitiesHubState,
        activityId: String = "",
        requestedSlug: String = "",
        isPublished: Boolean = true,
    ): JSONObject {
        val act = state.activities.firstOrNull { it.id == activityId }
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()
        val slug = sanitizeEventPortalSlug(
            requestedSlug.ifBlank {
                state.councilFederation.portalSlug.ifBlank { act?.title ?: "frontier-camporee" }
            },
        )
        val matchedVenue = state.venueDirectory.firstOrNull { v ->
            act?.venue?.isNotBlank() == true &&
                v.name.contains(act.venue.take(12), ignoreCase = true)
        }
        val holdActive = state.derbyAndCheckIn.lastWeatherHoldEpochMs > 0L &&
            (System.currentTimeMillis() - state.derbyAndCheckIn.lastWeatherHoldEpochMs) < 30L * 60L * 1000L
        val hydEval = V1830CommandSuite.evaluateHeatIndexHydrationTier(
            state.hydrationBellConfig.observedTempF,
            state.hydrationBellConfig.observedHumidityPct,
        )

        val packingLines = act?.packingListNotes
            .orEmpty()
            .split(Regex("[\\r\\n•;]+"))
            .map { V1900CommandSuite.scrubTextForZeroPiiAi(it).trim() }
            .filter { it.isNotBlank() }
            .take(10)
            .ifEmpty {
                listOf(
                    "Refillable water bottle (5-gal potable hydration igloos at HQ)",
                    "Weather-appropriate layers, rain shell & closed-toe trail footwear",
                    "Personal first-aid kit, headlamp/flashlight & Scout Spirit",
                    "Unit Leaders hold Annual Health & Medical Records (Parts A & B)",
                )
            }

        val standingsTop5 = buildList {
            if (state.derbyAndCheckIn.derbyCars.isNotEmpty()) {
                V400CommandSuite.computePerfectNDerbyStandings(
                    state.derbyAndCheckIn.derbyCars,
                    state.derbyAndCheckIn.perfectNHeats,
                ).take(5).forEach { c ->
                    add("🏎️ Car #${c.carNumber} (${V1900CommandSuite.scrubTextForZeroPiiAi(c.unitLabel)}) • ${c.points} pts")
                }
            } else if (state.klondikeDerby.patrolRuns.isNotEmpty()) {
                V700CommandSuite.computeKlondikeStandings(state.klondikeDerby.patrolRuns).take(5).forEach { k ->
                    add("🛷 ${V1900CommandSuite.scrubTextForZeroPiiAi(k.unitLabel)} • ${V1900CommandSuite.scrubTextForZeroPiiAi(k.patrolName)} (${k.totalPoints} pts)")
                }
            }
        }

        val fedNote = state.councilFederation.jointEventTitle.trim().takeIf { it.isNotBlank() }?.let {
            "Joint Council Federation: ${V1900CommandSuite.scrubTextForZeroPiiAi(it)} (Frontier + Black Rock)"
        }.orEmpty()

        return JSONObject().apply {
            put("slug", slug)
            put("isPublished", isPublished)
            put("eventTitle", V1900CommandSuite.scrubTextForZeroPiiAi(act?.title ?: state.councilFederation.jointEventTitle.ifBlank { "Frontier District Scouting Event" }))
            put("districtBadge", "Frontier District • Hawk Mountain Council (Zero Youth PII Portal)")
            put("federationNote", fedNote)
            put("targetDate", act?.targetDate?.ifBlank { state.councilFederation.jointTargetDate } ?: state.councilFederation.jointTargetDate)
            put("venue", V1900CommandSuite.scrubTextForZeroPiiAi(act?.venue?.ifBlank { state.councilFederation.jointVenue } ?: state.councilFederation.jointVenue))
            put("venueAddress", V1900CommandSuite.scrubTextForZeroPiiAi(matchedVenue?.address ?: "5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406"))
            put(
                "weatherSummary",
                if (holdActive) "⚡ 30-Minute GTSS Weather Hold Active — Report to Hard-Roof Shelter & Ch 1 HQ"
                else "Heat Index ${hydEval.heatIndexF}°F (${hydEval.badge}) • Monitor FRS Ch 1 HQ",
            )
            put("weatherHoldActive", holdActive)
            put("parkingStatus", ParkingTrafficStatus.shortBadge(state.parkingTraffic.status))
            put("packingChecklist", JSONArray().apply { packingLines.forEach { put(it) } })
            put(
                "runOfShow",
                JSONArray().apply {
                    act?.runOfShow.orEmpty().take(16).forEach { b ->
                        put(
                            JSONObject().apply {
                                put("timeLabel", V1900CommandSuite.scrubTextForZeroPiiAi(b.timeLabel))
                                put("title", V1900CommandSuite.scrubTextForZeroPiiAi(b.title))
                                put("done", b.done)
                            },
                        )
                    }
                },
            )
            put(
                "adaptiveZones",
                JSONArray().apply {
                    state.accessibilityAndCockpit.adaptiveZones.take(8).forEach { z ->
                        put(
                            JSONObject().apply {
                                put("zoneName", V1900CommandSuite.scrubTextForZeroPiiAi(z.zoneName))
                                put("wheelchairAccessible", z.wheelchairAccessible)
                                put("isSensoryQuietZone", z.isSensoryQuietZone)
                            },
                        )
                    }
                },
            )
            put("standingsTop5", JSONArray().apply { standingsTop5.forEach { put(it) } })
            put("eventBoardCode", if (state.publicEventBoard.isLive) state.publicEventBoard.boardCode else "")
            put("volunteerBoardCode", state.volunteerShiftBoard.boardCode)
        }
    }

    suspend fun publishEventPortalToCloudServer(
        baseWebUrl: String,
        slug: String,
        payload: JSONObject,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseWebUrl.trim().trimEnd('/')
            val cleanSlug = sanitizeEventPortalSlug(slug)
            val url = URL("$cleanBase/api/event-portal/$cleanSlug/publish")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) {
                    error("Portal publish returned HTTP ${conn.responseCode}")
                }
                "$cleanBase/?portal=$cleanSlug"
            } finally {
                conn.disconnect()
            }
        }
    }

    // =========================================================================
    // 3. 1-CLICK "ROLL FORWARD FULL YEAR" ANNUAL PROGRAM BLUEPRINT ENGINE
    // =========================================================================

    fun shiftIsoDateToMatchingNthWeekdayInYear(isoDate: String, targetYear: Int): String {
        val src = runCatching { LocalDate.parse(isoDate.trim()) }.getOrNull() ?: return ""
        val dstYr = targetYear.coerceAtLeast(2025)
        val dow = src.dayOfWeek
        val nthIndex = (src.dayOfMonth - 1) / 7 // 0 = 1st, 1 = 2nd, 2 = 3rd, 3 = 4th, 4 = 5th
        val ym = YearMonth.of(dstYr, src.month)
        val firstOfMonth = ym.atDay(1)
        val offset = (dow.value - firstOfMonth.dayOfWeek.value + 7) % 7
        var candidateDay = 1 + offset + nthIndex * 7
        if (candidateDay > ym.lengthOfMonth()) {
            candidateDay -= 7
        }
        return ym.atDay(candidateDay).toString()
    }

    fun rollForwardFullYearProgram(
        state: ActivitiesHubState,
        fromYear: Int = state.selectedCycleYear,
        toYear: Int = state.selectedCycleYear + 1,
    ): FullYearRolloverOutcome {
        val srcYr = fromYear
        val dstYr = max(srcYr + 1, toYear)
        val srcActs = state.activities.filter { it.cycleYear == srcYr }
        if (srcActs.isEmpty()) {
            return FullYearRolloverOutcome(
                createdCount = 0,
                aarTasksFoldedCount = 0,
                targetYear = dstYr,
                updatedState = state,
                summaryMessage = "No $srcYr events exist yet to roll forward into $dstYr.",
            )
        }

        val preRolloverCheckpoints = recordRollingCheckpoint(state, "Pre-Rollover ($srcYr -> $dstYr)")
        val existingIds = state.activities.map { it.id }.toSet()
        val existingDstTitles = state.activities
            .filter { it.cycleYear == dstYr }
            .map { it.title.trim().lowercase(Locale.US) }
            .toSet()

        var aarCount = 0
        val rolledActs = mutableListOf<DistrictActivity>()
        srcActs.forEach { src ->
            val newTitle = src.title.replace(Regex("\\b$srcYr\\b"), dstYr.toString()).trim()
            val detId = "roll-$dstYr-${src.id}"
            if (detId in existingIds || newTitle.lowercase(Locale.US) in existingDstTitles) {
                return@forEach
            }

            val baseTasks = src.checklist.mapIndexed { idx, t ->
                ChecklistTask(id = "chk-$dstYr-$idx-${src.id}", title = t.title, done = false)
            }
            val aarTasks = src.aarFix
                .split(Regex("[\\r\\n;•]+"))
                .map { V1900CommandSuite.scrubTextForZeroPiiAi(it).trim() }
                .filter { it.length >= 4 }
                .take(5)
                .mapIndexed { idx, fix ->
                    aarCount += 1
                    ChecklistTask(
                        id = "chk-aar-$dstYr-$idx-${src.id}",
                        title = "[From $srcYr AAR] $fix",
                        done = false,
                    )
                }

            rolledActs += src.copy(
                id = detId,
                title = newTitle,
                cycleYear = dstYr,
                targetDate = shiftIsoDateToMatchingNthWeekdayInYear(src.targetDate, dstYr),
                councilSubmittedDate = "",
                dateLockStatus = if (src.track == "DAY_CAMP") DateLockStatus.DAY_CAMP_COUNCIL else DateLockStatus.NEEDS_DATE,
                promoStage = PromoStage.NOT_STARTED,
                checkedInUnits = 0,
                checkedInYouth = 0,
                checkedInAdults = 0,
                budgetIncome = 0.0,
                budgetExpenses = 0.0,
                budgetNotes = "Rolled forward from $srcYr blueprint ($0 actuals reset).",
                unitParticipation = emptyMap(),
                checklist = aarTasks + baseTasks,
                runOfShow = src.runOfShow.mapIndexed { idx, r ->
                    r.copy(id = "ros-$dstYr-$idx-${src.id}", done = false)
                },
                aarKeep = "",
                aarFix = "",
                aarNotes = "",
                googleCalendarEventId = "",
                deviceCalendarEventId = 0L,
            )
        }

        val updated = state.copy(
            selectedCycleYear = if (rolledActs.isNotEmpty()) dstYr else state.selectedCycleYear,
            activities = state.activities + rolledActs,
            rollingCheckpoints = preRolloverCheckpoints,
        )
        val msg = if (rolledActs.isNotEmpty()) {
            "Rolled forward ${rolledActs.size} event(s) ($srcYr -> $dstYr) on matching Nth weekdays, promoted $aarCount AAR fix(es) & reset actuals to $0 ✓"
        } else {
            "All $srcYr events were already rolled forward into $dstYr."
        }
        return FullYearRolloverOutcome(
            createdCount = rolledActs.size,
            aarTasksFoldedCount = aarCount,
            targetYear = dstYr,
            updatedState = updated,
            summaryMessage = msg,
        )
    }

    // =========================================================================
    // 4. EXECUTIVE YEAR-IN-REVIEW ANNUAL REPORT PUBLISHER (NATIVE PDF)
    // =========================================================================

    fun computeExecutiveYearInReview(
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
    ): ExecutiveYearInReviewReport {
        val acts = state.activities.filter { it.cycleYear == cycleYear }
        val lockedCount = acts.count {
            it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED || it.dateLockStatus == DateLockStatus.DAY_CAMP_COUNCIL
        }
        val totalYouth = acts.sumOf { it.checkedInYouth }
        val totalAdults = acts.sumOf { it.checkedInAdults }
        val reachedUnits = mutableSetOf<String>()
        acts.forEach { a ->
            a.unitParticipation.forEach { (uid, st) ->
                if (st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN) {
                    reachedUnits += uid
                }
            }
        }

        val actIds = acts.map { it.id }.toSet()
        val grossIncome = acts.sumOf { a ->
            if (a.budgetIncome > 0.0) a.budgetIncome else a.checkedInYouth * a.feePerYouth
        }
        val actExpenses = acts.sumOf { a ->
            val ledSum = state.expenseLedger.filter { it.activityId == a.id }.sumOf { it.amount }
            max(a.budgetExpenses, ledSum)
        }
        val unlinkedExpenses = state.expenseLedger
            .filter { it.activityId.isBlank() || it.activityId !in actIds }
            .sumOf { it.amount }
        val totalExpenses = actExpenses + unlinkedExpenses
        val campershipOffset = state.fiscalForecastAndVault.campershipWaivers.sumOf { it.lineOffsetUsd }
        val net = ((grossIncome + campershipOffset - totalExpenses) * 100.0).roundToInt() / 100.0

        val clockHours = state.volunteerTimeclock.sumOf { it.creditedHours }
        val serviceHours = state.conservationLogs.sumOf { it.volunteerHours }
        val trashLbs = state.conservationLogs.sumOf { it.trashLbsRemoved }
        val trailFeet = state.conservationLogs.sumOf { it.trailFeetCleared }

        return ExecutiveYearInReviewReport(
            cycleYear = cycleYear,
            eventCount = acts.size,
            lockedCount = lockedCount,
            totalYouth = totalYouth,
            totalAdults = totalAdults,
            activeUnitsReached = reachedUnits.size,
            totalTrackedUnits = state.frontierUnits.size,
            grossIncome = grossIncome,
            totalExpenses = totalExpenses,
            campershipOffsetUsd = campershipOffset,
            netSurplus = net,
            isZeroDeficit = net >= 0.0,
            totalVolunteerHours = clockHours + serviceHours,
            trashLbsRemoved = trashLbs,
            trailFeetCleared = trailFeet,
            events = acts,
        )
    }

    fun generateExecutiveYearInReviewPdf(
        context: Context,
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
    ): File {
        val large = state.accessibilityAndCockpit.largePrintPdfEnabled
        val rep = computeExecutiveYearInReview(state, cycleYear)
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 37, 48) }
        val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val h1P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (large) 15.5f else 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val kpiValP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(5, 150, 105)
            textSize = if (large) 17f else 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 37, 48)
            textSize = if (large) 14.5f else 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (large) 13.5f else 10.8f
        }

        canvas.drawRect(0f, 0f, 612f, 64f, navy)
        canvas.drawText("FRONTIER DISTRICT • ${rep.cycleYear} EXECUTIVE YEAR-IN-REVIEW REPORT", 24f, 28f, h1P)
        canvas.drawText("Prepared by ${state.profile.name} (Activities Chair • BSA ID ${state.profile.bsaId}) • CEO Andrew Nam (1225)", 24f, 49f, h1P)

        val kpis = listOf(
            "${rep.eventCount} (${rep.lockedCount} Lock)" to "District Events",
            "${rep.totalYouth}Y / ${rep.totalAdults}A" to "Turnout (Zero PII)",
            "${rep.activeUnitsReached}/${rep.totalTrackedUnits}" to "Units Reached",
            "${if (rep.netSurplus >= 0) "+" else "-"}$${"%.2f".format(Locale.US, abs(rep.netSurplus))}" to "Zero-Deficit Net",
        )
        kpis.forEachIndexed { idx, (big, sub) ->
            val left = 24f + idx * 144f
            canvas.drawRoundRect(RectF(left, 78f, left + 132f, 134f), 8f, 8f, goldStroke)
            canvas.drawText(big, left + 10f, 104f, kpiValP)
            canvas.drawText(sub, left + 10f, 124f, bodyP)
        }

        var y = 162f
        canvas.drawText("Stewardship & Service Impact Summary", 24f, y, secP)
        y += 20f
        canvas.drawText(
            "Revenue: $${"%.2f".format(Locale.US, rep.grossIncome)} • Camperships (1216): $${"%.2f".format(Locale.US, rep.campershipOffsetUsd)} • Expenses: $${"%.2f".format(Locale.US, rep.totalExpenses)}",
            24f,
            y,
            bodyP,
        )
        y += 20f
        canvas.drawText(
            "Volunteer & Good-Turn Service: ${rep.totalVolunteerHours} hrs • Trail Cleared: ${rep.trailFeetCleared} ft • Trash Removed: ${"%.1f".format(Locale.US, rep.trashLbsRemoved)} lbs",
            24f,
            y,
            bodyP,
        )
        y += 30f
        canvas.drawText("${rep.cycleYear} Program Portfolio (${rep.events.size} Activities)", 24f, y, secP)
        y += 22f
        if (rep.events.isEmpty()) {
            canvas.drawText("No ${rep.cycleYear} events logged yet.", 24f, y, bodyP)
        } else {
            rep.events.take(14).forEach { e ->
                canvas.drawText(
                    "• ${e.title.take(36)} | ${e.targetDate.ifBlank { "TBA" }} | ${e.dateLockStatus} | ${e.checkedInYouth}Y/${e.checkedInAdults}A",
                    24f,
                    y,
                    bodyP,
                )
                y += if (large) 20f else 17f
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(outDir, "Frontier_Executive_Year_In_Review_${rep.cycleYear}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // =========================================================================
    // 5. SHA-256 VERIFIED .FAHCAPSULE VAULT & 10-PT ROLLING RESTORE CHECKPOINTS
    // =========================================================================

    fun computeSha256Hex(rawText: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(rawText.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun createSha256FahCapsule(
        state: ActivitiesHubState,
        label: String = "Manual SHA-256 Vault Export",
    ): String {
        val cleanState = state.copy(rollingCheckpoints = emptyList())
        val payloadJson = ActivitiesSeedAndCodec.encodeToJson(cleanState)
        val sha256Hex = computeSha256Hex(payloadJson)
        return JSONObject().apply {
            put("format", FAHCAPSULE_FORMAT_V20)
            put("appVersion", "20.0.0")
            put("exportedAtIso", Instant.now().toString())
            put("label", V1900CommandSuite.scrubTextForZeroPiiAi(label).take(80))
            put("activityCount", cleanState.activities.size)
            put("sha256Hex", sha256Hex)
            put("payloadJson", payloadJson)
        }.toString(2)
    }

    fun verifyAndUnpackSha256FahCapsule(rawText: String): CapsuleVerificationResult {
        val env = runCatching { JSONObject(rawText.trim()) }.getOrElse {
            return CapsuleVerificationResult(ok = false, errorMessage = "Invalid .fahcapsule JSON syntax.")
        }
        if (env.optString("format", "") != FAHCAPSULE_FORMAT_V20 || !env.has("payloadJson")) {
            return CapsuleVerificationResult(
                ok = false,
                errorMessage = "Unsupported .fahcapsule header format (expected $FAHCAPSULE_FORMAT_V20).",
            )
        }
        val payloadJson = env.optString("payloadJson", "")
        val expectedHash = env.optString("sha256Hex", "").trim().lowercase(Locale.US)
        val actualHash = computeSha256Hex(payloadJson)
        if (expectedHash.isBlank() || actualHash != expectedHash) {
            return CapsuleVerificationResult(
                ok = false,
                errorMessage = "SHA-256 integrity verification FAILED (expected ${expectedHash.take(10)}…, got ${actualHash.take(10)}…). Restore aborted.",
            )
        }
        return runCatching {
            val restored = ActivitiesSeedAndCodec.decodeFromJson(payloadJson)
            CapsuleVerificationResult(
                ok = true,
                sha256Hex = actualHash,
                label = env.optString("label", "Verified Capsule"),
                exportedAtIso = env.optString("exportedAtIso", ""),
                restoredState = restored,
            )
        }.getOrElse { err ->
            CapsuleVerificationResult(ok = false, errorMessage = "Verified payload decode error: ${err.message}")
        }
    }

    fun recordRollingCheckpoint(
        state: ActivitiesHubState,
        label: String = "Rolling Checkpoint",
        maxCheckpoints: Int = 10,
    ): List<RollingWorkspaceCheckpoint> {
        val cleanState = state.copy(rollingCheckpoints = emptyList())
        val payloadJson = ActivitiesSeedAndCodec.encodeToJson(cleanState)
        val sha256Hex = computeSha256Hex(payloadJson)
        val entry = RollingWorkspaceCheckpoint(
            id = "ckpt-${System.currentTimeMillis()}-${(100..999).random()}",
            createdAtIso = Instant.now().toString(),
            label = V1900CommandSuite.scrubTextForZeroPiiAi(label).take(72),
            activityCount = cleanState.activities.size,
            unitCount = cleanState.frontierUnits.size,
            sha256Hex = sha256Hex,
            payloadJson = payloadJson,
        )
        val cap = maxCheckpoints.coerceIn(1, 10)
        return (listOf(entry) + state.rollingCheckpoints).take(cap)
    }

    fun restoreRollingCheckpoint(
        state: ActivitiesHubState,
        checkpointId: String,
    ): CapsuleVerificationResult {
        val hit = state.rollingCheckpoints.firstOrNull { it.id == checkpointId }
            ?: return CapsuleVerificationResult(ok = false, errorMessage = "Rolling checkpoint not found.")
        val actualHash = computeSha256Hex(hit.payloadJson)
        if (hit.sha256Hex.isNotBlank() && actualHash != hit.sha256Hex.lowercase(Locale.US)) {
            return CapsuleVerificationResult(
                ok = false,
                errorMessage = "Checkpoint SHA-256 hash mismatch — restore blocked for safety.",
            )
        }
        return runCatching {
            val decoded = ActivitiesSeedAndCodec.decodeFromJson(hit.payloadJson)
                .copy(rollingCheckpoints = state.rollingCheckpoints)
            CapsuleVerificationResult(
                ok = true,
                sha256Hex = actualHash,
                label = hit.label,
                exportedAtIso = hit.createdAtIso,
                restoredState = decoded,
            )
        }.getOrElse { err ->
            CapsuleVerificationResult(ok = false, errorMessage = "Checkpoint restore error: ${err.message}")
        }
    }

    // =========================================================================
    // 6. JSON CODECS (100% SYMMETRIC WITH WEB HQ v20.0.0)
    // =========================================================================

    fun encodeCouncilFederationJson(cfg: CouncilFederationHubConfig): JSONObject = JSONObject().apply {
        put("jointEventTitle", cfg.jointEventTitle)
        put("jointTargetDate", cfg.jointTargetDate)
        put("jointVenue", cfg.jointVenue)
        put("frontierExpectedYouth", cfg.frontierExpectedYouth)
        put("blackRockExpectedYouth", cfg.blackRockExpectedYouth)
        put("councilAtLargeYouth", cfg.councilAtLargeYouth)
        put("sharedBudgetUsd", cfg.sharedBudgetUsd)
        put("frontierCupPoints", cfg.frontierCupPoints)
        put("blackRockCupPoints", cfg.blackRockCupPoints)
        put("portalSlug", cfg.portalSlug)
        put("portalPublished", cfg.portalPublished)
        put("portalLinkedActivityId", cfg.portalLinkedActivityId)
        put("warRoomDualPaneEnabled", cfg.warRoomDualPaneEnabled)
        put("watchWeekendAutonomousLocked", cfg.watchWeekendAutonomousLocked)
        put(
            "subCampAssignments",
            JSONArray().apply {
                cfg.subCampAssignments.forEach { sc ->
                    put(
                        JSONObject().apply {
                            put("id", sc.id)
                            put("subCampName", sc.subCampName)
                            put("hostDistrict", sc.hostDistrict)
                            put("leadOwner", sc.leadOwner)
                        },
                    )
                }
            },
        )
    }

    fun decodeCouncilFederationJson(obj: JSONObject?): CouncilFederationHubConfig {
        if (obj == null) return CouncilFederationHubConfig()
        val subs = obj.optJSONArray("subCampAssignments")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val nm = o.optString("subCampName", "").trim()
                    if (nm.isNotBlank()) {
                        add(
                            FederationSubCampAssignment(
                                id = o.optString("id", "sc-$i"),
                                subCampName = nm,
                                hostDistrict = o.optString("hostDistrict", "Frontier District"),
                                leadOwner = o.optString("leadOwner", ""),
                            ),
                        )
                    }
                }
            }
        } ?: emptyList()

        return CouncilFederationHubConfig(
            jointEventTitle = obj.optString("jointEventTitle", ""),
            jointTargetDate = obj.optString("jointTargetDate", ""),
            jointVenue = obj.optString("jointVenue", "Hawk Mountain Scout Reservation (HMSR)"),
            frontierExpectedYouth = obj.optInt("frontierExpectedYouth", 90).coerceAtLeast(0),
            blackRockExpectedYouth = obj.optInt("blackRockExpectedYouth", 75).coerceAtLeast(0),
            councilAtLargeYouth = obj.optInt("councilAtLargeYouth", 15).coerceAtLeast(0),
            sharedBudgetUsd = obj.optDouble("sharedBudgetUsd", 1800.0).coerceAtLeast(0.0),
            frontierCupPoints = obj.optInt("frontierCupPoints", 0).coerceAtLeast(0),
            blackRockCupPoints = obj.optInt("blackRockCupPoints", 0).coerceAtLeast(0),
            subCampAssignments = subs,
            portalSlug = obj.optString("portalSlug", ""),
            portalPublished = obj.optBoolean("portalPublished", false),
            portalLinkedActivityId = obj.optString("portalLinkedActivityId", ""),
            warRoomDualPaneEnabled = obj.optBoolean("warRoomDualPaneEnabled", false),
            watchWeekendAutonomousLocked = obj.optBoolean("watchWeekendAutonomousLocked", false),
        )
    }

    fun encodeRollingCheckpointsArray(list: List<RollingWorkspaceCheckpoint>): JSONArray = JSONArray().apply {
        list.take(10).forEach { c ->
            put(
                JSONObject().apply {
                    put("id", c.id)
                    put("createdAtIso", c.createdAtIso)
                    put("label", c.label)
                    put("activityCount", c.activityCount)
                    put("unitCount", c.unitCount)
                    put("sha256Hex", c.sha256Hex)
                    put("payloadJson", c.payloadJson)
                },
            )
        }
    }

    fun decodeRollingCheckpointsArray(arr: JSONArray?): List<RollingWorkspaceCheckpoint> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until minOf(10, arr.length())) {
                val o = arr.optJSONObject(i) ?: continue
                val payload = o.optString("payloadJson", "")
                if (payload.isNotBlank()) {
                    add(
                        RollingWorkspaceCheckpoint(
                            id = o.optString("id", "ckpt-$i"),
                            createdAtIso = o.optString("createdAtIso", ""),
                            label = o.optString("label", "Checkpoint"),
                            activityCount = o.optInt("activityCount", 0),
                            unitCount = o.optInt("unitCount", 0),
                            sha256Hex = o.optString("sha256Hex", ""),
                            payloadJson = payload,
                        ),
                    )
                }
            }
        }
    }
}
