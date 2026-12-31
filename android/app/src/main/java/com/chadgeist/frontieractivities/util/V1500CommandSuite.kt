package com.chadgeist.frontieractivities.util

import android.content.Context
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.DistrictUnitEntry
import com.chadgeist.frontieractivities.model.RunOfShowBlock
import com.chadgeist.frontieractivities.model.UnitEventCheckIn
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

// =========================================================================
// v15.0.0 — PIXEL WATCH 4 PRO FIELD SUITE & HANDS-FREE FIELD DIRECTOR ENGINE
// • Wrist Unit Gate Check-In & Shelter Accountability Roll-Call
// • Live Venue NWS Temperature, Wind-Chill & Severe-Alert Watch Complication Bridge
// • Wrist Voice-to-Lost-&-Found Instant Zero-PII Parser (#LF-XX -> ?eventBoard)
// • Run-of-Show "T-5 Minute Next Block" Countdown & Haptic Trigger Evaluator
// 100% USER-ONLY DATA • ZERO PRE-SEEDED RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

data class ParsedVoiceLostAndFound(
    val description: String,
    val foundAtZone: String,
)

data class NextRosCountdownInfo(
    val blockId: String,
    val timeLabel: String,
    val title: String,
    val ownerRole: String,
    val minutesUntil: Int,
    val isWithinFiveMinAlertWindow: Boolean,
)

data class WatchGateUnitSummary(
    val unitId: String,
    val activityId: String,
    val unitLabel: String,
    val unitType: String,
    val participationStage: String,
    val youthCount: Int,
    val adultCount: Int,
    val shelterAccountedFor: Boolean,
)

object V1500CommandSuite {

    private val EMAIL_PII_REGEX = Regex(
        """(?:(?:\b(?:or|and)\s+)?\b(?:please\s+)?(?:call|text|phone|email|contact|reach)(?:\s+me)?(?:\s+at)?\s+)?\S+@\S+\.\S+""",
        RegexOption.IGNORE_CASE
    )
    private val PHONE_PII_REGEX = Regex(
        """(?:(?:\b(?:or|and)\s+)?\b(?:please\s+)?(?:call|text|phone|email|contact|reach)(?:\s+me)?(?:\s+at)?\s+)?\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b""",
        RegexOption.IGNORE_CASE
    )
    private val LEADING_LF_VERB_REGEX =
        Regex("""^(?:lost\s+and\s+found|lost|found|missing|dropped|left\s+behind|post|log)\s+""", RegexOption.IGNORE_CASE)
    private val ZONE_SPLITTER_REGEX =
        Regex("""\s+(?:found\s+at|found\s+near|found\s+by|found\s+in|at|near|by|outside|inside)\s+([A-Za-z0-9#&\-\s]{2,36})$""", RegexOption.IGNORE_CASE)
    private val CLOCK_TIME_REGEX =
        Regex("""^\s*(\d{1,2})(?::(\d{2}))?\s*([AaPp][Mm])?\s*$""")

    /**
     * Parses a natural spoken or typed Lost & Found phrase (e.g.,
     * "Lost green water bottle at Station 2" or "Found blue rain jacket near Archery Range")
     * into a clean, zero-PII item description and detected station/zone.
     */
    fun parseVoiceLostAndFoundTranscript(rawTranscript: String): ParsedVoiceLostAndFound? {
        var cleaned = rawTranscript
            .replace(EMAIL_PII_REGEX, "")
            .replace(PHONE_PII_REGEX, "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', ',', ';', '!', '?')
        if (cleaned.isBlank()) return null

        cleaned = cleaned.replace(LEADING_LF_VERB_REGEX, "").trim()
        if (cleaned.isBlank()) return null

        var zone = "Field / Station Area"
        val zoneMatch = ZONE_SPLITTER_REGEX.find(cleaned)
        if (zoneMatch != null) {
            val candidateZone = zoneMatch.groupValues[1].trim()
            val remainingDesc = cleaned.substring(0, zoneMatch.range.first)
                .replace(Regex("""\s+found$""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (candidateZone.isNotBlank() && remainingDesc.length >= 2) {
                zone = candidateZone.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                }.take(36)
                cleaned = remainingDesc
            }
        }

        val finalDesc = cleaned.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }.take(110)

        return if (finalDesc.isBlank()) null else ParsedVoiceLostAndFound(
            description = finalDesc,
            foundAtZone = zone,
        )
    }

    fun nextLostAndFoundCode(existing: List<LostAndFoundItem>): String {
        val maxExisting = existing.mapNotNull { item ->
            Regex("""LF-(\d+)""", RegexOption.IGNORE_CASE)
                .find(item.itemCode)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
        }.maxOrNull() ?: existing.size
        val nextNum = maxExisting + 1
        return "LF-%02d".format(Locale.US, nextNum)
    }

    fun postVoiceLostAndFoundIntoState(
        state: ActivitiesHubState,
        rawTranscript: String,
        activityId: String = "",
        pickupLocation: String = "HQ Check-In Canopy",
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Pair<ActivitiesHubState, LostAndFoundItem>? {
        val parsed = parseVoiceLostAndFoundTranscript(rawTranscript) ?: return null
        val resolvedActId = activityId.ifBlank {
            state.publicEventBoard.focusedActivityId.ifBlank {
                state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }?.id.orEmpty()
            }
        }
        val code = nextLostAndFoundCode(state.lostAndFoundItems)
        val created = LostAndFoundItem(
            id = "lf-$nowEpochMs",
            itemCode = code,
            activityId = resolvedActId,
            description = parsed.description,
            foundAtZone = parsed.foundAtZone,
            pickupLocation = pickupLocation.ifBlank { "HQ Check-In Canopy" },
            claimedByUnit = "",
            isClaimed = false,
        )
        val updatedState = state.copy(
            lostAndFoundItems = listOf(created) + state.lostAndFoundItems,
        )
        return updatedState to created
    }

    fun toggleLostAndFoundClaimedInState(
        state: ActivitiesHubState,
        itemIdOrCode: String,
        claimedByUnit: String = "",
    ): Pair<ActivitiesHubState, LostAndFoundItem>? {
        val key = itemIdOrCode.trim()
        if (key.isBlank()) return null
        val target = state.lostAndFoundItems.firstOrNull {
            it.id == key || it.itemCode.equals(key, ignoreCase = true)
        } ?: return null
        val nextClaimed = !target.isClaimed
        val updatedItem = target.copy(
            isClaimed = nextClaimed,
            claimedByUnit = if (nextClaimed) claimedByUnit.trim().ifBlank { target.claimedByUnit.ifBlank { "Claimed at HQ" } } else "",
        )
        val updatedList = state.lostAndFoundItems.map {
            if (it.id == target.id) updatedItem else it
        }
        return state.copy(lostAndFoundItems = updatedList) to updatedItem
    }

    /**
     * Builds the user-only list of Frontier Packs/Troops relevant to the active event
     * for rotary-crown gate check-in and shelter roll-call on Pixel Watch 4.
     */
    fun buildWatchGateUnits(
        state: ActivitiesHubState,
        focusedActivity: DistrictActivity? = null,
    ): List<WatchGateUnitSummary> {
        val targetAct = focusedActivity
            ?: state.activities.firstOrNull { it.id == state.publicEventBoard.focusedActivityId }
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()

        val actId = targetAct?.id.orEmpty()
        val checkInsByLabel = state.derbyAndCheckIn.unitCheckIns
            .filter { actId.isBlank() || it.activityId == actId }
            .associateBy { it.unitLabel.trim().lowercase(Locale.US) }
        val shelterByLabel = state.shelterRollCalls
            .filter { actId.isBlank() || it.activityId.isBlank() || it.activityId == actId }
            .associateBy { it.unitLabel.trim().lowercase(Locale.US) }

        val scopedUnits = state.frontierUnits.filter { unit ->
            when (targetAct?.track) {
                "CUB_SCOUTS", "DAY_CAMP" -> unit.unitType.equals("PACK", ignoreCase = true) ||
                    targetAct.unitParticipation.containsKey(unit.id)
                "SCOUTS_BSA" -> unit.unitType.equals("TROOP", ignoreCase = true) ||
                    targetAct.unitParticipation.containsKey(unit.id)
                else -> true
            }
        }.ifEmpty { state.frontierUnits }

        return scopedUnits.map { u ->
            val norm = u.unitLabel.trim().lowercase(Locale.US)
            val ci = checkInsByLabel[norm]
            val stage = when {
                targetAct?.unitParticipation?.get(u.id) == UnitParticipationStage.CHECKED_IN || ci != null ->
                    UnitParticipationStage.CHECKED_IN
                targetAct != null ->
                    targetAct.unitParticipation[u.id] ?: UnitParticipationStage.NONE
                else -> UnitParticipationStage.NONE
            }
            WatchGateUnitSummary(
                unitId = u.id,
                activityId = actId,
                unitLabel = u.unitLabel,
                unitType = u.unitType,
                participationStage = stage,
                youthCount = ci?.youthCount ?: 0,
                adultCount = ci?.adultCount ?: 0,
                shelterAccountedFor = shelterByLabel[norm]?.accountedFor == true,
            )
        }.sortedWith(
            compareBy<WatchGateUnitSummary> {
                when (it.participationStage) {
                    UnitParticipationStage.REGISTERED -> 0
                    UnitParticipationStage.VERBAL_RT -> 1
                    UnitParticipationStage.CHECKED_IN -> 2
                    else -> 3
                }
            }.thenBy { it.unitLabel }
        )
    }

    /**
     * Marks a registered/invited Pack or Troop arrived (or un-checks) at the event gate
     * from Pixel Watch 4 rotary crown, updating unitParticipation, unitCheckIns, and aggregate headcounts.
     */
    fun applyWristUnitGateCheckIn(
        state: ActivitiesHubState,
        activityId: String,
        unitId: String,
        unitLabel: String,
        arrived: Boolean,
        youthDelta: Int = 0,
        adultDelta: Int = 0,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Pair<ActivitiesHubState, String> {
        val targetAct = state.activities.firstOrNull { it.id == activityId }
            ?: state.activities.firstOrNull { it.id == state.publicEventBoard.focusedActivityId }
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()

        val matchedUnit = state.frontierUnits.firstOrNull {
            (unitId.isNotBlank() && it.id == unitId) ||
                (unitLabel.isNotBlank() && it.unitLabel.equals(unitLabel.trim(), ignoreCase = true))
        }
        val cleanLabel = (matchedUnit?.unitLabel ?: unitLabel.trim()).ifBlank { return state to "" }
        val resolvedUnit = matchedUnit ?: DistrictUnitEntry(
            id = unitId.ifBlank { "unit-${cleanLabel.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-")}" },
            unitLabel = cleanLabel,
            unitType = if (cleanLabel.startsWith("Troop", ignoreCase = true)) "TROOP" else "PACK",
        )
        val nextUnits = if (matchedUnit != null) state.frontierUnits else state.frontierUnits + resolvedUnit

        if (targetAct == null) {
            return state.copy(frontierUnits = nextUnits) to "Saved $cleanLabel"
        }

        val existingCi = state.derbyAndCheckIn.unitCheckIns.firstOrNull {
            it.activityId == targetAct.id && it.unitLabel.equals(cleanLabel, ignoreCase = true)
        }
        val nextYouth = ((existingCi?.youthCount ?: 0) + youthDelta).coerceAtLeast(0)
        val nextAdult = ((existingCi?.adultCount ?: 0) + adultDelta).coerceAtLeast(0)

        val nextUnitCheckIns = if (arrived) {
            val updatedCi = UnitEventCheckIn(
                id = existingCi?.id ?: "uci-${targetAct.id}-${resolvedUnit.id}-$nowEpochMs",
                activityId = targetAct.id,
                unitLabel = cleanLabel,
                youthCount = nextYouth,
                adultCount = if (existingCi == null && nextAdult == 0 && adultDelta == 0) 2 else nextAdult,
                paidVerified = existingCi?.paidVerified ?: true,
                twoDeepVerified = true,
            )
            state.derbyAndCheckIn.unitCheckIns
                .filterNot { it.activityId == targetAct.id && it.unitLabel.equals(cleanLabel, ignoreCase = true) } +
                updatedCi
        } else {
            state.derbyAndCheckIn.unitCheckIns
                .filterNot { it.activityId == targetAct.id && it.unitLabel.equals(cleanLabel, ignoreCase = true) }
        }

        val nextStage = if (arrived) UnitParticipationStage.CHECKED_IN else UnitParticipationStage.REGISTERED
        val nextPartMap = targetAct.unitParticipation + (resolvedUnit.id to nextStage)
        val checkedInUnitCount = nextPartMap.values.count { it == UnitParticipationStage.CHECKED_IN }

        // Adjust event headcount delta cleanly when youthDelta/adultDelta were tapped on wrist
        val appliedYouthDelta = if (arrived) youthDelta else -(existingCi?.youthCount ?: 0)
        val appliedAdultDelta = if (arrived) {
            if (existingCi == null && adultDelta == 0) 2 else adultDelta
        } else {
            -(existingCi?.adultCount ?: 0)
        }

        val nextActivities = state.activities.map { act ->
            if (act.id == targetAct.id) {
                act.copy(
                    unitParticipation = nextPartMap,
                    checkedInUnits = checkedInUnitCount,
                    checkedInYouth = (act.checkedInYouth + appliedYouthDelta).coerceAtLeast(0),
                    checkedInAdults = (act.checkedInAdults + appliedAdultDelta).coerceAtLeast(0),
                )
            } else act
        }

        // Keep Shelter Roll-Call roster synced if this unit just checked in at the gate
        val nextShelter = if (arrived && state.shelterRollCalls.isNotEmpty() &&
            state.shelterRollCalls.none { it.unitLabel.equals(cleanLabel, ignoreCase = true) }
        ) {
            state.shelterRollCalls + ShelterAccountabilityEntry(
                id = "shrc-${targetAct.id}-${resolvedUnit.id}",
                activityId = targetAct.id,
                unitLabel = cleanLabel,
                accountedFor = false,
            )
        } else state.shelterRollCalls

        val nextState = state.copy(
            frontierUnits = nextUnits,
            activities = nextActivities,
            derbyAndCheckIn = state.derbyAndCheckIn.copy(unitCheckIns = nextUnitCheckIns),
            shelterRollCalls = nextShelter,
        )
        val statusMsg = if (arrived) {
            "$cleanLabel Checked In at Gate ✓"
        } else {
            "$cleanLabel reset to Registered"
        }
        return nextState to statusMsg
    }

    /**
     * Parses clock labels like "7:30 AM", "12:15 PM", "13:30", or "9 AM" to minutes since midnight.
     */
    fun parseClockLabelMinutesOfDay(timeLabel: String): Int? {
        val m = CLOCK_TIME_REGEX.matchEntire(timeLabel.trim()) ?: return null
        val rawHour = m.groupValues[1].toIntOrNull() ?: return null
        val minute = m.groupValues[2].takeIf { it.isNotBlank() }?.toIntOrNull() ?: 0
        if (minute !in 0..59) return null
        val mer = m.groupValues[3].uppercase(Locale.US)
        val hour24 = when {
            mer == "AM" -> if (rawHour == 12) 0 else if (rawHour in 1..11) rawHour else return null
            mer == "PM" -> if (rawHour == 12) 12 else if (rawHour in 1..11) rawHour + 12 else return null
            else -> if (rawHour in 0..23) rawHour else return null
        }
        return hour24 * 60 + minute
    }

    fun evaluateNextRunOfShowCountdown(
        runOfShow: List<RunOfShowBlock>,
        nowTime: LocalTime = LocalTime.now(),
    ): NextRosCountdownInfo? {
        val nowMins = nowTime.hour * 60 + nowTime.minute
        val pendingTimed = runOfShow
            .filter { !it.done }
            .mapNotNull { blk ->
                val mins = parseClockLabelMinutesOfDay(blk.timeLabel) ?: return@mapNotNull null
                blk to (mins - nowMins)
            }
            .filter { it.second >= -15 }
            .minByOrNull { it.second } ?: return null

        val (blk, deltaMin) = pendingTimed
        return NextRosCountdownInfo(
            blockId = blk.id,
            timeLabel = blk.timeLabel,
            title = blk.title,
            ownerRole = blk.ownerRole,
            minutesUntil = deltaMin,
            isWithinFiveMinAlertWindow = deltaMin in 0..5,
        )
    }

    /**
     * Resolves cached (or live when requested) National Weather Service assessment for the next
     * user-entered event venue to populate the Pixel Watch 4 Weather Complication, Tile, and Camporee AOD HUD.
     */
    fun buildWatchVenueWeatherJson(
        context: Context?,
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
        forceLiveFetch: Boolean = false,
    ): JSONObject {
        val upcomingAct = state.activities
            .mapNotNull { act ->
                val d = runCatching { LocalDate.parse(act.targetDate.trim()) }.getOrNull()
                if (d != null && !d.isBefore(today)) act to ChronoUnit.DAYS.between(today, d) else null
            }
            .minByOrNull { it.second }
            ?.first
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            ?: state.activities.firstOrNull()

        val loc = V900CommandSuite.resolveEventVenueLocation(upcomingAct, state.venueDirectory)
        val assessment = if (context != null) {
            if (forceLiveFetch) {
                ActivitiesWeatherService.fetchLiveVenueWeatherAssessment(context, loc)
                    ?: ActivitiesWeatherService.loadCachedVenueWeatherAssessment(context, loc)
            } else {
                ActivitiesWeatherService.loadCachedVenueWeatherAssessment(context, loc)
            }
        } else null

        if (assessment != null) {
            return JSONObject().apply {
                put("hasData", true)
                put("venueLabel", assessment.venueLabel)
                put("lat", loc.lat)
                put("lon", loc.lon)
                put("tempF", assessment.temperatureF)
                put("windChillF", assessment.windChillF)
                put("heatIndexF", assessment.heatIndexF)
                put("feelsLikeF", assessment.feelsLikeF)
                put("feelsLikeKind", assessment.feelsLikeKind)
                put("windSpeedMph", assessment.windSpeedMph)
                put("windLabel", assessment.windLabel)
                put("shortForecast", assessment.shortForecast)
                put("activeAlert", assessment.activeAlert.orEmpty())
                put("severity", assessment.severity)
                put("recommendHold", assessment.recommendThirtyMinHold)
                put("sunsetLabel", assessment.sunsetLabel)
            }
        }

        val fallbackCached = if (context != null) {
            ActivitiesWeatherService.loadCachedWeather(context, loc)
        } else null

        if (fallbackCached != null) {
            return JSONObject().apply {
                put("hasData", true)
                put("venueLabel", loc.shortName)
                put("lat", loc.lat)
                put("lon", loc.lon)
                put("tempF", fallbackCached.temperatureF)
                put("windChillF", fallbackCached.windChillF)
                put("heatIndexF", fallbackCached.temperatureF)
                put("feelsLikeF", fallbackCached.windChillF)
                put("feelsLikeKind", if (fallbackCached.windChillF < fallbackCached.temperatureF) "WIND_CHILL" else "ACTUAL")
                put("windSpeedMph", fallbackCached.windSpeedMph)
                put("windLabel", fallbackCached.windLabel)
                put("shortForecast", fallbackCached.shortForecast)
                put("activeAlert", fallbackCached.activeAlert.orEmpty())
                put("severity", if (!fallbackCached.activeAlert.isNullOrBlank()) GtssWeatherSeverity.CAUTION else GtssWeatherSeverity.ALL_CLEAR)
                put("recommendHold", false)
                put("sunsetLabel", fallbackCached.sunsetLabel)
            }
        }

        return JSONObject().apply {
            put("hasData", false)
            put("venueLabel", loc.shortName)
            put("lat", loc.lat)
            put("lon", loc.lon)
            put("sunsetLabel", ActivitiesWeatherService.computeOfflineSunsetLabel(loc.lat, loc.lon, today))
        }
    }
}
