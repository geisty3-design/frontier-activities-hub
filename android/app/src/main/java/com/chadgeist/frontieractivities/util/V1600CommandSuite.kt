package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.AudioManager
import android.media.ToneGenerator
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.DistrictActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// =========================================================================
// v16.0.0 — AUTONOMOUS GYM-TV SIGNAGE, LEAVE-NO-TRACE CHECKOUT,
// LIVE PARKING TRAFFIC TICKER, 8-UP FOLDABLE POCKET TRAIL-PASS PDF &
// RED-LIGHT NIGHT-VISION CAMPOREE SUITE
// 100% USER-ONLY DATA • ZERO PRE-SEEDED RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object ParkingTrafficStatus {
    const val MAIN_LOT_OPEN = "MAIN_LOT_OPEN"
    const val OVERFLOW_FIELD_ACTIVE = "OVERFLOW_FIELD_ACTIVE"
    const val DROP_OFF_15M_ONLY = "DROP_OFF_15M_ONLY"

    val ordered = listOf(MAIN_LOT_OPEN, OVERFLOW_FIELD_ACTIVE, DROP_OFF_15M_ONLY)

    fun label(code: String): String = when (code) {
        OVERFLOW_FIELD_ACTIVE -> "🟡 Overflow Field Active — Follow Parking Crew"
        DROP_OFF_15M_ONLY -> "🟠 15-Min Gear & Trailer Drop Only (Main Lot Full)"
        else -> "🟢 Main Parking Lot Open & Clear"
    }

    fun shortBadge(code: String): String = when (code) {
        OVERFLOW_FIELD_ACTIVE -> "🟡 Overflow Active"
        DROP_OFF_15M_ONLY -> "🟠 15m Drop Only"
        else -> "🟢 Main Lot Open"
    }

    fun next(code: String): String {
        val idx = ordered.indexOf(code)
        return if (idx < 0) OVERFLOW_FIELD_ACTIVE else ordered[(idx + 1) % ordered.size]
    }
}

data class ParkingTrafficConfig(
    val status: String = ParkingTrafficStatus.MAIN_LOT_OPEN,
    val note: String = "",
    val updatedAtLabel: String = "",
)

object LntCheckoutStatus {
    const val REQUESTED = "REQUESTED"
    const val LNT_VERIFIED = "LNT_VERIFIED"
    const val PATCHES_RELEASED = "PATCHES_RELEASED"

    fun label(status: String): String = when (status) {
        LNT_VERIFIED -> "🌲 LNT Site Cleared ✓"
        PATCHES_RELEASED -> "🎖️ Patches Released ✓"
        else -> "🔍 LNT Check Requested"
    }

    fun next(status: String): String = when (status) {
        REQUESTED -> LNT_VERIFIED
        LNT_VERIFIED -> PATCHES_RELEASED
        else -> REQUESTED
    }
}

data class LntCheckoutEntry(
    val id: String,
    val activityId: String = "",
    val unitLabel: String, // e.g., "Pack 412" or "Troop 415" (Zero Youth PII)
    val siteOrTableZone: String = "Campsite / Pit Table",
    val patchCountRequested: Int = 0,
    val status: String = LntCheckoutStatus.REQUESTED,
    val verifiedByLabel: String = "",
    val updatedAtLabel: String = "",
    val notes: String = "",
)

data class LntCheckoutSummary(
    val totalUnits: Int,
    val requestedCount: Int,
    val verifiedCount: Int,
    val patchesReleasedCount: Int,
    val totalPatchesReleased: Int,
)

data class GymTvSignageConfig(
    val autoCycleEnabled: Boolean = false,
    val intervalSec: Int = 20,
    val bellChimeEnabled: Boolean = true,
    val spokenAnnouncerEnabled: Boolean = true,
)

object V1600CommandSuite {

    const val CLOUD_RUN_PUBLIC_ORIGIN = "https://frontier-activities-hub-160011858577.us-east1.run.app"

    fun nowClockLabel(): String = runCatching {
        LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
    }.getOrDefault("")

    // -------------------------------------------------------------------------
    // 1. JSON CODEC HELPERS FOR ActivitiesHubState & PublicEventBoard
    // -------------------------------------------------------------------------

    fun encodeParkingTrafficJson(cfg: ParkingTrafficConfig): JSONObject = JSONObject().apply {
        put("status", cfg.status)
        put("label", ParkingTrafficStatus.label(cfg.status))
        put("shortBadge", ParkingTrafficStatus.shortBadge(cfg.status))
        put("note", cfg.note)
        put("updatedAtLabel", cfg.updatedAtLabel)
    }

    fun decodeParkingTrafficJson(obj: JSONObject?): ParkingTrafficConfig {
        if (obj == null) return ParkingTrafficConfig()
        val rawStatus = obj.optString("status", ParkingTrafficStatus.MAIN_LOT_OPEN)
        val safeStatus = if (rawStatus in ParkingTrafficStatus.ordered) rawStatus else ParkingTrafficStatus.MAIN_LOT_OPEN
        return ParkingTrafficConfig(
            status = safeStatus,
            note = obj.optString("note", ""),
            updatedAtLabel = obj.optString("updatedAtLabel", ""),
        )
    }

    fun encodeGymTvSignageJson(cfg: GymTvSignageConfig): JSONObject = JSONObject().apply {
        put("autoCycleEnabled", cfg.autoCycleEnabled)
        put("intervalSec", cfg.intervalSec.coerceIn(10, 120))
        put("bellChimeEnabled", cfg.bellChimeEnabled)
        put("spokenAnnouncerEnabled", cfg.spokenAnnouncerEnabled)
    }

    fun decodeGymTvSignageJson(obj: JSONObject?): GymTvSignageConfig {
        if (obj == null) return GymTvSignageConfig()
        return GymTvSignageConfig(
            autoCycleEnabled = obj.optBoolean("autoCycleEnabled", false),
            intervalSec = obj.optInt("intervalSec", 20).coerceIn(10, 120),
            bellChimeEnabled = obj.optBoolean("bellChimeEnabled", true),
            spokenAnnouncerEnabled = obj.optBoolean("spokenAnnouncerEnabled", true),
        )
    }

    fun encodeLntCheckoutsArray(items: List<LntCheckoutEntry>): JSONArray = JSONArray().apply {
        items.forEach { entry ->
            put(JSONObject().apply {
                put("id", entry.id)
                put("activityId", entry.activityId)
                put("unitLabel", entry.unitLabel)
                put("siteOrTableZone", entry.siteOrTableZone)
                put("patchCountRequested", entry.patchCountRequested)
                put("status", entry.status)
                put("statusLabel", LntCheckoutStatus.label(entry.status))
                put("verifiedByLabel", entry.verifiedByLabel)
                put("updatedAtLabel", entry.updatedAtLabel)
                put("notes", entry.notes)
            })
        }
    }

    fun decodeLntCheckoutsArray(arr: JSONArray?): List<LntCheckoutEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uLab = o.optString("unitLabel", "").trim()
                if (uLab.isBlank()) continue
                add(
                    LntCheckoutEntry(
                        id = o.optString("id", "lnt-$i"),
                        activityId = o.optString("activityId", ""),
                        unitLabel = uLab,
                        siteOrTableZone = o.optString("siteOrTableZone", "Campsite / Pit Table"),
                        patchCountRequested = o.optInt("patchCountRequested", 0).coerceAtLeast(0),
                        status = o.optString("status", LntCheckoutStatus.REQUESTED),
                        verifiedByLabel = o.optString("verifiedByLabel", ""),
                        updatedAtLabel = o.optString("updatedAtLabel", ""),
                        notes = o.optString("notes", ""),
                    )
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. LEAVE-NO-TRACE (LNT) SITE CLEARANCE & PATCH HANDOFF REDUCERS
    // -------------------------------------------------------------------------

    fun upsertLntCheckoutRequest(
        state: ActivitiesHubState,
        activityId: String,
        unitLabel: String,
        siteOrTableZone: String,
        patchCountRequested: Int,
        notes: String = "",
        clockLabel: String = nowClockLabel(),
    ): ActivitiesHubState {
        val cleanUnit = unitLabel.trim()
        if (cleanUnit.isBlank()) return state
        val resolvedActId = activityId.ifBlank {
            state.publicEventBoard.focusedActivityId.ifBlank {
                state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }?.id.orEmpty()
            }
        }
        val existing = state.lntCheckouts.firstOrNull {
            (resolvedActId.isBlank() || it.activityId == resolvedActId) &&
                it.unitLabel.equals(cleanUnit, ignoreCase = true)
        }
        val updatedEntry = LntCheckoutEntry(
            id = existing?.id ?: "lnt-${cleanUnit.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-")}-${System.currentTimeMillis()}",
            activityId = resolvedActId,
            unitLabel = cleanUnit,
            siteOrTableZone = siteOrTableZone.trim().ifBlank { existing?.siteOrTableZone ?: "Campsite / Pit Table" },
            patchCountRequested = patchCountRequested.coerceAtLeast(0).takeIf { it > 0 } ?: (existing?.patchCountRequested ?: 0),
            status = existing?.status ?: LntCheckoutStatus.REQUESTED,
            verifiedByLabel = existing?.verifiedByLabel.orEmpty(),
            updatedAtLabel = clockLabel,
            notes = notes.trim().ifBlank { existing?.notes.orEmpty() },
        )
        val filtered = state.lntCheckouts.filterNot { it.id == existing?.id }
        return state.copy(lntCheckouts = listOf(updatedEntry) + filtered)
    }

    fun advanceLntCheckoutStatus(
        state: ActivitiesHubState,
        entryId: String,
        verifierName: String = state.profile.name.ifBlank { "HQ Team" },
        targetStatus: String? = null,
        clockLabel: String = nowClockLabel(),
    ): ActivitiesHubState {
        return state.copy(
            lntCheckouts = state.lntCheckouts.map { item ->
                if (item.id != entryId) item
                else {
                    val nextStatus = targetStatus ?: LntCheckoutStatus.next(item.status)
                    item.copy(
                        status = nextStatus,
                        verifiedByLabel = if (nextStatus == LntCheckoutStatus.REQUESTED) "" else verifierName,
                        updatedAtLabel = clockLabel,
                    )
                }
            }
        )
    }

    fun summarizeLntCheckouts(
        entries: List<LntCheckoutEntry>,
        activityId: String = "",
    ): LntCheckoutSummary {
        val scoped = entries.filter { activityId.isBlank() || it.activityId.isBlank() || it.activityId == activityId }
        val req = scoped.count { it.status == LntCheckoutStatus.REQUESTED }
        val ver = scoped.count { it.status == LntCheckoutStatus.LNT_VERIFIED }
        val rel = scoped.count { it.status == LntCheckoutStatus.PATCHES_RELEASED }
        val patches = scoped.filter { it.status == LntCheckoutStatus.PATCHES_RELEASED }
            .sumOf { it.patchCountRequested }
        return LntCheckoutSummary(
            totalUnits = scoped.size,
            requestedCount = req,
            verifiedCount = ver,
            patchesReleasedCount = rel,
            totalPatchesReleased = patches,
        )
    }

    // -------------------------------------------------------------------------
    // 3. PERIOD-BELL CHIME & SPOKEN ANNOUNCER SCRIPTS
    // -------------------------------------------------------------------------

    fun buildPeriodTwoMinWarningSpeech(periodNumber: Int, endClock: String = ""): String {
        val endClause = if (endClock.isNotBlank()) " concluding at $endClock" else ""
        return "Attention Frontier Station Leads and Patrols: Two-minute warning for Period $periodNumber$endClause. Please wrap up station scoring, pack patrol gear, and prepare to rotate."
    }

    fun buildPeriodTransitionSpeech(
        nextPeriodNumber: Int,
        startClock: String = "",
        assignmentsSummary: String = "",
    ): String {
        val startClause = if (startClock.isNotBlank()) " starting at $startClock" else ""
        val assignClause = if (assignmentsSummary.isNotBlank()) " Assignments: $assignmentsSummary." else ""
        return "Station rotation bell! Moving now to Period $nextPeriodNumber$startClause. All dens and patrols rotate safely with your two-deep adult leaders.$assignClause"
    }

    fun ringDualTonePeriodBell() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 380)
        }
    }

    // -------------------------------------------------------------------------
    // 4. 8-UP FOLDABLE POCKET TRAIL-PASS PDF PRINTER (2×4 LETTER SHEET)
    // -------------------------------------------------------------------------

    data class PocketPassCardContent(
        val eventTitle: String,
        val dateAndVenue: String,
        val radioLine: String,
        val parkingLine: String,
        val runOfShowLines: List<String>,
        val rotationLines: List<String>,
        val sitePinLines: List<String>,
        val qrUrl: String,
        val boardCode: String,
    )

    fun buildPocketTrailPassContent(
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): PocketPassCardContent {
        val act = activity ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()
        val title = act?.title?.ifBlank { "Frontier District Event" } ?: "Frontier District Event"
        val matchedVenue = state.venueDirectory.firstOrNull { v ->
            act?.venue?.isNotBlank() == true &&
                act.venue.lowercase(Locale.US).contains(v.name.take(12).lowercase(Locale.US))
        } ?: state.venueDirectory.firstOrNull()
        val venueName = act?.venue?.ifBlank { matchedVenue?.name.orEmpty() }?.ifBlank { "Frontier Venue" } ?: "Frontier Venue"
        val datePart = act?.targetDate?.ifBlank { "${state.selectedCycleYear}" } ?: "${state.selectedCycleYear}"
        val dateAndVenue = "$datePart • $venueName"

        val rosLines = (act?.runOfShow ?: emptyList())
            .take(5)
            .map { "${it.timeLabel} ${it.title}".trim().take(36) }
            .ifEmpty { listOf("Check live QR board for Run-of-Show") }

        val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
        val activeSlot = slots.firstOrNull { it.periodNumber == state.rotationConfig.activePeriodNumber } ?: slots.firstOrNull()
        val rotLines = if (activeSlot != null && activeSlot.assignments.isNotEmpty()) {
            listOf("P${activeSlot.periodNumber} (${activeSlot.startClock}–${activeSlot.endClock}) • ${state.rotationConfig.blockMinutes}m blocks") +
                activeSlot.assignments.entries.take(3).map { (grp, stn) -> "$grp → $stn".take(36) }
        } else {
            listOf("${slots.size.coerceAtLeast(1)} Periods • ${state.rotationConfig.blockMinutes}m blocks (${state.rotationConfig.startClock})")
        }

        val pins = state.venueMapPins
            .filter { matchedVenue == null || it.venueId == matchedVenue.id }
            .take(4)
            .map { "• ${it.label} (${it.category})".take(34) }
        val shelterLine = matchedVenue?.rainBackup?.takeIf { it.isNotBlank() }?.let { "⛈️ Shelter: ${it.take(28)}" }
        val siteLines = (listOfNotNull(shelterLine) + pins).take(4).ifEmpty {
            listOf("⛈️ Shelter & First Aid at HQ Canopy")
        }

        val baseOrigin = V1700CommandSuite.normalizeVanityBaseUrl(state.vanityBaseUrl)
        val boardCode = state.publicEventBoard.boardCode.trim()
        val qrUrl = if (boardCode.isNotBlank()) {
            "$baseOrigin/?eventBoard=$boardCode"
        } else {
            act?.registrationUrl?.takeIf { it.startsWith("http") } ?: baseOrigin
        }

        return PocketPassCardContent(
            eventTitle = title,
            dateAndVenue = dateAndVenue,
            radioLine = "📻 Ch 1 HQ • Ch 2 Stations • Ch 3 Medical/EMT",
            parkingLine = ParkingTrafficStatus.shortBadge(state.parkingTraffic.status),
            runOfShowLines = rosLines,
            rotationLines = rotLines,
            sitePinLines = siteLines,
            qrUrl = qrUrl,
            boardCode = boardCode,
        )
    }

    fun generateEightUpPocketTrailPassPdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): File {
        val content = buildPocketTrailPassContent(state, activity)
        val qrBmp = runCatching { QrCodeGenerator.renderBitmap(content.qrUrl, targetSizePx = 112) }.getOrNull()

        val pageWidth = 612
        val pageHeight = 792
        val margin = 18f
        val cols = 2
        val rows = 4
        val cardW = (pageWidth - margin * 2f) / cols
        val cardH = (pageHeight - margin * 2f) / rows

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas: Canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            pathEffect = DashPathEffect(floatArrayOf(2f, 3f), 0f)
        }
        val hdrFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            style = Paint.Style.FILL
        }
        val accentFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.FILL
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(191, 232, 218)
            textSize = 6.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 6.7f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val radioPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9)
            textSize = 6.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x0 = margin + c * cardW
                val y0 = margin + r * cardH
                val rect = RectF(x0 + 3f, y0 + 3f, x0 + cardW - 3f, y0 + cardH - 3f)
                canvas.drawRoundRect(rect, 6f, 6f, borderPaint)

                // Top dark ridge banner
                val hdrRect = RectF(rect.left, rect.top, rect.right, rect.top + 28f)
                canvas.drawRoundRect(hdrRect, 6f, 6f, hdrFill)
                canvas.drawRect(rect.left, rect.top + 25f, rect.right, rect.top + 28f, accentFill)

                val passIdx = r * cols + c + 1
                canvas.drawText(
                    "${content.eventTitle.take(30)} • PASS #$passIdx",
                    rect.left + 7f,
                    rect.top + 12f,
                    titlePaint,
                )
                canvas.drawText(
                    "${content.dateAndVenue.take(40)} • ${content.parkingLine}",
                    rect.left + 7f,
                    rect.top + 21.5f,
                    subHdrPaint,
                )

                // Center vertical fold guide separating Left (Schedule & Rotation) / Right (Venue Pins, Radio & QR)
                val midX = (rect.left + rect.right) / 2f + 12f
                canvas.drawLine(midX, rect.top + 30f, midX, rect.bottom - 5f, foldPaint)

                // Left pane: Run-of-Show & Station Rotation
                var ly = rect.top + 39f
                canvas.drawText("RUN-OF-SHOW", rect.left + 7f, ly, secPaint)
                ly += 9f
                content.runOfShowLines.take(4).forEach { ln ->
                    canvas.drawText(ln.take(27), rect.left + 7f, ly, bodyPaint)
                    ly += 8.2f
                }
                ly += 3f
                canvas.drawText("ROTATION GROUPS", rect.left + 7f, ly, secPaint)
                ly += 9f
                content.rotationLines.take(3).forEach { ln ->
                    canvas.drawText(ln.take(27), rect.left + 7f, ly, bodyPaint)
                    ly += 8.2f
                }

                // Right pane: Venue Map Pins / Rain Shelter + QR + FRS Radio Footer
                var ry = rect.top + 39f
                canvas.drawText("VENUE & SHELTER", midX + 6f, ry, secPaint)
                ry += 9f
                content.sitePinLines.take(3).forEach { ln ->
                    canvas.drawText(ln.take(22), midX + 6f, ry, bodyPaint)
                    ry += 8.2f
                }
                if (qrBmp != null) {
                    val qrSize = 54f
                    val qx = rect.right - qrSize - 8f
                    val qy = rect.bottom - qrSize - 17f
                    canvas.drawBitmap(qrBmp, null, RectF(qx, qy, qx + qrSize, qy + qrSize), null)
                    if (content.boardCode.isNotBlank()) {
                        canvas.drawText("QR: ${content.boardCode}", midX + 6f, qy + 20f, secPaint)
                        canvas.drawText("Live Standings", midX + 6f, qy + 29f, bodyPaint)
                        canvas.drawText("& LNT Check-Out", midX + 6f, qy + 37.5f, bodyPaint)
                    }
                }

                // Bottom radio bar across full pocket pass
                canvas.drawText(
                    "${content.radioLine} • LNT Cleared [  ] Patches [  ]",
                    rect.left + 7f,
                    rect.bottom - 6f,
                    radioPaint,
                )
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = content.eventTitle.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "event" }
        val file = File(outDir, "frontier-8up-pocket-trail-passes-$slug.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
