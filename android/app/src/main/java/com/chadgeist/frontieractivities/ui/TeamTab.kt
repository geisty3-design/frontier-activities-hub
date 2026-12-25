package com.chadgeist.frontieractivities.ui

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.*
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.PdfExporter
import java.time.LocalDate

@Composable
fun TeamTab(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    openAddMemberOnLaunch: Boolean = false,
    onConsumeAddMemberLaunch: () -> Unit = {},
    organizationScope: String = "ALL",
) {
    val context = LocalContext.current
    var trackFilter by remember { mutableStateOf("ALL") }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<SupportTeamMember?>(null) }
    var editingLeader by remember { mutableStateOf<LeadershipContact?>(null) }

    LaunchedEffect(openAddMemberOnLaunch) {
        if (openAddMemberOnLaunch) {
            showAddMemberDialog = true
            onConsumeAddMemberLaunch()
        }
    }

    val cubCount = state.teamMembers.count { it.focusTrack == ActivityTrack.CUB_SCOUTS }
    val bsaCount = state.teamMembers.count { it.focusTrack == ActivityTrack.SCOUTS_BSA }
    val dcCount = state.teamMembers.count { it.focusTrack == ActivityTrack.DAY_CAMP }
    val appointedCount = state.teamMembers.count { it.stage == TeamMemberStage.APPOINTED }

    val visibleMembers = remember(state.teamMembers, trackFilter) {
        if (trackFilter == "ALL") state.teamMembers
        else state.teamMembers.filter { it.focusTrack == trackFilter }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (organizationScope == "ALL") {
            PhotographicStageCard(
                photoResId = R.drawable.photo_trail_bridge,
                eyebrow = "Ad-Hoc Activities Support Team",
                title = "Recruit, Brief & Appoint Team",
                subtitle = "3 Focus Tracks: Cub Scout Events (3) • Scouts BSA First Aid Meet • District Day Camp Support",
                stats = listOf(
                    "Cubs Track" to "$cubCount",
                    "First Aid Track" to "$bsaCount",
                    "Day Camp" to "$dcCount",
                    "Appointed" to "$appointedCount/${state.teamMembers.size}",
                ),
            )
        }

        if (organizationScope == "ALL" || organizationScope == "SUPPORT_TEAM") {
        // v7.0.0 Zero-Login Volunteer Self-Signup & Station Shift Board (?volunteerBoard=<CODE>)
        V700VolunteerShiftBoardCard(
            state = state,
            onUpdateState = onUpdateState,
            onShowToast = onShowToast,
        )

        // Recruiting CTA + Official Position Description PDF Share
        BentoCard {
            SectionHeaderRow(
                title = "Ad-Hoc Support Team Roster",
                subtitle = "Assign FRS radio channels, arrival times & share 1-Page Volunteer Station Briefing PDFs.",
                trailing = {
                    Button(onClick = { showAddMemberDialog = true }) {
                        Text("+ Recruit")
                    }
                },
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "ALL" to "All (${state.teamMembers.size})",
                    ActivityTrack.CUB_SCOUTS to "Cub Scouts ($cubCount)",
                    ActivityTrack.SCOUTS_BSA to "First Aid Meet ($bsaCount)",
                    ActivityTrack.DAY_CAMP to "Day Camp ($dcCount)",
                ).forEach { (k, lbl) ->
                    FilterChip(
                        selected = trackFilter == k,
                        onClick = { trackFilter = k },
                        label = { Text(lbl) },
                    )
                }
                AssistChip(
                    onClick = {
                        val pdBody = buildString {
                            append("POSITION OVERVIEW\n")
                            append("District Activities Support Team Member is part of Frontier District's ad-hoc team providing program support in youth activities across one of three focused lanes:\n\n")
                            append("THREE FOCUS OPTIONS (PICK ONE)\n")
                            append("• CUB SCOUTS: Promote & support one of three yearly Frontier Cub Scout events (Fall Event, Pinewood Derby, or Spring Event).\n")
                            append("• SCOUTS BSA: Promote & support the yearly Frontier Scouts BSA First Aid Meet (held in the Fall).\n")
                            append("• DISTRICT DAY CAMP: Promote & support supplemental activity stations or volunteer positions at Frontier District Day Camp.\n\n")
                            append("RESPONSIBLE TO & SUPPORTED BY\n")
                            append("• District Activities Lead (${state.profile.name})\n")
                            append("• District Vice-Chair of Program\n")
                            append("• Frontier District Executive\n\n")
                            append("TERM OF SERVICE\n")
                            append("• Appointed annually through the District Nominating Committee & District Activities Lead.\n")
                        }
                        PdfExporter.shareOnePageBriefPdf(
                            context = context,
                            fileNameStem = "frontier-activities-support-team-role",
                            eyebrow = "Hawk Mountain Council • Frontier District",
                            headline = "Activities Support Team Member",
                            subhead = "1-Page Role Overview • Pick 1 Focus Track (Cubs • First Aid Meet • Day Camp)",
                            bodyText = pdBody,
                        ).onFailure { onShowToast("Could not export Role PDF") }
                    },
                    label = { Text("Share Role PDF") },
                )
                AssistChip(
                    onClick = {
                        val brief = com.chadgeist.frontieractivities.util.V500CommandSuite.buildTrainingChairCredentialBrief(state)
                        PdfExporter.shareOnePageBriefPdf(
                            context = context,
                            fileNameStem = "frontier-training-ypt-readiness-${state.selectedCycleYear}",
                            eyebrow = "Frontier District • Adult Training & YPT Compliance",
                            headline = "Support Team Credential Readiness",
                            subhead = "Andrew Clifford Heizmann (Training Chair) • Abby Rose Wertman (DE, ext. 1233)",
                            bodyText = brief,
                        ).onFailure { onShowToast("Could not export Training Readiness PDF") }
                    },
                    label = { Text("YPT & Training PDF") },
                )
            }

            if (visibleMembers.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "No Support Team recruits logged in this lane yet.",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Tap '+ Recruit' to add a prospect or confirmed lead for Cub Fall/Pinewood/Spring, the Fall First Aid Meet, or Day Camp Support.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                visibleMembers.forEach { member ->
                    val stageTone = when (member.stage) {
                        TeamMemberStage.APPOINTED, TeamMemberStage.CONFIRMED -> HorizonVerdictTone.GOOD
                        TeamMemberStage.ASKED -> HorizonVerdictTone.WARN
                        else -> HorizonVerdictTone.NEUTRAL
                    }
                    val linkedAct = state.activities.firstOrNull { it.id == member.assignedActivityId }
                    val credVerdict = remember(member, linkedAct?.targetDate) {
                        com.chadgeist.frontieractivities.util.V500CommandSuite.evaluateMemberCredential(
                            member = member,
                            targetEventDate = ActivitiesDomainLogic.parseIsoDate(linkedAct?.targetDate.orEmpty()),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingMember = member },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${member.roleTitle} • ${ActivityTrack.label(member.focusTrack)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Arrival ${member.arrivalTime.ifBlank { "7:45 AM" }} • Radio ${member.radioChannel.ifBlank { "Ch 1 HQ" }}" +
                                            " • ${member.eventsServedCount} Evt / ${member.serviceHours}h" +
                                            (linkedAct?.let { " • ${it.title}" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldAccent,
                                    )
                                    Text(
                                        text = "${credVerdict.badge}: ${credVerdict.detail}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (credVerdict.tone) {
                                            HorizonVerdictTone.URGENT -> MaterialTheme.colorScheme.error
                                            HorizonVerdictTone.GOOD -> EmeraldAccent
                                            else -> Copper400
                                        },
                                    )
                                    if (member.notes.isNotBlank() && !state.privacyShieldActive) {
                                        Text(
                                            text = member.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Copper400,
                                        )
                                    }
                                }
                                StatusPill(
                                    label = TeamMemberStage.label(member.stage),
                                    tone = stageTone,
                                    onClick = {
                                        val nextStage = TeamMemberStage.next(member.stage)
                                        val appDate = if (nextStage == TeamMemberStage.APPOINTED && member.appointedDate.isBlank()) {
                                            LocalDate.now().toString()
                                        } else member.appointedDate
                                        onUpdateState(
                                            state.copy(
                                                teamMembers = state.teamMembers.map {
                                                    if (it.id == member.id) it.copy(stage = nextStage, appointedDate = appDate) else it
                                                }
                                            )
                                        )
                                    },
                                )
                            }

                            // 1-Tap Native Pixel Station Card PDF (w/ Tactical Site-Map), Certificate PDF, Log Service, Call / SMS / Email
                            val draft = ActivitiesDomainLogic.buildRecruitingInviteDraft(
                                focusTrack = member.focusTrack,
                                roleTitle = member.roleTitle,
                                chairName = state.profile.name,
                            )
                            val stationBrief = ActivitiesDomainLogic.buildVolunteerStationBriefing(
                                member = member,
                                activity = linkedAct,
                                profile = state.profile,
                            )
                            val matchedVenue = remember(linkedAct?.venue, state.venueDirectory) {
                                val vText = linkedAct?.venue.orEmpty()
                                state.venueDirectory.firstOrNull { vText.contains(it.name, ignoreCase = true) }
                            }
                            val matchedPins = remember(matchedVenue, state.venueMapPins) {
                                if (matchedVenue == null) emptyList()
                                else state.venueMapPins.filter { it.venueId == matchedVenue.id }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        PdfExporter.shareOnePageBriefPdf(
                                            context = context,
                                            fileNameStem = "station-card-${member.name}",
                                            eyebrow = "${state.profile.districtName} • Volunteer Station Card",
                                            headline = "${member.name} — ${member.roleTitle}",
                                            subhead = "Arrival ${member.arrivalTime} • Walkie-Talkie ${member.radioChannel}",
                                            bodyText = stationBrief,
                                            siteMapTitle = matchedVenue?.name,
                                            siteMapPins = matchedPins,
                                        ).onFailure { onShowToast("Could not export Station Card PDF") }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Station Card PDF")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        PdfExporter.shareVolunteerCertificatePdf(
                                            context = context,
                                            member = member,
                                            profile = state.profile,
                                            cycleYear = state.selectedCycleYear,
                                        ).onFailure { onShowToast("Could not export Certificate PDF") }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Certificate PDF")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                teamMembers = state.teamMembers.map {
                                                    if (it.id == member.id) {
                                                        it.copy(
                                                            eventsServedCount = it.eventsServedCount + 1,
                                                            serviceHours = it.serviceHours + 4,
                                                        )
                                                    } else it
                                                }
                                            )
                                        )
                                        onShowToast("Logged +1 Event & +4h for ${member.name}")
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("+1 Event (+4h)")
                                }
                                if (member.phone.isNotBlank()) {
                                    FilledTonalButton(
                                        onClick = { FieldIntents.dialPhone(context, member.phone) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Call")
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            val body = if (member.eventsServedCount > 0) {
                                                com.chadgeist.frontieractivities.util.V400CommandSuite.buildThankYouNote(member, state.profile)
                                            } else if (member.stage == TeamMemberStage.CONFIRMED || member.stage == TeamMemberStage.APPOINTED) {
                                                stationBrief
                                            } else draft
                                            FieldIntents.sendSms(context, member.phone, body)
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (member.eventsServedCount > 0) "Thank-You SMS" else "Text")
                                    }
                                }
                                if (member.email.isNotBlank()) {
                                    FilledTonalButton(
                                        onClick = {
                                            val body = if (member.eventsServedCount > 0) {
                                                com.chadgeist.frontieractivities.util.V400CommandSuite.buildThankYouNote(member, state.profile)
                                            } else if (member.stage == TeamMemberStage.CONFIRMED || member.stage == TeamMemberStage.APPOINTED) {
                                                stationBrief
                                            } else draft
                                            FieldIntents.sendEmail(
                                                context = context,
                                                email = member.email,
                                                subject = "Frontier District Activities — ${member.roleTitle}",
                                                draftBody = body,
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Email")
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        val note = com.chadgeist.frontieractivities.util.V400CommandSuite.buildThankYouNote(member, state.profile)
                                        FieldIntents.copyToClipboard(context, "Volunteer Thank-You", note)
                                        onShowToast("Copied volunteer thank-you note")
                                    },
                                ) {
                                    Text("Copy Thanks")
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Organization-Scoped Leadership Directory (Frontier District Committee OR Beaver Family Service Center Staff)
        val initialDirFilter = when (organizationScope) {
            "DISTRICT_COMMITTEE" -> "FRONTIER"
            "BEAVER_COUNCIL_STAFF" -> "COUNCIL"
            else -> "ALL"
        }
        var directoryFilter by remember(organizationScope) { mutableStateOf(initialDirFilter) }
        var showAddContactDialog by remember { mutableStateOf(false) }
        val filteredContacts = remember(state.leadershipContacts, directoryFilter) {
            when (directoryFilter) {
                "FRONTIER" -> state.leadershipContacts.filter {
                    it.relationship.contains("Frontier", ignoreCase = true)
                }
                "COUNCIL" -> state.leadershipContacts.filter {
                    it.relationship.contains("Beaver", ignoreCase = true) ||
                        it.relationship.contains("Council", ignoreCase = true) ||
                        it.phone.contains("926-3406")
                }
                else -> state.leadershipContacts
            }
        }

        if (organizationScope == "ALL" || organizationScope == "DISTRICT_COMMITTEE" || organizationScope == "BEAVER_COUNCIL_STAFF") {
            val dirTitle = when (organizationScope) {
                "DISTRICT_COMMITTEE" -> "Frontier District Key 3 & Committee Chairs"
                "BEAVER_COUNCIL_STAFF" -> "Beaver Family Service Center Staff (Hawk Mountain Council)"
                else -> "Frontier District & Beaver Family Service Center"
            }
            val dirSub = when (organizationScope) {
                "DISTRICT_COMMITTEE" -> "Frontier District Key 3 & operating committee chairs — tap any role to call, text, email, or edit."
                "BEAVER_COUNCIL_STAFF" -> "5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • Tap Call to auto-pause & dial any extension."
                else -> "Main Line (610) 926-3406 • Tap Call on any ext. to auto-pause & dial the extension."
            }

            BentoCard {
                SectionHeaderRow(
                    title = dirTitle,
                    subtitle = dirSub,
                    trailing = {
                        AssistChip(
                            onClick = { showAddContactDialog = true },
                            label = { Text("+ Contact") },
                        )
                    },
                )

                if (organizationScope != "DISTRICT_COMMITTEE") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (organizationScope == "ALL") {
                            listOf(
                                "ALL" to "All (${state.leadershipContacts.size})",
                                "FRONTIER" to "Frontier District",
                                "COUNCIL" to "Beaver Center Staff",
                            ).forEach { (key, lbl) ->
                                FilterChip(
                                    selected = directoryFilter == key,
                                    onClick = { directoryFilter = key },
                                    label = { Text(lbl) },
                                )
                            }
                        }
                        AssistChip(
                            onClick = { FieldIntents.dialPhone(context, FieldIntents.BEAVER_SERVICE_CENTER_MAIN_PHONE) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Main Line (610) 926-3406") },
                        )
                    }
                }

                filteredContacts.forEach { contact ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingLeader = contact },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = contact.roleTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Copper400,
                                )
                                Text(
                                    text = contact.personName.ifBlank { "+ Tap to assign name" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (contact.personName.isNotBlank()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        EmeraldAccent
                                    },
                                )
                                if (contact.phone.isNotBlank()) {
                                    Text(
                                        text = contact.phone,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldAccent,
                                    )
                                }
                                if (contact.notes.isNotBlank()) {
                                    Text(
                                        text = contact.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (contact.phone.isNotBlank()) {
                                    IconButton(onClick = { FieldIntents.dialPhone(context, contact.phone) }) {
                                        Icon(Icons.Outlined.Call, contentDescription = "Call ${contact.personName}")
                                    }
                                    if (!FieldIntents.hasExtension(contact.phone)) {
                                        IconButton(onClick = { FieldIntents.sendSms(context, contact.phone, "") }) {
                                            Icon(Icons.Outlined.Sms, contentDescription = "Text ${contact.personName}")
                                        }
                                    }
                                }
                                if (contact.email.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            FieldIntents.sendEmail(
                                                context,
                                                contact.email,
                                                "Frontier District Activities Update",
                                                "",
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Email, contentDescription = "Email ${contact.personName}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddContactDialog) {
            var newRole by remember { mutableStateOf("") }
            var newPerson by remember { mutableStateOf("") }
            var newPhone by remember { mutableStateOf("") }
            val defaultGroup = if (organizationScope == "BEAVER_COUNCIL_STAFF") {
                "Beaver Family Service Center Staff"
            } else {
                "Frontier District Leadership"
            }
            var newGroup by remember(organizationScope) { mutableStateOf(defaultGroup) }
            var newNotes by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { showAddContactDialog = false },
                title = { Text("Add Council or District Contact") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = newGroup.contains("Frontier"),
                                onClick = { newGroup = "Frontier District Leadership" },
                                label = { Text("Frontier District") },
                            )
                            FilterChip(
                                selected = newGroup.contains("Beaver"),
                                onClick = { newGroup = "Beaver Family Service Center Staff" },
                                label = { Text("Beaver Center") },
                            )
                        }
                        OutlinedTextField(value = newRole, onValueChange = { newRole = it }, label = { Text("Role / Position Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = newPerson, onValueChange = { newPerson = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = newPhone, onValueChange = { newPhone = it }, label = { Text("Phone or (610) 926-3406 ext. ####") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = newNotes, onValueChange = { newNotes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    Button(
                        enabled = newRole.isNotBlank() || newPerson.isNotBlank(),
                        onClick = {
                            val added = LeadershipContact(
                                id = "contact-${System.currentTimeMillis()}",
                                roleTitle = newRole.trim().ifBlank { "District / Council Partner" },
                                relationship = newGroup,
                                personName = newPerson.trim(),
                                phone = newPhone.trim(),
                                notes = newNotes.trim(),
                            )
                            onUpdateState(state.copy(leadershipContacts = state.leadershipContacts + added))
                            showAddContactDialog = false
                            onShowToast("Added ${added.personName.ifBlank { added.roleTitle }}")
                        },
                    ) {
                        Text("Add")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddContactDialog = false }) { Text("Cancel") }
                },
            )
        }
    }

    // Add / Edit Team Member Dialog (with Assigned Event, Arrival Time, Radio Channel & Gear Notes)
    if (showAddMemberDialog || editingMember != null) {
        val initial = editingMember
        var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
        var focusTrack by remember(initial) { mutableStateOf(initial?.focusTrack ?: ActivityTrack.CUB_SCOUTS) }
        var assignedActId by remember(initial) { mutableStateOf(initial?.assignedActivityId ?: "") }
        var roleTitle by remember(initial) { mutableStateOf(initial?.roleTitle ?: "Pinewood Derby Support") }
        var arrivalTime by remember(initial) { mutableStateOf(initial?.arrivalTime ?: "7:45 AM") }
        var radioChannel by remember(initial) { mutableStateOf(initial?.radioChannel ?: "Ch 1 HQ") }
        var stationGearNotes by remember(initial) { mutableStateOf(initial?.stationGearNotes ?: "") }
        var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
        var email by remember(initial) { mutableStateOf(initial?.email ?: "") }
        var stage by remember(initial) { mutableStateOf(initial?.stage ?: TeamMemberStage.PROSPECT) }
        var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
        var credTags by remember(initial) { mutableStateOf(initial?.credentialTags?.toSet() ?: emptySet()) }
        var yptExp by remember(initial) { mutableStateOf(initial?.yptExpirationDate ?: "") }
        var specExp by remember(initial) { mutableStateOf(initial?.specialtyCertExpirationDate ?: "") }

        val yearActivities = state.activities.filter { it.cycleYear == state.selectedCycleYear }

        AlertDialog(
            onDismissRequest = {
                showAddMemberDialog = false
                editingMember = null
            },
            title = { Text(if (initial == null) "Recruit Support Team Member" else "Edit Support Team Member") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Adult Volunteer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            ActivityTrack.CUB_SCOUTS to "Cub Scouts",
                            ActivityTrack.SCOUTS_BSA to "First Aid Meet",
                            ActivityTrack.DAY_CAMP to "Day Camp",
                        ).forEach { (k, lbl) ->
                            FilterChip(
                                selected = focusTrack == k,
                                onClick = { focusTrack = k },
                                label = { Text(lbl) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = roleTitle,
                        onValueChange = { roleTitle = it },
                        label = { Text("Event / Station Role") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        yearActivities.take(30).forEach { act ->
                            FilterChip(
                                selected = assignedActId == act.id,
                                onClick = { assignedActId = if (assignedActId == act.id) "" else act.id },
                                label = { Text(act.title) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("Ch 1 HQ", "Ch 3 Medical", "Ch 5 Reg/Parking", "Ch 7 Stations").forEach { ch ->
                            FilterChip(
                                selected = radioChannel == ch,
                                onClick = { radioChannel = ch },
                                label = { Text(ch) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = arrivalTime,
                        onValueChange = { arrivalTime = it },
                        label = { Text("Event-Day Arrival Time") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TeamMemberStage.ordered.forEach { st ->
                            FilterChip(
                                selected = stage == st,
                                onClick = { stage = st },
                                label = { Text(TeamMemberStage.label(st)) },
                            )
                        }
                    }

                    // Adult Training & Credential Tags (YPT, Hazardous Weather, BALOO, EMT, Rangemaster, 5-Yr STCA)
                    Text(
                        text = "Adult Credentials & Scouting America Training",
                        style = MaterialTheme.typography.labelMedium,
                        color = Copper400,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        com.chadgeist.frontieractivities.util.AdultCredentialTag.allOrdered.forEach { tag ->
                            val selected = credTags.contains(tag)
                            FilterChip(
                                selected = selected,
                                onClick = { credTags = if (selected) credTags - tag else credTags + tag },
                                label = { Text(com.chadgeist.frontieractivities.util.AdultCredentialTag.label(tag)) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = yptExp,
                            onValueChange = { yptExp = it },
                            label = { Text("YPT Expires") },
                            placeholder = { Text("2028-06-30") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = specExp,
                            onValueChange = { specExp = it },
                            label = { Text("Cert Expires") },
                            placeholder = { Text("2029-05-01") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Phone (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = stationGearNotes,
                        onValueChange = { stationGearNotes = it },
                        label = { Text("Station Supply Tote / Instructions") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Personal Notes / Unit Affiliation") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val saved = SupportTeamMember(
                            id = initial?.id ?: "tm-${System.currentTimeMillis()}",
                            name = name.trim(),
                            focusTrack = focusTrack,
                            assignedActivityId = assignedActId,
                            roleTitle = roleTitle.trim().ifBlank { "Support Team Member" },
                            phone = phone.trim(),
                            email = email.trim(),
                            stage = stage,
                            appointedDate = if (stage == TeamMemberStage.APPOINTED) {
                                initial?.appointedDate?.ifBlank { LocalDate.now().toString() } ?: LocalDate.now().toString()
                            } else "",
                            radioChannel = radioChannel,
                            arrivalTime = arrivalTime.trim().ifBlank { "7:45 AM" },
                            stationGearNotes = stationGearNotes.trim(),
                            notes = notes.trim(),
                            eventsServedCount = initial?.eventsServedCount ?: 0,
                            serviceHours = initial?.serviceHours ?: 0,
                            credentialTags = credTags.toList(),
                            yptExpirationDate = yptExp.trim(),
                            specialtyCertExpirationDate = specExp.trim(),
                        )
                        val nextList = if (initial == null) {
                            state.teamMembers + saved
                        } else {
                            state.teamMembers.map { if (it.id == saved.id) saved else it }
                        }
                        onUpdateState(state.copy(teamMembers = nextList))
                        showAddMemberDialog = false
                        editingMember = null
                        onShowToast("Saved Support Team member")
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    if (initial != null) {
                        TextButton(
                            onClick = {
                                onUpdateState(
                                    state.copy(teamMembers = state.teamMembers.filterNot { it.id == initial.id })
                                )
                                editingMember = null
                                onShowToast("Removed team member")
                            },
                        ) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = {
                            showAddMemberDialog = false
                            editingMember = null
                        },
                    ) {
                        Text("Cancel")
                    }
                }
            },
        )
    }

    // Edit Leadership Contact Dialog
    if (editingLeader != null) {
        val target = editingLeader!!
        var personName by remember(target) { mutableStateOf(target.personName) }
        var phone by remember(target) { mutableStateOf(target.phone) }
        var email by remember(target) { mutableStateOf(target.email) }
        var notes by remember(target) { mutableStateOf(target.notes) }

        AlertDialog(
            onDismissRequest = { editingLeader = null },
            title = { Text(target.roleTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = personName,
                        onValueChange = { personName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Coordination Notes") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = target.copy(
                            personName = personName.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            notes = notes.trim(),
                        )
                        onUpdateState(
                            state.copy(
                                leadershipContacts = state.leadershipContacts.map {
                                    if (it.id == updated.id) updated else it
                                }
                            )
                        )
                        editingLeader = null
                        onShowToast("Updated ${updated.roleTitle}")
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingLeader = null }) { Text("Cancel") }
            },
        )
    }
}
