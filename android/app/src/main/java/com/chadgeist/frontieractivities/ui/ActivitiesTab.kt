package com.chadgeist.frontieractivities.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.PdfExporter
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
    val today = remember { LocalDate.now() }
    var trackFilter by remember { mutableStateOf("ALL") }
    var showAddActivityDialog by remember { mutableStateOf(false) }

    val availableYears = remember(state.activities, state.selectedCycleYear) {
        (state.activities.map { it.cycleYear } + state.selectedCycleYear).distinct().sorted()
    }
    val yearActivities = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }
    val filteredActivities = remember(yearActivities, trackFilter, today) {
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
                "Activities" to "${yearActivities.size}",
            ),
        )

        // Cycle Year Switcher + 1-Tap Seed Next (+18m) Cycle Year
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
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "18-Month Target Horizon: $earliest18mDate+",
                            style = MaterialTheme.typography.titleSmall,
                            color = Copper400,
                        )
                        Text(
                            text = "Tap any activity below to set its proposed date, submit to Council, or lock approval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            val proposal = ActivitiesDomainLogic.buildCouncilActivitiesCommitteeReport(state, today)
                            FieldIntents.copyToClipboard(context, "Council 18m Date Proposal", proposal)
                            onShowToast("Copied 18-month date sheet for Council Activities Committee")
                        },
                    ) {
                        Text("Copy Sheet")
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
                            text = if (leadName != null) {
                                "Support Lead: $leadName • Promo: ${PromoStage.label(activity.promoStage)}"
                            } else {
                                "Support Lead: Unassigned • Promo: ${PromoStage.label(activity.promoStage)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (leadName != null) EmeraldAccent else Copper400,
                        )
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
                "OVERVIEW" to "18m & Details",
                "PLAYBOOK" to "Checklist & Schedule",
                "BUDGET" to "Turnout & Budget",
                "AAR" to "After-Action",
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

                // Export Playbook PDF + Pixel Calendar .ics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("1-Page Playbook PDF")
                    }
                    FilledTonalButton(
                        onClick = {
                            FieldIntents.shareIcsFile(context, activity)
                                .onFailure { onShowToast("Could not open calendar export") }
                        },
                    ) {
                        Text(".ics Calendar")
                    }
                }

                if (onDeleteCustomActivity != null) {
                    TextButton(onClick = onDeleteCustomActivity) {
                        Text("Delete Custom Activity", color = MaterialTheme.colorScheme.error)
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

                // Run-of-Show with live Weather / Delay Shift (+15m / +30m / -15m)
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
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Aggregate Attendance (Zero Youth PII)", style = MaterialTheme.typography.titleSmall)
                        CounterRow(
                            label = "Units Registered / Checked In",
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
                    }
                }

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
                            Text("Activity Budget Snapshot", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Net: $%.2f".format(net),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (net >= 0.0) EmeraldAccent else MaterialTheme.colorScheme.error,
                            )
                        }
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

            "AAR" -> {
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
