package com.chadgeist.frontieractivities.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.delay

@Composable
fun V2110RataRangeCommandScreen(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val cfg = state.rataRangeCommand
    val spec = remember(cfg.activeDiscipline) { RataDiscipline.specFor(cfg.activeDiscipline) }
    val eval = remember(cfg) { V2110CommandSuite.evaluateRataRatio(cfg) }

    var activeSection by remember { mutableStateOf("RATIO") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(cfg.relayEndEpochMs) {
        while (cfg.relayEndEpochMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }

    fun updateCfg(updated: RataRangeCommandConfig) {
        onUpdateState(state.copy(rataRangeCommand = updated))
    }

    var officerNameDraft by remember(cfg.rangeOfficerLeadName) { mutableStateOf(cfg.rangeOfficerLeadName) }
    var certDraft by remember(cfg.credentialCertIdNote) { mutableStateOf(cfg.credentialCertIdNote) }
    var ceasefireNoteDraft by remember(cfg.ceasefireReasonNote) { mutableStateOf(cfg.ceasefireReasonNote) }

    // Relay Dispatcher Drafts
    var relayUnitDraft by remember { mutableStateOf("") }
    var relayTimeDraft by remember { mutableStateOf("9:30 AM") }
    var relayBenchDraft by remember { mutableStateOf("Benches A–D") }
    var relayShootersDraft by remember { mutableStateOf("6") }

    // Armorer Lot Drafts
    var lotItemDraft by remember { mutableStateOf("") }
    var lotCodeDraft by remember { mutableStateOf("") }
    var lotIssuedDraft by remember { mutableStateOf("") }
    var lotReturnedDraft by remember { mutableStateOf("0") }
    var lotExpendedDraft by remember { mutableStateOf("0") }

    // Postal Shoot Drafts
    var postalUnitDraft by remember { mutableStateOf("") }
    var postalBibDraft by remember { mutableStateOf("") }
    var postalPtsDraft by remember { mutableStateOf("") }
    var postalXDraft by remember { mutableStateOf("0") }

    val relayRemainingSec = if (cfg.relayEndEpochMs > nowMs) {
        ((cfg.relayEndEpochMs - nowMs) / 1000L).toInt()
    } else 0

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Clean Range Header Card with Unobstructed Photo + Range Line Status
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.showCleanEventPhotos) {
                    Image(
                        painter = painterResource(id = R.drawable.photo_compass_topo),
                        contentDescription = "Frontier District Range & Target Operations",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(116.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${spec.label} • Relay #${cfg.activeRelayNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = RataLineStatus.label(cfg.lineStatus),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(label = eval.badge, tone = eval.tone)
                }

                // Live Relay Countdown & Ceasefire Hold Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (cfg.lineStatus == RataLineStatus.CEASEFIRE_HOLD) {
                        Button(
                            onClick = {
                                updateCfg(cfg.copy(lineStatus = RataLineStatus.COLD_SAFE, relayEndEpochMs = 0L))
                                onShowToast("Ceasefire cleared — Line Cold & Safe")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Clear Hold -> Cold Line")
                        }
                    } else {
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            onClick = {
                                updateCfg(
                                    cfg.copy(
                                        lineStatus = RataLineStatus.CEASEFIRE_HOLD,
                                        relayEndEpochMs = 0L,
                                    )
                                )
                                onShowToast("CEASEFIRE HOLD active")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Ceasefire Hold")
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            if (relayRemainingSec > 0) {
                                updateCfg(cfg.copy(relayEndEpochMs = 0L, lineStatus = RataLineStatus.COLD_SAFE))
                                onShowToast("Relay timer stopped — Cold Line")
                            } else {
                                val endMs = System.currentTimeMillis() + cfg.relayDurationMinutes * 60_000L
                                updateCfg(cfg.copy(relayEndEpochMs = endMs, lineStatus = RataLineStatus.HOT_FIRING))
                                onShowToast("Started ${cfg.relayDurationMinutes}m Relay #${cfg.activeRelayNumber}")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        val timerLbl = if (relayRemainingSec > 0) {
                            "Stop %02d:%02d".format(relayRemainingSec / 60, relayRemainingSec % 60)
                        } else {
                            "Start ${cfg.relayDurationMinutes}m Relay"
                        }
                        Text(timerLbl)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val nextCfg = V2110CommandSuite.advanceToNextRelay(cfg.copy(relayEndEpochMs = 0L))
                            updateCfg(nextCfg)
                            onShowToast("Advanced to Relay #${nextCfg.activeRelayNumber}")
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Next Relay")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val pdfFile = V2110CommandSuite.exportRataMarshalReportPdf(context, state)
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdfFile,
                                )
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share RATA Marshal PDF"))
                            }.onFailure {
                                onShowToast("Generated RATA report")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Marshal PDF")
                    }
                }
            }
        }

        // Clean 4-Section Filter Chips (No Accordion Wall!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "RATIO" to "Ratios & Command",
                "RELAYS" to "Relays (${cfg.relays.size})",
                "ARMORER" to "Armorer (${cfg.armorerLots.size})",
                "POSTAL" to "Postal Shoot (${cfg.postalScores.size})",
            ).forEach { (k, lbl) ->
                FilterChip(
                    selected = activeSection == k,
                    onClick = { activeSection = k },
                    label = { Text(lbl) },
                )
            }
        }

        when (activeSection) {
            "RATIO" -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Discipline & Program Track",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RataDiscipline.all.forEach { d ->
                                FilterChip(
                                    selected = cfg.activeDiscipline == d.code,
                                    onClick = { updateCfg(cfg.copy(activeDiscipline = d.code)) },
                                    label = { Text(d.label) },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                ActivityTrack.CUB_SCOUTS to "Cub Scouts",
                                ActivityTrack.SCOUTS_BSA to "Scouts BSA / Venturing",
                                ActivityTrack.DAY_CAMP to "District Day Camp",
                            ).forEach { (tk, lbl) ->
                                FilterChip(
                                    selected = cfg.activeTrackContext == tk,
                                    onClick = { updateCfg(cfg.copy(activeTrackContext = tk)) },
                                    label = { Text(lbl) },
                                )
                            }
                        }

                        Text(
                            text = spec.ageRuleNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = eval.detail,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )

                        // Stepper Counters for Benches, RSOs & Coaches
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RataCounterTile(
                                label = "Benches",
                                value = cfg.activeFiringBenches,
                                onDelta = { d -> updateCfg(cfg.copy(activeFiringBenches = (cfg.activeFiringBenches + d).coerceIn(1, 32))) },
                                modifier = Modifier.weight(1f),
                            )
                            RataCounterTile(
                                label = "RSO / Lead",
                                value = cfg.certifiedRsoOrRangemasters,
                                onDelta = { d -> updateCfg(cfg.copy(certifiedRsoOrRangemasters = (cfg.certifiedRsoOrRangemasters + d).coerceIn(0, 16))) },
                                modifier = Modifier.weight(1f),
                            )
                            RataCounterTile(
                                label = "Coaches",
                                value = cfg.certifiedInstructorsOrCoaches,
                                onDelta = { d -> updateCfg(cfg.copy(certifiedInstructorsOrCoaches = (cfg.certifiedInstructorsOrCoaches + d).coerceIn(0, 32))) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        OutlinedTextField(
                            value = officerNameDraft,
                            onValueChange = { officerNameDraft = it },
                            label = { Text("Range Officer / Rangemaster Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = certDraft,
                            onValueChange = { certDraft = it },
                            label = { Text("Credential / Cert ID & Expiration") },
                            placeholder = { Text(spec.requiredCredential) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = ceasefireNoteDraft,
                            onValueChange = { ceasefireNoteDraft = it },
                            label = { Text("Range Safety / Ceasefire Note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                updateCfg(
                                    cfg.copy(
                                        rangeOfficerLeadName = officerNameDraft.trim(),
                                        credentialCertIdNote = certDraft.trim(),
                                        ceasefireReasonNote = ceasefireNoteDraft.trim(),
                                    )
                                )
                                onShowToast("Saved Range Officer credentials")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Save Credentials")
                        }

                        HorizontalDivider()
                        Text(
                            text = "\"Is the Line Ready?\" Command Checklist",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        V2110CommandSuite.RANGE_BRIEFING_STEPS.forEach { (stepKey, stepLabel) ->
                            val checked = cfg.checkedCommandSteps.contains(stepKey)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNow ->
                                        val nextSteps = if (isNow) {
                                            (cfg.checkedCommandSteps + stepKey).distinct()
                                        } else {
                                            cfg.checkedCommandSteps - stepKey
                                        }
                                        updateCfg(cfg.copy(checkedCommandSteps = nextSteps))
                                    },
                                )
                                Text(
                                    text = stepLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                )
                            }
                        }
                    }
                }
            }

            "RELAYS" -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Firing-Line Relay & Bench Slot Dispatcher (Zero Youth PII)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = relayUnitDraft,
                                onValueChange = { relayUnitDraft = it },
                                label = { Text("Unit / Den #") },
                                placeholder = { Text("Pack 307 Den 2") },
                                singleLine = true,
                                modifier = Modifier.weight(1.1f),
                            )
                            OutlinedTextField(
                                value = relayTimeDraft,
                                onValueChange = { relayTimeDraft = it },
                                label = { Text("Slot Time") },
                                singleLine = true,
                                modifier = Modifier.weight(0.9f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = relayBenchDraft,
                                onValueChange = { relayBenchDraft = it },
                                label = { Text("Benches") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f),
                            )
                            OutlinedTextField(
                                value = relayShootersDraft,
                                onValueChange = { relayShootersDraft = it },
                                label = { Text("Shooters") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f),
                            )
                        }
                        Button(
                            enabled = relayUnitDraft.isNotBlank(),
                            onClick = {
                                val nextNum = (cfg.relays.maxOfOrNull { it.relayNumber } ?: 0) + 1
                                val slot = RataRelaySlot(
                                    id = "rel-${System.currentTimeMillis()}",
                                    relayNumber = nextNum,
                                    timeLabel = relayTimeDraft.trim().ifBlank { "TBD" },
                                    unitLabel = relayUnitDraft.trim(),
                                    benchAssignment = relayBenchDraft.trim().ifBlank { "Benches A–D" },
                                    shooterCount = relayShootersDraft.toIntOrNull()?.coerceIn(1, 32) ?: 6,
                                    status = if (cfg.relays.none { it.status == "ON_LINE" }) "ON_LINE" else "STAGED",
                                )
                                relayUnitDraft = ""
                                updateCfg(cfg.copy(relays = cfg.relays + slot, activeRelayNumber = if (slot.status == "ON_LINE") slot.relayNumber else cfg.activeRelayNumber))
                                onShowToast("Assigned Relay #${slot.relayNumber}")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Assign Relay Ticket")
                        }

                        if (cfg.relays.isEmpty()) {
                            Text(
                                text = "No relays queued yet. Assign registered Packs/Troops to numbered relays above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            cfg.relays.sortedBy { it.relayNumber }.forEach { slot ->
                                val tone = when (slot.status) {
                                    "ON_LINE" -> HorizonVerdictTone.GOOD
                                    "COMPLETE" -> HorizonVerdictTone.NEUTRAL
                                    else -> HorizonVerdictTone.WARN
                                }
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
                                                text = "Relay #${slot.relayNumber} • ${slot.unitLabel}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "${slot.timeLabel} • ${slot.benchAssignment} (${slot.shooterCount} shooters)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(
                                                onClick = {
                                                    val nextSt = when (slot.status) {
                                                        "STAGED" -> "ON_LINE"
                                                        "ON_LINE" -> "COMPLETE"
                                                        else -> "STAGED"
                                                    }
                                                    updateCfg(
                                                        cfg.copy(
                                                            relays = cfg.relays.map {
                                                                if (it.id == slot.id) it.copy(status = nextSt) else it
                                                            }
                                                        )
                                                    )
                                                },
                                            ) {
                                                StatusPill(label = slot.status, tone = tone)
                                            }
                                            IconButton(
                                                onClick = {
                                                    updateCfg(cfg.copy(relays = cfg.relays.filterNot { it.id == slot.id }))
                                                },
                                            ) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Remove relay", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "ARMORER" -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Armorer Ammo, CO2, Clay-Target, Bowstring & PPE Ledger",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = lotItemDraft,
                                onValueChange = { lotItemDraft = it },
                                label = { Text("Ammo / Gear Item") },
                                placeholder = { Text(".22 LR Brick / Arrows / BBs") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f),
                            )
                            OutlinedTextField(
                                value = lotCodeDraft,
                                onValueChange = { lotCodeDraft = it },
                                label = { Text("Lot #") },
                                placeholder = { Text("CCI-27A") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = lotIssuedDraft,
                                onValueChange = { lotIssuedDraft = it },
                                label = { Text("Issued") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = lotReturnedDraft,
                                onValueChange = { lotReturnedDraft = it },
                                label = { Text("Ret Unfired") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = lotExpendedDraft,
                                onValueChange = { lotExpendedDraft = it },
                                label = { Text("Expended") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Button(
                            enabled = lotItemDraft.isNotBlank(),
                            onClick = {
                                val issued = lotIssuedDraft.toIntOrNull()?.coerceAtLeast(0) ?: 0
                                val ret = lotReturnedDraft.toIntOrNull()?.coerceAtLeast(0) ?: 0
                                val exp = lotExpendedDraft.toIntOrNull()?.coerceAtLeast(0) ?: (issued - ret).coerceAtLeast(0)
                                val entry = RataArmorerLotEntry(
                                    id = "lot-${System.currentTimeMillis()}",
                                    itemLabel = lotItemDraft.trim(),
                                    lotCode = lotCodeDraft.trim(),
                                    issuedQty = issued,
                                    returnedUnfiredQty = ret,
                                    expendedQty = exp,
                                    eyeEarSanitized = true,
                                )
                                lotItemDraft = ""
                                lotCodeDraft = ""
                                lotIssuedDraft = ""
                                updateCfg(cfg.copy(armorerLots = cfg.armorerLots + entry))
                                onShowToast("Logged armorer lot")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Add Armorer Lot")
                        }

                        if (cfg.armorerLots.isEmpty()) {
                            Text(
                                text = "No ammo, CO2, arrow, or clay lots logged yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            cfg.armorerLots.forEach { lot ->
                                val reconciled = lot.varianceQty == 0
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
                                                text = "${lot.itemLabel}${if (lot.lotCode.isNotBlank()) " (Lot ${lot.lotCode})" else ""}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "Issued ${lot.issuedQty} • Returned ${lot.returnedUnfiredQty} • Expended ${lot.expendedQty}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        StatusPill(
                                            label = if (reconciled) "Reconciled" else "Var ${lot.varianceQty}",
                                            tone = if (reconciled) HorizonVerdictTone.GOOD else HorizonVerdictTone.WARN,
                                        )
                                        IconButton(
                                            onClick = {
                                                updateCfg(cfg.copy(armorerLots = cfg.armorerLots.filterNot { it.id == lot.id }))
                                            },
                                        ) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Remove lot", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "POSTAL" -> {
                val ranked = remember(cfg.postalScores) { V2110CommandSuite.rankPostalScores(cfg.postalScores) }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Zero-PII Postal Shoot & High-Score Qualifier (Unit # + Bib #)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = postalUnitDraft,
                                onValueChange = { postalUnitDraft = it },
                                label = { Text("Unit #") },
                                placeholder = { Text("Troop 358") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = postalBibDraft,
                                onValueChange = { postalBibDraft = it },
                                label = { Text("Shooter Bib #") },
                                placeholder = { Text("R-104") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = postalPtsDraft,
                                onValueChange = { postalPtsDraft = it },
                                label = { Text("Target Score") },
                                placeholder = { Text("46") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = postalXDraft,
                                onValueChange = { postalXDraft = it },
                                label = { Text("X-Rings") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Button(
                            enabled = postalUnitDraft.isNotBlank() && postalBibDraft.isNotBlank(),
                            onClick = {
                                val entry = RataPostalQualifierScore(
                                    id = "ps-${System.currentTimeMillis()}",
                                    discipline = cfg.activeDiscipline,
                                    unitLabel = postalUnitDraft.trim(),
                                    shooterBib = postalBibDraft.trim(),
                                    points = postalPtsDraft.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                    xRingCount = postalXDraft.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                )
                                postalBibDraft = ""
                                postalPtsDraft = ""
                                postalXDraft = "0"
                                updateCfg(cfg.copy(postalScores = cfg.postalScores + entry))
                                onShowToast("Recorded Bib ${entry.shooterBib} score")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Record Target Qualifier")
                        }

                        if (ranked.isEmpty()) {
                            Text(
                                text = "No postal target qualifiers recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            ranked.forEachIndexed { index, sc ->
                                val dSpec = RataDiscipline.specFor(sc.discipline)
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
                                                text = "#${index + 1} Bib ${sc.shooterBib} (${sc.unitLabel})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = dSpec.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        StatusPill(
                                            label = "${sc.points} pts • ${sc.xRingCount}X",
                                            tone = HorizonVerdictTone.GOOD,
                                        )
                                        IconButton(
                                            onClick = {
                                                updateCfg(cfg.copy(postalScores = cfg.postalScores.filterNot { it.id == sc.id }))
                                            },
                                        ) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Remove score", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RataCounterTile(
    label: String,
    value: Int,
    onDelta: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = { onDelta(-1) },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(16.dp))
                }
                Text(
                    text = "$value",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = { onDelta(1) },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Increase $label", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
