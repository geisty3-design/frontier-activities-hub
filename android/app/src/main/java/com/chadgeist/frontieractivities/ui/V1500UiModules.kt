package com.chadgeist.frontieractivities.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.PixelPaVoiceAnnouncer
import com.chadgeist.frontieractivities.util.V1500CommandSuite
import com.chadgeist.frontieractivities.wearsync.ConnectedWatchNode
import com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun V1500PixelWatch4FieldConsoleCard(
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
    val focusedAct = yearActs.firstOrNull { it.id == selectedActId } ?: yearActs.firstOrNull()

    var watchNodes by remember { mutableStateOf<List<ConnectedWatchNode>>(emptyList()) }
    var pushingWeather by remember { mutableStateOf(false) }
    var quickLfPhrase by remember { mutableStateOf("") }
    var speakNewLfOnPa by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        watchNodes = PhoneWearSyncManager.listConnectedWatches(context)
    }

    fun submitLostAndFoundPhrase(phrase: String) {
        val posted = V1500CommandSuite.postVoiceLostAndFoundIntoState(
            state = state,
            rawTranscript = phrase,
            activityId = focusedAct?.id.orEmpty(),
        )
        if (posted == null) {
            onShowToast("Enter or speak an item description (e.g., Green water bottle at Station 2)")
            return
        }
        val (nextState, created) = posted
        onUpdateState(nextState)
        quickLfPhrase = ""
        if (speakNewLfOnPa) {
            PixelPaVoiceAnnouncer.speak(
                context,
                "Attention Frontier District! Lost and Found item ${created.itemCode}: ${created.description}, found near ${created.foundAtZone}. Claim at ${created.pickupLocation}."
            )
        }
        scope.launch {
            PhoneWearSyncManager.pushSnapshotToWear(context, nextState)
        }
        onShowToast("Posted #${created.itemCode} (${created.foundAtZone}) to Watch 4 & Live Board ✓")
    }

    val voiceLfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                submitLostAndFoundPhrase(spoken)
            }
        }
    }

    val gateUnits = remember(state.frontierUnits, state.activities, state.derbyAndCheckIn.unitCheckIns, state.shelterRollCalls, focusedAct?.id) {
        V1500CommandSuite.buildWatchGateUnits(state, focusedAct)
    }
    val nextRos = remember(focusedAct?.id, focusedAct?.runOfShow) {
        focusedAct?.let { V1500CommandSuite.evaluateNextRunOfShowCountdown(it.runOfShow) }
    }
    val openLfItems = remember(state.lostAndFoundItems) {
        state.lostAndFoundItems.filter { !it.isClaimed }
    }
    val parsedPreview = remember(quickLfPhrase) {
        V1500CommandSuite.parseVoiceLostAndFoundTranscript(quickLfPhrase)
    }

    BentoCard {
        SectionHeaderRow(
            title = "⌚ Pixel Watch 4 Field Console & Voice Lost-and-Found",
            subtitle = "Sync venue NWS complication, rotary unit gate check-ins, T-5m Run-of-Show haptics & instant #LF-XX posts",
            trailing = {
                StatusPill(
                    label = if (watchNodes.isNotEmpty()) "${watchNodes.size} Watch Linked" else "Watch Ready",
                    tone = if (watchNodes.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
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
            Button(
                enabled = !pushingWeather,
                onClick = {
                    pushingWeather = true
                    scope.launch {
                        watchNodes = PhoneWearSyncManager.listConnectedWatches(context)
                        val count = PhoneWearSyncManager.pushSnapshotToWear(
                            context = context,
                            state = state,
                            forceLiveWeatherFetch = true,
                        )
                        pushingWeather = false
                        onShowToast(
                            if (count > 0) "Pushed Live NWS Weather & Snapshot to $count Watch(es) ✓"
                            else "Updated Watch Data Layer & Venue NWS Cache ✓"
                        )
                    }
                },
            ) {
                Text(if (pushingWeather) "☁️ Syncing NWS..." else "☁️ Push Snapshot + Live NWS to Watch 4")
            }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        watchNodes = PhoneWearSyncManager.listConnectedWatches(context)
                        val count = PhoneWearSyncManager.sendPingToWear(context)
                        onShowToast(
                            if (count > 0) "📳 Pinged ${watchNodes.joinToString { it.displayName }} ✓"
                            else "No nearby Pixel Watch 4 detected over Bluetooth"
                        )
                    }
                },
            ) {
                Text("📳 Ping Watch 4")
            }
        }

        if (yearActs.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                yearActs.forEach { ev ->
                    FilterChip(
                        selected = ev.id == focusedAct?.id,
                        onClick = { selectedActId = ev.id },
                        label = { Text(ev.title) },
                    )
                }
            }
        }

        if (nextRos != null && focusedAct != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val deltaTxt = when {
                            nextRos.minutesUntil < 0 -> "Underway (${-nextRos.minutesUntil}m ago)"
                            nextRos.minutesUntil == 0 -> "Starting Now"
                            else -> "Starts in ${nextRos.minutesUntil} min"
                        }
                        Text(
                            text = "⏰ Watch 4 Next Block ($deltaTxt)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${nextRos.timeLabel} • ${nextRos.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    StatusPill(
                        label = if (nextRos.isWithinFiveMinAlertWindow) "🔔 T-5m Haptic Active" else "Armed",
                        tone = if (nextRos.isWithinFiveMinAlertWindow) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "🎒 Instant Voice / Natural-Phrase Lost & Found Poster (Zero Youth PII → #LF-XX)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Speak or type a phrase like \"Lost green water bottle at Station 2\" — auto-detects item & station zone, strips any accidental phone/email PII, and posts to Watch 4 + ?eventBoard.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = quickLfPhrase,
            onValueChange = { quickLfPhrase = it },
            label = { Text("Spoken or Typed Found Item + Zone") },
            placeholder = { Text("e.g., Lost green Nalgene bottle at Station 2") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (parsedPreview != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Preview → #${V1500CommandSuite.nextLostAndFoundCode(state.lostAndFoundItems)}: ${parsedPreview.description} • Zone: ${parsedPreview.foundAtZone}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Say item + station (e.g., Green water bottle at Station 2)")
                    }
                    runCatching { voiceLfLauncher.launch(intent) }.onFailure {
                        onShowToast("Speech recognizer unavailable on this device")
                    }
                },
            ) {
                Text("🎙️ Voice Post #LF")
            }
            OutlinedButton(
                onClick = { submitLostAndFoundPhrase(quickLfPhrase) },
            ) {
                Text("+ Post Phrase")
            }
            FilterChip(
                selected = speakNewLfOnPa,
                onClick = { speakNewLfOnPa = !speakNewLfOnPa },
                label = { Text(if (speakNewLfOnPa) "🔊 PA Announce: ON" else "🔊 PA: OFF") },
            )
        }

        if (openLfItems.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                openLfItems.take(5).forEach { lf ->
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
                                    text = "#${lf.itemCode} • ${lf.description}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "Found @ ${lf.foundAtZone} • Pickup: ${lf.pickupLocation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val toggled = V1500CommandSuite.toggleLostAndFoundClaimedInState(state, lf.id)
                                    if (toggled != null) {
                                        onUpdateState(toggled.first)
                                        scope.launch {
                                            PhoneWearSyncManager.pushSnapshotToWear(context, toggled.first)
                                        }
                                        onShowToast("Marked #${lf.itemCode} Claimed ✓")
                                    }
                                },
                            ) {
                                Text("✓ Claimed")
                            }
                        }
                    }
                }
            }
        }

        if (gateUnits.isNotEmpty() && focusedAct != null) {
            Spacer(Modifier.height(12.dp))
            val arrivedCount = gateUnits.count { it.participationStage == UnitParticipationStage.CHECKED_IN }
            Text(
                text = "⛺ Quick Unit Gate Arrival Roster ($arrivedCount/${gateUnits.size} On-Site • Synced w/ Watch 4 Crown)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                gateUnits.take(16).forEach { gu ->
                    val arrived = gu.participationStage == UnitParticipationStage.CHECKED_IN
                    FilterChip(
                        selected = arrived,
                        onClick = {
                            val (nextState, msg) = V1500CommandSuite.applyWristUnitGateCheckIn(
                                state = state,
                                activityId = focusedAct.id,
                                unitId = gu.unitId,
                                unitLabel = gu.unitLabel,
                                arrived = !arrived,
                            )
                            onUpdateState(nextState)
                            scope.launch {
                                PhoneWearSyncManager.pushSnapshotToWear(context, nextState)
                            }
                            if (msg.isNotBlank()) onShowToast(msg)
                        },
                        label = {
                            Text(
                                if (arrived) "✓ ${gu.unitLabel}" else gu.unitLabel
                            )
                        },
                    )
                }
            }
        }
    }
}
