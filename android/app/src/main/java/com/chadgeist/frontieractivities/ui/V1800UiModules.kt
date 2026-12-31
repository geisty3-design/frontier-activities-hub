package com.chadgeist.frontieractivities.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.CrestPalettePreset
import com.chadgeist.frontieractivities.util.V1800CommandSuite
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

private fun copyV1800Text(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareV1800File(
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
        onError("Unable to open share sheet: ${err.message}")
    }
}

private fun encodePatchImageUriToDataUrl(context: Context, uri: Uri): String? = runCatching {
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val src = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
    val maxSide = 160
    val ratio = minOf(maxSide.toFloat() / src.width.coerceAtLeast(1), maxSide.toFloat() / src.height.coerceAtLeast(1), 1f)
    val scaled = Bitmap.createScaledBitmap(
        src,
        (src.width * ratio).toInt().coerceAtLeast(1),
        (src.height * ratio).toInt().coerceAtLeast(1),
        true,
    )
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
    "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}.getOrNull()

// =========================================================================
// 1. INCOMING CHAIR / VICE-CHAIR HANDOVER CAPSULE (.FAHHANDOVER + PDF BINDER)
// =========================================================================
@Composable
fun V1800IncomingChairHandoverCapsuleCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var incomingLeadName by remember { mutableStateOf("Incoming Frontier Activities Lead") }
    var handoverNotes by remember { mutableStateOf("") }

    val importCapsuleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val res = V1800CommandSuite.importHandoverCapsuleIntoState(state, raw)
                if (res.ok) {
                    onUpdateState(res.updatedState)
                }
                onShowToast(res.summaryMessage)
            }.onFailure { err ->
                onShowToast("Handover import error: ${err.message}")
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "Incoming Chair / Vice-Chair Handover Capsule",
            subtitle = "Package custom playbooks, venue GPS maps, vendor quote specs, gear totes & AAR lessons into .fahhandover + PDF Binder",
            trailing = {
                StatusPill(
                    label = "${state.activities.size} Playbooks",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = incomingLeadName,
            onValueChange = { incomingLeadName = it },
            label = { Text("Recipient / Incoming Co-Chair or Successor") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(6.dp))

        OutlinedTextField(
            value = handoverNotes,
            onValueChange = { handoverNotes = it },
            label = { Text("Continuity Notes (e.g., HMSR 18m reservation tips, trailer keys)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    runCatching {
                        val json = V1800CommandSuite.encodeHandoverCapsuleJson(state, incomingLeadName, handoverNotes)
                        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val f = File(outDir, "frontier-chair-handover-${LocalDate.now()}.fahhandover")
                        f.writeText(json)
                        shareV1800File(
                            context = context,
                            file = f,
                            mimeType = "application/json",
                            subject = "Frontier District Activities Chair Handover Capsule (.fahhandover)",
                            bodyText = "Sanitized Frontier District institutional memory capsule (.fahhandover): playbooks, venue GPS maps, equipment totes, patch vendor price-break specs & AAR lessons.",
                            chooserTitle = "Export / Share .fahhandover Capsule",
                            onError = onShowToast,
                        )
                    }.onFailure { err -> onShowToast("Capsule export error: ${err.message}") }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📦 .fahhandover")
            }
            OutlinedButton(
                onClick = {
                    runCatching { importCapsuleLauncher.launch(arrayOf("*/*")) }
                        .onFailure { onShowToast("File picker unavailable on this device.") }
                },
                modifier = Modifier.weight(0.95f),
            ) {
                Text("📥 Import")
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                runCatching {
                    val pdf = V1800CommandSuite.generateIncomingChairHandoverBinderPdf(
                        context = context,
                        state = state,
                        incomingLeadName = incomingLeadName,
                        handoverNotes = handoverNotes,
                    )
                    shareV1800File(
                        context = context,
                        file = pdf,
                        mimeType = "application/pdf",
                        subject = "Frontier District Incoming Activities Chair Handover Binder",
                        bodyText = "Print-ready Frontier District Activities Chair / Vice-Chair Onboarding Binder PDF.",
                        chooserTitle = "Print or Share Handover Binder PDF",
                        onError = onShowToast,
                    )
                }.onFailure { err -> onShowToast("PDF error: ${err.message}") }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("🖨️ Print Incoming Chair Onboarding Binder PDF")
        }
    }
}

// =========================================================================
// 2. ZERO-PII MULTI-YEAR HALL-OF-HONOR & ANNUAL DISTRICT DINNER POSTER PDF
// =========================================================================
@Composable
fun V1800HallOfHonorAndAnnualDinnerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val liveRollup = remember(state) {
        V1800CommandSuite.computeLiveYearImpactRollup(state, state.selectedCycleYear)
    }
    val multiYear = remember(state) {
        V1800CommandSuite.computeMultiYearCumulativeImpact(state)
    }

    var customHonorDraft by remember { mutableStateOf("") }
    var highlightDraft by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "Hall-of-Honor Archive & Annual Dinner Poster",
            subtitle = "Zero-PII multi-year Frontier impact archive (2026 → 2030+) + print-ready Annual District Dinner recognition infographic PDF",
            trailing = {
                StatusPill(
                    label = "${state.hallOfHonorArchives.size} Yr Archived",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))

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
                    text = "${state.selectedCycleYear} Live Impact: ${liveRollup.totalEvents} Events • ${liveRollup.totalUnitsServed} Units • ${liveRollup.totalYouthServed} Youth / ${liveRollup.totalAdultsServed} Adults • ${liveRollup.totalVolunteerHours}h Volunteer Service",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                )
                if (multiYear.trackedYears.size > 1) {
                    Text(
                        text = "Cumulative (${multiYear.trackedYears.first()}–${multiYear.trackedYears.last()}): ${multiYear.totalEvents} Events • ${multiYear.totalYouthServed} Youth • ${multiYear.totalVolunteerHours}h Support Team Service",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                liveRollup.topPatrolsAndPacks.take(3).forEach { honor ->
                    Text(
                        text = "★ $honor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = customHonorDraft,
                onValueChange = { customHonorDraft = it },
                label = { Text("Top Patrol / Pack Honor (Zero Youth PII)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = highlightDraft,
                onValueChange = { highlightDraft = it },
                label = { Text("Year Highlight Note") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val next = V1800CommandSuite.snapshotYearIntoHallOfHonor(
                        state = state,
                        cycleYear = state.selectedCycleYear,
                        highlightNotes = highlightDraft.trim(),
                        customHonorLine = customHonorDraft.trim(),
                    )
                    onUpdateState(next)
                    customHonorDraft = ""
                    highlightDraft = ""
                    onShowToast("Pinned ${state.selectedCycleYear} into Frontier Hall-of-Honor Archive ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("📌 Archive ${state.selectedCycleYear}")
            }
            Button(
                onClick = {
                    runCatching {
                        val pdf = V1800CommandSuite.generateAnnualDistrictDinnerPosterPdf(
                            context = context,
                            state = state,
                            cycleYear = state.selectedCycleYear,
                        )
                        shareV1800File(
                            context = context,
                            file = pdf,
                            mimeType = "application/pdf",
                            subject = "Frontier District Annual Dinner Activities Recognition Poster (${state.selectedCycleYear})",
                            bodyText = "Print-ready ${state.selectedCycleYear} Frontier District Annual Dinner Activities Impact & Support Team Recognition Poster.",
                            chooserTitle = "Print Annual District Dinner Recognition Poster",
                            onError = onShowToast,
                        )
                    }.onFailure { err -> onShowToast("PDF error: ${err.message}") }
                },
                modifier = Modifier.weight(1.2f),
            ) {
                Text("🍽️ Annual Dinner PDF")
            }
        }

        if (state.hallOfHonorArchives.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.hallOfHonorArchives.forEach { yr ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "🏆 ${yr.cycleYear} Frontier Impact: ${yr.totalEvents} Events • ${yr.totalUnitsServed} Units • ${yr.totalYouthServed} Youth • ${yr.totalVolunteerHours}h",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(hallOfHonorArchives = state.hallOfHonorArchives.filterNot { it.cycleYear == yr.cycleYear })
                                        )
                                    },
                                ) {
                                    Text("✕")
                                }
                            }
                            yr.topPatrolsAndPacks.take(3).forEach { line ->
                                Text(
                                    text = "• $line",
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
// 3. SANITIZED CROSS-DISTRICT PLAYBOOK TEMPLATE EXPORTER (.FAHTEMPLATE)
// =========================================================================
@Composable
fun V1800CrossDistrictTemplateExporterCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val acts = state.activities
    var selectedActId by remember(acts) {
        mutableStateOf(
            state.publicEventBoard.focusedActivityId.takeIf { id -> acts.any { it.id == id } }
                ?: acts.firstOrNull()?.id.orEmpty()
        )
    }
    val focusedAct = acts.firstOrNull { it.id == selectedActId } ?: acts.firstOrNull()

    val importTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val res = V1800CommandSuite.importCrossDistrictTemplateIntoState(state, raw, state.selectedCycleYear)
                if (res.ok) onUpdateState(res.updatedState)
                onShowToast(res.summaryMessage)
            }.onFailure { err ->
                onShowToast("Template import error: ${err.message}")
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "Sanitized Cross-District Playbook Template Exporter",
            subtitle = "Share clean checklists + Run-of-Show + rubric structure ONLY (zero workspace data) with sister districts (e.g. Black Rock DE David McKeown ext. 1217)",
            trailing = {
                StatusPill(
                    label = "Zero Data Leak",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(8.dp))

        if (acts.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                acts.forEach { act ->
                    FilterChip(
                        selected = act.id == focusedAct?.id,
                        onClick = { selectedActId = act.id },
                        label = { Text("${act.title} (${act.cycleYear})") },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (focusedAct == null) {
            Text(
                text = "Create an event playbook first or import a sister district's .fahtemplate JSON file below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    runCatching { importTemplateLauncher.launch(arrayOf("*/*")) }
                        .onFailure { onShowToast("File picker unavailable.") }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("📥 Import Sister-District .fahtemplate File")
            }
        } else {
            Text(
                text = "Selected: ${focusedAct.title} • ${focusedAct.checklist.size} checklist items • ${focusedAct.runOfShow.size} Run-of-Show blocks (All unit attendance, finances & volunteer contacts automatically stripped ✓)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        runCatching {
                            val json = V1800CommandSuite.exportSanitizedCrossDistrictTemplateJson(state, focusedAct)
                            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val slug = focusedAct.title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                            val f = File(outDir, "hmc-playbook-$slug.fahtemplate")
                            f.writeText(json)
                            shareV1800File(
                                context = context,
                                file = f,
                                mimeType = "application/json",
                                subject = "Hawk Mountain Council Sanitized Playbook Template — ${focusedAct.title}",
                                bodyText = V1800CommandSuite.buildSisterDistrictTemplateShareSummary(state, focusedAct),
                                chooserTitle = "Share Clean .fahtemplate with Sister District",
                                onError = onShowToast,
                            )
                        }.onFailure { err -> onShowToast("Export error: ${err.message}") }
                    },
                    modifier = Modifier.weight(1.15f),
                ) {
                    Text("📤 Share .fahtemplate")
                }
                OutlinedButton(
                    onClick = {
                        val txt = V1800CommandSuite.buildSisterDistrictTemplateShareSummary(state, focusedAct)
                        val blackRockEmail = state.leadershipContacts
                            .firstOrNull { it.personName.contains("McKeown", ignoreCase = true) }
                            ?.email
                            .orEmpty()
                        runCatching {
                            val mail = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:$blackRockEmail")
                                putExtra(Intent.EXTRA_SUBJECT, "Frontier -> Sister District Playbook Template: ${focusedAct.title}")
                                putExtra(Intent.EXTRA_TEXT, txt)
                            }
                            context.startActivity(mail)
                        }.onFailure {
                            copyV1800Text(context, "Sister-District Playbook Template", txt)
                            onShowToast("Copied clean playbook summary ✓")
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("✉️ Black Rock")
                }
                OutlinedButton(
                    onClick = {
                        runCatching { importTemplateLauncher.launch(arrayOf("*/*")) }
                            .onFailure { onShowToast("File picker unavailable.") }
                    },
                ) {
                    Text("📥")
                }
            }
        }
    }
}

// =========================================================================
// 4. CUSTOM EVENT CREST, COLOR & PDF HEADER STUDIO + ALL-WEATHER ERGONOMICS
// =========================================================================
@Composable
fun V1800CrestStudioAndAllWeatherErgonomicsCard(
    state: ActivitiesHubState,
    themeMode: String,
    winterGloveMode: Boolean,
    onSelectThemeMode: (String) -> Unit,
    onToggleWinterGloveMode: () -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var titleOverride by remember(state.crestStudio.headerTitleOverride) {
        mutableStateOf(state.crestStudio.headerTitleOverride)
    }
    var mottoDraft by remember(state.crestStudio.headerMotto) {
        mutableStateOf(state.crestStudio.headerMotto)
    }

    val patchPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val dataUrl = encodePatchImageUriToDataUrl(context, uri)
            if (dataUrl != null) {
                onUpdateState(
                    state.copy(crestStudio = state.crestStudio.copy(patchArtDataUrl = dataUrl))
                )
                onShowToast("Attached custom event patch art to PDF headers ✓")
            } else {
                onShowToast("Could not decode image — choose a PNG or JPG patch file.")
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "Event Crest Studio & All-Weather Field Ergonomics",
            subtitle = "Customize PDF flyer/poster crests, accent palettes & patch art + toggle Winter-Glove oversized buttons & Sunlight Max-Contrast",
            trailing = {
                StatusPill(
                    label = if (winterGloveMode) "🧤 Glove ON" else CrestPalettePreset.label(state.crestStudio.accentPalette),
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Spacer(Modifier.height(10.dp))

        // All-Weather Outdoor Ergonomics: Winter-Glove Touch + Direct-Sunlight Max-Contrast
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🧤 Winter-Glove Oversized Touch Mode",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Expands tap targets, accordion rows & typography for January Klondike gloves",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = winterGloveMode,
                        onCheckedChange = { onToggleWinterGloveMode() },
                    )
                }

                Text(
                    text = "☀️ All-Weather Field Lighting Palette",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "ridge" to "🌲 Ridge Dark",
                        "sunlight" to "☀️ Direct-Sunlight Max",
                        "daylight" to "🌤️ Daylight Trail",
                        "campfire" to "🔥 Campfire Amber",
                        "rednight" to "🔴 Red Night Vision",
                    ).forEach { (modeKey, modeLbl) ->
                        FilterChip(
                            selected = themeMode == modeKey,
                            onClick = {
                                onSelectThemeMode(modeKey)
                                onShowToast("Lighting: $modeLbl")
                            },
                            label = { Text(modeLbl) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Custom Event Crest, Palette & Patch Art PDF Header Studio
        Text(
            text = "🎨 Custom PDF & Flyer Crest Emblem + Accent Palette",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            V1800CommandSuite.CREST_EMBLEM_CHOICES.forEach { emb ->
                FilterChip(
                    selected = state.crestStudio.crestEmblem == emb,
                    onClick = {
                        onUpdateState(state.copy(crestStudio = state.crestStudio.copy(crestEmblem = emb)))
                    },
                    label = { Text(emb) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CrestPalettePreset.ordered.forEach { pal ->
                FilterChip(
                    selected = state.crestStudio.accentPalette == pal,
                    onClick = {
                        onUpdateState(state.copy(crestStudio = state.crestStudio.copy(accentPalette = pal)))
                        onShowToast("PDF Palette: ${CrestPalettePreset.label(pal)}")
                    },
                    label = { Text(CrestPalettePreset.label(pal)) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = titleOverride,
            onValueChange = { titleOverride = it },
            label = { Text("PDF Header Banner Title (blank = FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = mottoDraft,
            onValueChange = { mottoDraft = it },
            label = { Text("PDF Header Subtitle / Motto") },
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
                    onUpdateState(
                        state.copy(
                            crestStudio = state.crestStudio.copy(
                                headerTitleOverride = titleOverride.trim(),
                                headerMotto = mottoDraft.trim(),
                            )
                        )
                    )
                    onShowToast("Saved Custom PDF Header & Motto ✓")
                },
                modifier = Modifier.weight(0.95f),
            ) {
                Text("💾 Save Text")
            }
            OutlinedButton(
                onClick = {
                    if (state.crestStudio.patchArtDataUrl.isNotBlank()) {
                        onUpdateState(state.copy(crestStudio = state.crestStudio.copy(patchArtDataUrl = "")))
                        onShowToast("Cleared custom patch crest image")
                    } else {
                        runCatching { patchPickerLauncher.launch("image/*") }
                            .onFailure { onShowToast("Image picker unavailable on this device.") }
                    }
                },
                modifier = Modifier.weight(1.05f),
            ) {
                Text(if (state.crestStudio.patchArtDataUrl.isNotBlank()) "✕ Clear Patch Art" else "🖼️ Attach Patch Art")
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                val syncedState = state.copy(
                    crestStudio = state.crestStudio.copy(
                        headerTitleOverride = titleOverride.trim(),
                        headerMotto = mottoDraft.trim(),
                    )
                )
                onUpdateState(syncedState)
                runCatching {
                    val pdf = V1800CommandSuite.generateCrestStudioSamplePosterPdf(context, syncedState, null)
                    shareV1800File(
                        context = context,
                        file = pdf,
                        mimeType = "application/pdf",
                        subject = "Frontier District Branded Event Poster PDF",
                        bodyText = "1-page custom-branded Frontier District event poster with your Crest Studio palette, patch art & live QR.",
                        chooserTitle = "Preview / Print Branded Event Poster PDF",
                        onError = onShowToast,
                    )
                }.onFailure { err -> onShowToast("PDF error: ${err.message}") }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("🖨️ Preview & Print Branded Event Poster PDF")
        }
    }
}
