package com.chadgeist.frontieractivities.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.data.SnapshotSlot
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.PhotographicStageCard
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.delay

object OrganizationSectionId {
    const val CUB_SCOUTS = "CUB_SCOUTS"
    const val SCOUTS_BSA = "SCOUTS_BSA"
    const val DAY_CAMP = "DAY_CAMP"
    const val FRONTIER_DISTRICT = "FRONTIER_DISTRICT"
    const val HAWK_MOUNTAIN_COUNCIL = "HAWK_MOUNTAIN_COUNCIL"
}

/**
 * v7.1.0 Decluttered 5-Organization Workspace Host:
 * Separates Cub Scouts (Packs), Scouts BSA (Troops), District Day Camp,
 * Frontier District Committee & Support Team, and Hawk Mountain Council / Beaver Service Center
 * into dedicated top-level sections with focused 1-at-a-time sub-drawers.
 */
@Composable
fun OrganizationSectionsHost(
    activeOrg: String,
    requestedSubSection: String? = null,
    onConsumeRequestedSubSection: () -> Unit = {},
    state: ActivitiesHubState,
    focusedActivityId: String?,
    onSelectActivity: (String?) -> Unit,
    openAddMemberOnLaunch: Boolean = false,
    onConsumeAddMemberLaunch: () -> Unit = {},
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
    snapshots: List<SnapshotSlot> = emptyList(),
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onSaveSnapshot: (String) -> Unit = {},
    onRestoreSnapshot: (SnapshotSlot) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current

    // Sub-section state per organization so each organization stays crisp and uncluttered
    var cubSub by remember { mutableStateOf("EVENTS") }
    var bsaSub by remember { mutableStateOf("EVENTS") }
    var dayCampSub by remember { mutableStateOf("CAMP_ROLES") }
    var districtSub by remember { mutableStateOf("COMMITTEE") }
    var councilSub by remember { mutableStateOf("BEAVER_STAFF") }

    LaunchedEffect(activeOrg, requestedSubSection) {
        val target = requestedSubSection ?: return@LaunchedEffect
        when (activeOrg) {
            OrganizationSectionId.CUB_SCOUTS -> cubSub = target
            OrganizationSectionId.SCOUTS_BSA -> bsaSub = target
            OrganizationSectionId.DAY_CAMP -> dayCampSub = target
            OrganizationSectionId.FRONTIER_DISTRICT -> districtSub = target
            OrganizationSectionId.HAWK_MOUNTAIN_COUNCIL -> councilSub = target
        }
        onConsumeRequestedSubSection()
    }

    // Shared First Aid Meet Lock-Screen Chronometer & 30m GTSS Weather Hold Ticker
    var stopwatchRunning by remember { mutableStateOf(false) }
    var remainingSec by remember(state.firstAidMeet.problemDurationSec) {
        mutableIntStateOf(state.firstAidMeet.problemDurationSec)
    }
    var nowTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(stopwatchRunning, state.firstAidMeet.stationName, state.firstAidMeet.activeScenarioTitle) {
        if (stopwatchRunning && remainingSec > 0) {
            EventTimerNotificationHelper.postFirstAidProblemCountdown(
                context = context,
                stationName = state.firstAidMeet.stationName,
                scenarioTitle = state.firstAidMeet.activeScenarioTitle,
                remainingSec = remainingSec,
            )
        } else {
            EventTimerNotificationHelper.cancelFirstAidProblemCountdown(context)
        }
    }

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (remainingSec == 120 || remainingSec == 0) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            if (remainingSec <= 0) {
                stopwatchRunning = false
                EventTimerNotificationHelper.cancelFirstAidProblemCountdown(context)
            }
        }
    }

    LaunchedEffect(state.derbyAndCheckIn.lastWeatherHoldEpochMs) {
        EventTimerNotificationHelper.syncWeatherHoldNotification(
            context,
            state.derbyAndCheckIn.lastWeatherHoldEpochMs,
        )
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
    val multiStandings = remember(state.firstAidMeet) {
        ActivitiesDomainLogic.computeMultiStationStandings(state.firstAidMeet)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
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
                            PixelPaVoiceAnnouncer.speak(
                                context,
                                V500CommandSuite.buildWeatherHoldPaAnnouncement(),
                            )
                        },
                    ) {
                        Text("🔊 PA Hold")
                    }
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    derbyAndCheckIn = state.derbyAndCheckIn.copy(lastWeatherHoldEpochMs = 0L)
                                )
                            )
                            EventTimerNotificationHelper.syncWeatherHoldNotification(context, 0L)
                            onShowToast("Cleared 30m Weather Hold")
                        },
                    ) {
                        Text("Clear")
                    }
                }
            }
            V1100ShelterAccountabilityRollCallCard(
                state = state,
                isWeatherHoldActive = true,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )
        }

        when (activeOrg) {
            // =========================================================================
            // 1. CUB SCOUTS (FRONTIER PACKS)
            // =========================================================================
            OrganizationSectionId.CUB_SCOUTS -> {
                val cubActs = yearActivities.filter { it.track == ActivityTrack.CUB_SCOUTS }
                val packsCount = state.frontierUnits.count {
                    it.unitType.equals("PACK", ignoreCase = true) || it.unitLabel.startsWith("Pack", ignoreCase = true)
                }
                PhotographicStageCard(
                    photoResId = R.drawable.photo_frontier_ridge,
                    eyebrow = "Organization 1 • Cub Scouts (Frontier Packs)",
                    title = "Cub Scout Events & Pack Operations",
                    subtitle = "Cub Fall Event • District Pinewood Derby • Cub Spring Regatta, Rocket & Fishing • SAFE & Range",
                    stats = listOf(
                        "Cub Events" to "${cubActs.size}",
                        "Frontier Packs" to "$packsCount",
                        "Pinewood Cars" to "${state.derbyAndCheckIn.carsPassedInspection}",
                        "Spring Entries" to "${state.cubSpringDerby.entries.size}",
                    ),
                )

                OrganizationSubPillBar(
                    items = listOf(
                        "EVENTS" to "Events & Packs",
                        "SAFE_RANGE" to "SAFE, Range & Marshal",
                        "FIELD_MESH" to "P2P Mesh, Audit & Placards",
                        "GATE_DESK" to "Gate, Cash & Certs",
                        "PINEWOOD" to "Pinewood & Pit Queue",
                        "SPRING" to "Spring Regatta / Rocket",
                        "ROTATIONS" to "Den Rotations",
                        "CUSTOM_COMP" to "Custom Scorecard",
                    ),
                    selectedKey = cubSub,
                    onSelect = { cubSub = it },
                )

                when (cubSub) {
                    "SAFE_RANGE" -> {
                        V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                        V1100SafeAndRangePreflightCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100ShootingSportsThroughputCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                        )
                        V1100EapAndEmsGateCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100SiteCapacityMatrixCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100ShelterAccountabilityRollCallCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            isWeatherHoldActive = activeWeatherHold != null,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "FIELD_MESH" -> {
                        V1200NearbyMeshSyncCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200ChiefJudgeAuditAndTieBreakerCard(
                            state = state,
                            defaultScope = ChiefJudgeAuditScope.CUSTOM_COMPETITION,
                            onShowToast = onShowToast,
                        )
                        V1200WeatherproofStationPlacardsCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onShowToast = onShowToast,
                        )
                        V1200SupplyBurnRateLogCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "GATE_DESK" -> {
                        V1000CsvDeltaAndUnitCertificatesCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1000GateDepositAndTransmittalCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1000CommissaryShoppingScalerCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "PINEWOOD" -> {
                        V1200DerbyPitRepairQueueCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        DerbyAndCheckInSection(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "SPRING" -> V700CubSpringScorerCard(
                        state = state,
                        onUpdateState = onUpdateState,
                        onShowToast = onShowToast,
                    )
                    "ROTATIONS" -> {
                        StationRotationSection(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200WeatherproofStationPlacardsCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onShowToast = onShowToast,
                        )
                    }
                    "CUSTOM_COMP" -> {
                        V800CustomCompetitionCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200ChiefJudgeAuditAndTieBreakerCard(
                            state = state,
                            defaultScope = ChiefJudgeAuditScope.CUSTOM_COMPETITION,
                            onShowToast = onShowToast,
                        )
                    }
                    else -> {
                        V900LiveNwsVenueWeatherCard(
                            state = state,
                            trackScope = ActivityTrack.CUB_SCOUTS,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        ActivitiesTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            focusedActivityId = focusedActivityId,
                            onSelectActivity = onSelectActivity,
                            organizationScope = "CUB_SCOUTS",
                        )
                    }
                }
            }

            // =========================================================================
            // 2. SCOUTS BSA (FRONTIER TROOPS)
            // =========================================================================
            OrganizationSectionId.SCOUTS_BSA -> {
                val bsaActs = yearActivities.filter { it.track == ActivityTrack.SCOUTS_BSA }
                val troopsCount = state.frontierUnits.count {
                    it.unitType.equals("TROOP", ignoreCase = true) || it.unitLabel.startsWith("Troop", ignoreCase = true)
                }
                PhotographicStageCard(
                    photoResId = R.drawable.photo_klondike_sled,
                    eyebrow = "Organization 2 • Scouts BSA (Frontier Troops)",
                    title = "Troop Events, First Aid & Klondike",
                    subtitle = "Fall First Aid Meet • Klondike & Orienteering • Zero-Signal P2P Mesh • Chief Judge Spread Audit",
                    stats = listOf(
                        "Troop Events" to "${bsaActs.size}",
                        "Frontier Troops" to "$troopsCount",
                        "1st Aid Patrols" to "${multiStandings.size}",
                        "Klondike Patrols" to "${state.klondikeDerby.patrolRuns.size}",
                    ),
                )

                OrganizationSubPillBar(
                    items = listOf(
                        "EVENTS" to "Events & Troops",
                        "SAFE_RANGE" to "SAFE, Range & Campsites",
                        "FIELD_MESH" to "P2P Mesh, Trail & Placards",
                        "GATE_DESK" to "Gate, Commissary & Certs",
                        "FIRST_AID" to "First Aid & Chief Audit",
                        "KLONDIKE" to "Klondike & Orienteering",
                        "CUSTOM_COMP" to "Custom Scorecard",
                    ),
                    selectedKey = bsaSub,
                    onSelect = { bsaSub = it },
                )

                when (bsaSub) {
                    "SAFE_RANGE" -> {
                        V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                        V1100SafeAndRangePreflightCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100ShootingSportsThroughputCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                        )
                        V1100SiteCapacityMatrixCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100EapAndEmsGateCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100ShelterAccountabilityRollCallCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            isWeatherHoldActive = activeWeatherHold != null,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "FIELD_MESH" -> {
                        V1200NearbyMeshSyncCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200ChiefJudgeAuditAndTieBreakerCard(
                            state = state,
                            defaultScope = ChiefJudgeAuditScope.FIRST_AID_MEET,
                            onShowToast = onShowToast,
                        )
                        V1200TimedOrienteeringGridCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200WeatherproofStationPlacardsCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onShowToast = onShowToast,
                        )
                        V1200SupplyBurnRateLogCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "GATE_DESK" -> {
                        V1000CsvDeltaAndUnitCertificatesCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1000CommissaryShoppingScalerCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1000GateDepositAndTransmittalCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "FIRST_AID" -> {
                        FirstAidJudgeSection(
                            state = state,
                            stopwatchRunning = stopwatchRunning,
                            remainingSec = remainingSec,
                            multiStandings = multiStandings,
                            onToggleRun = { stopwatchRunning = !stopwatchRunning },
                            onResetClock = { newDur ->
                                stopwatchRunning = false
                                remainingSec = newDur
                                EventTimerNotificationHelper.cancelFirstAidProblemCountdown(context)
                            },
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200ChiefJudgeAuditAndTieBreakerCard(
                            state = state,
                            defaultScope = ChiefJudgeAuditScope.FIRST_AID_MEET,
                            onShowToast = onShowToast,
                        )
                    }
                    "KLONDIKE" -> {
                        V700KlondikeScorerCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200TimedOrienteeringGridCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200ChiefJudgeAuditAndTieBreakerCard(
                            state = state,
                            defaultScope = ChiefJudgeAuditScope.KLONDIKE_DERBY,
                            onShowToast = onShowToast,
                        )
                    }
                    "CUSTOM_COMP" -> {
                        V800CustomCompetitionCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200ChiefJudgeAuditAndTieBreakerCard(
                            state = state,
                            defaultScope = ChiefJudgeAuditScope.CUSTOM_COMPETITION,
                            onShowToast = onShowToast,
                        )
                    }
                    else -> {
                        V900LiveNwsVenueWeatherCard(
                            state = state,
                            trackScope = ActivityTrack.SCOUTS_BSA,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        ActivitiesTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            focusedActivityId = focusedActivityId,
                            onSelectActivity = onSelectActivity,
                            organizationScope = "SCOUTS_BSA",
                        )
                    }
                }
            }

            // =========================================================================
            // 3. DISTRICT DAY CAMP
            // =========================================================================
            OrganizationSectionId.DAY_CAMP -> {
                val dcFilled = state.dayCampSupport.sumOf { it.filledCount }
                val dcNeeded = state.dayCampSupport.sumOf { it.neededCount.coerceAtLeast(1) }
                val dcTeam = state.teamMembers.count { it.focusTrack == ActivityTrack.DAY_CAMP }
                val periodsCount = V400CommandSuite.generateStationRotationGrid(state.rotationConfig).size

                PhotographicStageCard(
                    photoResId = R.drawable.photo_trail_bridge,
                    eyebrow = "Organization 3 • Frontier District Day Camp",
                    title = "Day Camp Supplemental Support",
                    subtitle = "Archery/BB/Slingshot Range Throughput • P2P Mesh • Station QR Placards & Supply Burn-Rate",
                    stats = listOf(
                        "Roles Filled" to "$dcFilled/$dcNeeded",
                        "Day Camp Team" to "$dcTeam",
                        "Bell Periods" to "$periodsCount",
                        "Cycle" to "${state.selectedCycleYear}",
                    ),
                )

                OrganizationSubPillBar(
                    items = listOf(
                        "CAMP_ROLES" to "Camp Playbook & Roles",
                        "SAFE_RANGE" to "Range, SAFE & EAP",
                        "FIELD_MESH" to "P2P Mesh, Trail & Burn",
                        "GATE_DESK" to "CSV, Snacks & Certs",
                        "BELL_SCHEDULE" to "Bell & QR Placards",
                        "CUSTOM_COMP" to "Custom Scorecard",
                    ),
                    selectedKey = dayCampSub,
                    onSelect = { dayCampSub = it },
                )

                when (dayCampSub) {
                    "SAFE_RANGE" -> {
                        V1100ShootingSportsThroughputCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                        )
                        V1100SafeAndRangePreflightCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100EapAndEmsGateCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100ShelterAccountabilityRollCallCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            isWeatherHoldActive = activeWeatherHold != null,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                    }
                    "FIELD_MESH" -> {
                        V1200NearbyMeshSyncCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200TimedOrienteeringGridCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200SupplyBurnRateLogCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "GATE_DESK" -> {
                        V1000CsvDeltaAndUnitCertificatesCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1000CommissaryShoppingScalerCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "BELL_SCHEDULE" -> {
                        StationRotationSection(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200WeatherproofStationPlacardsCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onShowToast = onShowToast,
                        )
                    }
                    "CUSTOM_COMP" -> V800CustomCompetitionCard(
                        state = state,
                        trackScope = ActivityTrack.DAY_CAMP,
                        onUpdateState = onUpdateState,
                        onShowToast = onShowToast,
                    )
                    else -> {
                        V900LiveNwsVenueWeatherCard(
                            state = state,
                            trackScope = ActivityTrack.DAY_CAMP,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        ActivitiesTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            focusedActivityId = focusedActivityId,
                            onSelectActivity = onSelectActivity,
                            organizationScope = "DAY_CAMP",
                        )
                        DayCampOpsSection(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                }
            }

            // =========================================================================
            // 4. FRONTIER DISTRICT COMMITTEE & SUPPORT TEAM
            // =========================================================================
            OrganizationSectionId.FRONTIER_DISTRICT -> {
                val districtChairsCount = state.leadershipContacts.count {
                    it.relationship.contains("Frontier", ignoreCase = true)
                }
                val rtSchedule = remember { V500CommandSuite.computeRoundtableSchedule() }
                val confirmedTeam = state.teamMembers.count {
                    it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
                }
                val activeLoansCount = state.gearLoans.count { !it.isReturned }

                PhotographicStageCard(
                    photoResId = R.drawable.photo_trail_bridge,
                    eyebrow = "Organization 4 • Frontier District Committee & Team",
                    title = "Frontier District Command & Support Team",
                    subtitle = "Key 3 & Chairs • Zero-Signal P2P Mesh • Live Board & Shelter Roll-Call • Tote & Supply Burn Radar",
                    stats = listOf(
                        "District Chairs" to "$districtChairsCount",
                        "Support Team" to "$confirmedTeam/${state.teamMembers.size}",
                        "Next 2nd-Wed RT" to "${rtSchedule.nextDate}",
                        "Gear Out" to "$activeLoansCount",
                    ),
                )

                OrganizationSubPillBar(
                    items = listOf(
                        "COMMITTEE" to "Committee, Voice & RT",
                        "SUPPORT_TEAM" to "Volunteer QR & Team",
                        "LIVE_BOARD" to "P2P Mesh, Live Board & Marshal",
                        "VENUES_TOTES" to "Venues, Totes & Supply Burn",
                    ),
                    selectedKey = districtSub,
                    onSelect = { districtSub = it },
                )

                when (districtSub) {
                    "SUPPORT_TEAM" -> {
                        V1000SupportTeamChannelBlastCard(
                            state = state,
                            onShowToast = onShowToast,
                        )
                        TeamTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            openAddMemberOnLaunch = openAddMemberOnLaunch,
                            onConsumeAddMemberLaunch = onConsumeAddMemberLaunch,
                            organizationScope = "SUPPORT_TEAM",
                        )
                    }
                    "LIVE_BOARD" -> {
                        V1200NearbyMeshSyncCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                        V1200WeatherproofStationPlacardsCard(
                            state = state,
                            onShowToast = onShowToast,
                        )
                        V1100ShelterAccountabilityRollCallCard(
                            state = state,
                            isWeatherHoldActive = activeWeatherHold != null,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100SiteCapacityMatrixCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1000SupportTeamChannelBlastCard(
                            state = state,
                            onShowToast = onShowToast,
                        )
                        V700TacticalDispatchCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        AmbassadorPromoSection(
                            state = state,
                            activities = yearActivities,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V800LostAndFoundBoardCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V700FrontierFieldhouseSyncCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "VENUES_TOTES" -> {
                        V1100GearToteExpirationRadarCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1200SupplyBurnRateLogCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100EapAndEmsGateCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        ActivitiesTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            focusedActivityId = focusedActivityId,
                            onSelectActivity = onSelectActivity,
                            organizationScope = "VENUES_ONLY",
                        )
                        GearTotesSection(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V800GearLoanTrackerCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    else -> {
                        V900RoundtableProjectorModeCard(
                            state = state,
                            onShowToast = onShowToast,
                        )
                        V1000PerOrgCalendarRoutingCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V900ProactiveAlertsAndDeadlinesCard(
                            state = state,
                            onShowToast = onShowToast,
                        )
                        V800VoiceFieldMemoAndBriefingCard(
                            state = state,
                            activeOrgSection = activeOrg,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        TeamTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            organizationScope = "DISTRICT_COMMITTEE",
                        )
                        MeetingsAndReportsTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            organizationScope = "DISTRICT_ROUNDTABLE",
                        )
                    }
                }
            }

            // =========================================================================
            // 5. HAWK MOUNTAIN COUNCIL & BEAVER FAMILY SERVICE CENTER
            // =========================================================================
            else -> {
                val councilStaffCount = state.leadershipContacts.count {
                    it.relationship.contains("Beaver", ignoreCase = true) ||
                        it.relationship.contains("Council", ignoreCase = true) ||
                        it.phone.contains("926-3406")
                }
                val districtActs = yearActivities.filter { it.track != ActivityTrack.DAY_CAMP }
                val lockedCount = districtActs.count { it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED }
                val totalExpenses = state.expenseLedger.sumOf { it.amount }
                val totalExpFmt = "$%.0f".format(totalExpenses)
                val openActions = state.actionItems.count { !it.done }

                PhotographicStageCard(
                    photoResId = R.drawable.photo_compass_topo,
                    eyebrow = "Organization 5 • Hawk Mountain Council & Beaver Center",
                    title = "Council Staff, 18m Locks, COI, SAFE & Accounting",
                    subtitle = "5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • SAFE/Program (ext. 1225/1233) • Shop (ext. 1210) • Acct (ext. 1212)",
                    stats = listOf(
                        "Beaver Staff" to "$councilStaffCount",
                        "18m Locks" to "$lockedCount/${districtActs.size}",
                        "Receipts" to totalExpFmt,
                        "Open Actions" to "$openActions",
                    ),
                )

                OrganizationSubPillBar(
                    items = listOf(
                        "BEAVER_STAFF" to "Staff, COI, SAFE & EAP",
                        "HORIZON_18M" to "18m Date Locks",
                        "SHOP_ACCOUNTING" to "Scout Shop, Burn & Accounting",
                        "BINDER_MEETINGS" to "Master Binder & Meetings",
                    ),
                    selectedKey = councilSub,
                    onSelect = { councilSub = it },
                )

                when (councilSub) {
                    "HORIZON_18M" -> {
                        V1000PerOrgCalendarRoutingCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V900ProactiveAlertsAndDeadlinesCard(
                            state = state,
                            onShowToast = onShowToast,
                        )
                        ActivitiesTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            focusedActivityId = focusedActivityId,
                            onSelectActivity = onSelectActivity,
                            organizationScope = "COUNCIL_HORIZON",
                        )
                        V800FacilityAndCoiPacketCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                    }
                    "SHOP_ACCOUNTING" -> {
                        V1200SupplyBurnRateLogCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1000GateDepositAndTransmittalCard(
                            state = state,
                            trackScope = null,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V900SheetsAndBackupVaultCard(
                            state = state,
                            snapshots = snapshots,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            onSaveSnapshot = onSaveSnapshot,
                            onRestoreSnapshot = onRestoreSnapshot,
                            onShowToast = onShowToast,
                        )
                        ActivitiesTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            focusedActivityId = focusedActivityId,
                            onSelectActivity = onSelectActivity,
                            organizationScope = "COUNCIL_PROCUREMENT",
                        )
                    }
                    "BINDER_MEETINGS" -> {
                        V900SheetsAndBackupVaultCard(
                            state = state,
                            snapshots = snapshots,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            onSaveSnapshot = onSaveSnapshot,
                            onRestoreSnapshot = onRestoreSnapshot,
                            onShowToast = onShowToast,
                        )
                        MeetingsAndReportsTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            organizationScope = "COUNCIL_REPORTS",
                        )
                    }
                    else -> {
                        V800QuickCommsDispatchCard(
                            state = state,
                            onShowToast = onShowToast,
                        )
                        V1100SafeAndRangePreflightCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V1100EapAndEmsGateCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        V800FacilityAndCoiPacketCard(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                        )
                        TeamTab(
                            state = state,
                            onUpdateState = onUpdateState,
                            onShowToast = onShowToast,
                            organizationScope = "BEAVER_COUNCIL_STAFF",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OrganizationSubPillBar(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (key, label) ->
            FilterChip(
                selected = selectedKey == key,
                onClick = { onSelect(key) },
                label = {
                    Text(
                        text = label,
                        fontWeight = if (selectedKey == key) FontWeight.ExtraBold else FontWeight.SemiBold,
                    )
                },
            )
        }
    }
}
