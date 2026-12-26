package com.chadgeist.frontieractivities.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.CoralUrgent
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

// =========================================================================
// 1. BI-DIRECTIONAL GOOGLE CALENDAR PUSH & UPDATE DIALOG (DISPATCHERS.IO)
// =========================================================================

@Composable
fun V800GoogleCalendarPushDialog(
    activity: DistrictActivity,
    routing: OrgCalendarRoutingConfig = OrgCalendarRoutingConfig(),
    onDismiss: () -> Unit,
    onActivityUpdated: (DistrictActivity, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasWritePerm by remember {
        mutableStateOf(GoogleCalendarSyncHelper.hasWriteCalendarPermission(context))
    }
    var calendars by remember { mutableStateOf<List<DeviceGoogleCalendar>>(emptyList()) }
    var selectedCalId by remember { mutableLongStateOf(0L) }
    var includeReminders by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasWritePerm = grants[Manifest.permission.READ_CALENDAR] == true &&
            grants[Manifest.permission.WRITE_CALENDAR] == true
        if (!hasWritePerm) {
            note = "Permission declined — you can still tap 'Open in Google Calendar App' below."
        }
    }

    LaunchedEffect(hasWritePerm, activity.track, routing) {
        if (hasWritePerm) {
            val loaded = withContext(Dispatchers.IO) {
                GoogleCalendarSyncHelper.listWritableDeviceCalendars(context)
            }
            calendars = loaded
            selectedCalId = GoogleCalendarSyncHelper.resolveRoutedCalendarId(
                track = activity.track,
                routing = routing,
                writableCalendars = loaded,
            )
        }
    }

    val mappedCalId = routing.deviceCalIdForTrack(activity.track)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Push / Update in Google Calendar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${activity.title} • ${activity.targetDate.ifBlank { "Date Needed" }}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Copper400,
                )
                if (mappedCalId > 0L) {
                    Text(
                        text = "✓ Per-Org Route Active (${ActivityTrack.label(activity.track)} → ${routing.calLabelForTrack(activity.track).ifBlank { "Mapped Calendar" }})",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldAccent,
                    )
                }
                if (activity.targetDate.isBlank()) {
                    Text(
                        text = "Enter a YYYY-MM-DD Target Date on this event first to push directly, or open the Google Calendar app below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralUrgent,
                    )
                }

                if (!hasWritePerm) {
                    Text(
                        text = "Grant Pixel Calendar write access once so changes to Target Date, Venue, and Run-of-Show sync back onto your Google Calendar with zero duplicates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALENDAR,
                                    Manifest.permission.WRITE_CALENDAR,
                                )
                            )
                        },
                    ) {
                        Text("Allow Two-Way Calendar Sync")
                    }
                } else if (calendars.isNotEmpty()) {
                    Text(
                        text = "Target Google Calendar:",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 130.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        calendars.forEach { cal ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCalId = cal.id },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = selectedCalId == cal.id,
                                        onClick = { selectedCalId = cal.id },
                                    )
                                    Text(
                                        text = "${cal.displayName} (${cal.accountName})",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Add -14d & -2d planning alerts",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Switch(
                            checked = includeReminders,
                            onCheckedChange = { includeReminders = it },
                        )
                    }
                }

                FilledTonalButton(
                    onClick = {
                        GoogleCalendarSyncHelper.launchCalendarAppInsert(context, activity)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Open in Google Calendar App Instead")
                }

                if (note.isNotBlank()) {
                    Text(note, style = MaterialTheme.typography.labelSmall, color = CoralUrgent)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = hasWritePerm && selectedCalId > 0L && activity.targetDate.isNotBlank() && !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            GoogleCalendarSyncHelper.pushOrUpdateActivityToDeviceCalendar(
                                context = context,
                                act = activity,
                                calendarId = selectedCalId,
                                includeGateAlerts = includeReminders,
                            )
                        }
                        busy = false
                        res.onSuccess { (updatedAct, msg) ->
                            onActivityUpdated(updatedAct, msg)
                            onDismiss()
                        }.onFailure { err ->
                            note = err.message ?: "Could not write to Google Calendar."
                        }
                    }
                },
            ) {
                Text(
                    if (busy) "Syncing..."
                    else if (activity.deviceCalendarEventId > 0L) "Update Calendar Event"
                    else "Push to Google Calendar"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

// =========================================================================
// 2. 1-TAP PLAYBOOK TEMPLATE LOADER (ONLY ON EVENTS USER CREATED OR SYNCED)
// =========================================================================

@Composable
fun V800PlaybookTemplateRow(
    activity: DistrictActivity,
    onApplyUpdatedActivity: (DistrictActivity, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "⚡ 1-Tap Official Frontier Checklist & Run-of-Show Template",
            style = MaterialTheme.typography.labelLarge,
            color = Copper400,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlaybookTemplateKind.allOrdered.forEach { (kind, label) ->
                AssistChip(
                    onClick = {
                        val merged = V800CommandSuite.applyPlaybookTemplateToActivity(activity, kind)
                        onApplyUpdatedActivity(merged, "Loaded $label checklist & Run-of-Show")
                    },
                    label = { Text(label) },
                )
            }
        }
    }
}

// =========================================================================
// 3. HANDS-FREE VOICE FIELD MEMO & 20-SECOND CHAIR AUDIO BRIEFING CARD
// =========================================================================

@Composable
fun V800VoiceFieldMemoAndBriefingCard(
    state: ActivitiesHubState,
    activeOrgSection: String,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedBucket by remember { mutableStateOf(VoiceMemoBucket.ACTION_ITEM) }
    var draftMemo by remember { mutableStateOf("") }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                val (nextState, msg) = V800CommandSuite.fileVoiceFieldMemoIntoState(
                    state = state,
                    transcript = spoken,
                    targetBucket = selectedBucket,
                    orgSection = activeOrgSection,
                    sourceDevice = "PIXEL_PHONE",
                )
                onUpdateState(nextState)
                onShowToast(msg)
            }
        }
    }

    val briefingPreview = remember(
        state.activities,
        state.actionItems,
        state.gearLoans,
        state.volunteerShiftBoard.pendingClaims,
    ) {
        V800CommandSuite.buildChairMorningAudioBriefing(state)
    }

    BentoCard {
        SectionHeaderRow(
            title = "🎙️ Voice Field Notes & 🔊 20s Chair Audio Briefing",
            subtitle = "Hands-free spoken status digest of your own events + 1-tap offline voice dictation into Action Items, Event AAR Fixes, or 2nd-Wed Roundtable Notes.",
            trailing = {
                Button(
                    onClick = {
                        PixelPaVoiceAnnouncer.speak(context, briefingPreview)
                        onShowToast("Speaking 20-second Chair Audio Briefing...")
                    },
                ) {
                    Text("🔊 Briefing")
                }
            },
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = briefingPreview,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VoiceMemoBucket.allOrdered.forEach { (key, label) ->
                FilterChip(
                    selected = selectedBucket == key,
                    onClick = { selectedBucket = key },
                    label = { Text(label) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak Frontier Field Note (${VoiceMemoBucket.label(selectedBucket)})")
                    }
                    runCatching { speechLauncher.launch(intent) }.onFailure {
                        onShowToast("Voice recognition unavailable — type note on the right")
                    }
                },
            ) {
                Text("🎙️ Speak")
            }
            OutlinedTextField(
                value = draftMemo,
                onValueChange = { draftMemo = it },
                label = { Text("Or quick-type field memo...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (draftMemo.isNotBlank()) {
                Button(
                    onClick = {
                        val (nextState, msg) = V800CommandSuite.fileVoiceFieldMemoIntoState(
                            state = state,
                            transcript = draftMemo,
                            targetBucket = selectedBucket,
                            orgSection = activeOrgSection,
                            sourceDevice = "PIXEL_PHONE",
                        )
                        draftMemo = ""
                        onUpdateState(nextState)
                        onShowToast(msg)
                    },
                ) {
                    Text("File")
                }
            }
        }

        if (state.voiceFieldMemos.isNotEmpty()) {
            state.voiceFieldMemos.take(4).forEach { memo ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = memo.transcript,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${VoiceMemoBucket.label(memo.targetBucket)} • ${memo.sourceDevice.replace('_', ' ')} • ${memo.createdAtLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Copper400,
                            )
                        }
                        IconButton(
                            onClick = {
                                onUpdateState(
                                    state.copy(voiceFieldMemos = state.voiceFieldMemos.filterNot { it.id == memo.id })
                                )
                            },
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove memo")
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. FACILITY, RANGE & COI REQUEST PACKET (COLE EXT. 1218 & ABBY EXT. 1233)
// =========================================================================

@Composable
fun V800FacilityAndCoiPacketCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCreateDialog by remember { mutableStateOf(false) }

    val coleEmail = state.leadershipContacts.firstOrNull { it.id == "hmc-camping-support" }?.email.orEmpty()
    val abbyEmail = state.leadershipContacts.firstOrNull { it.id == "district-executive" }?.email.orEmpty()
    val recipients = remember(coleEmail, abbyEmail) {
        listOf(coleEmail, abbyEmail).filter { it.isNotBlank() }.toTypedArray()
    }

    BentoCard {
        SectionHeaderRow(
            title = "HMSR Facility, Range & COI Requests (ext. 1218 / 1233)",
            subtitle = "Prepare camp/range reservations for Cole Mitchell (ext. 1218) & non-council COI requests for Abby Rose Wertman (ext. 1233) with 1-tap Gmail PDF attachment.",
            trailing = {
                AssistChip(
                    onClick = { showCreateDialog = true },
                    label = { Text("+ Request") },
                )
            },
        )

        if (state.facilityRequests.isEmpty()) {
            Text(
                text = "No facility or COI requests created yet — tap '+ Request' when booking HMSR ranges/pavilions or requesting a school/fairgrounds COI.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.facilityRequests.take(15).forEach { req ->
            val tone = when (req.status) {
                FacilityRequestStatus.CONFIRMED -> HorizonVerdictTone.GOOD
                FacilityRequestStatus.SENT_TO_COLE_ABBY -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.NEUTRAL
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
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
                            Text(
                                text = "${req.facilityOrHolderName} • ${req.activityTitle.ifBlank { "District Activity" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${FacilityRequestKind.label(req.requestKind)} • ${req.eventDate.ifBlank { "Date TBD" }} • ${req.setupWindow}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Copper400,
                            )
                            if (req.rangesAndAreas.isNotBlank()) {
                                Text(
                                    text = "Areas/Ranges: ${req.rangesAndAreas} • Est. ${req.estimatedHeadcount} ppl",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        StatusPill(
                            label = FacilityRequestStatus.label(req.status),
                            tone = tone,
                            onClick = {
                                val nextSt = FacilityRequestStatus.next(req.status)
                                onUpdateState(
                                    state.copy(
                                        facilityRequests = state.facilityRequests.map {
                                            if (it.id == req.id) it.copy(status = nextSt) else it
                                        }
                                    )
                                )
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                val body = V800CommandSuite.buildFacilityAndCoiPacketText(req, state.profile)
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        PdfExporter.emailOnePageBriefPdf(
                                            context = context,
                                            recipientEmails = recipients,
                                            emailSubject = "Frontier District ${FacilityRequestKind.label(req.requestKind)} — ${req.activityTitle.ifBlank { req.facilityOrHolderName }}",
                                            emailBody = "Hi Cole & Abby,\n\nAttached is our Frontier District ${FacilityRequestKind.label(req.requestKind)} for ${req.activityTitle.ifBlank { req.facilityOrHolderName }} (${req.eventDate.ifBlank { "TBD" }}).\n\nThank you,\n${state.profile.name}\n${state.profile.roleTitle}",
                                            fileNameStem = "frontier-facility-coi-${req.id}",
                                            eyebrow = "Beaver Family Service Center • Cole Mitchell (ext. 1218) & Abby Wertman (ext. 1233)",
                                            headline = FacilityRequestKind.label(req.requestKind),
                                            subhead = "${req.activityTitle.ifBlank { "Frontier District" }} • ${req.facilityOrHolderName} (${req.eventDate.ifBlank { "TBD" }})",
                                            bodyText = body,
                                        )
                                    }
                                }
                            },
                        ) {
                            Text("📧 Email PDF (Cole & Abby)")
                        }
                        FilledTonalButton(
                            onClick = {
                                val body = V800CommandSuite.buildFacilityAndCoiPacketText(req, state.profile)
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        PdfExporter.shareOnePageBriefPdf(
                                            context = context,
                                            fileNameStem = "frontier-facility-coi-${req.id}",
                                            eyebrow = "Beaver Family Service Center • ext. 1218 & ext. 1233",
                                            headline = FacilityRequestKind.label(req.requestKind),
                                            subhead = "${req.activityTitle.ifBlank { "Frontier District" }} • ${req.facilityOrHolderName}",
                                            bodyText = body,
                                        )
                                    }
                                }
                            },
                        ) {
                            Text("1-Page PDF")
                        }
                        TextButton(
                            onClick = {
                                onUpdateState(
                                    state.copy(facilityRequests = state.facilityRequests.filterNot { it.id == req.id })
                                )
                            },
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var kind by remember { mutableStateOf(FacilityRequestKind.HMSR_CAMP_FACILITY) }
        var selectedActId by remember { mutableStateOf(state.activities.firstOrNull()?.id.orEmpty()) }
        val linkedAct = state.activities.firstOrNull { it.id == selectedActId }
        var actTitle by remember(linkedAct) { mutableStateOf(linkedAct?.title.orEmpty()) }
        var eventDate by remember(linkedAct) { mutableStateOf(linkedAct?.targetDate.orEmpty()) }
        var facilityName by remember(linkedAct) {
            mutableStateOf(linkedAct?.venue?.ifBlank { "Hawk Mountain Scout Reservation" } ?: "Hawk Mountain Scout Reservation")
        }
        var holderAddr by remember { mutableStateOf("") }
        var setupWin by remember { mutableStateOf("7:00 AM – 3:00 PM") }
        var ranges by remember { mutableStateOf("") }
        var headcount by remember { mutableStateOf("75") }
        var stcaLead by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Facility, Range or COI Packet") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = kind == FacilityRequestKind.HMSR_CAMP_FACILITY,
                            onClick = { kind = FacilityRequestKind.HMSR_CAMP_FACILITY },
                            label = { Text("HMSR / Camp Range") },
                        )
                        FilterChip(
                            selected = kind == FacilityRequestKind.NON_COUNCIL_COI,
                            onClick = { kind = FacilityRequestKind.NON_COUNCIL_COI },
                            label = { Text("Non-Council COI") },
                        )
                    }
                    if (state.activities.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            state.activities.take(20).forEach { a ->
                                FilterChip(
                                    selected = selectedActId == a.id,
                                    onClick = { selectedActId = a.id },
                                    label = { Text(a.title) },
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = actTitle, onValueChange = { actTitle = it }, label = { Text("Event Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = eventDate, onValueChange = { eventDate = it }, label = { Text("Event Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = facilityName, onValueChange = { facilityName = it }, label = { Text("Camp / Certificate Holder Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (kind == FacilityRequestKind.NON_COUNCIL_COI) {
                        OutlinedTextField(value = holderAddr, onValueChange = { holderAddr = it }, label = { Text("Certificate Holder Street Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = setupWin, onValueChange = { setupWin = it }, label = { Text("Setup / Teardown Hours") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ranges, onValueChange = { ranges = it }, label = { Text("Pavilions / Ranges / Halls Needed") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = headcount, onValueChange = { headcount = it }, label = { Text("Estimated Total Headcount") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = stcaLead, onValueChange = { stcaLead = it }, label = { Text("Rangemaster / STCA / On-Site Safety Lead") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Special COI / Gate Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = facilityName.isNotBlank(),
                    onClick = {
                        val entry = FacilityCoiRequestEntry(
                            id = "fac-${System.currentTimeMillis()}",
                            activityId = selectedActId,
                            activityTitle = actTitle.trim(),
                            eventDate = eventDate.trim(),
                            requestKind = kind,
                            facilityOrHolderName = facilityName.trim(),
                            holderAddress = holderAddr.trim(),
                            setupWindow = setupWin.trim(),
                            rangesAndAreas = ranges.trim(),
                            estimatedHeadcount = headcount.toIntOrNull() ?: 60,
                            stcaOrRangeLead = stcaLead.trim(),
                            notes = notes.trim(),
                        )
                        onUpdateState(state.copy(facilityRequests = listOf(entry) + state.facilityRequests))
                        showCreateDialog = false
                        onShowToast("Saved ${FacilityRequestKind.label(kind)} packet")
                    },
                ) {
                    Text("Save Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// =========================================================================
// 5. DISTRICT TRACK & GEAR LOAN SIGN-OUT TRACKER (WHEN UNITS BORROW GEAR)
// =========================================================================

@Composable
fun V800GearLoanTrackerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var showLoanDialog by remember { mutableStateOf(false) }

    BentoCard {
        SectionHeaderRow(
            title = "District Track & Gear Loan Sign-Outs",
            subtitle = "Track when a Frontier Pack or Troop borrows your Pinewood Derby track, timer, 5.00 oz scale, or canopies — with condition photo & 1-tap SMS return reminder.",
            trailing = {
                AssistChip(
                    onClick = { showLoanDialog = true },
                    label = { Text("+ Sign Out Gear") },
                )
            },
        )

        if (state.gearLoans.isEmpty()) {
            Text(
                text = "No gear currently signed out — tap '+ Sign Out Gear' whenever a Pack or Troop borrows district equipment.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.gearLoans.take(20).forEach { loan ->
            val overdue = loan.isOverdue(today)
            val badge = when {
                loan.isReturned -> "Returned ${loan.returnedDate} ✓"
                overdue -> "OVERDUE (Due ${loan.dueBackDate})"
                else -> "Out on Loan • Due ${loan.dueBackDate.ifBlank { "TBD" }}"
            }
            val tone = when {
                loan.isReturned -> HorizonVerdictTone.GOOD
                overdue -> HorizonVerdictTone.URGENT
                else -> HorizonVerdictTone.WARN
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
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
                            Text(
                                text = "${loan.gearName} → ${loan.borrowerUnit}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = listOfNotNull(
                                    loan.borrowerContactName.takeIf { it.isNotBlank() },
                                    loan.borrowerPhone.takeIf { it.isNotBlank() },
                                    "Out ${loan.checkoutDate}",
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Copper400,
                            )
                            if (loan.conditionNotes.isNotBlank()) {
                                Text(
                                    text = "Condition: ${loan.conditionNotes}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        StatusPill(label = badge, tone = tone)
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!loan.isReturned) {
                            Button(
                                onClick = {
                                    onUpdateState(
                                        state.copy(
                                            gearLoans = state.gearLoans.map {
                                                if (it.id == loan.id) it.copy(returnedDate = LocalDate.now().toString()) else it
                                            }
                                        )
                                    )
                                    onShowToast("Marked ${loan.gearName} returned ✓")
                                },
                            ) {
                                Text("Mark Returned ✓")
                            }
                            if (loan.borrowerPhone.isNotBlank()) {
                                FilledTonalButton(
                                    onClick = {
                                        FieldIntents.sendSms(
                                            context,
                                            loan.borrowerPhone,
                                            V800CommandSuite.buildGearLoanReturnSms(loan, state.profile),
                                        )
                                    },
                                ) {
                                    Text("💬 SMS Reminder")
                                }
                            }
                        }
                        TextButton(
                            onClick = {
                                onUpdateState(state.copy(gearLoans = state.gearLoans.filterNot { it.id == loan.id }))
                            },
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showLoanDialog) {
        var gearName by remember { mutableStateOf(state.gearTotes.firstOrNull()?.label.orEmpty()) }
        var borrowerUnit by remember { mutableStateOf("") }
        var contactName by remember { mutableStateOf("") }
        var contactPhone by remember { mutableStateOf("") }
        var dueDate by remember { mutableStateOf(LocalDate.now().plusDays(14).toString()) }
        var condNotes by remember { mutableStateOf("") }
        var photoDataUrl by remember { mutableStateOf("") }

        val camLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicturePreview(),
        ) { bmp ->
            if (bmp != null) {
                photoDataUrl = V800CommandSuite.encodeCompactLostFoundPhotoDataUrl(bmp)
            }
        }

        AlertDialog(
            onDismissRequest = { showLoanDialog = false },
            title = { Text("Sign Out District Gear to Unit") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.gearTotes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            state.gearTotes.take(15).forEach { t ->
                                FilterChip(
                                    selected = gearName == t.label,
                                    onClick = { gearName = t.label },
                                    label = { Text(t.label) },
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = gearName, onValueChange = { gearName = it }, label = { Text("Equipment / Tote Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = borrowerUnit, onValueChange = { borrowerUnit = it }, label = { Text("Borrowing Pack or Troop") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text("Adult Leader Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Leader Mobile # (for 1-tap SMS reminder)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Return Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = condNotes, onValueChange = { condNotes = it }, label = { Text("Condition / Included Parts Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FilledTonalButton(
                        onClick = { runCatching { camLauncher.launch(null) } },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (photoDataUrl.isBlank()) "📷 Optional Condition Photo" else "📷 Condition Photo Captured ✓")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = gearName.isNotBlank() && borrowerUnit.isNotBlank(),
                    onClick = {
                        val loan = GearLoanEntry(
                            id = "loan-${System.currentTimeMillis()}",
                            gearName = gearName.trim(),
                            borrowerUnit = borrowerUnit.trim(),
                            borrowerContactName = contactName.trim(),
                            borrowerPhone = contactPhone.trim(),
                            checkoutDate = LocalDate.now().toString(),
                            dueBackDate = dueDate.trim(),
                            conditionNotes = condNotes.trim(),
                            photoDataUrl = photoDataUrl,
                        )
                        onUpdateState(state.copy(gearLoans = listOf(loan) + state.gearLoans))
                        showLoanDialog = false
                        onShowToast("Signed out ${loan.gearName} to ${loan.borrowerUnit}")
                    },
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLoanDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// =========================================================================
// 6. CUSTOM COMPETITION SCORECARD BUILDER (+ JUDGE QR & AWARDS PDF)
// =========================================================================

@Composable
fun V800CustomCompetitionCard(
    state: ActivitiesHubState,
    trackScope: String,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scopedComps = remember(state.customCompetitions, trackScope) {
        state.customCompetitions.filter { it.track == trackScope }
    }
    var selectedCompId by remember(scopedComps) {
        mutableStateOf(scopedComps.firstOrNull()?.id.orEmpty())
    }
    val activeComp = scopedComps.firstOrNull { it.id == selectedCompId } ?: scopedComps.firstOrNull()

    var showCreateCompDialog by remember { mutableStateOf(false) }
    var showAddScoreDialog by remember { mutableStateOf(false) }
    var showQrModal by remember { mutableStateOf(false) }
    var showCameraMerge by remember { mutableStateOf(false) }

    BentoCard {
        SectionHeaderRow(
            title = "🏆 Custom Competition Scorecard Builder",
            subtitle = "Create custom 1–6 criteria rubrics for any event you add (Camporee games, cooking contest, knot relay, STEM day) — zero youth PII, offline Judge QR & Gym-TV Mode 5.",
            trailing = {
                AssistChip(
                    onClick = { showCreateCompDialog = true },
                    label = { Text("+ Scorecard") },
                )
            },
        )

        if (scopedComps.isEmpty()) {
            Text(
                text = "No custom scorecards in this section yet — tap '+ Scorecard' to build a custom rubric for your event.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedComps.forEach { comp ->
                    FilterChip(
                        selected = activeComp?.id == comp.id,
                        onClick = { selectedCompId = comp.id },
                        label = { Text(comp.title) },
                    )
                }
            }
        }

        if (activeComp != null) {
            val standings = remember(activeComp) {
                V800CommandSuite.computeCustomCompetitionStandings(activeComp)
            }

            Text(
                text = "Rubric (${activeComp.maxPossiblePoints} pts): " +
                    activeComp.criteria.joinToString(" • ") { "${it.label} (${it.maxPoints})" },
                style = MaterialTheme.typography.labelMedium,
                color = Copper400,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { showAddScoreDialog = true }) {
                    Text("+ Score Team")
                }
                FilledTonalButton(onClick = { showQrModal = true }) {
                    Text("📱 Judge QR")
                }
                FilledTonalButton(onClick = { showCameraMerge = true }) {
                    Text("📷 Scan Judge QR")
                }
                if (standings.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = {
                            val body = V800CommandSuite.buildCustomCompetitionAwardsPdfBody(
                                activeComp,
                                standings,
                                state.profile,
                            )
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    PdfExporter.shareOnePageBriefPdf(
                                        context = context,
                                        fileNameStem = "frontier-comp-${activeComp.id}",
                                        eyebrow = "${state.profile.districtName} • ${ActivityTrack.label(activeComp.track)}",
                                        headline = "${activeComp.title} Standings",
                                        subhead = "Max ${activeComp.maxPossiblePoints} pts • ${standings.size} Team(s) Ranked • Zero Youth PII",
                                        bodyText = body,
                                    )
                                }
                            }
                        },
                    ) {
                        Text("Awards PDF")
                    }
                }
                TextButton(
                    onClick = {
                        onUpdateState(
                            state.copy(customCompetitions = state.customCompetitions.filterNot { it.id == activeComp.id })
                        )
                        onShowToast("Deleted scorecard ${activeComp.title}")
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }

            standings.take(20).forEach { st ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${st.rank} ${st.unitLabel} • ${st.teamOrDenName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = st.breakdownSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${st.totalPoints}/${st.maxPossiblePoints}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldAccent,
                        )
                    }
                }
            }
        }
    }

    if (showCreateCompDialog) {
        var title by remember { mutableStateOf("") }
        var c1Label by remember { mutableStateOf("Skill & Execution") }
        var c1Max by remember { mutableStateOf("40") }
        var c2Label by remember { mutableStateOf("Teamwork & Spirit") }
        var c2Max by remember { mutableStateOf("30") }
        var c3Label by remember { mutableStateOf("Safety & Presentation") }
        var c3Max by remember { mutableStateOf("30") }
        var c4Label by remember { mutableStateOf("") }
        var c4Max by remember { mutableStateOf("20") }

        AlertDialog(
            onDismissRequest = { showCreateCompDialog = false },
            title = { Text("New Custom Competition Scorecard") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Competition Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = c1Label, onValueChange = { c1Label = it }, label = { Text("Criterion 1") }, singleLine = true, modifier = Modifier.weight(2f))
                        OutlinedTextField(value = c1Max, onValueChange = { c1Max = it }, label = { Text("Max") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = c2Label, onValueChange = { c2Label = it }, label = { Text("Criterion 2") }, singleLine = true, modifier = Modifier.weight(2f))
                        OutlinedTextField(value = c2Max, onValueChange = { c2Max = it }, label = { Text("Max") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = c3Label, onValueChange = { c3Label = it }, label = { Text("Criterion 3") }, singleLine = true, modifier = Modifier.weight(2f))
                        OutlinedTextField(value = c3Max, onValueChange = { c3Max = it }, label = { Text("Max") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = c4Label, onValueChange = { c4Label = it }, label = { Text("Criterion 4 (Optional)") }, singleLine = true, modifier = Modifier.weight(2f))
                        OutlinedTextField(value = c4Max, onValueChange = { c4Max = it }, label = { Text("Max") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && c1Label.isNotBlank(),
                    onClick = {
                        val crits = buildList {
                            add(CustomCompCriterion("c1", c1Label.trim(), (c1Max.toIntOrNull() ?: 40).coerceIn(1, 200)))
                            if (c2Label.isNotBlank()) add(CustomCompCriterion("c2", c2Label.trim(), (c2Max.toIntOrNull() ?: 30).coerceIn(1, 200)))
                            if (c3Label.isNotBlank()) add(CustomCompCriterion("c3", c3Label.trim(), (c3Max.toIntOrNull() ?: 30).coerceIn(1, 200)))
                            if (c4Label.isNotBlank()) add(CustomCompCriterion("c4", c4Label.trim(), (c4Max.toIntOrNull() ?: 20).coerceIn(1, 200)))
                        }
                        val created = CustomCompetition(
                            id = "cc-${System.currentTimeMillis()}",
                            title = title.trim(),
                            track = trackScope,
                            criteria = crits,
                        )
                        onUpdateState(state.copy(customCompetitions = listOf(created) + state.customCompetitions))
                        selectedCompId = created.id
                        showCreateCompDialog = false
                        onShowToast("Created custom scorecard: ${created.title}")
                    },
                ) {
                    Text("Create Scorecard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCompDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAddScoreDialog && activeComp != null) {
        var unitLbl by remember { mutableStateOf("") }
        var teamLbl by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var scoreInputs by remember(activeComp.id) {
            mutableStateOf(activeComp.criteria.associate { it.id to it.maxPoints.toString() })
        }

        AlertDialog(
            onDismissRequest = { showAddScoreDialog = false },
            title = { Text("Score Team — ${activeComp.title}") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = unitLbl, onValueChange = { unitLbl = it }, label = { Text("Unit # (Zero Youth PII)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = teamLbl, onValueChange = { teamLbl = it }, label = { Text("Patrol / Den / Entry #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    activeComp.criteria.forEach { crit ->
                        OutlinedTextField(
                            value = scoreInputs[crit.id].orEmpty(),
                            onValueChange = { v -> scoreInputs = scoreInputs + (crit.id to v) },
                            label = { Text("${crit.label} (0–${crit.maxPoints} pts)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Judge Feedback Note (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = unitLbl.isNotBlank() || teamLbl.isNotBlank(),
                    onClick = {
                        val parsedScores = activeComp.criteria.associate { crit ->
                            crit.id to (scoreInputs[crit.id]?.toIntOrNull() ?: 0).coerceIn(0, crit.maxPoints)
                        }
                        val entry = CustomCompEntry(
                            id = "cce-${System.currentTimeMillis()}",
                            unitLabel = unitLbl.trim().ifBlank { "Frontier Unit" },
                            teamOrDenName = teamLbl.trim().ifBlank { "Team 1" },
                            scoresByCriterionId = parsedScores,
                            judgeNotes = notes.trim(),
                        )
                        val updatedComp = activeComp.copy(entries = activeComp.entries + entry)
                        onUpdateState(
                            state.copy(
                                customCompetitions = state.customCompetitions.map {
                                    if (it.id == activeComp.id) updatedComp else it
                                }
                            )
                        )
                        showAddScoreDialog = false
                        onShowToast("Recorded score for ${entry.unitLabel} • ${entry.teamOrDenName}")
                    },
                ) {
                    Text("Save Score")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddScoreDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showQrModal && activeComp != null) {
        val qrPayload = remember(activeComp) { V800CommandSuite.encodeCustomCompetitionQr(activeComp) }
        val qrBmp = remember(qrPayload) { QrCodeGenerator.renderBitmap(qrPayload, 420) }
        AlertDialog(
            onDismissRequest = { showQrModal = false },
            title = { Text("Offline Judge QR — ${activeComp.title}") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        bitmap = qrBmp.asImageBitmap(),
                        contentDescription = "Custom Competition Judge QR",
                        modifier = Modifier.size(210.dp),
                    )
                    Text(
                        text = "Chief Judge scans this QR to merge ${activeComp.entries.size} team score(s) 100% offline.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrModal = false }) { Text("Done") }
            },
        )
    }

    if (showCameraMerge && activeComp != null) {
        CameraQrScannerDialog(
            title = "Scan Station Judge Custom Scorecard QR",
            subtitle = "Point your Pixel camera at any Station Judge Custom Scorecard QR (FAH1|CCOMP|...).",
            onDismiss = { showCameraMerge = false },
            onQrDetected = { raw ->
                val merged = V800CommandSuite.mergeCustomCompetitionQrIntoComp(activeComp, raw)
                if (merged != null) {
                    val (updatedComp, count) = merged
                    onUpdateState(
                        state.copy(
                            customCompetitions = state.customCompetitions.map {
                                if (it.id == activeComp.id) updatedComp else it
                            }
                        )
                    )
                    showCameraMerge = false
                    onShowToast("Merged $count team score(s) into ${activeComp.title}")
                }
            },
        )
    }
}

// =========================================================================
// 7. EVENT-DAY ZERO-PII PHOTO LOST & FOUND BOARD (SYNCED TO ?eventBoard)
// =========================================================================

@Composable
fun V800LostAndFoundBoardCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    BentoCard {
        SectionHeaderRow(
            title = "🎒 Event-Day Photo Lost & Found (Live on ?eventBoard)",
            subtitle = "Snap a quick photo of lost jackets, water bottles, or handbooks (Zero Youth PII) — automatically appears on your Unit Leader Live Event Board QR so Leaders claim gear before leaving.",
            trailing = {
                AssistChip(
                    onClick = { showAddDialog = true },
                    label = { Text("+ Log Item") },
                )
            },
        )

        if (state.lostAndFoundItems.isEmpty()) {
            Text(
                text = "No Lost & Found items logged — tap '+ Log Item' on event day to post found items to HQ & your live Unit Leader Board.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.lostAndFoundItems.take(15).forEach { item ->
            val decodedBmp = remember(item.photoDataUrl) {
                runCatching {
                    if (item.photoDataUrl.startsWith("data:image")) {
                        val b64 = item.photoDataUrl.substringAfter("base64,")
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else null
                }.getOrNull()
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (decodedBmp != null) {
                        Image(
                            bitmap = decodedBmp.asImageBitmap(),
                            contentDescription = item.description,
                            modifier = Modifier.size(54.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${item.itemCode} • ${item.description}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Found: ${item.foundAtZone} • Pickup: ${item.pickupLocation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Copper400,
                        )
                    }
                    FilterChip(
                        selected = item.isClaimed,
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    lostAndFoundItems = state.lostAndFoundItems.map {
                                        if (it.id == item.id) {
                                            val next = !it.isClaimed
                                            it.copy(isClaimed = next, claimedByUnit = if (next) "Claimed at HQ ✓" else "")
                                        } else it
                                    }
                                )
                            )
                        },
                        label = { Text(if (item.isClaimed) "Claimed ✓" else "At HQ") },
                    )
                    IconButton(
                        onClick = {
                            onUpdateState(
                                state.copy(lostAndFoundItems = state.lostAndFoundItems.filterNot { it.id == item.id })
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete")
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var desc by remember { mutableStateOf("") }
        var zone by remember { mutableStateOf("Station Area") }
        var pickup by remember { mutableStateOf("HQ Check-In Canopy") }
        var photoUrl by remember { mutableStateOf("") }

        val cameraLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicturePreview(),
        ) { bmp ->
            if (bmp != null) {
                photoUrl = V800CommandSuite.encodeCompactLostFoundPhotoDataUrl(bmp)
            }
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Log Event-Day Lost & Found Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Item Description (Zero Youth PII)") },
                        placeholder = { Text("Blue Hooded Jacket / Green Water Bottle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = zone,
                        onValueChange = { zone = it },
                        label = { Text("Where Found") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = pickup,
                        onValueChange = { pickup = it },
                        label = { Text("Pickup Location") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilledTonalButton(
                        onClick = { runCatching { cameraLauncher.launch(null) } },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (photoUrl.isBlank()) "📷 Snap Item Photo" else "📷 Photo Attached ✓")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = desc.isNotBlank(),
                    onClick = {
                        val nextNum = state.lostAndFoundItems.size + 1
                        val entry = LostAndFoundItem(
                            id = "lf-${System.currentTimeMillis()}",
                            itemCode = "LF-${"%02d".format(nextNum)}",
                            description = desc.trim(),
                            foundAtZone = zone.trim().ifBlank { "Station Area" },
                            pickupLocation = pickup.trim().ifBlank { "HQ Check-In Canopy" },
                            photoDataUrl = photoUrl,
                        )
                        onUpdateState(state.copy(lostAndFoundItems = listOf(entry) + state.lostAndFoundItems))
                        showAddDialog = false
                        onShowToast("Posted ${entry.itemCode} — Refresh Live Unit Board to broadcast")
                    },
                ) {
                    Text("Save Item")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// =========================================================================
// 8. 1-TAP PRE-ADDRESSED GMAIL + PDF ATTACHMENT DISPATCH HUB
// =========================================================================

@Composable
fun V800QuickCommsDispatchCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    fun emailFor(contactId: String): Array<String> {
        val em = state.leadershipContacts.firstOrNull { it.id == contactId }?.email?.trim().orEmpty()
        return if (em.isNotBlank()) arrayOf(em) else emptyArray()
    }

    BentoCard {
        SectionHeaderRow(
            title = "📧 1-Tap Pre-Addressed Gmail + Attached PDF Dispatch",
            subtitle = "Generates the official 1-Page PDF in the background and opens Gmail pre-addressed to Beaver Family Service Center staff or Frontier Key 3 with the PDF already attached.",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val body = ActivitiesDomainLogic.buildCouncilActivitiesCommitteeReport(state, today)
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            PdfExporter.emailOnePageBriefPdf(
                                context = context,
                                recipientEmails = emailFor("district-executive"),
                                emailSubject = "Frontier District ${state.selectedCycleYear} 18-Month Activity Dates — ${state.profile.name}",
                                emailBody = "Hi Abby,\n\nAttached is our Frontier District 18-Month Council Activities Committee date sheet for ${state.selectedCycleYear}.\n\nThanks,\n${state.profile.name}",
                                fileNameStem = "frontier-18m-dates-${state.selectedCycleYear}",
                                eyebrow = "Hawk Mountain Council • Abby Rose Wertman (ext. 1233)",
                                headline = "Frontier 18-Month Activity Dates",
                                subhead = "Submitted by ${state.profile.name} (${state.profile.roleTitle})",
                                bodyText = body,
                            )
                        }
                    }
                },
            ) {
                Text("📧 18m Dates → Abby (1233)")
            }

            FilledTonalButton(
                onClick = {
                    if (state.procurementItems.isEmpty()) {
                        onShowToast("Add at least 1 item in the Scout Shop Procurement Vault first")
                        return@FilledTonalButton
                    }
                    val body = V400CommandSuite.buildScoutShopProcurementPdfBody(
                        items = state.procurementItems,
                        profile = state.profile,
                        cycleYear = state.selectedCycleYear,
                    )
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            PdfExporter.emailOnePageBriefPdf(
                                context = context,
                                recipientEmails = emailFor("hmc-scout-shop-reg"),
                                emailSubject = "Frontier District Patches & Awards Order (${state.selectedCycleYear})",
                                emailBody = "Hi Victoria,\n\nAttached is our Frontier District Scout Shop patch, ribbon & awards order sheet.\n\nThanks,\n${state.profile.name}",
                                fileNameStem = "frontier-scout-shop-order-${state.selectedCycleYear}",
                                eyebrow = "Beaver Family Service Center • Victoria Krott (ext. 1210)",
                                headline = "Scout Shop & Awards Order",
                                subhead = "${state.profile.districtName} • ${state.selectedCycleYear}",
                                bodyText = body,
                            )
                        }
                    }
                },
            ) {
                Text("📧 Shop Order → Victoria (1210)")
            }

            FilledTonalButton(
                onClick = {
                    val body = V500CommandSuite.buildTonightRoundtablePacket(state, today)
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            PdfExporter.emailOnePageBriefPdf(
                                context = context,
                                recipientEmails = emailFor("district-commissioner"),
                                emailSubject = "Frontier District 2nd-Wed Roundtable Activities Packet",
                                emailBody = "Hi Andrew,\n\nAttached is tonight's Frontier District Activities Roundtable packet.\n\nThanks,\n${state.profile.name}",
                                fileNameStem = "frontier-roundtable-packet-$today",
                                eyebrow = "Frontier District • Andrew Rimby (District Commissioner)",
                                headline = "2nd-Wed Roundtable Activities Packet",
                                subhead = "Prepared by ${state.profile.name}",
                                bodyText = body,
                            )
                        }
                    }
                },
            ) {
                Text("📧 RT Packet → Andrew Rimby")
            }
        }
    }
}
