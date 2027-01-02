package com.chadgeist.frontieractivities.wear

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WatchRidgeBlack = Color(0xFF000000)
private val WatchSurface = Color(0xFF1C1D20)
private val WatchSurfaceHigh = Color(0xFF282A2E)
private val WatchEmerald = Color(0xFFA8C7FA)
private val WatchCopper = Color(0xFF6DD58C)
private val WatchAmber = Color(0xFFD3E3FD)
private val WatchCoral = Color(0xFFF2B8B5)
private val WatchTextPrimary = Color(0xFFF1F3F4)
private val WatchTextMuted = Color(0xFFBDC1C6)

private val FrontierWearColors = Colors(
    primary = WatchEmerald,
    primaryVariant = Color(0xFF0B57D0),
    secondary = WatchCopper,
    secondaryVariant = WatchAmber,
    background = WatchRidgeBlack,
    surface = WatchSurface,
    error = WatchCoral,
    onPrimary = Color(0xFF062E6F),
    onSecondary = Color(0xFF0A3818),
    onBackground = WatchTextPrimary,
    onSurface = WatchTextPrimary,
    onSurfaceVariant = WatchTextMuted,
    onError = Color(0xFF601410),
)

private val WatchRedNightPrimary = Color(0xFFFF3B30)
private val WatchRedNightSurface = Color(0xFF140303)
private val WatchRedNightSurfaceHigh = Color(0xFF240606)
private val WatchRedNightMuted = Color(0xFFD94A42)

private val WatchRedNightColors = Colors(
    primary = WatchRedNightPrimary,
    primaryVariant = Color(0xFFB91C1C),
    secondary = WatchRedNightPrimary,
    secondaryVariant = Color(0xFFE03126),
    background = Color.Black,
    surface = WatchRedNightSurface,
    error = WatchRedNightPrimary,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = Color(0xFFFF6B61),
    onSurface = Color(0xFFFF6B61),
    onSurfaceVariant = WatchRedNightMuted,
    onError = Color.Black,
)

private val LocalWatchRedNight = compositionLocalOf { false }

class WearMainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TILE_QUICK_ACTION = "tile_quick_action"
    }

    private var tileQuickActionState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tileQuickActionState = intent?.getStringExtra(EXTRA_TILE_QUICK_ACTION)
        setContent {
            FrontierPixelWatch4App(
                pendingTileQuickAction = tileQuickActionState,
                onConsumeTileQuickAction = { tileQuickActionState = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val act = intent.getStringExtra(EXTRA_TILE_QUICK_ACTION)
        if (!act.isNullOrBlank()) {
            tileQuickActionState = act
        }
    }
}

@Composable
fun FrontierPixelWatch4App(
    pendingTileQuickAction: String? = null,
    onConsumeTileQuickAction: () -> Unit = {},
) {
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

    // v15.0.0 Epoch-Backed Simultaneous Multi-Clock Engine, T-5m Run-of-Show Haptics & Camporee AOD State
    val initialClockPrefs = remember { WatchStoreAndSync.loadMultiClockPrefs(context) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var faEndEpochMs by remember { mutableLongStateOf(initialClockPrefs.faEndEpochMs) }
    var faRunning by remember { mutableStateOf(initialClockPrefs.faEndEpochMs > System.currentTimeMillis()) }
    var faRemainingSec by remember(snapshot.firstAid.problemDurationSec) {
        val initRem = when {
            faEndEpochMs > System.currentTimeMillis() -> ((faEndEpochMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(1)
            initialClockPrefs.faPausedRemainingSec > 0 -> initialClockPrefs.faPausedRemainingSec
            else -> snapshot.firstAid.problemDurationSec
        }
        mutableIntStateOf(initRem)
    }

    var rotEndEpochMs by remember { mutableLongStateOf(initialClockPrefs.rotEndEpochMs) }
    var rotRunning by remember { mutableStateOf(initialClockPrefs.rotEndEpochMs > System.currentTimeMillis()) }
    var rotRemainingSec by remember(snapshot.rotation.blockMinutes) {
        val initRem = when {
            rotEndEpochMs > System.currentTimeMillis() -> ((rotEndEpochMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(1)
            initialClockPrefs.rotPausedRemainingSec > 0 -> initialClockPrefs.rotPausedRemainingSec
            else -> snapshot.rotation.blockMinutes * 60
        }
        mutableIntStateOf(initRem)
    }

    // Gate Headcount & Rotary Unit Gate Check-In Indices + 5-Organization Wrist Filter
    var activeOrgFilter by remember { mutableStateOf("CUB_SCOUTS") }
    var selectedActIndex by remember { mutableIntStateOf(0) }
    var selectedGateUnitIdx by remember { mutableIntStateOf(0) }

    // Wrist Klondike / Trail Stopwatch (concurrent with First Aid, Rotation & Weather Hold)
    var klStartEpochMs by remember { mutableLongStateOf(initialClockPrefs.klStartEpochMs) }
    var klAccumSec by remember { mutableIntStateOf(initialClockPrefs.klAccumulatedSec) }
    var klRunning by remember { mutableStateOf(initialClockPrefs.klStartEpochMs > 0L) }
    var klElapsedSec by remember {
        val initEl = if (initialClockPrefs.klStartEpochMs > 0L) {
            initialClockPrefs.klAccumulatedSec + ((System.currentTimeMillis() - initialClockPrefs.klStartEpochMs) / 1000L).toInt().coerceAtLeast(0)
        } else initialClockPrefs.klAccumulatedSec
        mutableIntStateOf(initEl)
    }
    var klPatrolIdx by remember { mutableIntStateOf(0) }

    var fiveMinRosHapticEnabled by remember { mutableStateOf(initialClockPrefs.fiveMinRosHapticEnabled) }
    var camporeeAodEnabled by remember { mutableStateOf(initialClockPrefs.camporeeAodEnabled) }
    var redNightVisionEnabled by remember { mutableStateOf(initialClockPrefs.redNightVisionEnabled) }
    var winterGloveEnabled by remember { mutableStateOf(initialClockPrefs.winterGloveEnabled) }
    var alertedRosBlockIds by remember { mutableStateOf(setOf<String>()) }
    var nwsRefreshing by remember { mutableStateOf(false) }

    fun persistClockPrefs() {
        WatchStoreAndSync.saveMultiClockPrefs(
            context,
            WatchMultiClockPrefs(
                faEndEpochMs = if (faRunning) faEndEpochMs else 0L,
                faPausedRemainingSec = if (!faRunning) faRemainingSec else 0,
                rotEndEpochMs = if (rotRunning) rotEndEpochMs else 0L,
                rotPausedRemainingSec = if (!rotRunning) rotRemainingSec else 0,
                klStartEpochMs = if (klRunning) klStartEpochMs else 0L,
                klAccumulatedSec = klAccumSec,
                fiveMinRosHapticEnabled = fiveMinRosHapticEnabled,
                camporeeAodEnabled = camporeeAodEnabled,
                redNightVisionEnabled = redNightVisionEnabled,
                winterGloveEnabled = winterGloveEnabled,
            ),
        )
    }

    fun toggleFirstAidClock() {
        val now = System.currentTimeMillis()
        if (faRunning) {
            faRemainingSec = ((faEndEpochMs - now) / 1000L).toInt().coerceAtLeast(0)
            faRunning = false
            faEndEpochMs = 0L
        } else {
            val base = if (faRemainingSec <= 0) snapshot.firstAid.problemDurationSec else faRemainingSec
            faRemainingSec = base
            faEndEpochMs = now + base * 1000L
            faRunning = true
        }
        persistClockPrefs()
    }

    fun resetFirstAidClock(durationSec: Int = snapshot.firstAid.problemDurationSec) {
        faRunning = false
        faEndEpochMs = 0L
        faRemainingSec = durationSec
        persistClockPrefs()
    }

    fun toggleRotationClock() {
        val now = System.currentTimeMillis()
        if (rotRunning) {
            rotRemainingSec = ((rotEndEpochMs - now) / 1000L).toInt().coerceAtLeast(0)
            rotRunning = false
            rotEndEpochMs = 0L
        } else {
            val base = if (rotRemainingSec <= 0) snapshot.rotation.blockMinutes * 60 else rotRemainingSec
            rotRemainingSec = base
            rotEndEpochMs = now + base * 1000L
            rotRunning = true
        }
        persistClockPrefs()
    }

    fun resetRotationClock(durationSec: Int = snapshot.rotation.blockMinutes * 60) {
        rotRunning = false
        rotEndEpochMs = 0L
        rotRemainingSec = durationSec
        persistClockPrefs()
    }

    fun toggleKlondikeClock() {
        val now = System.currentTimeMillis()
        if (klRunning) {
            klAccumSec += ((now - klStartEpochMs) / 1000L).toInt().coerceAtLeast(0)
            klElapsedSec = klAccumSec
            klRunning = false
            klStartEpochMs = 0L
        } else {
            klStartEpochMs = now
            klRunning = true
        }
        persistClockPrefs()
    }

    fun resetKlondikeClock() {
        klRunning = false
        klStartEpochMs = 0L
        klAccumSec = 0
        klElapsedSec = 0
        persistClockPrefs()
    }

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

    // v15.0.0 Wrist Voice-to-Lost-&-Found (#LF-XX) Speech Launcher (Zero Youth PII)
    val wristLostFoundSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            val parsed = WatchStoreAndSync.parseWristLostAndFoundSpeech(spoken)
            if (parsed != null) {
                val (desc, zone) = parsed
                val code = WatchStoreAndSync.nextWristLfCode(snapshot.lostAndFoundItems)
                val optimistic = WatchLostAndFoundStub(
                    id = "lf-watch-${System.currentTimeMillis()}",
                    itemCode = code,
                    description = desc,
                    foundAtZone = zone,
                    pickupLocation = "HQ Check-In Canopy",
                    isClaimed = false,
                )
                snapshot = WatchStoreAndSync.saveSnapshotObject(
                    context,
                    snapshot.copy(lostAndFoundItems = listOf(optimistic) + snapshot.lostAndFoundItems),
                )
                WatchHaptics.fiveMinuteNextBlockNudge(context)
                scope.launch {
                    val sent = WatchStoreAndSync.sendCommandToPhone(
                        context,
                        JSONObject()
                            .put("action", "POST_VOICE_LOST_AND_FOUND")
                            .put("transcript", spoken)
                            .put("pickupLocation", "HQ Check-In Canopy"),
                    )
                    wristToast = if (sent) "🎒 Posted #$code ($zone) ✓" else "🎒 Saved #$code on Watch"
                }
            }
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

    // Unified Simultaneous Multi-Clock Engine with Distinct Tactile Vibration Signatures (v15.0.0)
    LaunchedEffect(faRunning, rotRunning, klRunning, snapshot.weatherHoldEpochMs) {
        var faWarned2m = false
        var rotWarned2m = false
        var holdWasActive = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs) != null
        while (faRunning || rotRunning || klRunning || snapshot.weatherHoldEpochMs > 0L) {
            delay(1000L)
            val now = System.currentTimeMillis()
            nowEpochMs = now

            if (faRunning) {
                val rem = ((faEndEpochMs - now) / 1000L).toInt().coerceAtLeast(0)
                faRemainingSec = rem
                if (rem <= 120 && rem >= 118 && !faWarned2m) {
                    faWarned2m = true
                    WatchHaptics.firstAidClinicalWarning(context)
                    showWristFeedback("⚕️ 1st Aid 2:00 Warning!")
                } else if (rem <= 0) {
                    faRunning = false
                    faEndEpochMs = 0L
                    persistClockPrefs()
                    WatchHaptics.firstAidTimeUp(context)
                    showWristFeedback("⚕️ 1st Aid Time Up • 00:00!")
                }
            }

            if (rotRunning) {
                val rem = ((rotEndEpochMs - now) / 1000L).toInt().coerceAtLeast(0)
                rotRemainingSec = rem
                if (rem <= 120 && rem >= 118 && !rotWarned2m) {
                    rotWarned2m = true
                    WatchHaptics.twoMinuteWarning(context)
                    showWristFeedback("🔔 Rotation 2:00 Warning!")
                } else if (rem <= 0) {
                    rotRunning = false
                    rotEndEpochMs = 0L
                    persistClockPrefs()
                    WatchHaptics.rotationBellChime(context)
                    showWristFeedback("🔔 Rotate Stations!")
                }
            }

            if (klRunning) {
                klElapsedSec = klAccumSec + ((now - klStartEpochMs) / 1000L).toInt().coerceAtLeast(0)
            }

            if (snapshot.weatherHoldEpochMs > 0L) {
                val holdNow = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs, now)
                if (holdWasActive && holdNow == null) {
                    holdWasActive = false
                    WatchHaptics.weatherHoldAllClear(context)
                    showWristFeedback("🌤️ 30m Weather Hold Clear!")
                }
            }
        }
    }

    // Keep screen gently awake in Ultra-Low-Power OLED Camporee AOD Mode
    DisposableEffect(camporeeAodEnabled) {
        val win = (context as? Activity)?.window
        if (camporeeAodEnabled) {
            win?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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

    fun requestLiveNwsRefreshOnWrist() {
        if (nwsRefreshing) return
        nwsRefreshing = true
        WatchHaptics.tick(context)
        scope.launch {
            val sent = WatchStoreAndSync.sendCommandToPhone(
                context,
                JSONObject().put("action", "REQUEST_LIVE_NWS_WEATHER"),
            )
            if (sent) {
                showWristFeedback("☁️ Pulling NWS via Pixel...")
                nwsRefreshing = false
            } else {
                showWristFeedback("☁️ Fetching NWS Wi-Fi...")
                val direct = WatchStoreAndSync.fetchStandaloneNwsWeatherOnWatch(context, snapshot)
                nwsRefreshing = false
                if (direct != null) {
                    snapshot = direct
                    showWristFeedback("☁️ ${direct.venueWeather.tempF}°F Updated ✓")
                } else {
                    showWristFeedback("Connect Pixel or Wi-Fi")
                }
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

    // Run-of-Show "T-5 Minute Next Block" Countdown & Automatic Gentle Haptic Nudge (v15.0.0)
    var nextRosCountdown by remember(focusedAct?.id, focusedAct?.runOfShow) {
        mutableStateOf(focusedAct?.let { WatchStoreAndSync.evaluateNextRunOfShowBlock(it.runOfShow) })
    }
    var currentClockLabel by remember {
        mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)))
    }
    LaunchedEffect(focusedAct?.id, focusedAct?.runOfShow, fiveMinRosHapticEnabled, camporeeAodEnabled) {
        while (true) {
            currentClockLabel = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
            val evaluated = focusedAct?.let { WatchStoreAndSync.evaluateNextRunOfShowBlock(it.runOfShow) }
            nextRosCountdown = evaluated
            if (fiveMinRosHapticEnabled && evaluated != null && evaluated.isWithinFiveMinWindow) {
                val dedupId = "${focusedAct.id}::${evaluated.block.id}"
                if (dedupId !in alertedRosBlockIds) {
                    alertedRosBlockIds = alertedRosBlockIds + dedupId
                    WatchHaptics.fiveMinuteNextBlockNudge(context)
                    showWristFeedback("⏰ 5m: ${evaluated.block.title.take(18)}")
                }
            }
            delay(15_000L)
        }
    }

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
    val scopedGateUnits = remember(snapshot.gateUnits, activeOrgFilter, focusedAct?.id) {
        val all = snapshot.gateUnits
        when (activeOrgFilter) {
            "CUB_SCOUTS", "DAY_CAMP" -> all.filter { it.unitType.equals("PACK", ignoreCase = true) }.ifEmpty { all }
            "SCOUTS_BSA" -> all.filter { it.unitType.equals("TROOP", ignoreCase = true) }.ifEmpty { all }
            else -> all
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

    var showWristQrPass by remember { mutableStateOf(false) }
    if (showWristQrPass) {
        WatchScannableQrPassOverlay(
            snapshot = snapshot,
            onClose = { showWristQrPass = false },
        )
        return
    }

    // Deliverable 6: Ultra-Low-Power 14-Hour Saturday Camporee Always-On Display (AOD) HUD
    if (camporeeAodEnabled) {
        val batteryPct = remember(currentClockLabel) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 } ?: 100
        }
        // Subtle 1-minute OLED burn-in protection shift (-2dp..+2dp)
        val shiftStep = (LocalTime.now().minute % 3) - 1
        val wx = snapshot.venueWeather
        val wxAodLine = when {
            activeWeatherHold != null -> "⚡ HOLD ${activeWeatherHold.substringBefore(" ")}"
            wx.hasData -> {
                val feels = if (wx.feelsLikeKind == "WIND_CHILL" && wx.windChillF < wx.tempF) " WC ${wx.windChillF}°" else ""
                val alertTag = if (wx.activeAlert.isNotBlank()) " ⚠️" else ""
                "${wx.venueLabel.take(10)} ${wx.tempF}°F$feels$alertTag"
            }
            else -> "Period ${snapshot.rotation.activePeriodNumber}/${snapshot.rotation.totalPeriods}"
        }
        val activeClocksLine = buildList {
            add("P${snapshot.rotation.activePeriodNumber}/${snapshot.rotation.totalPeriods}")
            if (rotRunning) add("🔔%02d:%02d".format(rotRemainingSec / 60, rotRemainingSec % 60))
            if (faRunning) add("⚕️%02d:%02d".format(faRemainingSec / 60, faRemainingSec % 60))
            if (snapshot.derby.onTrackHeatNumber > 0) add("H#${snapshot.derby.onTrackHeatNumber}")
        }.joinToString(" • ")

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(horizontal = (12 + shiftStep).dp, vertical = (10 - shiftStep).dp),
        ) {
            val aodAccent = if (redNightVisionEnabled) WatchRedNightPrimary else WatchEmerald
            val aodWarm = if (redNightVisionEnabled) WatchRedNightPrimary else WatchAmber
            val aodBright = if (redNightVisionEnabled) Color(0xFFFF6B61) else Color(0xFFD7EFE5)
            val aodMuted = if (redNightVisionEnabled) WatchRedNightMuted else WatchTextMuted
            val aodChipBg = if (redNightVisionEnabled) WatchRedNightSurface else Color(0xFF0A1B16)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "$currentClockLabel • 🔋$batteryPct%${if (redNightVisionEnabled) " • 🔴" else ""}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = aodAccent.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = wxAodLine,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (activeWeatherHold != null || wx.recommendHold) WatchCoral else aodWarm.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = activeClocksLine,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = aodBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                val nextBlk = nextRosCountdown
                if (nextBlk != null && focusedAct != null) {
                    Text(
                        text = "${nextBlk.block.timeLabel} • ${nextBlk.block.title.take(18)}",
                        fontSize = 10.sp,
                        color = if (nextBlk.isWithinFiveMinWindow) aodWarm else aodMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                val updatedActs = acts.map { act ->
                                    if (act.id == focusedAct.id) {
                                        act.copy(
                                            runOfShow = act.runOfShow.map { r ->
                                                if (r.id == nextBlk.block.id) r.copy(done = true) else r
                                            }
                                        )
                                    } else act
                                }
                                snapshot = WatchStoreAndSync.saveSnapshotObject(
                                    context,
                                    snapshot.copy(activities = updatedActs),
                                )
                                scope.launch {
                                    WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject()
                                            .put("action", "TOGGLE_RUN_OF_SHOW_BLOCK")
                                            .put("activityId", focusedAct.id)
                                            .put("blockId", nextBlk.block.id)
                                            .put("done", true),
                                    )
                                }
                            },
                            label = { Text("✓ Block Done", fontSize = 9.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = aodChipBg),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, aodAccent.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                camporeeAodEnabled = false
                                persistClockPrefs()
                            },
                            label = { Text("Exit AOD", fontSize = 9.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = aodChipBg),
                            modifier = Modifier
                                .weight(0.85f)
                                .border(1.dp, aodWarm.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                        )
                    }
                } else {
                    if (focusedAct != null) {
                        Text(
                            text = "Gate: ${focusedAct.checkedInYouth}Y / ${focusedAct.checkedInAdults}A",
                            fontSize = 10.sp,
                            color = aodMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                    CompactChip(
                        onClick = {
                            WatchHaptics.tick(context)
                            camporeeAodEnabled = false
                            persistClockPrefs()
                        },
                        label = { Text("✕ Exit 14h Camporee AOD", fontSize = 10.sp) },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = aodChipBg),
                        modifier = Modifier.border(1.dp, aodAccent.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                    )
                }
            }
        }
        return
    }

    val activeChipBg = if (redNightVisionEnabled) WatchRedNightSurfaceHigh else WatchSurfaceHigh
    val activeAccent = if (redNightVisionEnabled) WatchRedNightPrimary else WatchEmerald
    val activeHeaderColor = if (redNightVisionEnabled) WatchRedNightPrimary else WatchAmber
    val baseWatchDensity = androidx.compose.ui.platform.LocalDensity.current
    val effectiveWatchDensity = if (winterGloveEnabled) {
        androidx.compose.ui.unit.Density(
            density = baseWatchDensity.density * 1.11f,
            fontScale = baseWatchDensity.fontScale * 1.07f,
        )
    } else {
        baseWatchDensity
    }

    CompositionLocalProvider(
        LocalWatchRedNight provides redNightVisionEnabled,
        androidx.compose.ui.platform.LocalDensity provides effectiveWatchDensity,
    ) {
    MaterialTheme(colors = if (redNightVisionEnabled) WatchRedNightColors else FrontierWearColors) {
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
                .background(if (redNightVisionEnabled) Color.Black else WatchRidgeBlack)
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
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "FRONTIER WATCH HQ • v${BuildConfig.VERSION_NAME}",
                        color = activeHeaderColor,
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
                        color = if (wristToast.isNotBlank()) activeAccent else if (redNightVisionEnabled) WatchRedNightMuted else WatchTextMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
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
                            label = { Text("↻ Sync", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = activeChipBg),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                showWristQrPass = true
                            },
                            label = { Text("📱 QR", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(
                                backgroundColor = activeChipBg,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.weight(0.9f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                camporeeAodEnabled = true
                                persistClockPrefs()
                            },
                            label = { Text("🔋 AOD", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(
                                backgroundColor = activeChipBg,
                                contentColor = activeAccent,
                            ),
                            modifier = Modifier.weight(0.95f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                redNightVisionEnabled = !redNightVisionEnabled
                                persistClockPrefs()
                                showWristFeedback(if (redNightVisionEnabled) "🔴 Red Night Vision ON" else "Night Vision OFF")
                            },
                            label = {
                                Text(
                                    if (redNightVisionEnabled) "🔴 ON" else "🔴 Night",
                                    fontSize = 9.5.sp,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(
                                backgroundColor = if (redNightVisionEnabled) Color(0xFF3A0808) else activeChipBg,
                                contentColor = if (redNightVisionEnabled) WatchRedNightPrimary else WatchCoral,
                            ),
                            modifier = Modifier.weight(0.85f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                winterGloveEnabled = !winterGloveEnabled
                                persistClockPrefs()
                                showWristFeedback(if (winterGloveEnabled) "🧤 Winter-Glove Touch ON" else "Glove Mode OFF")
                            },
                            label = {
                                Text(
                                    if (winterGloveEnabled) "🧤 ON" else "🧤 Glove",
                                    fontSize = 9.5.sp,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(
                                backgroundColor = activeChipBg,
                                contentColor = if (winterGloveEnabled) activeAccent else Color.White,
                            ),
                            modifier = Modifier.weight(0.85f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                val nextStatus = WatchStoreAndSync.nextParkingStatus(snapshot.parkingStatus)
                                snapshot = WatchStoreAndSync.saveSnapshotObject(
                                    context,
                                    snapshot.copy(parkingStatus = nextStatus),
                                )
                                scope.launch {
                                    WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject()
                                            .put("action", "CYCLE_PARKING_STATUS")
                                            .put("status", nextStatus),
                                    )
                                }
                                showWristFeedback("🚗 ${WatchStoreAndSync.formatParkingShortBadge(nextStatus)}")
                            },
                            label = {
                                Text(
                                    "🚗 Lot",
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = activeChipBg),
                            modifier = Modifier.weight(0.8f),
                        )
                    }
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
                                        selectedGateUnitIdx = 0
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

            // 0C. v19.0.0 Offline Trail Compass Wayfinder, Multi-Device HQ Room & 25-Pt Preflight Card
            item {
                val v19 = snapshot.v19Command
                LaunchedEffect(pendingTileQuickAction) {
                    val act = pendingTileQuickAction ?: return@LaunchedEffect
                    onConsumeTileQuickAction()
                    WatchHaptics.twoMinuteWarning(context)
                    when (act) {
                        "NEXT_PERIOD" -> {
                            val totalP = snapshot.rotation.totalPeriods.coerceAtLeast(1)
                            val nextP = (snapshot.rotation.activePeriodNumber % totalP) + 1
                            snapshot = WatchStoreAndSync.saveSnapshotObject(
                                context,
                                snapshot.copy(rotation = snapshot.rotation.copy(activePeriodNumber = nextP)),
                            )
                            resetRotationClock(snapshot.rotation.blockMinutes * 60)
                            toggleRotationClock()
                            WatchStoreAndSync.sendCommandToPhone(
                                context,
                                JSONObject().put("action", "ADVANCE_ROTATION_PERIOD").put("speakPa", true),
                            )
                            wristToast = "⏭ Period $nextP/$totalP Active"
                        }
                        "RING_BELL" -> {
                            WatchStoreAndSync.sendCommandToPhone(
                                context,
                                JSONObject().put("action", "SPEAK_PA").put("paKind", "ROTATION_BELL"),
                            )
                            wristToast = "🔔 Rotation Bell Sounded"
                        }
                    }
                }

                WatchDeckCard(
                    eyebrow = if (v19.hqRoomLive && v19.hqRoomCode.isNotBlank()) {
                        "📡 ${v19.hqRoomCode} (${v19.hqPeerCount}P) & WAYFINDER"
                    } else {
                        "🧭 TRAIL WAYFINDER & PREFLIGHT"
                    },
                    accent = WatchEmerald,
                ) {
                    if (v19.wayfinderTargetName.isNotBlank()) {
                        Text(
                            text = "🎯 ${v19.wayfinderTargetName}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchAmber,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${v19.wayfinderMagneticDeg}°M ${v19.wayfinderCardinal} • ${v19.wayfinderYards} yd",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = WatchEmerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = "Plot GeoJSON/GPX pins on Pixel for 11.5°W wrist compass bearings",
                            fontSize = 10.sp,
                            color = WatchTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Text(
                        text = buildString {
                            append("🛫 Preflight ${v19.dressRehearsalScorePct}% (${v19.dressRehearsalVerdict})")
                            if (v19.checkedInUnitCount > 0) {
                                append(" • ${v19.checkedInUnitCount}U/${v19.checkedInYouthTotal}Y")
                            }
                        },
                        fontSize = 9.5.sp,
                        color = WatchTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (v19.hqLatestPulse.isNotBlank()) {
                        Text(
                            text = "📡 ${v19.hqLatestPulse}",
                            fontSize = 9.5.sp,
                            color = WatchAmber,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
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
                                scope.launch {
                                    val sent = WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject().put("action", "CYCLE_WAYFINDER_TARGET"),
                                    )
                                    wristToast = if (sent) "🧭 Cycling Wayfinder Pin..." else "Connect Pixel to cycle pin"
                                }
                            },
                            label = { Text("↻ Pin", fontSize = 10.sp) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(1f),
                        )
                        CompactChip(
                            onClick = {
                                WatchHaptics.twoMinuteWarning(context)
                                scope.launch {
                                    val sent = WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject()
                                            .put("action", "BROADCAST_HQ_WRIST_PULSE")
                                            .put("pulseKind", "HEARTBEAT")
                                            .put("summary", "Chair Wrist Check: Period ${snapshot.rotation.activePeriodNumber} All Clear"),
                                    )
                                    wristToast = if (sent) "📡 HQ Pulse Sent ✓" else "Connect Pixel for HQ Room"
                                }
                            },
                            label = { Text("📡 HQ Pulse", fontSize = 10.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1.15f),
                        )
                    }
                }
            }

            // 0D. v19.4.0 Wrist Tactile Alert Signatures, PA Loudspeaker Soundboard & Pinewood Track Diagnostics
            item {
                val v19 = snapshot.v19Command
                var lastHandledTactileEpoch by remember { mutableStateOf(v19.tactileFiredEpochMs) }
                LaunchedEffect(v19.tactileFiredEpochMs) {
                    if (v19.tactileFiredEpochMs > 0L && v19.tactileFiredEpochMs != lastHandledTactileEpoch) {
                        lastHandledTactileEpoch = v19.tactileFiredEpochMs
                        val label = WatchHaptics.playSignatureByCode(context, v19.tactileSignatureCode)
                        wristToast = label
                    }
                }

                WatchDeckCard(
                    eyebrow = if (v19.laneBiasNeedsAttention) {
                        "⚠️ TRACK JOINT BIAS & PA DECK"
                    } else {
                        "⌚ WRIST TACTILE & PA SOUNDBOARD"
                    },
                    accent = if (v19.laneBiasNeedsAttention) WatchCoral else WatchAmber,
                ) {
                    Text(
                        text = v19.laneBiasBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (v19.laneBiasNeedsAttention) WatchCoral else WatchEmerald,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = v19.ballotSummary,
                        fontSize = 9.5.sp,
                        color = WatchTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(
                            "MEDICAL_CH3" to "🚑Ch3",
                            "WEATHER_HOLD" to "⚡Hold",
                            "SCORE_SUBMITTED" to "🏅Pts",
                            "TWO_MIN_WARNING" to "⏰2m",
                        ).forEach { (sigCode, btnLabel) ->
                            CompactChip(
                                onClick = {
                                    val label = WatchHaptics.playSignatureByCode(context, sigCode)
                                    wristToast = label
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "TRIGGER_WRIST_TACTILE_SIGNATURE")
                                                .put("signatureCode", sigCode),
                                        )
                                    }
                                },
                                label = { Text(btnLabel, fontSize = 8.5.sp, maxLines = 1) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(
                            "OPENING_FLAGS" to "🎺Flags",
                            "LUNCH_WAVE" to "🥪Lunch",
                            "SCALE_CLOSING_15M" to "⚖️5oz",
                            "LNT_PATCH_PICKUP" to "🌿LNT",
                        ).forEach { (paCode, paLabel) ->
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    scope.launch {
                                        val sent = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "SPEAK_PA")
                                                .put("paKind", paCode),
                                        )
                                        wristToast = if (sent) "🔊 PA: $paLabel" else "Connect Pixel for PA"
                                    }
                                },
                                label = { Text(paLabel, fontSize = 8.5.sp, maxLines = 1) },
                                colors = ChipDefaults.primaryChipColors(
                                    backgroundColor = WatchAmber,
                                    contentColor = Color.Black,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 0E. v20.0.0 Full-Weekend Autonomous Event-Director Cache & Offline Command Queue
            item {
                val v20 = snapshot.v20Autonomous
                var queuedCount by remember {
                    mutableIntStateOf(WatchStoreAndSync.getQueuedOfflineCommandCount(context))
                }
                LaunchedEffect(snapshot.updatedAtEpochMs, phoneConnectedCount) {
                    if (phoneConnectedCount > 0) {
                        val flushed = WatchStoreAndSync.flushQueuedOfflineCommands(context)
                        queuedCount = WatchStoreAndSync.getQueuedOfflineCommandCount(context)
                        if (flushed > 0) {
                            wristToast = "🔄 Flushed $flushed Offline Cmd(s) ✓"
                        }
                    } else {
                        queuedCount = WatchStoreAndSync.getQueuedOfflineCommandCount(context)
                    }
                }

                WatchDeckCard(
                    eyebrow = if (v20.autonomousLocked) {
                        "🔒 WEEKEND AUTONOMOUS DIRECTOR"
                    } else {
                        "🏕️ AUTONOMOUS CACHE & FEDERATION"
                    },
                    accent = if (v20.autonomousLocked) WatchEmerald else WatchAmber,
                ) {
                    Text(
                        text = "${v20.cachedRosBlockCount} RoS • ${v20.cachedUnitCount} Units • P${snapshot.rotation.activePeriodNumber}/${snapshot.rotation.totalPeriods} • ${v20.checkpointCount}/10 Ckpt",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (v20.autonomousLocked) WatchEmerald else Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "${v20.federationSummary} • ${v20.eapSummary}",
                        fontSize = 9.sp,
                        color = WatchTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (v20.portalSlug.isNotBlank() || queuedCount > 0) {
                        Text(
                            text = buildString {
                                if (v20.portalSlug.isNotBlank()) append("🌐 ?portal=${v20.portalSlug}")
                                if (v20.portalSlug.isNotBlank() && queuedCount > 0) append(" • ")
                                if (queuedCount > 0) append("📥 $queuedCount Queued Offline")
                            },
                            fontSize = 9.sp,
                            color = if (queuedCount > 0) WatchAmber else WatchEmerald,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                val nextLocked = !v20.autonomousLocked
                                val updatedLocal = snapshot.copy(
                                    v20Autonomous = v20.copy(autonomousLocked = nextLocked),
                                )
                                snapshot = WatchStoreAndSync.saveSnapshotObject(context, updatedLocal)
                                scope.launch {
                                    val (sent, qLeft) = WatchStoreAndSync.sendOrQueueCommandToPhone(
                                        context,
                                        JSONObject()
                                            .put("action", "TOGGLE_WATCH_WEEKEND_AUTONOMOUS")
                                            .put("locked", nextLocked),
                                    )
                                    queuedCount = qLeft
                                    wristToast = when {
                                        nextLocked && sent -> "🔒 Weekend Cache Locked ✓"
                                        nextLocked -> "🔒 Locked Offline (Queued)"
                                        sent -> "🔓 Weekend Cache Unlocked"
                                        else -> "🔓 Unlocked Offline (Queued)"
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = if (v20.autonomousLocked) "🔓 Unlock" else "🔒 Lock Wknd",
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                )
                            },
                            colors = ChipDefaults.primaryChipColors(
                                backgroundColor = if (v20.autonomousLocked) WatchEmerald else WatchAmber,
                                contentColor = Color.Black,
                            ),
                            modifier = Modifier.weight(1.1f),
                        )

                        CompactChip(
                            onClick = {
                                WatchHaptics.scoreSubmittedConfirm(context)
                                scope.launch {
                                    val (sent, qLeft) = WatchStoreAndSync.sendOrQueueCommandToPhone(
                                        context,
                                        JSONObject()
                                            .put("action", "SAVE_WRIST_CHECKPOINT")
                                            .put("label", "Watch 4 Field Checkpoint"),
                                    )
                                    queuedCount = qLeft
                                    wristToast = if (sent) "📌 SHA-256 Ckpt Saved ✓" else "📥 Ckpt Queued ($qLeft)"
                                }
                            },
                            label = { Text("📌 Ckpt", fontSize = 9.sp, maxLines = 1) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(0.95f),
                        )

                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                scope.launch {
                                    val flushed = WatchStoreAndSync.flushQueuedOfflineCommands(context)
                                    val sentSync = WatchStoreAndSync.sendCommandToPhone(
                                        context,
                                        JSONObject().put("action", "REQUEST_SYNC"),
                                    )
                                    queuedCount = WatchStoreAndSync.getQueuedOfflineCommandCount(context)
                                    wristToast = when {
                                        flushed > 0 -> "🔄 Flushed $flushed Cmd(s) ✓"
                                        sentSync -> "↻ Pixel Linked ✓"
                                        else -> "🏕️ Ridge Offline ($queuedCount Q)"
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = if (queuedCount > 0) "🔄Q($queuedCount)" else "🔄Queue",
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(0.95f),
                        )
                    }
                }
            }

            // 0F. v21.1.0 RATA Range Officer Relay Timer & Ceasefire Haptic Lock
            item {
                val rata = snapshot.v21Rata
                val isCeasefire = rata.lineStatus == "CEASEFIRE_HOLD"
                val rataRemSec = if (rata.relayEndEpochMs > nowEpochMs) {
                    ((rata.relayEndEpochMs - nowEpochMs) / 1000L).toInt().coerceAtLeast(0)
                } else 0

                WatchDeckCard(
                    eyebrow = if (isCeasefire) "CEASEFIRE HOLD ACTIVE" else "RATA RANGE • ${rata.disciplineLabel.uppercase()}",
                    accent = if (isCeasefire) WatchCoral else WatchEmerald,
                ) {
                    Text(
                        text = if (isCeasefire) {
                            "CEASEFIRE • GROUND ALL GEAR"
                        } else if (rataRemSec > 0) {
                            "Relay #${rata.activeRelayNumber} • %02d:%02d".format(rataRemSec / 60, rataRemSec % 60)
                        } else {
                            "Relay #${rata.activeRelayNumber} • ${rata.ratioBadge}"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCeasefire) WatchCoral else WatchTextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = rata.onLineUnitSummary,
                        fontSize = 9.5.sp,
                        color = WatchTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactChip(
                            onClick = {
                                val nextHold = !isCeasefire
                                if (nextHold) {
                                    WatchHaptics.playSignatureByCode(context, "WEATHER_HOLD")
                                } else {
                                    WatchHaptics.tick(context)
                                }
                                val updatedLocal = snapshot.copy(
                                    v21Rata = rata.copy(
                                        lineStatus = if (nextHold) "CEASEFIRE_HOLD" else "COLD_SAFE",
                                        relayEndEpochMs = 0L,
                                    )
                                )
                                snapshot = WatchStoreAndSync.saveSnapshotObject(context, updatedLocal)
                                scope.launch {
                                    val (sent, _) = WatchStoreAndSync.sendOrQueueCommandToPhone(
                                        context,
                                        JSONObject()
                                            .put("action", "TRIGGER_RATA_CEASEFIRE_HOLD")
                                            .put("hold", nextHold),
                                    )
                                    wristToast = when {
                                        nextHold && sent -> "CEASEFIRE HOLD synced"
                                        nextHold -> "CEASEFIRE HOLD (offline)"
                                        else -> "Cold Line Safe"
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = if (isCeasefire) "Clear" else "Ceasefire",
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                )
                            },
                            colors = ChipDefaults.primaryChipColors(
                                backgroundColor = if (isCeasefire) WatchEmerald else WatchCoral,
                                contentColor = Color.Black,
                            ),
                            modifier = Modifier.weight(1.1f),
                        )

                        CompactChip(
                            onClick = {
                                WatchHaptics.twoMinuteWarning(context)
                                val nextRunning = rataRemSec <= 0
                                val nextEnd = if (nextRunning) System.currentTimeMillis() + rata.relayDurationMinutes * 60_000L else 0L
                                val updatedLocal = snapshot.copy(
                                    v21Rata = rata.copy(
                                        lineStatus = if (nextRunning) "HOT_FIRING" else "COLD_SAFE",
                                        relayEndEpochMs = nextEnd,
                                    )
                                )
                                snapshot = WatchStoreAndSync.saveSnapshotObject(context, updatedLocal)
                                scope.launch {
                                    WatchStoreAndSync.sendOrQueueCommandToPhone(
                                        context,
                                        JSONObject().put("action", "TOGGLE_RATA_RELAY_TIMER"),
                                    )
                                    wristToast = if (nextRunning) "Relay #${rata.activeRelayNumber} Started" else "Relay Stopped"
                                }
                            },
                            label = {
                                Text(
                                    text = if (rataRemSec > 0) "Stop" else "${rata.relayDurationMinutes}m",
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                )
                            },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(0.85f),
                        )

                        CompactChip(
                            onClick = {
                                WatchHaptics.tick(context)
                                val nextNum = rata.activeRelayNumber + 1
                                val updatedLocal = snapshot.copy(
                                    v21Rata = rata.copy(
                                        activeRelayNumber = nextNum,
                                        lineStatus = "COLD_SAFE",
                                        relayEndEpochMs = 0L,
                                    )
                                )
                                snapshot = WatchStoreAndSync.saveSnapshotObject(context, updatedLocal)
                                scope.launch {
                                    WatchStoreAndSync.sendOrQueueCommandToPhone(
                                        context,
                                        JSONObject().put("action", "ADVANCE_RATA_RELAY"),
                                    )
                                    wristToast = "Relay #$nextNum Staged"
                                }
                            },
                            label = { Text("Next", fontSize = 9.sp, maxLines = 1) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            modifier = Modifier.weight(0.85f),
                        )
                    }
                }
            }

            // 1. Live NWS Venue Weather, Wind-Chill & 30-Minute GTSS Weather Hold Card
            if (activeWeatherHold != null || snapshot.venueWeather.recommendHold || activeOrgFilter in setOf("FRONTIER_DISTRICT", "DAY_CAMP", "CUB_SCOUTS", "SCOUTS_BSA", "ALL")) {
                item {
                    val wx = snapshot.venueWeather
                    WatchDeckCard(
                        eyebrow = if (activeWeatherHold != null) "⚡ GTSS SEVERE WEATHER HOLD" else "☁️ LIVE NWS VENUE WEATHER & HOLD",
                        accent = if (activeWeatherHold != null || wx.recommendHold || wx.activeAlert.isNotBlank()) WatchCoral else WatchEmerald,
                    ) {
                        if (wx.hasData) {
                            val feelsTxt = when {
                                wx.feelsLikeKind == "WIND_CHILL" && wx.windChillF < wx.tempF -> " • WC ${wx.windChillF}°F"
                                wx.feelsLikeKind == "HEAT_INDEX" && wx.heatIndexF > wx.tempF -> " • HI ${wx.heatIndexF}°F"
                                else -> ""
                            }
                            Text(
                                text = "${wx.venueLabel.take(14)}: ${wx.tempF}°F$feelsTxt",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (wx.recommendHold || wx.activeAlert.isNotBlank()) WatchCoral else WatchAmber,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = if (wx.activeAlert.isNotBlank()) {
                                    "⚠️ ${wx.activeAlert}"
                                } else {
                                    "${wx.shortForecast.ifBlank { "Clear" }} • Wind ${wx.windLabel.ifBlank { "${wx.windSpeedMph} mph" }}"
                                },
                                fontSize = 10.sp,
                                color = if (wx.activeAlert.isNotBlank()) WatchCoral else WatchTextMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            text = activeWeatherHold ?: if (wx.recommendHold) "⚡ Lightning/Storm — Start 30m Hold!" else "Trail Status: GREEN ✓",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeWeatherHold != null || wx.recommendHold) WatchCoral else WatchEmerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                        WatchHaptics.weatherHoldAllClear(context)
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
                                        text = if (activeWeatherHold == null) "⚡ 30m" else "Clear",
                                        fontSize = 10.sp,
                                    )
                                },
                                colors = ChipDefaults.primaryChipColors(
                                    backgroundColor = if (activeWeatherHold == null) WatchCopper else WatchCoral,
                                    contentColor = Color.Black,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = { requestLiveNwsRefreshOnWrist() },
                                label = { Text(if (nwsRefreshing) "☁️..." else "☁️ NWS", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(0.9f),
                            )
                            CompactChip(
                                onClick = {
                                    triggerRemoteOrWristPa(
                                        paKind = "WEATHER_HOLD",
                                        fallbackSpeech = "Attention Frontier District Scouts and leaders. A 30-minute severe weather hold is active. Move calmly to the rain shelter.",
                                    )
                                },
                                label = { Text("🔊", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            )
                        }
                    }
                }
            }

            // 1B. Simultaneous Multi-Clock Wrist Engine (Concurrent First Aid + Rotation Bell + 30m Hold + Sled)
            if (activeOrgFilter in setOf("FRONTIER_DISTRICT", "SCOUTS_BSA", "CUB_SCOUTS", "DAY_CAMP", "ALL")) {
                item {
                    val runningCount = listOf(faRunning, rotRunning, klRunning, activeWeatherHold != null).count { it }
                    WatchDeckCard(
                        eyebrow = "⏱️ MULTI-CLOCK ENGINE ($runningCount ACTIVE)",
                        accent = if (runningCount > 0) WatchEmerald else WatchAmber,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    toggleFirstAidClock()
                                },
                                label = {
                                    Text(
                                        text = "⚕️%02d:%02d".format(faRemainingSec / 60, faRemainingSec % 60),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                },
                                colors = if (faRunning) {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black)
                                } else {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    toggleRotationClock()
                                },
                                label = {
                                    Text(
                                        text = "🔔%02d:%02d".format(rotRemainingSec / 60, rotRemainingSec % 60),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                },
                                colors = if (rotRunning) {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black)
                                } else {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    toggleKlondikeClock()
                                },
                                label = {
                                    Text(
                                        text = "🛷%02d:%02d".format(klElapsedSec / 60, klElapsedSec % 60),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                },
                                colors = if (klRunning) {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchAmber, contentColor = Color.Black)
                                } else {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.rotationBellChime(context)
                                    showWristFeedback("📳 Bell / 1st Aid / 5m Haptics Ready")
                                },
                                label = { Text("📳 Haptics", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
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

            // 2C. Wrist Voice-to-Lost-&-Found Instant Poster (#LF-XX -> Phone & Live ?eventBoard)
            if (activeOrgFilter in setOf("FRONTIER_DISTRICT", "CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "ALL")) {
                item {
                    val openLf = snapshot.lostAndFoundItems.filter { !it.isClaimed }
                    WatchDeckCard(
                        eyebrow = "🎒 VOICE → LOST & FOUND (${openLf.size} OPEN)",
                        accent = WatchAmber,
                    ) {
                        Text(
                            text = "Say e.g. \"Green water bottle at Station 2\" (Zero PII)",
                            fontSize = 9.sp,
                            color = WatchTextMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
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
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak Lost & Found item + station...")
                                }
                                runCatching {
                                    wristLostFoundSpeechLauncher.launch(speechIntent)
                                }.onFailure {
                                    showWristFeedback("Voice input unavailable")
                                }
                            },
                            label = { Text("🎙️ Post Found Item (#LF)", fontSize = 10.sp) },
                            colors = ChipDefaults.primaryChipColors(backgroundColor = WatchAmber, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        openLf.take(4).forEach { lf ->
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedLf = snapshot.lostAndFoundItems.map {
                                        if (it.id == lf.id) it.copy(isClaimed = true) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(lostAndFoundItems = updatedLf),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "TOGGLE_LOST_AND_FOUND_CLAIMED")
                                                .put("itemId", lf.itemCode),
                                        )
                                        showWristFeedback(if (ok) "✓ #${lf.itemCode} Claimed" else "Marked Claimed on Watch")
                                    }
                                },
                                label = {
                                    Text(
                                        text = "#${lf.itemCode} ${lf.description} (${lf.foundAtZone})",
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 3. First Aid Meet Wrist Stopwatch + Clinical Haptics (Scouts BSA)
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
                                    toggleFirstAidClock()
                                },
                                label = { Text(if (faRunning) "Pause" else "Start", fontSize = 11.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    resetFirstAidClock(snapshot.firstAid.problemDurationSec)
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
                                        resetFirstAidClock(dur)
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
                                    toggleRotationClock()
                                },
                                label = { Text(if (rotRunning) "Pause" else "Start", fontSize = 11.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.rotationBellChime(context)
                                    resetRotationClock(rot.blockMinutes * 60)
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

            // 5A-2. Regatta & Space Derby Double-Elimination Bracket Quick-Tap (Cub Scouts)
            if (activeOrgFilter in setOf("CUB_SCOUTS", "ALL")) {
                item {
                    val sb = snapshot.springBracket
                    WatchDeckCard(
                        eyebrow = "⛵ BRACKET • ${if (sb.hasActiveMatch) "HEAT #${sb.matchNumber} (R${sb.roundNumber})" else "REGATTA / SPACE"}",
                        accent = WatchEmerald,
                    ) {
                        Text(
                            text = sb.leaderSummary,
                            fontSize = 10.sp,
                            color = WatchAmber,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (sb.hasActiveMatch) {
                            Text(
                                text = "L1 ${sb.lane1Craft} vs L2 ${sb.lane2Craft}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchTextPrimary,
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
                                        scope.launch {
                                            val ok = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject()
                                                    .put("action", "RECORD_SPRING_BRACKET_WINNER")
                                                    .put("matchNumber", sb.matchNumber)
                                                    .put("winnerCraft", sb.lane1Craft),
                                            )
                                            showWristFeedback(if (ok) "L1 ${sb.lane1Craft} Wins ✓" else "Connect Pixel")
                                        }
                                    },
                                    label = { Text("L1 ${sb.lane1Craft}", fontSize = 9.5.sp) },
                                    colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                    modifier = Modifier.weight(1f),
                                )
                                CompactChip(
                                    onClick = {
                                        WatchHaptics.tick(context)
                                        scope.launch {
                                            val ok = WatchStoreAndSync.sendCommandToPhone(
                                                context,
                                                JSONObject()
                                                    .put("action", "RECORD_SPRING_BRACKET_WINNER")
                                                    .put("matchNumber", sb.matchNumber)
                                                    .put("winnerCraft", sb.lane2Craft),
                                            )
                                            showWristFeedback(if (ok) "L2 ${sb.lane2Craft} Wins ✓" else "Connect Pixel")
                                        }
                                    },
                                    label = { Text("L2 ${sb.lane2Craft}", fontSize = 9.5.sp) },
                                    colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 5A-3. Evening Camporee Campfire Emcee Cue Deck (Scouts BSA)
            if (activeOrgFilter in setOf("SCOUTS_BSA", "ALL")) {
                item {
                    val cf = snapshot.campfireCue
                    WatchDeckCard(
                        eyebrow = "🔥 CAMPFIRE EMCEE (${cf.doneCount}/${cf.totalItems})",
                        accent = WatchCopper,
                    ) {
                        if (cf.currentId.isNotBlank()) {
                            Text(
                                text = "${if (cf.currentUnit.isNotBlank()) "${cf.currentUnit}: " else ""}${cf.currentTitle}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchTextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (cf.nextTitle.isNotBlank()) {
                                Text(
                                    text = "On Deck: ${cf.nextTitle}",
                                    fontSize = 9.5.sp,
                                    color = WatchTextMuted,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedCue = cf.copy(
                                        doneCount = (cf.doneCount + 1).coerceAtMost(cf.totalItems),
                                        currentId = "",
                                        currentTitle = cf.nextTitle,
                                        nextTitle = "",
                                    )
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(campfireCue = updatedCue),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "MARK_CAMPFIRE_ITEM_DONE")
                                                .put("itemId", cf.currentId),
                                        )
                                        showWristFeedback(if (ok) "🔥 Next Campfire Act ✓" else "Marked Done Locally")
                                    }
                                },
                                label = { Text("✓ Done → Next Act", fontSize = 10.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchCopper, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Text(
                                text = if (cf.totalItems > 0) "All ${cf.totalItems} campfire acts complete ✓" else "Build Campfire Run-Order in Scouts BSA",
                                fontSize = 10.sp,
                                color = WatchTextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 5A-4. 5-Day Day Camp Hydration Bell & Den Headcount Parity Deck (Day Camp)
            if (activeOrgFilter in setOf("DAY_CAMP", "ALL")) {
                item {
                    val dcw = snapshot.dayCampDirector
                    WatchDeckCard(
                        eyebrow = "☀️ CAMP (${dcw.activeDayLabel.uppercase(Locale.US)}) • HI ${dcw.heatIndexF}°F",
                        accent = if (dcw.heatIndexF >= 90) WatchAmber else WatchEmerald,
                    ) {
                        Text(
                            text = dcw.hydrationTierBadge,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchTextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${dcw.paritySummaryBadge} • NCAP ${dcw.ncapReadyPct}%",
                            fontSize = 9.5.sp,
                            color = if (dcw.allDensAccountedFor) WatchEmerald else WatchTextMuted,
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
                                    WatchHaptics.rotationBellChime(context)
                                    val nextDc = dcw.copy(bellsLoggedToday = dcw.bellsLoggedToday + 1)
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(dayCampDirector = nextDc),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "RING_HYDRATION_BELL")
                                                .put("speakPa", true),
                                        )
                                        showWristFeedback(if (ok) "💧 Hydration Bell + PA ✓" else "💧 Hydration Chime!")
                                    }
                                },
                                label = { Text("💧 Bell (${dcw.bellsLoggedToday})", fontSize = 9.5.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1.25f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject().put("action", "CYCLE_DAY_CAMP_DAY"),
                                        )
                                        showWristFeedback(if (ok) "☀️ Next Camp Day ✓" else "Connect Pixel")
                                    }
                                },
                                label = { Text("${dcw.activeDayLabel} ↻", fontSize = 9.5.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(0.85f),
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
                                    toggleKlondikeClock()
                                },
                                label = { Text(if (klRunning) "Stop" else "🛷 Go", fontSize = 10.sp) },
                                colors = ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val recorded = klElapsedSec.coerceAtLeast(1)
                                    resetKlondikeClock()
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
                                    resetKlondikeClock()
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
                            text = "Add events or sync Google Calendar on your Pixel phone, then tap ↻ Sync.",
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

            // 6A. Wrist Unit Gate Check-In & Shelter Accountability Roll-Call (Pack/Troop Rotary Selector)
            if (activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "FRONTIER_DISTRICT", "ALL") && scopedGateUnits.isNotEmpty()) {
                item {
                    val arrivedCnt = scopedGateUnits.count { it.participationStage == "CHECKED_IN" }
                    val safeGuIdx = selectedGateUnitIdx.mod(scopedGateUnits.size)
                    val gu = scopedGateUnits[safeGuIdx]
                    val isArrived = gu.participationStage == "CHECKED_IN"
                    val targetActId = focusedAct?.id ?: gu.activityId

                    WatchDeckCard(
                        eyebrow = "⛺ UNIT GATE CHECK-IN ($arrivedCnt/${scopedGateUnits.size})",
                        accent = if (isArrived) WatchEmerald else WatchAmber,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    selectedGateUnitIdx = (safeGuIdx - 1 + scopedGateUnits.size) % scopedGateUnits.size
                                },
                                label = { Text("◀", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            )
                            Text(
                                text = "${gu.unitLabel}\n${if (isArrived) "On-Site ✓ (${gu.youthCount}Y/${gu.adultCount}A)" else "Registered / Invited"}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isArrived) WatchEmerald else WatchTextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    selectedGateUnitIdx = (safeGuIdx + 1) % scopedGateUnits.size
                                },
                                label = { Text("▶", fontSize = 10.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.twoMinuteWarning(context)
                                    val nextArrived = !isArrived
                                    val nextStage = if (nextArrived) "CHECKED_IN" else "REGISTERED"
                                    val updatedUnits = snapshot.gateUnits.map {
                                        if (it.unitId == gu.unitId) it.copy(participationStage = nextStage) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(gateUnits = updatedUnits),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "UNIT_GATE_CHECKIN")
                                                .put("activityId", targetActId)
                                                .put("unitId", gu.unitId)
                                                .put("unitLabel", gu.unitLabel)
                                                .put("arrived", nextArrived),
                                        )
                                        showWristFeedback(
                                            if (ok) "${gu.unitLabel} ${if (nextArrived) "Arrived ✓" else "Reset"}"
                                            else "Saved on Watch"
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (isArrived) "✓ On-Site" else "Mark Arrived",
                                        fontSize = 10.sp,
                                    )
                                },
                                colors = if (isArrived) {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black)
                                } else {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchAmber, contentColor = Color.Black)
                                },
                                modifier = Modifier.weight(1.2f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val nextSafe = !gu.shelterAccountedFor
                                    val updatedUnits = snapshot.gateUnits.map {
                                        if (it.unitId == gu.unitId) it.copy(shelterAccountedFor = nextSafe) else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(gateUnits = updatedUnits),
                                    )
                                    scope.launch {
                                        val ok = WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "TOGGLE_SHELTER_UNIT")
                                                .put("activityId", targetActId)
                                                .put("unitLabel", gu.unitLabel)
                                                .put("accountedFor", nextSafe),
                                        )
                                        showWristFeedback(
                                            if (ok) "${gu.unitLabel} Shelter ${if (nextSafe) "Safe ✓" else "Pending"}"
                                            else "Saved on Watch"
                                        )
                                    }
                                },
                                label = { Text(if (gu.shelterAccountedFor) "⛈️ Safe ✓" else "⛈️ Safe", fontSize = 10.sp) },
                                colors = if (gu.shelterAccountedFor) {
                                    ChipDefaults.primaryChipColors(backgroundColor = WatchEmerald, contentColor = Color.Black)
                                } else {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.weight(0.95f),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedUnits = snapshot.gateUnits.map {
                                        if (it.unitId == gu.unitId) {
                                            it.copy(participationStage = "CHECKED_IN", youthCount = it.youthCount + 1)
                                        } else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(gateUnits = updatedUnits),
                                    )
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "UNIT_GATE_CHECKIN")
                                                .put("activityId", targetActId)
                                                .put("unitId", gu.unitId)
                                                .put("unitLabel", gu.unitLabel)
                                                .put("arrived", true)
                                                .put("youthDelta", 1),
                                        )
                                    }
                                },
                                label = { Text("+1 Youth", fontSize = 9.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    val updatedUnits = snapshot.gateUnits.map {
                                        if (it.unitId == gu.unitId) {
                                            it.copy(participationStage = "CHECKED_IN", adultCount = it.adultCount + 1)
                                        } else it
                                    }
                                    snapshot = WatchStoreAndSync.saveSnapshotObject(
                                        context,
                                        snapshot.copy(gateUnits = updatedUnits),
                                    )
                                    scope.launch {
                                        WatchStoreAndSync.sendCommandToPhone(
                                            context,
                                            JSONObject()
                                                .put("action", "UNIT_GATE_CHECKIN")
                                                .put("activityId", targetActId)
                                                .put("unitId", gu.unitId)
                                                .put("unitLabel", gu.unitLabel)
                                                .put("arrived", true)
                                                .put("adultDelta", 1),
                                        )
                                    }
                                },
                                label = { Text("+1 Adult", fontSize = 9.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 6B. Wrist Run-of-Show Timeline Checkoff + "T-5 Minute Next Block" Haptic Tap
            if (activeOrgFilter in setOf("CUB_SCOUTS", "SCOUTS_BSA", "DAY_CAMP", "ALL") && focusedAct != null) {
                item {
                    val ros = focusedAct.runOfShow
                    val doneCount = ros.count { it.done }
                    WatchDeckCard(
                        eyebrow = "📋 WRIST RUN-OF-SHOW (${doneCount}/${ros.size})",
                        accent = if (nextRosCountdown?.isWithinFiveMinWindow == true) WatchAmber else WatchEmerald,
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

                        val nextUp = nextRosCountdown
                        if (nextUp != null) {
                            val minsTxt = when {
                                nextUp.minutesUntil < 0 -> "NOW (${-nextUp.minutesUntil}m in)"
                                nextUp.minutesUntil == 0 -> "STARTING NOW"
                                else -> "in ${nextUp.minutesUntil}m"
                            }
                            Text(
                                text = "⏰ Next $minsTxt: ${nextUp.block.timeLabel} ${nextUp.block.title}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (nextUp.isWithinFiveMinWindow) WatchAmber else WatchEmerald,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactChip(
                                onClick = {
                                    WatchHaptics.tick(context)
                                    fiveMinRosHapticEnabled = !fiveMinRosHapticEnabled
                                    persistClockPrefs()
                                    showWristFeedback(if (fiveMinRosHapticEnabled) "🔔 5m Haptic: ON ✓" else "5m Haptic: Muted")
                                },
                                label = { Text(if (fiveMinRosHapticEnabled) "🔔 5m Tap: ON" else "🔕 5m: OFF", fontSize = 9.sp) },
                                colors = if (fiveMinRosHapticEnabled) {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh, contentColor = WatchEmerald)
                                } else {
                                    ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh)
                                },
                                modifier = Modifier.weight(1.2f),
                            )
                            CompactChip(
                                onClick = {
                                    WatchHaptics.fiveMinuteNextBlockNudge(context)
                                    showWristFeedback("⏰ 5m Pre-Block Haptic Tap")
                                },
                                label = { Text("📳 Test", fontSize = 9.sp) },
                                colors = ChipDefaults.secondaryChipColors(backgroundColor = WatchSurfaceHigh),
                                modifier = Modifier.weight(0.8f),
                            )
                        }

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
    }
}

@Composable
private fun WatchDeckCard(
    eyebrow: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val redNight = LocalWatchRedNight.current
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(if (redNight) WatchRedNightSurface else WatchSurface, RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = eyebrow,
            color = if (redNight) WatchRedNightPrimary else accent,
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
