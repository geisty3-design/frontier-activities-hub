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
) {
    val context = LocalContext.current
    var selectedCadence by remember { mutableStateOf(MeetingCadence.COUNCIL_ACTIVITIES) }
    var showLogNoteDialog by remember { mutableStateOf(false) }
    var newActionTitle by remember { mutableStateOf("") }
    var reportMode by remember { mutableStateOf("COUNCIL") }

    val openActions = state.actionItems.count { !it.done }
    val termDone = state.termChecklist.count { it.done }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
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

        // 1-Tap Executive Report & PDF Hub
        BentoCard {
            SectionHeaderRow(
                title = "1-Tap Leadership Reports & 1-Page PDF",
                subtitle = "Tailored to your Hawk Mountain Council & Frontier District reporting chain.",
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "COUNCIL" to "Council Activities Chair",
                    "PROGRAM_DE" to "VC Program & DE",
                    "RT_PITCH" to "2-Min Roundtable Pitch",
                ).forEach { (k, lbl) ->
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
                            "RT_PITCH" -> "Frontier Roundtable Activities Pitch"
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

        // 4 Key Meeting Cadences Log (with Pixel Voice Dictation)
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
