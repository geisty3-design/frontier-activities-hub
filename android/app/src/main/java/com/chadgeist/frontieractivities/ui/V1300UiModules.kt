package com.chadgeist.frontieractivities.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

private fun shareV1300Pdf(
    context: Context,
    pdfFile: File,
    subject: String,
    bodyText: String,
    chooserTitle: String,
    onError: (String) -> Unit,
) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }.onFailure { err ->
        onError("Unable to open PDF share sheet: ${err.message}")
    }
}

private fun copyV1300Text(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun launchEmailDraft(
    context: Context,
    toEmail: String,
    subject: String,
    body: String,
    onFallbackToast: (String) -> Unit,
) {
    runCatching {
        val uri = Uri.parse(
            "mailto:${Uri.encode(toEmail)}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
        )
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        copyV1300Text(context, subject, "$subject\n\n$body")
        onFallbackToast("Copied email draft to clipboard ✓")
    }
}

private fun filterEventsForScope(
    state: ActivitiesHubState,
    trackScope: String?,
): List<DistrictActivity> {
    val yearActs = state.activities.filter { it.cycleYear == state.selectedCycleYear }
    return if (trackScope != null) {
        yearActs.filter { it.track == trackScope }.ifEmpty {
            state.activities.filter { it.track == trackScope }
        }
    } else {
        yearActs.ifEmpty { state.activities }
    }
}

// =========================================================================
// 1. 2-PAGE READY-TO-SEND UNIT LEADER & PARENT EVENT GUIDE PDF COMPILER
// =========================================================================

@Composable
fun V1300TwoPageLeaderGuideCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scopedEvents = remember(state.activities, state.selectedCycleYear, trackScope) {
        filterEventsForScope(state, trackScope)
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val selectedEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()
    var isExporting by remember { mutableStateOf(false) }

    BentoCard {
        SectionHeaderRow(
            title = "📖 2-Page Unit Leader & Parent Event Guide PDF",
            subtitle = "Compiles venue GPS, fee deadlines, packing checklist, Run-of-Show, Advancement & Registration QR",
            trailing = {
                StatusPill(
                    label = if (selectedEvent != null) "2-Page PDF" else "Add Event First",
                    tone = if (selectedEvent != null) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        if (scopedEvents.isEmpty() || selectedEvent == null) {
            Text(
                text = "Add an event or sync from Google Calendar first to generate a 2-Page Unit Leader & Parent Event Guide PDF.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@BentoCard
        }

        if (scopedEvents.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                scopedEvents.forEach { ev ->
                    FilterChip(
                        selected = ev.id == selectedEvent.id,
                        onClick = { selectedActId = ev.id },
                        label = { Text(ev.title) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        var packingInput by remember(selectedEvent.id, selectedEvent.packingListNotes) {
            mutableStateOf(selectedEvent.packingListNotes)
        }
        var logisticsInput by remember(selectedEvent.id, selectedEvent.checkInLogisticsNotes) {
            mutableStateOf(selectedEvent.checkInLogisticsNotes)
        }

        OutlinedTextField(
            value = packingInput,
            onValueChange = { packingInput = it },
            label = { Text("Custom Scout & Unit Packing Checklist (1 per line; blank = track defaults)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = logisticsInput,
            onValueChange = { logisticsInput = it },
            label = { Text("HQ Check-In, Trailer Drop-Off & Leader Briefing Notes") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val updated = state.copy(
                        activities = state.activities.map { a ->
                            if (a.id == selectedEvent.id) {
                                a.copy(
                                    packingListNotes = packingInput.trim(),
                                    checkInLogisticsNotes = logisticsInput.trim(),
                                )
                            } else a
                        }
                    )
                    onUpdateState(updated)
                    onShowToast("Saved Leader Guide packing & check-in notes ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Save Guide Notes")
            }
            Button(
                onClick = {
                    val persistedEvent = selectedEvent.copy(
                        packingListNotes = packingInput.trim(),
                        checkInLogisticsNotes = logisticsInput.trim(),
                    )
                    val nextState = state.copy(
                        activities = state.activities.map { a ->
                            if (a.id == persistedEvent.id) persistedEvent else a
                        }
                    )
                    onUpdateState(nextState)
                    isExporting = true
                    val baseUrl = CloudSyncManager.getWebCompanionUrl(context)
                    scope.launch {
                        val res = runCatching {
                            V1300CommandSuite.exportTwoPageLeaderGuidePdf(
                                context = context,
                                state = nextState,
                                activity = persistedEvent,
                                webBaseUrl = baseUrl,
                            )
                        }
                        isExporting = false
                        res.onSuccess { pdfFile ->
                            shareV1300Pdf(
                                context = context,
                                pdfFile = pdfFile,
                                subject = "Frontier District Unit Leader & Parent Event Guide — ${persistedEvent.title}",
                                bodyText = "Attached: 2-Page Unit Leader & Parent Event Guide for ${persistedEvent.title} (${persistedEvent.targetDate.ifBlank { "Date TBA" }}).",
                                chooserTitle = "Share or Print 2-Page Leader Guide PDF",
                                onError = onShowToast,
                            )
                        }.onFailure { err ->
                            onShowToast("Leader Guide PDF failed: ${err.message}")
                        }
                    }
                },
                enabled = !isExporting,
                modifier = Modifier.weight(1.3f),
            ) {
                Text(if (isExporting) "Compiling PDF…" else "🖨️ Export 2-Page Guide PDF")
            }
        }
    }
}

// =========================================================================
// 2. ADVANCEMENT & MERIT BADGE REQUIREMENT TAGGING (DUDLEY EDWARD SNYDER)
// =========================================================================

@Composable
fun V1300AdvancementTaggingCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scopedEvents = remember(state.activities, state.selectedCycleYear, trackScope) {
        filterEventsForScope(state, trackScope)
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val selectedEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()
    var customReqInput by remember { mutableStateOf("") }
    val dudleyContact = state.leadershipContacts.firstOrNull { it.id == "frontier-advancement-chair" }

    BentoCard {
        SectionHeaderRow(
            title = "🎖️ Advancement & Merit Badge Tagging",
            subtitle = "Tag Cub Adventures or Scouts BSA Rank/MB tie-ins with Advancement Chair Dudley Edward Snyder",
            trailing = {
                val count = selectedEvent?.advancementTags?.size ?: 0
                StatusPill(
                    label = "$count Tagged",
                    tone = if (count > 0) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        if (scopedEvents.isEmpty() || selectedEvent == null) {
            Text(
                text = "Add or sync an event first to tag fulfilled Cub Adventures, Rank requirements, or Merit Badges.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@BentoCard
        }

        if (scopedEvents.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                scopedEvents.forEach { ev ->
                    FilterChip(
                        selected = ev.id == selectedEvent.id,
                        onClick = { selectedActId = ev.id },
                        label = { Text("${ev.title} (${ev.advancementTags.size})") },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        val presets = AdvancementRequirementCatalog.presetsForTrack(selectedEvent.track)
        Text(
            text = "Tap requirements fulfilled at ${selectedEvent.title} (auto-included on Leader Guides & Slides):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { req ->
                val isSelected = selectedEvent.advancementTags.contains(req)
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val nextTags = if (isSelected) {
                            selectedEvent.advancementTags - req
                        } else {
                            (selectedEvent.advancementTags + req).distinct()
                        }
                        onUpdateState(
                            state.copy(
                                activities = state.activities.map { a ->
                                    if (a.id == selectedEvent.id) a.copy(advancementTags = nextTags) else a
                                }
                            )
                        )
                    },
                    label = { Text(req) },
                )
            }
        }

        val customTags = selectedEvent.advancementTags.filterNot { it in presets }
        if (customTags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            customTags.forEach { tag ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("✓ $tag", style = MaterialTheme.typography.bodySmall)
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    activities = state.activities.map { a ->
                                        if (a.id == selectedEvent.id) a.copy(advancementTags = a.advancementTags - tag) else a
                                    }
                                )
                            )
                        }
                    ) { Text("Remove") }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = customReqInput,
                onValueChange = { customReqInput = it },
                label = { Text("Custom Adventure / MB Requirement") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val clean = customReqInput.trim()
                    if (clean.isNotBlank()) {
                        onUpdateState(
                            state.copy(
                                activities = state.activities.map { a ->
                                    if (a.id == selectedEvent.id) {
                                        a.copy(advancementTags = (a.advancementTags + clean).distinct())
                                    } else a
                                }
                            )
                        )
                        customReqInput = ""
                    }
                }
            ) {
                Text("+ Tag")
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val brief = V1300CommandSuite.buildAdvancementBriefForDudley(state, trackScope)
                    copyV1300Text(context, "Advancement Tie-In Brief", brief)
                    onShowToast("Copied Advancement Brief for Dudley Edward Snyder ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Copy Brief")
            }
            Button(
                onClick = {
                    val brief = V1300CommandSuite.buildAdvancementBriefForDudley(state, trackScope)
                    launchEmailDraft(
                        context = context,
                        toEmail = dudleyContact?.email.orEmpty(),
                        subject = "[Frontier District] ${state.selectedCycleYear} Activity Advancement & MB Tie-Ins",
                        body = brief,
                        onFallbackToast = onShowToast,
                    )
                },
                modifier = Modifier.weight(1.2f),
            ) {
                Text("✉️ Email Dudley Snyder")
            }
        }
    }
}

// =========================================================================
// 3. SCOPED SINGLE-EVENT CO-LEAD SHARE LINK & APPROVAL INBOX (?coLeadBoard=CODE)
// =========================================================================

@Composable
fun V1300CoLeadSharePortalCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allEvents = remember(state.activities, state.selectedCycleYear) {
        filterEventsForScope(state, null)
    }
    val board = state.coLeadBoard
    var selectedActId by remember(allEvents, board.focusedActivityId) {
        mutableStateOf(
            board.focusedActivityId.takeIf { id -> allEvents.any { it.id == id } }
                ?: allEvents.firstOrNull()?.id.orEmpty()
        )
    }
    var roleLabelInput by remember(board.coLeadRoleLabel) {
        mutableStateOf(board.coLeadRoleLabel.ifBlank { "Event Co-Lead" })
    }
    var isSyncing by remember { mutableStateOf(false) }

    val pendingCount = board.pendingUpdates.count { it.status == CoLeadProposalStatus.PENDING }
    val baseUrl = CloudSyncManager.getWebCompanionUrl(context)
    val shareLink = if (board.boardCode.isNotBlank()) {
        "$baseUrl/?coLeadBoard=${board.boardCode}"
    } else ""

    BentoCard {
        SectionHeaderRow(
            title = "🔗 Scoped Single-Event Co-Lead Share Portal",
            subtitle = "Delegate ONE event's checklist & Run-of-Show via ?coLeadBoard=CODE; updates land in your approval inbox",
            trailing = {
                StatusPill(
                    label = when {
                        pendingCount > 0 -> "$pendingCount Pending Review"
                        board.isOpen && board.boardCode.isNotBlank() -> "OPEN • ${board.boardCode}"
                        else -> "Offline"
                    },
                    tone = when {
                        pendingCount > 0 -> HorizonVerdictTone.WARN
                        board.isOpen && board.boardCode.isNotBlank() -> HorizonVerdictTone.GOOD
                        else -> HorizonVerdictTone.NEUTRAL
                    },
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        if (allEvents.isEmpty()) {
            Text(
                text = "Add or sync an event first before generating a scoped Single-Event Co-Lead Share Link.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@BentoCard
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            allEvents.forEach { ev ->
                FilterChip(
                    selected = ev.id == selectedActId,
                    onClick = { selectedActId = ev.id },
                    label = { Text(ev.title) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = roleLabelInput,
            onValueChange = { roleLabelInput = it },
            label = { Text("Delegated Role Label (e.g. Pinewood Derby Co-Lead)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val code = board.boardCode.ifBlank { V1300CommandSuite.generateCoLeadBoardCode() }
                    isSyncing = true
                    scope.launch {
                        val res = CloudSyncManager.publishCoLeadBoard(
                            context = context,
                            state = state,
                            boardCode = code,
                            focusedActivityId = selectedActId,
                            coLeadRoleLabel = roleLabelInput.trim().ifBlank { "Event Co-Lead" },
                            isOpen = true,
                        )
                        isSyncing = false
                        res.onSuccess { updatedBoard ->
                            onUpdateState(state.copy(coLeadBoard = updatedBoard))
                            onShowToast("Published Co-Lead Portal (${updatedBoard.boardCode}) ✓")
                        }.onFailure { err ->
                            val localOnly = board.copy(
                                boardCode = code,
                                focusedActivityId = selectedActId,
                                coLeadRoleLabel = roleLabelInput.trim().ifBlank { "Event Co-Lead" },
                                isOpen = true,
                            )
                            onUpdateState(state.copy(coLeadBoard = localOnly))
                            onShowToast("Saved local code $code (${err.message})")
                        }
                    }
                },
                enabled = !isSyncing,
                modifier = Modifier.weight(1.2f),
            ) {
                Text(if (board.isOpen && board.boardCode.isNotBlank()) "Refresh Co-Lead Link" else "Open Co-Lead Portal")
            }

            if (board.boardCode.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        isSyncing = true
                        scope.launch {
                            val outcome = CloudSyncManager.pullCoLeadUpdates(context, state)
                            isSyncing = false
                            if (outcome.success && outcome.updatedState != null) {
                                onUpdateState(outcome.updatedState)
                            }
                            onShowToast(outcome.message)
                        }
                    },
                    enabled = !isSyncing,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("🔄 Pull Inbox")
                }
            }
        }

        if (shareLink.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        copyV1300Text(context, "Co-Lead Portal Link", shareLink)
                        onShowToast("Copied Co-Lead Share Link ✓")
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("📋 Copy Link")
                }
                if (board.isOpen) {
                    OutlinedButton(
                        onClick = {
                            isSyncing = true
                            scope.launch {
                                CloudSyncManager.publishCoLeadBoard(
                                    context = context,
                                    state = state,
                                    boardCode = board.boardCode,
                                    focusedActivityId = selectedActId,
                                    coLeadRoleLabel = roleLabelInput,
                                    isOpen = false,
                                )
                                isSyncing = false
                                onUpdateState(state.copy(coLeadBoard = board.copy(isOpen = false)))
                                onShowToast("Paused Co-Lead Share Link")
                            }
                        },
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Pause Link")
                    }
                }
            }
        }

        val pendingItems = board.pendingUpdates.filter { it.status == CoLeadProposalStatus.PENDING }
        if (pendingItems.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Incoming Co-Lead Proposals (${pendingItems.size}):",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            pendingItems.forEach { prop ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "[${CoLeadProposalKind.label(prop.itemKind)}] ${prop.summaryText}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "From ${prop.coLeadName} • ${prop.updatedAtIso.take(16).replace('T', ' ')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            Button(
                                onClick = {
                                    onUpdateState(V1300CommandSuite.applyApprovedCoLeadProposal(state, prop.id))
                                    onShowToast("Approved & applied Co-Lead update ✓")
                                }
                            ) {
                                Text("Approve & Apply ✓")
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateState(V1300CommandSuite.dismissCoLeadProposal(state, prop.id))
                                }
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. UNIT OUTREACH TOUCHPOINT & ROUNDTABLE CHECK-IN TRACKER (ANDREW RIMBY)
// =========================================================================

@Composable
fun V1300UnitOutreachRadarCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val radar = remember(state.frontierUnits, state.unitOutreachLogs) {
        V1300CommandSuite.computeUnitOutreachRadar(state)
    }
    val needsInviteCount = radar.count { it.needsPersonalInvite }
    val rimbyContact = state.leadershipContacts.firstOrNull { it.id == "district-commissioner" }

    var unitInput by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf(OutreachTouchChannel.ROUNDTABLE) }
    var selectedOutcome by remember { mutableStateOf(OutreachTouchOutcome.CHECKED_IN_RT) }
    var noteInput by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "🤝 Unit Outreach & Roundtable Check-In Log",
            subtitle = "Track 2nd-Wed Roundtable check-ins & 30-day outreach gaps with Commissioner Andrew Rimby",
            trailing = {
                StatusPill(
                    label = if (radar.isEmpty()) "${state.unitOutreachLogs.size} Touches" else "$needsInviteCount Need Invite",
                    tone = if (needsInviteCount > 0) HorizonVerdictTone.WARN else HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        if (radar.isNotEmpty()) {
            Text(
                text = "1-Tap Roundtable Check-In (Your Frontier Packs & Troops):",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                radar.forEach { row ->
                    FilterChip(
                        selected = !row.needsPersonalInvite,
                        onClick = {
                            val todayStr = LocalDate.now().toString()
                            val entry = UnitOutreachTouchpoint(
                                id = "uot-${System.currentTimeMillis()}",
                                unitLabel = row.unitLabel,
                                channel = OutreachTouchChannel.ROUNDTABLE,
                                outcome = OutreachTouchOutcome.CHECKED_IN_RT,
                                loggedDate = todayStr,
                                notes = "Checked in at 2nd-Wednesday Frontier Roundtable",
                            )
                            onUpdateState(state.copy(unitOutreachLogs = listOf(entry) + state.unitOutreachLogs))
                            onShowToast("Logged ${row.unitLabel} Checked In @ Roundtable ✓")
                        },
                        label = {
                            val suffix = if (row.needsPersonalInvite) " • Invite" else " ✓"
                            Text("${row.unitLabel}$suffix")
                        },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it },
                label = { Text("Pack / Troop #") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = { Text("Leader / RT Note (Zero Youth PII)") },
                singleLine = true,
                modifier = Modifier.weight(1.4f),
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutreachTouchOutcome.ordered.forEach { code ->
                FilterChip(
                    selected = selectedOutcome == code,
                    onClick = { selectedOutcome = code },
                    label = { Text(OutreachTouchOutcome.label(code)) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val cleanUnit = unitInput.trim()
                    if (cleanUnit.isBlank()) {
                        onShowToast("Enter a Pack or Troop # first")
                        return@Button
                    }
                    val entry = UnitOutreachTouchpoint(
                        id = "uot-${System.currentTimeMillis()}",
                        unitLabel = cleanUnit,
                        channel = selectedChannel,
                        outcome = selectedOutcome,
                        loggedDate = LocalDate.now().toString(),
                        notes = noteInput.trim(),
                    )
                    val unitExists = state.frontierUnits.any { it.unitLabel.equals(cleanUnit, ignoreCase = true) }
                    val updatedUnits = if (unitExists) {
                        state.frontierUnits
                    } else {
                        state.frontierUnits + DistrictUnitEntry(
                            id = "u-${cleanUnit.lowercase().replace(Regex("[^a-z0-9]+"), "-")}",
                            unitLabel = cleanUnit,
                            unitType = if (cleanUnit.startsWith("Troop", ignoreCase = true)) "TROOP" else "PACK",
                        )
                    }
                    onUpdateState(
                        state.copy(
                            frontierUnits = updatedUnits,
                            unitOutreachLogs = listOf(entry) + state.unitOutreachLogs,
                        )
                    )
                    unitInput = ""
                    noteInput = ""
                    onShowToast("Logged touchpoint for $cleanUnit ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Log Touchpoint")
            }
            OutlinedButton(
                onClick = {
                    val brief = V1300CommandSuite.buildCommissionerOutreachBrief(state)
                    launchEmailDraft(
                        context = context,
                        toEmail = rimbyContact?.email.orEmpty(),
                        subject = "[Frontier Roundtable] Unit Outreach & Commissioner Invite Pulse",
                        body = brief,
                        onFallbackToast = onShowToast,
                    )
                },
                modifier = Modifier.weight(1.1f),
            ) {
                Text("✉️ Brief Andrew Rimby")
            }
        }

        if (state.unitOutreachLogs.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            state.unitOutreachLogs.take(5).forEach { log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${log.unitLabel} • ${OutreachTouchOutcome.label(log.outcome)} (${log.loggedDate})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (log.notes.isNotBlank()) {
                            Text(
                                text = log.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(unitOutreachLogs = state.unitOutreachLogs.filterNot { it.id == log.id })
                            )
                        }
                    ) { Text("✕") }
                }
            }
        }
    }
}

// =========================================================================
// 5. WEBELOS / ARROW OF LIGHT CROSSOVER CAMPOREE BRIDGE (WITTERS & SECHRIST ext. 1221)
// =========================================================================

@Composable
fun V1300WebelosCrossoverBridgeCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var packInput by remember { mutableStateOf("") }
    var troopInput by remember { mutableStateOf("") }
    var youthInput by remember { mutableStateOf("6") }
    var adultsInput by remember { mutableStateOf("2") }
    var notesInput by remember { mutableStateOf("") }

    val wittersContact = state.leadershipContacts.firstOrNull { it.id == "frontier-membership-chair" }
    val sechristContact = state.leadershipContacts.firstOrNull { it.id == "hmc-unit-growth" }

    BentoCard {
        SectionHeaderRow(
            title = "🌉 Webelos / AOL Crossover Camporee Bridge",
            subtitle = "Pair Pack dens with Host Troops for Camporees & First Aid visits (Elizabeth Witters & Sarah Sechrist ext. 1221)",
            trailing = {
                StatusPill(
                    label = "${state.crossoverBridges.size} Pairing(s)",
                    tone = if (state.crossoverBridges.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = packInput,
                onValueChange = { packInput = it },
                label = { Text("Guest Pack #") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = troopInput,
                onValueChange = { troopInput = it },
                label = { Text("Host Troop #") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = youthInput,
                onValueChange = { youthInput = it },
                label = { Text("Est. AOL Youth") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = adultsInput,
                onValueChange = { adultsInput = it },
                label = { Text("Est. Adults") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = notesInput,
                onValueChange = { notesInput = it },
                label = { Text("Hosting / Meal Plan") },
                singleLine = true,
                modifier = Modifier.weight(1.5f),
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val p = packInput.trim()
                    val t = troopInput.trim()
                    if (p.isBlank() || t.isBlank()) {
                        onShowToast("Enter both Guest Pack # and Host Troop #")
                        return@Button
                    }
                    val normPack = if (p.startsWith("Pack", ignoreCase = true)) p else "Pack $p"
                    val normTroop = if (t.startsWith("Troop", ignoreCase = true)) t else "Troop $t"
                    val entry = WebelosCrossoverBridgeEntry(
                        id = "wcb-${System.currentTimeMillis()}",
                        packLabel = normPack,
                        hostTroopLabel = normTroop,
                        activityId = state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }?.id.orEmpty(),
                        denCount = 1,
                        estimatedWebelosYouth = (youthInput.toIntOrNull() ?: 6).coerceIn(0, 200),
                        estimatedAdults = (adultsInput.toIntOrNull() ?: 2).coerceIn(0, 100),
                        status = CrossoverBridgeStatus.PAIRED,
                        campingNotes = notesInput.trim(),
                        updatedDate = LocalDate.now().toString(),
                    )
                    onUpdateState(state.copy(crossoverBridges = listOf(entry) + state.crossoverBridges))
                    packInput = ""
                    troopInput = ""
                    notesInput = ""
                    onShowToast("Paired $normPack with Host $normTroop ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Add Pack <-> Troop Bridge")
            }
            OutlinedButton(
                onClick = {
                    val brief = V1300CommandSuite.buildCrossoverBridgeBrief(state)
                    val emails = listOfNotNull(wittersContact?.email, sechristContact?.email)
                        .filter { it.isNotBlank() }
                        .joinToString(",")
                    launchEmailDraft(
                        context = context,
                        toEmail = emails,
                        subject = "[Frontier District] Webelos / AOL Crossover Camporee Pairings",
                        body = brief,
                        onFallbackToast = onShowToast,
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("✉️ Email Membership")
            }
        }

        if (state.crossoverBridges.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            state.crossoverBridges.forEach { b ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${b.packLabel} -> Hosted by ${b.hostTroopLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${b.estimatedWebelosYouth} AOL Youth • ${b.estimatedAdults} Adults" +
                                    if (b.campingNotes.isNotBlank()) " • ${b.campingNotes}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateState(
                                        state.copy(
                                            crossoverBridges = state.crossoverBridges.map { x ->
                                                if (x.id == b.id) x.copy(status = CrossoverBridgeStatus.next(x.status)) else x
                                            }
                                        )
                                    )
                                }
                            ) {
                                Text(CrossoverBridgeStatus.label(b.status))
                            }
                            TextButton(
                                onClick = {
                                    onUpdateState(
                                        state.copy(crossoverBridges = state.crossoverBridges.filterNot { it.id == b.id })
                                    )
                                }
                            ) { Text("✕") }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 6. WIDESCREEN ROUNDTABLE & DISTRICT COMMITTEE SLIDE DECK EXPORTER
// =========================================================================

@Composable
fun V1300RoundtableSlideDeckExporterCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val slides = remember(state) { V1300CommandSuite.buildWidescreenSlideDeckSpecs(state) }
    var isExporting by remember { mutableStateOf(false) }

    BentoCard {
        SectionHeaderRow(
            title = "📊 Roundtable & Committee Widescreen Slide Deck",
            subtitle = "Exports 4-slide 16:9 widescreen deck (Schedule, Advancement, Crossover & Volunteer QRs; 1-click Google Slides on Web HQ)",
            trailing = {
                StatusPill(label = "${slides.size} Slides (16:9)", tone = HorizonVerdictTone.GOOD)
            },
        )

        Spacer(Modifier.height(10.dp))

        slides.forEach { sl ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Slide ${sl.slideNumber}: ${sl.title}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = sl.bullets.firstOrNull().orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    isExporting = true
                    val baseUrl = CloudSyncManager.getWebCompanionUrl(context)
                    scope.launch {
                        val res = runCatching {
                            V1300CommandSuite.exportWidescreenSlideDeckPdf(
                                context = context,
                                state = state,
                                webBaseUrl = baseUrl,
                            )
                        }
                        isExporting = false
                        res.onSuccess { pdf ->
                            shareV1300Pdf(
                                context = context,
                                pdfFile = pdf,
                                subject = "Frontier District Roundtable & Committee Slide Deck (${state.selectedCycleYear})",
                                bodyText = "Attached: 4-Slide 16:9 Widescreen Frontier District Activities Presentation Deck.",
                                chooserTitle = "Project or Share 16:9 Slide Deck PDF",
                                onError = onShowToast,
                            )
                        }.onFailure { err ->
                            onShowToast("Slide deck PDF failed: ${err.message}")
                        }
                    }
                },
                enabled = !isExporting,
                modifier = Modifier.weight(1.2f),
            ) {
                Text(if (isExporting) "Rendering 16:9 Deck…" else "📽️ Export 16:9 Slides PDF")
            }
            OutlinedButton(
                onClick = { CloudSyncManager.openGymTvInBrowser(context) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Open Google Slides HQ")
            }
        }
    }
}

// =========================================================================
// 7. POST-EVENT VOLUNTEER THANK-YOU & LOGGED HOURS BATCH GMAIL DISPATCHER
// =========================================================================

@Composable
fun V1300VolunteerThankYouBatchCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val yearEvents = remember(state.activities, state.selectedCycleYear) {
        filterEventsForScope(state, null)
    }
    var selectedActId by remember(yearEvents) {
        mutableStateOf(yearEvents.firstOrNull()?.id.orEmpty())
    }
    val chosenEvent = yearEvents.firstOrNull { it.id == selectedActId }
    val drafts = remember(state.teamMembers, chosenEvent, state.selectedCycleYear) {
        V1300CommandSuite.buildVolunteerThankYouDrafts(state, chosenEvent)
    }
    val totalHours = state.teamMembers.sumOf { it.serviceHours }

    BentoCard {
        SectionHeaderRow(
            title = "💌 Post-Event Volunteer Thank-You & Hours Dispatcher",
            subtitle = "1-tap personalized thank-you drafts with logged service hours for your Ad-Hoc Support Team",
            trailing = {
                StatusPill(
                    label = "${drafts.size} Volunteers • ${totalHours}h",
                    tone = if (drafts.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        if (yearEvents.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                yearEvents.forEach { ev ->
                    FilterChip(
                        selected = ev.id == selectedActId,
                        onClick = { selectedActId = ev.id },
                        label = { Text(ev.title) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (drafts.isEmpty()) {
            Text(
                text = "No confirmed or logged-hour Support Team volunteers yet — add or confirm volunteers in 1. Plan & Schedule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@BentoCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val combined = drafts.joinToString("\n\n────────────────────────────────────────\n\n") { d ->
                        "TO: ${d.volunteerName} <${d.email.ifBlank { "no-email-on-file" }}>\nSUBJECT: ${d.subject}\n\n${d.body}"
                    }
                    copyV1300Text(context, "Volunteer Thank-You Batch", combined)
                    onShowToast("Copied ${drafts.size} personalized thank-you note(s) ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📋 Copy All (${drafts.size})")
            }
            val bccEmails = drafts.map { it.email.trim() }.filter { it.contains("@") }.distinct()
            Button(
                onClick = {
                    val evName = chosenEvent?.title ?: "${state.profile.districtName} Activities"
                    val batchBody = buildString {
                        appendLine("Dear Frontier District Ad-Hoc Activities Support Team,")
                        appendLine()
                        appendLine("Thank you for volunteering your time, energy, and Scouting spirit to make $evName a huge success for Frontier District youth and unit leaders!")
                        appendLine("Collectively our Support Team has logged $totalHours volunteer service hours across ${state.selectedCycleYear}.")
                        appendLine()
                        appendLine("Yours in Scouting,")
                        appendLine("${state.profile.name} • ${state.profile.roleTitle}")
                    }
                    launchEmailDraft(
                        context = context,
                        toEmail = bccEmails.joinToString(","),
                        subject = "Thank You Frontier District Activities Support Team — $evName!",
                        body = batchBody,
                        onFallbackToast = onShowToast,
                    )
                },
                modifier = Modifier.weight(1.2f),
            ) {
                Text("✉️ Batch Thank-You (${bccEmails.size})")
            }
        }

        Spacer(Modifier.height(8.dp))
        drafts.forEach { d ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${d.volunteerName} — ${d.roleTitle}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${d.serviceHours}h logged across ${d.eventsServedCount} event(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                onUpdateState(
                                    state.copy(
                                        teamMembers = state.teamMembers.map { m ->
                                            if (m.id == d.memberId) {
                                                m.copy(
                                                    serviceHours = m.serviceHours + 4,
                                                    eventsServedCount = m.eventsServedCount + 1,
                                                )
                                            } else m
                                        }
                                    )
                                )
                                onShowToast("Logged +4h for ${d.volunteerName} ✓")
                            }
                        ) {
                            Text("+4h")
                        }
                        Button(
                            onClick = {
                                launchEmailDraft(
                                    context = context,
                                    toEmail = d.email,
                                    subject = d.subject,
                                    body = d.body,
                                    onFallbackToast = onShowToast,
                                )
                            }
                        ) {
                            Text("✉️ Thank")
                        }
                    }
                }
            }
        }
    }
}
