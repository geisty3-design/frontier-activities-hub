package com.chadgeist.frontieractivities.ui

import android.content.Context
import android.content.Intent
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
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.ui.components.BentoCard
import com.chadgeist.frontieractivities.ui.components.SectionHeaderRow
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.*
import java.io.File
import java.time.LocalDate
import java.util.Locale

private fun shareV1820Pdf(
    context: Context,
    file: File,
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
            type = "application/pdf"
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

// =========================================================================
// 1. DOUBLE-ELIMINATION BRACKET & LANE-HEAT ENGINE (REGATTA & SPACE DERBY)
// =========================================================================

@Composable
fun V1820DoubleEliminationBracketCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val spring = state.cubSpringDerby
    val podium = remember(spring) { V1820CommandSuite.computeSpringBracketPodium(spring) }

    var craftNum by remember { mutableStateOf("") }
    var unitLab by remember { mutableStateOf("") }
    var rankLab by remember { mutableStateOf("Wolf") }

    BentoCard {
        SectionHeaderRow(
            title = "Double-Elimination Regatta & Space Derby Bracket",
            subtitle = "Auto-seeds Win & Consolation brackets by Craft # + Pack # (Zero Youth PII) with 1-tap Lane 1 / Lane 2 heat advancement",
            trailing = {
                StatusPill(
                    label = if (podium.isTournamentComplete) "Complete ✓" else "${podium.activeMatches.size} Active",
                    tone = if (podium.isTournamentComplete || podium.activeMatches.isNotEmpty()) {
                        HorizonVerdictTone.GOOD
                    } else {
                        HorizonVerdictTone.NEUTRAL
                    },
                )
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                SpringEventMode.RAINGUTTER_REGATTA to "⛵ Raingutter Regatta",
                SpringEventMode.SPACE_ROCKET_DERBY to "🚀 Space Derby",
            ).forEach { (modeCode, label) ->
                FilterChip(
                    selected = spring.eventMode == modeCode,
                    onClick = {
                        onUpdateState(state.copy(cubSpringDerby = spring.copy(eventMode = modeCode)))
                    },
                    label = { Text(label) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = craftNum,
                onValueChange = { craftNum = it.take(12) },
                label = { Text(SpringEventMode.craftPrefix(spring.eventMode)) },
                placeholder = { Text("B-101") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
            OutlinedTextField(
                value = unitLab,
                onValueChange = { unitLab = it.take(20) },
                label = { Text("Pack #") },
                placeholder = { Text("Pack 412") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = rankLab,
                onValueChange = { rankLab = it.take(12) },
                label = { Text("Rank") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    val cleanCraft = craftNum.trim()
                    val cleanUnit = V1800CommandSuite.scrubZeroYouthPiiText(unitLab.trim())
                    if (cleanCraft.isBlank() || cleanUnit.isBlank()) {
                        onShowToast("Enter Craft # and Pack # (Zero Youth PII).")
                        return@FilledTonalButton
                    }
                    if (spring.entries.any { it.craftNumber.equals(cleanCraft, ignoreCase = true) }) {
                        onShowToast("Craft $cleanCraft is already entered.")
                        return@FilledTonalButton
                    }
                    val added = SpringCraftEntry(
                        id = "spr-${System.currentTimeMillis()}",
                        craftNumber = cleanCraft,
                        unitLabel = cleanUnit,
                        rankLabel = rankLab.trim().ifBlank { "Open" },
                    )
                    onUpdateState(state.copy(cubSpringDerby = spring.copy(entries = spring.entries + added)))
                    craftNum = ""
                    onShowToast("Added $cleanCraft ($cleanUnit) to bracket ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Add Craft")
            }
            Button(
                onClick = {
                    if (spring.entries.size < 2) {
                        onShowToast("Add at least 2 craft entries to seed Round 1.")
                        return@Button
                    }
                    val seeded = V700CommandSuite.generateNextDoubleEliminationRound(spring)
                    onUpdateState(state.copy(cubSpringDerby = seeded))
                    onShowToast("Seeded Double-Elimination Round ✓")
                },
                modifier = Modifier.weight(1.15f),
            ) {
                Text("⚡ Seed / Next Round")
            }
            OutlinedButton(
                onClick = {
                    V1820CommandSuite.generateSpringDoubleEliminationBracketPdf(context, state)
                        .onSuccess { pdf ->
                            shareV1820Pdf(
                                context = context,
                                file = pdf,
                                subject = "Frontier Double-Elimination Bracket Sheet",
                                bodyText = "Double-elimination Win & Consolation bracket sheet (Zero Youth PII).",
                                chooserTitle = "Print Bracket Sheet PDF",
                                onError = onShowToast,
                            )
                        }
                        .onFailure { onShowToast("PDF error: ${it.message}") }
                },
            ) {
                Text("🖨️ PDF")
            }
        }

        if (podium.championEntry != null && spring.matches.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (podium.isTournamentComplete) "🏆 FINAL DOUBLE-ELIMINATION PODIUM" else "📊 CURRENT BRACKET LEADERS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    podium.championEntry?.let {
                        Text("🥇 1st: ${it.craftNumber} (${it.unitLabel}) • ${it.wins}W-${it.losses}L", style = MaterialTheme.typography.bodySmall)
                    }
                    podium.runnerUpEntry?.let {
                        Text("🥈 2nd: ${it.craftNumber} (${it.unitLabel}) • ${it.wins}W-${it.losses}L", style = MaterialTheme.typography.bodySmall)
                    }
                    podium.thirdPlaceEntry?.let {
                        Text("🥉 3rd: ${it.craftNumber} (${it.unitLabel}) • ${it.wins}W-${it.losses}L", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (podium.activeMatches.isNotEmpty()) {
            Text(
                text = "Active Lane Heats (${podium.activeMatches.size} pending — tap Lane Winner):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            val byCraft = remember(spring.entries) { spring.entries.associateBy { it.craftNumber } }
            podium.activeMatches.forEach { m ->
                val uA = byCraft[m.craftA]?.unitLabel.orEmpty()
                val uB = byCraft[m.craftB]?.unitLabel.orEmpty()
                Surface(
                    tonalElevation = 2.dp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Heat #${m.matchNumber} • Round ${m.roundNumber} (${m.bracketSide})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    val nextSpring = V1820CommandSuite.recordAndAutoAdvanceSpringBracket(
                                        spring,
                                        m.matchNumber,
                                        m.craftA,
                                    )
                                    onUpdateState(state.copy(cubSpringDerby = nextSpring))
                                    onShowToast("🏁 Heat #${m.matchNumber} Winner: Lane 1 ${m.craftA} ✓")
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("L1 Win: ${m.craftA} ($uA)")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val nextSpring = V1820CommandSuite.recordAndAutoAdvanceSpringBracket(
                                        spring,
                                        m.matchNumber,
                                        m.craftB,
                                    )
                                    onUpdateState(state.copy(cubSpringDerby = nextSpring))
                                    onShowToast("🏁 Heat #${m.matchNumber} Winner: Lane 2 ${m.craftB} ✓")
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("L2 Win: ${m.craftB} ($uB)")
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. DISTRICT FISHING DERBY CATCH-AND-RELEASE LEDGER (OUTDOOR PROGRAM EXT. 1225)
// =========================================================================

@Composable
fun V1820FishingDerbyCatchLedgerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val boards = remember(state.fishingCatches) {
        V1820CommandSuite.computeFishingDerbyLeaderboards(state.fishingCatches)
    }

    var unitInput by remember { mutableStateOf("") }
    var bibInput by remember { mutableStateOf("") }
    var speciesSel by remember { mutableStateOf(FishSpeciesPreset.ordered.first()) }
    var lengthInput by remember { mutableStateOf("") }
    var releasedAlive by remember { mutableStateOf(true) }
    var boardView by remember { mutableStateOf("LONGEST") } // LONGEST, MOST, VARIETY

    BentoCard {
        SectionHeaderRow(
            title = "District Fishing Derby Catch-and-Release Ledger",
            subtitle = "Log catches by Unit # and Angler Bib # (0.25\" precision, Released Alive ✓ • Outdoor Program ext. 1225)",
            trailing = {
                StatusPill(
                    label = "${boards.totalCatches} Caught • ${boards.liveReleasePct}% Live",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FishSpeciesPreset.ordered.forEach { sp ->
                FilterChip(
                    selected = speciesSel == sp,
                    onClick = { speciesSel = sp },
                    label = { Text(sp) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it.take(18) },
                label = { Text("Pack/Troop #") },
                placeholder = { Text("Pack 412") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = bibInput,
                onValueChange = { bibInput = it.take(10) },
                label = { Text("Angler Bib #") },
                placeholder = { Text("A-12") },
                singleLine = true,
                modifier = Modifier.weight(0.85f),
            )
            OutlinedTextField(
                value = lengthInput,
                onValueChange = { lengthInput = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                label = { Text("Inches") },
                placeholder = { Text("11.25") },
                singleLine = true,
                modifier = Modifier.weight(0.8f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = releasedAlive,
                onClick = { releasedAlive = !releasedAlive },
                label = { Text(if (releasedAlive) "🐟 Released Alive ✓" else "Released?") },
            )
            Button(
                onClick = {
                    val cleanUnit = V1800CommandSuite.scrubZeroYouthPiiText(unitInput.trim())
                    val cleanBib = bibInput.trim().removePrefix("#")
                    val rawLen = lengthInput.toDoubleOrNull() ?: 0.0
                    if (cleanUnit.isBlank() || cleanBib.isBlank() || rawLen <= 0.0) {
                        onShowToast("Enter Unit #, Angler Bib #, and length in inches.")
                        return@Button
                    }
                    val rounded = V1820CommandSuite.roundQuarterInch(rawLen)
                    val entry = FishingCatchEntry(
                        id = "fish-${System.currentTimeMillis()}",
                        unitLabel = cleanUnit,
                        anglerBibNumber = cleanBib,
                        species = speciesSel,
                        lengthInches = rounded,
                        releasedAlive = releasedAlive,
                        loggedAtLabel = V1820CommandSuite.nowClockLabel(),
                    )
                    onUpdateState(state.copy(fishingCatches = listOf(entry) + state.fishingCatches))
                    lengthInput = ""
                    onShowToast("🎣 Logged %.2f\" %s for Bib #%s (%s) ✓".format(Locale.US, rounded, speciesSel, cleanBib, cleanUnit))
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Log Catch")
            }
            OutlinedButton(
                onClick = {
                    V1820CommandSuite.generateFishingDerbyLeaderboardPdf(context, state)
                        .onSuccess { pdf ->
                            shareV1820Pdf(
                                context = context,
                                file = pdf,
                                subject = "Frontier Fishing Derby Catch-and-Release Standings",
                                bodyText = "Longest-Fish, Most-Caught & Multi-Species standings (Zero Youth PII).",
                                chooserTitle = "Print Fishing Derby Standings PDF",
                                onError = onShowToast,
                            )
                        }
                        .onFailure { onShowToast("PDF error: ${it.message}") }
                },
            ) {
                Text("🖨️ PDF")
            }
        }

        if (boards.totalCatches > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "LONGEST" to "🏆 Longest Fish",
                    "MOST" to "🎣 Most Caught",
                    "VARIETY" to "🐟 Species Variety",
                ).forEach { (k, lbl) ->
                    FilterChip(
                        selected = boardView == k,
                        onClick = { boardView = k },
                        label = { Text(lbl) },
                    )
                }
            }
            val activeRows = when (boardView) {
                "MOST" -> boards.byMostCaught
                "VARIETY" -> boards.bySpeciesVariety
                else -> boards.byLongestFish
            }
            activeRows.take(5).forEachIndexed { idx, row ->
                Text(
                    text = "#${idx + 1} Bib #${row.anglerBibNumber} (${row.unitLabel}) — Best %.2f\" %s • %d caught • %d species".format(
                        Locale.US,
                        row.longestInches,
                        row.longestSpecies,
                        row.totalCaught,
                        row.distinctSpeciesCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

// =========================================================================
// 3. MERIT BADGE MIDWAY & CUB ADVENTURE CLASSROOM MATRIX (DUDLEY SNYDER)
// =========================================================================

@Composable
fun V1820MidwayClassroomMatrixCard(
    state: ActivitiesHubState,
    trackScope: String = ActivityTrack.SCOUTS_BSA,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scopedClasses = remember(state.midwayClassrooms, trackScope) {
        state.midwayClassrooms.filter { it.track == trackScope }
    }

    var badgeTitle by remember { mutableStateOf("") }
    var periodLabel by remember { mutableStateOf("Period 1 (9:00–10:15 AM)") }
    var roomLabel by remember { mutableStateOf("Pavilion A") }
    var counselorName by remember { mutableStateOf("") }
    var capacityTxt by remember { mutableStateOf("16") }
    var prereqTxt by remember { mutableStateOf("") }
    var yptVerified by remember { mutableStateOf(true) }

    var allocClassId by remember(scopedClasses) { mutableStateOf(scopedClasses.firstOrNull()?.id.orEmpty()) }
    var allocUnit by remember { mutableStateOf("") }
    var allocSeats by remember { mutableStateOf("4") }

    val isCub = trackScope == ActivityTrack.CUB_SCOUTS

    BentoCard {
        SectionHeaderRow(
            title = if (isCub) "Cub Adventure Midway Classroom Matrix" else "Merit Badge Midway Classroom Matrix",
            subtitle = "Coordinate room capacities, counselor YPT/CBC clearances & aggregate unit seat blocks (Advancement Chair Dudley Edward Snyder)",
            trailing = {
                StatusPill(
                    label = "${scopedClasses.size} Classes",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = badgeTitle,
                onValueChange = { badgeTitle = it.take(44) },
                label = { Text(if (isCub) "Adventure Title" else "Merit Badge Title") },
                placeholder = { Text(if (isCub) "Webelos First Responder" else "First Aid Merit Badge") },
                singleLine = true,
                modifier = Modifier.weight(1.25f),
            )
            OutlinedTextField(
                value = roomLabel,
                onValueChange = { roomLabel = it.take(24) },
                label = { Text("Room / Pavilion") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = periodLabel,
                onValueChange = { periodLabel = it.take(32) },
                label = { Text("Period / Block") },
                singleLine = true,
                modifier = Modifier.weight(1.1f),
            )
            OutlinedTextField(
                value = counselorName,
                onValueChange = { counselorName = it.take(30) },
                label = { Text("Counselor / Lead") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = capacityTxt,
                onValueChange = { capacityTxt = it.filter(Char::isDigit).take(3) },
                label = { Text("Seats") },
                singleLine = true,
                modifier = Modifier.weight(0.55f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = prereqTxt,
                onValueChange = { prereqTxt = it.take(60) },
                label = { Text("Prerequisites (optional)") },
                placeholder = { Text("e.g. Req 1 & 5b home First Aid kit") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = yptVerified,
                onClick = { yptVerified = !yptVerified },
                label = { Text(if (yptVerified) "YPT/CBC ✓" else "Verify YPT") },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val cleanTitle = badgeTitle.trim()
                    if (cleanTitle.isBlank()) {
                        onShowToast("Enter a Merit Badge or Cub Adventure title.")
                        return@Button
                    }
                    val created = MidwayClassroomEntry(
                        id = "mid-${System.currentTimeMillis()}",
                        track = trackScope,
                        badgeOrAdventureTitle = cleanTitle,
                        periodLabel = periodLabel.trim().ifBlank { "Period 1" },
                        roomOrPavilion = roomLabel.trim().ifBlank { "Main Hall" },
                        counselorName = counselorName.trim(),
                        counselorYptCbcVerified = yptVerified,
                        capacitySeats = (capacityTxt.toIntOrNull() ?: 16).coerceIn(1, 250),
                        prerequisitesNote = prereqTxt.trim(),
                    )
                    onUpdateState(state.copy(midwayClassrooms = state.midwayClassrooms + created))
                    allocClassId = created.id
                    badgeTitle = ""
                    prereqTxt = ""
                    onShowToast("Added \"$cleanTitle\" classroom ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Add Classroom")
            }
            OutlinedButton(
                onClick = {
                    V1820CommandSuite.generateMidwayClassroomCatalogPdf(context, state, trackScope)
                        .onSuccess { pdf ->
                            shareV1820Pdf(
                                context = context,
                                file = pdf,
                                subject = "Frontier Midway Classroom Catalog & Seat Matrix",
                                bodyText = "Classroom matrix & aggregate unit seats (Zero Youth PII).",
                                chooserTitle = "Print Midway Catalog PDF",
                                onError = onShowToast,
                            )
                        }
                        .onFailure { onShowToast("PDF error: ${it.message}") }
                },
            ) {
                Text("🖨️ Catalog PDF")
            }
        }

        if (scopedClasses.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = "Reserve Aggregate Unit Seats (Zero Youth PII):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                scopedClasses.forEach { cl ->
                    FilterChip(
                        selected = allocClassId == cl.id,
                        onClick = { allocClassId = cl.id },
                        label = { Text("${cl.badgeOrAdventureTitle} (${cl.filledSeats}/${cl.capacitySeats})") },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = allocUnit,
                    onValueChange = { allocUnit = it.take(18) },
                    label = { Text(if (isCub) "Pack #" else "Troop #") },
                    placeholder = { Text(if (isCub) "Pack 412" else "Troop 358") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = allocSeats,
                    onValueChange = { allocSeats = it.filter(Char::isDigit).take(2) },
                    label = { Text("Seats") },
                    singleLine = true,
                    modifier = Modifier.weight(0.6f),
                )
                FilledTonalButton(
                    onClick = {
                        val targetId = allocClassId.ifBlank { scopedClasses.first().id }
                        val seats = allocSeats.toIntOrNull() ?: 0
                        if (allocUnit.isBlank()) {
                            onShowToast("Enter Unit # to reserve seats.")
                            return@FilledTonalButton
                        }
                        val nextList = state.midwayClassrooms.map { cl ->
                            if (cl.id == targetId) V1820CommandSuite.allocateMidwayUnitSeats(cl, allocUnit, seats) else cl
                        }
                        onUpdateState(state.copy(midwayClassrooms = nextList))
                        allocUnit = ""
                        onShowToast("Updated unit seat reservation ✓")
                    },
                ) {
                    Text("Assign")
                }
            }

            scopedClasses.forEach { cl ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${cl.badgeOrAdventureTitle} • ${cl.roomOrPavilion} (${cl.periodLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        val allocSummary = cl.unitSeatAllocations.entries.joinToString(", ") { "${it.key}: ${it.value}" }
                            .ifBlank { "No unit seats reserved yet" }
                        Text(
                            text = "Seats: ${cl.filledSeats}/${cl.capacitySeats} (${cl.openSeats} open) • $allocSummary",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = {
                            onUpdateState(state.copy(midwayClassrooms = state.midwayClassrooms.filterNot { it.id == cl.id }))
                        },
                    ) {
                        Text("✕")
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. EVENING CAMPOREE CAMPFIRE RUN-ORDER & SKIT SCREENING BUILDER
// =========================================================================

@Composable
fun V1820CampfireRunOrderAndSkitScreenerCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val lineup = remember(state.campfireProgram) {
        state.campfireProgram.sortedBy { it.orderIndex }
    }

    var selectedKind by remember { mutableStateOf(CampfireItemKind.UNIT_SKIT) }
    var unitInput by remember { mutableStateOf("") }
    var actTitle by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var screenedOk by remember { mutableStateOf(true) }

    BentoCard {
        SectionHeaderRow(
            title = "Evening Camporee Campfire Run-Order & Skit Screener",
            subtitle = "Sequence Opening Flags, screened Unit Skits/Songs, OA Call-Outs & Scoutmaster Vespers + synced Pixel Watch 4 Emcee Cue",
            trailing = {
                StatusPill(
                    label = "${lineup.count { it.performedDone }}/${lineup.size} Done",
                    tone = if (lineup.isNotEmpty()) HorizonVerdictTone.GOOD else HorizonVerdictTone.NEUTRAL,
                )
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CampfireItemKind.ordered.forEach { k ->
                FilterChip(
                    selected = selectedKind == k,
                    onClick = { selectedKind = k },
                    label = { Text(CampfireItemKind.label(k)) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it.take(20) },
                label = { Text("Unit / Patrol") },
                placeholder = { Text("Troop 358") },
                singleLine = true,
                modifier = Modifier.weight(0.85f),
            )
            OutlinedTextField(
                value = actTitle,
                onValueChange = { actTitle = it.take(48) },
                label = { Text("Skit / Song / Segment Title") },
                placeholder = { Text("Invisible Bench Skit") },
                singleLine = true,
                modifier = Modifier.weight(1.25f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = notesInput,
                onValueChange = { notesInput = it.take(56) },
                label = { Text("Emcee Cue / Props") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = screenedOk,
                onClick = { screenedOk = !screenedOk },
                label = { Text(if (screenedOk) "Screened ✓" else "Unscreened") },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val cleanTitle = V1800CommandSuite.scrubZeroYouthPiiText(actTitle.trim())
                    if (cleanTitle.isBlank()) {
                        onShowToast("Enter a skit, song, or campfire segment title.")
                        return@Button
                    }
                    val item = CampfireProgramItem(
                        id = "cf-${System.currentTimeMillis()}",
                        orderIndex = lineup.size + 1,
                        itemKind = selectedKind,
                        unitLabel = V1800CommandSuite.scrubZeroYouthPiiText(unitInput.trim()),
                        title = cleanTitle,
                        notesOrProps = V1800CommandSuite.scrubZeroYouthPiiText(notesInput.trim()),
                        screenedApproved = screenedOk,
                    )
                    onUpdateState(state.copy(campfireProgram = lineup + item))
                    actTitle = ""
                    notesInput = ""
                    onShowToast("🔥 Added \"$cleanTitle\" to Campfire Run-Order ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Add to Lineup")
            }
            OutlinedButton(
                onClick = {
                    V1820CommandSuite.generateCampfireEmceeScriptPdf(context, state)
                        .onSuccess { pdf ->
                            shareV1820Pdf(
                                context = context,
                                file = pdf,
                                subject = "Frontier Camporee Campfire Emcee Script",
                                bodyText = "Evening Campfire Run-Order & Screened Skit Lineup.",
                                chooserTitle = "Print Campfire Emcee Script PDF",
                                onError = onShowToast,
                            )
                        }
                        .onFailure { onShowToast("PDF error: ${it.message}") }
                },
            ) {
                Text("🖨️ Script PDF")
            }
        }

        lineup.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val prefix = if (item.unitLabel.isNotBlank()) "${item.unitLabel} • " else ""
                    Text(
                        text = "${idx + 1}. $prefix${item.title} ${if (item.performedDone) "✓" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${CampfireItemKind.label(item.itemKind)} • ${if (item.screenedApproved) "Screened ✓" else "⚠️ Screen Before Fire"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    campfireProgram = V1820CommandSuite.moveCampfireProgramItem(lineup, item.id, -1)
                                )
                            )
                        },
                    ) { Text("↑") }
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    campfireProgram = lineup.map {
                                        if (it.id == item.id) it.copy(performedDone = !it.performedDone) else it
                                    }
                                )
                            )
                        },
                    ) { Text(if (item.performedDone) "Undo" else "Done ✓") }
                    TextButton(
                        onClick = {
                            onUpdateState(state.copy(campfireProgram = lineup.filterNot { it.id == item.id }))
                        },
                    ) { Text("✕") }
                }
            }
        }
    }
}

// =========================================================================
// 5. CONSERVATION & GOOD-TURN SERVICE IMPACT TRACKER + CERTIFICATES PDF
// =========================================================================

@Composable
fun V1820ConservationServiceImpactCard(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val impact = remember(state.conservationLogs) {
        V1820CommandSuite.computeConservationImpact(state.conservationLogs)
    }

    var projectTitle by remember { mutableStateOf("") }
    var unitInput by remember { mutableStateOf("") }
    var trailFeet by remember { mutableStateOf("") }
    var trashLbs by remember { mutableStateOf("") }
    var treesTxt by remember { mutableStateOf("") }
    var foodItems by remember { mutableStateOf("") }
    var volHours by remember { mutableStateOf("") }

    BentoCard {
        SectionHeaderRow(
            title = "Conservation & Good-Turn Service Impact Tracker",
            subtitle = "Log aggregate trail clearing, litter removal, tree planting, food-drive items & unit service hours + print Good-Turn Certificates",
            trailing = {
                StatusPill(
                    label = "${impact.totalVolunteerHours}h • ${impact.participatingUnits} Units",
                    tone = HorizonVerdictTone.GOOD,
                )
            },
        )

        if (state.conservationLogs.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "🌲 Frontier Service Totals: ${impact.totalTrailFeet} ft trail • %.1f lbs litter • ${impact.totalTreesPlanted} trees • ${impact.totalFoodItems} food items • ${impact.totalVolunteerHours}h".format(
                        Locale.US,
                        impact.totalTrashLbs,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it.take(18) },
                label = { Text("Pack / Troop #") },
                placeholder = { Text("Troop 358") },
                singleLine = true,
                modifier = Modifier.weight(0.85f),
            )
            OutlinedTextField(
                value = projectTitle,
                onValueChange = { projectTitle = it.take(48) },
                label = { Text("Service Project") },
                placeholder = { Text("HMSR North Ridge Trail Clearing") },
                singleLine = true,
                modifier = Modifier.weight(1.3f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = trailFeet,
                onValueChange = { trailFeet = it.filter(Char::isDigit).take(5) },
                label = { Text("Trail ft") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = trashLbs,
                onValueChange = { trashLbs = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                label = { Text("Trash lb") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = treesTxt,
                onValueChange = { treesTxt = it.filter(Char::isDigit).take(4) },
                label = { Text("Trees") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
            OutlinedTextField(
                value = foodItems,
                onValueChange = { foodItems = it.filter(Char::isDigit).take(5) },
                label = { Text("Food") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
            OutlinedTextField(
                value = volHours,
                onValueChange = { volHours = it.filter(Char::isDigit).take(4) },
                label = { Text("Hours") },
                singleLine = true,
                modifier = Modifier.weight(0.9f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val cleanUnit = V1800CommandSuite.scrubZeroYouthPiiText(unitInput.trim())
                    val cleanProj = projectTitle.trim()
                    if (cleanUnit.isBlank() || cleanProj.isBlank()) {
                        onShowToast("Enter Unit # and Service Project title.")
                        return@Button
                    }
                    val entry = ConservationServiceEntry(
                        id = "cons-${System.currentTimeMillis()}",
                        projectTitle = cleanProj,
                        unitLabel = cleanUnit,
                        projectDate = LocalDate.now().toString(),
                        trailFeetCleared = trailFeet.toIntOrNull() ?: 0,
                        trashLbsRemoved = trashLbs.toDoubleOrNull() ?: 0.0,
                        treesPlanted = treesTxt.toIntOrNull() ?: 0,
                        foodDriveItems = foodItems.toIntOrNull() ?: 0,
                        volunteerHours = volHours.toIntOrNull() ?: 0,
                    )
                    onUpdateState(state.copy(conservationLogs = listOf(entry) + state.conservationLogs))
                    projectTitle = ""
                    trailFeet = ""
                    trashLbs = ""
                    treesTxt = ""
                    foodItems = ""
                    volHours = ""
                    onShowToast("🌲 Logged Good-Turn Service for $cleanUnit ✓")
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("+ Log Service Impact")
            }
            OutlinedButton(
                onClick = {
                    V1820CommandSuite.generateConservationCertificatesPdf(context, state)
                        .onSuccess { pdf ->
                            shareV1820Pdf(
                                context = context,
                                file = pdf,
                                subject = "Frontier District Conservation & Good-Turn Service Certificates",
                                bodyText = "Landscape unit service certificates ready for closing flags or Roundtable.",
                                chooserTitle = "Print Unit Service Certificates PDF",
                                onError = onShowToast,
                            )
                        }
                        .onFailure { onShowToast("PDF error: ${it.message}") }
                },
            ) {
                Text("🏅 Certs PDF")
            }
        }
    }
}
