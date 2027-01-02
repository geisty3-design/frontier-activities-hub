package com.chadgeist.frontieractivities.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private fun shareV2000File(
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
        onError("Unable to share export: ${err.message}")
    }
}

private fun copyV2000Clipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun dialBeaverExtension(context: Context, ext: String) {
    runCatching {
        val telUri = Uri.parse("tel:6109263406,$ext")
        context.startActivity(Intent(Intent.ACTION_DIAL, telUri))
    }
}

// =========================================================================
// 1. HAWK MOUNTAIN COUNCIL MULTI-DISTRICT FEDERATION HUB & PUBLIC MICRO-SITE
// =========================================================================

@Composable
fun V2000CouncilFederationAndMicroSiteCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fed = state.councilFederation
    val split = remember(fed) { V2000CommandSuite.computeFederationJointSplit(fed) }

    var titleInput by remember(fed.jointEventTitle) { mutableStateOf(fed.jointEventTitle) }
    var dateInput by remember(fed.jointTargetDate) { mutableStateOf(fed.jointTargetDate) }
    var venueInput by remember(fed.jointVenue) { mutableStateOf(fed.jointVenue) }
    var frontierYouthInput by remember(fed.frontierExpectedYouth) { mutableStateOf(fed.frontierExpectedYouth.toString()) }
    var blackRockYouthInput by remember(fed.blackRockExpectedYouth) { mutableStateOf(fed.blackRockExpectedYouth.toString()) }
    var councilYouthInput by remember(fed.councilAtLargeYouth) { mutableStateOf(fed.councilAtLargeYouth.toString()) }
    var budgetInput by remember(fed.sharedBudgetUsd) { mutableStateOf("%.2f".format(Locale.US, fed.sharedBudgetUsd)) }

    var subCampNameInput by remember { mutableStateOf("") }
    var selectedHostIdx by remember { mutableIntStateOf(0) }
    var subCampOwnerInput by remember { mutableStateOf("") }

    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }.ifEmpty { state.activities }
    }
    var selectedPortalActId by remember(fed.portalLinkedActivityId, yearActs) {
        mutableStateOf(
            fed.portalLinkedActivityId.takeIf { id -> id.isNotBlank() && yearActs.any { it.id == id } }
                ?: yearActs.firstOrNull()?.id.orEmpty()
        )
    }
    val linkedAct = yearActs.firstOrNull { it.id == selectedPortalActId }
    var slugInput by remember(fed.portalSlug, linkedAct?.id) {
        mutableStateOf(
            fed.portalSlug.ifBlank {
                V2000CommandSuite.sanitizeEventPortalSlug(
                    linkedAct?.title ?: fed.jointEventTitle.ifBlank { "frontier-camporee" }
                )
            }
        )
    }
    var isPublishingPortal by remember { mutableStateOf(false) }

    val baseWebUrl = remember(state.vanityBaseUrl) {
        state.vanityBaseUrl.trim().ifBlank { CloudSyncManager.DEFAULT_WEB_COMPANION_URL }.trimEnd('/')
    }
    val sanitizedSlug = V2000CommandSuite.sanitizeEventPortalSlug(slugInput)
    val livePortalUrl = "$baseWebUrl/?portal=$sanitizedSlug"
    val countdownBadge = remember(linkedAct?.targetDate, fed.jointTargetDate) {
        V2000CommandSuite.computePortalCountdownBadge(
            linkedAct?.targetDate?.ifBlank { fed.jointTargetDate } ?: fed.jointTargetDate
        )
    }

    fun applyFed(updatedFed: CouncilFederationHubConfig, toastMsg: String? = null) {
        val next = state.copy(councilFederation = updatedFed)
        onUpdateState(next)
        scope.launch {
            runCatching { PhoneWearSyncManager.pushSnapshotToWear(context, next) }
        }
        if (!toastMsg.isNullOrBlank()) onShowToast(toastMsg)
    }

    BentoCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeaderRow(
                title = "Joint-Camporee Split & Event Micro-Site",
                subtitle = "Council Multi-District Federation & Zero-PII Public Portal",
                trailing = {
                    StatusPill(label = split.cupLeaderBadge, tone = split.tone)
                },
            )

            Text(
                text = "Coordinate joint Council camporees & championships alongside Frontier DE Abby Wertman (ext. 1233), Black Rock DE David McKeown (ext. 1217), Field Director Brennan Malenovitch (ext. 1224), and CEO / Outdoor Program Andrew Nam (ext. 1225), plus publish a read-only Zero-PII public event micro-site.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                label = { Text("Joint Council / Multi-District Event Title") },
                placeholder = { Text("e.g., Hawk Mountain Council Joint Fall Camporee") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = dateInput,
                    onValueChange = { dateInput = it },
                    label = { Text("Target Date (YYYY-MM-DD)") },
                    placeholder = { Text("2027-10-16") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = venueInput,
                    onValueChange = { venueInput = it },
                    label = { Text("Host Reservation / Venue") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = frontierYouthInput,
                    onValueChange = { frontierYouthInput = it },
                    label = { Text("Frontier Youth") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = blackRockYouthInput,
                    onValueChange = { blackRockYouthInput = it },
                    label = { Text("Black Rock (1217)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = councilYouthInput,
                    onValueChange = { councilYouthInput = it },
                    label = { Text("Council / Crews") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = budgetInput,
                    onValueChange = { budgetInput = it },
                    label = { Text("Shared Joint Budget ($)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        applyFed(
                            fed.copy(
                                jointEventTitle = titleInput.trim(),
                                jointTargetDate = dateInput.trim(),
                                jointVenue = venueInput.trim().ifBlank { "Hawk Mountain Scout Reservation (HMSR)" },
                                frontierExpectedYouth = frontierYouthInput.toIntOrNull()?.coerceAtLeast(0) ?: fed.frontierExpectedYouth,
                                blackRockExpectedYouth = blackRockYouthInput.toIntOrNull()?.coerceAtLeast(0) ?: fed.blackRockExpectedYouth,
                                councilAtLargeYouth = councilYouthInput.toIntOrNull()?.coerceAtLeast(0) ?: fed.councilAtLargeYouth,
                                sharedBudgetUsd = budgetInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: fed.sharedBudgetUsd,
                            ),
                            "Saved Multi-District Federation split ✓",
                        )
                    },
                ) {
                    Text("💾 Save Split")
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Proportional Turnout & Cost-Split (${split.totalYouth} Youth • $${"%.2f".format(Locale.US, split.perYouthCostUsd)}/Scout)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent,
                    )
                    Text(
                        text = "• Frontier District: ${split.frontierYouth} Youth (${split.frontierPct}%) → $${"%.2f".format(Locale.US, split.frontierShareUsd)}\n" +
                            "• Black Rock District: ${split.blackRockYouth} Youth (${split.blackRockPct}%) → $${"%.2f".format(Locale.US, split.blackRockShareUsd)}\n" +
                            "• Council At-Large / Crews: ${split.councilYouth} Youth (${split.councilPct}%) → $${"%.2f".format(Locale.US, split.councilShareUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                applyFed(
                                    fed.copy(frontierCupPoints = fed.frontierCupPoints + 5),
                                    "Frontier District +5 Council Cup pts!",
                                )
                            },
                        ) {
                            Text("🏆 Frontier +5 (${fed.frontierCupPoints})")
                        }
                        OutlinedButton(
                            onClick = {
                                applyFed(
                                    fed.copy(blackRockCupPoints = fed.blackRockCupPoints + 5),
                                    "Black Rock District +5 Council Cup pts!",
                                )
                            },
                        ) {
                            Text("🪨 Black Rock +5 (${fed.blackRockCupPoints})")
                        }
                        TextButton(
                            onClick = {
                                applyFed(
                                    fed.copy(frontierCupPoints = 0, blackRockCupPoints = 0),
                                    "Reset Council Cup scoreboard to 0–0",
                                )
                            },
                        ) {
                            Text("Reset Cup")
                        }
                    }
                }
            }

            // Sub-Camp / Station Ownership Matrix
            Text(
                text = "Sub-Camp, Range & Yukon Town Ownership (${fed.subCampAssignments.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = subCampNameInput,
                    onValueChange = { subCampNameInput = it },
                    label = { Text("Sub-Camp / Station") },
                    placeholder = { Text("North Ridge / Archery") },
                    singleLine = true,
                    modifier = Modifier.weight(1.1f),
                )
                OutlinedTextField(
                    value = subCampOwnerInput,
                    onValueChange = { subCampOwnerInput = it },
                    label = { Text("Lead / Point") },
                    placeholder = { Text("Station Lead") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val activeHost = V2000CommandSuite.HOST_DISTRICTS[selectedHostIdx % V2000CommandSuite.HOST_DISTRICTS.size]
                OutlinedButton(
                    onClick = { selectedHostIdx = (selectedHostIdx + 1) % V2000CommandSuite.HOST_DISTRICTS.size },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Host: $activeHost")
                }
                Button(
                    onClick = {
                        val cleanName = V1900CommandSuite.scrubTextForZeroPiiAi(subCampNameInput).trim()
                        if (cleanName.isBlank()) {
                            onShowToast("Enter a sub-camp, range, or station name first.")
                            return@Button
                        }
                        val entry = FederationSubCampAssignment(
                            id = "sc-${System.currentTimeMillis()}",
                            subCampName = cleanName,
                            hostDistrict = activeHost,
                            leadOwner = V1900CommandSuite.scrubTextForZeroPiiAi(subCampOwnerInput).trim(),
                        )
                        subCampNameInput = ""
                        subCampOwnerInput = ""
                        applyFed(
                            fed.copy(subCampAssignments = fed.subCampAssignments + entry),
                            "Assigned $cleanName to $activeHost ✓",
                        )
                    },
                ) {
                    Text("➕ Assign")
                }
            }

            fed.subCampAssignments.forEach { sc ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "🏕️ ${sc.subCampName} → ${sc.hostDistrict}" +
                                if (sc.leadOwner.isNotBlank()) " (${sc.leadOwner})" else "",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                applyFed(
                                    fed.copy(subCampAssignments = fed.subCampAssignments.filterNot { it.id == sc.id }),
                                    "Removed ${sc.subCampName}",
                                )
                            },
                        ) {
                            Text("✕")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        runCatching { V2000CommandSuite.generateJointFederationCompactPdf(context, state) }
                            .onSuccess { pdf ->
                                shareV2000File(
                                    context = context,
                                    file = pdf,
                                    mimeType = "application/pdf",
                                    subject = "Hawk Mountain Council Multi-District Federation Compact",
                                    bodyText = "Joint Federation cost-split & sub-camp ownership compact (${split.totalYouth} Youth).",
                                    chooserTitle = "Share Joint Federation Compact PDF",
                                    onError = onShowToast,
                                )
                            }
                            .onFailure { err -> onShowToast("PDF error: ${err.message}") }
                    },
                ) {
                    Text("🖨️ Federation Compact PDF")
                }
                OutlinedButton(onClick = { dialBeaverExtension(context, "1217") }) {
                    Text("📞 David McKeown (1217)")
                }
                OutlinedButton(onClick = { dialBeaverExtension(context, "1224") }) {
                    Text("📞 Brennan (1224)")
                }
                OutlinedButton(onClick = { dialBeaverExtension(context, "1225") }) {
                    Text("📞 Andrew Nam (1225)")
                }
            }

            HorizontalDivider()

            // Zero-PII Public Event Micro-Site Publisher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "🌐 Zero-PII Public Event Micro-Site (?portal=$sanitizedSlug)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Copper400,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    label = if (fed.portalPublished) "🟢 LIVE" else "🔒 DRAFT",
                    tone = if (fed.portalPublished) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            }

            if (yearActs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    yearActs.take(8).forEach { act ->
                        val selected = act.id == selectedPortalActId
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedPortalActId = act.id
                                slugInput = V2000CommandSuite.sanitizeEventPortalSlug(act.title)
                            },
                            label = { Text(act.title.take(26)) },
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = slugInput,
                    onValueChange = { slugInput = it },
                    label = { Text("Public Portal Slug") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = countdownBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldAccent,
                )
            }

            Text(
                text = "QR / Share URL: $livePortalUrl\nIncludes Countdown, Venue & Parking Status, Packing List, Live Weather / GTSS Hold Banner, Run-of-Show, Adaptive/Sensory Zones & Top-5 Standings (Strictly Zero Youth PII).",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    enabled = !isPublishingPortal,
                    onClick = {
                        val slug = V2000CommandSuite.sanitizeEventPortalSlug(slugInput)
                        slugInput = slug
                        isPublishingPortal = true
                        val payload = V2000CommandSuite.buildPublicEventPortalPayloadJson(
                            state = state,
                            activityId = selectedPortalActId,
                            requestedSlug = slug,
                            isPublished = true,
                        )
                        scope.launch {
                            val res = V2000CommandSuite.publishEventPortalToCloudServer(
                                baseWebUrl = baseWebUrl,
                                slug = slug,
                                payload = payload,
                            )
                            isPublishingPortal = false
                            res.onSuccess { publishedUrl ->
                                copyV2000Clipboard(context, "Frontier Event Portal URL", publishedUrl)
                                applyFed(
                                    fed.copy(
                                        portalSlug = slug,
                                        portalPublished = true,
                                        portalLinkedActivityId = selectedPortalActId,
                                    ),
                                    "Published Zero-PII Micro-Site & copied URL ✓",
                                )
                            }.onFailure { err ->
                                applyFed(
                                    fed.copy(
                                        portalSlug = slug,
                                        portalPublished = true,
                                        portalLinkedActivityId = selectedPortalActId,
                                    ),
                                    "Saved portal config locally (${err.message ?: "offline"})",
                                )
                            }
                        }
                    },
                ) {
                    Text(if (isPublishingPortal) "⏳ Publishing…" else "🚀 Publish Zero-PII Portal")
                }

                OutlinedButton(
                    onClick = {
                        copyV2000Clipboard(context, "Frontier Event Portal URL", livePortalUrl)
                        onShowToast("Copied $livePortalUrl ✓")
                    },
                ) {
                    Text("📋 Copy QR Link")
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(livePortalUrl)))
                        }.onFailure { err ->
                            onShowToast("Browser error: ${err.message}")
                        }
                    },
                ) {
                    Text("↗ Open Portal")
                }

                if (fed.portalPublished) {
                    TextButton(
                        onClick = {
                            val slug = V2000CommandSuite.sanitizeEventPortalSlug(slugInput)
                            val unpubPayload = V2000CommandSuite.buildPublicEventPortalPayloadJson(
                                state = state,
                                activityId = selectedPortalActId,
                                requestedSlug = slug,
                                isPublished = false,
                            )
                            scope.launch {
                                V2000CommandSuite.publishEventPortalToCloudServer(baseWebUrl, slug, unpubPayload)
                            }
                            applyFed(fed.copy(portalPublished = false), "Unpublished public event portal")
                        },
                    ) {
                        Text("🔒 Unpublish")
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. FULL-YEAR ROLLOVER, EXECUTIVE YEAR-IN-REVIEW & SHA-256 CAPSULE VAULT
// =========================================================================

@Composable
fun V2000RolloverExecutiveReportAndCapsuleVaultCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val srcYear = state.selectedCycleYear
    val dstYear = srcYear + 1
    val annualReport = remember(state, srcYear) {
        V2000CommandSuite.computeExecutiveYearInReview(state, srcYear)
    }

    var checkpointLabelInput by remember { mutableStateOf("Pre-Event Safety Checkpoint") }
    var pendingCapsuleExportText by remember { mutableStateOf("") }

    val saveCapsuleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null || pendingCapsuleExportText.isBlank()) return@rememberLauncherForActivityResult
        scope.launch {
            val wrote = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(pendingCapsuleExportText.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
            }
            wrote.onSuccess {
                onShowToast("Saved SHA-256 verified .fahcapsule vault ✓")
            }.onFailure { err ->
                onShowToast("Save error: ${err.message}")
            }
        }
    }

    val openCapsuleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawRes = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Unable to read selected file")
                }
            }
            val rawText = rawRes.getOrElse { err ->
                onShowToast("Capsule read failed: ${err.message}")
                return@launch
            }
            val verified = V2000CommandSuite.verifyAndUnpackSha256FahCapsule(rawText)
            if (!verified.ok || verified.restoredState == null) {
                onShowToast("❌ ${verified.errorMessage}")
            } else {
                val safetyRing = V2000CommandSuite.recordRollingCheckpoint(
                    state = state,
                    label = "Auto-Safety Before Capsule Restore",
                )
                val merged = verified.restoredState.copy(rollingCheckpoints = safetyRing)
                onUpdateState(merged)
                runCatching { PhoneWearSyncManager.pushSnapshotToWear(context, merged) }
                onShowToast("Verified SHA-256 (${verified.sha256Hex.take(10)}…) & restored '${verified.label}' ✓")
            }
        }
    }

    val aarFixesReadyCount = remember(annualReport.events) {
        annualReport.events.sumOf { act ->
            act.aarFix.split(Regex("[\\r\\n;•]+")).count { it.trim().length >= 4 }
        }
    }

    BentoCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeaderRow(
                title = "$srcYear Executive Review, $dstYear Rollover & Capsule Vault",
                subtitle = "Annual Program Blueprint, Boardroom Report & SHA-256 Vault",
                trailing = {
                    StatusPill(
                        label = if (annualReport.isZeroDeficit) "🟢 Zero-Deficit" else "🟠 Review Net",
                        tone = if (annualReport.isZeroDeficit) HorizonVerdictTone.GOOD else HorizonVerdictTone.WARN,
                    )
                },
            )

            // A. Executive Year-in-Review Summary Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "📊 $srcYear Executive Year-in-Review (Key 3 & CEO Andrew Nam ext. 1225)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent,
                    )
                    Text(
                        text = "• Events: ${annualReport.eventCount} (${annualReport.lockedCount} Council 18m Locked) • Units Reached: ${annualReport.activeUnitsReached}/${annualReport.totalTrackedUnits}\n" +
                            "• Aggregate Turnout (Zero PII): ${annualReport.totalYouth} Youth / ${annualReport.totalAdults} Adults\n" +
                            "• Volunteer & Good-Turn Service: ${annualReport.totalVolunteerHours} hrs • ${annualReport.trailFeetCleared} ft trail • ${"%.1f".format(Locale.US, annualReport.trashLbsRemoved)} lbs trash\n" +
                            "• Financial Stewardship: Revenue $${"%.2f".format(Locale.US, annualReport.grossIncome)} + Camperships $${"%.2f".format(Locale.US, annualReport.campershipOffsetUsd)} − Expenses $${"%.2f".format(Locale.US, annualReport.totalExpenses)} = " +
                            "${if (annualReport.netSurplus >= 0) "+" else "-"}$${"%.2f".format(Locale.US, abs(annualReport.netSurplus))}",
                        style = MaterialTheme.typography.bodySmall,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                runCatching { V2000CommandSuite.generateExecutiveYearInReviewPdf(context, state, srcYear) }
                                    .onSuccess { pdf ->
                                        shareV2000File(
                                            context = context,
                                            file = pdf,
                                            mimeType = "application/pdf",
                                            subject = "Frontier District $srcYear Executive Year-in-Review Report",
                                            bodyText = "Frontier District $srcYear Executive Year-in-Review prepared by ${state.profile.name}.",
                                            chooserTitle = "Share Executive Year-in-Review PDF",
                                            onError = onShowToast,
                                        )
                                    }
                                    .onFailure { err -> onShowToast("PDF error: ${err.message}") }
                            },
                        ) {
                            Text("🖨️ Executive Year-in-Review PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val summary = "Frontier District $srcYear Year-in-Review — ${annualReport.eventCount} events (${annualReport.lockedCount} locked), " +
                                    "${annualReport.totalYouth}Y/${annualReport.totalAdults}A turnout, ${annualReport.activeUnitsReached}/${annualReport.totalTrackedUnits} units reached, " +
                                    "${annualReport.totalVolunteerHours} service hrs, net ${if (annualReport.netSurplus >= 0) "+" else "-"}$${"%.2f".format(Locale.US, abs(annualReport.netSurplus))}."
                                copyV2000Clipboard(context, "Frontier $srcYear Year-in-Review", summary)
                                onShowToast("Copied Key-3 Year-in-Review brief ✓")
                            },
                        ) {
                            Text("📋 Copy Key-3 Brief")
                        }
                    }
                }
            }

            // B. 1-Click Roll Forward Full Year Blueprint
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "⏩ 1-Click Roll Forward Full Year ($srcYear → $dstYear)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Copper400,
                    )
                    Text(
                        text = "Shifts ${annualReport.eventCount} $srcYear event(s) to matching $dstYear Nth weekdays (e.g. 2nd Saturday of Feb → matching 2nd Saturday in $dstYear), promotes $aarFixesReadyCount AAR 'Fix Next Year' note(s) into concrete pre-event checklist tasks, preserves Run-of-Show & fee templates, saves a pre-rollover checkpoint, and resets actuals to $0.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            val outcome = V2000CommandSuite.rollForwardFullYearProgram(
                                state = state,
                                fromYear = srcYear,
                                toYear = dstYear,
                            )
                            onUpdateState(outcome.updatedState)
                            scope.launch {
                                runCatching { PhoneWearSyncManager.pushSnapshotToWear(context, outcome.updatedState) }
                            }
                            onShowToast(outcome.summaryMessage)
                        },
                    ) {
                        Text("⏩ Roll Forward $srcYear → $dstYear Blueprint")
                    }
                }
            }

            HorizontalDivider()

            // C. SHA-256 Verified .fahcapsule Vault & 10-Point Rolling Checkpoints
            Text(
                text = "🔐 SHA-256 Verified .fahcapsule Vault & 10-Point Rolling Restore Ring (${state.rollingCheckpoints.size}/10)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Every .fahcapsule archive and rolling checkpoint embeds a cryptographic SHA-256 digest of the canonical workspace JSON. Tampered or truncated archives are rejected automatically before touching live state.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        pendingCapsuleExportText = V2000CommandSuite.createSha256FahCapsule(
                            state = state,
                            label = "Frontier $srcYear SHA-256 Vault",
                        )
                        saveCapsuleLauncher.launch("Frontier_Activities_${srcYear}_Vault.fahcapsule")
                    },
                ) {
                    Text("💾 Export .fahcapsule")
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            val capsuleText = V2000CommandSuite.createSha256FahCapsule(
                                state = state,
                                label = "Frontier $srcYear SHA-256 Share Vault",
                            )
                            val outDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
                            val file = File(outDir, "Frontier_Vault_${srcYear}_SHA256.fahcapsule")
                            file.writeText(capsuleText, Charsets.UTF_8)
                            shareV2000File(
                                context = context,
                                file = file,
                                mimeType = "application/json",
                                subject = "Frontier Activities Hub SHA-256 .fahcapsule Backup",
                                bodyText = "SHA-256 integrity-verified Frontier Activities Hub workspace capsule.",
                                chooserTitle = "Share SHA-256 .fahcapsule",
                                onError = onShowToast,
                            )
                        }.onFailure { err ->
                            onShowToast("Capsule share failed: ${err.message}")
                        }
                    },
                ) {
                    Text("📤 Share .fahcapsule")
                }

                OutlinedButton(
                    onClick = {
                        openCapsuleLauncher.launch(arrayOf("*/*"))
                    },
                ) {
                    Text("📥 Verify & Restore .fahcapsule")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = checkpointLabelInput,
                    onValueChange = { checkpointLabelInput = it },
                    label = { Text("Rolling Checkpoint Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val nextRing = V2000CommandSuite.recordRollingCheckpoint(
                            state = state,
                            label = checkpointLabelInput.ifBlank { "Manual Checkpoint" },
                        )
                        val updated = state.copy(rollingCheckpoints = nextRing)
                        onUpdateState(updated)
                        scope.launch {
                            runCatching { PhoneWearSyncManager.pushSnapshotToWear(context, updated) }
                        }
                        onShowToast("Saved SHA-256 checkpoint (${nextRing.first().sha256Hex.take(8)}…) ✓")
                    },
                ) {
                    Text("📌 Save")
                }
            }

            if (state.rollingCheckpoints.isEmpty()) {
                Text(
                    text = "No rolling checkpoints saved yet — tap 📌 Save before bulk imports, check-in surges, or annual rollovers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.rollingCheckpoints.take(10).forEach { ckpt ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "📌 ${ckpt.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${ckpt.createdAtIso.take(19).replace('T', ' ')} • ${ckpt.activityCount} events • SHA ${ckpt.sha256Hex.take(10)}…",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val res = V2000CommandSuite.restoreRollingCheckpoint(state, ckpt.id)
                                    if (!res.ok || res.restoredState == null) {
                                        onShowToast("❌ ${res.errorMessage}")
                                    } else {
                                        onUpdateState(res.restoredState)
                                        scope.launch {
                                            runCatching { PhoneWearSyncManager.pushSnapshotToWear(context, res.restoredState) }
                                        }
                                        onShowToast("Restored checkpoint '${ckpt.label}' ✓")
                                    }
                                },
                            ) {
                                Text("⏪ Restore")
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. ADAPTIVE DUAL-PANE "HQ WAR-ROOM" LAYOUT (PIXEL FOLD, TABLETS & PHONES)
// =========================================================================

@Composable
fun V2000AdaptiveHqWarRoomContainer(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    workspaceContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fed = state.councilFederation
    val warRoomEnabled = fed.warRoomDualPaneEnabled
    val hydEval = remember(state.hydrationBellConfig.observedTempF, state.hydrationBellConfig.observedHumidityPct) {
        V1830CommandSuite.evaluateHeatIndexHydrationTier(
            state.hydrationBellConfig.observedTempF,
            state.hydrationBellConfig.observedHumidityPct,
        )
    }

    fun updateAndSyncWatch(nextState: ActivitiesHubState, toastMsg: String? = null) {
        onUpdateState(nextState)
        scope.launch {
            runCatching { PhoneWearSyncManager.pushSnapshotToWear(context, nextState) }
        }
        if (!toastMsg.isNullOrBlank()) onShowToast(toastMsg)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Compact HQ War-Room & Watch 4 Autonomous Status Strip
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = warRoomEnabled,
                        onClick = {
                            val toggled = !warRoomEnabled
                            updateAndSyncWatch(
                                state.copy(
                                    councilFederation = fed.copy(warRoomDualPaneEnabled = toggled),
                                ),
                                if (toggled) "🖥️ Dual-Pane HQ War-Room Layout Active" else "Standard Single-Pane Layout",
                            )
                        },
                        label = {
                            Text(if (warRoomEnabled) "🖥️ HQ War-Room ON" else "🖥️ Dual-Pane War-Room")
                        },
                    )
                    FilterChip(
                        selected = fed.watchWeekendAutonomousLocked,
                        onClick = {
                            val locked = !fed.watchWeekendAutonomousLocked
                            updateAndSyncWatch(
                                state.copy(
                                    councilFederation = fed.copy(watchWeekendAutonomousLocked = locked),
                                ),
                                if (locked) "⌚ Watch 4 Full-Weekend Offline Cache Locked & Pushed ✓"
                                else "⌚ Watch 4 Weekend Cache Unlocked",
                            )
                        },
                        label = {
                            Text(if (fed.watchWeekendAutonomousLocked) "⌚ Watch 4 Weekend Locked ✓" else "⌚ Lock Watch 4 Weekend")
                        },
                    )
                    if (fed.portalPublished && fed.portalSlug.isNotBlank()) {
                        StatusPill(label = "🌐 ?portal=${fed.portalSlug}", tone = HorizonVerdictTone.GOOD)
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWideScreen = maxWidth >= 680.dp
            if (!warRoomEnabled) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    workspaceContent()
                }
            } else if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.width(284.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        V2000WarRoomTacticalCommandRail(
                            state = state,
                            heatIndexF = hydEval.heatIndexF,
                            heatBadge = hydEval.badge,
                            isDualPaneWide = true,
                            onUpdateAndSync = ::updateAndSyncWatch,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        workspaceContent()
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    V2000WarRoomTacticalCommandRail(
                        state = state,
                        heatIndexF = hydEval.heatIndexF,
                        heatBadge = hydEval.badge,
                        isDualPaneWide = false,
                        onUpdateAndSync = ::updateAndSyncWatch,
                    )
                    workspaceContent()
                }
            }
        }
    }
}

@Composable
private fun V2000WarRoomTacticalCommandRail(
    state: ActivitiesHubState,
    heatIndexF: Int,
    heatBadge: String,
    isDualPaneWide: Boolean,
    onUpdateAndSync: (ActivitiesHubState, String?) -> Unit,
) {
    val context = LocalContext.current
    val unresolvedAlerts = remember(state.tacticalDispatches) {
        state.tacticalDispatches.filter { !it.resolved }.take(4)
    }
    val shelterAccounted = remember(state.shelterRollCalls) {
        state.shelterRollCalls.count { it.accountedFor }
    }
    val shelterTotal = state.shelterRollCalls.size
    val nowMs = System.currentTimeMillis()
    val weatherHoldActive = state.derbyAndCheckIn.lastWeatherHoldEpochMs > 0L &&
        (nowMs - state.derbyAndCheckIn.lastWeatherHoldEpochMs) < 30L * 60L * 1000L
    val split = remember(state.councilFederation) {
        V2000CommandSuite.computeFederationJointSplit(state.councilFederation)
    }

    fun pushQuickRadioAlert(kind: String, zoneLabel: String) {
        val stamp = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val speech = TacticalDispatchKind.defaultSpeech(kind, zoneLabel)
        val alert = TacticalDispatchAlert(
            id = "war-${System.currentTimeMillis()}",
            kind = kind,
            zoneLabel = zoneLabel,
            message = speech,
            timestampLabel = stamp,
            epochMs = System.currentTimeMillis(),
            resolved = false,
        )
        onUpdateAndSync(
            state.copy(tacticalDispatches = listOf(alert) + state.tacticalDispatches),
            "${TacticalDispatchKind.badge(kind)} • $zoneLabel",
        )
    }

    BentoCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeaderRow(
                title = "Radio, Weather & Shelter Desk",
                subtitle = if (isDualPaneWide) "Dual-Pane HQ War-Room Rail" else "Pinned HQ War-Room Dock",
                trailing = {
                    StatusPill(
                        label = if (weatherHoldActive) "⚡ 30m HOLD" else "HI ${heatIndexF}°F",
                        tone = if (weatherHoldActive) HorizonVerdictTone.URGENT else HorizonVerdictTone.GOOD,
                    )
                },
            )

            Text(
                text = "FRS Ch 1 HQ • Ch 3 Medical • $heatBadge • Shelter Roll-Call: $shelterAccounted/$shelterTotal • ${split.cupLeaderBadge}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = { pushQuickRadioAlert(TacticalDispatchKind.GENERAL_HQ, "Ch 1 Event HQ") },
                ) {
                    Text("📻 Ch 1 HQ")
                }
                OutlinedButton(
                    onClick = { pushQuickRadioAlert(TacticalDispatchKind.MEDICAL_NEEDED, "Ch 3 Medical Tent") },
                ) {
                    Text("🚑 Ch 3 Med")
                }
                OutlinedButton(
                    onClick = { pushQuickRadioAlert(TacticalDispatchKind.WATER_REFILL, "Station Igloos") },
                ) {
                    Text("🧊 Water")
                }
                OutlinedButton(
                    onClick = { pushQuickRadioAlert(TacticalDispatchKind.TRACK_READY, "Main Arena / Track") },
                ) {
                    Text("🏁 Track")
                }
            }

            unresolvedAlerts.forEach { alert ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${TacticalDispatchKind.badge(alert.kind)} • ${alert.zoneLabel} (${alert.timestampLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                val nextList = state.tacticalDispatches.map {
                                    if (it.id == alert.id) it.copy(resolved = true) else it
                                }
                                onUpdateAndSync(state.copy(tacticalDispatches = nextList), "Resolved ${alert.zoneLabel}")
                            },
                        ) {
                            Text("✓ Clear")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val nextEpoch = if (weatherHoldActive) 0L else System.currentTimeMillis()
                        EventTimerNotificationHelper.syncWeatherHoldNotification(context, nextEpoch)
                        onUpdateAndSync(
                            state.copy(
                                derbyAndCheckIn = state.derbyAndCheckIn.copy(lastWeatherHoldEpochMs = nextEpoch),
                            ),
                            if (nextEpoch > 0L) "⚡ Started 30-Minute GTSS Lightning/Weather Hold" else "Cleared 30m Weather Hold ✓",
                        )
                    },
                ) {
                    Text(if (weatherHoldActive) "✅ Clear 30m Hold" else "⚡ 30m Weather Hold")
                }

                OutlinedButton(
                    onClick = {
                        val nextStatus = ParkingTrafficStatus.next(state.parkingTraffic.status)
                        onUpdateAndSync(
                            state.copy(parkingTraffic = state.parkingTraffic.copy(status = nextStatus)),
                            "Parking: ${ParkingTrafficStatus.shortBadge(nextStatus)}",
                        )
                    },
                ) {
                    Text(ParkingTrafficStatus.shortBadge(state.parkingTraffic.status))
                }

                OutlinedButton(
                    onClick = {
                        val nextRing = V2000CommandSuite.recordRollingCheckpoint(state, "War-Room Quick Checkpoint")
                        onUpdateAndSync(
                            state.copy(rollingCheckpoints = nextRing),
                            "Saved War-Room SHA-256 Checkpoint (${nextRing.size}/10) ✓",
                        )
                    },
                ) {
                    Text("📌 Checkpoint (${state.rollingCheckpoints.size}/10)")
                }
            }
        }
    }
}
