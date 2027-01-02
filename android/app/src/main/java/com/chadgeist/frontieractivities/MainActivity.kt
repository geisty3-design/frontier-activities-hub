package com.chadgeist.frontieractivities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.data.SnapshotSlot
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.ui.FrontierActivitiesScreen
import com.chadgeist.frontieractivities.ui.theme.FrontierActivitiesTheme
import com.chadgeist.frontieractivities.util.AutopilotUpdateScheduler
import com.chadgeist.frontieractivities.util.V300FieldSuite
import com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
import com.chadgeist.frontieractivities.widget.ActivitiesWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_HORIZON_18M = "com.chadgeist.frontieractivities.ACTION_HORIZON_18M"
        const val ACTION_RECRUIT_TEAM = "com.chadgeist.frontieractivities.ACTION_RECRUIT_TEAM"
        const val ACTION_EVENT_DAY = "com.chadgeist.frontieractivities.ACTION_EVENT_DAY"
        const val ACTION_QUICK_ADD_EVENT = "com.chadgeist.frontieractivities.ACTION_QUICK_ADD_EVENT"
        const val ACTION_VOICE_NOTE = "com.chadgeist.frontieractivities.ACTION_VOICE_NOTE"
        const val ACTION_SPEAK_BRIEFING = "com.chadgeist.frontieractivities.ACTION_SPEAK_BRIEFING"
        private const val UI_PREFS = "frontier_activities_ui_prefs"
    }

    private var launchShortcutAction by mutableStateOf<String?>(null)
    private var incomingAuthUri by mutableStateOf<Uri?>(null)
    private var incomingNfcPayload by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = ActivitiesRepository(applicationContext)
        val uiPrefs = getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
        launchShortcutAction = extractShortcutAction(intent)
        incomingAuthUri = intent?.data?.takeIf { it.scheme == "frontieractivities" }
        incomingNfcPayload = V300FieldSuite.extractPayloadFromNfcIntent(intent)

        lifecycleScope.launch(Dispatchers.IO) {
            AutopilotUpdateScheduler.syncSchedule(
                applicationContext,
                AppUpdater.isAutoCheckEnabled(applicationContext),
            )
            com.chadgeist.frontieractivities.util.ActivitiesDeadlineScheduler.syncSchedule(
                applicationContext,
                com.chadgeist.frontieractivities.util.ActivitiesDeadlineScheduler.isEnabled(applicationContext),
            )
            ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
        }

        setContent {
            val ioScope = rememberCoroutineScope()
            var isHydrated by remember { mutableStateOf(false) }
            var appState by remember { mutableStateOf(ActivitiesSeedAndCodec.createCleanBaselineState()) }
            var snapshots by remember { mutableStateOf<List<SnapshotSlot>>(emptyList()) }
            var localEditNonce by remember { mutableIntStateOf(0) }
            var cloudSyncRevision by remember { mutableIntStateOf(0) }
            var statusBanner by remember { mutableStateOf<String?>(null) }
            var themeMode by remember {
                mutableStateOf(uiPrefs.getString("theme_mode_v21", "pixel_system") ?: "pixel_system")
            }
            var dynamicColor by remember { mutableStateOf(uiPrefs.getBoolean("dynamic_color_v21", true)) }
            var winterGloveMode by remember { mutableStateOf(uiPrefs.getBoolean("winter_glove_mode", false)) }
            val undoStack = remember { mutableStateListOf<ActivitiesHubState>() }
            var pendingSaveJob by remember { mutableStateOf<Job?>(null) }

            fun persistStateAsync(next: ActivitiesHubState, saveAutoCheckpoint: Boolean = true) {
                val stamped = next.copy(updatedAtEpochMs = System.currentTimeMillis())
                appState = stamped
                val prevJob = pendingSaveJob
                pendingSaveJob = ioScope.launch(Dispatchers.IO) {
                    prevJob?.join()
                    val saved = repository.saveState(stamped)
                    if (saveAutoCheckpoint) {
                        repository.saveSnapshot(
                            state = saved,
                            label = "Auto-Checkpoint",
                            autoThrottleMinutes = 30L,
                        )
                        val latestSnaps = repository.listSnapshots()
                        withContext(Dispatchers.Main) {
                            snapshots = latestSnaps
                        }
                    }
                    ActivitiesWidgetProvider.refreshAllWidgets(applicationContext, saved)
                }
            }

            LaunchedEffect(Unit) {
                val (loadedState, loadedSnaps) = withContext(Dispatchers.IO) {
                    repository.loadState() to repository.listSnapshots()
                }
                appState = loadedState
                snapshots = loadedSnaps
                isHydrated = true
            }

            LaunchedEffect(isHydrated, appState.derbyAndCheckIn.lastWeatherHoldEpochMs) {
                if (!isHydrated) return@LaunchedEffect
                com.chadgeist.frontieractivities.util.EventTimerNotificationHelper.syncWeatherHoldNotification(
                    applicationContext,
                    appState.derbyAndCheckIn.lastWeatherHoldEpochMs,
                )
            }

            // Automatically push latest snapshot to paired Pixel Watch 4 over Bluetooth Wearable Data Layer
            LaunchedEffect(isHydrated, appState.updatedAtEpochMs) {
                if (!isHydrated) return@LaunchedEffect
                PhoneWearSyncManager.pushSnapshotToWear(applicationContext, appState)
            }

            // Refresh phone UI immediately when a wrist command arrives from Pixel Watch 4
            DisposableEffect(Unit) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        val msg = intent?.getStringExtra("summary").orEmpty()
                        ioScope.launch {
                            val reloaded = withContext(Dispatchers.IO) { repository.loadState() }
                            appState = reloaded
                            if (msg.isNotBlank()) {
                                statusBanner = msg
                            }
                        }
                    }
                }
                ContextCompat.registerReceiver(
                    applicationContext,
                    receiver,
                    IntentFilter(PhoneWearSyncManager.ACTION_WATCH_STATE_UPDATED),
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                onDispose {
                    runCatching { applicationContext.unregisterReceiver(receiver) }
                }
            }

            // Handle frontieractivities://auth deep-link return from Web Companion Google Sign-In
            LaunchedEffect(isHydrated, incomingAuthUri) {
                if (!isHydrated) return@LaunchedEffect
                val uri = incomingAuthUri ?: return@LaunchedEffect
                val account = CloudSyncManager.handleAuthDeepLink(applicationContext, uri)
                incomingAuthUri = null
                if (account != null) {
                    cloudSyncRevision += 1
                    val outcome = CloudSyncManager.syncWorkspace(applicationContext, appState)
                    if (outcome.updatedState != null) {
                        persistStateAsync(outcome.updatedState, saveAutoCheckpoint = false)
                    }
                    cloudSyncRevision += 1
                    statusBanner = if (outcome.success) {
                        "Connected Live Sync (${account.email.ifBlank { "Google Account" }})"
                    } else {
                        "Connected account — ${outcome.message}"
                    }
                }
            }

            // Debounced background push to Web & Gym-TV Leaderboard after local edits
            LaunchedEffect(isHydrated, localEditNonce) {
                if (!isHydrated || localEditNonce <= 0) return@LaunchedEffect
                if (CloudSyncManager.getConnectedAccount(applicationContext) == null) return@LaunchedEffect
                delay(1800L)
                val outcome = CloudSyncManager.syncWorkspace(
                    context = applicationContext,
                    localState = appState,
                    forcePushLocal = true,
                )
                if (outcome.success) {
                    cloudSyncRevision += 1
                }
            }

            val exportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/octet-stream")
            ) { uri ->
                if (uri != null) {
                    val snap = appState
                    ioScope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                val bundle = com.chadgeist.frontieractivities.util.V900CommandSuite.encodeFahBackupBundle(
                                    state = snap,
                                    appVersion = BuildConfig.VERSION_NAME,
                                )
                                contentResolver.openOutputStream(uri)?.use { out ->
                                    out.write(bundle.toByteArray(Charsets.UTF_8))
                                }
                            }.isSuccess
                        }
                        statusBanner = if (ok) {
                            "Saved .fahbackup full-workspace snapshot ✓"
                        } else {
                            "Could not write .fahbackup snapshot file"
                        }
                    }
                }
            }

            val templateExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    val snap = appState
                    ioScope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                val sanitized = ActivitiesSeedAndCodec.buildSanitizedStarterTemplate(snap)
                                contentResolver.openOutputStream(uri)?.use { out ->
                                    out.write(ActivitiesSeedAndCodec.encodeToJson(sanitized).toByteArray())
                                }
                            }.isSuccess
                        }
                        statusBanner = if (ok) {
                            "Exported sanitized Chair starter template"
                        } else {
                            "Could not write starter template"
                        }
                    }
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    ioScope.launch {
                        val summary = withContext(Dispatchers.IO) {
                            runCatching {
                                val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                if (!raw.isNullOrBlank()) {
                                    com.chadgeist.frontieractivities.util.V900CommandSuite.inspectAndDecodeFahBackup(raw)
                                } else null
                            }.getOrNull()
                        }
                        val restored = summary?.restoredState
                        if (summary != null && summary.isValid && restored != null) {
                            undoStack.add(0, appState)
                            if (undoStack.size > 8) undoStack.removeAt(undoStack.lastIndex)
                            persistStateAsync(restored, saveAutoCheckpoint = false)
                            localEditNonce += 1
                            statusBanner = "Restored .fahbackup (${summary.activityCount} events, ${summary.receiptCount} receipts) ✓"
                        } else {
                            statusBanner = "Invalid .fahbackup or JSON backup file"
                        }
                    }
                }
            }

            FrontierActivitiesTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                winterGloveMode = winterGloveMode,
            ) {
                if (!isHydrated) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else {
                    FrontierActivitiesScreen(
                        state = appState,
                        themeMode = themeMode,
                        dynamicColor = dynamicColor,
                        winterGloveMode = winterGloveMode,
                        canUndo = undoStack.isNotEmpty(),
                        onUndo = {
                            if (undoStack.isNotEmpty()) {
                                val prev = undoStack.removeAt(0)
                                persistStateAsync(prev, saveAutoCheckpoint = false)
                                localEditNonce += 1
                                statusBanner = "Undid last change"
                            }
                        },
                        onCycleThemeMode = {
                            val order = listOf("pixel_system", "pixel_light", "pixel_dark", "campfire", "rednight", "sunlight")
                            val next = order[(order.indexOf(themeMode) + 1).mod(order.size)]
                            themeMode = next
                            uiPrefs.edit().putString("theme_mode_v21", next).apply()
                        },
                        onSelectThemeMode = { selected ->
                            themeMode = selected
                            uiPrefs.edit().putString("theme_mode_v21", selected).apply()
                        },
                        onToggleWinterGloveMode = {
                            val next = !winterGloveMode
                            winterGloveMode = next
                            uiPrefs.edit().putBoolean("winter_glove_mode", next).apply()
                            statusBanner = if (next) "Winter-Glove Oversized Touch ON" else "Standard Touch Density Restored"
                        },
                        onToggleDynamicColor = {
                            val next = !dynamicColor
                            dynamicColor = next
                            uiPrefs.edit().putBoolean("dynamic_color_v21", next).apply()
                        },
                        shortcutAction = launchShortcutAction,
                        onConsumeShortcutAction = { launchShortcutAction = null },
                        incomingNfcPayload = incomingNfcPayload,
                        onConsumeNfcPayload = { incomingNfcPayload = null },
                        cloudSyncRevision = cloudSyncRevision,
                        onApplyCloudSyncedState = { synced ->
                            persistStateAsync(synced, saveAutoCheckpoint = false)
                            cloudSyncRevision += 1
                        },
                        onUpdateState = { updated ->
                            undoStack.add(0, appState)
                            if (undoStack.size > 8) undoStack.removeAt(undoStack.lastIndex)
                            persistStateAsync(updated, saveAutoCheckpoint = true)
                            localEditNonce += 1
                        },
                        onExportBackup = {
                            exportLauncher.launch("frontier-activities-${LocalDate.now()}.fahbackup")
                        },
                        onExportSanitizedTemplate = {
                            templateExportLauncher.launch("frontier-activities-chair-template.json")
                        },
                        onImportBackup = {
                            importLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        onResetBaseline = {
                            undoStack.add(0, appState)
                            if (undoStack.size > 8) undoStack.removeAt(undoStack.lastIndex)
                            val fresh = ActivitiesSeedAndCodec.createCleanBaselineState()
                            persistStateAsync(fresh, saveAutoCheckpoint = false)
                            localEditNonce += 1
                            statusBanner = "Reset to clean Hawk Mountain Council baseline"
                        },
                        snapshots = snapshots,
                        onSaveSnapshot = { label ->
                            val snap = appState
                            ioScope.launch {
                                val latestSnaps = withContext(Dispatchers.IO) {
                                    repository.saveSnapshot(snap, label, autoThrottleMinutes = 0L)
                                    repository.listSnapshots()
                                }
                                snapshots = latestSnaps
                                statusBanner = "Saved offline vault checkpoint"
                            }
                        },
                        onRestoreSnapshot = { slot ->
                            ioScope.launch {
                                val restored = withContext(Dispatchers.IO) {
                                    runCatching { ActivitiesSeedAndCodec.decodeFromJson(slot.json) }.getOrNull()
                                }
                                if (restored != null) {
                                    undoStack.add(0, appState)
                                    if (undoStack.size > 8) undoStack.removeAt(undoStack.lastIndex)
                                    persistStateAsync(restored, saveAutoCheckpoint = false)
                                    localEditNonce += 1
                                    statusBanner = "Restored checkpoint: ${slot.label}"
                                }
                            }
                        },
                        externalToast = statusBanner,
                        onClearExternalToast = { statusBanner = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractShortcutAction(intent)?.let { launchShortcutAction = it }
        intent.data?.takeIf { it.scheme == "frontieractivities" }?.let { incomingAuthUri = it }
        V300FieldSuite.extractPayloadFromNfcIntent(intent)?.let { incomingNfcPayload = it }
    }

    private fun extractShortcutAction(intent: Intent?): String? = when (intent?.action) {
        ACTION_HORIZON_18M -> ACTION_HORIZON_18M
        ACTION_RECRUIT_TEAM -> ACTION_RECRUIT_TEAM
        ACTION_EVENT_DAY -> ACTION_EVENT_DAY
        ACTION_QUICK_ADD_EVENT -> ACTION_QUICK_ADD_EVENT
        ACTION_VOICE_NOTE -> ACTION_VOICE_NOTE
        ACTION_SPEAK_BRIEFING -> ACTION_SPEAK_BRIEFING
        else -> null
    }
}
