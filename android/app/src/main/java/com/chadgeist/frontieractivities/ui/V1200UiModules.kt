package com.chadgeist.frontieractivities.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.network.NearbyMeshSyncManager
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.CoralUrgent
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun shareWave4Pdf(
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

private fun copyPlainText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun resolveFocusedWave4Event(
    state: ActivitiesHubState,
    trackScope: String? = null,
): DistrictActivity? {
    val yearActs = state.activities.filter { it.cycleYear == state.selectedCycleYear }
    val pool = if (trackScope != null) {
        yearActs.filter { it.track == trackScope }.ifEmpty {
            state.activities.filter { it.track == trackScope }
        }
    } else {
        yearActs.ifEmpty { state.activities }
    }
    return pool.firstOrNull()
}

// =========================================================================
// 1. 100% OFFLINE PEER-TO-PEER NEARBY MESH SYNC (GOOGLE NEARBY CONNECTIONS)
// =========================================================================

@Composable
fun V1200NearbyMeshSyncCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val meshUi by NearbyMeshSyncManager.uiState.collectAsState()
    val latestState by rememberUpdatedState(state)
    val latestUpdate by rememberUpdatedState(onUpdateState)
    val latestToast by rememberUpdatedState(onShowToast)

    SideEffect {
        NearbyMeshSyncManager.bindStateCallbacks(
            stateProvider = { latestState },
            onPacketMerged = { outcome ->
                if (outcome.stateChanged) {
                    latestUpdate(outcome.updatedState)
                }
                latestToast(outcome.summaryLine)
            },
        )
    }

    val activeEvent = remember(state.activities, state.selectedCycleYear, trackScope) {
        resolveFocusedWave4Event(state, trackScope)
    }

    var nodeName by remember(state.profile.name, state.firstAidMeet.stationName) {
        mutableStateOf(
            meshUi.localNodeName.ifBlank {
                "${state.profile.name.ifBlank { "Chad Geist" }} • ${state.firstAidMeet.stationName}"
            }
        )
    }
    var selectedRole by remember { mutableStateOf(meshUi.localRole) }
    var showPacketPasteDrawer by remember { mutableStateOf(false) }
    var manualPacketInput by remember { mutableStateOf("") }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.all { it }) {
            NearbyMeshSyncManager.startMeshCluster(context, nodeName, selectedRole)
            onShowToast("P2P Nearby Mesh Radio active — scanning camp valley ✓")
        } else {
            onShowToast("Bluetooth / Nearby Wi-Fi permissions are required for P2P Mesh Sync")
        }
    }

    val radioOnline = meshUi.isAdvertising || meshUi.isDiscovering
    val pillTone = when {
        meshUi.connectedPeers.isNotEmpty() -> HorizonVerdictTone.GOOD
        radioOnline -> HorizonVerdictTone.WARN
        else -> HorizonVerdictTone.NEUTRAL
    }
    val pillLabel = when {
        meshUi.connectedPeers.isNotEmpty() -> "${meshUi.connectedPeers.size} Peer(s) Linked"
        radioOnline -> "Scanning Valley…"
        else -> "0-Bar P2P Standby"
    }

    BentoCard {
        SectionHeaderRow(
            title = "📡 Zero-Cell-Signal P2P Nearby Mesh Sync",
            subtitle = "Google Nearby Connections (Bluetooth + Wi-Fi Direct) • Beams Patrol Scores, Derby Pit Queue, Gate Headcounts & Trail Times Offline",
            trailing = { StatusPill(label = pillLabel, tone = pillTone) },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MeshPeerRole.ordered.forEach { role ->
                FilterChip(
                    selected = selectedRole == role,
                    onClick = { selectedRole = role },
                    label = { Text(MeshPeerRole.label(role)) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = nodeName,
            onValueChange = { nodeName = it },
            label = { Text("Your Mesh Radio Callsign (Visible to Support Team Phones)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!radioOnline) {
                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        if (NearbyMeshSyncManager.hasAllPermissions(context)) {
                            NearbyMeshSyncManager.startMeshCluster(context, nodeName, selectedRole)
                            onShowToast("Started P2P Mesh Cluster as $nodeName")
                        } else {
                            permLauncher.launch(
                                NearbyMeshSyncManager.requiredPermissionsForCurrentSdk().toTypedArray()
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("📡 Start P2P Mesh Radio")
                }
            } else {
                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        NearbyMeshSyncManager.beamLatestPacketToAllPeers(
                            context = context,
                            stateSnapshot = state,
                            focusedActivityId = activeEvent?.id.orEmpty(),
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("⚡ Beam Field Packet (${meshUi.connectedPeers.size})")
                }
                OutlinedButton(
                    onClick = {
                        NearbyMeshSyncManager.stopMeshCluster(context)
                        onShowToast("P2P Mesh Radio stopped")
                    },
                ) {
                    Text("Stop")
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = meshUi.statusBanner,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (meshUi.connectedPeers.isNotEmpty()) EmeraldAccent else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                if (meshUi.connectedPeers.isNotEmpty()) {
                    meshUi.connectedPeers.forEach { peer ->
                        Text(
                            text = "🟢 ${peer.peerName} • Auth ${peer.authDigits} • Connected ${peer.connectedAtLabel} • ${peer.packetsExchanged} packet(s)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (meshUi.syncLog.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    meshUi.syncLog.take(4).forEach { ln ->
                        Text(
                            text = ln,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Universal Cross-Platform Offline Packet Relay (Android <-> iPhone / Laptop Web HQ)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val pkt = V1200CommandSuite.encodeMeshSyncPacket(
                        state = state,
                        senderNodeName = nodeName,
                        senderRole = selectedRole,
                        focusedActivityId = activeEvent?.id.orEmpty(),
                    )
                    copyPlainText(context, "Frontier Mesh Packet", pkt)
                    onShowToast("Copied offline .fahmesh packet (${pkt.length} B) to clipboard ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📋 Copy .fahmesh")
            }
            OutlinedButton(
                onClick = { showPacketPasteDrawer = !showPacketPasteDrawer },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (showPacketPasteDrawer) "Hide Merge Box" else "📥 Merge Peer Packet")
            }
        }

        if (showPacketPasteDrawer) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = manualPacketInput,
                onValueChange = { manualPacketInput = it },
                label = { Text("Paste Offline .fahmesh Packet from Web HQ / Judge Device") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    val outcome = V1200CommandSuite.mergeMeshSyncPacket(state, manualPacketInput)
                    if (outcome.stateChanged) {
                        onUpdateState(outcome.updatedState)
                    }
                    manualPacketInput = ""
                    showPacketPasteDrawer = false
                    onShowToast(outcome.summaryLine)
                },
                enabled = manualPacketInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("✅ Validate & Merge Offline Field Packet")
            }
        }
    }
}

// =========================================================================
// 2. CHIEF JUDGE SCORE-SPREAD AUDIT & RUBRIC TIE-BREAKER ASSISTANT
// =========================================================================

@Composable
fun V1200ChiefJudgeAuditAndTieBreakerCard(
    state: ActivitiesHubState,
    defaultScope: String = ChiefJudgeAuditScope.FIRST_AID_MEET,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var auditScope by remember(defaultScope) { mutableStateOf(defaultScope) }
    var selectedCompId by remember(state.customCompetitions) {
        mutableStateOf(state.customCompetitions.firstOrNull()?.id.orEmpty())
    }

    val report = remember(
        state.firstAidMeet,
        state.klondikeDerby,
        state.customCompetitions,
        auditScope,
        selectedCompId,
    ) {
        V1200CommandSuite.auditCompetitionScoreSpreadAndTies(
            state = state,
            scope = auditScope,
            customCompId = selectedCompId,
        )
    }

    BentoCard {
        SectionHeaderRow(
            title = "⚖️ Chief Judge Score-Spread & Tie-Breaker Audit",
            subtitle = "Flags Harsh / Lenient Station Judging Outliers (±8%) & Resolves Exact Ties or Photo-Finishes Before Awards",
            trailing = { StatusPill(label = report.overallVerdictBadge, tone = report.overallTone) },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChiefJudgeAuditScope.ordered.forEach { sc ->
                FilterChip(
                    selected = auditScope == sc,
                    onClick = { auditScope = sc },
                    label = { Text(ChiefJudgeAuditScope.label(sc)) },
                )
            }
        }

        if (auditScope == ChiefJudgeAuditScope.CUSTOM_COMPETITION && state.customCompetitions.size > 1) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.customCompetitions.forEach { comp ->
                    FilterChip(
                        selected = selectedCompId == comp.id,
                        onClick = { selectedCompId = comp.id },
                        label = { Text(comp.title) },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (report.stationRows.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Zero station scores recorded yet for ${report.competitionTitle}. Score patrols or merge judge phones via P2P Nearby Mesh to run the Chief Judge Spread & Tie-Breaker Audit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            Text(
                text = "${report.competitionTitle} • ${report.totalTeamsEvaluated} Patrols/Teams • Meet Mean ${String.format(Locale.US, "%.1f", report.globalMeanPct)}%",
                style = MaterialTheme.typography.labelLarge,
                color = Copper400,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.stationRows.forEach { row ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.stationOrCriterionLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    if (row.subtitle.isNotBlank()) {
                                        Text(
                                            text = row.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                StatusPill(label = row.calibrationBadge, tone = row.tone)
                            }
                            Text(
                                text = "Avg ${String.format(Locale.US, "%.1f", row.meanPoints)}/${row.maxPossiblePoints} • Range ${row.minPoints}–${row.maxPoints} • σ=${String.format(Locale.US, "%.1f", row.stdDevPoints)} • n=${row.entriesScored}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = row.calibrationAdvice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (report.tieBreakerCards.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "🏅 TIE-BREAKER & PHOTO-FINISH RESOLUTIONS (<= 2 PT MARGIN)",
                    style = MaterialTheme.typography.labelLarge,
                    color = Copper400,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.tieBreakerCards.forEach { tc ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = tc.rankSlotLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    StatusPill(
                                        label = "Edge: ${tc.resolvedWinnerLabel}",
                                        tone = if (tc.isExactTie) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
                                    )
                                }
                                tc.explanationSteps.forEach { step ->
                                    Text(
                                        text = "• $step",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val txt = V1200CommandSuite.buildChiefJudgeAuditBriefText(report)
                        copyPlainText(context, "Chief Judge Audit", txt)
                        onShowToast("Chief Judge Score-Spread & Tie-Breaker Audit copied ✓")
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("📋 Copy Audit Brief")
                }
                OutlinedButton(
                    onClick = {
                        val speech = "Chief Judge Audit for ${report.competitionTitle}: ${report.totalTeamsEvaluated} teams evaluated, meet average ${String.format(Locale.US, "%.0f", report.globalMeanPct)} percent. ${report.overallVerdictBadge}."
                        PixelPaVoiceAnnouncer.speak(context, speech)
                    },
                ) {
                    Text("🔊 Speak")
                }
            }
        }
    }
}

// =========================================================================
// 3. PINEWOOD DERBY PIT-REPAIR QUEUE & RE-INSPECTION BOARD (CAR # ONLY)
// =========================================================================

@Composable
fun V1200DerbyPitRepairQueueCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val cubEvent = remember(state.activities, state.selectedCycleYear) {
        resolveFocusedWave4Event(state, ActivityTrack.CUB_SCOUTS)
    }

    var showAddForm by remember { mutableStateOf(false) }
    var carNumberInput by remember { mutableStateOf("") }
    var unitLabelInput by remember { mutableStateOf("") }
    var rankLabelInput by remember { mutableStateOf("Bear") }
    var weightInput by remember { mutableStateOf("5.08") }
    var selectedTags by remember { mutableStateOf(setOf(DerbyPitDefectTag.OVER_WEIGHT_5OZ)) }
    var pitNotesInput by remember { mutableStateOf("") }

    val inPitCount = state.derbyPitQueue.count { it.status == DerbyPitStatus.IN_PIT_REPAIR }
    val readyCount = state.derbyPitQueue.count { it.status == DerbyPitStatus.READY_FOR_REWEIGH }
    val passedCount = state.derbyPitQueue.count { it.status == DerbyPitStatus.PASSED_INSPECTION }

    val pillTone = when {
        readyCount > 0 -> HorizonVerdictTone.WARN
        inPitCount > 0 -> HorizonVerdictTone.URGENT
        passedCount > 0 -> HorizonVerdictTone.GOOD
        else -> HorizonVerdictTone.NEUTRAL
    }
    val pillLabel = when {
        readyCount > 0 -> "$readyCount Ready Re-Weigh"
        inPitCount > 0 -> "$inPitCount In Pit"
        passedCount > 0 -> "$passedCount Cleared ✓"
        else -> "Pit Clear"
    }

    BentoCard {
        SectionHeaderRow(
            title = "🔧 Pinewood Derby Pit-Repair & Re-Weigh Queue",
            subtitle = "Strictly Car # & Pack # Only (Zero Youth PII) • Broadcasts Live to Gym-TV & ?eventBoard=<CODE>",
            trailing = { StatusPill(label = pillLabel, tone = pillTone) },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { showAddForm = !showAddForm },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (showAddForm) "Close Pit Intake" else "+ Send Car # to Pit Table")
            }
            if (readyCount > 0) {
                OutlinedButton(
                    onClick = {
                        val readyCars = state.derbyPitQueue
                            .filter { it.status == DerbyPitStatus.READY_FOR_REWEIGH }
                            .joinToString(", ") { "Car ${it.carNumber}" }
                        PixelPaVoiceAnnouncer.speak(
                            context,
                            "Attention Pinewood Derby Pit Table! $readyCars, please report to the official 5-ounce inspection scale for re-weigh.",
                        )
                    },
                ) {
                    Text("🔊 Call Re-Weigh")
                }
            }
        }

        if (showAddForm) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = carNumberInput,
                    onValueChange = { carNumberInput = it },
                    label = { Text("Car # (No Name)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = it },
                    label = { Text("Scale oz") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = unitLabelInput,
                    onValueChange = { unitLabelInput = it },
                    label = { Text("Pack # (e.g. Pack 412)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = rankLabelInput,
                    onValueChange = { rankLabelInput = it },
                    label = { Text("Rank") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DerbyPitDefectTag.ordered.forEach { tag ->
                    val chosen = tag in selectedTags
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            selectedTags = if (chosen && selectedTags.size > 1) {
                                selectedTags - tag
                            } else {
                                selectedTags + tag
                            }
                        },
                        label = { Text(DerbyPitDefectTag.label(tag)) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = pitNotesInput,
                onValueChange = { pitNotesInput = it },
                label = { Text("Pit Adjustment Notes (e.g. Remove 0.08 oz rear putty)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val cleanCar = carNumberInput.trim().removePrefix("#")
                    if (cleanCar.isBlank()) {
                        onShowToast("Enter a Car # first")
                        return@Button
                    }
                    val wt = weightInput.toDoubleOrNull() ?: 5.05
                    val item = DerbyPitRepairItem(
                        id = V1200CommandSuite.nextWave4Id("pit"),
                        activityId = cubEvent?.id.orEmpty(),
                        carNumber = cleanCar,
                        unitLabel = unitLabelInput.trim(),
                        rankLabel = rankLabelInput.trim(),
                        measuredWeightOz = wt,
                        defectTags = selectedTags.toList(),
                        status = DerbyPitStatus.IN_PIT_REPAIR,
                        pitNotes = pitNotesInput.trim(),
                    )
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    onUpdateState(V1200CommandSuite.upsertDerbyPitRepairItem(state, item))
                    carNumberInput = ""
                    pitNotesInput = ""
                    showAddForm = false
                    onShowToast("Car #$cleanCar logged to Pit-Repair Queue")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("🔧 Log Car to Pit-Repair Board")
            }
        }

        if (state.derbyPitQueue.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.derbyPitQueue
                    .sortedBy {
                        when (it.status) {
                            DerbyPitStatus.READY_FOR_REWEIGH -> 0
                            DerbyPitStatus.IN_PIT_REPAIR -> 1
                            else -> 2
                        }
                    }
                    .forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "🏎️ Car #${item.carNumber}" +
                                            (if (item.unitLabel.isNotBlank()) " • ${item.unitLabel}" else "") +
                                            " (${String.format(Locale.US, "%.2f", item.measuredWeightOz)} oz)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    StatusPill(
                                        label = DerbyPitStatus.label(item.status),
                                        tone = DerbyPitStatus.tone(item.status),
                                    )
                                }
                                Text(
                                    text = item.defectTags.joinToString(" • ") { DerbyPitDefectTag.label(it) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Copper400,
                                )
                                if (item.pitNotes.isNotBlank()) {
                                    Text(
                                        text = item.pitNotes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (item.status == DerbyPitStatus.IN_PIT_REPAIR) {
                                        Button(
                                            onClick = {
                                                onUpdateState(
                                                    V1200CommandSuite.upsertDerbyPitRepairItem(
                                                        state,
                                                        item.copy(
                                                            status = DerbyPitStatus.READY_FOR_REWEIGH,
                                                            updatedAtLabel = "",
                                                            updatedAtEpochMs = System.currentTimeMillis(),
                                                        ),
                                                    )
                                                )
                                                onShowToast("Car #${item.carNumber} marked Ready for Re-Weigh ⚖️")
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("⚖️ Ready for Re-Weigh")
                                        }
                                    }
                                    if (item.status != DerbyPitStatus.PASSED_INSPECTION) {
                                        OutlinedButton(
                                            onClick = {
                                                onUpdateState(
                                                    V1200CommandSuite.upsertDerbyPitRepairItem(
                                                        state,
                                                        item.copy(
                                                            status = DerbyPitStatus.PASSED_INSPECTION,
                                                            measuredWeightOz = item.measuredWeightOz.coerceAtMost(5.00),
                                                            updatedAtLabel = "",
                                                            updatedAtEpochMs = System.currentTimeMillis(),
                                                        ),
                                                    )
                                                )
                                                onShowToast("Car #${item.carNumber} PASSED 5.00 oz Inspection ✓")
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("✅ Pass <= 5.00 oz")
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            val remaining = state.derbyPitQueue.filterNot { it.id == item.id }
                                            onUpdateState(
                                                state.copy(
                                                    derbyPitQueue = remaining,
                                                    derbyAndCheckIn = state.derbyAndCheckIn.copy(
                                                        carsInPitRepair = remaining.count { it.status != DerbyPitStatus.PASSED_INSPECTION }
                                                    ),
                                                )
                                            )
                                        },
                                    ) {
                                        Text("Remove")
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
// 4. TIMED ORIENTEERING / TRAIL COURSE STAGGERED-START STOPWATCH GRID
// =========================================================================

@Composable
fun V1200TimedOrienteeringGridCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val view = LocalView.current
    val activeEvent = remember(state.activities, state.selectedCycleYear, trackScope) {
        resolveFocusedWave4Event(state, trackScope)
    }
    val config = state.orienteeringConfig

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val anyOnTrail = state.orienteeringRuns.any { it.status == OrienteeringRunStatus.ON_TRAIL }
    LaunchedEffect(anyOnTrail) {
        while (anyOnTrail) {
            nowEpochMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var showConfigDrawer by remember { mutableStateOf(false) }
    var unitInput by remember { mutableStateOf("") }
    var patrolInput by remember { mutableStateOf("") }

    val standings = remember(state.orienteeringRuns, config, nowEpochMs) {
        V1200CommandSuite.computeOrienteeringStandings(state.orienteeringRuns, config, nowEpochMs)
    }
    val onTrailCount = standings.count { it.status == OrienteeringRunStatus.ON_TRAIL }
    val finishedCount = standings.count { it.status == OrienteeringRunStatus.FINISHED }

    BentoCard {
        SectionHeaderRow(
            title = "🧭 Timed Orienteering & Trail Staggered-Start Grid",
            subtitle = "${config.courseTitle} • ${config.staggerIntervalMinutes}m Stagger • -${config.bonusSecPerCheckpoint}s/Punch Bonus • +${config.penaltySecPerMiss}s/Miss",
            trailing = {
                StatusPill(
                    label = when {
                        onTrailCount > 0 -> "$onTrailCount On Trail"
                        finishedCount > 0 -> "$finishedCount Finished ✓"
                        else -> "${config.staggerIntervalMinutes}m Waves"
                    },
                    tone = when {
                        onTrailCount > 0 -> HorizonVerdictTone.WARN
                        finishedCount > 0 -> HorizonVerdictTone.GOOD
                        else -> HorizonVerdictTone.NEUTRAL
                    },
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        // Quick Stagger Interval & Course Setup Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(2, 3, 5, 10).forEach { mins ->
                FilterChip(
                    selected = config.staggerIntervalMinutes == mins,
                    onClick = {
                        onUpdateState(
                            state.copy(
                                orienteeringConfig = config.copy(staggerIntervalMinutes = mins)
                            )
                        )
                    },
                    label = { Text("${mins}m Stagger") },
                )
            }
            OutlinedButton(onClick = { showConfigDrawer = !showConfigDrawer }) {
                Text(if (showConfigDrawer) "Hide Rules" else "⚙️ Checkpoints (${config.totalCheckpoints})")
            }
        }

        if (showConfigDrawer) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = config.courseTitle,
                onValueChange = {
                    onUpdateState(state.copy(orienteeringConfig = config.copy(courseTitle = it)))
                },
                label = { Text("Course / Trail Event Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                orienteeringConfig = config.copy(
                                    totalCheckpoints = (config.totalCheckpoints + 1).coerceAtMost(24)
                                )
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("+ Checkpoint (${config.totalCheckpoints})")
                }
                OutlinedButton(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                orienteeringConfig = config.copy(
                                    totalCheckpoints = (config.totalCheckpoints - 1).coerceAtLeast(1)
                                )
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("- Checkpoint")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Add Patrol / Wave Intake
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it },
                label = { Text("Unit (e.g. Troop 415)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = patrolInput,
                onValueChange = { patrolInput = it },
                label = { Text("Patrol / Team") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val u = unitInput.trim()
                    val p = patrolInput.trim()
                    if (u.isBlank() && p.isBlank()) {
                        onShowToast("Enter Unit or Patrol name first")
                        return@Button
                    }
                    val nextWave = (state.orienteeringRuns.maxOfOrNull { it.waveNumber } ?: 0) + 1
                    val offsetSec = (nextWave - 1) * config.staggerIntervalMinutes * 60
                    val run = OrienteeringTrailRun(
                        id = V1200CommandSuite.nextWave4Id("ort"),
                        activityId = activeEvent?.id.orEmpty(),
                        waveNumber = nextWave,
                        unitLabel = u.ifBlank { "Frontier Unit" },
                        patrolOrTeamName = p.ifBlank { "Wave $nextWave" },
                        scheduledOffsetSec = offsetSec,
                        updatedAtEpochMs = System.currentTimeMillis(),
                    )
                    onUpdateState(state.copy(orienteeringRuns = state.orienteeringRuns + run))
                    patrolInput = ""
                    onShowToast("Staged Wave #$nextWave (+${V1200CommandSuite.formatDurationMmSs(offsetSec)})")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Stage Patrol Wave")
            }
            val nextStaged = state.orienteeringRuns
                .filter { it.status == OrienteeringRunStatus.STAGED }
                .minByOrNull { it.waveNumber }
            if (nextStaged != null) {
                OutlinedButton(
                    onClick = {
                        val ts = System.currentTimeMillis()
                        nowEpochMs = ts
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onUpdateState(
                            state.copy(
                                orienteeringRuns = state.orienteeringRuns.map {
                                    if (it.id == nextStaged.id) {
                                        it.copy(startEpochMs = ts, updatedAtEpochMs = ts)
                                    } else it
                                }
                            )
                        )
                        onShowToast("Launched Wave #${nextStaged.waveNumber}: ${nextStaged.unitLabel} ${nextStaged.patrolOrTeamName}!")
                    },
                ) {
                    Text("🚀 Start Wave #${nextStaged.waveNumber}")
                }
            }
        }

        if (standings.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                standings.forEach { st ->
                    val r = st.run
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = (if (st.rank > 0) "#${st.rank} " else "Wave ${r.waveNumber} • ") +
                                        "${r.unitLabel} • ${r.patrolOrTeamName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f),
                                )
                                StatusPill(
                                    label = when (st.status) {
                                        OrienteeringRunStatus.FINISHED -> "Net ${V1200CommandSuite.formatDurationMmSs(st.netAdjustedSec)}"
                                        OrienteeringRunStatus.ON_TRAIL -> "⏱️ ${V1200CommandSuite.formatDurationMmSs(st.rawElapsedSec)}"
                                        else -> "Stagger +${V1200CommandSuite.formatDurationMmSs(r.scheduledOffsetSec)}"
                                    },
                                    tone = when (st.status) {
                                        OrienteeringRunStatus.FINISHED -> HorizonVerdictTone.GOOD
                                        OrienteeringRunStatus.ON_TRAIL -> HorizonVerdictTone.WARN
                                        else -> HorizonVerdictTone.NEUTRAL
                                    },
                                )
                            }

                            Text(
                                text = "Raw: ${V1200CommandSuite.formatDurationMmSs(st.rawElapsedSec)} • Checkpoints: ${r.checkpointsPunched}/${config.totalCheckpoints} (-${st.bonusCreditSec}s) • Misses: ${r.missedOrHintCount} (+${st.penaltyAddedSec}s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (st.status == OrienteeringRunStatus.STAGED) {
                                    Button(
                                        onClick = {
                                            val ts = System.currentTimeMillis()
                                            nowEpochMs = ts
                                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            onUpdateState(
                                                state.copy(
                                                    orienteeringRuns = state.orienteeringRuns.map {
                                                        if (it.id == r.id) it.copy(startEpochMs = ts, updatedAtEpochMs = ts) else it
                                                    }
                                                )
                                            )
                                        },
                                    ) {
                                        Text("▶ Start")
                                    }
                                } else if (st.status == OrienteeringRunStatus.ON_TRAIL) {
                                    Button(
                                        onClick = {
                                            val ts = System.currentTimeMillis()
                                            nowEpochMs = ts
                                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            onUpdateState(
                                                state.copy(
                                                    orienteeringRuns = state.orienteeringRuns.map {
                                                        if (it.id == r.id) it.copy(finishEpochMs = ts, updatedAtEpochMs = ts) else it
                                                    }
                                                )
                                            )
                                            onShowToast("Stamped Finish for ${r.unitLabel} ${r.patrolOrTeamName} 🏁")
                                        },
                                    ) {
                                        Text("🏁 Stamp Finish")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val ts = System.currentTimeMillis()
                                        onUpdateState(
                                            state.copy(
                                                orienteeringRuns = state.orienteeringRuns.map {
                                                    if (it.id == r.id) {
                                                        it.copy(
                                                            checkpointsPunched = (it.checkpointsPunched + 1).coerceAtMost(config.totalCheckpoints),
                                                            updatedAtEpochMs = ts,
                                                        )
                                                    } else it
                                                }
                                            )
                                        )
                                    },
                                ) {
                                    Text("+ Punch (${r.checkpointsPunched})")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val ts = System.currentTimeMillis()
                                        onUpdateState(
                                            state.copy(
                                                orienteeringRuns = state.orienteeringRuns.map {
                                                    if (it.id == r.id) {
                                                        it.copy(
                                                            missedOrHintCount = it.missedOrHintCount + 1,
                                                            updatedAtEpochMs = ts,
                                                        )
                                                    } else it
                                                }
                                            )
                                        )
                                    },
                                ) {
                                    Text("+ Miss (${r.missedOrHintCount})")
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                orienteeringRuns = state.orienteeringRuns.filterNot { it.id == r.id }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Delete")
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
// 5. EVENT CONSUMABLES & STATION SUPPLY BURN-RATE LOG -> AUTO-PROCUREMENT
// =========================================================================

@Composable
fun V1200SupplyBurnRateLogCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val activeEvent = remember(state.activities, state.selectedCycleYear, trackScope) {
        resolveFocusedWave4Event(state, trackScope)
    }

    var showAddForm by remember { mutableStateOf(false) }
    var itemNameInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SupplyBurnCategory.FIRST_AID_MOULAGE) }
    var uomInput by remember { mutableStateOf("ea") }
    var packedInput by remember { mutableStateOf("24") }
    var remainingInput by remember { mutableStateOf("6") }
    var unitCostInput by remember { mutableStateOf("1.50") }

    val totalBurnedCost = state.supplyBurnLog.sumOf { it.burnedTotalCost }
    val itemsNeedingRestock = state.supplyBurnLog.count { it.qtyBurned > 0 }

    BentoCard {
        SectionHeaderRow(
            title = "📦 Event Consumables & Station Supply Burn-Rate Log",
            subtitle = "Tracks Actual Gauze, Targets, BBs, Cups & Patches Used -> 1-Tap Restock Push to Victoria Krott (ext. 1210) Procurement",
            trailing = {
                StatusPill(
                    label = if (itemsNeedingRestock > 0) "$itemsNeedingRestock Burned ($${String.format(Locale.US, "%.0f", totalBurnedCost)})" else "0 Logged",
                    tone = if (itemsNeedingRestock > 0) HorizonVerdictTone.WARN else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { showAddForm = !showAddForm },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (showAddForm) "Close Form" else "+ Log Station Supply Burn")
            }
            if (itemsNeedingRestock > 0) {
                OutlinedButton(
                    onClick = {
                        val (nextState, pushed) = V1200CommandSuite.pushBurnRateRestockToProcurement(
                            state = state,
                            safetyBufferPct = 10,
                        )
                        onUpdateState(nextState)
                        onShowToast("Pushed $pushed restock item(s) (+10% buffer) to Procurement List ✓")
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("🛒 Push Restock (+10%)")
                }
            }
        }

        if (showAddForm) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SupplyBurnCategory.ordered.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(SupplyBurnCategory.label(cat)) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = itemNameInput,
                    onValueChange = { itemNameInput = it },
                    label = { Text("Consumable Item (e.g. 4\" Roller Gauze)") },
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                    value = uomInput,
                    onValueChange = { uomInput = it },
                    label = { Text("Unit") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = packedInput,
                    onValueChange = { packedInput = it },
                    label = { Text("Qty Packed") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = remainingInput,
                    onValueChange = { remainingInput = it },
                    label = { Text("Leftover") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = unitCostInput,
                    onValueChange = { unitCostInput = it },
                    label = { Text("Unit $") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val cleanName = itemNameInput.trim()
                    if (cleanName.isBlank()) {
                        onShowToast("Enter an item name first")
                        return@Button
                    }
                    val packed = (packedInput.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val rem = (remainingInput.toIntOrNull() ?: 0).coerceIn(0, maxOf(packed, 0))
                    val cost = (unitCostInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val entry = SupplyBurnRateItem(
                        id = V1200CommandSuite.nextWave4Id("sbr"),
                        activityId = activeEvent?.id.orEmpty(),
                        itemName = cleanName,
                        category = selectedCategory,
                        unitOfMeasure = uomInput.trim().ifBlank { "ea" },
                        qtyPacked = packed,
                        qtyRemaining = rem,
                        unitCost = cost,
                    )
                    onUpdateState(state.copy(supplyBurnLog = state.supplyBurnLog + entry))
                    itemNameInput = ""
                    showAddForm = false
                    onShowToast("Logged burn rate for $cleanName (${entry.qtyBurned} used)")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("✅ Save Supply Burn-Rate Entry")
            }
        }

        if (state.supplyBurnLog.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.supplyBurnLog.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.itemName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f),
                                )
                                StatusPill(
                                    label = "Burned ${item.qtyBurned}/${item.qtyPacked} (${item.burnPct}%)",
                                    tone = when {
                                        item.burnPct >= 85 -> HorizonVerdictTone.URGENT
                                        item.burnPct >= 50 -> HorizonVerdictTone.WARN
                                        else -> HorizonVerdictTone.GOOD
                                    },
                                )
                            }
                            Text(
                                text = "${SupplyBurnCategory.label(item.category)} • Remaining: ${item.qtyRemaining} ${item.unitOfMeasure} • Used Cost: $${String.format(Locale.US, "%.2f", item.burnedTotalCost)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                supplyBurnLog = state.supplyBurnLog.map {
                                                    if (it.id == item.id) {
                                                        it.copy(qtyRemaining = (it.qtyRemaining - 1).coerceAtLeast(0))
                                                    } else it
                                                }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Used +1")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                supplyBurnLog = state.supplyBurnLog.map {
                                                    if (it.id == item.id) {
                                                        it.copy(qtyRemaining = (it.qtyRemaining + 1).coerceAtMost(it.qtyPacked))
                                                    } else it
                                                }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Leftover +1")
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                supplyBurnLog = state.supplyBurnLog.filterNot { it.id == item.id }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Remove")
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
// 6. BATCH PRINTABLE WEATHERPROOF STATION PLACARD & QR DOOR-SIGN PDF PACK
// =========================================================================

@Composable
fun V1200WeatherproofStationPlacardsCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeEvent = remember(state.activities, state.selectedCycleYear, trackScope) {
        resolveFocusedWave4Event(state, trackScope)
    }

    var placardMode by remember {
        mutableStateOf(
            when (trackScope) {
                ActivityTrack.SCOUTS_BSA -> "FIRST_AID"
                else -> "ROTATIONS"
            }
        )
    }
    var isGenerating by remember { mutableStateOf(false) }

    val webBaseUrl = remember { CloudSyncManager.getWebCompanionUrl(context) }
    val specs = remember(
        state.firstAidMeet,
        state.klondikeDerby,
        state.rotationConfig,
        state.customCompetitions,
        state.publicEventBoard,
        activeEvent,
        placardMode,
    ) {
        V1200CommandSuite.buildStationPlacardSpecs(
            state = state,
            focusedActivity = activeEvent,
            mode = placardMode,
            webBaseUrl = webBaseUrl,
        )
    }

    BentoCard {
        SectionHeaderRow(
            title = "🪧 Weatherproof Station Placard & QR Door-Sign PDF Pack",
            subtitle = "Multi-Page 8.5\"x11\" Printable Station Signs with Giant Station #, Radio Protocol, Rubric & Scannable Vector QR",
            trailing = {
                StatusPill(
                    label = "${specs.size} Page(s)",
                    tone = if (specs.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "FIRST_AID" to "🩹 First Aid (1..${state.firstAidMeet.scenarios.size})",
                "KLONDIKE" to "🛷 Klondike Towns (${state.klondikeDerby.towns.size})",
                "ROTATIONS" to "🔔 Bell Stations (${state.rotationConfig.stationNames.size})",
                "CUSTOM_COMP" to "🏆 Custom Scorecard",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = placardMode == key,
                    onClick = { placardMode = key },
                    label = { Text(label) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (specs.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    specs.take(4).forEach { sp ->
                        Text(
                            text = "Page ${sp.stationNumber}: ${sp.stationTitle} • ${sp.qrCaption}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (specs.size > 4) {
                        Text(
                            text = "+ ${specs.size - 4} more full-page placard(s)…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Button(
            onClick = {
                isGenerating = true
                val specsSnap = specs
                scope.launch {
                    val pdfRes = runCatching {
                        V1200CommandSuite.generateWeatherproofStationPlacardsPdf(
                            context = context,
                            placards = specsSnap,
                        )
                    }
                    isGenerating = false
                    pdfRes.onSuccess { pdf ->
                        shareWave4Pdf(
                            context = context,
                            pdfFile = pdf,
                            subject = "Frontier District Weatherproof Station Placards & QR Pack",
                            bodyText = "Attached: ${specsSnap.size}-page printable weatherproof station signs with scannable QR codes.",
                            chooserTitle = "Print or Share Station Placards PDF",
                            onError = onShowToast,
                        )
                    }.onFailure { err ->
                        onShowToast("Placard PDF failed: ${err.message}")
                    }
                }
            },
            enabled = !isGenerating,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (isGenerating) "Rendering Vector QR Placards…"
                else "🖨️ Export ${specs.size.coerceAtLeast(1)}-Page Station Placards & QR PDF"
            )
        }
    }
}
