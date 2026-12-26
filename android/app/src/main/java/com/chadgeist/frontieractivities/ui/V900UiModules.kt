package com.chadgeist.frontieractivities.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.BuildConfig
import com.chadgeist.frontieractivities.data.SnapshotSlot
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.CoralUrgent
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private const val WEB_HQ_BASE_URL = "https://frontier-activities-hub-160011858577.us-east1.run.app"

// =========================================================================
// 1. LIVE NWS (api.weather.gov) VENUE GPS & GTSS WEATHER SAFETY RADAR CARD
// =========================================================================

@Composable
fun V900LiveNwsVenueWeatherCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scopedActivities = remember(state.activities, trackScope) {
        val base = if (trackScope.isNullOrBlank()) {
            state.activities
        } else {
            state.activities.filter { it.track == trackScope }
        }
        base.sortedWith(compareBy({ it.targetDate.ifBlank { "9999-99-99" } }, { it.title }))
    }

    var selectedActivityId by remember(scopedActivities) {
        mutableStateOf(scopedActivities.firstOrNull()?.id.orEmpty())
    }
    val focusedAct = scopedActivities.firstOrNull { it.id == selectedActivityId }
        ?: scopedActivities.firstOrNull()

    val resolvedLoc = remember(focusedAct, state.venueDirectory) {
        V900CommandSuite.resolveEventVenueLocation(focusedAct, state.venueDirectory)
    }

    var assessment by remember(resolvedLoc.lat, resolvedLoc.lon) {
        mutableStateOf<VenueWeatherAssessment?>(null)
    }
    var loading by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(resolvedLoc.lat, resolvedLoc.lon, refreshNonce) {
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            if (refreshNonce == 0) {
                ActivitiesWeatherService.loadCachedVenueWeatherAssessment(context, resolvedLoc)
                    ?: ActivitiesWeatherService.fetchLiveVenueWeatherAssessment(context, resolvedLoc)
            } else {
                ActivitiesWeatherService.fetchLiveVenueWeatherAssessment(context, resolvedLoc)
            }
        }
        assessment = loaded
        loading = false
    }

    BentoCard {
        SectionHeaderRow(
            title = "🌤️ Live NWS (api.weather.gov) Venue Weather & GTSS Radar",
            subtitle = "Real hourly National Weather Service forecast, wind-chill, heat-index & active severe alerts for your event's venue GPS.",
        )

        if (scopedActivities.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedActivities.take(8).forEach { act ->
                    FilterChip(
                        selected = focusedAct?.id == act.id,
                        onClick = { selectedActivityId = act.id },
                        label = {
                            Text(
                                text = "${act.title}${if (act.targetDate.isNotBlank()) " (${act.targetDate})" else ""}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (focusedAct != null) {
                        "📍 ${focusedAct.title} • ${resolvedLoc.shortName}"
                    } else {
                        "📍 ${resolvedLoc.shortName} (Add event venue or GPS pin to customize)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "GPS %.4f, %.4f".format(resolvedLoc.lat, resolvedLoc.lon),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                enabled = !loading,
                onClick = { refreshNonce += 1 },
            ) {
                Text(if (loading) "Syncing..." else "↻ Refresh NWS")
            }
        }

        val wx = assessment
        if (wx == null) {
            Text(
                text = if (loading) {
                    "Fetching live National Weather Service forecast on background thread..."
                } else {
                    "Offline — tap Refresh NWS when connected to cache hourly forecast & alerts for camp."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val verdictTone = when (wx.severity) {
                GtssWeatherSeverity.HOLD_RECOMMENDED -> HorizonVerdictTone.URGENT
                GtssWeatherSeverity.CAUTION -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.GOOD
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(label = "${wx.temperatureF}°F • ${wx.shortForecast}", tone = verdictTone)
                val feelsText = when (wx.feelsLikeKind) {
                    "WIND_CHILL" -> "Wind Chill ${wx.windChillF}°F"
                    "HEAT_INDEX" -> "Heat Index ${wx.heatIndexF}°F"
                    else -> "RH ${wx.relativeHumidityPct}%"
                }
                StatusPill(label = feelsText, tone = HorizonVerdictTone.WARN)
                StatusPill(label = "Wind ${wx.windLabel}", tone = HorizonVerdictTone.GOOD)
                if (wx.precipChancePct > 0) {
                    StatusPill(label = "Precip ${wx.precipChancePct}%", tone = HorizonVerdictTone.WARN)
                }
                StatusPill(label = "Sunset ${wx.sunsetLabel}", tone = HorizonVerdictTone.NEUTRAL)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (wx.recommendThirtyMinHold) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!wx.activeAlert.isNullOrBlank()) {
                        Text(
                            text = "🚨 ACTIVE NWS ALERT: ${wx.activeAlert}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (wx.recommendThirtyMinHold) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                CoralUrgent
                            },
                        )
                    }
                    Text(
                        text = wx.gtssGuidance,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (wx.recommendThirtyMinHold) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val nowMs = System.currentTimeMillis()
                                onUpdateState(
                                    state.copy(
                                        derbyAndCheckIn = state.derbyAndCheckIn.copy(
                                            lastWeatherHoldEpochMs = nowMs,
                                        ),
                                    ),
                                )
                                EventTimerNotificationHelper.syncWeatherHoldNotification(context, nowMs)
                                PixelPaVoiceAnnouncer.speak(
                                    context,
                                    V500CommandSuite.buildWeatherHoldPaAnnouncement(),
                                )
                                onShowToast("⚡ Started 30m GTSS Weather Hold & PA alert")
                            },
                            colors = if (wx.recommendThirtyMinHold) {
                                ButtonDefaults.buttonColors(containerColor = CoralUrgent)
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                        ) {
                            Text("⚡ Start 30m GTSS Weather Hold")
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. INTERACTIVE WHAT-IF RAIN-TURNOUT & BREAK-EVEN SIMULATOR SLIDER
// =========================================================================

@Composable
fun V900WhatIfBreakEvenSimulatorSection(
    activity: DistrictActivity,
    profile: ChairProfile,
    onUpdateActivity: (DistrictActivity) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var simulatedYouth by remember(activity.id, activity.expectedYouthForBudget) {
        mutableFloatStateOf(activity.expectedYouthForBudget.coerceIn(20, 250).toFloat())
    }
    var rainPct by remember(activity.id) { mutableFloatStateOf(70f) }
    val baseCalc = remember(activity.fixedCostEstimate, activity.perScoutVariableCost, simulatedYouth.roundToInt()) {
        ActivitiesDomainLogic.computeBreakEvenFee(
            fixedCost = activity.fixedCostEstimate,
            variablePerScout = activity.perScoutVariableCost,
            expectedYouth = simulatedYouth.roundToInt(),
        )
    }
    var candidateFee by remember(activity.id, activity.feePerYouth) {
        mutableFloatStateOf(
            (if (activity.feePerYouth > 0.0) activity.feePerYouth else baseCalc.recommendedFeeWithBuffer)
                .coerceIn(0.0, 65.0)
                .toFloat()
        )
    }

    val sim = remember(
        activity.fixedCostEstimate,
        activity.perScoutVariableCost,
        simulatedYouth.roundToInt(),
        rainPct.roundToInt(),
        candidateFee.roundToInt(),
    ) {
        V900CommandSuite.simulateWhatIfTurnout(
            fixedCost = activity.fixedCostEstimate,
            variablePerScout = activity.perScoutVariableCost,
            simulatedYouth = simulatedYouth.roundToInt(),
            rainTurnoutPct = rainPct.roundToInt(),
            candidateFeePerYouth = candidateFee.roundToInt().toDouble(),
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "🎛️ Interactive \"What-If\" Rain-Turnout & Break-Even Simulator",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Slide Youth turnout & bad-weather drop-off to lock a zero-deficit fee before emailing Abby (ext. 1233) & Victoria (ext. 1210).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Expected Youth Turnout", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${sim.simulatedYouth} Scouts",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent,
                    )
                }
                Slider(
                    value = simulatedYouth,
                    onValueChange = { simulatedYouth = it },
                    valueRange = 20f..250f,
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Rain / Weather Turnout Stress Test", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${sim.rainTurnoutPct}% (${sim.rainYouth} Scouts)",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Copper400,
                    )
                }
                Slider(
                    value = rainPct,
                    onValueChange = { rainPct = it },
                    valueRange = 50f..100f,
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Candidate Fee per Scout", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "$%.2f / Scout".format(sim.candidateFeePerYouth),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent,
                    )
                }
                Slider(
                    value = candidateFee,
                    onValueChange = { candidateFee = it },
                    valueRange = 0f..65f,
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val clearColor = if (sim.netAtSimulated >= 0.0) EmeraldAccent else CoralUrgent
                    val rainColor = if (sim.netAtRain >= 0.0) EmeraldAccent else CoralUrgent
                    Text(
                        text = "Clear-Day (${sim.simulatedYouth} Scouts): Rev $%.0f − Cost $%.0f = %s$%.2f".format(
                            sim.revenueAtSimulated,
                            sim.totalCostAtSimulated,
                            if (sim.netAtSimulated >= 0) "+" else "-",
                            kotlin.math.abs(sim.netAtSimulated),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = clearColor,
                    )
                    Text(
                        text = "Rain-Day (${sim.rainYouth} Scouts @ ${sim.rainTurnoutPct}%%): Rev $%.0f − Cost $%.0f = %s$%.2f".format(
                            sim.revenueAtRain,
                            sim.totalCostAtRain,
                            if (sim.netAtRain >= 0) "+" else "-",
                            kotlin.math.abs(sim.netAtRain),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = rainColor,
                    )
                    Text(
                        text = buildString {
                            append("Rain-Safe Fee: $%.2f".format(sim.rainSafeRecommendedFee))
                            val minY = sim.minYouthToBreakEvenAtFee
                            if (minY != null) {
                                append(" • Min Scouts to Break Even: $minY")
                            } else {
                                append(" • Fee is below per-Scout variable cost!")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val locked = activity.copy(
                            feePerYouth = sim.candidateFeePerYouth,
                            expectedYouthForBudget = sim.simulatedYouth,
                        )
                        onUpdateActivity(locked)
                        onShowToast("Locked $%.2f/Scout @ ${sim.simulatedYouth} youth basis ✓".format(sim.candidateFeePerYouth))
                    },
                ) {
                    Text("Lock $%.0f Fee & ${sim.simulatedYouth} Basis".format(sim.candidateFeePerYouth))
                }
                FilledTonalButton(
                    onClick = {
                        candidateFee = sim.rainSafeRecommendedFee.coerceIn(0.0, 65.0).toFloat()
                        val locked = activity.copy(
                            feePerYouth = sim.rainSafeRecommendedFee,
                            expectedYouthForBudget = sim.simulatedYouth,
                        )
                        onUpdateActivity(locked)
                        onShowToast("Applied Rain-Safe $%.2f/Scout fee ✓".format(sim.rainSafeRecommendedFee))
                    },
                ) {
                    Text("Apply Rain-Safe ($%.0f)".format(sim.rainSafeRecommendedFee))
                }
                OutlinedButton(
                    onClick = {
                        val updated = activity.copy(
                            feePerYouth = sim.candidateFeePerYouth,
                            expectedYouthForBudget = sim.simulatedYouth,
                        )
                        FieldIntents.copyToClipboard(
                            context,
                            "DE & Shop Budget Brief",
                            ActivitiesDomainLogic.buildDeRegistrationSetupBrief(updated, profile),
                        )
                        onShowToast("Copied Setup Brief for Abby (1233) & Victoria (1210)")
                    },
                ) {
                    Text("Copy DE Brief")
                }
            }
        }
    }
}

// =========================================================================
// 3. WORKMANAGER BACKGROUND MILESTONE & OVERDUE GEAR ALERTS RADAR CARD
// =========================================================================

@Composable
fun V900ProactiveAlertsAndDeadlinesCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var workerEnabled by remember {
        mutableStateOf(ActivitiesDeadlineScheduler.isEnabled(context))
    }
    var lastWorkerEpochMs by remember {
        mutableLongStateOf(ActivitiesDeadlineScheduler.getLastRunEpochMs(context))
    }
    val alerts = remember(state.activities, state.gearLoans) {
        V900CommandSuite.evaluateProactiveAlerts(state, LocalDate.now(), upcomingWindowDays = 21L)
    }

    BentoCard {
        SectionHeaderRow(
            title = "⏰ Proactive Milestone Gates & Overdue Gear Alerts",
            subtitle = "Zero-battery 12h background checks on your real event deadlines (-18m, -90d COI, -45d Patch Cutoff, -14d RT) & signed-out gear loans.",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (workerEnabled) "Background Alerts: Active ✓" else "Background Alerts: Paused",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (workerEnabled) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val lastLabel = if (lastWorkerEpochMs > 0L) {
                    Instant.ofEpochMilli(lastWorkerEpochMs)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MMM d • h:mm a"))
                } else "Scheduled every 12h"
                Text(
                    text = "Last background sweep: $lastLabel • ${alerts.size} active item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = workerEnabled,
                onCheckedChange = { next ->
                    workerEnabled = next
                    ActivitiesDeadlineScheduler.setEnabled(context, next)
                    onShowToast(if (next) "Background Milestone & Gear Alerts ON ✓" else "Background Alerts paused")
                },
            )
        }

        if (alerts.isEmpty()) {
            Text(
                text = "All clear — zero overdue gear loans and zero urgent milestone cutoffs in the next 21 days.",
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldAccent,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                alerts.take(6).forEach { alert ->
                    val isLate = alert.daysDelta < 0L
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isLate) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isLate) MaterialTheme.colorScheme.onErrorContainer else Copper400,
                            )
                            Text(
                                text = alert.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isLate) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = {
                    ActivitiesDeadlineScheduler.triggerImmediateCheck(context)
                    lastWorkerEpochMs = System.currentTimeMillis()
                    onShowToast("Queued immediate background milestone & gear sweep ✓")
                },
            ) {
                Text("Run Alert Sweep Now")
            }
        }
    }
}

// =========================================================================
// 4. ROUNDTABLE 1-SLIDE PROJECTOR MODE (GYM-TV MODE 6 + 1-PAGE SLIDE PDF)
// =========================================================================

@Composable
fun V900RoundtableProjectorModeCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showFullProjectorModal by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val rt = remember(today) { V500CommandSuite.computeRoundtableSchedule(today) }
    val upcomingEvents = remember(state.activities, today) {
        state.activities
            .sortedWith(compareBy({ it.targetDate.ifBlank { "9999-99-99" } }, { it.title }))
            .filter { a ->
                val d = ActivitiesDomainLogic.parseIsoDate(a.targetDate)
                d == null || !d.isBefore(today.minusDays(1))
            }
    }

    val regQrUrl = remember(upcomingEvents, state.publicEventBoard) {
        val firstReg = upcomingEvents.firstOrNull { it.registrationUrl.isNotBlank() }?.registrationUrl
        when {
            !firstReg.isNullOrBlank() -> firstReg
            state.publicEventBoard.isLive && state.publicEventBoard.boardCode.isNotBlank() ->
                "$WEB_HQ_BASE_URL/?eventBoard=${state.publicEventBoard.boardCode}"
            else -> WEB_HQ_BASE_URL
        }
    }
    val shiftQrUrl = remember(state.volunteerShiftBoard) {
        if (state.volunteerShiftBoard.isOpen && state.volunteerShiftBoard.boardCode.isNotBlank()) {
            "$WEB_HQ_BASE_URL/?volunteerBoard=${state.volunteerShiftBoard.boardCode}"
        } else ""
    }

    BentoCard {
        SectionHeaderRow(
            title = "📽️ Tonight at Frontier Roundtable — 1-Slide Projector",
            subtitle = "High-contrast 2nd-Wednesday projector slide showing ONLY your upcoming events, Registration QR & Volunteer Shift Signup QR.",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(label = "Next RT: ${rt.nextDate}", tone = HorizonVerdictTone.GOOD)
            StatusPill(label = "${upcomingEvents.size} Upcoming Event(s)", tone = HorizonVerdictTone.WARN)
            if (shiftQrUrl.isNotBlank()) {
                StatusPill(label = "Shift QR Live ✓", tone = HorizonVerdictTone.GOOD)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = { showFullProjectorModal = true }) {
                Text("📽️ Open Full-Screen Slide")
            }
            FilledTonalButton(
                onClick = {
                    val brief = V900CommandSuite.buildRoundtableProjectorBrief(state, today)
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            PdfExporter.shareOnePageBriefPdf(
                                context = context,
                                fileNameStem = "frontier-roundtable-slide",
                                eyebrow = "FRONTIER DISTRICT • 2ND-WEDNESDAY ROUNDTABLE SLIDE",
                                headline = "Upcoming Frontier District Youth Activities",
                                subhead = "Next Roundtable: ${rt.nextDate} • Lead: ${state.profile.name}",
                                bodyText = brief,
                                qrPayload = shiftQrUrl.ifBlank { regQrUrl },
                            )
                        }
                        if (res.isFailure) {
                            onShowToast("Could not build Roundtable Slide PDF")
                        }
                    }
                },
            ) {
                Text("Share 1-Page Slide PDF")
            }
            OutlinedButton(
                onClick = {
                    FieldIntents.copyToClipboard(
                        context,
                        "Roundtable Projector Slide",
                        V900CommandSuite.buildRoundtableProjectorBrief(state, today),
                    )
                    onShowToast("Copied Roundtable slide talking points")
                },
            ) {
                Text("Copy Pitch")
            }
        }
    }

    if (showFullProjectorModal) {
        var regQrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
        var shiftQrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

        LaunchedEffect(regQrUrl, shiftQrUrl) {
            withContext(Dispatchers.IO) {
                val rBmp = runCatching { QrCodeGenerator.renderBitmap(regQrUrl, 240) }.getOrNull()
                val sBmp = if (shiftQrUrl.isNotBlank()) {
                    runCatching { QrCodeGenerator.renderBitmap(shiftQrUrl, 240) }.getOrNull()
                } else null
                withContext(Dispatchers.Main) {
                    regQrBitmap = rBmp
                    shiftQrBitmap = sBmp
                }
            }
        }

        Dialog(
            onDismissRequest = { showFullProjectorModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF050E12)),
                color = Color(0xFF050E12),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TONIGHT AT FRONTIER DISTRICT ROUNDTABLE • HAWK MOUNTAIN COUNCIL",
                                style = MaterialTheme.typography.labelMedium,
                                color = Copper400,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Upcoming Frontier Activities & Volunteer Shifts",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFFF1F8FA),
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        OutlinedButton(onClick = { showFullProjectorModal = false }) {
                            Text("Close Slide")
                        }
                    }

                    if (upcomingEvents.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0F242D),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No upcoming events entered yet — add events or sync from your Google Calendar to project them here.",
                                modifier = Modifier.padding(18.dp),
                                color = Color(0xFFA7C4CE),
                            )
                        }
                    } else {
                        upcomingEvents.take(6).forEach { act ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF0F242D),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = act.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFF1F8FA),
                                        )
                                        Text(
                                            text = "${ActivityTrack.label(act.track)} • ${act.venue.ifBlank { "Venue TBA" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFA7C4CE),
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = act.targetDate.ifBlank { "Date TBA" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = EmeraldAccent,
                                        )
                                        if (act.feePerYouth > 0.0) {
                                            Text(
                                                text = "$%.2f / Scout".format(act.feePerYouth),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Copper400,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        regQrBitmap?.let { bmp ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF0F242D),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Event Registration or Live Board QR",
                                        modifier = Modifier.size(136.dp),
                                    )
                                    Text(
                                        text = "Event Info & Registration",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldAccent,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        shiftQrBitmap?.let { bmp ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF0F242D),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Volunteer Shift Signup QR",
                                        modifier = Modifier.size(136.dp),
                                    )
                                    Text(
                                        text = "2-Hr Volunteer Shift QR",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Copper400,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 5. GOOGLE SHEETS CLOSEOUT WORKBOOK & .FAHBACKUP SNAPSHOT / 1-TAP RESTORE
// =========================================================================

@Composable
fun V900SheetsAndBackupVaultCard(
    state: ActivitiesHubState,
    snapshots: List<SnapshotSlot>,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSaveSnapshot: (String) -> Unit,
    onRestoreSnapshot: (SnapshotSlot) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BentoCard {
        SectionHeaderRow(
            title = "📊 Sheets Financial Workbook & 1-Tap .fahbackup Restore",
            subtitle = "Wave 1 (ext. 1212) • Export accounting workbooks for Linda Preston and save/restore full-workspace .fahbackup snapshots to Google Drive or Pixel Storage.",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(label = "${state.activities.size} Events", tone = HorizonVerdictTone.GOOD)
            StatusPill(label = "${state.expenseLedger.size} Receipts", tone = HorizonVerdictTone.WARN)
            StatusPill(label = "${snapshots.size} Local Checkpoints", tone = HorizonVerdictTone.GOOD)
        }

        // Google Sheets / CSV Financial & Turnout Workbook Share
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val snap = state
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching {
                                val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                val csvFile = File(exportsDir, "frontier-financial-closeout-${LocalDate.now()}.csv")
                                csvFile.writeText(V900CommandSuite.buildGoogleSheetsCloseoutCsvBundle(snap))
                                FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    csvFile,
                                )
                            }
                        }
                        res.onSuccess { uri ->
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(
                                    Intent.EXTRA_SUBJECT,
                                    "Frontier District Financial, Receipt & Turnout Workbook (${LocalDate.now()})",
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(send, "Open in Google Sheets or Email to Linda (ext. 1212)").apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }.onFailure {
                            onShowToast("Could not export Google Sheets CSV workbook")
                        }
                    }
                },
            ) {
                Text("📊 Open / Share Sheets Workbook (.csv)")
            }

            FilledTonalButton(
                onClick = {
                    val snap = state
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching {
                                val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                val bakFile = File(exportsDir, "frontier-activities-${LocalDate.now()}.fahbackup")
                                bakFile.writeText(
                                    V900CommandSuite.encodeFahBackupBundle(
                                        state = snap,
                                        appVersion = BuildConfig.VERSION_NAME,
                                    )
                                )
                                FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    bakFile,
                                )
                            }
                        }
                        res.onSuccess { uri ->
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "application/octet-stream"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(
                                    Intent.EXTRA_SUBJECT,
                                    "Frontier Activities Hub Backup (${LocalDate.now()}.fahbackup)",
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(send, "Save .fahbackup to Google Drive").apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }.onFailure {
                            onShowToast("Could not package .fahbackup file")
                        }
                    }
                },
            ) {
                Text("☁️ Share .fahbackup to Drive")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onExportBackup) {
                Text("💾 Save .fahbackup File")
            }
            OutlinedButton(onClick = onImportBackup) {
                Text("♻️ Restore .fahbackup File")
            }
            OutlinedButton(
                onClick = {
                    onSaveSnapshot("Pre-Event Checkpoint (${LocalDate.now()})")
                },
            ) {
                Text("📌 Quick Checkpoint")
            }
        }

        if (snapshots.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "1-Tap Offline Vault Checkpoints (Pixel Storage):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                snapshots.take(3).forEach { slot ->
                    val tsFmt = Instant.ofEpochMilli(slot.savedAtEpochMs)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slot.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = tsFmt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onRestoreSnapshot(slot) }) {
                                Text("1-Tap Restore")
                            }
                        }
                    }
                }
            }
        }
    }
}
