package com.chadgeist.frontieractivities.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.util.DeviceGoogleCalendar
import com.chadgeist.frontieractivities.util.ExternalCalendarEvent
import com.chadgeist.frontieractivities.util.GoogleCalendarSyncHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GoogleCalendarSyncDialog(
    state: ActivitiesHubState,
    defaultTrack: String = ActivityTrack.CUB_SCOUTS,
    onDismiss: () -> Unit,
    onApplySyncedState: (ActivitiesHubState, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("PIXEL_GCAL") } // PIXEL_GCAL or ICS_IMPORT
    var hasPermission by remember {
        mutableStateOf(GoogleCalendarSyncHelper.hasReadCalendarPermission(context))
    }
    var calendars by remember { mutableStateOf<List<DeviceGoogleCalendar>>(emptyList()) }
    var selectedCalIds by remember {
        mutableStateOf(GoogleCalendarSyncHelper.getSavedCalendarIds(context))
    }
    var keywordFilter by remember {
        mutableStateOf(GoogleCalendarSyncHelper.getSavedKeywordFilter(context))
    }
    var autoSyncOnLaunch by remember {
        mutableStateOf(GoogleCalendarSyncHelper.isAutoSyncEnabled(context))
    }
    var fetchedEvents by remember { mutableStateOf<List<ExternalCalendarEvent>>(emptyList()) }
    var checkedEventUids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var trackOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var icsPasteRaw by remember { mutableStateOf("") }
    var statusNote by remember { mutableStateOf("") }
    var isQuerying by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    fun defaultCheckedSetFor(events: List<ExternalCalendarEvent>, kw: String): Set<String> {
        if (events.isEmpty()) return emptySet()
        if (kw.isNotBlank() || events.size <= 15) return events.map { it.uid }.toSet()
        val scoutingMatches = events.filter { GoogleCalendarSyncHelper.isLikelyScoutingEvent(it) }
        return if (scoutingMatches.isNotEmpty()) {
            scoutingMatches.map { it.uid }.toSet()
        } else {
            emptySet()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (!granted) {
            statusNote = "Calendar permission is required to read your Pixel Google Calendar, or use .ics Import."
        }
    }

    val icsFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isQuerying = true
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()
                            ?.use { it.readText() }
                            .orEmpty()
                        raw to GoogleCalendarSyncHelper.parseIcsEvents(raw, fallbackTrack = defaultTrack)
                    }
                }
                isQuerying = false
                loaded.onSuccess { (text, parsed) ->
                    icsPasteRaw = text
                    fetchedEvents = parsed
                    checkedEventUids = defaultCheckedSetFor(parsed, keywordFilter)
                    statusNote = "Loaded ${parsed.size} event(s) from .ics calendar file."
                }.onFailure {
                    statusNote = "Could not read selected .ics file."
                }
            }
        }
    }

    // Load calendars & events strictly on Dispatchers.IO with 220ms keyword debounce
    LaunchedEffect(hasPermission, mode, selectedCalIds, keywordFilter, refreshNonce) {
        if (mode == "PIXEL_GCAL") {
            if (!hasPermission) return@LaunchedEffect
            if (keywordFilter.isNotBlank()) {
                delay(220L)
            }
            isQuerying = true
            val result = withContext(Dispatchers.IO) {
                val cals = GoogleCalendarSyncHelper.listDeviceCalendars(context)
                val validIds = selectedCalIds.intersect(cals.map { it.id }.toSet())
                    .ifEmpty {
                        val primaryGoogle = cals.firstOrNull { it.accountType == "com.google" && it.isPrimary }
                            ?: cals.firstOrNull { it.accountType == "com.google" }
                            ?: cals.firstOrNull()
                        if (primaryGoogle != null) setOf(primaryGoogle.id) else emptySet()
                    }
                GoogleCalendarSyncHelper.setSavedCalendarIds(context, validIds)
                GoogleCalendarSyncHelper.setSavedKeywordFilter(context, keywordFilter)
                val evs = GoogleCalendarSyncHelper.queryCalendarEvents(
                    context = context,
                    calendarIds = validIds,
                    keywordFilter = keywordFilter,
                    fallbackTrack = defaultTrack,
                    maxEvents = 200,
                    routing = state.orgCalendarRouting,
                )
                Triple(cals, validIds, evs)
            }
            isQuerying = false
            val (cals, activeIds, evs) = result
            calendars = cals
            if (activeIds != selectedCalIds) {
                selectedCalIds = activeIds
            }
            fetchedEvents = evs
            val defChecked = defaultCheckedSetFor(evs, keywordFilter)
            checkedEventUids = defChecked
            statusNote = when {
                cals.isEmpty() -> "No Google Calendars found on this Pixel yet."
                evs.isEmpty() -> "No matching events in selected calendar(s)."
                defChecked.size in 1 until evs.size ->
                    "Found ${evs.size} event(s) • auto-selected ${defChecked.size} Scouting event(s)."
                else -> "Found ${evs.size} event(s) across ${activeIds.size} calendar(s)."
            }
        } else {
            if (icsPasteRaw.isBlank()) {
                fetchedEvents = emptyList()
                checkedEventUids = emptySet()
            } else {
                delay(180L)
                isQuerying = true
                val parsed = withContext(Dispatchers.IO) {
                    GoogleCalendarSyncHelper.parseIcsEvents(icsPasteRaw, defaultTrack)
                }
                isQuerying = false
                fetchedEvents = parsed
                checkedEventUids = defaultCheckedSetFor(parsed, "")
                statusNote = "Parsed ${parsed.size} event(s) from .ics feed."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = Copper400)
                Text("Sync from Google Calendar")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == "PIXEL_GCAL",
                        onClick = { mode = "PIXEL_GCAL" },
                        label = { Text("Pixel Google Calendar") },
                    )
                    FilterChip(
                        selected = mode == "ICS_IMPORT",
                        onClick = { mode = "ICS_IMPORT" },
                        label = { Text(".ics File / Feed") },
                    )
                }

                if (isQuerying) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (mode == "PIXEL_GCAL") {
                    if (!hasPermission) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Connect your Pixel's signed-in Google Calendar",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Reads your Google Calendar directly on-device (read-only) so only events you choose are synced into Frontier Activities Hub.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.READ_CALENDAR) },
                                ) {
                                    Text("Allow Google Calendar Access")
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "1. Select Google Calendar(s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Copper400,
                        )
                        if (calendars.isEmpty() && !isQuerying) {
                            Text(
                                text = "No synced Google Calendars detected on device. Ensure Google Calendar is signed in on your Pixel or use the .ics tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (calendars.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 112.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                calendars.forEach { cal ->
                                    val checked = cal.id in selectedCalIds
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedCalIds =
                                                    if (checked) selectedCalIds - cal.id else selectedCalIds + cal.id
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { isChecked ->
                                                    selectedCalIds =
                                                        if (isChecked) selectedCalIds + cal.id else selectedCalIds - cal.id
                                                },
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cal.displayName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (cal.accountName.isNotBlank()) {
                                                    Text(
                                                        text = cal.accountName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = keywordFilter,
                                onValueChange = { keywordFilter = it },
                                label = { Text("Filter (e.g. Scout, Frontier, Derby)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { refreshNonce += 1 }) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Calendar")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-sync Scouting events on launch",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Runs in background without re-adding deleted events",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = autoSyncOnLaunch,
                                onCheckedChange = {
                                    autoSyncOnLaunch = it
                                    GoogleCalendarSyncHelper.setAutoSyncEnabled(context, it)
                                    GoogleCalendarSyncHelper.setSavedCalendarIds(context, selectedCalIds)
                                    GoogleCalendarSyncHelper.setSavedKeywordFilter(context, keywordFilter)
                                },
                            )
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = { icsFileLauncher.launch("*/*") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Google Calendar .ics File")
                    }
                    OutlinedTextField(
                        value = icsPasteRaw,
                        onValueChange = { icsPasteRaw = it },
                        label = { Text("Or paste VCALENDAR / .ics content") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (statusNote.isNotBlank()) {
                    Text(
                        text = statusNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = Copper400,
                    )
                }

                if (fetchedEvents.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "2. Events (${checkedEventUids.size}/${fetchedEvents.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = Copper400,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                onClick = {
                                    checkedEventUids = fetchedEvents
                                        .filter { GoogleCalendarSyncHelper.isLikelyScoutingEvent(it) }
                                        .map { it.uid }
                                        .toSet()
                                },
                            ) {
                                Text("Scouting", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                onClick = { checkedEventUids = fetchedEvents.map { it.uid }.toSet() },
                            ) {
                                Text("All", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                onClick = { checkedEventUids = emptySet() },
                            ) {
                                Text("None", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // Virtualized LazyColumn so 200+ events never block the UI thread
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(fetchedEvents, key = { it.uid }) { ev ->
                            val isSelected = ev.uid in checkedEventUids
                            val effectiveTrack = trackOverrides[ev.uid] ?: ev.suggestedTrack
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            checkedEventUids =
                                                if (checked) checkedEventUids + ev.uid else checkedEventUids - ev.uid
                                        },
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                checkedEventUids =
                                                    if (isSelected) checkedEventUids - ev.uid else checkedEventUids + ev.uid
                                            },
                                    ) {
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = buildString {
                                                append(ev.startIsoDate)
                                                if (ev.location.isNotBlank()) append(" • ${ev.location}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    AssistChip(
                                        onClick = {
                                            val nextTrack = when (effectiveTrack) {
                                                ActivityTrack.CUB_SCOUTS -> ActivityTrack.SCOUTS_BSA
                                                ActivityTrack.SCOUTS_BSA -> ActivityTrack.DAY_CAMP
                                                else -> ActivityTrack.CUB_SCOUTS
                                            }
                                            trackOverrides = trackOverrides + (ev.uid to nextTrack)
                                        },
                                        label = {
                                            Text(
                                                when (effectiveTrack) {
                                                    ActivityTrack.SCOUTS_BSA -> "BSA ↻"
                                                    ActivityTrack.DAY_CAMP -> "Camp ↻"
                                                    else -> "Cubs ↻"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = checkedEventUids.isNotEmpty() && !isQuerying,
                onClick = {
                    val chosen = fetchedEvents
                        .filter { it.uid in checkedEventUids }
                        .map { ev ->
                            val overridden = trackOverrides[ev.uid]
                            if (overridden != null) ev.copy(suggestedTrack = overridden) else ev
                        }
                    scope.launch {
                        val (nextState, count) = withContext(Dispatchers.IO) {
                            GoogleCalendarSyncHelper.syncCalendarEventsIntoState(
                                state = state,
                                events = chosen,
                                respectTombstones = false,
                            )
                        }
                        onApplySyncedState(nextState, "Synced $count event(s) from Google Calendar")
                        onDismiss()
                    }
                },
            ) {
                Text("Sync Selected (${checkedEventUids.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun ClearAllEventsConfirmDialog(
    state: ActivitiesHubState,
    onDismiss: () -> Unit,
    onConfirmClear: (ActivitiesHubState) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear All Events?") },
        text = {
            Text(
                "This removes all ${state.activities.size} event(s) currently in Frontier Activities Hub (and records deletion tombstones so Cloud Sync won't bring them back). Moving forward, only events you add or sync from your Google Calendar will appear."
            )
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                onClick = {
                    val allDeleted = (state.deletedActivityIds + state.activities.map { it.id }).distinct()
                    onConfirmClear(
                        state.copy(
                            activities = emptyList(),
                            deletedActivityIds = allDeleted,
                        )
                    )
                    onDismiss()
                },
            ) {
                Text("Clear All Events")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
