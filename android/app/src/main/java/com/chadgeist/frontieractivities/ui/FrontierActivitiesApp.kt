package com.chadgeist.frontieractivities.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chadgeist.frontieractivities.BuildConfig
import com.chadgeist.frontieractivities.data.SnapshotSlot
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.network.ReleaseUpdateInfo
import com.chadgeist.frontieractivities.ui.components.*
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.AutopilotUpdateScheduler
import com.chadgeist.frontieractivities.util.FieldIntents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrontierActivitiesScreen(
    state: ActivitiesHubState,
    themeMode: String,
    dynamicColor: Boolean,
    winterGloveMode: Boolean = false,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onSelectThemeMode: (String) -> Unit = {},
    onToggleWinterGloveMode: () -> Unit = {},
    onToggleDynamicColor: () -> Unit,
    shortcutAction: String?,
    onConsumeShortcutAction: () -> Unit,
    incomingNfcPayload: String? = null,
    onConsumeNfcPayload: () -> Unit = {},
    cloudSyncRevision: Int = 0,
    onApplyCloudSyncedState: (ActivitiesHubState) -> Unit = {},
    onUpdateState: (ActivitiesHubState) -> Unit,
    onExportBackup: () -> Unit,
    onExportSanitizedTemplate: () -> Unit,
    onImportBackup: () -> Unit,
    onResetBaseline: () -> Unit,
    snapshots: List<SnapshotSlot>,
    onSaveSnapshot: (String) -> Unit,
    onRestoreSnapshot: (SnapshotSlot) -> Unit,
    externalToast: String?,
    onClearExternalToast: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(OrganizationSectionId.CUB_SCOUTS) }
    var focusedActivityId by remember { mutableStateOf<String?>(null) }
    var openAddMemberOnLaunch by remember { mutableStateOf(false) }
    var requestedSubSection by remember { mutableStateOf<String?>(null) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOtaQuickDialog by remember { mutableStateOf(false) }
    var showFieldToolsMenu by remember { mutableStateOf(false) }
    var showTopGoogleCalendarDialog by remember { mutableStateOf(false) }
    var showTopClearEventsDialog by remember { mutableStateOf(false) }
    var localToast by remember { mutableStateOf<String?>(null) }

    // OTA Auto-Update State (shared across launch/resume observer, top banner, Field Tools & Settings)
    var autoCheckUpdates by remember { mutableStateOf(AppUpdater.isAutoCheckEnabled(context)) }
    var autoDownloadInstall by remember { mutableStateOf(AppUpdater.isAutoDownloadEnabled(context)) }
    var githubRepo by remember { mutableStateOf(AppUpdater.getSavedRepo(context)) }
    var latestRelease by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var otaChecking by remember { mutableStateOf(false) }
    var otaDownloading by remember { mutableStateOf(false) }
    var otaDownloadProgress by remember { mutableIntStateOf(0) }
    var otaStatusMessage by remember { mutableStateOf("") }
    var lastAutoCheckEpochMs by remember { mutableLongStateOf(0L) }
    var lastCloudResumeEpochMs by remember { mutableLongStateOf(0L) }
    var lastGcalResumeEpochMs by remember { mutableLongStateOf(0L) }
    var autoPromptedTag by remember { mutableStateOf<String?>(null) }

    val latestState by rememberUpdatedState(state)
    val latestAutoCheck by rememberUpdatedState(autoCheckUpdates)
    val latestGithubRepo by rememberUpdatedState(githubRepo)
    val latestOnUpdateState by rememberUpdatedState(onUpdateState)
    val latestOnApplyCloudSyncedState by rememberUpdatedState(onApplyCloudSyncedState)

    fun triggerApkDownloadAndInstall(downloadUrl: String, tagName: String) {
        if (otaDownloading || downloadUrl.isBlank()) return
        // Fast path: if Wi-Fi Autopilot already cached this exact release APK, prompt install immediately
        AppUpdater.getCachedApkForTag(context, tagName)?.let { cachedFile ->
            otaStatusMessage = "Pre-staged $tagName ready — opening Android Package Installer..."
            AppUpdater.setPendingBackgroundTag(context, null)
            AppUpdater.promptInstallApk(context, cachedFile)
            return
        }

        otaDownloading = true
        otaDownloadProgress = 0
        otaStatusMessage = "Downloading $tagName APK..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                AppUpdater.downloadApkToCache(
                    context = context,
                    downloadUrl = downloadUrl,
                    tagName = tagName,
                ) { pct ->
                    scope.launch(Dispatchers.Main) {
                        otaDownloadProgress = pct
                    }
                }
            }
            otaDownloading = false
            result.onSuccess { apkFile ->
                otaStatusMessage = "Ready to install $tagName — opening Android Package Installer..."
                AppUpdater.setPendingBackgroundTag(context, null)
                AppUpdater.promptInstallApk(context, apkFile)
            }.onFailure { err ->
                otaStatusMessage = "Download error: ${err.message}"
                localToast = "OTA download failed: ${err.message}"
            }
        }
    }

    fun runOtaCheck(repoOverride: String = githubRepo, silentIfUpToDate: Boolean = true) {
        if (otaChecking || otaDownloading) return
        otaChecking = true
        if (!silentIfUpToDate) {
            otaStatusMessage = "Checking GitHub Releases ($repoOverride)..."
        }
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                AppUpdater.checkLatestRelease(repoOverride, BuildConfig.VERSION_NAME)
            }
            otaChecking = false
            lastAutoCheckEpochMs = System.currentTimeMillis()
            res.onSuccess { info ->
                latestRelease = info
                if (info.isNewer) {
                    otaStatusMessage = "New release ${info.tagName} available! (Installed: v${BuildConfig.VERSION_NAME})"
                    if (autoDownloadInstall && info.apkDownloadUrl.isNotBlank() && autoPromptedTag != info.tagName) {
                        autoPromptedTag = info.tagName
                        triggerApkDownloadAndInstall(info.apkDownloadUrl, info.tagName)
                    }
                } else {
                    AppUpdater.setPendingBackgroundTag(context, null)
                    otaStatusMessage = "Up to date on v${BuildConfig.VERSION_NAME} (latest GitHub tag: ${info.tagName})."
                    if (!silentIfUpToDate) {
                        localToast = "Frontier Activities Hub v${BuildConfig.VERSION_NAME} is up to date!"
                    }
                }
            }.onFailure { err ->
                if (!silentIfUpToDate) {
                    otaStatusMessage = err.message ?: "Offline or unable to reach GitHub Releases."
                    localToast = otaStatusMessage
                }
            }
        }
    }

    // Automatic GitHub Releases check + Background Calendar Sync + Web/Gym-TV Cloud Sync on ON_RESUME only
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = System.currentTimeMillis()
                if (latestAutoCheck && now - lastAutoCheckEpochMs >= 60_000L) {
                    runOtaCheck(repoOverride = latestGithubRepo, silentIfUpToDate = true)
                }
                if (com.chadgeist.frontieractivities.util.GoogleCalendarSyncHelper.isAutoSyncEnabled(context) &&
                    now - lastGcalResumeEpochMs >= 60_000L
                ) {
                    lastGcalResumeEpochMs = now
                    val snapState = latestState
                    scope.launch {
                        val (gcalState, syncedCount) = withContext(Dispatchers.IO) {
                            com.chadgeist.frontieractivities.util.GoogleCalendarSyncHelper.runAutoSyncIfEnabled(
                                context,
                                snapState,
                            )
                        }
                        if (syncedCount > 0 && gcalState.activities != latestState.activities) {
                            latestOnUpdateState(gcalState)
                        }
                    }
                }
                if (CloudSyncManager.getConnectedAccount(context) != null &&
                    now - lastCloudResumeEpochMs >= 20_000L
                ) {
                    lastCloudResumeEpochMs = now
                    val snapState = latestState
                    scope.launch {
                        val outcome = CloudSyncManager.syncWorkspace(context, snapState)
                        if (outcome.success && outcome.updatedState != null && outcome.pulledFromCloud) {
                            latestOnApplyCloudSyncedState(outcome.updatedState)
                            localToast = "Synced latest changes from Web / Gym-TV"
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeToast = externalToast ?: localToast
    var showWidgetQuickAddDialog by remember { mutableStateOf(false) }

    val widgetVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                val (nextState, msg) = com.chadgeist.frontieractivities.util.V800CommandSuite
                    .fileVoiceFieldMemoIntoState(
                        state = latestState,
                        transcript = spoken,
                        targetBucket = com.chadgeist.frontieractivities.util.VoiceMemoBucket.ACTION_ITEM,
                        orgSection = activeTab,
                        sourceDevice = "PIXEL_WIDGET_V2",
                    )
                latestOnUpdateState(nextState)
                localToast = msg
            }
        }
    }

    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(3400L)
            localToast = null
            onClearExternalToast()
        }
    }

    // Handle Pixel static launcher shortcuts, Material You Widget v2 taps, and Quick Settings tiles
    LaunchedEffect(shortcutAction) {
        when (shortcutAction) {
            "com.chadgeist.frontieractivities.ACTION_HORIZON_18M" -> {
                activeTab = OrganizationSectionId.HAWK_MOUNTAIN_COUNCIL
                requestedSubSection = "HORIZON_18M"
                onConsumeShortcutAction()
            }
            "com.chadgeist.frontieractivities.ACTION_RECRUIT_TEAM" -> {
                activeTab = OrganizationSectionId.FRONTIER_DISTRICT
                requestedSubSection = "SUPPORT_TEAM"
                openAddMemberOnLaunch = true
                onConsumeShortcutAction()
            }
            "com.chadgeist.frontieractivities.ACTION_EVENT_DAY" -> {
                activeTab = OrganizationSectionId.SCOUTS_BSA
                requestedSubSection = "FIRST_AID"
                onConsumeShortcutAction()
            }
            "com.chadgeist.frontieractivities.ACTION_QUICK_ADD_EVENT" -> {
                showWidgetQuickAddDialog = true
                onConsumeShortcutAction()
            }
            "com.chadgeist.frontieractivities.ACTION_VOICE_NOTE" -> {
                activeTab = OrganizationSectionId.FRONTIER_DISTRICT
                requestedSubSection = "COMMITTEE"
                onConsumeShortcutAction()
                val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Frontier District Voice Field Note...")
                }
                runCatching { widgetVoiceLauncher.launch(speechIntent) }.onFailure {
                    localToast = "Opened Voice Field Notes section"
                }
            }
            "com.chadgeist.frontieractivities.ACTION_SPEAK_BRIEFING" -> {
                activeTab = OrganizationSectionId.FRONTIER_DISTRICT
                requestedSubSection = "COMMITTEE"
                onConsumeShortcutAction()
                val brief = com.chadgeist.frontieractivities.util.V800CommandSuite
                    .buildChairMorningAudioBriefing(latestState)
                com.chadgeist.frontieractivities.util.PixelPaVoiceAnnouncer.speak(context, brief)
                localToast = "🔊 Speaking 20-second Chair Audio Briefing..."
            }
        }
    }

    // Handle Pixel Hardware NFC Sticker Taps (Gear Totes & First Aid Stations)
    LaunchedEffect(incomingNfcPayload) {
        val payload = incomingNfcPayload ?: return@LaunchedEffect
        onConsumeNfcPayload()
        val parts = payload.split("|")
        when {
            parts.size >= 3 && parts[0] == "FAH1" && parts[1] == "LOAD" -> {
                val itemId = parts[2]
                activeTab = OrganizationSectionId.FRONTIER_DISTRICT
                requestedSubSection = "TRAILER_LOAD"
                val stepped = com.chadgeist.frontieractivities.util.V1400CommandSuite
                    .advanceLoadItemStage(state, itemId)
                if (stepped != null) {
                    val (nextState, item) = stepped
                    onUpdateState(nextState)
                    localToast = "NFC Load-Plan: ${item.itemName} → ${com.chadgeist.frontieractivities.util.VehicleLoadStage.label(item.loadStage)}"
                } else {
                    localToast = "NFC Load Tag scanned ($itemId)"
                }
            }
            parts.size >= 3 && parts[0] == "FAH1" && parts[1] == "TOTE" -> {
                val toteId = parts[2]
                val target = state.gearTotes.firstOrNull { it.id == toteId }
                activeTab = OrganizationSectionId.FRONTIER_DISTRICT
                requestedSubSection = "VENUES_TOTES"
                if (target != null) {
                    val nextStatus = GearToteStatus.next(target.status)
                    val baseUpdated = state.copy(
                        gearTotes = state.gearTotes.map {
                            if (it.id == toteId) it.copy(status = nextStatus) else it
                        }
                    )
                    val withLoadStep = com.chadgeist.frontieractivities.util.V1400CommandSuite
                        .advanceLoadItemStage(baseUpdated, toteId)?.first ?: baseUpdated
                    onUpdateState(withLoadStep)
                    localToast = "NFC Sticker: ${target.label} → $nextStatus"
                } else {
                    localToast = "NFC Tote tapped ($toteId)"
                }
            }
            payload.startsWith("FAH1|FA|") -> {
                val parsed = ActivitiesDomainLogic.parseFirstAidStationQr(payload)
                activeTab = OrganizationSectionId.SCOUTS_BSA
                requestedSubSection = "FIRST_AID"
                if (parsed != null) {
                    val (stName, list) = parsed
                    val nextMap = state.firstAidMeet.importedStationScores.toMutableMap().apply {
                        put(stName, list)
                    }
                    onUpdateState(
                        state.copy(firstAidMeet = state.firstAidMeet.copy(importedStationScores = nextMap))
                    )
                    localToast = "NFC Merged ${list.size} patrol(s) from $stName"
                }
            }
            payload.startsWith("FAH1|") -> {
                activeTab = OrganizationSectionId.SCOUTS_BSA
                requestedSubSection = "FIRST_AID"
                localToast = "Frontier NFC Station Tag detected"
            }
        }
    }

    val unlocked18mCount = state.activities.count {
        it.cycleYear == state.selectedCycleYear &&
            it.track != ActivityTrack.DAY_CAMP &&
            it.dateLockStatus != DateLockStatus.COUNCIL_LOCKED
    }
    val openActionsCount = state.actionItems.count { !it.done }

    val tabs = listOf(
        NavTabItem(OrganizationSectionId.CUB_SCOUTS, "Cubs", Icons.Outlined.EmojiEvents, 0),
        NavTabItem(OrganizationSectionId.SCOUTS_BSA, "Scouts BSA", Icons.Outlined.MedicalServices, 0),
        NavTabItem(OrganizationSectionId.DAY_CAMP, "Day Camp", Icons.Outlined.WbSunny, 0),
        NavTabItem(OrganizationSectionId.FRONTIER_DISTRICT, "District", Icons.Outlined.Groups, 0),
        NavTabItem(OrganizationSectionId.HAWK_MOUNTAIN_COUNCIL, "Council", Icons.Outlined.AccountBalance, unlocked18mCount + openActionsCount),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                    modifier = Modifier.statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FRONTIER ACTIVITIES HUB",
                                style = MaterialTheme.typography.labelSmall,
                                color = Copper400,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${state.profile.name} • ${state.selectedCycleYear}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (canUndo) {
                                IconButton(onClick = onUndo) {
                                    Icon(Icons.Outlined.Undo, contentDescription = "Undo")
                                }
                            }
                            IconButton(onClick = { showSearchDialog = true }) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search")
                            }
                            Box {
                                IconButton(onClick = { showFieldToolsMenu = true }) {
                                    Icon(Icons.Outlined.Tune, contentDescription = "Field Tools")
                                }
                                DropdownMenu(
                                    expanded = showFieldToolsMenu,
                                    onDismissRequest = { showFieldToolsMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("📅 Sync from Google Calendar") },
                                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                                        onClick = {
                                            showFieldToolsMenu = false
                                            showTopGoogleCalendarDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("🔊 Speak 20s Chair Audio Briefing") },
                                        leadingIcon = { Icon(Icons.Outlined.Campaign, contentDescription = null) },
                                        onClick = {
                                            showFieldToolsMenu = false
                                            val brief = com.chadgeist.frontieractivities.util.V800CommandSuite
                                                .buildChairMorningAudioBriefing(state)
                                            com.chadgeist.frontieractivities.util.PixelPaVoiceAnnouncer.speak(context, brief)
                                            localToast = "Speaking 20-second Chair Audio Briefing..."
                                        },
                                    )
                                    if (state.activities.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("🗑 Clear All Events (${state.activities.size})") },
                                            leadingIcon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
                                            onClick = {
                                                showFieldToolsMenu = false
                                                showTopClearEventsDialog = true
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "OTA Auto-Update: ${if (autoCheckUpdates && autoDownloadInstall) "Autopilot On" else if (autoCheckUpdates) "Check Only" else "Manual"}"
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
                                        onClick = {
                                            showFieldToolsMenu = false
                                            showOtaQuickDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            val modeLabel = when (themeMode) {
                                                "rednight" -> "🔴 Red-Light Night Vision"
                                                "sunlight" -> "☀️ Direct-Sunlight Max"
                                                "campfire" -> "Campfire Night"
                                                "daylight" -> "Daylight Trail"
                                                else -> "Ridge OLED Dark"
                                            }
                                            Text("Lighting: $modeLabel")
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                                        onClick = {
                                            onCycleThemeMode()
                                            showFieldToolsMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("🧤 Winter-Glove Touch: ${if (winterGloveMode) "On" else "Off"}") },
                                        leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                        onClick = {
                                            onToggleWinterGloveMode()
                                            showFieldToolsMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Pixel Material You: ${if (dynamicColor) "On" else "Off"}") },
                                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                                        onClick = {
                                            onToggleDynamicColor()
                                            showFieldToolsMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text("Tabletop Privacy Shield: ${if (state.privacyShieldActive) "On" else "Off"}")
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.VisibilityOff, contentDescription = null) },
                                        onClick = {
                                            onUpdateState(state.copy(privacyShieldActive = !state.privacyShieldActive))
                                            showFieldToolsMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("⚡ Start 30m Weather Hold") },
                                        leadingIcon = { Icon(Icons.Outlined.FlashOn, contentDescription = null) },
                                        onClick = {
                                            onUpdateState(
                                                state.copy(
                                                    derbyAndCheckIn = state.derbyAndCheckIn.copy(
                                                        lastWeatherHoldEpochMs = System.currentTimeMillis()
                                                    )
                                                )
                                            )
                                            localToast = "30-minute GTSS Weather Hold started"
                                            showFieldToolsMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open Gym-TV Web Leaderboard") },
                                        leadingIcon = { Icon(Icons.Outlined.Tv, contentDescription = null) },
                                        onClick = {
                                            showFieldToolsMenu = false
                                            CloudSyncManager.openGymTvInBrowser(context)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open Frontier Fieldhouse") },
                                        leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                                        onClick = {
                                            showFieldToolsMenu = false
                                            if (!FieldIntents.launchFrontierFieldhouse(context)) {
                                                localToast = "Frontier Fieldhouse not installed on this device"
                                            }
                                        },
                                    )
                                }
                            }
                            IconButton(onClick = { showSettingsSheet = true }) {
                                Icon(Icons.Outlined.Settings, contentDescription = "Settings & Backup")
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!isWide) {
                    Box(modifier = Modifier.navigationBarsPadding()) {
                        FloatingCapsuleNavDock(
                            tabs = tabs,
                            selectedTabId = activeTab,
                            onSelectTab = { activeTab = it },
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Spacer(Modifier.height(12.dp))
                        tabs.forEach { t ->
                            NavigationRailItem(
                                selected = activeTab == t.id,
                                onClick = { activeTab = t.id },
                                icon = { Icon(t.icon, contentDescription = t.label) },
                                label = { Text(t.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Live Top-of-Screen OTA Update Banner when a newer GitHub Release is available
                        val availRelease = latestRelease
                        if (availRelease != null && availRelease.isNewer && availRelease.apkDownloadUrl.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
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
                                            Text(
                                                text = "Pixel Update ${availRelease.tagName} Ready",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            Text(
                                                text = if (otaDownloading) {
                                                    "Downloading APK ($otaDownloadProgress%)..."
                                                } else {
                                                    "In-place update preserves all Frontier Activities data."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                            )
                                        }
                                        Button(
                                            enabled = !otaDownloading,
                                            onClick = {
                                                triggerApkDownloadAndInstall(
                                                    availRelease.apkDownloadUrl,
                                                    availRelease.tagName,
                                                )
                                            },
                                        ) {
                                            Text(if (otaDownloading) "$otaDownloadProgress%" else "Install")
                                        }
                                    }
                                    if (otaDownloading) {
                                        LinearProgressIndicator(
                                            progress = { otaDownloadProgress / 100f },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp),
                                            strokeCap = StrokeCap.Round,
                                        )
                                    }
                                }
                            }
                        }

                        OrganizationSectionsHost(
                            activeOrg = activeTab,
                            requestedSubSection = requestedSubSection,
                            onConsumeRequestedSubSection = { requestedSubSection = null },
                            state = state,
                            focusedActivityId = focusedActivityId,
                            onSelectActivity = { focusedActivityId = it },
                            openAddMemberOnLaunch = openAddMemberOnLaunch,
                            onConsumeAddMemberLaunch = { openAddMemberOnLaunch = false },
                            onUpdateState = onUpdateState,
                            onShowToast = { localToast = it },
                            snapshots = snapshots,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            onSaveSnapshot = onSaveSnapshot,
                            onRestoreSnapshot = onRestoreSnapshot,
                            themeMode = themeMode,
                            winterGloveMode = winterGloveMode,
                            onCycleThemeMode = onCycleThemeMode,
                            onSelectThemeMode = onSelectThemeMode,
                            onToggleWinterGloveMode = onToggleWinterGloveMode,
                        )
                        Spacer(Modifier.height(28.dp))
                    }

                    if (activeToast != null) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.inverseSurface,
                            shadowElevation = 6.dp,
                        ) {
                            Text(
                                text = activeToast,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    // Dedicated OTA Auto-Update Dialog (from Field Tools -> OTA Auto-Update)
    if (showOtaQuickDialog) {
        var repoDraft by remember(githubRepo) { mutableStateOf(githubRepo) }
        AlertDialog(
            onDismissRequest = {
                val cleaned = repoDraft.trim().ifBlank { AppUpdater.DEFAULT_REPO }
                githubRepo = cleaned
                AppUpdater.setSavedRepo(context, cleaned)
                showOtaQuickDialog = false
            },
            shape = RoundedCornerShape(28.dp),
            title = { Text("OTA Auto-Update & Autopilot", fontWeight = FontWeight.ExtraBold) },
            text = {
                OtaAutoUpdateControls(
                    autoCheckUpdates = autoCheckUpdates,
                    autoDownloadInstall = autoDownloadInstall,
                    repoInput = repoDraft,
                    onRepoInputChange = { repoDraft = it },
                    latestRelease = latestRelease,
                    downloading = otaDownloading,
                    downloadProgress = otaDownloadProgress,
                    statusMessage = otaStatusMessage,
                    onToggleAutoCheck = { enabled ->
                        autoCheckUpdates = enabled
                        AppUpdater.setAutoCheckEnabled(context, enabled)
                        AutopilotUpdateScheduler.syncSchedule(context, enabled)
                    },
                    onToggleAutoDownload = { enabled ->
                        autoDownloadInstall = enabled
                        AppUpdater.setAutoDownloadEnabled(context, enabled)
                    },
                    onDownloadAndInstall = { url, tag ->
                        triggerApkDownloadAndInstall(url, tag)
                    },
                )
            },
            confirmButton = {
                Button(
                    enabled = !otaChecking && !otaDownloading,
                    onClick = {
                        val cleaned = repoDraft.trim().ifBlank { AppUpdater.DEFAULT_REPO }
                        githubRepo = cleaned
                        AppUpdater.setSavedRepo(context, cleaned)
                        runOtaCheck(repoOverride = cleaned, silentIfUpToDate = false)
                    },
                ) {
                    Text(if (otaChecking) "Checking..." else "Check Updates")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val cleaned = repoDraft.trim().ifBlank { AppUpdater.DEFAULT_REPO }
                        githubRepo = cleaned
                        AppUpdater.setSavedRepo(context, cleaned)
                        showOtaQuickDialog = false
                    },
                ) {
                    Text("Close")
                }
            },
        )
    }

    if (showTopGoogleCalendarDialog) {
        val defTrack = when (activeTab) {
            OrganizationSectionId.SCOUTS_BSA -> ActivityTrack.SCOUTS_BSA
            OrganizationSectionId.DAY_CAMP -> ActivityTrack.DAY_CAMP
            else -> ActivityTrack.CUB_SCOUTS
        }
        GoogleCalendarSyncDialog(
            state = state,
            defaultTrack = defTrack,
            onDismiss = { showTopGoogleCalendarDialog = false },
            onApplySyncedState = { nextState, toastMsg ->
                onUpdateState(nextState)
                localToast = toastMsg
            },
        )
    }

    if (showTopClearEventsDialog) {
        ClearAllEventsConfirmDialog(
            state = state,
            onDismiss = { showTopClearEventsDialog = false },
            onConfirmClear = { clearedState ->
                onUpdateState(clearedState)
                focusedActivityId = null
                localToast = "Cleared all events — ready for your events & Google Calendar sync"
            },
        )
    }

    if (showWidgetQuickAddDialog) {
        var qTitle by remember { mutableStateOf("") }
        var qDate by remember { mutableStateOf("") }
        var qVenue by remember { mutableStateOf("") }
        var qTrack by remember { mutableStateOf(ActivityTrack.CUB_SCOUTS) }

        AlertDialog(
            onDismissRequest = { showWidgetQuickAddDialog = false },
            title = { Text("⚡ Quick-Add Frontier Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ActivityTrack.CUB_SCOUTS to "Cubs",
                            ActivityTrack.SCOUTS_BSA to "Scouts BSA",
                            ActivityTrack.DAY_CAMP to "Day Camp",
                        ).forEach { (tk, lbl) ->
                            FilterChip(
                                selected = qTrack == tk,
                                onClick = { qTrack = tk },
                                label = { Text(lbl) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = qTitle,
                        onValueChange = { qTitle = it },
                        label = { Text("Event Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = qDate,
                        onValueChange = { qDate = it },
                        label = { Text("Target Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = qVenue,
                        onValueChange = { qVenue = it },
                        label = { Text("Venue / Camp (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = qTitle.isNotBlank(),
                    onClick = {
                        val parsedYr = ActivitiesDomainLogic.parseIsoDate(qDate)?.year ?: state.selectedCycleYear
                        val newId = "act-${System.currentTimeMillis()}"
                        val created = DistrictActivity(
                            id = newId,
                            title = qTitle.trim(),
                            track = qTrack,
                            categoryKey = "CUSTOM",
                            cycleYear = parsedYr,
                            seasonLabel = com.chadgeist.frontieractivities.util.GoogleCalendarSyncHelper.inferSeasonFromIsoDate(qDate),
                            targetDate = qDate.trim(),
                            dateLockStatus = if (qTrack == ActivityTrack.DAY_CAMP) {
                                DateLockStatus.DAY_CAMP_COUNCIL
                            } else {
                                DateLockStatus.NEEDS_DATE
                            },
                            venue = qVenue.trim(),
                            checklist = listOf(
                                ChecklistTask("c1-$newId", "Confirm 18-month date lock with Council Activities Committee"),
                                ChecklistTask("c2-$newId", "Verify venue reservation, COI & SAFE pre-flight"),
                                ChecklistTask("c3-$newId", "Assign Support Team Lead & share promo with District Ambassador"),
                            ),
                        )
                        onUpdateState(
                            state.copy(
                                selectedCycleYear = parsedYr,
                                activities = state.activities + created,
                            )
                        )
                        activeTab = when (qTrack) {
                            ActivityTrack.SCOUTS_BSA -> OrganizationSectionId.SCOUTS_BSA
                            ActivityTrack.DAY_CAMP -> OrganizationSectionId.DAY_CAMP
                            else -> OrganizationSectionId.CUB_SCOUTS
                        }
                        focusedActivityId = newId
                        showWidgetQuickAddDialog = false
                        localToast = "Added '${created.title}' ✓"
                    },
                ) {
                    Text("Create Event")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWidgetQuickAddDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Quick-Jump Search Dialog
    if (showSearchDialog) {
        var query by remember { mutableStateOf("") }
        val q = query.trim().lowercase()
        val matchActs = remember(state.activities, q) {
            if (q.isBlank()) state.activities.take(4)
            else state.activities.filter {
                it.title.lowercase().contains(q) || it.venue.lowercase().contains(q)
            }
        }
        val matchContacts = remember(state.leadershipContacts, q) {
            if (q.isBlank()) emptyList()
            else state.leadershipContacts.filter {
                it.personName.lowercase().contains(q) ||
                    it.roleTitle.lowercase().contains(q) ||
                    it.phone.lowercase().contains(q) ||
                    it.notes.lowercase().contains(q)
            }
        }
        val matchTeam = remember(state.teamMembers, q) {
            if (q.isBlank()) emptyList()
            else state.teamMembers.filter {
                it.name.lowercase().contains(q) || it.roleTitle.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Quick Jump & Extension Lookup") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search events, staff, ext. 1233...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    matchContacts.take(6).forEach { ct ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (ct.relationship.contains("Frontier", ignoreCase = true)) {
                                        activeTab = OrganizationSectionId.FRONTIER_DISTRICT
                                        requestedSubSection = "COMMITTEE"
                                    } else {
                                        activeTab = OrganizationSectionId.HAWK_MOUNTAIN_COUNCIL
                                        requestedSubSection = "BEAVER_STAFF"
                                    }
                                    showSearchDialog = false
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ct.personName.ifBlank { ct.roleTitle },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            ct.roleTitle.takeIf { ct.personName.isNotBlank() },
                                            ct.phone.takeIf { it.isNotBlank() },
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Copper400,
                                    )
                                }
                                if (ct.phone.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            showSearchDialog = false
                                            FieldIntents.dialPhone(context, ct.phone)
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Call, contentDescription = "Call")
                                    }
                                }
                            }
                        }
                    }
                    matchActs.take(5).forEach { act ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateState(state.copy(selectedCycleYear = act.cycleYear))
                                    when (act.track) {
                                        ActivityTrack.CUB_SCOUTS -> {
                                            activeTab = OrganizationSectionId.CUB_SCOUTS
                                            requestedSubSection = "EVENTS"
                                        }
                                        ActivityTrack.SCOUTS_BSA -> {
                                            activeTab = OrganizationSectionId.SCOUTS_BSA
                                            requestedSubSection = "EVENTS"
                                        }
                                        ActivityTrack.DAY_CAMP -> {
                                            activeTab = OrganizationSectionId.DAY_CAMP
                                            requestedSubSection = "CAMP_ROLES"
                                        }
                                    }
                                    focusedActivityId = act.id
                                    showSearchDialog = false
                                },
                        ) {
                            Text(
                                text = "${act.title} (${act.cycleYear})",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    matchTeam.take(4).forEach { tm ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeTab = OrganizationSectionId.FRONTIER_DISTRICT
                                    requestedSubSection = "SUPPORT_TEAM"
                                    showSearchDialog = false
                                },
                        ) {
                            Text(
                                text = "${tm.name} • ${tm.roleTitle}",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSearchDialog = false }) { Text("Close") }
            },
        )
    }

    // Settings, Scouter Profile, 5-Slot Snapshot Vault & GitHub Releases OTA Sheet
    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            SettingsAndVaultSheet(
                state = state,
                cloudSyncRevision = cloudSyncRevision,
                onApplyCloudSyncedState = onApplyCloudSyncedState,
                onShowToast = { localToast = it },
                autoCheckUpdates = autoCheckUpdates,
                autoDownloadInstall = autoDownloadInstall,
                githubRepo = githubRepo,
                latestRelease = latestRelease,
                otaChecking = otaChecking,
                otaDownloading = otaDownloading,
                otaDownloadProgress = otaDownloadProgress,
                otaStatusMessage = otaStatusMessage,
                onToggleAutoCheck = { enabled ->
                    autoCheckUpdates = enabled
                    AppUpdater.setAutoCheckEnabled(context, enabled)
                    AutopilotUpdateScheduler.syncSchedule(context, enabled)
                },
                onToggleAutoDownload = { enabled ->
                    autoDownloadInstall = enabled
                    AppUpdater.setAutoDownloadEnabled(context, enabled)
                },
                onCheckOtaNow = { repoInput ->
                    val cleaned = repoInput.trim().ifBlank { AppUpdater.DEFAULT_REPO }
                    githubRepo = cleaned
                    AppUpdater.setSavedRepo(context, cleaned)
                    runOtaCheck(repoOverride = cleaned, silentIfUpToDate = false)
                },
                onDownloadAndInstall = { url, tag ->
                    triggerApkDownloadAndInstall(url, tag)
                },
                onUpdateState = onUpdateState,
                onExportBackup = onExportBackup,
                onExportSanitizedTemplate = onExportSanitizedTemplate,
                onImportBackup = onImportBackup,
                onResetBaseline = onResetBaseline,
                snapshots = snapshots,
                onSaveSnapshot = onSaveSnapshot,
                onRestoreSnapshot = onRestoreSnapshot,
                onClose = { showSettingsSheet = false },
            )
        }
    }
}

@Composable
private fun OtaAutoUpdateControls(
    autoCheckUpdates: Boolean,
    autoDownloadInstall: Boolean,
    repoInput: String,
    onRepoInputChange: (String) -> Unit,
    latestRelease: ReleaseUpdateInfo?,
    downloading: Boolean,
    downloadProgress: Int,
    statusMessage: String,
    onToggleAutoCheck: (Boolean) -> Unit,
    onToggleAutoDownload: (Boolean) -> Unit,
    onDownloadAndInstall: (String, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldAccent,
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            text = "Automatically checks GitHub Releases on launch, resume & 12-hour Wi-Fi Autopilot and installs signed Pixel updates in-place while preserving all Frontier Activities plans, team rosters & First Aid Meet scores.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Auto-check on launch, resume & 12h Wi-Fi",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = autoCheckUpdates,
                onCheckedChange = onToggleAutoCheck,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Auto-download & prompt install when found",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = autoDownloadInstall,
                onCheckedChange = onToggleAutoDownload,
            )
        }

        OutlinedTextField(
            value = repoInput,
            onValueChange = onRepoInputChange,
            label = { Text("GitHub Repo (owner/repo)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (statusMessage.isNotBlank()) {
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
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (latestRelease != null && latestRelease.releaseNotes.isNotBlank()) {
                        Text(
                            text = latestRelease.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (downloading) {
            LinearProgressIndicator(
                progress = { downloadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                strokeCap = StrokeCap.Round,
            )
            Text(
                text = "$downloadProgress% downloaded",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
            )
        }

        if (latestRelease != null && latestRelease.isNewer && latestRelease.apkDownloadUrl.isNotBlank()) {
            Button(
                enabled = !downloading,
                onClick = { onDownloadAndInstall(latestRelease.apkDownloadUrl, latestRelease.tagName) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Download & Install ${latestRelease.tagName}")
            }
        }
    }
}

@Composable
private fun SettingsAndVaultSheet(
    state: ActivitiesHubState,
    cloudSyncRevision: Int,
    onApplyCloudSyncedState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    autoCheckUpdates: Boolean,
    autoDownloadInstall: Boolean,
    githubRepo: String,
    latestRelease: ReleaseUpdateInfo?,
    otaChecking: Boolean,
    otaDownloading: Boolean,
    otaDownloadProgress: Int,
    otaStatusMessage: String,
    onToggleAutoCheck: (Boolean) -> Unit,
    onToggleAutoDownload: (Boolean) -> Unit,
    onCheckOtaNow: (String) -> Unit,
    onDownloadAndInstall: (String, String) -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onExportBackup: () -> Unit,
    onExportSanitizedTemplate: () -> Unit,
    onImportBackup: () -> Unit,
    onResetBaseline: () -> Unit,
    snapshots: List<SnapshotSlot>,
    onSaveSnapshot: (String) -> Unit,
    onRestoreSnapshot: (SnapshotSlot) -> Unit,
    onClose: () -> Unit,
) {
    val sheetContext = LocalContext.current
    val sheetScope = rememberCoroutineScope()
    var repoDraft by remember(githubRepo) { mutableStateOf(githubRepo) }
    var webUrlDraft by remember { mutableStateOf(CloudSyncManager.getWebCompanionUrl(sheetContext)) }
    var localSyncCounter by remember { mutableIntStateOf(0) }
    var syncingCloudNow by remember { mutableStateOf(false) }
    val connectedAccount = remember(cloudSyncRevision, localSyncCounter) {
        CloudSyncManager.getConnectedAccount(sheetContext)
    }
    var nameDraft by remember(state.profile.name) { mutableStateOf(state.profile.name) }
    var bsaIdDraft by remember(state.profile.bsaId) { mutableStateOf(state.profile.bsaId) }
    var termYearDraft by remember(state.profile.termYear) { mutableStateOf(state.profile.termYear) }
    var appointedDraft by remember(state.profile.nominatingAppointedDate) {
        mutableStateOf(state.profile.nominatingAppointedDate)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Chair Profile, Live Sync & Backup",
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = "Close")
            }
        }

        // GitHub Releases Pixel OTA Auto-Updater (Top of Settings for fast access)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "OTA Auto-Update & 12-Hour Wi-Fi Autopilot",
                    style = MaterialTheme.typography.titleSmall,
                )
                OtaAutoUpdateControls(
                    autoCheckUpdates = autoCheckUpdates,
                    autoDownloadInstall = autoDownloadInstall,
                    repoInput = repoDraft,
                    onRepoInputChange = { repoDraft = it },
                    latestRelease = latestRelease,
                    downloading = otaDownloading,
                    downloadProgress = otaDownloadProgress,
                    statusMessage = otaStatusMessage,
                    onToggleAutoCheck = onToggleAutoCheck,
                    onToggleAutoDownload = onToggleAutoDownload,
                    onDownloadAndInstall = onDownloadAndInstall,
                )
                FilledTonalButton(
                    enabled = !otaChecking && !otaDownloading,
                    onClick = { onCheckOtaNow(repoDraft) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (otaChecking) "Checking GitHub Releases..." else "Check for Pixel APK Update Now")
                }
            }
        }

        // Web Companion & Gym-TV Live Leaderboard Sync Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Web Companion & Gym-TV Live Leaderboard",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = if (connectedAccount != null) {
                        "Connected: ${connectedAccount.email.ifBlank { connectedAccount.displayName.ifBlank { "Google Account" } }}"
                    } else {
                        "Sign in once with your Google account to sync activities, Ad-Hoc Team rosters, Pinewood Derby heats & First Aid Meet scores live to a laptop or Gym-TV screen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connectedAccount != null) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = webUrlDraft,
                    onValueChange = {
                        webUrlDraft = it
                        CloudSyncManager.setWebCompanionUrl(sheetContext, it)
                    },
                    label = { Text("Web & Gym-TV Companion URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (connectedAccount == null) {
                        Button(
                            onClick = {
                                CloudSyncManager.setWebCompanionUrl(sheetContext, webUrlDraft)
                                CloudSyncManager.startSignInInBrowser(sheetContext)
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Connect Account")
                        }
                    } else {
                        Button(
                            enabled = !syncingCloudNow,
                            onClick = {
                                syncingCloudNow = true
                                sheetScope.launch {
                                    val outcome = CloudSyncManager.syncWorkspace(sheetContext, state)
                                    syncingCloudNow = false
                                    if (outcome.updatedState != null) {
                                        onApplyCloudSyncedState(outcome.updatedState)
                                    }
                                    localSyncCounter += 1
                                    onShowToast(outcome.message)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (syncingCloudNow) "Syncing..." else "Sync Now")
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            CloudSyncManager.setWebCompanionUrl(sheetContext, webUrlDraft)
                            CloudSyncManager.openGymTvInBrowser(sheetContext)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Open Gym-TV Web")
                    }
                }

                if (connectedAccount != null) {
                    TextButton(
                        onClick = {
                            CloudSyncManager.signOut(sheetContext)
                            localSyncCounter += 1
                            onShowToast("Disconnected Live Sync on this Pixel")
                        },
                    ) {
                        Text("Disconnect Account")
                    }
                }
            }
        }

        // Native Pixel Watch 4 Companion (Two-Way Bluetooth Wearable Data Layer Sync + Bluetooth Watch OTA Push)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val watchCtx = LocalContext.current
            val watchScope = rememberCoroutineScope()
            var connectedWatches by remember {
                mutableStateOf<List<com.chadgeist.frontieractivities.wearsync.ConnectedWatchNode>>(emptyList())
            }
            var watchSyncMsg by remember { mutableStateOf("") }
            var watchOtaStreaming by remember { mutableStateOf(false) }
            var watchOtaPct by remember { mutableIntStateOf(0) }

            LaunchedEffect(Unit) {
                connectedWatches = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.listConnectedWatches(watchCtx)
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Pixel Watch 4 Companion & Watch OTA",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    StatusPill(
                        label = if (connectedWatches.isNotEmpty()) {
                            "${connectedWatches.first().displayName} Connected"
                        } else {
                            "Ready to Pair"
                        },
                        tone = if (connectedWatches.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                    )
                }
                Text(
                    text = "Two-way offline Bluetooth sync + built-in Watch OTA Auto-Updater. Stream updates over Bluetooth straight to your paired Pixel Watch 4 with zero ADB after initial install.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (watchOtaStreaming) {
                    LinearProgressIndicator(
                        progress = { (watchOtaPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        strokeCap = StrokeCap.Round,
                    )
                }
                if (watchSyncMsg.isNotBlank()) {
                    Text(
                        text = watchSyncMsg,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldAccent,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            watchScope.launch {
                                connectedWatches = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.listConnectedWatches(watchCtx)
                                val count = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.pushSnapshotToWear(watchCtx, state)
                                watchSyncMsg = if (count > 0) {
                                    "Pushed live snapshot to $count connected watch(es)!"
                                } else {
                                    "Queued snapshot in Wearable Data Layer (install Watch APK on Pixel Watch 4)."
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Sync Watch Now")
                    }
                    FilledTonalButton(
                        onClick = {
                            watchScope.launch {
                                val count = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.sendPingToWear(watchCtx)
                                watchSyncMsg = if (count > 0) {
                                    "Sent wrist haptic ping to Pixel Watch 4!"
                                } else {
                                    "No nearby watch responded yet."
                                }
                            }
                        },
                    ) {
                        Text("Ping Wrist")
                    }
                }
                FilledTonalButton(
                    enabled = !watchOtaStreaming,
                    onClick = {
                        watchOtaStreaming = true
                        watchOtaPct = 0
                        watchSyncMsg = "Starting Bluetooth Watch OTA push..."
                        watchScope.launch {
                            val res = com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager.pushWatchApkOtaViaBluetooth(
                                context = watchCtx,
                                repoSlug = githubRepo,
                            ) { status, pct ->
                                watchScope.launch(Dispatchers.Main) {
                                    watchSyncMsg = status
                                    watchOtaPct = pct
                                }
                            }
                            watchOtaStreaming = false
                            res.onSuccess { msg ->
                                watchSyncMsg = msg
                            }.onFailure { err ->
                                watchSyncMsg = "Watch OTA push note: ${err.message}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (watchOtaStreaming) {
                            "Streaming Watch OTA via Bluetooth ($watchOtaPct%)..."
                        } else {
                            "Push Watch OTA Update via Bluetooth"
                        }
                    )
                }
                TextButton(
                    onClick = {
                        val watchApkUrl = latestRelease?.watchApkDownloadUrl?.ifBlank { null }
                            ?: "https://github.com/geisty3-design/frontier-activities-hub/releases/latest/download/FrontierActivitiesHub-pixelwatch4.apk"
                        val viewIntent = android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(watchApkUrl),
                        ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                        runCatching { watchCtx.startActivity(viewIntent) }
                    },
                ) {
                    Text("Download Pixel Watch 4 APK (First-Time Install)")
                }
            }
        }

        // Offline Pixel Deadline Alerts & Lock-Screen Live Event Timer Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val ctx = LocalContext.current
            var remindersOn by remember {
                mutableStateOf(com.chadgeist.frontieractivities.util.ActivitiesDeadlineScheduler.isEnabled(ctx))
            }
            var hasNotifPerm by remember {
                mutableStateOf(com.chadgeist.frontieractivities.util.EventTimerNotificationHelper.hasNotificationPermission(ctx))
            }
            val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasNotifPerm = granted
                if (granted) {
                    remindersOn = true
                    com.chadgeist.frontieractivities.util.ActivitiesDeadlineScheduler.setEnabled(ctx, true)
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Pixel Lock-Screen Timers & Deadline Reminders",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "Pins live First Aid Meet & 30m Weather Hold countdowns to your Pixel lock screen and notifies on 60/30/14/7-day activity gates & 2nd Wed Roundtable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (hasNotifPerm) "Offline deadline & lock-screen timers" else "Grant Pixel notification permission",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = remindersOn && hasNotifPerm,
                        onCheckedChange = { wantOn ->
                            if (wantOn && !hasNotifPerm && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                permLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                remindersOn = wantOn
                                com.chadgeist.frontieractivities.util.ActivitiesDeadlineScheduler.setEnabled(ctx, wantOn)
                            }
                        },
                    )
                }
            }
        }

        // Scouter Profile
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Scouter & Position Profile", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        onUpdateState(state.copy(profile = state.profile.copy(name = it)))
                    },
                    label = { Text("District Activities Lead Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bsaIdDraft,
                        onValueChange = {
                            bsaIdDraft = it
                            onUpdateState(state.copy(profile = state.profile.copy(bsaId = it)))
                        },
                        label = { Text("BSA Member ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = termYearDraft,
                        onValueChange = {
                            termYearDraft = it
                            onUpdateState(state.copy(profile = state.profile.copy(termYear = it)))
                        },
                        label = { Text("Term Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = appointedDraft,
                    onValueChange = {
                        appointedDraft = it
                        onUpdateState(state.copy(profile = state.profile.copy(nominatingAppointedDate = it)))
                    },
                    label = { Text("Nominating Committee Appointment Date") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // JSON Backup, Restore & Sanitized Chair Handoff Template
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Offline JSON Backup & Chair Handoff", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                        Text("Export JSON")
                    }
                    FilledTonalButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                        Text("Import JSON")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onExportSanitizedTemplate, modifier = Modifier.weight(1f)) {
                        Text("Export Chair Template")
                    }
                    TextButton(onClick = onResetBaseline) {
                        Text("Reset Clean", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // 5-Slot Offline Snapshot Vault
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
                    Text("5-Slot Offline Snapshot Vault", style = MaterialTheme.typography.titleSmall)
                    AssistChip(
                        onClick = { onSaveSnapshot("Manual Checkpoint") },
                        label = { Text("+ Save Slot") },
                    )
                }
                if (snapshots.isEmpty()) {
                    Text(
                        text = "Auto-checkpoints save every 30 minutes as you work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val fmt = remember { DateTimeFormatter.ofPattern("MMM d, h:mm a") }
                    snapshots.forEach { slot ->
                        val ts = Instant.ofEpochMilli(slot.savedAtEpochMs)
                            .atZone(ZoneId.systemDefault())
                            .format(fmt)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${slot.label} • $ts",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onRestoreSnapshot(slot) }) {
                                Text("Restore")
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}
