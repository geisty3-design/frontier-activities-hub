package com.chadgeist.frontieractivities.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.*
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.CoralUrgent
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.PdfExporter
import com.chadgeist.frontieractivities.util.QrCodeGenerator
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun PromoAndOpsTab(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    initialSection: String? = null,
    onConsumeInitialSection: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    var section by remember { mutableStateOf("PROMO") }

    LaunchedEffect(initialSection) {
        if (!initialSection.isNullOrBlank()) {
            section = initialSection
            onConsumeInitialSection()
        }
    }

    // Live ticker for First Aid Meet problem stopwatch & 30-min Weather Hold banner
    var stopwatchRunning by remember { mutableStateOf(false) }
    var remainingSec by remember(state.firstAidMeet.problemDurationSec) {
        mutableIntStateOf(state.firstAidMeet.problemDurationSec)
    }
    var nowTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (remainingSec == 120 || remainingSec == 0) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            if (remainingSec <= 0) {
                stopwatchRunning = false
            }
        }
    }

    LaunchedEffect(state.derbyAndCheckIn.lastWeatherHoldEpochMs) {
        while (state.derbyAndCheckIn.lastWeatherHoldEpochMs > 0L) {
            nowTickMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val activeWeatherHold = ActivitiesDomainLogic.formatActiveWeatherHold(
        state.derbyAndCheckIn.lastWeatherHoldEpochMs,
        nowTickMs,
    )

    val yearActivities = remember(state.activities, state.selectedCycleYear) {
        state.activities.filter { it.cycleYear == state.selectedCycleYear }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        PhotographicStageCard(
            photoResId = R.drawable.photo_klondike_sled,
            eyebrow = "Ambassador Promo & Event-Day HQ",
            title = "Attendance Drive & Field Command",
            subtitle = activeWeatherHold
                ?: "District Ambassador flyers • First Aid Meet Judge • Pinewood Derby & Day Camp Ops",
            stats = listOf(
                "Promos Active" to "${yearActivities.count { it.promoStage != PromoStage.NOT_STARTED }}/${yearActivities.size}",
                "Patrols Scored" to "${state.firstAidMeet.patrolScores.size}",
                "Units On-Site" to "${state.derbyAndCheckIn.unitCheckIns.size}",
                "Day Camp Tasks" to "${state.dayCampSupport.count { it.status == "COVERED" }}/${state.dayCampSupport.size}",
            ),
        )

        if (activeWeatherHold != null) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activeWeatherHold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    derbyAndCheckIn = state.derbyAndCheckIn.copy(lastWeatherHoldEpochMs = 0L)
                                )
                            )
                            onShowToast("Cleared 30m Weather Hold")
                        },
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        // 4-mode segmented sub-navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "PROMO" to "Ambassador Promo",
                "FIRST_AID" to "First Aid Judge",
                "DERBY" to "Derby & Check-In",
                "DAY_CAMP" to "Day Camp Ops",
            ).forEach { (k, lbl) ->
                FilterChip(
                    selected = section == k,
                    onClick = { section = k },
                    label = { Text(lbl, fontWeight = FontWeight.SemiBold) },
                )
            }
        }

        when (section) {
            "PROMO" -> AmbassadorPromoSection(
                state = state,
                activities = yearActivities,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )

            "FIRST_AID" -> FirstAidJudgeSection(
                state = state,
                stopwatchRunning = stopwatchRunning,
                remainingSec = remainingSec,
                onToggleRun = { stopwatchRunning = !stopwatchRunning },
                onResetClock = { newDur ->
                    stopwatchRunning = false
                    remainingSec = newDur
                },
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )

            "DERBY" -> DerbyAndCheckInSection(
                state = state,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )

            "DAY_CAMP" -> DayCampOpsSection(
                state = state,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )
        }
    }
}

@Composable
private fun AmbassadorPromoSection(
    state: ActivitiesHubState,
    activities: List<DistrictActivity>,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val ambassador = state.leadershipContacts.firstOrNull { it.id == "district-ambassador" }
    var qrPreviewActivity by remember { mutableStateOf<DistrictActivity?>(null) }

    BentoCard {
        SectionHeaderRow(
            title = "District Ambassador Attendance Pipeline",
            subtitle = ambassador?.personName?.takeIf { it.isNotBlank() }
                ?.let { "Partnering with District Ambassador $it to promote & drive attendance." }
                ?: "Tap any stage badge to advance promo status; share ready-to-post blurbs in 1 tap.",
        )

        activities.forEach { act ->
            val tone = when (act.promoStage) {
                PromoStage.ANNOUNCED_AT_RT, PromoStage.FINAL_PUSH -> HorizonVerdictTone.GOOD
                PromoStage.DRAFT_READY, PromoStage.SENT_TO_AMBASSADOR -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.NEUTRAL
            }
            val blurb = ActivitiesDomainLogic.buildAmbassadorPromoBlurb(act, state.profile.districtName)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(act.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${act.targetDate.ifBlank { "Date TBD" }} • ${act.venue.ifBlank { "Venue TBD" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            label = PromoStage.label(act.promoStage),
                            tone = tone,
                            onClick = {
                                val nextStage = PromoStage.next(act.promoStage)
                                onUpdateState(
                                    state.copy(
                                        activities = state.activities.map {
                                            if (it.id == act.id) it.copy(promoStage = nextStage) else it
                                        }
                                    )
                                )
                            },
                        )
                    }

                    OutlinedTextField(
                        value = act.promoNotes,
                        onValueChange = { note ->
                            onUpdateState(
                                state.copy(
                                    activities = state.activities.map {
                                        if (it.id == act.id) it.copy(promoNotes = note) else it
                                    }
                                )
                            )
                        },
                        label = { Text("Promo Hook / Flyer Callout") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                FieldIntents.sharePlainText(
                                    context = context,
                                    subject = "${state.profile.districtName}: ${act.title}",
                                    body = blurb,
                                )
                            },
                        ) {
                            Text("Share to Ambassador")
                        }
                        FilledTonalButton(
                            onClick = {
                                FieldIntents.copyToClipboard(context, "Promo Blurb", blurb)
                                onShowToast("Copied ${act.title} promo blurb")
                            },
                        ) {
                            Text("Copy Blurb")
                        }
                        AssistChip(
                            onClick = { qrPreviewActivity = act },
                            label = { Text("Tabletop QR") },
                        )
                    }
                }
            }
        }
    }

    if (qrPreviewActivity != null) {
        val target = qrPreviewActivity!!
        val payload = target.registrationUrl.ifBlank {
            "Frontier District: ${target.title} (${target.targetDate.ifBlank { "TBA" }})"
        }
        val qrBitmap = remember(payload) { QrCodeGenerator.renderBitmap(payload, 360) }
        AlertDialog(
            onDismissRequest = { qrPreviewActivity = null },
            title = { Text("${target.title} • Roundtable QR") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Registration QR Code",
                        modifier = Modifier.size(220.dp),
                    )
                    Text(
                        text = payload,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { qrPreviewActivity = null }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun FirstAidJudgeSection(
    state: ActivitiesHubState,
    stopwatchRunning: Boolean,
    remainingSec: Int,
    onToggleRun: () -> Unit,
    onResetClock: (Int) -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val fa = state.firstAidMeet

    var unitInput by remember { mutableStateOf("Troop ") }
    var patrolInput by remember { mutableStateOf("") }
    var safetyScore by remember { mutableFloatStateOf(16f) }
    var skillScore by remember { mutableFloatStateOf(32f) }
    var teamScore by remember { mutableFloatStateOf(16f) }
    var emsScore by remember { mutableFloatStateOf(16f) }
    var judgeNotes by remember { mutableStateOf("") }

    val mins = remainingSec / 60
    val secs = remainingSec % 60
    val clockColor = when {
        remainingSec <= 120 -> CoralUrgent
        stopwatchRunning -> EmeraldAccent
        else -> Copper400
    }

    BentoCard {
        SectionHeaderRow(
            title = "Scouts BSA Fall First Aid Meet Clock",
            subtitle = "Haptic pulse fires at 2:00 warning and 0:00 time-up.",
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = clockColor,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onToggleRun) {
                        Text(if (stopwatchRunning) "Pause" else "Start Problem")
                    }
                    FilledTonalButton(onClick = { onResetClock(fa.problemDurationSec) }) {
                        Text("Reset")
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(600 to "10m", 720 to "12m", 900 to "15m", 1200 to "20m").forEach { (secVal, lbl) ->
                        FilterChip(
                            selected = fa.problemDurationSec == secVal,
                            onClick = {
                                onUpdateState(state.copy(firstAidMeet = fa.copy(problemDurationSec = secVal)))
                                onResetClock(secVal)
                            },
                            label = { Text(lbl) },
                        )
                    }
                }
            }
        }

        // Scenario selector
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            fa.scenarios.forEach { sc ->
                FilterChip(
                    selected = fa.activeScenarioTitle == sc,
                    onClick = {
                        onUpdateState(state.copy(firstAidMeet = fa.copy(activeScenarioTitle = sc)))
                    },
                    label = { Text(sc) },
                )
            }
        }
    }

    // 100-Pt Zero-PII Patrol Scorecard
    BentoCard {
        val draftTotal = (safetyScore.toInt() + skillScore.toInt() + teamScore.toInt() + emsScore.toInt())
        SectionHeaderRow(
            title = "100-Pt Patrol Rubric (Zero Youth PII)",
            subtitle = "${fa.activeScenarioTitle} • Draft Total: $draftTotal / 100",
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it },
                label = { Text("Unit #") },
                placeholder = { Text("Troop 358") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = patrolInput,
                onValueChange = { patrolInput = it },
                label = { Text("Patrol Name") },
                placeholder = { Text("Ravens") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
            )
        }

        RubricSliderRow("Scene Safety & Triage", safetyScore, 20) { safetyScore = it }
        RubricSliderRow("Primary Assessment & First Aid Skill", skillScore, 40) { skillScore = it }
        RubricSliderRow("Patrol Method & Teamwork", teamScore, 20) { teamScore = it }
        RubricSliderRow("EMS Handoff, Transport & Kit", emsScore, 20) { emsScore = it }

        OutlinedTextField(
            value = judgeNotes,
            onValueChange = { judgeNotes = it },
            label = { Text("Judge Feedback Note (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            enabled = patrolInput.isNotBlank(),
            onClick = {
                val entry = FirstAidPatrolScore(
                    id = "fa-${System.currentTimeMillis()}",
                    unitLabel = unitInput.trim().ifBlank { "Troop" },
                    patrolName = patrolInput.trim(),
                    scenarioTitle = fa.activeScenarioTitle,
                    sceneSafety20 = safetyScore.toInt(),
                    primarySkill40 = skillScore.toInt(),
                    teamwork20 = teamScore.toInt(),
                    emsTransport20 = emsScore.toInt(),
                    judgeNotes = judgeNotes.trim(),
                    scoredAtDate = LocalDate.now().toString(),
                )
                onUpdateState(
                    state.copy(firstAidMeet = fa.copy(patrolScores = fa.patrolScores + entry))
                )
                patrolInput = ""
                judgeNotes = ""
                onShowToast("Recorded ${entry.unitLabel} • ${entry.patrolName} (${entry.totalScore}/100)")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Record Patrol Score ($draftTotal / 100)")
        }
    }

    // Live Ranked Standings + PDF Export
    BentoCard {
        val ranked = remember(fa.patrolScores) {
            fa.patrolScores.sortedByDescending { it.totalScore }
        }
        SectionHeaderRow(
            title = "First Aid Meet Live Standings (${ranked.size})",
            trailing = {
                if (ranked.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = {
                            val body = buildString {
                                append("OFFICIAL PATROL STANDINGS (ZERO YOUTH PII)\n\n")
                                ranked.forEachIndexed { idx, s ->
                                    append("${idx + 1}. ${s.unitLabel} — ${s.patrolName}: ${s.totalScore}/100 ")
                                    append("(Safety ${s.sceneSafety20}/20, Skill ${s.primarySkill40}/40, Team ${s.teamwork20}/20, EMS ${s.emsTransport20}/20)")
                                    if (s.scenarioTitle.isNotBlank()) append(" • ${s.scenarioTitle}")
                                    append("\n")
                                }
                            }
                            PdfExporter.shareOnePageBriefPdf(
                                context = context,
                                fileNameStem = "frontier-first-aid-meet-standings",
                                eyebrow = "${state.profile.districtName} • Scouts BSA First Aid Meet",
                                headline = "Official Patrol Standings",
                                subhead = "Ranked 100-Point Medical Scenario Rubric • ${LocalDate.now()}",
                                bodyText = body,
                            ).onFailure { onShowToast("Could not export PDF") }
                        },
                    ) {
                        Text("1-Page PDF")
                    }
                }
            },
        )

        if (ranked.isEmpty()) {
            Text(
                text = "No patrol scores recorded yet — score patrols above during the Fall First Aid Meet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ranked.forEachIndexed { index, sc ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${index + 1} ${sc.unitLabel} • ${sc.patrolName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${sc.scenarioTitle} • S:${sc.sceneSafety20} P:${sc.primarySkill40} T:${sc.teamwork20} E:${sc.emsTransport20}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${sc.totalScore}/100",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = EmeraldAccent,
                            )
                            IconButton(
                                onClick = {
                                    onUpdateState(
                                        state.copy(
                                            firstAidMeet = fa.copy(
                                                patrolScores = fa.patrolScores.filterNot { it.id == sc.id }
                                            )
                                        )
                                    )
                                },
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RubricSliderRow(
    label: String,
    value: Float,
    maxPoints: Int,
    onChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                text = "${value.toInt()} / $maxPoints",
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                color = Copper400,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..maxPoints.toFloat(),
            steps = (maxPoints - 1).coerceAtLeast(0),
        )
    }
}

@Composable
private fun DerbyAndCheckInSection(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val dc = state.derbyAndCheckIn
    var unitLabel by remember { mutableStateOf("") }
    var youthCount by remember { mutableIntStateOf(0) }
    var adultCount by remember { mutableIntStateOf(2) }

    BentoCard {
        SectionHeaderRow(
            title = "Pinewood Derby & Outdoor Safety Desk",
            subtitle = "Weigh-in (≤ 5.0 oz), pit repair counter & 30-minute GTSS severe weather hold.",
            trailing = {
                FilledTonalButton(
                    onClick = {
                        onUpdateState(
                            state.copy(
                                derbyAndCheckIn = dc.copy(lastWeatherHoldEpochMs = System.currentTimeMillis())
                            )
                        )
                        onShowToast("Started 30-minute GTSS Weather Hold countdown")
                    },
                ) {
                    Text("⚡ 30m Hold")
                }
            },
        )

        CounterRow(
            label = "Cars Passed Weigh-In & Gauge (≤ 5.0 oz)",
            value = dc.carsPassedInspection,
            onChange = {
                onUpdateState(state.copy(derbyAndCheckIn = dc.copy(carsPassedInspection = it)))
            },
        )
        CounterRow(
            label = "Cars in Pit Repair Table",
            value = dc.carsInPitRepair,
            onChange = {
                onUpdateState(state.copy(derbyAndCheckIn = dc.copy(carsInPitRepair = it)))
            },
        )
        CounterRow(
            label = "Rank / Finals Heats Completed",
            value = dc.heatsCompleted,
            onChange = {
                onUpdateState(state.copy(derbyAndCheckIn = dc.copy(heatsCompleted = it)))
            },
        )
        OutlinedTextField(
            value = dc.currentHeatLabel,
            onValueChange = {
                onUpdateState(state.copy(derbyAndCheckIn = dc.copy(currentHeatLabel = it)))
            },
            label = { Text("Current Track / Arena Status") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    BentoCard {
        val totalYouth = dc.unitCheckIns.sumOf { it.youthCount }
        val totalAdults = dc.unitCheckIns.sumOf { it.adultCount }
        SectionHeaderRow(
            title = "Event-Day Unit Check-In (${dc.unitCheckIns.size} Units)",
            subtitle = "Aggregate On-Site: $totalYouth Youth • $totalAdults Adults (Zero Youth PII)",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Pack 307", "Pack 333", "Pack 358", "Pack 585", "Troop 358", "Troop 585", "Troop 377").forEach { preset ->
                AssistChip(
                    onClick = { unitLabel = preset },
                    label = { Text(preset) },
                )
            }
        }

        OutlinedTextField(
            value = unitLabel,
            onValueChange = { unitLabel = it },
            label = { Text("Pack / Troop Unit #") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        CounterRow("Youth Arrived", youthCount) { youthCount = it }
        CounterRow("21+ Adult Leaders", adultCount) { adultCount = it }

        Button(
            enabled = unitLabel.isNotBlank(),
            onClick = {
                val entry = UnitEventCheckIn(
                    id = "uci-${System.currentTimeMillis()}",
                    activityId = "",
                    unitLabel = unitLabel.trim(),
                    youthCount = youthCount,
                    adultCount = adultCount,
                    paidVerified = true,
                    twoDeepVerified = adultCount >= 2,
                )
                onUpdateState(
                    state.copy(derbyAndCheckIn = dc.copy(unitCheckIns = dc.unitCheckIns + entry))
                )
                unitLabel = ""
                youthCount = 0
                adultCount = 2
                onShowToast("Checked in ${entry.unitLabel}")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Check In Unit")
        }

        dc.unitCheckIns.forEach { u ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.unitLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${u.youthCount} Youth • ${u.adultCount} Adults • ${if (u.twoDeepVerified) "2-Deep ✓" else "Check 2-Deep!"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (u.twoDeepVerified) MaterialTheme.colorScheme.onSurfaceVariant else CoralUrgent,
                        )
                    }
                    IconButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    derbyAndCheckIn = dc.copy(
                                        unitCheckIns = dc.unitCheckIns.filterNot { it.id == u.id }
                                    )
                                )
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Remove")
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCampOpsSection(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var newTitle by remember { mutableStateOf("") }
    var newNeeded by remember { mutableIntStateOf(1) }

    BentoCard {
        SectionHeaderRow(
            title = "District Day Camp Operations & Support",
            subtitle = "Support the District Day Camp Lead with supplemental activity stations & volunteer slots.",
            trailing = {
                FilledTonalButton(
                    onClick = {
                        val summary = buildString {
                            append("Frontier District Day Camp Support Update:\n")
                            state.dayCampSupport.forEach { item ->
                                append("• ${item.title}: ${item.filledCount}/${item.neededCount} (${item.status})\n")
                            }
                        }
                        FieldIntents.copyToClipboard(context, "Day Camp Support", summary)
                        onShowToast("Copied update for District Day Camp Lead")
                    },
                ) {
                    Text("Copy Update")
                }
            },
        )

        state.dayCampSupport.forEach { item ->
            val tone = when (item.status) {
                "COVERED" -> HorizonVerdictTone.GOOD
                "IN_PROGRESS" -> HorizonVerdictTone.WARN
                else -> HorizonVerdictTone.URGENT
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            label = item.status,
                            tone = tone,
                            onClick = {
                                val nextStatus = when (item.status) {
                                    "OPEN" -> "IN_PROGRESS"
                                    "IN_PROGRESS" -> "COVERED"
                                    else -> "OPEN"
                                }
                                onUpdateState(
                                    state.copy(
                                        dayCampSupport = state.dayCampSupport.map {
                                            if (it.id == item.id) it.copy(status = nextStatus) else it
                                        }
                                    )
                                )
                            },
                        )
                    }
                    CounterRow(
                        label = "Volunteers Filled (Target: ${item.neededCount})",
                        value = item.filledCount,
                        onChange = { nextFilled ->
                            val autoStatus = when {
                                nextFilled >= item.neededCount -> "COVERED"
                                nextFilled > 0 -> "IN_PROGRESS"
                                else -> "OPEN"
                            }
                            onUpdateState(
                                state.copy(
                                    dayCampSupport = state.dayCampSupport.map {
                                        if (it.id == item.id) it.copy(filledCount = nextFilled, status = autoStatus) else it
                                    }
                                )
                            )
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = newTitle,
            onValueChange = { newTitle = it },
            label = { Text("Add Day Camp Lead request / activity station") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        CounterRow("Positions Needed", newNeeded) { newNeeded = it.coerceAtLeast(1) }
        Button(
            enabled = newTitle.isNotBlank(),
            onClick = {
                val created = DayCampSupportItem(
                    id = "dc-${System.currentTimeMillis()}",
                    title = newTitle.trim(),
                    neededCount = newNeeded,
                )
                onUpdateState(state.copy(dayCampSupport = state.dayCampSupport + created))
                newTitle = ""
                newNeeded = 1
                onShowToast("Added Day Camp support item")
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("+ Add Day Camp Support Request")
        }
    }
}
