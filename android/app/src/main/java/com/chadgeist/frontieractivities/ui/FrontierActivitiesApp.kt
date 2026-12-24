package com.chadgeist.frontieractivities.ui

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.BuildConfig
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.data.SnapshotSlot
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.network.ReleaseUpdateInfo
import com.chadgeist.frontieractivities.ui.components.*
import com.chadgeist.frontieractivities.ui.theme.Copper400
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
    canUndo: Boolean,
    onUndo: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onToggleDynamicColor: () -> Unit,
    shortcutAction: String?,
    onConsumeShortcutAction: () -> Unit,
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
    var activeTab by remember { mutableStateOf("ACTIVITIES") }
    var focusedActivityId by remember { mutableStateOf<String?>(null) }
    var openAddMemberOnLaunch by remember { mutableStateOf(false) }
    var promoInitialSection by remember { mutableStateOf<String?>(null) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showFieldToolsMenu by remember { mutableStateOf(false) }
    var localToast by remember { mutableStateOf<String?>(null) }

    val activeToast = externalToast ?: localToast
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(3400L)
            localToast = null
            onClearExternalToast()
        }
    }

    // Handle Pixel static launcher shortcuts, widget taps, and Quick Settings tiles
    LaunchedEffect(shortcutAction) {
        when (shortcutAction) {
            "com.chadgeist.frontieractivities.ACTION_HORIZON_18M" -> {
                activeTab = "ACTIVITIES"
                onConsumeShortcutAction()
            }
            "com.chadgeist.frontieractivities.ACTION_RECRUIT_TEAM" -> {
                activeTab = "TEAM"
                openAddMemberOnLaunch = true
                onConsumeShortcutAction()
            }
            "com.chadgeist.frontieractivities.ACTION_EVENT_DAY" -> {
                activeTab = "PROMO_OPS"
                promoInitialSection = "FIRST_AID"
                onConsumeShortcutAction()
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
        NavTabItem("ACTIVITIES", "Activities", Icons.Outlined.EventNote, unlocked18mCount),
        NavTabItem("TEAM", "Ad-Hoc Team", Icons.Outlined.Groups, 0),
        NavTabItem("PROMO_OPS", "Promo & Ops", Icons.Outlined.Campaign, 0),
        NavTabItem("MEETINGS", "Meetings", Icons.Outlined.Assignment, openActionsCount),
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
                                        text = {
                                            val modeLabel = when (themeMode) {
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
                    ) {
                        when (activeTab) {
                            "ACTIVITIES" -> ActivitiesTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = { localToast = it },
                                focusedActivityId = focusedActivityId,
                                onSelectActivity = { focusedActivityId = it },
                            )

                            "TEAM" -> TeamTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = { localToast = it },
                                openAddMemberOnLaunch = openAddMemberOnLaunch,
                                onConsumeAddMemberLaunch = { openAddMemberOnLaunch = false },
                            )

                            "PROMO_OPS" -> PromoAndOpsTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = { localToast = it },
                                initialSection = promoInitialSection,
                                onConsumeInitialSection = { promoInitialSection = null },
                            )

                            "MEETINGS" -> MeetingsAndReportsTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = { localToast = it },
                            )
                        }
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

    // Quick-Jump Search Dialog
    if (showSearchDialog) {
        var query by remember { mutableStateOf("") }
        val q = query.trim().lowercase()
        val matchActs = remember(state.activities, q) {
            if (q.isBlank()) state.activities.take(5)
            else state.activities.filter {
                it.title.lowercase().contains(q) || it.venue.lowercase().contains(q)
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
            title = { Text("Quick Jump") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search activities, team, venues...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    matchActs.take(5).forEach { act ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateState(state.copy(selectedCycleYear = act.cycleYear))
                                    activeTab = "ACTIVITIES"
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
                                    activeTab = "TEAM"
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
                onUpdateState = onUpdateState,
                onExportBackup = onExportBackup,
                onExportSanitizedTemplate = onExportSanitizedTemplate,
                onImportBackup = onImportBackup,
                onResetBaseline = onResetBaseline,
                snapshots = snapshots,
                onSaveSnapshot = onSaveSnapshot,
                onRestoreSnapshot = onRestoreSnapshot,
                onShowToast = { localToast = it },
                onClose = { showSettingsSheet = false },
            )
        }
    }
}

@Composable
private fun SettingsAndVaultSheet(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onExportBackup: () -> Unit,
    onExportSanitizedTemplate: () -> Unit,
    onImportBackup: () -> Unit,
    onResetBaseline: () -> Unit,
    snapshots: List<SnapshotSlot>,
    onSaveSnapshot: (String) -> Unit,
    onRestoreSnapshot: (SnapshotSlot) -> Unit,
    onShowToast: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var otaChecking by remember { mutableStateOf(false) }
    var otaResult by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var otaDownloadPct by remember { mutableStateOf<Int?>(null) }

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
                text = "Chair Profile, Backup & OTA Updates",
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = "Close")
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

        // GitHub Releases Pixel OTA Updater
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
                    text = "Pixel In-App GitHub Releases Updater (v${BuildConfig.VERSION_NAME})",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "Repo: ${AppUpdater.DEFAULT_REPO}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    enabled = !otaChecking && otaDownloadPct == null,
                    onClick = {
                        scope.launch {
                            otaChecking = true
                            val res = withContext(Dispatchers.IO) {
                                AppUpdater.checkLatestRelease(
                                    repoSlug = AppUpdater.getSavedRepo(context),
                                    currentVersion = BuildConfig.VERSION_NAME,
                                )
                            }
                            otaChecking = false
                            res.onSuccess { info ->
                                otaResult = info
                                if (!info.isNewer) {
                                    onShowToast("You're on the latest release (${info.tagName})")
                                }
                            }.onFailure { err ->
                                onShowToast(err.message ?: "Could not check GitHub Releases")
                            }
                        }
                    },
                ) {
                    Text(if (otaChecking) "Checking GitHub..." else "Check for Pixel APK Update")
                }

                otaResult?.let { info ->
                    if (info.isNewer && info.apkDownloadUrl.isNotBlank()) {
                        Button(
                            onClick = {
                                scope.launch {
                                    otaDownloadPct = 0
                                    val dl = withContext(Dispatchers.IO) {
                                        AppUpdater.downloadApkToCache(context, info.apkDownloadUrl) { pct ->
                                            otaDownloadPct = pct
                                        }
                                    }
                                    otaDownloadPct = null
                                    dl.onSuccess { file ->
                                        AppUpdater.promptInstallApk(context, file)
                                    }.onFailure { e ->
                                        onShowToast(e.message ?: "Download failed")
                                    }
                                }
                            },
                        ) {
                            Text(
                                otaDownloadPct?.let { "Downloading ${info.tagName} ($it%)..." }
                                    ?: "Download & Install ${info.tagName}"
                            )
                        }
                    }
                }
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
