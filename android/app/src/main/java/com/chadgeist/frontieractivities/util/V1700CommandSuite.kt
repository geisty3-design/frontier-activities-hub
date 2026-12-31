package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.chadgeist.frontieractivities.model.*
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// =========================================================================
// v17.0.0 — SMART LOCAL CHAIR CO-PILOT & NATURAL-LANGUAGE COMMAND SUITE
// 1. Smart Date-Conflict & 18-Month Lead-Time Detector (Roundtable, Holidays, Overlaps)
// 2. Multi-Year AAR Pattern & Improvement Analyzer (+ 1-Tap Playbook Task Adoption)
// 3. Offline Natural-Language Quick-Command Bar (Events, Gear Loans, Tasks, Receipts, #LF)
// 4. Smart Credential-to-Station Volunteer Matcher (YPT, BALOO, RANGEMASTER, EMT_WFA, STCA)
// 5. 1-Tap Monthly District Committee Chair Progress Brief (Randy Harders & Mandy Hinkel)
// 6. Custom .cloud.run Short Vanity URL Configurator & Permanent Tote QR Sticker Sheet PDF
// 100% ON-DEVICE DETERMINISTIC • ZERO CLOUD AI COST • ZERO PRE-SEEDED DATA • ZERO YOUTH PII
// =========================================================================

data class DateConflictFinding(
    val activityId: String,
    val activityTitle: String,
    val targetDate: String,
    val severity: HorizonVerdictTone,
    val conflictKind: String, // "ROUNDTABLE", "HOLIDAY", "EVENT_COLLISION", "INSIDE_18M_UNLOCKED"
    val headline: String,
    val recommendation: String,
)

data class AarThemeInsight(
    val themeKey: String,
    val themeLabel: String,
    val mentionCount: Int,
    val sampleFixes: List<String>,
    val suggestedChecklistTask: String,
)

data class MultiYearAarAnalysis(
    val analyzedEventCount: Int,
    val totalSurveyCount: Int,
    val averageStarRating: Double,
    val topThemes: List<AarThemeInsight>,
    val recentKeepHighlights: List<String>,
)

data class NaturalLanguageCommandResult(
    val recognized: Boolean,
    val updatedState: ActivitiesHubState,
    val intentKind: String,
    val summaryMessage: String,
)

data class StationCredentialMatch(
    val stationOrRoleLabel: String,
    val requiredTag: String,
    val requiredTagLabel: String,
    val isCovered: Boolean,
    val matchedVolunteers: List<String>,
    val expiringWarningVolunteers: List<String>,
    val recommendation: String,
)

object V1700CommandSuite {

    const val DEFAULT_CLOUD_RUN_URL = "https://frontier-activities-hub-160011858577.us-east1.run.app"

    fun normalizeVanityBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return DEFAULT_CLOUD_RUN_URL
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return withScheme.trimEnd('/')
    }

    fun buildCloudRunDomainMappingCommand(subdomainOrDomain: String): String {
        val clean = subdomainOrDomain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
            .substringBefore('/')
            .lowercase(Locale.US)
        val fqdn = if (clean.endsWith(".cloud.run")) clean else "${clean.ifBlank { "frontier-activities-hub" }}.cloud.run"
        return "gcloud alpha run domain-mappings create --service=frontier-activities-hub --domain=$fqdn --project=single-complex-h3x0l --region=us-east1 --quiet"
    }

    // -------------------------------------------------------------------------
    // 1. SMART DATE-CONFLICT & 18-MONTH LEAD-TIME DETECTOR
    // -------------------------------------------------------------------------

    fun isSecondWednesdayRoundtable(date: LocalDate): Boolean {
        val secondWed = date.withDayOfMonth(1)
            .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.WEDNESDAY))
        return date == secondWed
    }

    fun detectMajorHolidayOrBlackout(date: LocalDate): String? {
        val year = date.year
        val memorialDay = LocalDate.of(year, Month.MAY, 31)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val laborDay = LocalDate.of(year, Month.SEPTEMBER, 1)
            .with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY))
        val thanksgiving = LocalDate.of(year, Month.NOVEMBER, 1)
            .with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY))
        val mothersDay = LocalDate.of(year, Month.MAY, 1)
            .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.SUNDAY))
        val fathersDay = LocalDate.of(year, Month.JUNE, 1)
            .with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.SUNDAY))

        return when {
            date.month == Month.JANUARY && date.dayOfMonth in 1..2 ->
                "New Year's Holiday Window"
            ChronoUnit.DAYS.between(memorialDay.minusDays(2), date) in 0..2 ->
                "Memorial Day Holiday Weekend ($memorialDay)"
            date.month == Month.JULY && date.dayOfMonth in 3..5 ->
                "Independence Day (July 4th) Holiday Window"
            ChronoUnit.DAYS.between(laborDay.minusDays(2), date) in 0..2 ->
                "Labor Day Holiday Weekend ($laborDay)"
            ChronoUnit.DAYS.between(thanksgiving, date) in -1..3 ->
                "Thanksgiving Family Travel Window ($thanksgiving)"
            date.month == Month.DECEMBER && date.dayOfMonth in 23..31 ->
                "Winter Holiday / Christmas Week"
            date == mothersDay ->
                "Mother's Day Sunday ($mothersDay)"
            date == fathersDay ->
                "Father's Day Sunday ($fathersDay)"
            else -> null
        }
    }

    fun analyzeDateConflictsForProposedDate(
        state: ActivitiesHubState,
        proposedDateStr: String,
        proposedTitle: String = "Proposed Activity",
        excludeActivityId: String = "",
        isDayCampTrack: Boolean = false,
        dateLockStatus: String = DateLockStatus.NEEDS_DATE,
        today: LocalDate = LocalDate.now(),
    ): List<DateConflictFinding> {
        val date = ActivitiesDomainLogic.parseIsoDate(proposedDateStr) ?: return emptyList()
        val findings = mutableListOf<DateConflictFinding>()

        // Check 1: 2nd-Wednesday Frontier Roundtable
        if (isSecondWednesdayRoundtable(date)) {
            findings += DateConflictFinding(
                activityId = excludeActivityId,
                activityTitle = proposedTitle,
                targetDate = proposedDateStr,
                severity = HorizonVerdictTone.URGENT,
                conflictKind = "ROUNDTABLE",
                headline = "Collides with 2nd-Wednesday Frontier Roundtable ($proposedDateStr)",
                recommendation = "Keep 2nd Wednesdays clear for District Roundtable; shift activity to Saturday/Sunday.",
            )
        }

        // Check 2: Major Holidays & Family Travel Weekends
        detectMajorHolidayOrBlackout(date)?.let { holidayLabel ->
            findings += DateConflictFinding(
                activityId = excludeActivityId,
                activityTitle = proposedTitle,
                targetDate = proposedDateStr,
                severity = HorizonVerdictTone.WARN,
                conflictKind = "HOLIDAY",
                headline = "Falls on $holidayLabel",
                recommendation = "Expect lower Pack/Troop turnout; consider shifting ±1 week before submitting to Council.",
            )
        }

        // Check 3: Same-Day or Back-to-Back (±6 days) Frontier District Event Overlap
        state.activities
            .filter { it.id != excludeActivityId && it.targetDate.isNotBlank() }
            .forEach { other ->
                val otherDate = ActivitiesDomainLogic.parseIsoDate(other.targetDate) ?: return@forEach
                val gap = kotlin.math.abs(ChronoUnit.DAYS.between(date, otherDate))
                if (gap == 0L) {
                    findings += DateConflictFinding(
                        activityId = excludeActivityId,
                        activityTitle = proposedTitle,
                        targetDate = proposedDateStr,
                        severity = HorizonVerdictTone.URGENT,
                        conflictKind = "EVENT_COLLISION",
                        headline = "Exact same date as \"${other.title}\" (${other.targetDate})",
                        recommendation = "Separate district events by at least 2 weeks so Support Team volunteers & trailers aren't split.",
                    )
                } else if (gap <= 6L) {
                    findings += DateConflictFinding(
                        activityId = excludeActivityId,
                        activityTitle = proposedTitle,
                        targetDate = proposedDateStr,
                        severity = HorizonVerdictTone.WARN,
                        conflictKind = "EVENT_COLLISION",
                        headline = "Only ${gap}d apart from \"${other.title}\" (${other.targetDate})",
                        recommendation = "Back-to-back district weekends strain Support Team volunteers and equipment totes.",
                    )
                }
            }

        // Check 4: Hawk Mountain Council 18-Month Date-Lock Window
        val daysOut = ChronoUnit.DAYS.between(today, date)
        if (!isDayCampTrack && dateLockStatus != DateLockStatus.COUNCIL_LOCKED && daysOut in 0 until ActivitiesDomainLogic.EIGHTEEN_MONTH_MIN_DAYS) {
            val monthsOut = ChronoUnit.MONTHS.between(today, date)
            findings += DateConflictFinding(
                activityId = excludeActivityId,
                activityTitle = proposedTitle,
                targetDate = proposedDateStr,
                severity = if (dateLockStatus == DateLockStatus.PROPOSED_TO_COUNCIL) HorizonVerdictTone.WARN else HorizonVerdictTone.URGENT,
                conflictKind = "INSIDE_18M_UNLOCKED",
                headline = "Inside Council 18-Month Window (${monthsOut}m / ${daysOut}d out • ${DateLockStatus.label(dateLockStatus)})",
                recommendation = "Submit immediately to DE Abby Rose Wertman (ext. 1233) & Council Activities Committee for date lock.",
            )
        }

        return findings
    }

    fun scanAllWorkspaceDateConflicts(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): List<DateConflictFinding> {
        val seenPairs = mutableSetOf<String>()
        return state.activities
            .filter { it.targetDate.isNotBlank() }
            .sortedBy { it.targetDate }
            .flatMap { act ->
                analyzeDateConflictsForProposedDate(
                    state = state,
                    proposedDateStr = act.targetDate,
                    proposedTitle = act.title,
                    excludeActivityId = act.id,
                    isDayCampTrack = act.track == ActivityTrack.DAY_CAMP,
                    dateLockStatus = act.dateLockStatus,
                    today = today,
                ).filter { finding ->
                    if (finding.conflictKind == "EVENT_COLLISION") {
                        val key = listOf(act.title, finding.headline).sorted().joinToString("|")
                        seenPairs.add(key)
                    } else true
                }
            }
    }

    // -------------------------------------------------------------------------
    // 2. MULTI-YEAR AAR PATTERN & IMPROVEMENT ANALYZER
    // -------------------------------------------------------------------------

    private data class AarBucketSpec(
        val key: String,
        val label: String,
        val keywords: List<String>,
        val taskSuggestion: String,
    )

    private val AAR_THEME_BUCKETS = listOf(
        AarBucketSpec(
            key = "HYDRATION_FOOD",
            label = "💧 Water, Hydration & Hospitality",
            keywords = listOf("water", "igloo", "hydration", "coffee", "food", "lunch", "snack", "allergy", "cup"),
            taskSuggestion = "Stage extra 5-gal potable water igloos & verify allergy-safe hospitality count (-7d)",
        ),
        AarBucketSpec(
            key = "PARKING_TRAFFIC",
            label = "🚗 Parking, Trailers & Drop-Off Flow",
            keywords = listOf("park", "parking", "traffic", "lot", "trailer", "drop-off", "dropoff", "cones", "overflow"),
            taskSuggestion = "Assign 2 OA/adult parking marshals in high-vis vests & post overflow trailer signage (-7d)",
        ),
        AarBucketSpec(
            key = "CHECKIN_GATE",
            label = "⛺ Gate Check-In, Scale & Queue Speed",
            keywords = listOf("check-in", "checkin", "line", "queue", "wait", "scale", "weigh", "registration", "walk-in"),
            taskSuggestion = "Open express pre-registered unit lane + dedicated 5.00 oz inspection/re-weigh pit table",
        ),
        AarBucketSpec(
            key = "TIMING_ROTATIONS",
            label = "🔔 Station Rotation Timing & Bottlenecks",
            keywords = listOf("time", "timing", "late", "long", "short", "rotation", "period", "bottleneck", "rush", "delay"),
            taskSuggestion = "Add 5-minute travel buffer between station rotation blocks & enable 2-min period warning bell",
        ),
        AarBucketSpec(
            key = "RESTROOMS_FACILITY",
            label = "🚻 Restrooms, Shelter & Venue Signage",
            keywords = listOf("restroom", "latrine", "porta", "bathroom", "sign", "signage", "map", "trash", "shade", "cold"),
            taskSuggestion = "Verify restroom/latrine capacity & post weatherproof directional QR placards at trail forks",
        ),
        AarBucketSpec(
            key = "COMMS_AUDIO",
            label = "📻 PA Sound, Radio Comms & Scoring",
            keywords = listOf("radio", "channel", "hear", "speaker", "pa", "bullhorn", "score", "rubric", "judge"),
            taskSuggestion = "Run 7:45 AM FRS radio check (Ch 1–4) & test Bluetooth PA speaker volume before Opening Flags",
        ),
        AarBucketSpec(
            key = "PATCHES_AWARDS",
            label = "🎖️ Patches, Ribbons & Closing Ceremony",
            keywords = listOf("patch", "patches", "ribbon", "trophy", "award", "closing", "certificate", "streamer"),
            taskSuggestion = "Pre-bag unit closing patches by registered headcount for instant LNT check-out handoff",
        ),
    )

    fun analyzeMultiYearAarPatterns(
        state: ActivitiesHubState,
        trackFilter: String = "",
    ): MultiYearAarAnalysis {
        val acts = state.activities.filter { trackFilter.isBlank() || it.track == trackFilter }
        val fixLines = mutableListOf<String>()
        val keepLines = mutableListOf<String>()
        var analyzedEvents = 0

        acts.forEach { act ->
            val fixes = act.aarFix.lines().map { it.trim() }.filter { it.isNotBlank() }
            val keeps = act.aarKeep.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (fixes.isNotEmpty() || keeps.isNotEmpty()) analyzedEvents += 1
            fixes.forEach { fixLines += "${act.title} (${act.cycleYear}): $it" }
            keeps.forEach { keepLines += "${act.title} (${act.cycleYear}): $it" }
        }

        val unitAars = state.unitBoardSubmissions.filter { it.submissionType == UnitBoardSubmissionType.UNIT_AAR }
        unitAars.forEach { sub ->
            if (sub.aarFix.isNotBlank()) {
                val line = "${sub.unitLabel}: ${sub.aarFix.trim()}"
                if (fixLines.none { it.contains(sub.aarFix.trim(), ignoreCase = true) }) fixLines += line
            }
            if (sub.aarKeep.isNotBlank()) {
                val line = "${sub.unitLabel} (${sub.ratingStars}★): ${sub.aarKeep.trim()}"
                if (keepLines.none { it.contains(sub.aarKeep.trim(), ignoreCase = true) }) keepLines += line
            }
        }

        val avgStars = if (unitAars.isNotEmpty()) {
            unitAars.map { it.ratingStars.coerceIn(1, 5) }.average()
        } else 0.0

        val themes = AAR_THEME_BUCKETS.mapNotNull { bucket ->
            val matched = fixLines.filter { line ->
                val lower = line.lowercase(Locale.US)
                bucket.keywords.any { kw -> lower.contains(kw) }
            }
            if (matched.isEmpty()) null
            else AarThemeInsight(
                themeKey = bucket.key,
                themeLabel = bucket.label,
                mentionCount = matched.size,
                sampleFixes = matched.take(3),
                suggestedChecklistTask = bucket.taskSuggestion,
            )
        }.sortedByDescending { it.mentionCount }

        // If user entered free-form AAR fixes that didn't hit a keyword bucket, still surface them!
        val finalThemes = if (themes.isEmpty() && fixLines.isNotEmpty()) {
            listOf(
                AarThemeInsight(
                    themeKey = "GENERAL_FIX",
                    themeLabel = "🛠️ Recorded Event-Day Improvement Notes",
                    mentionCount = fixLines.size,
                    sampleFixes = fixLines.take(4),
                    suggestedChecklistTask = "Review prior AAR notes: ${fixLines.first().take(72)}",
                )
            )
        } else themes

        return MultiYearAarAnalysis(
            analyzedEventCount = analyzedEvents,
            totalSurveyCount = unitAars.size,
            averageStarRating = avgStars,
            topThemes = finalThemes,
            recentKeepHighlights = keepLines.take(4),
        )
    }

    // -------------------------------------------------------------------------
    // 3. OFFLINE NATURAL-LANGUAGE QUICK-COMMAND BAR (MILLISECOND LOCAL PARSER)
    // -------------------------------------------------------------------------

    private val MONTH_MAP = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12,
    )

    fun parseNaturalDate(text: String, defaultYear: Int, today: LocalDate = LocalDate.now()): String {
        Regex("""\b(20\d{2})-(\d{2})-(\d{2})\b""").find(text)?.let { m ->
            return m.value
        }
        val monthNames = MONTH_MAP.keys.sortedByDescending { it.length }.joinToString("|")
        val rx = Regex("""\b($monthNames)\.?\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(20\d{2}))?\b""", RegexOption.IGNORE_CASE)
        val match = rx.find(text) ?: return ""
        val monthNum = MONTH_MAP[match.groupValues[1].lowercase(Locale.US)] ?: return ""
        val dayNum = match.groupValues[2].toIntOrNull() ?: return ""
        val explicitYear = match.groupValues[3].toIntOrNull()
        val year = explicitYear ?: run {
            val candidate = runCatching { LocalDate.of(defaultYear, monthNum, dayNum) }.getOrNull()
            if (candidate != null && candidate.isBefore(today.minusDays(30))) defaultYear + 1 else defaultYear
        }
        return runCatching { LocalDate.of(year, monthNum, dayNum).toString() }.getOrDefault("")
    }

    fun executeNaturalLanguageCommand(
        state: ActivitiesHubState,
        rawInput: String,
        today: LocalDate = LocalDate.now(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): NaturalLanguageCommandResult {
        val text = rawInput.trim()
        if (text.isBlank()) {
            return NaturalLanguageCommandResult(false, state, "EMPTY", "Type or dictate a command first.")
        }
        val lower = text.lowercase(Locale.US)

        // Intent A: Parking Traffic Ticker ("parking overflow", "parking 15m drop", "parking open")
        if (lower.startsWith("parking ") || lower.startsWith("set parking") || lower.startsWith("lot ")) {
            val nextCode = when {
                lower.contains("overflow") -> ParkingTrafficStatus.OVERFLOW_FIELD_ACTIVE
                lower.contains("15") || lower.contains("drop") || lower.contains("full") -> ParkingTrafficStatus.DROP_OFF_15M_ONLY
                else -> ParkingTrafficStatus.MAIN_LOT_OPEN
            }
            val updated = state.copy(
                parkingTraffic = state.parkingTraffic.copy(
                    status = nextCode,
                    updatedAtLabel = V1600CommandSuite.nowClockLabel(),
                )
            )
            return NaturalLanguageCommandResult(
                recognized = true,
                updatedState = updated,
                intentKind = "PARKING_STATUS",
                summaryMessage = "🚗 Parking Ticker → ${ParkingTrafficStatus.shortBadge(nextCode)}",
            )
        }

        // Intent B: Gear Loan Sign-Out ("Sign out 5oz scale to Pack 412 due March 20" / "Loan Pinewood Track to Pack 307")
        val loanRx = Regex(
            """^(?:sign\s*out|loan|checkout|check\s*out|lend)\s+(.+?)\s+to\s+((?:pack|troop|crew)\s*#?\s*\d+[A-Za-z0-9\s\-]*?)(?:\s+(?:due|until|by)\s+(.+))?$""",
            RegexOption.IGNORE_CASE
        )
        loanRx.find(text)?.let { m ->
            val equipment = m.groupValues[1].trim()
            val borrower = m.groupValues[2].trim().replace(Regex("""\s+"""), " ")
            val dueRaw = m.groupValues[3].trim()
            val dueDate = parseNaturalDate(dueRaw, state.selectedCycleYear, today)
                .ifBlank { today.plusDays(14).toString() }
            val loan = GearLoanEntry(
                id = "loan-$nowEpochMs",
                gearName = equipment,
                borrowerUnit = borrower,
                checkoutDate = today.toString(),
                dueBackDate = dueDate,
                returnedDate = "",
                conditionNotes = "Logged via Chair Quick-Command Bar",
            )
            return NaturalLanguageCommandResult(
                recognized = true,
                updatedState = state.copy(gearLoans = listOf(loan) + state.gearLoans),
                intentKind = "GEAR_LOAN",
                summaryMessage = "🧰 Signed out \"$equipment\" to $borrower (Due $dueDate) ✓",
            )
        }

        // Intent C: Expense / Receipt ("Log receipt $48.50 at Scout Shop for ribbons")
        val expRx = Regex(
            """^(?:log|add|record)\s+(?:receipt|expense|spend|purchase)\s+\$?(\d+(?:\.\d{1,2})?)\s+(?:at|from|to)?\s*([^f\n]+?)(?:\s+for\s+(.+))?$""",
            RegexOption.IGNORE_CASE
        )
        expRx.find(text)?.let { m ->
            val amount = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val vendor = m.groupValues[2].trim().ifBlank { "Beaver Scout Shop" }
            val note = m.groupValues[3].trim().ifBlank { "Event Supplies" }
            val actId = state.publicEventBoard.focusedActivityId.ifBlank {
                state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }?.id.orEmpty()
            }
            val item = ExpenseLedgerItem(
                id = "exp-$nowEpochMs",
                activityId = actId,
                date = today.toString(),
                category = "Program Supplies",
                description = note,
                payee = vendor,
                amount = amount,
            )
            return NaturalLanguageCommandResult(
                recognized = true,
                updatedState = state.copy(expenseLedger = listOf(item) + state.expenseLedger),
                intentKind = "EXPENSE_RECEIPT",
                summaryMessage = "🧾 Logged receipt \$%.2f at %s (%s) ✓".format(Locale.US, amount, vendor, note),
            )
        }

        // Intent D: Lost & Found ("Lost green water bottle at Station 2" / "Found blue fleece near Dining Hall")
        if (lower.startsWith("lost ") || lower.startsWith("found ")) {
            val posted = V1500CommandSuite.postVoiceLostAndFoundIntoState(
                state = state,
                rawTranscript = text,
                nowEpochMs = nowEpochMs,
            )
            if (posted != null) {
                val (nextState, item) = posted
                return NaturalLanguageCommandResult(
                    recognized = true,
                    updatedState = nextState,
                    intentKind = "LOST_AND_FOUND",
                    summaryMessage = "🎒 Posted #${item.itemCode}: ${item.description} (${item.foundAtZone}) ✓",
                )
            }
        }

        // Intent E: Checklist / Action Task ("Add task Order 150 patches to Spring Camporee" or "Add task Confirm EMT")
        val taskRx = Regex("""^(?:add|create|new)\s+(?:task|todo|checklist)\s+(.+?)(?:\s+(?:to|for|on)\s+(.+))?$""", RegexOption.IGNORE_CASE)
        taskRx.find(text)?.let { m ->
            val taskTitle = m.groupValues[1].trim()
            val targetEventHint = m.groupValues[2].trim()
            val matchedAct = if (targetEventHint.isNotBlank()) {
                state.activities.firstOrNull { it.title.contains(targetEventHint, ignoreCase = true) }
            } else {
                state.activities.firstOrNull { it.id == state.publicEventBoard.focusedActivityId }
                    ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            }
            if (matchedAct != null) {
                val newTask = ChecklistTask(
                    id = "task-$nowEpochMs",
                    title = taskTitle,
                    done = false,
                )
                val updatedActs = state.activities.map { a ->
                    if (a.id == matchedAct.id) a.copy(checklist = a.checklist + newTask) else a
                }
                return NaturalLanguageCommandResult(
                    recognized = true,
                    updatedState = state.copy(activities = updatedActs),
                    intentKind = "PLAYBOOK_TASK",
                    summaryMessage = "✓ Added task \"$taskTitle\" to ${matchedAct.title}",
                )
            } else {
                val action = CommitteeActionItem(
                    id = "act-item-$nowEpochMs",
                    title = taskTitle,
                    ownerLabel = state.profile.name.ifBlank { "Activities Chair" },
                    dueDate = today.plusDays(14).toString(),
                    done = false,
                )
                return NaturalLanguageCommandResult(
                    recognized = true,
                    updatedState = state.copy(actionItems = listOf(action) + state.actionItems),
                    intentKind = "COMMITTEE_TASK",
                    summaryMessage = "✓ Added committee action item \"$taskTitle\"",
                )
            }
        }

        // Intent F: Add Event ("Add Cub Fall Fest Oct 16 at HMSR" / "Schedule Scouts BSA Klondike 2027-01-23 at HMSR")
        val addEvRx = Regex(
            """^(?:add|create|schedule|plan|new)\s+(?:event\s+)?(.+)$""",
            RegexOption.IGNORE_CASE
        )
        addEvRx.find(text)?.let { m ->
            var body = m.groupValues[1].trim()
            val isoDate = parseNaturalDate(body, state.selectedCycleYear, today)
            // Extract "at <Venue>"
            var venue = ""
            val venueMatch = Regex("""\s+(?:at|@)\s+([A-Za-z0-9'&\-\s\.]{2,50})$""", RegexOption.IGNORE_CASE).find(body)
            if (venueMatch != null) {
                venue = venueMatch.groupValues[1].trim()
                body = body.substring(0, venueMatch.range.first).trim()
            }
            // Strip date token from title
            var cleanTitle = body
                .replace(Regex("""\b20\d{2}-\d{2}-\d{2}\b"""), "")
                .replace(
                    Regex(
                        """\b(?:on\s+)?(?:${MONTH_MAP.keys.sortedByDescending { it.length }.joinToString("|")})\.?\s+\d{1,2}(?:st|nd|rd|th)?(?:,?\s+20\d{2})?\b""",
                        RegexOption.IGNORE_CASE
                    ),
                    ""
                )
                .replace(Regex("""\s+on\s*$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (cleanTitle.length >= 3) {
                val tl = cleanTitle.lowercase(Locale.US)
                val track = when {
                    tl.contains("day camp") || tl.contains("twilight") -> ActivityTrack.DAY_CAMP
                    tl.contains("bsa") || tl.contains("troop") || tl.contains("klondike") || tl.contains("first aid") || tl.contains("camporee") -> ActivityTrack.SCOUTS_BSA
                    else -> ActivityTrack.CUB_SCOUTS
                }
                val cycleYr = isoDate.take(4).toIntOrNull() ?: state.selectedCycleYear
                val monthNum = isoDate.drop(5).take(2).toIntOrNull() ?: 10
                val season = when (monthNum) {
                    12, 1, 2 -> "Winter"
                    in 3..5 -> "Spring"
                    in 6..8 -> "Summer"
                    else -> "Fall"
                }
                val isOvernight = tl.contains("camporee") || tl.contains("overnight") || tl.contains("klondike")
                val created = DistrictActivity(
                    id = "act-nl-$nowEpochMs",
                    title = cleanTitle,
                    track = track,
                    categoryKey = if (tl.contains("derby")) "PINEWOOD_DERBY" else if (tl.contains("first aid")) "FIRST_AID_MEET" else "CUSTOM",
                    cycleYear = cycleYr,
                    seasonLabel = season,
                    targetDate = isoDate,
                    venue = venue,
                    dateLockStatus = if (track == ActivityTrack.DAY_CAMP) DateLockStatus.DAY_CAMP_COUNCIL else DateLockStatus.NEEDS_DATE,
                    isOvernightEvent = isOvernight,
                )
                return NaturalLanguageCommandResult(
                    recognized = true,
                    updatedState = state.copy(
                        selectedCycleYear = cycleYr,
                        activities = state.activities + created,
                    ),
                    intentKind = "ADD_EVENT",
                    summaryMessage = "📅 Added \"${created.title}\" (${ActivityTrack.label(track)}${if (isoDate.isNotBlank()) " • $isoDate" else ""}${if (venue.isNotBlank()) " @ $venue" else ""}) ✓",
                )
            }
        }

        return NaturalLanguageCommandResult(
            recognized = false,
            updatedState = state,
            intentKind = "UNRECOGNIZED",
            summaryMessage = "Try: \"Add Cub Fall Fest Oct 16 at HMSR\", \"Sign out 5oz scale to Pack 412 due March 20\", \"Add task Order patches\", or \"Log receipt \$45 at Scout Shop for ribbons\".",
        )
    }

    // -------------------------------------------------------------------------
    // 4. SMART CREDENTIAL-TO-STATION VOLUNTEER MATCHER
    // -------------------------------------------------------------------------

    fun matchCredentialsToOpenStations(
        state: ActivitiesHubState,
        activity: DistrictActivity?,
        today: LocalDate = LocalDate.now(),
    ): List<StationCredentialMatch> {
        val refDate = activity?.targetDate?.let { ActivitiesDomainLogic.parseIsoDate(it) } ?: today.plusDays(30)
        val refIso = refDate.toString()

        fun findMatchingAdults(requiredTag: String): Pair<List<String>, List<String>> {
            val valid = mutableListOf<String>()
            val expiring = mutableListOf<String>()
            state.teamMembers.forEach { m ->
                val hasTag = m.credentialTags.contains(requiredTag) ||
                    (requiredTag == AdultCredentialTag.YPT && m.yptExpirationDate.isNotBlank())
                if (!hasTag) return@forEach
                val yptExpired = m.yptExpirationDate.isNotBlank() && m.yptExpirationDate < refIso
                val specExpired = requiredTag != AdultCredentialTag.YPT &&
                    m.specialtyCertExpirationDate.isNotBlank() &&
                    m.specialtyCertExpirationDate < refIso
                if (yptExpired || specExpired) {
                    expiring += "${m.name} (renew before $refIso)"
                } else {
                    valid += "${m.name}${if (m.roleTitle.isNotBlank()) " • ${m.roleTitle}" else ""}"
                }
            }
            return valid to expiring
        }

        val requirements = mutableListOf<Pair<String, String>>()
        requirements += "Two-Deep Registered Adult Supervision (All Stations)" to AdultCredentialTag.YPT
        requirements += "Event Health Officer & First-Aid HQ (Ch 3 Medical)" to AdultCredentialTag.EMT_WFA
        requirements += "Outdoor Weather & GTSS Safety Officer" to AdultCredentialTag.HAZ_WX

        val titleLower = "${activity?.title.orEmpty()} ${activity?.categoryKey.orEmpty()}".lowercase(Locale.US)
        val hasRangeShift = state.volunteerShiftBoard.shifts.any {
            val s = "${it.roleTitle} ${it.stationLabel}".lowercase(Locale.US)
            (s.contains("range") || s.contains("archery") || s.contains("bb") || s.contains("sling")) &&
                it.filledCount < it.neededCount
        }
        if (hasRangeShift || activity?.track == ActivityTrack.DAY_CAMP || titleLower.contains("range") || titleLower.contains("fall")) {
            requirements += "Archery / BB / Slingshot Range Safety" to AdultCredentialTag.RANGEMASTER
        }
        if (activity?.track == ActivityTrack.CUB_SCOUTS && (activity.isOvernightEvent || titleLower.contains("camp") || titleLower.contains("outdoor") || titleLower.contains("fall"))) {
            requirements += "Cub Scout Outdoor / Overnight Program Lead" to AdultCredentialTag.BALOO
        }
        if (activity?.track == ActivityTrack.SCOUTS_BSA) {
            requirements += "Scouts BSA Outdoor Trail / Field Skills Lead" to AdultCredentialTag.IOLS
        }
        if (activity?.isOvernightEvent == true || titleLower.contains("camporee") || titleLower.contains("klondike")) {
            requirements += "Overnight Short-Term Camp Administrator (NCAP)" to AdultCredentialTag.STCA_5YR
        }

        return requirements.map { (stationRole, tag) ->
            val (valid, exp) = findMatchingAdults(tag)
            val covered = valid.isNotEmpty()
            val rec = when {
                covered -> "Recommended: ${valid.take(3).joinToString(", ")}"
                exp.isNotEmpty() -> "Renewal needed before $refIso: ${exp.joinToString(", ")}"
                tag == AdultCredentialTag.STCA_5YR -> "Coordinate 5-Yr STCA coverage with Camping Chair Rudolph Clay Mayrhofer or Cole Mitchell (ext. 1218)."
                tag == AdultCredentialTag.RANGEMASTER -> "Request certified Rangemaster via Training Chair Andrew Clifford Heizmann or Outdoor Program (ext. 1225)."
                tag == AdultCredentialTag.EMT_WFA -> "Recruit EMT / RN / WFA Health Officer via Volunteer Shift QR Board before -7d SAFE gate."
                else -> "Tag qualified Support Team adults with ${AdultCredentialTag.label(tag)} in your Team roster."
            }
            StationCredentialMatch(
                stationOrRoleLabel = stationRole,
                requiredTag = tag,
                requiredTagLabel = AdultCredentialTag.label(tag),
                isCovered = covered,
                matchedVolunteers = valid,
                expiringWarningVolunteers = exp,
                recommendation = rec,
            )
        }
    }

    // -------------------------------------------------------------------------
    // 5. 1-TAP MONTHLY DISTRICT COMMITTEE CHAIR PROGRESS BRIEF
    //    (Addressed to Randy Michael Harders & Mandy Diana Hinkel)
    // -------------------------------------------------------------------------

    fun buildMonthlyDistrictCommitteeBrief(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val yr = state.selectedCycleYear
        val yrActs = state.activities.filter { it.cycleYear == yr }.sortedBy { it.targetDate.ifBlank { "9999" } }
        val districtActs = yrActs.filter { it.track != ActivityTrack.DAY_CAMP }
        val lockedCount = districtActs.count { it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED }
        val proposedCount = districtActs.count { it.dateLockStatus == DateLockStatus.PROPOSED_TO_COUNCIL }

        val totalRegUnits = state.frontierUnits.count { u ->
            yrActs.any { a ->
                val st = a.unitParticipation[u.id]
                st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
            }
        }
        val totalCheckedYouth = yrActs.sumOf { it.checkedInYouth }
        val totalCheckedAdults = yrActs.sumOf { it.checkedInAdults }

        val confirmedVols = state.teamMembers.count {
            it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
        }
        val totalVolHours = state.teamMembers.sumOf { it.serviceHours }
        val cutoff30d = today.minusDays(30).toString()
        val recentOutreach = state.unitOutreachLogs.count { it.loggedDate >= cutoff30d }
        val recentExpenses = state.expenseLedger.filter { it.date >= cutoff30d }
        val totalExpensesYr = state.expenseLedger.sumOf { it.amount }
        val totalDepositsYr = state.gateDeposits.sumOf {
            it.prepaidBlackPugAmount +
                (it.cashBills20 * 20.0) + (it.cashBills10 * 10.0) + (it.cashBills5 * 5.0) + it.cashBills1 + it.cashCoinsTotal +
                it.checks.sumOf { c -> c.amount }
        }
        val conflicts = scanAllWorkspaceDateConflicts(state, today)

        return buildString {
            append("FRONTIER DISTRICT COMMITTEE • MONTHLY ACTIVITIES PROGRESS BRIEF\n")
            append("Hawk Mountain Council • Beaver Family Service Center (610) 926-3406\n")
            append("To: Randy Michael Harders (District Chair) & Mandy Diana Hinkel (District Vice-Chair)\n")
            append("CC: Abby Rose Wertman (Frontier DE, ext. 1233) • Andrew Rimby (District Commissioner)\n")
            append("From: ${state.profile.name} (${state.profile.roleTitle}) • Date: $today\n")
            append("────────────────────────────────────────────────────────\n\n")

            append("1. 18-MONTH CALENDAR & DATE-LOCK PULSE ($yr Cycle)\n")
            append("• Council-Locked District Dates: $lockedCount/${districtActs.size} locked ($proposedCount awaiting Council vote)\n")
            if (yrActs.isEmpty()) {
                append("• No $yr events entered yet — ready to sync from Google Calendar.\n")
            } else {
                yrActs.forEach { act ->
                    val regU = act.unitParticipation.values.count {
                        it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                    }
                    val doneTasks = act.checklist.count { it.done }
                    append("• ${act.title} (${act.targetDate.ifBlank { "Date TBD" }} @ ${act.venue.ifBlank { "Venue TBD" }}): ${DateLockStatus.label(act.dateLockStatus)} • $regU unit(s) • $doneTasks/${act.checklist.size} tasks\n")
                }
            }
            if (conflicts.isNotEmpty()) {
                append("• Co-Pilot Calendar Alerts (${conflicts.size}): ${conflicts.take(2).joinToString(" | ") { "${it.activityTitle}: ${it.headline}" }}\n")
            }

            append("\n2. UNIT ENGAGEMENT, OUTREACH & TURNOUT (LAST 30 DAYS)\n")
            append("• Active Frontier Units Registered/Attended ($yr): $totalRegUnits/${state.frontierUnits.size} unit(s)\n")
            append("• Recorded Gate Attendance ($yr YTD): $totalCheckedYouth Youth + $totalCheckedAdults Adult Leaders\n")
            append("• Personal Unit Outreach Touchpoints (Last 30d): $recentOutreach touchpoint(s) logged\n")

            append("\n3. AD-HOC ACTIVITIES SUPPORT TEAM & CREDENTIAL READINESS\n")
            append("• Confirmed / Appointed Support Team Adults: $confirmedVols (${state.teamMembers.size} total in roster • ${totalVolHours}h service logged)\n")
            val needsAppoint = state.teamMembers.count { it.stage == TeamMemberStage.CONFIRMED }
            if (needsAppoint > 0) {
                append("• Nominating Committee Item: $needsAppoint confirmed Support Team adult(s) ready for annual appointment\n")
            }

            append("\n4. NO-DEFICIT FISCAL & EQUIPMENT STEWARDSHIP\n")
            append("• Logged Revenue / Gate Deposits: \$%.2f • Logged Receipts: \$%.2f (${recentExpenses.size} receipt(s) in last 30d)\n".format(Locale.US, totalDepositsYr, totalExpensesYr))
            val activeLoans = state.gearLoans.count { it.returnedDate.isBlank() }
            append("• District Equipment Totes: ${state.gearTotes.size} tote(s) tracked • $activeLoans active unit gear loan(s)\n")
        }
    }

    fun generateMonthlyCommitteeBriefPdf(
        context: Context,
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): File {
        val briefText = buildMonthlyDistrictCommitteeBrief(state, today)
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(12, 34, 42) }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(217, 119, 6) }
        canvas.drawRoundRect(RectF(32f, 28f, 580f, 96f), 10f, 10f, hdrPaint)
        canvas.drawRect(32f, 91f, 580f, 96f, accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(191, 232, 218)
            textSize = 9.5f
        }
        canvas.drawText("FRONTIER DISTRICT COMMITTEE • MONTHLY ACTIVITIES BRIEF", 46f, 54f, titlePaint)
        canvas.drawText("To: Randy Michael Harders (Chair) & Mandy Diana Hinkel (Vice-Chair) • CC: DE Abby Wertman (ext. 1233)", 46f, 71f, subPaint)
        canvas.drawText("Prepared by ${state.profile.name} (${state.profile.roleTitle}) • $today", 46f, 84f, subPaint)

        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 10.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.2f
        }

        var y = 118f
        briefText.lines().drop(6).forEach { rawLine ->
            if (y > 756f) return@forEach
            val line = rawLine.trimEnd()
            if (line.isBlank()) {
                y += 6f
            } else if (line.first().isDigit() && line.contains(". ")) {
                y += 4f
                canvas.drawText(line.take(86), 38f, y, secPaint)
                y += 14f
            } else {
                // Wrap long lines cleanly at ~92 chars
                var rem = line
                while (rem.isNotEmpty() && y <= 756f) {
                    val chunk = if (rem.length <= 92) rem else {
                        val sp = rem.lastIndexOf(' ', 92).takeIf { it > 40 } ?: 92
                        rem.substring(0, sp)
                    }
                    canvas.drawText(chunk, 42f, y, linePaint)
                    rem = rem.drop(chunk.length).trimStart()
                    y += 12.5f
                }
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, "frontier-monthly-committee-brief-$today.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // -------------------------------------------------------------------------
    // 6. WEATHERPROOF PERMANENT TOTE & CLIPBOARD QR/NFC STICKER SHEET PDF (10-UP)
    // -------------------------------------------------------------------------

    data class ToteQrStickerSpec(
        val codeLabel: String,
        val title: String,
        val subtitle: String,
        val qrPayload: String,
        val nfcPayload: String,
    )

    fun buildToteAndClipboardStickers(state: ActivitiesHubState): List<ToteQrStickerSpec> {
        val baseUrl = normalizeVanityBaseUrl(state.vanityBaseUrl)
        val stickers = mutableListOf<ToteQrStickerSpec>()

        if (state.publicEventBoard.boardCode.isNotBlank()) {
            val code = state.publicEventBoard.boardCode.trim()
            stickers += ToteQrStickerSpec(
                codeLabel = "BOARD • $code",
                title = "Unit Leader Live Event Board",
                subtitle = "Standings, Rotations, Parking & LNT",
                qrPayload = "$baseUrl/?eventBoard=$code",
                nfcPayload = "frontieractivities://board/$code",
            )
        }
        if (state.volunteerShiftBoard.boardCode.isNotBlank()) {
            val vCode = state.volunteerShiftBoard.boardCode.trim()
            stickers += ToteQrStickerSpec(
                codeLabel = "SHIFTS • $vCode",
                title = "2-Hr Volunteer Shift Clipboard",
                subtitle = "Scan to Claim Event-Day Station Shift",
                qrPayload = "$baseUrl/?volunteerBoard=$vCode",
                nfcPayload = "$baseUrl/?volunteerBoard=$vCode",
            )
        }

        state.gearTotes.forEachIndexed { idx, tote ->
            val toteCode = "TOTE-%02d".format(Locale.US, idx + 1)
            val nfcUri = "frontieractivities://tote/${tote.id}"
            stickers += ToteQrStickerSpec(
                codeLabel = "$toteCode • ${tote.category.uppercase(Locale.US)}",
                title = tote.label,
                subtitle = "Loc: ${tote.holderOrLocation.ifBlank { "District Trailer" }} • ${tote.status}",
                qrPayload = "$baseUrl/?tote=${tote.id}",
                nfcPayload = nfcUri,
            )
        }

        if (stickers.isEmpty()) {
            stickers += ToteQrStickerSpec(
                codeLabel = "FRONTIER HQ",
                title = "Frontier District Activities Hub",
                subtitle = "Beaver Service Center • (610) 926-3406",
                qrPayload = baseUrl,
                nfcPayload = baseUrl,
            )
        }
        return stickers.take(10)
    }

    fun generatePermanentToteQrStickerSheetPdf(
        context: Context,
        state: ActivitiesHubState,
    ): File {
        val stickers = buildToteAndClipboardStickers(state)
        val baseUrl = normalizeVanityBaseUrl(state.vanityBaseUrl)

        val pageWidth = 612
        val pageHeight = 792
        val marginX = 24f
        val topY = 58f
        val cols = 2
        val rows = 5
        val cellW = (pageWidth - marginX * 2f) / cols
        val cellH = (pageHeight - topY - 24f) / rows

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas: Canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val hdrTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val hdrSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
        }
        canvas.drawText("FRONTIER DISTRICT • WEATHERPROOF TOTE & CLIPBOARD QR / NFC STICKER SHEET (10-UP 2\"×4\")", marginX, 30f, hdrTitle)
        canvas.drawText("Short URL Domain: $baseUrl • Print on weatherproof vinyl label stock (Avery 5163 / 8163 layout)", marginX, 44f, hdrSub)

        val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            style = Paint.Style.FILL
        }
        val accentFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.FILL
        }
        val badgeTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val stTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val stSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8f
        }
        val stNfc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9)
            textSize = 7.4f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        stickers.forEachIndexed { index, spec ->
            val r = index / cols
            val c = index % cols
            val x0 = marginX + c * cellW
            val y0 = topY + r * cellH
            val rect = RectF(x0 + 4f, y0 + 4f, x0 + cellW - 4f, y0 + cellH - 4f)
            canvas.drawRoundRect(rect, 8f, 8f, cutPaint)

            val topBar = RectF(rect.left, rect.top, rect.right, rect.top + 22f)
            canvas.drawRoundRect(topBar, 8f, 8f, badgeFill)
            canvas.drawRect(rect.left, rect.top + 19f, rect.right, rect.top + 22f, accentFill)
            canvas.drawText("FRONTIER DISTRICT • ${spec.codeLabel.take(28)}", rect.left + 8f, rect.top + 14f, badgeTxt)

            val qrBmp = runCatching { QrCodeGenerator.renderBitmap(spec.qrPayload, targetSizePx = 150) }.getOrNull()
            val qrSize = 84f
            if (qrBmp != null) {
                val qx = rect.right - qrSize - 8f
                val qy = rect.top + 28f
                canvas.drawBitmap(qrBmp, null, RectF(qx, qy, qx + qrSize, qy + qrSize), null)
            }

            val textMaxW = rect.width() - qrSize - 22f
            val approxChars = (textMaxW / 5.2f).toInt().coerceAtLeast(18)
            canvas.drawText(spec.title.take(approxChars), rect.left + 8f, rect.top + 44f, stTitle)
            canvas.drawText(spec.subtitle.take(approxChars + 4), rect.left + 8f, rect.top + 59f, stSub)
            canvas.drawText("Return: Beaver Ctr (610) 926-3406", rect.left + 8f, rect.top + 74f, stSub)
            canvas.drawText("NFC: ${spec.nfcPayload.take(approxChars + 4)}", rect.left + 8f, rect.top + 92f, stNfc)
            canvas.drawText(spec.qrPayload.removePrefix("https://").take(approxChars + 6), rect.left + 8f, rect.bottom - 10f, stSub)
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, "frontier-permanent-tote-qr-stickers.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
