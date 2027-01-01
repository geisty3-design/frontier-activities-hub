package com.chadgeist.frontieractivities.util

import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.*
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

// =========================================================================
// v9.0.0 WAVE 1 COMMAND SUITE (100% USER-ONLY DATA • ZERO YOUTH PII • ANR-FREE)
// =========================================================================

object GtssWeatherSeverity {
    const val ALL_CLEAR = "ALL_CLEAR"
    const val CAUTION = "CAUTION"
    const val HOLD_RECOMMENDED = "HOLD_RECOMMENDED"
}

data class VenueWeatherAssessment(
    val venueLabel: String,
    val lat: Double,
    val lon: Double,
    val temperatureF: Int,
    val relativeHumidityPct: Int,
    val windSpeedMph: Int,
    val windLabel: String,
    val windChillF: Int,
    val heatIndexF: Int,
    val feelsLikeF: Int,
    val feelsLikeKind: String, // "WIND_CHILL", "HEAT_INDEX", or "ACTUAL"
    val precipChancePct: Int,
    val shortForecast: String,
    val sunsetLabel: String,
    val activeAlert: String?,
    val severity: String,
    val gtssGuidance: String,
    val recommendThirtyMinHold: Boolean,
)

data class WhatIfTurnoutSimulation(
    val simulatedYouth: Int,
    val rainTurnoutPct: Int,
    val rainYouth: Int,
    val candidateFeePerYouth: Double,
    val fixedCost: Double,
    val variablePerScout: Double,
    val exactBreakEvenAtSimulated: Double,
    val rainSafeRecommendedFee: Double,
    val totalCostAtSimulated: Double,
    val revenueAtSimulated: Double,
    val netAtSimulated: Double,
    val totalCostAtRain: Double,
    val revenueAtRain: Double,
    val netAtRain: Double,
    val minYouthToBreakEvenAtFee: Int?, // null if fee <= variablePerScout and fixedCost > 0
)

data class ProactiveChairAlert(
    val dedupKey: String,
    val category: String, // "MILESTONE" or "GEAR_OVERDUE"
    val title: String,
    val detail: String,
    val daysDelta: Long, // negative = overdue, 0 = due today, positive = days remaining
    val activityId: String = "",
    val gearLoanId: String = "",
)

data class FahBackupEnvelopeSummary(
    val isValid: Boolean,
    val formatVersion: String,
    val exportedAtIso: String,
    val appVersion: String,
    val activityCount: Int,
    val unitCount: Int,
    val receiptCount: Int,
    val customCompCount: Int,
    val gearLoanCount: Int,
    val restoredState: ActivitiesHubState? = null,
)

object V900CommandSuite {

    const val BACKUP_FORMAT_V9 = "FRONTIER_ACTIVITIES_HUB_BACKUP_V9"

    /**
     * NWS Rothfusz regression Heat Index calculation (valid when tempF >= 80 and RH >= 40%).
     * Protects Cub Scouts & Scouts BSA at July District Day Camp & summer outdoor events.
     */
    fun computeHeatIndexF(tempF: Int, relativeHumidityPct: Int): Int {
        val t = tempF.toDouble()
        val r = relativeHumidityPct.coerceIn(0, 100).toDouble()
        if (t < 80.0) return tempF
        val simple = 0.5 * (t + 61.0 + ((t - 68.0) * 1.2) + (r * 0.094))
        val avg = (simple + t) / 2.0
        if (avg < 80.0) return avg.roundToInt()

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
            val adj = ((13.0 - r) / 4.0) * sqrt((17.0 - kotlin.math.abs(t - 95.0)) / 17.0)
            hi -= adj
        } else if (r > 85.0 && t in 80.0..87.0) {
            val adj = ((r - 85.0) / 10.0) * ((87.0 - t) / 5.0)
            hi += adj
        }
        return hi.roundToInt().coerceAtLeast(tempF)
    }

    /**
     * Resolves WGS84 GPS coordinates for an event entered by Chad:
     * 1. Saved VenueGeoPin linked to the activity or matching venue name
     * 2. Explicit decimal coordinates inside activity.venue (e.g. "40.6350, -76.0280")
     * 3. Known Hawk Mountain Council / Frontier District camp keywords (HMSR, Beaver Service Center, Oley)
     */
    fun resolveEventVenueLocation(
        activity: DistrictActivity?,
        venueDirectory: List<VenuePlaybook> = emptyList(),
    ): FieldWeatherLocation {
        val coordRegex = Regex("""(-?\d{1,2}\.\d{3,})\s*,\s*(-?\d{1,3}\.\d{3,})""")
        if (activity != null) {
            val matchedVenue = venueDirectory.firstOrNull {
                it.name.isNotBlank() && activity.venue.isNotBlank() && (
                    activity.venue.contains(it.name, ignoreCase = true) ||
                        it.name.contains(activity.venue, ignoreCase = true)
                    )
            }
            val combinedText = buildString {
                append(activity.venue)
                if (matchedVenue != null) {
                    append(" ${matchedVenue.address} ${matchedVenue.notes}")
                }
            }
            val match = coordRegex.find(combinedText)
            if (match != null) {
                val lat = match.groupValues[1].toDoubleOrNull()
                val lon = match.groupValues[2].toDoubleOrNull()
                if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    val label = (matchedVenue?.name ?: activity.venue.substringBefore("(").trim())
                        .ifBlank { activity.title }
                        .take(28)
                    return FieldWeatherLocation(
                        id = "act_${activity.id}",
                        shortName = label,
                        lat = lat,
                        lon = lon,
                    )
                }
            }

            val vLow = "${activity.venue} ${matchedVenue?.name.orEmpty()} ${activity.title}".lowercase()
            if (vLow.contains("hmsr") || vLow.contains("hawk mountain scout") || vLow.contains("camporee") || vLow.contains("schuylkill")) {
                return ActivitiesWeatherService.LOC_HMSR.copy(
                    shortName = activity.venue.ifBlank { "HMSR Camp" }.take(28),
                )
            }
            if (vLow.contains("beaver") || vLow.contains("5027") || vLow.contains("service center") || vLow.contains("reading")) {
                return ActivitiesWeatherService.LOC_HMC.copy(
                    shortName = activity.venue.ifBlank { "Beaver Service Ctr" }.take(28),
                )
            }
            if (activity.venue.isNotBlank()) {
                return ActivitiesWeatherService.LOC_FRONTIER.copy(
                    shortName = activity.venue.take(28),
                )
            }
        }
        return ActivitiesWeatherService.LOC_FRONTIER
    }

    /**
     * Evaluates Scouting America Guide to Safe Scouting (GTSS) hazardous weather rules
     * for lightning/thunderstorms, winter wind-chill, summer heat-index, and range winds.
     */
    fun evaluateGtssWeatherSafety(
        venueLabel: String,
        lat: Double,
        lon: Double,
        temperatureF: Int,
        relativeHumidityPct: Int,
        windSpeedMph: Int,
        windLabel: String,
        precipChancePct: Int,
        shortForecast: String,
        sunsetLabel: String,
        activeAlert: String?,
    ): VenueWeatherAssessment {
        val wc = ActivitiesWeatherService.computeWindChillF(temperatureF, windSpeedMph)
        val hi = computeHeatIndexF(temperatureF, relativeHumidityPct)
        val (feelsLike, feelsKind) = when {
            temperatureF <= 50 && wc < temperatureF -> wc to "WIND_CHILL"
            temperatureF >= 80 && hi > temperatureF -> hi to "HEAT_INDEX"
            else -> temperatureF to "ACTUAL"
        }

        val combinedText = "${activeAlert.orEmpty()} $shortForecast".lowercase()
        val hasLightningOrSevere = listOf(
            "thunder",
            "lightning",
            "tornado",
            "severe thunderstorm",
            "squall",
            "flash flood warning",
        ).any { combinedText.contains(it) }

        val (severity, guidance, recommendHold) = when {
            hasLightningOrSevere -> Triple(
                GtssWeatherSeverity.HOLD_RECOMMENDED,
                "⚡ GTSS Lightning / Severe Storm Rule: Suspend outdoor ranges & fields immediately and start a 30-minute Weather Hold until 30 min after last thunder/lightning.",
                true,
            )
            !activeAlert.isNullOrBlank() -> Triple(
                GtssWeatherSeverity.CAUTION,
                "⚠️ Active NWS Alert ($activeAlert): Brief station leads on Ch 1 HQ and verify shelter readiness.",
                false,
            )
            wc <= 15 -> Triple(
                GtssWeatherSeverity.CAUTION,
                "🥶 GTSS Cold-Weather Advisory (Wind Chill ${wc}°F): Enforce warming-station cycles, dry-layer checks, and hot hydration for Klondike / winter trail stations.",
                false,
            )
            hi >= 95 -> Triple(
                GtssWeatherSeverity.CAUTION,
                "🌡️ GTSS Heat-Index Advisory (Feels ${hi}°F): Mandate 20-min shaded water breaks, reduce high-exertion relays, and alert Ch 3 Medical.",
                false,
            )
            windSpeedMph >= 25 -> Triple(
                GtssWeatherSeverity.CAUTION,
                "💨 High-Wind Caution (${windSpeedMph} mph): Secure EZ-Up canopies, rocket recovery zones, and shooting-sports target frames.",
                false,
            )
            else -> Triple(
                GtssWeatherSeverity.ALL_CLEAR,
                "✅ GTSS Weather Clear: Normal outdoor station operations • Sunset $sunsetLabel.",
                false,
            )
        }

        return VenueWeatherAssessment(
            venueLabel = venueLabel,
            lat = lat,
            lon = lon,
            temperatureF = temperatureF,
            relativeHumidityPct = relativeHumidityPct.coerceIn(0, 100),
            windSpeedMph = windSpeedMph,
            windLabel = windLabel,
            windChillF = wc,
            heatIndexF = hi,
            feelsLikeF = feelsLike,
            feelsLikeKind = feelsKind,
            precipChancePct = precipChancePct.coerceIn(0, 100),
            shortForecast = shortForecast,
            sunsetLabel = sunsetLabel,
            activeAlert = activeAlert?.ifBlank { null },
            severity = severity,
            gtssGuidance = guidance,
            recommendThirtyMinHold = recommendHold,
        )
    }

    /**
     * Interactive What-If Turnout & Rain-Drop-Off Break-Even Simulator:
     * Tests candidate per-Scout fee against both expected turnout and adverse-weather turnout
     * before submitting fees to Abby Rose Wertman (ext. 1233) & Victoria Krott (ext. 1210).
     */
    fun simulateWhatIfTurnout(
        fixedCost: Double,
        variablePerScout: Double,
        simulatedYouth: Int,
        rainTurnoutPct: Int = 70,
        candidateFeePerYouth: Double? = null,
    ): WhatIfTurnoutSimulation {
        val safeFixed = fixedCost.coerceAtLeast(0.0)
        val safeVar = variablePerScout.coerceAtLeast(0.0)
        val youth = simulatedYouth.coerceIn(1, 1000)
        val rainPct = rainTurnoutPct.coerceIn(25, 100)
        val rainYouth = ((youth * rainPct) / 100.0).roundToInt().coerceAtLeast(1)

        val totalCostSim = safeFixed + safeVar * youth
        val exactBreakEvenSim = totalCostSim / youth.toDouble()

        val totalCostRain = safeFixed + safeVar * rainYouth
        val rainSafeFee = ceil((totalCostRain / rainYouth.toDouble()) * 1.05)

        val activeFee = (candidateFeePerYouth ?: ceil(exactBreakEvenSim * 1.10)).coerceAtLeast(0.0)
        val revSim = activeFee * youth
        val netSim = revSim - totalCostSim

        val revRain = activeFee * rainYouth
        val netRain = revRain - totalCostRain

        val marginPerScout = activeFee - safeVar
        val minYouth = when {
            safeFixed <= 0.0 -> if (activeFee >= safeVar) 1 else null
            marginPerScout <= 0.0 -> null
            else -> ceil(safeFixed / marginPerScout).toInt().coerceAtLeast(1)
        }

        return WhatIfTurnoutSimulation(
            simulatedYouth = youth,
            rainTurnoutPct = rainPct,
            rainYouth = rainYouth,
            candidateFeePerYouth = activeFee,
            fixedCost = safeFixed,
            variablePerScout = safeVar,
            exactBreakEvenAtSimulated = exactBreakEvenSim,
            rainSafeRecommendedFee = rainSafeFee,
            totalCostAtSimulated = totalCostSim,
            revenueAtSimulated = revSim,
            netAtSimulated = netSim,
            totalCostAtRain = totalCostRain,
            revenueAtRain = revRain,
            netAtRain = netRain,
            minYouthToBreakEvenAtFee = minYouth,
        )
    }

    /**
     * Evaluates proactive background & in-app alerts strictly on Chad's real user-entered events
     * and signed-out district gear loans (zero pre-seeded or fake records).
     */
    fun evaluateProactiveAlerts(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
        upcomingWindowDays: Long = 14L,
    ): List<ProactiveChairAlert> {
        val alerts = mutableListOf<ProactiveChairAlert>()

        // 1. Overdue or due-within-2-days signed-out District Gear Loans
        state.gearLoans.filter { !it.isReturned && it.dueBackDate.isNotBlank() }.forEach { loan ->
            val due = ActivitiesDomainLogic.parseIsoDate(loan.dueBackDate) ?: return@forEach
            val delta = ChronoUnit.DAYS.between(today, due)
            if (delta <= 2L) {
                val statusPrefix = when {
                    delta < 0L -> "OVERDUE by ${-delta}d"
                    delta == 0L -> "DUE BACK TODAY"
                    else -> "Due in ${delta}d"
                }
                alerts += ProactiveChairAlert(
                    dedupKey = "loan_${loan.id}_${loan.dueBackDate}_${if (delta < 0L) "late" else "soon"}",
                    category = "GEAR_OVERDUE",
                    title = "🧰 Gear Loan $statusPrefix: ${loan.gearName}",
                    detail = "Signed out to ${loan.borrowerUnit}${if (loan.borrowerContactName.isNotBlank()) " (${loan.borrowerContactName})" else ""} • Due ${loan.dueBackDate}",
                    daysDelta = delta,
                    gearLoanId = loan.id,
                )
            }
        }

        // 2. Real Event Milestone Gates (-18m Date Lock, -90d COI, -60d Reg, -45d Patch/RT, -30d, -14d, -7d)
        state.activities.forEach { act ->
            val eventDate = ActivitiesDomainLogic.parseIsoDate(act.targetDate) ?: return@forEach
            if (eventDate.isBefore(today.minusDays(1))) return@forEach
            ActivitiesDomainLogic.computeAutoMilestones(act, today)
                .filter { !it.isSatisfied && it.daysFromToday in -14L..upcomingWindowDays }
                .forEach { gate ->
                    val timing = when {
                        gate.daysFromToday < 0L -> "Past target by ${-gate.daysFromToday}d"
                        gate.daysFromToday == 0L -> "Target TODAY"
                        else -> "In ${gate.daysFromToday}d (${gate.dueDate})"
                    }
                    alerts += ProactiveChairAlert(
                        dedupKey = "gate_${act.id}_${gate.offsetDays}",
                        category = "MILESTONE",
                        title = "📅 ${act.title} • ${gate.label.substringBefore(":")}",
                        detail = "${gate.label.substringAfter(":", gate.label).trim()} — $timing",
                        daysDelta = gate.daysFromToday,
                        activityId = act.id,
                    )
                }
        }

        // 3. v11.0.0 Gear Tote Calibration, Inspection & First-Aid Restock Expirations (User-entered totes only)
        state.gearTotes.filter { it.expirationOrCalibrationDate.isNotBlank() }.forEach { tote ->
            val expDate = ActivitiesDomainLogic.parseIsoDate(tote.expirationOrCalibrationDate) ?: return@forEach
            val delta = ChronoUnit.DAYS.between(today, expDate)
            if (delta <= upcomingWindowDays) {
                val statusPrefix = when {
                    delta < 0L -> "EXPIRED ${-delta}d ago"
                    delta == 0L -> "EXPIRES / DUE TODAY"
                    else -> "Due in ${delta}d"
                }
                val kindLabel = if (tote.inspectionKind.isNotBlank()) {
                    ToteInspectionKind.label(tote.inspectionKind)
                } else {
                    "Inspection / Calibration"
                }
                alerts += ProactiveChairAlert(
                    dedupKey = "tote_exp_${tote.id}_${tote.expirationOrCalibrationDate}_${if (delta < 0L) "exp" else "soon"}",
                    category = "TOTE_EXPIRATION",
                    title = "⚖️ Tote $statusPrefix: ${tote.label}",
                    detail = "$kindLabel • Holder: ${tote.holderOrLocation.ifBlank { "District Storage" }} • Target ${tote.expirationOrCalibrationDate}",
                    daysDelta = delta,
                )
            }
        }

        return alerts.sortedWith(
            compareBy<ProactiveChairAlert> {
                if ((it.category == "GEAR_OVERDUE" || it.category == "TOTE_EXPIRATION") && it.daysDelta < 0L) 0 else 1
            }
                .thenBy { it.daysDelta }
                .thenBy { it.title }
        )
    }

    /**
     * Packages the full workspace into a portable, timestamped `.fahbackup` JSON snapshot
     * for Google Drive or Pixel local storage, and decodes both `.fahbackup` envelopes and
     * legacy raw workspace JSON snapshots seamlessly.
     */
    fun encodeFahBackupBundle(
        state: ActivitiesHubState,
        appVersion: String = "18.3.0",
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val workspaceRaw = ActivitiesSeedAndCodec.encodeToJson(state)
        val workspaceObj = JSONObject(workspaceRaw)
        val checksum = (workspaceRaw.hashCode().toLong() and 0xFFFFFFFFL).toString(16)
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT_V9)
            put("appVersion", appVersion)
            put("exportedAtIso", Instant.ofEpochMilli(nowEpochMs).toString())
            put("exportedAtEpochMs", nowEpochMs)
            put("checksum", checksum)
            put("counts", JSONObject().apply {
                put("activities", state.activities.size)
                put("frontierUnits", state.frontierUnits.size)
                put("expenseLedger", state.expenseLedger.size)
                put("customCompetitions", state.customCompetitions.size)
                put("gearLoans", state.gearLoans.size)
            })
            put("workspace", workspaceObj)
        }
        return root.toString(2)
    }

    fun inspectAndDecodeFahBackup(rawText: String): FahBackupEnvelopeSummary {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return FahBackupEnvelopeSummary(
                isValid = false,
                formatVersion = "INVALID",
                exportedAtIso = "",
                appVersion = "",
                activityCount = 0,
                unitCount = 0,
                receiptCount = 0,
                customCompCount = 0,
                gearLoanCount = 0,
            )
        }
        return runCatching {
            val obj = JSONObject(trimmed)
            val isEnvelope = obj.optString("format", "") == BACKUP_FORMAT_V9 && obj.has("workspace")
            val workspaceJsonStr = if (isEnvelope) {
                obj.getJSONObject("workspace").toString()
            } else {
                require(
                    obj.has("activities") ||
                        obj.has("profile") ||
                        obj.has("selectedCycleYear") ||
                        obj.has("schemaVersion")
                ) { "Not a Frontier Activities Hub workspace backup" }
                trimmed
            }
            val decoded = ActivitiesSeedAndCodec.decodeFromJson(workspaceJsonStr)
            FahBackupEnvelopeSummary(
                isValid = true,
                formatVersion = if (isEnvelope) BACKUP_FORMAT_V9 else "WORKSPACE_JSON_LEGACY",
                exportedAtIso = obj.optString("exportedAtIso", ""),
                appVersion = obj.optString("appVersion", "8.x"),
                activityCount = decoded.activities.size,
                unitCount = decoded.frontierUnits.size,
                receiptCount = decoded.expenseLedger.size,
                customCompCount = decoded.customCompetitions.size,
                gearLoanCount = decoded.gearLoans.size,
                restoredState = decoded,
            )
        }.getOrElse {
            FahBackupEnvelopeSummary(
                isValid = false,
                formatVersion = "INVALID",
                exportedAtIso = "",
                appVersion = "",
                activityCount = 0,
                unitCount = 0,
                receiptCount = 0,
                customCompCount = 0,
                gearLoanCount = 0,
            )
        }
    }

    /**
     * Builds a clean CSV workbook export (compatible with Google Sheets & Excel) of Chad's real
     * event budgets, itemized receipts, Victoria Scout Shop orders, and aggregate unit turnout
     * for Linda Preston (Accounting Manager, ext. 1212).
     */
    fun buildGoogleSheetsCloseoutCsvBundle(state: ActivitiesHubState): String {
        fun esc(v: String): String {
            val clean = v.replace("\r", " ").replace("\n", " ").trim()
            return if (clean.contains(",") || clean.contains("\"")) {
                "\"${clean.replace("\"", "\"\"")}\""
            } else clean
        }

        return buildString {
            appendLine("SECTION,Cycle / Date,Event or Vendor,Track / Category,Youth Count,Adult Count,Fee / Scout,Projected or Actual Income,Expenses / Cost,Net Surplus,Status / Notes")
            state.activities
                .sortedWith(compareBy({ it.cycleYear }, { it.targetDate }, { it.title }))
                .forEach { a ->
                    val sim = simulateWhatIfTurnout(
                        fixedCost = a.fixedCostEstimate,
                        variablePerScout = a.perScoutVariableCost,
                        simulatedYouth = if (a.checkedInYouth > 0) a.checkedInYouth else a.expectedYouthForBudget.coerceAtLeast(1),
                        candidateFeePerYouth = if (a.feePerYouth > 0.0) a.feePerYouth else null,
                    )
                    val inc = if (a.budgetIncome > 0.0) a.budgetIncome else sim.revenueAtSimulated
                    val exp = if (a.budgetExpenses > 0.0) a.budgetExpenses else sim.totalCostAtSimulated
                    val net = inc - exp
                    appendLine(
                        listOf(
                            "EVENT_BUDGET",
                            esc(a.targetDate.ifBlank { "${a.cycleYear}" }),
                            esc(a.title),
                            esc(ActivityTrack.label(a.track)),
                            "${a.checkedInYouth}",
                            "${a.checkedInAdults}",
                            "%.2f".format(a.feePerYouth),
                            "%.2f".format(inc),
                            "%.2f".format(exp),
                            "%.2f".format(net),
                            esc("${DateLockStatus.label(a.dateLockStatus)} ${a.venue}".trim()),
                        ).joinToString(",")
                    )
                }

            state.expenseLedger.forEach { r ->
                appendLine(
                    listOf(
                        "ITEMIZED_RECEIPT",
                        esc(r.date),
                        esc(r.description),
                        esc(r.category),
                        "",
                        "",
                        "",
                        "0.00",
                        "%.2f".format(r.amount),
                        "%.2f".format(-r.amount),
                        esc(if (r.reimbursed) "Reimbursed / Closed (ext. 1212)" else "Payee: ${r.payee}"),
                    ).joinToString(",")
                )
            }

            state.procurementItems.forEach { p ->
                val estTotal = p.estimatedOrderCost
                appendLine(
                    listOf(
                        "SCOUT_SHOP_ORDER",
                        "-${p.artworkCutoffDays}d",
                        esc(p.title),
                        esc(p.activityCategory),
                        "${p.netToOrder}",
                        "",
                        "%.2f".format(p.unitCost),
                        "0.00",
                        "%.2f".format(estTotal),
                        "%.2f".format(-estTotal),
                        esc(p.status),
                    ).joinToString(",")
                )
            }
        }
    }

    /**
     * Builds the 1-Page Roundtable Projector & Handout Sheet summarizing only Chad's real
     * upcoming Frontier District events, registration links, and volunteer shift board code.
     */
    fun buildRoundtableProjectorBrief(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val rt = V500CommandSuite.computeRoundtableSchedule(today)
        val upcoming = state.activities
            .sortedWith(compareBy({ it.targetDate.ifBlank { "9999-99-99" } }, { it.title }))
            .filter { act ->
                val d = ActivitiesDomainLogic.parseIsoDate(act.targetDate)
                d == null || !d.isBefore(today.minusDays(1))
            }

        return buildString {
            appendLine("TONIGHT AT FRONTIER DISTRICT ROUNDTABLE • ACTIVITIES SLIDE")
            appendLine("Next 2nd-Wednesday Roundtable: ${rt.nextDate} • Lead: ${state.profile.name}")
            appendLine("────────────────────────────────────────────────────────")
            if (upcoming.isEmpty()) {
                appendLine("• No upcoming district events entered yet — add events or sync Google Calendar.")
            } else {
                upcoming.take(8).forEach { act ->
                    val feeTxt = if (act.feePerYouth > 0.0) " • $%.2f/Scout".format(act.feePerYouth) else ""
                    val venTxt = if (act.venue.isNotBlank()) " @ ${act.venue}" else ""
                    appendLine("• [${ActivityTrack.label(act.track)}] ${act.title}: ${act.targetDate.ifBlank { "Date TBA" }}$venTxt$feeTxt")
                    if (act.registrationUrl.isNotBlank()) {
                        appendLine("  Registration: ${act.registrationUrl}")
                    }
                }
            }
            if (state.publicEventBoard.isLive && state.publicEventBoard.boardCode.isNotBlank()) {
                appendLine("\nLIVE UNIT EVENT BOARD CODE: ${state.publicEventBoard.boardCode}")
            }
            if (state.volunteerShiftBoard.isOpen && state.volunteerShiftBoard.boardCode.isNotBlank()) {
                val openNeeds = state.volunteerShiftBoard.shifts.sumOf { (it.neededCount - it.filledCount).coerceAtLeast(0) }
                appendLine("VOLUNTEER SHIFT SIGNUP QR CODE: ${state.volunteerShiftBoard.boardCode} ($openNeeds open volunteer slot(s))")
            }
        }
    }
}
