package com.chadgeist.frontieractivities.ui

import android.content.Context
import android.content.Intent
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
import com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
import kotlinx.coroutines.launch
import java.io.File

private fun shareV1600Pdf(
    context: Context,
    pdfFile: File,
    subject: String,
    bodyText: String,
    chooserTitle: String,
    onError: (String) -> Unit,
) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }.onFailure { err ->
        onError("Unable to open PDF share sheet: ${err.message}")
    }
}

// =========================================================================
// 1. 8-UP FOLDABLE POCKET TRAIL-PASS PDF PRINTER (2. SAFETY & SETUP)
// =========================================================================
@Composable
fun V1600EightUpPocketTrailPassCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
            .ifEmpty { state.activities }
    }
    var selectedActId by remember(yearActs) {
        mutableStateOf(
            state.publicEventBoard.focusedActivityId.takeIf { id -> yearActs.any { it.id == id } }
                ?: yearActs.firstOrNull()?.id.orEmpty()
        )
    }
    val focusedAct = remember(yearActs, selectedActId) {
        yearActs.firstOrNull { it.id == selectedActId } ?: yearActs.firstOrNull()
    }
    val preview = remember(state, focusedAct) {
        V1600CommandSuite.buildPocketTrailPassContent(state, focusedAct)
    }

    BentoCard {
        SectionHeaderRow(
            title = "8-Up Foldable Pocket Trail-Pass PDF",
            subtitle = "Prints 8 foldable pocket schedules per Letter sheet with your Run-of-Show, rotation groups, venue pins, radio channels & QR",
            trailing = {
                StatusPill(
                    label = "8 Passes / Sheet",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        if (yearActs.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                yearActs.forEach { act ->
                    FilterChip(
                        selected = act.id == focusedAct?.id,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${preview.eventTitle} • ${preview.dateAndVenue}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Run-of-Show: ${preview.runOfShowLines.take(3).joinToString(" • ")}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Rotation: ${preview.rotationLines.firstOrNull().orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "${preview.radioLine} • ${preview.parkingLine}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Button(
            onClick = {
                runCatching {
                    val pdf = V1600CommandSuite.generateEightUpPocketTrailPassPdf(context, state, focusedAct)
                    shareV1600Pdf(
                        context = context,
                        pdfFile = pdf,
                        subject = "Frontier 8-Up Pocket Trail-Passes — ${preview.eventTitle}",
                        bodyText = "Print 1-sided on 8.5\"×11\" Letter paper and slice along dashed lines for 8 foldable Unit Leader Pocket Trail-Passes.",
                        chooserTitle = "Print or Share 8-Up Pocket Trail-Passes",
                        onError = onShowToast,
                    )
                }.onFailure { err ->
                    onShowToast("PDF error: ${err.message}")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("🖨️ Print / Share 8-Up Foldable Pocket Trail-Passes PDF")
        }
    }
}

// =========================================================================
// 2. LIVE PARKING TRAFFIC TICKER, PERIOD BELL & RED NIGHT VISION (3. LIVE OPS)
// =========================================================================
@Composable
fun V1600ParkingBellAndNightVisionCard(
    state: ActivitiesHubState,
    themeMode: String = "ridge",
    onCycleThemeMode: () -> Unit = {},
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var noteDraft by remember(state.parkingTraffic.note) { mutableStateOf(state.parkingTraffic.note) }

    val slots = remember(state.rotationConfig) {
        V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
    }
    val activeSlot = slots.firstOrNull { it.periodNumber == state.rotationConfig.activePeriodNumber }
        ?: slots.firstOrNull()

    BentoCard {
        SectionHeaderRow(
            title = "Live Parking Ticker, Period Bell & Red Night Mode",
            subtitle = "Broadcast real-time lot traffic to ?eventBoard=<CODE>, ring spoken period bells & preserve night vision at camp",
            trailing = {
                StatusPill(
                    label = ParkingTrafficStatus.shortBadge(state.parkingTraffic.status),
                    tone = when (state.parkingTraffic.status) {
                        ParkingTrafficStatus.MAIN_LOT_OPEN -> HorizonVerdictTone.GOOD
                        ParkingTrafficStatus.OVERFLOW_FIELD_ACTIVE -> HorizonVerdictTone.WARN
                        else -> HorizonVerdictTone.URGENT
                    },
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        // 1-Tap Parking Traffic Ticker Buttons
        Text(
            text = "🚗 Live Parking & Trailer Drop-Off Status (Top of ?eventBoard=<CODE>)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ParkingTrafficStatus.ordered.forEach { code ->
                FilterChip(
                    selected = state.parkingTraffic.status == code,
                    onClick = {
                        val nextState = state.copy(
                            parkingTraffic = state.parkingTraffic.copy(
                                status = code,
                                note = noteDraft.trim(),
                                updatedAtLabel = V1600CommandSuite.nowClockLabel(),
                            )
                        )
                        onUpdateState(nextState)
                        scope.launch {
                            runCatching { PhoneWearSyncManager.pushSnapshotToWatches(context, nextState) }
                        }
                        onShowToast("Parking Ticker: ${ParkingTrafficStatus.shortBadge(code)}")
                    },
                    label = { Text(ParkingTrafficStatus.shortBadge(code)) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text("Optional Arrival Note (e.g., Troop trailers stage in North Field)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    val nextState = state.copy(
                        parkingTraffic = state.parkingTraffic.copy(
                            note = noteDraft.trim(),
                            updatedAtLabel = V1600CommandSuite.nowClockLabel(),
                        )
                    )
                    onUpdateState(nextState)
                    onShowToast("Saved Parking Arrival Note ✓")
                },
            ) {
                Text("Save")
            }
        }

        Spacer(Modifier.height(12.dp))

        // Automated Period-Bell Chime & Spoken Callouts + Gym-TV 20s Carousel Sync
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "🔔 Automated Station Rotation Bell & Gym-TV 20s Carousel",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            V1600CommandSuite.ringDualTonePeriodBell()
                            val pNum = activeSlot?.periodNumber ?: state.rotationConfig.activePeriodNumber
                            PixelPaVoiceAnnouncer.speak(
                                context,
                                V1600CommandSuite.buildPeriodTwoMinWarningSpeech(pNum, activeSlot?.endClock.orEmpty()),
                            )
                            onShowToast("Announced 2-Minute Warning (Period $pNum)")
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("⚠️ 2m Warn")
                    }
                    Button(
                        onClick = {
                            val totalP = state.rotationConfig.totalPeriods.coerceAtLeast(1)
                            val nextP = (state.rotationConfig.activePeriodNumber % totalP) + 1
                            val nextSlot = slots.firstOrNull { it.periodNumber == nextP }
                            val assignSummary = nextSlot?.assignments?.take(4)?.joinToString(", ") { "${it.first} to ${it.second}" }.orEmpty()
                            val nextState = state.copy(
                                rotationConfig = state.rotationConfig.copy(activePeriodNumber = nextP)
                            )
                            onUpdateState(nextState)
                            V1600CommandSuite.ringDualTonePeriodBell()
                            PixelPaVoiceAnnouncer.speak(
                                context,
                                V1600CommandSuite.buildPeriodTransitionSpeech(nextP, nextSlot?.startClock.orEmpty(), assignSummary),
                            )
                            onShowToast("Rang Bell & Rotated to Period $nextP ✓")
                        },
                        modifier = Modifier.weight(1.15f),
                    ) {
                        Text("🔔 Bell → Next Period")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.gymTvSignage.autoCycleEnabled,
                        onClick = {
                            val next = !state.gymTvSignage.autoCycleEnabled
                            onUpdateState(
                                state.copy(gymTvSignage = state.gymTvSignage.copy(autoCycleEnabled = next))
                            )
                            onShowToast(if (next) "Gym-TV 20s Auto-Carousel Enabled ✓" else "Gym-TV Carousel Paused")
                        },
                        label = { Text(if (state.gymTvSignage.autoCycleEnabled) "📺 Gym-TV 20s Auto ON" else "📺 Gym-TV 20s Auto") },
                    )
                    FilterChip(
                        selected = state.gymTvSignage.bellChimeEnabled,
                        onClick = {
                            val next = !state.gymTvSignage.bellChimeEnabled
                            onUpdateState(
                                state.copy(gymTvSignage = state.gymTvSignage.copy(bellChimeEnabled = next))
                            )
                        },
                        label = { Text("🔔 Bell Chime") },
                    )
                    FilterChip(
                        selected = state.gymTvSignage.spokenAnnouncerEnabled,
                        onClick = {
                            val next = !state.gymTvSignage.spokenAnnouncerEnabled
                            onUpdateState(
                                state.copy(gymTvSignage = state.gymTvSignage.copy(spokenAnnouncerEnabled = next))
                            )
                        },
                        label = { Text("🗣️ Spoken PA") },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Red-Light Night-Vision Camporee Theme Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "🔴 Red-Light Night-Vision Camporee Mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Active Lighting: ${
                        when (themeMode) {
                            "rednight" -> "Red-Light Night Vision (Zero Blue/Green)"
                            "campfire" -> "Campfire Warm Amber"
                            "daylight" -> "Daylight Trail High-Contrast"
                            else -> "Ridge OLED Dark"
                        }
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onCycleThemeMode) {
                Text(if (themeMode == "rednight") "🔴 Night ON • Switch" else "🔴 Switch Lighting")
            }
        }
    }
}

// =========================================================================
// 3. LEAVE-NO-TRACE (LNT) SITE CLEARANCE & PATCH HANDOFF (4. CLOSEOUT)
// =========================================================================
@Composable
fun V1600LeaveNoTraceCheckoutCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
            .ifEmpty { state.activities }
    }
    var selectedActId by remember(yearActs) {
        mutableStateOf(
            state.publicEventBoard.focusedActivityId.takeIf { id -> yearActs.any { it.id == id } }
                ?: yearActs.firstOrNull()?.id.orEmpty()
        )
    }
    val focusedAct = remember(yearActs, selectedActId) {
        yearActs.firstOrNull { it.id == selectedActId } ?: yearActs.firstOrNull()
    }
    val scopedEntries = remember(state.lntCheckouts, focusedAct?.id) {
        state.lntCheckouts.filter {
            focusedAct == null || it.activityId.isBlank() || it.activityId == focusedAct.id
        }
    }
    val summary = remember(scopedEntries, focusedAct?.id) {
        V1600CommandSuite.summarizeLntCheckouts(scopedEntries, focusedAct?.id.orEmpty())
    }

    var unitDraft by remember { mutableStateOf("") }
    var zoneDraft by remember { mutableStateOf("") }
    var patchesDraft by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "Leave-No-Trace Check-Out & Patch Handoff",
            subtitle = "Verify campsite / pit-table LNT clearance requests from ?eventBoard=<CODE> before releasing closing event patches",
            trailing = {
                StatusPill(
                    label = "${summary.patchesReleasedCount}/${summary.totalUnits} Released",
                    tone = if (summary.requestedCount > 0) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = unitDraft,
                onValueChange = { unitDraft = it },
                label = { Text("Unit (e.g. Pack 412)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = zoneDraft,
                onValueChange = { zoneDraft = it },
                label = { Text("Site / Pit Table") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = patchesDraft,
                onValueChange = { patchesDraft = it.filter(Char::isDigit) },
                label = { Text("Patches") },
                singleLine = true,
                modifier = Modifier.width(88.dp),
            )
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                val u = unitDraft.trim()
                if (u.isBlank()) {
                    onShowToast("Enter a Pack or Troop unit label first.")
                    return@Button
                }
                val nextState = V1600CommandSuite.upsertLntCheckoutRequest(
                    state = state,
                    activityId = focusedAct?.id.orEmpty(),
                    unitLabel = u,
                    siteOrTableZone = zoneDraft.trim().ifBlank { "Campsite / Pit Table" },
                    patchCountRequested = patchesDraft.toIntOrNull() ?: 0,
                )
                onUpdateState(nextState)
                unitDraft = ""
                zoneDraft = ""
                patchesDraft = ""
                scope.launch {
                    runCatching { PhoneWearSyncManager.pushSnapshotToWatches(context, nextState) }
                }
                onShowToast("Logged LNT Check-Out for $u ✓")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("+ Log Unit LNT Site Check-Out Request")
        }

        Spacer(Modifier.height(10.dp))

        if (scopedEntries.isEmpty()) {
            Text(
                text = "No Leave-No-Trace check-out requests yet. Units can request clearance directly on ?eventBoard=<CODE> or at HQ.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                scopedEntries.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.unitLabel} • ${item.siteOrTableZone}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${LntCheckoutStatus.label(item.status)}" +
                                        (if (item.patchCountRequested > 0) " • ${item.patchCountRequested} patches" else "") +
                                        (if (item.updatedAtLabel.isNotBlank()) " • ${item.updatedAtLabel}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        val nextState = V1600CommandSuite.advanceLntCheckoutStatus(
                                            state = state,
                                            entryId = item.id,
                                        )
                                        onUpdateState(nextState)
                                        scope.launch {
                                            runCatching { PhoneWearSyncManager.pushSnapshotToWatches(context, nextState) }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        when (item.status) {
                                            LntCheckoutStatus.REQUESTED -> "🌲 Verify LNT"
                                            LntCheckoutStatus.LNT_VERIFIED -> "🎖️ Release Patches"
                                            else -> "✓ Done"
                                        }
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(lntCheckouts = state.lntCheckouts.filterNot { it.id == item.id })
                                        )
                                    },
                                ) {
                                    Text("✕")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
