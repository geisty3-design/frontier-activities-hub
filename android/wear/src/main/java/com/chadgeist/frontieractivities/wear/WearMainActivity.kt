package com.chadgeist.frontieractivities.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val WatchRidgeBlack = Color(0xFF050E12)
private val WatchSurface = Color(0xFF0F242D)
private val WatchSurfaceHigh = Color(0xFF16333F)
private val WatchEmerald = Color(0xFF34D399)
private val WatchCopper = Color(0xFFF59E0B)
private val WatchAmber = Color(0xFFFBBF24)
private val WatchCoral = Color(0xFFF87171)
private val WatchTextPrimary = Color(0xFFF1F8FA)
private val WatchTextMuted = Color(0xFFA7C4CE)

private val FrontierWearColors = Colors(
    primary = WatchEmerald,
    primaryVariant = Color(0xFF059669),
    secondary = WatchCopper,
    secondaryVariant = WatchAmber,
    background = WatchRidgeBlack,
    surface = WatchSurface,
    error = WatchCoral,
    onPrimary = Color(0xFF031812),
    onSecondary = Color(0xFF1C1002),
    onBackground = WatchTextPrimary,
    onSurface = WatchTextPrimary,
    onSurfaceVariant = WatchTextMuted,
    onError = Color(0xFF280505),
)

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colors = FrontierWearColors) {
                FrontierPixelWatch4App()
            }
        }
    }
}

@Composable
fun FrontierPixelWatch4App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberScalingLazyListState()
    val focusRequester = remember { FocusRequester() }

    var snapshot by remember { mutableStateOf(WatchStoreAndSync.loadCachedSnapshot(context)) }
    var phoneConnectedCount by remember { mutableIntStateOf(0) }
    var wristToast by remember { mutableStateOf("") }
    var alsoSpeakOnWrist by remember { mutableStateOf(false) }

    // Wrist First Aid Meet Stopwatch
    var faRunning by remember { mutableStateOf(false) }
    var faRemainingSec by remember(snapshot.firstAid.problemDurationSec) {
        mutableIntStateOf(snapshot.firstAid.problemDurationSec)
    }

    // Wrist Station Rotation Bell Stopwatch
    var rotRunning by remember { mutableStateOf(false) }
    var rotRemainingSec by remember(snapshot.rotation.blockMinutes) {
        mutableIntStateOf(snapshot.rotation.blockMinutes * 60)
    }

    // Gate Headcount Clicker Selected Activity Index
    var selectedActIndex by remember { mutableIntStateOf(0) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun showWristFeedback(msg: String) {
        wristToast = msg
    }

    LaunchedEffect(wristToast) {
        if (wristToast.isNotBlank()) {
            delay(2600L)
            wristToast = ""
        }
    }

    // Initial Bluetooth pull + request fresh phone sync
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        phoneConnectedCount = WatchStoreAndSync.countConnectedPhones(context)
        WatchStoreAndSync.pullFromDataLayer(context)?.let { pulled ->
            snapshot = pulled
        }
        WatchStoreAndSync.sendCommandToPhone(
            context,
            JSONObject().put("action", "REQUEST_SYNC"),
        )
    }

    // Live BroadcastReceiver for Phone -> Watch pushes
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                snapshot = WatchStoreAndSync.loadCachedSnapshot(context)
                val msg = intent?.getStringExtra("toast").orEmpty()
                if (msg.isNotBlank()) showWristFeedback(msg)
                scope.launch {
                    phoneConnectedCount = WatchStoreAndSync.countConnectedPhones(context)
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(WatchStoreAndSync.ACTION_WEAR_SNAPSHOT_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Weather Hold live second ticker
    LaunchedEffect(snapshot.weatherHoldEpochMs) {
        while (snapshot.weatherHoldEpochMs > 0L) {
            nowEpochMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // First Aid Meet wrist stopwatch with 2-minute & time-up haptics
    LaunchedEffect(faRunning) {
        while (faRunning && faRemainingSec > 0) {
            delay(1000L)
            faRemainingSec -= 1
            if (faRemainingSec == 120) {
                WatchHaptics.twoMinuteWarning(context)
                showWristFeedback("2:00 Warning!")
            } else if (faRemainingSec <= 0) {
                faRunning = false
                WatchHaptics.timeUpAlert(context)
                showWristFeedback("Time Up • 00:00!")
            }
        }
    }

    // Station Rotation wrist bell timer with 2-minute & period-end haptics
    LaunchedEffect(rotRunning) {
        while (rotRunning && rotRemainingSec > 0) {
            delay(1000L)
            rotRemainingSec -= 1
            if (rotRemainingSec == 120) {
                WatchHaptics.twoMinuteWarning(context)
            } else if (rotRemainingSec <= 0) {
                rotRunning = false
                WatchHaptics.timeUpAlert(context)
                showWristFeedback("Rotate Stations!")
            }
        }
    }

    fun triggerRemoteOrWristPa(paKind: String, fallbackSpeech: String) {
        WatchHaptics.tick(context)
        if (alsoSpeakOnWrist) {
            WatchVoiceSpeaker.speakOnWatch(context, fallbackSpeech)
        }
        scope.launch {
            val sent = WatchStoreAndSync.sendCommandToPhone(
                context,
                JSONObject().put("action", "SPEAK_PA").put("paKind", paKind),
            )
            if (sent) {
                showWristFeedback("🔊 Speaking on Phone PA")
            } else {
                WatchVoiceSpeaker.speakOnWatch(context, fallbackSpeech)
                showWristFeedback("🔊 Speaking on Watch")
            }
        }
    }

    val activeWeatherHold = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs, nowEpochMs)
    val acts = snapshot.activities
    val safeIndex = if (acts.isEmpty()) 0 else selectedActIndex.mod(acts.size)
    val focusedAct = acts.getOrNull(safeIndex)

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
    ) {
        ScalingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 28.dp, bottom = 36.dp, start = 8.dp, end = 8.dp),
            modifier = Modifier
                .fillMaxSize()
                .background(WatchRidgeBlack)
                .onRotaryScrollEvent { event ->
                    scope.launch {
                        listState.scrollBy(event.verticalScrollPixels)
                    }
                    true
                }
                .focusRequester(focusRequester)
                .focusable(),
        ) {
            // 0. Header & Live Link Strip
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "FRONTIER WATCH HQ",
                        color = WatchAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = if (wristToast.isNotBlank()) {
                            wristToast
                        } else if (phoneConnectedCount > 0) {
                            "Pixel Linked ✓ • ${snapshot.selectedCycleYear}" +
                                (if (snapshot.eventBoardCode.isNotBlank()) " • ${snapshot.eventBoardCode}" else "")
                        } else {
                            "Standalone Offline • ${snapshot.selectedCycleYear}"
                        },
                        color = if (wristToast.isNotBlank()) WatchEmerald else WatchTextMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CompactChip(
                        onClick = {
                            WatchHaptics.tick(context)
                            scope.launch {
                                phoneConnectedCount = WatchStoreAndSync.countConnectedPhones(context)
                                WatchStoreAndSync.pullFromDataLayer(context)?.let { snapshot = it }
                                val ok = WatchStoreAndSync.sendCommandToPhone(
                                    context,
                                    JSONObject().put("action", "REQUEST_SYNC"),
                                )
                                showWristFeedback(if (ok) "Synced w/ Pixel ✓" else "Offline Cache Ready")
                            }
                        },
                        label = { Text("↻ Sync Phone", fontSize = 11.sp) },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                    )
                }
            }

            // 1. 30-Minute GTSS Weather Hold Wrist Card
            item {
                WatchDeckCard(
                    eyebrow = "⚡ GTSS SEVERE WEATHER HOLD",
                    accent = if (activeWeatherHold != null) WatchCoral else WatchEmerald,
                ) {
                    Text(
                        text = activeWeatherHold ?: "Trail Status: GREEN ✓",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeWeatherHold != null) WatchCoral else WatchEmerald,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.twoMinuteWarning(context)
                                if (activeWeatherHold == null) {
                                    val now = System.currentTimeMillis()
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(weatherHoldEpochMs = now),
                                    )
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject().put("action", "TRIGGER_WEATHER_HOLD").put("speakPa", false),
                                        )
                                    }
                                    showWristFeedback("30m Hold Started")
                                } else {
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(weatherHoldEpochMs = 0L),
                                    )
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject().put("action", "CLEAR_WEATHER_HOLD"),
                                        )
                                    }
                                    showWristFeedback("Weather Hold Cleared")
                                }
                            },
                            label = {
                                Text(
                                    text = if (activeWeatherHold == null) "⚡ Start 30m" else "Clear Hold",
                                    fontSize = 11.sp,
                                )
                            },
                            colors = ChipDefaults.primaryChipColors(
                                backgroundColor = if (activeWeatherHold == null) WatchCopper else WatchCoral,
                                contentColor = Color.Black,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                triggerRemoteOrWristPa(
                                    paKind = "WEATHER_HOLD",
                                    fallbackSpeech = "Attention Frontier District Scouts and leaders. A 30-minute severe weather hold is active. Move calmly to the rain shelter.",
                                )
                            },
                            label = { Text("🔊 PA", fontSize = 11.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                        )
                    }
                }
            }

            // 2. Remote Bluetooth PA Trigger Deck
            item {
                WatchDeckCard(
                    eyebrow = "🔊 REMOTE BLUETOOTH PA DECK",
                    accent = WatchAmber,
                ) {
                    Text(
                        text = "Fires PA callouts on your Pixel phone speaker",
                        fontSize = 10.sp,
                        color = WatchTextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                triggerRemoteOrWristPa(
                                    paKind = "DERBY_HEAT",
                                    fallbackSpeech = "Attention Pinewood Derby racers! Heat ${snapshot.derby.onTrackHeatNumber.coerceAtLeast(1)} is on track: ${snapshot.derby.onTrackLanes}.",
                                )
                            },
                            label = { Text("🔊 Heat", fontSize = 11.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                triggerRemoteOrWristPa(
                                    paKind = "ROTATION_BELL",
                                    fallbackSpeech = "Frontier District station rotation bell! Period ${snapshot.rotation.activePeriodNumber} begins shortly.",
                                )
                            },
                            label = { Text("🔊 Bell", fontSize = 11.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                triggerRemoteOrWristPa(
                                    paKind = "FIRST_AID_START",
                                    fallbackSpeech = "Attention Scouts BSA patrols! First Aid scenario is now underway. Scene safety first — begin!",
                                )
                            },
                            label = { Text("🔊 1st Aid", fontSize = 11.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                alsoSpeakOnWrist = !alsoSpeakOnWrist
                                showWristFeedback(if (alsoSpeakOnWrist) "Wrist Speaker: ON" else "Phone PA Only")
                            },
                            label = { Text(if (alsoSpeakOnWrist) "⌚+📱 ON" else "📱 Only", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. First Aid Meet Wrist Stopwatch + Haptics
            item {
                val mins = faRemainingSec / 60
                val secs = faRemainingSec % 60
                WatchDeckCard(
                    eyebrow = "🩺 FIRST AID • ${snapshot.firstAid.stationName.uppercase()}",
                    accent = WatchEmerald,
                ) {
                    Text(
                        text = "%02d:%02d".format(mins, secs),
                        fontSize = 26.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (faRemainingSec <= 120) WatchCoral else if (faRunning) WatchEmerald else WatchAmber,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = snapshot.firstAid.scenarioTitle,
                        fontSize = 10.sp,
                        color = WatchTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                faRunning = !faRunning
                            },
                            label = { Text(if (faRunning) "Pause" else "Start", fontSize = 11.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                faRunning = false
                                faRemainingSec = snapshot.firstAid.problemDurationSec
                            },
                            label = { Text("Reset", fontSize = 11.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                        )
                        CompactChip(
                            onClick = {
                                val kind = when {
                                    faRemainingSec <= 0 -> "FIRST_AID_END"
                                    faRemainingSec <= 125 -> "FIRST_AID_2MIN"
                                    else -> "FIRST_AID_START"
                                }
                                triggerRemoteOrWristPa(
                                    paKind = kind,
                                    fallbackSpeech = "First Aid Meet clock check: $mins minutes and $secs seconds remaining.",
                                )
                            },
                            label = { Text("🔊", fontSize = 11.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(600 to "10m", 720 to "12m", 900 to "15m").forEach { (dur, lbl) ->
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    faRunning = false
                                    faRemainingSec = dur
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(firstAid = snapshot.firstAid.copy(problemDurationSec = dur)),
                                    )
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject().put("action", "SET_FIRST_AID_DURATION").put("durationSec", dur),
                                        )
                                    }
                                },
                                label = { Text(lbl, fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(
                                    backgroundColor = if (snapshot.firstAid.problemDurationSec == dur) WatchCopper else WatchSurfaceHigh,
                                    contentColor = if (snapshot.firstAid.problemDurationSec == dur) Color.Black else WatchTextPrimary,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Text(
                        text = snapshot.firstAid.topPatrolSummary,
                        fontSize = 10.sp,
                        color = WatchEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 4. Station Rotation Bell Clock & Period Advancer
            item {
                val rMins = rotRemainingSec / 60
                val rSecs = rotRemainingSec % 60
                val rot = snapshot.rotation
                WatchDeckCard(
                    eyebrow = "🔔 ROTATION • PERIOD ${rot.activePeriodNumber}/${rot.totalPeriods}",
                    accent = WatchCopper,
                ) {
                    Text(
                        text = "%02d:%02d".format(rMins, rSecs),
                        fontSize = 24.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (rotRemainingSec <= 120) WatchCoral else if (rotRunning) WatchEmerald else WatchCopper,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (rot.startClock.isNotBlank()) {
                        Text(
                            text = "${rot.startClock}${if (rot.endClock.isNotBlank()) " – ${rot.endClock}" else ""}",
                            fontSize = 10.sp,
                            color = WatchTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    rot.assignments.take(3).forEach { a ->
                        Text(
                            text = "${a.group} → ${a.station.substringAfter(": ").take(14)}",
                            fontSize = 10.sp,
                            color = WatchTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                rotRunning = !rotRunning
                            },
                            label = { Text(if (rotRunning) "Pause" else "Start", fontSize = 11.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.twoMinuteWarning(context)
                                rotRunning = false
                                rotRemainingSec = rot.blockMinutes * 60
                                val nextP = (rot.activePeriodNumber % rot.totalPeriods.coerceAtLeast(1)) + 1
                                snapshot = WatchStoreAndSync.saveSnapshotObject(
                                    context,
                                    snapshot.copy(rotation = rot.copy(activePeriodNumber = nextP)),
                                )
                                scope.launch {
                                    WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject().put("action", "ADVANCE_ROTATION_PERIOD").put("speakPa", true),
                                    )
                                }
                                showWristFeedback("Period $nextP + PA ✓")
                            },
                            label = { Text("Next+🔊", fontSize = 11.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 5. Pinewood Derby Pit & Track Glance Card
            item {
                val db = snapshot.derby
                WatchDeckCard(
                    eyebrow = "🏎 PINEWOOD DERBY (${db.carsPassed} CARS)",
                    accent = WatchEmerald,
                ) {
                    Text(
                        text = if (db.onTrackHeatNumber > 0) {
                            "ON TRACK • HEAT #${db.onTrackHeatNumber}/${db.totalHeats}"
                        } else {
                            "HEATS: ${db.heatsCompleted}/${db.totalHeats}"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = WatchAmber,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = db.onTrackLanes,
                        fontSize = 11.sp,
                        color = WatchTextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (db.onDeckHeatNumber > 0 && db.onDeckCars.isNotBlank()) {
                        Text(
                            text = "On Deck H#${db.onDeckHeatNumber}: ${db.onDeckCars}",
                            fontSize = 10.sp,
                            color = WatchTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = db.leaderSummary,
                        fontSize = 10.sp,
                        color = WatchEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                triggerRemoteOrWristPa(
                                    paKind = "DERBY_HEAT",
                                    fallbackSpeech = "Attention Pinewood Derby racers! Heat ${db.onTrackHeatNumber.coerceAtLeast(1)} on track: ${db.onTrackLanes}.",
                                )
                            },
                            label = { Text("🔊 Call", fontSize = 11.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                scope.launch {
                                    val sent = WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject().put("action", "COMPLETE_ACTIVE_DERBY_HEAT").put("speakPa", true),
                                    )
                                    showWristFeedback(if (sent) "Next Heat + PA ✓" else "Connect Phone for Heats")
                                }
                            },
                            label = { Text("Next →", fontSize = 11.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 6. Trailhead Gate Headcount Clicker (Zero PII)
            if (focusedAct != null) {
                item {
                    WatchDeckCard(
                        eyebrow = "⛺ GATE HEADCOUNT CLICKER",
                        accent = WatchAmber,
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                selectedActIndex = (safeIndex + 1) % acts.size
                            },
                            label = {
                                Text(
                                    text = "${focusedAct.title} ↻",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${focusedAct.checkedInYouth} Youth • ${focusedAct.checkedInAdults} Adults",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchEmerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedList = acts.map {
                                        if (it.id == focusedAct.id) it.copy(checkedInYouth = it.checkedInYouth + 1) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(context, snapshot.copy(activities = updatedList))
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "ADJUST_HEADCOUNT")
                                                .put("activityId", focusedAct.id)
                                                .put("youthDelta", 1),
                                        )
                                    }
                                },
                                label = { Text("+1 Y", fontSize = 11.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedList = acts.map {
                                        if (it.id == focusedAct.id) it.copy(checkedInYouth = it.checkedInYouth + 5) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(context, snapshot.copy(activities = updatedList))
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "ADJUST_HEADCOUNT")
                                                .put("activityId", focusedAct.id)
                                                .put("youthDelta", 5),
                                        )
                                    }
                                },
                                label = { Text("+5 Y", fontSize = 11.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedList = acts.map {
                                        if (it.id == focusedAct.id) it.copy(checkedInAdults = it.checkedInAdults + 1) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(context, snapshot.copy(activities = updatedList))
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "ADJUST_HEADCOUNT")
                                                .put("activityId", focusedAct.id)
                                                .put("adultDelta", 1),
                                        )
                                    }
                                },
                                label = { Text("+1 A", fontSize = 11.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedList = acts.map {
                                        if (it.id == focusedAct.id) it.copy(checkedInYouth = (it.checkedInYouth - 1).coerceAtLeast(0)) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(context, snapshot.copy(activities = updatedList))
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "ADJUST_HEADCOUNT")
                                                .put("activityId", focusedAct.id)
                                                .put("youthDelta", -1),
                                        )
                                    }
                                },
                                label = { Text("-1 Youth", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedList = acts.map {
                                        if (it.id == focusedAct.id) it.copy(checkedInAdults = (it.checkedInAdults - 1).coerceAtLeast(0)) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(context, snapshot.copy(activities = updatedList))
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "ADJUST_HEADCOUNT")
                                                .put("activityId", focusedAct.id)
                                                .put("adultDelta", -1),
                                        )
                                    }
                                },
                                label = { Text("-1 Adult", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 7. 2nd Wednesday Roundtable & Beaver Center Wrist Speed-Dial
            item {
                WatchDeckCard(
                    eyebrow = "📞 ROUNDTABLE & BEAVER CENTER",
                    accent = WatchEmerald,
                ) {
                    Text(
                        text = if (snapshot.daysUntilRoundtable == 0L) {
                            "2nd Wed Roundtable: TONIGHT!"
                        } else {
                            "Next Roundtable: ${snapshot.nextRoundtableDate} (${snapshot.daysUntilRoundtable}d)"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WatchAmber,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    snapshot.speedDial.forEach { entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    WatchStoreAndSync.dialFromWrist(context, entry.dial)
                                },
                                label = {
                                    Text(
                                        text = "⌚ ${entry.name.substringBefore(" ")} (${entry.displayPhone.substringAfterLast(" ", entry.displayPhone)})",
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject().put("action", "DIAL_ON_PHONE").put("phone", entry.displayPhone),
                                        )
                                        if (!ok) WatchStoreAndSync.dialFromWrist(context, entry.dial)
                                        else showWristFeedback("Dialing on Pixel 📱")
                                    }
                                },
                                label = { Text("📱", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchDeckCard(
    eyebrow: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(WatchSurface, RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = eyebrow,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        content()
    }
}
