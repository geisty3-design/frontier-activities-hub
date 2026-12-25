package com.chadgeist.frontieractivities.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.network.FieldhouseBridgeManager
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.CoralUrgent
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

// =========================================================================
// MODULE 1: ZERO-LOGIN VOLUNTEER SELF-SIGNUP & STATION SHIFT BOARD (?volunteerBoard=<CODE>)
// =========================================================================

@Composable
fun V700VolunteerShiftBoardCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }
    var selectedActId by remember(state.volunteerShiftBoard.focusedActivityId, yearActs) {
        mutableStateOf(
            state.volunteerShiftBoard.focusedActivityId.ifBlank { yearActs.firstOrNull()?.id.orEmpty() }
        )
    }
    var newRoleTitle by remember { mutableStateOf("") }
    var newStationLabel by remember { mutableStateOf("Station Bay") }
    var newTimeWindow by remember { mutableStateOf("8:00 AM – 12:00 PM") }
    var newNeeded by remember { mutableStateOf("2") }
    var showQr by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }

    val board = state.volunteerShiftBoard
    val joinUrl = remember(board.boardCode) {
        if (board.boardCode.isBlank()) ""
        else V700CommandSuite.buildVolunteerBoardJoinUrl(CloudSyncManager.getWebCompanionUrl(context), board.boardCode)
    }

    BentoCard {
        SectionHeaderRow(
            title = "Volunteer Self-Signup QR Board (?volunteerBoard)",
            subtitle = "Flash 1 QR at Roundtable so Scouters, parents & EMTs can view open shifts (zero login wall) and claim station slots directly into your Ad-Hoc Team.",
            trailing = {
                FilledTonalButton(
                    enabled = !syncing,
                    onClick = {
                        val code = board.boardCode.ifBlank { V700CommandSuite.generateVolunteerBoardCode() }
                        val nextLocal = state.copy(
                            volunteerShiftBoard = board.copy(
                                boardCode = code,
                                isOpen = true,
                                focusedActivityId = selectedActId,
                            )
                        )
                        onUpdateState(nextLocal)
                        syncing = true
                        scope.launch {
                            val res = CloudSyncManager.publishVolunteerShiftBoard(
                                context = context,
                                state = nextLocal,
                                boardCode = code,
                                focusedActivityId = selectedActId,
                                isOpen = true,
                            )
                            syncing = false
                            res.onSuccess { published ->
                                onUpdateState(nextLocal.copy(volunteerShiftBoard = published))
                                showQr = true
                                onShowToast("Volunteer Shift Board $code LIVE ✓")
                            }.onFailure { err ->
                                showQr = true
                                onShowToast(err.message ?: "Saved locally — connect Google Sync in Settings to publish online")
                            }
                        }
                    },
                ) {
                    Text(if (board.isOpen && board.boardCode.isNotBlank()) "↻ Sync Shifts" else "Open Shift QR")
                }
            },
        )

        if (yearActs.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                yearActs.forEach { act ->
                    FilterChip(
                        selected = selectedActId == act.id,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title) },
                    )
                }
            }
        }

        if (board.boardCode.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Board Code: ${board.boardCode} • ${if (board.isOpen) "OPEN FOR SIGNUPS" else "CLOSED"}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (board.isOpen) EmeraldAccent else Copper400,
                    )
                    Text(
                        text = joinUrl,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = { showQr = !showQr }) {
                            Text(if (showQr) "Hide QR" else "Show QR")
                        }
                        OutlinedButton(onClick = {
                            FieldIntents.copyToClipboard(context, "Frontier Volunteer Shift Signup", joinUrl)
                            onShowToast("Copied Volunteer Signup URL")
                        }) {
                            Text("Copy Link")
                        }
                        OutlinedButton(onClick = {
                            FieldIntents.sharePlainText(
                                context,
                                "Frontier District Volunteer Shift Signup",
                                "Help staff our Frontier District event! View open station shifts and sign up in 30 seconds:\n$joinUrl",
                            )
                        }) {
                            Text("Share Link")
                        }
                        Button(
                            enabled = !syncing,
                            onClick = {
                                syncing = true
                                scope.launch {
                                    val outcome = CloudSyncManager.pullVolunteerShiftClaims(context, state)
                                    syncing = false
                                    if (outcome.updatedState != null) {
                                        onUpdateState(outcome.updatedState)
                                    }
                                    onShowToast(outcome.message)
                                }
                            },
                        ) {
                            Text("Pull Signups (${board.pendingClaims.count { !it.approvedIntoTeam }})")
                        }
                    }

                    if (showQr && joinUrl.isNotBlank()) {
                        val qrBmp = remember(joinUrl) { QrCodeGenerator.renderBitmap(joinUrl, 380) }
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = qrBmp.asImageBitmap(),
                                contentDescription = "Volunteer Shift Board QR",
                                modifier = Modifier.size(190.dp),
                            )
                        }
                    }
                }
            }
        }

        // Open Shift Slots List
        Text(
            text = "Open Event-Day Shifts (${board.shifts.sumOf { it.filledCount }}/${board.shifts.sumOf { it.neededCount }} filled)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        board.shifts.forEach { sh ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(sh.roleTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${sh.stationLabel} • ${sh.timeWindow} • Filled ${sh.filledCount}/${sh.neededCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = {
                    onUpdateState(
                        state.copy(
                            volunteerShiftBoard = board.copy(
                                shifts = board.shifts.filterNot { it.id == sh.id }
                            )
                        )
                    )
                }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove shift")
                }
            }
        }

        // Quick Add Shift Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = newRoleTitle,
                onValueChange = { newRoleTitle = it },
                label = { Text("New Shift Role") },
                modifier = Modifier.weight(1.4f),
                singleLine = true,
            )
            OutlinedTextField(
                value = newTimeWindow,
                onValueChange = { newTimeWindow = it },
                label = { Text("Time") },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            OutlinedTextField(
                value = newNeeded,
                onValueChange = { newNeeded = it.filter { c -> c.isDigit() }.take(2) },
                label = { Text("#") },
                modifier = Modifier.width(64.dp),
                singleLine = true,
            )
        }
        if (newRoleTitle.isNotBlank()) {
            OutlinedButton(onClick = {
                val slot = VolunteerShiftSlot(
                    id = "sh-${System.currentTimeMillis()}",
                    roleTitle = newRoleTitle.trim(),
                    stationLabel = newStationLabel.trim().ifBlank { "Station" },
                    timeWindow = newTimeWindow.trim().ifBlank { "8:00 AM – 12:00 PM" },
                    neededCount = newNeeded.toIntOrNull()?.coerceIn(1, 25) ?: 1,
                )
                onUpdateState(
                    state.copy(volunteerShiftBoard = board.copy(shifts = board.shifts + slot))
                )
                newRoleTitle = ""
                onShowToast("Added shift slot — tap Sync Shifts to update QR board")
            }) {
                Text("+ Add Shift Slot")
            }
        }

        // Incoming Volunteer Shift Claims Inbox
        if (board.pendingClaims.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = "Incoming Volunteer Shift Signups (${board.pendingClaims.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldAccent,
            )
            board.pendingClaims.forEach { cl ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${cl.volunteerName} • ${cl.shiftTitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                listOfNotNull(
                                    cl.unitAffiliation.takeIf { it.isNotBlank() },
                                    cl.credentialTagsCsv.takeIf { it.isNotBlank() }?.let { "Certs: $it" },
                                    cl.yptExpirationDate.takeIf { it.isNotBlank() }?.let { "YPT exp: $it" },
                                    cl.contactNote.takeIf { it.isNotBlank() },
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (cl.approvedIntoTeam) {
                            Text("In Team ✓", color = EmeraldAccent, fontWeight = FontWeight.Bold)
                        } else {
                            Button(onClick = {
                                val next = V700CommandSuite.approveVolunteerClaimIntoTeam(
                                    state = state,
                                    claim = cl,
                                    targetActivityId = selectedActId,
                                )
                                onUpdateState(next)
                                onShowToast("Approved ${cl.volunteerName} into Ad-Hoc Support Team ✓")
                            }) {
                                Text("Approve ✓")
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// MODULE 2, 3 & 5: KLONDIKE DERBY / CAMPOREE, CUB SPRING REGATTA / ROCKET,
// TACTICAL WRIST DISPATCH & TWO-WAY UNIT EVENT BOARD INBOX
// =========================================================================

@Composable
fun V700KlondikeSpringAndDispatchSection(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    V700TacticalDispatchCard(state = state, onUpdateState = onUpdateState, onShowToast = onShowToast)
    V700KlondikeScorerCard(state = state, onUpdateState = onUpdateState, onShowToast = onShowToast)
    V700CubSpringScorerCard(state = state, onUpdateState = onUpdateState, onShowToast = onShowToast)
}

@Composable
fun V700TacticalDispatchCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dispZone by remember { mutableStateOf("Station 1 / Parade Field") }
    var pullingUnits by remember { mutableStateOf(false) }

    BentoCard {
        SectionHeaderRow(
            title = "Wrist Tactical Radio Dispatch & Two-Way Gate Inbox",
            subtitle = "Live dispatches from your Pixel Watch 4 + incoming Pack/Troop Gate Arrivals & Post-Event AAR ratings from ?eventBoard.",
            trailing = {
                FilledTonalButton(
                    enabled = !pullingUnits,
                    onClick = {
                        val targetActId = state.publicEventBoard.focusedActivityId.ifBlank {
                            state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }?.id.orEmpty()
                        }
                        pullingUnits = true
                        scope.launch {
                            val outcome = CloudSyncManager.pullUnitBoardSubmissions(context, state, targetActId)
                            pullingUnits = false
                            if (outcome.updatedState != null) {
                                onUpdateState(outcome.updatedState)
                            }
                            onShowToast(outcome.message)
                        }
                    },
                ) {
                    Text("Pull Gate & AAR")
                }
            },
        )

        OutlinedTextField(
            value = dispZone,
            onValueChange = { dispZone = it },
            label = { Text("Station / Bay / Trail Zone") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                TacticalDispatchKind.MEDICAL_NEEDED to "🚑 Medical Assist",
                TacticalDispatchKind.WATER_REFILL to "🧊 Water Refill",
                TacticalDispatchKind.TRACK_READY to "🏁 Track Ready + PA",
                TacticalDispatchKind.GATE_COMPLETE to "✅ Gate Complete",
            ).forEach { (kind, lbl) ->
                FilledTonalButton(onClick = {
                    val alert = V700CommandSuite.createTacticalDispatch(kind, dispZone)
                    val next = state.copy(tacticalDispatches = (listOf(alert) + state.tacticalDispatches).take(30))
                    onUpdateState(next)
                    if (kind == TacticalDispatchKind.TRACK_READY || kind == TacticalDispatchKind.MEDICAL_NEEDED) {
                        PixelPaVoiceAnnouncer.speak(context, alert.message)
                    }
                    onShowToast("Dispatched: ${TacticalDispatchKind.badge(kind)}")
                }) {
                    Text(lbl)
                }
            }
        }

        val activeDispatches = state.tacticalDispatches.filter { !it.resolved }
        if (activeDispatches.isNotEmpty()) {
            activeDispatches.take(5).forEach { d ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (d.kind == TacticalDispatchKind.MEDICAL_NEEDED) CoralUrgent.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${TacticalDispatchKind.badge(d.kind)} • ${d.zoneLabel} (${d.timestampLabel})",
                                fontWeight = FontWeight.Bold,
                            )
                            Text(d.message, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = {
                            onUpdateState(
                                state.copy(
                                    tacticalDispatches = state.tacticalDispatches.map {
                                        if (it.id == d.id) it.copy(resolved = true) else it
                                    }
                                )
                            )
                        }) {
                            Text("Resolve ✓")
                        }
                    }
                }
            }
        }

        if (state.unitBoardSubmissions.isNotEmpty()) {
            HorizontalDivider()
            Text(
                "Recent Unit Leader Check-Ins & AAR Surveys (${state.unitBoardSubmissions.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = EmeraldAccent,
            )
            state.unitBoardSubmissions.takeLast(5).reversed().forEach { u ->
                Text(
                    text = if (u.submissionType == UnitBoardSubmissionType.GATE_CHECKIN) {
                        "⛺ ${u.unitLabel} checked in: ${u.youthCount} Youth, ${u.adultCount} Adults" +
                            (if (u.dietarySummary.isNotBlank()) " (${u.dietarySummary})" else "")
                    } else {
                        "★ ${u.unitLabel} (${u.ratingStars}/5★): Loved '${u.aarKeep}' • Improve '${u.aarFix}'"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
fun V700KlondikeScorerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var klUnit by remember { mutableStateOf("Troop 358") }
    var klPatrol by remember { mutableStateOf("") }
    var klCheckedSled by remember { mutableStateOf(V700CommandSuite.KLONDIKE_14_POINT_SLED_ITEMS.map { it.first }.toSet()) }
    var klSelectedTown by remember { mutableStateOf(state.klondikeDerby.towns.firstOrNull() ?: "Town 1: Skagway First Aid") }
    var klTownPts by remember { mutableIntStateOf(18) }
    var klNuggets by remember { mutableIntStateOf(10) }
    var klSprintSecText by remember { mutableStateOf("145") }
    val klStandings = remember(state.klondikeDerby.patrolRuns) {
        V700CommandSuite.computeKlondikeStandings(state.klondikeDerby.patrolRuns)
    }

    BentoCard {
        SectionHeaderRow(
            title = "Scouts BSA Klondike Derby & Camporee Scorer",
            subtitle = "14-Point Patrol Sled Inspection (28 pts) + 6 Town Checkpoints + Gold Nuggets + Timed Sled Sprint (Zero Youth PII).",
            trailing = {
                if (klStandings.isNotEmpty()) {
                    OutlinedButton(onClick = {
                        val body = buildString {
                            append("KLONDIKE DERBY & CAMPOREE OVERALL PATROL STANDINGS\n")
                            klStandings.forEach { st ->
                                append("#${st.rank} ${st.unitLabel} — ${st.patrolName}: ${st.totalPoints} pts ")
                                append("(Sled ${st.sledPoints}/28 • Towns ${st.townPoints} across ${st.townsCompleted} town(s) • Nuggets ${st.nuggetsBonus} • Sprint ${V700CommandSuite.formatElapsedMmSs(st.sledRaceElapsedSec)} +${st.sprintBonusPoints})\n")
                            }
                        }
                        PdfExporter.shareOnePageBriefPdf(
                            context = context,
                            fileNameStem = "frontier-klondike-awards",
                            eyebrow = "FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL",
                            headline = "Frontier Klondike Derby & Camporee Awards",
                            subhead = "${state.profile.districtName} • ${state.profile.councilName} • Zero Youth PII",
                            bodyText = body,
                        )
                    }) {
                        Text("Awards PDF")
                    }
                }
            },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = klUnit,
                onValueChange = { klUnit = it },
                label = { Text("Troop #") },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            OutlinedTextField(
                value = klPatrol,
                onValueChange = { klPatrol = it },
                label = { Text("Patrol Name (No Youth Names)") },
                modifier = Modifier.weight(1.4f),
                singleLine = true,
            )
        }

        Text(
            text = "14-Point Patrol Sled Gear Inspection (${klCheckedSled.size * 2}/28 pts)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            V700CommandSuite.KLONDIKE_14_POINT_SLED_ITEMS.forEach { (itemId, label) ->
                FilterChip(
                    selected = itemId in klCheckedSled,
                    onClick = {
                        klCheckedSled = if (itemId in klCheckedSled) klCheckedSled - itemId else klCheckedSled + itemId
                    },
                    label = { Text(label.take(24)) },
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.klondikeDerby.towns.forEach { town ->
                FilterChip(
                    selected = klSelectedTown == town,
                    onClick = { klSelectedTown = town },
                    label = { Text(town) },
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Town Skill: $klTownPts/20 pts", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = klTownPts.toFloat(),
                    onValueChange = { klTownPts = it.toInt() },
                    valueRange = 0f..20f,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Gold Nuggets: $klNuggets/25", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = klNuggets.toFloat(),
                    onValueChange = { klNuggets = it.toInt() },
                    valueRange = 0f..25f,
                )
            }
            OutlinedTextField(
                value = klSprintSecText,
                onValueChange = { klSprintSecText = it.filter { c -> c.isDigit() }.take(4) },
                label = { Text("Sprint (s)") },
                modifier = Modifier.width(96.dp),
                singleLine = true,
            )
        }

        Button(
            onClick = {
                val cleanPatrol = klPatrol.trim().ifBlank { "Eagle Patrol" }
                val cleanUnit = klUnit.trim().ifBlank { "Troop 358" }
                val existing = state.klondikeDerby.patrolRuns.firstOrNull {
                    it.unitLabel.equals(cleanUnit, true) && it.patrolName.equals(cleanPatrol, true)
                }
                val sprintSec = klSprintSecText.toIntOrNull() ?: 0
                val updatedRun = if (existing != null) {
                    existing.copy(
                        sledInspectionPoints = klCheckedSled.size * 2,
                        checkedSledItems = klCheckedSled.toList(),
                        townSkillPoints = existing.townSkillPoints + (klSelectedTown to klTownPts),
                        goldNuggetsBonus = klNuggets,
                        sledRaceElapsedSec = if (sprintSec > 0) sprintSec else existing.sledRaceElapsedSec,
                    )
                } else {
                    KlondikePatrolRun(
                        id = "kl-${System.currentTimeMillis()}",
                        unitLabel = cleanUnit,
                        patrolName = cleanPatrol,
                        sledInspectionPoints = klCheckedSled.size * 2,
                        checkedSledItems = klCheckedSled.toList(),
                        townSkillPoints = mapOf(klSelectedTown to klTownPts),
                        goldNuggetsBonus = klNuggets,
                        sledRaceElapsedSec = sprintSec,
                    )
                }
                val nextRuns = state.klondikeDerby.patrolRuns.filterNot { it.id == updatedRun.id } + updatedRun
                onUpdateState(state.copy(klondikeDerby = state.klondikeDerby.copy(patrolRuns = nextRuns)))
                klPatrol = ""
                onShowToast("Logged Klondike score for $cleanUnit • $cleanPatrol ✓")
            },
        ) {
            Text("+ Save Patrol Sled & Town Score")
        }

        if (klStandings.isNotEmpty()) {
            HorizontalDivider()
            klStandings.forEach { st ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "#${st.rank} ${st.unitLabel} • ${st.patrolName}",
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${st.totalPoints} pts (Sled ${st.sledPoints} • Towns ${st.townPoints} • 🛷 ${V700CommandSuite.formatElapsedMmSs(st.sledRaceElapsedSec)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldAccent,
                    )
                }
            }
        }
    }
}

@Composable
fun V700CubSpringScorerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var spCraftNum by remember { mutableStateOf("") }
    var spUnit by remember { mutableStateOf("Pack 307") }
    var spRank by remember { mutableStateOf("Wolf") }
    var spMetricText by remember { mutableStateOf("") }
    val spStandings = remember(state.cubSpringDerby) {
        V700CommandSuite.computeSpringStandings(state.cubSpringDerby)
    }
    val spState = state.cubSpringDerby

    BentoCard {
        SectionHeaderRow(
            title = "Cub Spring Regatta, Rocket & Fishing Derby",
            subtitle = "Double-elimination heat brackets & catch/altitude leaderboard (Boat/Rocket/Tag # + Pack # only — zero youth PII).",
            trailing = {
                if (spStandings.isNotEmpty()) {
                    OutlinedButton(onClick = {
                        val body = buildString {
                            append("${SpringEventMode.label(spState.eventMode).uppercase()}\n\n")
                            spStandings.forEachIndexed { idx, e ->
                                append("#${idx + 1} ${SpringEventMode.craftPrefix(spState.eventMode)}${e.craftNumber} (${e.unitLabel} • ${e.rankLabel}) — ${e.wins}W / ${e.losses}L")
                                if (e.bestMetric > 0.0) {
                                    val mFmt = "%.2f".format(e.bestMetric)
                                    append(" • Best: $mFmt")
                                }
                                append("\n")
                            }
                        }
                        PdfExporter.shareOnePageBriefPdf(
                            context = context,
                            fileNameStem = "frontier-cub-spring-awards",
                            eyebrow = "FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL",
                            headline = "Frontier Cub Spring Event Awards",
                            subhead = SpringEventMode.label(spState.eventMode),
                            bodyText = body,
                        )
                    }) {
                        Text("Awards PDF")
                    }
                }
            },
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpringEventMode.ordered.forEach { mode ->
                FilterChip(
                    selected = spState.eventMode == mode,
                    onClick = {
                        onUpdateState(state.copy(cubSpringDerby = spState.copy(eventMode = mode)))
                    },
                    label = { Text(SpringEventMode.label(mode)) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = spCraftNum,
                onValueChange = { spCraftNum = it },
                label = { Text(SpringEventMode.craftPrefix(spState.eventMode)) },
                modifier = Modifier.weight(0.9f),
                singleLine = true,
            )
            OutlinedTextField(
                value = spUnit,
                onValueChange = { spUnit = it },
                label = { Text("Pack #") },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            OutlinedTextField(
                value = spMetricText,
                onValueChange = { spMetricText = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                label = {
                    Text(
                        when (spState.eventMode) {
                            SpringEventMode.FISHING_DERBY -> "Length (in)"
                            SpringEventMode.SPACE_ROCKET_DERBY -> "Alt/Dist (ft)"
                            else -> "Best (s)"
                        }
                    )
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val num = spCraftNum.trim().ifBlank { "${101 + spState.entries.size}" }
                val metric = spMetricText.toDoubleOrNull() ?: 0.0
                val entry = SpringCraftEntry(
                    id = "sp-${System.currentTimeMillis()}",
                    craftNumber = num,
                    unitLabel = spUnit.trim().ifBlank { "Pack 307" },
                    rankLabel = spRank,
                    bestMetric = metric,
                )
                onUpdateState(
                    state.copy(
                        cubSpringDerby = spState.copy(
                            entries = spState.entries.filterNot { it.craftNumber.equals(num, true) } + entry
                        )
                    )
                )
                spCraftNum = ""
                spMetricText = ""
                onShowToast("Registered #$num (${entry.unitLabel})")
            }) {
                Text("+ Check-In Entry")
            }

            if (spState.entries.size >= 2 && spState.eventMode == SpringEventMode.RAINGUTTER_REGATTA) {
                FilledTonalButton(onClick = {
                    val nextSp = V700CommandSuite.generateNextDoubleEliminationRound(spState)
                    onUpdateState(state.copy(cubSpringDerby = nextSp))
                    onShowToast("Generated Double-Elimination Bracket Round ✓")
                }) {
                    Text("⚡ Next Bracket Round")
                }
            }
        }

        val openMatches = spState.matches.filter { it.winnerCraft.isBlank() }
        if (openMatches.isNotEmpty()) {
            Text("Active Regatta Bracket Heats — Tap Winner:", fontWeight = FontWeight.Bold)
            openMatches.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("M#${m.matchNumber} (${m.bracketSide}):", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        onUpdateState(
                            state.copy(
                                cubSpringDerby = V700CommandSuite.recordSpringMatchWinner(spState, m.matchNumber, m.craftA)
                            )
                        )
                    }) {
                        Text("🏆 #${m.craftA}")
                    }
                    OutlinedButton(onClick = {
                        onUpdateState(
                            state.copy(
                                cubSpringDerby = V700CommandSuite.recordSpringMatchWinner(spState, m.matchNumber, m.craftB)
                            )
                        )
                    }) {
                        Text("🏆 #${m.craftB}")
                    }
                }
            }
        }

        if (spStandings.isNotEmpty()) {
            HorizontalDivider()
            spStandings.take(8).forEachIndexed { idx, e ->
                val metricSuffix = if (e.bestMetric > 0.0) " • ${"%.2f".format(e.bestMetric)}" else ""
                Text(
                    text = "#${idx + 1} ${SpringEventMode.craftPrefix(spState.eventMode)}${e.craftNumber} (${e.unitLabel}) — ${e.wins}W-${e.losses}L$metricSuffix" +
                        (if (e.isEliminated) " [Eliminated]" else ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

// =========================================================================
// MODULE 4: ON-DEVICE OFFLINE PIXEL CAMERA OCR FOR RECEIPTS & JUDGE SHEETS
// =========================================================================

@Composable
fun V700OcrReceiptAndCloseoutRow(
    state: ActivitiesHubState,
    selectedActivity: DistrictActivity,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ocrBusy by remember { mutableStateOf(false) }

    fun ingestReceiptImageUri(uri: Uri) {
        ocrBusy = true
        val expId = "exp-${System.currentTimeMillis()}"
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                OcrReceiptAndScoreScanner.recognizeTextFromImageUri(context, uri, saveReceiptId = expId)
            }
            ocrBusy = false
            res.onSuccess { (rawText, thumbPath) ->
                val parsed = OcrReceiptAndScoreScanner.parseReceiptOcrText(rawText)
                val newItem = ExpenseLedgerItem(
                    id = expId,
                    activityId = selectedActivity.id,
                    date = parsed.isoDate,
                    category = parsed.suggestedCategory,
                    description = parsed.summaryDescription,
                    payee = parsed.merchantPayee,
                    amount = parsed.amountUsd,
                    receiptRef = parsed.receiptRef,
                    reimbursed = false,
                    receiptThumbPath = thumbPath,
                )
                onUpdateState(state.copy(expenseLedger = state.expenseLedger + newItem))
                val amtFmt = "$%.2f".format(parsed.amountUsd)
                onShowToast("Offline OCR logged ${parsed.merchantPayee} ($amtFmt) ✓")
            }.onFailure { err ->
                onShowToast("OCR scan failed: ${err.message?.take(48) ?: "try clearer photo"}")
            }
        }
    }

    val pickReceiptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) ingestReceiptImageUri(uri)
    }

    val snapReceiptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) {
            val tempFile = File(context.cacheDir, "ocr-snap-${System.currentTimeMillis()}.jpg")
            FileOutputStream(tempFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            ingestReceiptImageUri(Uri.fromFile(tempFile))
        }
    }

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalButton(
            enabled = !ocrBusy,
            onClick = { snapReceiptLauncher.launch(null) },
        ) {
            Text(if (ocrBusy) "Scanning OCR..." else "📷 Snap Receipt (Offline OCR)")
        }
        OutlinedButton(
            enabled = !ocrBusy,
            onClick = { pickReceiptLauncher.launch("image/*") },
        ) {
            Text("🖼 Pick Receipt Photo")
        }
        OutlinedButton(
            onClick = {
                val actExpenses = state.expenseLedger.filter { it.activityId == selectedActivity.id }
                val thumbs = actExpenses.filter { it.receiptThumbPath.isNotBlank() }.map { e ->
                    val amt = "$%.2f".format(e.amount)
                    "${e.payee} ($amt • ${e.receiptRef})" to e.receiptThumbPath
                }
                val body = V400CommandSuite.buildFinancialCloseoutPdfBody(
                    activity = selectedActivity,
                    allExpenses = state.expenseLedger,
                    profile = state.profile,
                )
                PdfExporter.shareMultiPageBinderPdf(
                    context = context,
                    title = "Accounting Closeout — ${selectedActivity.title}",
                    subtitle = "Attn: Linda Preston (ext. 1212) & Abby Rose Wertman (ext. 1233)",
                    bodyText = body,
                    receiptThumbPaths = thumbs,
                    fileNameStem = "frontier-closeout-photos-${selectedActivity.id}",
                )
            },
        ) {
            Text("📄 Closeout PDF + Receipt Photos")
        }
    }
}

@Composable
fun V700ScorecardOcrHelperButton(
    onApplyDerbyTimerLine: (String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }

    val snapScoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) {
            scanning = true
            scope.launch {
                val tempFile = File(context.cacheDir, "score-ocr-${System.currentTimeMillis()}.jpg")
                withContext(Dispatchers.IO) {
                    FileOutputStream(tempFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                }
                val res = withContext(Dispatchers.IO) {
                    OcrReceiptAndScoreScanner.recognizeTextFromImageUri(context, Uri.fromFile(tempFile))
                }
                scanning = false
                res.onSuccess { (rawText, _) ->
                    val parsed = OcrReceiptAndScoreScanner.parseScorecardOcrText(rawText)
                    if (parsed.formattedDerbyTimerLine.isNotBlank()) {
                        onApplyDerbyTimerLine(parsed.formattedDerbyTimerLine)
                        onShowToast("OCR read lane times: ${parsed.formattedDerbyTimerLine} ✓")
                    } else {
                        onShowToast("OCR excerpt: ${parsed.rawExcerpt.ifBlank { "No timer digits detected" }}")
                    }
                }.onFailure {
                    onShowToast("Could not read scorecard image")
                }
            }
        }
    }

    AssistChip(
        enabled = !scanning,
        onClick = { snapScoreLauncher.launch(null) },
        label = { Text(if (scanning) "Reading OCR..." else "📷 OCR Timer/Clipboard") },
    )
}

// =========================================================================
// MODULE 6: LIVE GOOGLE MAPS SATELLITE, ER TURN-BY-TURN & TRAILHEAD GPS BAR
// =========================================================================

@Composable
fun V700VenueGpsOverlayBar(
    venue: VenuePlaybook,
    focusedActivity: DistrictActivity?,
    venuePins: List<VenueMapPin>,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val meta = remember(venue.id, venue.name) {
        V700CommandSuite.lookupVenueGps(venue.id.ifBlank { venue.name })
    }
    val hqCoord = remember(meta) { "%.5f, %.5f".format(meta.hqLat, meta.hqLon) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "🛰 Real-World Trailhead GPS: $hqCoord • Nearest ER: ${meta.erName}",
            style = MaterialTheme.typography.bodySmall,
            color = EmeraldAccent,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(onClick = {
                V700CommandSuite.openSatelliteInGoogleMaps(context, meta.hqLat, meta.hqLon)
            }) {
                Text("🛰 Satellite Map")
            }
            OutlinedButton(onClick = {
                V700CommandSuite.launchEmergencyErNavigation(context, meta)
            }) {
                Text("🚑 Turn-by-Turn ER Nav")
            }
            OutlinedButton(onClick = {
                val brief = V700CommandSuite.buildShareableParkingPinBrief(venue, focusedActivity)
                FieldIntents.sharePlainText(context, "Frontier Trailhead & Parking GPS Pin", brief)
                onShowToast("Ready to share Parking & Trailhead GPS Pin")
            }) {
                Text("📍 Share Parking GPS")
            }
        }
        if (venuePins.isNotEmpty()) {
            val firstPin = venuePins.first()
            val (pLat, pLon) = V700CommandSuite.interpolatePinGps(meta, firstPin.xPct, firstPin.yPct)
            Text(
                text = "Tactical Pin '${firstPin.label}' GPS: ${"%.5f, %.5f".format(pLat, pLon)} (${venuePins.size} pin(s) mapped)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// =========================================================================
// MODULE 7 & 8: MASTER COUNCIL & ROUNDTABLE BINDER (DOCS / DRIVE / PDF)
// + TWO-WAY CROSS-APP SYNC BRIDGE WITH FRONTIER FIELDHOUSE
// =========================================================================

@Composable
fun V700CouncilBinderAndFieldhouseCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    V700MasterCouncilBinderCard(state = state, onShowToast = onShowToast)
    V700FrontierFieldhouseSyncCard(state = state, onUpdateState = onUpdateState, onShowToast = onShowToast)
}

@Composable
fun V700MasterCouncilBinderCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }
    var selectedActId by remember(yearActs) {
        mutableStateOf(yearActs.firstOrNull()?.id.orEmpty())
    }
    val focusedAct = yearActs.firstOrNull { it.id == selectedActId } ?: yearActs.firstOrNull()

    BentoCard {
        SectionHeaderRow(
            title = "Google Drive / Docs Master Council & Roundtable Binder",
            subtitle = "1-tap publication combining Abby's DE Setup Sheet (ext. 1233), Rotation Matrix, SAFE & YPT Readiness, 2nd-Wed Roundtable Packet & Linda Preston's Accounting Closeout (ext. 1212).",
        )

        if (yearActs.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                yearActs.forEach { act ->
                    FilterChip(
                        selected = act.id == focusedAct?.id,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title) },
                    )
                }
            }
        }

        if (focusedAct != null) {
            val actExpenses = state.expenseLedger.filter { it.activityId == focusedAct.id && it.receiptThumbPath.isNotBlank() }
            val thumbs = actExpenses.map { e ->
                val amt = "$%.2f".format(e.amount)
                "${e.payee} ($amt)" to e.receiptThumbPath
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = {
                    val binder = V700CommandSuite.buildMasterCouncilRoundtableBinder(state, focusedAct)
                    PdfExporter.shareMultiPageBinderPdf(
                        context = context,
                        title = "Frontier Master Binder — ${focusedAct.title}",
                        subtitle = "Council & 2nd-Wed Roundtable Packet • ${state.selectedCycleYear}",
                        bodyText = binder,
                        receiptThumbPaths = thumbs,
                        fileNameStem = "frontier-master-binder-${focusedAct.id}",
                        preferGoogleDriveApp = true,
                    )
                    onShowToast("Publishing Master Binder PDF to Google Drive ✓")
                }) {
                    Text("☁ Upload Binder to Google Drive")
                }

                FilledTonalButton(onClick = {
                    val binder = V700CommandSuite.buildMasterCouncilRoundtableBinder(state, focusedAct)
                    FieldIntents.copyToClipboard(context, "Frontier Master Council Binder", binder)
                    val docsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://docs.new")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(docsIntent) }
                    onShowToast("Copied Master Binder & opened Google Docs — paste to publish!")
                }) {
                    Text("📝 Open in Google Docs")
                }

                OutlinedButton(onClick = {
                    val binder = V700CommandSuite.buildMasterCouncilRoundtableBinder(state, focusedAct)
                    PdfExporter.shareMultiPageBinderPdf(
                        context = context,
                        title = "Frontier Master Binder — ${focusedAct.title}",
                        subtitle = "Council & 2nd-Wed Roundtable Packet • ${state.selectedCycleYear}",
                        bodyText = binder,
                        receiptThumbPaths = thumbs,
                        fileNameStem = "frontier-master-binder-${focusedAct.id}",
                        preferGoogleDriveApp = false,
                    )
                }) {
                    Text("📄 Share Binder PDF")
                }
            }
        }
    }
}

@Composable
fun V700FrontierFieldhouseSyncCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fhSyncBusy by remember { mutableStateOf(false) }
    var pasteDialogOpen by remember { mutableStateOf(false) }
    var pastedPayload by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "Frontier Fieldhouse Two-Way Cross-App Sync Bridge",
            subtitle = if (state.lastFieldhouseSyncIso.isNotBlank()) {
                "Last synced with Frontier Fieldhouse: ${state.lastFieldhouseSyncIso.take(19).replace('T', ' ')}"
            } else {
                "Synchronize locked activity dates, Frontier Packs/Troops, Roundtable milestones & AAR notes directly with Frontier Fieldhouse (Cloud DB + Offline Pixel Beam)."
            },
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                enabled = !fhSyncBusy,
                onClick = {
                    fhSyncBusy = true
                    scope.launch {
                        val outcome = FieldhouseBridgeManager.syncWithFrontierFieldhouseCloud(context, state)
                        fhSyncBusy = false
                        if (outcome.updatedState != null) {
                            onUpdateState(outcome.updatedState)
                        }
                        onShowToast(outcome.message)
                    }
                },
            ) {
                Text(if (fhSyncBusy) "Syncing Fieldhouse..." else "☁ Two-Way Sync w/ Fieldhouse DB")
            }

            FilledTonalButton(onClick = {
                val msg = FieldhouseBridgeManager.beamOfflineBundleToFieldhouse(context, state)
                onShowToast(msg)
            }) {
                Text("📲 Offline Beam to Fieldhouse")
            }

            OutlinedButton(onClick = { pasteDialogOpen = true }) {
                Text("📥 Import Fieldhouse JSON")
            }
        }
    }

    if (pasteDialogOpen) {
        AlertDialog(
            onDismissRequest = { pasteDialogOpen = false },
            title = { Text("Import Frontier Fieldhouse Snapshot") },
            text = {
                OutlinedTextField(
                    value = pastedPayload,
                    onValueChange = { pastedPayload = it },
                    label = { Text("Paste Fieldhouse JSON or FAH1|FIELDHOUSE| bundle") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    val merged = FieldhouseBridgeManager.parseIncomingBridgeBundle(state, pastedPayload)
                    if (merged != null) {
                        onUpdateState(merged)
                        pasteDialogOpen = false
                        pastedPayload = ""
                        onShowToast("Merged Frontier Fieldhouse units & notes ✓")
                    } else {
                        onShowToast("Unrecognized Fieldhouse snapshot format")
                    }
                }) {
                    Text("Merge")
                }
            },
            dismissButton = {
                TextButton(onClick = { pasteDialogOpen = false }) { Text("Cancel") }
            },
        )
    }
}
