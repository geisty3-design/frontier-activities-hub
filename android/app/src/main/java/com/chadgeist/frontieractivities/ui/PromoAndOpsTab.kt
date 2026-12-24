package com.chadgeist.frontieractivities.ui

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.*
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.CoralUrgent
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.EventTimerNotificationHelper
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.PdfExporter
import com.chadgeist.frontieractivities.util.QrCodeGenerator
import com.chadgeist.frontieractivities.util.V300FieldSuite
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun PromoAndOpsTab(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    initialSection: String? = null,
    onConsumeInitialSection: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    var section by remember { mutableStateOf("PROMO") }

    LaunchedEffect(initialSection) {
        if (!initialSection.isNullOrBlank()) {
            section = initialSection
            onConsumeInitialSection()
        }
    }

    // Live ticker for First Aid Meet problem stopwatch & 30-min Weather Hold banner
    var stopwatchRunning by remember { mutableStateOf(false) }
    var remainingSec by remember(state.firstAidMeet.problemDurationSec) {
        mutableIntStateOf(state.firstAidMeet.problemDurationSec)
    }
    var nowTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Sync Pixel Lock-Screen Live Chronometer Notification for First Aid Meet
    LaunchedEffect(stopwatchRunning, state.firstAidMeet.stationName, state.firstAidMeet.activeScenarioTitle) {
        if (stopwatchRunning && remainingSec > 0) {
            EventTimerNotificationHelper.postFirstAidProblemCountdown(
                context = context,
                stationName = state.firstAidMeet.stationName,
                scenarioTitle = state.firstAidMeet.activeScenarioTitle,
                remainingSec = remainingSec,
            )
        } else {
            EventTimerNotificationHelper.cancelFirstAidProblemCountdown(context)
        }
    }

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (remainingSec == 120 || remainingSec == 0) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            if (remainingSec <= 0) {
                stopwatchRunning = false
                EventTimerNotificationHelper.cancelFirstAidProblemCountdown(context)
            }
        }
    }

    LaunchedEffect(state.derbyAndCheckIn.lastWeatherHoldEpochMs) {
        EventTimerNotificationHelper.syncWeatherHoldNotification(
            context,
            state.derbyAndCheckIn.lastWeatherHoldEpochMs,
        )
        while (state.derbyAndCheckIn.lastWeatherHoldEpochMs > 0L) {
            nowTickMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val activeWeatherHold = ActivitiesDomainLogic.formatActiveWeatherHold(
        state.derbyAndCheckIn.lastWeatherHoldEpochMs,
        nowTickMs,
    )

    val yearActivities = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }
    val multiStandings = remember(state.firstAidMeet) {
        ActivitiesDomainLogic.computeMultiStationStandings(state.firstAidMeet)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        PhotographicStageCard(
            photoResId = R.drawable.photo_klondike_sled,
            eyebrow = "Ambassador Promo & Event-Day HQ",
            title = "Attendance Drive & Field Command",
            subtitle = activeWeatherHold
                ?: "Ambassador promos • Multi-Judge First Aid QR • Pinewood Derby MC • Day Camp & Totes",
            stats = listOf(
                "Promos Active" to "${yearActivities.count { it.promoStage != PromoStage.NOT_STARTED }}/${yearActivities.size}",
                "Ranked Patrols" to "${multiStandings.size}",
                "Cars Passed" to "${state.derbyAndCheckIn.carsPassedInspection}",
                "Gear Totes" to "${state.gearTotes.size}",
            ),
        )

        if (activeWeatherHold != null) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activeWeatherHold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    derbyAndCheckIn = state.derbyAndCheckIn.copy(lastWeatherHoldEpochMs = 0L)
                                )
                            )
                            EventTimerNotificationHelper.syncWeatherHoldNotification(context, 0L)
                            onShowToast("Cleared 30m Weather Hold")
                        },
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        // 5-mode segmented sub-navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "PROMO" to "Ambassador Promo",
                "FIRST_AID" to "First Aid Judge",
                "DERBY" to "Pinewood & Check-In",
                "DAY_CAMP" to "Day Camp Ops",
                "TOTES" to "Gear & Totes",
            ).forEach { (k, lbl) ->
                FilterChip(
                    selected = section == k,
                    onClick = { section = k },
                    label = { Text(lbl, fontWeight = FontWeight.SemiBold) },
                )
            }
        }

        when (section) {
            "PROMO" -> AmbassadorPromoSection(
                state = state,
                activities = yearActivities,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )

            "FIRST_AID" -> FirstAidJudgeSection(
                state = state,
                stopwatchRunning = stopwatchRunning,
                remainingSec = remainingSec,
                multiStandings = multiStandings,
                onToggleRun = { stopwatchRunning = !stopwatchRunning },
                onResetClock = { newDur ->
                    stopwatchRunning = false
                    remainingSec = newDur
                    EventTimerNotificationHelper.cancelFirstAidProblemCountdown(context)
                },
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )

            "DERBY" -> DerbyAndCheckInSection(
                state = state,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )

            "DAY_CAMP" -> DayCampOpsSection(
                state = state,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )

            "TOTES" -> GearTotesSection(
                state = state,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )
        }
    }
}

@Composable
private fun AmbassadorPromoSection(
    state: ActivitiesHubState,
    activities: List<DistrictActivity>,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val ambassador = state.leadershipContacts.firstOrNull { it.id == "district-ambassador" }
    var qrPreviewActivity by remember { mutableStateOf<DistrictActivity?>(null) }

    BentoCard {
        SectionHeaderRow(
            title = "District Ambassador Attendance Pipeline",
            subtitle = ambassador?.personName?.takeIf { it.isNotBlank() }
                ?.let { "Partnering with District Ambassador $it to promote & drive unit attendance." }
                ?: "Advance promo stages, share ready-to-post blurbs & export unregistered unit nudge lists.",
        )

        activities.forEach { act ->
            val tone = when (act.promoStage) {
                PromoStage.ANNOUNCED_AT_RT, PromoStage.FINAL_PUSH -> HorizonVerdictTone.GOOD
                PromoStage.DRAFT_READY, PromoStage.SENT_TO_AMBASSADOR -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.NEUTRAL
            }
            val blurb = ActivitiesDomainLogic.buildAmbassadorPromoBlurb(act, state.profile.districtName)
            val regCount = act.unitParticipation.values.count {
                it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(act.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${act.targetDate.ifBlank { "Date TBD" }} • $regCount Frontier unit(s) reg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            label = PromoStage.label(act.promoStage),
                            tone = tone,
                            onClick = {
                                val nextStage = PromoStage.next(act.promoStage)
                                onUpdateState(
                                    state.copy(
                                        activities = state.activities.map {
                                            if (it.id == act.id) it.copy(promoStage = nextStage) else it
                                        }
                                    )
                                )
                            },
                        )
                    }

                    OutlinedTextField(
                        value = act.promoNotes,
                        onValueChange = { note ->
                            onUpdateState(
                                state.copy(
                                    activities = state.activities.map {
                                        if (it.id == act.id) it.copy(promoNotes = note) else it
                                    }
                                )
                            )
                        },
                        label = { Text("Promo Hook / Flyer Callout") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                FieldIntents.sharePlainText(
                                    context = context,
                                    subject = "${state.profile.districtName}: ${act.title}",
                                    body = blurb,
                                )
                            },
                        ) {
                            Text("Share to Ambassador")
                        }
                        FilledTonalButton(
                            onClick = {
                                val nudge = ActivitiesDomainLogic.buildUnitsToNudgeBrief(act, state.frontierUnits)
                                FieldIntents.copyToClipboard(context, "Units to Nudge", nudge)
                                onShowToast("Copied unregistered units nudge list")
                            },
                        ) {
                            Text("Copy Nudge List")
                        }
                        AssistChip(
                            onClick = { qrPreviewActivity = act },
                            label = { Text("Tabletop QR") },
                        )
                    }
                }
            }
        }
    }

    if (qrPreviewActivity != null) {
        val target = qrPreviewActivity!!
        val payload = target.registrationUrl.ifBlank {
            "Frontier District: ${target.title} (${target.targetDate.ifBlank { "TBA" }})"
        }
        val qrBitmap = remember(payload) { QrCodeGenerator.renderBitmap(payload, 360) }
        AlertDialog(
            onDismissRequest = { qrPreviewActivity = null },
            title = { Text("${target.title} • Roundtable QR") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Registration QR Code",
                        modifier = Modifier.size(220.dp),
                    )
                    Text(
                        text = payload,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { qrPreviewActivity = null }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun FirstAidJudgeSection(
    state: ActivitiesHubState,
    stopwatchRunning: Boolean,
    remainingSec: Int,
    multiStandings: List<MultiStationPatrolStanding>,
    onToggleRun: () -> Unit,
    onResetClock: (Int) -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val fa = state.firstAidMeet

    var unitInput by remember { mutableStateOf("Troop ") }
    var patrolInput by remember { mutableStateOf("") }
    var safetyScore by remember { mutableFloatStateOf(16f) }
    var skillScore by remember { mutableFloatStateOf(32f) }
    var teamScore by remember { mutableFloatStateOf(16f) }
    var emsScore by remember { mutableFloatStateOf(16f) }
    var judgeNotes by remember { mutableStateOf("") }
    var showStationQrDialog by remember { mutableStateOf(false) }
    var showImportQrDialog by remember { mutableStateOf(false) }
    var showCameraJudgeQrScanner by remember { mutableStateOf(false) }
    var showScenariosDrawer by remember { mutableStateOf(false) }

    val mins = remainingSec / 60
    val secs = remainingSec % 60
    val clockColor = when {
        remainingSec <= 120 -> CoralUrgent
        stopwatchRunning -> EmeraldAccent
        else -> Copper400
    }

    BentoCard {
        SectionHeaderRow(
            title = "Scouts BSA First Aid Meet Clock (${fa.stationName})",
            subtitle = "Pins live countdown to Pixel lock screen; haptic pulse at 2:00 & 0:00.",
            trailing = {
                AssistChip(
                    onClick = { showScenariosDrawer = !showScenariosDrawer },
                    label = { Text(if (showScenariosDrawer) "Hide 12 Scenarios" else "12 Scenarios") },
                )
            },
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Station 1", "Station 2", "Station 3", "Station 4", "Station 5").forEach { st ->
                FilterChip(
                    selected = fa.stationName == st,
                    onClick = { onUpdateState(state.copy(firstAidMeet = fa.copy(stationName = st))) },
                    label = { Text(st) },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = clockColor,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onToggleRun) {
                        Text(if (stopwatchRunning) "Pause" else "Start Problem")
                    }
                    FilledTonalButton(onClick = { onResetClock(fa.problemDurationSec) }) {
                        Text("Reset")
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(600 to "10m", 720 to "12m", 900 to "15m", 1200 to "20m").forEach { (secVal, lbl) ->
                        FilterChip(
                            selected = fa.problemDurationSec == secVal,
                            onClick = {
                                onUpdateState(state.copy(firstAidMeet = fa.copy(problemDurationSec = secVal)))
                                onResetClock(secVal)
                            },
                            label = { Text(lbl) },
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            fa.scenarios.forEach { sc ->
                FilterChip(
                    selected = fa.activeScenarioTitle == sc,
                    onClick = {
                        onUpdateState(state.copy(firstAidMeet = fa.copy(activeScenarioTitle = sc)))
                    },
                    label = { Text(sc) },
                )
            }
        }
    }

    // 12 Turnkey Scouts BSA Medical Scenarios & Printable Victim Moulage Cards
    if (showScenariosDrawer) {
        val library = state.medicalScenarios.ifEmpty { V300FieldSuite.defaultMedicalScenarios() }
        BentoCard {
            SectionHeaderRow(
                title = "12 Sealed Scouts BSA Scenarios & Moulage Cards",
                subtitle = "Tap 'Use Scenario' to load onto ${fa.stationName} or print 1-page Victim Moulage + Judge Rubric PDFs.",
            )
            library.forEach { sc ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(sc.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(sc.prompt, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "Moulage: ${sc.moulage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Copper400,
                        )
                        Text(
                            text = "Supplies: ${sc.supplies}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val updatedList = if (fa.scenarios.contains(sc.title)) fa.scenarios else fa.scenarios + sc.title
                                    onUpdateState(
                                        state.copy(
                                            firstAidMeet = fa.copy(
                                                activeScenarioTitle = sc.title,
                                                scenarios = updatedList,
                                            )
                                        )
                                    )
                                    onShowToast("Loaded ${sc.title} onto ${fa.stationName}")
                                },
                            ) {
                                Text("Use Scenario")
                            }
                            FilledTonalButton(
                                onClick = {
                                    PdfExporter.shareOnePageBriefPdf(
                                        context = context,
                                        fileNameStem = "frontier-scenario-${sc.id}",
                                        eyebrow = "${state.profile.districtName} • Sealed First Aid Meet Packet",
                                        headline = sc.title,
                                        subhead = "Victim Moulage Staging & 100-Point Judge Key",
                                        bodyText = V300FieldSuite.buildScenarioJudgePdfBody(sc),
                                    ).onFailure { onShowToast("Could not export Scenario PDF") }
                                },
                            ) {
                                Text("1-Page Moulage PDF")
                            }
                        }
                    }
                }
            }
        }
    }

    // 100-Pt Zero-PII Patrol Scorecard
    BentoCard {
        val draftTotal = (safetyScore.toInt() + skillScore.toInt() + teamScore.toInt() + emsScore.toInt())
        SectionHeaderRow(
            title = "100-Pt Patrol Rubric (${fa.stationName})",
            subtitle = "${fa.activeScenarioTitle} • Draft Total: $draftTotal / 100",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.frontierUnits.filter { it.unitType == "TROOP" }.forEach { tr ->
                AssistChip(
                    onClick = { unitInput = tr.unitLabel },
                    label = { Text(tr.unitLabel) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it },
                label = { Text("Unit #") },
                placeholder = { Text("Troop 358") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = patrolInput,
                onValueChange = { patrolInput = it },
                label = { Text("Patrol Name") },
                placeholder = { Text("Ravens") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
        }

        RubricSliderRow("Scene Safety & Triage", safetyScore, 20) { safetyScore = it }
        RubricSliderRow("Primary Assessment & First Aid Skill", skillScore, 40) { skillScore = it }
        RubricSliderRow("Patrol Method & Teamwork", teamScore, 20) { teamScore = it }
        RubricSliderRow("EMS Handoff, Transport & Kit", emsScore, 20) { emsScore = it }

        OutlinedTextField(
            value = judgeNotes,
            onValueChange = { judgeNotes = it },
            label = { Text("Judge Feedback Note (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            enabled = patrolInput.isNotBlank(),
            onClick = {
                val entry = FirstAidPatrolScore(
                    id = "fa-${System.currentTimeMillis()}",
                    unitLabel = unitInput.trim().ifBlank { "Troop" },
                    patrolName = patrolInput.trim(),
                    scenarioTitle = fa.activeScenarioTitle,
                    sceneSafety20 = safetyScore.toInt(),
                    primarySkill40 = skillScore.toInt(),
                    teamwork20 = teamScore.toInt(),
                    emsTransport20 = emsScore.toInt(),
                    judgeNotes = judgeNotes.trim(),
                    scoredAtDate = LocalDate.now().toString(),
                )
                onUpdateState(
                    state.copy(firstAidMeet = fa.copy(patrolScores = fa.patrolScores + entry))
                )
                patrolInput = ""
                judgeNotes = ""
                onShowToast("Recorded ${entry.unitLabel} • ${entry.patrolName} (${entry.totalScore}/100)")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Record Patrol Score ($draftTotal / 100)")
        }
    }

    // Multi-Judge Offline QR Merge + Overall District Standings
    BentoCard {
        val totalStationsMerged = (if (fa.patrolScores.isNotEmpty()) 1 else 0) + fa.importedStationScores.size
        SectionHeaderRow(
            title = "Multi-Judge QR Merge & Overall Standings",
            subtitle = "$totalStationsMerged station bay(s) merged • Tie-breaker: Clinical Skill + Scene Safety.",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { showCameraJudgeQrScanner = true },
            ) {
                Text("Scan Judge QR")
            }
            FilledTonalButton(
                enabled = fa.patrolScores.isNotEmpty(),
                onClick = { showStationQrDialog = true },
            ) {
                Text("Show ${fa.stationName} QR")
            }
            FilledTonalButton(
                onClick = { showImportQrDialog = true },
            ) {
                Text("Paste QR")
            }
            if (multiStandings.isNotEmpty()) {
                FilledTonalButton(
                    onClick = {
                        val body = buildString {
                            append("OVERALL MULTI-STATION STANDINGS ($totalStationsMerged BAYS MERGED)\n")
                            append("Zero Youth PII • Tie-Breaker: Primary Clinical Skill + Scene Safety\n\n")
                            multiStandings.forEachIndexed { idx, s ->
                                append("${idx + 1}. ${s.unitLabel} — ${s.patrolName}: ${s.cumulativePoints} pts ")
                                append("(${s.stationsCompleted} station(s), Avg %.1f/100, Clinical Tie-Break ${s.tieBreakerClinicalPoints})\n".format(s.averageScore))
                            }
                        }
                        PdfExporter.shareOnePageBriefPdf(
                            context = context,
                            fileNameStem = "frontier-first-aid-meet-overall-standings",
                            eyebrow = "${state.profile.districtName} • Scouts BSA First Aid Meet",
                            headline = "Official District Standings",
                            subhead = "$totalStationsMerged Station Bay(s) Tabulated • ${LocalDate.now()}",
                            bodyText = body,
                        ).onFailure { onShowToast("Could not export PDF") }
                    },
                ) {
                    Text("1-Page Awards PDF")
                }
            }
        }

        if (fa.importedStationScores.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                fa.importedStationScores.forEach { (stName, scores) ->
                    InputChip(
                        selected = true,
                        onClick = {
                            val nextMap = fa.importedStationScores.toMutableMap().apply { remove(stName) }
                            onUpdateState(state.copy(firstAidMeet = fa.copy(importedStationScores = nextMap)))
                            onShowToast("Removed imported station: $stName")
                        },
                        label = { Text("$stName (${scores.size}) ✕") },
                    )
                }
            }
        }

        if (multiStandings.isEmpty()) {
            Text(
                text = "Score patrols above or scan another judge's station QR directly with your Pixel camera to tabulate overall standings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            multiStandings.forEachIndexed { index, st ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${index + 1} ${st.unitLabel} • ${st.patrolName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${st.stationsCompleted} station(s) • Avg %.1f • Clinical ${st.tieBreakerClinicalPoints}".format(st.averageScore),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${st.cumulativePoints} pts",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldAccent,
                        )
                    }
                }
            }
        }

        // Local station individual entries (with delete)
        if (fa.patrolScores.isNotEmpty()) {
            Text(
                text = "Local ${fa.stationName} Entries (${fa.patrolScores.size})",
                style = MaterialTheme.typography.labelMedium,
                color = Copper400,
            )
            fa.patrolScores.forEach { sc ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${sc.unitLabel} • ${sc.patrolName} (${sc.totalScore}/100)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    IconButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    firstAidMeet = fa.copy(
                                        patrolScores = fa.patrolScores.filterNot { it.id == sc.id }
                                    )
                                )
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    // Live Pixel CameraX Judge QR Scanner Dialog
    if (showCameraJudgeQrScanner) {
        CameraQrScannerDialog(
            title = "Scan Station Judge QR",
            subtitle = "Point your Pixel camera at another judge's Station Score QR (FAH1|FA|...) to merge offline.",
            onQrDetected = { scanned ->
                val parsed = ActivitiesDomainLogic.parseFirstAidStationQr(scanned)
                if (parsed == null) {
                    showCameraJudgeQrScanner = false
                    onShowToast("Not a Station Judge QR (expected FAH1|FA|...)")
                } else {
                    val (stName, list) = parsed
                    val nextMap = fa.importedStationScores.toMutableMap().apply {
                        put(stName, list)
                    }
                    onUpdateState(
                        state.copy(firstAidMeet = fa.copy(importedStationScores = nextMap))
                    )
                    showCameraJudgeQrScanner = false
                    onShowToast("Scanned & merged ${list.size} patrol(s) from $stName!")
                }
            },
            onDismiss = { showCameraJudgeQrScanner = false },
        )
    }

    // Show Station Judge QR Dialog
    if (showStationQrDialog) {
        val qrPayload = remember(fa.stationName, fa.patrolScores) {
            ActivitiesDomainLogic.encodeFirstAidStationQr(fa.stationName, fa.patrolScores)
        }
        val qrBmp = remember(qrPayload) { QrCodeGenerator.renderBitmap(qrPayload, 380) }
        AlertDialog(
            onDismissRequest = { showStationQrDialog = false },
            title = { Text("${fa.stationName} Score Sheet QR") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Image(
                        bitmap = qrBmp.asImageBitmap(),
                        contentDescription = "Station Judge QR",
                        modifier = Modifier.size(230.dp),
                    )
                    Text(
                        text = "Tap 'Scan Judge QR' on the Chief Judge's Pixel to merge ${fa.patrolScores.size} patrol(s) in 1 second.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        FieldIntents.copyToClipboard(context, "Station QR Payload", qrPayload)
                        onShowToast("Copied ${fa.stationName} score payload")
                        showStationQrDialog = false
                    },
                ) {
                    Text("Copy Payload")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStationQrDialog = false }) { Text("Close") }
            },
        )
    }

    // Import / Merge Other Judge QR Payload Dialog
    if (showImportQrDialog) {
        var rawInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportQrDialog = false },
            title = { Text("Merge Station Judge QR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Or paste a copied FAH1|FA|... payload from clipboard:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) rawInput = clip
                        },
                    ) {
                        Text("Paste Clipboard")
                    }
                    OutlinedTextField(
                        value = rawInput,
                        onValueChange = { rawInput = it },
                        label = { Text("FAH1|FA|... Station Payload") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = rawInput.isNotBlank(),
                    onClick = {
                        val parsed = ActivitiesDomainLogic.parseFirstAidStationQr(rawInput)
                        if (parsed == null) {
                            onShowToast("Invalid Station QR payload (expected FAH1|FA|...)")
                        } else {
                            val (stName, list) = parsed
                            val nextMap = fa.importedStationScores.toMutableMap().apply {
                                put(stName, list)
                            }
                            onUpdateState(
                                state.copy(firstAidMeet = fa.copy(importedStationScores = nextMap))
                            )
                            showImportQrDialog = false
                            onShowToast("Merged ${list.size} patrol score(s) from $stName")
                        }
                    },
                ) {
                    Text("Merge Station")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportQrDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun RubricSliderRow(
    label: String,
    value: Float,
    maxPoints: Int,
    onChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                text = "${value.toInt()} / $maxPoints",
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                color = Copper400,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..maxPoints.toFloat(),
            steps = (maxPoints - 1).coerceAtLeast(0),
        )
    }
}

@Composable
private fun DerbyAndCheckInSection(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val dc = state.derbyAndCheckIn
    var unitLabel by remember { mutableStateOf("") }
    var youthCount by remember { mutableIntStateOf(0) }
    var adultCount by remember { mutableIntStateOf(2) }
    var showMcScriptDialog by remember { mutableStateOf(false) }

    // Ephemeral 6-Point Official Pinewood Inspection Tap-Checklist for the Weigh-In Volunteer
    val inspectionSpecs = remember {
        listOf(
            "≤ 5.00 oz Scale",
            "≤ 7.00\" Length",
            "≤ 2.75\" Width",
            "≥ 3/8\" Clearance",
            "Official BSA Wheels",
            "Dry Lube Only",
        )
    }
    var checkedSpecs by remember { mutableStateOf(setOf<String>()) }

    BentoCard {
        SectionHeaderRow(
            title = "6-Point Official Pinewood Inspection Gauge",
            subtitle = "Tap all 6 specs as each car hits the scale, then tap Pass Car or Send to Pit.",
            trailing = {
                FilledTonalButton(
                    onClick = {
                        val now = System.currentTimeMillis()
                        onUpdateState(
                            state.copy(derbyAndCheckIn = dc.copy(lastWeatherHoldEpochMs = now))
                        )
                        EventTimerNotificationHelper.syncWeatherHoldNotification(context, now)
                        onShowToast("Started 30-minute GTSS Weather Hold countdown")
                    },
                ) {
                    Text("⚡ 30m Hold")
                }
            },
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            inspectionSpecs.forEach { spec ->
                val active = checkedSpecs.contains(spec)
                FilterChip(
                    selected = active,
                    onClick = {
                        checkedSpecs = if (active) checkedSpecs - spec else checkedSpecs + spec
                    },
                    label = { Text(spec) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    onUpdateState(
                        state.copy(
                            derbyAndCheckIn = dc.copy(carsPassedInspection = dc.carsPassedInspection + 1)
                        )
                    )
                    checkedSpecs = emptySet()
                    onShowToast("Car impounded! (${dc.carsPassedInspection + 1} passed)")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("✓ Pass Car (${dc.carsPassedInspection})")
            }
            FilledTonalButton(
                onClick = {
                    onUpdateState(
                        state.copy(
                            derbyAndCheckIn = dc.copy(carsInPitRepair = dc.carsInPitRepair + 1)
                        )
                    )
                    checkedSpecs = emptySet()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Pit Table (${dc.carsInPitRepair})")
            }
        }

        CounterRow(
            label = "Cars Passed Weigh-In & Impounded",
            value = dc.carsPassedInspection,
            onChange = { onUpdateState(state.copy(derbyAndCheckIn = dc.copy(carsPassedInspection = it))) },
        )
        CounterRow(
            label = "Cars Currently at Pit Repair Table",
            value = dc.carsInPitRepair,
            onChange = { onUpdateState(state.copy(derbyAndCheckIn = dc.copy(carsInPitRepair = it))) },
        )
        CounterRow(
            label = "Rank / Finals Heats Completed",
            value = dc.heatsCompleted,
            onChange = { onUpdateState(state.copy(derbyAndCheckIn = dc.copy(heatsCompleted = it))) },
        )
    }

    // Lion -> Arrow of Light Rank Heat Schedule Board
    BentoCard {
        SectionHeaderRow(
            title = "Rank Heat Schedule Board",
            subtitle = "Tap any rank pill to cycle Queued → On Track → Complete.",
            trailing = {
                AssistChip(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                derbyAndCheckIn = dc.copy(
                                    rankHeats = dc.rankHeats.map {
                                        it.copy(timeLabel = ActivitiesDomainLogic.shiftClockLabel(it.timeLabel, 15))
                                    }
                                )
                            )
                        )
                        onShowToast("Shifted rank heats +15m")
                    },
                    label = { Text("+15m Shift") },
                )
            },
        )

        dc.rankHeats.forEach { heat ->
            val tone = when (heat.status) {
                "DONE" -> HorizonVerdictTone.GOOD
                "ON_TRACK" -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.NEUTRAL
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(heat.rankLabel, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = heat.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Copper400,
                    )
                }
                StatusPill(
                    label = when (heat.status) {
                        "ON_TRACK" -> "On Track 🏁"
                        "DONE" -> "Complete ✓"
                        else -> "Queued"
                    },
                    tone = tone,
                    onClick = {
                        val next = when (heat.status) {
                            "QUEUED" -> "ON_TRACK"
                            "ON_TRACK" -> "DONE"
                            else -> "QUEUED"
                        }
                        onUpdateState(
                            state.copy(
                                derbyAndCheckIn = dc.copy(
                                    currentHeatLabel = if (next == "ON_TRACK") heat.rankLabel else dc.currentHeatLabel,
                                    rankHeats = dc.rankHeats.map {
                                        if (it.id == heat.id) it.copy(status = next) else it
                                    },
                                )
                            )
                        )
                    },
                )
            }
        }
    }

    // Zero-PII Speed & Design Awards Slate + Full-Screen MC Closing Ceremony Script
    BentoCard {
        SectionHeaderRow(
            title = "Speed & Design Trophy Slate (Zero PII)",
            subtitle = "Log Car # & Pack # only — generates your Closing Ceremony MC Script & PDF.",
        )

        dc.awards.forEach { aw ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = aw.awardTitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1.3f),
                )
                OutlinedTextField(
                    value = aw.carNumber,
                    onValueChange = { car ->
                        onUpdateState(
                            state.copy(
                                derbyAndCheckIn = dc.copy(
                                    awards = dc.awards.map { if (it.id == aw.id) it.copy(carNumber = car) else it }
                                )
                            )
                        )
                    },
                    label = { Text("Car #") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                )
                OutlinedTextField(
                    value = aw.unitLabel,
                    onValueChange = { pk ->
                        onUpdateState(
                            state.copy(
                                derbyAndCheckIn = dc.copy(
                                    awards = dc.awards.map { if (it.id == aw.id) it.copy(unitLabel = pk) else it }
                                )
                            )
                        )
                    },
                    label = { Text("Pack #") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showMcScriptDialog = true },
                modifier = Modifier.weight(1f),
            ) {
                Text("MC Awards Script")
            }
            FilledTonalButton(
                onClick = {
                    val script = ActivitiesDomainLogic.buildDerbyAwardsMcScript(
                        districtName = state.profile.districtName,
                        year = state.selectedCycleYear,
                        carsInspected = dc.carsPassedInspection,
                        heatsCompleted = dc.heatsCompleted,
                        awards = dc.awards,
                    )
                    PdfExporter.shareOnePageBriefPdf(
                        context = context,
                        fileNameStem = "frontier-pinewood-derby-results",
                        eyebrow = "${state.profile.districtName} • Pinewood Derby",
                        headline = "Official Speed & Design Awards",
                        subhead = "${dc.carsPassedInspection} Cars Inspected • Zero Youth PII (Car # & Pack #)",
                        bodyText = script,
                    ).onFailure { onShowToast("Could not export Results PDF") }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("1-Page Results PDF")
            }
        }
    }

    // Event-Day Unit Check-In
    BentoCard {
        val totalYouth = dc.unitCheckIns.sumOf { it.youthCount }
        val totalAdults = dc.unitCheckIns.sumOf { it.adultCount }
        SectionHeaderRow(
            title = "Event-Day Unit Check-In (${dc.unitCheckIns.size} Units)",
            subtitle = "Aggregate On-Site: $totalYouth Youth • $totalAdults Adults (Zero Youth PII)",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.frontierUnits.forEach { preset ->
                AssistChip(
                    onClick = { unitLabel = preset.unitLabel },
                    label = { Text(preset.unitLabel) },
                )
            }
        }

        OutlinedTextField(
            value = unitLabel,
            onValueChange = { unitLabel = it },
            label = { Text("Pack / Troop Unit #") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        CounterRow("Youth Arrived", youthCount) { youthCount = it }
        CounterRow("21+ Adult Leaders", adultCount) { adultCount = it }

        Button(
            enabled = unitLabel.isNotBlank(),
            onClick = {
                val entry = UnitEventCheckIn(
                    id = "uci-${System.currentTimeMillis()}",
                    activityId = "",
                    unitLabel = unitLabel.trim(),
                    youthCount = youthCount,
                    adultCount = adultCount,
                    paidVerified = true,
                    twoDeepVerified = adultCount >= 2,
                )
                onUpdateState(
                    state.copy(derbyAndCheckIn = dc.copy(unitCheckIns = dc.unitCheckIns + entry))
                )
                unitLabel = ""
                youthCount = 0
                adultCount = 2
                onShowToast("Checked in ${entry.unitLabel}")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Check In Unit")
        }

        dc.unitCheckIns.forEach { u ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.unitLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${u.youthCount} Youth • ${u.adultCount} Adults • ${if (u.twoDeepVerified) "2-Deep ✓" else "Check 2-Deep!"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (u.twoDeepVerified) MaterialTheme.colorScheme.onSurfaceVariant else CoralUrgent,
                        )
                    }
                    IconButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    derbyAndCheckIn = dc.copy(
                                        unitCheckIns = dc.unitCheckIns.filterNot { it.id == u.id }
                                    )
                                )
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Remove")
                    }
                }
            }
        }
    }

    if (showMcScriptDialog) {
        val script = ActivitiesDomainLogic.buildDerbyAwardsMcScript(
            districtName = state.profile.districtName,
            year = state.selectedCycleYear,
            carsInspected = dc.carsPassedInspection,
            heatsCompleted = dc.heatsCompleted,
            awards = dc.awards,
        )
        AlertDialog(
            onDismissRequest = { showMcScriptDialog = false },
            title = { Text("Closing Awards MC Teleprompter") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(script, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        FieldIntents.copyToClipboard(context, "Derby MC Script", script)
                        onShowToast("Copied MC Awards Script")
                        showMcScriptDialog = false
                    },
                ) {
                    Text("Copy Script")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMcScriptDialog = false }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun DayCampOpsSection(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var newTitle by remember { mutableStateOf("") }
    var newNeeded by remember { mutableIntStateOf(1) }

    BentoCard {
        SectionHeaderRow(
            title = "District Day Camp Operations & Support",
            subtitle = "Support the District Day Camp Lead with supplemental activity stations & volunteer slots.",
            trailing = {
                FilledTonalButton(
                    onClick = {
                        val summary = buildString {
                            append("Frontier District Day Camp Support Update:\n")
                            state.dayCampSupport.forEach { item ->
                                append("• ${item.title}: ${item.filledCount}/${item.neededCount} (${item.status})\n")
                            }
                        }
                        FieldIntents.copyToClipboard(context, "Day Camp Support", summary)
                        onShowToast("Copied update for District Day Camp Lead")
                    },
                ) {
                    Text("Copy Update")
                }
            },
        )

        state.dayCampSupport.forEach { item ->
            val tone = when (item.status) {
                "COVERED" -> HorizonVerdictTone.GOOD
                "IN_PROGRESS" -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.URGENT
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            label = item.status,
                            tone = tone,
                            onClick = {
                                val nextStatus = when (item.status) {
                                    "OPEN" -> "IN_PROGRESS"
                                    "IN_PROGRESS" -> "COVERED"
                                    else -> "OPEN"
                                }
                                onUpdateState(
                                    state.copy(
                                        dayCampSupport = state.dayCampSupport.map {
                                            if (it.id == item.id) it.copy(status = nextStatus) else it
                                        }
                                    )
                                )
                            },
                        )
                    }
                    CounterRow(
                        label = "Volunteers Filled (Target: ${item.neededCount})",
                        value = item.filledCount,
                        onChange = { nextFilled ->
                            val autoStatus = when {
                                nextFilled >= item.neededCount -> "COVERED"
                                nextFilled > 0 -> "IN_PROGRESS"
                                else -> "OPEN"
                            }
                            onUpdateState(
                                state.copy(
                                    dayCampSupport = state.dayCampSupport.map {
                                        if (it.id == item.id) it.copy(filledCount = nextFilled, status = autoStatus) else it
                                    }
                                )
                            )
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = newTitle,
            onValueChange = { newTitle = it },
            label = { Text("Add Day Camp Lead request / activity station") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        CounterRow("Positions Needed", newNeeded) { newNeeded = it.coerceAtLeast(1) }
        Button(
            enabled = newTitle.isNotBlank(),
            onClick = {
                val created = DayCampSupportItem(
                    id = "dc-${System.currentTimeMillis()}",
                    title = newTitle.trim(),
                    neededCount = newNeeded,
                )
                onUpdateState(state.copy(dayCampSupport = state.dayCampSupport + created))
                newTitle = ""
                newNeeded = 1
                onShowToast("Added Day Camp support item")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("+ Add Day Camp Support Request")
        }
    }
}

@Composable
private fun GearTotesSection(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var newLabel by remember { mutableStateOf("") }
    var newHolder by remember { mutableStateOf("") }
    var qrTote by remember { mutableStateOf<EventGearTote?>(null) }
    var showToteCameraScanner by remember { mutableStateOf(false) }

    BentoCard {
        SectionHeaderRow(
            title = "District Activities Equipment & Supply Totes",
            subtitle = "Track who holds the Pinewood track, 5.00 oz scale, First Aid totes, radios & banners.",
            trailing = {
                AssistChip(
                    onClick = { showToteCameraScanner = true },
                    label = { Text("Scan Tote QR") },
                )
            },
        )

        state.gearTotes.forEach { tote ->
            val tone = when (tote.status) {
                GearToteStatus.STORED_READY, GearToteStatus.ON_SITE -> HorizonVerdictTone.GOOD
                GearToteStatus.STAGED -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.URGENT
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tote.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = tote.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = Copper400,
                            )
                        }
                        StatusPill(
                            label = tote.status,
                            tone = tone,
                            onClick = {
                                val next = GearToteStatus.next(tote.status)
                                onUpdateState(
                                    state.copy(
                                        gearTotes = state.gearTotes.map {
                                            if (it.id == tote.id) it.copy(status = next) else it
                                        }
                                    )
                                )
                            },
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = tote.holderOrLocation,
                            onValueChange = { holder ->
                                onUpdateState(
                                    state.copy(
                                        gearTotes = state.gearTotes.map {
                                            if (it.id == tote.id) it.copy(holderOrLocation = holder) else it
                                        }
                                    )
                                )
                            },
                            label = { Text("Custodian / Storage Location") },
                            placeholder = { Text("HMC Shed / Chad's Garage / Pack 358") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        AssistChip(
                            onClick = { qrTote = tote },
                            label = { Text("QR / NFC") },
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = newLabel,
            onValueChange = { newLabel = it },
            label = { Text("Add equipment / supply tote") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = newHolder,
            onValueChange = { newHolder = it },
            label = { Text("Custodian / Location (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = newLabel.isNotBlank(),
            onClick = {
                val added = EventGearTote(
                    id = "tote-${System.currentTimeMillis()}",
                    label = newLabel.trim(),
                    category = "District Gear",
                    holderOrLocation = newHolder.trim(),
                )
                onUpdateState(state.copy(gearTotes = state.gearTotes + added))
                newLabel = ""
                newHolder = ""
                onShowToast("Added equipment tote")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("+ Add District Gear Tote")
        }
    }

    if (showToteCameraScanner) {
        CameraQrScannerDialog(
            title = "Scan Gear Tote QR",
            subtitle = "Point your Pixel camera at any Frontier Gear Tote QR (FAH1|TOTE|...) to advance check-in status.",
            onQrDetected = { scanned ->
                val parts = scanned.split("|")
                if (parts.size >= 3 && parts[0] == "FAH1" && parts[1] == "TOTE") {
                    val toteId = parts[2]
                    val target = state.gearTotes.firstOrNull { it.id == toteId }
                    if (target != null) {
                        val nextStatus = GearToteStatus.next(target.status)
                        onUpdateState(
                            state.copy(
                                gearTotes = state.gearTotes.map {
                                    if (it.id == toteId) it.copy(status = nextStatus) else it
                                }
                            )
                        )
                        showToteCameraScanner = false
                        onShowToast("${target.label} → $nextStatus")
                    } else {
                        showToteCameraScanner = false
                        onShowToast("Scanned unknown Tote ID: $toteId")
                    }
                } else {
                    showToteCameraScanner = false
                    onShowToast("Not a Gear Tote QR (expected FAH1|TOTE|...)")
                }
            },
            onDismiss = { showToteCameraScanner = false },
        )
    }

    if (qrTote != null) {
        val t = qrTote!!
        val payload = "FAH1|TOTE|${t.id}|${t.label}|${t.holderOrLocation.ifBlank { "Frontier District" }}"
        val bmp = remember(payload) { QrCodeGenerator.renderBitmap(payload, 340) }
        var nfcArmed by remember { mutableStateOf(false) }
        var nfcStatus by remember { mutableStateOf("") }
        val hostActivity = context as? Activity

        DisposableEffect(t.id) {
            onDispose {
                if (hostActivity != null) {
                    V300FieldSuite.disableForegroundNfcWriter(hostActivity)
                }
            }
        }

        AlertDialog(
            onDismissRequest = { qrTote = null },
            title = { Text(t.label) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Tote QR",
                        modifier = Modifier.size(210.dp),
                    )
                    Text(
                        text = "Custodian: ${t.holderOrLocation.ifBlank { "Unassigned" }} • ${t.status}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    FilledTonalButton(
                        onClick = {
                            if (hostActivity == null || !V300FieldSuite.isNfcEnabled(context)) {
                                nfcStatus = "Enable Pixel NFC in Quick Settings to program NTAG213/215 stickers."
                            } else {
                                val started = V300FieldSuite.enableForegroundNfcWriter(
                                    activity = hostActivity,
                                    payloadToWrite = payload,
                                    onSuccess = {
                                        nfcArmed = false
                                        V300FieldSuite.disableForegroundNfcWriter(hostActivity)
                                        nfcStatus = "✓ Encoded NFC sticker! Tap back of Pixel anytime to cycle tote."
                                        onShowToast("Encoded NFC sticker for ${t.label}")
                                    },
                                    onError = { err ->
                                        nfcStatus = "NFC write error: $err"
                                    },
                                )
                                nfcArmed = started
                                if (started) {
                                    nfcStatus = "Hold back of Pixel against NTAG213/215 sticker now..."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (nfcArmed) "Waiting for NFC Sticker..." else "Encode NFC Sticker (NTAG213/215)")
                    }
                    if (nfcStatus.isNotBlank()) {
                        Text(
                            text = nfcStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (nfcStatus.startsWith("✓")) EmeraldAccent else Copper400,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { qrTote = null }) { Text("Done") }
            },
        )
    }
}
