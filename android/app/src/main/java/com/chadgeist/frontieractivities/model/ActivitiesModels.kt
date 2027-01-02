package com.chadgeist.frontieractivities.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

object ActivityTrack {
    const val CUB_SCOUTS = "CUB_SCOUTS"
    const val SCOUTS_BSA = "SCOUTS_BSA"
    const val DAY_CAMP = "DAY_CAMP"

    fun label(track: String): String = when (track) {
        CUB_SCOUTS -> "Cub Scouts"
        SCOUTS_BSA -> "Scouts BSA"
        DAY_CAMP -> "District Day Camp"
        else -> "District Activity"
    }
}

object DateLockStatus {
    const val NEEDS_DATE = "NEEDS_DATE"
    const val PROPOSED_TO_COUNCIL = "PROPOSED_TO_COUNCIL"
    const val COUNCIL_LOCKED = "COUNCIL_LOCKED"
    const val DAY_CAMP_COUNCIL = "DAY_CAMP_COUNCIL"

    fun label(status: String): String = when (status) {
        PROPOSED_TO_COUNCIL -> "Proposed to Council"
        COUNCIL_LOCKED -> "Council Locked"
        DAY_CAMP_COUNCIL -> "Council Day Camp"
        else -> "Date Needed"
    }
}

object PromoStage {
    const val NOT_STARTED = "NOT_STARTED"
    const val DRAFT_READY = "DRAFT_READY"
    const val SENT_TO_AMBASSADOR = "SENT_TO_AMBASSADOR"
    const val ANNOUNCED_AT_RT = "ANNOUNCED_AT_RT"
    const val FINAL_PUSH = "FINAL_PUSH"

    val ordered = listOf(
        NOT_STARTED,
        DRAFT_READY,
        SENT_TO_AMBASSADOR,
        ANNOUNCED_AT_RT,
        FINAL_PUSH,
    )

    fun label(stage: String): String = when (stage) {
        DRAFT_READY -> "Flyer / Blurb Ready"
        SENT_TO_AMBASSADOR -> "Sent to Ambassador"
        ANNOUNCED_AT_RT -> "Announced at RT"
        FINAL_PUSH -> "Final Unit Push"
        else -> "Not Started"
    }

    fun next(stage: String): String {
        val idx = ordered.indexOf(stage)
        return if (idx < 0) DRAFT_READY else ordered[(idx + 1) % ordered.size]
    }
}

object UnitParticipationStage {
    const val NONE = "NONE"
    const val VERBAL_RT = "VERBAL_RT"
    const val REGISTERED = "REGISTERED"
    const val CHECKED_IN = "CHECKED_IN"

    val ordered = listOf(NONE, VERBAL_RT, REGISTERED, CHECKED_IN)

    fun label(stage: String): String = when (stage) {
        VERBAL_RT -> "Verbal Yes (RT)"
        REGISTERED -> "Registered ✓"
        CHECKED_IN -> "On-Site ✓"
        else -> "Not Signed Up"
    }

    fun next(stage: String): String {
        val idx = ordered.indexOf(stage)
        return if (idx < 0) VERBAL_RT else ordered[(idx + 1) % ordered.size]
    }
}

object TeamMemberStage {
    const val PROSPECT = "PROSPECT"
    const val ASKED = "ASKED"
    const val CONFIRMED = "CONFIRMED"
    const val APPOINTED = "APPOINTED"

    val ordered = listOf(PROSPECT, ASKED, CONFIRMED, APPOINTED)

    fun label(stage: String): String = when (stage) {
        ASKED -> "Asked / Invited"
        CONFIRMED -> "Confirmed"
        APPOINTED -> "Nominating Appointed"
        else -> "Prospect"
    }

    fun next(stage: String): String {
        val idx = ordered.indexOf(stage)
        return if (idx < 0) ASKED else ordered[(idx + 1) % ordered.size]
    }
}

object GearToteStatus {
    const val STORED_READY = "Stored Ready"
    const val STAGED = "Staged / Packed"
    const val ON_SITE = "On-Site Active"
    const val NEEDS_RESTOCK = "Needs Restock / Repair"

    val ordered = listOf(STORED_READY, STAGED, ON_SITE, NEEDS_RESTOCK)

    fun next(current: String): String {
        val idx = ordered.indexOf(current)
        return if (idx < 0) STAGED else ordered[(idx + 1) % ordered.size]
    }
}

object MeetingCadence {
    const val COUNCIL_ACTIVITIES = "COUNCIL_ACTIVITIES"
    const val DISTRICT_RT = "DISTRICT_RT"
    const val PROGRAM_KICKOFF = "PROGRAM_KICKOFF"
    const val EVENT_PLANNING = "EVENT_PLANNING"

    val ordered = listOf(COUNCIL_ACTIVITIES, DISTRICT_RT, PROGRAM_KICKOFF, EVENT_PLANNING)

    fun label(type: String): String = when (type) {
        COUNCIL_ACTIVITIES -> "Council Activities Committee"
        DISTRICT_RT -> "District Committee & Roundtable"
        PROGRAM_KICKOFF -> "Program Kickoff"
        else -> "Ad-Hoc Event Planning"
    }
}

data class ChairProfile(
    val name: String = "Chad D. Geist",
    val bsaId: String = "14690091",
    val roleTitle: String = "District Activities Lead",
    val districtName: String = "Frontier District",
    val councilName: String = "Hawk Mountain Council",
    val councilAddress: String = "Beaver Family Service Center, 5027 Pottsville Pike, Reading, PA 19605",
    val termYear: String = "2027",
    val nominatingAppointedDate: String = "",
)

data class LeadershipContact(
    val id: String,
    val roleTitle: String,
    val relationship: String,
    val personName: String = "",
    val phone: String = "",
    val email: String = "",
    val notes: String = "",
)

data class DistrictUnitEntry(
    val id: String,
    val unitLabel: String,
    val unitType: String, // "PACK" or "TROOP"
)

data class ChecklistTask(
    val id: String,
    val title: String,
    val done: Boolean = false,
)

data class RunOfShowBlock(
    val id: String,
    val timeLabel: String,
    val title: String,
    val ownerRole: String = "",
    val done: Boolean = false,
)

data class DistrictActivity(
    val id: String,
    val title: String,
    val track: String,
    val categoryKey: String,
    val cycleYear: Int,
    val seasonLabel: String,
    val targetDate: String = "",
    val isOvernightEvent: Boolean = false,
    val dateLockStatus: String = DateLockStatus.NEEDS_DATE,
    val councilSubmittedDate: String = "",
    val venue: String = "",
    val registrationUrl: String = "",
    val feePerYouth: Double = 0.0,
    val fixedCostEstimate: Double = 0.0,
    val perScoutVariableCost: Double = 0.0,
    val expectedYouthForBudget: Int = 40,
    val leadMemberId: String = "",
    val promoStage: String = PromoStage.NOT_STARTED,
    val promoNotes: String = "",
    val expectedUnits: Int = 0,
    val checkedInUnits: Int = 0,
    val checkedInYouth: Int = 0,
    val checkedInAdults: Int = 0,
    val budgetIncome: Double = 0.0,
    val budgetExpenses: Double = 0.0,
    val budgetNotes: String = "",
    val unitParticipation: Map<String, String> = emptyMap(),
    val safePreflightChecks: List<String> = emptyList(),
    val checklist: List<ChecklistTask> = emptyList(),
    val runOfShow: List<RunOfShowBlock> = emptyList(),
    val advancementTags: List<String> = emptyList(),
    val packingListNotes: String = "",
    val checkInLogisticsNotes: String = "",
    val aarKeep: String = "",
    val aarFix: String = "",
    val aarNotes: String = "",
    val googleCalendarEventId: String = "",
    val deviceCalendarEventId: Long = 0L,
    val coverPhotoKey: String = "AUTO",
    val coverPhotoDataUrl: String = "",
)

data class SupportTeamMember(
    val id: String,
    val name: String,
    val focusTrack: String,
    val assignedActivityId: String = "",
    val roleTitle: String,
    val phone: String = "",
    val email: String = "",
    val stage: String = TeamMemberStage.PROSPECT,
    val appointedDate: String = "",
    val radioChannel: String = "Ch 1 HQ",
    val arrivalTime: String = "7:45 AM",
    val stationGearNotes: String = "",
    val notes: String = "",
    val eventsServedCount: Int = 0,
    val serviceHours: Int = 0,
    val credentialTags: List<String> = emptyList(),
    val yptExpirationDate: String = "",
    val specialtyCertExpirationDate: String = "",
)

data class FirstAidPatrolScore(
    val id: String,
    val unitLabel: String,
    val patrolName: String,
    val scenarioTitle: String,
    val sceneSafety20: Int,
    val primarySkill40: Int,
    val teamwork20: Int,
    val emsTransport20: Int,
    val judgeNotes: String = "",
    val scoredAtDate: String = "",
) {
    val totalScore: Int
        get() = (sceneSafety20 + primarySkill40 + teamwork20 + emsTransport20).coerceIn(0, 100)
}

data class MultiStationPatrolStanding(
    val unitLabel: String,
    val patrolName: String,
    val stationsCompleted: Int,
    val cumulativePoints: Int,
    val averageScore: Double,
    val tieBreakerClinicalPoints: Int,
)

data class FirstAidMeetState(
    val stationName: String = "Station 1",
    val problemDurationSec: Int = 720,
    val activeScenarioTitle: String = "Scenario 1: Trail Trauma & Splinting",
    val scenarios: List<String> = listOf(
        "Scenario 1: Trail Trauma & Splinting",
        "Scenario 2: Severe Bleeding & Shock",
        "Scenario 3: Hypothermia & Cold Exposure",
        "Scenario 4: Heat Exhaustion & Dehydration",
        "Scenario 5: Anaphylaxis & Airway Triage",
    ),
    val patrolScores: List<FirstAidPatrolScore> = emptyList(),
    val importedStationScores: Map<String, List<FirstAidPatrolScore>> = emptyMap(),
    val liveRoom: com.chadgeist.frontieractivities.util.LiveMeetRoomState =
        com.chadgeist.frontieractivities.util.LiveMeetRoomState(),
)

data class UnitEventCheckIn(
    val id: String,
    val activityId: String,
    val unitLabel: String,
    val youthCount: Int = 0,
    val adultCount: Int = 0,
    val paidVerified: Boolean = false,
    val twoDeepVerified: Boolean = true,
)

data class DerbyRankHeat(
    val id: String,
    val rankLabel: String,
    val timeLabel: String,
    val status: String = "QUEUED", // QUEUED, ON_TRACK, DONE
)

data class DerbyAwardEntry(
    val id: String,
    val awardTitle: String,
    val carNumber: String = "",
    val unitLabel: String = "",
)

data class DerbyAndCheckInState(
    val carsPassedInspection: Int = 0,
    val carsInPitRepair: Int = 0,
    val heatsCompleted: Int = 0,
    val currentHeatLabel: String = "Scale & Inspection Open",
    val unitCheckIns: List<UnitEventCheckIn> = emptyList(),
    val rankHeats: List<DerbyRankHeat> = defaultDerbyRankHeats(),
    val awards: List<DerbyAwardEntry> = defaultDerbyAwards(),
    val derbyCars: List<com.chadgeist.frontieractivities.util.DerbyCarEntry> = emptyList(),
    val perfectNHeats: List<com.chadgeist.frontieractivities.util.DerbyPerfectNHeat> = emptyList(),
    val lastWeatherHoldEpochMs: Long = 0L,
)

fun defaultDerbyRankHeats(): List<DerbyRankHeat> = listOf(
    DerbyRankHeat("dh-lions", "Lions Rank Heats", "9:30 AM"),
    DerbyRankHeat("dh-tigers", "Tigers Rank Heats", "9:55 AM"),
    DerbyRankHeat("dh-wolves", "Wolves Rank Heats", "10:20 AM"),
    DerbyRankHeat("dh-bears", "Bears Rank Heats", "10:45 AM"),
    DerbyRankHeat("dh-webelos", "Webelos Rank Heats", "11:10 AM"),
    DerbyRankHeat("dh-aol", "Arrow of Light Heats", "11:35 AM"),
    DerbyRankHeat("dh-finals", "Frontier Grand Championship Finals", "12:00 PM"),
)

fun defaultDerbyAwards(): List<DerbyAwardEntry> = listOf(
    DerbyAwardEntry("aw-1", "1st Place District Speed Champion"),
    DerbyAwardEntry("aw-2", "2nd Place District Speed"),
    DerbyAwardEntry("aw-3", "3rd Place District Speed"),
    DerbyAwardEntry("aw-4", "Best Scout Craftsmanship"),
    DerbyAwardEntry("aw-5", "Best Paint & Finish"),
    DerbyAwardEntry("aw-6", "Most Creative / Original Design"),
)

data class EventGearTote(
    val id: String,
    val label: String,
    val category: String,
    val status: String = GearToteStatus.STORED_READY,
    val holderOrLocation: String = "",
    val inspectionKind: String = "",
    val lastInspectedDate: String = "",
    val expirationOrCalibrationDate: String = "",
    val inspectionNotes: String = "",
)

data class DayCampSupportItem(
    val id: String,
    val title: String,
    val category: String = "ACTIVITY_STATION",
    val neededCount: Int = 1,
    val filledCount: Int = 0,
    val assignedSummary: String = "",
    val status: String = "OPEN",
    val notes: String = "",
)

data class MeetingNote(
    val id: String,
    val cadenceType: String,
    val date: String,
    val summary: String,
    val decisions: String = "",
    val followUp: String = "",
)

data class CommitteeActionItem(
    val id: String,
    val title: String,
    val ownerLabel: String = "Chad Geist",
    val dueDate: String = "",
    val done: Boolean = false,
)

data class TermChecklistItem(
    val id: String,
    val title: String,
    val done: Boolean = false,
)

data class ActivitiesHubState(
    val schemaVersion: Int = 6,
    val updatedAtEpochMs: Long = 0L,
    val selectedCycleYear: Int = 2027,
    val privacyShieldActive: Boolean = false,
    val deletedActivityIds: List<String> = emptyList(),
    val profile: ChairProfile = ChairProfile(),
    val leadershipContacts: List<LeadershipContact> = emptyList(),
    val frontierUnits: List<DistrictUnitEntry> = emptyList(),
    val activities: List<DistrictActivity> = emptyList(),
    val teamMembers: List<SupportTeamMember> = emptyList(),
    val firstAidMeet: FirstAidMeetState = FirstAidMeetState(),
    val derbyAndCheckIn: DerbyAndCheckInState = DerbyAndCheckInState(),
    val gearTotes: List<EventGearTote> = emptyList(),
    val medicalScenarios: List<com.chadgeist.frontieractivities.util.MedicalScenarioCard> = emptyList(),
    val venueDirectory: List<com.chadgeist.frontieractivities.util.VenuePlaybook> = emptyList(),
    val rotationConfig: com.chadgeist.frontieractivities.util.RotationMatrixConfig =
        com.chadgeist.frontieractivities.util.RotationMatrixConfig(),
    val procurementItems: List<com.chadgeist.frontieractivities.util.ProcurementItem> = emptyList(),
    val venueMapPins: List<com.chadgeist.frontieractivities.util.VenueMapPin> = emptyList(),
    val expenseLedger: List<com.chadgeist.frontieractivities.util.ExpenseLedgerItem> = emptyList(),
    val publicEventBoard: com.chadgeist.frontieractivities.util.PublicEventBoardState =
        com.chadgeist.frontieractivities.util.PublicEventBoardState(),
    val safetyIncidents: List<com.chadgeist.frontieractivities.util.SafetyIncidentEntry> = emptyList(),
    val volunteerShiftBoard: com.chadgeist.frontieractivities.util.VolunteerShiftBoardState =
        com.chadgeist.frontieractivities.util.VolunteerShiftBoardState(),
    val klondikeDerby: com.chadgeist.frontieractivities.util.KlondikeDerbyState =
        com.chadgeist.frontieractivities.util.KlondikeDerbyState(),
    val cubSpringDerby: com.chadgeist.frontieractivities.util.CubSpringDerbyState =
        com.chadgeist.frontieractivities.util.CubSpringDerbyState(),
    val unitBoardSubmissions: List<com.chadgeist.frontieractivities.util.UnitBoardSubmission> = emptyList(),
    val tacticalDispatches: List<com.chadgeist.frontieractivities.util.TacticalDispatchAlert> = emptyList(),
    val lastFieldhouseSyncIso: String = "",
    val facilityRequests: List<com.chadgeist.frontieractivities.util.FacilityCoiRequestEntry> = emptyList(),
    val gearLoans: List<com.chadgeist.frontieractivities.util.GearLoanEntry> = emptyList(),
    val voiceFieldMemos: List<com.chadgeist.frontieractivities.util.VoiceFieldMemo> = emptyList(),
    val customCompetitions: List<com.chadgeist.frontieractivities.util.CustomCompetition> = emptyList(),
    val lostAndFoundItems: List<com.chadgeist.frontieractivities.util.LostAndFoundItem> = emptyList(),
    val gateDeposits: List<com.chadgeist.frontieractivities.util.EventGateDepositEnvelope> = emptyList(),
    val csvImportSnapshots: List<com.chadgeist.frontieractivities.util.CsvSnapshotHistory> = emptyList(),
    val orgCalendarRouting: com.chadgeist.frontieractivities.util.OrgCalendarRoutingConfig =
        com.chadgeist.frontieractivities.util.OrgCalendarRoutingConfig(),
    val safeRangeSignOffs: List<com.chadgeist.frontieractivities.util.SafeRangePreflightRecord> = emptyList(),
    val shelterRollCalls: List<com.chadgeist.frontieractivities.util.ShelterAccountabilityEntry> = emptyList(),
    val siteCapacityZones: List<com.chadgeist.frontieractivities.util.SiteCapacityZone> = emptyList(),
    val eapCards: List<com.chadgeist.frontieractivities.util.EmergencyActionPlanConfig> = emptyList(),
    val derbyPitQueue: List<com.chadgeist.frontieractivities.util.DerbyPitRepairItem> = emptyList(),
    val orienteeringConfig: com.chadgeist.frontieractivities.util.OrienteeringCourseConfig =
        com.chadgeist.frontieractivities.util.OrienteeringCourseConfig(),
    val orienteeringRuns: List<com.chadgeist.frontieractivities.util.OrienteeringTrailRun> = emptyList(),
    val supplyBurnLog: List<com.chadgeist.frontieractivities.util.SupplyBurnRateItem> = emptyList(),
    val coLeadBoard: com.chadgeist.frontieractivities.util.CoLeadShareBoardState =
        com.chadgeist.frontieractivities.util.CoLeadShareBoardState(),
    val unitOutreachLogs: List<com.chadgeist.frontieractivities.util.UnitOutreachTouchpoint> = emptyList(),
    val crossoverBridges: List<com.chadgeist.frontieractivities.util.WebelosCrossoverBridgeEntry> = emptyList(),
    val patchQuoteSheets: List<com.chadgeist.frontieractivities.util.PatchVendorQuoteEntry> = emptyList(),
    val inKindSponsorships: List<com.chadgeist.frontieractivities.util.InKindSponsorshipEntry> = emptyList(),
    val vehicleLoadManifest: List<com.chadgeist.frontieractivities.util.VehicleLoadManifestItem> = emptyList(),
    val carryoverCredits: List<com.chadgeist.frontieractivities.util.CarryoverInventoryCreditItem> = emptyList(),
    val mileageLogs: List<com.chadgeist.frontieractivities.util.MileageTripEntry> = emptyList(),
    val lntCheckouts: List<com.chadgeist.frontieractivities.util.LntCheckoutEntry> = emptyList(),
    val parkingTraffic: com.chadgeist.frontieractivities.util.ParkingTrafficConfig =
        com.chadgeist.frontieractivities.util.ParkingTrafficConfig(),
    val gymTvSignage: com.chadgeist.frontieractivities.util.GymTvSignageConfig =
        com.chadgeist.frontieractivities.util.GymTvSignageConfig(),
    val vanityBaseUrl: String = "",
    val crestStudio: com.chadgeist.frontieractivities.util.EventCrestStudioConfig =
        com.chadgeist.frontieractivities.util.EventCrestStudioConfig(),
    val hallOfHonorArchives: List<com.chadgeist.frontieractivities.util.HallOfHonorYearArchive> = emptyList(),
    val volunteerTimeclock: List<com.chadgeist.frontieractivities.util.VolunteerTimeclockSession> = emptyList(),
    val fishingCatches: List<com.chadgeist.frontieractivities.util.FishingCatchEntry> = emptyList(),
    val midwayClassrooms: List<com.chadgeist.frontieractivities.util.MidwayClassroomEntry> = emptyList(),
    val campfireProgram: List<com.chadgeist.frontieractivities.util.CampfireProgramItem> = emptyList(),
    val conservationLogs: List<com.chadgeist.frontieractivities.util.ConservationServiceEntry> = emptyList(),
    val dayCampWeekPlan: com.chadgeist.frontieractivities.util.DayCampWeekPlanConfig =
        com.chadgeist.frontieractivities.util.DayCampWeekPlanConfig(),
    val dayCampParityLogs: List<com.chadgeist.frontieractivities.util.DailyDenParityRecord> = emptyList(),
    val hydrationBellConfig: com.chadgeist.frontieractivities.util.HydrationBellConfig =
        com.chadgeist.frontieractivities.util.HydrationBellConfig(),
    val campSupplyRations: List<com.chadgeist.frontieractivities.util.DailySupplyRationItem> = emptyList(),
    val ncapReadiness: com.chadgeist.frontieractivities.util.NcapShortTermCampConfig =
        com.chadgeist.frontieractivities.util.NcapShortTermCampConfig(),
    val aiCoPilotDrafts: List<com.chadgeist.frontieractivities.util.AiCoPilotDraft> = emptyList(),
    val hqCommandRoom: com.chadgeist.frontieractivities.util.HqCommandRoomConfig =
        com.chadgeist.frontieractivities.util.HqCommandRoomConfig(),
    val offlineTrailMap: com.chadgeist.frontieractivities.util.OfflineTrailMapConfig =
        com.chadgeist.frontieractivities.util.OfflineTrailMapConfig(),
    val liveCommandPill: com.chadgeist.frontieractivities.util.LiveCommandPillConfig =
        com.chadgeist.frontieractivities.util.LiveCommandPillConfig(),
    val trackTimerAndBallot: com.chadgeist.frontieractivities.util.TrackTimerAndBallotConfig =
        com.chadgeist.frontieractivities.util.TrackTimerAndBallotConfig(),
    val crossCommitteeSynergy: com.chadgeist.frontieractivities.util.CrossCommitteeSynergyConfig =
        com.chadgeist.frontieractivities.util.CrossCommitteeSynergyConfig(),
    val fiscalForecastAndVault: com.chadgeist.frontieractivities.util.FiscalForecastAndVaultConfig =
        com.chadgeist.frontieractivities.util.FiscalForecastAndVaultConfig(),
    val accessibilityAndCockpit: com.chadgeist.frontieractivities.util.AccessibilityAndCockpitConfig =
        com.chadgeist.frontieractivities.util.AccessibilityAndCockpitConfig(),
    val councilFederation: com.chadgeist.frontieractivities.util.CouncilFederationHubConfig =
        com.chadgeist.frontieractivities.util.CouncilFederationHubConfig(),
    val rollingCheckpoints: List<com.chadgeist.frontieractivities.util.RollingWorkspaceCheckpoint> = emptyList(),
    val showCleanEventPhotos: Boolean = true,
    val rataRangeCommand: com.chadgeist.frontieractivities.util.RataRangeCommandConfig =
        com.chadgeist.frontieractivities.util.RataRangeCommandConfig(),
    val dayCampSupport: List<DayCampSupportItem> = emptyList(),
    val meetingNotes: List<MeetingNote> = emptyList(),
    val actionItems: List<CommitteeActionItem> = emptyList(),
    val termChecklist: List<TermChecklistItem> = emptyList(),
)

enum class HorizonVerdictTone {
    GOOD,
    WARN,
    URGENT,
    NEUTRAL,
}

data class HorizonAssessment(
    val badge: String,
    val detail: String,
    val tone: HorizonVerdictTone,
    val daysUntil: Long?,
    val monthsUntil: Long?,
    val meetsEighteenMonthRule: Boolean,
)

data class AutoMilestoneGate(
    val offsetDays: Long,
    val label: String,
    val dueDate: LocalDate,
    val daysFromToday: Long,
    val isPastDue: Boolean,
    val isSatisfied: Boolean,
)

data class BreakEvenAnalysis(
    val exactBreakEvenPerScout: Double,
    val recommendedFeeWithBuffer: Double,
    val earlyBirdFee: Double,
    val walkInLateFee: Double,
    val totalEstimatedCost: Double,
    val projectedNetAtRecommended: Double,
)

object ActivitiesDomainLogic {

    const val EIGHTEEN_MONTH_MIN_DAYS = 540L
    const val WEATHER_HOLD_DURATION_MS = 30L * 60L * 1000L

    val SAFE_AND_PERMIT_ITEMS = listOf(
        "safe-supervision" to "S • Supervision: Qualified 21+ two-deep leadership & ratio verified",
        "safe-assessment" to "A • Assessment: Hazards, weather backup & site boundaries reviewed",
        "safe-fitness" to "F • Fitness & Skill: Age-appropriate stations & AHMR health screening",
        "safe-equipment" to "E • Equipment & Env: Safe gear, hydration, shade/shelter & LNT plan",
        "permit-coi" to "Facility Reservation & Council Certificate of Insurance (COI) confirmed",
        "permit-emt" to "Qualified Event Health Officer / EMT & First-Aid HQ designated",
        "permit-radio" to "FRS/GMRS Radio Net & Emergency Hospital Escalation Card posted",
        "permit-stca" to "Overnight Only: 5-Year Short-Term Camp Administrator (STCA) & NCAP compliance",
    )

    fun parseIsoDate(raw: String): LocalDate? {
        val clean = raw.trim()
        if (clean.isBlank()) return null
        return runCatching { LocalDate.parse(clean) }.getOrNull()
    }

    fun evaluateEighteenMonthRule(
        activity: DistrictActivity,
        today: LocalDate = LocalDate.now(),
    ): HorizonAssessment {
        if (activity.track == ActivityTrack.DAY_CAMP || activity.dateLockStatus == DateLockStatus.DAY_CAMP_COUNCIL) {
            val date = parseIsoDate(activity.targetDate)
            val days = date?.let { ChronoUnit.DAYS.between(today, it) }
            val months = date?.let { ChronoUnit.MONTHS.between(today, it) }
            return HorizonAssessment(
                badge = "Day Camp Ops Support",
                detail = if (date != null) "Council Day Camp date: ${activity.targetDate}" else "Await District Day Camp Lead dates",
                tone = HorizonVerdictTone.NEUTRAL,
                daysUntil = days,
                monthsUntil = months,
                meetsEighteenMonthRule = true,
            )
        }

        val eventDate = parseIsoDate(activity.targetDate)
        if (eventDate == null) {
            val earliest18m = today.plusMonths(18)
            return HorizonAssessment(
                badge = "Date Needed (18m Rule)",
                detail = "Select & submit to Council Activities Committee (18m horizon: $earliest18m+)",
                tone = HorizonVerdictTone.URGENT,
                daysUntil = null,
                monthsUntil = null,
                meetsEighteenMonthRule = false,
            )
        }

        val days = ChronoUnit.DAYS.between(today, eventDate)
        val months = ChronoUnit.MONTHS.between(today, eventDate)
        val submittedDate = parseIsoDate(activity.councilSubmittedDate)
        val submittedAdvanceDays = if (submittedDate != null) {
            ChronoUnit.DAYS.between(submittedDate, eventDate)
        } else {
            days
        }

        return when (activity.dateLockStatus) {
            DateLockStatus.COUNCIL_LOCKED -> {
                if (submittedAdvanceDays >= EIGHTEEN_MONTH_MIN_DAYS) {
                    HorizonAssessment(
                        badge = "Locked ≥18m ✓",
                        detail = "${months}m out (${activity.targetDate}) • Council approved",
                        tone = HorizonVerdictTone.GOOD,
                        daysUntil = days,
                        monthsUntil = months,
                        meetsEighteenMonthRule = true,
                    )
                } else {
                    HorizonAssessment(
                        badge = "Locked (<18m)",
                        detail = "${months}m out (${activity.targetDate}) • Locked inside 18m window",
                        tone = HorizonVerdictTone.GOOD,
                        daysUntil = days,
                        monthsUntil = months,
                        meetsEighteenMonthRule = true,
                    )
                }
            }

            DateLockStatus.PROPOSED_TO_COUNCIL -> {
                HorizonAssessment(
                    badge = "Proposed (${months}m)",
                    detail = "Submitted for Council Activities Committee approval (${activity.targetDate})",
                    tone = HorizonVerdictTone.WARN,
                    daysUntil = days,
                    monthsUntil = months,
                    meetsEighteenMonthRule = submittedAdvanceDays >= EIGHTEEN_MONTH_MIN_DAYS,
                )
            }

            else -> {
                if (days < EIGHTEEN_MONTH_MIN_DAYS) {
                    HorizonAssessment(
                        badge = "Inside 18m (${months}m) — Lock Now",
                        detail = "Target ${activity.targetDate} is under 18m out and not yet submitted to Council",
                        tone = HorizonVerdictTone.URGENT,
                        daysUntil = days,
                        monthsUntil = months,
                        meetsEighteenMonthRule = false,
                    )
                } else {
                    HorizonAssessment(
                        badge = "≥18m Out (${months}m) — Submit",
                        detail = "Ready to propose ${activity.targetDate} to Council Activities Committee",
                        tone = HorizonVerdictTone.WARN,
                        daysUntil = days,
                        monthsUntil = months,
                        meetsEighteenMonthRule = false,
                    )
                }
            }
        }
    }

    /**
     * Automatically computes backdated planning countdown gates once an event has a targetDate.
     */
    fun computeAutoMilestones(
        activity: DistrictActivity,
        today: LocalDate = LocalDate.now(),
    ): List<AutoMilestoneGate> {
        val target = parseIsoDate(activity.targetDate) ?: return emptyList()
        val hasVenue = activity.venue.isNotBlank()
        val hasRegLink = activity.registrationUrl.isNotBlank()
        val hasPromo = activity.promoStage != PromoStage.NOT_STARTED
        val checklistPct = if (activity.checklist.isEmpty()) 0.0
        else activity.checklist.count { it.done }.toDouble() / activity.checklist.size.toDouble()
        val safeReady = activity.safePreflightChecks.size >= 4

        val specs = listOf(
            Triple(540L, "-18m: Council Activities Committee Date Lock", activity.dateLockStatus == DateLockStatus.COUNCIL_LOCKED || activity.track == ActivityTrack.DAY_CAMP),
            Triple(90L, "-90d: Venue Reservation & COI Request", hasVenue),
            Triple(60L, "-60d: DE Council Registration Link Live", hasRegLink),
            Triple(45L, "-45d: District Ambassador Flyer & Roundtable Push", hasPromo),
            Triple(30L, "-30d: Patch, Ribbon & Trophy Order Cutoff", checklistPct >= 0.5),
            Triple(14L, "-14d: Unit Headcount & Station Supply Tote Check", checklistPct >= 0.75),
            Triple(7L, "-7d: SAFE Pre-Flight & Medical Officer Confirmed", safeReady),
        )

        return specs.map { (offset, label, satisfied) ->
            val due = target.minusDays(offset)
            val daysFromToday = ChronoUnit.DAYS.between(today, due)
            AutoMilestoneGate(
                offsetDays = offset,
                label = label,
                dueDate = due,
                daysFromToday = daysFromToday,
                isPastDue = daysFromToday < 0L && !satisfied,
                isSatisfied = satisfied,
            )
        }
    }

    /**
     * Calculates no-deficit Scouting event pricing with a 10% contingency cushion.
     */
    fun computeBreakEvenFee(
        fixedCost: Double,
        variablePerScout: Double,
        expectedYouth: Int,
    ): BreakEvenAnalysis {
        val safeYouth = expectedYouth.coerceAtLeast(1)
        val safeFixed = fixedCost.coerceAtLeast(0.0)
        val safeVar = variablePerScout.coerceAtLeast(0.0)
        val totalCost = safeFixed + safeVar * safeYouth
        val exactBreakEven = totalCost / safeYouth.toDouble()
        val buffered = ceil(exactBreakEven * 1.10)
        val earlyBird = ceil(exactBreakEven).coerceAtLeast(buffered - 2.0).coerceAtLeast(0.0)
        val walkIn = (buffered + 5.0)
        val projectedNet = (buffered * safeYouth) - totalCost
        return BreakEvenAnalysis(
            exactBreakEvenPerScout = exactBreakEven,
            recommendedFeeWithBuffer = buffered,
            earlyBirdFee = earlyBird,
            walkInLateFee = walkIn,
            totalEstimatedCost = totalCost,
            projectedNetAtRecommended = projectedNet,
        )
    }

    fun buildDeRegistrationSetupBrief(
        activity: DistrictActivity,
        profile: ChairProfile,
    ): String {
        val analysis = computeBreakEvenFee(
            fixedCost = activity.fixedCostEstimate,
            variablePerScout = activity.perScoutVariableCost,
            expectedYouth = activity.expectedYouthForBudget,
        )
        val target = parseIsoDate(activity.targetDate)
        val regOpen = target?.minusDays(60)?.toString() ?: "60 days prior"
        val earlyCutoff = target?.minusDays(21)?.toString() ?: "21 days prior"
        val closeDate = target?.minusDays(5)?.toString() ?: "5 days prior"

        return buildString {
            append("HAWK MOUNTAIN COUNCIL • EVENT REGISTRATION & BUDGET SETUP SHEET\n")
            append("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406\n")
            append("District: ${profile.districtName} • Submitted by: ${profile.name} (${profile.roleTitle})\n")
            append("To: Abby Rose Wertman (Frontier DE, ext. 1233) • Linda Preston (Accounting, ext. 1212)\n")
            append("CC: Victoria Krott (Registration/Scout Shop, ext. 1210) • Cole Mitchell (Camping Support, ext. 1218)\n")
            append("────────────────────────────────────────────\n\n")
            append("1. EVENT & CALENDAR DETAILS\n")
            append("• Event Title: ${profile.districtName} ${activity.title} (${activity.cycleYear})\n")
            append("• Program Track: ${ActivityTrack.label(activity.track)}\n")
            append("• Target Date: ${activity.targetDate.ifBlank { "TBD" }} (${DateLockStatus.label(activity.dateLockStatus)})\n")
            append("• Venue / Facility: ${activity.venue.ifBlank { "TBD" }}\n")
            append("• Format: ${if (activity.isOvernightEvent) "Overnight Short-Term Camp (STCA Required)" else "Single-Day District Activity"}\n\n")
            append("2. REGISTRATION WINDOWS\n")
            append("• Registration Live Date (-60d): $regOpen\n")
            append("• Early-Bird Cutoff (-21d): $earlyCutoff\n")
            append("• Online Registration Close (-5d): $closeDate\n\n")
            append("3. NO-DEFICIT BUDGET & RECOMMENDED FEE TIERS\n")
            append("• Conservative Youth Basis: ${activity.expectedYouthForBudget} Scouts\n")
            append("• Fixed Costs (Venue/Track/EMT/Facilities): $%.2f\n".format(activity.fixedCostEstimate))
            append("• Variable Cost per Youth (Patch/Ribbons/Supplies): $%.2f\n".format(activity.perScoutVariableCost))
            append("• Total Estimated Expense: $%.2f (Exact Break-Even: $%.2f / Scout)\n".format(analysis.totalEstimatedCost, analysis.exactBreakEvenPerScout))
            append("• Recommended Regular Scout Fee (10%% cushion): $%.2f\n".format(analysis.recommendedFeeWithBuffer))
            append("• Early-Bird Fee: $%.2f • Late / Walk-In Fee: $%.2f\n".format(analysis.earlyBirdFee, analysis.walkInLateFee))
            append("• Projected Contingency Surplus at Basis: +$%.2f\n".format(analysis.projectedNetAtRecommended))
            if (activity.budgetNotes.isNotBlank()) {
                append("• Accounting / Patch Notes: ${activity.budgetNotes}\n")
            }
        }
    }

    fun buildUnitsToNudgeBrief(
        activity: DistrictActivity,
        frontierUnits: List<DistrictUnitEntry>,
    ): String {
        val relevantUnits = frontierUnits.filter { u ->
            when (activity.track) {
                ActivityTrack.CUB_SCOUTS, ActivityTrack.DAY_CAMP -> u.unitType == "PACK"
                ActivityTrack.SCOUTS_BSA -> u.unitType == "TROOP"
                else -> true
            }
        }
        val registered = relevantUnits.filter {
            val st = activity.unitParticipation[it.id] ?: UnitParticipationStage.NONE
            st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
        }
        val verbal = relevantUnits.filter {
            (activity.unitParticipation[it.id] ?: UnitParticipationStage.NONE) == UnitParticipationStage.VERBAL_RT
        }
        val missing = relevantUnits.filter {
            (activity.unitParticipation[it.id] ?: UnitParticipationStage.NONE) == UnitParticipationStage.NONE
        }

        return buildString {
            append("📣 ${activity.title} (${activity.targetDate.ifBlank { "Date TBD" }}) — Frontier Attendance Pulse\n")
            append("Registered (${registered.size}/${relevantUnits.size}): ${registered.joinToString(", ") { it.unitLabel }.ifBlank { "None yet" }}\n")
            if (verbal.isNotEmpty()) {
                append("Verbal Yes at RT — Need Online Reg (${verbal.size}): ${verbal.joinToString(", ") { it.unitLabel }}\n")
            }
            append("Units Still Needing Ambassador / Commissioner Invite (${missing.size}): ${missing.joinToString(", ") { it.unitLabel }.ifBlank { "100% of Frontier units signed up!" }}")
        }
    }

    /**
     * Multi-Judge First Aid Meet Offline QR Encoder & Decoder:
     * Format: FAH1|FA|<StationName>|<Unit>~<Patrol>~<S>~<P>~<T>~<E>;...
     */
    fun encodeFirstAidStationQr(
        stationName: String,
        scores: List<FirstAidPatrolScore>,
    ): String {
        val cleanStation = stationName.replace(Regex("[|~;\\n]"), " ").trim().ifBlank { "Station 1" }.take(28)
        val rows = scores.joinToString(";") { s ->
            val u = s.unitLabel.replace(Regex("[|~;\\n]"), " ").trim().take(18)
            val p = s.patrolName.replace(Regex("[|~;\\n]"), " ").trim().take(20)
            "$u~$p~${s.sceneSafety20}~${s.primarySkill40}~${s.teamwork20}~${s.emsTransport20}"
        }
        return "FAH1|FA|$cleanStation|$rows"
    }

    fun parseFirstAidStationQr(raw: String): Pair<String, List<FirstAidPatrolScore>>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("FAH1|FA|")) return null
        val parts = trimmed.split("|")
        if (parts.size < 4) return null
        val stationName = parts[2].trim().ifBlank { "Imported Station" }
        val rowsRaw = parts[3].trim()
        if (rowsRaw.isBlank()) return stationName to emptyList()

        val parsed = rowsRaw.split(";").mapNotNull { entry ->
            val fields = entry.split("~")
            if (fields.size < 6) return@mapNotNull null
            val unit = fields[0].trim()
            val patrol = fields[1].trim()
            if (patrol.isBlank()) return@mapNotNull null
            FirstAidPatrolScore(
                id = "imp-${stationName.hashCode()}-$unit-$patrol",
                unitLabel = unit.ifBlank { "Troop" },
                patrolName = patrol,
                scenarioTitle = stationName,
                sceneSafety20 = fields[2].toIntOrNull()?.coerceIn(0, 20) ?: 0,
                primarySkill40 = fields[3].toIntOrNull()?.coerceIn(0, 40) ?: 0,
                teamwork20 = fields[4].toIntOrNull()?.coerceIn(0, 20) ?: 0,
                emsTransport20 = fields[5].toIntOrNull()?.coerceIn(0, 20) ?: 0,
            )
        }
        return stationName to parsed
    }

    fun computeMultiStationStandings(
        firstAidState: FirstAidMeetState,
    ): List<MultiStationPatrolStanding> {
        val mergedByStation = linkedMapOf<String, List<FirstAidPatrolScore>>()
        if (firstAidState.patrolScores.isNotEmpty()) {
            mergedByStation[firstAidState.stationName.ifBlank { "My Station" }] = firstAidState.patrolScores
        }
        firstAidState.importedStationScores.forEach { (st, list) ->
            if (list.isNotEmpty()) mergedByStation[st] = list
        }

        data class Acc(
            val unitLabel: String,
            val patrolName: String,
            var stations: Int = 0,
            var totalPts: Int = 0,
            var clinicalTieBreak: Int = 0,
        )

        val buckets = linkedMapOf<String, Acc>()
        mergedByStation.values.forEach { scoreList ->
            scoreList.forEach { sc ->
                val key = "${sc.unitLabel.trim().lowercase()}::${sc.patrolName.trim().lowercase()}"
                val acc = buckets.getOrPut(key) { Acc(sc.unitLabel.trim(), sc.patrolName.trim()) }
                acc.stations += 1
                acc.totalPts += sc.totalScore
                acc.clinicalTieBreak += (sc.primarySkill40 + sc.sceneSafety20)
            }
        }

        return buckets.values
            .map { acc ->
                MultiStationPatrolStanding(
                    unitLabel = acc.unitLabel,
                    patrolName = acc.patrolName,
                    stationsCompleted = acc.stations,
                    cumulativePoints = acc.totalPts,
                    averageScore = if (acc.stations > 0) acc.totalPts.toDouble() / acc.stations.toDouble() else 0.0,
                    tieBreakerClinicalPoints = acc.clinicalTieBreak,
                )
            }
            .sortedWith(
                compareByDescending<MultiStationPatrolStanding> { it.cumulativePoints }
                    .thenByDescending { it.tieBreakerClinicalPoints }
                    .thenBy { it.unitLabel }
            )
    }

    fun buildDerbyAwardsMcScript(
        districtName: String,
        year: Int,
        carsInspected: Int,
        heatsCompleted: Int,
        awards: List<DerbyAwardEntry>,
    ): String = buildString {
        append("🏁 ${districtName.uppercase()} PINEWOOD DERBY ($year) — CLOSING AWARDS MC SCRIPT\n")
        append("Zero Youth PII • Announce by Car # & Pack # Only\n")
        append("────────────────────────────────────────────\n\n")
        append("OPENING THANK-YOU:\n")
        append("\"Thank you Cub Scouts, families, Den Leaders, and our Frontier Ad-Hoc Activities Support Team! Today we inspected $carsInspected cars and raced $heatsCompleted heats of great sportsmanship.\"\n\n")
        append("OFFICIAL TROPHY & RIBBON CALLOUTS:\n")
        awards.forEach { aw ->
            val winner = if (aw.carNumber.isNotBlank() || aw.unitLabel.isNotBlank()) {
                "Car #${aw.carNumber.ifBlank { "—" }} (${aw.unitLabel.ifBlank { "Pack —" }})"
            } else {
                "[Pending Entry]"
            }
            append("• ${aw.awardTitle}: $winner\n")
        }
        append("\nSAFE HOME CLOSING:\n")
        append("\"Please pick up impounded cars by Pack table and help us leave our host hall cleaner than we found it!\"")
    }

    fun buildVolunteerStationBriefing(
        member: SupportTeamMember,
        activity: DistrictActivity?,
        profile: ChairProfile,
    ): String = buildString {
        append("FRONTIER DISTRICT • VOLUNTEER STATION BRIEFING CARD\n")
        append("${profile.councilName} • ${profile.districtName}\n")
        append("────────────────────────────────────────────\n\n")
        append("VOLUNTEER & ASSIGNMENT\n")
        append("• Name: ${member.name}\n")
        append("• Focus Track: ${ActivityTrack.label(member.focusTrack)}\n")
        append("• Event Role: ${member.roleTitle}\n")
        if (activity != null) {
            append("• Assigned Event: ${activity.title} (${activity.targetDate.ifBlank { "Date TBD" }})\n")
            append("• Venue: ${activity.venue.ifBlank { "Location TBD" }}\n")
        }
        append("\nEVENT-DAY LOGISTICS & COMMS\n")
        append("• Staff Arrival & Check-In: ${member.arrivalTime.ifBlank { "7:45 AM" }} at Event HQ\n")
        append("• Walkie-Talkie FRS Channel: ${member.radioChannel.ifBlank { "Ch 1 HQ" }} (Ch 3 = Medical / EMT)\n")
        append("• District Activities Lead: ${profile.name}\n")
        if (member.stationGearNotes.isNotBlank()) {
            append("\nSTATION SUPPLIES & NOTES\n")
            append("• ${member.stationGearNotes}\n")
        }
        append("\nSAFETY REMINDER\n")
        append("• Maintain Scouting America two-deep leadership & no 1-on-1 youth contact at all stations. Report any injury or thunder immediately to Ch 1 HQ / Ch 3 Medical.")
    }

    fun shiftClockLabel(rawTime: String, shiftMinutes: Int): String {
        val regex = Regex("""^(\d{1,2}):(\d{2})\s*([AaPp][Mm])?$""")
        val match = regex.matchEntire(rawTime.trim()) ?: return rawTime
        val hourRaw = match.groupValues[1].toIntOrNull() ?: return rawTime
        val minRaw = match.groupValues[2].toIntOrNull() ?: return rawTime
        val ampm = match.groupValues[3].uppercase()

        val hour24 = when {
            ampm == "PM" && hourRaw in 1..11 -> hourRaw + 12
            ampm == "AM" && hourRaw == 12 -> 0
            else -> hourRaw
        }
        val total = ((hour24 * 60 + minRaw + shiftMinutes) % 1440 + 1440) % 1440
        val newH24 = total / 60
        val newMin = total % 60
        return if (ampm.isNotEmpty()) {
            val outSuffix = if (newH24 >= 12) "PM" else "AM"
            val outH12 = when {
                newH24 == 0 -> 12
                newH24 > 12 -> newH24 - 12
                else -> newH24
            }
            "%d:%02d %s".format(outH12, newMin, outSuffix)
        } else {
            "%02d:%02d".format(newH24, newMin)
        }
    }

    fun formatActiveWeatherHold(
        lastHoldEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String? {
        if (lastHoldEpochMs <= 0L) return null
        val elapsed = nowEpochMs - lastHoldEpochMs
        if (elapsed !in 0 until WEATHER_HOLD_DURATION_MS) return null
        val remainingSec = ((WEATHER_HOLD_DURATION_MS - elapsed) / 1000L).coerceAtLeast(0L)
        val mins = remainingSec / 60L
        val secs = remainingSec % 60L
        val allClearTime = Instant.ofEpochMilli(lastHoldEpochMs + WEATHER_HOLD_DURATION_MS)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a"))
        return "⚡ 30m Weather Hold: %02d:%02d left (All-Clear %s)".format(mins, secs, allClearTime)
    }

    fun buildAmbassadorPromoBlurb(activity: DistrictActivity, districtName: String): String {
        val dateText = activity.targetDate.ifBlank { "Date TBA (Watch Frontier Roundtable)" }
        val venueText = activity.venue.ifBlank { "Location TBA — Frontier District" }
        val feeText = if (activity.feePerYouth > 0.0) "$%.2f / Scout".format(activity.feePerYouth) else "See registration link for details"
        val regLine = if (activity.registrationUrl.isNotBlank()) "\nRegister: ${activity.registrationUrl}" else ""
        val extraLine = if (activity.promoNotes.isNotBlank()) "\n${activity.promoNotes.trim()}" else ""
        return buildString {
            append("📣 $districtName • ${activity.title} (${activity.cycleYear})\n")
            append("Track: ${ActivityTrack.label(activity.track)} • Season: ${activity.seasonLabel}\n")
            append("📅 Date: $dateText\n")
            append("📍 Venue: $venueText\n")
            append("🎟️ Fee: $feeText")
            append(extraLine)
            append(regLine)
            append("\n\nQuestions or want to help on our Ad-Hoc Activities Support Team? Contact Frontier District Activities Lead Chad Geist.")
        }
    }

    fun buildCouncilActivitiesCommitteeReport(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val cycleEvents = state.activities.sortedWith(compareBy({ it.cycleYear }, { it.track }, { it.title }))
        val lockedCount = cycleEvents.count {
            it.track != ActivityTrack.DAY_CAMP && it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED
        }
        val districtTrackCount = cycleEvents.count { it.track != ActivityTrack.DAY_CAMP }
        val confirmedTeam = state.teamMembers.count {
            it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
        }

        return buildString {
            append("HAWK MOUNTAIN COUNCIL • COUNCIL ACTIVITIES COMMITTEE REPORT\n")
            append("${state.profile.districtName} • Prepared by ${state.profile.name} (${state.profile.roleTitle})\n")
            append("Date: $today\n")
            append("────────────────────────────────────────────\n\n")
            append("1. 18-MONTH DISTRICT ACTIVITY DATE HORIZON ($lockedCount/$districtTrackCount Locked)\n")
            cycleEvents.forEach { act ->
                val eval = evaluateEighteenMonthRule(act, today)
                val dateStr = act.targetDate.ifBlank { "Date Pending" }
                val venueStr = if (act.venue.isNotBlank()) " @ ${act.venue}" else ""
                append("• [${act.cycleYear}] ${act.title} (${ActivityTrack.label(act.track)}): $dateStr$venueStr — ${eval.badge}\n")
            }
            append("\n2. AD-HOC SUPPORT TEAM & DAY CAMP BACKUP\n")
            append("• Confirmed / Appointed Support Team Members: $confirmedTeam (${state.teamMembers.size} total in pipeline)\n")
            val openDayCamp = state.dayCampSupport.count { it.status != "COVERED" }
            append("• District Day Camp Support Requests: ${state.dayCampSupport.size - openDayCamp}/${state.dayCampSupport.size} covered\n")

            append("\n3. DISTRICT AMBASSADOR PROMOTION & UNIT SIGN-UPS\n")
            cycleEvents.filter { it.cycleYear == state.selectedCycleYear }.forEach { act ->
                val regUnits = act.unitParticipation.values.count {
                    it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                }
                append("• ${act.title}: ${PromoStage.label(act.promoStage)} • $regUnits Frontier unit(s) registered\n")
            }

            val openActions = state.actionItems.filter { !it.done }
            if (openActions.isNotEmpty()) {
                append("\n4. OPEN COMMITTEE ACTION ITEMS\n")
                openActions.forEach { item ->
                    val due = if (item.dueDate.isNotBlank()) " (Due ${item.dueDate})" else ""
                    append("• ${item.title} — ${item.ownerLabel}$due\n")
                }
            }
        }
    }

    fun buildDistrictProgramAndDeReport(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val cubTeam = state.teamMembers.filter { it.focusTrack == ActivityTrack.CUB_SCOUTS }
        val bsaTeam = state.teamMembers.filter { it.focusTrack == ActivityTrack.SCOUTS_BSA }
        val dcTeam = state.teamMembers.filter { it.focusTrack == ActivityTrack.DAY_CAMP }
        val yearEvents = state.activities.filter { it.cycleYear == state.selectedCycleYear }

        return buildString {
            append("FRONTIER DISTRICT PROGRAM & DE ACTIVITIES UPDATE (${state.selectedCycleYear})\n")
            append("From: ${state.profile.name}, ${state.profile.roleTitle}\n")
            append("To: District Vice-Chair (Mandy Diana Hinkel) & Frontier DE (Abby Rose Wertman, ext. 1233)\n")
            append("CC: District Chair (Randy Michael Harders) & District Commissioner (Andrew Rimby)\n")
            append("Date: $today\n")
            append("────────────────────────────────────────────\n\n")
            append("YEARLY ACTIVITIES READINESS (${state.selectedCycleYear})\n")
            yearEvents.forEach { act ->
                val doneTasks = act.checklist.count { it.done }
                val totalTasks = act.checklist.size
                val regUnits = act.unitParticipation.values.count {
                    it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                }
                val dateLabel = act.targetDate.ifBlank { "Date TBD" }
                append("• ${act.title} [$dateLabel]: $doneTasks/$totalTasks playbook • $regUnits units reg • ${PromoStage.label(act.promoStage)}\n")
            }
            append("\nAD-HOC SUPPORT TEAM BY FOCUS TRACK\n")
            append("• Cub Scouts (Fall / Pinewood Derby / Spring): ${cubTeam.size} member(s)\n")
            append("• Scouts BSA (Fall First Aid Meet): ${bsaTeam.size} member(s)\n")
            append("• District Day Camp Support: ${dcTeam.size} member(s)\n")
            val needsAppoint = state.teamMembers.count { it.stage == TeamMemberStage.CONFIRMED }
            if (needsAppoint > 0) {
                append("• Nominating Committee Action: $needsAppoint confirmed member(s) ready for annual appointment\n")
            }
        }
    }

    fun buildRecruitingInviteDraft(
        focusTrack: String,
        roleTitle: String,
        chairName: String,
    ): String {
        val trackSummary = when (focusTrack) {
            ActivityTrack.CUB_SCOUTS -> "helping promote and support one of our three yearly Frontier Cub Scout events (Fall Event, Pinewood Derby, or Spring Event)"
            ActivityTrack.SCOUTS_BSA -> "helping promote and run our annual Frontier Scouts BSA First Aid Meet this fall"
            ActivityTrack.DAY_CAMP -> "helping promote and support extra activity stations or volunteer needs for our annual Frontier District Day Camp"
            else -> "supporting one of our Frontier District youth activities this year"
        }
        return "Hi! I'm putting together our ad-hoc Frontier District Activities Support Team for Hawk Mountain Council, and I thought of you for $roleTitle — focused on $trackSummary. It's a focused, single-track role (not a year-round committee grind!). Would you be open to a quick 5-minute chat this week? — $chairName"
    }

    fun buildIcsEvent(activity: DistrictActivity): String {
        val date = parseIsoDate(activity.targetDate) ?: LocalDate.now().plusMonths(6)
        val dtStart = date.format(DateTimeFormatter.BASIC_ISO_DATE)
        val dtEnd = date.plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE)
        val cleanTitle = activity.title.replace("\n", " ")
        val cleanVenue = activity.venue.ifBlank { "Frontier District • Hawk Mountain Council" }.replace("\n", " ")
        return buildString {
            append("BEGIN:VCALENDAR\r\n")
            append("VERSION:2.0\r\n")
            append("PRODID:-//Frontier Activities Hub//Hawk Mountain Council//EN\r\n")
            append("BEGIN:VEVENT\r\n")
            append("UID:${activity.id}@frontieractivities.chadgeist.com\r\n")
            append("DTSTART;VALUE=DATE:$dtStart\r\n")
            append("DTEND;VALUE=DATE:$dtEnd\r\n")
            append("SUMMARY:Frontier District: $cleanTitle\r\n")
            append("LOCATION:$cleanVenue\r\n")
            append("DESCRIPTION:${ActivityTrack.label(activity.track)} • ${DateLockStatus.label(activity.dateLockStatus)}\r\n")
            append("END:VEVENT\r\n")
            append("END:VCALENDAR\r\n")
        }
    }

    fun buildMultiEventDistrictIcs(
        activities: List<DistrictActivity>,
        districtName: String,
    ): String {
        val scheduled = activities.mapNotNull { act ->
            parseIsoDate(act.targetDate)?.let { act to it }
        }.sortedBy { it.second }

        return buildString {
            append("BEGIN:VCALENDAR\r\n")
            append("VERSION:2.0\r\n")
            append("PRODID:-//Frontier Activities Hub//Hawk Mountain Council//EN\r\n")
            scheduled.forEach { (act, date) ->
                val dtStart = date.format(DateTimeFormatter.BASIC_ISO_DATE)
                val dtEnd = date.plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE)
                val cleanTitle = act.title.replace("\n", " ")
                val cleanVenue = act.venue.ifBlank { "$districtName • Hawk Mountain Council" }.replace("\n", " ")
                append("BEGIN:VEVENT\r\n")
                append("UID:${act.id}@frontieractivities.chadgeist.com\r\n")
                append("DTSTART;VALUE=DATE:$dtStart\r\n")
                append("DTEND;VALUE=DATE:$dtEnd\r\n")
                append("SUMMARY:$districtName: $cleanTitle\r\n")
                append("LOCATION:$cleanVenue\r\n")
                append("DESCRIPTION:${ActivityTrack.label(act.track)} • ${DateLockStatus.label(act.dateLockStatus)}\r\n")
                append("END:VEVENT\r\n")
            }
            append("END:VCALENDAR\r\n")
        }
    }
}
