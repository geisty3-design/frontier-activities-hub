package com.chadgeist.frontieractivities.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.CommitteeActionItem
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private fun shareV1940File(
    context: Context,
    file: File,
    mimeType: String,
    subject: String,
    bodyText: String,
    chooserTitle: String,
    onError: (String) -> Unit,
) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }.onFailure { err ->
        onError("Unable to share PDF: ${err.message}")
    }
}

private fun copyV1940Clipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun ringV1940PaChime() {
    runCatching {
        val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95)
        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
    }
}

// =========================================================================
// 1. ELECTRONIC TRACK TIMER BRIDGE, PEOPLE'S CHOICE QR & AWARDS SHOWRUNNER
// =========================================================================

@Composable
fun V1940TrackTimerBallotAndShowrunnerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg = state.trackTimerAndBallot
    val heats = state.derbyAndCheckIn.perfectNHeats
    val activeHeat = heats.firstOrNull { !it.completed } ?: heats.lastOrNull()
    val laneDiag = remember(heats, cfg.laneBiasThresholdSec) {
        V1940CommandSuite.computeTrackLaneBiasDiagnostics(heats, cfg.laneBiasThresholdSec)
    }
    var cloudBallotOverride by remember { mutableStateOf<DerbyBallotTallyReport?>(null) }
    val localBallot = remember(cfg.localBallotVotes) {
        V1940CommandSuite.tallySpectatorDerbyBallots(cfg.localBallotVotes)
    }
    val effectiveBallot = cloudBallotOverride ?: localBallot
    val showDeck = remember(state, effectiveBallot) {
        V1940CommandSuite.buildClosingAwardsDeckAndEmceeScript(state, effectiveBallot)
    }

    var trackLenInput by remember(cfg.trackLengthFt) { mutableStateOf(cfg.trackLengthFt.toString()) }
    var scaleInput by remember(cfg.scaleFactor) { mutableStateOf(cfg.scaleFactor.toString()) }
    var timerFrameInput by remember { mutableStateOf("") }
    var selectedVoteCat by remember { mutableStateOf("CRAFTSMANSHIP") }
    var paperVoteCar by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "⚡ Electronic Track Timer, Ballot & Awards",
            subtitle = "MicroWizard / FastTrack / SmartLine 0.001s + Scale MPH, Lane-Bias Monitor, Spectator QR Ballot & Podium Reveal",
            trailing = {
                StatusPill(label = laneDiag.overallBadge, tone = laneDiag.tone)
            },
        )

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = trackLenInput,
                onValueChange = { trackLenInput = it },
                label = { Text("Track ft") },
                singleLine = true,
                modifier = Modifier.weight(0.5f),
            )
            OutlinedTextField(
                value = scaleInput,
                onValueChange = { scaleInput = it },
                label = { Text("1:Scale") },
                singleLine = true,
                modifier = Modifier.weight(0.5f),
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = timerFrameInput,
            onValueChange = { timerFrameInput = it },
            label = { Text("USB / Serial Electronic Timer Frame (e.g. L1=3.041s L2=3.088s L3=3.112s L4=3.195s)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val len = trackLenInput.toIntOrNull() ?: 42
                    val scl = scaleInput.toIntOrNull() ?: 25
                    val (updated, msg) = V1940CommandSuite.ingestTimerFrameIntoState(state, timerFrameInput, len, scl)
                    onUpdateState(updated)
                    V1940CommandSuite.triggerPhoneHapticPreview(context, "SCORE_SUBMITTED")
                    scope.launch {
                        PhoneWearSyncManager.pushSnapshotToWear(context, updated)
                    }
                    onShowToast(msg)
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("⚡ Ingest Frame")
            }
            OutlinedButton(
                onClick = {
                    val pdf = V1940CommandSuite.generateTrackSpeedKeepsakePdf(context, state)
                    shareV1940File(
                        context = context,
                        file = pdf,
                        mimeType = "application/pdf",
                        subject = "Official Frontier Track Speed & Scale MPH Keepsakes",
                        bodyText = "Zero-PII half-page Car # & Pack # Track Speed MPH Keepsake Cards.",
                        chooserTitle = "Print / Share Track Speed MPH Cards",
                        onError = onShowToast,
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🖨️ Speed Cards PDF")
            }
        }

        if (laneDiag.laneRows.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Track Lane-Bias & Joint Friction Diagnostics", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            laneDiag.laneRows.forEach { lr ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Lane ${lr.laneNumber} (${lr.runsCount} runs • Avg ${"%.3f".format(Locale.US, lr.meanSec)}s)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    StatusPill(
                        label = "${if (lr.deltaSec >= 0) "+" else ""}${"%.3f".format(Locale.US, lr.deltaSec)}s",
                        tone = lr.tone,
                    )
                }
            }
        }

        // High-Contrast Finish-Line Photo-Judge Alignment Reticle
        Spacer(Modifier.height(10.dp))
        Text(
            "🎯 High-Contrast Finish-Line Judge Reticle (Heat #${activeHeat?.heatNumber ?: 1})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .background(Color(0xFF061318), RoundedCornerShape(12.dp))
                .border(1.5.dp, Copper400, RoundedCornerShape(12.dp))
                .padding(8.dp),
        ) {
            val lanesToDraw = activeHeat?.lanes.orEmpty()
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gateX = size.width * 0.78f
                drawLine(
                    color = Color(0xFFEF4444),
                    start = Offset(gateX, 0f),
                    end = Offset(gateX, size.height),
                    strokeWidth = 5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f)),
                )
                val count = maxOf(4, lanesToDraw.size)
                val rowH = size.height / count.toFloat()
                for (i in 0 until count) {
                    val y = rowH * (i + 0.5f)
                    val place = lanesToDraw.getOrNull(i)?.finishPlace?.takeIf { it > 0 } ?: (i + 1)
                    val noseX = gateX - (place - 1) * 24f
                    drawLine(Color(0xFF1A3A46), Offset(0f, rowH * (i + 1)), Offset(size.width, rowH * (i + 1)), 1.5f)
                    drawRoundRect(
                        color = EmeraldAccent,
                        topLeft = Offset((noseX - 64f).coerceAtLeast(6f), y - 8f),
                        size = Size(64f, 16f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    drawCircle(color = Copper400, radius = 5f, center = Offset(noseX, y))
                }
            }
        }

        // Spectator QR People's Choice Ballot
        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("🏅 Spectator QR \"People's Choice\" Ballot (Car # Only)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val code = cfg.ballotCode.ifBlank { V1940CommandSuite.generateDerbyBallotCode() }
                    val updated = state.copy(
                        trackTimerAndBallot = cfg.copy(ballotCode = code, ballotIsOpen = true),
                    )
                    onUpdateState(updated)
                    val webBase = CloudSyncManager.getWebCompanionUrl(context)
                    scope.launch {
                        V1940CommandSuite.syncBallotWithCloudServer(
                            baseWebUrl = webBase,
                            ballotCode = code,
                            isOpen = true,
                            cars = state.derbyAndCheckIn.derbyCars,
                        ).onSuccess { cloudBallotOverride = it }
                    }
                    onShowToast("Spectator Ballot LIVE: $code")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (cfg.ballotIsOpen && cfg.ballotCode.isNotBlank()) "🔄 Sync (${cfg.ballotCode})" else "📲 Open QR Ballot")
            }
            if (cfg.ballotCode.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        val url = "${CloudSyncManager.getWebCompanionUrl(context)}/?derbyVote=${cfg.ballotCode}"
                        copyV1940Clipboard(context, "Spectator Derby Ballot URL", url)
                        onShowToast("Copied Spectator Ballot Link")
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("📋 Copy QR URL")
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            V1940CommandSuite.DERBY_BALLOT_CATEGORIES.forEach { (code, lbl) ->
                FilterChip(
                    selected = selectedVoteCat == code,
                    onClick = { selectedVoteCat = code },
                    label = { Text(lbl) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = paperVoteCar,
                onValueChange = { paperVoteCar = it },
                label = { Text("Tally Car # (Zero PII)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    if (paperVoteCar.isBlank()) {
                        onShowToast("Enter a Car # first")
                        return@OutlinedButton
                    }
                    val nextVotes = V1940CommandSuite.recordDerbyBallotVote(
                        cfg.localBallotVotes,
                        "hq-paper-${System.currentTimeMillis()}",
                        selectedVoteCat,
                        paperVoteCar,
                    )
                    onUpdateState(state.copy(trackTimerAndBallot = cfg.copy(localBallotVotes = nextVotes)))
                    onShowToast("Tallied Car #${paperVoteCar.trim()} ($selectedVoteCat)")
                    paperVoteCar = ""
                },
            ) {
                Text("+ Tally")
            }
        }
        Text(
            "Craftsmanship: ${effectiveBallot.craftsmanship.firstOrNull()?.let { "#${it.carNumber} (${it.votes})" } ?: "—"} • Spirit: ${effectiveBallot.scoutSpirit.firstOrNull()?.let { "#${it.carNumber} (${it.votes})" } ?: "—"} • Design: ${effectiveBallot.design.firstOrNull()?.let { "#${it.carNumber} (${it.votes})" } ?: "—"}",
            style = MaterialTheme.typography.bodySmall,
        )

        // Closing Ceremony Podium Reveal & Emcee Script
        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        val curSlide = showDeck.slides.getOrElse(cfg.awardsRevealStep.coerceIn(0, showDeck.slides.lastIndex)) { showDeck.slides.first() }
        Text("🏆 Closing Ceremony Reveal (${curSlide.badge})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(curSlide.headline, fontWeight = FontWeight.ExtraBold, color = EmeraldAccent)
        curSlide.rows.forEach { r -> Text(r, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val nextStep = (cfg.awardsRevealStep + 1) % showDeck.slides.size
                    ringV1940PaChime()
                    onUpdateState(state.copy(trackTimerAndBallot = cfg.copy(awardsRevealStep = nextStep)))
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🥁 Next Slide")
            }
            Button(
                onClick = {
                    PixelPaVoiceAnnouncer.speak(context, showDeck.scriptText)
                    onShowToast("Speaking Closing Emcee Script")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🔊 Emcee Script")
            }
        }
    }
}

// =========================================================================
// 2. CROSS-COMMITTEE SYNERGY (OA 2-DEEP, TRAINING, BRING-A-BUDDY & RIMBY)
// =========================================================================

@Composable
fun V1940CrossCommitteeSynergyCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val syn = state.crossCommitteeSynergy
    val oaEval = remember(syn.oaYouthStaffBlocks) {
        V1940CommandSuite.evaluateOaYouthStaffTwoDeep(syn.oaYouthStaffBlocks)
    }
    val radar = remember(state.frontierUnits, state.activities, state.gearLoans) {
        V1940CommandSuite.computeCommissionerMissedYouRadar(state)
    }
    val missedUnits = radar.filter { it.needsSupportiveOutreach }

    var oaRole by remember { mutableStateOf("") }
    var oaYouthCnt by remember { mutableStateOf("4") }
    var oaAdult1 by remember { mutableStateOf("") }
    var oaAdult2 by remember { mutableStateOf("") }

    var selectedCourse by remember { mutableStateOf("BALOO") }
    var trnDate by remember { mutableStateOf("") }
    var trnLoc by remember { mutableStateOf("HMSR Pavilion") }

    var buddyUnit by remember { mutableStateOf("") }
    var buddyGuests by remember { mutableStateOf("3") }
    var buddyLeads by remember { mutableStateOf("2") }

    var selectedPillar by remember { mutableStateOf("ACTIVITIES") }
    var crossActionTitle by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "🤝 Cross-Committee District Synergy",
            subtitle = "Kittatinny OA 2-Deep Youth Mayors, Camporee BALOO/IOLS/Rangemaster, Bring-a-Buddy & Commissioner Radar",
            trailing = {
                StatusPill(label = oaEval.summaryBadge, tone = oaEval.tone)
            },
        )

        Spacer(Modifier.height(8.dp))
        Text("🏹 Kittatinny OA Lodge Youth Crew & 2-Deep Adviser Planner (Zero Youth PII)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = oaRole,
                onValueChange = { oaRole = it },
                label = { Text("OA Role / Ceremony") },
                singleLine = true,
                modifier = Modifier.weight(1.3f),
            )
            OutlinedTextField(
                value = oaYouthCnt,
                onValueChange = { oaYouthCnt = it },
                label = { Text("Youth #") },
                singleLine = true,
                modifier = Modifier.weight(0.6f),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = oaAdult1,
                onValueChange = { oaAdult1 = it },
                label = { Text("21+ Adviser #1") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = oaAdult2,
                onValueChange = { oaAdult2 = it },
                label = { Text("21+ Adviser #2") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                if (oaRole.isBlank()) {
                    onShowToast("Enter OA ceremony or station role")
                    return@Button
                }
                val newBlock = OaYouthStaffBlock(
                    id = "oa-${System.currentTimeMillis()}",
                    stationOrCeremonyRole = oaRole.trim(),
                    aggregateYouthArrowmenCount = (oaYouthCnt.toIntOrNull() ?: 4).coerceAtLeast(1),
                    adultAdviserPrimary = oaAdult1.trim(),
                    adultAdviserPartner = oaAdult2.trim(),
                )
                onUpdateState(
                    state.copy(
                        crossCommitteeSynergy = syn.copy(oaYouthStaffBlocks = listOf(newBlock) + syn.oaYouthStaffBlocks),
                    ),
                )
                oaRole = ""
                onShowToast("Added OA Youth Crew w/ 2-Deep check")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("+ Add Kittatinny OA Crew")
        }
        oaEval.rows.take(4).forEach { r ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${r.block.stationOrCeremonyRole} (${r.block.aggregateYouthArrowmenCount} OA)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                StatusPill(label = "${r.pairedAdultsCount}/2 Adults", tone = r.tone)
            }
        }

        // Adult Leader Training-at-Camporee Co-Scheduler (Andrew Heizmann)
        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("🎓 Training-at-Camporee Co-Scheduler (Andrew Heizmann)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            V1940CommandSuite.LEADER_TRAINING_COURSES.forEach { (code, lbl) ->
                FilterChip(
                    selected = selectedCourse == code,
                    onClick = { selectedCourse = code },
                    label = { Text(lbl) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = trnDate,
                onValueChange = { trnDate = it },
                label = { Text("YYYY-MM-DD") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
            OutlinedTextField(
                value = trnLoc,
                onValueChange = { trnLoc = it },
                label = { Text("Instructor / Pavilion") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                val blk = LeaderTrainingBlock(
                    id = "trn-${System.currentTimeMillis()}",
                    courseCode = selectedCourse,
                    targetDate = trnDate.trim(),
                    instructorOrLocation = trnLoc.trim().ifBlank { "HMSR" },
                )
                onUpdateState(
                    state.copy(
                        crossCommitteeSynergy = syn.copy(leaderTrainingBlocks = listOf(blk) + syn.leaderTrainingBlocks),
                    ),
                )
                onShowToast("Co-scheduled $selectedCourse block")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("+ Co-Schedule $selectedCourse Block (${syn.leaderTrainingBlocks.size} Active)")
        }

        // Bring-a-Buddy Open-House Kit & Commissioner Radar
        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("🤝 Bring-a-Buddy Turnout (ext. 1221) & Commissioner Radar (Andrew Rimby)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = buddyUnit,
                onValueChange = { buddyUnit = it },
                label = { Text("Host Unit #") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = buddyGuests,
                onValueChange = { buddyGuests = it },
                label = { Text("Guests") },
                singleLine = true,
                modifier = Modifier.weight(0.55f),
            )
            OutlinedTextField(
                value = buddyLeads,
                onValueChange = { buddyLeads = it },
                label = { Text("Leads") },
                singleLine = true,
                modifier = Modifier.weight(0.55f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val g = (buddyGuests.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val l = (buddyLeads.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val entry = BringABuddyLogEntry(
                        id = "bud-${System.currentTimeMillis()}",
                        hostUnit = buddyUnit.trim().ifBlank { "Frontier Open House" },
                        guestYouthCount = g,
                        guestParentCount = g,
                        joinInquiriesCount = l,
                    )
                    onUpdateState(
                        state.copy(
                            crossCommitteeSynergy = syn.copy(bringABuddyLogs = listOf(entry) + syn.bringABuddyLogs),
                        ),
                    )
                    onShowToast("Logged Bring-a-Buddy turnout")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Log Guests")
            }
            Button(
                onClick = {
                    val pdf = V1940CommandSuite.generateBringABuddyWelcomePdf(context, state)
                    shareV1940File(
                        context = context,
                        file = pdf,
                        mimeType = "application/pdf",
                        subject = "Frontier District Bring-a-Buddy & BeAScout.org Welcome Sheet",
                        bodyText = "Printable BeAScout.org welcome sheet for visiting families.",
                        chooserTitle = "Print / Share Bring-a-Buddy Sheet",
                        onError = onShowToast,
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("🖨️ BeAScout PDF")
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Commissioner Radar: ${missedUnits.size} unit(s) to invite",
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(
                onClick = {
                    val brief = buildString {
                        appendLine("FRONTIER COMMISSIONER SUPPORTIVE OUTREACH BRIEF (Andrew Rimby)")
                        if (missedUnits.isEmpty()) appendLine("• All tracked Frontier Packs & Troops active!")
                        else missedUnits.forEach { appendLine("• ${it.unitLabel}: ${it.outreachBrief}") }
                    }
                    copyV1940Clipboard(context, "Commissioner Brief", brief)
                    onShowToast("Copied Commissioner Outreach Brief")
                },
            ) {
                Text("📋 Copy Rimby Brief")
            }
        }

        // Cross-Chair Action Ledger
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(6.dp))
        Text("📋 Shared Cross-Chair Committee Action Ledger", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            V1940CommandSuite.COMMITTEE_PILLARS.forEach { (code, lbl) ->
                FilterChip(
                    selected = selectedPillar == code,
                    onClick = { selectedPillar = code },
                    label = { Text(lbl) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = crossActionTitle,
                onValueChange = { crossActionTitle = it },
                label = { Text("Cross-committee action item") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (crossActionTitle.isBlank()) return@Button
                    val item = CrossChairActionEntry(
                        id = "xact-${System.currentTimeMillis()}",
                        pillar = selectedPillar,
                        title = crossActionTitle.trim(),
                    )
                    onUpdateState(
                        state.copy(
                            crossCommitteeSynergy = syn.copy(crossChairActions = listOf(item) + syn.crossChairActions),
                        ),
                    )
                    crossActionTitle = ""
                    onShowToast("Added Cross-Chair action")
                },
            ) {
                Text("+ Add")
            }
        }
        syn.crossChairActions.take(5).forEach { ac ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("[${ac.pillar}] ${ac.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        val nextList = syn.crossChairActions.map { if (it.id == ac.id) it.copy(done = !it.done) else it }
                        onUpdateState(state.copy(crossCommitteeSynergy = syn.copy(crossChairActions = nextList)))
                    },
                ) {
                    Text(if (ac.done) "Done ✓" else "Open")
                }
            }
        }
    }
}

// =========================================================================
// 3. MULTI-YEAR INFLATION FORECASTER, 3-TIER FEES & BEAVER FISCAL AUDIT VAULT
// =========================================================================

@Composable
fun V1940FiscalForecasterAndBeaverVaultCard(
    state: ActivitiesHubState,
    focusedActivity: DistrictActivity? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val fv = state.fiscalForecastAndVault
    val targetAct = focusedActivity
        ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
        ?: state.activities.firstOrNull()

    val baseLedgerSum = state.expenseLedger.sumOf { it.amount }
    val forecastRows = remember(baseLedgerSum, state.selectedCycleYear, fv.forecastThroughYear, fv.annualInflationPct, fv.threeTierModel.expectedYouth) {
        V1940CommandSuite.forecastMultiYearEventCosts(
            baseYearCostUsd = baseLedgerSum,
            startYear = state.selectedCycleYear,
            endYear = fv.forecastThroughYear,
            annualInflationPct = fv.annualInflationPct,
            expectedYouth = fv.threeTierModel.expectedYouth,
        )
    }
    val tierSim = remember(fv.threeTierModel) {
        V1940CommandSuite.simulateThreeTierRegistrationPricing(fv.threeTierModel)
    }
    val receiptAudit = remember(state.expenseLedger) {
        V1940CommandSuite.auditReceiptsForDuplicatesAndPaTax(state.expenseLedger)
    }

    var infPctInput by remember(fv.annualInflationPct) { mutableStateOf(fv.annualInflationPct.toString()) }
    var earlyFeeInput by remember(fv.threeTierModel.earlyFee) { mutableStateOf(fv.threeTierModel.earlyFee.toString()) }
    var regFeeInput by remember(fv.threeTierModel.regularFee) { mutableStateOf(fv.threeTierModel.regularFee.toString()) }
    var walkFeeInput by remember(fv.threeTierModel.walkInFee) { mutableStateOf(fv.threeTierModel.walkInFee.toString()) }
    var fixedInput by remember(fv.threeTierModel.fixedCost) { mutableStateOf(fv.threeTierModel.fixedCost.toString()) }
    var varInput by remember(fv.threeTierModel.variablePerScout) { mutableStateOf(fv.threeTierModel.variablePerScout.toString()) }

    var waiverUnit by remember { mutableStateOf("") }
    var waiverSpots by remember { mutableStateOf("2") }
    var waiverAmt by remember { mutableStateOf("15") }

    BentoCard {
        SectionHeaderRow(
            title = "📊 Inflation Forecaster, 3-Tier Pricing & Audit Vault",
            subtitle = "2027–2031+ Cost Trends, Early/Regular/Walk-In Simulator, Campership Offsets (ext. 1216), PA 6% Tax Guard & Audit Bundle (ext. 1212)",
            trailing = {
                StatusPill(label = receiptAudit.badge, tone = receiptAudit.tone)
            },
        )

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val pdf = V1940CommandSuite.generateIndexedCouncilFiscalAuditBundlePdf(context, state, targetAct)
                shareV1940File(
                    context = context,
                    file = pdf,
                    mimeType = "application/pdf",
                    subject = "Beaver Service Center Indexed Council Fiscal Audit Bundle",
                    bodyText = "Indexed multi-section fiscal audit packet for Linda Preston (ext. 1212) & Abby Rose Wertman (ext. 1233).",
                    chooserTitle = "Print / Share Council Fiscal Audit Bundle",
                    onError = onShowToast,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("🖨️ 1-Click Indexed Council Fiscal Audit Bundle PDF")
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = infPctInput,
                onValueChange = { infPctInput = it },
                label = { Text("Annual Inflation %") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    val pct = (infPctInput.toDoubleOrNull() ?: 4.0).coerceIn(0.0, 25.0)
                    onUpdateState(state.copy(fiscalForecastAndVault = fv.copy(annualInflationPct = pct)))
                    onShowToast("Updated ${"%.1f".format(Locale.US, pct)}%/yr inflation forecast")
                },
            ) {
                Text("Forecast")
            }
        }
        forecastRows.take(4).forEach { r ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Cycle ${r.year}: Est. $${"%.2f".format(Locale.US, r.projectedTotalCost)}", style = MaterialTheme.typography.bodySmall)
                Text("Rec. $${r.recommendedZeroDeficitFee}/Scout", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = EmeraldAccent)
            }
        }

        // 3-Tier Fee Simulator
        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("🎟️ Early-Bird / Regular / Walk-In Zero-Deficit Simulator", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(tierSim.verdictBadge, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = fixedInput, onValueChange = { fixedInput = it }, label = { Text("Fixed $") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = varInput, onValueChange = { varInput = it }, label = { Text("Var/Scout $") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = earlyFeeInput, onValueChange = { earlyFeeInput = it }, label = { Text("Early $") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = regFeeInput, onValueChange = { regFeeInput = it }, label = { Text("Reg $") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = walkFeeInput, onValueChange = { walkFeeInput = it }, label = { Text("Walk-In $") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                val nextModel = fv.threeTierModel.copy(
                    fixedCost = fixedInput.toDoubleOrNull() ?: 350.0,
                    variablePerScout = varInput.toDoubleOrNull() ?: 7.5,
                    earlyFee = earlyFeeInput.toDoubleOrNull() ?: 12.0,
                    regularFee = regFeeInput.toDoubleOrNull() ?: 15.0,
                    walkInFee = walkFeeInput.toDoubleOrNull() ?: 18.0,
                )
                onUpdateState(state.copy(fiscalForecastAndVault = fv.copy(threeTierModel = nextModel)))
                onShowToast("Updated 3-Tier Registration Fee Model")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Calculate 3-Tier Revenue Split")
        }

        // Anonymous Campership Waivers & PA 6% Sales-Tax Alerts
        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("🎗️ Anonymous Campership Waivers (Ann Brugger ext. 1216 • Zero PII)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = waiverUnit, onValueChange = { waiverUnit = it }, label = { Text("Unit #") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = waiverSpots, onValueChange = { waiverSpots = it }, label = { Text("Spots") }, singleLine = true, modifier = Modifier.weight(0.55f))
            OutlinedTextField(value = waiverAmt, onValueChange = { waiverAmt = it }, label = { Text("$/Spot") }, singleLine = true, modifier = Modifier.weight(0.65f))
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                if (waiverUnit.isBlank()) {
                    onShowToast("Enter a Unit # (Zero Youth PII)")
                    return@OutlinedButton
                }
                val entry = CampershipWaiverEntry(
                    id = "cw-${System.currentTimeMillis()}",
                    unitLabel = waiverUnit.trim(),
                    youthSpotsCovered = (waiverSpots.toIntOrNull() ?: 1).coerceAtLeast(1),
                    feeWaivedPerSpotUsd = (waiverAmt.toDoubleOrNull() ?: 15.0).coerceAtLeast(0.0),
                )
                onUpdateState(
                    state.copy(
                        fiscalForecastAndVault = fv.copy(campershipWaivers = listOf(entry) + fv.campershipWaivers),
                    ),
                )
                waiverUnit = ""
                onShowToast("Logged campership waiver offset")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            val totalOff = fv.campershipWaivers.sumOf { it.lineOffsetUsd }
            Text("+ Add Campership Offset (Total $${"%.2f".format(Locale.US, totalOff)})")
        }

        if (!receiptAudit.isClean) {
            Spacer(Modifier.height(8.dp))
            (receiptAudit.duplicateAlerts + receiptAudit.paSalesTaxAlerts).take(4).forEach { flag ->
                Text("⚠️ $flag", style = MaterialTheme.typography.bodySmall, color = Copper400)
            }
        }
    }
}

// =========================================================================
// 4. CAMP-TRUCK 4-TILE HANDS-FREE COCKPIT, PA SOUNDBOARD, BILINGUAL & ACCESS
// =========================================================================

@Composable
fun V1940CampTruckCockpitBilingualAndAccessCard(
    state: ActivitiesHubState,
    focusedActivity: DistrictActivity? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val acc = state.accessibilityAndCockpit
    val targetAct = focusedActivity
        ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
        ?: state.activities.firstOrNull()

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val spoken = res.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (spoken.isNotBlank()) {
            val clean = V1900CommandSuite.scrubTextForZeroPiiAi(spoken)
            val newMemo = VoiceFieldMemo(
                id = "vm-${System.currentTimeMillis()}",
                transcript = clean,
                targetBucket = VoiceMemoBucket.ACTION_ITEM,
                orgSection = "FRONTIER_DISTRICT",
                sourceDevice = "CAMP_TRUCK_COCKPIT",
                createdAtLabel = V1900CommandSuite.nowClockLabel(),
            )
            val newAction = CommitteeActionItem(
                id = "ai-${System.currentTimeMillis()}",
                title = clean,
                ownerLabel = state.profile.name,
            )
            onUpdateState(
                state.copy(
                    voiceFieldMemos = listOf(newMemo) + state.voiceFieldMemos,
                    actionItems = listOf(newAction) + state.actionItems,
                ),
            )
            onShowToast("🎙️ Logged voice memo to Action Items")
        }
    }

    var spanishNoteInput by remember(acc.bilingualSpanishNotes) { mutableStateOf(acc.bilingualSpanishNotes) }
    var newZoneName by remember { mutableStateOf("") }
    var newZoneQuiet by remember { mutableStateOf(true) }

    BentoCard {
        SectionHeaderRow(
            title = "🚛 Camp-Truck Cockpit, PA, Bilingual & Access",
            subtitle = "Oversized 4-Tile Hands-Free Console, Bluetooth PA Soundboard, Watch 4 Tactile Signatures, 14pt WCAG AAA & EN/ES Guide",
            trailing = {
                StatusPill(
                    label = if (acc.largePrintPdfEnabled) "14pt AAA ON" else "Standard Print",
                    tone = if (acc.largePrintPdfEnabled) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        // Oversized 4-Tile Hands-Free Driving & Staging Audio Cockpit
        Spacer(Modifier.height(10.dp))
        Text("🚛 Camp-Truck 4-Tile Hands-Free Staging Cockpit", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val brief = V1940CommandSuite.buildCampTruckCockpitBriefing(state)
                    PixelPaVoiceAnnouncer.speak(context, brief)
                    onShowToast("🔊 Speaking Next Event & Tasks")
                },
                modifier = Modifier.weight(1f).heightIn(min = 64.dp),
            ) {
                Text("🔊 Read Event & Tasks", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    runCatching {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate Frontier Field Action Item...")
                        }
                        voiceLauncher.launch(intent)
                    }.onFailure {
                        onShowToast("Speech recognizer unavailable on this device")
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 64.dp),
            ) {
                Text("🎙️ Voice Memo", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:6109263406,1233")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 60.dp),
            ) {
                Text("📞 Key 3 / DE (1233)", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:6109263406,1218")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 60.dp),
            ) {
                Text("📞 HMSR / COI (1218)", fontWeight = FontWeight.Bold)
            }
        }

        // Offline Bluetooth PA Loudspeaker Soundboard
        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("📢 Offline Bluetooth PA Loudspeaker Soundboard", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        V1940CommandSuite.PA_SOUNDBOARD_PRESETS.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                pair.forEach { (_, label, speech) ->
                    OutlinedButton(
                        onClick = {
                            ringV1940PaChime()
                            PixelPaVoiceAnnouncer.speak(context, speech)
                            onShowToast("📢 PA: $label")
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        // Pixel Watch 4 Distinct Tactile Alert Signatures
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("⌚ Pixel Watch 4 Distinct Tactile Alert Signatures", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            V1940CommandSuite.WATCH4_TACTILE_SIGNATURES.forEach { sig ->
                FilterChip(
                    selected = acc.lastTactileSignatureCode == sig.code,
                    onClick = {
                        V1940CommandSuite.triggerPhoneHapticPreview(context, sig.code)
                        val updated = state.copy(
                            accessibilityAndCockpit = acc.copy(
                                lastTactileSignatureCode = sig.code,
                                lastTactileFiredEpochMs = System.currentTimeMillis(),
                            ),
                        )
                        onUpdateState(updated)
                        scope.launch {
                            PhoneWearSyncManager.pushSnapshotToWear(context, updated)
                        }
                        onShowToast("⌚ Synced Watch 4 Tactile Alert: ${sig.label}")
                    },
                    label = { Text(sig.label) },
                )
            }
        }

        // 14pt Large-Print Outdoor PDF Toggle + Bilingual Guide + Adaptive Zones
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("🔎 14pt Large-Print Outdoor PDF Mode (WCAG AAA)", fontWeight = FontWeight.Bold)
                Text("Enlarges printable clipboards, fiscal bundles & family guides to 14pt+", style = MaterialTheme.typography.bodySmall)
            }
            Switch(
                checked = acc.largePrintPdfEnabled,
                onCheckedChange = { checked ->
                    onUpdateState(state.copy(accessibilityAndCockpit = acc.copy(largePrintPdfEnabled = checked)))
                    onShowToast(if (checked) "14pt Large-Print PDF Mode ON" else "Standard PDF sizing restored")
                },
            )
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = spanishNoteInput,
            onValueChange = { spanishNoteInput = it },
            label = { Text("Optional Custom Spanish Family Note (ext. 1224)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                val syncedState = state.copy(
                    accessibilityAndCockpit = acc.copy(bilingualSpanishNotes = spanishNoteInput.trim()),
                )
                onUpdateState(syncedState)
                val pdf = V1940CommandSuite.generateBilingualFamilyWelcomeGuidePdf(context, syncedState, targetAct)
                shareV1940File(
                    context = context,
                    file = pdf,
                    mimeType = "application/pdf",
                    subject = "Bilingual Family Welcome & Packing Guide (English + Español)",
                    bodyText = "Dual-language English + Español parent packing list & check-in guide.",
                    chooserTitle = "Print / Share Bilingual Family Guide PDF",
                    onError = onShowToast,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("🖨️ 1-Click Bilingual (English + Español) Family Guide PDF")
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newZoneName,
                onValueChange = { newZoneName = it },
                label = { Text("Adaptive / Sensory-Quiet Zone") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = newZoneQuiet,
                onClick = { newZoneQuiet = !newZoneQuiet },
                label = { Text("🤫 Quiet") },
            )
            OutlinedButton(
                onClick = {
                    if (newZoneName.isBlank()) return@OutlinedButton
                    val zn = AdaptiveAccessibilityZone(
                        id = "az-${System.currentTimeMillis()}",
                        zoneName = newZoneName.trim(),
                        wheelchairAccessible = true,
                        isSensoryQuietZone = newZoneQuiet,
                    )
                    onUpdateState(
                        state.copy(
                            accessibilityAndCockpit = acc.copy(adaptiveZones = listOf(zn) + acc.adaptiveZones),
                        ),
                    )
                    newZoneName = ""
                    onShowToast("Added Adaptive / Sensory Zone")
                },
            ) {
                Text("+ Zone")
            }
        }
        acc.adaptiveZones.take(4).forEach { z ->
            Text(
                "• ♿ ${z.zoneName}${if (z.isSensoryQuietZone) " (🤫 Sensory-Quiet Zone)" else ""}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}
