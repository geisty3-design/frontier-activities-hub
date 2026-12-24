package com.chadgeist.frontieractivities.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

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
    val councilAddress: String = "5027 Pottsville Pike, Reading, PA 19605",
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
    val dateLockStatus: String = DateLockStatus.NEEDS_DATE,
    val councilSubmittedDate: String = "",
    val venue: String = "",
    val registrationUrl: String = "",
    val feePerYouth: Double = 0.0,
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
    val checklist: List<ChecklistTask> = emptyList(),
    val runOfShow: List<RunOfShowBlock> = emptyList(),
    val aarKeep: String = "",
    val aarFix: String = "",
    val aarNotes: String = "",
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
    val notes: String = "",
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

data class FirstAidMeetState(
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

data class DerbyAndCheckInState(
    val carsPassedInspection: Int = 0,
    val carsInPitRepair: Int = 0,
    val heatsCompleted: Int = 0,
    val currentHeatLabel: String = "Scale & Inspection Open",
    val unitCheckIns: List<UnitEventCheckIn> = emptyList(),
    val lastWeatherHoldEpochMs: Long = 0L,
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
    val schemaVersion: Int = 1,
    val updatedAtEpochMs: Long = 0L,
    val selectedCycleYear: Int = 2027,
    val privacyShieldActive: Boolean = false,
    val profile: ChairProfile = ChairProfile(),
    val leadershipContacts: List<LeadershipContact> = emptyList(),
    val activities: List<DistrictActivity> = emptyList(),
    val teamMembers: List<SupportTeamMember> = emptyList(),
    val firstAidMeet: FirstAidMeetState = FirstAidMeetState(),
    val derbyAndCheckIn: DerbyAndCheckInState = DerbyAndCheckInState(),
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

object ActivitiesDomainLogic {

    const val EIGHTEEN_MONTH_MIN_DAYS = 540L
    const val WEATHER_HOLD_DURATION_MS = 30L * 60L * 1000L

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

            append("\n3. DISTRICT AMBASSADOR PROMOTION PIPELINE\n")
            cycleEvents.filter { it.cycleYear == state.selectedCycleYear }.forEach { act ->
                append("• ${act.title}: ${PromoStage.label(act.promoStage)}\n")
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
            append("To: District Vice-Chair of Program & Frontier District Executive\n")
            append("Date: $today\n")
            append("────────────────────────────────────────────\n\n")
            append("YEARLY ACTIVITIES READINESS (${state.selectedCycleYear})\n")
            yearEvents.forEach { act ->
                val doneTasks = act.checklist.count { it.done }
                val totalTasks = act.checklist.size
                val dateLabel = act.targetDate.ifBlank { "Date TBD" }
                append("• ${act.title} [$dateLabel]: $doneTasks/$totalTasks checklist items • Promo: ${PromoStage.label(act.promoStage)}\n")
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
}
