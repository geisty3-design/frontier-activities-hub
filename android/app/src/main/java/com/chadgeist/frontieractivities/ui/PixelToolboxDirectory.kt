package com.chadgeist.frontieractivities.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.data.SnapshotSlot
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack

private data class PixelToolboxEntry(
    val id: String,
    val categoryKey: String,
    val categoryLabel: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val keywords: String = "",
)

private val PIXEL_TOOLBOX_ENTRIES = listOf(
    // 1. EVENT OPS (Race, Meet & Camp Operations)
    PixelToolboxEntry(
        id = "pinewood_derby",
        categoryKey = "EVENT_OPS",
        categoryLabel = "Race, Meet & Camp Operations",
        title = "Pinewood Derby, Track Timer & Pit Queue",
        subtitle = "5.00 oz inspection, Perfect-N heats, USB electronic timer, spectator ballot & pit repairs",
        icon = Icons.Outlined.EmojiEvents,
        keywords = "derby car race track timerlane ballot speed",
    ),
    PixelToolboxEntry(
        id = "first_aid_meet",
        categoryKey = "EVENT_OPS",
        categoryLabel = "Race, Meet & Camp Operations",
        title = "First Aid Meet & Judge Stopwatch",
        subtitle = "100-point patrol medical scenarios, station countdown clock & chief judge tie-breaker",
        icon = Icons.Outlined.MedicalServices,
        keywords = "scouts bsa medical judge triage patrol score",
    ),
    PixelToolboxEntry(
        id = "klondike_orienteering",
        categoryKey = "EVENT_OPS",
        categoryLabel = "Race, Meet & Camp Operations",
        title = "Klondike Derby, Orienteering & Custom Competitions",
        subtitle = "Yukon town sled scoring, timed compass trail waves, fishing derby & custom rubrics",
        icon = Icons.Outlined.Explore,
        keywords = "sled winter compass trail fishing cookoff rubric",
    ),
    PixelToolboxEntry(
        id = "regatta_space",
        categoryKey = "EVENT_OPS",
        categoryLabel = "Race, Meet & Camp Operations",
        title = "Raingutter Regatta, Space Derby & Campfire",
        subtitle = "Double-elimination craft brackets, spring scoring & evening campfire skit order",
        icon = Icons.Outlined.Sailing,
        keywords = "boat rocket bracket spring skit song",
    ),
    PixelToolboxEntry(
        id = "day_camp_5day",
        categoryKey = "EVENT_OPS",
        categoryLabel = "Race, Meet & Camp Operations",
        title = "5-Day Day Camp Plan, Rotations & Rations",
        subtitle = "Mon–Fri themes, Den Walkers, station rotation bell matrix, daily supply rations & Camp Crier PDF",
        icon = Icons.Outlined.WbSunny,
        keywords = "summer camp den walker rotation bell craft ammo",
    ),

    // 2. CHECK-IN & FIELD COMMAND
    PixelToolboxEntry(
        id = "qr_gate_scanner",
        categoryKey = "FIELD_CMD",
        categoryLabel = "Check-In, QR & Field Command",
        title = "Camera QR Gate Scanner & Printable Passes",
        subtitle = "Sub-second QR/barcode gate check-in, Unit Express Passes, Avery 5160 tags & volunteer clock",
        icon = Icons.Outlined.QrCodeScanner,
        keywords = "barcode camera pass sticker label timeclock",
    ),
    PixelToolboxEntry(
        id = "multi_device_hq",
        categoryKey = "FIELD_CMD",
        categoryLabel = "Check-In, QR & Field Command",
        title = "Live Multi-Device HQ Room & Nearby Mesh Sync",
        subtitle = "Link gate, scale, judge & Gym-TV phones live or offline via QR mesh + lock-screen pill",
        icon = Icons.Outlined.Devices,
        keywords = "sync room hotspot offline mesh gym tv",
    ),
    PixelToolboxEntry(
        id = "war_room_shelter",
        categoryKey = "FIELD_CMD",
        categoryLabel = "Check-In, QR & Field Command",
        title = "Radio Dispatch, Weather & Shelter Roll-Call",
        subtitle = "Live NWS venue weather, 30-minute hold, shelter accountability, FRS dispatch & Marshal tools",
        icon = Icons.Outlined.Thunderstorm,
        keywords = "lightning storm hold shelter radio channel",
    ),
    PixelToolboxEntry(
        id = "trail_map_gps",
        categoryKey = "FIELD_CMD",
        categoryLabel = "Check-In, QR & Field Command",
        title = "Offline Camp & Trail Map, Parking & LNT Checkout",
        subtitle = "GeoJSON/GPX vector map, compass bearings, parking traffic status, LNT patch release & lost/found",
        icon = Icons.Outlined.Map,
        keywords = "hmsr gps parking traffic leave no trace lost found",
    ),
    PixelToolboxEntry(
        id = "audio_watch_console",
        categoryKey = "FIELD_CMD",
        categoryLabel = "Check-In, QR & Field Command",
        title = "Pixel Watch 4 Console, Audio Cockpit & PA Speaker",
        subtitle = "Sync Watch 4 weekend cache, hands-free driving briefing, voice memos & Bluetooth PA soundboard",
        icon = Icons.Outlined.Watch,
        keywords = "wear os wrist voice audio pa loudspeaker",
    ),

    // 3. SAFETY, RANGE & READINESS
    PixelToolboxEntry(
        id = "rata_range_command",
        categoryKey = "SAFETY",
        categoryLabel = "Safety, Range & Readiness",
        title = "RATA Shooting Sports, Relays & Armorer",
        subtitle = "BB, Archery, Slingshot, .22, Shotgun, Chalkball & Tomahawk ratios, relay tickets, ammo lots & postal shoot",
        icon = Icons.Outlined.GpsFixed,
        keywords = "rata range archery bb rifle shotgun slingshot tomahawk chalkball relay armorer ammo ceasefire postal",
    ),
    PixelToolboxEntry(
        id = "safe_range",
        categoryKey = "SAFETY",
        categoryLabel = "Safety, Range & Readiness",
        title = "48-Hour Dress Rehearsal, SAFE & Shooting Sports",
        subtitle = "25-point pre-event readiness audit, SAFE preflight sign-off & Rangemaster bay throughput",
        icon = Icons.Outlined.VerifiedUser,
        keywords = "archery bb rifle range ratio audit preflight",
    ),
    PixelToolboxEntry(
        id = "day_camp_safety",
        categoryKey = "SAFETY",
        categoryLabel = "Safety, Range & Readiness",
        title = "NCAP Short-Term Camp, Den Parity & Hydration Bell",
        subtitle = "Morning/dismissal headcount parity, Heat-Index hydration timer, EAP/EMS gate & adaptive zones",
        icon = Icons.Outlined.HealthAndSafety,
        keywords = "ncap medical ems hospital wheelchair sensory campsite capacity",
    ),

    // 4. BUDGETS, FORMS & GEAR
    PixelToolboxEntry(
        id = "budget_deposits",
        categoryKey = "BUDGET_GEAR",
        categoryLabel = "Budgets, Forms & Equipment",
        title = "Fee Forecaster, Gate Deposits & Beaver Worksheets",
        subtitle = "Break-even & multi-year fee simulator, cash/check deposit envelope, camperships & ext. 1212 PDFs",
        icon = Icons.Outlined.AccountBalanceWallet,
        keywords = "money budget price accounting linda preston tax receipt",
    ),
    PixelToolboxEntry(
        id = "ocr_procurement",
        categoryKey = "BUDGET_GEAR",
        categoryLabel = "Budgets, Forms & Equipment",
        title = "Receipt OCR, Scout Shop Orders & Patch Quotes",
        subtitle = "Snap vendor quotes/receipts, Scout Shop order list (ext. 1210), supply burn-rate, sponsors & mileage",
        icon = Icons.Outlined.ReceiptLong,
        keywords = "invoice victoria krott patch trophy sponsor mileage carryover",
    ),
    PixelToolboxEntry(
        id = "gear_totes_loans",
        categoryKey = "BUDGET_GEAR",
        categoryLabel = "Budgets, Forms & Equipment",
        title = "Equipment Totes, Unit Gear Loans & Trailer Manifest",
        subtitle = "District tote inventory, scale/first-aid expiration radar, unit loan sign-outs & vehicle load plan",
        icon = Icons.Outlined.Inventory2,
        keywords = "quartermaster trailer truck scale box loan coi facility",
    ),

    // 5. GUIDES, PROMO & DISTRICT SYNERGY
    PixelToolboxEntry(
        id = "leader_family_guides",
        categoryKey = "GUIDES_DISTRICT",
        categoryLabel = "Guides, Promo & District Synergy",
        title = "Leader Guides, Bilingual Family PDF & Placards",
        subtitle = "2-page unit leader packet, English/Spanish family guide, 8-up pocket passes & station placards",
        icon = Icons.Outlined.MenuBook,
        keywords = "spanish parent packing list qr poster",
    ),
    PixelToolboxEntry(
        id = "roundtable_promo",
        categoryKey = "GUIDES_DISTRICT",
        categoryLabel = "Guides, Promo & District Synergy",
        title = "Ambassador Promo, Roundtable Slides & Co-Pilot",
        subtitle = "Flyer/promo tracker, 2nd-Wed Roundtable projector & 4-slide deck, AI Chair Co-Pilot & calendar routing",
        icon = Icons.Outlined.CoPresent,
        keywords = "roundtable slide presentation ai deadline conflict",
    ),
    PixelToolboxEntry(
        id = "volunteer_shifts_comms",
        categoryKey = "GUIDES_DISTRICT",
        categoryLabel = "Guides, Promo & District Synergy",
        title = "Volunteer Shifts, Cross-Committee & Unit Outreach",
        subtitle = "Volunteer QR signup board, OA & Training synergy, Webelos bridge, advancement, service & certificates",
        icon = Icons.Outlined.Diversity3,
        keywords = "oa lodge baloo crossover thank you dinner hall of honor",
    ),
    PixelToolboxEntry(
        id = "crest_ergonomics",
        categoryKey = "GUIDES_DISTRICT",
        categoryLabel = "Guides, Promo & District Synergy",
        title = "Event Crest Studio & Outdoor Field Display",
        subtitle = "Customize PDF header crests & palettes, plus optional Winter-Glove & Night/Sunlight field modes",
        icon = Icons.Outlined.Palette,
        keywords = "theme crest logo patch color glove night sunlight",
    ),

    // 6. COUNCIL, FEDERATION & DATA VAULT
    PixelToolboxEntry(
        id = "federation_portal",
        categoryKey = "COUNCIL_VAULT",
        categoryLabel = "Council, Federation & Data Vault",
        title = "Multi-District Federation & Public Event Micro-Site",
        subtitle = "Frontier + Black Rock (ext. 1217) joint cost split, Council Cup & read-only ?portal= QR micro-site",
        icon = Icons.Outlined.Public,
        keywords = "black rock david mckeown brennan andrew nam portal microsite",
    ),
    PixelToolboxEntry(
        id = "rollover_annual_vault",
        categoryKey = "COUNCIL_VAULT",
        categoryLabel = "Council, Federation & Data Vault",
        title = "Full-Year Rollover, Year-in-Review & Backup Vault",
        subtitle = "1-click next-year rollover, Executive Year-in-Review PDF, Google Sheets, SHA-256 .fahcapsule & handover",
        icon = Icons.Outlined.Verified,
        keywords = "rollover 2028 annual report backup restore sheets binder fieldhouse",
    ),
)

private val TOOLBOX_CATEGORIES = listOf(
    "ALL" to "All Tools",
    "EVENT_OPS" to "Event Ops",
    "FIELD_CMD" to "Check-In & Field",
    "SAFETY" to "Safety & Range",
    "BUDGET_GEAR" to "Budgets & Gear",
    "GUIDES_DISTRICT" to "Guides & District",
    "COUNCIL_VAULT" to "Council & Vault",
)

@Composable
fun PixelToolboxScreen(
    state: ActivitiesHubState,
    activeToolId: String?,
    onSelectToolId: (String?) -> Unit,
    focusedActivityId: String?,
    onSelectActivity: (String?) -> Unit,
    snapshots: List<SnapshotSlot>,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSaveSnapshot: (String) -> Unit,
    onRestoreSnapshot: (SnapshotSlot) -> Unit,
    themeMode: String,
    winterGloveMode: Boolean,
    onCycleThemeMode: () -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleWinterGloveMode: () -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val activeEntry = remember(activeToolId) {
        activeToolId?.let { id -> PIXEL_TOOLBOX_ENTRIES.firstOrNull { it.id == id } }
    }

    if (activeEntry != null) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onSelectToolId(null) }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to Toolbox",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Toolbox")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = activeEntry.title,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = activeEntry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PixelSingleToolDetailContent(
                toolId = activeEntry.id,
                state = state,
                focusedActivityId = focusedActivityId,
                onSelectActivity = onSelectActivity,
                snapshots = snapshots,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onSaveSnapshot = onSaveSnapshot,
                onRestoreSnapshot = onRestoreSnapshot,
                themeMode = themeMode,
                winterGloveMode = winterGloveMode,
                onCycleThemeMode = onCycleThemeMode,
                onSelectThemeMode = onSelectThemeMode,
                onToggleWinterGloveMode = onToggleWinterGloveMode,
                onUpdateState = onUpdateState,
                onShowToast = onShowToast,
            )
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") }

    val filteredTools = remember(searchQuery, categoryFilter) {
        val q = searchQuery.trim()
        PIXEL_TOOLBOX_ENTRIES.filter { entry ->
            val catOk = categoryFilter == "ALL" || entry.categoryKey == categoryFilter
            val queryOk = q.isEmpty() ||
                entry.title.contains(q, ignoreCase = true) ||
                entry.subtitle.contains(q, ignoreCase = true) ||
                entry.keywords.contains(q, ignoreCase = true)
            catOk && queryOk
        }
    }

    val grouped = remember(filteredTools) {
        filteredTools.groupBy { it.categoryLabel }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search tools (Pinewood, First Aid, QR, Budget, PDF...)") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TOOLBOX_CATEGORIES.forEach { (key, label) ->
                FilterChip(
                    selected = categoryFilter == key,
                    onClick = { categoryFilter = key },
                    label = { Text(label) },
                )
            }
        }

        grouped.forEach { (catTitle, entries) ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = catTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                entries.forEach { entry ->
                    PixelCleanLinkCard(
                        icon = entry.icon,
                        title = entry.title,
                        subtitle = entry.subtitle,
                        onClick = { onSelectToolId(entry.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PixelSingleToolDetailContent(
    toolId: String,
    state: ActivitiesHubState,
    focusedActivityId: String?,
    onSelectActivity: (String?) -> Unit,
    snapshots: List<SnapshotSlot>,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSaveSnapshot: (String) -> Unit,
    onRestoreSnapshot: (SnapshotSlot) -> Unit,
    themeMode: String,
    winterGloveMode: Boolean,
    onCycleThemeMode: () -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleWinterGloveMode: () -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val focusedAct = remember(state.activities, focusedActivityId, state.selectedCycleYear) {
        focusedActivityId?.let { id -> state.activities.firstOrNull { it.id == id } }
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (toolId) {
            "pinewood_derby" -> {
                V1940TrackTimerBallotAndShowrunnerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1200DerbyPitRepairQueueCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                PromoAndOpsTab(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                    initialSection = "DERBY",
                )
            }

            "first_aid_meet" -> {
                PromoAndOpsTab(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                    initialSection = "FIRST_AID",
                )
                V1200ChiefJudgeAuditAndTieBreakerCard(
                    state = state,
                    onShowToast = onShowToast,
                )
            }

            "klondike_orienteering" -> {
                V700KlondikeScorerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1200TimedOrienteeringGridCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1820FishingDerbyCatchLedgerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V800CustomCompetitionCard(
                    state = state,
                    trackScope = ActivityTrack.SCOUTS_BSA,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "regatta_space" -> {
                V1820DoubleEliminationBracketCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V700CubSpringScorerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1820CampfireRunOrderAndSkitScreenerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "day_camp_5day" -> {
                V1830FiveDayCampPlanAndCrierCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1830FiveDaySupplyRationingCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                PromoAndOpsTab(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                    initialSection = "ROTATION",
                )
            }

            "qr_gate_scanner" -> {
                V1810UniversalScannerAndVolunteerTimeclockCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1810ExpressQrGateAndAvery5160Card(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1000CsvDeltaAndUnitCertificatesCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "multi_device_hq" -> {
                V1900MultiDeviceHqRoomCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1200NearbyMeshSyncCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1900LiveCommandPillControlCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "war_room_shelter" -> {
                V900LiveNwsVenueWeatherCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1100ShelterAccountabilityRollCallCard(
                    state = state,
                    isWeatherHoldActive = state.derbyAndCheckIn.lastWeatherHoldEpochMs > 0L,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V700TacticalDispatchCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1100FieldMarshalToolbarCard(onShowToast = onShowToast)
            }

            "trail_map_gps" -> {
                V1900OfflineVectorTrailMapCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1600ParkingBellAndNightVisionCard(
                    state = state,
                    themeMode = themeMode,
                    onCycleThemeMode = onCycleThemeMode,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1600LeaveNoTraceCheckoutCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V800LostAndFoundBoardCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "audio_watch_console" -> {
                V1500PixelWatch4FieldConsoleCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1940CampTruckCockpitBilingualAndAccessCard(
                    state = state,
                    focusedActivity = focusedAct,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V800VoiceFieldMemoAndBriefingCard(
                    state = state,
                    activeOrgSection = "FRONTIER_DISTRICT",
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "rata_range_command" -> {
                V2110RataRangeCommandScreen(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "safe_range" -> {
                V1900DressRehearsalSimulatorCard(
                    state = state,
                    focusedActivityId = focusedActivityId,
                    onShowToast = onShowToast,
                )
                V1100SafeAndRangePreflightCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1100ShootingSportsThroughputCard(state = state)
            }

            "day_camp_safety" -> {
                V1830DailyDenHeadcountParityCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1830HeatIndexHydrationBellCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1830NcapShortTermCampVaultCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1100EapAndEmsGateCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1100SiteCapacityMatrixCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "budget_deposits" -> {
                V1940FiscalForecasterAndBeaverVaultCard(
                    state = state,
                    focusedActivity = focusedAct,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1000GateDepositAndTransmittalCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1400AnnualFiscalRollupCard(
                    state = state,
                    onShowToast = onShowToast,
                )
                V1000CommissaryShoppingScalerCard(
                    state = state,
                    trackScope = focusedAct?.track ?: ActivityTrack.SCOUTS_BSA,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "ocr_procurement" -> {
                V1900SmartDocOcrTableImporterCard(
                    state = state,
                    focusedActivityId = focusedActivityId,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1400PatchVendorTierQuoteCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1200SupplyBurnRateLogCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1400InKindSponsorshipLedgerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1400CarryoverCreditTrackerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1400MileageReimbursementVoucherCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "gear_totes_loans" -> {
                V800GearLoanTrackerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1100GearToteExpirationRadarCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1400VehicleLoadManifestCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1700VanityDomainAndToteQrStickersCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V800FacilityAndCoiPacketCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "leader_family_guides" -> {
                V1300TwoPageLeaderGuideCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1940CampTruckCockpitBilingualAndAccessCard(
                    state = state,
                    focusedActivity = focusedAct,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1600EightUpPocketTrailPassCard(
                    state = state,
                    onShowToast = onShowToast,
                )
                V1200WeatherproofStationPlacardsCard(
                    state = state,
                    onShowToast = onShowToast,
                )
            }

            "roundtable_promo" -> {
                V900RoundtableProjectorModeCard(
                    state = state,
                    onShowToast = onShowToast,
                )
                V1300RoundtableSlideDeckExporterCard(
                    state = state,
                    onShowToast = onShowToast,
                )
                V1900HybridAiCoPilotCard(
                    state = state,
                    focusedActivityId = focusedActivityId,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1700NaturalLanguageCommandBarCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1700DateConflictAndAarCoPilotCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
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

            "volunteer_shifts_comms" -> {
                V700VolunteerShiftBoardCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1000SupportTeamChannelBlastCard(
                    state = state,
                    onShowToast = onShowToast,
                )
                V1700CredentialToStationMatcherCard(state = state)
                V1300CoLeadSharePortalCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1940CrossCommitteeSynergyCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1300WebelosCrossoverBridgeCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1300UnitOutreachRadarCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1820MidwayClassroomMatrixCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1300AdvancementTaggingCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1820ConservationServiceImpactCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1300VolunteerThankYouBatchCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1800HallOfHonorAndAnnualDinnerCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "crest_ergonomics" -> {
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

            "federation_portal" -> {
                V2000CouncilFederationAndMicroSiteCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            "rollover_annual_vault" -> {
                V2000RolloverExecutiveReportAndCapsuleVaultCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1700MonthlyDistrictCommitteeBriefCard(
                    state = state,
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
                V1800IncomingChairHandoverCapsuleCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V1800CrossDistrictTemplateExporterCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
                V700MasterCouncilBinderCard(
                    state = state,
                    onShowToast = onShowToast,
                )
                V700FrontierFieldhouseSyncCard(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                )
            }

            else -> {
                ActivitiesTab(
                    state = state,
                    onUpdateState = onUpdateState,
                    onShowToast = onShowToast,
                    focusedActivityId = focusedActivityId,
                    onSelectActivity = onSelectActivity,
                )
            }
        }
    }
}
