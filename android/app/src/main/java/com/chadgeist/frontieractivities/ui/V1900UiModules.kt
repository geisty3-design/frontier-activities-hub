package com.chadgeist.frontieractivities.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.RunOfShowBlock
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

private fun shareV1900File(
    context: Context,
    file: File,
    mimeType: String,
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
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }.onFailure { err ->
        onError("Unable to share export: ${err.message}")
    }
}

private fun soundLivePillBell() {
    runCatching {
        val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95)
        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
    }
}

// =========================================================================
// 0. STICKY TOP IN-APP & ANDROID 16 LOCK-SCREEN LIVE COMMAND PILL BANNER
// =========================================================================

@Composable
fun V1900LiveCommandPillBanner(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val pill = state.liveCommandPill

    LaunchedEffect(
        pill.isActive,
        pill.headlineLabel,
        pill.subStatusLabel,
        pill.startedEpochMs,
        pill.countdownMinutes,
        state.rotationConfig.activePeriodNumber,
        state.derbyAndCheckIn.unitCheckIns.size,
    ) {
        EventTimerNotificationHelper.syncEventDayLiveCommandPill(context, state)
    }

    if (!pill.isActive) return

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(pill.isActive, pill.startedEpochMs) {
        while (pill.isActive) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Background 4s sync loop when HQ Command Room is also live
    val currentState by rememberUpdatedState(state)
    val currentUpdater by rememberUpdatedState(onUpdateState)
    LaunchedEffect(state.hqCommandRoom.isLive, state.hqCommandRoom.roomCode) {
        while (currentState.hqCommandRoom.isLive && currentState.hqCommandRoom.roomCode.isNotBlank()) {
            val (peers, pulses) = V1900CommandSuite.fetchPulsesFromCloudOrLanRoom(currentState.hqCommandRoom)
            var merged = currentState
            var changed = false
            pulses.forEach { p ->
                val after = V1900CommandSuite.applyHqRoomPulseToState(merged, p)
                if (after != merged) {
                    merged = after
                    changed = true
                }
            }
            if (peers != merged.hqCommandRoom.connectedPeerCount) {
                merged = merged.copy(
                    hqCommandRoom = merged.hqCommandRoom.copy(connectedPeerCount = peers),
                )
                changed = true
            }
            if (changed) currentUpdater(merged)
            delay(4000L)
        }
    }

    val slots = remember(state.rotationConfig) {
        V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
    }
    val totalPeriods = slots.size.coerceAtLeast(1)
    val curPeriod = state.rotationConfig.activePeriodNumber.coerceIn(1, totalPeriods)
    val baseStart = if (pill.startedEpochMs > 0L) pill.startedEpochMs else nowMs
    val endMs = baseStart + pill.countdownMinutes.coerceAtLeast(1) * 60_000L
    val remSec = ((endMs - nowMs) / 1000L).coerceAtLeast(0L)
    val mmSs = "%02d:%02d".format(Locale.US, remSec / 60L, remSec % 60L)
    val hydEval = V1830CommandSuite.evaluateHeatIndexHydrationTier(
        state.hydrationBellConfig.observedTempF,
        state.hydrationBellConfig.observedHumidityPct,
    )
    val headline = pill.headlineLabel.ifBlank { "Period $curPeriod/$totalPeriods Active" }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, EmeraldAccent.copy(alpha = 0.75f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🟢 LIVE COMMAND PILL • $headline",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = EmeraldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            if (pill.subStatusLabel.isNotBlank()) append("${pill.subStatusLabel} • ")
                            append("${state.derbyAndCheckIn.unitCheckIns.size} Units In • HI ${hydEval.heatIndexF}°F")
                            if (state.hqCommandRoom.isLive && state.hqCommandRoom.roomCode.isNotBlank()) {
                                append(" • ${state.hqCommandRoom.roomCode} (${state.hqCommandRoom.connectedPeerCount} peers)")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Copper400.copy(alpha = 0.2f),
                ) {
                    Text(
                        text = "⏱ $mmSs",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = Copper400,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        val nextP = (curPeriod % totalPeriods) + 1
                        val nextSlot = slots.firstOrNull { it.periodNumber == nextP }
                        val updated = state.copy(
                            rotationConfig = state.rotationConfig.copy(activePeriodNumber = nextP),
                            liveCommandPill = pill.copy(
                                headlineLabel = "Period $nextP/$totalPeriods Active",
                                subStatusLabel = nextSlot?.let { "${it.startClock}–${it.endClock}" }.orEmpty(),
                                countdownMinutes = state.rotationConfig.blockMinutes.coerceAtLeast(5),
                                startedEpochMs = System.currentTimeMillis(),
                            ),
                        )
                        onUpdateState(updated)
                        onShowToast("Advanced to Period $nextP/$totalPeriods")
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("⏭ Next", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        soundLivePillBell()
                        PixelPaVoiceAnnouncer.speak(
                            context,
                            V500CommandSuite.buildRotationBellPaAnnouncement(
                                slots.firstOrNull { it.periodNumber == curPeriod },
                            ),
                        )
                        onUpdateState(
                            state.copy(
                                liveCommandPill = pill.copy(
                                    subStatusLabel = "🔔 Bell ${V1900CommandSuite.nowClockLabel()}",
                                ),
                            ),
                        )
                        onShowToast("Sounded Rotation PA Bell")
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("🔔 PA Bell", maxLines = 1)
                }
                TextButton(
                    onClick = {
                        val updated = state.copy(liveCommandPill = pill.copy(isActive = false))
                        onUpdateState(updated)
                        EventTimerNotificationHelper.syncEventDayLiveCommandPill(context, updated)
                        onShowToast("Ended Lock-Screen Command Pill")
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text("✕ End")
                }
            }
        }
    }
}

// =========================================================================
// 1. HYBRID ON-DEVICE / DETERMINISTIC ZERO-PII CHAIR CO-PILOT CARD
// =========================================================================

@Composable
fun V1900HybridAiCoPilotCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    focusedActivityId: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scopedActivities = remember(state.activities, state.selectedCycleYear, trackScope) {
        state.activities.filter {
            it.cycleYear == state.selectedCycleYear && (trackScope == null || it.track == trackScope)
        }
    }
    var selectedActivityId by remember(focusedActivityId, scopedActivities) {
        mutableStateOf(
            focusedActivityId?.takeIf { id -> scopedActivities.any { it.id == id } }
                ?: scopedActivities.firstOrNull()?.id.orEmpty(),
        )
    }
    val targetActivity: DistrictActivity? = scopedActivities.firstOrNull { it.id == selectedActivityId }
        ?: state.activities.firstOrNull { it.id == focusedActivityId }
        ?: scopedActivities.firstOrNull()

    var selectedMode by remember { mutableStateOf(AiCoPilotMode.SCENARIO_AND_THEME) }
    var customFocus by remember { mutableStateOf("") }
    val latestDraft = state.aiCoPilotDrafts.firstOrNull()

    BentoCard {
        SectionHeaderRow(
            title = "🤖 Hybrid On-Device Chair Co-Pilot",
            subtitle = "Zero-PII guardrailed scenarios, 100-pt station rubrics, tote plans & zero-deficit audits",
            trailing = {
                StatusPill(label = "Zero-PII Guard", tone = HorizonVerdictTone.GOOD)
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AiCoPilotMode.ordered.forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                    label = { Text(AiCoPilotMode.label(mode)) },
                )
            }
        }

        if (scopedActivities.size > 1) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedActivities.forEach { act ->
                    FilterChip(
                        selected = act.id == targetActivity?.id,
                        onClick = { selectedActivityId = act.id },
                        label = { Text(act.title, maxLines = 1) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = customFocus,
            onValueChange = { customFocus = it },
            label = { Text("Optional Station / Theme / Budget Focus (Auto-Scrubbed Zero-PII)") },
            placeholder = { Text("e.g., Winter hypothermia sled rescue or Cast-Iron Dutch Oven rubric") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val draft = V1900CommandSuite.generateChairCoPilotDraft(
                        state = state,
                        activity = targetActivity,
                        mode = selectedMode,
                        customFocus = customFocus,
                        engineLabel = "Pixel On-Device Scouting Co-Pilot (Zero-PII)",
                    )
                    onUpdateState(
                        state.copy(aiCoPilotDrafts = (listOf(draft) + state.aiCoPilotDrafts).take(25)),
                    )
                    onShowToast("Generated ${AiCoPilotMode.label(selectedMode)}")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("✨ Generate Brief")
            }
            FilledTonalButton(
                onClick = {
                    val comp = V1900CommandSuite.buildCoPilotRubricCompetition(targetActivity, customFocus)
                    onUpdateState(
                        state.copy(customCompetitions = listOf(comp) + state.customCompetitions),
                    )
                    onShowToast("Adopted 100-Pt '${comp.title}' into Custom Scorecards ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🏆 Adopt 100-Pt Rubric")
            }
        }

        if (targetActivity != null) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    val skeleton = listOf(
                        RunOfShowBlock("ros-ai-1", "7:30 AM", "Support Team & Health Officer Radio Check (Ch 1 / Ch 3)", "Chair & EMT"),
                        RunOfShowBlock("ros-ai-2", "8:15 AM", "Single-Table Unit Leader Gate Check-In (Aggregate Headcount)", "Gate Lead"),
                        RunOfShowBlock("ros-ai-3", "8:50 AM", "Opening Flags & 30m Thunder-Hold Safety Briefing", "Activities Chair"),
                        RunOfShowBlock("ros-ai-4", "9:05 AM", "Morning Station Rotations / Heats Open", "Station Leads"),
                        RunOfShowBlock("ros-ai-5", "12:15 PM", "Lunch / Cracker-Barrel & Chief Judge Score Audit", "Chief Judge"),
                        RunOfShowBlock("ros-ai-6", "1:30 PM", "Closing Awards, Leave-No-Trace Clearance & Patch Handoff", "All Staff"),
                    )
                    onUpdateState(
                        state.copy(
                            activities = state.activities.map { a ->
                                if (a.id == targetActivity.id) a.copy(runOfShow = skeleton) else a
                            },
                        ),
                    )
                    onShowToast("Adopted 6-block Run-of-Show onto ${targetActivity.title}")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("⏱ Adopt 6-Block Run-of-Show onto ${targetActivity.title.take(24)}")
            }
        }

        if (latestDraft != null) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                            text = "${AiCoPilotMode.label(latestDraft.mode)} • ${latestDraft.activityTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                val pdf = V1900CommandSuite.generateChairCoPilotPdf(context, state, latestDraft)
                                shareV1900File(
                                    context = context,
                                    file = pdf,
                                    mimeType = "application/pdf",
                                    subject = "Frontier Chair Co-Pilot Briefing — ${latestDraft.activityTitle}",
                                    bodyText = latestDraft.outputMarkdown,
                                    chooserTitle = "Share Chair Co-Pilot Briefing PDF",
                                    onError = onShowToast,
                                )
                            },
                        ) {
                            Text("📄 PDF")
                        }
                    }
                    Text(
                        text = latestDraft.outputMarkdown,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

// =========================================================================
// 2. REAL-TIME MULTI-DEVICE HQ COMMAND ROOM (CLOUD SSE/REST + HOTSPOT LAN)
// =========================================================================

@Composable
fun V1900MultiDeviceHqRoomCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val room = state.hqCommandRoom
    val currentState by rememberUpdatedState(state)
    val currentUpdater by rememberUpdatedState(onUpdateState)

    var roomCodeInput by remember(room.roomCode) { mutableStateOf(room.roomCode) }
    var roomPinInput by remember(room.roomPin) { mutableStateOf(room.roomPin) }
    var deviceLabelInput by remember(room.myDeviceLabel) { mutableStateOf(room.myDeviceLabel) }
    var lanHostInput by remember(room.lanHostAddress) { mutableStateOf(room.lanHostAddress) }
    var lanServerActive by remember { mutableStateOf(V1900LanHotspotServer.isRunning()) }
    val localIp = remember(lanServerActive) { V1900LanHotspotServer.localIpv4Address() }

    // Quick pulse fields
    var gateUnitInput by remember { mutableStateOf("") }
    var gateYouthInput by remember { mutableStateOf("12") }
    var gateAdultInput by remember { mutableStateOf("3") }
    var carNumInput by remember { mutableStateOf("") }
    var carUnitInput by remember { mutableStateOf("") }
    var carWeightInput by remember { mutableStateOf("4.98") }

    fun emitRoomPulse(kind: String, summary: String, payload: JSONObject = JSONObject()) {
        val activeCfg = currentState.hqCommandRoom.let {
            if (it.roomCode.isBlank()) {
                it.copy(
                    roomCode = V1900CommandSuite.generateHqRoomCode(),
                    roomPin = it.roomPin.ifBlank { V1900CommandSuite.generateHqRoomPin() },
                    isLive = true,
                )
            } else it.copy(isLive = true)
        }
        val pulse = V1900CommandSuite.createHqPulse(activeCfg, kind, summary, payload)
        val updated = V1900CommandSuite.applyHqRoomPulseToState(
            currentState.copy(hqCommandRoom = activeCfg),
            pulse,
        )
        currentUpdater(updated)
        scope.launch {
            val sent = V1900CommandSuite.postPulseToCloudOrLanRoom(activeCfg, pulse)
            onShowToast(if (sent) "Broadcasted: $summary" else "Logged locally (offline queue): $summary")
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "📡 Multi-Device HQ Command Room",
            subtitle = "<300ms Cloud SSE + Zero-Internet Pixel Hotspot LAN relay across 2–12 Support Team devices",
            trailing = {
                StatusPill(
                    label = if (room.isLive && room.roomCode.isNotBlank()) {
                        "LIVE • ${room.connectedPeerCount} Peer(s)"
                    } else "Standby",
                    tone = if (room.isLive) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = roomCodeInput,
                onValueChange = { roomCodeInput = it.uppercase(Locale.US).trim() },
                label = { Text("Room Code") },
                placeholder = { Text("HQ-XXXXXX") },
                modifier = Modifier.weight(1.3f),
                singleLine = true,
            )
            OutlinedTextField(
                value = roomPinInput,
                onValueChange = { roomPinInput = it.filter { ch -> ch.isDigit() }.take(6) },
                label = { Text("PIN") },
                placeholder = { Text("4-digit") },
                modifier = Modifier.weight(0.8f),
                singleLine = true,
            )
        }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = deviceLabelInput,
            onValueChange = { deviceLabelInput = it },
            label = { Text("This Device Station Callsign") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HqRoomRole.ordered.forEach { role ->
                FilterChip(
                    selected = room.myRole == role,
                    onClick = {
                        onUpdateState(
                            state.copy(
                                hqCommandRoom = room.copy(
                                    myRole = role,
                                    myDeviceLabel = deviceLabelInput.ifBlank { HqRoomRole.label(role) },
                                ),
                            ),
                        )
                    },
                    label = { Text(HqRoomRole.label(role)) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val code = roomCodeInput.ifBlank { V1900CommandSuite.generateHqRoomCode() }
                    val pin = roomPinInput.ifBlank { V1900CommandSuite.generateHqRoomPin() }
                    roomCodeInput = code
                    roomPinInput = pin
                    val nextCfg = room.copy(
                        roomCode = code,
                        roomPin = pin,
                        myDeviceLabel = deviceLabelInput.ifBlank { "Chad Pixel HQ" },
                        lanHostAddress = lanHostInput.trim(),
                        isLive = true,
                    )
                    onUpdateState(state.copy(hqCommandRoom = nextCfg))
                    scope.launch {
                        val (peers, pulses) = V1900CommandSuite.fetchPulsesFromCloudOrLanRoom(nextCfg)
                        var merged = currentState.copy(
                            hqCommandRoom = nextCfg.copy(connectedPeerCount = peers),
                        )
                        pulses.forEach { p -> merged = V1900CommandSuite.applyHqRoomPulseToState(merged, p) }
                        currentUpdater(merged)
                    }
                    onShowToast("HQ Command Room $code LIVE (PIN $pin)")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (room.isLive) "🔄 Sync Room Now" else "🚀 Open / Join HQ Room")
            }
            OutlinedButton(
                onClick = {
                    val code = room.roomCode.ifBlank { roomCodeInput.ifBlank { V1900CommandSuite.generateHqRoomCode() } }
                    val base = state.vanityBaseUrl.ifBlank { V1900CommandSuite.DEFAULT_CLOUD_HQ_BASE_URL }.trimEnd('/')
                    val url = "$base/?hqRoom=$code&hqRole=${room.myRole}"
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Join Frontier HQ Command Room ($code)")
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Frontier Support Team Live HQ Room: $url\nRoom Code: $code • PIN: ${room.roomPin.ifBlank { roomPinInput }}\n(Zero Youth PII — Gate, 5.00oz Scale, Pit, Judges & Gym-TV)",
                        )
                    }
                    context.startActivity(Intent.createChooser(send, "Share HQ Room Link"))
                },
            ) {
                Text("🔗 Invite")
            }
        }

        // Local Pixel Wi-Fi Hotspot LAN Server (Zero-Internet HMSR Camp Mode)
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "📶 0-Internet Pixel Hotspot LAN Relay (Port ${V1900LanHotspotServer.DEFAULT_PORT})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (lanServerActive) "Hosting at http://$localIp:${V1900LanHotspotServer.DEFAULT_PORT}" else "Host on Chad's Pixel Hotspot or connect to peer IP",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = lanServerActive,
                        onCheckedChange = { enable ->
                            if (enable) {
                                val ok = V1900LanHotspotServer.startServer(
                                    expectedRoomCode = { currentState.hqCommandRoom.roomCode },
                                    expectedPin = { currentState.hqCommandRoom.roomPin },
                                    onPulseReceived = { incoming ->
                                        scope.launch(Dispatchers.Main) {
                                            currentUpdater(V1900CommandSuite.applyHqRoomPulseToState(currentState, incoming))
                                        }
                                    },
                                )
                                lanServerActive = ok
                                onShowToast(
                                    if (ok) "Hotspot LAN Relay active on $localIp:${V1900LanHotspotServer.DEFAULT_PORT}"
                                    else "LAN port busy",
                                )
                            } else {
                                V1900LanHotspotServer.stopServer()
                                lanServerActive = false
                                onShowToast("Stopped Hotspot LAN Relay")
                            }
                        },
                    )
                }
                OutlinedTextField(
                    value = lanHostInput,
                    onValueChange = {
                        lanHostInput = it
                        onUpdateState(state.copy(hqCommandRoom = room.copy(lanHostAddress = it.trim())))
                    },
                    label = { Text("Optional Peer Hotspot Host IP (e.g., 192.168.43.1:8787)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }

        // Fast Operational Station Pulses
        Spacer(Modifier.height(10.dp))
        Text(
            text = "⚡ Instant Station Pulses (Auto-Merges Across All Room Devices)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = gateUnitInput,
                onValueChange = { gateUnitInput = it },
                label = { Text("Unit #") },
                placeholder = { Text("Pack 412") },
                modifier = Modifier.weight(1.2f),
                singleLine = true,
            )
            OutlinedTextField(
                value = gateYouthInput,
                onValueChange = { gateYouthInput = it.filter { c -> c.isDigit() }.take(3) },
                label = { Text("Youth") },
                modifier = Modifier.weight(0.7f),
                singleLine = true,
            )
            OutlinedTextField(
                value = gateAdultInput,
                onValueChange = { gateAdultInput = it.filter { c -> c.isDigit() }.take(3) },
                label = { Text("Adults") },
                modifier = Modifier.weight(0.7f),
                singleLine = true,
            )
            FilledTonalButton(
                onClick = {
                    val u = gateUnitInput.trim()
                    if (u.isBlank()) {
                        onShowToast("Enter Unit # (e.g. Pack 412 or Troop 515)")
                        return@FilledTonalButton
                    }
                    val y = gateYouthInput.toIntOrNull() ?: 0
                    val a = gateAdultInput.toIntOrNull() ?: 2
                    emitRoomPulse(
                        kind = "GATE_UNIT_CHECKIN",
                        summary = "$u Checked In ($y Youth / $a Adults)",
                        payload = JSONObject()
                            .put("unitLabel", u)
                            .put("youthCount", y)
                            .put("adultCount", a),
                    )
                    gateUnitInput = ""
                },
            ) {
                Text("Gate ✓")
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = carNumInput,
                onValueChange = { carNumInput = it.trim() },
                label = { Text("Car #") },
                placeholder = { Text("104") },
                modifier = Modifier.weight(0.8f),
                singleLine = true,
            )
            OutlinedTextField(
                value = carUnitInput,
                onValueChange = { carUnitInput = it },
                label = { Text("Pack #") },
                placeholder = { Text("Pack 412") },
                modifier = Modifier.weight(1.1f),
                singleLine = true,
            )
            OutlinedTextField(
                value = carWeightInput,
                onValueChange = { carWeightInput = it },
                label = { Text("Oz") },
                modifier = Modifier.weight(0.8f),
                singleLine = true,
            )
            FilledTonalButton(
                onClick = {
                    val c = carNumInput.trim()
                    if (c.isBlank()) {
                        onShowToast("Enter Car # (Zero Youth PII)")
                        return@FilledTonalButton
                    }
                    val w = carWeightInput.toDoubleOrNull() ?: 5.00
                    val u = carUnitInput.trim().ifBlank { "Pack" }
                    if (w <= 5.00) {
                        emitRoomPulse(
                            kind = "DERBY_SCALE_PASS",
                            summary = "Car #$c ($u) PASSED Scale @ ${"%.2f".format(Locale.US, w)} oz ✓",
                            payload = JSONObject().put("carNumber", c).put("unitLabel", u).put("weightOz", w),
                        )
                    } else {
                        emitRoomPulse(
                            kind = "PIT_REPAIR_QUEUE",
                            summary = "Car #$c ($u) → Pit Repair (${"%.2f".format(Locale.US, w)} oz > 5.00 oz)",
                            payload = JSONObject().put("carNumber", c).put("unitLabel", u).put("weightOz", w),
                        )
                    }
                    carNumInput = ""
                },
            ) {
                Text("Scale")
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
                    val nextP = (state.rotationConfig.activePeriodNumber % slots.size.coerceAtLeast(1)) + 1
                    emitRoomPulse(
                        kind = "ADVANCE_ROTATION",
                        summary = "Advanced all stations to Period $nextP",
                        payload = JSONObject().put("periodNumber", nextP),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("⏭ Next Period")
            }
            OutlinedButton(
                onClick = {
                    emitRoomPulse(
                        kind = "PARKING_STATUS",
                        summary = "Parking Marshal: Overflow Lot Active",
                        payload = JSONObject().put("status", ParkingTrafficStatus.OVERFLOW_FIELD_ACTIVE),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🅿️ Overflow")
            }
        }

        if (room.recentPulses.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Recent Live HQ Room Pulses (${room.recentPulses.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            room.recentPulses.take(6).forEach { p ->
                Text(
                    text = "• [${p.timestampLabel}] ${p.senderLabel}: ${p.summary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

// =========================================================================
// 3. INTERACTIVE OFFLINE GEOJSON / GPX CAMP & TRAIL MAP ENGINE
// =========================================================================

@Composable
fun V1900OfflineVectorTrailMapCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg = state.offlineTrailMap

    var venueTitleInput by remember(cfg.venueTitle) { mutableStateOf(cfg.venueTitle) }
    var wpName by remember { mutableStateOf("") }
    var wpCategory by remember { mutableStateOf(TrailWaypointCategory.YUKON_TOWN) }
    var wpLat by remember { mutableStateOf("40.6368") }
    var wpLon by remember { mutableStateOf("-76.0285") }

    val mapImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
            }
            if (raw.isBlank()) {
                onShowToast("Selected file was empty")
                return@launch
            }
            runCatching {
                val updatedMap = if (raw.trimStart().startsWith("<")) {
                    V1900CommandSuite.parseGpxTrailMap(raw, cfg)
                } else {
                    V1900CommandSuite.parseGeoJsonTrailMap(raw, cfg)
                }
                onUpdateState(state.copy(offlineTrailMap = updatedMap))
                onShowToast("Imported ${updatedMap.waypoints.size} GPS waypoints & ${updatedMap.trails.size} trail(s) offline ✓")
            }.onFailure { err ->
                onShowToast("GeoJSON/GPX parse error: ${err.message}")
            }
        }
    }

    val activeTarget = cfg.waypoints.firstOrNull { it.id == cfg.activeTargetWaypointId }
        ?: cfg.waypoints.firstOrNull()
    val activeBearing = activeTarget?.let {
        V1900CommandSuite.computeGeodesicBearingAndDistance(
            cfg.observerLat,
            cfg.observerLon,
            it.lat,
            it.lon,
            cfg.magneticDeclinationDeg,
        )
    }

    BentoCard {
        SectionHeaderRow(
            title = "🗺️ Offline GeoJSON / GPX Camp & Trail Map",
            subtitle = "Zero-bar vector trail canvas, 11.5°W magnetic compass bearings,Watch 4 Wayfinder & Landscape PDF",
            trailing = {
                StatusPill(
                    label = "${cfg.waypoints.size} Pins • ${cfg.trails.size} Trails",
                    tone = if (cfg.waypoints.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = venueTitleInput,
            onValueChange = {
                venueTitleInput = it
                onUpdateState(state.copy(offlineTrailMap = cfg.copy(venueTitle = it)))
            },
            label = { Text("Camp / Reservation Map Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Spacer(Modifier.height(8.dp))
        // Interactive Vector Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(Color(0xFF071B22), RoundedCornerShape(16.dp))
                .border(1.dp, EmeraldAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(10.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val gridColor = Color(0xFF173A47)
                for (g in 1..4) {
                    drawLine(gridColor, Offset(w * g / 5f, 0f), Offset(w * g / 5f, h), strokeWidth = 1f)
                    drawLine(gridColor, Offset(0f, h * g / 5f), Offset(w, h * g / 5f), strokeWidth = 1f)
                }

                val allLats = cfg.waypoints.map { it.lat } + cfg.trails.flatMap { t -> t.points.map { it.lat } } + cfg.observerLat
                val allLons = cfg.waypoints.map { it.lon } + cfg.trails.flatMap { t -> t.points.map { it.lon } } + cfg.observerLon
                val minLat = (allLats.minOrNull() ?: 40.632) - 0.0007
                val maxLat = (allLats.maxOrNull() ?: 40.639) + 0.0007
                val minLon = (allLons.minOrNull() ?: -76.032) - 0.0007
                val maxLon = (allLons.maxOrNull() ?: -76.024) + 0.0007

                fun px(lon: Double): Float {
                    val r = ((lon - minLon) / (maxLon - minLon).coerceAtLeast(0.0001)).toFloat().coerceIn(0f, 1f)
                    return 16f + r * (w - 32f)
                }

                fun py(lat: Double): Float {
                    val r = ((lat - minLat) / (maxLat - minLat).coerceAtLeast(0.0001)).toFloat().coerceIn(0f, 1f)
                    return h - 16f - r * (h - 32f)
                }

                cfg.trails.forEach { tr ->
                    if (tr.points.size >= 2) {
                        val path = Path()
                        tr.points.forEachIndexed { idx, pt ->
                            val x = px(pt.lon)
                            val y = py(pt.lat)
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = EmeraldAccent, style = Stroke(width = 4f))
                    }
                }

                val hqOffset = Offset(px(cfg.observerLon), py(cfg.observerLat))
                if (activeTarget != null) {
                    val targetOffset = Offset(px(activeTarget.lon), py(activeTarget.lat))
                    drawLine(
                        color = Copper400,
                        start = hqOffset,
                        end = targetOffset,
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )
                }

                cfg.waypoints.forEach { wp ->
                    val pt = Offset(px(wp.lon), py(wp.lat))
                    val pinColor = when (wp.category) {
                        TrailWaypointCategory.MEDICAL, TrailWaypointCategory.EMS_GATE -> Color(0xFFF87171)
                        TrailWaypointCategory.HQ, TrailWaypointCategory.SHELTER -> Color(0xFF38BDF8)
                        else -> Copper400
                    }
                    val radius = if (wp.id == activeTarget?.id) 10f else 7f
                    drawCircle(color = pinColor, radius = radius, center = pt)
                }
            }

            Text(
                text = "🧭 N ↑ (${cfg.magneticDeclinationDeg}°W Mag)",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldAccent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd),
            )
            if (activeTarget != null && activeBearing != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC050E12),
                    modifier = Modifier.align(Alignment.BottomStart),
                ) {
                    Text(
                        text = "🎯 ${activeTarget.name}: ${activeBearing.summaryLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Copper400,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            } else if (cfg.waypoints.isEmpty()) {
                Text(
                    text = "Import .geojson / .gpx, plot a waypoint, or load optional HMSR Trail Pack below",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA7C4CE),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = { mapImportLauncher.launch("*/*") }) {
                Text("📂 Import GeoJSON / GPX")
            }
            FilledTonalButton(
                onClick = {
                    val preset = V1900CommandSuite.buildHmsrPresetTrailPack()
                    onUpdateState(state.copy(offlineTrailMap = preset))
                    onShowToast("Loaded optional HMSR 7-Waypoint & Klondike Loop Pack")
                },
            ) {
                Text("🏔️ Load HMSR Pack")
            }
            OutlinedButton(
                onClick = {
                    val pdf = V1900CommandSuite.generateOfflineCampTrailMapPdf(context, state)
                    shareV1900File(
                        context = context,
                        file = pdf,
                        mimeType = "application/pdf",
                        subject = "Frontier Offline Camp & Trail Map — ${cfg.venueTitle}",
                        bodyText = "Offline Vector Camp & Trail Map with 11.5°W Magnetic Compass Bearings.",
                        chooserTitle = "Share Landscape Vector Trail Map PDF",
                        onError = onShowToast,
                    )
                },
            ) {
                Text("📄 Map PDF")
            }
            OutlinedButton(
                onClick = {
                    val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
                    val f = File(dir, "frontier_trail_map.geojson")
                    f.writeText(V1900CommandSuite.exportTrailMapToGeoJson(cfg))
                    shareV1900File(
                        context, f, "application/geo+json",
                        "Frontier GeoJSON Trail Map", "GeoJSON export", "Export GeoJSON", onShowToast,
                    )
                },
            ) {
                Text("⬇ GeoJSON")
            }
            OutlinedButton(
                onClick = {
                    val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
                    val f = File(dir, "frontier_trail_map.gpx")
                    f.writeText(V1900CommandSuite.exportTrailMapToGpx(cfg))
                    shareV1900File(
                        context, f, "application/gpx+xml",
                        "Frontier GPX Trail Map", "GPX 1.1 export", "Export GPX", onShowToast,
                    )
                },
            ) {
                Text("⬇ GPX")
            }
        }

        // Manual GPS Waypoint Plotter
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TrailWaypointCategory.ordered.forEach { cat ->
                FilterChip(
                    selected = wpCategory == cat,
                    onClick = { wpCategory = cat },
                    label = { Text(TrailWaypointCategory.label(cat)) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = wpName,
                onValueChange = { wpName = it },
                label = { Text("Waypoint") },
                placeholder = { Text("Yukon Town 2") },
                modifier = Modifier.weight(1.2f),
                singleLine = true,
            )
            OutlinedTextField(
                value = wpLat,
                onValueChange = { wpLat = it },
                label = { Text("Lat") },
                modifier = Modifier.weight(0.9f),
                singleLine = true,
            )
            OutlinedTextField(
                value = wpLon,
                onValueChange = { wpLon = it },
                label = { Text("Lon") },
                modifier = Modifier.weight(0.9f),
                singleLine = true,
            )
            FilledTonalButton(
                onClick = {
                    val lat = wpLat.toDoubleOrNull()
                    val lon = wpLon.toDoubleOrNull()
                    if (wpName.isBlank() || lat == null || lon == null) {
                        onShowToast("Enter waypoint name & valid WGS84 Lat/Lon")
                        return@FilledTonalButton
                    }
                    val wp = TrailWaypoint(
                        id = "wp-${System.currentTimeMillis()}",
                        name = V1900CommandSuite.scrubTextForZeroPiiAi(wpName.trim()),
                        category = wpCategory,
                        lat = lat,
                        lon = lon,
                    )
                    onUpdateState(
                        state.copy(
                            offlineTrailMap = cfg.copy(
                                activeTargetWaypointId = wp.id,
                                waypoints = cfg.waypoints + wp,
                            ),
                        ),
                    )
                    wpName = ""
                    onShowToast("Plotted ${wp.name} & synced to Watch 4 Wayfinder ✓")
                },
            ) {
                Text("+ Pin")
            }
        }

        if (cfg.waypoints.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            cfg.waypoints.take(8).forEach { wp ->
                val brg = V1900CommandSuite.computeGeodesicBearingAndDistance(
                    cfg.observerLat, cfg.observerLon, wp.lat, wp.lon, cfg.magneticDeclinationDeg,
                )
                val isTarget = wp.id == activeTarget?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onUpdateState(
                                state.copy(offlineTrailMap = cfg.copy(activeTargetWaypointId = wp.id)),
                            )
                            onShowToast("Watch 4 Wayfinder target → ${wp.name}")
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${if (isTarget) "🎯 " else "• "}${wp.name} (${TrailWaypointCategory.label(wp.category)})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isTarget) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isTarget) Copper400 else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = brg.summaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    offlineTrailMap = cfg.copy(
                                        waypoints = cfg.waypoints.filterNot { it.id == wp.id },
                                    ),
                                ),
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

// =========================================================================
// 4. ANDROID 16 PROMOTED LOCK-SCREEN LIVE COMMAND PILL CONTROL CARD
// =========================================================================

@Composable
fun V1900LiveCommandPillControlCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val pill = state.liveCommandPill
    var headlineInput by remember(pill.headlineLabel) { mutableStateOf(pill.headlineLabel) }
    var subStatusInput by remember(pill.subStatusLabel) { mutableStateOf(pill.subStatusLabel) }
    var minsInput by remember(pill.countdownMinutes) { mutableStateOf(pill.countdownMinutes.toString()) }

    BentoCard {
        SectionHeaderRow(
            title = "💊 Android 16 Lock-Screen Event-Day Command Pill",
            subtitle = "Promoted Live Update on Pixel lock screen & status bar with 1-tap Next Block & PA Bell",
            trailing = {
                StatusPill(
                    label = if (pill.isActive) "LIVE ON LOCK SCREEN" else "Ready",
                    tone = if (pill.isActive) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = headlineInput,
                onValueChange = { headlineInput = it },
                label = { Text("Headline Override (Optional)") },
                placeholder = { Text("Period ${state.rotationConfig.activePeriodNumber} Active") },
                modifier = Modifier.weight(1.4f),
                singleLine = true,
            )
            OutlinedTextField(
                value = minsInput,
                onValueChange = { minsInput = it.filter { c -> c.isDigit() }.take(3) },
                label = { Text("Block Min") },
                modifier = Modifier.weight(0.7f),
                singleLine = true,
            )
        }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = subStatusInput,
            onValueChange = { subStatusInput = it },
            label = { Text("Lock-Screen Sub-Status (Radio Net / Track / Range Note)") },
            placeholder = { Text("Ch 1 HQ • Ch 3 EMT • Scale Open") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val mins = (minsInput.toIntOrNull() ?: state.rotationConfig.blockMinutes).coerceIn(1, 240)
                    val next = state.copy(
                        liveCommandPill = pill.copy(
                            isActive = true,
                            headlineLabel = headlineInput.trim(),
                            subStatusLabel = subStatusInput.trim(),
                            countdownMinutes = mins,
                            startedEpochMs = System.currentTimeMillis(),
                        ),
                    )
                    onUpdateState(next)
                    EventTimerNotificationHelper.syncEventDayLiveCommandPill(context, next)
                    onShowToast("Posted Android 16 Promoted Lock-Screen Command Pill ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (pill.isActive) "🔄 Restart Countdown" else "🚀 Launch Command Pill")
            }
            if (pill.isActive) {
                OutlinedButton(
                    onClick = {
                        val next = state.copy(liveCommandPill = pill.copy(isActive = false))
                        onUpdateState(next)
                        EventTimerNotificationHelper.syncEventDayLiveCommandPill(context, next)
                        onShowToast("Dismissed Lock-Screen Command Pill")
                    },
                ) {
                    Text("⏹ Stop")
                }
            }
        }
    }
}

// =========================================================================
// 5. SMART DOCUMENT & VENDOR INVOICE ML KIT OCR TABLE IMPORTER CARD
// =========================================================================

@Composable
fun V1900SmartDocOcrTableImporterCard(
    state: ActivitiesHubState,
    focusedActivityId: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rawDocText by remember { mutableStateOf("") }
    var ocrBusy by remember { mutableStateOf(false) }
    val yearActivities = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }
    var targetActivityId by remember(focusedActivityId, yearActivities) {
        mutableStateOf(focusedActivityId ?: yearActivities.firstOrNull()?.id.orEmpty())
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        ocrBusy = true
        scope.launch {
            val res = OcrReceiptAndScoreScanner.recognizeTextFromImageUri(context, uri)
            ocrBusy = false
            res.onSuccess { (recognized, _) ->
                rawDocText = recognized
                onShowToast("ML Kit extracted ${recognized.lines().count { it.isNotBlank() }} line(s) ✓")
            }.onFailure { err ->
                onShowToast("ML Kit OCR failed: ${err.message}")
            }
        }
    }

    val parsed = remember(rawDocText) {
        if (rawDocText.isBlank()) null else V1900CommandSuite.parseSmartDocumentOcrTable(rawDocText)
    }

    BentoCard {
        SectionHeaderRow(
            title = "🧾 Smart Document & Vendor Invoice OCR Importer",
            subtitle = "Snap/pick vendor quotes, Scout Shop invoices or flyers -> auto-extract ext. 1212 ledger items, dates & tasks",
            trailing = {
                StatusPill(
                    label = if (ocrBusy) "Scanning..." else "ML Kit On-Device",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { photoPickerLauncher.launch("image/*") },
                enabled = !ocrBusy,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (ocrBusy) "⏳ Running ML Kit OCR..." else "📷 Scan Invoice / Flyer Photo")
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = rawDocText,
            onValueChange = { rawDocText = it },
            label = { Text("Extracted or Pasted Invoice / Flyer Text (Zero-PII)") },
            placeholder = { Text("Crown Trophy Reading\n2027-10-16\n150 x Embroidered Event Patches 285.00\n- Submit final artwork 45 days out") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 6,
        )

        if (parsed != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Detected Vendor: ${parsed.vendorOrSource} • Date: ${parsed.invoiceDate}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${parsed.lineItems.size} Price Row(s) (${"$%.2f".format(parsed.detectedTotal)}) • ${parsed.extractedDates.size} Date(s) • ${parsed.extractedChecklistTasks.size} Task(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldAccent,
                    )
                    parsed.lineItems.take(4).forEach { li ->
                        Text(
                            text = "• [${li.category}] ${li.quantity}× ${li.description} — ${"$%.2f".format(li.lineTotal)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    parsed.extractedChecklistTasks.take(3).forEach { t ->
                        Text(
                            text = "☐ $t",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val (updatedState, msg) = V1900CommandSuite.importSmartDocIntoState(
                        state = state,
                        parsed = parsed,
                        targetActivityId = targetActivityId,
                    )
                    onUpdateState(updatedState)
                    rawDocText = ""
                    onShowToast(msg)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("📥 Import into Accounting Ledger (ext. 1212) & Playbook")
            }
        }
    }
}

// =========================================================================
// 6. 48-HOUR PRE-EVENT "DRESS REHEARSAL" 25-POINT READINESS SIMULATOR CARD
// =========================================================================

@Composable
fun V1900DressRehearsalSimulatorCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    focusedActivityId: String? = null,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scopedActivities = remember(state.activities, state.selectedCycleYear, trackScope) {
        state.activities.filter {
            it.cycleYear == state.selectedCycleYear && (trackScope == null || it.track == trackScope)
        }
    }
    var selectedId by remember(focusedActivityId, scopedActivities) {
        mutableStateOf(
            focusedActivityId?.takeIf { id -> scopedActivities.any { it.id == id } }
                ?: scopedActivities.firstOrNull()?.id.orEmpty(),
        )
    }
    val targetAct = scopedActivities.firstOrNull { it.id == selectedId }
        ?: state.activities.firstOrNull { it.id == focusedActivityId }
        ?: scopedActivities.firstOrNull()

    var showIssuesOnly by remember { mutableStateOf(false) }
    val report = remember(state, targetAct) {
        V1900CommandSuite.runDressRehearsalSimulator(state, targetAct)
    }

    BentoCard {
        SectionHeaderRow(
            title = "🛫 48-Hour Pre-Event Dress Rehearsal",
            subtitle = "Automated 25-point readiness audit across Governance, SAFE/NCAP, Maps, Weather & Fiscal",
            trailing = {
                StatusPill(label = "${report.readinessScorePct}% • ${report.verdict}", tone = report.tone)
            },
        )

        if (scopedActivities.size > 1) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedActivities.forEach { act ->
                    FilterChip(
                        selected = act.id == targetAct?.id,
                        onClick = { selectedId = act.id },
                        label = { Text(act.title, maxLines = 1) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "${report.verdictBadge} • PASS ${report.passCount} • WARN ${report.warnCount} • HOLD ${report.holdCount}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = when (report.tone) {
                HorizonVerdictTone.GOOD -> EmeraldAccent
                HorizonVerdictTone.URGENT -> MaterialTheme.colorScheme.error
                else -> Copper400
            },
        )

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !showIssuesOnly,
                onClick = { showIssuesOnly = false },
                label = { Text("All 25 Gates") },
            )
            FilterChip(
                selected = showIssuesOnly,
                onClick = { showIssuesOnly = true },
                label = { Text("Punch List (${report.warnCount + report.holdCount})") },
            )
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = {
                    val pdf = V1900CommandSuite.generateDressRehearsalPdf(context, state, report)
                    shareV1900File(
                        context = context,
                        file = pdf,
                        mimeType = "application/pdf",
                        subject = "Frontier 48-Hour Dress Rehearsal Flight Check — ${report.activityTitle}",
                        bodyText = "${report.activityTitle}: ${report.verdictBadge}",
                        chooserTitle = "Share 1-Page Flight-Check PDF",
                        onError = onShowToast,
                    )
                },
            ) {
                Text("📄 Flight PDF")
            }
        }

        Spacer(Modifier.height(8.dp))
        val visibleChecks = if (showIssuesOnly) {
            report.checks.filter { it.status != "PASS" }
        } else {
            report.checks
        }
        if (visibleChecks.isEmpty()) {
            Text(
                text = "🟢 Zero open punch-list items! All 25 preflight gates passed.",
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldAccent,
            )
        } else {
            visibleChecks.forEach { chk ->
                val icon = when (chk.status) {
                    "PASS" -> "✅"
                    "HOLD" -> "🛑"
                    else -> "⚠️"
                }
                Column(modifier = Modifier.padding(vertical = 3.dp)) {
                    Text(
                        text = "$icon ${chk.title} — ${chk.detail}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (chk.status == "PASS") FontWeight.Normal else FontWeight.SemiBold,
                    )
                    if (chk.status != "PASS" && chk.actionFix.isNotBlank()) {
                        Text(
                            text = "   ↳ Fix: ${chk.actionFix}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Copper400,
                        )
                    }
                }
            }
        }
    }
}
