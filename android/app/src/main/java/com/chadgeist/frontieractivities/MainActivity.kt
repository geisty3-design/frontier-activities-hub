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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.ui.FrontierActivitiesScreen
import com.chadgeist.frontieractivities.ui.theme.FrontierActivitiesTheme
import com.chadgeist.frontieractivities.util.AutopilotUpdateScheduler
import com.chadgeist.frontieractivities.util.V300FieldSuite
import com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
import com.chadgeist.frontieractivities.widget.ActivitiesWidgetProvider
import kotlinx.coroutines.delay
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_HORIZON_18M = "com.chadgeist.frontieractivities.ACTION_HORIZON_18M"
        const val ACTION_RECRUIT_TEAM = "com.chadgeist.frontieractivities.ACTION_RECRUIT_TEAM"
        const val ACTION_EVENT_DAY = "com.chadgeist.frontieractivities.ACTION_EVENT_DAY"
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

        AutopilotUpdateScheduler.syncSchedule(
            applicationContext,
            AppUpdater.isAutoCheckEnabled(applicationContext),
        )
        com.chadgeist.frontieractivities.util.ActivitiesDeadlineScheduler.syncSchedule(
            applicationContext,
            com.chadgeist.frontieractivities.util.ActivitiesDeadlineScheduler.isEnabled(applicationContext),
        )
        ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)

        setContent {
            var appState by mutableStateOf(repository.loadState())
            var localEditNonce by remember { mutableIntStateOf(0) }
            var cloudSyncRevision by remember { mutableIntStateOf(0) }

            LaunchedEffect(appState.derbyAndCheckIn.lastWeatherHoldEpochMs) {
                com.chadgeist.frontieractivities.util.EventTimerNotificationHelper.syncWeatherHoldNotification(
                    applicationContext,
                    appState.derbyAndCheckIn.lastWeatherHoldEpochMs,
                )
            }

            // Automatically push latest snapshot to paired Pixel Watch 4 over Bluetooth Wearable Data Layer
            LaunchedEffect(appState.updatedAtEpochMs) {
                PhoneWearSyncManager.pushSnapshotToWear(applicationContext, appState)
            }

            var snapshots by mutableStateOf(repository.listSnapshots())
            var statusBanner by mutableStateOf<String?>(null)
            var themeMode by mutableStateOf(uiPrefs.getString("theme_mode", "ridge") ?: "ridge")
            var dynamicColor by mutableStateOf(uiPrefs.getBoolean("dynamic_color", false))
            val undoStack = remember { mutableStateListOf<ActivitiesHubState>() }

            // Refresh phone UI immediately when a wrist command arrives from Pixel Watch 4
            DisposableEffect(Unit) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        appState = repository.loadState()
                        val msg = intent?.getStringExtra("summary").orEmpty()
                        if (msg.isNotBlank()) {
                            statusBanner = msg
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
            LaunchedEffect(incomingAuthUri) {
                val uri = incomingAuthUri ?: return@LaunchedEffect
                val account = CloudSyncManager.handleAuthDeepLink(applicationContext, uri)
                incomingAuthUri = null
                if (account != null) {
                    cloudSyncRevision += 1
                    val outcome = CloudSyncManager.syncWorkspace(applicationContext, appState)
                    if (outcome.updatedState != null) {
                        appState = repository.saveState(outcome.updatedState)
                        ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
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
            LaunchedEffect(localEditNonce) {
                if (localEditNonce <= 0) return@LaunchedEffect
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
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    try {
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(ActivitiesSeedAndCodec.encodeToJson(appState).toByteArray())
                        }
                        statusBanner = "Exported Frontier Activities JSON backup"
                    } catch (_: Exception) {
                        statusBanner = "Could not write JSON backup file"
                    }
                }
            }

            val templateExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    try {
                        val sanitized = ActivitiesSeedAndCodec.buildSanitizedStarterTemplate(appState)
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(ActivitiesSeedAndCodec.encodeToJson(sanitized).toByteArray())
                        }
                        statusBanner = "Exported sanitized Chair starter template"
                    } catch (_: Exception) {
                        statusBanner = "Could not write starter template"
                    }
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    try {
                        val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        if (!raw.isNullOrBlank()) {
                            val restored = ActivitiesSeedAndCodec.decodeFromJson(raw)
                            undoStack.add(0, appState)
                            if (undoStack.size > 8) undoStack.removeAt(undoStack.lastIndex)
                            appState = repository.saveState(restored)
                            localEditNonce += 1
                            ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
                            statusBanner = "Restored JSON backup"
                        }
                    } catch (_: Exception) {
                        statusBanner = "Invalid JSON backup file"
                    }
                }
            }

            FrontierActivitiesTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
            ) {
                FrontierActivitiesScreen(
                    state = appState,
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                    canUndo = undoStack.isNotEmpty(),
                    onUndo = {
                        if (undoStack.isNotEmpty()) {
                            val prev = undoStack.removeAt(0)
                            appState = repository.saveState(prev)
                            localEditNonce += 1
                            ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
                            statusBanner = "Undid last change"
                        }
                    },
                    onCycleThemeMode = {
                        val order = listOf("ridge", "campfire", "daylight")
                        val next = order[(order.indexOf(themeMode) + 1) % order.size]
                        themeMode = next
                        uiPrefs.edit().putString("theme_mode", next).apply()
                    },
                    onToggleDynamicColor = {
                        val next = !dynamicColor
                        dynamicColor = next
                        uiPrefs.edit().putBoolean("dynamic_color", next).apply()
                    },
                    shortcutAction = launchShortcutAction,
                    onConsumeShortcutAction = { launchShortcutAction = null },
                    incomingNfcPayload = incomingNfcPayload,
                    onConsumeNfcPayload = { incomingNfcPayload = null },
                    cloudSyncRevision = cloudSyncRevision,
                    onApplyCloudSyncedState = { synced ->
                        appState = repository.saveState(synced)
                        cloudSyncRevision += 1
                        ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
                    },
                    onUpdateState = { updated ->
                        undoStack.add(0, appState)
                        if (undoStack.size > 8) undoStack.removeAt(undoStack.lastIndex)
                        val saved = repository.saveState(updated)
                        appState = saved
                        localEditNonce += 1
                        repository.saveSnapshot(
                            state = saved,
                            label = "Auto-Checkpoint",
                            autoThrottleMinutes = 30L,
                        )
                        snapshots = repository.listSnapshots()
                        ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
                    },
                    onExportBackup = {
                        exportLauncher.launch("frontier-activities-backup-${LocalDate.now()}.json")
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
                        appState = repository.resetToBaseline()
                        localEditNonce += 1
                        ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
                        statusBanner = "Reset to clean Hawk Mountain Council baseline"
                    },
                    snapshots = snapshots,
                    onSaveSnapshot = { label ->
                        repository.saveSnapshot(appState, label, autoThrottleMinutes = 0L)
                        snapshots = repository.listSnapshots()
                        statusBanner = "Saved offline vault checkpoint"
                    },
                    onRestoreSnapshot = { slot ->
                        runCatching {
                            val restored = ActivitiesSeedAndCodec.decodeFromJson(slot.json)
                            undoStack.add(0, appState)
                            if (undoStack.size > 8) undoStack.removeAt(undoStack.lastIndex)
                            appState = repository.saveState(restored)
                            localEditNonce += 1
                            ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
                            statusBanner = "Restored checkpoint: ${slot.label}"
                        }
                    },
                    externalToast = statusBanner,
                    onClearExternalToast = { statusBanner = null },
                )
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
        else -> null
    }
}
