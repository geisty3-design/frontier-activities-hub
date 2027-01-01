package com.chadgeist.frontieractivities.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.delay
import java.io.File

private fun shareV1830Pdf(
    context: Context,
    file: File,
    subject: String,
    bodyText: String,
    chooserTitle: String,
    toEmails: Array<String>? = null,
    onError: (String) -> Unit,
) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            if (!toEmails.isNullOrEmpty()) {
                putExtra(Intent.EXTRA_EMAIL, toEmails)
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }.onFailure { err ->
        onError("Unable to share PDF: ${err.message}")
    }
}

private fun playHydrationChimeTone() {
    runCatching {
        val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95)
        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
    }
}

// =========================================================================
// 1. 5-DAY (MON-FRI) MASTER DEN-WALKER, DAILY THEME & "CAMP CRIER" BRIEFING
// =========================================================================

@Composable
fun V1830FiveDayCampPlanAndCrierCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val week = state.dayCampWeekPlan
    val activeCode = week.activeDayCode
    val dayPlan = remember(week, activeCode) { week.planFor(activeCode) }

    var campTitle by remember(week.campTitle) { mutableStateOf(week.campTitle) }
    var theme by remember(activeCode, dayPlan.dailyTheme) { mutableStateOf(dayPlan.dailyTheme) }
    var tradingWindow by remember(activeCode, dayPlan.tradingPostWindow) { mutableStateOf(dayPlan.tradingPostWindow) }
    var lunchShifts by remember(activeCode, dayPlan.lunchShiftPlan) { mutableStateOf(dayPlan.lunchShiftPlan) }
    var rangeFocus by remember(activeCode, dayPlan.rangeRelayFocus) { mutableStateOf(dayPlan.rangeRelayFocus) }
    var notes by remember(activeCode, dayPlan.specialNotes) { mutableStateOf(dayPlan.specialNotes) }

    var denGroup by remember { mutableStateOf("") }
    var walker1 by remember { mutableStateOf("") }
    var walker2 by remember { mutableStateOf("") }
    var colorBand by remember { mutableStateOf("Gold") }
    var walkerYpt by remember { mutableStateOf(true) }

    BentoCard {
        SectionHeaderRow(
            title = "5-Day (Mon–Fri) Master Den-Walker & Camp Crier",
            subtitle = "Per-day themes, 2-deep Den Walkers, Trading Post, lunch shifts & 1-page Camp Crier staff briefing PDF",
            trailing = {
                StatusPill(
                    label = "${CampWeekday.shortLabel(activeCode)} • ${dayPlan.denWalkerAssignments.size} Dens",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CampWeekday.ordered.forEach { code ->
                val d = week.planFor(code)
                FilterChip(
                    selected = activeCode == code,
                    onClick = {
                        onUpdateState(state.copy(dayCampWeekPlan = week.copy(activeDayCode = code)))
                    },
                    label = {
                        Text("${CampWeekday.shortLabel(code)}${if (d.dailyTheme.isNotBlank()) " ✓" else ""}")
                    },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = campTitle,
            onValueChange = { campTitle = it },
            label = { Text("Camp Program Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = theme,
            onValueChange = { theme = it },
            label = { Text("${CampWeekday.fullLabel(activeCode)} Daily Theme (e.g. Frontier Pioneers)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = tradingWindow,
                onValueChange = { tradingWindow = it },
                label = { Text("Trading Post") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = lunchShifts,
                onValueChange = { lunchShifts = it },
                label = { Text("Lunch Shifts") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = rangeFocus,
            onValueChange = { rangeFocus = it },
            label = { Text("Range Relays (Archery / BB / Slingshot)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Morning Staff Circle / Special Notes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val savedDay = dayPlan.copy(
                        dailyTheme = theme.trim(),
                        tradingPostWindow = tradingWindow.trim(),
                        lunchShiftPlan = lunchShifts.trim(),
                        rangeRelayFocus = rangeFocus.trim(),
                        specialNotes = V1800CommandSuite.scrubZeroYouthPiiText(notes),
                    )
                    val nextWeek = V1830CommandSuite.upsertDayPlan(
                        week.copy(campTitle = campTitle.trim().ifBlank { "Frontier District Day Camp" }),
                        savedDay,
                    )
                    onUpdateState(state.copy(dayCampWeekPlan = nextWeek))
                    onShowToast("Saved ${CampWeekday.fullLabel(activeCode)} camp plan ✓")
                }
            ) {
                Text("💾 Save ${CampWeekday.shortLabel(activeCode)} Plan")
            }
            OutlinedButton(
                onClick = {
                    val pdf = V1830CommandSuite.generateDailyCampCrierBriefingPdf(context, state, activeCode)
                    shareV1830Pdf(
                        context = context,
                        file = pdf,
                        subject = "Camp Crier — ${CampWeekday.fullLabel(activeCode)} Staff Briefing",
                        bodyText = "Attached: 1-Page Daily Camp Crier Staff Morning Briefing (${CampWeekday.fullLabel(activeCode)}).",
                        chooserTitle = "Share 1-Page Camp Crier PDF",
                        onError = onShowToast,
                    )
                }
            ) {
                Text("📰 1-Page Camp Crier PDF")
            }
            OutlinedButton(
                onClick = {
                    val pdf = V1830CommandSuite.generate5DayMasterCampMatrixPdf(context, state)
                    shareV1830Pdf(
                        context = context,
                        file = pdf,
                        subject = "5-Day (Mon–Fri) Master Day Camp Matrix",
                        bodyText = "Attached: 5-Day Master Den-Walker & Daily Theme Rotation Matrix.",
                        chooserTitle = "Share 5-Day Master Matrix PDF",
                        onError = onShowToast,
                    )
                }
            ) {
                Text("🗓️ 5-Day Matrix PDF")
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 10.dp))
        Text(
            "2-Deep Den Walkers for ${CampWeekday.fullLabel(activeCode)} (Zero Youth PII)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = denGroup,
                onValueChange = { denGroup = it },
                label = { Text("Den Group (e.g. Den 1 Wolves)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = colorBand,
                onValueChange = { colorBand = it },
                label = { Text("Band Color") },
                singleLine = true,
                modifier = Modifier.weight(0.7f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = walker1,
                onValueChange = { walker1 = it },
                label = { Text("Lead Adult Den Walker") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = walker2,
                onValueChange = { walker2 = it },
                label = { Text("2nd Adult Partner") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = walkerYpt, onCheckedChange = { walkerYpt = it })
                Text("YPT Verified ✓", style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val cleanDen = V1800CommandSuite.scrubZeroYouthPiiText(denGroup)
                    val cleanW1 = walker1.trim()
                    if (cleanDen.isBlank() || cleanW1.isBlank()) {
                        onShowToast("Enter Den Group and Lead Adult Den Walker")
                        return@Button
                    }
                    val added = DenWalkerAssignment(
                        id = "dw-${System.currentTimeMillis()}",
                        denGroupLabel = cleanDen,
                        walkerAdultName = cleanW1,
                        twoDeepPartnerName = walker2.trim(),
                        yptVerified = walkerYpt,
                        colorBand = colorBand.trim().ifBlank { "Gold" },
                    )
                    val nextDay = dayPlan.copy(denWalkerAssignments = dayPlan.denWalkerAssignments + added)
                    onUpdateState(state.copy(dayCampWeekPlan = V1830CommandSuite.upsertDayPlan(week, nextDay)))
                    denGroup = ""
                    walker1 = ""
                    walker2 = ""
                    onShowToast("Assigned Den Walker for $cleanDen ✓")
                }
            ) {
                Text("+ Assign Den Walker")
            }
        }

        dayPlan.denWalkerAssignments.forEach { w ->
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${w.denGroupLabel} [${w.colorBand}]",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val p2 = if (w.twoDeepPartnerName.isNotBlank()) " + ${w.twoDeepPartnerName}" else " (Add 2nd adult)"
                        Text(
                            "${w.walkerAdultName}$p2 • ${if (w.yptVerified) "YPT ✓" else "Verify YPT"}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    TextButton(
                        onClick = {
                            val nextDay = dayPlan.copy(
                                denWalkerAssignments = dayPlan.denWalkerAssignments.filterNot { it.id == w.id }
                            )
                            onUpdateState(state.copy(dayCampWeekPlan = V1830CommandSuite.upsertDayPlan(week, nextDay)))
                        }
                    ) {
                        Text("✕")
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. ZERO-PII DAILY DEN HEADCOUNT PARITY & HEALTH-OFFICER RELEASE AUDIT
// =========================================================================

@Composable
fun V1830DailyDenHeadcountParityCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val activeCode = state.dayCampWeekPlan.activeDayCode
    val parity = remember(state.dayCampParityLogs, activeCode) {
        V1830CommandSuite.evaluateDailyDenParity(state.dayCampParityLogs, activeCode)
    }

    var denLab by remember { mutableStateOf("") }
    var amYouth by remember { mutableStateOf("12") }
    var amAdults by remember { mutableStateOf("2") }
    var earlyYouth by remember { mutableStateOf("0") }
    var earlyNote by remember { mutableStateOf("") }
    var pmYouth by remember { mutableStateOf("12") }

    BentoCard {
        SectionHeaderRow(
            title = "Zero-PII Daily Den Headcount Parity Audit",
            subtitle = "Verifies Morning Check-In == Early Release + Afternoon Dismissal per Den/Pack (Zero Youth PII)",
            trailing = {
                StatusPill(label = parity.statusBadge, tone = parity.tone)
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CampWeekday.ordered.forEach { code ->
                FilterChip(
                    selected = activeCode == code,
                    onClick = {
                        onUpdateState(state.copy(dayCampWeekPlan = state.dayCampWeekPlan.copy(activeDayCode = code)))
                    },
                    label = { Text(CampWeekday.shortLabel(code)) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = denLab,
            onValueChange = { denLab = it },
            label = { Text("Den or Pack Group (e.g. Den 2 Bears • Pack 412)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = amYouth,
                onValueChange = { amYouth = it },
                label = { Text("AM Youth") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = amAdults,
                onValueChange = { amAdults = it },
                label = { Text("AM Adults") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = earlyYouth,
                onValueChange = { earlyYouth = it },
                label = { Text("Early Out") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = pmYouth,
                onValueChange = { pmYouth = it },
                label = { Text("PM Out") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = earlyNote,
            onValueChange = { earlyNote = it },
            label = { Text("Early-Release Timestamp Note (No youth names — e.g. 1:30 PM Parent Handoff @ HQ)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val cleanDen = V1800CommandSuite.scrubZeroYouthPiiText(denLab)
                    if (cleanDen.isBlank()) {
                        onShowToast("Enter a Den or Pack label (Zero Youth PII)")
                        return@Button
                    }
                    val amY = (amYouth.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val amA = (amAdults.toIntOrNull() ?: 2).coerceAtLeast(0)
                    val erY = (earlyYouth.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val pmY = (pmYouth.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val rec = DailyDenParityRecord(
                        id = "par-${System.currentTimeMillis()}",
                        dayCode = activeCode,
                        denOrPackLabel = cleanDen,
                        morningYouthCount = amY,
                        morningAdultCount = amA,
                        earlyReleaseYouthCount = erY,
                        earlyReleaseLogNote = V1800CommandSuite.scrubZeroYouthPiiText(earlyNote),
                        afternoonDismissedYouthCount = pmY,
                        afternoonAdultsPresent = amA,
                        healthOfficerVerified = erY == 0 || earlyNote.isNotBlank(),
                        updatedAtLabel = V1830CommandSuite.nowClockLabel(),
                    )
                    val filtered = state.dayCampParityLogs.filterNot {
                        it.dayCode.equals(activeCode, ignoreCase = true) &&
                            it.denOrPackLabel.equals(cleanDen, ignoreCase = true)
                    }
                    onUpdateState(state.copy(dayCampParityLogs = listOf(rec) + filtered))
                    denLab = ""
                    earlyNote = ""
                    onShowToast("Saved ${CampWeekday.shortLabel(activeCode)} parity for $cleanDen ✓")
                }
            ) {
                Text("+ Save Den Parity")
            }
            OutlinedButton(
                onClick = {
                    val pdf = V1830CommandSuite.generateDailyDenParityAuditPdf(context, state, activeCode)
                    shareV1830Pdf(
                        context = context,
                        file = pdf,
                        subject = "Daily Den Headcount Parity Audit (${CampWeekday.fullLabel(activeCode)})",
                        bodyText = "Attached: Zero-PII Daily Den Headcount Parity & Health-Officer Release Audit.",
                        chooserTitle = "Share Den Parity Audit PDF",
                        onError = onShowToast,
                    )
                }
            ) {
                Text("🖨️ Parity Audit PDF")
            }
        }

        parity.records.forEach { r ->
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(r.denOrPackLabel, fontWeight = FontWeight.Bold)
                        StatusPill(
                            label = if (r.isParityMatched) "Matched (${r.expectedAfternoonYouth}Y ✓)" else "Diff ${r.youthVariance}",
                            tone = if (r.isParityMatched) HorizonVerdictTone.GOOD else HorizonVerdictTone.URGENT,
                        )
                    }
                    Text(
                        "AM: ${r.morningYouthCount}Y/${r.morningAdultCount}A • Early Out: ${r.earlyReleaseYouthCount}Y • PM Dismissed: ${r.afternoonDismissedYouthCount}/${r.expectedAfternoonYouth}Y",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (r.earlyReleaseLogNote.isNotBlank()) {
                        Text("Health Lodge Note: ${r.earlyReleaseLogNote}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                val next = state.dayCampParityLogs.map {
                                    if (it.id == r.id) {
                                        it.copy(
                                            afternoonDismissedYouthCount = it.expectedAfternoonYouth,
                                            updatedAtLabel = V1830CommandSuite.nowClockLabel(),
                                        )
                                    } else it
                                }
                                onUpdateState(state.copy(dayCampParityLogs = next))
                                onShowToast("${r.denOrPackLabel} afternoon dismissal matched ✓")
                            }
                        ) {
                            Text("✓ Match PM Dismissal (${r.expectedAfternoonYouth}Y)")
                        }
                        TextButton(
                            onClick = {
                                onUpdateState(
                                    state.copy(dayCampParityLogs = state.dayCampParityLogs.filterNot { it.id == r.id })
                                )
                            }
                        ) {
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. LIVE HEAT-INDEX HYDRATION BELL & MANDATORY SHADE/WATER-BREAK TIMER
// =========================================================================

@Composable
fun V1830HeatIndexHydrationBellCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val cfg = state.hydrationBellConfig
    val eval = remember(cfg.observedTempF, cfg.observedHumidityPct) {
        V1830CommandSuite.evaluateHeatIndexHydrationTier(cfg.observedTempF, cfg.observedHumidityPct)
    }

    var tempInput by remember(cfg.observedTempF) { mutableStateOf(cfg.observedTempF.toString()) }
    var humInput by remember(cfg.observedHumidityPct) { mutableStateOf(cfg.observedHumidityPct.toString()) }
    var stationsInput by remember(cfg.waterStationsNote) { mutableStateOf(cfg.waterStationsNote) }
    var timerRunning by remember { mutableStateOf(false) }
    var remainingSec by remember(cfg.intervalMinutes) { mutableIntStateOf(cfg.intervalMinutes * 60) }

    LaunchedEffect(timerRunning, cfg.intervalMinutes) {
        while (timerRunning) {
            delay(1000L)
            if (remainingSec > 1) {
                remainingSec -= 1
            } else {
                playHydrationChimeTone()
                val speech = V1830CommandSuite.buildHydrationBellPaCallout(state.hydrationBellConfig)
                PixelPaVoiceAnnouncer.speak(context, speech)
                val updatedCfg = V1830CommandSuite.ringHydrationBellAndRecord(state.hydrationBellConfig)
                onUpdateState(state.copy(hydrationBellConfig = updatedCfg))
                remainingSec = state.hydrationBellConfig.intervalMinutes * 60
                onShowToast("💧 Mandatory Hydration & Shade-Break Bell Rang!")
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "Live Heat-Index Hydration & Shade-Break Bell",
            subtitle = "NOAA Heat-Index GTSS tiers (80°F Caution • 90°F Amber • 95°F+ Red) + automated 30m water-break PA chime",
            trailing = {
                StatusPill(label = "HI ${eval.heatIndexF}°F", tone = eval.tone)
            },
        )

        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(10.dp)) {
                Text(eval.badge, fontWeight = FontWeight.Bold)
                Text(eval.gtssDirective, style = MaterialTheme.typography.bodySmall)
                if (cfg.lastBellRangAtLabel.isNotBlank()) {
                    Text(
                        "Bells Rang Today: ${cfg.bellsLoggedToday} (Last @ ${cfg.lastBellRangAtLabel})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = tempInput,
                onValueChange = { tempInput = it },
                label = { Text("Temp °F") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = humInput,
                onValueChange = { humInput = it },
                label = { Text("Humidity %") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val t = (tempInput.toIntOrNull() ?: 82).coerceIn(-10, 125)
                    val h = (humInput.toIntOrNull() ?: 55).coerceIn(5, 100)
                    val nextEval = V1830CommandSuite.evaluateHeatIndexHydrationTier(t, h)
                    onUpdateState(
                        state.copy(
                            hydrationBellConfig = cfg.copy(
                                observedTempF = t,
                                observedHumidityPct = h,
                                intervalMinutes = nextEval.recommendedIntervalMin,
                                shadeBreakMinutes = nextEval.mandatoryShadeMin,
                                waterStationsNote = stationsInput.trim().ifBlank { cfg.waterStationsNote },
                            )
                        )
                    )
                    remainingSec = nextEval.recommendedIntervalMin * 60
                    onShowToast("Heat Index ${nextEval.heatIndexF}°F → ${nextEval.recommendedIntervalMin}m bell cadence")
                },
                modifier = Modifier.align(Alignment.CenterVertically),
            ) {
                Text("Apply HI")
            }
        }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = stationsInput,
            onValueChange = { stationsInput = it },
            label = { Text("Water Igloo & Shade Stations") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))
        val mins = remainingSec / 60
        val secs = remainingSec % 60
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    playHydrationChimeTone()
                    val updated = cfg.copy(waterStationsNote = stationsInput.trim().ifBlank { cfg.waterStationsNote })
                    val speech = V1830CommandSuite.buildHydrationBellPaCallout(updated)
                    PixelPaVoiceAnnouncer.speak(context, speech)
                    onUpdateState(state.copy(hydrationBellConfig = V1830CommandSuite.ringHydrationBellAndRecord(updated)))
                    remainingSec = updated.intervalMinutes * 60
                    onShowToast("💧 Rang Hydration Bell + Bluetooth PA Callout ✓")
                }
            ) {
                Text("💧 Ring Hydration Bell + PA Now")
            }
            OutlinedButton(
                onClick = { timerRunning = !timerRunning }
            ) {
                Text(
                    if (timerRunning) "⏸ Pause %02d:%02d".format(mins, secs)
                    else "▶ Auto ${cfg.intervalMinutes}m Timer (%02d:%02d)".format(mins, secs)
                )
            }
        }
    }
}

// =========================================================================
// 4. 5-DAY CRAFT KIT, RANGE AMMO & SUPPLY DAILY RATIONING TRACKER
// =========================================================================

@Composable
fun V1830FiveDaySupplyRationingCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val activeCode = state.dayCampWeekPlan.activeDayCode
    val evaluated = remember(state.campSupplyRations, activeCode) {
        V1830CommandSuite.evaluateWeeklySupplyRations(state.campSupplyRations, activeCode)
    }

    var itemName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SupplyRationCategory.CRAFT_KITS) }
    var unitMeasure by remember { mutableStateOf("kits") }
    var totalStock by remember { mutableStateOf("100") }

    BentoCard {
        SectionHeaderRow(
            title = "5-Day Craft Kit & Range Ammo Rationing",
            subtitle = "Splits consumables Mon–Fri & warns on early-week overburn so Thu/Fri campers never run short",
            trailing = {
                StatusPill(
                    label = "${state.campSupplyRations.size} Rationed",
                    tone = if (evaluated.any { it.isEarlyWeekOverburn }) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SupplyRationCategory.ordered.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(SupplyRationCategory.label(cat)) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = itemName,
                onValueChange = { itemName = it },
                label = { Text("Consumable (e.g. Copperhead BBs / Leather Kits)") },
                singleLine = true,
                modifier = Modifier.weight(1.4f),
            )
            OutlinedTextField(
                value = totalStock,
                onValueChange = { totalStock = it },
                label = { Text("Week Qty") },
                singleLine = true,
                modifier = Modifier.weight(0.7f),
            )
            OutlinedTextField(
                value = unitMeasure,
                onValueChange = { unitMeasure = it },
                label = { Text("Unit") },
                singleLine = true,
                modifier = Modifier.weight(0.6f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                val clean = itemName.trim()
                val qty = (totalStock.toIntOrNull() ?: 0).coerceAtLeast(1)
                if (clean.isBlank()) {
                    onShowToast("Enter a craft kit, range target, or supply name")
                    return@Button
                }
                val item = DailySupplyRationItem(
                    id = "rat-${System.currentTimeMillis()}",
                    itemName = clean,
                    category = category,
                    unitOfMeasure = unitMeasure.trim().ifBlank { "pcs" },
                    totalWeekStock = qty,
                )
                onUpdateState(state.copy(campSupplyRations = listOf(item) + state.campSupplyRations))
                itemName = ""
                onShowToast("Added $clean (${qty / 5}/day Mon–Fri ration) ✓")
            }
        ) {
            Text("+ Add 5-Day Rationed Supply")
        }

        evaluated.forEach { row ->
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(row.item.itemName, fontWeight = FontWeight.Bold)
                        StatusPill(label = row.statusBadge, tone = row.tone)
                    }
                    Text(
                        "Week Stock: ${row.item.totalWeekStock} ${row.item.unitOfMeasure} • Used: ${row.consumedTotal} • Left: ${row.remainingStock} (Safe Future/Day: ${row.safeRemainingPerFutureDay})",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CampWeekday.ordered.forEach { d ->
                            val used = row.item.consumedByDay[d] ?: 0
                            OutlinedButton(
                                onClick = {
                                    val nextUsed = used + (row.baseDailyAllowance / 2).coerceAtLeast(1)
                                    val updatedList = state.campSupplyRations.map {
                                        if (it.id == row.item.id) V1830CommandSuite.recordDailyRationUsage(it, d, nextUsed) else it
                                    }
                                    onUpdateState(state.copy(campSupplyRations = updatedList))
                                }
                            ) {
                                Text("${CampWeekday.shortLabel(d)}: $used/${row.baseDailyAllowance}")
                            }
                        }
                        TextButton(
                            onClick = {
                                onUpdateState(
                                    state.copy(campSupplyRations = state.campSupplyRations.filterNot { it.id == row.item.id })
                                )
                            }
                        ) {
                            Text("✕")
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 5. SCOUTING AMERICA NCAP SHORT-TERM CAMP READINESS VAULT (EXT. 1218 & 1225)
// =========================================================================

@Composable
fun V1830NcapShortTermCampVaultCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val cfg = state.ncapReadiness
    val summary = remember(cfg) { V1830CommandSuite.evaluateNcapReadiness(cfg) }

    var stcaName by remember(cfg.stcaLeadName) { mutableStateOf(cfg.stcaLeadName) }
    var stcaCert by remember(cfg.stcaCertNumber) { mutableStateOf(cfg.stcaCertNumber) }
    var stcaExp by remember(cfg.stcaExpiresDate) { mutableStateOf(cfg.stcaExpiresDate) }
    var healthName by remember(cfg.campHealthOfficerName) { mutableStateOf(cfg.campHealthOfficerName) }
    var healthCred by remember(cfg.healthOfficerCredential) { mutableStateOf(cfg.healthOfficerCredential) }
    var rangeLeads by remember(cfg.rangeDirectorSummary) { mutableStateOf(cfg.rangeDirectorSummary) }
    var planNotes by remember(cfg.writtenPlanNotes) { mutableStateOf(cfg.writtenPlanNotes) }

    BentoCard {
        SectionHeaderRow(
            title = "Scouting America NCAP Short-Term Camp Vault",
            subtitle = "STCA_5YR, Camp Health Officer, Range SOPs & 10-point NCAP authorization packet (Cole ext. 1218 • Andrew ext. 1225)",
            trailing = {
                StatusPill(label = "${summary.completedStandards}/${summary.totalStandards} NCAP", tone = summary.tone)
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NcapAuthStatus.ordered.forEach { stCode ->
                FilterChip(
                    selected = cfg.councilAuthorizationStatus == stCode,
                    onClick = {
                        onUpdateState(state.copy(ncapReadiness = cfg.copy(councilAuthorizationStatus = stCode)))
                    },
                    label = { Text(NcapAuthStatus.label(stCode)) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = stcaName,
                onValueChange = { stcaName = it },
                label = { Text("STCA / Camp Director (SQ-403)") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
            OutlinedTextField(
                value = stcaCert,
                onValueChange = { stcaCert = it },
                label = { Text("STCA Cert #") },
                singleLine = true,
                modifier = Modifier.weight(0.8f),
            )
            OutlinedTextField(
                value = stcaExp,
                onValueChange = { stcaExp = it },
                label = { Text("Expires") },
                singleLine = true,
                modifier = Modifier.weight(0.8f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = healthName,
                onValueChange = { healthName = it },
                label = { Text("Camp Health Officer (HS-503)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = healthCred,
                onValueChange = { healthCred = it },
                label = { Text("EMT / RN / WFA Credential") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = rangeLeads,
            onValueChange = { rangeLeads = it },
            label = { Text("Shooting Sports Rangemasters & 1:8 Ratio Summary (PS-214)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = planNotes,
            onValueChange = { planNotes = it },
            label = { Text("Written Camp Plan & Site Notes (Zero Youth PII)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val updated = cfg.copy(
                        stcaLeadName = stcaName.trim(),
                        stcaCertNumber = stcaCert.trim(),
                        stcaExpiresDate = stcaExp.trim(),
                        campHealthOfficerName = healthName.trim(),
                        healthOfficerCredential = healthCred.trim(),
                        rangeDirectorSummary = rangeLeads.trim(),
                        writtenPlanNotes = V1800CommandSuite.scrubZeroYouthPiiText(planNotes),
                    )
                    onUpdateState(state.copy(ncapReadiness = updated))
                    onShowToast("Saved NCAP Short-Term Camp Readiness Vault ✓")
                }
            ) {
                Text("💾 Save NCAP Roster")
            }
            OutlinedButton(
                onClick = {
                    val pdf = V1830CommandSuite.generateNcapReadinessPacketPdf(context, state)
                    val coleEmail = state.leadershipContacts.firstOrNull { it.id == "hmc-camping-support" }?.email.orEmpty()
                    val andrewEmail = state.leadershipContacts.firstOrNull { it.id == "hmc-ceo" }?.email.orEmpty()
                    val recipients = listOf(coleEmail, andrewEmail).filter { it.isNotBlank() }.toTypedArray()
                    shareV1830Pdf(
                        context = context,
                        file = pdf,
                        subject = "[Frontier District] NCAP Short-Term & Day Camp Readiness Packet",
                        bodyText = V1830CommandSuite.buildNcapCouncilEmailBody(state),
                        chooserTitle = "Send NCAP Readiness Packet PDF (ext. 1218 / 1225)",
                        toEmails = recipients,
                        onError = onShowToast,
                    )
                }
            ) {
                Text("📤 Share NCAP Packet PDF (1218 / 1225)")
            }
        }

        Spacer(Modifier.height(8.dp))
        val checkedSet = cfg.checkedStandardIds.toSet()
        V1830CommandSuite.NCAP_SHORT_TERM_STANDARDS.forEach { stItem ->
            val isDone = stItem.id in checkedSet
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = isDone,
                    onCheckedChange = { checked ->
                        val nextIds = if (checked) (checkedSet + stItem.id).toList() else (checkedSet - stItem.id).toList()
                        onUpdateState(state.copy(ncapReadiness = cfg.copy(checkedStandardIds = nextIds)))
                    },
                )
                Column(Modifier.padding(vertical = 2.dp)) {
                    Text("${stItem.code} • ${stItem.title}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text(stItem.detail, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
