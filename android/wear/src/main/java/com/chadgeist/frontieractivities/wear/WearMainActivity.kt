package com.chadgeist.frontieractivities.wear

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import com.chadgeist.frontieractivities.wear.ota.WatchOtaUpdater
import com.chadgeist.frontieractivities.wear.ota.WatchReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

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

    var snapshot by remember { mutableStateOf(WatchStoreAndSync.defaultSnapshot()) }
    var phoneConnectedCount by remember { mutableIntStateOf(0) }
    var wristToast by remember { mutableStateOf("") }
    var alsoSpeakOnWrist by remember { mutableStateOf(false) }

    // Built-in Pixel Watch 4 OTA Auto-Updater State
    var watchAutoCheck by remember { mutableStateOf(WatchOtaUpdater.isAutoCheckEnabled(context)) }
    var watchAutoPrompt by remember { mutableStateOf(WatchOtaUpdater.isAutoPromptInstallEnabled(context)) }
    var watchLatestRelease by remember { mutableStateOf<WatchReleaseInfo?>(null) }
    var watchOtaChecking by remember { mutableStateOf(false) }
    var watchOtaDownloading by remember { mutableStateOf(false) }
    var watchOtaProgress by remember { mutableIntStateOf(0) }
    var watchOtaStatus by remember { mutableStateOf("v${BuildConfig.VERSION_NAME} installed") }
    var stagedTag by remember { mutableStateOf(WatchOtaUpdater.getPendingStagedTag(context)) }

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

    // Gate Headcount Clicker Selected Activity Index & v7.1.0 5-Organization Wrist Filter
    var activeOrgFilter by remember { mutableStateOf("CUB_SCOUTS") }
    var selectedActIndex by remember { mutableIntStateOf(0) }
    // v7.0.0 Wrist Klondike Sled Sprint Stopwatch
    var klRunning by remember { mutableStateOf(false) }
    var klElapsedSec by remember { mutableIntStateOf(0) }
    var klPatrolIdx by remember { mutableIntStateOf(0) }
    // v8.0.0 Wrist Voice Field Memo Bucket & Last Dictated Note
    val voiceBuckets = remember {
        listOf(
            "ACTION_ITEM" to "Action Item",
            "EVENT_AAR_FIX" to "AAR Fix",
            "ROUNDTABLE_NOTE" to "RT Note",
        )
    }
    var voiceBucketIdx by remember { mutableIntStateOf(0) }
    var lastWristVoiceMemo by remember { mutableStateOf("") }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val wristSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                val (bucketCode, bucketLabel) = voiceBuckets[voiceBucketIdx.mod(voiceBuckets.size)]
                lastWristVoiceMemo = "[$bucketLabel] $spoken"
                WatchHaptics.twoMinuteWarning(context)
                scope.launch {
                    val sent = WatchStoreAndSync.sendCommandToPhone(
                        context,
                        JSONObject()
                            .put("action", "ADD_VOICE_MEMO")
                            .put("transcript", spoken)
                            .put("bucket", bucketCode)
                            .put("orgSection", activeOrgFilter),
                    )
                    wristToast = if (sent) "🎙️ Sent $bucketLabel to Pixel ✓" else "Connect Pixel to sync note"
                }
            }
        }
    }

    LaunchedEffect(klRunning) {
        while (klRunning) {
            delay(1000L)
            klElapsedSec += 1
        }
    }

    fun showWristFeedback(msg: String) {
        wristToast = msg
    }

    fun startWatchApkDownloadAndInstall(downloadUrl: String, tagName: String) {
        if (watchOtaDownloading || downloadUrl.isBlank()) return
        WatchOtaUpdater.getReadyStagedApk(context)?.takeIf { stagedTag == tagName }?.let { readyFile ->
            watchOtaStatus = "Opening $tagName installer..."
            WatchOtaUpdater.commitApkViaPackageInstaller(context, readyFile)
            return
        }
        watchOtaDownloading = true
        watchOtaProgress = 0
        watchOtaStatus = "Downloading $tagName..."
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                WatchOtaUpdater.downloadWatchApkToCache(
                    context = context,
                    downloadUrl = downloadUrl,
                    tagName = tagName,
                ) { pct ->
                    scope.launch(Dispatchers.Main) {
                        watchOtaProgress = pct
                    }
                }
            }
            watchOtaDownloading = false
            res.onSuccess { apkFile ->
                stagedTag = tagName
                watchOtaStatus = "$tagName staged — opening installer..."
                WatchHaptics.twoMinuteWarning(context)
                WatchOtaUpdater.commitApkViaPackageInstaller(context, apkFile)
            }.onFailure { err ->
                watchOtaStatus = "Wi-Fi dl note: ${err.message?.take(28) ?: "use Phone BT"}"
                showWristFeedback("Try Phone BT OTA")
            }
        }
    }

    fun runWatchOtaCheck(silentIfCurrent: Boolean) {
        if (watchOtaChecking || watchOtaDownloading) return
        watchOtaChecking = true
        if (!silentIfCurrent) watchOtaStatus = "Checking GitHub..."
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                WatchOtaUpdater.checkLatestWatchRelease(
                    repoSlug = WatchOtaUpdater.DEFAULT_REPO,
                    currentVersion = BuildConfig.VERSION_NAME,
                )
            }
            watchOtaChecking = false
            res.onSuccess { info ->
                watchLatestRelease = info
                if (info.isNewer) {
                    watchOtaStatus = "Update ${info.tagName} ready!"
                    showWristFeedback("New Watch Update ${info.tagName}!")
                    if (watchAutoPrompt && info.watchApkDownloadUrl.isNotBlank()) {
                        startWatchApkDownloadAndInstall(info.watchApkDownloadUrl, info.tagName)
                    }
                } else {
                    watchOtaStatus = "Up to date (v${BuildConfig.VERSION_NAME})"
                    if (!silentIfCurrent) showWristFeedback("Watch up to date ✓")
                }
            }.onFailure {
                if (!silentIfCurrent) {
                    watchOtaStatus = "No Wi-Fi — tap Phone BT OTA"
                    showWristFeedback("Use Phone BT OTA")
                }
            }
        }
    }

    LaunchedEffect(wristToast) {
        if (wristToast.isNotBlank()) {
            delay(2600L)
            wristToast = ""
        }
    }

    // Initial cached IO hydration + Bluetooth pull + request fresh phone sync + optional Watch OTA auto-check
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        snapshot = withContext(Dispatchers.IO) {
            WatchStoreAndSync.loadCachedSnapshot(context)
        }
        phoneConnectedCount = WatchStoreAndSync.countConnectedPhones(context)
        WatchStoreAndSync.pullFromDataLayer(context)?.let { pulled ->
            snapshot = pulled
        }
        WatchStoreAndSync.sendCommandToPhone(
            context,
            JSONObject().put("action", "REQUEST_SYNC"),
        )
        if (watchAutoCheck) {
            runWatchOtaCheck(silentIfCurrent = true)
        }
    }

    // Live BroadcastReceiver for Phone -> Watch pushes & Bluetooth OTA completions
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val msg = intent?.getStringExtra("toast").orEmpty()
                if (msg.isNotBlank()) {
                    watchOtaStatus = msg
                    showWristFeedback(msg)
                }
                scope.launch {
                    val loaded = withContext(Dispatchers.IO) {
                        WatchStoreAndSync.loadCachedSnapshot(context) to WatchOtaUpdater.getPendingStagedTag(context)
                    }
                    snapshot = loaded.first
                    stagedTag = loaded.second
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
    val scopedActs = remember(acts, activeOrgFilter) {
        when (activeOrgFilter) {
            "CUB_SCOUTS" -> acts.filter { it.track == "CUB_SCOUTS" || it.id.startsWith("cub_") }.ifEmpty { acts }
            "SCOUTS_BSA" -> acts.filter { it.track == "SCOUTS_BSA" || it.id.startsWith("bsa_") }.ifEmpty { acts }
            "DAY_CAMP" -> acts.filter { it.track == "DAY_CAMP" || it.id.startsWith("day_camp") }.ifEmpty { acts }
            else -> acts
        }
    }
    val safeIndex = if (scopedActs.isEmpty()) 0 else selectedActIndex.mod(scopedActs.size)
    val focusedAct = scopedActs.getOrNull(safeIndex)
    var selectedCompIdx by remember { mutableIntStateOf(0) }
    var selectedEntryIdx by remember { mutableIntStateOf(0) }
    var selectedCritIdx by remember { mutableIntStateOf(0) }
    val scopedComps = remember(snapshot.customCompetitions, activeOrgFilter) {
        val all = snapshot.customCompetitions
        if (activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP")) {
            all.filter { it.track == activeOrgFilter }.ifEmpty { all }
        } else all
    }
    var wristTorchMode by remember { mutableStateOf<String?>(null) }
    var wristStrobePhase by remember { mutableStateOf(true) }
    LaunchedEffect(wristTorchMode) {
        if (wristTorchMode == "STROBE") {
            while (true) {
                wristStrobePhase = true
                delay(220L)
                wristStrobePhase = false
                delay(220L)
            }
        } else {
            wristStrobePhase = true
        }
    }
    val scopedShelterEntries = remember(snapshot.shelterRollCalls, focusedAct?.id) {
        val fId = focusedAct?.id.orEmpty()
        if (fId.isNotBlank()) {
            snapshot.shelterRollCalls.filter { it.activityId.isBlank() || it.activityId == fId }
                .ifEmpty { snapshot.shelterRollCalls }
        } else {
            snapshot.shelterRollCalls
        }
    }
    val readyStagedFile = WatchOtaUpdater.getReadyStagedApk(context)

    if (wristTorchMode != null) {
        val torchBg = when (wristTorchMode) {
            "RED" -> Color(0xFFB91C1C)
            "STROBE" -> if (wristStrobePhase) Color(0xFFF59E0B) else Color(0xFF060A0D)
            else -> Color.White
        }
        val torchFg = if (wristTorchMode == "WHITE" || (wristTorchMode == "STROBE" && wristStrobePhase)) {
            Color.Black
        } else {
            Color.White
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(torchBg)
                .padding(14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = when (wristTorchMode) {
                        "RED" -> "🔴 RED NIGHT TORCH"
                        "STROBE" -> "🚨 MARSHAL STROBE"
                        else -> "🔦 WRIST FLOODLIGHT"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = torchFg,
                    textAlign = TextAlign.Center,
                )
                CompactChip(
                    onClick = {
                        WatchHaptics.tick(context)
                        wristTorchMode = when (wristTorchMode) {
                            "RED" -> "STROBE"
                            "STROBE" -> "WHITE"
                            else -> "RED"
                        }
                    },
                    label = { Text("↻ Mode", fontSize = 11.sp) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                )
                CompactChip(
                    onClick = {
                        WatchHaptics.tick(context)
                        wristTorchMode = null
                    },
                    label = { Text("✕ Exit Torch", fontSize = 11.sp) },
                    colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                )
            }
        }
        return
    }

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
                        text = "FRONTIER WATCH HQ • v${BuildConfig.VERSION_NAME}",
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

            // Live Top-of-Wrist OTA Update Banner (shown automatically when a newer release or Bluetooth-staged APK exists)
            if (readyStagedFile != null || watchLatestRelease?.isNewer == true) {
                item {
                    WatchDeckCard(
                        eyebrow = "⬇ WATCH UPDATE READY",
                        accent = WatchEmerald,
                    ) {
                        val targetTag = stagedTag.ifBlank { watchLatestRelease?.tagName ?: "Latest" }
                        Text(
                            text = if (watchOtaDownloading) {
                                "Downloading $targetTag ($watchOtaProgress%)..."
                            } else if (readyStagedFile != null) {
                                "$targetTag staged on wrist!"
                            } else {
                                "Release $targetTag available!"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchEmerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                if (readyStagedFile != null) {
                                    WatchOtaUpdater.commitApkViaPackageInstaller(context, readyStagedFile)
                                } else {
                                    val rel = watchLatestRelease
                                    if (rel != null && rel.watchApkDownloadUrl.isNotBlank()) {
                                        startWatchApkDownloadAndInstall(rel.watchApkDownloadUrl, rel.tagName)
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = if (!WatchOtaUpdater.canInstallPackages(context) && readyStagedFile != null) {
                                        "Allow & Install $targetTag"
                                    } else {
                                        "Install $targetTag Now"
                                    },
                                    fontSize = 11.sp,
                                )
                            },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 0B. v7.1.0 5-Organization Wrist Section Selector (declutters rotary crown scrolling)
            item {
                WatchDeckCard(
                    eyebrow = "🧭 SELECT ORGANIZATION",
                    accent = WatchAmber,
                ) {
                    val row1 = listOf(
                        "CUB_SCOUTS" to "🏕️ Cubs",
                        "SCOUTS_BSA" to "⚜️ BSA",
                        "DAY_CAMP" to "☀️ Camp",
                    )
                    val row2 = listOf(
                        "FRONTIER_DISTRICT" to "🧭 Dist",
                        "HAWK_MOUNTAIN_COUNCIL" to "🦅 HMC",
                        "ALL" to "✦ All",
                    )
                    listOf(row1, row2).forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            row.forEach { (orgId, label) ->
                                val selected = activeOrgFilter == orgId
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        activeOrgFilter = orgId
                                        selectedActIndex = 0
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = if (selected) {
                                        ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black)
                                    } else {
                                        ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 1. 30-Minute GTSS Weather Hold Wrist Card (Frontier District & Day Camp, or always pinned when active!)
            if (activeWeatherHold != null || activeOrgFilter in setOf("FRONTIER_DISTRICT", "DAY_CAMP", "ALL")) {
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
            }

            // 2. Remote Bluetooth PA & 20s Chair Audio Briefing Deck (Frontier District HQ)
            if (activeOrgFilter in setOf("FRONTIER_DISTRICT", "ALL")) {
                item {
                    WatchDeckCard(
                        eyebrow = "🧭 FRONTIER • 🔊 PA & BRIEFING",
                        accent = WatchAmber,
                    ) {
                        CompactChip(
                            onClick = {
                                triggerRemoteOrWristPa(
                                    paKind = "CHAIR_BRIEFING",
                                    fallbackSpeech = snapshot.chairBriefing,
                                )
                            },
                            label = { Text("🔊 20s Chair Briefing", fontSize = 11.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchAmber, contentColor = Color.Black),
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
            }

            // 2B. v8.0.0 Hands-Free Wrist Voice Field Memo -> Pixel Action / AAR Fix / Roundtable Note
            item {
                val (_, activeBucketLabel) = voiceBuckets[voiceBucketIdx.mod(voiceBuckets.size)]
                WatchDeckCard(
                    eyebrow = "🎙️ WRIST VOICE NOTE → PIXEL",
                    accent = WatchEmerald,
                ) {
                    Text(
                        text = if (lastWristVoiceMemo.isNotBlank()) {
                            lastWristVoiceMemo
                        } else {
                            "Dictate hands-free into $activeBucketLabel"
                        },
                        fontSize = 10.sp,
                        color = if (lastWristVoiceMemo.isNotBlank()) WatchEmerald else WatchTextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (snapshot.activeGearLoans > 0 || snapshot.customCompSummary.isNotBlank()) {
                        Text(
                            text = buildList {
                                if (snapshot.activeGearLoans > 0) add("🧰 ${snapshot.activeGearLoans} loan(s)")
                                if (snapshot.customCompSummary.isNotBlank()) add("🏆 ${snapshot.customCompSummary.take(18)}")
                            }.joinToString(" • "),
                            fontSize = 9.sp,
                            color = WatchAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                voiceBucketIdx = (voiceBucketIdx + 1) % voiceBuckets.size
                            },
                            label = { Text("↻ $activeBucketLabel", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                    )
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak $activeBucketLabel...")
                                }
                                runCatching {
                                    wristSpeechLauncher.launch(speechIntent)
                                }.onFailure {
                                    showWristFeedback("Voice input unavailable")
                                }
                            },
                            label = { Text("🎙️ Speak", fontSize = 11.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. First Aid Meet Wrist Stopwatch + Haptics (Scouts BSA)
            if (activeOrgFilter in setOf("SCOUTS_BSA", "ALL")) {
                item {
                    val mins = faRemainingSec / 60
                    val secs = faRemainingSec % 60
                    WatchDeckCard(
                        eyebrow = "⚜️ BSA FIRST AID • ${snapshot.firstAid.stationName.uppercase()}",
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
            }

            // 4. Station Rotation Bell Clock & Period Advancer (District Day Camp & Cub Scouts)
            if (activeOrgFilter in setOf("DAY_CAMP", "CUB_SCOUTS", "ALL")) {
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
            }

            // 5. Pinewood Derby Pit & Track Glance Card (Cub Scouts)
            if (activeOrgFilter in setOf("CUB_SCOUTS", "ALL")) {
                item {
                    val db = snapshot.derby
                    WatchDeckCard(
                        eyebrow = "🏕️ CUBS • 🏎 DERBY (${db.carsPassed} CARS)",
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
            }

            // 5B. Tactical Radio Dispatch (Frontier District) — cleanly separated from Scouts BSA Klondike!
            if (activeOrgFilter in setOf("FRONTIER_DISTRICT", "ALL")) {
                item {
                    WatchDeckCard(
                        eyebrow = "🧭 FRONTIER • 📻 HQ RADIO DISPATCH",
                        accent = WatchAmber,
                    ) {
                        Text(
                            text = snapshot.latestDispatchSummary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (snapshot.latestDispatchSummary.contains("MEDICAL")) WatchCoral else WatchEmerald,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (snapshot.latestGateArrival.isNotBlank()) {
                            Text(
                                text = "⛺ Gate: ${snapshot.latestGateArrival}",
                                fontSize = 10.sp,
                                color = WatchAmber,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            listOf(
                                "MEDICAL_NEEDED" to "🚑 Med",
                                "WATER_REFILL" to "🧊 H2O",
                            ).forEach { (kind, lbl) ->
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.twoMinuteWarning(context)
                                        scope.launch {
                                            val sent = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject()
                                                    .put("action", "SEND_TACTICAL_DISPATCH")
                                                    .put("kind", kind)
                                                    .put("zone", focusedAct?.venue?.ifBlank { "Station HQ" } ?: "Station HQ")
                                                    .put("speakPa", kind == "MEDICAL_NEEDED"),
                                            )
                                            showWristFeedback(if (sent) "$lbl Dispatched ✓" else "Connect Phone")
                                        }
                                    },
                                    label = { Text(lbl, fontSize = 10.sp) },
                                    colors = ChipDefaults.secondaryChipColors(
                                        backgroundColor = if (kind == "MEDICAL_NEEDED") WatchCoral else WatchSurfaceHigh,
                                        contentColor = if (kind == "MEDICAL_NEEDED") Color.Black else WatchTextPrimary,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            listOf(
                                "TRACK_READY" to "🏁 Track",
                                "GATE_COMPLETE" to "✅ Gate",
                            ).forEach { (kind, lbl) ->
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        scope.launch {
                                            val sent = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject()
                                                    .put("action", "SEND_TACTICAL_DISPATCH")
                                                    .put("kind", kind)
                                                    .put("zone", "Main Track / Gate")
                                                    .put("speakPa", kind == "TRACK_READY"),
                                            )
                                            showWristFeedback(if (sent) "$lbl Sent ✓" else "Connect Phone")
                                        }
                                    },
                                    label = { Text(lbl, fontSize = 10.sp) },
                                    colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 5C. Klondike Sled Sprint Stopwatch (Scouts BSA)
            if (activeOrgFilter in setOf("SCOUTS_BSA", "ALL")) {
                item {
                    val klMins = klElapsedSec / 60
                    val klSecs = klElapsedSec % 60
                    val klPatrols = snapshot.klondikePatrolNames
                    val safeKlIdx = if (klPatrols.isEmpty()) 0 else klPatrolIdx.mod(klPatrols.size)
                    val activeKlPatrol = klPatrols.getOrNull(safeKlIdx) ?: "Trail Patrol"
                    WatchDeckCard(
                        eyebrow = "⚜️ SCOUTS BSA • 🛷 KLONDIKE SPRINT",
                        accent = WatchEmerald,
                    ) {
                        Text(
                            text = "🛷 %02d:%02d • %s".format(klMins, klSecs, activeKlPatrol.take(14)),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (klRunning) WatchEmerald else WatchAmber,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = snapshot.klondikeSummary,
                            fontSize = 10.sp,
                            color = WatchTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    klRunning = !klRunning
                                },
                                label = { Text(if (klRunning) "Stop" else "🛷 Go", fontSize = 10.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    klRunning = false
                                    val recorded = klElapsedSec.coerceAtLeast(1)
                                    scope.launch {
                                        val sent = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "LOG_KLONDIKE_SPRINT")
                                                .put("elapsedSec", recorded)
                                                .put("patrolLabel", activeKlPatrol),
                                        )
                                        if (klPatrols.isNotEmpty()) {
                                            klPatrolIdx = (safeKlIdx + 1) % klPatrols.size
                                        }
                                        klElapsedSec = 0
                                        showWristFeedback(if (sent) "Logged Sled Time ✓" else "Connect Phone")
                                    }
                                },
                                label = { Text("Save", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    klRunning = false
                                    klElapsedSec = 0
                                },
                                label = { Text("0:00", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            )
                        }
                    }
                }
            }

            // 6. Trailhead Gate Headcount Clicker (Zero PII — Cub Scouts, Scouts BSA, Day Camp)
            if (focusedAct == null && activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "ALL")) {
                item {
                    WatchDeckCard(
                        eyebrow = "📅 YOUR EVENTS & GOOGLE CAL",
                        accent = WatchAmber,
                    ) {
                        Text(
                            text = "No events in this section yet",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchTextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Add events or sync Google Calendar on your Pixel phone, then tap ↻ Sync Phone.",
                            fontSize = 10.sp,
                            color = WatchTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else if (focusedAct != null && activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "ALL")) {
                item {
                    WatchDeckCard(
                        eyebrow = "⛺ GATE HEADCOUNT CLICKER",
                        accent = WatchAmber,
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                selectedActIndex = (safeIndex + 1) % scopedActs.size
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

            // 6B. v9.0.0 Wrist Run-of-Show Timeline Checkoff Deck (Cubs, Scouts BSA, Day Camp, All)
            if (activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "ALL") && focusedAct != null) {
                item {
                    val ros = focusedAct.runOfShow
                    val doneCount = ros.count { it.done }
                    WatchDeckCard(
                        eyebrow = "📋 WRIST RUN-OF-SHOW (${doneCount}/${ros.size})",
                        accent = WatchEmerald,
                    ) {
                        CompactChip(
                            onClick = {
                                if (scopedActs.size > 1) {
                                    WatchHaptics.tick(context)
                                    selectedActIndex = (safeIndex + 1) % scopedActs.size
                                }
                            },
                            label = {
                                Text(
                                    text = "${focusedAct.title}${if (scopedActs.size > 1) " ↻" else ""}",
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (ros.isEmpty()) {
                            Text(
                                text = "Apply a Playbook Template or add Run-of-Show blocks on your Pixel to check them off here.",
                                fontSize = 10.sp,
                                color = WatchTextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            ros.take(10).forEach { blk ->
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        val nextDone = !blk.done
                                        val updatedActs = acts.map { act ->
                                            if (act.id == focusedAct.id) {
                                                act.copy(
                                                    runOfShow = act.runOfShow.map { r ->
                                                        if (r.id == blk.id) r.copy(done = nextDone) else r
                                                    }
                                                )
                                            } else act
                                        }
                                        snapshot = WatchStoreAndSync.saveSnapshotObject(
                                            context,
                                            snapshot.copy(activities = updatedActs),
                                        )
                                        scope.launch {
                                            val ok = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject()
                                                    .put("action", "TOGGLE_RUN_OF_SHOW_BLOCK")
                                                    .put("activityId", focusedAct.id)
                                                    .put("blockId", blk.id)
                                                    .put("done", nextDone),
                                            )
                                            showWristFeedback(
                                                if (ok) {
                                                    if (nextDone) "✓ ${blk.timeLabel} Done" else "Re-opened ${blk.timeLabel}"
                                                } else "Saved on Watch",
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = "${if (blk.done) "✓" else "○"} ${blk.timeLabel} ${blk.title}".trim(),
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = if (blk.done) {
                                        ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black)
                                    } else {
                                        ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            // 6C. v9.0.0 Custom Competition Scorecard Quick-Judge Deck (Zero Youth PII)
            if (activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "ALL") && scopedComps.isNotEmpty()) {
                item {
                    val activeComp = scopedComps[selectedCompIdx.mod(scopedComps.size)]
                    val activeEntries = activeComp.entries
                    val activeCrits = activeComp.criteria

                    WatchDeckCard(
                        eyebrow = "🏆 QUICK-JUDGE SCORECARD",
                        accent = WatchCopper,
                    ) {
                        CompactChip(
                            onClick = {
                                if (scopedComps.size > 1) {
                                    WatchHaptics.tick(context)
                                    selectedCompIdx = (selectedCompIdx + 1) % scopedComps.size
                                    selectedEntryIdx = 0
                                    selectedCritIdx = 0
                                }
                            },
                            label = {
                                Text(
                                    text = "${activeComp.title}${if (scopedComps.size > 1) " ↻" else ""}",
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (activeEntries.isEmpty() || activeCrits.isEmpty()) {
                            Text(
                                text = "Add a Unit/Patrol entry on Pixel or Web HQ to quick-score from your wrist.",
                                fontSize = 10.sp,
                                color = WatchTextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            val ent = activeEntries[selectedEntryIdx.mod(activeEntries.size)]
                            val crit = activeCrits[selectedCritIdx.mod(activeCrits.size)]
                            val curPts = ent.scoresByCriterionId[crit.id] ?: 0
                            val maxPossible = activeCrits.sumOf { it.maxPoints }

                            CompactChip(
                                onClick = {
                                    if (activeEntries.size > 1) {
                                        WatchHaptics.tick(context)
                                        selectedEntryIdx = (selectedEntryIdx + 1) % activeEntries.size
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${ent.unitLabel} • ${ent.teamOrDenName} (${ent.totalPoints}/$maxPossible)${if (activeEntries.size > 1) " ↻" else ""}",
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            CompactChip(
                                onClick = {
                                    if (activeCrits.size > 1) {
                                        WatchHaptics.tick(context)
                                        selectedCritIdx = (selectedCritIdx + 1) % activeCrits.size
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${crit.label}: $curPts / ${crit.maxPoints} pts${if (activeCrits.size > 1) " ↻" else ""}",
                                        fontSize = 10.sp,
                                        color = WatchAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            fun applyWristCriterionScore(newPts: Int) {
                                val clamped = newPts.coerceIn(0, crit.maxPoints)
                                val nextScores = ent.scoresByCriterionId + (crit.id to clamped)
                                val updatedComps = snapshot.customCompetitions.map { c ->
                                    if (c.id == activeComp.id) {
                                        c.copy(
                                            entries = c.entries.map { e ->
                                                if (e.id == ent.id) e.copy(scoresByCriterionId = nextScores) else e
                                            }
                                        )
                                    } else c
                                }
                                snapshot = WatchStoreAndSync.saveSnapshotObject(
                                    context,
                                    snapshot.copy(customCompetitions = updatedComps),
                                )
                                scope.launch {
                                    val scJson = JSONObject().apply {
                                        nextScores.forEach { (k, v) -> put(k, v) }
                                    }
                                    val ok = WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject()
                                            .put("action", "SCORE_CUSTOM_COMP_ENTRY")
                                            .put("compId", activeComp.id)
                                            .put("entryId", ent.id)
                                            .put("unitLabel", ent.unitLabel)
                                            .put("teamOrDenName", ent.teamOrDenName)
                                            .put("scores", scJson),
                                    )
                                    showWristFeedback(if (ok) "Saved ${nextScores.values.sum()} pts ✓" else "Saved on Watch")
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        applyWristCriterionScore(curPts - 5)
                                    },
                                    label = { Text("-5", fontSize = 10.sp) },
                                    colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                    modifier = Modifier.weight(1f),
                                )
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        applyWristCriterionScore(curPts + 5)
                                    },
                                    label = { Text("+5", fontSize = 10.sp) },
                                    colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                    modifier = Modifier.weight(1f),
                                )
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.twoMinuteWarning(context)
                                        applyWristCriterionScore(crit.maxPoints)
                                    },
                                    label = { Text("Max", fontSize = 10.sp) },
                                    colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 6D. v10.0.0 Wave 2 Gate Walk-In Headcount & Deposit Envelope Tally Deck
            if (activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "COUNCIL", "ALL") && focusedAct != null) {
                item {
                    WatchDeckCard(
                        eyebrow = "💵 GATE WALK-IN & DEPOSIT",
                        accent = WatchEmerald,
                    ) {
                        Text(
                            text = focusedAct.title,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Walk-Ins: ${focusedAct.walkInYouthCount}Y / ${focusedAct.walkInAdultCount}A • Env $%.0f".format(
                                focusedAct.envelopeDepositDollars
                            ),
                            fontSize = 10.sp,
                            color = WatchTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        fun adjustWristWalkIn(yDelta: Int, aDelta: Int) {
                            val updatedActs = acts.map { a ->
                                if (a.id == focusedAct.id) {
                                    a.copy(
                                        walkInYouthCount = (a.walkInYouthCount + yDelta).coerceAtLeast(0),
                                        walkInAdultCount = (a.walkInAdultCount + aDelta).coerceAtLeast(0),
                                        checkedInYouth = (a.checkedInYouth + yDelta).coerceAtLeast(0),
                                        checkedInAdults = (a.checkedInAdults + aDelta).coerceAtLeast(0),
                                    )
                                } else a
                            }
                            snapshot = WatchStoreAndSync.saveSnapshotObject(
                                context,
                                snapshot.copy(activities = updatedActs),
                            )
                            scope.launch {
                                val ok = WatchStoreAndSync.sendCommandToPhone(
                                    context,
                                    JSONObject()
                                        .put("action", "ADJUST_WALK_IN_TALLY")
                                        .put("activityId", focusedAct.id)
                                        .put("youthDelta", yDelta)
                                        .put("adultDelta", aDelta),
                                )
                                showWristFeedback(if (ok) "Synced Walk-In Tally ✓" else "Saved on Watch")
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    adjustWristWalkIn(-1, 0)
                                },
                                label = { Text("-1Y", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(0.85f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    adjustWristWalkIn(1, 0)
                                },
                                label = { Text("+1Y", fontSize = 10.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    adjustWristWalkIn(0, 1)
                                },
                                label = { Text("+1A", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 6E. v11.0.0 Wave 3 Severe-Weather Shelter Unit Accountability Roll-Call Deck
            if (activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "FRONTIER_DISTRICT", "ALL")) {
                item {
                    val accCount = scopedShelterEntries.count { it.accountedFor }
                    val totCount = scopedShelterEntries.size
                    WatchDeckCard(
                        eyebrow = if (activeWeatherHold != null) "⛈️ ACTIVE SHELTER ROLL-CALL" else "⛈️ SHELTER ROLL-CALL",
                        accent = if (totCount > 0 && accCount == totCount) WatchEmerald else WatchAmber,
                    ) {
                        Text(
                            text = if (totCount == 0) {
                                "Tap Sync to load checked-in Packs/Troops"
                            } else if (accCount == totCount) {
                                "ALL CLEAR: $accCount/$totCount Units Safe ✓"
                            } else {
                                "Accounted: $accCount/$totCount Units (${totCount - accCount} Missing)"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (totCount > 0 && accCount == totCount) WatchEmerald else WatchAmber,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "SYNC_SHELTER_UNITS")
                                                .put("activityId", focusedAct?.id.orEmpty()),
                                        )
                                        showWristFeedback(if (ok) "Syncing Shelter Units..." else "Connect Pixel Phone")
                                    }
                                },
                                label = { Text("🔄 Sync", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    triggerRemoteOrWristPa(
                                        paKind = "SHELTER_ROLL_CALL",
                                        fallbackSpeech = "Attention Unit Leaders: please confirm Shelter Roll-Call headcount on Channel 1 HQ.",
                                    )
                                },
                                label = { Text("🔊 PA Call", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        scopedShelterEntries.take(10).forEach { rc ->
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val nextAcc = !rc.accountedFor
                                    val nextList = snapshot.shelterRollCalls.map {
                                        if (it.id == rc.id) it.copy(accountedFor = nextAcc) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(shelterRollCalls = nextList),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "TOGGLE_SHELTER_UNIT")
                                                .put("entryId", rc.id)
                                                .put("activityId", rc.activityId)
                                                .put("unitLabel", rc.unitLabel)
                                                .put("accountedFor", nextAcc),
                                        )
                                        showWristFeedback(
                                            if (ok) {
                                                if (nextAcc) "✓ ${rc.unitLabel} Safe" else "${rc.unitLabel} Pending"
                                            } else "Saved on Watch"
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${if (rc.accountedFor) "✓" else "○"} ${rc.unitLabel} (${rc.shelterZone})",
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = if (rc.accountedFor) {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black)
                                } else {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 6F. v11.0.0 Wave 3 Field Marshal Wrist Torch & Strobe Deck
            item {
                WatchDeckCard(
                    eyebrow = "🔦 WRIST MARSHAL TORCH & STROBE",
                    accent = WatchCopper,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                wristTorchMode = "RED"
                            },
                            label = { Text("🔴 Red", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                wristTorchMode = "STROBE"
                            },
                            label = { Text("🚨 Strobe", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                wristTorchMode = "WHITE"
                            },
                            label = { Text("🔦 White", fontSize = 10.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 6G. v12.0.0 Wave 4 Pinewood Derby Pit-Repair & Re-Weigh Queue Wrist Deck (Car # Only)
            if (activeOrgFilter in setOf("CUB_SCOUTS", "ALL") && snapshot.derbyPitQueue.isNotEmpty()) {
                item {
                    val readyCount = snapshot.derbyPitQueue.count { it.status == "READY_FOR_REWEIGH" }
                    WatchDeckCard(
                        eyebrow = "🔧 DERBY PIT (${snapshot.derbyPitQueue.size} • $readyCount RE-WEIGH)",
                        accent = if (readyCount > 0) WatchAmber else WatchCoral,
                    ) {
                        CompactChip(
                            onClick = {
                                triggerRemoteOrWristPa(
                                    paKind = "DERBY_PIT_REWEIGH",
                                    fallbackSpeech = "Attention Pinewood Derby Pit Table: cars marked Ready for Re-Weigh, report to the 5-ounce scale.",
                                )
                            },
                            label = { Text("🔊 PA Call Re-Weigh Cars", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        snapshot.derbyPitQueue.take(6).forEach { pit ->
                            val isReady = pit.status == "READY_FOR_REWEIGH"
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val nextStatus = if (pit.status == "IN_PIT_REPAIR") "READY_FOR_REWEIGH" else "PASSED_INSPECTION"
                                    val nextQueue = if (nextStatus == "PASSED_INSPECTION") {
                                        snapshot.derbyPitQueue.filterNot { it.id == pit.id }
                                    } else {
                                        snapshot.derbyPitQueue.map {
                                            if (it.id == pit.id) it.copy(status = nextStatus) else it
                                        }
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(derbyPitQueue = nextQueue),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "ADVANCE_DERBY_PIT_CAR")
                                                .put("carNumber", pit.carNumber)
                                                .put("nextStatus", nextStatus),
                                        )
                                        showWristFeedback(
                                            if (ok) {
                                                if (nextStatus == "READY_FOR_REWEIGH") "Car #${pit.carNumber} Re-Weigh ⚖️"
                                                else "Car #${pit.carNumber} Passed ✓"
                                            } else "Updated on Watch"
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${if (isReady) "⚖️" else "🔧"} Car #${pit.carNumber} (${String.format(java.util.Locale.US, "%.2f", pit.measuredWeightOz)}oz)",
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = if (isReady) {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchAmber, contentColor = Color.Black)
                                } else {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 6H. v12.0.0 Wave 4 Timed Orienteering Trail Starter & Finish Stamp Wrist Deck
            if (activeOrgFilter in setOf("SCOUTS_BSA", "DAY_CAMP", "ALL") && snapshot.orienteeringRuns.isNotEmpty()) {
                item {
                    val stagedCount = snapshot.orienteeringRuns.count { it.status == "STAGED" }
                    val onTrailCount = snapshot.orienteeringRuns.count { it.status == "ON_TRAIL" }
                    WatchDeckCard(
                        eyebrow = "🧭 TRAIL COURSE ($onTrailCount ON TRAIL)",
                        accent = WatchEmerald,
                    ) {
                        if (stagedCount > 0) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.twoMinuteWarning(context)
                                    val firstStaged = snapshot.orienteeringRuns
                                        .filter { it.status == "STAGED" }
                                        .minByOrNull { it.waveNumber }
                                    if (firstStaged != null) {
                                        val updatedRuns = snapshot.orienteeringRuns.map {
                                            if (it.id == firstStaged.id) it.copy(status = "ON_TRAIL") else it
                                        }
                                        snapshot = WatchStoreAndSync.saveSnapshotObject(
                                            context,
                                            snapshot.copy(orienteeringRuns = updatedRuns),
                                        )
                                        scope.launch {
                                            val ok = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject().put("action", "START_NEXT_TRAIL_WAVE"),
                                            )
                                            showWristFeedback(if (ok) "Launched Wave #${firstStaged.waveNumber} 🚀" else "Started on Watch")
                                        }
                                    }
                                },
                                label = { Text("🚀 Start Next Wave ($stagedCount)", fontSize = 10.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        snapshot.orienteeringRuns.take(6).forEach { tr ->
                            CompactChip(
                                onClick = {
                                    if (tr.status == "ON_TRAIL") {
                                        WatchHaptics.twoMinuteWarning(context)
                                        val updated = snapshot.orienteeringRuns.map {
                                            if (it.id == tr.id) it.copy(status = "FINISHED") else it
                                        }
                                        snapshot = WatchStoreAndSync.saveSnapshotObject(
                                            context,
                                            snapshot.copy(orienteeringRuns = updated),
                                        )
                                        scope.launch {
                                            val ok = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject()
                                                    .put("action", "FINISH_TRAIL_RUN")
                                                    .put("runId", tr.id),
                                            )
                                            showWristFeedback(if (ok) "🏁 ${tr.unitLabel} Finish!" else "Stamped on Watch")
                                        }
                                    } else {
                                        WatchHaptics.tick(context)
                                    }
                                },
                                label = {
                                    val prefix = when (tr.status) {
                                        "FINISHED" -> "🏁"
                                        "ON_TRAIL" -> "⏱️ Tap Finish:"
                                        else -> "W${tr.waveNumber}"
                                    }
                                    Text(
                                        text = "$prefix ${tr.unitLabel} ${tr.patrolOrTeamName} (${tr.netTimeLabel})",
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = when (tr.status) {
                                    "ON_TRAIL" -> ChipDefaults.primaryChipColors(backgroundColor = WatchAmber, contentColor = Color.Black)
                                    else -> ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 7A. 2nd Wednesday Frontier District Roundtable Check-In & Deadline Pulse (Frontier District)
            if (activeOrgFilter in setOf("FRONTIER_DISTRICT", "ALL")) {
                item {
                    WatchDeckCard(
                        eyebrow = "🧭 FRONTIER • 2ND-WED ROUNDTABLE",
                        accent = WatchEmerald,
                    ) {
                        Text(
                            text = if (snapshot.daysUntilRoundtable == 0L) {
                                "Roundtable: TONIGHT!"
                            } else {
                                "Next: ${snapshot.nextRoundtableDate} (${snapshot.daysUntilRoundtable}d)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchAmber,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (snapshot.overdueGearCount > 0 || snapshot.expiringToteCount > 0 || snapshot.proactiveAlertCount > 0) {
                                "⏰ ${snapshot.proactiveAlertCount} Alert(s) • 🧰 ${snapshot.overdueGearCount} Loan • ⚖️ ${snapshot.expiringToteCount} Tote"
                            } else {
                                "2nd Wednesday Monthly Unit Huddle • All Gates Clear ✓"
                            },
                            fontSize = 10.sp,
                            color = if (snapshot.overdueGearCount > 0 || snapshot.expiringToteCount > 0) WatchCoral else WatchTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (snapshot.pendingCoLeadCount > 0) {
                            Text(
                                text = "🔗 ${snapshot.pendingCoLeadCount} Co-Lead Update(s) Ready in Phone Inbox",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchAmber,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (snapshot.roundtableUnits.isNotEmpty()) {
                            val todayIso = java.time.LocalDate.now().toString()
                            snapshot.roundtableUnits.take(8).forEach { ru ->
                                val checkedRecently = !ru.needsPersonalInvite
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        val updatedUnits = snapshot.roundtableUnits.map {
                                            if (it.unitLabel == ru.unitLabel) {
                                                it.copy(needsPersonalInvite = false, lastTouchDate = todayIso)
                                            } else it
                                        }
                                        snapshot = WatchStoreAndSync.saveSnapshotObject(
                                            context,
                                            snapshot.copy(roundtableUnits = updatedUnits),
                                        )
                                        scope.launch {
                                            val ok = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject()
                                                    .put("action", "ROUNDTABLE_UNIT_CHECKIN")
                                                    .put("unitLabel", ru.unitLabel),
                                            )
                                            showWristFeedback(
                                                if (ok) "🤝 ${ru.unitLabel} Checked In @ RT ✓"
                                                else "${ru.unitLabel} Logged on Watch"
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (checkedRecently) "✓ ${ru.unitLabel} (Reached)" else "🤝 Tap RT Check-In: ${ru.unitLabel}",
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = if (checkedRecently) {
                                        ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                    } else {
                                        ChipDefaults.primaryChipColors(backgroundColor = WatchAmber, contentColor = Color.Black)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            // 7A2. Vehicle & Track-Trailer 2-Stage Load-In / Pack-Out Wrist Checkoff (Frontier District)
            if (activeOrgFilter in setOf("FRONTIER_DISTRICT", "ALL")) {
                item {
                    val items = snapshot.loadManifest
                    val loadedCount = items.count { it.loadStage == "LOADED_IN" || it.loadStage == "PACKED_OUT" }
                    val packedCount = items.count { it.loadStage == "PACKED_OUT" }
                    WatchDeckCard(
                        eyebrow = "🚚 TRAILER & GEAR LOAD-PLAN",
                        accent = if (items.isNotEmpty() && packedCount == items.size) WatchEmerald else WatchAmber,
                    ) {
                        Text(
                            text = if (items.isEmpty()) {
                                "Tap Sync Totes to pull your gear totes"
                            } else {
                                "In: $loadedCount/${items.size} • Camp Pack-Out: $packedCount/${items.size}"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (items.isNotEmpty() && packedCount == items.size) WatchEmerald else WatchAmber,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                scope.launch {
                                    val ok = WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject().put("action", "SYNC_TOTES_TO_LOAD_PLAN"),
                                    )
                                    showWristFeedback(if (ok) "Syncing Totes to Load-Plan..." else "Connect Pixel Phone")
                                }
                            },
                            label = { Text("🔄 Sync Totes from Phone", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        items.take(10).forEach { lm ->
                            val nextStage = when (lm.loadStage) {
                                "STAGED" -> "LOADED_IN"
                                "LOADED_IN" -> "PACKED_OUT"
                                else -> "STAGED"
                            }
                            val prefix = when (lm.loadStage) {
                                "PACKED_OUT" -> "🏕️✓ Out:"
                                "LOADED_IN" -> "🚚✓ In:"
                                else -> "○ Stage:"
                            }
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updated = snapshot.loadManifest.map {
                                        if (it.id == lm.id) it.copy(loadStage = nextStage) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(loadManifest = updated),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "CYCLE_LOAD_MANIFEST_ITEM")
                                                .put("itemId", lm.id),
                                        )
                                        showWristFeedback(
                                            if (ok) "${lm.itemName.take(12)} → ${if (nextStage == "PACKED_OUT") "Packed Out ✓" else if (nextStage == "LOADED_IN") "Loaded In ✓" else "Staged"}"
                                            else "Saved on Watch"
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = "$prefix ${lm.itemName}",
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = when (lm.loadStage) {
                                    "PACKED_OUT" -> ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black)
                                    "LOADED_IN" -> ChipDefaults.primaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black)
                                    else -> ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 7B. Beaver Family Service Center Wrist Speed-Dial (Hawk Mountain Council)
            if (activeOrgFilter in setOf("HAWK_MOUNTAIN_COUNCIL", "ALL")) {
                item {
                    WatchDeckCard(
                        eyebrow = "🦅 HAWK MTN • BEAVER CTR (610) 926-3406",
                        accent = WatchEmerald,
                    ) {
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

            // 8. Built-In Watch OTA Auto-Updater (Hawk Mountain Council / System & All)
            if (activeOrgFilter in setOf("HAWK_MOUNTAIN_COUNCIL", "ALL")) {
                item {
                    val canInstall = WatchOtaUpdater.canInstallPackages(context)
                    WatchDeckCard(
                        eyebrow = "🦅 SYSTEM • ⬇ WATCH OTA UPDATER",
                        accent = WatchCopper,
                    ) {
                        Text(
                            text = if (watchOtaDownloading) {
                                "Downloading ($watchOtaProgress%)..."
                            } else if (watchOtaChecking) {
                                "Checking GitHub Releases..."
                            } else {
                                watchOtaStatus
                            },
                            fontSize = 10.sp,
                            color = if (watchLatestRelease?.isNewer == true || readyStagedFile != null) WatchEmerald else WatchTextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val rel = watchLatestRelease
                                    if (readyStagedFile != null) {
                                        WatchOtaUpdater.commitApkViaPackageInstaller(context, readyStagedFile)
                                    } else if (rel != null && rel.isNewer && rel.watchApkDownloadUrl.isNotBlank()) {
                                        startWatchApkDownloadAndInstall(rel.watchApkDownloadUrl, rel.tagName)
                                    } else {
                                        runWatchOtaCheck(silentIfCurrent = false)
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (readyStagedFile != null || watchLatestRelease?.isNewer == true) {
                                            "⬇ Install"
                                        } else {
                                            "Wi-Fi OTA"
                                        },
                                        fontSize = 10.sp,
                                    )
                                },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    scope.launch {
                                        val sent = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject().put("action", "REQUEST_BLUETOOTH_OTA"),
                                        )
                                        if (sent) {
                                            watchOtaStatus = "Pixel streaming Watch OTA via BT..."
                                            showWristFeedback("Phone Relaying OTA...")
                                        } else {
                                            watchOtaStatus = "Connect Pixel Phone or use Wi-Fi OTA"
                                            showWristFeedback("Connect Phone First")
                                        }
                                    }
                                },
                                label = { Text("Phone BT", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val nextVal = !watchAutoCheck
                                    watchAutoCheck = nextVal
                                    watchAutoPrompt = nextVal
                                    WatchOtaUpdater.setAutoCheckEnabled(context, nextVal)
                                    WatchOtaUpdater.setAutoPromptInstallEnabled(context, nextVal)
                                    showWristFeedback(if (nextVal) "Auto-OTA: ON ✓" else "Auto-OTA: Manual")
                                },
                                label = {
                                    Text(
                                        text = if (watchAutoCheck) "Auto: ON ✓" else "Auto: OFF",
                                        fontSize = 10.sp,
                                    )
                                },
                                colors = ChipDefaults.secondaryChipColors(
                                    backgroundColor = if (watchAutoCheck) WatchCopper else WatchSurfaceHigh,
                                    contentColor = if (watchAutoCheck) Color.Black else WatchTextPrimary,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            if (!canInstall) {
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        WatchOtaUpdater.openUnknownSourcesSettings(context)
                                    },
                                    label = { Text("Allow APK", fontSize = 10.sp) },
                                    colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                    modifier = Modifier.weight(1f),
                                )
                            }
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
