package com.chadgeist.frontieractivities.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ChecklistTask
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.V1700CommandSuite
import java.io.File
import java.time.LocalDate
import java.util.Locale

private fun copyV1700Text(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareV1700Pdf(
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

// =========================================================================
// 1. OFFLINE NATURAL-LANGUAGE QUICK-COMMAND BAR (PIXEL PHONE & VOICE)
// =========================================================================
@Composable
fun V1700NaturalLanguageCommandBarCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    var commandText by remember { mutableStateOf("") }
    var lastResultLine by remember { mutableStateOf("") }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                commandText = spoken
                val outcome = V1700CommandSuite.executeNaturalLanguageCommand(state, spoken)
                lastResultLine = outcome.summaryMessage
                if (outcome.recognized) {
                    onUpdateState(outcome.updatedState)
                    commandText = ""
                }
                onShowToast(outcome.summaryMessage)
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "Offline Natural-Language Quick-Command Bar",
            subtitle = "Type or speak commands to add events, sign out gear totes/scales, add playbook tasks, log receipts, or post #LF-XX items — parsed 100% locally",
            trailing = {
                StatusPill(
                    label = "0ms On-Device",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = commandText,
            onValueChange = { commandText = it },
            label = { Text("Command (e.g. \"Add Cub Fall Fest Oct 16 at HMSR\")") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak command, e.g. 'Sign out 5oz scale to Pack 412 due March 20'")
                    }
                    runCatching { voiceLauncher.launch(intent) }
                        .onFailure { onShowToast("Voice dictation unavailable on this device — type command above.") }
                },
                modifier = Modifier.weight(0.9f),
            ) {
                Text("🎙️ Speak")
            }
            Button(
                onClick = {
                    val outcome = V1700CommandSuite.executeNaturalLanguageCommand(state, commandText)
                    lastResultLine = outcome.summaryMessage
                    if (outcome.recognized) {
                        onUpdateState(outcome.updatedState)
                        commandText = ""
                    }
                    onShowToast(outcome.summaryMessage)
                },
                modifier = Modifier.weight(1.2f),
            ) {
                Text("⚡ Run Command")
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "+ Event" to "Add Cub Fall Fest Oct 16 at HMSR",
                "+ Gear Loan" to "Sign out 5oz scale to Pack 412 due March 20",
                "+ Task" to "Add task Order 150 closing patches",
                "+ Receipt" to "Log receipt 48.50 at Scout Shop for ribbons",
            ).forEach { (chipLabel, template) ->
                AssistChip(
                    onClick = { commandText = template },
                    label = { Text(chipLabel) },
                )
            }
        }

        if (lastResultLine.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = lastResultLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// =========================================================================
// 2. SMART DATE-CONFLICT, 18M DETECTOR & MULTI-YEAR AAR CO-PILOT (1. PLAN)
// =========================================================================
@Composable
fun V1700DateConflictAndAarCoPilotCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    var testDateInput by remember { mutableStateOf("") }
    var testTitleInput by remember { mutableStateOf("Proposed Frontier Activity") }

    val workspaceConflicts = remember(state.activities) {
        V1700CommandSuite.scanAllWorkspaceDateConflicts(state)
    }
    val simulatedConflicts = remember(state.activities, testDateInput, testTitleInput) {
        if (testDateInput.trim().length >= 10) {
            V1700CommandSuite.analyzeDateConflictsForProposedDate(
                state = state,
                proposedDateStr = testDateInput.trim(),
                proposedTitle = testTitleInput.ifBlank { "Proposed Activity" },
            )
        } else emptyList()
    }
    val aarAnalysis = remember(state.activities, state.unitBoardSubmissions) {
        V1700CommandSuite.analyzeMultiYearAarPatterns(state)
    }
    val targetAct = remember(state.activities, state.selectedCycleYear, state.publicEventBoard.focusedActivityId) {
        state.activities.firstOrNull { it.id == state.publicEventBoard.focusedActivityId }
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()
    }

    BentoCard {
        SectionHeaderRow(
            title = "Smart Date-Conflict Detector & AAR Co-Pilot",
            subtitle = "Checks 2nd-Wed Roundtable, holidays, back-to-back overlaps & 18m locks + extracts recurring AAR fixes",
            trailing = {
                StatusPill(
                    label = if (workspaceConflicts.isEmpty()) "0 Conflicts ✓" else "${workspaceConflicts.size} Alerts",
                    tone = if (workspaceConflicts.isEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.WARN,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        // Interactive Proposed Date Tester
        Text(
            text = "🗓️ Test Any Proposed Event Date Before Submitting to Council",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = testDateInput,
                onValueChange = { testDateInput = it.trim() },
                label = { Text("YYYY-MM-DD") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = testTitleInput,
                onValueChange = { testTitleInput = it },
                label = { Text("Draft Title") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
        }

        if (testDateInput.length >= 10) {
            Spacer(Modifier.height(6.dp))
            if (simulatedConflicts.isEmpty()) {
                Text(
                    text = "✓ $testDateInput is clear of 2nd-Wed Roundtable, major holidays, and existing Frontier District events!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    simulatedConflicts.forEach { f ->
                        Text(
                            text = "⚠️ ${f.headline} — ${f.recommendation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        if (workspaceConflicts.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Active Schedule & 18-Month Horizon Warnings (${workspaceConflicts.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                workspaceConflicts.take(6).forEach { c ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${c.activityTitle} (${c.targetDate}) • ${c.headline}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = c.recommendation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Multi-Year AAR Pattern & Improvement Analyzer
        Text(
            text = "📊 Multi-Year AAR Pattern & Improvement Analyzer" +
                (if (aarAnalysis.averageStarRating > 0.0) " • %.1f★ Avg (%d surveys)".format(Locale.US, aarAnalysis.averageStarRating, aarAnalysis.totalSurveyCount) else ""),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        if (aarAnalysis.topThemes.isEmpty()) {
            Text(
                text = "No recurring AAR fix trends yet. As you record post-event AAR notes or receive 1–5★ unit surveys on ?eventBoard=<CODE>, recurring themes surface here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                aarAnalysis.topThemes.take(4).forEach { theme ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${theme.themeLabel} (${theme.mentionCount}×)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (targetAct != null) {
                                    TextButton(
                                        onClick = {
                                            val newTask = ChecklistTask(
                                                id = "aar-fix-${System.currentTimeMillis()}",
                                                title = theme.suggestedChecklistTask,
                                                done = false,
                                            )
                                            onUpdateState(
                                                state.copy(
                                                    activities = state.activities.map { a ->
                                                        if (a.id == targetAct.id) a.copy(checklist = a.checklist + newTask) else a
                                                    }
                                                )
                                            )
                                            onShowToast("Added AAR fix to ${targetAct.title} playbook ✓")
                                        },
                                    ) {
                                        Text("+ Adopt into Playbook")
                                    }
                                }
                            }
                            theme.sampleFixes.forEach { sample ->
                                Text(
                                    text = "• $sample",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. SMART CREDENTIAL-TO-STATION VOLUNTEER MATCHER (2. SAFETY & SETUP)
// =========================================================================
@Composable
fun V1700CredentialToStationMatcherCard(
    state: ActivitiesHubState,
) {
    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
            .ifEmpty { state.activities }
    }
    var selectedActId by remember(yearActs) {
        mutableStateOf(
            state.publicEventBoard.focusedActivityId.takeIf { id -> yearActs.any { it.id == id } }
                ?: yearActs.firstOrNull()?.id.orEmpty()
        )
    }
    val focusedAct = remember(yearActs, selectedActId) {
        yearActs.firstOrNull { it.id == selectedActId } ?: yearActs.firstOrNull()
    }
    val matches = remember(state.teamMembers, state.volunteerShiftBoard, focusedAct) {
        V1700CommandSuite.matchCredentialsToOpenStations(state, focusedAct)
    }
    val coveredCount = matches.count { it.isCovered }

    BentoCard {
        SectionHeaderRow(
            title = "Smart Credential-to-Station Volunteer Matcher",
            subtitle = "Matches your Support Team's valid YPT, BALOO, IOLS, Rangemaster, EMT/WFA & 5-Yr STCA credentials to event safety roles",
            trailing = {
                StatusPill(
                    label = "$coveredCount/${matches.size} Covered",
                    tone = if (coveredCount == matches.size) HorizonVerdictTone.GOOD else HorizonVerdictTone.WARN,
                )
            },
        )

        Spacer(Modifier.height(8.dp))

        if (yearActs.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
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
            Spacer(Modifier.height(8.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            matches.forEach { m ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = m.stationOrRoleLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(
                                label = if (m.isCovered) "${m.requiredTag} ✓" else "Needs ${m.requiredTag}",
                                tone = if (m.isCovered) HorizonVerdictTone.GOOD else HorizonVerdictTone.WARN,
                            )
                        }
                        Text(
                            text = m.recommendation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. MONTHLY DISTRICT COMMITTEE CHAIR PROGRESS BRIEF (1. PLAN & SCHEDULE)
// =========================================================================
@Composable
fun V1700MonthlyDistrictCommitteeBriefCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val briefText = remember(state) {
        V1700CommandSuite.buildMonthlyDistrictCommitteeBrief(state, LocalDate.now())
    }

    BentoCard {
        SectionHeaderRow(
            title = "Monthly District Committee Chair Progress Brief",
            subtitle = "1-tap 30-day progress summary for District Chair Randy Michael Harders, Vice-Chair Mandy Diana Hinkel & DE Abby Wertman",
            trailing = {
                StatusPill(
                    label = "Committee Ready",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = briefText.lines().take(12).joinToString("\n") + "\n…",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(10.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    copyV1700Text(context, "Frontier Monthly Committee Brief", briefText)
                    onShowToast("Copied Monthly District Committee Brief ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📋 Copy")
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        val recipients = state.leadershipContacts
                            .filter {
                                it.personName.contains("Harders", ignoreCase = true) ||
                                    it.personName.contains("Hinkel", ignoreCase = true) ||
                                    it.personName.contains("Wertman", ignoreCase = true)
                            }
                            .mapNotNull { it.email.takeIf { e -> e.contains("@") } }
                            .joinToString(",")
                        val mailto = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$recipients")
                            putExtra(Intent.EXTRA_SUBJECT, "Frontier District Activities Committee Monthly Progress Brief (${LocalDate.now()})")
                            putExtra(Intent.EXTRA_TEXT, briefText)
                        }
                        context.startActivity(mailto)
                    }.onFailure {
                        copyV1700Text(context, "Frontier Monthly Committee Brief", briefText)
                        onShowToast("Copied brief to clipboard (paste into email) ✓")
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("✉️ Email")
            }
            Button(
                onClick = {
                    runCatching {
                        val pdf = V1700CommandSuite.generateMonthlyCommitteeBriefPdf(context, state)
                        shareV1700Pdf(
                            context = context,
                            pdfFile = pdf,
                            subject = "Frontier District Committee Monthly Activities Brief",
                            bodyText = briefText,
                            chooserTitle = "Print or Share Monthly Committee Brief PDF",
                            onError = onShowToast,
                        )
                    }.onFailure { err -> onShowToast("PDF error: ${err.message}") }
                },
                modifier = Modifier.weight(1.1f),
            ) {
                Text("🖨️ PDF")
            }
        }
    }
}

// =========================================================================
// 5. SHORT .CLOUD.RUN VANITY URL & PERMANENT TOTE QR STICKER SHEET (4. CLOSEOUT)
// =========================================================================
@Composable
fun V1700VanityDomainAndToteQrStickersCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var vanityDraft by remember(state.vanityBaseUrl) {
        mutableStateOf(state.vanityBaseUrl.ifBlank { "https://frontier-activities-hub.cloud.run" })
    }
    val stickers = remember(state) { V1700CommandSuite.buildToteAndClipboardStickers(state) }
    val cliCmd = remember(vanityDraft) { V1700CommandSuite.buildCloudRunDomainMappingCommand(vanityDraft) }

    BentoCard {
        SectionHeaderRow(
            title = "Short .cloud.run URL & Permanent Tote QR Stickers",
            subtitle = "Configure a short .cloud.run domain for printed QR codes & generate 10-up weatherproof 2\"×4\" tote & clipboard QR/NFC labels",
            trailing = {
                StatusPill(
                    label = "${stickers.size} Labels",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = vanityDraft,
                onValueChange = { vanityDraft = it },
                label = { Text("Short QR Domain (e.g. https://frontier-activities-hub.cloud.run)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    val normalized = V1700CommandSuite.normalizeVanityBaseUrl(vanityDraft)
                    onUpdateState(state.copy(vanityBaseUrl = normalized))
                    onShowToast("Saved QR base domain: $normalized ✓")
                },
            ) {
                Text("Save URL")
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    copyV1700Text(context, "Cloud Run Domain Mapping Command", cliCmd)
                    onShowToast("Copied Cloud Run .cloud.run mapping command ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📋 Copy gcloud Map Cmd")
            }
            Button(
                onClick = {
                    runCatching {
                        val pdf = V1700CommandSuite.generatePermanentToteQrStickerSheetPdf(context, state)
                        shareV1700Pdf(
                            context = context,
                            pdfFile = pdf,
                            subject = "Frontier District Weatherproof Tote & Clipboard QR Stickers",
                            bodyText = "10-Up (2\"×4\" Avery 5163/8163) weatherproof vinyl QR & NFC sticker sheet for Frontier District equipment totes and live QR clipboards.",
                            chooserTitle = "Print Weatherproof Tote QR Sticker Sheet",
                            onError = onShowToast,
                        )
                    }.onFailure { err -> onShowToast("PDF error: ${err.message}") }
                },
                modifier = Modifier.weight(1.25f),
            ) {
                Text("🏷️ Print 10-Up Tote QR Sheet")
            }
        }
    }
}
