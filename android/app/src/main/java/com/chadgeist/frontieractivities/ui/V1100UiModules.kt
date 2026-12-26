package com.chadgeist.frontieractivities.ui

import android.content.Context
import android.content.Intent
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.*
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun shareWave3Pdf(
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
// 1. FIELD MARSHAL NIGHT-STROBE, WHISTLE TONE & FLOOR TIMER TOOLBAR
// =========================================================================

@Composable
fun V1100FieldMarshalToolbarCard(
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var activeTorchMode by remember { mutableStateOf<String?>(null) }
    var floorRemainingSec by remember { mutableIntStateOf(60) }
    var floorRunning by remember { mutableStateOf(false) }

    LaunchedEffect(floorRunning) {
        while (floorRunning && floorRemainingSec > 0) {
            delay(1000L)
            floorRemainingSec -= 1
            if (floorRemainingSec == 10 || floorRemainingSec in 1..3) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            if (floorRemainingSec <= 0) {
                floorRunning = false
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                FieldMarshalAudioSynthesizer.playMarshalWhistleBlast(durationMs = 800)
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "Field Marshal Strobe, Whistle & Floor Timer",
            subtitle = "1-thumb evening Camporee torch/strobe, zero-asset dual-tone referee whistle & rapid gym floor timer.",
            trailing = {
                StatusPill(
                    label = if (floorRunning) formatMarshalClock(floorRemainingSec) else "Marshal Ready",
                    tone = if (floorRunning) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
                )
            },
        )

        // Whistle & PA Quick Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    scope.launch {
                        FieldMarshalAudioSynthesizer.playMarshalWhistleBlast(durationMs = 680, tripleAttentionBlast = false)
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📣 1-Tap Whistle")
            }
            FilledTonalButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    scope.launch {
                        FieldMarshalAudioSynthesizer.playMarshalWhistleBlast(tripleAttentionBlast = true)
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🚨 3-Blast Attention")
            }
            OutlinedButton(
                onClick = {
                    FieldMarshalAudioSynthesizer.stop()
                    PixelPaVoiceAnnouncer.speak(
                        context,
                        "Attention on the floor! One minute to clear staging and report to your next station.",
                    )
                },
            ) {
                Text("🔊 PA Call")
            }
        }

        // Full-Screen Torch & Strobe Modes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MarshalTorchMode.ordered.forEach { mode ->
                AssistChip(
                    onClick = { activeTorchMode = mode },
                    label = { Text(MarshalTorchMode.label(mode)) },
                )
            }
        }

        // 1-Thumb Floor Countdown Presets (30s / 60s / 2m / 5m)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Floor Timer: ${formatMarshalClock(floorRemainingSec)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (floorRunning) Copper400 else MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = {
                                if (floorRemainingSec <= 0) floorRemainingSec = 60
                                floorRunning = !floorRunning
                            },
                        ) {
                            Text(if (floorRunning) "Pause" else "Start")
                        }
                        TextButton(
                            onClick = {
                                floorRunning = false
                                floorRemainingSec = 60
                            },
                        ) {
                            Text("Reset")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(30 to "30s", 60 to "60s", 120 to "2m", 300 to "5m").forEach { (sec, lbl) ->
                        OutlinedButton(
                            onClick = {
                                floorRemainingSec = sec
                                floorRunning = true
                                onShowToast("Started $lbl floor countdown")
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            Text(lbl)
                        }
                    }
                }
            }
        }
    }

    activeTorchMode?.let { mode ->
        FullScreenMarshalTorchDialog(
            initialMode = mode,
            onDismiss = { activeTorchMode = null },
        )
    }
}

@Composable
private fun FullScreenMarshalTorchDialog(
    initialMode: String,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf(initialMode) }
    var strobePhaseOn by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    // Morse SOS pattern: 3 short, 3 long, 3 short
    LaunchedEffect(mode) {
        when (mode) {
            MarshalTorchMode.AMBER_STROBE -> {
                while (true) {
                    strobePhaseOn = true
                    delay(210L)
                    strobePhaseOn = false
                    delay(210L)
                }
            }
            MarshalTorchMode.SOS_BEACON -> {
                val pattern = listOf(
                    180L to true, 160L to false, 180L to true, 160L to false, 180L to true, 360L to false,
                    500L to true, 180L to false, 500L to true, 180L to false, 500L to true, 360L to false,
                    180L to true, 160L to false, 180L to true, 160L to false, 180L to true, 850L to false,
                )
                while (true) {
                    for ((ms, on) in pattern) {
                        strobePhaseOn = on
                        delay(ms)
                    }
                }
            }
            else -> {
                strobePhaseOn = true
            }
        }
    }

    val bgColor = when (mode) {
        MarshalTorchMode.RED_NIGHT_VISION -> Color(0xFFB91C1C)
        MarshalTorchMode.WHITE_FLOOD -> Color.White
        MarshalTorchMode.AMBER_STROBE -> if (strobePhaseOn) Color(0xFFF59E0B) else Color(0xFF090D10)
        MarshalTorchMode.SOS_BEACON -> if (strobePhaseOn) Color(0xFFEF4444) else Color(0xFF090D10)
        else -> Color(0xFFB91C1C)
    }
    val fgColor = if (mode == MarshalTorchMode.WHITE_FLOOD || (strobePhaseOn && mode == MarshalTorchMode.AMBER_STROBE)) {
        Color(0xFF09141A)
    } else {
        Color.White
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = MarshalTorchMode.label(mode),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = fgColor,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (mode == MarshalTorchMode.RED_NIGHT_VISION) {
                        "Preserves natural night vision during evening Camporee tent checks & trail walks."
                    } else {
                        "High-visibility Frontier Marshal beacon active."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = fgColor.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MarshalTorchMode.ordered.forEach { m ->
                        FilledTonalButton(onClick = { mode = m }) {
                            Text(MarshalTorchMode.label(m).take(16))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                FieldMarshalAudioSynthesizer.playMarshalWhistleBlast(durationMs = 700)
                            }
                        },
                    ) {
                        Text("📣 Sound Whistle")
                    }
                    OutlinedButton(onClick = onDismiss) {
                        Text("✕ Exit Torch", color = fgColor)
                    }
                }
            }
        }
    }
}

private fun formatMarshalClock(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", safe / 60, safe % 60)
}

// =========================================================================
// 2. INTERACTIVE SCOUTING AMERICA SAFE & SHOOTING SPORTS PRE-FLIGHT VAULT
// =========================================================================

@Composable
fun V1100SafeAndRangePreflightCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val scopedEvents = remember(state.activities, trackScope) {
        if (trackScope != null) {
            state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
        } else {
            state.activities
        }
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()

    var selectedDiscipline by remember { mutableStateOf(SafeRangeDiscipline.ARCHERY) }

    val activeRecord = remember(state.safeRangeSignOffs, activeEvent?.id, selectedDiscipline) {
        val actId = activeEvent?.id.orEmpty()
        state.safeRangeSignOffs.firstOrNull {
            it.activityId == actId && it.discipline == selectedDiscipline
        } ?: SafeRangePreflightRecord(
            id = "sr-${actId.ifBlank { "dist" }}-$selectedDiscipline",
            activityId = actId,
            discipline = selectedDiscipline,
            rangemasterOrLeadName = "",
            verifierTwoDeepName = state.profile.name,
            bayCount = 8,
        )
    }

    fun upsertRecord(updated: SafeRangePreflightRecord) {
        val others = state.safeRangeSignOffs.filterNot {
            it.activityId == updated.activityId && it.discipline == updated.discipline
        }
        onUpdateState(state.copy(safeRangeSignOffs = others + updated))
    }

    val checklistItems = remember(selectedDiscipline) {
        V1100CommandSuite.checklistItemsForDiscipline(selectedDiscipline)
    }
    val eventScopedRecords = remember(state.safeRangeSignOffs, activeEvent?.id) {
        val actId = activeEvent?.id.orEmpty()
        state.safeRangeSignOffs.filter { it.activityId == actId }
    }
    val signedCount = eventScopedRecords.count { it.isSignedAndCompliant }

    BentoCard {
        SectionHeaderRow(
            title = "Scouting America SAFE & Range Pre-Flight Sign-Off Vault",
            subtitle = "Timestamped Archery, BB, Slingshot, Campfire, Parking & Two-Deep checklists -> Compliance PDF (ext. 1233 / 1225).",
            trailing = {
                StatusPill(
                    label = if (activeRecord.isSignedAndCompliant) "Signed ✓" else "${activeRecord.checkedItemKeys.size}/${checklistItems.size}",
                    tone = if (activeRecord.isSignedAndCompliant) HorizonVerdictTone.GOOD else HorizonVerdictTone.WARN,
                )
            },
        )

        if (scopedEvents.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedEvents.forEach { ev ->
                    FilterChip(
                        selected = ev.id == activeEvent?.id,
                        onClick = { selectedActId = ev.id },
                        label = { Text(ev.title.take(26)) },
                    )
                }
            }
        }

        // Discipline Picker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SafeRangeDiscipline.preflightOrdered.forEach { disc ->
                val doneForDisc = eventScopedRecords.any { it.discipline == disc && it.isSignedAndCompliant }
                FilterChip(
                    selected = selectedDiscipline == disc,
                    onClick = { selectedDiscipline = disc },
                    label = {
                        Text(
                            text = SafeRangeDiscipline.shortLabel(disc) + if (doneForDisc) " ✓" else "",
                            fontWeight = if (selectedDiscipline == disc) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = activeRecord.rangemasterOrLeadName,
                onValueChange = { upsertRecord(activeRecord.copy(rangemasterOrLeadName = it)) },
                label = { Text("Rangemaster / Safety Lead (21+)") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = activeRecord.credentialOrCertNote,
                onValueChange = { upsertRecord(activeRecord.copy(credentialOrCertNote = it)) },
                label = { Text("Cert / BSA ID Note") },
                placeholder = { Text("NRA / USA Archery / YPT") },
                singleLine = true,
                modifier = Modifier.weight(0.95f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = activeRecord.verifierTwoDeepName,
                onValueChange = { upsertRecord(activeRecord.copy(verifierTwoDeepName = it)) },
                label = { Text("Two-Deep Verifier (21+)") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
            OutlinedTextField(
                value = activeRecord.bayCount.toString(),
                onValueChange = { raw ->
                    val b = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 40) ?: 1
                    upsertRecord(activeRecord.copy(bayCount = b))
                },
                label = { Text("Bays/Zones") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.65f),
            )
        }

        // Interactive Inspection Checkboxes
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            checklistItems.forEach { (itemKey, itemText) ->
                val isChecked = itemKey in activeRecord.checkedItemKeys
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val nextKeys = if (isChecked) {
                                activeRecord.checkedItemKeys - itemKey
                            } else {
                                (activeRecord.checkedItemKeys + itemKey).distinct()
                            }
                            upsertRecord(activeRecord.copy(checkedItemKeys = nextKeys))
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                val nextKeys = if (checked) {
                                    (activeRecord.checkedItemKeys + itemKey).distinct()
                                } else {
                                    activeRecord.checkedItemKeys - itemKey
                                }
                                upsertRecord(activeRecord.copy(checkedItemKeys = nextKeys))
                            },
                        )
                        Text(
                            text = itemText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = activeRecord.notes,
            onValueChange = { upsertRecord(activeRecord.copy(notes = it)) },
            label = { Text("Morning Pre-Flight Notes (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    val allKeys = checklistItems.map { it.first }
                    val nowIso = Instant.now().toString()
                    val signed = activeRecord.copy(
                        checkedItemKeys = allKeys,
                        rangemasterOrLeadName = activeRecord.rangemasterOrLeadName.ifBlank { state.profile.name },
                        verifierTwoDeepName = activeRecord.verifierTwoDeepName.ifBlank { state.profile.name },
                        signedOffAtIso = nowIso,
                    )
                    upsertRecord(signed)
                    onShowToast("Signed off ${SafeRangeDiscipline.shortLabel(selectedDiscipline)} Pre-Flight ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (activeRecord.isSignedAndCompliant) "✓ Re-Stamp Sign-Off" else "✓ Check All & Sign Off")
            }

            Button(
                onClick = {
                    val stateSnap = state
                    val actSnap = activeEvent
                    val recsToExport = eventScopedRecords.ifEmpty { listOf(activeRecord) }
                    scope.launch {
                        val pdfRes = withContext(Dispatchers.IO) {
                            runCatching {
                                V1100CommandSuite.generateSafePreflightCompliancePdf(
                                    context = context,
                                    state = stateSnap,
                                    activity = actSnap,
                                    records = recsToExport,
                                )
                            }
                        }
                        pdfRes.onSuccess { pdf ->
                            shareWave3Pdf(
                                context = context,
                                pdfFile = pdf,
                                subject = "Frontier SAFE & Range Pre-Flight Sign-Off — ${actSnap?.title ?: "District Event"}",
                                bodyText = "Attached is the timestamped Scouting America SAFE & Shooting Sports Range Pre-Flight compliance sign-off packet ($signedCount signed discipline(s)) for Abby Rose Wertman (ext. 1233) & Andrew Nam (ext. 1225).",
                                chooserTitle = "Export SAFE & Range Compliance PDF",
                                onError = onShowToast,
                            )
                        }.onFailure { err ->
                            onShowToast("PDF error: ${err.message}")
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📄 Compliance PDF ($signedCount)")
            }
        }
    }
}

// =========================================================================
// 3. SHOOTING SPORTS RANGEMASTER RATIO & HOURLY BAY THROUGHPUT CALCULATOR
// =========================================================================

@Composable
fun V1100ShootingSportsThroughputCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
) {
    val scopedEvents = remember(state.activities, trackScope) {
        if (trackScope != null) {
            state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
        } else {
            state.activities
        }
    }
    val defaultYouth = remember(scopedEvents) {
        val ev = scopedEvents.firstOrNull()
        when {
            ev == null -> 64
            ev.checkedInYouth > 0 -> ev.checkedInYouth
            ev.expectedYouthForBudget > 0 -> ev.expectedYouthForBudget
            else -> 64
        }
    }

    var discipline by remember { mutableStateOf(SafeRangeDiscipline.ARCHERY) }
    var firingBays by remember { mutableIntStateOf(8) }
    var relayMinutes by remember { mutableIntStateOf(15) }
    var blockMinutes by remember { mutableIntStateOf(45) }
    var operatingHoursText by remember { mutableStateOf("5.0") }
    var expectedYouthText by remember(defaultYouth) { mutableStateOf(defaultYouth.toString()) }

    val calc = remember(discipline, firingBays, relayMinutes, blockMinutes, operatingHoursText, expectedYouthText) {
        V1100CommandSuite.computeShootingSportsThroughput(
            discipline = discipline,
            firingBays = firingBays,
            relayMinutes = relayMinutes,
            rotationBlockMinutes = blockMinutes,
            operatingHours = operatingHoursText.toDoubleOrNull() ?: 5.0,
            expectedYouth = expectedYouthText.toIntOrNull() ?: 0,
        )
    }

    BentoCard {
        SectionHeaderRow(
            title = "Shooting Sports Rangemaster Ratio & Bay Throughput",
            subtitle = "Scouting America 1:8 firing-line Rangemaster ratios, Scouts/hour & daily capacity planner.",
            trailing = {
                StatusPill(label = calc.verdictBadge, tone = calc.tone)
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SafeRangeDiscipline.rangeThroughputOrdered.forEach { d ->
                FilterChip(
                    selected = discipline == d,
                    onClick = { discipline = d },
                    label = { Text(SafeRangeDiscipline.shortLabel(d)) },
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Active Firing Bays / Lanes: $firingBays  •  Relay Cycle: ${relayMinutes}m (shoot + retrieve)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Slider(
                value = firingBays.toFloat(),
                onValueChange = { firingBays = it.toInt().coerceIn(1, 24) },
                valueRange = 1f..24f,
                steps = 22,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(10, 12, 15, 20, 30).forEach { rm ->
                    FilterChip(
                        selected = relayMinutes == rm,
                        onClick = { relayMinutes = rm },
                        label = { Text("${rm}m Relay") },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = expectedYouthText,
                onValueChange = { expectedYouthText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Expected Scouts") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = blockMinutes.toString(),
                onValueChange = { blockMinutes = it.filter { ch -> ch.isDigit() }.toIntOrNull()?.coerceIn(15, 180) ?: 45 },
                label = { Text("Block Min") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
            OutlinedTextField(
                value = operatingHoursText,
                onValueChange = { operatingHoursText = it },
                label = { Text("Range Hrs") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Certified Rangemasters (1:${calc.maxShootersPerRangemaster}):", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${calc.requiredCertifiedRangemasters} Rangemaster(s) + ${calc.requiredLineCoachesOrAssistants} Marshal/Coach",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Max Scouts per ${calc.rotationBlockMinutes}m Block:", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${calc.maxYouthPerRotationBlock} Scouts (${calc.relaysPerBlock} relays)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Hourly / Full-Day Throughput:", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${calc.scoutsPerHour}/hr  •  ${calc.maxDailyCapacity} Scouts/day",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = Copper400,
                    )
                }
                Text(
                    text = calc.recommendation,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (calc.tone) {
                        HorizonVerdictTone.URGENT -> CoralUrgent
                        HorizonVerdictTone.GOOD -> EmeraldAccent
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

// =========================================================================
// 4. 1-PAGE LAMINATED EMERGENCY ACTION PLAN (EAP) & EMS GATE-DROP CARD PDF
// =========================================================================

@Composable
fun V1100EapAndEmsGateCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val scopedEvents = remember(state.activities, trackScope) {
        if (trackScope != null) {
            state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
        } else {
            state.activities
        }
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()
    val actId = activeEvent?.id.orEmpty()

    val activeEap = remember(state.eapCards, actId) {
        state.eapCards.firstOrNull { it.activityId == actId }
            ?: EmergencyActionPlanConfig(
                id = "eap-${actId.ifBlank { "default" }}",
                activityId = actId,
            )
    }

    fun saveEap(updated: EmergencyActionPlanConfig) {
        val others = state.eapCards.filterNot { it.activityId == updated.activityId }
        onUpdateState(state.copy(eapCards = others + updated))
    }

    val resolvedLoc = remember(activeEvent, state.venueDirectory) {
        V900CommandSuite.resolveEventVenueLocation(activeEvent, state.venueDirectory)
    }
    val gpsMeta = remember(activeEap.venueOverrideName, activeEvent?.venue) {
        V700CommandSuite.lookupVenueGps(activeEap.venueOverrideName.ifBlank { activeEvent?.venue.orEmpty() })
    }

    BentoCard {
        SectionHeaderRow(
            title = "1-Page Laminated Emergency Action Plan (EAP) Card",
            subtitle = "Auto-fills WGS84 GPS coordinates, 911 EMS Gate-Drop protocol, Ch 3 Medical, nearest ER & Council extensions.",
            trailing = {
                StatusPill(
                    label = String.format(Locale.US, "%.4f, %.4f", resolvedLoc.lat, resolvedLoc.lon),
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        if (scopedEvents.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedEvents.forEach { ev ->
                    FilterChip(
                        selected = ev.id == activeEvent?.id,
                        onClick = { selectedActId = ev.id },
                        label = { Text(ev.title.take(26)) },
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Nearest ER: ${gpsMeta.erName}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = CoralUrgent,
                )
                Text(
                    text = "${gpsMeta.erAddress} • Beaver Service Center: (610) 926-3406 (ext. 1225 / 1233 / 1218)",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = activeEap.healthOfficerName,
                onValueChange = { saveEap(activeEap.copy(healthOfficerName = it)) },
                label = { Text("Event Health Officer / EMT") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = activeEap.healthOfficerPhone,
                onValueChange = { saveEap(activeEap.copy(healthOfficerPhone = it)) },
                label = { Text("Phone / Radio Call") },
                placeholder = { Text("Ch 3 Medical") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }

        OutlinedTextField(
            value = activeEap.emsGateDropInstructions,
            onValueChange = { saveEap(activeEap.copy(emsGateDropInstructions = it)) },
            label = { Text("911 EMS Gate-Drop & Fire-Lane Access Instructions") },
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = activeEap.severeWeatherShelterZone,
            onValueChange = { saveEap(activeEap.copy(severeWeatherShelterZone = it)) },
            label = { Text("Designated Hard-Topped Severe-Weather Shelter") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = {
                val stateSnap = state
                val actSnap = activeEvent
                val eapSnap = activeEap
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            V1100CommandSuite.generateLaminatedEapCardPdf(
                                context = context,
                                state = stateSnap,
                                activity = actSnap,
                                eap = eapSnap,
                            )
                        }
                    }
                    res.onSuccess { pdf ->
                        shareWave3Pdf(
                            context = context,
                            pdfFile = pdf,
                            subject = "1-Page Laminated Emergency Action Plan (EAP) — ${actSnap?.title ?: "Frontier Event"}",
                            bodyText = "Printable 1-page Laminated Emergency Action Plan (EAP) & 911 EMS Gate-Drop Card with WGS84 GPS coordinates, Ch 3 Medical protocol, nearest ER, and Hawk Mountain Council emergency extensions.",
                            chooserTitle = "Print / Share 1-Page Laminated EAP Card PDF",
                            onError = onShowToast,
                        )
                    }.onFailure { err ->
                        onShowToast("EAP PDF error: ${err.message}")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("🚑 Generate 1-Page Laminated EAP & EMS Gate Card PDF")
        }
    }
}

// =========================================================================
// 5. SEVERE-WEATHER SHELTER UNIT ACCOUNTABILITY ROLL-CALL BOARD
// =========================================================================

@Composable
fun V1100ShelterAccountabilityRollCallCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    isWeatherHoldActive: Boolean = false,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current

    val scopedEvents = remember(state.activities, trackScope) {
        if (trackScope != null) {
            state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
        } else {
            state.activities
        }
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()
    val actId = activeEvent?.id.orEmpty()

    val defaultShelter = remember(state.eapCards, actId) {
        state.eapCards.firstOrNull { it.activityId == actId }
            ?.severeWeatherShelterZone
            ?.ifBlank { "Main Hard-Topped Shelter" }
            ?: "Main Hard-Topped Shelter"
    }

    val scopedEntries = remember(state.shelterRollCalls, actId) {
        state.shelterRollCalls.filter { actId.isBlank() || it.activityId == actId || it.activityId.isBlank() }
    }
    val summary = remember(scopedEntries) {
        V1100CommandSuite.summarizeShelterAccountability(scopedEntries)
    }

    var manualUnitLabel by remember { mutableStateOf("") }
    var manualShelterZone by remember(defaultShelter) { mutableStateOf(defaultShelter) }

    BentoCard {
        SectionHeaderRow(
            title = if (isWeatherHoldActive) "⚡ ACTIVE SHELTER ROLL-CALL BOARD" else "Severe-Weather Shelter Unit Roll-Call",
            subtitle = "Live Pack/Troop shelter headcount accountability synced across Pixel, Watch 4 & Live Unit QR Board.",
            trailing = {
                StatusPill(
                    label = if (summary.totalUnits == 0) {
                        "0 Units"
                    } else if (summary.allClear) {
                        "ALL CLEAR ${summary.accountedUnits}/${summary.totalUnits} ✓"
                    } else {
                        "${summary.accountedUnits}/${summary.totalUnits} Safe"
                    },
                    tone = when {
                        summary.totalUnits == 0 -> HorizonVerdictTone.NEUTRAL
                        summary.allClear -> HorizonVerdictTone.GOOD
                        isWeatherHoldActive -> HorizonVerdictTone.URGENT
                        else -> HorizonVerdictTone.WARN
                    },
                )
            },
        )

        if (scopedEvents.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedEvents.forEach { ev ->
                    FilterChip(
                        selected = ev.id == activeEvent?.id,
                        onClick = { selectedActId = ev.id },
                        label = { Text(ev.title.take(24)) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    val synced = V1100CommandSuite.syncShelterRollCallFromEventUnits(
                        state = state,
                        activity = activeEvent,
                        defaultShelterZone = defaultShelter,
                    )
                    val addedDelta = synced.size - state.shelterRollCalls.size
                    onUpdateState(state.copy(shelterRollCalls = synced))
                    onShowToast(
                        if (synced.isEmpty()) {
                            "No checked-in/registered units yet — add below or import Gate Check-In"
                        } else {
                            "Synced ${synced.count { it.activityId == actId }} real event unit(s) (+$addedDelta new)"
                        }
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🔄 Sync Checked-In Units")
            }

            if (scopedEntries.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        val missingNames = scopedEntries.filter { !it.accountedFor }.map { it.unitLabel }
                        val speech = if (missingNames.isEmpty()) {
                            "Frontier HQ Shelter Roll-Call complete: all ${summary.totalUnits} units are accounted for under shelter."
                        } else {
                            "Attention Unit Leaders on Channel 1: Shelter Roll-Call awaiting check-in from ${missingNames.joinToString(", ")}."
                        }
                        PixelPaVoiceAnnouncer.speak(context, speech)
                    },
                ) {
                    Text("🔊 PA Roll-Call")
                }
            }
        }

        if (scopedEntries.isEmpty()) {
            Text(
                text = "Tap 'Sync Checked-In Units' to pull Packs/Troops you've checked in or registered for this event, or add an arriving unit below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                scopedEntries.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.unitLabel + if (entry.youthCount + entry.adultCount > 0) {
                                        " (${entry.youthCount}Y / ${entry.adultCount}A)"
                                    } else "",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Shelter: ${entry.shelterZone}" +
                                        if (entry.checkedAtLabel.isNotBlank()) " • Checked ${entry.checkedAtLabel}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.accountedFor) EmeraldAccent else Copper400,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(
                                    label = if (entry.accountedFor) "Accounted ✓" else "Awaiting",
                                    tone = if (entry.accountedFor) HorizonVerdictTone.GOOD else HorizonVerdictTone.URGENT,
                                    onClick = {
                                        val nextAcc = !entry.accountedFor
                                        val stamp = if (nextAcc) {
                                            LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                                        } else ""
                                        onUpdateState(
                                            state.copy(
                                                shelterRollCalls = state.shelterRollCalls.map {
                                                    if (it.id == entry.id) {
                                                        it.copy(accountedFor = nextAcc, checkedAtLabel = stamp)
                                                    } else it
                                                }
                                            )
                                        )
                                    },
                                )
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                shelterRollCalls = state.shelterRollCalls.filterNot { it.id == entry.id }
                                            )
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                shelterRollCalls = state.shelterRollCalls.map {
                                    if (actId.isBlank() || it.activityId == actId) {
                                        it.copy(accountedFor = false, checkedAtLabel = "")
                                    } else it
                                }
                            )
                        )
                        onShowToast("Reset shelter roll-call checkboxes for next drill")
                    },
                ) {
                    Text("Reset Drill Checkmarks")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = manualUnitLabel,
                onValueChange = { manualUnitLabel = it },
                label = { Text("Add Pack / Troop #") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = manualShelterZone,
                onValueChange = { manualShelterZone = it },
                label = { Text("Shelter Location") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                enabled = manualUnitLabel.isNotBlank(),
                onClick = {
                    val added = ShelterAccountabilityEntry(
                        id = "shrc-${System.currentTimeMillis()}",
                        activityId = actId,
                        unitLabel = manualUnitLabel.trim(),
                        shelterZone = manualShelterZone.trim().ifBlank { defaultShelter },
                        accountedFor = false,
                    )
                    onUpdateState(state.copy(shelterRollCalls = state.shelterRollCalls + added))
                    manualUnitLabel = ""
                },
            ) {
                Text("+ Unit")
            }
        }
    }
}

// =========================================================================
// 6. CAMPSITE, PAVILION & PIT-TABLE CAPACITY ASSIGNMENT MATRIX
// =========================================================================

@Composable
fun V1100SiteCapacityMatrixCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val scopedEvents = remember(state.activities, trackScope) {
        if (trackScope != null) {
            state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
        } else {
            state.activities
        }
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()
    val actId = activeEvent?.id.orEmpty()

    var newZoneName by remember { mutableStateOf("") }
    var newZoneKind by remember { mutableStateOf(SiteZoneKind.CAMPSITE) }
    var newMaxCapText by remember { mutableStateOf("32") }

    var assignZoneId by remember { mutableStateOf("") }
    var assignUnitLabel by remember { mutableStateOf("") }
    var assignHeadcountText by remember { mutableStateOf("14") }

    val scopedZones = remember(state.siteCapacityZones, actId) {
        state.siteCapacityZones.filter { actId.isBlank() || it.activityId == actId || it.activityId.isBlank() }
    }
    val overbookedCount = scopedZones.count { it.isOverbooked }
    val knownEventUnits = remember(state, activeEvent) {
        V1100CommandSuite.collectRealEventUnits(state, activeEvent)
    }

    BentoCard {
        SectionHeaderRow(
            title = "Campsite, Pavilion & Pit-Table Capacity Matrix",
            subtitle = "Assign Packs & Troops to HMSR campsites, pavilions, or gym pit tables — broadcasts live onto ?eventBoard=<CODE>.",
            trailing = {
                StatusPill(
                    label = if (overbookedCount > 0) "$overbookedCount Overbooked!" else "${scopedZones.size} Zones",
                    tone = when {
                        overbookedCount > 0 -> HorizonVerdictTone.URGENT
                        scopedZones.isNotEmpty() -> HorizonVerdictTone.GOOD
                        else -> HorizonVerdictTone.NEUTRAL
                    },
                )
            },
        )

        if (scopedEvents.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedEvents.forEach { ev ->
                    FilterChip(
                        selected = ev.id == activeEvent?.id,
                        onClick = { selectedActId = ev.id },
                        label = { Text(ev.title.take(24)) },
                    )
                }
            }
        }

        // Create Zone Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SiteZoneKind.ordered.forEach { k ->
                FilterChip(
                    selected = newZoneKind == k,
                    onClick = { newZoneKind = k },
                    label = { Text(SiteZoneKind.label(k)) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newZoneName,
                onValueChange = { newZoneName = it },
                label = { Text("Campsite / Pavilion / Pit Table") },
                placeholder = { Text("HMSR Delaware / Gym Pit A") },
                singleLine = true,
                modifier = Modifier.weight(1.3f),
            )
            OutlinedTextField(
                value = newMaxCapText,
                onValueChange = { newMaxCapText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Max Cap") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.65f),
            )
            Button(
                enabled = newZoneName.isNotBlank(),
                onClick = {
                    val created = SiteCapacityZone(
                        id = "zone-${System.currentTimeMillis()}",
                        activityId = actId,
                        zoneName = newZoneName.trim(),
                        zoneKind = newZoneKind,
                        maxHeadcount = (newMaxCapText.toIntOrNull() ?: 30).coerceAtLeast(1),
                    )
                    onUpdateState(state.copy(siteCapacityZones = state.siteCapacityZones + created))
                    assignZoneId = created.id
                    newZoneName = ""
                    onShowToast("Added ${created.zoneName} (max ${created.maxHeadcount})")
                },
            ) {
                Text("+ Zone")
            }
        }

        // Assign Checked-In / Registered Unit to a Zone
        if (scopedZones.isNotEmpty()) {
            val targetZone = scopedZones.firstOrNull { it.id == assignZoneId } ?: scopedZones.first()

            if (knownEventUnits.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    knownEventUnits.forEach { (uLab, yCnt, aCnt) ->
                        AssistChip(
                            onClick = {
                                assignUnitLabel = uLab
                                val tot = yCnt + aCnt
                                if (tot > 0) assignHeadcountText = tot.toString()
                            },
                            label = { Text(uLab + if (yCnt + aCnt > 0) " (${yCnt + aCnt})" else "") },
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
                    value = assignUnitLabel,
                    onValueChange = { assignUnitLabel = it },
                    label = { Text("Assign Unit -> ${targetZone.zoneName.take(14)}") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f),
                )
                OutlinedTextField(
                    value = assignHeadcountText,
                    onValueChange = { assignHeadcountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Scouts+Ad") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                )
                FilledTonalButton(
                    enabled = assignUnitLabel.isNotBlank(),
                    onClick = {
                        val hc = (assignHeadcountText.toIntOrNull() ?: 0).coerceAtLeast(1)
                        val cleanLabel = assignUnitLabel.trim()
                        val updatedZone = targetZone.copy(
                            assignedUnits = targetZone.assignedUnits.filterNot {
                                it.unitLabel.equals(cleanLabel, ignoreCase = true)
                            } + AssignedZoneUnit(unitLabel = cleanLabel, headcount = hc)
                        )
                        onUpdateState(
                            state.copy(
                                siteCapacityZones = state.siteCapacityZones.map {
                                    if (it.id == targetZone.id) updatedZone else it
                                }
                            )
                        )
                        assignUnitLabel = ""
                        if (updatedZone.isOverbooked) {
                            onShowToast("⚠️ ${updatedZone.zoneName} is over capacity (${updatedZone.usedHeadcount}/${updatedZone.maxHeadcount})!")
                        } else {
                            onShowToast("Assigned $cleanLabel to ${updatedZone.zoneName}")
                        }
                    },
                ) {
                    Text("Assign")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                scopedZones.forEach { z ->
                    val selected = z.id == targetZone.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { assignZoneId = z.id },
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = (if (selected) "▸ " else "") + z.zoneName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${SiteZoneKind.label(z.zoneKind)} • ${z.usedHeadcount}/${z.maxHeadcount} Headcount (${z.utilizationPct}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (z.isOverbooked) CoralUrgent else Copper400,
                                    )
                                }
                                StatusPill(
                                    label = if (z.isOverbooked) "OVER +${-z.remainingHeadcount}" else "${z.remainingHeadcount} Open",
                                    tone = when {
                                        z.isOverbooked -> HorizonVerdictTone.URGENT
                                        z.utilizationPct >= 85 -> HorizonVerdictTone.WARN
                                        else -> HorizonVerdictTone.GOOD
                                    },
                                )
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                siteCapacityZones = state.siteCapacityZones.filterNot { it.id == z.id }
                                            )
                                        )
                                    },
                                ) {
                                    Text("✕")
                                }
                            }
                            if (z.assignedUnits.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    z.assignedUnits.forEach { au ->
                                        AssistChip(
                                            onClick = {
                                                onUpdateState(
                                                    state.copy(
                                                        siteCapacityZones = state.siteCapacityZones.map { cur ->
                                                            if (cur.id == z.id) {
                                                                cur.copy(assignedUnits = cur.assignedUnits.filterNot { it.unitLabel == au.unitLabel })
                                                            } else cur
                                                        }
                                                    )
                                                )
                                            },
                                            label = { Text("${au.unitLabel} (${au.headcount}) ✕") },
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
}

// =========================================================================
// 7. GEAR TOTE CALIBRATION, INSPECTION & RESTOCK EXPIRATION RADAR
// =========================================================================

@Composable
fun V1100GearToteExpirationRadarCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val evaluations = remember(state.gearTotes) {
        V1100CommandSuite.evaluateGearToteExpirations(state.gearTotes, LocalDate.now())
    }
    val urgentOrWarnCount = evaluations.count {
        it.tone == HorizonVerdictTone.URGENT || it.tone == HorizonVerdictTone.WARN
    }

    var selectedToteId by remember(state.gearTotes) {
        mutableStateOf(state.gearTotes.firstOrNull()?.id.orEmpty())
    }
    val activeTote = state.gearTotes.firstOrNull { it.id == selectedToteId } ?: state.gearTotes.firstOrNull()

    var selectedKind by remember(activeTote?.id) {
        mutableStateOf(activeTote?.inspectionKind?.ifBlank { ToteInspectionKind.SCALE_5OZ_CALIBRATION } ?: ToteInspectionKind.SCALE_5OZ_CALIBRATION)
    }
    var expDateInput by remember(activeTote?.id, activeTote?.expirationOrCalibrationDate) {
        mutableStateOf(activeTote?.expirationOrCalibrationDate.orEmpty())
    }
    var notesInput by remember(activeTote?.id, activeTote?.inspectionNotes) {
        mutableStateOf(activeTote?.inspectionNotes.orEmpty())
    }

    BentoCard {
        SectionHeaderRow(
            title = "Gear Tote Calibration & Restock Expiration Radar",
            subtitle = "Track 5.00 oz Derby scale calibration, First-Aid tote restocks, bowstrings & fire-extinguisher tags.",
            trailing = {
                StatusPill(
                    label = when {
                        state.gearTotes.isEmpty() -> "0 Totes"
                        urgentOrWarnCount > 0 -> "$urgentOrWarnCount Attention"
                        else -> "All Current ✓"
                    },
                    tone = when {
                        state.gearTotes.isEmpty() -> HorizonVerdictTone.NEUTRAL
                        evaluations.any { it.tone == HorizonVerdictTone.URGENT } -> HorizonVerdictTone.URGENT
                        urgentOrWarnCount > 0 -> HorizonVerdictTone.WARN
                        else -> HorizonVerdictTone.GOOD
                    },
                )
            },
        )

        if (state.gearTotes.isEmpty()) {
            Text(
                text = "Add your equipment totes below (e.g., 5.00 oz Derby Scale, First-Aid Tote #1, Archery Tote) to track calibration & restock expiration dates with automatic WorkManager alerts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.gearTotes.forEach { tote ->
                    FilterChip(
                        selected = tote.id == activeTote?.id,
                        onClick = { selectedToteId = tote.id },
                        label = { Text(tote.label.take(24)) },
                    )
                }
            }

            if (activeTote != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ToteInspectionKind.ordered.forEach { k ->
                        FilterChip(
                            selected = selectedKind == k,
                            onClick = { selectedKind = k },
                            label = { Text(ToteInspectionKind.label(k).take(26)) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = expDateInput,
                        onValueChange = { expDateInput = it },
                        label = { Text("Next Calibration / Restock (YYYY-MM-DD)") },
                        placeholder = { Text(LocalDate.now().plusMonths(6).toString()) },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                    )
                    FilledTonalButton(
                        onClick = {
                            val todayIso = LocalDate.now().toString()
                            val nextDue = LocalDate.now().plusMonths(12).toString()
                            expDateInput = nextDue
                            onUpdateState(
                                state.copy(
                                    gearTotes = state.gearTotes.map {
                                        if (it.id == activeTote.id) {
                                            it.copy(
                                                inspectionKind = selectedKind,
                                                lastInspectedDate = todayIso,
                                                expirationOrCalibrationDate = nextDue,
                                                inspectionNotes = notesInput.trim(),
                                            )
                                        } else it
                                    }
                                )
                            )
                            onShowToast("Stamped ${activeTote.label} inspected today (+12m due $nextDue)")
                        },
                    ) {
                        Text("✓ +12m")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Calibration / Seal / Trauma Restock Note") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    gearTotes = state.gearTotes.map {
                                        if (it.id == activeTote.id) {
                                            it.copy(
                                                inspectionKind = selectedKind,
                                                lastInspectedDate = it.lastInspectedDate.ifBlank { LocalDate.now().toString() },
                                                expirationOrCalibrationDate = expDateInput.trim(),
                                                inspectionNotes = notesInput.trim(),
                                            )
                                        } else it
                                    }
                                )
                            )
                            onShowToast("Saved expiration schedule for ${activeTote.label}")
                        },
                    ) {
                        Text("Save")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                evaluations.forEach { ev ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedToteId = ev.tote.id },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.tote.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                val sub = buildList {
                                    if (ev.tote.inspectionKind.isNotBlank()) add(ToteInspectionKind.label(ev.tote.inspectionKind))
                                    if (ev.tote.holderOrLocation.isNotBlank()) add(ev.tote.holderOrLocation)
                                    if (ev.tote.inspectionNotes.isNotBlank()) add(ev.tote.inspectionNotes)
                                }.joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusPill(label = ev.statusBadge, tone = ev.tone)
                        }
                    }
                }
            }
        }
    }
}
