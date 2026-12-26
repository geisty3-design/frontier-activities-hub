package com.chadgeist.frontieractivities.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.*
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.CoralUrgent
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitiesTab(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    focusedActivityId: String? = null,
    onSelectActivity: (String?) -> Unit,
    organizationScope: String = "ALL",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    var trackFilter by remember(organizationScope) {
        mutableStateOf(
            when (organizationScope) {
                "CUB_SCOUTS" -> ActivityTrack.CUB_SCOUTS
                "SCOUTS_BSA" -> ActivityTrack.SCOUTS_BSA
                "DAY_CAMP" -> ActivityTrack.DAY_CAMP
                else -> "ALL"
            }
        )
    }
    var showAddActivityDialog by remember { mutableStateOf(false) }
    var showGoogleCalendarDialog by remember { mutableStateOf(false) }
    var showClearEventsDialog by remember { mutableStateOf(false) }
    var showAddUnitDialog by remember { mutableStateOf(false) }
    var showCsvImporterDialog by remember { mutableStateOf(false) }
    var showAddVenueDialog by remember { mutableStateOf(false) }
    var venueToApply by remember { mutableStateOf<VenuePlaybook?>(null) }

    // Live NWS Weather + 100% Offline NOAA Sunset Strip State
    var selectedWxLoc by remember { mutableStateOf(ActivitiesWeatherService.LOC_FRONTIER) }
    var wxSnapshot by remember(selectedWxLoc) {
        mutableStateOf(ActivitiesWeatherService.loadCachedWeather(context, selectedWxLoc))
    }
    var wxFetching by remember { mutableStateOf(false) }
    val offlineSunset = remember(selectedWxLoc, today) {
        ActivitiesWeatherService.computeOfflineSunsetLabel(selectedWxLoc.lat, selectedWxLoc.lon, today)
    }

    LaunchedEffect(selectedWxLoc, organizationScope) {
        if ((organizationScope == "ALL" || organizationScope == "VENUES_ONLY") && wxSnapshot == null) {
            wxFetching = true
            val live = withContext(Dispatchers.IO) {
                ActivitiesWeatherService.fetchLiveNwsWeather(context, selectedWxLoc)
            }
            if (live != null) wxSnapshot = live
            wxFetching = false
        }
    }

    val availableYears = remember(state.activities, state.selectedCycleYear) {
        (state.activities.map { it.cycleYear } + state.selectedCycleYear).distinct().sorted()
    }
    val yearActivities = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }
    val filteredActivities = remember(yearActivities, trackFilter, organizationScope) {
        when (organizationScope) {
            "CUB_SCOUTS" -> yearActivities.filter { it.track == ActivityTrack.CUB_SCOUTS }
            "SCOUTS_BSA" -> yearActivities.filter { it.track == ActivityTrack.SCOUTS_BSA }
            "DAY_CAMP" -> yearActivities.filter { it.track == ActivityTrack.DAY_CAMP }
            "COUNCIL_HORIZON" -> yearActivities.filter { it.track != ActivityTrack.DAY_CAMP }
            "VENUES_ONLY", "COUNCIL_PROCUREMENT" -> emptyList()
            else -> when (trackFilter) {
                ActivityTrack.CUB_SCOUTS -> yearActivities.filter { it.track == ActivityTrack.CUB_SCOUTS }
                ActivityTrack.SCOUTS_BSA -> yearActivities.filter { it.track == ActivityTrack.SCOUTS_BSA }
                ActivityTrack.DAY_CAMP -> yearActivities.filter { it.track == ActivityTrack.DAY_CAMP }
                "NEEDS_18M" -> yearActivities.filter {
                    it.track != ActivityTrack.DAY_CAMP && it.dateLockStatus != DateLockStatus.COUNCIL_LOCKED
                }
                else -> yearActivities
            }
        }
    }

    val districtTrackAll = state.activities.filter { it.track != ActivityTrack.DAY_CAMP }
    val lockedAll = districtTrackAll.count { it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED }
    val confirmedMembers = state.teamMembers.count {
        it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
    }
    val nextScheduled = state.activities
        .mapNotNull { act ->
            ActivitiesDomainLogic.parseIsoDate(act.targetDate)?.let { d -> act to d }
        }
        .filter { !it.second.isBefore(today) }
        .minByOrNull { it.second }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (organizationScope == "ALL") {
            PhotographicStageCard(
                photoResId = R.drawable.photo_frontier_ridge,
                eyebrow = "${state.profile.districtName} • ${state.profile.councilName}",
                title = "Yearly Activities & 18-Month Horizon",
                subtitle = nextScheduled?.let { "Next locked date: ${it.first.title} (${it.first.targetDate})" }
                    ?: "Cubs (Fall, Pinewood Derby, Spring) • Scouts BSA First Aid Meet • Day Camp Support",
                stats = listOf(
                    "Cycle" to "${state.selectedCycleYear}",
                    "18m Locks" to "$lockedAll/${districtTrackAll.size}",
                    "Team Confirmed" to "$confirmedMembers",
                    "Frontier Units" to "${state.frontierUnits.size}",
                ),
            )
        }

        // Live NWS Event-Day Weather, Wind-Chill & Offline NOAA Sunset Strip
        if (organizationScope == "ALL" || organizationScope == "VENUES_ONLY") {
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = wxSnapshot?.let {
                                "${it.temperatureF}°F (Feels ${it.windChillF}°F) • ${it.shortForecast}"
                            } ?: "Offline Astronomical Sunset: $offlineSunset",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = wxSnapshot?.let {
                                "Wind ${it.windLabel} • Sunset ${it.sunsetLabel}"
                            } ?: "Tap Refresh on cell/Wi-Fi for live NWS forecast & alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        enabled = !wxFetching,
                        onClick = {
                            scope.launch {
                                wxFetching = true
                                val live = withContext(Dispatchers.IO) {
                                    ActivitiesWeatherService.fetchLiveNwsWeather(context, selectedWxLoc)
                                }
                                wxFetching = false
                                if (live != null) {
                                    wxSnapshot = live
                                    onShowToast("Updated NWS forecast for ${selectedWxLoc.shortName}")
                                } else {
                                    onShowToast("Offline — showing NOAA sunset ($offlineSunset)")
                                }
                            }
                        },
                    ) {
                        Text(if (wxFetching) "..." else "NWS")
                    }
                }

                if (!wxSnapshot?.activeAlert.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "⚠️ NWS Alert: ${wxSnapshot?.activeAlert}",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ActivitiesWeatherService.ALL_LOCATIONS.forEach { loc ->
                        FilterChip(
                            selected = selectedWxLoc.id == loc.id,
                            onClick = { selectedWxLoc = loc },
                            label = { Text(loc.shortName) },
                        )
                    }
                }
            }
        }

        // Cycle Year Switcher + 1-Tap Seed Next (+18m) Cycle Year + Multi-Event .ics Export
        if (organizationScope == "ALL" || organizationScope == "COUNCIL_HORIZON") {
            BentoCard {
                SectionHeaderRow(
                    title = "18-Month Council Date-Lock Radar",
                    subtitle = "Select dates via Council Activities Committee at least 18 months prior to each event.",
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    availableYears.forEach { yr ->
                        FilterChip(
                            selected = state.selectedCycleYear == yr,
                            onClick = { onUpdateState(state.copy(selectedCycleYear = yr)) },
                            label = { Text("$yr Cycle", fontWeight = FontWeight.Bold) },
                        )
                    }
                    val nextYr = (availableYears.maxOrNull() ?: 2027) + 1
                    AssistChip(
                        onClick = {
                            onUpdateState(state.copy(selectedCycleYear = nextYr))
                            onShowToast("Switched to $nextYr cycle — add or sync your Google Calendar events")
                        },
                        label = { Text("+ Plan $nextYr (18m+)") },
                        leadingIcon = {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    )
                }

                val earliest18mDate = remember(today) { today.plusMonths(18) }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "18-Month Target Horizon: $earliest18mDate+",
                            style = MaterialTheme.typography.titleSmall,
                            color = Copper400,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { showGoogleCalendarDialog = true },
                            ) {
                                Text("📅 Sync Google Calendar")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val proposal = ActivitiesDomainLogic.buildCouncilActivitiesCommitteeReport(state, today)
                                    FieldIntents.copyToClipboard(context, "Council 18m Date Proposal", proposal)
                                    onShowToast("Copied 18-month date sheet for Council Activities Committee")
                                },
                            ) {
                                Text("Copy 18m Sheet")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val scheduledCount = state.activities.count { it.targetDate.isNotBlank() }
                                    if (scheduledCount == 0) {
                                        onShowToast("Set at least 1 event Target Date first to export .ics feed")
                                    } else {
                                        FieldIntents.shareMultiEventDistrictIcs(
                                            context = context,
                                            activities = state.activities,
                                            districtName = state.profile.districtName,
                                        ).onFailure { onShowToast("Could not export .ics feed") }
                                    }
                                },
                            ) {
                                Text("Export .ics")
                            }
                        }
                    }
                }
            }
        }

        // Organization-scoped quick action bar or full track filter bar
        if (organizationScope == "CUB_SCOUTS" || organizationScope == "SCOUTS_BSA" || organizationScope == "DAY_CAMP") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when (organizationScope) {
                        "CUB_SCOUTS" -> "${state.selectedCycleYear} Cub Scout Activities (${filteredActivities.size})"
                        "SCOUTS_BSA" -> "${state.selectedCycleYear} Scouts BSA Activities (${filteredActivities.size})"
                        else -> "${state.selectedCycleYear} District Day Camp Activities (${filteredActivities.size})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AssistChip(
                        onClick = { showGoogleCalendarDialog = true },
                        label = { Text("📅 Sync Google Calendar") },
                    )
                    AssistChip(
                        onClick = { showAddActivityDialog = true },
                        label = { Text("+ Add Event") },
                    )
                    AssistChip(
                        onClick = { showCsvImporterDialog = true },
                        label = { Text("Import CSV") },
                    )
                    if (state.activities.isNotEmpty()) {
                        AssistChip(
                            onClick = { showClearEventsDialog = true },
                            label = { Text("Clear All") },
                        )
                    }
                }
            }
        } else if (organizationScope == "ALL") {
            // Track filter pills + Sync Google Calendar + Add custom activity
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val filters = listOf(
                    "ALL" to "All (${yearActivities.size})",
                    ActivityTrack.CUB_SCOUTS to "Cubs (${yearActivities.count { it.track == ActivityTrack.CUB_SCOUTS }})",
                    ActivityTrack.SCOUTS_BSA to "Scouts BSA (${yearActivities.count { it.track == ActivityTrack.SCOUTS_BSA }})",
                    ActivityTrack.DAY_CAMP to "Day Camp",
                    "NEEDS_18M" to "Needs Lock",
                )
                filters.forEach { (key, label) ->
                    FilterChip(
                        selected = trackFilter == key,
                        onClick = { trackFilter = key },
                        label = { Text(label) },
                    )
                }
                AssistChip(
                    onClick = { showGoogleCalendarDialog = true },
                    label = { Text("📅 Sync GCal") },
                )
                AssistChip(
                    onClick = { showAddActivityDialog = true },
                    label = { Text("+ Add Event") },
                )
                if (state.activities.isNotEmpty()) {
                    AssistChip(
                        onClick = { showClearEventsDialog = true },
                        label = { Text("Clear All") },
                    )
                }
            }
        }

        // Clean User-Only Empty State Card when no events have been added or synced yet
        if (filteredActivities.isEmpty() && organizationScope !in setOf("VENUES_ONLY", "COUNCIL_PROCUREMENT")) {
            BentoCard {
                Text(
                    text = "No events in this section yet (${state.selectedCycleYear})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Moving forward, Frontier Activities Hub only holds events that you personally enter or sync in from your Google Calendar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(onClick = { showGoogleCalendarDialog = true }) {
                        Text("📅 Sync Google Calendar")
                    }
                    FilledTonalButton(onClick = { showAddActivityDialog = true }) {
                        Text("+ Add Event")
                    }
                }
            }
        }

        // Activity cards (automatically scoped to active organization, windowed for instant 120Hz frame time)
        var visibleActivityLimit by remember(organizationScope, trackFilter, state.selectedCycleYear) {
            mutableIntStateOf(25)
        }
        filteredActivities.take(visibleActivityLimit).forEach { activity ->
            val horizon = ActivitiesDomainLogic.evaluateEighteenMonthRule(activity, today)
            val doneTasks = activity.checklist.count { it.done }
            val totalTasks = activity.checklist.size.coerceAtLeast(1)
            val leadName = state.teamMembers.firstOrNull { it.id == activity.leadMemberId }?.name
                ?.takeIf { it.isNotBlank() }
            val regUnitsCount = activity.unitParticipation.values.count {
                it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
            }
            val dueGate = ActivitiesDomainLogic.computeAutoMilestones(activity, today)
                .firstOrNull { !it.isSatisfied }

            BentoCard(
                modifier = Modifier.clickable { onSelectActivity(activity.id) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(
                                label = ActivityTrack.label(activity.track),
                                tone = HorizonVerdictTone.NEUTRAL,
                            )
                            StatusPill(
                                label = horizon.badge,
                                tone = horizon.tone,
                            )
                        }
                        Text(
                            text = activity.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = buildString {
                                append("${activity.seasonLabel} ${activity.cycleYear}")
                                append(" • ")
                                append(activity.targetDate.ifBlank { "No Date Set" })
                                if (activity.venue.isNotBlank()) {
                                    append(" • ${activity.venue}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = buildString {
                                append(if (leadName != null) "Lead: $leadName" else "Lead: Unassigned")
                                append(" • $regUnitsCount Units Reg")
                                append(" • ${PromoStage.label(activity.promoStage)}")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (leadName != null) EmeraldAccent else Copper400,
                        )
                        if (dueGate != null) {
                            Text(
                                text = "Next Gate: ${dueGate.label} (${dueGate.dueDate})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (dueGate.isPastDue) CoralUrgent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    VisualRingGauge(
                        progress = doneTasks.toFloat() / totalTasks.toFloat(),
                        centerLabel = "${activity.checklist.count { it.done }}/${activity.checklist.size}",
                        caption = "Playbook",
                        size = 58.dp,
                    )
                }
            }
        }

        if (filteredActivities.size > visibleActivityLimit) {
            FilledTonalButton(
                onClick = { visibleActivityLimit += 25 },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Show More Events (${filteredActivities.size - visibleActivityLimit} remaining)")
            }
        }

        // Organization-Scoped Frontier Unit Participation Matrix (Packs in Cub Scouts • Troops in Scouts BSA)
        if (organizationScope == "ALL" || organizationScope == "CUB_SCOUTS" || organizationScope == "SCOUTS_BSA") {
            val scopedUnits = remember(state.frontierUnits, organizationScope) {
                when (organizationScope) {
                    "CUB_SCOUTS" -> state.frontierUnits.filter {
                        it.unitType.equals("PACK", ignoreCase = true) || it.unitLabel.startsWith("Pack", ignoreCase = true)
                    }
                    "SCOUTS_BSA" -> state.frontierUnits.filter {
                        it.unitType.equals("TROOP", ignoreCase = true) || it.unitLabel.startsWith("Troop", ignoreCase = true)
                    }
                    else -> state.frontierUnits
                }
            }
            val scopedTargetActs = if (organizationScope == "ALL") yearActivities else filteredActivities
            val matrixTitle = when (organizationScope) {
                "CUB_SCOUTS" -> "Frontier Cub Scout Packs Participation (${state.selectedCycleYear})"
                "SCOUTS_BSA" -> "Frontier Scouts BSA Troops Participation (${state.selectedCycleYear})"
                else -> "Frontier Unit Participation Matrix (${state.selectedCycleYear})"
            }
            val matrixSub = when (organizationScope) {
                "CUB_SCOUTS" -> "Track which Frontier Packs are registered across your 3 yearly Cub Scout events."
                "SCOUTS_BSA" -> "Track which Frontier Troops are registered for the Fall First Aid Meet & Klondike/Camporee."
                else -> "See which Packs & Troops are active across yearly events so no unit gets left behind."
            }

            BentoCard {
                SectionHeaderRow(
                    title = matrixTitle,
                    subtitle = matrixSub,
                    trailing = {
                        AssistChip(
                            onClick = { showAddUnitDialog = true },
                            label = {
                                Text(
                                    when (organizationScope) {
                                        "CUB_SCOUTS" -> "+ Pack"
                                        "SCOUTS_BSA" -> "+ Troop"
                                        else -> "+ Unit"
                                    }
                                )
                            },
                        )
                    },
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    scopedUnits.forEach { unit ->
                        val attendedCount = scopedTargetActs.count { act ->
                            val st = act.unitParticipation[unit.id] ?: UnitParticipationStage.NONE
                            st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
                        }
                        val verbalCount = scopedTargetActs.count { act ->
                            (act.unitParticipation[unit.id] ?: UnitParticipationStage.NONE) == UnitParticipationStage.VERBAL_RT
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(unit.unitLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "$attendedCount Reg • $verbalCount Verbal",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (attendedCount > 0) EmeraldAccent else Copper400,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hawk Mountain & Frontier Venue Playbook Directory + Interactive Tactical Site-Map Pinboard
        var activeSiteMapVenue by remember { mutableStateOf<VenuePlaybook?>(null) }
        var showAddProcurementDialog by remember { mutableStateOf(false) }

        if (organizationScope == "ALL" || organizationScope == "VENUES_ONLY") {
            BentoCard {
                SectionHeaderRow(
                    title = "Hawk Mountain & Frontier Venue Playbooks",
                    subtitle = "Pre-vetted camps, halls & gyms with Tactical Site-Map Pinboard, COI notes & 1-tap apply.",
                    trailing = {
                        AssistChip(
                            onClick = { showAddVenueDialog = true },
                            label = { Text("+ Venue") },
                        )
                    },
                )

                val venues = state.venueDirectory.ifEmpty { V300FieldSuite.defaultFrontierVenues() }
                venues.forEach { venue ->
                    val pinCount = state.venueMapPins.count { it.venueId == venue.id }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = venue.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${venue.address} • ${venue.capacity}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Copper400,
                            )
                            Text(
                                text = "Rain Backup: ${venue.rainBackup} • Nearest ER: ${venue.nearestEr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (venue.coiNotes.isNotBlank()) {
                                Text(
                                    text = "COI / Reservation: ${venue.coiNotes}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AssistChip(
                                    onClick = { activeSiteMapVenue = venue },
                                    label = { Text("Site Map ($pinCount)") },
                                )
                                AssistChip(
                                    onClick = { V300FieldSuite.openAddressInGoogleMaps(context, venue.address) },
                                    label = { Text("Google Maps") },
                                )
                                AssistChip(
                                    onClick = { venueToApply = venue },
                                    label = { Text("Apply to Activity") },
                                )
                            }
                            V700VenueGpsOverlayBar(
                                venue = venue,
                                focusedActivity = yearActivities.firstOrNull(),
                                venuePins = state.venueMapPins.filter { it.venueId == venue.id },
                                onShowToast = onShowToast,
                            )
                        }
                    }
                }
            }
        }

        // Module 4: Patch, Ribbon, Trophy & Scout Shop Procurement Vault (Victoria Krott ext. 1210 / Linda Preston ext. 1212)
        val procurementList = state.procurementItems
        if (organizationScope == "ALL" || organizationScope == "COUNCIL_PROCUREMENT") {
            if (organizationScope == "COUNCIL_PROCUREMENT" && yearActivities.isNotEmpty()) {
                var finActId by remember(yearActivities) { mutableStateOf(yearActivities.first().id) }
                val finAct = yearActivities.firstOrNull { it.id == finActId } ?: yearActivities.first()
                BentoCard {
                    SectionHeaderRow(
                        title = "Accounting Closeout & Offline Receipt OCR (Linda Preston ext. 1212)",
                        subtitle = "Snap event receipts offline with Pixel Camera OCR or tap an activity below to open its full Fee Calculator & Safety/Closeout Ledger.",
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        yearActivities.forEach { act ->
                            FilterChip(
                                selected = act.id == finAct.id,
                                onClick = { finActId = act.id },
                                label = { Text(act.title) },
                            )
                        }
                    }
                    V700OcrReceiptAndCloseoutRow(
                        state = state,
                        selectedActivity = finAct,
                        onUpdateState = { next ->
                            val nextSum = next.expenseLedger.filter { it.activityId == finAct.id }.sumOf { it.amount }
                            onUpdateState(
                                next.copy(
                                    activities = next.activities.map { a ->
                                        if (a.id == finAct.id) a.copy(budgetExpenses = nextSum) else a
                                    }
                                )
                            )
                        },
                        onShowToast = onShowToast,
                    )
                    val actLedger = state.expenseLedger.filter { it.activityId == finAct.id }
                    if (actLedger.isEmpty()) {
                        Text(
                            text = "No receipts logged yet for ${finAct.title}. Tap '📷 Scan Receipt (Offline OCR)' above or open the activity playbook.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        actLedger.forEach { e ->
                            val amtFmt = "$%.2f".format(e.amount)
                            Text(
                                text = "• ${e.date} | ${e.category} | $amtFmt — ${e.description} (${if (e.reimbursed) "Paid ✓" else e.payee})",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    OutlinedButton(onClick = { onSelectActivity(finAct.id) }) {
                        Text("Open ${finAct.title} Playbook, Abby DE PDF & Safety Log")
                    }
                }
            }

        BentoCard {
            SectionHeaderRow(
                title = "Patch, Ribbon & Scout Shop Procurement Vault",
                subtitle = "Track -45d patch specs, tote carryover inventory & 1-Page Scout Shop Order PDF (ext. 1210).",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (procurementList.isNotEmpty()) {
                            AssistChip(
                                onClick = {
                                    val body = V400CommandSuite.buildScoutShopProcurementPdfBody(
                                        items = procurementList,
                                        profile = state.profile,
                                        cycleYear = state.selectedCycleYear,
                                    )
                                    PdfExporter.shareOnePageBriefPdf(
                                        context = context,
                                        fileNameStem = "frontier-procurement-order-${state.selectedCycleYear}",
                                        eyebrow = "Beaver Family Service Center • (610) 926-3406",
                                        headline = "Patches, Ribbons & Trophies Order",
                                        subhead = "Victoria Krott (Scout Shop, ext. 1210) • Linda Preston (Acct, ext. 1212)",
                                        bodyText = body,
                                    ).onFailure { onShowToast("Could not export Procurement PDF") }
                                },
                                label = { Text("Order PDF") },
                            )
                        }
                        AssistChip(
                            onClick = { showAddProcurementDialog = true },
                            label = { Text("+ Item") },
                        )
                    }
                },
            )

            if (procurementList.isEmpty()) {
                Text(
                    text = "No procurement items added yet — tap '+ Item' when you're ready to track patches, ribbons, or trophies.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            procurementList.forEach { item ->
                val tone = when (item.status) {
                    ProcurementStatus.IN_TOTE, ProcurementStatus.ORDERED -> HorizonVerdictTone.GOOD
                    ProcurementStatus.QUOTED -> HorizonVerdictTone.WARN
                    else -> HorizonVerdictTone.NEUTRAL
                }
                var costDraft by remember(item.id, item.unitCost) {
                    mutableStateOf(if (item.unitCost == 0.0) "" else item.unitCost.toString())
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = item.formatSummarySubtitle(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Copper400,
                                )
                            }
                            StatusPill(
                                label = ProcurementStatus.label(item.status),
                                tone = tone,
                                onClick = {
                                    val nextSt = ProcurementStatus.next(item.status)
                                    onUpdateState(
                                        state.copy(
                                            procurementItems = procurementList.map {
                                                if (it.id == item.id) it.copy(status = nextSt) else it
                                            }
                                        )
                                    )
                                },
                            )
                        }
                        CounterRow(
                            label = "Total Needed for Event",
                            value = item.neededQuantity,
                            onChange = { nextNeed ->
                                onUpdateState(
                                    state.copy(
                                        procurementItems = procurementList.map {
                                            if (it.id == item.id) it.copy(neededQuantity = nextNeed.coerceAtLeast(0)) else it
                                        }
                                    )
                                )
                            },
                        )
                        CounterRow(
                            label = "Leftover Carryover Already in Tote",
                            value = item.onHandCarryover,
                            onChange = { nextCarry ->
                                onUpdateState(
                                    state.copy(
                                        procurementItems = procurementList.map {
                                            if (it.id == item.id) it.copy(onHandCarryover = nextCarry.coerceAtLeast(0)) else it
                                        }
                                    )
                                )
                            },
                        )
                        OutlinedTextField(
                            value = costDraft,
                            onValueChange = { raw ->
                                costDraft = raw
                                onUpdateState(
                                    state.copy(
                                        procurementItems = procurementList.map {
                                            if (it.id == item.id) it.copy(unitCost = raw.toDoubleOrNull() ?: 0.0) else it
                                        }
                                    )
                                )
                            },
                            label = { Text("Unit Cost ($) — Net Order ${item.netToOrder} pcs") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        }

        // Interactive Venue Tactical Site-Map Pinboard Dialog
        if (activeSiteMapVenue != null) {
            val venue = activeSiteMapVenue!!
            val pinsForVenue = state.venueMapPins.filter { it.venueId == venue.id }
            var newPinLabel by remember { mutableStateOf("") }
            var newPinCat by remember { mutableStateOf("STATION") }

            AlertDialog(
                onDismissRequest = { activeSiteMapVenue = null },
                title = { Text("Site Map: ${venue.name}") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Type a pin label below, then tap anywhere on the tactical map to place HQ, EMT, Track, Parking, or Station pins. Embedded automatically on Volunteer Station PDFs!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = newPinLabel,
                            onValueChange = { newPinLabel = it },
                            label = { Text("New Pin Label (tap map to drop)") },
                            placeholder = { Text("Station 4: Splinting Bay") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("HQ", "MEDICAL", "STATION", "TRACK", "PARKING", "SHELTER").forEach { cat ->
                                FilterChip(
                                    selected = newPinCat == cat,
                                    onClick = { newPinCat = cat },
                                    label = { Text(cat) },
                                )
                            }
                        }

                        androidx.compose.foundation.Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .let { base ->
                                    base.then(
                                        androidx.compose.ui.Modifier.pointerInputSiteMap { xFrac, yFrac ->
                                            val lbl = newPinLabel.trim().ifBlank { "$newPinCat ${pinsForVenue.size + 1}" }
                                            val created = VenueMapPin(
                                                id = "pin-${System.currentTimeMillis()}",
                                                venueId = venue.id,
                                                label = lbl,
                                                category = newPinCat,
                                                xPct = xFrac.coerceIn(0.06f, 0.94f),
                                                yPct = yFrac.coerceIn(0.08f, 0.92f),
                                            )
                                            onUpdateState(state.copy(venueMapPins = state.venueMapPins + created))
                                            newPinLabel = ""
                                            onShowToast("Dropped pin: $lbl")
                                        }
                                    )
                                },
                        ) {
                            drawRect(androidx.compose.ui.graphics.Color(0xFF0E252D))
                            for (gx in 1..4) {
                                val x = size.width * gx / 5f
                                drawLine(
                                    color = androidx.compose.ui.graphics.Color(0xFF1F4452),
                                    start = androidx.compose.ui.geometry.Offset(x, 0f),
                                    end = androidx.compose.ui.geometry.Offset(x, size.height),
                                    strokeWidth = 1.5f,
                                )
                            }
                            for (gy in 1..2) {
                                val y = size.height * gy / 3f
                                drawLine(
                                    color = androidx.compose.ui.graphics.Color(0xFF1F4452),
                                    start = androidx.compose.ui.geometry.Offset(0f, y),
                                    end = androidx.compose.ui.geometry.Offset(size.width, y),
                                    strokeWidth = 1.5f,
                                )
                            }
                            pinsForVenue.forEach { pin ->
                                val px = size.width * pin.xPct
                                val py = size.height * pin.yPct
                                val dotColor = when (pin.category) {
                                    "HQ" -> androidx.compose.ui.graphics.Color(0xFFF59E0B)
                                    "MEDICAL" -> androidx.compose.ui.graphics.Color(0xFFEF4444)
                                    "TRACK" -> androidx.compose.ui.graphics.Color(0xFF10B981)
                                    else -> androidx.compose.ui.graphics.Color(0xFF38BDF8)
                                }
                                drawCircle(color = dotColor, radius = 8.dp.toPx(), center = androidx.compose.ui.geometry.Offset(px, py))
                            }
                        }

                        pinsForVenue.forEach { pin ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "[${pin.category}] ${pin.label} (${(pin.xPct * 100).toInt()}%, ${(pin.yPct * 100).toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(venueMapPins = state.venueMapPins.filterNot { it.id == pin.id })
                                        )
                                    },
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Delete Pin", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val body = buildString {
                                append("VENUE PLAYBOOK & STATION LOGISTICS\n")
                                append("• Address: ${venue.address}\n")
                                append("• Capacity: ${venue.capacity}\n")
                                append("• Rain Backup: ${venue.rainBackup}\n")
                                append("• COI & Reservations: ${venue.coiNotes}\n")
                                append("• Nearest Hospital / ER: ${venue.nearestEr}\n\n")
                                append("PINNED TACTICAL STATIONS (${pinsForVenue.size})\n")
                                pinsForVenue.forEach { p ->
                                    append("• [${p.category}] ${p.label}\n")
                                }
                            }
                            PdfExporter.shareOnePageBriefPdf(
                                context = context,
                                fileNameStem = "venue-sitemap-${venue.id}",
                                eyebrow = "Frontier District • Tactical Venue Map",
                                headline = venue.name,
                                subhead = venue.address,
                                bodyText = body,
                                siteMapTitle = venue.name,
                                siteMapPins = pinsForVenue,
                            ).onFailure { onShowToast("Could not export Site-Map PDF") }
                        },
                    ) {
                        Text("1-Page Site-Map PDF")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeSiteMapVenue = null }) { Text("Done") }
                },
            )
        }

        if (showAddProcurementDialog) {
            var pTitle by remember { mutableStateOf("") }
            var pSpec by remember { mutableStateOf("3.0\" embroidered patch • -45d cutoff") }
            var pNeed by remember { mutableIntStateOf(60) }
            AlertDialog(
                onDismissRequest = { showAddProcurementDialog = false },
                title = { Text("Add Patch / Ribbon / Trophy Spec") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = pTitle, onValueChange = { pTitle = it }, label = { Text("Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = pSpec, onValueChange = { pSpec = it }, label = { Text("Artwork / Ribbon Spec") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        CounterRow("Quantity Needed", pNeed) { pNeed = it.coerceAtLeast(1) }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = pTitle.isNotBlank(),
                        onClick = {
                            val added = ProcurementItem(
                                id = "proc-${System.currentTimeMillis()}",
                                title = pTitle.trim(),
                                activityCategory = "CUSTOM",
                                specNotes = pSpec.trim(),
                                neededQuantity = pNeed,
                            )
                            onUpdateState(state.copy(procurementItems = procurementList + added))
                            showAddProcurementDialog = false
                            onShowToast("Added ${added.title} to Procurement Vault")
                        },
                    ) {
                        Text("Add")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddProcurementDialog = false }) { Text("Cancel") }
                },
            )
        }
    }

    // Zero-PII Black Pug / Tentaroo CSV "Delta Diff" Attendance Importer Dialog (Wave 2 v10.0.0)
    if (showCsvImporterDialog) {
        val csvIoScope = rememberCoroutineScope()
        var targetActId by remember(yearActivities) {
            mutableStateOf(yearActivities.firstOrNull()?.id.orEmpty())
        }
        var rawCsvBuffer by remember { mutableStateOf("") }
        var pastedCsv by remember { mutableStateOf("") }
        var deltaReport by remember { mutableStateOf<CsvDeltaDiffReport?>(null) }

        LaunchedEffect(rawCsvBuffer, targetActId) {
            if (rawCsvBuffer.isNotBlank() && targetActId.isNotBlank()) {
                deltaReport = withContext(Dispatchers.IO) {
                    V1000CommandSuite.computeCsvDeltaDiff(state, targetActId, rawCsvBuffer)
                }
            } else {
                deltaReport = null
            }
        }

        val csvFilePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                csvIoScope.launch {
                    val loaded = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        }.getOrNull()
                    }
                    if (!loaded.isNullOrBlank()) {
                        pastedCsv = ""
                        rawCsvBuffer = loaded
                    } else {
                        onShowToast("Could not read CSV file")
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showCsvImporterDialog = false },
            title = { Text("Black Pug CSV Delta Diff Importer") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Drop a Friday-night Black Pug or Tentaroo registration CSV. Youth names, DOBs & addresses are discarded in RAM — diffs newly registered Packs/Troops, headcount jumps & new anonymous dietary flags.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        yearActivities.take(30).forEach { act ->
                            FilterChip(
                                selected = targetActId == act.id,
                                onClick = { targetActId = act.id },
                                label = { Text(act.title) },
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            csvFilePicker.launch(
                                arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("📂 Pick Fresh Registration .CSV File")
                    }
                    OutlinedTextField(
                        value = pastedCsv,
                        onValueChange = {
                            pastedCsv = it
                            rawCsvBuffer = it
                        },
                        label = { Text("Or paste CSV rows here (scrubbed in RAM)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val preview = deltaReport
                    if (preview != null) {
                        val snap = preview.snapshotToSave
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
                                    text = "Compared vs. ${preview.comparedAgainstLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val ySign = if (preview.youthDelta >= 0) "+${preview.youthDelta}" else "${preview.youthDelta}"
                                val aSign = if (preview.adultDelta >= 0) "+${preview.adultDelta}" else "${preview.adultDelta}"
                                Text(
                                    text = "${snap.units.size} Unit(s) • ${snap.youthCount} Youth ($ySign) • ${snap.adultCount} Adults ($aSign)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldAccent,
                                )
                                if (preview.newlyAddedUnits.isNotEmpty()) {
                                    Text(
                                        text = "🆕 Newly Registered: ${preview.newlyAddedUnits.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldAccent,
                                    )
                                }
                                if (preview.headcountChanges.isNotEmpty()) {
                                    Text(
                                        text = "📈 Headcount Shifts: " + preview.headcountChanges.joinToString(", ") { ch ->
                                            val dStr = if (ch.delta >= 0) "+${ch.delta}" else "${ch.delta}"
                                            "${ch.unitLabel} (${ch.previousCount}→${ch.newCount}, $dStr)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Copper400,
                                    )
                                }
                                if (preview.removedUnits.isNotEmpty()) {
                                    Text(
                                        text = "⚠️ Not in New CSV: ${preview.removedUnits.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                if (preview.newOrIncreasedDietaryFlags.isNotEmpty()) {
                                    Text(
                                        text = "🥗 New Dietary/Access Flags: " + preview.newOrIncreasedDietaryFlags.entries.joinToString(", ") { "+${it.value} ${it.key}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Copper400,
                                    )
                                } else if (snap.dietarySummary.isNotBlank()) {
                                    Text(
                                        text = "Dietary/Access Flags: ${snap.dietarySummary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Copper400,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = deltaReport != null && targetActId.isNotBlank(),
                    onClick = {
                        val rep = deltaReport ?: return@Button
                        val nextState = V1000CommandSuite.applyCsvDeltaToState(state, rep)
                        onUpdateState(nextState)
                        showCsvImporterDialog = false
                        onShowToast("Merged CSV Delta: ${rep.snapshotToSave.units.size} unit(s), ${rep.newYouthCount}Y / ${rep.newAdultCount}A (Zero PII)")
                    },
                ) {
                    Text("Merge Delta & Save Baseline")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCsvImporterDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Add Custom Venue Playbook Dialog
    if (showAddVenueDialog) {
        var vName by remember { mutableStateOf("") }
        var vAddr by remember { mutableStateOf("") }
        var vCap by remember { mutableStateOf("150+ Indoor/Outdoor") }
        var vRain by remember { mutableStateOf("Indoor Hall / Pavilions") }
        var vCoi by remember { mutableStateOf("Request HMC COI 60 days prior") }
        var vEr by remember { mutableStateOf("Tower Health Reading Hospital") }
        AlertDialog(
            onDismissRequest = { showAddVenueDialog = false },
            title = { Text("Add Frontier Venue Playbook") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = vName, onValueChange = { vName = it }, label = { Text("Venue Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vAddr, onValueChange = { vAddr = it }, label = { Text("Street Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vCap, onValueChange = { vCap = it }, label = { Text("Capacity & Power/PA") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vRain, onValueChange = { vRain = it }, label = { Text("Rain Backup Plan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vCoi, onValueChange = { vCoi = it }, label = { Text("COI / Reservation Rule") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vEr, onValueChange = { vEr = it }, label = { Text("Nearest Hospital / ER") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = vName.isNotBlank(),
                    onClick = {
                        val added = VenuePlaybook(
                            id = "ven-${System.currentTimeMillis()}",
                            name = vName.trim(),
                            address = vAddr.trim().ifBlank { "Frontier District, Berks County, PA" },
                            capacity = vCap.trim(),
                            rainBackup = vRain.trim(),
                            coiNotes = vCoi.trim(),
                            nearestEr = vEr.trim(),
                        )
                        val cur = state.venueDirectory.ifEmpty { V300FieldSuite.defaultFrontierVenues() }
                        onUpdateState(state.copy(venueDirectory = cur + added))
                        showAddVenueDialog = false
                        onShowToast("Saved ${added.name} to Venue Playbooks")
                    },
                ) {
                    Text("Save Venue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddVenueDialog = false }) { Text("Cancel") }
            },
        )
    }

    // 1-Tap Apply Venue Playbook to Activity Dialog
    if (venueToApply != null) {
        val chosenVenue = venueToApply!!
        AlertDialog(
            onDismissRequest = { venueToApply = null },
            title = { Text("Apply ${chosenVenue.name}") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (yearActivities.isEmpty()) {
                        Text(
                            text = "No events in the ${state.selectedCycleYear} cycle yet — add an event or sync from Google Calendar first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Tap an activity in the ${state.selectedCycleYear} cycle to assign ${chosenVenue.name}:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        yearActivities.take(30).forEach { act ->
                            FilledTonalButton(
                                onClick = {
                                    onUpdateState(
                                        state.copy(
                                            activities = state.activities.map {
                                                if (it.id == act.id) it.copy(venue = "${chosenVenue.name} (${chosenVenue.address})") else it
                                            }
                                        )
                                    )
                                    venueToApply = null
                                    onShowToast("Assigned ${chosenVenue.name} to ${act.title}")
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(act.title)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { venueToApply = null }) { Text("Close") }
            },
        )
    }

    // Add Frontier Unit Dialog
    if (showAddUnitDialog) {
        var unitNumber by remember { mutableStateOf("") }
        var unitType by remember(organizationScope) {
            mutableStateOf(if (organizationScope == "SCOUTS_BSA") "TROOP" else "PACK")
        }
        AlertDialog(
            onDismissRequest = { showAddUnitDialog = false },
            title = { Text("Add Frontier District Unit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = unitType == "PACK",
                            onClick = { unitType = "PACK" },
                            label = { Text("Cub Pack") },
                        )
                        FilterChip(
                            selected = unitType == "TROOP",
                            onClick = { unitType = "TROOP" },
                            label = { Text("Scouts BSA Troop") },
                        )
                    }
                    OutlinedTextField(
                        value = unitNumber,
                        onValueChange = { unitNumber = it },
                        label = { Text("Unit Label (e.g. Pack 412)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = unitNumber.isNotBlank(),
                    onClick = {
                        val prefix = if (unitType == "PACK") "Pack " else "Troop "
                        val raw = unitNumber.trim()
                        val fullLabel = if (raw.startsWith("Pack", true) || raw.startsWith("Troop", true)) raw else "$prefix$raw"
                        val created = DistrictUnitEntry(
                            id = "u-${System.currentTimeMillis()}",
                            unitLabel = fullLabel,
                            unitType = unitType,
                        )
                        onUpdateState(state.copy(frontierUnits = state.frontierUnits + created))
                        showAddUnitDialog = false
                        onShowToast("Added $fullLabel to Frontier Unit Matrix")
                    },
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUnitDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Add Event Dialog (with optional Target Date & Venue in 1 step)
    if (showAddActivityDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newTrack by remember(organizationScope) {
            mutableStateOf(
                when (organizationScope) {
                    "SCOUTS_BSA" -> ActivityTrack.SCOUTS_BSA
                    "DAY_CAMP" -> ActivityTrack.DAY_CAMP
                    else -> ActivityTrack.CUB_SCOUTS
                }
            )
        }
        var newTargetDate by remember { mutableStateOf("") }
        var newVenue by remember { mutableStateOf("") }
        var newSeason by remember { mutableStateOf("Fall") }
        AlertDialog(
            onDismissRequest = { showAddActivityDialog = false },
            title = { Text("Add Frontier Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Event Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ActivityTrack.CUB_SCOUTS to "Cubs",
                            ActivityTrack.SCOUTS_BSA to "Scouts BSA",
                            ActivityTrack.DAY_CAMP to "Day Camp",
                        ).forEach { (k, lbl) ->
                            FilterChip(
                                selected = newTrack == k,
                                onClick = { newTrack = k },
                                label = { Text(lbl) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newTargetDate,
                        onValueChange = {
                            newTargetDate = it
                            if (ActivitiesDomainLogic.parseIsoDate(it.trim()) != null) {
                                newSeason = GoogleCalendarSyncHelper.inferSeasonFromIsoDate(it.trim())
                            }
                        },
                        label = { Text("Target Date (YYYY-MM-DD, optional)") },
                        placeholder = { Text("2027-10-16") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newVenue,
                        onValueChange = { newVenue = it },
                        label = { Text("Venue / Location (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newSeason,
                        onValueChange = { newSeason = it },
                        label = { Text("Season (Fall / Winter / Spring / Summer)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newTitle.isNotBlank(),
                    onClick = {
                        val cleanDate = newTargetDate.trim()
                        val parsedDate = ActivitiesDomainLogic.parseIsoDate(cleanDate)
                        val eventYear = parsedDate?.year ?: state.selectedCycleYear
                        val created = DistrictActivity(
                            id = "custom-${System.currentTimeMillis()}",
                            title = newTitle.trim(),
                            track = newTrack,
                            categoryKey = "CUSTOM",
                            cycleYear = eventYear,
                            seasonLabel = newSeason.trim().ifBlank { "Fall" },
                            targetDate = if (parsedDate != null) cleanDate else "",
                            venue = newVenue.trim(),
                            dateLockStatus = if (newTrack == ActivityTrack.DAY_CAMP) {
                                DateLockStatus.DAY_CAMP_COUNCIL
                            } else {
                                DateLockStatus.NEEDS_DATE
                            },
                            checklist = listOf(
                                ChecklistTask("c1-${System.currentTimeMillis()}", "Submit date ≥18m ahead to Council Activities Committee"),
                                ChecklistTask("c2-${System.currentTimeMillis()}", "Assign Ad-Hoc Support Team Lead"),
                                ChecklistTask("c3-${System.currentTimeMillis()}", "Coordinate promo blurb with District Ambassador"),
                            ),
                        )
                        onUpdateState(
                            state.copy(
                                selectedCycleYear = eventYear,
                                activities = state.activities + created,
                            )
                        )
                        showAddActivityDialog = false
                        onSelectActivity(created.id)
                    },
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddActivityDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showGoogleCalendarDialog) {
        val defTrack = when (organizationScope) {
            "SCOUTS_BSA" -> ActivityTrack.SCOUTS_BSA
            "DAY_CAMP" -> ActivityTrack.DAY_CAMP
            else -> ActivityTrack.CUB_SCOUTS
        }
        GoogleCalendarSyncDialog(
            state = state,
            defaultTrack = defTrack,
            onDismiss = { showGoogleCalendarDialog = false },
            onApplySyncedState = { nextState, toastMsg ->
                onUpdateState(nextState)
                onShowToast(toastMsg)
            },
        )
    }

    if (showClearEventsDialog) {
        ClearAllEventsConfirmDialog(
            state = state,
            onDismiss = { showClearEventsDialog = false },
            onConfirmClear = { clearedState ->
                onUpdateState(clearedState)
                onSelectActivity(null)
                onShowToast("Cleared all events — ready for your events & Google Calendar sync")
            },
        )
    }

    // Activity Playbook Modal Bottom Sheet
    val selectedActivity = state.activities.firstOrNull { it.id == focusedActivityId }
    if (selectedActivity != null) {
        ModalBottomSheet(
            onDismissRequest = { onSelectActivity(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            ActivityPlaybookSheetContent(
                activity = selectedActivity,
                state = state,
                onUpdateFullState = onUpdateState,
                onUpdateActivity = { updatedAct ->
                    onUpdateState(
                        state.copy(
                            activities = state.activities.map { if (it.id == updatedAct.id) updatedAct else it }
                        )
                    )
                },
                onDeleteCustomActivity = {
                    onUpdateState(
                        state.copy(
                            activities = state.activities.filterNot { it.id == selectedActivity.id },
                            deletedActivityIds = (state.deletedActivityIds + selectedActivity.id).distinct(),
                        )
                    )
                    onSelectActivity(null)
                    onShowToast("Deleted ${selectedActivity.title}")
                },
                onShowToast = onShowToast,
                onClose = { onSelectActivity(null) },
            )
        }
    }
}

@Composable
private fun ActivityPlaybookSheetContent(
    activity: DistrictActivity,
    state: ActivitiesHubState,
    onUpdateFullState: (ActivitiesHubState) -> Unit,
    onUpdateActivity: (DistrictActivity) -> Unit,
    onDeleteCustomActivity: (() -> Unit)?,
    onShowToast: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf("OVERVIEW") }
    var editingMeta by remember { mutableStateOf(false) }
    var newChecklistText by remember { mutableStateOf("") }
    var newRosTime by remember { mutableStateOf("10:00 AM") }
    var newRosTitle by remember { mutableStateOf("") }

    val horizon = ActivitiesDomainLogic.evaluateEighteenMonthRule(activity)
    val autoGates = remember(activity) { ActivitiesDomainLogic.computeAutoMilestones(activity) }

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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${ActivityTrack.label(activity.track)} • ${activity.cycleYear}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Copper400,
                )
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = "Close")
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "OVERVIEW" to "18m & Deadlines",
                "UNITS" to "Units Board",
                "PLAYBOOK" to "Checklist & Schedule",
                "BUDGET" to "Fee Calc & Abby PDF",
                "SAFE_AAR" to "SAFE & AAR",
            ).forEach { (k, lbl) ->
                FilterChip(
                    selected = subTab == k,
                    onClick = { subTab = k },
                    label = { Text(lbl) },
                )
            }
        }

        when (subTab) {
            "OVERVIEW" -> {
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
                            StatusPill(label = horizon.badge, tone = horizon.tone)
                            TextButton(onClick = { editingMeta = !editingMeta }) {
                                Text(if (editingMeta) "Done" else "Edit Details")
                            }
                        }
                        Text(
                            text = horizon.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (activity.track != ActivityTrack.DAY_CAMP) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    DateLockStatus.NEEDS_DATE to "Date Needed",
                                    DateLockStatus.PROPOSED_TO_COUNCIL to "Proposed to Council",
                                    DateLockStatus.COUNCIL_LOCKED to "Council Locked ✓",
                                ).forEach { (st, lbl) ->
                                    FilterChip(
                                        selected = activity.dateLockStatus == st,
                                        onClick = {
                                            val subDate = if (st != DateLockStatus.NEEDS_DATE && activity.councilSubmittedDate.isBlank()) {
                                                LocalDate.now().toString()
                                            } else {
                                                activity.councilSubmittedDate
                                            }
                                            onUpdateActivity(
                                                activity.copy(
                                                    dateLockStatus = st,
                                                    councilSubmittedDate = subDate,
                                                )
                                            )
                                        },
                                        label = { Text(lbl) },
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Overnight Short-Term Camp (requires 5-Yr STCA)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = activity.isOvernightEvent,
                                onCheckedChange = { onUpdateActivity(activity.copy(isOvernightEvent = it)) },
                            )
                        }

                        if (!editingMeta) {
                            DetailReadLine("Target Date", activity.targetDate.ifBlank { "Not set yet — tap Edit Details" })
                            DetailReadLine("Venue / Camp", activity.venue.ifBlank { "Not set yet" })
                            DetailReadLine("Registration Link", activity.registrationUrl.ifBlank { "Not set yet" })
                            DetailReadLine(
                                "Scout Fee",
                                if (activity.feePerYouth > 0.0) "$%.2f".format(activity.feePerYouth) else "$0 / TBD",
                            )
                        } else {
                            var dateDraft by remember(activity.targetDate) { mutableStateOf(activity.targetDate) }
                            var venueDraft by remember(activity.venue) { mutableStateOf(activity.venue) }
                            var urlDraft by remember(activity.registrationUrl) { mutableStateOf(activity.registrationUrl) }
                            var feeDraft by remember(activity.feePerYouth) {
                                mutableStateOf(if (activity.feePerYouth == 0.0) "" else activity.feePerYouth.toString())
                            }

                            OutlinedTextField(
                                value = dateDraft,
                                onValueChange = {
                                    dateDraft = it
                                    onUpdateActivity(activity.copy(targetDate = it.trim()))
                                },
                                label = { Text("Target Date (YYYY-MM-DD)") },
                                placeholder = { Text("${activity.cycleYear}-10-16") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "${activity.cycleYear}-02-20" to "Feb (Winter)",
                                    "${activity.cycleYear}-05-01" to "May (Spring)",
                                    "${activity.cycleYear}-10-16" to "Oct (Fall)",
                                    "${activity.cycleYear}-11-06" to "Nov (Fall)",
                                ).forEach { (iso, tag) ->
                                    AssistChip(
                                        onClick = {
                                            dateDraft = iso
                                            onUpdateActivity(activity.copy(targetDate = iso))
                                        },
                                        label = { Text(tag) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = venueDraft,
                                onValueChange = {
                                    venueDraft = it
                                    onUpdateActivity(activity.copy(venue = it))
                                },
                                label = { Text("Venue / Location") },
                                placeholder = { Text("Hawk Mountain Scout Reservation / Local Hall") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.venueDirectory.ifEmpty { V300FieldSuite.defaultFrontierVenues() }.forEach { vp ->
                                    AssistChip(
                                        onClick = {
                                            val formatted = "${vp.name} (${vp.address})"
                                            venueDraft = formatted
                                            onUpdateActivity(activity.copy(venue = formatted))
                                        },
                                        label = { Text(vp.name) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = urlDraft,
                                onValueChange = {
                                    urlDraft = it
                                    onUpdateActivity(activity.copy(registrationUrl = it.trim()))
                                },
                                label = { Text("Council Registration URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = feeDraft,
                                onValueChange = {
                                    feeDraft = it
                                    onUpdateActivity(activity.copy(feePerYouth = it.toDoubleOrNull() ?: 0.0))
                                },
                                label = { Text("Fee per Youth ($)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                PdfExporter.shareEventFlyerPosterPdf(
                                    context = context,
                                    activity = activity,
                                    profile = state.profile,
                                    boardUrlOrRegUrl = activity.registrationUrl,
                                ).onFailure { onShowToast("Could not export Flyer PDF") }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("1-Page Event Flyer & Roundtable Poster PDF (w/ QR)")
                        }
                    }
                }

                // Automated -18m / -90d / -60d / -45d / -30d / -14d / -7d Countdown Gates
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Auto-Backdated Milestone Deadlines", style = MaterialTheme.typography.titleSmall)
                        if (autoGates.isEmpty()) {
                            Text(
                                text = "Set a Target Date above to auto-generate -18m, -90d, -60d, -45d, -30d, -14d & -7d deadlines.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            autoGates.forEach { gate ->
                                val tone = when {
                                    gate.isSatisfied -> HorizonVerdictTone.GOOD
                                    gate.isPastDue -> HorizonVerdictTone.URGENT
                                    gate.daysFromToday <= 14L -> HorizonVerdictTone.WARN
                                    else -> HorizonVerdictTone.NEUTRAL
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(gate.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "Due ${gate.dueDate}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusPill(
                                        label = when {
                                            gate.isSatisfied -> "Done ✓"
                                            gate.isPastDue -> "Overdue"
                                            else -> "In ${gate.daysFromToday}d"
                                        },
                                        tone = tone,
                                    )
                                }
                            }
                        }
                    }
                }

                // Assign Support Team Member Lead
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Assigned Ad-Hoc Support Team Lead", style = MaterialTheme.typography.titleSmall)
                        if (state.teamMembers.isEmpty()) {
                            Text(
                                "No Support Team members added yet — add recruits in the Ad-Hoc Team tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = activity.leadMemberId.isBlank(),
                                    onClick = { onUpdateActivity(activity.copy(leadMemberId = "")) },
                                    label = { Text("Unassigned") },
                                )
                                state.teamMembers.forEach { tm ->
                                    FilterChip(
                                        selected = activity.leadMemberId == tm.id,
                                        onClick = { onUpdateActivity(activity.copy(leadMemberId = tm.id)) },
                                        label = { Text(tm.name) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Export Playbook PDF + Pixel Google Calendar + .ics
                var showGcalPushDialog by remember { mutableStateOf(false) }

                V800PlaybookTemplateRow(
                    activity = activity,
                    onApplyUpdatedActivity = { updated, toast ->
                        onUpdateActivity(updated)
                        onShowToast(toast)
                    },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val body = buildString {
                                append("TRACK & SCHEDULE\n")
                                append("• Track: ${ActivityTrack.label(activity.track)} (${activity.seasonLabel} ${activity.cycleYear})\n")
                                append("• Date: ${activity.targetDate.ifBlank { "TBD" }} • ${horizon.badge}\n")
                                append("• Venue: ${activity.venue.ifBlank { "TBD" }}\n")
                                append("• Promo Stage: ${PromoStage.label(activity.promoStage)}\n\n")
                                append("PLAYBOOK CHECKLIST\n")
                                activity.checklist.forEach { t ->
                                    append("• [${if (t.done) "x" else " "}] ${t.title}\n")
                                }
                                append("\nEVENT-DAY RUN OF SHOW\n")
                                activity.runOfShow.forEach { b ->
                                    append("• ${b.timeLabel} — ${b.title} (${b.ownerRole})\n")
                                }
                            }
                            PdfExporter.shareOnePageBriefPdf(
                                context = context,
                                fileNameStem = "frontier-playbook-${activity.id}",
                                eyebrow = "${state.profile.districtName} • Activity Playbook",
                                headline = "${activity.title} (${activity.cycleYear})",
                                subhead = "${ActivityTrack.label(activity.track)} • ${activity.targetDate.ifBlank { "Date TBD" }}",
                                bodyText = body,
                                qrPayload = activity.registrationUrl.takeIf { it.isNotBlank() },
                            ).onFailure { onShowToast("Could not export PDF") }
                        },
                    ) {
                        Text("1-Page Playbook PDF")
                    }
                    FilledTonalButton(
                        onClick = { showGcalPushDialog = true },
                    ) {
                        Text(
                            if (activity.deviceCalendarEventId > 0L) "📅 Update Google Calendar"
                            else "📅 Push to Google Calendar"
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            FieldIntents.shareIcsFile(context, activity)
                                .onFailure { onShowToast("Could not open calendar export") }
                        },
                    ) {
                        Text(".ics Feed")
                    }
                }

                if (showGcalPushDialog) {
                    V800GoogleCalendarPushDialog(
                        activity = activity,
                        routing = state.orgCalendarRouting,
                        onDismiss = { showGcalPushDialog = false },
                        onActivityUpdated = { updated, msg ->
                            onUpdateActivity(updated)
                            onShowToast(msg)
                        },
                    )
                }

                if (onDeleteCustomActivity != null) {
                    TextButton(onClick = onDeleteCustomActivity) {
                        Text("🗑 Delete Event", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            "UNITS" -> {
                val relevantUnits = state.frontierUnits.filter { u ->
                    when (activity.track) {
                        ActivityTrack.CUB_SCOUTS, ActivityTrack.DAY_CAMP -> u.unitType == "PACK"
                        ActivityTrack.SCOUTS_BSA -> u.unitType == "TROOP"
                        else -> true
                    }
                }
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
                            Text("Frontier Unit Sign-Up Board", style = MaterialTheme.typography.titleSmall)
                            FilledTonalButton(
                                onClick = {
                                    val nudge = ActivitiesDomainLogic.buildUnitsToNudgeBrief(
                                        activity = activity,
                                        frontierUnits = state.frontierUnits,
                                    )
                                    FieldIntents.copyToClipboard(context, "Units to Nudge", nudge)
                                    onShowToast("Copied 'Units to Nudge' brief for Ambassador & RT")
                                },
                            ) {
                                Text("Copy Nudge List")
                            }
                        }
                        Text(
                            text = "Tap any unit pill to cycle: Not Signed Up → Verbal Yes (RT) → Registered ✓ → On-Site ✓",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        relevantUnits.forEach { unit ->
                            val curStage = activity.unitParticipation[unit.id] ?: UnitParticipationStage.NONE
                            val tone = when (curStage) {
                                UnitParticipationStage.REGISTERED, UnitParticipationStage.CHECKED_IN -> HorizonVerdictTone.GOOD
                                UnitParticipationStage.VERBAL_RT -> HorizonVerdictTone.WARN
                                else -> HorizonVerdictTone.URGENT
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(unit.unitLabel, style = MaterialTheme.typography.titleSmall)
                                StatusPill(
                                    label = UnitParticipationStage.label(curStage),
                                    tone = tone,
                                    onClick = {
                                        val next = UnitParticipationStage.next(curStage)
                                        val nextMap = activity.unitParticipation.toMutableMap().apply {
                                            put(unit.id, next)
                                        }
                                        val regCount = nextMap.values.count {
                                            it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                                        }
                                        onUpdateActivity(
                                            activity.copy(
                                                unitParticipation = nextMap,
                                                checkedInUnits = regCount,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            "PLAYBOOK" -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Planning Checklist", style = MaterialTheme.typography.titleSmall)
                        activity.checklist.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateActivity(
                                            activity.copy(
                                                checklist = activity.checklist.map {
                                                    if (it.id == task.id) it.copy(done = !it.done) else it
                                                }
                                            )
                                        )
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = task.done,
                                    onCheckedChange = { checked ->
                                        onUpdateActivity(
                                            activity.copy(
                                                checklist = activity.checklist.map {
                                                    if (it.id == task.id) it.copy(done = checked) else it
                                                }
                                            )
                                        )
                                    },
                                )
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newChecklistText,
                                onValueChange = { newChecklistText = it },
                                label = { Text("Add checklist task") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                enabled = newChecklistText.isNotBlank(),
                                onClick = {
                                    val added = ChecklistTask(
                                        id = "chk-${System.currentTimeMillis()}",
                                        title = newChecklistText.trim(),
                                    )
                                    onUpdateActivity(activity.copy(checklist = activity.checklist + added))
                                    newChecklistText = ""
                                },
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }

                // Run-of-Show with live Weather / Delay Shift (+30m / -15m)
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
                            Text("Event-Day Run of Show", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AssistChip(
                                    onClick = {
                                        onUpdateActivity(
                                            activity.copy(
                                                runOfShow = activity.runOfShow.map {
                                                    it.copy(timeLabel = ActivitiesDomainLogic.shiftClockLabel(it.timeLabel, -15))
                                                }
                                            )
                                        )
                                        onShowToast("Shifted schedule -15m")
                                    },
                                    label = { Text("-15m") },
                                )
                                AssistChip(
                                    onClick = {
                                        onUpdateActivity(
                                            activity.copy(
                                                runOfShow = activity.runOfShow.map {
                                                    it.copy(timeLabel = ActivitiesDomainLogic.shiftClockLabel(it.timeLabel, 30))
                                                }
                                            )
                                        )
                                        onShowToast("Shifted schedule +30m (Weather Hold)")
                                    },
                                    label = { Text("+30m") },
                                )
                            }
                        }

                        activity.runOfShow.forEach { blk ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateActivity(
                                            activity.copy(
                                                runOfShow = activity.runOfShow.map {
                                                    if (it.id == blk.id) it.copy(done = !it.done) else it
                                                }
                                            )
                                        )
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = blk.timeLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    color = Copper400,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = blk.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (blk.ownerRole.isNotBlank()) {
                                        Text(
                                            text = blk.ownerRole,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = blk.done,
                                    onCheckedChange = { c ->
                                        onUpdateActivity(
                                            activity.copy(
                                                runOfShow = activity.runOfShow.map {
                                                    if (it.id == blk.id) it.copy(done = c) else it
                                                }
                                            )
                                        )
                                    },
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newRosTime,
                                onValueChange = { newRosTime = it },
                                label = { Text("Time") },
                                singleLine = true,
                                modifier = Modifier.width(105.dp),
                            )
                            OutlinedTextField(
                                value = newRosTitle,
                                onValueChange = { newRosTitle = it },
                                label = { Text("Schedule block") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                enabled = newRosTitle.isNotBlank(),
                                onClick = {
                                    val blk = RunOfShowBlock(
                                        id = "ros-${System.currentTimeMillis()}",
                                        timeLabel = newRosTime.trim(),
                                        title = newRosTitle.trim(),
                                    )
                                    onUpdateActivity(activity.copy(runOfShow = activity.runOfShow + blk))
                                    newRosTitle = ""
                                },
                            ) {
                                Text("+")
                            }
                        }
                    }
                }
            }

            "BUDGET" -> {
                // Break-Even Fee Calculator & 1-Page DE Setup Sheet PDF for Abby Wertman
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    var fixedDraft by remember(activity.fixedCostEstimate) {
                        mutableStateOf(if (activity.fixedCostEstimate == 0.0) "" else activity.fixedCostEstimate.toString())
                    }
                    var varDraft by remember(activity.perScoutVariableCost) {
                        mutableStateOf(if (activity.perScoutVariableCost == 0.0) "" else activity.perScoutVariableCost.toString())
                    }
                    val calc = ActivitiesDomainLogic.computeBreakEvenFee(
                        fixedCost = activity.fixedCostEstimate,
                        variablePerScout = activity.perScoutVariableCost,
                        expectedYouth = activity.expectedYouthForBudget,
                    )

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("No-Deficit Break-Even Fee Calculator", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = fixedDraft,
                                onValueChange = {
                                    fixedDraft = it
                                    onUpdateActivity(activity.copy(fixedCostEstimate = it.toDoubleOrNull() ?: 0.0))
                                },
                                label = { Text("Fixed Costs ($)") },
                                placeholder = { Text("Venue, EMT, Track") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = varDraft,
                                onValueChange = {
                                    varDraft = it
                                    onUpdateActivity(activity.copy(perScoutVariableCost = it.toDoubleOrNull() ?: 0.0))
                                },
                                label = { Text("Per-Scout ($)") },
                                placeholder = { Text("Patch, Ribbon") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        CounterRow(
                            label = "Conservative Expected Youth Basis",
                            value = activity.expectedYouthForBudget,
                            onChange = { onUpdateActivity(activity.copy(expectedYouthForBudget = it.coerceAtLeast(5))) },
                        )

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
                                    text = "Break-Even: $%.2f • Recommended Fee: $%.2f / Scout".format(
                                        calc.exactBreakEvenPerScout,
                                        calc.recommendedFeeWithBuffer,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = EmeraldAccent,
                                )
                                Text(
                                    text = "Early-Bird: $%.2f • Walk-In: $%.2f • Est. Expense: $%.2f".format(
                                        calc.earlyBirdFee,
                                        calc.walkInLateFee,
                                        calc.totalEstimatedCost,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    onUpdateActivity(activity.copy(feePerYouth = calc.recommendedFeeWithBuffer))
                                    onShowToast("Applied $%.2f recommended fee".format(calc.recommendedFeeWithBuffer))
                                },
                            ) {
                                Text("Apply Fee")
                            }
                            Button(
                                onClick = {
                                    val brief = ActivitiesDomainLogic.buildDeRegistrationSetupBrief(
                                        activity = activity,
                                        profile = state.profile,
                                    )
                                    PdfExporter.shareOnePageBriefPdf(
                                        context = context,
                                        fileNameStem = "hmc-de-setup-${activity.id}",
                                        eyebrow = "Beaver Family Service Center • (610) 926-3406",
                                        headline = "${activity.title} (${activity.cycleYear})",
                                        subhead = "Abby Rose Wertman (DE, ext. 1233) • Linda Preston (Acct, ext. 1212) • Victoria Krott (ext. 1210)",
                                        bodyText = brief,
                                    ).onFailure { onShowToast("Could not export DE Setup PDF") }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("1-Page Abby DE PDF")
                            }
                        }
                    }
                }

                V900WhatIfBreakEvenSimulatorSection(
                    activity = activity,
                    profile = state.profile,
                    onUpdateActivity = onUpdateActivity,
                    onShowToast = onShowToast,
                )

                // Actual Attendance & Receipts vs Expenses
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    var incText by remember(activity.budgetIncome) {
                        mutableStateOf(if (activity.budgetIncome == 0.0) "" else activity.budgetIncome.toString())
                    }
                    var expText by remember(activity.budgetExpenses) {
                        mutableStateOf(if (activity.budgetExpenses == 0.0) "" else activity.budgetExpenses.toString())
                    }
                    val net = activity.budgetIncome - activity.budgetExpenses
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Actual Turnout & Final Ledger", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Net: $%.2f".format(net),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (net >= 0.0) EmeraldAccent else MaterialTheme.colorScheme.error,
                            )
                        }
                        CounterRow(
                            label = "Units Checked In",
                            value = activity.checkedInUnits,
                            onChange = { onUpdateActivity(activity.copy(checkedInUnits = it.coerceAtLeast(0))) },
                        )
                        CounterRow(
                            label = "Youth Headcount (Aggregate)",
                            value = activity.checkedInYouth,
                            onChange = { onUpdateActivity(activity.copy(checkedInYouth = it.coerceAtLeast(0))) },
                        )
                        CounterRow(
                            label = "Adult Leaders & Staff",
                            value = activity.checkedInAdults,
                            onChange = { onUpdateActivity(activity.copy(checkedInAdults = it.coerceAtLeast(0))) },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = incText,
                                onValueChange = {
                                    incText = it
                                    onUpdateActivity(activity.copy(budgetIncome = it.toDoubleOrNull() ?: 0.0))
                                },
                                label = { Text("Receipts ($)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = expText,
                                onValueChange = {
                                    expText = it
                                    onUpdateActivity(activity.copy(budgetExpenses = it.toDoubleOrNull() ?: 0.0))
                                },
                                label = { Text("Expenses ($)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = activity.budgetNotes,
                            onValueChange = { onUpdateActivity(activity.copy(budgetNotes = it)) },
                            label = { Text("Patches, Ribbons, Venue & DE Accounting Notes") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Module 8: Quick-Capture Receipt & Financial Closeout Ledger (Linda Preston ext. 1212)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val actItems = state.expenseLedger.filter { it.activityId == activity.id }
                    var catDraft by remember { mutableStateOf("Patches/Awards") }
                    var descDraft by remember { mutableStateOf("") }
                    var payeeDraft by remember { mutableStateOf("") }
                    var amtDraft by remember { mutableStateOf("") }
                    var refDraft by remember { mutableStateOf("") }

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
                                Text("Receipt & Reimbursement Ledger", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Linda Preston (Accounting, ext. 1212) • ${actItems.size} item(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Copper400,
                                )
                            }
                            AssistChip(
                                onClick = {
                                    val body = V400CommandSuite.buildFinancialCloseoutPdfBody(
                                        activity = activity,
                                        allExpenses = state.expenseLedger,
                                        profile = state.profile,
                                    )
                                    PdfExporter.shareOnePageBriefPdf(
                                        context = context,
                                        fileNameStem = "hmc-closeout-${activity.id}",
                                        eyebrow = "Beaver Family Service Center • Accounting Closeout (ext. 1212)",
                                        headline = "${activity.title} (${activity.cycleYear})",
                                        subhead = "Linda Preston (ext. 1212) & Abby Rose Wertman (DE, ext. 1233)",
                                        bodyText = body,
                                    ).onFailure { onShowToast("Could not export Closeout PDF") }
                                },
                                label = { Text("Closeout PDF (1212)") },
                            )
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "Patches/Awards",
                                "Venue/COI",
                                "Program Supplies",
                                "Medical/Moulage",
                                "Hospitality",
                            ).forEach { cat ->
                                FilterChip(
                                    selected = catDraft == cat,
                                    onClick = { catDraft = cat },
                                    label = { Text(cat) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = descDraft,
                            onValueChange = { descDraft = it },
                            label = { Text("Item / Receipt Description") },
                            placeholder = { Text("150 Embroidered Fall Patches / Track Supplies") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = amtDraft,
                                onValueChange = { amtDraft = it },
                                label = { Text("Amount ($)") },
                                placeholder = { Text("148.50") },
                                singleLine = true,
                                modifier = Modifier.weight(0.9f),
                            )
                            OutlinedTextField(
                                value = payeeDraft,
                                onValueChange = { payeeDraft = it },
                                label = { Text("Reimburse To") },
                                placeholder = { Text("Chad Geist / Council") },
                                singleLine = true,
                                modifier = Modifier.weight(1.1f),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = refDraft,
                                onValueChange = { refDraft = it },
                                label = { Text("Receipt / Invoice #") },
                                placeholder = { Text("INV-2041") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                enabled = descDraft.isNotBlank() && (amtDraft.toDoubleOrNull() ?: 0.0) > 0.0,
                                onClick = {
                                    val amt = amtDraft.toDoubleOrNull() ?: 0.0
                                    val item = ExpenseLedgerItem(
                                        id = "exp-${System.currentTimeMillis()}",
                                        activityId = activity.id,
                                        date = LocalDate.now().toString(),
                                        category = catDraft,
                                        description = descDraft.trim(),
                                        payee = payeeDraft.trim().ifBlank { state.profile.name },
                                        amount = amt,
                                        receiptRef = refDraft.trim(),
                                    )
                                    val nextLedger = state.expenseLedger + item
                                    val nextSum = nextLedger.filter { it.activityId == activity.id }.sumOf { it.amount }
                                    onUpdateFullState(
                                        state.copy(
                                            expenseLedger = nextLedger,
                                            activities = state.activities.map {
                                                if (it.id == activity.id) it.copy(budgetExpenses = nextSum) else it
                                            },
                                        )
                                    )
                                    descDraft = ""
                                    amtDraft = ""
                                    refDraft = ""
                                    onShowToast("Logged receipt ($%.2f)".format(amt))
                                },
                            ) {
                                Text("+ Receipt")
                            }
                        }

                        // v7.0.0 Offline Pixel Camera ML Kit Receipt OCR + Closeout PDF w/ Receipt Thumbnails
                        V700OcrReceiptAndCloseoutRow(
                            state = state,
                            selectedActivity = activity,
                            onUpdateState = { next ->
                                val nextSum = next.expenseLedger.filter { it.activityId == activity.id }.sumOf { it.amount }
                                onUpdateFullState(
                                    next.copy(
                                        activities = next.activities.map {
                                            if (it.id == activity.id) it.copy(budgetExpenses = nextSum) else it
                                        }
                                    )
                                )
                            },
                            onShowToast = onShowToast,
                        )

                        actItems.forEach { item ->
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
                                        Text(
                                            text = "${item.category} • ${"$%.2f".format(item.amount)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (item.reimbursed) EmeraldAccent else Copper400,
                                        )
                                        Text(
                                            text = item.description + (if (item.receiptRef.isNotBlank()) " (#${item.receiptRef})" else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${item.date} • ${if (item.reimbursed) "Reimbursed ✓" else "Payee: ${item.payee}"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = item.reimbursed,
                                            onCheckedChange = { c ->
                                                onUpdateFullState(
                                                    state.copy(
                                                        expenseLedger = state.expenseLedger.map {
                                                            if (it.id == item.id) it.copy(reimbursed = c) else it
                                                        }
                                                    )
                                                )
                                            },
                                        )
                                        IconButton(
                                            onClick = {
                                                val nextLedger = state.expenseLedger.filterNot { it.id == item.id }
                                                val nextSum = nextLedger.filter { it.activityId == activity.id }.sumOf { it.amount }
                                                onUpdateFullState(
                                                    state.copy(
                                                        expenseLedger = nextLedger,
                                                        activities = state.activities.map {
                                                            if (it.id == activity.id) it.copy(budgetExpenses = nextSum) else it
                                                        },
                                                    )
                                                )
                                            },
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove receipt")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Module 3: Hospitality, Cracker Barrel & Allergy-Aware Hydration Calculator
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    var hospHours by remember { mutableIntStateOf(4) }
                    val youthBasis = if (activity.checkedInYouth > 0) activity.checkedInYouth else activity.expectedYouthForBudget
                    val adultBasis = if (activity.checkedInAdults > 0) {
                        activity.checkedInAdults
                    } else {
                        maxOf(8, state.teamMembers.size + 6)
                    }
                    val plan = remember(youthBasis, adultBasis, activity.budgetNotes, hospHours) {
                        V500CommandSuite.computeHospitalityPlan(
                            youthCount = youthBasis,
                            adultAndStaffCount = adultBasis,
                            dietaryNotesSource = activity.budgetNotes,
                            eventHours = hospHours,
                        )
                    }
                    val estCostFormatted = "$%.2f".format(plan.estimatedCostUsd)

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Hospitality, Cracker Barrel & Hydration Calculator",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Basis: ${plan.youthCount} Youth + ${plan.adultAndStaffCount} Judges/Leaders (${plan.totalParticipants} total) • Auto-reads anonymous CSV dietary flags.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CounterRow(
                            label = "Event Duration (Hours)",
                            value = hospHours,
                            onChange = { hospHours = it.coerceIn(2, 12) },
                        )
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
                                    text = "Water: ${plan.waterGallons} gal (${plan.fiveGalIgloosNeeded} × 5-gal igloos) • Judge Coffee: ${plan.adultCoffeeCups} cups",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Cracker Barrel: ${plan.standardCrackerBarrelPortions} servings • Allergy-Safe Packs: ${plan.dedicatedAllergySafePacks}" +
                                        (if (plan.allergyBreakdown.isNotEmpty()) " (${plan.allergyBreakdown.entries.joinToString { "${it.value} ${it.key}" }})" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Copper400,
                                )
                                Text(
                                    text = "Estimated Hospitality Budget: $estCostFormatted",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    color = EmeraldAccent,
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                val item = ExpenseLedgerItem(
                                    id = "exp-hosp-${System.currentTimeMillis()}",
                                    activityId = activity.id,
                                    date = LocalDate.now().toString(),
                                    category = "Hospitality",
                                    description = "Judge Coffee, Hydration (${plan.waterGallons}g) & Cracker Barrel (${plan.totalParticipants} ppl)",
                                    payee = state.profile.name,
                                    amount = plan.estimatedCostUsd,
                                )
                                val nextLedger = state.expenseLedger + item
                                val nextSum = nextLedger.filter { it.activityId == activity.id }.sumOf { it.amount }
                                onUpdateFullState(
                                    state.copy(
                                        expenseLedger = nextLedger,
                                        activities = state.activities.map {
                                            if (it.id == activity.id) it.copy(budgetExpenses = nextSum) else it
                                        },
                                    )
                                )
                                onShowToast("Added Hospitality ($estCostFormatted) to Receipt Ledger")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("+ Push Hospitality ($estCostFormatted) to Receipt Ledger")
                        }
                    }
                }
            }

            "SAFE_AAR" -> {
                // Scouting America S.A.F.E. + COI / EMT / STCA Compliance Pre-Flight
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Scouting America SAFE & Council Permit Pre-Flight",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        ActivitiesDomainLogic.SAFE_AND_PERMIT_ITEMS.forEach { (key, desc) ->
                            if (key == "permit-stca" && !activity.isOvernightEvent) return@forEach
                            val checked = activity.safePreflightChecks.contains(key)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val next = if (checked) activity.safePreflightChecks - key else activity.safePreflightChecks + key
                                        onUpdateActivity(activity.copy(safePreflightChecks = next))
                                    }
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { c ->
                                        val next = if (c) activity.safePreflightChecks + key else activity.safePreflightChecks - key
                                        onUpdateActivity(activity.copy(safePreflightChecks = next))
                                    },
                                )
                                Text(desc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Module 5: Zero-PII Event Health Officer & Near-Miss Incident Log
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val actIncidents = state.safetyIncidents.filter {
                        it.activityId == activity.id || it.activityId.isBlank()
                    }
                    var incBay by remember { mutableStateOf("Station 1 / Field") }
                    var incGroup by remember { mutableStateOf("YOUTH") }
                    var incSev by remember { mutableStateOf(IncidentSeverity.FIRST_AID_ONLY) }
                    var incSummary by remember { mutableStateOf("") }
                    var incAction by remember { mutableStateOf("") }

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
                                Text("Health Officer & Near-Miss Log (Zero PII)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Abby Rose Wertman (ext. 1233) & Andrew Nam (ext. 1225) 24h brief",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Copper400,
                                )
                            }
                            AssistChip(
                                onClick = {
                                    val body = V500CommandSuite.buildCouncilIncidentPdfBody(
                                        incidents = actIncidents,
                                        profile = state.profile,
                                        cycleYear = activity.cycleYear,
                                    )
                                    PdfExporter.shareOnePageBriefPdf(
                                        context = context,
                                        fileNameStem = "hmc-incident-brief-${activity.id}",
                                        eyebrow = "Beaver Family Service Center • Safety & Health Officer Log",
                                        headline = "${activity.title} • Safety Brief",
                                        subhead = "Abby Rose Wertman (DE, ext. 1233) • Andrew Nam (Scout Exec, ext. 1225)",
                                        bodyText = body,
                                    ).onFailure { onShowToast("Could not export Safety Brief PDF") }
                                },
                                label = { Text("Council PDF") },
                            )
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = incGroup == "YOUTH",
                                onClick = { incGroup = "YOUTH" },
                                label = { Text("Youth (Anon)") },
                            )
                            FilterChip(
                                selected = incGroup == "ADULT_VOLUNTEER",
                                onClick = { incGroup = "ADULT_VOLUNTEER" },
                                label = { Text("Adult / Volunteer") },
                            )
                            IncidentSeverity.ordered.forEach { sev ->
                                FilterChip(
                                    selected = incSev == sev,
                                    onClick = { incSev = sev },
                                    label = { Text(IncidentSeverity.label(sev)) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = incBay,
                            onValueChange = { incBay = it },
                            label = { Text("Station / Venue Area") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = incSummary,
                            onValueChange = { incSummary = it },
                            label = { Text("Injury / Near-Miss Observation (NO Youth Names)") },
                            placeholder = { Text("Minor blister / wet trail step near Pavilion 2") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = incAction,
                            onValueChange = { incAction = it },
                            label = { Text("First Aid / Hazard Mitigation Taken") },
                            placeholder = { Text("Cleaned & bandaged by Health Officer; marked trail step") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FilledTonalButton(
                            enabled = incSummary.isNotBlank(),
                            onClick = {
                                val nextNum = state.safetyIncidents.size + 1
                                val entry = SafetyIncidentEntry(
                                    id = "inc-${System.currentTimeMillis()}",
                                    caseCode = "CASE-%02d".format(nextNum),
                                    activityId = activity.id,
                                    timestampLabel = "${LocalDate.now()}",
                                    locationBay = incBay.trim().ifBlank { "Event Area" },
                                    personGroup = incGroup,
                                    severity = incSev,
                                    summary = incSummary.trim(),
                                    actionTaken = incAction.trim().ifBlank { "Logged by Health Officer" },
                                )
                                onUpdateFullState(state.copy(safetyIncidents = state.safetyIncidents + entry))
                                incSummary = ""
                                incAction = ""
                                onShowToast("Logged ${entry.caseCode} (Zero Youth PII)")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("+ Log Anonymous Safety / First-Aid Entry")
                        }

                        actIncidents.forEach { inc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${inc.caseCode} [${IncidentSeverity.label(inc.severity)}] ${inc.locationBay}: ${inc.summary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        onUpdateFullState(
                                            state.copy(safetyIncidents = state.safetyIncidents.filterNot { it.id == inc.id })
                                        )
                                    },
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete incident")
                                }
                            }
                        }
                    }
                }

                // After-Action Review + Module 8: 1-Tap Carry-Forward & Roll AAR Fixes into Next Year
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
                            text = "After-Action Review (Next Year Continuity)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        OutlinedTextField(
                            value = activity.aarKeep,
                            onValueChange = { onUpdateActivity(activity.copy(aarKeep = it)) },
                            label = { Text("What Worked Well (Keep)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = activity.aarFix,
                            onValueChange = { onUpdateActivity(activity.copy(aarFix = it)) },
                            label = { Text("What to Improve Next Year (Fix — 1 line per action item)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = activity.aarNotes,
                            onValueChange = { onUpdateActivity(activity.copy(aarNotes = it)) },
                            label = { Text("Council Activities Committee Report Notes") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                val (nextState, carried) = V500CommandSuite.carryForwardActivityToNextYear(state, activity)
                                onUpdateFullState(nextState)
                                onShowToast("Carried forward ${carried.title} & AAR fixes into ${carried.cycleYear}!")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Carry Forward & Roll AAR Fixes into ${activity.cycleYear + 1} →")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun DetailReadLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CounterRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalIconButton(
                onClick = { onChange((value - 1).coerceAtLeast(0)) },
                modifier = Modifier.size(34.dp),
            ) {
                Text("-", fontWeight = FontWeight.ExtraBold)
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
            )
            FilledTonalIconButton(
                onClick = { onChange(value + 1) },
                modifier = Modifier.size(34.dp),
            ) {
                Text("+", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

private fun Modifier.pointerInputSiteMap(onTap: (Float, Float) -> Unit): Modifier =
    this.pointerInput(Unit) {
        detectTapGestures { offset ->
            if (size.width > 0 && size.height > 0) {
                onTap(offset.x / size.width.toFloat(), offset.y / size.height.toFloat())
            }
        }
    }

