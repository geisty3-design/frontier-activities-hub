package com.chadgeist.frontieractivities.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    var trackFilter by remember { mutableStateOf("ALL") }
    var showAddActivityDialog by remember { mutableStateOf(false) }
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

    LaunchedEffect(selectedWxLoc) {
        if (wxSnapshot == null) {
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
    val filteredActivities = remember(yearActivities, trackFilter) {
        when (trackFilter) {
            ActivityTrack.CUB_SCOUTS -> yearActivities.filter { it.track == ActivityTrack.CUB_SCOUTS }
            ActivityTrack.SCOUTS_BSA -> yearActivities.filter { it.track == ActivityTrack.SCOUTS_BSA }
            ActivityTrack.DAY_CAMP -> yearActivities.filter { it.track == ActivityTrack.DAY_CAMP }
            "NEEDS_18M" -> yearActivities.filter {
                it.track != ActivityTrack.DAY_CAMP && it.dateLockStatus != DateLockStatus.COUNCIL_LOCKED
            }
            else -> yearActivities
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

        // Live NWS Event-Day Weather, Wind-Chill & Offline NOAA Sunset Strip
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

        // Cycle Year Switcher + 1-Tap Seed Next (+18m) Cycle Year + Multi-Event .ics Export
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
                        val seeded = ActivitiesSeedAndCodec.buildActivitiesForYear(nextYr)
                        onUpdateState(
                            state.copy(
                                selectedCycleYear = nextYr,
                                activities = state.activities + seeded,
                            )
                        )
                        onShowToast("Added $nextYr cycle for 18-month Council date planning")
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
                            Text("Sync All Dates (.ics)")
                        }
                    }
                }
            }
        }

        // Track filter pills + Add custom activity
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
                onClick = { showAddActivityDialog = true },
                label = { Text("+ Activity") },
            )
        }

        // Activity cards
        filteredActivities.forEach { activity ->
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

        // Cross-Event Frontier Unit Participation & Retention Heatmap
        BentoCard {
            SectionHeaderRow(
                title = "Frontier Unit Participation Matrix (${state.selectedCycleYear})",
                subtitle = "See which Packs & Troops are active across yearly events so no unit gets left behind.",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = { showCsvImporterDialog = true },
                            label = { Text("Import CSV") },
                        )
                        AssistChip(
                            onClick = { showAddUnitDialog = true },
                            label = { Text("+ Unit") },
                        )
                    }
                },
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.frontierUnits.forEach { unit ->
                    val attendedCount = yearActivities.count { act ->
                        val st = act.unitParticipation[unit.id] ?: UnitParticipationStage.NONE
                        st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
                    }
                    val verbalCount = yearActivities.count { act ->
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

        // Hawk Mountain & Frontier Venue Playbook Directory
        BentoCard {
            SectionHeaderRow(
                title = "Hawk Mountain & Frontier Venue Playbooks",
                subtitle = "Pre-vetted camps, halls & gyms with rain backup, COI notes, nearest ER & 1-tap apply.",
                trailing = {
                    AssistChip(
                        onClick = { showAddVenueDialog = true },
                        label = { Text("+ Venue") },
                    )
                },
            )

            val venues = state.venueDirectory.ifEmpty { V300FieldSuite.defaultFrontierVenues() }
            venues.forEach { venue ->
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { V300FieldSuite.openAddressInGoogleMaps(context, venue.address) },
                                label = { Text("Google Maps") },
                            )
                            AssistChip(
                                onClick = { venueToApply = venue },
                                label = { Text("Apply to Activity") },
                            )
                        }
                    }
                }
            }
        }
    }

    // Zero-PII Black Pug / Tentaroo CSV Attendance Importer Dialog
    if (showCsvImporterDialog) {
        var targetActId by remember(yearActivities) {
            mutableStateOf(yearActivities.firstOrNull()?.id.orEmpty())
        }
        var pastedCsv by remember { mutableStateOf("") }
        var parsedOutcome by remember { mutableStateOf<ZeroPiiCsvOutcome?>(null) }

        val csvFilePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (!raw.isNullOrBlank()) {
                        parsedOutcome = V300FieldSuite.parseZeroPiiRegistrationCsv(raw)
                        pastedCsv = ""
                    }
                }.onFailure {
                    onShowToast("Could not read CSV file")
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showCsvImporterDialog = false },
            title = { Text("Zero-PII Council CSV Importer") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Drop a Black Pug or Tentaroo registration CSV. Youth names, DOBs & addresses are discarded in RAM — only Frontier Pack/Troop numbers, headcount totals & anonymous dietary/accessibility flags are saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        yearActivities.forEach { act ->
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
                        Text("Pick Registration .CSV File")
                    }
                    OutlinedTextField(
                        value = pastedCsv,
                        onValueChange = {
                            pastedCsv = it
                            parsedOutcome = if (it.isNotBlank()) V300FieldSuite.parseZeroPiiRegistrationCsv(it) else null
                        },
                        label = { Text("Or paste CSV rows here (scrubbed in RAM)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val preview = parsedOutcome
                    if (preview != null) {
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
                                    text = "Zero-PII Preview: ${preview.units.size} Unit(s) • ${preview.youthCount} Youth • ${preview.adultCount} Adults",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldAccent,
                                )
                                if (preview.units.isNotEmpty()) {
                                    Text(
                                        text = "Units: ${preview.units.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (preview.dietarySummary.isNotBlank()) {
                                    Text(
                                        text = "Dietary/Access Flags: ${preview.dietarySummary}",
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
                    enabled = parsedOutcome != null && targetActId.isNotBlank(),
                    onClick = {
                        val outcome = parsedOutcome ?: return@Button
                        val nextState = V300FieldSuite.applyCsvOutcomeToState(state, targetActId, outcome)
                        onUpdateState(nextState)
                        showCsvImporterDialog = false
                        onShowToast("Imported ${outcome.units.size} unit(s), ${outcome.youthCount} youth & ${outcome.adultCount} adults (Zero PII)")
                    },
                ) {
                    Text("Apply Zero-PII Counts")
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tap an activity in the ${state.selectedCycleYear} cycle to assign ${chosenVenue.name}:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    yearActivities.forEach { act ->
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
            },
            confirmButton = {
                TextButton(onClick = { venueToApply = null }) { Text("Close") }
            },
        )
    }

    // Add Frontier Unit Dialog
    if (showAddUnitDialog) {
        var unitNumber by remember { mutableStateOf("") }
        var unitType by remember { mutableStateOf("PACK") }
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

    // Add Custom Activity Dialog
    if (showAddActivityDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newTrack by remember { mutableStateOf(ActivityTrack.CUB_SCOUTS) }
        var newSeason by remember { mutableStateOf("Spring") }
        AlertDialog(
            onDismissRequest = { showAddActivityDialog = false },
            title = { Text("Add Frontier Activity (${state.selectedCycleYear})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Activity Name") },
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
                        val created = DistrictActivity(
                            id = "custom-${System.currentTimeMillis()}",
                            title = newTitle.trim(),
                            track = newTrack,
                            categoryKey = "CUSTOM",
                            cycleYear = state.selectedCycleYear,
                            seasonLabel = newSeason.trim().ifBlank { "Fall" },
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
                        onUpdateState(state.copy(activities = state.activities + created))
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
                onUpdateActivity = { updatedAct ->
                    onUpdateState(
                        state.copy(
                            activities = state.activities.map { if (it.id == updatedAct.id) updatedAct else it }
                        )
                    )
                },
                onDeleteCustomActivity = if (selectedActivity.categoryKey == "CUSTOM") {
                    {
                        onUpdateState(
                            state.copy(activities = state.activities.filterNot { it.id == selectedActivity.id })
                        )
                        onSelectActivity(null)
                        onShowToast("Removed custom activity")
                    }
                } else null,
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
                        onClick = {
                            if (activity.targetDate.isBlank()) {
                                onShowToast("Set a Target Date (YYYY-MM-DD) first to add to Google Calendar")
                            } else if (!V300FieldSuite.insertIntoPixelGoogleCalendar(context, activity)) {
                                onShowToast("Could not open Google Calendar composer")
                            }
                        },
                    ) {
                        Text("+ Google Calendar")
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

                if (onDeleteCustomActivity != null) {
                    TextButton(onClick = onDeleteCustomActivity) {
                        Text("Delete Custom Activity", color = MaterialTheme.colorScheme.error)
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

                // After-Action Review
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
                            label = { Text("What to Improve Next Year (Fix)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = activity.aarNotes,
                            onValueChange = { onUpdateActivity(activity.copy(aarNotes = it)) },
                            label = { Text("Council Activities Committee Report Notes") },
                            modifier = Modifier.fillMaxWidth(),
                        )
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
