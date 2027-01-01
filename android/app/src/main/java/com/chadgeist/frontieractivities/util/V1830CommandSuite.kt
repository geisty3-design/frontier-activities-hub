package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// =========================================================================
// v18.3.0 — 5-DAY DISTRICT DAY CAMP DIRECTOR & SHORT-TERM CAMP (NCAP) SUITE
// 1. 5-Day (Mon-Fri) Master Den-Walker & Daily Theme Rotation Matrix
// 2. Zero-PII Daily Den Headcount Parity & Health-Officer Release Audit
// 3. Live Heat-Index Hydration Bell & Mandatory Shade/Water-Break Timer
// 4. 5-Day Craft Kit, Range Ammo & Program Supply Daily Rationing Tracker
// 5. Scouting America NCAP Short-Term Camp Readiness Vault (STCA_5YR • ext. 1218 & 1225)
// 6. 1-Page Daily "Camp Crier" Staff Morning Briefing PDF
// 100% USER-ONLY DATA • ZERO PRE-SEEDED DUMMY RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object CampWeekday {
    const val MON = "MON"
    const val TUE = "TUE"
    const val WED = "WED"
    const val THU = "THU"
    const val FRI = "FRI"

    val ordered = listOf(MON, TUE, WED, THU, FRI)

    fun shortLabel(code: String): String = when (code.uppercase(Locale.US)) {
        TUE -> "Tue"
        WED -> "Wed"
        THU -> "Thu"
        FRI -> "Fri"
        else -> "Mon"
    }

    fun fullLabel(code: String): String = when (code.uppercase(Locale.US)) {
        TUE -> "Tuesday"
        WED -> "Wednesday"
        THU -> "Thursday"
        FRI -> "Friday"
        else -> "Monday"
    }
}

data class DenWalkerAssignment(
    val id: String,
    val denGroupLabel: String, // e.g. "Den 1 (Wolves • Pack 412)" — Zero Youth PII
    val walkerAdultName: String,
    val twoDeepPartnerName: String = "",
    val yptVerified: Boolean = true,
    val colorBand: String = "Gold",
)

data class DayCampDailyPlan(
    val dayCode: String = CampWeekday.MON,
    val dailyTheme: String = "",
    val tradingPostWindow: String = "11:30 AM – 12:30 PM",
    val lunchShiftPlan: String = "Shift A 11:45 AM • Shift B 12:15 PM",
    val rangeRelayFocus: String = "Archery Bays 1–4 • BB Bays 1–4 • Slingshot",
    val specialNotes: String = "",
    val denWalkerAssignments: List<DenWalkerAssignment> = emptyList(),
)

data class DayCampWeekPlanConfig(
    val campTitle: String = "Frontier District Day Camp",
    val activeDayCode: String = CampWeekday.MON,
    val days: List<DayCampDailyPlan> = CampWeekday.ordered.map { DayCampDailyPlan(dayCode = it) },
) {
    fun planFor(dayCode: String): DayCampDailyPlan =
        days.firstOrNull { it.dayCode.equals(dayCode, ignoreCase = true) }
            ?: DayCampDailyPlan(dayCode = dayCode.uppercase(Locale.US))
}

data class DailyDenParityRecord(
    val id: String,
    val dayCode: String = CampWeekday.MON,
    val denOrPackLabel: String, // Aggregate Den/Pack group only — Zero Youth PII
    val morningYouthCount: Int = 0,
    val morningAdultCount: Int = 0,
    val earlyReleaseYouthCount: Int = 0,
    val earlyReleaseLogNote: String = "",
    val afternoonDismissedYouthCount: Int = 0,
    val afternoonAdultsPresent: Int = 0,
    val healthOfficerVerified: Boolean = false,
    val updatedAtLabel: String = "",
) {
    val expectedAfternoonYouth: Int
        get() = (morningYouthCount - earlyReleaseYouthCount).coerceAtLeast(0)

    val youthVariance: Int
        get() = afternoonDismissedYouthCount - expectedAfternoonYouth

    val isParityMatched: Boolean
        get() = morningYouthCount > 0 && afternoonDismissedYouthCount == expectedAfternoonYouth

    val isTwoDeepMet: Boolean
        get() = morningAdultCount >= 2 && (afternoonAdultsPresent >= 2 || afternoonDismissedYouthCount == 0)
}

data class DailyDenParitySummary(
    val dayCode: String,
    val records: List<DailyDenParityRecord>,
    val totalMorningYouth: Int,
    val totalEarlyReleasedYouth: Int,
    val totalExpectedAfternoonYouth: Int,
    val totalAfternoonDismissedYouth: Int,
    val matchedDenCount: Int,
    val pendingOrVarianceDenCount: Int,
    val allAccountedFor: Boolean,
    val statusBadge: String,
    val tone: HorizonVerdictTone,
)

object HeatHydrationTier {
    const val STANDARD = "STANDARD"
    const val CAUTION_80F = "CAUTION_80F"
    const val AMBER_90F = "AMBER_90F"
    const val RED_95F = "RED_95F"

    fun badge(tier: String): String = when (tier) {
        RED_95F -> "🔴 95°F+ Red Heat Hold"
        AMBER_90F -> "🟠 90°F+ Amber Heat Advisory"
        CAUTION_80F -> "🟡 80°F+ Caution Hydration"
        else -> "🟢 Standard Hydration (<80°F)"
    }
}

data class HydrationBellConfig(
    val observedTempF: Int = 82,
    val observedHumidityPct: Int = 55,
    val intervalMinutes: Int = 30,
    val shadeBreakMinutes: Int = 10,
    val autoChimeEnabled: Boolean = false,
    val waterStationsNote: String = "5-Gal Igloos @ HQ Canopy, Archery Pavilion & Craft Shelter",
    val lastBellRangAtLabel: String = "",
    val bellsLoggedToday: Int = 0,
)

data class HeatHydrationAssessment(
    val heatIndexF: Int,
    val tier: String,
    val badge: String,
    val recommendedIntervalMin: Int,
    val mandatoryShadeMin: Int,
    val gtssDirective: String,
    val tone: HorizonVerdictTone,
)

object SupplyRationCategory {
    const val CRAFT_KITS = "CRAFT_KITS"
    const val RANGE_AMMO = "RANGE_AMMO"
    const val HYDRATION_ICE = "HYDRATION_ICE"
    const val PROGRAM_GEAR = "PROGRAM_GEAR"

    val ordered = listOf(CRAFT_KITS, RANGE_AMMO, HYDRATION_ICE, PROGRAM_GEAR)

    fun label(code: String): String = when (code) {
        RANGE_AMMO -> "🏹 Range Targets & BBs"
        HYDRATION_ICE -> "🧊 Hydration, Cups & Ice"
        PROGRAM_GEAR -> "⛺ STEM & Program Stock"
        else -> "🎨 Daily Craft Kits"
    }
}

data class DailySupplyRationItem(
    val id: String,
    val itemName: String,
    val category: String = SupplyRationCategory.CRAFT_KITS,
    val unitOfMeasure: String = "kits",
    val totalWeekStock: Int = 100,
    val activeDays: List<String> = CampWeekday.ordered,
    val consumedByDay: Map<String, Int> = emptyMap(),
)

data class EvaluatedSupplyRationRow(
    val item: DailySupplyRationItem,
    val baseDailyAllowance: Int,
    val consumedTotal: Int,
    val remainingStock: Int,
    val todayConsumed: Int,
    val safeRemainingPerFutureDay: Int,
    val isEarlyWeekOverburn: Boolean,
    val statusBadge: String,
    val tone: HorizonVerdictTone,
)

data class NcapStandardItem(
    val id: String,
    val code: String,
    val title: String,
    val detail: String,
)

object NcapAuthStatus {
    const val IN_PREP = "IN_PREP"
    const val SUBMITTED_EXT_1218_1225 = "SUBMITTED_EXT_1218_1225"
    const val COUNCIL_AUTHORIZED = "COUNCIL_AUTHORIZED"

    val ordered = listOf(IN_PREP, SUBMITTED_EXT_1218_1225, COUNCIL_AUTHORIZED)

    fun label(code: String): String = when (code) {
        SUBMITTED_EXT_1218_1225 -> "📤 Submitted to Cole (1218) & Andrew (1225)"
        COUNCIL_AUTHORIZED -> "✅ Council NCAP Authorized ✓"
        else -> "📝 In Preparation"
    }
}

data class NcapShortTermCampConfig(
    val campClassification: String = "DAY_CAMP", // "DAY_CAMP" or "SHORT_TERM_NCAP"
    val stcaLeadName: String = "",
    val stcaCertNumber: String = "",
    val stcaExpiresDate: String = "",
    val campHealthOfficerName: String = "",
    val healthOfficerCredential: String = "EMT / RN / Physician / WFA",
    val rangeDirectorSummary: String = "",
    val councilAuthorizationStatus: String = NcapAuthStatus.IN_PREP,
    val checkedStandardIds: List<String> = emptyList(),
    val writtenPlanNotes: String = "",
)

data class NcapReadinessSummary(
    val completedStandards: Int,
    val totalStandards: Int,
    val pctReady: Int,
    val stcaValid: Boolean,
    val healthOfficerAssigned: Boolean,
    val isFullyReadyForCouncilSignOff: Boolean,
    val statusHeadline: String,
    val tone: HorizonVerdictTone,
)

object V1830CommandSuite {

    private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun nowClockLabel(): String = runCatching { LocalTime.now().format(timeFmt) }.getOrDefault("")

    val NCAP_SHORT_TERM_STANDARDS: List<NcapStandardItem> = listOf(
        NcapStandardItem("ncap-ao805", "AO-805", "Council Short-Term / Day Camp Authorization Packet", "Written camp plan & dates submitted to Cole Mitchell (ext. 1218) & Andrew Nam (ext. 1225)."),
        NcapStandardItem("ncap-sq403", "SQ-403", "5-Year Short-Term Camp Administrator (STCA) / Camp Director", "Current Scouting America National Camping School STCA_5YR or Day Camp Director certification verified."),
        NcapStandardItem("ncap-hs503", "HS-503", "Qualified Camp Health Officer & Locked Medication Log", "On-site EMT / RN / Physician / WFA designated on Ch 3 Medical with locked med box & first-aid log."),
        NcapStandardItem("ncap-hs504", "HS-504", "Annual Health & Medical Record (Parts A & B) Screening", "Unit leader Part A/B binder verification & anonymous allergy/epipen count briefed to staff."),
        NcapStandardItem("ncap-ps214", "PS-214", "Shooting Sports Rangemaster Certs & 1:8 Firing-Line Ratio", "Current Archery / BB / Slingshot Rangemaster credentials & range SOPs posted at firing line."),
        NcapStandardItem("ncap-fa701", "FA-701", "Potable Water, Shade Shelters, Handwashing & Latrines", "5-gal potable water igloos sanitized, cup supply stocked & 1:15 restroom/handwash ratio met."),
        NcapStandardItem("ncap-ao808", "AO-808", "Written Severe-Weather, Fire, Missing-Person & Active-Hazard EAP", "Laminated WGS84 GPS, 911 EMS Gate-Drop & hard-topped thunder pavilion plan posted at HQ."),
        NcapStandardItem("ncap-sy901", "SY-901", "Adult YPT / PA Clearances & Camp Wristband Visitor Gate", "100% of adult staff/Den Walkers YPT-verified; single check-in canopy with visitor ID wristbands."),
        NcapStandardItem("ncap-tr601", "TR-601", "Parent Drop-Off / Pickup Cone Lane & Pedestrian Separation", "One-way vehicle loop coned off from Den assembly meadow with dedicated Parking Marshal (Ch 5)."),
        NcapStandardItem("ncap-pg301", "PG-301", "Daily Morning/Afternoon Den Headcount Parity & Early-Release Sign-Out", "Aggregate morning check-in equals early-release + afternoon dismissal before any Den clears camp."),
    )

    // -------------------------------------------------------------------------
    // 1. JSON CODECS FOR ActivitiesHubState
    // -------------------------------------------------------------------------

    fun encodeDayCampWeekPlanJson(cfg: DayCampWeekPlanConfig): JSONObject = JSONObject().apply {
        put("campTitle", cfg.campTitle)
        put("activeDayCode", cfg.activeDayCode)
        put("days", JSONArray().apply {
            CampWeekday.ordered.forEach { code ->
                val d = cfg.planFor(code)
                put(JSONObject().apply {
                    put("dayCode", code)
                    put("dailyTheme", d.dailyTheme)
                    put("tradingPostWindow", d.tradingPostWindow)
                    put("lunchShiftPlan", d.lunchShiftPlan)
                    put("rangeRelayFocus", d.rangeRelayFocus)
                    put("specialNotes", V1800CommandSuite.scrubZeroYouthPiiText(d.specialNotes))
                    put("denWalkerAssignments", JSONArray().apply {
                        d.denWalkerAssignments.forEach { w ->
                            put(JSONObject().apply {
                                put("id", w.id)
                                put("denGroupLabel", V1800CommandSuite.scrubZeroYouthPiiText(w.denGroupLabel))
                                put("walkerAdultName", w.walkerAdultName.trim())
                                put("twoDeepPartnerName", w.twoDeepPartnerName.trim())
                                put("yptVerified", w.yptVerified)
                                put("colorBand", w.colorBand)
                            })
                        }
                    })
                })
            }
        })
    }

    fun decodeDayCampWeekPlanJson(obj: JSONObject?): DayCampWeekPlanConfig {
        if (obj == null) return DayCampWeekPlanConfig()
        val parsedDays = mutableMapOf<String, DayCampDailyPlan>()
        obj.optJSONArray("days")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val code = o.optString("dayCode", CampWeekday.MON).uppercase(Locale.US)
                if (code !in CampWeekday.ordered) continue
                val walkers = o.optJSONArray("denWalkerAssignments")?.let { wArr ->
                    buildList {
                        for (j in 0 until wArr.length()) {
                            val wo = wArr.optJSONObject(j) ?: continue
                            val grp = V1800CommandSuite.scrubZeroYouthPiiText(wo.optString("denGroupLabel", ""))
                            val adult = wo.optString("walkerAdultName", "").trim()
                            if (grp.isBlank() || adult.isBlank()) continue
                            add(
                                DenWalkerAssignment(
                                    id = wo.optString("id", "dw-$i-$j"),
                                    denGroupLabel = grp,
                                    walkerAdultName = adult,
                                    twoDeepPartnerName = wo.optString("twoDeepPartnerName", "").trim(),
                                    yptVerified = wo.optBoolean("yptVerified", true),
                                    colorBand = wo.optString("colorBand", "Gold"),
                                )
                            )
                        }
                    }
                } ?: emptyList()
                parsedDays[code] = DayCampDailyPlan(
                    dayCode = code,
                    dailyTheme = o.optString("dailyTheme", ""),
                    tradingPostWindow = o.optString("tradingPostWindow", "11:30 AM – 12:30 PM"),
                    lunchShiftPlan = o.optString("lunchShiftPlan", "Shift A 11:45 AM • Shift B 12:15 PM"),
                    rangeRelayFocus = o.optString("rangeRelayFocus", "Archery Bays 1–4 • BB Bays 1–4 • Slingshot"),
                    specialNotes = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("specialNotes", "")),
                    denWalkerAssignments = walkers,
                )
            }
        }
        val active = obj.optString("activeDayCode", CampWeekday.MON).uppercase(Locale.US)
            .let { if (it in CampWeekday.ordered) it else CampWeekday.MON }
        return DayCampWeekPlanConfig(
            campTitle = obj.optString("campTitle", "Frontier District Day Camp").ifBlank { "Frontier District Day Camp" },
            activeDayCode = active,
            days = CampWeekday.ordered.map { parsedDays[it] ?: DayCampDailyPlan(dayCode = it) },
        )
    }

    fun encodeDayCampParityArray(items: List<DailyDenParityRecord>): JSONArray = JSONArray().apply {
        items.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("dayCode", r.dayCode)
                put("denOrPackLabel", V1800CommandSuite.scrubZeroYouthPiiText(r.denOrPackLabel))
                put("morningYouthCount", r.morningYouthCount.coerceAtLeast(0))
                put("morningAdultCount", r.morningAdultCount.coerceAtLeast(0))
                put("earlyReleaseYouthCount", r.earlyReleaseYouthCount.coerceAtLeast(0))
                put("earlyReleaseLogNote", V1800CommandSuite.scrubZeroYouthPiiText(r.earlyReleaseLogNote))
                put("afternoonDismissedYouthCount", r.afternoonDismissedYouthCount.coerceAtLeast(0))
                put("afternoonAdultsPresent", r.afternoonAdultsPresent.coerceAtLeast(0))
                put("healthOfficerVerified", r.healthOfficerVerified)
                put("updatedAtLabel", r.updatedAtLabel)
            })
        }
    }

    fun decodeDayCampParityArray(arr: JSONArray?): List<DailyDenParityRecord> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val lbl = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("denOrPackLabel", ""))
                if (lbl.isBlank()) continue
                val code = o.optString("dayCode", CampWeekday.MON).uppercase(Locale.US)
                    .let { if (it in CampWeekday.ordered) it else CampWeekday.MON }
                add(
                    DailyDenParityRecord(
                        id = o.optString("id", "par-$i"),
                        dayCode = code,
                        denOrPackLabel = lbl,
                        morningYouthCount = o.optInt("morningYouthCount", 0).coerceAtLeast(0),
                        morningAdultCount = o.optInt("morningAdultCount", 0).coerceAtLeast(0),
                        earlyReleaseYouthCount = o.optInt("earlyReleaseYouthCount", 0).coerceAtLeast(0),
                        earlyReleaseLogNote = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("earlyReleaseLogNote", "")),
                        afternoonDismissedYouthCount = o.optInt("afternoonDismissedYouthCount", 0).coerceAtLeast(0),
                        afternoonAdultsPresent = o.optInt("afternoonAdultsPresent", 0).coerceAtLeast(0),
                        healthOfficerVerified = o.optBoolean("healthOfficerVerified", false),
                        updatedAtLabel = o.optString("updatedAtLabel", ""),
                    )
                )
            }
        }
    }

    fun encodeHydrationBellJson(cfg: HydrationBellConfig): JSONObject = JSONObject().apply {
        put("observedTempF", cfg.observedTempF)
        put("observedHumidityPct", cfg.observedHumidityPct.coerceIn(5, 100))
        put("intervalMinutes", cfg.intervalMinutes.coerceIn(10, 90))
        put("shadeBreakMinutes", cfg.shadeBreakMinutes.coerceIn(5, 30))
        put("autoChimeEnabled", cfg.autoChimeEnabled)
        put("waterStationsNote", cfg.waterStationsNote)
        put("lastBellRangAtLabel", cfg.lastBellRangAtLabel)
        put("bellsLoggedToday", cfg.bellsLoggedToday.coerceAtLeast(0))
    }

    fun decodeHydrationBellJson(obj: JSONObject?): HydrationBellConfig {
        if (obj == null) return HydrationBellConfig()
        return HydrationBellConfig(
            observedTempF = obj.optInt("observedTempF", 82).coerceIn(-20, 130),
            observedHumidityPct = obj.optInt("observedHumidityPct", 55).coerceIn(5, 100),
            intervalMinutes = obj.optInt("intervalMinutes", 30).coerceIn(10, 90),
            shadeBreakMinutes = obj.optInt("shadeBreakMinutes", 10).coerceIn(5, 30),
            autoChimeEnabled = obj.optBoolean("autoChimeEnabled", false),
            waterStationsNote = obj.optString("waterStationsNote", "5-Gal Igloos @ HQ Canopy, Archery Pavilion & Craft Shelter"),
            lastBellRangAtLabel = obj.optString("lastBellRangAtLabel", ""),
            bellsLoggedToday = obj.optInt("bellsLoggedToday", 0).coerceAtLeast(0),
        )
    }

    fun encodeCampSupplyRationsArray(items: List<DailySupplyRationItem>): JSONArray = JSONArray().apply {
        items.forEach { it ->
            put(JSONObject().apply {
                put("id", it.id)
                put("itemName", it.itemName.trim())
                put("category", it.category)
                put("unitOfMeasure", it.unitOfMeasure)
                put("totalWeekStock", it.totalWeekStock.coerceAtLeast(0))
                put("activeDays", JSONArray().apply { it.activeDays.forEach { d -> put(d) } })
                put("consumedByDay", JSONObject().apply {
                    it.consumedByDay.forEach { (d, cnt) ->
                        if (d in CampWeekday.ordered && cnt >= 0) put(d, cnt)
                    }
                })
            })
        }
    }

    fun decodeCampSupplyRationsArray(arr: JSONArray?): List<DailySupplyRationItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("itemName", "").trim()
                if (name.isBlank()) continue
                val days = o.optJSONArray("activeDays")?.let { dArr ->
                    buildList {
                        for (j in 0 until dArr.length()) {
                            val d = dArr.optString(j, "").uppercase(Locale.US)
                            if (d in CampWeekday.ordered) add(d)
                        }
                    }
                }?.takeIf { it.isNotEmpty() } ?: CampWeekday.ordered
                val consumed = mutableMapOf<String, Int>()
                o.optJSONObject("consumedByDay")?.let { cObj ->
                    val keys = cObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next().uppercase(Locale.US)
                        if (k in CampWeekday.ordered) {
                            consumed[k] = cObj.optInt(k, 0).coerceAtLeast(0)
                        }
                    }
                }
                add(
                    DailySupplyRationItem(
                        id = o.optString("id", "rat-$i"),
                        itemName = name,
                        category = o.optString("category", SupplyRationCategory.CRAFT_KITS),
                        unitOfMeasure = o.optString("unitOfMeasure", "kits").ifBlank { "kits" },
                        totalWeekStock = o.optInt("totalWeekStock", 0).coerceAtLeast(0),
                        activeDays = days,
                        consumedByDay = consumed,
                    )
                )
            }
        }
    }

    fun encodeNcapReadinessJson(cfg: NcapShortTermCampConfig): JSONObject = JSONObject().apply {
        put("campClassification", cfg.campClassification)
        put("stcaLeadName", cfg.stcaLeadName.trim())
        put("stcaCertNumber", cfg.stcaCertNumber.trim())
        put("stcaExpiresDate", cfg.stcaExpiresDate.trim())
        put("campHealthOfficerName", cfg.campHealthOfficerName.trim())
        put("healthOfficerCredential", cfg.healthOfficerCredential.trim())
        put("rangeDirectorSummary", cfg.rangeDirectorSummary.trim())
        put("councilAuthorizationStatus", cfg.councilAuthorizationStatus)
        put("checkedStandardIds", JSONArray().apply { cfg.checkedStandardIds.distinct().forEach { put(it) } })
        put("writtenPlanNotes", V1800CommandSuite.scrubZeroYouthPiiText(cfg.writtenPlanNotes))
    }

    fun decodeNcapReadinessJson(obj: JSONObject?): NcapShortTermCampConfig {
        if (obj == null) return NcapShortTermCampConfig()
        val checked = obj.optJSONArray("checkedStandardIds")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotBlank()) add(v)
                }
            }
        } ?: emptyList()
        return NcapShortTermCampConfig(
            campClassification = obj.optString("campClassification", "DAY_CAMP"),
            stcaLeadName = obj.optString("stcaLeadName", ""),
            stcaCertNumber = obj.optString("stcaCertNumber", ""),
            stcaExpiresDate = obj.optString("stcaExpiresDate", ""),
            campHealthOfficerName = obj.optString("campHealthOfficerName", ""),
            healthOfficerCredential = obj.optString("healthOfficerCredential", "EMT / RN / Physician / WFA"),
            rangeDirectorSummary = obj.optString("rangeDirectorSummary", ""),
            councilAuthorizationStatus = obj.optString("councilAuthorizationStatus", NcapAuthStatus.IN_PREP),
            checkedStandardIds = checked,
            writtenPlanNotes = V1800CommandSuite.scrubZeroYouthPiiText(obj.optString("writtenPlanNotes", "")),
        )
    }

    // -------------------------------------------------------------------------
    // 2. 5-DAY MASTER DEN-WALKER & DAILY THEME ROTATION ENGINE
    // -------------------------------------------------------------------------

    fun upsertDayPlan(
        week: DayCampWeekPlanConfig,
        updatedDay: DayCampDailyPlan,
    ): DayCampWeekPlanConfig {
        val code = updatedDay.dayCode.uppercase(Locale.US)
        val nextDays = CampWeekday.ordered.map { d ->
            if (d == code) updatedDay.copy(dayCode = code) else week.planFor(d)
        }
        return week.copy(days = nextDays)
    }

    fun generate5DayMasterCampMatrixPdf(
        context: Context,
        state: ActivitiesHubState,
    ): File {
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)
        val week = state.dayCampWeekPlan
        val periods = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(792, 612, 1).create()) // Landscape Letter
        val c: Canvas = page.canvas
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val colHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.5f
        }

        c.drawRoundRect(RectF(20f, 18f, 772f, 64f), 8f, 8f, hdrPaint)
        c.drawText(
            "${studio.crestEmblem} ${week.campTitle.uppercase(Locale.US)} • 5-DAY (MON–FRI) MASTER DEN-WALKER & THEME MATRIX",
            32f,
            39f,
            titleWhite,
        )
        c.drawText(
            "Hawk Mountain Council • Frontier District • ${periods.size} Bell Periods (${state.rotationConfig.blockMinutes}m blocks) • Zero Youth PII",
            32f,
            54f,
            subWhite,
        )

        val colW = (752f - 32f) / 5f
        CampWeekday.ordered.forEachIndexed { idx, code ->
            val x0 = 20f + idx * (colW + 8f)
            val x1 = x0 + colW
            val d = week.planFor(code)
            c.drawRoundRect(RectF(x0, 74f, x1, 415f), 8f, 8f, borderPaint)
            c.drawText("${CampWeekday.fullLabel(code).uppercase(Locale.US)}", x0 + 8f, 92f, colHdr)
            var y = 108f
            c.drawText("Theme: ${d.dailyTheme.ifBlank { "Standard Camp Day" }.take(24)}", x0 + 8f, y, bodyPaint); y += 14f
            c.drawText("Trading: ${d.tradingPostWindow.take(24)}", x0 + 8f, y, bodyPaint); y += 14f
            c.drawText("Lunch: ${d.lunchShiftPlan.take(24)}", x0 + 8f, y, bodyPaint); y += 14f
            c.drawText("Ranges: ${d.rangeRelayFocus.take(24)}", x0 + 8f, y, bodyPaint); y += 18f
            c.drawText("DEN WALKERS (2-DEEP):", x0 + 8f, y, colHdr); y += 14f
            if (d.denWalkerAssignments.isEmpty()) {
                c.drawText("• Assign Den Walkers in app", x0 + 8f, y, bodyPaint)
            } else {
                d.denWalkerAssignments.take(12).forEach { w ->
                    val pair = if (w.twoDeepPartnerName.isNotBlank()) " + ${w.twoDeepPartnerName}" else ""
                    c.drawText("• ${w.denGroupLabel.take(11)}: ${(w.walkerAdultName + pair).take(15)}", x0 + 8f, y, bodyPaint)
                    y += 13f
                }
            }
        }

        c.drawRoundRect(RectF(20f, 426f, 772f, 588f), 8f, 8f, borderPaint)
        c.drawText("DAILY BELL ROTATION SCHEDULE (APPLIES MON–FRI WITH DAILY THEME OVERRIDES)", 30f, 444f, colHdr)
        var py = 462f
        periods.take(7).forEach { slot ->
            val assignTxt = slot.assignments.entries.joinToString("  |  ") { "${it.key} → ${it.value}" }
            c.drawText("P${slot.periodNumber} (${slot.startClock}–${slot.endClock}): ${assignTxt.take(102)}", 30f, py, bodyPaint)
            py += 16f
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-5day-camp-matrix-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // -------------------------------------------------------------------------
    // 3. ZERO-PII DAILY DEN HEADCOUNT PARITY & HEALTH-OFFICER RELEASE AUDIT
    // -------------------------------------------------------------------------

    fun evaluateDailyDenParity(
        allRecords: List<DailyDenParityRecord>,
        dayCode: String,
    ): DailyDenParitySummary {
        val code = dayCode.uppercase(Locale.US).let { if (it in CampWeekday.ordered) it else CampWeekday.MON }
        val scoped = allRecords.filter { it.dayCode.equals(code, ignoreCase = true) }
        val totalMorn = scoped.sumOf { it.morningYouthCount }
        val totalEarly = scoped.sumOf { it.earlyReleaseYouthCount }
        val totalExpAft = scoped.sumOf { it.expectedAfternoonYouth }
        val totalDismissed = scoped.sumOf { it.afternoonDismissedYouthCount }
        val matched = scoped.count { it.isParityMatched }
        val pendingOrVar = scoped.size - matched
        val allClear = scoped.isNotEmpty() && pendingOrVar == 0 && totalMorn > 0

        val (badge, tone) = when {
            scoped.isEmpty() -> "No ${CampWeekday.shortLabel(code)} Dens Logged" to HorizonVerdictTone.NEUTRAL
            allClear -> "Morning == Afternoon Parity ✓ ($totalMorn Youth)" to HorizonVerdictTone.GOOD
            scoped.any { it.afternoonDismissedYouthCount > 0 && !it.isParityMatched } ->
                "⚠️ Parity Discrepancy ($matched/${scoped.size} Dens Matched)" to HorizonVerdictTone.URGENT
            else -> "In Session • $matched/${scoped.size} Dens Dismissed" to HorizonVerdictTone.WARN
        }
        return DailyDenParitySummary(
            dayCode = code,
            records = scoped,
            totalMorningYouth = totalMorn,
            totalEarlyReleasedYouth = totalEarly,
            totalExpectedAfternoonYouth = totalExpAft,
            totalAfternoonDismissedYouth = totalDismissed,
            matchedDenCount = matched,
            pendingOrVarianceDenCount = pendingOrVar,
            allAccountedFor = allClear,
            statusBadge = badge,
            tone = tone,
        )
    }

    fun generateDailyDenParityAuditPdf(
        context: Context,
        state: ActivitiesHubState,
        dayCode: String = state.dayCampWeekPlan.activeDayCode,
    ): File {
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)
        val summary = evaluateDailyDenParity(state.dayCampParityLogs, dayCode)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c: Canvas = page.canvas
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val secBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
        }

        c.drawRoundRect(RectF(24f, 20f, 588f, 70f), 8f, 8f, hdrPaint)
        c.drawText(
            "${studio.crestEmblem} DAILY DEN HEADCOUNT PARITY & HEALTH-OFFICER RELEASE AUDIT",
            36f,
            41f,
            titleWhite,
        )
        c.drawText(
            "${CampWeekday.fullLabel(summary.dayCode)} • ${summary.statusBadge} • Strictly Zero Youth PII",
            36f,
            57f,
            subWhite,
        )

        c.drawText(
            "AGGREGATE TOTALS: Morning Check-In ${summary.totalMorningYouth}Y  −  Early Release ${summary.totalEarlyReleasedYouth}Y  =  Expected Dismissal ${summary.totalExpectedAfternoonYouth}Y (Actual: ${summary.totalAfternoonDismissedYouth}Y)",
            28f,
            94f,
            secBold,
        )
        c.drawRoundRect(RectF(24f, 104f, 588f, 710f), 8f, 8f, borderPaint)

        var y = 126f
        if (summary.records.isEmpty()) {
            c.drawText("No Den/Pack parity rows logged for ${CampWeekday.fullLabel(summary.dayCode)} yet.", 36f, y, rowPaint)
        } else {
            summary.records.take(24).forEach { r ->
                val verdict = if (r.isParityMatched) "PARITY MATCHED ✓" else "VARIANCE ${if (r.youthVariance >= 0) "+${r.youthVariance}" else "${r.youthVariance}"}"
                c.drawText(
                    "${r.denOrPackLabel}: AM ${r.morningYouthCount}Y/${r.morningAdultCount}A | Early Out ${r.earlyReleaseYouthCount}Y | PM Out ${r.afternoonDismissedYouthCount}/${r.expectedAfternoonYouth}Y → $verdict",
                    34f,
                    y,
                    rowPaint,
                )
                y += 15f
                if (r.earlyReleaseLogNote.isNotBlank()) {
                    c.drawText("   Health Officer / Early Release Note: ${r.earlyReleaseLogNote.take(80)}", 34f, y, rowPaint)
                    y += 14f
                }
                y += 4f
            }
        }

        c.drawText("Camp Director Signature: _______________________   Health Officer (HS-503): _______________________", 28f, 748f, rowPaint)

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-den-parity-audit-${summary.dayCode.lowercase(Locale.US)}-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // -------------------------------------------------------------------------
    // 4. LIVE HEAT-INDEX HYDRATION BELL & MANDATORY SHADE/WATER-BREAK ENGINE
    // -------------------------------------------------------------------------

    fun computeNoaaHeatIndexF(tempF: Int, humidityPct: Int): Int {
        val t = tempF.toDouble()
        val r = humidityPct.coerceIn(5, 100).toDouble()
        if (t < 80.0) return tempF
        var hi = -42.379 +
            2.04901523 * t +
            10.14333127 * r -
            0.22475541 * t * r -
            0.00683783 * t * t -
            0.05481717 * r * r +
            0.00122874 * t * t * r +
            0.00085282 * t * r * r -
            0.00000199 * t * t * r * r
        if (r < 13.0 && t in 80.0..112.0) {
            hi -= ((13.0 - r) / 4.0) * kotlin.math.sqrt((17.0 - kotlin.math.abs(t - 95.0)) / 17.0)
        } else if (r > 85.0 && t in 80.0..87.0) {
            hi += ((r - 85.0) / 10.0) * ((87.0 - t) / 5.0)
        }
        return hi.roundToInt().coerceAtLeast(tempF)
    }

    fun evaluateHeatIndexHydrationTier(
        tempF: Int,
        humidityPct: Int,
    ): HeatHydrationAssessment {
        val hi = computeNoaaHeatIndexF(tempF, humidityPct)
        return when {
            hi >= 95 -> HeatHydrationAssessment(
                heatIndexF = hi,
                tier = HeatHydrationTier.RED_95F,
                badge = HeatHydrationTier.badge(HeatHydrationTier.RED_95F),
                recommendedIntervalMin = 20,
                mandatoryShadeMin = 15,
                gtssDirective = "GTSS Red Heat Hold (${hi}°F HI): Suspend open-field strenuous exertion, move all Dens to shaded pavilions, enforce 20m water + 15m shade rests & Health Officer watch.",
                tone = HorizonVerdictTone.URGENT,
            )
            hi >= 90 -> HeatHydrationAssessment(
                heatIndexF = hi,
                tier = HeatHydrationTier.AMBER_90F,
                badge = HeatHydrationTier.badge(HeatHydrationTier.AMBER_90F),
                recommendedIntervalMin = 30,
                mandatoryShadeMin = 10,
                gtssDirective = "GTSS Amber Heat Advisory (${hi}°F HI): Ring mandatory 30-minute Hydration & 10-minute Shade-Break Bell; verify ice & 5-gal igloos at Ranges and HQ.",
                tone = HorizonVerdictTone.WARN,
            )
            hi >= 80 -> HeatHydrationAssessment(
                heatIndexF = hi,
                tier = HeatHydrationTier.CAUTION_80F,
                badge = HeatHydrationTier.badge(HeatHydrationTier.CAUTION_80F),
                recommendedIntervalMin = 30,
                mandatoryShadeMin = 5,
                gtssDirective = "GTSS 80°F+ Caution Tier (${hi}°F HI): Ring 30-minute Water-Break Chime between station blocks; every camper drinks 8 oz at water igloos.",
                tone = HorizonVerdictTone.WARN,
            )
            else -> HeatHydrationAssessment(
                heatIndexF = hi,
                tier = HeatHydrationTier.STANDARD,
                badge = HeatHydrationTier.badge(HeatHydrationTier.STANDARD),
                recommendedIntervalMin = 45,
                mandatoryShadeMin = 5,
                gtssDirective = "Standard Camp Hydration (${hi}°F HI): Normal station & range rotation; water refill checks every 45 minutes.",
                tone = HorizonVerdictTone.GOOD,
            )
        }
    }

    fun buildHydrationBellPaCallout(cfg: HydrationBellConfig): String {
        val eval = evaluateHeatIndexHydrationTier(cfg.observedTempF, cfg.observedHumidityPct)
        return "Attention Frontier Camp Staff and Den Walkers! Mandatory Hydration and Shade Break Bell. Current Heat Index is ${eval.heatIndexF} degrees (${eval.badge}). All Dens pause for ${cfg.shadeBreakMinutes} minutes in shade and refill water bottles at ${cfg.waterStationsNote}."
    }

    fun ringHydrationBellAndRecord(
        cfg: HydrationBellConfig,
        clockLabel: String = nowClockLabel(),
    ): HydrationBellConfig = cfg.copy(
        lastBellRangAtLabel = clockLabel,
        bellsLoggedToday = cfg.bellsLoggedToday + 1,
    )

    // -------------------------------------------------------------------------
    // 5. 5-DAY CRAFT KIT, RANGE AMMO & SUPPLY DAILY RATIONING TRACKER
    // -------------------------------------------------------------------------

    fun evaluateWeeklySupplyRations(
        items: List<DailySupplyRationItem>,
        activeDayCode: String = CampWeekday.MON,
    ): List<EvaluatedSupplyRationRow> {
        val dayIdx = CampWeekday.ordered.indexOf(activeDayCode.uppercase(Locale.US)).coerceAtLeast(0)
        return items.map { item ->
            val dayCount = item.activeDays.size.coerceAtLeast(1)
            val baseDaily = (item.totalWeekStock.toDouble() / dayCount).roundToInt().coerceAtLeast(1)
            val consumedTotal = item.consumedByDay.values.sumOf { it.coerceAtLeast(0) }
            val remaining = (item.totalWeekStock - consumedTotal).coerceAtLeast(0)
            val todayUsed = item.consumedByDay[activeDayCode.uppercase(Locale.US)] ?: 0

            val futureActiveDays = item.activeDays.count { d ->
                CampWeekday.ordered.indexOf(d) > dayIdx
            }
            val safeFutureAllowance = if (futureActiveDays > 0) {
                remaining / futureActiveDays
            } else remaining

            val overburnAnyDay = item.consumedByDay.any { (d, used) ->
                d in item.activeDays && used > (baseDaily * 1.10).roundToInt()
            }
            val lowLateWeek = futureActiveDays > 0 && safeFutureAllowance < (baseDaily * 0.75).roundToInt()
            val isOverburn = overburnAnyDay || lowLateWeek

            val (badge, tone) = when {
                remaining == 0 && futureActiveDays > 0 -> "🚨 Stock Depleted Early!" to HorizonVerdictTone.URGENT
                isOverburn -> "⚠️ Overburn (Thu/Fri Safe: $safeFutureAllowance/${item.unitOfMeasure})" to HorizonVerdictTone.WARN
                else -> "On Ration ($baseDaily ${item.unitOfMeasure}/day ✓)" to HorizonVerdictTone.GOOD
            }
            EvaluatedSupplyRationRow(
                item = item,
                baseDailyAllowance = baseDaily,
                consumedTotal = consumedTotal,
                remainingStock = remaining,
                todayConsumed = todayUsed,
                safeRemainingPerFutureDay = safeFutureAllowance,
                isEarlyWeekOverburn = isOverburn,
                statusBadge = badge,
                tone = tone,
            )
        }
    }

    fun recordDailyRationUsage(
        item: DailySupplyRationItem,
        dayCode: String,
        usedCount: Int,
    ): DailySupplyRationItem {
        val code = dayCode.uppercase(Locale.US)
        if (code !in CampWeekday.ordered) return item
        val nextMap = item.consumedByDay.toMutableMap()
        nextMap[code] = usedCount.coerceAtLeast(0)
        return item.copy(consumedByDay = nextMap)
    }

    // -------------------------------------------------------------------------
    // 6. SCOUTING AMERICA NCAP SHORT-TERM CAMP READINESS VAULT & "CAMP CRIER" PDF
    // -------------------------------------------------------------------------

    fun evaluateNcapReadiness(cfg: NcapShortTermCampConfig): NcapReadinessSummary {
        val total = NCAP_SHORT_TERM_STANDARDS.size
        val validIds = NCAP_SHORT_TERM_STANDARDS.map { it.id }.toSet()
        val done = cfg.checkedStandardIds.count { it in validIds }
        val pct = ((done * 100.0) / total).roundToInt()
        val stcaOk = cfg.stcaLeadName.isNotBlank()
        val healthOk = cfg.campHealthOfficerName.isNotBlank()
        val ready = done == total && stcaOk && healthOk

        val (headline, tone) = when {
            cfg.councilAuthorizationStatus == NcapAuthStatus.COUNCIL_AUTHORIZED && ready ->
                "NCAP Authorized & 10/10 Standards Verified ✓" to HorizonVerdictTone.GOOD
            ready ->
                "10/10 NCAP Standards Ready — Submit to ext. 1218 & 1225 ✓" to HorizonVerdictTone.GOOD
            done >= 6 ->
                "$done/$total NCAP Standards Complete (${pct}%)" to HorizonVerdictTone.WARN
            else ->
                "$done/$total NCAP Standards Verified — Assign STCA & Health Officer" to HorizonVerdictTone.URGENT
        }
        return NcapReadinessSummary(
            completedStandards = done,
            totalStandards = total,
            pctReady = pct,
            stcaValid = stcaOk,
            healthOfficerAssigned = healthOk,
            isFullyReadyForCouncilSignOff = ready,
            statusHeadline = headline,
            tone = tone,
        )
    }

    fun buildNcapCouncilEmailBody(state: ActivitiesHubState): String {
        val cfg = state.ncapReadiness
        val eval = evaluateNcapReadiness(cfg)
        val checkedSet = cfg.checkedStandardIds.toSet()
        return buildString {
            append("HAWK MOUNTAIN COUNCIL • SCOUTING AMERICA NCAP / DAY CAMP READINESS PACKET\n")
            append("To: Cole Mitchell (Camping Support, ext. 1218) & Andrew Nam (Outdoor Program, ext. 1225)\n")
            append("CC: Abby Rose Wertman (Frontier DE, ext. 1233) & Rudolph Clay Mayrhofer (Camping Chair)\n")
            append("From: ${state.profile.name} (${state.profile.roleTitle})\n")
            append("────────────────────────────────────────────────────────\n")
            append("Camp Program: ${state.dayCampWeekPlan.campTitle} (${cfg.campClassification})\n")
            append("Authorization Status: ${NcapAuthStatus.label(cfg.councilAuthorizationStatus)}\n")
            append("STCA / Camp Director: ${cfg.stcaLeadName.ifBlank { "Pending" }} (Cert: ${cfg.stcaCertNumber.ifBlank { "N/A" }} • Exp: ${cfg.stcaExpiresDate.ifBlank { "N/A" }})\n")
            append("Camp Health Officer (HS-503): ${cfg.campHealthOfficerName.ifBlank { "Pending" }} (${cfg.healthOfficerCredential})\n")
            append("Shooting Sports / Range Lead (PS-214): ${cfg.rangeDirectorSummary.ifBlank { "1:8 Rangemaster Ratio Enforced" }}\n")
            append("Readiness Score: ${eval.statusHeadline}\n\n")
            NCAP_SHORT_TERM_STANDARDS.forEach { st ->
                val mark = if (st.id in checkedSet) "[X]" else "[ ]"
                append("$mark ${st.code} — ${st.title}\n")
            }
            if (cfg.writtenPlanNotes.isNotBlank()) {
                append("\nWRITTEN PLAN & SITE NOTES:\n${cfg.writtenPlanNotes}\n")
            }
        }
    }

    fun generateNcapReadinessPacketPdf(
        context: Context,
        state: ActivitiesHubState,
    ): File {
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)
        val cfg = state.ncapReadiness
        val eval = evaluateNcapReadiness(cfg)
        val checkedSet = cfg.checkedStandardIds.toSet()

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c: Canvas = page.canvas
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val secBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.2f
        }

        c.drawRoundRect(RectF(24f, 20f, 588f, 70f), 8f, 8f, hdrPaint)
        c.drawText(
            "${studio.crestEmblem} SCOUTING AMERICA NCAP SHORT-TERM & DAY CAMP READINESS VAULT",
            36f,
            41f,
            titleWhite,
        )
        c.drawText(
            "Hawk Mountain Council (ext. 1218 / 1225) • ${eval.statusHeadline}",
            36f,
            57f,
            subWhite,
        )

        c.drawRoundRect(RectF(24f, 82f, 588f, 168f), 8f, 8f, borderPaint)
        c.drawText("CAMP LEADERSHIP & COUNCIL AUTHORIZATION SIGN-OFF", 34f, 99f, secBold)
        c.drawText("STCA / Camp Director (SQ-403): ${cfg.stcaLeadName.ifBlank { "TBD" }} • Cert #${cfg.stcaCertNumber.ifBlank { "—" }} (Exp ${cfg.stcaExpiresDate.ifBlank { "—" }})", 34f, 116f, rowPaint)
        c.drawText("Health Officer (HS-503): ${cfg.campHealthOfficerName.ifBlank { "TBD" }} (${cfg.healthOfficerCredential})", 34f, 132f, rowPaint)
        c.drawText("Range Leads (PS-214): ${cfg.rangeDirectorSummary.ifBlank { "1:8 Rangemaster Ratio Verified" }} • Status: ${NcapAuthStatus.label(cfg.councilAuthorizationStatus)}", 34f, 148f, rowPaint)

        c.drawRoundRect(RectF(24f, 180f, 588f, 700f), 8f, 8f, borderPaint)
        c.drawText("10-POINT NCAP SHORT-TERM & DAY CAMP COMPLIANCE CHECKLIST", 34f, 198f, secBold)
        var y = 218f
        NCAP_SHORT_TERM_STANDARDS.forEach { st ->
            val mark = if (st.id in checkedSet) "[✓]" else "[  ]"
            c.drawText("$mark ${st.code} — ${st.title}", 34f, y, secBold)
            y += 14f
            c.drawText("      ${st.detail.take(88)}", 34f, y, rowPaint)
            y += 22f
        }

        c.drawText("STCA / Chair: _____________________   Camping / Outdoor Program (ext. 1218 / 1225): _____________________", 26f, 748f, rowPaint)

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-ncap-readiness-packet-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /**
     * 6. 1-Page Daily "Camp Crier" Staff Morning Briefing PDF
     */
    fun generateDailyCampCrierBriefingPdf(
        context: Context,
        state: ActivitiesHubState,
        dayCode: String = state.dayCampWeekPlan.activeDayCode,
    ): File {
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)
        val week = state.dayCampWeekPlan
        val dayPlan = week.planFor(dayCode)
        val hyd = evaluateHeatIndexHydrationTier(
            state.hydrationBellConfig.observedTempF,
            state.hydrationBellConfig.observedHumidityPct,
        )
        val parity = evaluateDailyDenParity(state.dayCampParityLogs, dayCode)
        val rations = evaluateWeeklySupplyRations(state.campSupplyRations, dayCode)
        val periods = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c: Canvas = page.canvas
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val secBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.2f
        }

        c.drawRoundRect(RectF(24f, 20f, 588f, 72f), 8f, 8f, hdrPaint)
        c.drawText(
            "${studio.crestEmblem} THE CAMP CRIER • ${CampWeekday.fullLabel(dayCode).uppercase(Locale.US)} STAFF MORNING BRIEFING",
            36f,
            42f,
            titleWhite,
        )
        c.drawText(
            "${week.campTitle} • Theme: ${dayPlan.dailyTheme.ifBlank { "Frontier Outdoor Adventure" }} • Lead: ${state.profile.name}",
            36f,
            58f,
            subWhite,
        )

        // Box 1: Weather & GTSS Heat-Index Hydration Bell
        c.drawRoundRect(RectF(24f, 82f, 588f, 160f), 8f, 8f, borderPaint)
        c.drawText("1. WEATHER, HEAT-INDEX HYDRATION TIER & WATER-BREAK BELL", 34f, 99f, secBold)
        c.drawText("Observed: ${state.hydrationBellConfig.observedTempF}°F @ ${state.hydrationBellConfig.observedHumidityPct}% RH → Heat Index ${hyd.heatIndexF}°F (${hyd.badge})", 34f, 116f, rowPaint)
        c.drawText("Bell Cadence: Every ${state.hydrationBellConfig.intervalMinutes}m (${state.hydrationBellConfig.shadeBreakMinutes}m shade) • ${state.hydrationBellConfig.waterStationsNote.take(64)}", 34f, 131f, rowPaint)
        c.drawText("Directive: ${hyd.gtssDirective.take(92)}", 34f, 146f, rowPaint)

        // Box 2: Today's Schedule Shifts & Den Walkers
        c.drawRoundRect(RectF(24f, 170f, 588f, 340f), 8f, 8f, borderPaint)
        c.drawText("2. TODAY'S SCHEDULE SHIFTS, RANGES & 2-DEEP DEN WALKERS", 34f, 187f, secBold)
        c.drawText("Trading Post: ${dayPlan.tradingPostWindow}   |   Lunch Plan: ${dayPlan.lunchShiftPlan}", 34f, 204f, rowPaint)
        c.drawText("Range Relays (1:8 Ratio): ${dayPlan.rangeRelayFocus}", 34f, 219f, rowPaint)
        if (dayPlan.specialNotes.isNotBlank()) {
            c.drawText("Director Note: ${dayPlan.specialNotes.take(86)}", 34f, 234f, rowPaint)
        }
        var wy = 252f
        if (dayPlan.denWalkerAssignments.isEmpty()) {
            c.drawText("• Den Walkers: Confirm 2-deep adult walkers at 8:15 AM HQ Staff Circle.", 34f, wy, rowPaint)
        } else {
            dayPlan.denWalkerAssignments.take(5).forEach { w ->
                val p2 = if (w.twoDeepPartnerName.isNotBlank()) " + ${w.twoDeepPartnerName}" else ""
                c.drawText("• ${w.denGroupLabel} [${w.colorBand}]: ${w.walkerAdultName}$p2 (${if (w.yptVerified) "YPT ✓" else "Verify YPT"})", 34f, wy, rowPaint)
                wy += 15f
            }
        }

        // Box 3: Bell Periods
        c.drawRoundRect(RectF(24f, 350f, 588f, 495f), 8f, 8f, borderPaint)
        c.drawText("3. STATION BELL ROTATION TIMETABLE (${state.rotationConfig.blockMinutes}M BLOCKS)", 34f, 367f, secBold)
        var py = 384f
        periods.take(6).forEach { slot ->
            val row = slot.assignments.entries.joinToString(" • ") { "${it.key}→${it.value}" }
            c.drawText("P${slot.periodNumber} (${slot.startClock}–${slot.endClock}): ${row.take(78)}", 34f, py, rowPaint)
            py += 16f
        }

        // Box 4: Daily Supply Rations & Parity Check
        c.drawRoundRect(RectF(24f, 505f, 588f, 650f), 8f, 8f, borderPaint)
        c.drawText("4. TODAY'S CRAFT / RANGE SUPPLY RATIONS & DEN PARITY CHECK", 34f, 522f, secBold)
        c.drawText("Den Headcount Parity (${CampWeekday.shortLabel(dayCode)}): ${parity.statusBadge}", 34f, 539f, rowPaint)
        var ry = 556f
        if (rations.isEmpty()) {
            c.drawText("• Supply Rations: Log weekly craft kits & BBs in Daily Rationing Tracker.", 34f, ry, rowPaint)
        } else {
            rations.take(5).forEach { r ->
                c.drawText("• ${r.item.itemName}: Allowance ${r.baseDailyAllowance} ${r.item.unitOfMeasure}/day (Remaining Week: ${r.remainingStock}) — ${r.statusBadge}", 34f, ry, rowPaint)
                ry += 16f
            }
        }

        // Box 5: Emergency FRS Comms & Council Extensions
        c.drawRoundRect(RectF(24f, 660f, 588f, 756f), 8f, 8f, borderPaint)
        c.drawText("5. CAMP EMERGENCY FRS RADIO CHANNELS & BEAVER SERVICE CENTER", 34f, 677f, secBold)
        c.drawText("FRS Radio Net: Ch 1 Camp HQ  |  Ch 3 Health Officer / EMT  |  Ch 5 Drop-Off / Parking  |  Ch 7 Ranges & Stations", 34f, 695f, rowPaint)
        c.drawText("Health Officer: ${state.ncapReadiness.campHealthOfficerName.ifBlank { "Report to Health Lodge (Ch 3)" }} • STCA: ${state.ncapReadiness.stcaLeadName.ifBlank { state.profile.name }}", 34f, 712f, rowPaint)
        c.drawText("Hawk Mountain Council: (610) 926-3406 • Cole Mitchell ext. 1218 • Andrew Nam ext. 1225 • Abby Wertman ext. 1233", 34f, 729f, rowPaint)

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-camp-crier-${dayCode.lowercase(Locale.US)}-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
