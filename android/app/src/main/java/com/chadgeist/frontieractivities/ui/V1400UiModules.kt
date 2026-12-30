package com.chadgeist.frontieractivities.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun shareV1400Pdf(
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

private fun copyV1400Text(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun launchV1400EmailDraft(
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
        copyV1400Text(context, subject, "$subject\n\n$body")
        onFallbackToast("Copied email draft to clipboard ✓")
    }
}

private fun decodeDataUrlImageBitmap(dataUrl: String) = runCatching {
    if (!dataUrl.startsWith("data:image/")) return@runCatching null
    val comma = dataUrl.indexOf(',')
    if (comma < 0) return@runCatching null
    val bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

// =========================================================================
// 1. PATCH & TROPHY VENDOR TIER-QUOTE COMPARISON VAULT (VICTORIA EXT. 1210)
// =========================================================================
@Composable
fun V1400PatchVendorTierQuoteCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }

    var selectedActivityId by remember(yearActs) {
        mutableStateOf(yearActs.firstOrNull()?.id.orEmpty())
    }
    var itemTitle by remember { mutableStateOf("") }
    var vendorName by remember { mutableStateOf("") }
    var specSummary by remember { mutableStateOf("3\" 100% embroidered, merrowed border, plastic backing") }
    var p50 by remember { mutableStateOf("") }
    var p100 by remember { mutableStateOf("") }
    var p150 by remember { mutableStateOf("") }
    var p250 by remember { mutableStateOf("") }
    var setupFee by remember { mutableStateOf("") }
    var selectedTier by remember { mutableIntStateOf(100) }
    var pendingThumbDataUrl by remember { mutableStateOf("") }
    var attachTargetQuoteId by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val dataUrl = V1400CommandSuite.compressUriToPatchThumbDataUrl(context, uri)
                if (dataUrl.isNotBlank()) {
                    val targetId = attachTargetQuoteId
                    if (targetId != null) {
                        onUpdateState(
                            state.copy(
                                patchQuoteSheets = state.patchQuoteSheets.map {
                                    if (it.id == targetId) it.copy(artworkThumbDataUrl = dataUrl) else it
                                }
                            )
                        )
                        attachTargetQuoteId = null
                        onShowToast("Attached compressed patch artwork proof ✓")
                    } else {
                        pendingThumbDataUrl = dataUrl
                        onShowToast("Artwork proof staged (<10KB) ✓")
                    }
                } else {
                    onShowToast("Could not read selected image")
                }
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Scout Shop Procurement • Victoria Krott (ext. 1210)",
            title = "Patch & Trophy Vendor Tier-Quote Vault",
            subtitle = "Compare 50 / 100 / 150 / 250 quantity breaks with amortized setup fees, attach artwork proof & push to Scout Shop",
        )

        Spacer(Modifier.height(10.dp))

        if (yearActs.isNotEmpty()) {
            Text(
                text = "Link to ${state.selectedCycleYear} Event (auto-computes -45d artwork approval gate):",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedActivityId.isBlank(),
                    onClick = { selectedActivityId = "" },
                    label = { Text("District / General") },
                )
                yearActs.forEach { act ->
                    FilterChip(
                        selected = selectedActivityId == act.id,
                        onClick = { selectedActivityId = act.id },
                        label = { Text(act.title) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = itemTitle,
                onValueChange = { itemTitle = it },
                label = { Text("Patch or Trophy Title") },
                placeholder = { Text("e.g., 2027 Pinewood Patch") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = vendorName,
                onValueChange = { vendorName = it },
                label = { Text("Vendor Quoted") },
                placeholder = { Text("e.g., Moritz / Stadri") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }

        Spacer(Modifier.height(6.dp))

        OutlinedTextField(
            value = specSummary,
            onValueChange = { specSummary = it },
            label = { Text("Size, Backing, Border & Colors Spec") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = p50,
                onValueChange = { p50 = it },
                label = { Text("50 pcs $") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = p100,
                onValueChange = { p100 = it },
                label = { Text("100 pcs $") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = p150,
                onValueChange = { p150 = it },
                label = { Text("150 pcs $") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = p250,
                onValueChange = { p250 = it },
                label = { Text("250 pcs $") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = setupFee,
                onValueChange = { setupFee = it },
                label = { Text("Setup / Shipping $") },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    attachTargetQuoteId = null
                    imagePicker.launch("image/*")
                },
            ) {
                Text(if (pendingThumbDataUrl.isNotBlank()) "🖼 Proof Ready ✓" else "🖼 Artwork Proof")
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Target Tier:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(50, 100, 150, 250).forEach { tier ->
                FilterChip(
                    selected = selectedTier == tier,
                    onClick = { selectedTier = tier },
                    label = { Text("$tier pcs") },
                )
            }
            Button(
                onClick = {
                    val cleanTitle = itemTitle.trim()
                    if (cleanTitle.isBlank()) {
                        onShowToast("Enter a patch or trophy item title first")
                        return@Button
                    }
                    val entry = PatchVendorQuoteEntry(
                        id = "pq-${System.currentTimeMillis()}",
                        activityId = selectedActivityId,
                        itemTitle = cleanTitle,
                        vendorName = vendorName.trim().ifBlank { "Scout Shop Vendor" },
                        specSummary = specSummary.trim(),
                        artworkThumbDataUrl = pendingThumbDataUrl,
                        priceAt50 = p50.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        priceAt100 = p100.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        priceAt150 = p150.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        priceAt250 = p250.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        setupAndShippingFee = setupFee.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        selectedTierQty = selectedTier,
                    )
                    onUpdateState(state.copy(patchQuoteSheets = listOf(entry) + state.patchQuoteSheets))
                    itemTitle = ""
                    vendorName = ""
                    p50 = ""
                    p100 = ""
                    p150 = ""
                    p250 = ""
                    setupFee = ""
                    pendingThumbDataUrl = ""
                    onShowToast("Saved vendor tier quote ✓")
                },
            ) {
                Text("+ Save Quote")
            }
        }

        if (state.patchQuoteSheets.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "No vendor quotes logged yet — add your patch or trophy price breaks above to compare amortized per-piece costs and lock the -45d artwork gate.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(12.dp))
            val victoriaEmail = state.leadershipContacts
                .firstOrNull { it.id == "hmc-scout-shop-reg" || it.phone.contains("1210") }
                ?.email.orEmpty()

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.patchQuoteSheets.forEach { q ->
                    val linkedAct = state.activities.firstOrNull { it.id == q.activityId }
                    val cutoff = V1400CommandSuite.computeArtworkCutoffAssessment(q, linkedAct)
                    val artBitmap = remember(q.artworkThumbDataUrl) {
                        decodeDataUrlImageBitmap(q.artworkThumbDataUrl)
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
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
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (artBitmap != null) {
                                        Image(
                                            bitmap = artBitmap,
                                            contentDescription = "Patch artwork proof",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "${q.itemTitle} • ${q.vendorName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            text = linkedAct?.let { "${it.title} (${it.targetDate.ifBlank { "TBD" }})" }
                                                ?: q.specSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                StatusPill(
                                    text = cutoff.badge,
                                    tone = if (cutoff.isUrgent) HorizonVerdictTone.URGENT else HorizonVerdictTone.GOOD,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(50, 100, 150, 250).forEach { tier ->
                                    val raw = q.rawUnitPriceForTier(tier)
                                    val eff = q.effectiveUnitCostForTier(tier)
                                    val label = if (raw > 0.0) {
                                        "$tier: $${"%.2f".format(eff)}/ea ($${"%.0f".format(q.totalOrderCostForTier(tier))})"
                                    } else {
                                        "$tier: —"
                                    }
                                    FilterChip(
                                        selected = q.selectedTierQty == tier,
                                        onClick = {
                                            onUpdateState(
                                                state.copy(
                                                    patchQuoteSheets = state.patchQuoteSheets.map {
                                                        if (it.id == q.id) it.copy(selectedTierQty = tier) else it
                                                    }
                                                )
                                            )
                                        },
                                        label = { Text(label) },
                                    )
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
                                        val pushed = V1400CommandSuite.pushQuoteToProcurementState(state, q.id)
                                        if (pushed != null) {
                                            onUpdateState(pushed.first)
                                            onShowToast("Pushed ${pushed.second.neededQuantity} pcs to Scout Shop Ledger (ext. 1210) ✓")
                                        }
                                    },
                                ) {
                                    Text("🛒 Push to Scout Shop (ext. 1210)")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val pdf = V1400CommandSuite.exportPatchQuoteSpecPdf(context, state, q)
                                            val brief = V1400CommandSuite.buildVictoriaPatchQuoteBrief(state, q)
                                            shareV1400Pdf(
                                                context = context,
                                                pdfFile = pdf,
                                                subject = "Patch & Trophy Spec Sheet (ext. 1210): ${q.itemTitle}",
                                                bodyText = brief,
                                                chooserTitle = "Share Patch Spec Sheet PDF",
                                                onError = onShowToast,
                                            )
                                        }
                                    },
                                ) {
                                    Text("📄 Spec PDF")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val brief = V1400CommandSuite.buildVictoriaPatchQuoteBrief(state, q)
                                        launchV1400EmailDraft(
                                            context = context,
                                            toEmail = victoriaEmail,
                                            subject = "Frontier Patch/Trophy Quote (${q.selectedTierQty} pcs): ${q.itemTitle}",
                                            body = brief,
                                            onFallbackToast = onShowToast,
                                        )
                                    },
                                ) {
                                    Text("✉ Email Victoria")
                                }
                                OutlinedButton(
                                    onClick = {
                                        attachTargetQuoteId = q.id
                                        imagePicker.launch("image/*")
                                    },
                                ) {
                                    Text("🖼 Proof")
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                patchQuoteSheets = state.patchQuoteSheets.filterNot { it.id == q.id }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. IN-KIND COMMUNITY DONATION & SPONSORSHIP LEDGER (ANN BRUGGER EXT. 1216)
// =========================================================================
@Composable
fun V1400InKindSponsorshipLedgerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val yearActs = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }

    var selectedActivityId by remember(yearActs) {
        mutableStateOf(yearActs.firstOrNull()?.id.orEmpty())
    }
    var donorName by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(InKindCategory.FOOD_HOSPITALITY) }
    var itemDesc by remember { mutableStateOf("") }
    var estValue by remember { mutableStateOf("") }

    val totalInKindUsd = state.inKindSponsorships.sumOf { it.estimatedValueUsd.coerceAtLeast(0.0) }

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Council Development • Ann Brugger (ext. 1216)",
            title = "In-Kind Community Donation & Sponsorship Ledger",
            subtitle = "Track donated snacks, lumber, trophies & fee waivers ($${"%.0f".format(totalInKindUsd)} total offset) + 1-page Donor Thank-You PDF",
        )

        Spacer(Modifier.height(10.dp))

        if (yearActs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedActivityId.isBlank(),
                    onClick = { selectedActivityId = "" },
                    label = { Text("All Frontier Events") },
                )
                yearActs.forEach { act ->
                    FilterChip(
                        selected = selectedActivityId == act.id,
                        onClick = { selectedActivityId = act.id },
                        label = { Text(act.title) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InKindCategory.ordered.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(InKindCategory.label(cat)) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = donorName,
                onValueChange = { donorName = it },
                label = { Text("Business / Community Donor") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = estValue,
                onValueChange = { estValue = it },
                label = { Text("Est. Value $") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(0.7f),
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = { Text("Contact Person (optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = contactEmail,
                onValueChange = { contactEmail = it },
                label = { Text("Donor Email (optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = itemDesc,
                onValueChange = { itemDesc = it },
                label = { Text("Donated Goods / Waiver Details") },
                placeholder = { Text("e.g., 8 cases apples & hot cocoa for Klondike") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val cleanDonor = donorName.trim()
                    if (cleanDonor.isBlank()) {
                        onShowToast("Enter the business or donor name first")
                        return@Button
                    }
                    val entry = InKindSponsorshipEntry(
                        id = "ink-${System.currentTimeMillis()}",
                        activityId = selectedActivityId,
                        donorOrBusinessName = cleanDonor,
                        contactName = contactName.trim(),
                        contactEmail = contactEmail.trim(),
                        contributionCategory = category,
                        itemDescription = itemDesc.trim().ifBlank { InKindCategory.label(category) },
                        estimatedValueUsd = estValue.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        status = InKindStatus.RECEIVED,
                        receivedDate = LocalDate.now().toString(),
                    )
                    onUpdateState(state.copy(inKindSponsorships = listOf(entry) + state.inKindSponsorships))
                    donorName = ""
                    contactName = ""
                    contactEmail = ""
                    itemDesc = ""
                    estValue = ""
                    onShowToast("Logged in-kind sponsorship ✓")
                },
            ) {
                Text("+ Log")
            }
        }

        if (state.inKindSponsorships.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "No in-kind donations logged yet — record donated food, lumber, trophies, or venue waivers to credit your annual fiscal rollup and print thank-you letters.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.inKindSponsorships.forEach { s ->
                    val act = state.activities.firstOrNull { it.id == s.activityId }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${s.donorOrBusinessName} • $${"%.2f".format(s.estimatedValueUsd)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "${s.itemDescription} (${act?.title ?: "Frontier District"})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                AssistChip(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                inKindSponsorships = state.inKindSponsorships.map {
                                                    if (it.id == s.id) it.copy(status = InKindStatus.next(it.status)) else it
                                                }
                                            )
                                        )
                                    },
                                    label = { Text(InKindStatus.label(s.status)) },
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val pdf = V1400CommandSuite.exportDonorThankYouLetterPdf(context, state, s)
                                            val body = V1400CommandSuite.buildDonorThankYouEmailBody(state, s)
                                            onUpdateState(
                                                state.copy(
                                                    inKindSponsorships = state.inKindSponsorships.map {
                                                        if (it.id == s.id) it.copy(status = InKindStatus.THANKED) else it
                                                    }
                                                )
                                            )
                                            shareV1400Pdf(
                                                context = context,
                                                pdfFile = pdf,
                                                subject = "Thank You from Frontier District, Hawk Mountain Council!",
                                                bodyText = body,
                                                chooserTitle = "Share Donor Thank-You Letter PDF",
                                                onError = onShowToast,
                                            )
                                        }
                                    },
                                ) {
                                    Text("📄 Thank-You Letter PDF")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val body = V1400CommandSuite.buildDonorThankYouEmailBody(state, s)
                                        onUpdateState(
                                            state.copy(
                                                inKindSponsorships = state.inKindSponsorships.map {
                                                    if (it.id == s.id) it.copy(status = InKindStatus.THANKED) else it
                                                }
                                            )
                                        )
                                        launchV1400EmailDraft(
                                            context = context,
                                            toEmail = s.contactEmail,
                                            subject = "Thank You from Frontier District Scouting (${s.donorOrBusinessName})",
                                            body = body,
                                            onFallbackToast = onShowToast,
                                        )
                                    },
                                ) {
                                    Text("✉ Gmail Draft")
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                inKindSponsorships = state.inKindSponsorships.filterNot { it.id == s.id }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. ANNUAL DISTRICT ACTIVITIES MASTER FISCAL ROLLUP (LINDA PRESTON EXT. 1212)
// =========================================================================
@Composable
fun V1400AnnualFiscalRollupCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report = remember(
        state.activities,
        state.gateDeposits,
        state.expenseLedger,
        state.inKindSponsorships,
        state.carryoverCredits,
        state.mileageLogs,
        state.selectedCycleYear,
    ) {
        V1400CommandSuite.computeAnnualFiscalRollup(state, state.selectedCycleYear)
    }

    val lindaEmail = state.leadershipContacts
        .firstOrNull { it.id == "hmc-accounting" || it.phone.contains("1212") }
        ?.email.orEmpty()

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Accounting Closeout • Linda Preston (ext. 1212)",
            title = "${report.cycleYear} Master District Activities Fiscal Rollup",
            subtitle = report.healthHeadline,
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FiscalKpiTile(
                label = "Gross Revenue",
                value = "$${"%.0f".format(report.totalGrossIncome)}",
                modifier = Modifier.weight(1f),
            )
            FiscalKpiTile(
                label = "Cash Expenses",
                value = "$${"%.0f".format(report.totalCashExpenses)}",
                modifier = Modifier.weight(1f),
            )
            FiscalKpiTile(
                label = "Net Cash",
                value = "${if (report.netCashSurplus >= 0) "+" else ""}$${"%.0f".format(report.netCashSurplus)}",
                highlight = report.netCashSurplus < 0,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FiscalKpiTile(
                label = "In-Kind Offset",
                value = "$${"%.0f".format(report.totalInKindSponsorshipValue)}",
                modifier = Modifier.weight(1f),
            )
            FiscalKpiTile(
                label = "Patch Carryover",
                value = "$${"%.0f".format(report.totalCarryoverCreditDollars)}",
                modifier = Modifier.weight(1f),
            )
            FiscalKpiTile(
                label = "Due Volunteers",
                value = "$${"%.0f".format(report.totalUnreimbursedOutOfPocket)}",
                highlight = report.totalUnreimbursedOutOfPocket > 0.0,
                modifier = Modifier.weight(1f),
            )
        }

        if (report.eventRows.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                report.eventRows.forEach { row ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${row.title} (${if (row.isActualized) "Actual" else "Projected"})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${row.targetDate} • Rev $${"%.0f".format(row.grossIncome)} • Exp $${"%.0f".format(row.cashExpenses)}${if (row.inKindValue > 0) " • In-Kind $${"%.0f".format(row.inKindValue)}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${if (row.netCashSurplus >= 0) "+" else ""}$${"%.0f".format(row.netCashSurplus)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (row.netCashSurplus >= 0) EmeraldAccent else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    scope.launch {
                        val pdf = V1400CommandSuite.exportAnnualFiscalRollupPdf(context, state)
                        val brief = V1400CommandSuite.buildAnnualFiscalRollupBrief(state, report)
                        shareV1400Pdf(
                            context = context,
                            pdfFile = pdf,
                            subject = "Frontier District ${report.cycleYear} Master Fiscal Rollup (ext. 1212)",
                            bodyText = brief,
                            chooserTitle = "Share Annual Fiscal Rollup PDF",
                            onError = onShowToast,
                        )
                    }
                },
            ) {
                Text("📄 1-Page Fiscal Rollup PDF")
            }
            OutlinedButton(
                onClick = {
                    val brief = V1400CommandSuite.buildAnnualFiscalRollupBrief(state, report)
                    launchV1400EmailDraft(
                        context = context,
                        toEmail = lindaEmail,
                        subject = "Frontier District ${report.cycleYear} Activities Fiscal Rollup (ext. 1212)",
                        body = brief,
                        onFallbackToast = onShowToast,
                    )
                },
            ) {
                Text("✉ Email Linda & Abby")
            }
        }
    }
}

@Composable
private fun FiscalKpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) Copper400 else EmeraldAccent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// =========================================================================
// 4. VEHICLE & TRACK-TRAILER 2-STAGE LOAD-PLAN MANIFEST (+ NFC STICKER WRITER)
// =========================================================================
@Composable
fun V1400VehicleLoadManifestCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val activityHost = context as? Activity
    val scope = rememberCoroutineScope()

    var itemName by remember { mutableStateOf("") }
    var vehicleZone by remember { mutableStateOf(VehicleLoadZone.TRACK_TRAILER) }
    var assignedDriver by remember { mutableStateOf("") }
    var weightOrNotes by remember { mutableStateOf("") }
    var nfcWriteTarget by remember { mutableStateOf<VehicleLoadManifestItem?>(null) }

    val items = state.vehicleLoadManifest
    val loadedCount = items.count { it.loadStage == VehicleLoadStage.LOADED_IN || it.loadStage == VehicleLoadStage.PACKED_OUT }
    val packedCount = items.count { it.loadStage == VehicleLoadStage.PACKED_OUT }
    val leftAtCampCount = items.count { it.loadStage == VehicleLoadStage.LOADED_IN }

    val targetForNfc = nfcWriteTarget
    if (targetForNfc != null && activityHost != null) {
        DisposableEffect(targetForNfc.id) {
            val payload = V1400CommandSuite.buildLoadNfcPayload(targetForNfc.id)
            val ok = V300FieldSuite.enableForegroundNfcWriter(
                activity = activityHost,
                payloadToWrite = payload,
                onSuccess = {
                    nfcWriteTarget = null
                    onShowToast("Wrote NFC Load-Plan Tag for ${targetForNfc.itemName} ✓")
                },
                onError = { msg ->
                    onShowToast("NFC error: $msg")
                },
            )
            if (!ok) {
                nfcWriteTarget = null
                onShowToast("Enable NFC in Pixel Settings first to program tote stickers")
            }
            onDispose {
                V300FieldSuite.disableForegroundNfcWriter(activityHost)
            }
        }
        AlertDialog(
            onDismissRequest = { nfcWriteTarget = null },
            title = { Text("Tap Blank NFC Sticker to Tote") },
            text = {
                Text(
                    "Hold the back of your Pixel against the gear tote's NDEF sticker to program:\n\n" +
                        "Item: ${targetForNfc.itemName}\n" +
                        "Vehicle: ${VehicleLoadZone.label(targetForNfc.vehicleZone)}\n" +
                        "Payload: ${V1400CommandSuite.buildLoadNfcPayload(targetForNfc.id)}\n\n" +
                        "Once programmed, tapping the sticker advances Staged → Loaded In → Packed Out from Camp."
                )
            },
            confirmButton = {
                TextButton(onClick = { nfcWriteTarget = null }) { Text("Cancel") }
            },
        )
    }

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Zero Gear Left at Camp • Synced with NFC & Pixel Watch 4",
            title = "Vehicle & Track-Trailer 2-Stage Load-Plan Manifest",
            subtitle = "Load-In: $loadedCount/${items.size} • Camp Pack-Out: $packedCount/${items.size}" +
                if (leftAtCampCount > 0) " • $leftAtCampCount still at venue" else "",
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val (nextState, added) = V1400CommandSuite.syncGearTotesIntoLoadManifest(state)
                    onUpdateState(nextState)
                    onShowToast(
                        if (added > 0) "Pulled $added gear tote(s) into Load-Plan ✓"
                        else if (state.gearTotes.isEmpty()) "Add gear totes or enter items below"
                        else "All gear totes already in Load-Plan ✓"
                    )
                },
            ) {
                Text("🔄 Pull My Gear Totes (${state.gearTotes.size})")
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val pdf = V1400CommandSuite.exportVehicleLoadManifestPdf(context, state)
                        shareV1400Pdf(
                            context = context,
                            pdfFile = pdf,
                            subject = "Frontier District Vehicle & Track-Trailer Load-Plan Manifest",
                            bodyText = "2-Stage Load-In ($loadedCount/${items.size}) & Pack-Out ($packedCount/${items.size}) Manifest attached.",
                            chooserTitle = "Share Vehicle Load-Plan PDF",
                            onError = onShowToast,
                        )
                    }
                },
            ) {
                Text("📄 1-Page Load-Plan PDF")
            }
            if (items.any { it.loadStage != VehicleLoadStage.STAGED }) {
                TextButton(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                vehicleLoadManifest = items.map { it.copy(loadStage = VehicleLoadStage.STAGED) }
                            )
                        )
                        onShowToast("Reset Load-Plan to Staged for next event")
                    },
                ) {
                    Text("Reset Stages")
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            VehicleLoadZone.ordered.forEach { z ->
                FilterChip(
                    selected = vehicleZone == z,
                    onClick = { vehicleZone = z },
                    label = { Text(VehicleLoadZone.shortLabel(z)) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = itemName,
                onValueChange = { itemName = it },
                label = { Text("Gear / Track Section") },
                placeholder = { Text("e.g., 4-Lane Pinewood Track") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
            OutlinedTextField(
                value = assignedDriver,
                onValueChange = { assignedDriver = it },
                label = { Text("Driver (opt)") },
                singleLine = true,
                modifier = Modifier.weight(0.8f),
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = weightOrNotes,
                onValueChange = { weightOrNotes = it },
                label = { Text("Tie-Down / Notes (optional)") },
                placeholder = { Text("e.g., Load first against bulkhead") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val clean = itemName.trim()
                    if (clean.isBlank()) {
                        onShowToast("Enter a gear item or track section first")
                        return@Button
                    }
                    val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
                    val added = VehicleLoadManifestItem(
                        id = "load-${System.currentTimeMillis()}",
                        itemName = clean,
                        vehicleZone = vehicleZone,
                        loadStage = VehicleLoadStage.STAGED,
                        assignedDriver = assignedDriver.trim(),
                        weightOrNotes = weightOrNotes.trim(),
                        updatedAtLabel = stamp,
                    )
                    onUpdateState(state.copy(vehicleLoadManifest = state.vehicleLoadManifest + added))
                    itemName = ""
                    weightOrNotes = ""
                    onShowToast("Added to ${VehicleLoadZone.shortLabel(vehicleZone)} ✓")
                },
            ) {
                Text("+ Add")
            }
        }

        if (items.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "No load-plan items yet — tap Pull My Gear Totes or add your track trailer, timer case, canopies, and First-Aid totes above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { lm ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${lm.itemName} • ${VehicleLoadZone.shortLabel(lm.vehicleZone)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    val subParts = listOfNotNull(
                                        lm.assignedDriver.takeIf(String::isNotBlank)?.let { "Driver: $it" },
                                        lm.weightOrNotes.takeIf(String::isNotBlank),
                                        lm.updatedAtLabel.takeIf(String::isNotBlank),
                                    )
                                    if (subParts.isNotEmpty()) {
                                        Text(
                                            text = subParts.joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                StatusPill(
                                    text = VehicleLoadStage.label(lm.loadStage),
                                    tone = when (lm.loadStage) {
                                        VehicleLoadStage.PACKED_OUT -> HorizonVerdictTone.GOOD
                                        VehicleLoadStage.LOADED_IN -> HorizonVerdictTone.WARN
                                        else -> HorizonVerdictTone.NEUTRAL
                                    },
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        val stepped = V1400CommandSuite.advanceLoadItemStage(state, lm.id)
                                        if (stepped != null) {
                                            onUpdateState(stepped.first)
                                            onShowToast("${lm.itemName} → ${VehicleLoadStage.label(stepped.second.loadStage)}")
                                        }
                                    },
                                ) {
                                    Text(
                                        when (lm.loadStage) {
                                            VehicleLoadStage.STAGED -> "🚚 Mark Loaded In ✓"
                                            VehicleLoadStage.LOADED_IN -> "🏕️ Mark Packed Out ✓"
                                            else -> "↺ Reset to Staged"
                                        }
                                    )
                                }
                                OutlinedButton(onClick = { nfcWriteTarget = lm }) {
                                    Text("📲 Write NFC Tag")
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                vehicleLoadManifest = state.vehicleLoadManifest.filterNot { it.id == lm.id }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 5. LEFTOVER PATCH & AWARD CARRYOVER INVENTORY CREDIT TRACKER (EXT. 1210)
// =========================================================================
@Composable
fun V1400CarryoverCreditTrackerCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val scopedActs = remember(state.activities, state.selectedCycleYear, trackScope) {
        val yr = state.activities.filter { it.cycleYear == state.selectedCycleYear }
        if (trackScope != null) yr.filter { it.track == trackScope } else yr
    }

    var sourceActId by remember(scopedActs) { mutableStateOf(scopedActs.firstOrNull()?.id.orEmpty()) }
    var itemTitle by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(CarryoverItemCategory.PATCHES) }
    var disposition by remember { mutableStateOf(CarryoverDisposition.CARRYOVER_NEXT_YEAR) }
    var qtyLeftover by remember { mutableStateOf("") }
    var unitCost by remember { mutableStateOf("") }
    var storageTote by remember { mutableStateOf("") }

    val totalCarryoverUsd = state.carryoverCredits.sumOf { it.totalCreditDollars }

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Surplus Awards & Patches • Victoria Krott (ext. 1210)",
            title = "Leftover Patch & Award Carryover Credit Tracker",
            subtitle = "Track undated surplus patches, ribbons & trophies ($${"%.2f".format(totalCarryoverUsd)} carryover credit) & apply directly to Scout Shop orders",
        )

        Spacer(Modifier.height(10.dp))

        if (scopedActs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedActs.forEach { act ->
                    FilterChip(
                        selected = sourceActId == act.id,
                        onClick = { sourceActId = act.id },
                        label = { Text(act.title) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CarryoverItemCategory.ordered.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(CarryoverItemCategory.label(cat)) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = itemTitle,
                onValueChange = { itemTitle = it },
                label = { Text("Surplus Item") },
                placeholder = { Text("e.g., Undated First Aid Patches") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
            OutlinedTextField(
                value = qtyLeftover,
                onValueChange = { qtyLeftover = it },
                label = { Text("Qty Left") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.55f),
            )
            OutlinedTextField(
                value = unitCost,
                onValueChange = { unitCost = it },
                label = { Text("Unit $") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(0.6f),
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CarryoverDisposition.ordered.forEach { d ->
                FilterChip(
                    selected = disposition == d,
                    onClick = { disposition = d },
                    label = { Text(CarryoverDisposition.label(d)) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = storageTote,
                onValueChange = { storageTote = it },
                label = { Text("Stored In Tote / Location") },
                placeholder = { Text("e.g., HQ Awards Tote #2") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val clean = itemTitle.trim()
                    val qty = qtyLeftover.toIntOrNull()?.coerceAtLeast(1)
                    if (clean.isBlank() || qty == null) {
                        onShowToast("Enter surplus item name and quantity left over")
                        return@Button
                    }
                    val entry = CarryoverInventoryCreditItem(
                        id = "co-${System.currentTimeMillis()}",
                        sourceActivityId = sourceActId,
                        cycleYear = state.selectedCycleYear,
                        itemTitle = clean,
                        category = category,
                        quantityLeftover = qty,
                        unitCostPaid = unitCost.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        disposition = disposition,
                        storageToteLabel = storageTote.trim(),
                    )
                    onUpdateState(state.copy(carryoverCredits = listOf(entry) + state.carryoverCredits))
                    itemTitle = ""
                    qtyLeftover = ""
                    unitCost = ""
                    storageTote = ""
                    onShowToast("Logged $${"%.2f".format(entry.totalCreditDollars)} carryover credit ✓")
                },
            ) {
                Text("+ Log Credit")
            }
        }

        if (state.carryoverCredits.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.carryoverCredits.forEach { c ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${c.itemTitle} • ${c.quantityLeftover} left ($${"%.2f".format(c.totalCreditDollars)})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "${CarryoverDisposition.label(c.disposition)}${if (c.storageToteLabel.isNotBlank()) " • ${c.storageToteLabel}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.procurementItems.take(4).forEach { proc ->
                                    OutlinedButton(
                                        onClick = {
                                            val next = V1400CommandSuite.applyCarryoverToProcurementState(
                                                state = state,
                                                creditId = c.id,
                                                procurementId = proc.id,
                                            )
                                            if (next != null) {
                                                onUpdateState(next)
                                                onShowToast("Applied ${c.quantityLeftover} on-hand carryover to ${proc.title} ✓")
                                            }
                                        },
                                    ) {
                                        Text(
                                            if (c.appliedToProcurementId == proc.id) "✓ Applied: ${proc.title.take(18)}"
                                            else "Apply → ${proc.title.take(18)}"
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                carryoverCredits = state.carryoverCredits.filterNot { it.id == c.id }
                                            )
                                        )
                                    },
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 6. VOLUNTEER MILEAGE & OUT-OF-POCKET REIMBURSEMENT VOUCHER PDF (EXT. 1212)
// =========================================================================
@Composable
fun V1400MileageReimbursementVoucherCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var volunteerName by remember(state.profile.name) { mutableStateOf(state.profile.name) }
    var tripDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var routeText by remember { mutableStateOf("") }
    var purposeText by remember { mutableStateOf("") }
    var milesText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("0.25") }

    val openMileage = state.mileageLogs.filter { !it.reimbursed }
    val openReceipts = state.expenseLedger.filter { !it.reimbursed }
    val openTotalUsd = openMileage.sumOf { it.reimbursementAmount } +
        openReceipts.sumOf { it.amount.coerceAtLeast(0.0) }

    val lindaEmail = state.leadershipContacts
        .firstOrNull { it.id == "hmc-accounting" || it.phone.contains("1212") }
        ?.email.orEmpty()

    BentoCard {
        SectionHeaderRow(
            eyebrow = "Beaver Service Center • Linda Preston (ext. 1212)",
            title = "Volunteer Mileage & Receipt Reimbursement Voucher",
            subtitle = "Combine trip mileage legs + unreimbursed ML Kit OCR receipts ($${"%.2f".format(openTotalUsd)} open) into a 1-page signature PDF",
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = volunteerName,
                onValueChange = { volunteerName = it },
                label = { Text("Claimant / Volunteer") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = tripDate,
                onValueChange = { tripDate = it },
                label = { Text("Trip Date") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = routeText,
                onValueChange = { routeText = it },
                label = { Text("Origin → Destination") },
                placeholder = { Text("e.g., Reading → Beaver Service Ctr RT") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
            OutlinedTextField(
                value = milesText,
                onValueChange = { milesText = it },
                label = { Text("Miles") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(0.55f),
            )
            OutlinedTextField(
                value = rateText,
                onValueChange = { rateText = it },
                label = { Text("$/mi") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(0.55f),
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = purposeText,
                onValueChange = { purposeText = it },
                label = { Text("Activity / Errand Purpose") },
                placeholder = { Text("e.g., Patch pickup & trailer haul to HMSR") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val cleanRoute = routeText.trim()
                    val mi = milesText.toDoubleOrNull()?.coerceAtLeast(0.1)
                    if (cleanRoute.isBlank() || mi == null) {
                        onShowToast("Enter trip route and miles driven")
                        return@Button
                    }
                    val entry = MileageTripEntry(
                        id = "mi-${System.currentTimeMillis()}",
                        date = tripDate.trim().ifBlank { LocalDate.now().toString() },
                        volunteerName = volunteerName.trim().ifBlank { state.profile.name },
                        originToDestination = cleanRoute,
                        purpose = purposeText.trim().ifBlank { "Frontier District Activities" },
                        miles = mi,
                        ratePerMile = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.25,
                    )
                    onUpdateState(state.copy(mileageLogs = listOf(entry) + state.mileageLogs))
                    routeText = ""
                    purposeText = ""
                    milesText = ""
                    onShowToast("Logged ${"%.1f".format(mi)} mi ($${"%.2f".format(entry.reimbursementAmount)}) ✓")
                },
            ) {
                Text("+ Log Trip")
            }
        }

        if (state.mileageLogs.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.mileageLogs.take(8).forEach { m ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${m.date} • ${m.originToDestination} (${"%.1f".format(m.miles)} mi = $${"%.2f".format(m.reimbursementAmount)})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${m.volunteerName} • ${m.purpose}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                AssistChip(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                mileageLogs = state.mileageLogs.map {
                                                    if (it.id == m.id) it.copy(reimbursed = !it.reimbursed) else it
                                                }
                                            )
                                        )
                                    },
                                    label = { Text(if (m.reimbursed) "Paid ✓" else "Open") },
                                )
                                TextButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(mileageLogs = state.mileageLogs.filterNot { it.id == m.id })
                                        )
                                    },
                                ) {
                                    Text("×")
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "Open Voucher Bundle: ${openMileage.size} open mileage leg(s) + ${openReceipts.size} unreimbursed receipt(s) (${openReceipts.count { it.receiptThumbPath.isNotBlank() }} OCR photo proof(s)) = $${"%.2f".format(openTotalUsd)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    scope.launch {
                        val pdf = V1400CommandSuite.exportReimbursementVoucherPdf(
                            context = context,
                            state = state,
                            volunteerName = volunteerName,
                            mileageItems = openMileage,
                            expenseItems = openReceipts,
                        )
                        val brief = V1400CommandSuite.buildReimbursementVoucherBrief(
                            state = state,
                            volunteerName = volunteerName,
                            mileageItems = openMileage,
                            expenseItems = openReceipts,
                        )
                        shareV1400Pdf(
                            context = context,
                            pdfFile = pdf,
                            subject = "Volunteer Reimbursement Voucher (ext. 1212): ${volunteerName.ifBlank { state.profile.name }}",
                            bodyText = brief,
                            chooserTitle = "Share Reimbursement Voucher PDF",
                            onError = onShowToast,
                        )
                    }
                },
            ) {
                Text("📄 Export Voucher PDF (ext. 1212)")
            }
            OutlinedButton(
                onClick = {
                    val brief = V1400CommandSuite.buildReimbursementVoucherBrief(
                        state = state,
                        volunteerName = volunteerName,
                        mileageItems = openMileage,
                        expenseItems = openReceipts,
                    )
                    launchV1400EmailDraft(
                        context = context,
                        toEmail = lindaEmail,
                        subject = "Frontier Reimbursement Voucher ($${"%.2f".format(openTotalUsd)}) — ${volunteerName.ifBlank { state.profile.name }}",
                        body = brief,
                        onFallbackToast = onShowToast,
                    )
                },
            ) {
                Text("✉ Email Linda Preston")
            }
            if (openMileage.isNotEmpty() || openReceipts.isNotEmpty()) {
                TextButton(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                mileageLogs = state.mileageLogs.map { it.copy(reimbursed = true) },
                                expenseLedger = state.expenseLedger.map { it.copy(reimbursed = true) },
                            )
                        )
                        onShowToast("Marked all open mileage & receipts Reimbursed ✓")
                    },
                ) {
                    Text("✓ Mark Paid")
                }
            }
        }
    }
}
