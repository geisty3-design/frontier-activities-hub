package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.DistrictActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

// =========================================================================
// v14.0.0 — PATCH VENDOR QUOTES, IN-KIND SPONSORSHIPS, ANNUAL FISCAL ROLLUP,
// VEHICLE & TRACK-TRAILER LOAD-PLAN (+ NFC & PIXEL WATCH 4), CARRYOVER CREDITS
// & VOLUNTEER MILEAGE / RECEIPT REIMBURSEMENT VOUCHERS
// 100% USER-ONLY DATA • ZERO PRE-SEEDED RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object PatchQuoteStatus {
    const val COMPARING = "COMPARING"
    const val ARTWORK_LOCKED = "ARTWORK_LOCKED"
    const val PUSHED_TO_SHOP = "PUSHED_TO_SHOP"

    val ordered = listOf(COMPARING, ARTWORK_LOCKED, PUSHED_TO_SHOP)

    fun label(status: String): String = when (status) {
        ARTWORK_LOCKED -> "Artwork Approved (-45d) ✓"
        PUSHED_TO_SHOP -> "Pushed to Scout Shop (ext. 1210) ✓"
        else -> "Comparing Vendor Tiers"
    }

    fun next(status: String): String {
        val idx = ordered.indexOf(status)
        return if (idx < 0) ARTWORK_LOCKED else ordered[(idx + 1) % ordered.size]
    }
}

data class PatchVendorQuoteEntry(
    val id: String,
    val activityId: String = "",
    val itemTitle: String,
    val vendorName: String,
    val specSummary: String = "3\" 100% embroidered, merrowed border, plastic backing",
    val artworkThumbDataUrl: String = "",
    val priceAt50: Double = 0.0,
    val priceAt100: Double = 0.0,
    val priceAt150: Double = 0.0,
    val priceAt250: Double = 0.0,
    val setupAndShippingFee: Double = 0.0,
    val selectedTierQty: Int = 100,
    val artworkApprovedDate: String = "",
    val status: String = PatchQuoteStatus.COMPARING,
    val linkedProcurementId: String = "",
) {
    fun rawUnitPriceForTier(qty: Int): Double = when (qty) {
        50 -> priceAt50
        100 -> priceAt100
        150 -> priceAt150
        250 -> priceAt250
        else -> priceAt100
    }.coerceAtLeast(0.0)

    fun effectiveUnitCostForTier(qty: Int): Double {
        val safeQty = qty.coerceAtLeast(1)
        val raw = rawUnitPriceForTier(qty)
        if (raw <= 0.0) return 0.0
        return raw + (setupAndShippingFee.coerceAtLeast(0.0) / safeQty.toDouble())
    }

    fun totalOrderCostForTier(qty: Int): Double {
        val raw = rawUnitPriceForTier(qty)
        if (raw <= 0.0) return 0.0
        return (raw * qty.coerceAtLeast(1)) + setupAndShippingFee.coerceAtLeast(0.0)
    }

    val bestQuotedTierQty: Int
        get() {
            val candidates = listOf(50, 100, 150, 250).filter { rawUnitPriceForTier(it) > 0.0 }
            if (candidates.isEmpty()) return selectedTierQty
            return candidates.minByOrNull { effectiveUnitCostForTier(it) } ?: selectedTierQty
        }

    val selectedEffectiveUnitCost: Double
        get() = effectiveUnitCostForTier(selectedTierQty)

    val selectedTotalCost: Double
        get() = totalOrderCostForTier(selectedTierQty)
}

data class ArtworkCutoffAssessment(
    val cutoffDateLabel: String,
    val daysUntilCutoff: Long?,
    val badge: String,
    val isUrgent: Boolean,
)

object InKindCategory {
    const val FOOD_HOSPITALITY = "FOOD_HOSPITALITY"
    const val LUMBER_SUPPLIES = "LUMBER_SUPPLIES"
    const val TROPHIES_AWARDS = "TROPHIES_AWARDS"
    const val VENUE_FEE_WAIVER = "VENUE_FEE_WAIVER"
    const val SERVICES_PRINTING = "SERVICES_PRINTING"

    val ordered = listOf(
        FOOD_HOSPITALITY,
        LUMBER_SUPPLIES,
        TROPHIES_AWARDS,
        VENUE_FEE_WAIVER,
        SERVICES_PRINTING,
    )

    fun label(cat: String): String = when (cat) {
        LUMBER_SUPPLIES -> "Lumber / Program Materials"
        TROPHIES_AWARDS -> "Trophies / Prizes / Gear"
        VENUE_FEE_WAIVER -> "Venue / Facility Fee Waiver"
        SERVICES_PRINTING -> "Printing / EMT / Services"
        else -> "Snacks / Cracker-Barrel / Hospitality"
    }
}

object InKindStatus {
    const val PLEDGED = "PLEDGED"
    const val RECEIVED = "RECEIVED"
    const val THANKED = "THANKED"

    val ordered = listOf(PLEDGED, RECEIVED, THANKED)

    fun label(st: String): String = when (st) {
        RECEIVED -> "Received In-Kind ✓"
        THANKED -> "Thank-You Sent (ext. 1216) ✓"
        else -> "Pledged"
    }

    fun next(st: String): String {
        val idx = ordered.indexOf(st)
        return if (idx < 0) RECEIVED else ordered[(idx + 1) % ordered.size]
    }
}

data class InKindSponsorshipEntry(
    val id: String,
    val activityId: String = "",
    val donorOrBusinessName: String,
    val contactName: String = "",
    val contactEmail: String = "",
    val contributionCategory: String = InKindCategory.FOOD_HOSPITALITY,
    val itemDescription: String,
    val estimatedValueUsd: Double = 0.0,
    val status: String = InKindStatus.PLEDGED,
    val receivedDate: String = "",
    val notes: String = "",
)

data class AnnualFiscalEventRow(
    val activityId: String,
    val title: String,
    val trackLabel: String,
    val targetDate: String,
    val youthCount: Int,
    val grossIncome: Double,
    val cashExpenses: Double,
    val netCashSurplus: Double,
    val inKindValue: Double,
    val isActualized: Boolean,
)

data class AnnualFiscalRollupReport(
    val cycleYear: Int,
    val eventRows: List<AnnualFiscalEventRow>,
    val totalYouthServed: Int,
    val totalGrossIncome: Double,
    val totalCashExpenses: Double,
    val netCashSurplus: Double,
    val totalInKindSponsorshipValue: Double,
    val totalCarryoverCreditDollars: Double,
    val totalUnreimbursedOutOfPocket: Double,
    val combinedFiscalBenefit: Double,
    val healthStatusCode: String, // "SURPLUS_HEALTHY", "ZERO_DEFICIT_ON_TRACK", "DEFICIT_ALERT"
    val healthHeadline: String,
)

object VehicleLoadZone {
    const val TRACK_TRAILER = "TRACK_TRAILER"
    const val PICKUP_BED = "PICKUP_BED"
    const val HQ_TRUNK = "HQ_TRUNK"
    const val VOLUNTEER_SUV = "VOLUNTEER_SUV"

    val ordered = listOf(TRACK_TRAILER, PICKUP_BED, HQ_TRUNK, VOLUNTEER_SUV)

    fun label(zone: String): String = when (zone) {
        PICKUP_BED -> "Pickup Truck Bed"
        HQ_TRUNK -> "Chair HQ Trunk / Cab"
        VOLUNTEER_SUV -> "Support Team SUV"
        else -> "Pinewood / District Track Trailer"
    }

    fun shortLabel(zone: String): String = when (zone) {
        PICKUP_BED -> "Pickup Bed"
        HQ_TRUNK -> "HQ Trunk"
        VOLUNTEER_SUV -> "Team SUV"
        else -> "Track Trailer"
    }
}

object VehicleLoadStage {
    const val STAGED = "STAGED"
    const val LOADED_IN = "LOADED_IN"
    const val PACKED_OUT = "PACKED_OUT"

    val ordered = listOf(STAGED, LOADED_IN, PACKED_OUT)

    fun label(stage: String): String = when (stage) {
        LOADED_IN -> "Loaded to Vehicle ✓"
        PACKED_OUT -> "Packed Out from Camp ✓"
        else -> "Staged to Load"
    }

    fun next(stage: String): String = when (stage) {
        STAGED -> LOADED_IN
        LOADED_IN -> PACKED_OUT
        else -> STAGED
    }
}

data class VehicleLoadManifestItem(
    val id: String,
    val activityId: String = "",
    val toteId: String = "",
    val itemName: String,
    val vehicleZone: String = VehicleLoadZone.TRACK_TRAILER,
    val loadStage: String = VehicleLoadStage.STAGED,
    val assignedDriver: String = "",
    val weightOrNotes: String = "",
    val updatedAtLabel: String = "",
)

object CarryoverItemCategory {
    const val PATCHES = "PATCHES"
    const val RIBBONS_STREAMERS = "RIBBONS_STREAMERS"
    const val TROPHIES_MEDALS = "TROPHIES_MEDALS"
    const val PROGRAM_KITS = "PROGRAM_KITS"

    val ordered = listOf(PATCHES, RIBBONS_STREAMERS, TROPHIES_MEDALS, PROGRAM_KITS)

    fun label(cat: String): String = when (cat) {
        RIBBONS_STREAMERS -> "Ribbons & Patrol Streamers"
        TROPHIES_MEDALS -> "Undated Trophies & Medals"
        PROGRAM_KITS -> "Derby Kits / Program Supplies"
        else -> "Undated Event Patches"
    }
}

object CarryoverDisposition {
    const val CARRYOVER_NEXT_YEAR = "CARRYOVER_NEXT_YEAR"
    const val ROUNDTABLE_GIVEAWAY = "ROUNDTABLE_GIVEAWAY"
    const val SCOUT_SHOP_CREDIT = "SCOUT_SHOP_CREDIT"

    val ordered = listOf(CARRYOVER_NEXT_YEAR, ROUNDTABLE_GIVEAWAY, SCOUT_SHOP_CREDIT)

    fun label(d: String): String = when (d) {
        ROUNDTABLE_GIVEAWAY -> "Roundtable / Ambassador Promo"
        SCOUT_SHOP_CREDIT -> "Scout Shop Return Credit (ext. 1210)"
        else -> "Carry Over to Next Cycle Budget"
    }
}

data class CarryoverInventoryCreditItem(
    val id: String,
    val sourceActivityId: String = "",
    val cycleYear: Int = 2027,
    val itemTitle: String,
    val category: String = CarryoverItemCategory.PATCHES,
    val quantityLeftover: Int = 0,
    val unitCostPaid: Double = 0.0,
    val disposition: String = CarryoverDisposition.CARRYOVER_NEXT_YEAR,
    val storageToteLabel: String = "",
    val appliedToProcurementId: String = "",
) {
    val totalCreditDollars: Double
        get() = quantityLeftover.coerceAtLeast(0) * unitCostPaid.coerceAtLeast(0.0)
}

data class MileageTripEntry(
    val id: String,
    val activityId: String = "",
    val date: String,
    val volunteerName: String = "Chad D. Geist",
    val originToDestination: String,
    val purpose: String,
    val miles: Double,
    val ratePerMile: Double = 0.25,
    val reimbursed: Boolean = false,
) {
    val reimbursementAmount: Double
        get() = miles.coerceAtLeast(0.0) * ratePerMile.coerceAtLeast(0.0)
}

object V1400CommandSuite {

    private val clockFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun buildLoadNfcPayload(itemId: String): String = "FAH1|LOAD|${itemId.trim()}"

    // =========================================================================
    // 1. PATCH ARTWORK THUMBNAIL COMPRESSOR (<10KB JPEG BASE64 DATA URL)
    // =========================================================================
    suspend fun compressUriToPatchThumbDataUrl(
        context: Context,
        uri: Uri,
    ): String = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext ""
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, optsBounds)
            val maxSide = max(optsBounds.outWidth, optsBounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxSide / sample > 192) sample *= 2
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return@withContext ""
            val targetMax = 96
            val ratio = min(
                targetMax.toFloat() / decoded.width.coerceAtLeast(1).toFloat(),
                targetMax.toFloat() / decoded.height.coerceAtLeast(1).toFloat(),
            ).coerceAtMost(1f)
            val scaledW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val scaledH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
            val bos = ByteArrayOutputStream()
            var quality = 72
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, bos)
            while (bos.size() > 7200 && quality > 35) {
                bos.reset()
                quality -= 12
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, bos)
            }
            val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        }.getOrDefault("")
    }

    private fun decodeDataUrlBitmap(dataUrl: String): Bitmap? {
        if (!dataUrl.startsWith("data:image/")) return null
        val comma = dataUrl.indexOf(',')
        if (comma < 0) return null
        return runCatching {
            val raw = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(raw, 0, raw.size)
        }.getOrNull()
    }

    // =========================================================================
    // 2. PATCH & TROPHY VENDOR TIER-QUOTE CALCULATORS & SCOUT SHOP PUSH
    // =========================================================================
    fun computeArtworkCutoffAssessment(
        quote: PatchVendorQuoteEntry,
        activity: DistrictActivity?,
        today: LocalDate = LocalDate.now(),
    ): ArtworkCutoffAssessment {
        if (quote.artworkApprovedDate.isNotBlank() || quote.status != PatchQuoteStatus.COMPARING) {
            val stamp = quote.artworkApprovedDate.ifBlank { today.toString() }
            return ArtworkCutoffAssessment(
                cutoffDateLabel = stamp,
                daysUntilCutoff = null,
                badge = "Artwork Locked ($stamp) ✓",
                isUrgent = false,
            )
        }
        val eventDate = activity?.let { ActivitiesDomainLogic.parseIsoDate(it.targetDate) }
            ?: return ArtworkCutoffAssessment(
                cutoffDateLabel = "-45d prior to event",
                daysUntilCutoff = null,
                badge = "Link dated event for -45d cutoff",
                isUrgent = false,
            )
        val cutoff = eventDate.minusDays(45)
        val days = ChronoUnit.DAYS.between(today, cutoff)
        val badge = when {
            days < 0 -> "OVERDUE by ${-days}d (-45d was $cutoff)"
            days <= 10 -> "Lock Artwork Now (${days}d left • $cutoff)"
            else -> "-45d Cutoff: $cutoff (${days}d left)"
        }
        return ArtworkCutoffAssessment(
            cutoffDateLabel = cutoff.toString(),
            daysUntilCutoff = days,
            badge = badge,
            isUrgent = days <= 10,
        )
    }

    fun pushQuoteToProcurementState(
        state: ActivitiesHubState,
        quoteId: String,
    ): Pair<ActivitiesHubState, ProcurementItem>? {
        val quote = state.patchQuoteSheets.firstOrNull { it.id == quoteId } ?: return null
        val linkedAct = state.activities.firstOrNull { it.id == quote.activityId }
        val categoryLabel = linkedAct?.title ?: "District Event"
        val existingId = quote.linkedProcurementId.takeIf { id ->
            id.isNotBlank() && state.procurementItems.any { it.id == id }
        }
        val procId = existingId ?: "proc-q-${System.currentTimeMillis()}"
        val matchingCarryover = state.carryoverCredits
            .filter {
                it.disposition == CarryoverDisposition.CARRYOVER_NEXT_YEAR &&
                    it.appliedToProcurementId == procId
            }
            .sumOf { it.quantityLeftover.coerceAtLeast(0) }
        val existingCarryover = state.procurementItems.firstOrNull { it.id == procId }?.onHandCarryover ?: 0
        val effectiveUnit = quote.selectedEffectiveUnitCost
        val newProc = ProcurementItem(
            id = procId,
            title = "${quote.itemTitle} (${quote.vendorName})",
            activityCategory = categoryLabel,
            specNotes = "${quote.specSummary} • Tier ${quote.selectedTierQty} pcs @ $${"%.2f".format(effectiveUnit)}/ea incl. $${"%.2f".format(quote.setupAndShippingFee)} setup/ship",
            neededQuantity = quote.selectedTierQty,
            onHandCarryover = max(existingCarryover, matchingCarryover),
            unitCost = effectiveUnit,
            artworkCutoffDays = 45,
            status = ProcurementStatus.QUOTED,
        )
        val updatedProcList = if (state.procurementItems.any { it.id == procId }) {
            state.procurementItems.map { if (it.id == procId) newProc else it }
        } else {
            listOf(newProc) + state.procurementItems
        }
        val todayStr = LocalDate.now().toString()
        val updatedQuotes = state.patchQuoteSheets.map {
            if (it.id == quote.id) {
                it.copy(
                    status = PatchQuoteStatus.PUSHED_TO_SHOP,
                    linkedProcurementId = procId,
                    artworkApprovedDate = it.artworkApprovedDate.ifBlank { todayStr },
                )
            } else it
        }
        return state.copy(
            procurementItems = updatedProcList,
            patchQuoteSheets = updatedQuotes,
        ) to newProc
    }

    fun buildVictoriaPatchQuoteBrief(
        state: ActivitiesHubState,
        quote: PatchVendorQuoteEntry,
    ): String {
        val act = state.activities.firstOrNull { it.id == quote.activityId }
        val cutoff = computeArtworkCutoffAssessment(quote, act)
        return buildString {
            appendLine("HAWK MOUNTAIN COUNCIL • PATCH & TROPHY VENDOR TIER-QUOTE SHEET")
            appendLine("To: Victoria Krott (Scout Shop Lead / Registration Support, ext. 1210)")
            appendLine("CC: Abby Rose Wertman (Frontier DE, ext. 1233) • Linda Preston (Accounting, ext. 1212)")
            appendLine("From: ${state.profile.name} (${state.profile.roleTitle})")
            appendLine("────────────────────────────────────────────────────────────")
            appendLine("Item: ${quote.itemTitle}")
            appendLine("Vendor Quoted: ${quote.vendorName}")
            if (act != null) {
                appendLine("Event: ${act.title} (${act.targetDate.ifBlank { "Date TBD" }})")
            }
            appendLine("Artwork -45d Cutoff Status: ${cutoff.badge}")
            appendLine("Specifications: ${quote.specSummary}")
            appendLine("Setup / Mold / Shipping Fee: $${"%.2f".format(quote.setupAndShippingFee)}")
            appendLine()
            appendLine("QUANTITY TIER COMPARISON (Amortized Effective Unit Cost):")
            listOf(50, 100, 150, 250).forEach { qty ->
                val raw = quote.rawUnitPriceForTier(qty)
                if (raw > 0.0) {
                    val eff = quote.effectiveUnitCostForTier(qty)
                    val tot = quote.totalOrderCostForTier(qty)
                    val mark = if (qty == quote.selectedTierQty) "  <-- SELECTED ORDER TIER" else ""
                    appendLine("• $qty pcs: $${"%.2f".format(raw)}/ea raw -> $${"%.2f".format(eff)}/ea effective (Total $${"%.2f".format(tot)})$mark")
                }
            }
            appendLine()
            appendLine("LOCKED SELECTION: ${quote.selectedTierQty} pcs • Total Estimated Spend: $${"%.2f".format(quote.selectedTotalCost)}")
        }
    }

    suspend fun exportPatchQuoteSpecPdf(
        context: Context,
        state: ActivitiesHubState,
        quote: PatchVendorQuoteEntry,
    ): File = withContext(Dispatchers.IO) {
        val act = state.activities.firstOrNull { it.id == quote.activityId }
        val cutoff = computeArtworkCutoffAssessment(quote, act)
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val c = page.canvas

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 48, 36) }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(167, 243, 208)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 36, 33)
            textSize = 10.5f
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 108, 102)
            textSize = 9.5f
        }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 250, 247) }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 221, 211)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        c.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBg)
        c.drawText("HAWK MOUNTAIN COUNCIL • SCOUT SHOP PATCH & TROPHY SPEC SHEET (EXT. 1210)", 36f, 30f, whiteSub)
        c.drawText("${quote.itemTitle.take(46)} — ${quote.vendorName.take(26)}", 36f, 54f, whiteBold)
        c.drawText("Prepared by ${state.profile.name} (${state.profile.roleTitle}) • Beaver Service Center (610) 926-3406", 36f, 74f, whiteSub)

        val specRect = RectF(36f, 106f, 576f, 250f)
        c.drawRoundRect(specRect, 10f, 10f, boxFill)
        c.drawRoundRect(specRect, 10f, 10f, boxBorder)
        c.drawText("1. ARTWORK SPECIFICATION & -45 DAY CUTOFF GATE", 50f, 128f, secTitle)

        val artBmp = decodeDataUrlBitmap(quote.artworkThumbDataUrl)
        val textMaxW = if (artBmp != null) 50 else 74
        val eventLine = if (act != null) "${act.title} (${act.targetDate.ifBlank { "Date TBD" }})" else "District Activity"
        c.drawText("Linked Event: $eventLine", 50f, 150f, bodyPaint)
        c.drawText("Cutoff Status: ${cutoff.badge}", 50f, 170f, boldBody)
        c.drawText("Setup / Mold / Shipping Fee: $${"%.2f".format(quote.setupAndShippingFee)}", 50f, 190f, bodyPaint)
        var sy = 210f
        wrapLines("Specs: ${quote.specSummary}", textMaxW).take(2).forEach { ln ->
            c.drawText(ln, 50f, sy, bodyPaint)
            sy += 16f
        }
        if (artBmp != null) {
            val dst = Rect(454, 120, 560, 226)
            c.drawBitmap(artBmp, null, dst, null)
            c.drawRect(RectF(454f, 120f, 560f, 226f), boxBorder)
            c.drawText("Artwork Proof", 472f, 240f, mutedPaint)
        }

        val tierRect = RectF(36f, 268f, 576f, 488f)
        c.drawRoundRect(tierRect, 10f, 10f, boxFill)
        c.drawRoundRect(tierRect, 10f, 10f, boxBorder)
        c.drawText("2. QUANTITY BREAK COMPARISON (50 / 100 / 150 / 250 PCS)", 50f, 290f, secTitle)
        c.drawText("Qty Tier", 54f, 316f, boldBody)
        c.drawText("Raw Unit Price", 150f, 316f, boldBody)
        c.drawText("Effective / Piece", 275f, 316f, boldBody)
        c.drawText("Total Spend", 400f, 316f, boldBody)
        c.drawText("Selection", 495f, 316f, boldBody)

        var ty = 342f
        listOf(50, 100, 150, 250).forEach { qty ->
            val raw = quote.rawUnitPriceForTier(qty)
            val eff = quote.effectiveUnitCostForTier(qty)
            val tot = quote.totalOrderCostForTier(qty)
            val isSel = qty == quote.selectedTierQty
            val p = if (isSel) boldBody else bodyPaint
            c.drawText("$qty pcs", 54f, ty, p)
            c.drawText(if (raw > 0.0) "$${"%.2f".format(raw)}" else "—", 150f, ty, p)
            c.drawText(if (raw > 0.0) "$${"%.2f".format(eff)}" else "—", 275f, ty, p)
            c.drawText(if (raw > 0.0) "$${"%.2f".format(tot)}" else "—", 400f, ty, p)
            c.drawText(
                when {
                    isSel -> "SELECTED ✓"
                    raw > 0.0 && qty == quote.bestQuotedTierQty -> "Lowest/ea"
                    else -> ""
                },
                495f,
                ty,
                p,
            )
            ty += 28f
        }
        c.drawText(
            "Locked Order Summary: ${quote.selectedTierQty} pcs @ $${"%.2f".format(quote.selectedEffectiveUnitCost)}/ea = $${"%.2f".format(quote.selectedTotalCost)}",
            54f,
            468f,
            boldBody,
        )

        val signRect = RectF(36f, 508f, 576f, 646f)
        c.drawRoundRect(signRect, 10f, 10f, boxFill)
        c.drawRoundRect(signRect, 10f, 10f, boxBorder)
        c.drawText("3. SCOUT SHOP & ACCOUNTING ROUTING", 50f, 530f, secTitle)
        c.drawText("• Scout Shop Lead: Victoria Krott (ext. 1210)  •  Frontier DE: Abby Rose Wertman (ext. 1233)", 50f, 554f, bodyPaint)
        c.drawText("• Accounting Manager: Linda Preston (ext. 1212)  •  Status: ${PatchQuoteStatus.label(quote.status)}", 50f, 576f, bodyPaint)
        c.drawText("Activities Chair Approval: ___________________________   Date: _______________", 50f, 622f, bodyPaint)

        c.drawText("Frontier District Activities Hub • Zero-Deficit Scout Shop Procurement Spec Sheet", 36f, 760f, mutedPaint)
        doc.finishPage(page)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = quote.itemTitle.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "PatchQuote" }
        val outFile = File(outDir, "Frontier_Patch_Quote_${slug}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    // =========================================================================
    // 3. IN-KIND COMMUNITY DONATION & SPONSORSHIP THANK-YOU LETTER PDF (EXT. 1216)
    // =========================================================================
    fun buildDonorThankYouEmailBody(
        state: ActivitiesHubState,
        entry: InKindSponsorshipEntry,
    ): String {
        val act = state.activities.firstOrNull { it.id == entry.activityId }
        val salutation = entry.contactName.ifBlank { entry.donorOrBusinessName }
        val eventRef = if (act != null) "our ${state.profile.districtName} ${act.title}" else "our ${state.profile.districtName} Scouting youth activities"
        val dateRec = entry.receivedDate.ifBlank { LocalDate.now().toString() }
        return buildString {
            appendLine("Dear $salutation,")
            appendLine()
            appendLine("On behalf of the Scouts, parents, and volunteer leaders of ${state.profile.districtName} in ${state.profile.councilName}, thank you to ${entry.donorOrBusinessName} for your generous in-kind contribution supporting $eventRef!")
            appendLine()
            appendLine("IN-KIND CONTRIBUTION SUMMARY")
            appendLine("• Donor / Community Partner: ${entry.donorOrBusinessName}")
            appendLine("• Donated Goods / Support: ${entry.itemDescription} (${InKindCategory.label(entry.contributionCategory)})")
            appendLine("• Donor-Estimated Fair Market Value: $${"%.2f".format(entry.estimatedValueUsd)}")
            appendLine("• Date Received: $dateRec")
            appendLine()
            appendLine("Your support directly reduces program fees for local youth and helps keep our Frontier District Scouting events affordable for every family. No goods or services were provided in exchange for this non-cash in-kind contribution. For formal Council charitable gift tax receipt documentation, we have copied Hawk Mountain Council Development Director Ann Brugger at the Beaver Family Service Center ((610) 926-3406 ext. 1216).")
            appendLine()
            appendLine("Yours in Scouting,")
            appendLine(state.profile.name)
            appendLine("${state.profile.roleTitle}, ${state.profile.districtName}")
            appendLine("${state.profile.councilName} • 5027 Pottsville Pike, Reading, PA 19605")
        }
    }

    suspend fun exportDonorThankYouLetterPdf(
        context: Context,
        state: ActivitiesHubState,
        entry: InKindSponsorshipEntry,
    ): File = withContext(Dispatchers.IO) {
        val act = state.activities.firstOrNull { it.id == entry.activityId }
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val c = page.canvas

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 48, 36) }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(253, 230, 138)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 36, 33)
            textSize = 11f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 108, 102)
            textSize = 9.5f
        }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 250, 247) }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 221, 211)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        c.drawRect(0f, 0f, pageWidth.toFloat(), 92f, headerBg)
        c.drawText("HAWK MOUNTAIN COUNCIL, SCOUTING AMERICA • IN-KIND DONOR ACKNOWLEDGMENT", 36f, 30f, whiteSub)
        c.drawText("${state.profile.districtName} Community Sponsorship Appreciation", 36f, 54f, whiteBold)
        c.drawText("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406", 36f, 74f, whiteSub)

        val todayStr = LocalDate.now().toString()
        c.drawText("Date: $todayStr", 42f, 124f, bodyPaint)
        c.drawText("To: ${entry.donorOrBusinessName}${if (entry.contactName.isNotBlank()) " (Attn: ${entry.contactName})" else ""}", 42f, 146f, secTitle)

        var ly = 180f
        val bodyParagraphs = buildDonorThankYouEmailBody(state, entry).lines()
        bodyParagraphs.forEach { rawLine ->
            if (rawLine.isBlank()) {
                ly += 10f
            } else {
                wrapLines(rawLine, 78).forEach { w ->
                    if (ly <= 540f) {
                        c.drawText(w, 42f, ly, bodyPaint)
                        ly += 18f
                    }
                }
            }
        }

        val recRect = RectF(36f, 560f, 576f, 706f)
        c.drawRoundRect(recRect, 10f, 10f, boxFill)
        c.drawRoundRect(recRect, 10f, 10f, boxBorder)
        c.drawText("COUNCIL DEVELOPMENT & RECORD COORDINATION (EXT. 1216)", 50f, 584f, secTitle)
        c.drawText("• Event Supported: ${act?.title ?: "${state.profile.districtName} Youth Activities"}", 50f, 608f, bodyPaint)
        c.drawText("• In-Kind Description: ${entry.itemDescription.take(64)}", 50f, 628f, bodyPaint)
        c.drawText("• Donor-Reported Estimated Value: $${"%.2f".format(entry.estimatedValueUsd)} (Non-cash in-kind contribution)", 50f, 648f, bodyPaint)
        c.drawText("• Council Development Contact: Ann Brugger, Development Director — (610) 926-3406 ext. 1216", 50f, 668f, bodyPaint)
        c.drawText("• District Activities Chair Signature: _______________________________", 50f, 692f, bodyPaint)

        c.drawText("Thank you for investing in character, outdoor leadership, and community service across Frontier District!", 36f, 760f, mutedPaint)
        doc.finishPage(page)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = entry.donorOrBusinessName.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Donor" }
        val outFile = File(outDir, "Frontier_InKind_ThankYou_${slug}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    // =========================================================================
    // 4. ANNUAL DISTRICT ACTIVITIES MASTER FISCAL ROLLUP (LINDA PRESTON EXT. 1212)
    // =========================================================================
    fun computeAnnualFiscalRollup(
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
    ): AnnualFiscalRollupReport {
        val yearActs = state.activities
            .filter { it.cycleYear == cycleYear }
            .sortedWith(compareBy({ it.targetDate.ifBlank { "9999-99-99" } }, { it.title }))
        val yearIds = yearActs.map { it.id }.toSet()

        val rows = yearActs.map { act ->
            val gateGross = state.gateDeposits
                .filter { it.activityId == act.id }
                .sumOf { it.grandTotalGrossRevenue }
            val itemizedExp = state.expenseLedger
                .filter { it.activityId == act.id }
                .sumOf { it.amount.coerceAtLeast(0.0) }
            val youthBasis = if (act.checkedInYouth > 0) act.checkedInYouth else act.expectedYouthForBudget.coerceAtLeast(0)
            val projectedSim = if (youthBasis > 0 || act.fixedCostEstimate > 0.0) {
                V900CommandSuite.simulateWhatIfTurnout(
                    fixedCost = act.fixedCostEstimate,
                    variablePerScout = act.perScoutVariableCost,
                    simulatedYouth = youthBasis.coerceAtLeast(1),
                    candidateFeePerYouth = if (act.feePerYouth > 0.0) act.feePerYouth else null,
                )
            } else null

            val hasActualIncome = act.budgetIncome > 0.0 || gateGross > 0.0
            val hasActualExpense = act.budgetExpenses > 0.0 || itemizedExp > 0.0
            val grossIncome = when {
                hasActualIncome -> max(act.budgetIncome, gateGross)
                projectedSim != null -> projectedSim.revenueAtSimulated
                else -> 0.0
            }
            val cashExpenses = when {
                hasActualExpense -> max(act.budgetExpenses, itemizedExp)
                projectedSim != null -> projectedSim.totalCostAtSimulated
                else -> 0.0
            }
            val inKindVal = state.inKindSponsorships
                .filter { it.activityId == act.id }
                .sumOf { it.estimatedValueUsd.coerceAtLeast(0.0) }

            AnnualFiscalEventRow(
                activityId = act.id,
                title = act.title,
                trackLabel = ActivityTrack.label(act.track),
                targetDate = act.targetDate.ifBlank { "TBD" },
                youthCount = if (act.checkedInYouth > 0) act.checkedInYouth else act.expectedYouthForBudget,
                grossIncome = grossIncome,
                cashExpenses = cashExpenses,
                netCashSurplus = grossIncome - cashExpenses,
                inKindValue = inKindVal,
                isActualized = hasActualIncome || hasActualExpense,
            )
        }

        // Include any unlinked receipts logged in this cycle year
        val unlinkedReceipts = state.expenseLedger
            .filter { it.activityId.isBlank() || it.activityId !in yearIds }
            .filter { it.date.startsWith("$cycleYear") }
            .sumOf { it.amount.coerceAtLeast(0.0) }

        val totalGrossIncome = rows.sumOf { it.grossIncome }
        val totalCashExpenses = rows.sumOf { it.cashExpenses } + unlinkedReceipts
        val netCashSurplus = totalGrossIncome - totalCashExpenses

        val totalInKind = state.inKindSponsorships
            .filter { it.activityId in yearIds || it.receivedDate.startsWith("$cycleYear") || it.activityId.isBlank() }
            .sumOf { it.estimatedValueUsd.coerceAtLeast(0.0) }

        val totalCarryover = state.carryoverCredits
            .filter { it.cycleYear == cycleYear || it.sourceActivityId in yearIds }
            .sumOf { it.totalCreditDollars }

        val unreimbursedReceipts = state.expenseLedger
            .filter { !it.reimbursed && (it.activityId in yearIds || it.date.startsWith("$cycleYear") || it.activityId.isBlank()) }
            .sumOf { it.amount.coerceAtLeast(0.0) }
        val unreimbursedMileage = state.mileageLogs
            .filter { !it.reimbursed && (it.activityId in yearIds || it.date.startsWith("$cycleYear") || it.activityId.isBlank()) }
            .sumOf { it.reimbursementAmount }
        val totalUnreimbursed = unreimbursedReceipts + unreimbursedMileage

        val combinedBenefit = netCashSurplus + totalInKind + totalCarryover
        val (statusCode, headline) = when {
            rows.isEmpty() && totalCashExpenses == 0.0 ->
                "ZERO_DEFICIT_ON_TRACK" to "No $cycleYear fiscal entries yet — add events or receipts to build rollup"
            netCashSurplus >= 50.0 ->
                "SURPLUS_HEALTHY" to "Zero-Deficit Council Health ✓ (+$${"%.2f".format(netCashSurplus)} net cash surplus)"
            netCashSurplus >= -0.01 ->
                "ZERO_DEFICIT_ON_TRACK" to "Balanced Break-Even ✓ (+$${"%.2f".format(netCashSurplus)} net cash)"
            else ->
                "DEFICIT_ALERT" to "Deficit Alert (-$${"%.2f".format(-netCashSurplus)}) — adjust fee tier, sponsorship or patch qty"
        }

        return AnnualFiscalRollupReport(
            cycleYear = cycleYear,
            eventRows = rows,
            totalYouthServed = rows.sumOf { it.youthCount.coerceAtLeast(0) },
            totalGrossIncome = totalGrossIncome,
            totalCashExpenses = totalCashExpenses,
            netCashSurplus = netCashSurplus,
            totalInKindSponsorshipValue = totalInKind,
            totalCarryoverCreditDollars = totalCarryover,
            totalUnreimbursedOutOfPocket = totalUnreimbursed,
            combinedFiscalBenefit = combinedBenefit,
            healthStatusCode = statusCode,
            healthHeadline = headline,
        )
    }

    fun buildAnnualFiscalRollupBrief(
        state: ActivitiesHubState,
        report: AnnualFiscalRollupReport = computeAnnualFiscalRollup(state),
    ): String = buildString {
        appendLine("HAWK MOUNTAIN COUNCIL • ${report.cycleYear} MASTER DISTRICT ACTIVITIES FISCAL ROLLUP")
        appendLine("To: Linda Preston (Accounting Manager, ext. 1212) • Abby Rose Wertman (Frontier DE, ext. 1233)")
        appendLine("CC: Randy Michael Harders (District Chair) • Mandy Diana Hinkel (Vice-Chair)")
        appendLine("From: ${state.profile.name} (${state.profile.roleTitle})")
        appendLine("────────────────────────────────────────────────────────────")
        appendLine("FISCAL HEALTH VERDICT: ${report.healthHeadline}")
        appendLine("• Events Included (${report.cycleYear}): ${report.eventRows.size} • Total Youth Basis/Served: ${report.totalYouthServed}")
        appendLine("• Gross Registration & Gate Revenue: $${"%.2f".format(report.totalGrossIncome)}")
        appendLine("• Total Cash Expenses (Budgets + Itemized Receipts): $${"%.2f".format(report.totalCashExpenses)}")
        appendLine("• Net Cash Surplus / (Deficit): $${"%.2f".format(report.netCashSurplus)}")
        appendLine("• In-Kind Community Sponsorship Offset (ext. 1216): $${"%.2f".format(report.totalInKindSponsorshipValue)}")
        appendLine("• Leftover Patch & Award Carryover Credit (ext. 1210): $${"%.2f".format(report.totalCarryoverCreditDollars)}")
        appendLine("• Open Unreimbursed Volunteer Out-of-Pocket + Mileage: $${"%.2f".format(report.totalUnreimbursedOutOfPocket)}")
        appendLine()
        appendLine("PER-EVENT BREAKDOWN:")
        if (report.eventRows.isEmpty()) {
            appendLine("• No ${report.cycleYear} events logged yet.")
        } else {
            report.eventRows.forEach { r ->
                val mode = if (r.isActualized) "Actual" else "Projected"
                val sign = if (r.netCashSurplus >= 0) "+" else ""
                appendLine("• [${r.targetDate}] ${r.title} (${r.trackLabel}, $mode): Rev $${"%.2f".format(r.grossIncome)} - Exp $${"%.2f".format(r.cashExpenses)} = $sign$${"%.2f".format(r.netCashSurplus)} (In-Kind $${"%.2f".format(r.inKindValue)})")
            }
        }
    }

    suspend fun exportAnnualFiscalRollupPdf(
        context: Context,
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
    ): File = withContext(Dispatchers.IO) {
        val report = computeAnnualFiscalRollup(state, cycleYear)
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val c = page.canvas

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 48, 36) }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(167, 243, 208)
            textSize = 9.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 36, 33)
            textSize = 10f
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 108, 102)
            textSize = 9.2f
        }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 250, 247) }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 221, 211)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        c.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBg)
        c.drawText("HAWK MOUNTAIN COUNCIL • ACCOUNTING CLOSEOUT & ANNUAL FISCAL ROLLUP (EXT. 1212)", 36f, 28f, whiteSub)
        c.drawText("${state.profile.districtName} • $cycleYear Master Activities Fiscal Report", 36f, 52f, whiteBold)
        c.drawText("Submitted by ${state.profile.name} (${state.profile.roleTitle}) • Date: ${LocalDate.now()}", 36f, 72f, whiteSub)

        val kpiRect = RectF(36f, 104f, 576f, 246f)
        c.drawRoundRect(kpiRect, 10f, 10f, boxFill)
        c.drawRoundRect(kpiRect, 10f, 10f, boxBorder)
        c.drawText("1. EXECUTIVE ZERO-DEFICIT COUNCIL SUMMARY", 50f, 126f, secTitle)
        c.drawText("Status: ${report.healthHeadline}", 50f, 148f, boldBody)
        c.drawText("Gross Revenue: $${"%.2f".format(report.totalGrossIncome)}   •   Cash Expenses: $${"%.2f".format(report.totalCashExpenses)}   •   Net Cash: $${"%.2f".format(report.netCashSurplus)}", 50f, 170f, bodyPaint)
        c.drawText("In-Kind Sponsorship Value (ext. 1216): $${"%.2f".format(report.totalInKindSponsorshipValue)}   •   Carryover Patch Credit (ext. 1210): $${"%.2f".format(report.totalCarryoverCreditDollars)}", 50f, 192f, bodyPaint)
        c.drawText("Open Volunteer Reimbursements Due: $${"%.2f".format(report.totalUnreimbursedOutOfPocket)}   •   Youth Served / Basis: ${report.totalYouthServed}", 50f, 214f, bodyPaint)
        c.drawText("Combined Council Fiscal Value (Net Cash + In-Kind + Carryover): $${"%.2f".format(report.combinedFiscalBenefit)}", 50f, 234f, boldBody)

        val tblRect = RectF(36f, 264f, 576f, 650f)
        c.drawRoundRect(tblRect, 10f, 10f, boxFill)
        c.drawRoundRect(tblRect, 10f, 10f, boxBorder)
        c.drawText("2. PER-EVENT REVENUE, EXPENSE & SURPLUS LEDGER ($cycleYear)", 50f, 286f, secTitle)
        c.drawText("Date", 50f, 310f, boldBody)
        c.drawText("District Event", 120f, 310f, boldBody)
        c.drawText("Mode", 295f, 310f, boldBody)
        c.drawText("Income", 355f, 310f, boldBody)
        c.drawText("Expenses", 430f, 310f, boldBody)
        c.drawText("Net Cash", 505f, 310f, boldBody)

        var ry = 334f
        if (report.eventRows.isEmpty()) {
            c.drawText("No $cycleYear events entered yet.", 50f, ry, bodyPaint)
        } else {
            report.eventRows.take(13).forEach { r ->
                c.drawText(r.targetDate.take(10), 50f, ry, bodyPaint)
                c.drawText(r.title.take(28), 120f, ry, bodyPaint)
                c.drawText(if (r.isActualized) "Actual" else "Proj", 295f, ry, mutedPaint)
                c.drawText("$${"%.2f".format(r.grossIncome)}", 355f, ry, bodyPaint)
                c.drawText("$${"%.2f".format(r.cashExpenses)}", 430f, ry, bodyPaint)
                val sign = if (r.netCashSurplus >= 0) "+" else ""
                c.drawText("$sign$${"%.2f".format(r.netCashSurplus)}", 505f, ry, boldBody)
                ry += 22f
            }
        }

        c.drawText("Prepared for Linda Preston (Accounting Manager, ext. 1212) & Abby Rose Wertman (Frontier DE, ext. 1233)", 50f, 686f, bodyPaint)
        c.drawText("Activities Chair Signature: ___________________________   DE / Accounting Review: _______________________", 50f, 720f, bodyPaint)
        c.drawText("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • Strictly Zero Youth PII", 36f, 760f, mutedPaint)
        doc.finishPage(page)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "Frontier_Annual_Fiscal_Rollup_${cycleYear}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    // =========================================================================
    // 5. VEHICLE & TRACK-TRAILER LOAD-PLAN MANIFEST (+ NFC & PIXEL WATCH 4)
    // =========================================================================
    fun syncGearTotesIntoLoadManifest(
        state: ActivitiesHubState,
        activityId: String = "",
    ): Pair<ActivitiesHubState, Int> {
        val existingToteIds = state.vehicleLoadManifest.mapNotNull { it.toteId.takeIf(String::isNotBlank) }.toSet()
        val missingTotes = state.gearTotes.filter { it.id !in existingToteIds }
        if (missingTotes.isEmpty()) return state to 0
        val stamp = LocalTime.now().format(clockFmt)
        val added = missingTotes.map { tote ->
            val inferredZone = when {
                tote.label.contains("track", ignoreCase = true) ||
                    tote.label.contains("derby", ignoreCase = true) ||
                    tote.label.contains("sled", ignoreCase = true) -> VehicleLoadZone.TRACK_TRAILER
                tote.label.contains("canopy", ignoreCase = true) ||
                    tote.label.contains("igloo", ignoreCase = true) -> VehicleLoadZone.PICKUP_BED
                else -> VehicleLoadZone.HQ_TRUNK
            }
            VehicleLoadManifestItem(
                id = "load-tote-${tote.id}",
                activityId = activityId,
                toteId = tote.id,
                itemName = tote.label,
                vehicleZone = inferredZone,
                loadStage = VehicleLoadStage.STAGED,
                weightOrNotes = tote.category.ifBlank { tote.holderOrLocation },
                updatedAtLabel = stamp,
            )
        }
        return state.copy(vehicleLoadManifest = state.vehicleLoadManifest + added) to added.size
    }

    fun advanceLoadItemStage(
        state: ActivitiesHubState,
        itemIdOrToteId: String,
    ): Pair<ActivitiesHubState, VehicleLoadManifestItem>? {
        val target = state.vehicleLoadManifest.firstOrNull {
            it.id == itemIdOrToteId || (it.toteId.isNotBlank() && it.toteId == itemIdOrToteId)
        } ?: return null
        val nextStage = VehicleLoadStage.next(target.loadStage)
        val stamp = LocalTime.now().format(clockFmt)
        val updatedItem = target.copy(loadStage = nextStage, updatedAtLabel = stamp)
        val updatedList = state.vehicleLoadManifest.map { if (it.id == target.id) updatedItem else it }
        return state.copy(vehicleLoadManifest = updatedList) to updatedItem
    }

    suspend fun exportVehicleLoadManifestPdf(
        context: Context,
        state: ActivitiesHubState,
        activityId: String = "",
    ): File = withContext(Dispatchers.IO) {
        val act = state.activities.firstOrNull { it.id == activityId }
        val items = state.vehicleLoadManifest.filter { activityId.isBlank() || it.activityId.isBlank() || it.activityId == activityId }
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val c = page.canvas

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 48, 36) }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(167, 243, 208)
            textSize = 9.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 36, 33)
            textSize = 10f
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 10.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 108, 102)
            textSize = 9.2f
        }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 250, 247) }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 221, 211)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        c.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBg)
        c.drawText("FRONTIER DISTRICT • VEHICLE & TRACK-TRAILER 2-STAGE LOAD-PLAN MANIFEST", 36f, 28f, whiteSub)
        c.drawText(act?.let { "${it.title} (${it.targetDate.ifBlank { "Date TBD" }})" } ?: "District Gear & Track Trailer Load Plan", 36f, 52f, whiteBold)
        val loadedCnt = items.count { it.loadStage == VehicleLoadStage.LOADED_IN || it.loadStage == VehicleLoadStage.PACKED_OUT }
        val packedCnt = items.count { it.loadStage == VehicleLoadStage.PACKED_OUT }
        c.drawText("Load-In Verified: $loadedCnt/${items.size}   •   Camp Pack-Out Verified: $packedCnt/${items.size}   •   Lead: ${state.profile.name}", 36f, 72f, whiteSub)

        var y = 108f
        VehicleLoadZone.ordered.forEach { zone ->
            val zoneItems = items.filter { it.vehicleZone == zone }
            if (zoneItems.isNotEmpty() && y <= 680f) {
                val boxH = (44f + (zoneItems.take(8).size * 20f)).coerceAtMost(710f - y)
                val rect = RectF(36f, y, 576f, y + boxH)
                c.drawRoundRect(rect, 8f, 8f, boxFill)
                c.drawRoundRect(rect, 8f, 8f, boxBorder)
                c.drawText("${VehicleLoadZone.label(zone).uppercase()} (${zoneItems.size} item(s))", 48f, y + 20f, secTitle)
                var iy = y + 40f
                zoneItems.take(8).forEach { it ->
                    val inBox = if (it.loadStage == VehicleLoadStage.LOADED_IN || it.loadStage == VehicleLoadStage.PACKED_OUT) "[X] In" else "[ ] In"
                    val outBox = if (it.loadStage == VehicleLoadStage.PACKED_OUT) "[X] Out" else "[ ] Out"
                    val driverTxt = if (it.assignedDriver.isNotBlank()) " • Driver: ${it.assignedDriver}" else ""
                    val noteTxt = if (it.weightOrNotes.isNotBlank()) " (${it.weightOrNotes.take(24)})" else ""
                    c.drawText("$inBox  $outBox   ${it.itemName.take(34)}$noteTxt$driverTxt", 52f, iy, bodyPaint)
                    iy += 20f
                }
                y += boxH + 12f
            }
        }
        if (items.isEmpty()) {
            c.drawText("No load-plan manifest items entered yet.", 48f, 140f, boldBody)
        }

        c.drawText("Zero Gear Left Behind at Camp: Check BOTH [In] before departure and [Out] during Leave-No-Trace pack-out.", 36f, 740f, boldBody)
        c.drawText("NFC Tote Tag Format: FAH1|LOAD|<itemId> • Synced with Pixel Phone & Pixel Watch 4", 36f, 760f, mutedPaint)
        doc.finishPage(page)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "Frontier_Vehicle_Load_Manifest.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    // =========================================================================
    // 6. LEFTOVER PATCH & AWARD CARRYOVER CREDIT -> PROCUREMENT APPLY (EXT. 1210)
    // =========================================================================
    fun applyCarryoverToProcurementState(
        state: ActivitiesHubState,
        creditId: String,
        procurementId: String,
    ): ActivitiesHubState? {
        val credit = state.carryoverCredits.firstOrNull { it.id == creditId } ?: return null
        val proc = state.procurementItems.firstOrNull { it.id == procurementId } ?: return null
        val updatedProc = proc.copy(onHandCarryover = credit.quantityLeftover.coerceAtLeast(0))
        val updatedCredit = credit.copy(
            appliedToProcurementId = proc.id,
            disposition = CarryoverDisposition.CARRYOVER_NEXT_YEAR,
        )
        return state.copy(
            procurementItems = state.procurementItems.map { if (it.id == proc.id) updatedProc else it },
            carryoverCredits = state.carryoverCredits.map { if (it.id == credit.id) updatedCredit else it },
        )
    }

    // =========================================================================
    // 7. VOLUNTEER MILEAGE & OUT-OF-POCKET REIMBURSEMENT VOUCHER PDF (EXT. 1212)
    // =========================================================================
    fun buildReimbursementVoucherBrief(
        state: ActivitiesHubState,
        volunteerName: String,
        mileageItems: List<MileageTripEntry>,
        expenseItems: List<ExpenseLedgerItem>,
    ): String {
        val mileageTotal = mileageItems.sumOf { it.reimbursementAmount }
        val receiptTotal = expenseItems.sumOf { it.amount.coerceAtLeast(0.0) }
        val grandTotal = mileageTotal + receiptTotal
        return buildString {
            appendLine("HAWK MOUNTAIN COUNCIL • VOLUNTEER MILEAGE & OUT-OF-POCKET REIMBURSEMENT VOUCHER")
            appendLine("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406")
            appendLine("To: Linda Preston (Accounting Manager, ext. 1212) • CC: Abby Rose Wertman (Frontier DE, ext. 1233)")
            appendLine("Payee / Volunteer: ${volunteerName.ifBlank { state.profile.name }} • District: ${state.profile.districtName}")
            appendLine("Date Submitted: ${LocalDate.now()}")
            appendLine("────────────────────────────────────────────────────────────")
            appendLine("1. VOLUNTEER MILEAGE LOG (${mileageItems.size} trip(s) • Subtotal $${"%.2f".format(mileageTotal)})")
            if (mileageItems.isEmpty()) {
                appendLine("• None claimed on this voucher.")
            } else {
                mileageItems.forEach { m ->
                    appendLine("• [${m.date}] ${m.originToDestination} (${m.purpose}): ${"%.1f".format(m.miles)} mi @ $${"%.2f".format(m.ratePerMile)}/mi = $${"%.2f".format(m.reimbursementAmount)}")
                }
            }
            appendLine()
            appendLine("2. ITEMIZED OUT-OF-POCKET RECEIPTS (${expenseItems.size} receipt(s) • Subtotal $${"%.2f".format(receiptTotal)})")
            if (expenseItems.isEmpty()) {
                appendLine("• None claimed on this voucher.")
            } else {
                expenseItems.forEach { e ->
                    val ref = if (e.receiptRef.isNotBlank()) " [Ref ${e.receiptRef}]" else ""
                    appendLine("• [${e.date}] ${e.category} — ${e.description}$ref: $${"%.2f".format(e.amount)}")
                }
            }
            appendLine()
            appendLine("TOTAL REIMBURSEMENT REQUESTED: $${"%.2f".format(grandTotal)}")
        }
    }

    suspend fun exportReimbursementVoucherPdf(
        context: Context,
        state: ActivitiesHubState,
        volunteerName: String,
        mileageItems: List<MileageTripEntry>,
        expenseItems: List<ExpenseLedgerItem>,
    ): File = withContext(Dispatchers.IO) {
        val mileageTotal = mileageItems.sumOf { it.reimbursementAmount }
        val receiptTotal = expenseItems.sumOf { it.amount.coerceAtLeast(0.0) }
        val grandTotal = mileageTotal + receiptTotal
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 48, 36) }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(167, 243, 208)
            textSize = 9.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 36, 33)
            textSize = 9.8f
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 48, 36)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 108, 102)
            textSize = 9f
        }
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 250, 247) }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 221, 211)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        val p1 = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val c = p1.canvas
        c.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBg)
        c.drawText("HAWK MOUNTAIN COUNCIL • BEAVER SERVICE CENTER REIMBURSEMENT VOUCHER (EXT. 1212)", 36f, 28f, whiteSub)
        c.drawText("Volunteer Mileage & Out-of-Pocket Expense Claim — $${"%.2f".format(grandTotal)}", 36f, 52f, whiteBold)
        c.drawText("Payee: ${volunteerName.ifBlank { state.profile.name }}   •   District: ${state.profile.districtName}   •   Date: ${LocalDate.now()}", 36f, 72f, whiteSub)

        // Box 1: Mileage Trips
        val mileRect = RectF(36f, 104f, 576f, 304f)
        c.drawRoundRect(mileRect, 10f, 10f, boxFill)
        c.drawRoundRect(mileRect, 10f, 10f, boxBorder)
        c.drawText("1. VOLUNTEER MILEAGE TRIPS (Subtotal: $${"%.2f".format(mileageTotal)})", 50f, 126f, secTitle)
        var my = 150f
        if (mileageItems.isEmpty()) {
            c.drawText("No mileage legs attached to this voucher.", 50f, my, mutedPaint)
        } else {
            mileageItems.take(7).forEach { m ->
                c.drawText(
                    "${m.date.take(10)}  •  ${m.originToDestination.take(28)} (${m.purpose.take(22)})  •  ${"%.1f".format(m.miles)} mi @ $${"%.2f".format(m.ratePerMile)} = $${"%.2f".format(m.reimbursementAmount)}",
                    50f,
                    my,
                    bodyPaint,
                )
                my += 20f
            }
        }

        // Box 2: Itemized Out-of-Pocket Receipts
        val expRect = RectF(36f, 320f, 576f, 556f)
        c.drawRoundRect(expRect, 10f, 10f, boxFill)
        c.drawRoundRect(expRect, 10f, 10f, boxBorder)
        c.drawText("2. ITEMIZED OUT-OF-POCKET RECEIPTS (Subtotal: $${"%.2f".format(receiptTotal)})", 50f, 342f, secTitle)
        var ey = 366f
        if (expenseItems.isEmpty()) {
            c.drawText("No out-of-pocket receipts attached to this voucher.", 50f, ey, mutedPaint)
        } else {
            expenseItems.take(8).forEach { e ->
                val actTitle = state.activities.firstOrNull { it.id == e.activityId }?.title?.take(18) ?: "District"
                c.drawText(
                    "${e.date.take(10)}  •  [$actTitle] ${e.category.take(16)}: ${e.description.take(28)}  •  $${"%.2f".format(e.amount)}",
                    50f,
                    ey,
                    bodyPaint,
                )
                ey += 21f
            }
        }

        // Box 3: Signatures & Total
        val sigRect = RectF(36f, 572f, 576f, 734f)
        c.drawRoundRect(sigRect, 10f, 10f, boxFill)
        c.drawRoundRect(sigRect, 10f, 10f, boxBorder)
        c.drawText("3. VOUCHER CERTIFICATION & ACCOUNTING APPROVAL (LINDA PRESTON EXT. 1212)", 50f, 594f, secTitle)
        c.drawText("Mileage Subtotal: $${"%.2f".format(mileageTotal)}   +   Receipts Subtotal: $${"%.2f".format(receiptTotal)}   =   TOTAL CLAIM: $${"%.2f".format(grandTotal)}", 50f, 618f, boldBody)
        c.drawText("I certify these expenses were incurred exclusively for official Frontier District / Hawk Mountain Council youth activities.", 50f, 642f, mutedPaint)
        c.drawText("Claimant Signature: ______________________________   Date: ______________", 50f, 676f, bodyPaint)
        c.drawText("Activities Chair / DE Approval: ____________________   Acct (ext. 1212): ______________", 50f, 710f, bodyPaint)

        c.drawText("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406", 36f, 760f, mutedPaint)
        doc.finishPage(p1)

        // Optional Page 2: Embedded Receipt Thumbnails from ML Kit OCR scans if present!
        val thumbBitmaps = expenseItems.mapNotNull { item ->
            val path = item.receiptThumbPath.trim()
            if (path.isBlank()) null
            else {
                val bmp = if (path.startsWith("data:image/")) {
                    decodeDataUrlBitmap(path)
                } else {
                    val f = File(path)
                    if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
                }
                bmp?.let { item to it }
            }
        }
        if (thumbBitmaps.isNotEmpty()) {
            val p2 = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 2).create())
            val c2 = p2.canvas
            c2.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerBg)
            c2.drawText("PAGE 2 • ATTACHED RECEIPT SCAN PROOFS (${thumbBitmaps.size} ATTACHED)", 36f, 30f, whiteSub)
            c2.drawText("Payee: ${volunteerName.ifBlank { state.profile.name }} • Voucher Total $${"%.2f".format(grandTotal)}", 36f, 54f, whiteBold)

            thumbBitmaps.take(4).forEachIndexed { idx, (exp, bmp) ->
                val col = idx % 2
                val row = idx / 2
                val left = if (col == 0) 36 else 316
                val top = 98 + (row * 316)
                val cardRect = RectF(left.toFloat(), top.toFloat(), (left + 260).toFloat(), (top + 296).toFloat())
                c2.drawRoundRect(cardRect, 8f, 8f, boxFill)
                c2.drawRoundRect(cardRect, 8f, 8f, boxBorder)
                c2.drawText("${exp.date.take(10)} • $${"%.2f".format(exp.amount)}", left + 12f, top + 20f, boldBody)
                c2.drawText(exp.description.take(30), left + 12f, top + 36f, mutedPaint)
                val dst = Rect(left + 14, top + 46, left + 246, top + 284)
                c2.drawBitmap(bmp, null, dst, null)
            }
            c2.drawText("Page 2 of 2 • OCR Receipt Proofs Attached Automatically by Frontier Activities Hub", 36f, 760f, mutedPaint)
            doc.finishPage(p2)
        }

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = volunteerName.ifBlank { state.profile.name }.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Volunteer" }
        val outFile = File(outDir, "Frontier_Reimbursement_Voucher_${slug}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    // =========================================================================
    // 8. JSON CODECS FOR REPOSITORY, CLOUDSYNC & .FAHBACKUP
    // =========================================================================
    fun encodePatchQuotesArray(items: List<PatchVendorQuoteEntry>): JSONArray = JSONArray().apply {
        items.forEach { q ->
            put(
                JSONObject().apply {
                    put("id", q.id)
                    put("activityId", q.activityId)
                    put("itemTitle", q.itemTitle)
                    put("vendorName", q.vendorName)
                    put("specSummary", q.specSummary)
                    put("artworkThumbDataUrl", q.artworkThumbDataUrl)
                    put("priceAt50", q.priceAt50)
                    put("priceAt100", q.priceAt100)
                    put("priceAt150", q.priceAt150)
                    put("priceAt250", q.priceAt250)
                    put("setupAndShippingFee", q.setupAndShippingFee)
                    put("selectedTierQty", q.selectedTierQty)
                    put("artworkApprovedDate", q.artworkApprovedDate)
                    put("status", q.status)
                    put("linkedProcurementId", q.linkedProcurementId)
                }
            )
        }
    }

    fun decodePatchQuotesArray(arr: JSONArray?): List<PatchVendorQuoteEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val title = o.optString("itemTitle").trim()
                if (id.isBlank() || title.isBlank()) continue
                add(
                    PatchVendorQuoteEntry(
                        id = id,
                        activityId = o.optString("activityId"),
                        itemTitle = title,
                        vendorName = o.optString("vendorName", "Patch Vendor"),
                        specSummary = o.optString("specSummary"),
                        artworkThumbDataUrl = o.optString("artworkThumbDataUrl").take(16_000),
                        priceAt50 = o.optDouble("priceAt50", 0.0),
                        priceAt100 = o.optDouble("priceAt100", 0.0),
                        priceAt150 = o.optDouble("priceAt150", 0.0),
                        priceAt250 = o.optDouble("priceAt250", 0.0),
                        setupAndShippingFee = o.optDouble("setupAndShippingFee", 0.0),
                        selectedTierQty = o.optInt("selectedTierQty", 100),
                        artworkApprovedDate = o.optString("artworkApprovedDate"),
                        status = o.optString("status", PatchQuoteStatus.COMPARING),
                        linkedProcurementId = o.optString("linkedProcurementId"),
                    )
                )
            }
        }
    }

    fun encodeInKindArray(items: List<InKindSponsorshipEntry>): JSONArray = JSONArray().apply {
        items.forEach { s ->
            put(
                JSONObject().apply {
                    put("id", s.id)
                    put("activityId", s.activityId)
                    put("donorOrBusinessName", s.donorOrBusinessName)
                    put("contactName", s.contactName)
                    put("contactEmail", s.contactEmail)
                    put("contributionCategory", s.contributionCategory)
                    put("itemDescription", s.itemDescription)
                    put("estimatedValueUsd", s.estimatedValueUsd)
                    put("status", s.status)
                    put("receivedDate", s.receivedDate)
                    put("notes", s.notes)
                }
            )
        }
    }

    fun decodeInKindArray(arr: JSONArray?): List<InKindSponsorshipEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val donor = o.optString("donorOrBusinessName").trim()
                if (id.isBlank() || donor.isBlank()) continue
                add(
                    InKindSponsorshipEntry(
                        id = id,
                        activityId = o.optString("activityId"),
                        donorOrBusinessName = donor,
                        contactName = o.optString("contactName"),
                        contactEmail = o.optString("contactEmail"),
                        contributionCategory = o.optString("contributionCategory", InKindCategory.FOOD_HOSPITALITY),
                        itemDescription = o.optString("itemDescription"),
                        estimatedValueUsd = o.optDouble("estimatedValueUsd", 0.0),
                        status = o.optString("status", InKindStatus.PLEDGED),
                        receivedDate = o.optString("receivedDate"),
                        notes = o.optString("notes"),
                    )
                )
            }
        }
    }

    fun encodeVehicleLoadArray(items: List<VehicleLoadManifestItem>): JSONArray = JSONArray().apply {
        items.forEach { m ->
            put(
                JSONObject().apply {
                    put("id", m.id)
                    put("activityId", m.activityId)
                    put("toteId", m.toteId)
                    put("itemName", m.itemName)
                    put("vehicleZone", m.vehicleZone)
                    put("loadStage", m.loadStage)
                    put("assignedDriver", m.assignedDriver)
                    put("weightOrNotes", m.weightOrNotes)
                    put("updatedAtLabel", m.updatedAtLabel)
                }
            )
        }
    }

    fun decodeVehicleLoadArray(arr: JSONArray?): List<VehicleLoadManifestItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val name = o.optString("itemName").trim()
                if (id.isBlank() || name.isBlank()) continue
                add(
                    VehicleLoadManifestItem(
                        id = id,
                        activityId = o.optString("activityId"),
                        toteId = o.optString("toteId"),
                        itemName = name,
                        vehicleZone = o.optString("vehicleZone", VehicleLoadZone.TRACK_TRAILER),
                        loadStage = o.optString("loadStage", VehicleLoadStage.STAGED),
                        assignedDriver = o.optString("assignedDriver"),
                        weightOrNotes = o.optString("weightOrNotes"),
                        updatedAtLabel = o.optString("updatedAtLabel"),
                    )
                )
            }
        }
    }

    fun encodeCarryoverArray(items: List<CarryoverInventoryCreditItem>): JSONArray = JSONArray().apply {
        items.forEach { c ->
            put(
                JSONObject().apply {
                    put("id", c.id)
                    put("sourceActivityId", c.sourceActivityId)
                    put("cycleYear", c.cycleYear)
                    put("itemTitle", c.itemTitle)
                    put("category", c.category)
                    put("quantityLeftover", c.quantityLeftover)
                    put("unitCostPaid", c.unitCostPaid)
                    put("disposition", c.disposition)
                    put("storageToteLabel", c.storageToteLabel)
                    put("appliedToProcurementId", c.appliedToProcurementId)
                }
            )
        }
    }

    fun decodeCarryoverArray(arr: JSONArray?): List<CarryoverInventoryCreditItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val title = o.optString("itemTitle").trim()
                if (id.isBlank() || title.isBlank()) continue
                add(
                    CarryoverInventoryCreditItem(
                        id = id,
                        sourceActivityId = o.optString("sourceActivityId"),
                        cycleYear = o.optInt("cycleYear", 2027),
                        itemTitle = title,
                        category = o.optString("category", CarryoverItemCategory.PATCHES),
                        quantityLeftover = o.optInt("quantityLeftover", 0),
                        unitCostPaid = o.optDouble("unitCostPaid", 0.0),
                        disposition = o.optString("disposition", CarryoverDisposition.CARRYOVER_NEXT_YEAR),
                        storageToteLabel = o.optString("storageToteLabel"),
                        appliedToProcurementId = o.optString("appliedToProcurementId"),
                    )
                )
            }
        }
    }

    fun encodeMileageArray(items: List<MileageTripEntry>): JSONArray = JSONArray().apply {
        items.forEach { m ->
            put(
                JSONObject().apply {
                    put("id", m.id)
                    put("activityId", m.activityId)
                    put("date", m.date)
                    put("volunteerName", m.volunteerName)
                    put("originToDestination", m.originToDestination)
                    put("purpose", m.purpose)
                    put("miles", m.miles)
                    put("ratePerMile", m.ratePerMile)
                    put("reimbursed", m.reimbursed)
                }
            )
        }
    }

    fun decodeMileageArray(arr: JSONArray?): List<MileageTripEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val route = o.optString("originToDestination").trim()
                if (id.isBlank() || route.isBlank()) continue
                add(
                    MileageTripEntry(
                        id = id,
                        activityId = o.optString("activityId"),
                        date = o.optString("date"),
                        volunteerName = o.optString("volunteerName", "Chad D. Geist"),
                        originToDestination = route,
                        purpose = o.optString("purpose"),
                        miles = o.optDouble("miles", 0.0),
                        ratePerMile = o.optDouble("ratePerMile", 0.25),
                        reimbursed = o.optBoolean("reimbursed", false),
                    )
                )
            }
        }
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
