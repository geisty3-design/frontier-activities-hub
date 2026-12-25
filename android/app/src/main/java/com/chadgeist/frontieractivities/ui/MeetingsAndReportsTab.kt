package com.chadgeist.frontieractivities.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.*
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.PdfExporter
import java.time.LocalDate

@Composable
fun MeetingsAndReportsTab(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    organizationScope: String = "ALL",
) {
    val context = LocalContext.current
    var selectedCadence by remember(organizationScope) {
        mutableStateOf(
            if (organizationScope == "DISTRICT_ROUNDTABLE") MeetingCadence.FRONTIER_DISTRICT_RT
            else MeetingCadence.COUNCIL_ACTIVITIES
        )
    }
    var showLogNoteDialog by remember { mutableStateOf(false) }
    var newActionTitle by remember { mutableStateOf("") }
    val defaultRepMode = if (organizationScope == "DISTRICT_ROUNDTABLE") "RT_PACKET" else "COUNCIL"
    var reportMode by remember(organizationScope) { mutableStateOf(defaultRepMode) }

    val openActions = state.actionItems.count { !it.done }
    val termDone = state.termChecklist.count { it.done }

    val isDistrictScope = organizationScope == "DISTRICT_ROUNDTABLE"
    val isCouncilScope = organizationScope == "COUNCIL_REPORTS"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (organizationScope == "ALL") {
            PhotographicStageCard(
                photoResId = R.drawable.photo_compass_topo,
                eyebrow = "Council & District Cadence",
                title = "Meetings, Reports & Annual Term",
                subtitle = "Council Activities Committee • Frontier Roundtable • Program Kickoff • Annual Nominating Term",
                stats = listOf(
                    "Meeting Logs" to "${state.meetingNotes.size}",
                    "Open Actions" to "$openActions",
                    "Annual Term" to "$termDone/${state.termChecklist.size}",
                ),
            )
        }

        // Module 7: 2nd Wednesday Frontier Roundtable Auto-Countdown & Packet Compiler (Frontier District)
        val rtSchedule = remember { com.chadgeist.frontieractivities.util.V500CommandSuite.computeRoundtableSchedule() }
        if (!isCouncilScope) {
            BentoCard {
                SectionHeaderRow(
                    title = "2nd Wednesday Frontier Roundtable Radar",
                    subtitle = if (rtSchedule.daysUntil == 0L) {
                        "TONIGHT (${rtSchedule.nextDate}) • Share Tonight's Roundtable Packet & Nudge List!"
                    } else {
                        "Next Roundtable: ${rtSchedule.nextDate} (in ${rtSchedule.daysUntil} day(s)) • Andrew Rimby & Elizabeth Jane Witters alignment."
                    },
                    trailing = {
                        FilledTonalButton(
                            onClick = {
                                reportMode = "RT_PACKET"
                                val pkt = com.chadgeist.frontieractivities.util.V500CommandSuite.buildTonightRoundtablePacket(state)
                                FieldIntents.copyToClipboard(context, "Frontier Roundtable Packet", pkt)
                                onShowToast("Loaded & copied Tonight's Roundtable Packet")
                            },
                        ) {
                            Text("Tonight's Packet")
                        }
                    },
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rtSchedule.upcomingSixDates.forEachIndexed { idx, dt ->
                        AssistChip(
                            onClick = {
                                FieldIntents.copyToClipboard(context, "Frontier Roundtable Date", dt.toString())
                                onShowToast("Copied 2nd Wed Roundtable date: $dt")
                            },
                            label = { Text(if (idx == 0) "Next: $dt" else dt.toString()) },
                        )
                    }
                }
            }
        }

        // v7.0.0 Master Council Binder (Council) vs Frontier Fieldhouse Bridge (District)
        if (organizationScope == "ALL") {
            V700CouncilBinderAndFieldhouseCard(
                state = state,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )
        } else if (isCouncilScope) {
            V700MasterCouncilBinderCard(
                state = state,
                onShowToast = onShowToast,
            )
        }

        // 1-Tap Executive Report & PDF Hub (Scoped to active organization)
        val reportChoices = remember(organizationScope) {
            when (organizationScope) {
                "DISTRICT_ROUNDTABLE" -> listOf(
                    "RT_PACKET" to "2nd Wed Roundtable Packet",
                    "RT_PITCH" to "2-Min Roundtable Pitch",
                    "TRAINING_YPT" to "Training & YPT Radar",
                    "NOMINATING" to "Nominating & Awards Dossier",
                )
                "COUNCIL_REPORTS" -> listOf(
                    "COUNCIL" to "Council Activities Chair",
                    "PROGRAM_DE" to "VC Program & DE (ext. 1233)",
                    "NOMINATING" to "Nominating & Awards Dossier",
                )
                else -> listOf(
                    "COUNCIL" to "Council Activities Chair",
                    "PROGRAM_DE" to "VC Program & DE",
                    "RT_PACKET" to "2nd Wed Roundtable Packet",
                    "NOMINATING" to "Nominating & Awards Dossier",
                    "TRAINING_YPT" to "Training & YPT Radar",
                    "RT_PITCH" to "2-Min Roundtable Pitch",
                )
            }
        }
        BentoCard {
            SectionHeaderRow(
                title = if (isDistrictScope) "Frontier District Roundtable & Committee Briefs" else "Council Activities & Executive Reports",
                subtitle = if (isDistrictScope) "Ready-to-share briefs for District Commissioner Andrew Rimby, Training Chair Andrew Clifford Heizmann & District Chair Randy Michael Harders."
                else "Tailored to Hawk Mountain Council Activities Committee & DE Abby Rose Wertman (ext. 1233).",
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                reportChoices.forEach { (k, lbl) ->
                    FilterChip(
                        selected = reportMode == k,
                        onClick = { reportMode = k },
                        label = { Text(lbl) },
                    )
                }
            }

            val reportText = remember(state, reportMode) {
                when (reportMode) {
                    "PROGRAM_DE" -> ActivitiesDomainLogic.buildDistrictProgramAndDeReport(state)
                    "RT_PACKET" -> com.chadgeist.frontieractivities.util.V500CommandSuite.buildTonightRoundtablePacket(state)
                    "NOMINATING" -> com.chadgeist.frontieractivities.util.V400CommandSuite.buildNominatingAndAwardsDossier(state)
                    "TRAINING_YPT" -> com.chadgeist.frontieractivities.util.V500CommandSuite.buildTrainingChairCredentialBrief(state)
                    "RT_PITCH" -> buildString {
                        append("FRONTIER ROUNDTABLE — 2-MINUTE ACTIVITIES PITCH (${state.selectedCycleYear})\n")
                        append("Lead: ${state.profile.name}, Frontier District Activities Lead\n")
                        append("────────────────────────────────────────────\n\n")
                        state.activities.filter { it.cycleYear == state.selectedCycleYear }.forEach { act ->
                            append("• ${act.title}: ${act.targetDate.ifBlank { "Date coming soon" }}")
                            if (act.venue.isNotBlank()) append(" @ ${act.venue}")
                            append("\n")
                        }
                        append("\nVOLUNTEER ASK TONIGHT:\n")
                        append("We are recruiting focused, single-event Ad-Hoc Support Team members across 3 lanes: Cub Events (Fall, Pinewood Derby, Spring), our Fall Scouts BSA First Aid Meet, and District Day Camp stations. See Chad after Roundtable!")
                    }
                    else -> ActivitiesDomainLogic.buildCouncilActivitiesCommitteeReport(state)
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = reportText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp),
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val title = when (reportMode) {
                            "PROGRAM_DE" -> "Frontier Program & DE Update"
                            "NOMINATING" -> "Nominating & Volunteer Recognition Dossier"
                            "RT_PITCH" -> "Frontier Roundtable Activities Pitch"
                            "RT_PACKET" -> "Frontier 2nd-Wed Roundtable Packet"
                            "TRAINING_YPT" -> "Adult YPT & Credential Readiness"
                            else -> "Council Activities Committee Report"
                        }
                        PdfExporter.shareOnePageBriefPdf(
                            context = context,
                            fileNameStem = "frontier-report-${reportMode.lowercase()}",
                            eyebrow = "${state.profile.councilName} • ${state.profile.districtName}",
                            headline = title,
                            subhead = "Prepared by ${state.profile.name} (${state.profile.roleTitle}) • ${LocalDate.now()}",
                            bodyText = reportText,
                        ).onFailure { onShowToast("Could not export PDF") }
                    },
                ) {
                    Text("Share 1-Page PDF")
                }
                FilledTonalButton(
                    onClick = {
                        com.chadgeist.frontieractivities.util.V300FieldSuite.openReportInNewGoogleDoc(
                            context = context,
                            label = "Frontier Activities Report",
                            reportText = reportText,
                        )
                        onShowToast("Copied report & opened new Google Doc — paste to save in Drive")
                    },
                ) {
                    Text("Open in Google Docs")
                }
                FilledTonalButton(
                    onClick = {
                        FieldIntents.sharePlainText(
                            context = context,
                            subject = "Frontier District Activities Update",
                            body = reportText,
                        )
                    },
                ) {
                    Text("Share Text")
                }
                FilledTonalButton(
                    onClick = {
                        FieldIntents.copyToClipboard(context, "Activities Report", reportText)
                        onShowToast("Copied report to clipboard")
                    },
                ) {
                    Text("Copy")
                }
            }
        }

        // Multi-Year Turnout, Unit Retention & Budget Trend Analytics (2027 -> 2030+)
        val analyticsPoints = remember(state.activities, state.expenseLedger, state.selectedCycleYear) {
            com.chadgeist.frontieractivities.util.V400CommandSuite.computeMultiYearAnalytics(state)
        }
        val atRiskUnits = remember(state.activities, state.frontierUnits, state.selectedCycleYear) {
            com.chadgeist.frontieractivities.util.V400CommandSuite.findAtRiskInactiveUnits(state)
        }

        if (isDistrictScope && atRiskUnits.isNotEmpty()) {
            val atRiskPacks = atRiskUnits.filter { it.unitType.equals("PACK", true) || it.unitLabel.startsWith("Pack", true) }
            val atRiskTroops = atRiskUnits.filterNot { it.unitType.equals("PACK", true) || it.unitLabel.startsWith("Pack", true) }
            BentoCard {
                SectionHeaderRow(
                    title = "Inactive Units Outreach Radar (${state.selectedCycleYear})",
                    subtitle = "Separated by Cub Packs vs Scouts BSA Troops for District Commissioner Andrew Rimby & Membership Chair Elizabeth Jane Witters.",
                )
                if (atRiskPacks.isNotEmpty()) {
                    Text(
                        text = "• Cub Scout Packs (0 events): ${atRiskPacks.joinToString(", ") { it.unitLabel }}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (atRiskTroops.isNotEmpty()) {
                    Text(
                        text = "• Scouts BSA Troops (0 events): ${atRiskTroops.joinToString(", ") { it.unitLabel }}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val brief = buildString {
                            append("Frontier District Unit Outreach Alert (${state.selectedCycleYear}) — For Andrew Rimby & Elizabeth Jane Witters:\n")
                            if (atRiskPacks.isNotEmpty()) append("• Cub Packs: ${atRiskPacks.joinToString(", ") { it.unitLabel }}\n")
                            if (atRiskTroops.isNotEmpty()) append("• Scouts BSA Troops: ${atRiskTroops.joinToString(", ") { it.unitLabel }}")
                        }
                        FieldIntents.copyToClipboard(context, "At-Risk Units Outreach", brief)
                        onShowToast("Copied separated Pack & Troop outreach list")
                    },
                ) {
                    Text("Copy Pack & Troop Outreach Brief")
                }
            }
        }

        if (!isDistrictScope) {
        BentoCard {
            SectionHeaderRow(
                title = "Multi-Year Turnout, Retention & Budget Trends",
                subtitle = "Cycle-over-cycle youth turnout, active Frontier units & Commissioner/Membership outreach radar.",
            )

            // Native Visual Bar Chart across Cycle Years
            val maxYouth = (analyticsPoints.maxOfOrNull { it.totalYouth } ?: 0).coerceAtLeast(1)
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                val count = analyticsPoints.size.coerceAtLeast(1)
                val slotW = size.width / count.toFloat()
                val barW = (slotW * 0.46f).coerceAtMost(64.dp.toPx())
                analyticsPoints.forEachIndexed { idx, pt ->
                    val frac = (pt.totalYouth.toFloat() / maxYouth.toFloat()).coerceIn(0.08f, 1f)
                    val barH = size.height * frac
                    val left = idx * slotW + (slotW - barW) / 2f
                    drawRoundRect(
                        color = if (pt.cycleYear == state.selectedCycleYear) {
                            androidx.compose.ui.graphics.Color(0xFFF59E0B)
                        } else {
                            androidx.compose.ui.graphics.Color(0xFF10B981)
                        },
                        topLeft = androidx.compose.ui.geometry.Offset(left, size.height - barH),
                        size = androidx.compose.ui.geometry.Size(barW, barH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                analyticsPoints.forEach { pt ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("${pt.cycleYear} Cycle", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${pt.activeUnitsCount} Active Units • ${pt.totalYouth} Youth",
                                style = MaterialTheme.typography.bodySmall,
                                color = Copper400,
                            )
                            Text(
                                text = "Net: %s$%.2f".format(if (pt.netSurplus >= 0) "+" else "-", kotlin.math.abs(pt.netSurplus)),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            if (atRiskUnits.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Inactive / At-Risk Units in ${state.selectedCycleYear} (${atRiskUnits.size}): ${atRiskUnits.joinToString(", ") { it.unitLabel }}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        FilledTonalButton(
                            onClick = {
                                val brief = "Frontier District Unit Outreach Alert (${state.selectedCycleYear}) — For District Commissioner Andrew Rimby & Membership Chair Elizabeth Jane Witters:\n" +
                                    "Units not yet registered for any ${state.selectedCycleYear} Frontier activity: ${atRiskUnits.joinToString(", ") { it.unitLabel }}."
                                FieldIntents.copyToClipboard(context, "At-Risk Units Outreach", brief)
                                onShowToast("Copied outreach brief for Andrew Rimby & Elizabeth Jane Witters")
                            },
                        ) {
                            Text("Copy Commissioner & Membership Outreach List")
                        }
                    }
                }
            }
        }
        }

        // 4 Key Meeting Cadences Log (with Pixel Voice Dictation)
        if (!isDistrictScope) {
        BentoCard {
            SectionHeaderRow(
                title = "Key Committee & Planning Meetings",
                subtitle = "Attend & report on Council Activities Committee, District Committee/RT & Event Planning.",
                trailing = {
                    Button(onClick = { showLogNoteDialog = true }) {
                        Text("+ Note")
                    }
                },
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MeetingCadence.ordered.forEach { cad ->
                    FilterChip(
                        selected = selectedCadence == cad,
                        onClick = { selectedCadence = cad },
                        label = { Text(MeetingCadence.label(cad)) },
                    )
                }
            }

            val notesForCadence = state.meetingNotes.filter { it.cadenceType == selectedCadence }
            if (notesForCadence.isEmpty()) {
                Text(
                    text = "No ${MeetingCadence.label(selectedCadence)} notes logged yet — tap '+ Note' (supports Pixel Voice Dictation).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                notesForCadence.forEach { note ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${note.date} • ${MeetingCadence.label(note.cadenceType)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Copper400,
                                )
                                IconButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                meetingNotes = state.meetingNotes.filterNot { it.id == note.id }
                                            )
                                        )
                                    },
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                                }
                            }
                            Text(
                                text = if (state.privacyShieldActive) "•••••••• (Privacy Shield On)" else note.summary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (note.decisions.isNotBlank() && !state.privacyShieldActive) {
                                Text(
                                    text = "Decisions: ${note.decisions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Committee Action Items
        BentoCard {
            SectionHeaderRow(
                title = "Committee Action Queue ($openActions Open)",
                subtitle = "Follow-ups from Council Activities Committee, District Committee & Ambassador syncs.",
            )

            state.actionItems.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdateState(
                                state.copy(
                                    actionItems = state.actionItems.map {
                                        if (it.id == item.id) it.copy(done = !it.done) else it
                                    }
                                )
                            )
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = item.done,
                        onCheckedChange = { c ->
                            onUpdateState(
                                state.copy(
                                    actionItems = state.actionItems.map {
                                        if (it.id == item.id) it.copy(done = c) else it
                                    }
                                )
                            )
                        },
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            onUpdateState(
                                state.copy(actionItems = state.actionItems.filterNot { it.id == item.id })
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = newActionTitle,
                    onValueChange = { newActionTitle = it },
                    label = { Text("Add follow-up action item") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    enabled = newActionTitle.isNotBlank(),
                    onClick = {
                        val added = CommitteeActionItem(
                            id = "ai-${System.currentTimeMillis()}",
                            title = newActionTitle.trim(),
                            ownerLabel = state.profile.name,
                        )
                        onUpdateState(state.copy(actionItems = state.actionItems + added))
                        newActionTitle = ""
                    },
                ) {
                    Text("Add")
                }
            }
        }

        // Annual Nominating Committee Term Checklist
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Annual Term of Service (${state.profile.termYear})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Appointed annually through the District Nominating Committee.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                VisualRingGauge(
                    progress = termDone.toFloat() / state.termChecklist.size.coerceAtLeast(1).toFloat(),
                    centerLabel = "$termDone/${state.termChecklist.size}",
                    caption = "Term",
                    size = 56.dp,
                )
            }

            state.termChecklist.forEach { tc ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdateState(
                                state.copy(
                                    termChecklist = state.termChecklist.map {
                                        if (it.id == tc.id) it.copy(done = !it.done) else it
                                    }
                                )
                            )
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = tc.done,
                        onCheckedChange = { c ->
                            onUpdateState(
                                state.copy(
                                    termChecklist = state.termChecklist.map {
                                        if (it.id == tc.id) it.copy(done = c) else it
                                    }
                                )
                            )
                        },
                    )
                    Text(
                        text = tc.title,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        }
    }

    if (showLogNoteDialog) {
        var noteCadence by remember { mutableStateOf(selectedCadence) }
        var noteDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var summary by remember { mutableStateOf("") }
        var decisions by remember { mutableStateOf("") }

        val voiceLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { res ->
            if (res.resultCode == Activity.RESULT_OK) {
                val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    summary = if (summary.isBlank()) spoken else "$summary $spoken"
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showLogNoteDialog = false },
            title = { Text("Log Committee / Planning Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MeetingCadence.ordered.forEach { cad ->
                            FilterChip(
                                selected = noteCadence == cad,
                                onClick = { noteCadence = cad },
                                label = { Text(MeetingCadence.label(cad)) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteDate,
                        onValueChange = { noteDate = it },
                        label = { Text("Meeting Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        label = { Text("Highlights / Council Updates") },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                            )
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate meeting notes...")
                                        }
                                        voiceLauncher.launch(intent)
                                    }.onFailure {
                                        onShowToast("Voice dictation unavailable on this device")
                                    }
                                },
                            ) {
                                Icon(Icons.Outlined.Mic, contentDescription = "Voice Dictate")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = decisions,
                        onValueChange = { decisions = it },
                        label = { Text("Date Approvals / Action Decisions") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = summary.isNotBlank(),
                    onClick = {
                        val saved = MeetingNote(
                            id = "mn-${System.currentTimeMillis()}",
                            cadenceType = noteCadence,
                            date = noteDate.trim().ifBlank { LocalDate.now().toString() },
                            summary = summary.trim(),
                            decisions = decisions.trim(),
                        )
                        selectedCadence = noteCadence
                        onUpdateState(state.copy(meetingNotes = listOf(saved) + state.meetingNotes))
                        showLogNoteDialog = false
                        onShowToast("Saved meeting note")
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogNoteDialog = false }) { Text("Cancel") }
            },
        )
    }
}
