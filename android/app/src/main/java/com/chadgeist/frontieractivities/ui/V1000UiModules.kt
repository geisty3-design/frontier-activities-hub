package com.chadgeist.frontieractivities.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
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
// 1. EVENT-DAY WALK-IN FEE, CASH & CHECK DEPOSIT ENVELOPE TALLY (ext. 1212)
// =========================================================================

@Composable
fun V1000GateDepositAndTransmittalCard(
    state: ActivitiesHubState,
    trackScope: String? = null,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val scopedEvents = remember(state.activities, trackScope) {
        if (trackScope != null) {
            state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
        } else {
            state.activities
        }
    }

    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()

    var chkUnit by remember { mutableStateOf("") }
    var chkNumber by remember { mutableStateOf("") }
    var chkAmount by remember { mutableStateOf("") }
    var chkMemo by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "💵 Gate Cash & Check Deposit Transmittal (ext. 1212)",
            subtitle = "Wave 2 • Reconcile pre-paid Black Pug registrations against event-day walk-in cash/checks and print a Beaver Family Service Center Deposit Transmittal PDF for Linda Preston.",
        )

        if (activeEvent == null) {
            Text(
                text = "No events in your workspace yet — create an event or sync from Google Calendar to tally event-day walk-in deposits.",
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedEvents.forEach { act ->
                    FilterChip(
                        selected = act.id == activeEvent.id,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }

        val envelope = remember(state.gateDeposits, activeEvent) {
            V1000CommandSuite.findOrCreateDepositEnvelope(state, activeEvent)
        }

        fun saveEnvelope(updated: EventGateDepositEnvelope) {
            onUpdateState(V1000CommandSuite.upsertDepositEnvelope(state, updated))
        }

        val varianceTone = when {
            kotlin.math.abs(envelope.cashOverShortVariance) < 0.01 -> HorizonVerdictTone.GOOD
            envelope.cashOverShortVariance > 0.0 -> HorizonVerdictTone.WARN
            else -> HorizonVerdictTone.URGENT
        }
        val varSign = if (envelope.cashOverShortVariance >= 0.0) "+" else "-"

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(
                label = "Envelope: $%.2f".format(envelope.totalEnvelopeDeposit),
                tone = HorizonVerdictTone.GOOD,
            )
            StatusPill(
                label = "Expected Walk-In: $%.2f".format(envelope.expectedWalkInFeeTotal),
                tone = HorizonVerdictTone.NEUTRAL,
            )
            StatusPill(
                label = "Var: %s$%.2f".format(varSign, kotlin.math.abs(envelope.cashOverShortVariance)),
                tone = varianceTone,
            )
            StatusPill(
                label = "Gross: $%.2f".format(envelope.grandTotalGrossRevenue),
                tone = HorizonVerdictTone.GOOD,
            )
        }

        // Pre-Paid Black Pug Baseline Row
        Text(
            text = "1. Pre-Paid Online (Black Pug / Council Registration)",
            style = MaterialTheme.typography.labelLarge,
            color = Copper400,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = envelope.prepaidBlackPugYouth.toString(),
                onValueChange = { v ->
                    saveEnvelope(envelope.copy(prepaidBlackPugYouth = v.toIntOrNull()?.coerceAtLeast(0) ?: 0))
                },
                label = { Text("Pre-Paid Youth") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = envelope.prepaidBlackPugAdults.toString(),
                onValueChange = { v ->
                    saveEnvelope(envelope.copy(prepaidBlackPugAdults = v.toIntOrNull()?.coerceAtLeast(0) ?: 0))
                },
                label = { Text("Pre-Paid Adults") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = if (envelope.prepaidBlackPugAmount == 0.0) "" else "%.2f".format(envelope.prepaidBlackPugAmount),
                onValueChange = { v ->
                    saveEnvelope(envelope.copy(prepaidBlackPugAmount = v.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0))
                },
                label = { Text("Pre-Paid $") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
        }

        // Walk-In Headcount & Fee Row
        Text(
            text = "2. Event-Day Gate Walk-Ins (Zero Youth PII)",
            style = MaterialTheme.typography.labelLarge,
            color = Copper400,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = envelope.walkInYouthCount.toString(),
                onValueChange = { v ->
                    saveEnvelope(envelope.copy(walkInYouthCount = v.toIntOrNull()?.coerceAtLeast(0) ?: 0))
                },
                label = { Text("Walk-In Youth") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = "%.2f".format(envelope.walkInYouthFee),
                onValueChange = { v ->
                    saveEnvelope(envelope.copy(walkInYouthFee = v.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0))
                },
                label = { Text("Youth Fee $") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = envelope.walkInAdultCount.toString(),
                onValueChange = { v ->
                    saveEnvelope(envelope.copy(walkInAdultCount = v.toIntOrNull()?.coerceAtLeast(0) ?: 0))
                },
                label = { Text("Walk-In Adults") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = "%.2f".format(envelope.walkInAdultFee),
                onValueChange = { v ->
                    saveEnvelope(envelope.copy(walkInAdultFee = v.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0))
                },
                label = { Text("Adult Fee $") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        // Physical Bill & Coin Denomination Counter
        Text(
            text = "3. Physical Cash Bill & Coin Tally ($%.2f Cash)".format(envelope.totalCashCollected),
            style = MaterialTheme.typography.labelLarge,
            color = EmeraldAccent,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = envelope.cashBills20.toString(),
                onValueChange = { saveEnvelope(envelope.copy(cashBills20 = it.toIntOrNull()?.coerceAtLeast(0) ?: 0)) },
                label = { Text("$20s") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = envelope.cashBills10.toString(),
                onValueChange = { saveEnvelope(envelope.copy(cashBills10 = it.toIntOrNull()?.coerceAtLeast(0) ?: 0)) },
                label = { Text("$10s") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = envelope.cashBills5.toString(),
                onValueChange = { saveEnvelope(envelope.copy(cashBills5 = it.toIntOrNull()?.coerceAtLeast(0) ?: 0)) },
                label = { Text("$5s") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = envelope.cashBills1.toString(),
                onValueChange = { saveEnvelope(envelope.copy(cashBills1 = it.toIntOrNull()?.coerceAtLeast(0) ?: 0)) },
                label = { Text("$1s") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = if (envelope.cashCoinsTotal == 0.0) "" else "%.2f".format(envelope.cashCoinsTotal),
                onValueChange = { saveEnvelope(envelope.copy(cashCoinsTotal = it.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0)) },
                label = { Text("Coins $") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1.15f),
            )
        }

        // Itemized Checks Section
        Text(
            text = "4. Unit / Walk-In Checks (${envelope.checks.size} • $%.2f)".format(envelope.totalChecksCollected),
            style = MaterialTheme.typography.labelLarge,
            color = EmeraldAccent,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = chkUnit,
                onValueChange = { chkUnit = it },
                label = { Text("Pack/Troop #") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = chkNumber,
                onValueChange = { chkNumber = it },
                label = { Text("Check #") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
            OutlinedTextField(
                value = chkAmount,
                onValueChange = { chkAmount = it },
                label = { Text("Amount $") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(0.95f),
            )
            FilledTonalButton(
                enabled = (chkAmount.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    val amt = chkAmount.toDoubleOrNull() ?: return@FilledTonalButton
                    val item = GateDepositCheckItem(
                        id = "chk-${System.currentTimeMillis()}",
                        unitLabel = chkUnit.trim().ifBlank { "Walk-In Unit" },
                        checkNumber = chkNumber.trim(),
                        amount = amt,
                        memo = chkMemo.trim(),
                    )
                    saveEnvelope(envelope.copy(checks = envelope.checks + item))
                    chkUnit = ""
                    chkNumber = ""
                    chkAmount = ""
                    chkMemo = ""
                    onShowToast("Added check ($%.2f) to deposit envelope".format(amt))
                },
            ) {
                Text("+ Check")
            }
        }

        envelope.checks.forEach { chk ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${chk.unitLabel} • Check #${chk.checkNumber.ifBlank { "—" }} • $%.2f".format(chk.amount),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            saveEnvelope(envelope.copy(checks = envelope.checks.filterNot { it.id == chk.id }))
                        },
                    ) {
                        Text("Remove", color = CoralUrgent)
                    }
                }
            }
        }

        // Two-Deep Cash Verification & Seal Code
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = envelope.verifierTwoDeepName,
                onValueChange = { saveEnvelope(envelope.copy(verifierTwoDeepName = it)) },
                label = { Text("2nd Adult Cash Verifier (Two-Deep)") },
                singleLine = true,
                modifier = Modifier.weight(1.3f),
            )
            OutlinedTextField(
                value = envelope.envelopeSealCode,
                onValueChange = { saveEnvelope(envelope.copy(envelopeSealCode = it)) },
                label = { Text("Envelope / Bag #") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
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
                    val actSnap = activeEvent
                    val envSnap = envelope
                    val profSnap = state.profile
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching {
                                val pdf = V1000CommandSuite.generateBeaverDepositTransmittalPdf(
                                    context = context,
                                    activity = actSnap,
                                    envelope = envSnap,
                                    profile = profSnap,
                                )
                                FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdf,
                                )
                            }
                        }
                        res.onSuccess { uri ->
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(
                                    Intent.EXTRA_SUBJECT,
                                    "Beaver Service Center Deposit Transmittal — ${actSnap.title} ($%.2f)".format(envSnap.totalEnvelopeDeposit),
                                )
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    V1000CommandSuite.buildDepositTransmittalTextBrief(actSnap, envSnap, profSnap),
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(send, "Print or Email Transmittal PDF to Linda (ext. 1212)").apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }.onFailure {
                            onShowToast("Could not generate Deposit Transmittal PDF")
                        }
                    }
                },
            ) {
                Text("🖨️ Print / Email Beaver Deposit Transmittal PDF")
            }

            FilledTonalButton(
                onClick = {
                    val nextActs = state.activities.map { a ->
                        if (a.id == activeEvent.id) {
                            a.copy(
                                checkedInYouth = envelope.totalCombinedYouth,
                                checkedInAdults = envelope.totalCombinedAdults,
                                budgetIncome = envelope.grandTotalGrossRevenue,
                            )
                        } else a
                    }
                    onUpdateState(
                        V1000CommandSuite.upsertDepositEnvelope(
                            state.copy(activities = nextActs),
                            envelope.copy(closedOutAtIso = LocalDate.now().toString()),
                        )
                    )
                    onShowToast("Posted $%.2f gross & ${envelope.totalCombinedYouth}Y/${envelope.totalCombinedAdults}A to ${activeEvent.title} ✓".format(envelope.grandTotalGrossRevenue))
                },
            ) {
                Text("✓ Sync Totals to Event Budget")
            }
        }
    }
}

// =========================================================================
// 2. BLACK PUG CSV DELTA DIFF & CLOSING-FLAGS LANDSCAPE CERTIFICATES PDF
// =========================================================================

@Composable
fun V1000CsvDeltaAndUnitCertificatesCard(
    state: ActivitiesHubState,
    trackScope: String,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val scopedEvents = remember(state.activities, trackScope) {
        state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()

    var rawCsvBuffer by remember { mutableStateOf("") }
    var pastedCsv by remember { mutableStateOf("") }
    var deltaReport by remember { mutableStateOf<CsvDeltaDiffReport?>(null) }

    var certStyle by remember { mutableStateOf(CertificateTierStyle.PARTICIPATION) }
    var customCitation by remember { mutableStateOf("") }
    var quickUnitLabel by remember { mutableStateOf("") }
    var quickYouth by remember { mutableStateOf("8") }
    var quickAdults by remember { mutableStateOf("2") }

    LaunchedEffect(rawCsvBuffer, activeEvent?.id) {
        val actId = activeEvent?.id.orEmpty()
        if (rawCsvBuffer.isNotBlank() && actId.isNotBlank()) {
            deltaReport = withContext(Dispatchers.IO) {
                V1000CommandSuite.computeCsvDeltaDiff(state, actId, rawCsvBuffer)
            }
        } else {
            deltaReport = null
        }
    }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!loaded.isNullOrBlank()) {
                    pastedCsv = ""
                    rawCsvBuffer = loaded
                } else {
                    onShowToast("Could not read CSV file")
                }
            }
        }
    }

    BentoCard {
        SectionHeaderRow(
            title = "🎖️ Gate CSV Delta Diff & Closing-Flags Unit Certificates",
            subtitle = "Wave 2 • Diff Friday-night Black Pug CSV updates without Youth PII and batch-print landscape participation / Honor Streamer certificates for every checked-in Pack or Troop.",
        )

        if (activeEvent == null) {
            Text(
                text = "Create or sync an event first to run Friday-night Black Pug CSV diffs and print Closing-Flags unit certificates.",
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedEvents.forEach { act ->
                    FilterChip(
                        selected = act.id == activeEvent.id,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }

        val recipients = remember(
            state.derbyAndCheckIn.unitCheckIns,
            state.frontierUnits,
            state.firstAidMeet,
            state.klondikeDerby,
            state.customCompetitions,
            activeEvent,
        ) {
            V1000CommandSuite.resolveCheckedInUnitsForCertificates(state, activeEvent)
        }

        val prevCsvSnap = state.csvImportSnapshots.lastOrNull { it.activityId == activeEvent.id }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(
                label = "${recipients.size} Certificate Unit(s)",
                tone = if (recipients.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
            )
            StatusPill(
                label = "${activeEvent.checkedInYouth}Y / ${activeEvent.checkedInAdults}A On-Site",
                tone = HorizonVerdictTone.GOOD,
            )
            if (prevCsvSnap != null) {
                StatusPill(
                    label = "Last CSV: ${prevCsvSnap.importedAtIso}",
                    tone = HorizonVerdictTone.NEUTRAL,
                )
            }
        }

        // Part A: Black Pug CSV Delta Diff Importer
        Text(
            text = "A. Friday-Night Black Pug / Council CSV Delta Diff",
            style = MaterialTheme.typography.labelLarge,
            color = Copper400,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                },
            ) {
                Text("📂 Load Fresh .CSV")
            }
            if (rawCsvBuffer.isNotBlank()) {
                TextButton(
                    onClick = {
                        pastedCsv = ""
                        rawCsvBuffer = ""
                    },
                ) {
                    Text("Clear")
                }
            }
        }
        OutlinedTextField(
            value = pastedCsv,
            onValueChange = {
                pastedCsv = it
                rawCsvBuffer = it
            },
            label = { Text("Or paste Black Pug CSV rows (Youth PII discarded in RAM)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        deltaReport?.let { rep ->
            val snap = rep.snapshotToSave
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val ySign = if (rep.youthDelta >= 0) "+${rep.youthDelta}" else "${rep.youthDelta}"
                    val aSign = if (rep.adultDelta >= 0) "+${rep.adultDelta}" else "${rep.adultDelta}"
                    Text(
                        text = "Delta vs. ${rep.comparedAgainstLabel}: ${snap.units.size} Unit(s) • ${snap.youthCount}Y ($ySign) • ${snap.adultCount}A ($aSign)",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldAccent,
                    )
                    if (rep.newlyAddedUnits.isNotEmpty()) {
                        Text(
                            text = "🆕 New Units: ${rep.newlyAddedUnits.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldAccent,
                        )
                    }
                    if (rep.headcountChanges.isNotEmpty()) {
                        Text(
                            text = "📈 Headcount Jumps: " + rep.headcountChanges.joinToString(", ") { ch ->
                                "${ch.unitLabel} (${ch.previousCount}→${ch.newCount})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Copper400,
                        )
                    }
                    if (rep.newOrIncreasedDietaryFlags.isNotEmpty()) {
                        Text(
                            text = "🥗 New Dietary Flags: " + rep.newOrIncreasedDietaryFlags.entries.joinToString(", ") { "+${it.value} ${it.key}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Copper400,
                        )
                    }
                    Button(
                        onClick = {
                            onUpdateState(V1000CommandSuite.applyCsvDeltaToState(state, rep))
                            pastedCsv = ""
                            rawCsvBuffer = ""
                            onShowToast("Merged CSV Delta (${snap.units.size} units, ${snap.youthCount}Y/${snap.adultCount}A) ✓")
                        },
                    ) {
                        Text("✓ Apply CSV Delta Merge")
                    }
                }
            }
        }

        HorizontalDivider()

        // Part B: Instant Gate Check-In & Landscape Closing-Flags Batch Certificates PDF
        Text(
            text = "B. Closing-Flags Landscape Unit Certificates & Honor Streamers",
            style = MaterialTheme.typography.labelLarge,
            color = EmeraldAccent,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = quickUnitLabel,
                onValueChange = { quickUnitLabel = it },
                label = { Text(if (trackScope == ActivityTrack.SCOUTS_BSA) "Troop # (e.g. Troop 521)" else "Pack # (e.g. Pack 521)") },
                singleLine = true,
                modifier = Modifier.weight(1.3f),
            )
            OutlinedTextField(
                value = quickYouth,
                onValueChange = { quickYouth = it },
                label = { Text("Youth") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.65f),
            )
            OutlinedTextField(
                value = quickAdults,
                onValueChange = { quickAdults = it },
                label = { Text("Adults") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.65f),
            )
            FilledTonalButton(
                enabled = quickUnitLabel.isNotBlank(),
                onClick = {
                    val yCnt = quickYouth.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val aCnt = quickAdults.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val checkIn = UnitEventCheckIn(
                        id = "uci-${System.currentTimeMillis()}",
                        activityId = activeEvent.id,
                        unitLabel = quickUnitLabel.trim(),
                        youthCount = yCnt,
                        adultCount = aCnt,
                        paidVerified = true,
                        twoDeepVerified = aCnt >= 2,
                    )
                    val nextCheckIns = state.derbyAndCheckIn.unitCheckIns + checkIn
                    val nextActs = state.activities.map { a ->
                        if (a.id == activeEvent.id) {
                            a.copy(
                                checkedInUnits = a.checkedInUnits + 1,
                                checkedInYouth = a.checkedInYouth + yCnt,
                                checkedInAdults = a.checkedInAdults + aCnt,
                            )
                        } else a
                    }
                    onUpdateState(
                        state.copy(
                            activities = nextActs,
                            derbyAndCheckIn = state.derbyAndCheckIn.copy(unitCheckIns = nextCheckIns),
                        )
                    )
                    quickUnitLabel = ""
                    onShowToast("Checked in ${checkIn.unitLabel} ($yCnt Y / $aCnt A) ✓")
                },
            ) {
                Text("+ Gate")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                CertificateTierStyle.PARTICIPATION,
                CertificateTierStyle.HONOR_UNIT,
                CertificateTierStyle.CHAMPION_STREAMER,
            ).forEach { style ->
                FilterChip(
                    selected = certStyle == style,
                    onClick = { certStyle = style },
                    label = { Text(CertificateTierStyle.label(style)) },
                )
            }
        }

        OutlinedTextField(
            value = customCitation,
            onValueChange = { customCitation = it },
            label = { Text("Optional Streamer Citation (e.g. 100% Patrol Spirit & Leave-No-Trace Honors)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (recipients.isNotEmpty()) {
            Text(
                text = "Included Units (${recipients.size} landscape pages): " +
                    recipients.joinToString(", ") {
                        if (it.subGroupLabel.isNotBlank()) "${it.unitLabel} (${it.subGroupLabel})" else it.unitLabel
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            enabled = recipients.isNotEmpty(),
            onClick = {
                val stateSnap = state
                val actSnap = activeEvent
                val recSnap = recipients
                val styleSnap = certStyle
                val citSnap = customCitation.trim()
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            val pdf = V1000CommandSuite.generateClosingFlagsCertificatesBatchPdf(
                                context = context,
                                state = stateSnap,
                                activity = actSnap,
                                recipients = recSnap,
                                certificateStyle = styleSnap,
                                customCitation = citSnap,
                            )
                            FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                pdf,
                            )
                        }
                    }
                    res.onSuccess { uri ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "Frontier District Closing-Flags Unit Certificates — ${actSnap.title}",
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(send, "Print or Share ${recSnap.size} Landscape Unit Certificates").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }.onFailure {
                        onShowToast("Could not generate Unit Certificates PDF")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (recipients.isEmpty()) "Check In at Least 1 Unit to Print Batch Certificates"
                else "📜 Print / Share ${recipients.size} Landscape Unit Certificate(s) PDF"
            )
        }
    }
}

// =========================================================================
// 3. MULTI-DAY CAMPOREE COMMISSARY & CRACKER-BARREL SHOPPING LIST SCALER
// =========================================================================

@Composable
fun V1000CommissaryShoppingScalerCard(
    state: ActivitiesHubState,
    trackScope: String,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scopedEvents = remember(state.activities, trackScope) {
        state.activities.filter { it.track == trackScope }.ifEmpty { state.activities }
    }
    var selectedActId by remember(scopedEvents) {
        mutableStateOf(scopedEvents.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = scopedEvents.firstOrNull { it.id == selectedActId } ?: scopedEvents.firstOrNull()

    var mealProfile by remember(trackScope) {
        mutableStateOf(
            if (trackScope == ActivityTrack.CUB_SCOUTS) CommissaryMealProfile.CUB_DAY_HYDRATION
            else CommissaryMealProfile.CRACKER_BARREL
        )
    }
    var nightsCount by remember { mutableIntStateOf(2) }
    var youthBasis by remember(activeEvent?.id, activeEvent?.checkedInYouth, activeEvent?.expectedYouthForBudget) {
        mutableIntStateOf(
            when {
                (activeEvent?.checkedInYouth ?: 0) > 0 -> activeEvent!!.checkedInYouth
                (activeEvent?.expectedYouthForBudget ?: 0) > 0 -> activeEvent!!.expectedYouthForBudget
                else -> 40
            }
        )
    }
    var adultBasis by remember(activeEvent?.id, activeEvent?.checkedInAdults) {
        mutableIntStateOf(
            when {
                (activeEvent?.checkedInAdults ?: 0) > 0 -> activeEvent!!.checkedInAdults
                else -> 12
            }
        )
    }
    var extraDietaryText by remember(activeEvent?.id, activeEvent?.budgetNotes) {
        mutableStateOf(activeEvent?.budgetNotes.orEmpty())
    }

    val plan = remember(youthBasis, adultBasis, mealProfile, nightsCount, extraDietaryText) {
        V1000CommandSuite.computeCommissaryShoppingPlan(
            youthCount = youthBasis,
            adultCount = adultBasis,
            mealProfile = mealProfile,
            nightsCount = nightsCount,
            dietarySourceText = extraDietaryText,
        )
    }

    BentoCard {
        SectionHeaderRow(
            title = "🛒 Camporee Commissary & Cracker-Barrel Scaler",
            subtitle = "Wave 2 • Auto-computes bulk cracker-barrel/commissary quantities, potable water, ice bags, 48-qt coolers & allergy-safe substitutes from your checked-in headcounts.",
        )

        if (scopedEvents.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scopedEvents.forEach { act ->
                    FilterChip(
                        selected = act.id == activeEvent?.id,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CommissaryMealProfile.ordered.forEach { prof ->
                FilterChip(
                    selected = mealProfile == prof,
                    onClick = { mealProfile = prof },
                    label = { Text(CommissaryMealProfile.label(prof)) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = youthBasis.toString(),
                onValueChange = { youthBasis = it.toIntOrNull()?.coerceIn(0, 2000) ?: 0 },
                label = { Text("Youth Headcount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = adultBasis.toString(),
                onValueChange = { adultBasis = it.toIntOrNull()?.coerceIn(0, 1000) ?: 0 },
                label = { Text("Adults / Staff") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (mealProfile == CommissaryMealProfile.WEEKEND_CAMPOREE_STAFF) {
                OutlinedTextField(
                    value = nightsCount.toString(),
                    onValueChange = { nightsCount = it.toIntOrNull()?.coerceIn(1, 5) ?: 2 },
                    label = { Text("Nights") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                )
            }
        }

        OutlinedTextField(
            value = extraDietaryText,
            onValueChange = { extraDietaryText = it },
            label = { Text("Anonymous Allergy / Dietary Counts (e.g. 3 Gluten, 2 Peanut, 2 Dairy, 4 Vegetarian)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(label = "${plan.totalParticipants} Total", tone = HorizonVerdictTone.GOOD)
            StatusPill(label = "${plan.coolers48QtNeeded}x 48-qt Coolers", tone = HorizonVerdictTone.NEUTRAL)
            StatusPill(label = "${plan.ice20LbBagsNeeded}x 20-lb Ice", tone = HorizonVerdictTone.NEUTRAL)
            StatusPill(label = "${plan.potableWaterGallons} gal Water", tone = HorizonVerdictTone.GOOD)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            plan.items.forEach { line ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = line.item,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = line.quantityLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldAccent,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        if (line.allergyNote.isNotBlank()) {
                            Text(
                                text = "⚠️ ${line.allergyNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Copper400,
                            )
                        }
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
                    val txt = V1000CommandSuite.formatCommissaryShoppingListText(
                        activityTitle = activeEvent?.title.orEmpty(),
                        plan = plan,
                    )
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Frontier Commissary Shopping List — ${activeEvent?.title ?: "Event"}")
                        putExtra(Intent.EXTRA_TEXT, txt)
                    }
                    context.startActivity(
                        Intent.createChooser(send, "Share Commissary Shopping List").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                },
            ) {
                Text("📤 Share Shopping List")
            }

            FilledTonalButton(
                onClick = {
                    val txt = V1000CommandSuite.formatCommissaryShoppingListText(
                        activityTitle = activeEvent?.title.orEmpty(),
                        plan = plan,
                    )
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Frontier Commissary List", txt))
                    onShowToast("Copied Commissary Shopping List ✓")
                },
            ) {
                Text("📋 Copy")
            }

            OutlinedButton(
                onClick = {
                    val ts = System.currentTimeMillis()
                    val addedProc = ProcurementItem(
                        id = "proc-comm-$ts",
                        title = "${activeEvent?.title ?: "Frontier"} ${CommissaryMealProfile.label(mealProfile)} (${plan.totalParticipants} ppl)",
                        activityCategory = activeEvent?.categoryKey ?: "COMMISSARY",
                        specNotes = plan.items.joinToString(" • ") { "${it.item}: ${it.quantityLabel}" }.take(280),
                        neededQuantity = 1,
                    )
                    onUpdateState(state.copy(procurementItems = state.procurementItems + addedProc))
                    onShowToast("Added Commissary bundle to Scout Shop & Procurement Vault ✓")
                },
            ) {
                Text("+ Add to Procurement")
            }
        }
    }
}

// =========================================================================
// 4. SUPPORT TEAM CHANNEL & STATION COMMS BLAST (1-TAP GROUP SMS / BCC GMAIL)
// =========================================================================

@Composable
fun V1000SupportTeamChannelBlastCard(
    state: ActivitiesHubState,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedScope by remember { mutableStateOf(CommsBlastScope.ALL_CONFIRMED) }
    var confirmedOnly by remember { mutableStateOf(true) }
    var selectedActId by remember(state.activities) {
        mutableStateOf(state.activities.firstOrNull()?.id.orEmpty())
    }
    val activeEvent = state.activities.firstOrNull { it.id == selectedActId }
    var customMessage by remember { mutableStateOf("") }

    val matchingTeam = remember(state.teamMembers, selectedScope, selectedActId, confirmedOnly) {
        V1000CommandSuite.filterSupportTeamForBlast(
            state = state,
            scopeKey = selectedScope,
            selectedActivityId = selectedActId,
            confirmedOnly = confirmedOnly,
        )
    }
    val smsCapableCount = matchingTeam.count { it.phone.replace(Regex("[^0-9+]"), "").length >= 7 }
    val emailCapableCount = matchingTeam.count { it.email.contains("@") }

    BentoCard {
        SectionHeaderRow(
            title = "📡 Support Team Channel & Station Comms Blast",
            subtitle = "Wave 2 • 1-tap Group SMS or BCC Gmail dispatch scoped to your real Support Team channels (Ch 3 Medical, Station Judges, Track Crew, or All Confirmed).",
        )

        if (state.teamMembers.isEmpty()) {
            Text(
                text = "Your Support Team roster is currently empty — add volunteers below or approve Volunteer Shift QR claims to enable 1-tap channel blasts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@BentoCard
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CommsBlastScope.ordered.forEach { sc ->
                FilterChip(
                    selected = selectedScope == sc,
                    onClick = { selectedScope = sc },
                    label = { Text(CommsBlastScope.label(sc)) },
                )
            }
        }

        if (state.activities.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.activities.forEach { act ->
                    FilterChip(
                        selected = act.id == selectedActId,
                        onClick = { selectedActId = act.id },
                        label = { Text(act.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(label = "${matchingTeam.size} Matched", tone = HorizonVerdictTone.GOOD)
                StatusPill(label = "$smsCapableCount SMS", tone = HorizonVerdictTone.NEUTRAL)
                StatusPill(label = "$emailCapableCount BCC Email", tone = HorizonVerdictTone.NEUTRAL)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Confirmed Only", style = MaterialTheme.typography.labelSmall)
                Switch(
                    checked = confirmedOnly,
                    onCheckedChange = { confirmedOnly = it },
                )
            }
        }

        // Quick Tactical Templates
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AssistChip(
                onClick = {
                    customMessage = "Opening Flags in 15 minutes at HQ — please confirm your station is staffed and radio check on your assigned channel."
                },
                label = { Text("15m Opening Check") },
            )
            AssistChip(
                onClick = {
                    customMessage = "⚡ 30-Minute GTSS Weather Hold active! Escort all Packs/Troops to designated indoor/covered shelter and confirm headcount on Ch 1 HQ."
                },
                label = { Text("⚡ Weather Hold") },
            )
            AssistChip(
                onClick = {
                    customMessage = "Final rotation wrapping up — please flash or bring completed station scorecards to HQ for Closing-Flags awards & streamers!"
                },
                label = { Text("Scorecard Turn-In") },
            )
        }

        OutlinedTextField(
            value = customMessage,
            onValueChange = { customMessage = it },
            label = { Text("Tactical Dispatch Message (leave blank for standard station check-in)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        if (matchingTeam.isNotEmpty()) {
            Text(
                text = "Recipients: " + matchingTeam.joinToString(", ") { "${it.name} (${it.radioChannel})" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val (subject, body) = V1000CommandSuite.buildSupportTeamBlastDraft(
            scopeKey = selectedScope,
            activity = activeEvent,
            chairName = state.profile.name.ifBlank { "Chad Geist" },
            customAlertText = customMessage,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                enabled = smsCapableCount > 0,
                onClick = {
                    val ok = V1000CommandSuite.launchGroupSmsBlast(context, matchingTeam, body)
                    if (!ok) onShowToast("Add phone numbers on matching Support Team members first")
                },
            ) {
                Text("💬 Group SMS ($smsCapableCount)")
            }

            FilledTonalButton(
                enabled = emailCapableCount > 0,
                onClick = {
                    val ok = V1000CommandSuite.launchBccEmailBlast(context, matchingTeam, subject, body)
                    if (!ok) onShowToast("Add email addresses on matching Support Team members first")
                },
            ) {
                Text("✉️ BCC Gmail ($emailCapableCount)")
            }
        }
    }
}

// =========================================================================
// 5. PER-ORGANIZATION GOOGLE CALENDAR ROUTING CARD (DISPATCHERS.IO)
// =========================================================================

@Composable
fun V1000PerOrgCalendarRoutingCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasWritePerm by remember {
        mutableStateOf(GoogleCalendarSyncHelper.hasWriteCalendarPermission(context))
    }
    var calendars by remember { mutableStateOf<List<DeviceGoogleCalendar>>(emptyList()) }
    var busySyncing by remember { mutableStateOf(false) }
    var pickingForTrack by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasWritePerm = grants[Manifest.permission.READ_CALENDAR] == true &&
            grants[Manifest.permission.WRITE_CALENDAR] == true
    }

    LaunchedEffect(hasWritePerm) {
        if (hasWritePerm) {
            calendars = withContext(Dispatchers.IO) {
                GoogleCalendarSyncHelper.listWritableDeviceCalendars(context)
            }
        }
    }

    val r = state.orgCalendarRouting

    BentoCard {
        SectionHeaderRow(
            title = "🗓️ Per-Organization Google Calendar Routing",
            subtitle = "Wave 2 • Route Cub Scouts, Scouts BSA, District Day Camp, and Frontier District events to separate Google Calendars (e.g. personal vs. shared Frontier District calendar).",
        )

        if (!hasWritePerm) {
            Text(
                text = "Grant Pixel Calendar read/write access once to discover your Google Calendars and assign dedicated per-organization routing.",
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
                Text("Allow Calendar Routing Access")
            }
            return@BentoCard
        }

        val orgTracks = listOf(
            Triple(ActivityTrack.CUB_SCOUTS, "🏕️ Cub Scouts (Packs)", r.cubScoutsCalLabel.ifBlank { "Default Primary Calendar" }),
            Triple(ActivityTrack.SCOUTS_BSA, "⚜️ Scouts BSA (Troops)", r.scoutsBsaCalLabel.ifBlank { "Default Primary Calendar" }),
            Triple(ActivityTrack.DAY_CAMP, "☀️ District Day Camp", r.dayCampCalLabel.ifBlank { "Default Primary Calendar" }),
            Triple("FRONTIER_DISTRICT", "🧭 Frontier District / RT", r.frontierDistrictCalLabel.ifBlank { "Default Primary Calendar" }),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            orgTracks.forEach { (trackKey, orgTitle, mappedLabel) ->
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
                                text = orgTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "→ $mappedLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(onClick = { pickingForTrack = trackKey }) {
                            Text("Map Calendar")
                        }
                    }
                }
            }
        }

        Button(
            enabled = !busySyncing && state.activities.any { it.targetDate.isNotBlank() },
            onClick = {
                busySyncing = true
                val stateSnap = state
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        GoogleCalendarSyncHelper.pushAllOrgEventsToMappedCalendars(context, stateSnap)
                    }
                    busySyncing = false
                    res.onSuccess { (nextState, msg) ->
                        onUpdateState(nextState)
                        onShowToast(msg)
                    }.onFailure { err ->
                        onShowToast(err.message ?: "Calendar routing push failed")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (busySyncing) "Routing Events..." else "🔄 Push All Scheduled Events to Mapped Calendars")
        }
    }

    val activePickTrack = pickingForTrack
    if (activePickTrack != null) {
        AlertDialog(
            onDismissRequest = { pickingForTrack = null },
            title = { Text("Select Google Calendar Route") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (calendars.isEmpty()) {
                        Text(
                            text = "No writable Google Calendars detected on this Pixel.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        calendars.forEach { cal ->
                            val lbl = "${cal.displayName} (${cal.accountName})"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val nextRouting = when (activePickTrack) {
                                            ActivityTrack.CUB_SCOUTS -> r.copy(
                                                cubScoutsDeviceCalId = cal.id,
                                                cubScoutsCalLabel = lbl,
                                            )
                                            ActivityTrack.SCOUTS_BSA -> r.copy(
                                                scoutsBsaDeviceCalId = cal.id,
                                                scoutsBsaCalLabel = lbl,
                                            )
                                            ActivityTrack.DAY_CAMP -> r.copy(
                                                dayCampDeviceCalId = cal.id,
                                                dayCampCalLabel = lbl,
                                            )
                                            else -> r.copy(
                                                frontierDistrictDeviceCalId = cal.id,
                                                frontierDistrictCalLabel = lbl,
                                            )
                                        }
                                        onUpdateState(state.copy(orgCalendarRouting = nextRouting))
                                        pickingForTrack = null
                                        onShowToast("Mapped ${ActivityTrack.label(activePickTrack)} → ${cal.displayName} ✓")
                                    },
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingForTrack = null }) { Text("Close") }
            },
        )
    }
}
