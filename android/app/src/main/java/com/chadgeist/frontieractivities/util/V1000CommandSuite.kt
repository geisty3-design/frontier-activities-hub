package com.chadgeist.frontieractivities.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.ChairProfile
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.DistrictUnitEntry
import com.chadgeist.frontieractivities.model.SupportTeamMember
import com.chadgeist.frontieractivities.model.TeamMemberStage
import com.chadgeist.frontieractivities.model.UnitEventCheckIn
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.roundToInt

// =========================================================================
// WAVE 2 (v10.0.0) DATA MODELS — ZERO PRE-SEEDED DATA & ZERO YOUTH PII
// =========================================================================

data class GateDepositCheckItem(
    val id: String,
    val unitLabel: String,
    val checkNumber: String,
    val amount: Double,
    val memo: String = "",
)

data class EventGateDepositEnvelope(
    val id: String,
    val activityId: String,
    val prepaidBlackPugYouth: Int = 0,
    val prepaidBlackPugAdults: Int = 0,
    val prepaidBlackPugAmount: Double = 0.0,
    val walkInYouthCount: Int = 0,
    val walkInAdultCount: Int = 0,
    val walkInYouthFee: Double = 0.0,
    val walkInAdultFee: Double = 0.0,
    val cashBills20: Int = 0,
    val cashBills10: Int = 0,
    val cashBills5: Int = 0,
    val cashBills1: Int = 0,
    val cashCoinsTotal: Double = 0.0,
    val checks: List<GateDepositCheckItem> = emptyList(),
    val preparerName: String = "Chad D. Geist",
    val verifierTwoDeepName: String = "",
    val envelopeSealCode: String = "",
    val notes: String = "",
    val closedOutAtIso: String = "",
) {
    val totalCashCollected: Double
        get() = (cashBills20 * 20.0) +
            (cashBills10 * 10.0) +
            (cashBills5 * 5.0) +
            (cashBills1 * 1.0) +
            cashCoinsTotal.coerceAtLeast(0.0)

    val totalChecksCollected: Double
        get() = checks.sumOf { it.amount.coerceAtLeast(0.0) }

    val totalEnvelopeDeposit: Double
        get() = totalCashCollected + totalChecksCollected

    val expectedWalkInFeeTotal: Double
        get() = (walkInYouthCount.coerceAtLeast(0) * walkInYouthFee.coerceAtLeast(0.0)) +
            (walkInAdultCount.coerceAtLeast(0) * walkInAdultFee.coerceAtLeast(0.0))

    val cashOverShortVariance: Double
        get() = totalEnvelopeDeposit - expectedWalkInFeeTotal

    val totalCombinedYouth: Int
        get() = prepaidBlackPugYouth.coerceAtLeast(0) + walkInYouthCount.coerceAtLeast(0)

    val totalCombinedAdults: Int
        get() = prepaidBlackPugAdults.coerceAtLeast(0) + walkInAdultCount.coerceAtLeast(0)

    val grandTotalGrossRevenue: Double
        get() = prepaidBlackPugAmount.coerceAtLeast(0.0) + totalEnvelopeDeposit
}

data class CsvSnapshotHistory(
    val activityId: String,
    val importedAtIso: String,
    val units: List<String> = emptyList(),
    val unitHeadcounts: Map<String, Int> = emptyMap(),
    val youthCount: Int = 0,
    val adultCount: Int = 0,
    val dietaryFlags: Map<String, Int> = emptyMap(),
) {
    val dietarySummary: String
        get() = dietaryFlags.entries
            .filter { it.value > 0 }
            .joinToString(", ") { "${it.value} ${it.key}" }
}

data class CsvUnitDeltaChange(
    val unitLabel: String,
    val previousCount: Int,
    val newCount: Int,
) {
    val delta: Int get() = newCount - previousCount
}

data class CsvDeltaDiffReport(
    val activityId: String,
    val comparedAgainstLabel: String,
    val previousYouthCount: Int,
    val newYouthCount: Int,
    val previousAdultCount: Int,
    val newAdultCount: Int,
    val newlyAddedUnits: List<String>,
    val removedUnits: List<String>,
    val headcountChanges: List<CsvUnitDeltaChange>,
    val newOrIncreasedDietaryFlags: Map<String, Int>,
    val snapshotToSave: CsvSnapshotHistory,
) {
    val youthDelta: Int get() = newYouthCount - previousYouthCount
    val adultDelta: Int get() = newAdultCount - previousAdultCount
    val hasAnyChanges: Boolean
        get() = newlyAddedUnits.isNotEmpty() ||
            removedUnits.isNotEmpty() ||
            headcountChanges.isNotEmpty() ||
            youthDelta != 0 ||
            adultDelta != 0 ||
            newOrIncreasedDietaryFlags.isNotEmpty()
}

data class OrgCalendarRoutingConfig(
    val cubScoutsDeviceCalId: Long = 0L,
    val cubScoutsWebCalId: String = "primary",
    val cubScoutsCalLabel: String = "",
    val scoutsBsaDeviceCalId: Long = 0L,
    val scoutsBsaWebCalId: String = "primary",
    val scoutsBsaCalLabel: String = "",
    val dayCampDeviceCalId: Long = 0L,
    val dayCampWebCalId: String = "primary",
    val dayCampCalLabel: String = "",
    val frontierDistrictDeviceCalId: Long = 0L,
    val frontierDistrictWebCalId: String = "primary",
    val frontierDistrictCalLabel: String = "",
) {
    fun deviceCalIdForTrack(track: String): Long = when (track) {
        ActivityTrack.CUB_SCOUTS -> cubScoutsDeviceCalId
        ActivityTrack.SCOUTS_BSA -> scoutsBsaDeviceCalId
        ActivityTrack.DAY_CAMP -> dayCampDeviceCalId
        else -> frontierDistrictDeviceCalId
    }

    fun calLabelForTrack(track: String): String = when (track) {
        ActivityTrack.CUB_SCOUTS -> cubScoutsCalLabel
        ActivityTrack.SCOUTS_BSA -> scoutsBsaCalLabel
        ActivityTrack.DAY_CAMP -> dayCampCalLabel
        else -> frontierDistrictCalLabel
    }

    fun trackForDeviceCalId(calendarId: Long): String? {
        if (calendarId <= 0L) return null
        val distinctMatches = buildList {
            if (cubScoutsDeviceCalId == calendarId) add(ActivityTrack.CUB_SCOUTS)
            if (scoutsBsaDeviceCalId == calendarId) add(ActivityTrack.SCOUTS_BSA)
            if (dayCampDeviceCalId == calendarId) add(ActivityTrack.DAY_CAMP)
        }
        return if (distinctMatches.size == 1) distinctMatches.first() else null
    }
}

object CertificateTierStyle {
    const val PARTICIPATION = "PARTICIPATION"
    const val HONOR_UNIT = "HONOR_UNIT"
    const val CHAMPION_STREAMER = "CHAMPION_STREAMER"

    fun label(style: String): String = when (style) {
        HONOR_UNIT -> "Honor Pack / Honor Patrol Streamer"
        CHAMPION_STREAMER -> "District Champion Gold Streamer"
        else -> "Frontier Unit Participation Certificate"
    }
}

data class CertificateRecipientUnit(
    val unitLabel: String,
    val subGroupLabel: String = "",
    val headcountSummary: String = "",
    val honorCitation: String = "",
)

object CommissaryMealProfile {
    const val CRACKER_BARREL = "CRACKER_BARREL"
    const val SATURDAY_TRAIL_LUNCH = "SATURDAY_TRAIL_LUNCH"
    const val WEEKEND_CAMPOREE_STAFF = "WEEKEND_CAMPOREE_STAFF"
    const val CUB_DAY_HYDRATION = "CUB_DAY_HYDRATION"

    val ordered = listOf(
        CRACKER_BARREL,
        SATURDAY_TRAIL_LUNCH,
        WEEKEND_CAMPOREE_STAFF,
        CUB_DAY_HYDRATION,
    )

    fun label(profile: String): String = when (profile) {
        SATURDAY_TRAIL_LUNCH -> "Event-Day Trail / Gym Lunch"
        WEEKEND_CAMPOREE_STAFF -> "2-Night Camporee Staff & Leaders"
        CUB_DAY_HYDRATION -> "Cub Derby / Regatta Hydration & Snacks"
        else -> "Friday / Saturday Cracker-Barrel"
    }
}

data class CommissaryLineItem(
    val category: String,
    val item: String,
    val quantityLabel: String,
    val allergyNote: String = "",
)

data class CommissaryShoppingPlan(
    val profileKey: String,
    val youthCount: Int,
    val adultCount: Int,
    val nightsCount: Int,
    val coolers48QtNeeded: Int,
    val ice20LbBagsNeeded: Int,
    val potableWaterGallons: Int,
    val parsedDietaryFlags: Map<String, Int>,
    val items: List<CommissaryLineItem>,
) {
    val totalParticipants: Int get() = youthCount + adultCount
}

object CommsBlastScope {
    const val ALL_CONFIRMED = "ALL_CONFIRMED"
    const val CH1_HQ_REG = "CH1_HQ_REG"
    const val CH2_OPS_TRACK = "CH2_OPS_TRACK"
    const val CH3_MEDICAL_SAFETY = "CH3_MEDICAL_SAFETY"
    const val CH4_JUDGES_STATIONS = "CH4_JUDGES_STATIONS"
    const val EVENT_ASSIGNED = "EVENT_ASSIGNED"

    val ordered = listOf(
        ALL_CONFIRMED,
        CH3_MEDICAL_SAFETY,
        CH4_JUDGES_STATIONS,
        CH2_OPS_TRACK,
        CH1_HQ_REG,
        EVENT_ASSIGNED,
    )

    fun label(scope: String): String = when (scope) {
        CH1_HQ_REG -> "Ch 1 HQ & Registration Desk"
        CH2_OPS_TRACK -> "Ch 2 Track, Pit & Operations"
        CH3_MEDICAL_SAFETY -> "Ch 3 Medical, EMT & Safety"
        CH4_JUDGES_STATIONS -> "Station Judges & Mayors"
        EVENT_ASSIGNED -> "Assigned to Selected Event"
        else -> "All Confirmed Support Team"
    }
}

object V1000CommandSuite {

    private val DIETARY_TOKENS = listOf(
        "Peanut",
        "Tree Nut",
        "Gluten",
        "Dairy",
        "Vegetarian",
        "Vegan",
        "Kosher",
        "Halal",
        "EpiPen",
        "Mobility",
        "Asthma",
    )

    // =========================================================================
    // 1. WALK-IN CASH & CHECK DEPOSIT ENVELOPE + BEAVER TRANSMITTAL PDF (ext. 1212)
    // =========================================================================

    fun findOrCreateDepositEnvelope(
        state: ActivitiesHubState,
        activity: DistrictActivity,
    ): EventGateDepositEnvelope {
        state.gateDeposits.firstOrNull { it.activityId == activity.id }?.let { return it }
        return EventGateDepositEnvelope(
            id = "dep-${activity.id}",
            activityId = activity.id,
            prepaidBlackPugYouth = activity.checkedInYouth.coerceAtLeast(0),
            prepaidBlackPugAdults = activity.checkedInAdults.coerceAtLeast(0),
            prepaidBlackPugAmount = activity.budgetIncome.coerceAtLeast(0.0),
            walkInYouthFee = if (activity.feePerYouth > 0.0) activity.feePerYouth else 15.0,
            walkInAdultFee = 0.0,
            preparerName = state.profile.name.ifBlank { "Chad D. Geist" },
            envelopeSealCode = "HMC-${activity.cycleYear}-${activity.id.takeLast(4).uppercase()}",
        )
    }

    fun upsertDepositEnvelope(
        state: ActivitiesHubState,
        envelope: EventGateDepositEnvelope,
    ): ActivitiesHubState {
        val nextList = state.gateDeposits.filterNot { it.activityId == envelope.activityId } + envelope
        return state.copy(gateDeposits = nextList)
    }

    fun applyWristWalkInDelta(
        state: ActivitiesHubState,
        activityId: String,
        youthDelta: Int,
        adultDelta: Int,
    ): Pair<ActivitiesHubState, String> {
        val target = state.activities.firstOrNull { it.id == activityId }
            ?: state.activities.firstOrNull()
            ?: return state to "Add an event first to log walk-in headcounts"
        val currentEnv = findOrCreateDepositEnvelope(state, target)
        val updatedEnv = currentEnv.copy(
            walkInYouthCount = (currentEnv.walkInYouthCount + youthDelta).coerceAtLeast(0),
            walkInAdultCount = (currentEnv.walkInAdultCount + adultDelta).coerceAtLeast(0),
        )
        val nextActs = state.activities.map { a ->
            if (a.id == target.id) {
                a.copy(
                    checkedInYouth = (a.checkedInYouth + youthDelta).coerceAtLeast(0),
                    checkedInAdults = (a.checkedInAdults + adultDelta).coerceAtLeast(0),
                )
            } else a
        }
        val nextState = upsertDepositEnvelope(state.copy(activities = nextActs), updatedEnv)
        return nextState to "Gate Walk-In (${target.title}): ${updatedEnv.walkInYouthCount}Y / ${updatedEnv.walkInAdultCount}A"
    }

    fun buildDepositTransmittalTextBrief(
        activity: DistrictActivity,
        envelope: EventGateDepositEnvelope,
        profile: ChairProfile,
    ): String = buildString {
        append("HAWK MOUNTAIN COUNCIL • BEAVER FAMILY SERVICE CENTER DEPOSIT TRANSMITTAL\n")
        append("5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • Accounting: Linda Preston (ext. 1212)\n")
        append("CC: Frontier DE Abby Rose Wertman (ext. 1233) • Scout Shop/Reg Victoria Krott (ext. 1210)\n")
        append("────────────────────────────────────────────────────────────\n\n")
        append("EVENT & ENVELOPE IDENTIFICATION\n")
        append("• District & Event: ${profile.districtName} — ${activity.title} (${activity.cycleYear})\n")
        append("• Event Date & Venue: ${activity.targetDate.ifBlank { LocalDate.now().toString() }} @ ${activity.venue.ifBlank { "Frontier Venue" }}\n")
        append("• Envelope Seal Code: ${envelope.envelopeSealCode.ifBlank { "UNSEALED" }}\n\n")
        append("1. PRE-PAID BLACK PUG / COUNCIL REGISTRATION\n")
        append("• Pre-Paid Headcount: ${envelope.prepaidBlackPugYouth} Youth + ${envelope.prepaidBlackPugAdults} Adults\n")
        append("• Pre-Paid Council Gross: $%.2f\n\n".format(envelope.prepaidBlackPugAmount))
        append("2. EVENT-DAY WALK-IN FEE RECONCILIATION\n")
        append("• Walk-In Youth: ${envelope.walkInYouthCount} @ $%.2f = $%.2f\n".format(
            envelope.walkInYouthFee,
            envelope.walkInYouthCount * envelope.walkInYouthFee,
        ))
        append("• Walk-In Adults: ${envelope.walkInAdultCount} @ $%.2f = $%.2f\n".format(
            envelope.walkInAdultFee,
            envelope.walkInAdultCount * envelope.walkInAdultFee,
        ))
        append("• Expected Walk-In Gate Total: $%.2f\n\n".format(envelope.expectedWalkInFeeTotal))
        append("3. PHYSICAL ENVELOPE CASH & CHECK DEPOSIT TALLY\n")
        append("• Currency Breakdown: $20x${envelope.cashBills20} ($${envelope.cashBills20 * 20}) | $10x${envelope.cashBills10} ($${envelope.cashBills10 * 10}) | $5x${envelope.cashBills5} ($${envelope.cashBills5 * 5}) | $1x${envelope.cashBills1} ($${envelope.cashBills1}) | Coins $%.2f\n".format(envelope.cashCoinsTotal))
        append("• Total Cash Enclosed: $%.2f\n".format(envelope.totalCashCollected))
        append("• Checks Enclosed (${envelope.checks.size}): $%.2f\n".format(envelope.totalChecksCollected))
        envelope.checks.forEach { chk ->
            val memoPart = if (chk.memo.isNotBlank()) " (${chk.memo})" else ""
            append("   - ${chk.unitLabel.ifBlank { "Unit" }} • Check #${chk.checkNumber.ifBlank { "—" }}: $%.2f$memoPart\n".format(chk.amount))
        }
        append("• TOTAL PHYSICAL ENVELOPE DEPOSIT: $%.2f\n".format(envelope.totalEnvelopeDeposit))
        val varSign = if (envelope.cashOverShortVariance >= 0.0) "+" else "-"
        append("• Walk-In Over / Short Variance: %s$%.2f\n".format(varSign, kotlin.math.abs(envelope.cashOverShortVariance)))
        append("• COMBINED EVENT GROSS (Black Pug + Gate Deposit): $%.2f\n\n".format(envelope.grandTotalGrossRevenue))
        append("TWO-DEEP CASH COUNT VERIFICATION\n")
        append("• Prepared By: ${envelope.preparerName.ifBlank { profile.name }}\n")
        append("• Verified By (2nd Adult Leader): ${envelope.verifierTwoDeepName.ifBlank { "______________________" }}\n")
        if (envelope.notes.isNotBlank()) {
            append("• Accounting Notes: ${envelope.notes}\n")
        }
    }

    fun generateBeaverDepositTransmittalPdf(
        context: Context,
        activity: DistrictActivity,
        envelope: EventGateDepositEnvelope,
        profile: ChairProfile,
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val c: Canvas = page.canvas

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(12, 34, 42) }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(217, 119, 6) }
        val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 248, 249) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(200, 212, 218)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 232, 218)
            textSize = 9.5f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        c.drawRect(0f, 0f, 612f, 82f, headerBg)
        c.drawRect(0f, 82f, 612f, 86f, accentPaint)
        c.drawText("HAWK MOUNTAIN COUNCIL • BEAVER SERVICE CENTER DEPOSIT TRANSMITTAL", 32f, 34f, titlePaint)
        c.drawText("5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • Accounting: Linda Preston (ext. 1212)", 32f, 52f, subHeaderPaint)
        c.drawText("${profile.districtName} • Event: ${activity.title} (${activity.targetDate.ifBlank { LocalDate.now().toString() }}) • Seal: ${envelope.envelopeSealCode.ifBlank { "PENDING" }}", 32f, 69f, subHeaderPaint)

        var y = 112f
        c.drawRoundRect(RectF(32f, y - 14f, 580f, y + 54f), 8f, 8f, boxBg)
        c.drawRoundRect(RectF(32f, y - 14f, 580f, y + 54f), 8f, 8f, borderPaint)
        c.drawText("1. PRE-PAID BLACK PUG / COUNCIL REGISTRATION SUMMARY", 44f, y + 2f, sectionPaint)
        c.drawText("Pre-Paid Attendance: ${envelope.prepaidBlackPugYouth} Youth + ${envelope.prepaidBlackPugAdults} Adults (${envelope.prepaidBlackPugYouth + envelope.prepaidBlackPugAdults} Total)", 44f, y + 21f, bodyPaint)
        c.drawText("Pre-Paid Online Registration Gross (Council Collected): $%.2f".format(envelope.prepaidBlackPugAmount), 44f, y + 38f, boldBodyPaint)

        y += 80f
        c.drawRoundRect(RectF(32f, y - 14f, 580f, y + 72f), 8f, 8f, boxBg)
        c.drawRoundRect(RectF(32f, y - 14f, 580f, y + 72f), 8f, 8f, borderPaint)
        c.drawText("2. EVENT-DAY WALK-IN GATE HEADCOUNT & EXPECTED FEES (ZERO YOUTH PII)", 44f, y + 2f, sectionPaint)
        c.drawText("Walk-In Youth: ${envelope.walkInYouthCount} Scouts x $%.2f = $%.2f".format(envelope.walkInYouthFee, envelope.walkInYouthCount * envelope.walkInYouthFee), 44f, y + 21f, bodyPaint)
        c.drawText("Walk-In Adults / Staff: ${envelope.walkInAdultCount} Adults x $%.2f = $%.2f".format(envelope.walkInAdultFee, envelope.walkInAdultCount * envelope.walkInAdultFee), 44f, y + 38f, bodyPaint)
        c.drawText("Expected Gate Walk-In Collection: $%.2f   |   Combined Event Attendance: ${envelope.totalCombinedYouth}Y + ${envelope.totalCombinedAdults}A".format(envelope.expectedWalkInFeeTotal), 44f, y + 56f, boldBodyPaint)

        y += 98f
        c.drawText("3. PHYSICAL DEPOSIT ENVELOPE — CURRENCY & CHECK TALLY", 32f, y, sectionPaint)
        y += 18f
        c.drawText("• $20 Bills: ${envelope.cashBills20} ($%.2f)   • $10 Bills: ${envelope.cashBills10} ($%.2f)   • $5 Bills: ${envelope.cashBills5} ($%.2f)   • $1 Bills: ${envelope.cashBills1} ($%.2f)".format(
            envelope.cashBills20 * 20.0,
            envelope.cashBills10 * 10.0,
            envelope.cashBills5 * 5.0,
            envelope.cashBills1 * 1.0,
        ), 36f, y, bodyPaint)
        y += 16f
        c.drawText("• Loose Coin Roll / Change Total: $%.2f   -->   TOTAL CASH ENCLOSED: $%.2f".format(
            envelope.cashCoinsTotal,
            envelope.totalCashCollected,
        ), 36f, y, boldBodyPaint)

        y += 24f
        c.drawText("• Itemized Unit / Walk-In Checks (${envelope.checks.size} enclosed — Total Checks: $%.2f):".format(envelope.totalChecksCollected), 36f, y, boldBodyPaint)
        y += 16f
        if (envelope.checks.isEmpty()) {
            c.drawText("   (No checks logged in this deposit envelope)", 42f, y, bodyPaint)
            y += 16f
        } else {
            envelope.checks.take(10).forEach { chk ->
                val memoStr = if (chk.memo.isNotBlank()) " — ${chk.memo}" else ""
                c.drawText("   • ${chk.unitLabel.ifBlank { "Unit" }}  |  Check #${chk.checkNumber.ifBlank { "—" }}  |  $%.2f$memoStr".format(chk.amount), 42f, y, bodyPaint)
                y += 15f
            }
            if (envelope.checks.size > 10) {
                c.drawText("   + ${envelope.checks.size - 10} additional check(s) attached on ledger", 42f, y, bodyPaint)
                y += 15f
            }
        }

        y += 14f
        c.drawRoundRect(RectF(32f, y - 12f, 580f, y + 62f), 8f, 8f, boxBg)
        c.drawRoundRect(RectF(32f, y - 12f, 580f, y + 62f), 8f, 8f, borderPaint)
        c.drawText("TOTAL PHYSICAL ENVELOPE DEPOSIT (CASH + CHECKS): $%.2f".format(envelope.totalEnvelopeDeposit), 44f, y + 6f, sectionPaint)
        val varSign = if (envelope.cashOverShortVariance >= 0.0) "+" else "-"
        c.drawText("Gate Over / Short Variance vs. Walk-In Count: %s$%.2f".format(varSign, kotlin.math.abs(envelope.cashOverShortVariance)), 44f, y + 25f, bodyPaint)
        c.drawText("COMBINED EVENT GROSS REVENUE (Black Pug + Physical Envelope): $%.2f".format(envelope.grandTotalGrossRevenue), 44f, y + 44f, boldBodyPaint)

        y += 92f
        if (envelope.notes.isNotBlank()) {
            c.drawText("Accounting / Closeout Notes: ${envelope.notes.take(110)}", 32f, y, bodyPaint)
            y += 24f
        }
        c.drawText("TWO-DEEP SC0UTING AMERICA CASH COUNT & ENVELOPE SEAL SIGNATURES", 32f, y, sectionPaint)
        y += 28f
        c.drawText("1. Activities Chair / Counter: ${envelope.preparerName.ifBlank { profile.name }}   Signature: _______________________", 32f, y, bodyPaint)
        y += 26f
        c.drawText("2. Second Adult Verifier: ${envelope.verifierTwoDeepName.ifBlank { "_______________________" }}   Signature: _______________________", 32f, y, bodyPaint)
        y += 26f
        c.drawText("3. Beaver Service Center Receipt (ext. 1212 / 1210): _______________________   Date: _____________", 32f, y, bodyPaint)

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "beaver-deposit-transmittal-${activity.id}-${LocalDate.now()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    // =========================================================================
    // 2. BLACK PUG / COUNCIL CSV "DELTA DIFF" IMPORTER (ZERO YOUTH PII)
    // =========================================================================

    fun parseEnhancedZeroPiiCsvSnapshot(
        activityId: String,
        rawCsv: String,
        importedAtIso: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
    ): CsvSnapshotHistory {
        val lines = rawCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 2) {
            return CsvSnapshotHistory(activityId = activityId, importedAtIso = importedAtIso)
        }
        val unitRegex = Regex("""\b(Pack|Troop|Crew)\s*#?\s*(\d{1,4})\b""", RegexOption.IGNORE_CASE)
        val adultRegex = Regex("""\b(adult|leader|parent|asm|scoutmaster|cubmaster|den leader|committee|staff)\b""", RegexOption.IGNORE_CASE)

        val unitHeadcounts = linkedMapOf<String, Int>()
        var youth = 0
        var adults = 0
        val dietaryCounts = linkedMapOf<String, Int>()

        // Scrub data rows strictly in RAM — never retain youth names, DOBs, emails, or street addresses
        lines.drop(1).forEach { row ->
            val cleaned = row.replace("\"", " ")
            val unitMatch = unitRegex.find(cleaned)
            val unitLabel = unitMatch?.let { m ->
                val kind = m.groupValues[1].lowercase().replaceFirstChar { it.uppercase() }
                "$kind ${m.groupValues[2]}"
            }
            if (unitLabel != null) {
                unitHeadcounts[unitLabel] = (unitHeadcounts[unitLabel] ?: 0) + 1
            }
            if (adultRegex.containsMatchIn(cleaned)) {
                adults += 1
            } else {
                youth += 1
            }
            DIETARY_TOKENS.forEach { flag ->
                if (cleaned.contains(flag, ignoreCase = true)) {
                    dietaryCounts[flag] = (dietaryCounts[flag] ?: 0) + 1
                }
            }
        }

        return CsvSnapshotHistory(
            activityId = activityId,
            importedAtIso = importedAtIso,
            units = unitHeadcounts.keys.toList(),
            unitHeadcounts = unitHeadcounts,
            youthCount = youth,
            adultCount = adults,
            dietaryFlags = dietaryCounts,
        )
    }

    fun parseDietaryCountsFromNotes(notes: String): Map<String, Int> {
        if (notes.isBlank()) return emptyMap()
        val out = linkedMapOf<String, Int>()
        DIETARY_TOKENS.forEach { token ->
            val numBefore = Regex("""(\d+)\s+${Regex.escape(token)}""", RegexOption.IGNORE_CASE).find(notes)
            if (numBefore != null) {
                val n = numBefore.groupValues[1].toIntOrNull() ?: 0
                if (n > 0) out[token] = n
            } else if (notes.contains(token, ignoreCase = true)) {
                out[token] = 1
            }
        }
        return out
    }

    fun computeCsvDeltaDiff(
        state: ActivitiesHubState,
        activityId: String,
        rawCsv: String,
    ): CsvDeltaDiffReport {
        val nextSnap = parseEnhancedZeroPiiCsvSnapshot(activityId = activityId, rawCsv = rawCsv)
        val prevSnap = state.csvImportSnapshots.lastOrNull { it.activityId == activityId }
        val act = state.activities.firstOrNull { it.id == activityId }

        val baselineUnits: List<String>
        val baselineHeadcounts: Map<String, Int>
        val baselineYouth: Int
        val baselineAdults: Int
        val baselineDietary: Map<String, Int>
        val comparedLabel: String

        if (prevSnap != null) {
            baselineUnits = prevSnap.units
            baselineHeadcounts = prevSnap.unitHeadcounts
            baselineYouth = prevSnap.youthCount
            baselineAdults = prevSnap.adultCount
            baselineDietary = prevSnap.dietaryFlags
            comparedLabel = "Previous CSV Import (${prevSnap.importedAtIso})"
        } else if (act != null) {
            val regUnitIds = act.unitParticipation.filterValues {
                it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
            }.keys
            baselineUnits = state.frontierUnits
                .filter { it.id in regUnitIds }
                .map { it.unitLabel }
            baselineHeadcounts = state.derbyAndCheckIn.unitCheckIns
                .filter { it.activityId == activityId }
                .associate { it.unitLabel to (it.youthCount + it.adultCount) }
            baselineYouth = act.checkedInYouth
            baselineAdults = act.checkedInAdults
            baselineDietary = parseDietaryCountsFromNotes(act.budgetNotes)
            comparedLabel = "Current Workspace Roster (${act.title})"
        } else {
            baselineUnits = emptyList()
            baselineHeadcounts = emptyMap()
            baselineYouth = 0
            baselineAdults = 0
            baselineDietary = emptyMap()
            comparedLabel = "Clean Baseline"
        }

        val prevNormMap = baselineUnits.associateBy { it.trim().lowercase() }
        val nextNormMap = nextSnap.units.associateBy { it.trim().lowercase() }

        val addedUnits = nextNormMap.filterKeys { it !in prevNormMap }.values.toList()
        val removedUnits = prevNormMap.filterKeys { it !in nextNormMap }.values.toList()

        val headcountChanges = mutableListOf<CsvUnitDeltaChange>()
        val prevCountByNorm = baselineHeadcounts.entries.associate { it.key.trim().lowercase() to it.value }
        nextSnap.unitHeadcounts.forEach { (uLabel, newCnt) ->
            val norm = uLabel.trim().lowercase()
            val oldCnt = prevCountByNorm[norm]
            if (oldCnt != null && oldCnt != newCnt) {
                headcountChanges += CsvUnitDeltaChange(
                    unitLabel = uLabel,
                    previousCount = oldCnt,
                    newCount = newCnt,
                )
            }
        }

        val newDietary = linkedMapOf<String, Int>()
        nextSnap.dietaryFlags.forEach { (flag, cnt) ->
            val prevCnt = baselineDietary[flag] ?: 0
            if (cnt > prevCnt) {
                newDietary[flag] = cnt - prevCnt
            }
        }

        return CsvDeltaDiffReport(
            activityId = activityId,
            comparedAgainstLabel = comparedLabel,
            previousYouthCount = baselineYouth,
            newYouthCount = nextSnap.youthCount,
            previousAdultCount = baselineAdults,
            newAdultCount = nextSnap.adultCount,
            newlyAddedUnits = addedUnits,
            removedUnits = removedUnits,
            headcountChanges = headcountChanges,
            newOrIncreasedDietaryFlags = newDietary,
            snapshotToSave = nextSnap,
        )
    }

    fun applyCsvDeltaToState(
        state: ActivitiesHubState,
        report: CsvDeltaDiffReport,
    ): ActivitiesHubState {
        val snap = report.snapshotToSave
        val legacyOutcome = ZeroPiiCsvOutcome(
            units = snap.units,
            youthCount = snap.youthCount,
            adultCount = snap.adultCount,
            dietarySummary = snap.dietarySummary,
        )
        // Ensure any newly discovered Pack/Troop labels in the CSV also exist in frontierUnits
        val existingLabelsNorm = state.frontierUnits.map { it.unitLabel.trim().lowercase() }.toMutableSet()
        val addedUnitEntries = mutableListOf<DistrictUnitEntry>()
        snap.units.forEach { label ->
            val norm = label.trim().lowercase()
            if (norm !in existingLabelsNorm) {
                existingLabelsNorm += norm
                val uType = if (norm.startsWith("troop")) "TROOP" else "PACK"
                val slug = norm.replace(Regex("[^a-z0-9]+"), "-")
                addedUnitEntries += DistrictUnitEntry(
                    id = "unit-csv-$slug",
                    unitLabel = label.trim(),
                    unitType = uType,
                )
            }
        }
        val withUnits = if (addedUnitEntries.isNotEmpty()) {
            state.copy(frontierUnits = state.frontierUnits + addedUnitEntries)
        } else state

        val applied = V300FieldSuite.applyCsvOutcomeToState(withUnits, report.activityId, legacyOutcome)
        val keptSnapshots = applied.csvImportSnapshots
            .filterNot { it.activityId == report.activityId } + snap
        return applied.copy(csvImportSnapshots = keptSnapshots)
    }

    // =========================================================================
    // 3. INSTANT CLOSING-FLAGS UNIT PARTICIPATION & HONOR STREAMER BATCH PDF
    // =========================================================================

    fun resolveCheckedInUnitsForCertificates(
        state: ActivitiesHubState,
        activity: DistrictActivity,
    ): List<CertificateRecipientUnit> {
        val recipients = linkedMapOf<String, CertificateRecipientUnit>()

        // 1. Explicit gate check-ins for this activity
        state.derbyAndCheckIn.unitCheckIns
            .filter { it.activityId == activity.id || state.activities.size == 1 }
            .forEach { ci ->
                val key = ci.unitLabel.trim().lowercase()
                if (key.isNotBlank()) {
                    recipients[key] = CertificateRecipientUnit(
                        unitLabel = ci.unitLabel.trim(),
                        headcountSummary = "${ci.youthCount} Youth • ${ci.adultCount} Adult Leaders",
                    )
                }
            }

        // 2. Units marked CHECKED_IN or REGISTERED on the activity participation map
        activity.unitParticipation.forEach { (unitId, stage) ->
            if (stage == UnitParticipationStage.CHECKED_IN || stage == UnitParticipationStage.REGISTERED) {
                val u = state.frontierUnits.firstOrNull { it.id == unitId }
                if (u != null) {
                    val key = u.unitLabel.trim().lowercase()
                    if (key !in recipients) {
                        recipients[key] = CertificateRecipientUnit(
                            unitLabel = u.unitLabel.trim(),
                            headcountSummary = if (stage == UnitParticipationStage.CHECKED_IN) "Checked In On-Site ✓" else "Registered Frontier Unit",
                        )
                    }
                }
            }
        }

        // 3. First Aid Meet / Klondike / Custom Competition patrols if Scouts BSA or Custom Comp
        if (activity.track == ActivityTrack.SCOUTS_BSA) {
            ActivitiesDomainLogic.computeMultiStationStandings(state.firstAidMeet).forEachIndexed { idx, st ->
                val key = "${st.unitLabel.trim().lowercase()}::${st.patrolName.trim().lowercase()}"
                recipients[key] = CertificateRecipientUnit(
                    unitLabel = st.unitLabel.trim(),
                    subGroupLabel = "${st.patrolName} Patrol",
                    headcountSummary = "${st.stationsCompleted} Station(s) • ${st.cumulativePoints} Pts",
                    honorCitation = if (idx < 3) "Top ${idx + 1} District First Aid Meet Standing" else "",
                )
            }
            state.klondikeDerby.patrolRuns.forEach { kr ->
                val key = "${kr.unitLabel.trim().lowercase()}::${kr.patrolName.trim().lowercase()}"
                if (key !in recipients) {
                    recipients[key] = CertificateRecipientUnit(
                        unitLabel = kr.unitLabel.trim(),
                        subGroupLabel = "${kr.patrolName} Sled Patrol",
                        headcountSummary = "Klondike Sled & Towns Completed",
                    )
                }
            }
        }

        state.customCompetitions
            .filter { it.linkedActivityId == activity.id || (it.linkedActivityId.isBlank() && it.track == activity.track) }
            .forEach { comp ->
                comp.entries.forEach { ent ->
                    if (ent.unitLabel.isNotBlank() || ent.teamOrDenName.isNotBlank()) {
                        val key = "${ent.unitLabel.trim().lowercase()}::${ent.teamOrDenName.trim().lowercase()}"
                        if (key !in recipients) {
                            recipients[key] = CertificateRecipientUnit(
                                unitLabel = ent.unitLabel.ifBlank { "Frontier Unit" },
                                subGroupLabel = ent.teamOrDenName,
                                headcountSummary = "${comp.title} • ${ent.scoresByCriterionId.values.sum()} Pts",
                            )
                        }
                    }
                }
            }

        return recipients.values.toList()
    }

    /**
     * Generates a multi-page Landscape (11x8.5 in = 792x612 pt) batch certificate PDF —
     * 1 crisp certificate page per checked-in unit/patrol, strictly zero youth PII.
     */
    fun generateClosingFlagsCertificatesBatchPdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity,
        recipients: List<CertificateRecipientUnit>,
        certificateStyle: String = CertificateTierStyle.PARTICIPATION,
        customCitation: String = "",
    ): File {
        val doc = PdfDocument()
        val safeRecipients = recipients.ifEmpty {
            listOf(
                CertificateRecipientUnit(
                    unitLabel = "Frontier District Participating Unit",
                    headcountSummary = activity.title,
                )
            )
        }

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(12, 34, 42) }
        val goldBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (certificateStyle) {
                CertificateTierStyle.CHAMPION_STREAMER -> Color.rgb(202, 138, 4)
                CertificateTierStyle.HONOR_UNIT -> Color.rgb(16, 185, 129)
                else -> Color.rgb(217, 119, 6)
            }
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        }
        val centerCouncilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 14f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val bannerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9)
            textSize = 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val unitHeroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subGroupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 118, 110)
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 13.5f
            textAlign = Paint.Align.CENTER
        }
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }

        val bannerHeadline = when (certificateStyle) {
            CertificateTierStyle.CHAMPION_STREAMER -> "FRONTIER DISTRICT CHAMPIONSHIP STREAMER AWARD"
            CertificateTierStyle.HONOR_UNIT -> "FRONTIER DISTRICT HONOR UNIT & PATROL STREAMER"
            else -> "CERTIFICATE OF UNIT PARTICIPATION & SCOUT SPIRIT"
        }

        safeRecipients.forEachIndexed { index, rec ->
            val pageInfo = PdfDocument.PageInfo.Builder(792, 612, index + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            c.drawColor(Color.rgb(253, 251, 247))
            c.drawRoundRect(RectF(26f, 26f, 766f, 586f), 14f, 14f, goldBorderPaint)
            c.drawRoundRect(RectF(36f, 36f, 756f, 576f), 10f, 10f, innerBorderPaint)

            // Top Ribbon Bar
            c.drawRect(36f, 56f, 756f, 92f, navyPaint)
            val topRibbonPaint = Paint(centerCouncilPaint).apply { color = Color.WHITE }
            c.drawText(
                "${state.profile.councilName.uppercase()} • ${state.profile.districtName.uppercase()} • SCOUTING AMERICA",
                396f,
                79f,
                topRibbonPaint,
            )

            c.drawText(bannerHeadline, 396f, 152f, bannerTitlePaint)
            c.drawText("This Frontier District Closing-Flags Streamer Citation is proudly presented to", 396f, 192f, bodyCenterPaint)

            c.drawText(rec.unitLabel.uppercase(), 396f, 254f, unitHeroPaint)
            var nextY = 286f
            if (rec.subGroupLabel.isNotBlank()) {
                c.drawText(rec.subGroupLabel, 396f, nextY, subGroupPaint)
                nextY += 32f
            } else {
                nextY += 10f
            }

            c.drawText(
                "In recognition of outstanding teamwork, Scout Law leadership, and active participation at",
                396f,
                nextY + 12f,
                bodyCenterPaint,
            )
            val eventTitlePaint = Paint(centerCouncilPaint).apply { textSize = 20f }
            c.drawText(
                "${state.profile.districtName} ${activity.title} (${activity.cycleYear})",
                396f,
                nextY + 46f,
                eventTitlePaint,
            )

            val dateVenueLine = listOfNotNull(
                activity.targetDate.ifBlank { LocalDate.now().toString() },
                activity.venue.takeIf { it.isNotBlank() },
                rec.headcountSummary.takeIf { it.isNotBlank() },
            ).joinToString("  •  ")
            c.drawText(dateVenueLine, 396f, nextY + 74f, bodyCenterPaint)

            val citationLine = customCitation.ifBlank { rec.honorCitation }
            if (citationLine.isNotBlank()) {
                val citPaint = Paint(subGroupPaint).apply { textSize = 13.5f }
                c.drawText("★ $citationLine ★", 396f, nextY + 104f, citPaint)
            }

            // Signature lines
            val sigY = 516f
            c.drawLine(110f, sigY, 330f, sigY, innerBorderPaint)
            c.drawText("${state.profile.name} — ${state.profile.roleTitle}", 220f, sigY + 18f, sigPaint)
            c.drawText(state.profile.districtName, 220f, sigY + 33f, sigPaint)

            c.drawLine(462f, sigY, 682f, sigY, innerBorderPaint)
            c.drawText("Abby Rose Wertman — Frontier District Executive", 572f, sigY + 18f, sigPaint)
            c.drawText(state.profile.councilName, 572f, sigY + 33f, sigPaint)

            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "frontier-unit-certificates-${activity.id}-${LocalDate.now()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    // =========================================================================
    // 4. MULTI-DAY CAMPOREE COMMISSARY & CRACKER-BARREL SHOPPING LIST SCALER
    // =========================================================================

    fun computeCommissaryShoppingPlan(
        youthCount: Int,
        adultCount: Int,
        mealProfile: String = CommissaryMealProfile.CRACKER_BARREL,
        nightsCount: Int = 1,
        dietarySourceText: String = "",
    ): CommissaryShoppingPlan {
        val safeY = youthCount.coerceAtLeast(0)
        val safeA = adultCount.coerceAtLeast(0)
        val total = (safeY + safeA).coerceAtLeast(1)
        val safeNights = nightsCount.coerceIn(1, 5)
        val dietaryMap = parseDietaryCountsFromNotes(dietarySourceText)

        val gfCount = dietaryMap["Gluten"] ?: 0
        val nutCount = (dietaryMap["Peanut"] ?: 0) + (dietaryMap["Tree Nut"] ?: 0)
        val dairyCount = (dietaryMap["Dairy"] ?: 0) + (dietaryMap["Vegan"] ?: 0)
        val vegCount = (dietaryMap["Vegetarian"] ?: 0) + (dietaryMap["Vegan"] ?: 0)

        val multiplier = if (mealProfile == CommissaryMealProfile.WEEKEND_CAMPOREE_STAFF) safeNights else 1
        val potableGallons = ceil(total * 0.5 * multiplier).roundToInt().coerceAtLeast(5)
        val coolersNeeded = ceil(total / 28.0).roundToInt().coerceAtLeast(1)
        val iceBags20Lb = (coolersNeeded * 2 * multiplier).coerceAtLeast(2)

        val lines = mutableListOf<CommissaryLineItem>()

        // Hydration baseline for all profiles
        lines += CommissaryLineItem(
            category = "Hydration & Ice",
            item = "5-Gallon Potable Water Jugs / Dispensers",
            quantityLabel = "${ceil(potableGallons / 5.0).roundToInt()} jugs ($potableGallons gal total)",
        )
        lines += CommissaryLineItem(
            category = "Hydration & Ice",
            item = "20-lb Food-Safe Ice Bags (${coolersNeeded}x 48-qt coolers)",
            quantityLabel = "$iceBags20Lb bags",
        )

        when (mealProfile) {
            CommissaryMealProfile.SATURDAY_TRAIL_LUNCH -> {
                val sandwiches = ceil(total * 1.25).roundToInt()
                lines += CommissaryLineItem(
                    category = "Trail Lunch Mains",
                    item = "Sub Rolls / Deli Sandwich Portions (1.25/person)",
                    quantityLabel = "$sandwiches portions",
                    allergyNote = if (gfCount > 0) "Include ${gfCount + 2} sealed Gluten-Free wraps/buns" else "",
                )
                if (vegCount > 0) {
                    lines += CommissaryLineItem(
                        category = "Dietary Safe Mains",
                        item = "Dedicated Vegetarian / Plant-Based Entree Portions",
                        quantityLabel = "${vegCount + 2} portions",
                        allergyNote = "Keep on separate labeled serving tray",
                    )
                }
                lines += CommissaryLineItem(
                    category = "Sides & Fruit",
                    item = "Whole Apples / Clementines & Individual Baked Chips",
                    quantityLabel = "${ceil(total * 1.15).roundToInt()} each",
                    allergyNote = if (nutCount > 0) "Verify 100% Peanut/Tree-Nut-Free facility labels ($nutCount flagged)" else "Nut-free recommended",
                )
                lines += CommissaryLineItem(
                    category = "Hot / Cold Drinks",
                    item = "Electrolyte Drink Mix Packets / Lemonade Gallons",
                    quantityLabel = "${ceil(total / 10.0).roundToInt()} canisters",
                )
            }

            CommissaryMealProfile.WEEKEND_CAMPOREE_STAFF -> {
                val eggs = ceil(total * 2.2 * safeNights).roundToInt()
                val coffeeLbs = ceil((safeA.coerceAtLeast(6) * 0.08 * safeNights)).roundToInt().coerceAtLeast(1)
                lines += CommissaryLineItem(
                    category = "Camporee Staff Breakfasts ($safeNights mornings)",
                    item = "Large Eggs + Sausage/Bacon & Bagels/Oatmeal",
                    quantityLabel = "$eggs eggs (${ceil(eggs / 12.0).roundToInt()} doz) + ${ceil(total * 1.2).roundToInt()} bagels",
                    allergyNote = if (gfCount > 0) "Pack ${gfCount + 2} certified GF oatmeal/bagel packs" else "",
                )
                lines += CommissaryLineItem(
                    category = "HQ Coffee & Cocoa Urn",
                    item = "Ground Coffee + Hot Cocoa Mix + Cups/Sleeves",
                    quantityLabel = "$coffeeLbs lb(s) coffee + ${ceil(total / 12.0).roundToInt()} cocoa canisters",
                    allergyNote = if (dairyCount > 0) "Include oat/soy creamer & dairy-free cocoa ($dairyCount flagged)" else "",
                )
                lines += CommissaryLineItem(
                    category = "Saturday Hot Dinner & Cracker-Barrel",
                    item = "Chili / Stew Base + Rolls + Evening Cheese/Cracker Trays",
                    quantityLabel = "${ceil(total * 12.0 / 16.0).roundToInt()} lbs main + ${ceil(total / 15.0).roundToInt()} cracker-barrel trays",
                    allergyNote = if (vegCount > 0) "Prepare 1 dedicated Vegetarian pot (${vegCount + 2} servings)" else "",
                )
            }

            CommissaryMealProfile.CUB_DAY_HYDRATION -> {
                lines += CommissaryLineItem(
                    category = "Cub Event Snack Table",
                    item = "Individual Pretzel / Goldfish / Fruit Snack Pouches",
                    quantityLabel = "${ceil(total * 1.2).roundToInt()} pouches",
                    allergyNote = "100% Peanut/Tree-Nut-Free packs" + (if (gfCount > 0) " + ${gfCount + 3} GF snack bags" else ""),
                )
                lines += CommissaryLineItem(
                    category = "Cub Event Snack Table",
                    item = "Fresh Granola-Free Fruit (Bananas & Clementines)",
                    quantityLabel = "${ceil(total * 1.0).roundToInt()} pieces",
                )
                lines += CommissaryLineItem(
                    category = "Volunteer & Judge Hospitality",
                    item = "HQ Coffee Box (96 oz) + Bottled Water Case (40-pk)",
                    quantityLabel = "${ceil(safeA.coerceAtLeast(8) / 10.0).roundToInt()} coffee box(es) + ${ceil(total / 32.0).roundToInt()} case(s)",
                )
            }

            else -> {
                // CRACKER_BARREL
                val cheeseLbs = ceil(total * 2.5 / 16.0).roundToInt().coerceAtLeast(2)
                val crackerSleeves = ceil(total / 8.0).roundToInt().coerceAtLeast(2)
                val meatLbs = ceil(total * 2.0 / 16.0).roundToInt().coerceAtLeast(2)
                lines += CommissaryLineItem(
                    category = "Cracker-Barrel Savory",
                    item = "Sliced Cheddar / Pepper Jack Cheese Blocks",
                    quantityLabel = "$cheeseLbs lbs",
                    allergyNote = if (dairyCount > 0) "Add ${dairyCount + 2} dairy-free hummus/plant-cheese cups" else "",
                )
                lines += CommissaryLineItem(
                    category = "Cracker-Barrel Savory",
                    item = "Assorted Cracker Sleeves & Pretzel Tubs",
                    quantityLabel = "$crackerSleeves sleeves + ${ceil(total / 25.0).roundToInt()} pretzel tub(s)",
                    allergyNote = if (gfCount > 0) "Add ${ceil(gfCount / 4.0).roundToInt().coerceAtLeast(1)} sealed GF rice-cracker box(es) w/ separate tongs" else "",
                )
                lines += CommissaryLineItem(
                    category = "Cracker-Barrel Protein & Produce",
                    item = "Summer Sausage / Pepperoni & Veggie/Fruit Platter",
                    quantityLabel = "$meatLbs lbs + ${ceil(total / 18.0).roundToInt().coerceAtLeast(1)} produce tray(s)",
                    allergyNote = if (vegCount > 0) "Keep meat separate from cheese/veggie platters ($vegCount Vegetarian/Vegan)" else "",
                )
                lines += CommissaryLineItem(
                    category = "Warm Drinks",
                    item = "Hot Cocoa / Cider Packets & Decaf Coffee",
                    quantityLabel = "${ceil(total * 1.15).roundToInt()} servings",
                    allergyNote = if (nutCount > 0) "Strictly NO peanut/tree-nut cookies or trail mix ($nutCount flagged)" else "Keep table nut-free",
                )
            }
        }

        lines += CommissaryLineItem(
            category = "Sanitation & Paper Goods",
            item = "Heavy-Duty Plates/Napkins, Serving Gloves, Hand Sanitizer & 42-Gal Trash Bags",
            quantityLabel = "${ceil(total * 1.3 * multiplier).roundToInt()} plates/cups + ${(coolersNeeded * 3).coerceAtLeast(6)} contractor bags",
        )

        return CommissaryShoppingPlan(
            profileKey = mealProfile,
            youthCount = safeY,
            adultCount = safeA,
            nightsCount = safeNights,
            coolers48QtNeeded = coolersNeeded,
            ice20LbBagsNeeded = iceBags20Lb,
            potableWaterGallons = potableGallons,
            parsedDietaryFlags = dietaryMap,
            items = lines,
        )
    }

    fun formatCommissaryShoppingListText(
        activityTitle: String,
        plan: CommissaryShoppingPlan,
    ): String = buildString {
        append("🛒 FRONTIER DISTRICT COMMISSARY & CRACKER-BARREL SHOPPING LIST\n")
        append("Event: ${activityTitle.ifBlank { "Frontier District Event" }} • Profile: ${CommissaryMealProfile.label(plan.profileKey)}\n")
        append("Headcount Basis: ${plan.youthCount} Youth + ${plan.adultCount} Adults (${plan.totalParticipants} Total • Zero Youth PII)\n")
        append("Logistics: ${plan.coolers48QtNeeded}x 48-qt Coolers • ${plan.ice20LbBagsNeeded}x 20-lb Ice Bags • ${plan.potableWaterGallons} gal Water\n")
        if (plan.parsedDietaryFlags.isNotEmpty()) {
            append("Anonymous Allergy/Access Flags: ${plan.parsedDietaryFlags.entries.joinToString(", ") { "${it.value} ${it.key}" }}\n")
        }
        append("────────────────────────────────────────────────────\n")
        plan.items.forEach { item ->
            append("☐ [${item.category}] ${item.item} — ${item.quantityLabel}\n")
            if (item.allergyNote.isNotBlank()) {
                append("    ⚠️ ${item.allergyNote}\n")
            }
        }
    }

    // =========================================================================
    // 5. SUPPORT TEAM CHANNEL & STATION COMMS BLAST (GROUP SMS & BCC GMAIL)
    // =========================================================================

    fun filterSupportTeamForBlast(
        state: ActivitiesHubState,
        scopeKey: String,
        selectedActivityId: String = "",
        confirmedOnly: Boolean = true,
    ): List<SupportTeamMember> {
        return state.teamMembers.filter { m ->
            val stageOk = if (confirmedOnly) {
                m.stage == TeamMemberStage.CONFIRMED || m.stage == TeamMemberStage.APPOINTED
            } else true
            if (!stageOk) return@filter false

            val ch = m.radioChannel.lowercase()
            val role = m.roleTitle.lowercase()
            when (scopeKey) {
                CommsBlastScope.CH1_HQ_REG ->
                    ch.contains("ch 1") || ch.contains("hq") || role.contains("check-in") || role.contains("reg") || role.contains("hq")
                CommsBlastScope.CH2_OPS_TRACK ->
                    ch.contains("ch 2") || role.contains("track") || role.contains("pit") || role.contains("scale") || role.contains("logistics") || role.contains("parking")
                CommsBlastScope.CH3_MEDICAL_SAFETY ->
                    ch.contains("ch 3") || ch.contains("med") || role.contains("med") || role.contains("emt") || role.contains("health") || role.contains("safe") || role.contains("range") ||
                        m.credentialTags.any { it.contains("EMT", true) || it.contains("RN", true) || it.contains("First Aid", true) }
                CommsBlastScope.CH4_JUDGES_STATIONS ->
                    ch.contains("ch 4") || role.contains("judge") || role.contains("station") || role.contains("mayor") || role.contains("score")
                CommsBlastScope.EVENT_ASSIGNED ->
                    selectedActivityId.isNotBlank() && m.assignedActivityId == selectedActivityId
                else -> true
            }
        }
    }

    fun buildSupportTeamBlastDraft(
        scopeKey: String,
        activity: DistrictActivity?,
        chairName: String,
        customAlertText: String = "",
    ): Pair<String, String> {
        val evLabel = activity?.title ?: "Frontier District Event"
        val datePart = activity?.targetDate?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val venuePart = activity?.venue?.takeIf { it.isNotBlank() }?.let { " @ $it" }.orEmpty()
        val subject = "[Frontier Staff • ${CommsBlastScope.label(scopeKey)}] $evLabel$datePart"
        val body = if (customAlertText.isNotBlank()) {
            "Frontier Support Team (${CommsBlastScope.label(scopeKey)}) — $evLabel$venuePart:\n\n${customAlertText.trim()}\n\n— $chairName, Frontier Activities Lead"
        } else {
            "Hi Frontier Support Team (${CommsBlastScope.label(scopeKey)})! Quick station & comms check for $evLabel$datePart$venuePart: please monitor your assigned FRS channel (Ch 1 HQ / Ch 3 Medical) and check in at HQ 30 minutes prior to opening flags. Thank you for serving Frontier Scouts! — $chairName"
        }
        return subject to body
    }

    fun launchGroupSmsBlast(
        context: Context,
        recipients: List<SupportTeamMember>,
        messageBody: String,
    ): Boolean {
        val phones = recipients
            .map { it.phone.replace(Regex("[^0-9+]"), "") }
            .filter { it.length >= 7 }
            .distinct()
        if (phones.isEmpty()) return false
        val joined = phones.joinToString(";")
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${Uri.encode(joined)}")
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun launchBccEmailBlast(
        context: Context,
        recipients: List<SupportTeamMember>,
        subject: String,
        messageBody: String,
    ): Boolean {
        val emails = recipients
            .map { it.email.trim() }
            .filter { it.contains("@") }
            .distinct()
        if (emails.isEmpty()) return false
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_BCC, emails.toTypedArray())
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
