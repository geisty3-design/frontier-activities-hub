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
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.V1810CommandSuite
import java.io.File

private fun playQrConfirmBeep() {
    runCatching {
        val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
        tg.startTone(ToneGenerator.TONE_PROP_ACK, 150)
    }
}

private fun shareV1810PdfFile(
    context: Context,
    file: File,
    subject: String,
    bodyText: String,
    chooserTitle: String,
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

// =========================================================================
// 1. EXPRESS CAMERA QR GATE-PASS, TOTE & AVERY 5160 DERBY TAG SCANNER CARD
// =========================================================================

@Composable
fun V1810ExpressQrGateAndAvery5160Card(
    state: ActivitiesHubState,
    trackScope: String = "",
    includeAvery5160Tags: Boolean = true,
    onUpdateState: ((ActivitiesHubState) -> ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scopedActivities = remember(state.activities, state.selectedCycleYear, trackScope) {
        val yrActs = state.activities.filter { it.cycleYear == state.selectedCycleYear }
        val filtered = if (trackScope.isBlank()) yrActs else yrActs.filter { it.track == trackScope }
        filtered.ifEmpty { yrActs.ifEmpty { state.activities } }
    }
    var selectedActId by remember(scopedActivities) {
        mutableStateOf(scopedActivities.firstOrNull()?.id.orEmpty())
    }
    val activeAct = scopedActivities.firstOrNull { it.id == selectedActId } ?: scopedActivities.firstOrNull()

    var showScannerDialog by remember { mutableStateOf(false) }
    var manualToken by remember { mutableStateOf("") }
    var lastScanBanner by remember { mutableStateOf("") }
    var averyStartNumber by remember { mutableStateOf("101") }
    var averyTagCount by remember { mutableStateOf("30") }

    val gatePasses = remember(state, activeAct?.id) {
        V1810CommandSuite.buildUnitExpressGatePasses(state, activeAct)
    }

    if (showScannerDialog) {
        CameraQrScannerDialog(
            title = "📷 Express Field QR & Barcode Scanner",
            subtitle = "Point at any Unit Express Gate Pass, Craft/Car # QR Tag, Equipment Tote QR, Gear Loan QR, or Volunteer Timeclock Badge.",
            onQrDetected = { payload ->
                showScannerDialog = false
                val res = V1810CommandSuite.processScannedQrOrBarcode(
                    state = state,
                    rawScan = payload,
                    fallbackActivityId = activeAct?.id.orEmpty(),
                )
                if (res.recognized) {
                    playQrConfirmBeep()
                    onUpdateState { cur ->
                        V1810CommandSuite.processScannedQrOrBarcode(
                            state = cur,
                            rawScan = payload,
                            fallbackActivityId = activeAct?.id.orEmpty(),
                        ).updatedState
                    }
                }
                lastScanBanner = res.bannerMessage
                onShowToast(res.bannerMessage)
            },
            onDismiss = { showScannerDialog = false },
        )
    }

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Sub-Second Field Camera Check-In • Zero Youth PII",
            title = if (includeAvery5160Tags) {
                "Express QR Gate Scanner, Gate Passes & 30-Up Avery 5160 Tags"
            } else {
                "Express QR Gate & Tote Scanner + Unit Express Gate Passes"
            },
            trailing = {
                StatusPill(
                    text = "${gatePasses.size} Passes",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        if (scopedActivities.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                scopedActivities.forEach { act ->
                    FilterChip(
                        selected = act.id == activeAct?.id,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title) },
                    )
                }
            }
        }

        Button(
            onClick = { showScannerDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                "📷 Launch Pixel Camera QR & Barcode Scanner",
                fontWeight = FontWeight.Bold,
            )
        }

        if (lastScanBanner.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = lastScanBanner,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = manualToken,
                onValueChange = { manualToken = it },
                label = { Text("Quick Car # or FAH1 QR Token") },
                placeholder = { Text("e.g. 104 or FAH1|GATE|...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = {
                    val token = manualToken.trim()
                    if (token.isNotBlank()) {
                        val preview = V1810CommandSuite.processScannedQrOrBarcode(
                            state = state,
                            rawScan = token,
                            fallbackActivityId = activeAct?.id.orEmpty(),
                        )
                        if (preview.recognized) {
                            playQrConfirmBeep()
                            onUpdateState { cur ->
                                V1810CommandSuite.processScannedQrOrBarcode(
                                    state = cur,
                                    rawScan = token,
                                    fallbackActivityId = activeAct?.id.orEmpty(),
                                ).updatedState
                            }
                            manualToken = ""
                        }
                        lastScanBanner = preview.bannerMessage
                        onShowToast(preview.bannerMessage)
                    }
                },
            ) {
                Text("Process")
            }
        }

        HorizontalDivider()

        Text(
            text = "Scannable Unit Express Gate-Pass Tickets (${gatePasses.size} registered unit(s) • Zero Youth PII)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    V1810CommandSuite.generateUnitExpressGatePassesPdf(context, state, activeAct)
                        .onSuccess { pdf ->
                            shareV1810PdfFile(
                                context = context,
                                file = pdf,
                                subject = "${activeAct?.title ?: "Frontier Event"} — Unit Express Gate Passes",
                                bodyText = "Attached are scannable Zero-Youth-PII Unit Express Gate Passes for <1-second arrival check-in.",
                                chooserTitle = "Print or Email Unit Express Gate Passes PDF",
                                onError = onShowToast,
                            )
                        }
                        .onFailure { onShowToast("PDF error: ${it.message}") }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🎫 Gate-Pass PDF")
            }
            OutlinedButton(
                onClick = {
                    val lines = buildString {
                        append("FRONTIER DISTRICT • EXPRESS GATE-PASS CHECK-IN TICKETS\n")
                        append("Event: ${activeAct?.title ?: "Frontier Event"} (${activeAct?.targetDate ?: "Date TBD"})\n")
                        append("Zero Youth PII Verified ✓\n\n")
                        if (gatePasses.isEmpty()) {
                            append("• Mark Packs/Troops Registered on your event card to issue unit passes.\n")
                        } else {
                            gatePasses.forEach { gp ->
                                append("• ${gp.unitLabel}: ${gp.prePaidYouth}Y / ${gp.prePaidAdults}A • Site: ${gp.assignedSite.ifBlank { "HQ Canopy" }} • Token: ${gp.qrPayload}\n")
                            }
                        }
                    }
                    val email = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "${activeAct?.title ?: "Frontier District"} — Express Gate Check-In Passes")
                        putExtra(Intent.EXTRA_TEXT, lines)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(email, "Email Express Gate-Pass Summary"))
                    }.onFailure { onShowToast("Unable to open email client.") }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("✉️ Email Tickets")
            }
        }

        if (includeAvery5160Tags) {
            HorizontalDivider()
            Text(
                text = "30-Up Peel-and-Stick Craft / Derby QR Inspection Labels (Avery 5160 • 1\"×2.625\")",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = averyStartNumber,
                    onValueChange = { averyStartNumber = it.filter(Char::isDigit).take(4) },
                    label = { Text("Start #") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = averyTagCount,
                    onValueChange = { averyTagCount = it.filter(Char::isDigit).take(2) },
                    label = { Text("Labels") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = {
                        val startN = averyStartNumber.toIntOrNull() ?: 101
                        val countN = (averyTagCount.toIntOrNull() ?: 30).coerceIn(1, 90)
                        V1810CommandSuite.generateAvery5160DerbyQrTagSheetPdf(
                            context = context,
                            state = state,
                            startNumber = startN,
                            totalTags = countN,
                        ).onSuccess { pdf ->
                            shareV1810PdfFile(
                                context = context,
                                file = pdf,
                                subject = "Frontier 30-Up Avery 5160 Craft/Derby Inspection QR Labels",
                                bodyText = "Print at 100% Actual Size on Avery 5160 (3×10) peel-and-stick address label sheets.",
                                chooserTitle = "Print 30-Up Avery 5160 QR Sticker Sheet",
                                onError = onShowToast,
                            )
                        }.onFailure { onShowToast("Sticker PDF error: ${it.message}") }
                    },
                ) {
                    Text("🏷️ 30-Up PDF")
                }
            }
        }
    }
}

// =========================================================================
// 2. UNIVERSAL FIELD QR SCANNER & VOLUNTEER SHIFT QR TIMECLOCK CARD
// =========================================================================

@Composable
fun V1810UniversalScannerAndVolunteerTimeclockCard(
    state: ActivitiesHubState,
    onUpdateState: ((ActivitiesHubState) -> ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val activeSessions = remember(state.volunteerTimeclock) {
        state.volunteerTimeclock.filter { it.isActive }
    }
    val completedSessions = remember(state.volunteerTimeclock) {
        state.volunteerTimeclock.filter { !it.isActive }.take(8)
    }
    val focusedAct = remember(state.activities, state.selectedCycleYear) {
        state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear } ?: state.activities.firstOrNull()
    }

    var showCameraScanner by remember { mutableStateOf(false) }
    var quickVolName by remember { mutableStateOf("") }
    var lastStatus by remember { mutableStateOf("") }

    if (showCameraScanner) {
        CameraQrScannerDialog(
            title = "📷 Universal HQ Field QR & Timeclock Scanner",
            subtitle = "Scan Volunteer Timeclock QRs (Arrival/Departure), Equipment Totes (?tote=...), Gear Loans, Unit Gate Passes, or Derby Car Tags.",
            onQrDetected = { payload ->
                showCameraScanner = false
                val preview = V1810CommandSuite.processScannedQrOrBarcode(
                    state = state,
                    rawScan = payload,
                    fallbackActivityId = focusedAct?.id.orEmpty(),
                )
                if (preview.recognized) {
                    playQrConfirmBeep()
                    onUpdateState { cur ->
                        V1810CommandSuite.processScannedQrOrBarcode(
                            state = cur,
                            rawScan = payload,
                            fallbackActivityId = focusedAct?.id.orEmpty(),
                        ).updatedState
                    }
                }
                lastStatus = preview.bannerMessage
                onShowToast(preview.bannerMessage)
            },
            onDismiss = { showCameraScanner = false },
        )
    }

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Totes • Gear Loans • Volunteer Arrival/Departure Timeclock",
            title = "Universal Field QR Audit & Volunteer Shift Timeclock",
            trailing = {
                StatusPill(
                    text = "${activeSessions.size} On Shift",
                    tone = if (activeSessions.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { showCameraScanner = true },
                modifier = Modifier.weight(1.2f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("📷 Scan Tote / Badge QR", fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = {
                    V1810CommandSuite.generateVolunteerTimeclockSheetPdf(context, state, focusedAct)
                        .onSuccess { pdf ->
                            shareV1810PdfFile(
                                context = context,
                                file = pdf,
                                subject = "Frontier Support Team Volunteer QR Timeclock Sheet",
                                bodyText = "Post at the HQ Check-In Canopy so volunteers scan on arrival & departure to log Annual Dinner service hours.",
                                chooserTitle = "Print Volunteer QR Timeclock Sheet PDF",
                                onError = onShowToast,
                            )
                        }
                        .onFailure { onShowToast("Timeclock PDF error: ${it.message}") }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("🖨️ Timeclock PDF")
            }
        }

        if (lastStatus.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = lastStatus,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        // 1-Tap Clock In / Clock Out chips for Support Team roster
        if (state.teamMembers.isNotEmpty()) {
            Text(
                text = "1-Tap Support Team Shift Clock-In / Clock-Out:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.teamMembers.forEach { m ->
                    val clockedIn = activeSessions.any { it.memberId == m.id }
                    FilterChip(
                        selected = clockedIn,
                        onClick = {
                            playQrConfirmBeep()
                            var msg = ""
                            onUpdateState { cur ->
                                val (next, summary) = V1810CommandSuite.toggleVolunteerClockSession(
                                    state = cur,
                                    memberId = m.id,
                                    memberNameOverride = m.name,
                                    activityId = focusedAct?.id.orEmpty(),
                                )
                                msg = summary
                                next
                            }
                            lastStatus = msg
                            onShowToast(msg)
                        },
                        label = {
                            Text(if (clockedIn) "🟢 ${m.name} (Clock Out)" else "⏱️ ${m.name} (${m.serviceHours}h)")
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = quickVolName,
                onValueChange = { quickVolName = it },
                label = { Text("Walk-Up Adult Volunteer Clock-In/Out") },
                placeholder = { Text("Adult Volunteer Name") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = {
                    val nm = quickVolName.trim()
                    if (nm.isNotBlank()) {
                        playQrConfirmBeep()
                        var msg = ""
                        onUpdateState { cur ->
                            val (next, summary) = V1810CommandSuite.toggleVolunteerClockSession(
                                state = cur,
                                memberId = "",
                                memberNameOverride = nm,
                                activityId = focusedAct?.id.orEmpty(),
                            )
                            msg = summary
                            next
                        }
                        quickVolName = ""
                        lastStatus = msg
                        onShowToast(msg)
                    }
                },
            ) {
                Text("⏱️ Toggle")
            }
        }

        if (activeSessions.isNotEmpty()) {
            Text(
                text = "Currently On Shift (${activeSessions.size}):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            activeSessions.forEach { s ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🟢 ${s.memberName} • In @ ${V1810CommandSuite.formatEpochClock(s.clockInEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            playQrConfirmBeep()
                            var msg = ""
                            onUpdateState { cur ->
                                val (next, summary) = V1810CommandSuite.toggleVolunteerClockSession(
                                    state = cur,
                                    memberId = s.memberId,
                                    memberNameOverride = s.memberName,
                                    activityId = s.activityId,
                                )
                                msg = summary
                                next
                            }
                            lastStatus = msg
                            onShowToast(msg)
                        },
                    ) {
                        Text("Clock Out ✓")
                    }
                }
            }
        }

        if (completedSessions.isNotEmpty()) {
            Text(
                text = "Recent Logged Shifts:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            completedSessions.take(4).forEach { s ->
                Text(
                    text = "✓ ${s.memberName}: ${V1810CommandSuite.formatEpochClock(s.clockInEpochMs)} → ${V1810CommandSuite.formatEpochClock(s.clockOutEpochMs)} (+${s.creditedHours}h)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
