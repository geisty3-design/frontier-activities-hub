package com.chadgeist.frontieractivities.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.data.SnapshotSlot
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.PhotographicStageCard
import com.chadgeist.frontieractivities.ui.theme.Copper400
import com.chadgeist.frontieractivities.ui.theme.EmeraldAccent
import com.chadgeist.frontieractivities.util.*
import kotlinx.coroutines.delay

object OrganizationSectionId {
    const val CUB_SCOUTS = "CUB_SCOUTS"
    const val SCOUTS_BSA = "SCOUTS_BSA"
    const val DAY_CAMP = "DAY_CAMP"
    const val FRONTIER_DISTRICT = "FRONTIER_DISTRICT"
    const val HAWK_MOUNTAIN_COUNCIL = "HAWK_MOUNTAIN_COUNCIL"
}

object EventLifecycleStage {
    const val PLAN = "PLAN"
    const val SAFETY = "SAFETY"
    const val LIVE = "LIVE"
    const val CLOSEOUT = "CLOSEOUT"

    val orderedStages: List<Pair<String, String>> = listOf(
        PLAN to "1. Plan & Schedule",
        SAFETY to "2. Safety & Setup",
        LIVE to "3. Live Ops & Scoring",
        CLOSEOUT to "4. Closeout & Restock",
    )
}

/**
 * Unified 5-Organization × 4-Lifecycle-Stage Workspace Host with 1-Open-At-A-Time Accordions.
 * Every organization uses the exact same 4 predictable event-lifecycle stages:
 *   1. Plan & Schedule
 *   2. Safety & Setup
 *   3. Live Ops & Scoring
 *   4. Closeout & Restock
 * Inside each stage, tools render as clean 1-line expandable accordion cards (strictly 1 open at a time).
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
    themeMode: String = "ridge",
    winterGloveMode: Boolean = false,
    onCycleThemeMode: () -> Unit = {},
    onSelectThemeMode: (String) -> Unit = {},
    onToggleWinterGloveMode: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current

    val stageByOrg = remember {
        mutableStateMapOf(
            OrganizationSectionId.CUB_SCOUTS to EventLifecycleStage.PLAN,
            OrganizationSectionId.SCOUTS_BSA to EventLifecycleStage.PLAN,
            OrganizationSectionId.DAY_CAMP to EventLifecycleStage.PLAN,
            OrganizationSectionId.FRONTIER_DISTRICT to EventLifecycleStage.PLAN,
            OrganizationSectionId.HAWK_MOUNTAIN_COUNCIL to EventLifecycleStage.PLAN,
        )
    }

    // Tracks the single currently expanded accordion card ID per (Org + Lifecycle Stage).
    // Stage 1 defaults to showing the primary Events / Directory workspace immediately;
    // Stages 2–4 start cleanly collapsed so all tools fit on one screen with zero clutter.
    val openCardByStage = remember {
        mutableStateMapOf(
            "${OrganizationSectionId.CUB_SCOUTS}::${EventLifecycleStage.PLAN}" to "cub-events",
            "${OrganizationSectionId.SCOUTS_BSA}::${EventLifecycleStage.PLAN}" to "bsa-events",
            "${OrganizationSectionId.DAY_CAMP}::${EventLifecycleStage.PLAN}" to "camp-events",
            "${OrganizationSectionId.FRONTIER_DISTRICT}::${EventLifecycleStage.PLAN}" to "dist-committee",
            "${OrganizationSectionId.HAWK_MOUNTAIN_COUNCIL}::${EventLifecycleStage.PLAN}" to "hmc-staff",
        )
    }

    val activeStage = stageByOrg[activeOrg] ?: EventLifecycleStage.PLAN
    val stageSlotKey = "$activeOrg::$activeStage"
    val openCardKey = openCardByStage[stageSlotKey].orEmpty()

    fun toggleCard(cardId: String) {
        openCardByStage[stageSlotKey] = if (openCardByStage[stageSlotKey] == cardId) "" else cardId
    }

    // Map deep-links from Global Search, Launcher Shortcuts, Widgets & NFC tags to (Stage, Card)
    LaunchedEffect(activeOrg, requestedSubSection) {
        val target = requestedSubSection ?: return@LaunchedEffect
        val (mappedStage, mappedCard) = when (target) {
            EventLifecycleStage.PLAN -> EventLifecycleStage.PLAN to null
            EventLifecycleStage.SAFETY -> EventLifecycleStage.SAFETY to null
            EventLifecycleStage.LIVE -> EventLifecycleStage.LIVE to null
            EventLifecycleStage.CLOSEOUT -> EventLifecycleStage.CLOSEOUT to null
            "EVENTS" -> EventLifecycleStage.PLAN to when (activeOrg) {
                OrganizationSectionId.SCOUTS_BSA -> "bsa-events"
                OrganizationSectionId.DAY_CAMP -> "camp-events"
                else -> "cub-events"
            }
            "CAMP_ROLES" -> EventLifecycleStage.PLAN to "camp-roles"
            "COMMITTEE" -> EventLifecycleStage.PLAN to "dist-committee"
            "SUPPORT_TEAM" -> EventLifecycleStage.PLAN to "dist-team"
            "BEAVER_STAFF" -> EventLifecycleStage.PLAN to "hmc-staff"
            "HORIZON_18M" -> EventLifecycleStage.PLAN to "hmc-horizon"
            "SAFE_RANGE" -> EventLifecycleStage.SAFETY to when (activeOrg) {
                OrganizationSectionId.SCOUTS_BSA -> "bsa-safe"
                OrganizationSectionId.DAY_CAMP -> "camp-safe"
                else -> "cub-safe"
            }
            "PINEWOOD" -> EventLifecycleStage.LIVE to "cub-derby"
            "FIRST_AID" -> EventLifecycleStage.LIVE to "bsa-first-aid"
            "KLONDIKE" -> EventLifecycleStage.LIVE to "bsa-klondike"
            "LIVE_BOARD" -> EventLifecycleStage.LIVE to "dist-live-board"
            "VENUES_TOTES" -> EventLifecycleStage.CLOSEOUT to "dist-totes"
            "TRAILER_LOAD" -> EventLifecycleStage.SAFETY to "dist-load-plan"
            "SHOP_ACCOUNTING" -> EventLifecycleStage.CLOSEOUT to "hmc-procurement"
            "BINDER_MEETINGS" -> EventLifecycleStage.CLOSEOUT to "hmc-binder"
            else -> EventLifecycleStage.PLAN to null
        }
        stageByOrg[activeOrg] = mappedStage
        if (mappedCard != null) {
            openCardByStage["$activeOrg::$mappedStage"] = mappedCard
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        V1900LiveCommandPillBanner(
            state = state,
            onUpdateState = onUpdateState,
            onShowToast = onShowToast,
        )

        if (activeWeatherHold != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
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

        V2000AdaptiveHqWarRoomContainer(
            state = state,
            onUpdateState = onUpdateState,
            onShowToast = onShowToast,
        ) {
        when (activeOrg) {
            // =========================================================================
            // 1. CUB SCOUTS (FRONTIER PACKS)
            // =========================================================================
            OrganizationSectionId.CUB_SCOUTS -> {
                val cubActs = yearActivities.filter { it.track == ActivityTrack.CUB_SCOUTS }
                val packsCount = state.frontierUnits.count {
                    it.unitType.equals("PACK", ignoreCase = true) || it.unitLabel.startsWith("Pack", ignoreCase = true)
                }
                val pitActive = state.derbyPitQueue.count { it.status != DerbyPitStatus.PASSED_INSPECTION }
                val rotPeriods = V400CommandSuite.generateStationRotationGrid(state.rotationConfig).size

                PhotographicStageCard(
                    photoResId = R.drawable.photo_frontier_ridge,
                    eyebrow = "Cub Scouts • Frontier Packs",
                    title = "Cub Scout Events & Pack Operations",
                    subtitle = "Organized by Event Stage: Plan • Safety & Setup • Live Race/Event Ops • Closeout",
                    stats = listOf(
                        "Cub Events" to "${cubActs.size}",
                        "Frontier Packs" to "$packsCount",
                        "Pinewood Cars" to "${state.derbyAndCheckIn.derbyCars.size}",
                        "Spring Craft" to "${state.cubSpringDerby.entries.size}",
                    ),
                )

                LifecycleStageGridBar(
                    selectedStage = activeStage,
                    onSelectStage = { stageByOrg[activeOrg] = it },
                )

                when (activeStage) {
                    EventLifecycleStage.PLAN -> {
                        LifecycleAccordionCard(
                            cardId = "cub-events",
                            title = "📅 Cub Events, Budget Simulator & Packs Roster",
                            subtitle = "Add or sync Cub events, run break-even turnout math & track Frontier Packs",
                            badge = "${cubActs.size} Events • $packsCount Packs",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            ActivitiesTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                                focusedActivityId = focusedActivityId,
                                onSelectActivity = onSelectActivity,
                                organizationScope = "CUB_SCOUTS",
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-ai-copilot",
                            title = "🤖 Hybrid On-Device Cub Event & Derby Co-Pilot",
                            subtitle = "Zero-PII Cub themes, 100-pt station rubrics, tote plans & zero-deficit fee audits",
                            badge = "Zero-PII AI",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900HybridAiCoPilotCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-commissary",
                            title = "🛒 Cracker-Barrel & Pack Commissary Scaler",
                            subtitle = "Auto-scales snacks, hydration, ice, coolers & allergy-safe substitutes",
                            badge = "Headcount Scaler",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000CommissaryShoppingScalerCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-guide",
                            title = "📖 2-Page Unit Leader & Parent Event Guide PDF",
                            subtitle = "Compiles venue GPS, fee deadlines, packing list, schedule & Registration QR",
                            badge = "2-Page PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300TwoPageLeaderGuideCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-midway",
                            title = "🏫 Cub Adventure Midway Classroom Matrix",
                            subtitle = "Room capacities, YPT/CBC leads & aggregate Pack seat blocks (Dudley Snyder)",
                            badge = "${state.midwayClassrooms.count { it.track == ActivityTrack.CUB_SCOUTS }} Classes",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820MidwayClassroomMatrixCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-advancement",
                            title = "🎖️ Cub Adventure & Requirement Tagging",
                            subtitle = "Tag fulfilled Cub Adventures with Advancement Chair Dudley Edward Snyder",
                            badge = "${cubActs.sumOf { it.advancementTags.size }} Tagged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300AdvancementTaggingCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-crossover",
                            title = "🌉 Webelos / AOL Crossover Camporee Bridge",
                            subtitle = "Pair Pack dens with Host Troops for Camporees & First Aid visits (ext. 1221)",
                            badge = "${state.crossoverBridges.size} Pairings",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300WebelosCrossoverBridgeCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-federation-portal",
                            title = "🌐 Zero-PII Pack Family Micro-Site & Council Championship Split",
                            subtitle = "Publish ?portal= QR (countdown, parking, packing, Top-5 Derby standings) & Black Rock (1217) split",
                            badge = if (state.councilFederation.portalPublished) "🌐 LIVE" else "Micro-Site",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000CouncilFederationAndMicroSiteCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.SAFETY -> {
                        LifecycleAccordionCard(
                            cardId = "cub-dress-rehearsal",
                            title = "🛫 48-Hour Derby / Cub Event Dress Rehearsal (25-Pt Audit)",
                            subtitle = "Automated GO/HOLD readiness check across 18m lock, SAFE, 5.00oz scale, shelter & fee",
                            badge = "Flight PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900DressRehearsalSimulatorCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                focusedActivityId = focusedActivityId,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-access-pa",
                            title = "🌎 Bilingual Family Guide (EN/ES), PA Soundboard & 14pt Print",
                            subtitle = "Dual-language packing guide (ext. 1224), adaptive/quiet zones, Bluetooth PA & WCAG AAA 14pt PDFs",
                            badge = if (state.accessibilityAndCockpit.largePrintPdfEnabled) "14pt AAA" else "EN + ES PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940CampTruckCockpitBilingualAndAccessCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-trail-map",
                            title = "🗺️ Offline GeoJSON / GPX Camp & Midway Map",
                            subtitle = "Zero-bar vector map, 11.5°W compass bearings, Watch 4 Wayfinder & Landscape PDF",
                            badge = "${state.offlineTrailMap.waypoints.size} Pins",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900OfflineVectorTrailMapCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-weather",
                            title = "🌤️ Live NWS Venue Weather & GTSS Radar",
                            subtitle = "Real-time hourly forecast, wind-chill, heat-index & lightning hold guidance",
                            badge = "NWS GPS",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V900LiveNwsVenueWeatherCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-safe",
                            title = "🛡️ SAFE & Shooting Sports Pre-Flight Checklist",
                            subtitle = "Archery, BB, Slingshot, Two-Deep & Parking sign-offs + Compliance PDF",
                            badge = "${state.safeRangeSignOffs.size} Signed",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100SafeAndRangePreflightCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-range-ratio",
                            title = "🏹 Cub 1:8 Rangemaster Ratio & Bay Throughput",
                            subtitle = "Calculates required Rangemasters, firing bays & hourly Cub throughput",
                            badge = "1:8 Ratio",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100ShootingSportsThroughputCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-eap",
                            title = "🚑 1-Page Laminated Emergency Action Plan (EAP)",
                            subtitle = "WGS84 GPS coordinates, 911 EMS Gate-Drop, Ch 3 Medical & nearest ER PDF",
                            badge = "Printable PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100EapAndEmsGateCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-capacity",
                            title = "⛺ Pavilion, Campsite & Pit-Table Assignments",
                            subtitle = "Assign Packs to pavilions or gym pit tables with live capacity guardrails",
                            badge = "${state.siteCapacityZones.size} Zones",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100SiteCapacityMatrixCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-rotations",
                            title = "🔔 Den & Pack Station Bell Rotation Matrix",
                            subtitle = "Zero-collision cyclic station schedule with PA bell callouts",
                            badge = "$rotPeriods Periods",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            StationRotationSection(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-placards",
                            title = "🪧 Weatherproof Station Placards & QR Door-Signs",
                            subtitle = "Batch-print 8.5\"×11\" station signs with Giant #, radio channel & vector QR",
                            badge = "8.5×11 PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200WeatherproofStationPlacardsCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.LIVE -> {
                        LifecycleAccordionCard(
                            cardId = "cub-hq-room",
                            title = "📡 Multi-Device Derby & Gate HQ Room (Cloud + Hotspot LAN)",
                            subtitle = "<300ms live sync across Gate Check-In, 5.00oz Inspection Scale, Pit Table & Gym-TV",
                            badge = if (state.hqCommandRoom.isLive) state.hqCommandRoom.roomCode.ifBlank { "LIVE" } else "2–12 Devices",
                            isHighlighted = state.hqCommandRoom.isLive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900MultiDeviceHqRoomCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-live-pill",
                            title = "💊 Android 16 Lock-Screen Derby & Rotation Command Pill",
                            subtitle = "Promoted lock-screen countdown with 1-tap Next Block & PA Bell",
                            badge = if (state.liveCommandPill.isActive) "LIVE" else "Lock Screen",
                            isHighlighted = state.liveCommandPill.isActive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900LiveCommandPillControlCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-timer-ballot",
                            title = "⚡ Electronic Track Timer, People's Choice QR & Awards Reveal",
                            subtitle = "MicroWizard/FastTrack 0.001s + Scale MPH, Lane-Bias Monitor, Spectator QR Ballot & Speed Cards PDF",
                            badge = state.trackTimerAndBallot.ballotCode.ifBlank { "Scale MPH" },
                            isHighlighted = state.trackTimerAndBallot.ballotIsOpen,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940TrackTimerBallotAndShowrunnerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-qr-express",
                            title = "📷 Express QR Gate, Gate Passes & 30-Up Car Stickers",
                            subtitle = "<1s camera check-in for Unit Gate Passes, Avery 5160 Car # QR tags & totes",
                            badge = "QR Express",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1810ExpressQrGateAndAvery5160Card(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                includeAvery5160Tags = true,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-derby",
                            title = "🏎️ Pinewood Derby 4-Lane Heats & Gate Check-In",
                            subtitle = "Perfect-N 4-lane heat generator, electronic timer parser & PA announcer",
                            badge = "${state.derbyAndCheckIn.derbyCars.size} Cars",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            DerbyAndCheckInSection(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-pit",
                            title = "🔧 Pinewood Derby Pit-Repair & Re-Weigh Queue",
                            subtitle = "Track >5.00 oz / clearance fixes by Car # only (Zero Youth PII)",
                            badge = if (pitActive > 0) "$pitActive In Pit" else "Pit Clear ✓",
                            isHighlighted = pitActive > 0,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200DerbyPitRepairQueueCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-spring",
                            title = "⛵ Raingutter Regatta, Space Rocket & Fishing Scorer",
                            subtitle = "Double-elimination heat bracket & altitude/catch leaderboard (Zero PII)",
                            badge = "${state.cubSpringDerby.entries.size} Entries",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V700CubSpringScorerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-de-bracket",
                            title = "🏁 Double-Elimination Regatta & Space Lane Bracket",
                            subtitle = "Auto-advancing Win & Consolation heats, podium tracker & printable Bracket PDF",
                            badge = "${state.cubSpringDerby.matches.count { it.winnerCraft.isBlank() && it.craftB != "BYE" }} Active",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820DoubleEliminationBracketCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-fishing",
                            title = "🎣 Catch-and-Release Fishing Derby Ledger (ext. 1225)",
                            subtitle = "Log catches by Pack # & Bib # (0.25\" precision, Longest / Most / Variety)",
                            badge = "${state.fishingCatches.size} Caught",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820FishingDerbyCatchLedgerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-custom-comp",
                            title = "🏆 Custom Cub Competition Scorecard",
                            subtitle = "Custom 1–6 criteria rubric (Cake Bake, Lego Derby, STEM) + Gym-TV",
                            badge = "${state.customCompetitions.count { it.track == ActivityTrack.CUB_SCOUTS }} Rubrics",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V800CustomCompetitionCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-audit",
                            title = "⚖️ Chief Judge Score-Spread & Tie-Breaker Audit",
                            subtitle = "Flags ±8% harsh/lenient station outliers & resolves ties before awards",
                            badge = "Audit Ready",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200ChiefJudgeAuditAndTieBreakerCard(
                                state = state,
                                defaultScope = ChiefJudgeAuditScope.CUSTOM_COMPETITION,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-mesh",
                            title = "📡 Zero-Cell-Signal P2P Nearby Mesh Sync",
                            subtitle = "Beam scores, check-ins & pit queue directly phone-to-phone offline",
                            badge = "0-Bar P2P",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200NearbyMeshSyncCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-shelter",
                            title = "⚡ Severe-Weather Shelter Unit Roll-Call",
                            subtitle = "Check off every Pack's arrival at hard-topped shelter during holds",
                            badge = "${state.shelterRollCalls.count { it.accountedFor }}/${state.shelterRollCalls.size}",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100ShelterAccountabilityRollCallCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                isWeatherHoldActive = activeWeatherHold != null,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-marshal",
                            title = "📣 Field Marshal Strobe, Whistle & Floor Timer",
                            subtitle = "1-tap flashlight strobe, dual-tone referee whistle & rapid countdown",
                            badge = "Quick Tool",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                        }
                    }

                    else -> {
                        LifecycleAccordionCard(
                            cardId = "cub-certs",
                            title = "🎖️ Attendance CSV Diff & Pack Certificates",
                            subtitle = "Reconcile Friday-night CSV changes & batch-print landscape certificates",
                            badge = "Landscape PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000CsvDeltaAndUnitCertificatesCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-deposit",
                            title = "💵 Walk-In Cash/Check Deposit Transmittal",
                            subtitle = "Tally gate bills/checks & print Beaver Service Center deposit slip (ext. 1212)",
                            badge = "Accounting PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000GateDepositAndTransmittalCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-burn",
                            title = "📦 Station Supply Burn-Rate & Auto-Restock",
                            subtitle = "Log targets, kits, ribbons & cups used -> push restock to Victoria (ext. 1210)",
                            badge = "${state.supplyBurnLog.size} Logged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200SupplyBurnRateLogCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "cub-carryover",
                            title = "🏷️ Leftover Patch & Award Carryover Credit",
                            subtitle = "Track surplus patches, ribbons & trophies -> apply credit to Scout Shop orders",
                            badge = "${state.carryoverCredits.size} Credits",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400CarryoverCreditTrackerCard(
                                state = state,
                                trackScope = ActivityTrack.CUB_SCOUTS,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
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
                    eyebrow = "Scouts BSA • Frontier Troops",
                    title = "Troop Events, First Aid & Klondike",
                    subtitle = "Organized by Event Stage: Plan • Safety & Setup • Live Meet/Trail Ops • Closeout",
                    stats = listOf(
                        "Troop Events" to "${bsaActs.size}",
                        "Frontier Troops" to "$troopsCount",
                        "1st Aid Patrols" to "${multiStandings.size}",
                        "Klondike Patrols" to "${state.klondikeDerby.patrolRuns.size}",
                    ),
                )

                LifecycleStageGridBar(
                    selectedStage = activeStage,
                    onSelectStage = { stageByOrg[activeOrg] = it },
                )

                when (activeStage) {
                    EventLifecycleStage.PLAN -> {
                        LifecycleAccordionCard(
                            cardId = "bsa-events",
                            title = "📅 Troop Events, Budget Simulator & Troops Roster",
                            subtitle = "Manage Camporees, First Aid Meet & Klondike dates + Frontier Troop status",
                            badge = "${bsaActs.size} Events • $troopsCount Troops",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            ActivitiesTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                                focusedActivityId = focusedActivityId,
                                onSelectActivity = onSelectActivity,
                                organizationScope = "SCOUTS_BSA",
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-ai-copilot",
                            title = "🤖 Hybrid On-Device Camporee & First Aid Co-Pilot",
                            subtitle = "Zero-PII trauma/Yukon scenarios, 100-pt patrol rubrics, tote plans & zero-deficit audits",
                            badge = "Zero-PII AI",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900HybridAiCoPilotCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-cross-synergy",
                            title = "🏹 Kittatinny OA Lodge 2-Deep & Camporee Training Co-Scheduler",
                            subtitle = "OA Youth Mayor 2-Deep check, BALOO/IOLS/Rangemaster blocks & Commissioner Radar",
                            badge = "${state.crossCommitteeSynergy.oaYouthStaffBlocks.size} OA Crews",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940CrossCommitteeSynergyCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-commissary",
                            title = "🛒 Camporee & Klondike Commissary Scaler",
                            subtitle = "Bulk cracker-barrel quantities, hot broth/cocoa, water & allergy substitutes",
                            badge = "Headcount Scaler",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000CommissaryShoppingScalerCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-guide",
                            title = "📖 2-Page Scoutmaster & Patrol Leader Guide PDF",
                            subtitle = "Compiles venue GPS, fee deadlines, patrol packing list, schedule & QR",
                            badge = "2-Page PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300TwoPageLeaderGuideCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-midway",
                            title = "🏫 Merit Badge Midway Classroom Matrix",
                            subtitle = "Schedule rooms, counselor YPT/CBC clearances & Troop seat blocks (Dudley Snyder)",
                            badge = "${state.midwayClassrooms.count { it.track == ActivityTrack.SCOUTS_BSA }} Classes",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820MidwayClassroomMatrixCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-advancement",
                            title = "🎖️ Rank & Merit Badge Requirement Tagging",
                            subtitle = "Tag First Aid MB, Orienteering MB & Rank tie-ins with Dudley Edward Snyder",
                            badge = "${bsaActs.sumOf { it.advancementTags.size }} Tagged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300AdvancementTaggingCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-crossover",
                            title = "🌉 Webelos / AOL Host-Troop Camporee Bridge",
                            subtitle = "Coordinate Troop hosting for visiting Webelos & Arrow of Light dens (ext. 1221)",
                            badge = "${state.crossoverBridges.size} Pairings",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300WebelosCrossoverBridgeCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-federation-portal",
                            title = "🏛️ Joint-Camporee Federation Split & Zero-PII Patrol Micro-Site",
                            subtitle = "Frontier + Black Rock (1217) Yukon/sub-camp matrix, Council Cup & ?portal= QR micro-site",
                            badge = if (state.councilFederation.portalPublished) "🌐 LIVE" else "Federation",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000CouncilFederationAndMicroSiteCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.SAFETY -> {
                        LifecycleAccordionCard(
                            cardId = "bsa-dress-rehearsal",
                            title = "🛫 48-Hour Camporee / Meet Dress Rehearsal (25-Pt Audit)",
                            subtitle = "Automated GO/HOLD check across 18m lock, SAFE/NCAP, EMT post, trail map & totes",
                            badge = "Flight PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900DressRehearsalSimulatorCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                focusedActivityId = focusedActivityId,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-access-pa",
                            title = "🌎 Bilingual Family Guide (EN/ES), PA Soundboard & 14pt Print",
                            subtitle = "Dual-language welcome/packing PDF (ext. 1224), adaptive/quiet zones, Bluetooth PA & 14pt mode",
                            badge = if (state.accessibilityAndCockpit.largePrintPdfEnabled) "14pt AAA" else "EN + ES PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940CampTruckCockpitBilingualAndAccessCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-trail-map",
                            title = "🗺️ Offline GeoJSON / GPX Klondike & Orienteering Trail Map",
                            subtitle = "Import/export .geojson & .gpx, 11.5°W magnetic compass bearings, Watch 4 Wayfinder & PDF",
                            badge = "${state.offlineTrailMap.waypoints.size} Pins",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900OfflineVectorTrailMapCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-weather",
                            title = "🌤️ Live NWS Camp Weather & Wind-Chill Radar",
                            subtitle = "Real-time NWS forecast, Klondike wind-chill & lightning hold guidance",
                            badge = "NWS GPS",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V900LiveNwsVenueWeatherCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-safe",
                            title = "🛡️ SAFE & Range Pre-Flight Compliance Vault",
                            subtitle = "Range, axe yard, campfire, Two-Deep & parking sign-offs + PDF",
                            badge = "${state.safeRangeSignOffs.size} Signed",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100SafeAndRangePreflightCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-ncap",
                            title = "🏕️ NCAP Short-Term Camp Readiness Vault (STCA_5YR)",
                            subtitle = "Written camp plans, Health Officer, range certs & ext. 1218 / 1225 authorization PDF",
                            badge = "${state.ncapReadiness.checkedStandardIds.size}/10 NCAP",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1830NcapShortTermCampVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-range-ratio",
                            title = "🏹 Shooting Sports Ratio & Bay Throughput",
                            subtitle = "Firing-line Rangemaster ratio & hourly Scout capacity calculator",
                            badge = "1:8 Ratio",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100ShootingSportsThroughputCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-campsites",
                            title = "⛺ HMSR Campsite & Patrol Zone Matrix",
                            subtitle = "Assign Troops to campsites & pavilions without exceeding bed/tent limits",
                            badge = "${state.siteCapacityZones.size} Sites",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100SiteCapacityMatrixCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-eap",
                            title = "🚑 1-Page Laminated Emergency Action Plan (EAP)",
                            subtitle = "Camp GPS, 911 EMS Gate-Drop, Ch 3 Medical & hospital routing PDF",
                            badge = "Printable PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100EapAndEmsGateCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-placards",
                            title = "🪧 Weatherproof Station & Town QR Door-Signs",
                            subtitle = "Print multi-page 8.5\"×11\" First Aid station or Klondike town QR signs",
                            badge = "8.5×11 PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200WeatherproofStationPlacardsCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.LIVE -> {
                        LifecycleAccordionCard(
                            cardId = "bsa-hq-room",
                            title = "📡 Multi-Device Meet & Camporee HQ Room (Cloud + Hotspot LAN)",
                            subtitle = "<300ms live sync across Gate, Station Judges, Yukon Towns, EMT & Gym-TV",
                            badge = if (state.hqCommandRoom.isLive) state.hqCommandRoom.roomCode.ifBlank { "LIVE" } else "2–12 Devices",
                            isHighlighted = state.hqCommandRoom.isLive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900MultiDeviceHqRoomCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-live-pill",
                            title = "💊 Android 16 Lock-Screen Meet & Rotation Command Pill",
                            subtitle = "Promoted lock-screen station countdown with 1-tap Next Block & PA Horn",
                            badge = if (state.liveCommandPill.isActive) "LIVE" else "Lock Screen",
                            isHighlighted = state.liveCommandPill.isActive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900LiveCommandPillControlCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-qr-express",
                            title = "📷 Express QR Gate & Tote Scanner + Gate-Pass Tickets",
                            subtitle = "<1s camera check-in for Troop Gate Passes, First Aid QRs & equipment totes",
                            badge = "QR Express",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1810ExpressQrGateAndAvery5160Card(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                includeAvery5160Tags = false,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-first-aid",
                            title = "🩹 First Aid Meet Judge Room & Patrol Scoring",
                            subtitle = "100-pt rubric, lock-screen problem countdown, QR merge & live judge room",
                            badge = "${multiStandings.size} Patrols",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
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
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-klondike",
                            title = "🛷 Klondike Derby Sled, 6 Towns & Sprint Scorer",
                            subtitle = "28-pt sled gear inspection, 6 town checkpoints, gold nuggets & sled sprint",
                            badge = "${state.klondikeDerby.patrolRuns.size} Sleds",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V700KlondikeScorerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-orienteering",
                            title = "🧭 Timed Orienteering Staggered-Start Grid",
                            subtitle = "2–10m staggered patrol launches, checkpoint bonuses & net trail standings",
                            badge = "${state.orienteeringRuns.size} Patrols",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200TimedOrienteeringGridCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-campfire",
                            title = "🔥 Evening Campfire Run-Order & Skit Screener",
                            subtitle = "Sequence flags, screened Troop skits/songs, OA call-outs & Watch 4 emcee cues",
                            badge = "${state.campfireProgram.size} Acts",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820CampfireRunOrderAndSkitScreenerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-fishing",
                            title = "🎣 Fishing Derby Catch-and-Release Ledger (ext. 1225)",
                            subtitle = "Log Troop catches by Bib # (0.25\" precision, Longest / Most / Species)",
                            badge = "${state.fishingCatches.size} Caught",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820FishingDerbyCatchLedgerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-custom-comp",
                            title = "🏆 Custom Patrol Competition Scorecard",
                            subtitle = "Custom rubric builder for Cast-Iron Cook-Off, Gateway Lashings, etc.",
                            badge = "${state.customCompetitions.count { it.track == ActivityTrack.SCOUTS_BSA }} Rubrics",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V800CustomCompetitionCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-audit",
                            title = "⚖️ Chief Judge Score-Spread & Tie-Breaker Audit",
                            subtitle = "Detects ±8% harsh/lenient station judges & explains tie-breakers",
                            badge = "Chief Judge",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200ChiefJudgeAuditAndTieBreakerCard(
                                state = state,
                                defaultScope = ChiefJudgeAuditScope.FIRST_AID_MEET,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-mesh",
                            title = "📡 Zero-Cell-Signal P2P Nearby Mesh Sync",
                            subtitle = "Beam First Aid, Klondike & Orienteering scores across HMSR with 0 bars",
                            badge = "0-Bar P2P",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200NearbyMeshSyncCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-shelter",
                            title = "⚡ Severe-Weather Shelter Troop Roll-Call",
                            subtitle = "Confirm every Troop's shelter headcount during lightning/storm holds",
                            badge = "${state.shelterRollCalls.count { it.accountedFor }}/${state.shelterRollCalls.size}",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100ShelterAccountabilityRollCallCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                isWeatherHoldActive = activeWeatherHold != null,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-marshal",
                            title = "📣 Field Marshal Night-Strobe, Whistle & Timer",
                            subtitle = "Camporee night torch/SOS strobe, dual-tone whistle & problem timer",
                            badge = "Quick Tool",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                        }
                    }

                    else -> {
                        LifecycleAccordionCard(
                            cardId = "bsa-conservation",
                            title = "🌲 Conservation & Good-Turn Service Impact Tracker",
                            subtitle = "Log trail feet, litter lbs, trees, food drive & print Good-Turn Service Certs",
                            badge = "${state.conservationLogs.sumOf { it.volunteerHours }}h",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820ConservationServiceImpactCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-certs",
                            title = "🎖️ Registration CSV Diff & Honor Streamer Certs",
                            subtitle = "Reconcile Friday-night Black Pug CSV & batch-print Troop streamer certificates",
                            badge = "Landscape PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000CsvDeltaAndUnitCertificatesCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-deposit",
                            title = "💵 Walk-In Cash/Check Deposit Transmittal",
                            subtitle = "Tally camporee walk-in fees & print Beaver Service Center slip (ext. 1212)",
                            badge = "Accounting PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000GateDepositAndTransmittalCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-burn",
                            title = "📦 Moulage & Station Supply Burn-Rate Log",
                            subtitle = "Track gauze, splints, targets & patches used -> push restock to ext. 1210",
                            badge = "${state.supplyBurnLog.size} Logged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200SupplyBurnRateLogCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "bsa-carryover",
                            title = "🏷️ Leftover Patch & Streamer Carryover Credit",
                            subtitle = "Track surplus patches & patrol streamers -> apply credit to Scout Shop orders",
                            badge = "${state.carryoverCredits.size} Credits",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400CarryoverCreditTrackerCard(
                                state = state,
                                trackScope = ActivityTrack.SCOUTS_BSA,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 3. DISTRICT DAY CAMP
            // =========================================================================
            OrganizationSectionId.DAY_CAMP -> {
                val dcFilled = state.dayCampSupport.sumOf { it.filledCount }
                val dcNeeded = state.dayCampSupport.sumOf { it.neededCount.coerceAtLeast(1) }
                val dcActs = yearActivities.filter { it.track == ActivityTrack.DAY_CAMP }
                val periodsCount = V400CommandSuite.generateStationRotationGrid(state.rotationConfig).size

                PhotographicStageCard(
                    photoResId = R.drawable.photo_trail_bridge,
                    eyebrow = "Frontier District Day Camp",
                    title = "Day Camp Supplemental Support",
                    subtitle = "Organized by Camp Stage: Plan & Staffing • Range & Safety • Live Camp Ops • Closeout",
                    stats = listOf(
                        "Camp Dates" to "${dcActs.size}",
                        "Roles Filled" to "$dcFilled/$dcNeeded",
                        "Bell Periods" to "$periodsCount",
                        "Cycle" to "${state.selectedCycleYear}",
                    ),
                )

                LifecycleStageGridBar(
                    selectedStage = activeStage,
                    onSelectStage = { stageByOrg[activeOrg] = it },
                )

                when (activeStage) {
                    EventLifecycleStage.PLAN -> {
                        LifecycleAccordionCard(
                            cardId = "camp-events",
                            title = "📅 Day Camp Dates & Activity Playbooks",
                            subtitle = "Schedule camp week dates, fee simulator & Google Calendar sync",
                            badge = "${dcActs.size} Dates",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            ActivitiesTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                                focusedActivityId = focusedActivityId,
                                onSelectActivity = onSelectActivity,
                                organizationScope = "DAY_CAMP",
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-ai-copilot",
                            title = "🤖 Hybrid On-Device Day Camp Co-Pilot",
                            subtitle = "Zero-PII daily camp themes, 100-pt station rubrics, tote plans & zero-deficit audits",
                            badge = "Zero-PII AI",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900HybridAiCoPilotCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-roles",
                            title = "🧢 Supplemental Support Staffing Matrix",
                            subtitle = "Track Rangemasters, Health Officer, Den Guides & Tot-Lot coverage",
                            badge = "$dcFilled/$dcNeeded Filled",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            DayCampOpsSection(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-commissary",
                            title = "🛒 Camp Hydration, Ice & Snack Scaler",
                            subtitle = "Daily water igloos, ice bags, coolers & allergy-safe camp snacks",
                            badge = "Headcount Scaler",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000CommissaryShoppingScalerCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-guide",
                            title = "📖 2-Page Day Camp Family & Leader Guide PDF",
                            subtitle = "Compiles camp GPS, daily packing list, range schedule & QR",
                            badge = "2-Page PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300TwoPageLeaderGuideCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-advancement",
                            title = "🎖️ Shooting Sports & Camp Adventure Tagging",
                            subtitle = "Tag Archery, BB, Slingshot & Nature requirements with Dudley Snyder",
                            badge = "${dcActs.sumOf { it.advancementTags.size }} Tagged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300AdvancementTaggingCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-5day-plan",
                            title = "📰 5-Day (Mon–Fri) Den-Walker Matrix & Camp Crier PDF",
                            subtitle = "Daily themes, 2-deep Den Walkers, lunch shifts & 1-page morning staff briefing PDF",
                            badge = CampWeekday.shortLabel(state.dayCampWeekPlan.activeDayCode),
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1830FiveDayCampPlanAndCrierCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-rations",
                            title = "🎨 5-Day Craft Kit & Range Ammo Daily Rationing",
                            subtitle = "Split BBs, targets & craft kits across Mon–Fri so Thu/Fri never run short",
                            badge = "${state.campSupplyRations.size} Rationed",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1830FiveDaySupplyRationingCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-federation-portal",
                            title = "🌐 Zero-PII Day Camp Family Micro-Site & Multi-District Split",
                            subtitle = "Publish ?portal= QR (packing list, parking, adaptive zones, weather hold) & Black Rock (1217) camp split",
                            badge = if (state.councilFederation.portalPublished) "🌐 LIVE" else "Micro-Site",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000CouncilFederationAndMicroSiteCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.SAFETY -> {
                        LifecycleAccordionCard(
                            cardId = "camp-dress-rehearsal",
                            title = "🛫 48-Hour Camp Dress Rehearsal (25-Pt Audit)",
                            subtitle = "Automated readiness check across NCAP, Health Officer, range ratios, water & totes",
                            badge = "Flight PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900DressRehearsalSimulatorCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                focusedActivityId = focusedActivityId,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-access-pa",
                            title = "🌎 Bilingual Camp Guide (EN/ES), PA Soundboard & Sensory-Quiet Zones",
                            subtitle = "Dual-language parent packing sheet (ext. 1224), adaptive/quiet canopies, Bluetooth PA & 14pt PDFs",
                            badge = if (state.accessibilityAndCockpit.largePrintPdfEnabled) "14pt AAA" else "EN + ES PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940CampTruckCockpitBilingualAndAccessCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-trail-map",
                            title = "🗺️ Offline GeoJSON / GPX Camp & Range Trail Map",
                            subtitle = "Zero-bar vector camp map, 11.5°W compass bearings, Watch 4 Wayfinder & Landscape PDF",
                            badge = "${state.offlineTrailMap.waypoints.size} Pins",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900OfflineVectorTrailMapCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-weather",
                            title = "🌤️ Live NWS Camp Weather & Heat-Index Radar",
                            subtitle = "Hourly temperature, GTSS heat-index hydration alerts & storm holds",
                            badge = "NWS GPS",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V900LiveNwsVenueWeatherCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-ncap",
                            title = "🏕️ NCAP Day & Short-Term Camp Readiness Vault",
                            subtitle = "STCA_5YR, Camp Health Officer, 10-pt NCAP checklist & ext. 1218 / 1225 packet PDF",
                            badge = "${state.ncapReadiness.checkedStandardIds.size}/10 NCAP",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1830NcapShortTermCampVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-range",
                            title = "🏹 Archery, BB & Slingshot 1:8 Range Throughput",
                            subtitle = "Scouting America 1:8 Rangemaster ratios & daily camper capacity",
                            badge = "1:8 Ratio",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100ShootingSportsThroughputCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-safe",
                            title = "🛡️ Camp SAFE & Range Pre-Flight Sign-Off",
                            subtitle = "Morning range, shade/water & Two-Deep inspection + PDF",
                            badge = "${state.safeRangeSignOffs.size} Signed",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100SafeAndRangePreflightCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-eap",
                            title = "🚑 1-Page Laminated Camp Emergency Action Plan",
                            subtitle = "Camp GPS, 911 EMS Gate-Drop, Health Lodge & nearest ER PDF",
                            badge = "Printable PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100EapAndEmsGateCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-bell",
                            title = "🔔 Day Camp Den Bell Rotation Schedule",
                            subtitle = "Zero-collision Den station rotation schedule & PA bell callout",
                            badge = "$periodsCount Periods",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            StationRotationSection(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-placards",
                            title = "🪧 Weatherproof Camp Station QR Placards",
                            subtitle = "Batch-print 8.5\"×11\" station signs with radio protocol & schedule QR",
                            badge = "8.5×11 PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200WeatherproofStationPlacardsCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.LIVE -> {
                        LifecycleAccordionCard(
                            cardId = "camp-hq-room",
                            title = "📡 Multi-Device Camp HQ Room (Cloud SSE + Hotspot LAN)",
                            subtitle = "Live sync across Check-In Gate, Health Lodge, Archery/BB Ranges & Den Walkers",
                            badge = if (state.hqCommandRoom.isLive) state.hqCommandRoom.roomCode.ifBlank { "LIVE" } else "2–12 Devices",
                            isHighlighted = state.hqCommandRoom.isLive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900MultiDeviceHqRoomCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-live-pill",
                            title = "💊 Android 16 Lock-Screen Camp Bell & Command Pill",
                            subtitle = "Promoted lock-screen rotation countdown with 1-tap Next Period & PA Bell",
                            badge = if (state.liveCommandPill.isActive) "LIVE" else "Lock Screen",
                            isHighlighted = state.liveCommandPill.isActive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900LiveCommandPillControlCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-hydration-bell",
                            title = "💧 Heat-Index Hydration & Shade-Break PA Bell",
                            subtitle = "NOAA 80°F/90°F/95°F+ GTSS tiers + automated 30m water-break chime & PA",
                            badge = "${state.hydrationBellConfig.bellsLoggedToday} Bells",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1830HeatIndexHydrationBellCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-den-parity",
                            title = "✅ Zero-PII Daily Den Headcount Parity Audit",
                            subtitle = "Verify Morning Check-In == Early Release + Afternoon Dismissal per Den/Pack",
                            badge = "${state.dayCampParityLogs.count { it.dayCode == state.dayCampWeekPlan.activeDayCode }} Dens",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1830DailyDenHeadcountParityCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-orienteering",
                            title = "🧭 Nature Trail & Compass Staggered Stopwatch",
                            subtitle = "Launch Dens at staggered intervals & score trail checkpoints",
                            badge = "${state.orienteeringRuns.size} Dens",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200TimedOrienteeringGridCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-custom-comp",
                            title = "🏆 Custom Camp Competition Scorecard",
                            subtitle = "Score Den skits, STEM builds, or camp spirit rubrics (Zero PII)",
                            badge = "${state.customCompetitions.count { it.track == ActivityTrack.DAY_CAMP }} Rubrics",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V800CustomCompetitionCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-mesh",
                            title = "📡 Zero-Cell-Signal P2P Nearby Mesh Sync",
                            subtitle = "Sync station scores & check-ins across camp pavilions offline",
                            badge = "0-Bar P2P",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200NearbyMeshSyncCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-shelter",
                            title = "⚡ Severe-Weather Pavilion Roll-Call",
                            subtitle = "Confirm every Pack/Den is under hard-topped shelter during thunder",
                            badge = "${state.shelterRollCalls.count { it.accountedFor }}/${state.shelterRollCalls.size}",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100ShelterAccountabilityRollCallCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                isWeatherHoldActive = activeWeatherHold != null,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-marshal",
                            title = "📣 Field Marshal Whistle, Strobe & Period Timer",
                            subtitle = "Dual-tone rotation whistle, flashlight signal & quick block timer",
                            badge = "Quick Tool",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                        }
                    }

                    else -> {
                        LifecycleAccordionCard(
                            cardId = "camp-certs",
                            title = "🎖️ Camp Attendance CSV Diff & Pack Certificates",
                            subtitle = "Reconcile camp registration CSV & print landscape Pack certificates",
                            badge = "Landscape PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000CsvDeltaAndUnitCertificatesCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-burn",
                            title = "📦 Range Targets, BBs & Camp Supply Burn Log",
                            subtitle = "Log paper targets, BBs, patches & cups used -> restock ext. 1210",
                            badge = "${state.supplyBurnLog.size} Logged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200SupplyBurnRateLogCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "camp-carryover",
                            title = "🏷️ Leftover Camp Patch & Pin Carryover Credit",
                            subtitle = "Track surplus shooting sports pins & camp patches for next cycle",
                            badge = "${state.carryoverCredits.size} Credits",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400CarryoverCreditTrackerCard(
                                state = state,
                                trackScope = ActivityTrack.DAY_CAMP,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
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
                    eyebrow = "Frontier District Committee & Support Team",
                    title = "District Leadership, Volunteers & Gear",
                    subtitle = "Organized by Stage: Plan & Committee • Venue Setup • Live Event Comms • Gear Closeout",
                    stats = listOf(
                        "District Chairs" to "$districtChairsCount",
                        "Support Team" to "$confirmedTeam/${state.teamMembers.size}",
                        "Next 2nd-Wed RT" to "${rtSchedule.nextDate}",
                        "Gear Out" to "$activeLoansCount",
                    ),
                )

                LifecycleStageGridBar(
                    selectedStage = activeStage,
                    onSelectStage = { stageByOrg[activeOrg] = it },
                )

                when (activeStage) {
                    EventLifecycleStage.PLAN -> {
                        LifecycleAccordionCard(
                            cardId = "dist-cross-synergy",
                            title = "🤝 Cross-Committee Synergy (Camping/OA, Training, Membership & Rimby)",
                            subtitle = "Kittatinny OA 2-Deep Youth Mayors, BALOO/IOLS/Rangemaster blocks, Bring-a-Buddy & Cross-Chair Actions",
                            badge = "${state.crossCommitteeSynergy.crossChairActions.count { !it.done }} Open",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940CrossCommitteeSynergyCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-ai-copilot",
                            title = "🤖 Hybrid On-Device Chair Co-Pilot",
                            subtitle = "Zero-PII scenarios, 100-pt station rubrics, tote plans, RT briefs & zero-deficit audits",
                            badge = "${state.aiCoPilotDrafts.size} Briefs",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900HybridAiCoPilotCard(
                                state = state,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-smart-ocr",
                            title = "🧾 Smart Document & Vendor Invoice OCR Importer",
                            subtitle = "Snap/paste flyers or quotes -> extract ext. 1212 expenses, ISO dates & playbook tasks",
                            badge = "ML Kit OCR",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900SmartDocOcrTableImporterCard(
                                state = state,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-nl-command",
                            title = "⚡ Offline Natural-Language Quick-Command Bar",
                            subtitle = "Type or speak commands to add events, sign out gear scales, add tasks, log receipts, or post #LF-XX items",
                            badge = "0ms Local",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1700NaturalLanguageCommandBarCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        val coPilotAlertCount = remember(state.activities) {
                            com.chadgeist.frontieractivities.util.V1700CommandSuite.scanAllWorkspaceDateConflicts(state).size
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-copilot-dates-aar",
                            title = "🧠 Smart Date-Conflict Detector & Multi-Year AAR Co-Pilot",
                            subtitle = "Checks 2nd-Wed Roundtable, holidays, ±6d overlaps & 18m locks + adopts recurring AAR fixes",
                            badge = if (coPilotAlertCount == 0) "0 Conflicts ✓" else "$coPilotAlertCount Alerts",
                            isHighlighted = coPilotAlertCount > 0,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1700DateConflictAndAarCoPilotCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-monthly-chair-brief",
                            title = "📋 Monthly District Committee Chair Brief (Harders & Hinkel)",
                            subtitle = "1-tap 30-day progress summary, email draft & 1-page PDF for Randy Harders, Mandy Hinkel & Abby Wertman",
                            badge = "1-Tap Brief",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1700MonthlyDistrictCommitteeBriefCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-committee",
                            title = "👥 Frontier Key 3, Committee Chairs & Roundtable",
                            subtitle = "District contacts, monthly committee action items & 2nd-Wed RT packet",
                            badge = "$districtChairsCount Chairs",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        LifecycleAccordionCard(
                            cardId = "dist-team",
                            title = "🙋 Ad-Hoc Support Team & Volunteer QR Board",
                            subtitle = "Recruit station leads, track YPT & flash ?volunteerBoard QR at Roundtable",
                            badge = "$confirmedTeam/${state.teamMembers.size} Team",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            TeamTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                                openAddMemberOnLaunch = openAddMemberOnLaunch,
                                onConsumeAddMemberLaunch = onConsumeAddMemberLaunch,
                                organizationScope = "SUPPORT_TEAM",
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-colead",
                            title = "🔗 Scoped Single-Event Co-Lead Share Portal",
                            subtitle = "Delegate ONE event's checklist & Run-of-Show via ?coLeadBoard=CODE into your approval inbox",
                            badge = state.coLeadBoard.pendingUpdates.count { it.status == CoLeadProposalStatus.PENDING }
                                .let { pending ->
                                    if (pending > 0) "$pending Inbox"
                                    else if (state.coLeadBoard.isOpen && state.coLeadBoard.boardCode.isNotBlank()) state.coLeadBoard.boardCode
                                    else "Delegate"
                                },
                            isHighlighted = state.coLeadBoard.pendingUpdates.any { it.status == CoLeadProposalStatus.PENDING },
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300CoLeadSharePortalCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-outreach",
                            title = "🤝 Unit Outreach & Roundtable Check-In Log",
                            subtitle = "Log 2nd-Wed Roundtable unit check-ins & 30-day invite gaps with Andrew Rimby",
                            badge = "${state.unitOutreachLogs.size} Touches",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300UnitOutreachRadarCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-slides-deck",
                            title = "📊 16:9 Roundtable & Committee Slide Deck",
                            subtitle = "Export 4-slide widescreen presentation PDF (1-click Google Slides on Web HQ)",
                            badge = "4 Slides",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300RoundtableSlideDeckExporterCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-rt-slide",
                            title = "📽️ 2nd-Wednesday Roundtable Projector Slide",
                            subtitle = "Full-screen announcement slide & QR poster for monthly Roundtable",
                            badge = rtSchedule.nextDate.toString(),
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V900RoundtableProjectorModeCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-cal-alerts",
                            title = "📅 Per-Org Calendar Routing & Milestone Radar",
                            subtitle = "Route Cubs/Troops/Day Camp calendars & view -90d/-60d/-45d deadlines",
                            badge = "Deadlines",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                V900ProactiveAlertsAndDeadlinesCard(
                                    state = state,
                                    onShowToast = onShowToast,
                                )
                                V1000PerOrgCalendarRoutingCard(
                                    state = state,
                                    onUpdateState = onUpdateState,
                                    onShowToast = onShowToast,
                                )
                            }
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-voice",
                            title = "🎙️ Voice Field Notes & 20s Chair Audio Briefing",
                            subtitle = "Hands-free speech-to-action-item memos & spoken morning Chair summary",
                            badge = "${state.voiceFieldMemos.size} Notes",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V800VoiceFieldMemoAndBriefingCard(
                                state = state,
                                activeOrgSection = activeOrg,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-council-federation-portal",
                            title = "🏛️ Joint-Camporee Federation Split & Zero-PII Event Micro-Site",
                            subtitle = "Frontier + Black Rock (1217) cost-split, Council Cup scoreboard & scannable ?portal= QR micro-site",
                            badge = if (state.councilFederation.portalPublished) "🌐 LIVE" else "Federation",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000CouncilFederationAndMicroSiteCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-plan-rollover-report",
                            title = "⏩ 1-Click Full-Year Program Rollover & Year-in-Review PDF",
                            subtitle = "Roll ${state.selectedCycleYear} → ${state.selectedCycleYear + 1} on matching Nth weekdays + Key-3 annual report & SHA-256 vault",
                            badge = "${state.selectedCycleYear} → ${state.selectedCycleYear + 1}",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000RolloverExecutiveReportAndCapsuleVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.SAFETY -> {
                        LifecycleAccordionCard(
                            cardId = "dist-dress-rehearsal",
                            title = "🛫 48-Hour Pre-Event Dress Rehearsal (25-Pt Audit)",
                            subtitle = "Automated 25-gate GO/HOLD audit across Governance, SAFE/NCAP, Maps, Shelter & Fiscal",
                            badge = "25 Gates",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900DressRehearsalSimulatorCard(
                                state = state,
                                focusedActivityId = focusedActivityId,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-trail-map",
                            title = "🗺️ Offline GeoJSON / GPX Camp & Trail Map",
                            subtitle = "Import/export .geojson & .gpx, 11.5°W compass bearings, Watch 4 Wayfinder & Landscape PDF",
                            badge = "${state.offlineTrailMap.waypoints.size} Pins",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900OfflineVectorTrailMapCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-crest-ergonomics",
                            title = "🎨 Event Crest Studio & All-Weather Field Ergonomics",
                            subtitle = "Customize PDF crests, palettes & patch art + toggle Winter-Glove buttons & Sunlight Max-Contrast",
                            badge = if (winterGloveMode) "🧤 Glove ON" else com.chadgeist.frontieractivities.util.CrestPalettePreset.label(state.crestStudio.accentPalette),
                            isHighlighted = winterGloveMode || themeMode == "sunlight",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1800CrestStudioAndAllWeatherErgonomicsCard(
                                state = state,
                                themeMode = themeMode,
                                winterGloveMode = winterGloveMode,
                                onSelectThemeMode = onSelectThemeMode,
                                onToggleWinterGloveMode = onToggleWinterGloveMode,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-cred-matcher",
                            title = "🎯 Smart Credential-to-Station Volunteer Matcher",
                            subtitle = "Matches your Support Team's valid YPT, BALOO, IOLS, Rangemaster, EMT/WFA & 5-Yr STCA tags to open stations",
                            badge = "Auto-Match",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1700CredentialToStationMatcherCard(state = state)
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-load-plan",
                            title = "🚚 Vehicle & Track-Trailer Load-Plan Manifest",
                            subtitle = "2-stage Load-In & Camp Pack-Out checkoff + NFC tote stickers & Watch 4 sync",
                            badge = state.vehicleLoadManifest.let { list ->
                                if (list.isEmpty()) "Load-Plan"
                                else "${list.count { it.loadStage == VehicleLoadStage.PACKED_OUT }}/${list.size} Out"
                            },
                            isHighlighted = state.vehicleLoadManifest.any { it.loadStage == VehicleLoadStage.LOADED_IN },
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400VehicleLoadManifestCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-venues",
                            title = "📍 District Venue GPS Directory & Tactical Map",
                            subtitle = "Saved WGS84 venue coordinates, parking notes & hospital lookup",
                            badge = "${state.venueDirectory.size} Venues",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            ActivitiesTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                                focusedActivityId = focusedActivityId,
                                onSelectActivity = onSelectActivity,
                                organizationScope = "VENUES_ONLY",
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-eap",
                            title = "🚑 District Master Emergency Action Plan (EAP)",
                            subtitle = "1-page laminated 911 EMS Gate-Drop & Beaver Service Center card",
                            badge = "Printable PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100EapAndEmsGateCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-capacity",
                            title = "⛺ District Venue & Pavilion Capacity Matrix",
                            subtitle = "Assign Packs & Troops across shared district event zones",
                            badge = "${state.siteCapacityZones.size} Zones",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100SiteCapacityMatrixCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-placards",
                            title = "🪧 Printable Weatherproof Station QR Placards",
                            subtitle = "8.5\"×11\" high-contrast station door-signs with radio channel & QR",
                            badge = "8.5×11 PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200WeatherproofStationPlacardsCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-pocket-pass",
                            title = "🪪 8-Up Foldable Pocket Trail-Pass PDF Printer",
                            subtitle = "8 compact foldable leader pocket passes per sheet with Run-of-Show, rotations, map pins & radio net",
                            badge = "8-Up PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1600EightUpPocketTrailPassCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.LIVE -> {
                        LifecycleAccordionCard(
                            cardId = "dist-cockpit-pa",
                            title = "🚛 Camp-Truck Hands-Free Cockpit, PA Soundboard & Watch 4 Haptics",
                            subtitle = "Oversized 4-tile driving/staging console, Bluetooth PA presets, Watch 4 tactile alerts & EN/ES Guide",
                            badge = if (state.accessibilityAndCockpit.largePrintPdfEnabled) "14pt AAA" else "Hands-Free",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940CampTruckCockpitBilingualAndAccessCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-hq-room",
                            title = "📡 Multi-Device HQ Command Room (Cloud SSE + Hotspot LAN)",
                            subtitle = "<300ms live sync across Gate, 5.00oz Scale, Pit, Chief Judge & Gym-TV + 0-bar Hotspot relay",
                            badge = if (state.hqCommandRoom.isLive) state.hqCommandRoom.roomCode.ifBlank { "LIVE" } else "2–12 Devices",
                            isHighlighted = state.hqCommandRoom.isLive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900MultiDeviceHqRoomCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-live-pill",
                            title = "💊 Android 16 Lock-Screen Event-Day Command Pill",
                            subtitle = "Promoted lock-screen & status-bar countdown with 1-tap Next Block & PA Bell",
                            badge = if (state.liveCommandPill.isActive) "LIVE" else "Lock Screen",
                            isHighlighted = state.liveCommandPill.isActive,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900LiveCommandPillControlCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-live-board",
                            title = "🌐 Public Live Event QR Board & Radio Dispatch",
                            subtitle = "Publish ?eventBoard=<CODE>, receive 2-way gate arrivals & Watch 4 radio alerts",
                            badge = state.publicEventBoard.boardCode.ifBlank { "Ready" },
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                AmbassadorPromoSection(
                                    state = state,
                                    activities = yearActivities,
                                    onUpdateState = onUpdateState,
                                    onShowToast = onShowToast,
                                )
                                V700TacticalDispatchCard(
                                    state = state,
                                    onUpdateState = onUpdateState,
                                    onShowToast = onShowToast,
                                )
                            }
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-qr-timeclock",
                            title = "📷 Universal Field QR Scanner & Volunteer Timeclock",
                            subtitle = "Scan tote/loan QRs & volunteer arrival/departure QRs to auto-log service hours",
                            badge = "${state.volunteerTimeclock.count { it.isActive }} On Shift",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1810UniversalScannerAndVolunteerTimeclockCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-parking-night",
                            title = "🚗 Live Parking Ticker, Period Bell & Red Night Mode",
                            subtitle = "1-tap lot traffic status on ?eventBoard=<CODE>, spoken period bells & zero-blue night vision",
                            badge = com.chadgeist.frontieractivities.util.ParkingTrafficStatus.shortBadge(state.parkingTraffic.status),
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1600ParkingBellAndNightVisionCard(
                                state = state,
                                themeMode = themeMode,
                                onCycleThemeMode = onCycleThemeMode,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-mesh",
                            title = "📡 Zero-Cell-Signal P2P Nearby Mesh Sync",
                            subtitle = "Relay scores, check-ins & dispatches across Support Team phones offline",
                            badge = "0-Bar P2P",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200NearbyMeshSyncCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-blast",
                            title = "📲 Support Team Channel SMS & BCC Email Blast",
                            subtitle = "1-tap group dispatch scoped to Ch 3 Medical, Judges, Track Crew or All",
                            badge = "Ch 1–4 Comms",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000SupportTeamChannelBlastCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-shelter",
                            title = "⚡ District Severe-Weather Shelter Roll-Call",
                            subtitle = "District-wide unit shelter accountability synced across devices",
                            badge = "${state.shelterRollCalls.count { it.accountedFor }}/${state.shelterRollCalls.size}",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100ShelterAccountabilityRollCallCard(
                                state = state,
                                isWeatherHoldActive = activeWeatherHold != null,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-watch4-field",
                            title = "⌚ Pixel Watch 4 Field Console & Voice Lost-and-Found",
                            subtitle = "Push venue NWS complication, rotary unit gate check-in & instant #LF-XX voice posts",
                            badge = "${state.lostAndFoundItems.count { !it.isClaimed }} Open #LF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1500PixelWatch4FieldConsoleCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-marshal",
                            title = "📣 Field Marshal Night-Strobe, Whistle & Timer",
                            subtitle = "Flashlight strobe, dual-tone whistle & rapid event floor timer",
                            badge = "Quick Tool",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
                        }
                    }

                    else -> {
                        val openLntCount = state.lntCheckouts.count {
                            it.status != com.chadgeist.frontieractivities.util.LntCheckoutStatus.PATCHES_RELEASED
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-lnt-checkout",
                            title = "🌲 Leave-No-Trace Check-Out & Closing Patch Handoff",
                            subtitle = "Verify campsite / pit-table LNT clearance from ?eventBoard=<CODE> & release closing patches",
                            badge = if (openLntCount > 0) "$openLntCount Pending" else "${state.lntCheckouts.size} Cleared",
                            isHighlighted = openLntCount > 0,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1600LeaveNoTraceCheckoutCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-conservation",
                            title = "🌲 District Conservation & Good-Turn Service Impact",
                            subtitle = "Aggregate trail clearing, litter lbs, trees, food items & unit Service Certificates PDF",
                            badge = "${state.conservationLogs.sumOf { it.volunteerHours }}h",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1820ConservationServiceImpactCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-hall-of-honor",
                            title = "🏆 Hall-of-Honor Archive & Annual District Dinner Poster",
                            subtitle = "Zero-PII multi-year Frontier impact archive (2026 → 2030+) & Annual Dinner recognition infographic PDF",
                            badge = "${state.hallOfHonorArchives.size} Yr Archived",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1800HallOfHonorAndAnnualDinnerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-handover-capsule",
                            title = "🤝 Incoming Chair / Vice-Chair Handover Capsule",
                            subtitle = "Export/import .fahhandover continuity capsule & print Incoming Chair Onboarding Binder PDF",
                            badge = "Binder + JSON",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1800IncomingChairHandoverCapsuleCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-vanity-tote-qr",
                            title = "🏷️ Short .cloud.run URL & Permanent Tote QR Sticker Sheet",
                            subtitle = "Set your short .cloud.run QR domain & print 10-up weatherproof 2\"×4\" tote & clipboard QR/NFC labels",
                            badge = "10-Up PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1700VanityDomainAndToteQrStickersCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-thankyou",
                            title = "💌 Post-Event Volunteer Thank-You & Hours Dispatcher",
                            subtitle = "1-tap personalized thank-you Gmail drafts & logged service hours",
                            badge = "${state.teamMembers.sumOf { it.serviceHours }}h Logged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1300VolunteerThankYouBatchCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-totes",
                            title = "🧰 District Gear Totes, NFC Tags & Unit Loans",
                            subtitle = "Track district equipment totes, NFC stickers & Pack/Troop gear loans",
                            badge = if (activeLoansCount > 0) "$activeLoansCount Loaned" else "${state.gearTotes.size} Totes",
                            isHighlighted = activeLoansCount > 0,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-calibration",
                            title = "⚖️ Scale Calibration & First-Aid Expiration Radar",
                            subtitle = "5.00 oz Derby scale calibration, First-Aid tote restock & bowstring dates",
                            badge = "Readiness",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100GearToteExpirationRadarCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-burn",
                            title = "📦 District Consumables Burn-Rate Log",
                            subtitle = "Push used event supplies (+10% buffer) straight to Scout Shop orders",
                            badge = "${state.supplyBurnLog.size} Logged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200SupplyBurnRateLogCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-lost-fieldhouse",
                            title = "🧤 Zero-PII Lost & Found + Fieldhouse Sync",
                            subtitle = "Post found event gear items & sync schedules with Frontier Fieldhouse",
                            badge = "${state.lostAndFoundItems.count { !it.isClaimed }} Unclaimed",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        }
                        LifecycleAccordionCard(
                            cardId = "dist-rollover-capsule-vault",
                            title = "⏩ Full-Year Rollover, Key-3 Year-in-Review PDF & SHA-256 Vault",
                            subtitle = "Shift ${state.selectedCycleYear} → ${state.selectedCycleYear + 1} Nth weekdays, fold AAR fixes, print annual report & verify .fahcapsule",
                            badge = "${state.rollingCheckpoints.size}/10 Checkpoints",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000RolloverExecutiveReportAndCapsuleVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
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

                PhotographicStageCard(
                    photoResId = R.drawable.photo_compass_topo,
                    eyebrow = "Hawk Mountain Council • Beaver Service Center",
                    title = "Council Staff, Reservations & Accounting",
                    subtitle = "5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • DE ext. 1233 • Shop ext. 1210 • Acct ext. 1212",
                    stats = listOf(
                        "Beaver Staff" to "$councilStaffCount",
                        "18m Locks" to "$lockedCount/${districtActs.size}",
                        "Scout Shop" to "${state.procurementItems.size}",
                        "Receipts" to totalExpFmt,
                    ),
                )

                LifecycleStageGridBar(
                    selectedStage = activeStage,
                    onSelectStage = { stageByOrg[activeOrg] = it },
                )

                when (activeStage) {
                    EventLifecycleStage.PLAN -> {
                        LifecycleAccordionCard(
                            cardId = "hmc-staff",
                            title = "🏢 Beaver Family Service Center Staff Directory",
                            subtitle = "1-tap dial & email extensions for DE, Program, Camping, Shop & Accounting",
                            badge = "$councilStaffCount Staff",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                V800QuickCommsDispatchCard(
                                    state = state,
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
                        LifecycleAccordionCard(
                            cardId = "hmc-horizon",
                            title = "🗓️ 18-Month Council Date-Lock Radar",
                            subtitle = "Submit & lock district activity dates ≥18 months out with Abby (ext. 1233)",
                            badge = "$lockedCount/${districtActs.size} Locked",
                            isHighlighted = lockedCount < districtActs.size,
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                            }
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-council-federation-portal",
                            title = "🏛️ Multi-District Federation Split & Zero-PII Public Event Micro-Site",
                            subtitle = "Frontier + Black Rock (ext. 1217) + Brennan (1224) + Andrew Nam (1225) cost split, Council Cup & ?portal= QR",
                            badge = if (state.councilFederation.portalPublished) "🌐 LIVE" else "Federation",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000CouncilFederationAndMicroSiteCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-plan-rollover-report",
                            title = "⏩ 1-Click Full-Year Rollover & Executive Year-in-Review PDF",
                            subtitle = "Roll ${state.selectedCycleYear} → ${state.selectedCycleYear + 1} on matching Nth weekdays + boardroom annual report & SHA-256 vault",
                            badge = "${state.selectedCycleYear} → ${state.selectedCycleYear + 1}",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000RolloverExecutiveReportAndCapsuleVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-fiscal-forecaster",
                            title = "📊 Multi-Year Inflation Forecaster & 3-Tier Fee Simulator",
                            subtitle = "2027–2031+ vendor cost trends, Early/Regular/Walk-In zero-deficit fees & campership offsets (ext. 1216)",
                            badge = "${state.fiscalForecastAndVault.annualInflationPct}%/yr",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940FiscalForecasterAndBeaverVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-smart-ocr",
                            title = "🧾 Smart Vendor Invoice & Flyer OCR Table Importer",
                            subtitle = "Snap/paste quotes, Scout Shop invoices or flyers -> auto-extract ext. 1212 ledger items, dates & tasks",
                            badge = "ML Kit OCR",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900SmartDocOcrTableImporterCard(
                                state = state,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-ai-copilot",
                            title = "🤖 Hybrid On-Device Chair Co-Pilot & Fiscal Audit",
                            subtitle = "Zero-PII budget break-even audits, Council Committee reports & 100-pt station rubrics",
                            badge = "Zero-PII AI",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900HybridAiCoPilotCard(
                                state = state,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-cross-district-template",
                            title = "📤 Sister-District Sanitized Playbook Template Exporter",
                            subtitle = "Share clean checklists + Run-of-Show + rubrics ONLY (zero workspace data) with Black Rock DE ext. 1217",
                            badge = ".fahtemplate",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1800CrossDistrictTemplateExporterCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-coi",
                            title = "📄 HMSR Camp / Range & Non-Council COI Packets",
                            subtitle = "Generate camp reservation & insurance certificate requests for Cole (ext. 1218)",
                            badge = "${state.facilityRequests.size} Packets",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V800FacilityAndCoiPacketCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-patch-quotes",
                            title = "🎨 Patch & Trophy Vendor Tier-Quote Vault",
                            subtitle = "Compare 50/100/150/250 price breaks, -45d artwork proof & push to Victoria (ext. 1210)",
                            badge = "${state.patchQuoteSheets.size} Quotes",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400PatchVendorTierQuoteCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-sponsorships",
                            title = "🤝 In-Kind Community Donation & Sponsorship Ledger",
                            subtitle = "Track donated snacks, lumber & waivers + Thank-You Letter PDF (Ann Brugger ext. 1216)",
                            badge = "$%.0f".format(state.inKindSponsorships.sumOf { it.estimatedValueUsd }),
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400InKindSponsorshipLedgerCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.SAFETY -> {
                        LifecycleAccordionCard(
                            cardId = "hmc-dress-rehearsal",
                            title = "🛫 48-Hour Pre-Event Dress Rehearsal (25-Pt Audit)",
                            subtitle = "Automated readiness check across 18m locks, SAFE/NCAP, maps, shelter & zero-deficit fee",
                            badge = "Flight PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900DressRehearsalSimulatorCard(
                                state = state,
                                focusedActivityId = focusedActivityId,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-safe",
                            title = "🛡️ Council SAFE & Range Compliance PDF Vault",
                            subtitle = "Export signed SAFE & Shooting Sports compliance packets (ext. 1225 / 1233)",
                            badge = "${state.safeRangeSignOffs.size} Packets",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100SafeAndRangePreflightCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-ncap",
                            title = "🏕️ Scouting America NCAP Short-Term & Day Camp Vault",
                            subtitle = "STCA_5YR, Health Officer, 10-pt NCAP checklist & ext. 1218 / 1225 authorization PDF",
                            badge = "${state.ncapReadiness.checkedStandardIds.size}/10 NCAP",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1830NcapShortTermCampVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-eap",
                            title = "🚑 Council Emergency Action Plan (EAP) Card",
                            subtitle = "1-page laminated 911 EMS Gate-Drop & Council emergency contact card",
                            badge = "Printable PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1100EapAndEmsGateCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-placards",
                            title = "🪧 Weatherproof Council Station QR Placards",
                            subtitle = "Batch-print 8.5\"×11\" station signs with Beaver Service Center emergency bar",
                            badge = "8.5×11 PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200WeatherproofStationPlacardsCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    EventLifecycleStage.LIVE -> {
                        LifecycleAccordionCard(
                            cardId = "hmc-deposit",
                            title = "💵 Event-Day Walk-In Cash & Check Deposit Slip",
                            subtitle = "Count gate bills/checks against Black Pug & print slip for Linda (ext. 1212)",
                            badge = "ext. 1212",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000GateDepositAndTransmittalCard(
                                state = state,
                                trackScope = null,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-csv-certs",
                            title = "🎖️ Black Pug Registration CSV Diff & Certificates",
                            subtitle = "Import aggregate unit counts (Zero PII) & print streamer certificates",
                            badge = "Zero PII",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1000CsvDeltaAndUnitCertificatesCard(
                                state = state,
                                trackScope = null,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                    }

                    else -> {
                        LifecycleAccordionCard(
                            cardId = "hmc-fiscal-rollup",
                            title = "📈 Annual Master Activities Fiscal Rollup",
                            subtitle = "Zero-deficit Council health, revenue vs. expenses, sponsorships & 1-page PDF (ext. 1212)",
                            badge = "${state.selectedCycleYear} Rollup",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400AnnualFiscalRollupCard(
                                state = state,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-chair-handover",
                            title = "🤝 Incoming Chair / Vice-Chair Handover Binder & Capsule",
                            subtitle = "Package custom playbooks, venue GPS maps, vendor specs & AAR lessons into .fahhandover + PDF Binder",
                            badge = "Continuity",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1800IncomingChairHandoverCapsuleCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-reimbursement",
                            title = "🧾 Volunteer Mileage & Receipt Reimbursement Voucher",
                            subtitle = "Combine trip mileage + OCR receipts into a 1-page Beaver Service Center PDF (ext. 1212)",
                            badge = "$%.0f Open".format(
                                state.mileageLogs.filter { !it.reimbursed }.sumOf { it.reimbursementAmount } +
                                    state.expenseLedger.filter { !it.reimbursed }.sumOf { it.amount.coerceAtLeast(0.0) }
                            ),
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400MileageReimbursementVoucherCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-fiscal-audit-vault",
                            title = "📑 Indexed Council Fiscal Audit Bundle & PA 6% Sales-Tax Guard",
                            subtitle = "1-click indexed closeout PDF, duplicate receipt & PA tax audit (ext. 1212) + campership offsets (ext. 1216)",
                            badge = "Audit PDF",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1940FiscalForecasterAndBeaverVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-smart-ocr-closeout",
                            title = "📷 Batch Receipt & Vendor Invoice ML Kit OCR Importer",
                            subtitle = "Photograph multi-line receipts -> auto-populate itemized accounting ledger (ext. 1212)",
                            badge = "ML Kit OCR",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1900SmartDocOcrTableImporterCard(
                                state = state,
                                focusedActivityId = focusedActivityId,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-procurement",
                            title = "🛒 Patch, Trophy & Receipt Accounting Ledger",
                            subtitle = "Victoria Krott (-45d Scout Shop ext. 1210) orders + ML Kit Receipt OCR (ext. 1212)",
                            badge = "${state.procurementItems.size} Orders • $totalExpFmt",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            ActivitiesTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                                focusedActivityId = focusedActivityId,
                                onSelectActivity = onSelectActivity,
                                organizationScope = "COUNCIL_PROCUREMENT",
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-carryover",
                            title = "🏷️ Leftover Patch & Award Carryover Credit Vault",
                            subtitle = "Track undated surplus patches/awards & apply credit to Scout Shop orders (ext. 1210)",
                            badge = "$%.0f Credit".format(state.carryoverCredits.sumOf { it.totalCreditDollars }),
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1400CarryoverCreditTrackerCard(
                                state = state,
                                trackScope = null,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-burn",
                            title = "📦 Station Supply Burn-Rate -> Auto-Restock",
                            subtitle = "Push exact restock quantities (+10% buffer) straight into Scout Shop orders",
                            badge = "${state.supplyBurnLog.size} Logged",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V1200SupplyBurnRateLogCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-vault",
                            title = "📊 Google Sheets Closeout & .fahbackup Drive Vault",
                            subtitle = "2-way Google Sheets accounting export + encrypted/full .fahbackup snapshots",
                            badge = "${snapshots.size} Checkpoints",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V900SheetsAndBackupVaultCard(
                                state = state,
                                snapshots = snapshots,
                                onExportBackup = onExportBackup,
                                onImportBackup = onImportBackup,
                                onSaveSnapshot = onSaveSnapshot,
                                onRestoreSnapshot = onRestoreSnapshot,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-rollover-capsule-vault",
                            title = "⏩ Full-Year Rollover, Year-in-Review PDF & SHA-256 .fahcapsule Vault",
                            subtitle = "1-click Nth-weekday next-year blueprint rollover, CEO Andrew Nam (1225) annual PDF & 10-pt SHA-256 restore ring",
                            badge = "${state.rollingCheckpoints.size}/10 Checkpoints",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            V2000RolloverExecutiveReportAndCapsuleVaultCard(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                            )
                        }
                        LifecycleAccordionCard(
                            cardId = "hmc-binder",
                            title = "📚 5-Section Master Council & Nominating Binder",
                            subtitle = "Publish full-year Council Activities & Nominating Report to Google Docs / PDF",
                            badge = "Master Binder",
                            openCardId = openCardKey,
                            onToggle = ::toggleCard,
                        ) {
                            MeetingsAndReportsTab(
                                state = state,
                                onUpdateState = onUpdateState,
                                onShowToast = onShowToast,
                                organizationScope = "COUNCIL_REPORTS",
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * 2×2 Lifecycle Stage Grid Bar: displays all 4 universal stages simultaneously on any Pixel screen
 * with zero horizontal scrolling so navigation never feels hidden or scattered.
 */
@Composable
private fun LifecycleStageGridBar(
    selectedStage: String,
    onSelectStage: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EventLifecycleStage.orderedStages.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { (stageKey, label) ->
                    val isSelected = selectedStage == stageKey
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            Copper400
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) {
                                Copper400
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectStage(stageKey) },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.scrim
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean 1-line expandable accordion card enforcing strictly 1 open tool at a time per lifecycle stage.
 */
@Composable
private fun LifecycleAccordionCard(
    cardId: String,
    title: String,
    subtitle: String,
    badge: String = "",
    isHighlighted: Boolean = false,
    openCardId: String,
    onToggle: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val isOpen = openCardId == cardId
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isOpen) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isOpen) 1.5.dp else 1.dp,
            color = when {
                isOpen -> Copper400.copy(alpha = 0.7f)
                isHighlighted -> Copper400.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(cardId) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (badge.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isHighlighted) {
                                Copper400.copy(alpha = 0.22f)
                            } else {
                                EmeraldAccent.copy(alpha = 0.16f)
                            },
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isHighlighted) Copper400 else EmeraldAccent,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = if (isOpen) "▴" else "▾",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isOpen) Copper400 else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(visible = isOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                ) {
                    HorizontalDivider(
                        modifier = Modifier.padding(bottom = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    content()
                }
            }
        }
    }
}
