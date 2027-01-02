package com.chadgeist.frontieractivities.wear

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.chadgeist.frontieractivities.wear.complication.FrontierWatchComplicationService
import com.chadgeist.frontieractivities.wear.tile.FrontierWatchTileService
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

data class WatchRunOfShowStub(
    val id: String,
    val timeLabel: String,
    val title: String,
    val ownerRole: String = "",
    val done: Boolean = false,
)

data class WatchCustomCriterionStub(
    val id: String,
    val label: String,
    val maxPoints: Int = 25,
)

data class WatchCustomEntryStub(
    val id: String,
    val unitLabel: String,
    val teamOrDenName: String,
    val scoresByCriterionId: Map<String, Int> = emptyMap(),
) {
    val totalPoints: Int
        get() = scoresByCriterionId.values.sum()
}

data class WatchCustomCompStub(
    val id: String,
    val title: String,
    val track: String = "SCOUTS_BSA",
    val criteria: List<WatchCustomCriterionStub> = emptyList(),
    val entries: List<WatchCustomEntryStub> = emptyList(),
)

data class WatchActivityStub(
    val id: String,
    val title: String,
    val targetDate: String,
    val venue: String,
    val dateLockStatus: String,
    val checkedInYouth: Int,
    val checkedInAdults: Int,
    val track: String = "",
    val runOfShow: List<WatchRunOfShowStub> = emptyList(),
    val walkInYouthCount: Int = 0,
    val walkInAdultCount: Int = 0,
    val envelopeDepositDollars: Double = 0.0,
)

data class WatchSpeedDialEntry(
    val name: String,
    val role: String,
    val displayPhone: String,
    val dial: String,
)

data class WatchFirstAidStub(
    val stationName: String = "Station 1",
    val scenarioTitle: String = "1. Compound Tibia Fracture & Trail Shock",
    val problemDurationSec: Int = 720,
    val rankedPatrolCount: Int = 0,
    val topPatrolSummary: String = "No patrols scored yet",
    val liveRoomCode: String = "",
)

data class WatchDerbyStub(
    val carsPassed: Int = 0,
    val heatsCompleted: Int = 0,
    val totalHeats: Int = 0,
    val onTrackHeatNumber: Int = 0,
    val onTrackLanes: String = "No Perfect-N heats queued",
    val onDeckHeatNumber: Int = 0,
    val onDeckCars: String = "",
    val leaderSummary: String = "Awaiting first heat",
)

data class WatchRotationAssignment(
    val group: String,
    val station: String,
)

data class WatchRotationStub(
    val activePeriodNumber: Int = 1,
    val totalPeriods: Int = 6,
    val blockMinutes: Int = 25,
    val startClock: String = "9:45 AM",
    val endClock: String = "10:10 AM",
    val assignments: List<WatchRotationAssignment> = listOf(
        WatchRotationAssignment("Group A", "Station 1: Archery Range"),
        WatchRotationAssignment("Group B", "Station 2: BB / Slingshot"),
        WatchRotationAssignment("Group C", "Station 3: Scoutcraft & Knots"),
        WatchRotationAssignment("Group D", "Station 4: Nature & Trail Lore"),
    ),
)

data class WatchShelterEntryStub(
    val id: String,
    val activityId: String = "",
    val unitLabel: String,
    val shelterZone: String = "Main Shelter",
    val accountedFor: Boolean = false,
)

data class WatchDerbyPitStub(
    val id: String,
    val carNumber: String,
    val unitLabel: String = "",
    val measuredWeightOz: Double = 5.05,
    val status: String = "IN_PIT_REPAIR",
)

data class WatchOrienteeringRunStub(
    val id: String,
    val waveNumber: Int = 1,
    val unitLabel: String,
    val patrolOrTeamName: String,
    val status: String = "STAGED",
    val netTimeLabel: String = "00:00",
)

data class WatchOutreachUnitStub(
    val unitLabel: String,
    val needsPersonalInvite: Boolean = true,
    val lastTouchDate: String = "",
)

data class WatchLoadItemStub(
    val id: String,
    val itemName: String,
    val vehicleZone: String = "TRACK_TRAILER",
    val loadStage: String = "STAGED",
)

data class WatchVenueWeatherStub(
    val hasData: Boolean = false,
    val venueLabel: String = "Frontier Venue",
    val lat: Double = 40.3621,
    val lon: Double = -75.7457,
    val tempF: Int = 0,
    val windChillF: Int = 0,
    val heatIndexF: Int = 0,
    val feelsLikeF: Int = 0,
    val feelsLikeKind: String = "ACTUAL",
    val windSpeedMph: Int = 0,
    val windLabel: String = "",
    val shortForecast: String = "",
    val activeAlert: String = "",
    val severity: String = "ALL_CLEAR",
    val recommendHold: Boolean = false,
    val sunsetLabel: String = "",
)

data class WatchGateUnitStub(
    val unitId: String,
    val activityId: String = "",
    val unitLabel: String,
    val unitType: String = "PACK",
    val participationStage: String = "NONE",
    val youthCount: Int = 0,
    val adultCount: Int = 0,
    val shelterAccountedFor: Boolean = false,
)

data class WatchLostAndFoundStub(
    val id: String,
    val itemCode: String,
    val activityId: String = "",
    val description: String,
    val foundAtZone: String = "Field / Station Area",
    val pickupLocation: String = "HQ Check-In Canopy",
    val isClaimed: Boolean = false,
)

data class WatchMultiClockPrefs(
    val faEndEpochMs: Long = 0L,
    val faPausedRemainingSec: Int = 0,
    val rotEndEpochMs: Long = 0L,
    val rotPausedRemainingSec: Int = 0,
    val klStartEpochMs: Long = 0L,
    val klAccumulatedSec: Int = 0,
    val fiveMinRosHapticEnabled: Boolean = true,
    val camporeeAodEnabled: Boolean = false,
    val redNightVisionEnabled: Boolean = false,
    val winterGloveEnabled: Boolean = false,
)

data class WatchRosNextCountdown(
    val block: WatchRunOfShowStub,
    val minutesUntil: Int,
    val isWithinFiveMinWindow: Boolean,
)

data class WatchSnapshot(
    val updatedAtEpochMs: Long,
    val selectedCycleYear: Int,
    val districtName: String,
    val weatherHoldEpochMs: Long,
    val nextRoundtableDate: String,
    val daysUntilRoundtable: Long,
    val eventBoardCode: String,
    val firstAid: WatchFirstAidStub,
    val derby: WatchDerbyStub,
    val rotation: WatchRotationStub,
    val activities: List<WatchActivityStub>,
    val speedDial: List<WatchSpeedDialEntry>,
    val klondikeSummary: String = "No Klondike sleds scored yet",
    val klondikePatrolNames: List<String> = emptyList(),
    val latestDispatchSummary: String = "Radio Net Clear • Ch 1 HQ",
    val latestGateArrival: String = "",
    val chairBriefing: String = "Frontier District Watch HQ ready. Sync with your Pixel phone for your live schedule and Roundtable countdown.",
    val activeGearLoans: Int = 0,
    val customCompSummary: String = "",
    val customCompetitions: List<WatchCustomCompStub> = emptyList(),
    val proactiveAlertCount: Int = 0,
    val overdueGearCount: Int = 0,
    val expiringToteCount: Int = 0,
    val shelterRollCalls: List<WatchShelterEntryStub> = emptyList(),
    val derbyPitQueue: List<WatchDerbyPitStub> = emptyList(),
    val orienteeringRuns: List<WatchOrienteeringRunStub> = emptyList(),
    val pendingCoLeadCount: Int = 0,
    val roundtableUnits: List<WatchOutreachUnitStub> = emptyList(),
    val loadManifest: List<WatchLoadItemStub> = emptyList(),
    val venueWeather: WatchVenueWeatherStub = WatchVenueWeatherStub(),
    val gateUnits: List<WatchGateUnitStub> = emptyList(),
    val lostAndFoundItems: List<WatchLostAndFoundStub> = emptyList(),
    val parkingStatus: String = "MAIN_LOT_OPEN",
    val lntPendingCount: Int = 0,
    val volunteerBoardCode: String = "",
    val vanityBaseUrl: String = "",
    val springBracket: WatchSpringBracketStub = WatchSpringBracketStub(),
    val campfireCue: WatchCampfireCueStub = WatchCampfireCueStub(),
    val dayCampDirector: WatchDayCampDirectorStub = WatchDayCampDirectorStub(),
    val v19Command: WatchV19CommandStub = WatchV19CommandStub(),
    val v20Autonomous: WatchV20AutonomousStub = WatchV20AutonomousStub(),
    val v21Rata: WatchV21RataStub = WatchV21RataStub(),
)

data class WatchV21RataStub(
    val disciplineLabel: String = "Archery",
    val lineStatus: String = "COLD_SAFE",
    val ratioBadge: String = "Ratio Verified",
    val activeRelayNumber: Int = 1,
    val relayDurationMinutes: Int = 15,
    val relayEndEpochMs: Long = 0L,
    val onLineUnitSummary: String = "Cold Line • Ready",
)

data class WatchV20AutonomousStub(
    val autonomousLocked: Boolean = false,
    val warRoomEnabled: Boolean = false,
    val federationSummary: String = "Council Cup Tied (0–0)",
    val portalSlug: String = "",
    val eapSummary: String = "Shelter: Main Dining Hall / Gym • Ch 3 Med",
    val cachedRosBlockCount: Int = 0,
    val cachedUnitCount: Int = 0,
    val checkpointCount: Int = 0,
)

data class WatchV19CommandStub(
    val wayfinderTargetName: String = "",
    val wayfinderSummary: String = "",
    val wayfinderMagneticDeg: Int = 0,
    val wayfinderCardinal: String = "",
    val wayfinderYards: Int = 0,
    val waypointCount: Int = 0,
    val hqRoomCode: String = "",
    val hqRoomLive: Boolean = false,
    val hqPeerCount: Int = 1,
    val hqLatestPulse: String = "",
    val dressRehearsalScorePct: Int = 0,
    val dressRehearsalVerdict: String = "ACTION_NEEDED",
    val checkedInUnitCount: Int = 0,
    val checkedInYouthTotal: Int = 0,
    val livePillActive: Boolean = false,
    val laneBiasBadge: String = "Track Balanced (awaiting heats)",
    val laneBiasNeedsAttention: Boolean = false,
    val ballotSummary: String = "🗳️ Ballot Ready (0 votes)",
    val tactileSignatureCode: String = "TWO_MIN_WARNING",
    val tactileFiredEpochMs: Long = 0L,
    val largePrint14pt: Boolean = false,
)

data class WatchSpringBracketStub(
    val eventModeLabel: String = "Raingutter Regatta",
    val hasActiveMatch: Boolean = false,
    val matchNumber: Int = 0,
    val roundNumber: Int = 0,
    val bracketSide: String = "",
    val lane1Craft: String = "",
    val lane1Unit: String = "",
    val lane2Craft: String = "",
    val lane2Unit: String = "",
    val leaderSummary: String = "Add Regatta / Rocket craft on Pixel",
)

data class WatchCampfireCueStub(
    val totalItems: Int = 0,
    val doneCount: Int = 0,
    val currentId: String = "",
    val currentTitle: String = "",
    val currentUnit: String = "",
    val currentKind: String = "",
    val nextTitle: String = "",
    val screened: Boolean = true,
)

data class WatchDayCampDirectorStub(
    val activeDayCode: String = "MON",
    val activeDayLabel: String = "Mon",
    val dailyTheme: String = "",
    val heatIndexF: Int = 82,
    val hydrationTierBadge: String = "🟡 80°F+ Caution Hydration",
    val intervalMinutes: Int = 30,
    val bellsLoggedToday: Int = 0,
    val lastBellRangAtLabel: String = "",
    val paritySummaryBadge: String = "No Mon Dens Logged",
    val allDensAccountedFor: Boolean = false,
    val ncapReadyPct: Int = 0,
)

object WatchStoreAndSync {

    const val PATH_WATCH_SNAPSHOT = "/frontier/watch_snapshot"
    const val PATH_WATCH_SNAPSHOT_MSG = "/frontier/snapshot_push"
    const val PATH_WATCH_CMD = "/frontier/cmd"
    const val PATH_PHONE_PING = "/frontier/ping"
    const val ACTION_WEAR_SNAPSHOT_UPDATED = "com.chadgeist.frontieractivities.wear.ACTION_SNAPSHOT_UPDATED"

    private const val PREFS_NAME = "frontier_watch4_store"
    private const val KEY_SNAPSHOT_JSON = "snapshot_json_v1"
    private val LEGACY_SEEDED_WATCH_IDS =
        Regex("""^(cub-fall|cub-pinewood|cub-spring|bsa-first-aid|day-camp-ops)-\d{4}$""")

    fun computeDefaultRoundtable(today: LocalDate = LocalDate.now()): Pair<String, Long> {
        val thisMonthSecondWed = today.withDayOfMonth(1)
            .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.WEDNESDAY))
        val next = if (!thisMonthSecondWed.isBefore(today)) {
            thisMonthSecondWed
        } else {
            today.plusMonths(1).withDayOfMonth(1)
                .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.WEDNESDAY))
        }
        return next.toString() to ChronoUnit.DAYS.between(today, next)
    }

    fun defaultSnapshot(today: LocalDate = LocalDate.now()): WatchSnapshot {
        val (rtDate, rtDays) = computeDefaultRoundtable(today)
        return WatchSnapshot(
            updatedAtEpochMs = 0L,
            selectedCycleYear = 2027,
            districtName = "Frontier District",
            weatherHoldEpochMs = 0L,
            nextRoundtableDate = rtDate,
            daysUntilRoundtable = rtDays,
            eventBoardCode = "",
            firstAid = WatchFirstAidStub(),
            derby = WatchDerbyStub(),
            rotation = WatchRotationStub(),
            activities = emptyList(),
            speedDial = listOf(
                WatchSpeedDialEntry("Abby Rose Wertman", "Frontier DE • ext. 1233", "(610) 926-3406 ext. 1233", "6109263406,1233"),
                WatchSpeedDialEntry("Cole Mitchell", "HMSR & Camping • ext. 1218", "(610) 926-3406 ext. 1218", "6109263406,1218"),
                WatchSpeedDialEntry("Victoria Krott", "Scout Shop / Reg • ext. 1210", "(610) 926-3406 ext. 1210", "6109263406,1210"),
                WatchSpeedDialEntry("Linda Preston", "Accounting • ext. 1212", "(610) 926-3406 ext. 1212", "6109263406,1212"),
                WatchSpeedDialEntry("Andrew Nam", "Scout Exec / Outdoor • ext. 1225", "(610) 926-3406 ext. 1225", "6109263406,1225"),
            ),
        )
    }

    fun decodeSnapshot(rawJson: String): WatchSnapshot {
        val def = defaultSnapshot()
        val root = runCatching { JSONObject(rawJson) }.getOrElse { return def }
        val faObj = root.optJSONObject("firstAid")
        val dbObj = root.optJSONObject("derby")
        val rotObj = root.optJSONObject("rotation")

        val rotAssigns = buildList {
            val arr = rotObj?.optJSONArray("assignments")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        WatchRotationAssignment(
                            group = o.optString("group", ""),
                            station = o.optString("station", ""),
                        )
                    )
                }
            }
        }.ifEmpty { def.rotation.assignments }

        val acts = buildList {
            val arr = root.optJSONArray("activities")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rosList = buildList {
                        val rArr = o.optJSONArray("runOfShow")
                        if (rArr != null) {
                            for (j in 0 until rArr.length()) {
                                val ro = rArr.optJSONObject(j) ?: continue
                                add(
                                    WatchRunOfShowStub(
                                        id = ro.optString("id", "ros-$j"),
                                        timeLabel = ro.optString("timeLabel", ""),
                                        title = ro.optString("title", ""),
                                        ownerRole = ro.optString("ownerRole", ""),
                                        done = ro.optBoolean("done", false),
                                    )
                                )
                            }
                        }
                    }
                    val stub = WatchActivityStub(
                        id = o.optString("id", "act-$i"),
                        title = o.optString("title", "Frontier Activity"),
                        targetDate = o.optString("targetDate", ""),
                        venue = o.optString("venue", ""),
                        dateLockStatus = o.optString("dateLockStatus", "NEEDS_DATE"),
                        checkedInYouth = o.optInt("checkedInYouth", 0),
                        checkedInAdults = o.optInt("checkedInAdults", 0),
                        track = o.optString("track", ""),
                        runOfShow = rosList,
                        walkInYouthCount = o.optInt("walkInYouthCount", 0),
                        walkInAdultCount = o.optInt("walkInAdultCount", 0),
                        envelopeDepositDollars = o.optDouble("envelopeDepositDollars", 0.0),
                    )
                    val isUntouchedLegacyStub = LEGACY_SEEDED_WATCH_IDS.matches(stub.id) &&
                        stub.targetDate.isBlank() &&
                        (stub.venue.isBlank() || stub.venue == "HMSR") &&
                        stub.checkedInYouth == 0 &&
                        stub.checkedInAdults == 0
                    if (!isUntouchedLegacyStub) {
                        add(stub)
                    }
                }
            }
        }

        val dials = buildList {
            val arr = root.optJSONArray("speedDial")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        WatchSpeedDialEntry(
                            name = o.optString("name", ""),
                            role = o.optString("role", ""),
                            displayPhone = o.optString("displayPhone", ""),
                            dial = o.optString("dial", ""),
                        )
                    )
                }
            }
        }.ifEmpty { def.speedDial }

        val klPatrols = buildList {
            val arr = root.optJSONArray("klondikePatrolNames")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val p = arr.optString(i, "").trim()
                    if (p.isNotBlank()) add(p)
                }
            }
        }

        val customComps = buildList {
            val arr = root.optJSONArray("customCompetitions")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val co = arr.optJSONObject(i) ?: continue
                    val crits = buildList {
                        val ca = co.optJSONArray("criteria")
                        if (ca != null) {
                            for (j in 0 until ca.length()) {
                                val cr = ca.optJSONObject(j) ?: continue
                                add(
                                    WatchCustomCriterionStub(
                                        id = cr.optString("id", "c${j + 1}"),
                                        label = cr.optString("label", "Criterion ${j + 1}"),
                                        maxPoints = cr.optInt("maxPoints", 25).coerceAtLeast(1),
                                    )
                                )
                            }
                        }
                    }
                    val ents = buildList {
                        val ea = co.optJSONArray("entries")
                        if (ea != null) {
                            for (j in 0 until ea.length()) {
                                val eo = ea.optJSONObject(j) ?: continue
                                val scObj = eo.optJSONObject("scores")
                                val scMap = mutableMapOf<String, Int>()
                                if (scObj != null) {
                                    val keys = scObj.keys()
                                    while (keys.hasNext()) {
                                        val k = keys.next()
                                        scMap[k] = scObj.optInt(k, 0)
                                    }
                                }
                                add(
                                    WatchCustomEntryStub(
                                        id = eo.optString("id", "ent-$j"),
                                        unitLabel = eo.optString("unitLabel", "Unit"),
                                        teamOrDenName = eo.optString("teamOrDenName", "Team"),
                                        scoresByCriterionId = scMap,
                                    )
                                )
                            }
                        }
                    }
                    add(
                        WatchCustomCompStub(
                            id = co.optString("id", "cc-$i"),
                            title = co.optString("title", "Custom Scorecard"),
                            track = co.optString("track", "SCOUTS_BSA"),
                            criteria = crits,
                            entries = ents,
                        )
                    )
                }
            }
        }

        val shelterList = buildList {
            val arr = root.optJSONArray("shelterRollCalls")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uLab = o.optString("unitLabel", "").trim()
                    if (uLab.isBlank()) continue
                    add(
                        WatchShelterEntryStub(
                            id = o.optString("id", "shrc-$i"),
                            activityId = o.optString("activityId", ""),
                            unitLabel = uLab,
                            shelterZone = o.optString("shelterZone", "Main Shelter"),
                            accountedFor = o.optBoolean("accountedFor", false),
                        )
                    )
                }
            }
        }

        val pitQueueList = buildList {
            val arr = root.optJSONArray("derbyPitQueue")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val carNum = o.optString("carNumber", "").trim()
                    if (carNum.isBlank()) continue
                    add(
                        WatchDerbyPitStub(
                            id = o.optString("id", "pit-$i"),
                            carNumber = carNum,
                            unitLabel = o.optString("unitLabel", ""),
                            measuredWeightOz = o.optDouble("measuredWeightOz", 5.05),
                            status = o.optString("status", "IN_PIT_REPAIR"),
                        )
                    )
                }
            }
        }

        val trailRunList = buildList {
            val arr = root.optJSONArray("orienteeringRuns")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uLab = o.optString("unitLabel", "").trim()
                    val pLab = o.optString("patrolOrTeamName", "").trim()
                    if (uLab.isBlank() && pLab.isBlank()) continue
                    add(
                        WatchOrienteeringRunStub(
                            id = o.optString("id", "ort-$i"),
                            waveNumber = o.optInt("waveNumber", i + 1),
                            unitLabel = uLab,
                            patrolOrTeamName = pLab,
                            status = o.optString("status", "STAGED"),
                            netTimeLabel = o.optString("netTimeLabel", "00:00"),
                        )
                    )
                }
            }
        }

        val rtUnitsList = buildList {
            val arr = root.optJSONArray("roundtableUnits")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uLab = o.optString("unitLabel", "").trim()
                    if (uLab.isBlank()) continue
                    add(
                        WatchOutreachUnitStub(
                            unitLabel = uLab,
                            needsPersonalInvite = o.optBoolean("needsPersonalInvite", true),
                            lastTouchDate = o.optString("lastTouchDate", ""),
                        )
                    )
                }
            }
        }

        val loadManifestList = buildList {
            val arr = root.optJSONArray("loadManifest")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    val name = o.optString("itemName", "").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        WatchLoadItemStub(
                            id = id,
                            itemName = name,
                            vehicleZone = o.optString("vehicleZone", "TRACK_TRAILER"),
                            loadStage = o.optString("loadStage", "STAGED"),
                        )
                    )
                }
            }
        }

        val wxObj = root.optJSONObject("venueWeather")
        val venueWeatherStub = if (wxObj != null) {
            WatchVenueWeatherStub(
                hasData = wxObj.optBoolean("hasData", false),
                venueLabel = wxObj.optString("venueLabel", "Frontier Venue"),
                lat = wxObj.optDouble("lat", 40.3621),
                lon = wxObj.optDouble("lon", -75.7457),
                tempF = wxObj.optInt("tempF", 0),
                windChillF = wxObj.optInt("windChillF", 0),
                heatIndexF = wxObj.optInt("heatIndexF", 0),
                feelsLikeF = wxObj.optInt("feelsLikeF", 0),
                feelsLikeKind = wxObj.optString("feelsLikeKind", "ACTUAL"),
                windSpeedMph = wxObj.optInt("windSpeedMph", 0),
                windLabel = wxObj.optString("windLabel", ""),
                shortForecast = wxObj.optString("shortForecast", ""),
                activeAlert = wxObj.optString("activeAlert", ""),
                severity = wxObj.optString("severity", "ALL_CLEAR"),
                recommendHold = wxObj.optBoolean("recommendHold", false),
                sunsetLabel = wxObj.optString("sunsetLabel", ""),
            )
        } else def.venueWeather

        val gateUnitsList = buildList {
            val arr = root.optJSONArray("gateUnits")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uLab = o.optString("unitLabel", "").trim()
                    if (uLab.isBlank()) continue
                    add(
                        WatchGateUnitStub(
                            unitId = o.optString("unitId", "unit-$i"),
                            activityId = o.optString("activityId", ""),
                            unitLabel = uLab,
                            unitType = o.optString("unitType", if (uLab.startsWith("Troop", ignoreCase = true)) "TROOP" else "PACK"),
                            participationStage = o.optString("participationStage", "NONE"),
                            youthCount = o.optInt("youthCount", 0),
                            adultCount = o.optInt("adultCount", 0),
                            shelterAccountedFor = o.optBoolean("shelterAccountedFor", false),
                        )
                    )
                }
            }
        }

        val lostFoundList = buildList {
            val arr = root.optJSONArray("lostAndFoundItems")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val desc = o.optString("description", "").trim()
                    if (desc.isBlank()) continue
                    add(
                        WatchLostAndFoundStub(
                            id = o.optString("id", "lf-$i"),
                            itemCode = o.optString("itemCode", "LF-%02d".format(Locale.US, i + 1)),
                            activityId = o.optString("activityId", ""),
                            description = desc,
                            foundAtZone = o.optString("foundAtZone", "Field / Station Area"),
                            pickupLocation = o.optString("pickupLocation", "HQ Check-In Canopy"),
                            isClaimed = o.optBoolean("isClaimed", false),
                        )
                    )
                }
            }
        }

        return WatchSnapshot(
            updatedAtEpochMs = root.optLong("updatedAtEpochMs", def.updatedAtEpochMs),
            selectedCycleYear = root.optInt("selectedCycleYear", def.selectedCycleYear),
            districtName = root.optString("districtName", def.districtName),
            weatherHoldEpochMs = root.optLong("weatherHoldEpochMs", 0L),
            nextRoundtableDate = root.optString("nextRoundtableDate", def.nextRoundtableDate),
            daysUntilRoundtable = root.optLong("daysUntilRoundtable", def.daysUntilRoundtable),
            eventBoardCode = root.optString("eventBoardCode", ""),
            firstAid = if (faObj != null) {
                WatchFirstAidStub(
                    stationName = faObj.optString("stationName", def.firstAid.stationName),
                    scenarioTitle = faObj.optString("scenarioTitle", def.firstAid.scenarioTitle),
                    problemDurationSec = faObj.optInt("problemDurationSec", 720),
                    rankedPatrolCount = faObj.optInt("rankedPatrolCount", 0),
                    topPatrolSummary = faObj.optString("topPatrolSummary", def.firstAid.topPatrolSummary),
                    liveRoomCode = faObj.optString("liveRoomCode", ""),
                )
            } else def.firstAid,
            derby = if (dbObj != null) {
                WatchDerbyStub(
                    carsPassed = dbObj.optInt("carsPassed", 0),
                    heatsCompleted = dbObj.optInt("heatsCompleted", 0),
                    totalHeats = dbObj.optInt("totalHeats", 0),
                    onTrackHeatNumber = dbObj.optInt("onTrackHeatNumber", 0),
                    onTrackLanes = dbObj.optString("onTrackLanes", def.derby.onTrackLanes),
                    onDeckHeatNumber = dbObj.optInt("onDeckHeatNumber", 0),
                    onDeckCars = dbObj.optString("onDeckCars", ""),
                    leaderSummary = dbObj.optString("leaderSummary", def.derby.leaderSummary),
                )
            } else def.derby,
            rotation = if (rotObj != null) {
                WatchRotationStub(
                    activePeriodNumber = rotObj.optInt("activePeriodNumber", 1),
                    totalPeriods = rotObj.optInt("totalPeriods", 6).coerceAtLeast(1),
                    blockMinutes = rotObj.optInt("blockMinutes", 25).coerceIn(10, 90),
                    startClock = rotObj.optString("startClock", "9:45 AM"),
                    endClock = rotObj.optString("endClock", ""),
                    assignments = rotAssigns,
                )
            } else def.rotation,
            activities = acts,
            speedDial = dials,
            klondikeSummary = root.optString("klondikeSummary", def.klondikeSummary),
            klondikePatrolNames = klPatrols,
            latestDispatchSummary = root.optString("latestDispatchSummary", def.latestDispatchSummary),
            latestGateArrival = root.optString("latestGateArrival", ""),
            chairBriefing = root.optString("chairBriefing", def.chairBriefing),
            activeGearLoans = root.optInt("activeGearLoans", 0),
            customCompSummary = root.optString("customCompSummary", ""),
            customCompetitions = customComps,
            proactiveAlertCount = root.optInt("proactiveAlertCount", 0),
            overdueGearCount = root.optInt("overdueGearCount", 0),
            expiringToteCount = root.optInt("expiringToteCount", 0),
            shelterRollCalls = shelterList,
            derbyPitQueue = pitQueueList,
            orienteeringRuns = trailRunList,
            pendingCoLeadCount = root.optInt("pendingCoLeadCount", 0),
            roundtableUnits = rtUnitsList,
            loadManifest = loadManifestList,
            venueWeather = venueWeatherStub,
            gateUnits = gateUnitsList,
            lostAndFoundItems = lostFoundList,
            parkingStatus = root.optString("parkingStatus", "MAIN_LOT_OPEN"),
            lntPendingCount = root.optInt("lntPendingCount", 0),
            volunteerBoardCode = root.optString("volunteerBoardCode", ""),
            vanityBaseUrl = root.optString("vanityBaseUrl", ""),
            springBracket = root.optJSONObject("springBracket")?.let { sb ->
                WatchSpringBracketStub(
                    eventModeLabel = sb.optString("eventModeLabel", "Raingutter Regatta"),
                    hasActiveMatch = sb.optBoolean("hasActiveMatch", false),
                    matchNumber = sb.optInt("matchNumber", 0),
                    roundNumber = sb.optInt("roundNumber", 0),
                    bracketSide = sb.optString("bracketSide", ""),
                    lane1Craft = sb.optString("lane1Craft", ""),
                    lane1Unit = sb.optString("lane1Unit", ""),
                    lane2Craft = sb.optString("lane2Craft", ""),
                    lane2Unit = sb.optString("lane2Unit", ""),
                    leaderSummary = sb.optString("leaderSummary", "Add Regatta / Rocket craft on Pixel"),
                )
            } ?: WatchSpringBracketStub(),
            campfireCue = root.optJSONObject("campfireCue")?.let { cf ->
                WatchCampfireCueStub(
                    totalItems = cf.optInt("totalItems", 0),
                    doneCount = cf.optInt("doneCount", 0),
                    currentId = cf.optString("currentId", ""),
                    currentTitle = cf.optString("currentTitle", ""),
                    currentUnit = cf.optString("currentUnit", ""),
                    currentKind = cf.optString("currentKind", ""),
                    nextTitle = cf.optString("nextTitle", ""),
                    screened = cf.optBoolean("screened", true),
                )
            } ?: WatchCampfireCueStub(),
            dayCampDirector = root.optJSONObject("dayCampDirector")?.let { dcd ->
                WatchDayCampDirectorStub(
                    activeDayCode = dcd.optString("activeDayCode", "MON"),
                    activeDayLabel = dcd.optString("activeDayLabel", "Mon"),
                    dailyTheme = dcd.optString("dailyTheme", ""),
                    heatIndexF = dcd.optInt("heatIndexF", 82),
                    hydrationTierBadge = dcd.optString("hydrationTierBadge", "🟡 80°F+ Caution Hydration"),
                    intervalMinutes = dcd.optInt("intervalMinutes", 30),
                    bellsLoggedToday = dcd.optInt("bellsLoggedToday", 0),
                    lastBellRangAtLabel = dcd.optString("lastBellRangAtLabel", ""),
                    paritySummaryBadge = dcd.optString("paritySummaryBadge", "No Mon Dens Logged"),
                    allDensAccountedFor = dcd.optBoolean("allDensAccountedFor", false),
                    ncapReadyPct = dcd.optInt("ncapReadyPct", 0),
                )
            } ?: WatchDayCampDirectorStub(),
            v19Command = root.optJSONObject("v19Command")?.let { vc ->
                WatchV19CommandStub(
                    wayfinderTargetName = vc.optString("wayfinderTargetName", ""),
                    wayfinderSummary = vc.optString("wayfinderSummary", ""),
                    wayfinderMagneticDeg = vc.optInt("wayfinderMagneticDeg", 0),
                    wayfinderCardinal = vc.optString("wayfinderCardinal", ""),
                    wayfinderYards = vc.optInt("wayfinderYards", 0),
                    waypointCount = vc.optInt("waypointCount", 0),
                    hqRoomCode = vc.optString("hqRoomCode", ""),
                    hqRoomLive = vc.optBoolean("hqRoomLive", false),
                    hqPeerCount = vc.optInt("hqPeerCount", 1).coerceAtLeast(1),
                    hqLatestPulse = vc.optString("hqLatestPulse", ""),
                    dressRehearsalScorePct = vc.optInt("dressRehearsalScorePct", 0),
                    dressRehearsalVerdict = vc.optString("dressRehearsalVerdict", "ACTION_NEEDED"),
                    checkedInUnitCount = vc.optInt("checkedInUnitCount", 0),
                    checkedInYouthTotal = vc.optInt("checkedInYouthTotal", 0),
                    livePillActive = vc.optBoolean("livePillActive", false),
                    laneBiasBadge = vc.optString("laneBiasBadge", "Track Balanced (awaiting heats)"),
                    laneBiasNeedsAttention = vc.optBoolean("laneBiasNeedsAttention", false),
                    ballotSummary = vc.optString("ballotSummary", "🗳️ Ballot Ready (0 votes)"),
                    tactileSignatureCode = vc.optString("tactileSignatureCode", "TWO_MIN_WARNING"),
                    tactileFiredEpochMs = vc.optLong("tactileFiredEpochMs", 0L),
                    largePrint14pt = vc.optBoolean("largePrint14pt", false),
                )
            } ?: WatchV19CommandStub(),
            v20Autonomous = root.optJSONObject("v20Autonomous")?.let { v20 ->
                WatchV20AutonomousStub(
                    autonomousLocked = v20.optBoolean("autonomousLocked", false),
                    warRoomEnabled = v20.optBoolean("warRoomEnabled", false),
                    federationSummary = v20.optString("federationSummary", "Council Cup Tied (0–0)"),
                    portalSlug = v20.optString("portalSlug", ""),
                    eapSummary = v20.optString("eapSummary", "Shelter: Main Dining Hall / Gym • Ch 3 Med"),
                    cachedRosBlockCount = v20.optInt("cachedRosBlockCount", 0),
                    cachedUnitCount = v20.optInt("cachedUnitCount", 0),
                    checkpointCount = v20.optInt("checkpointCount", 0),
                )
            } ?: WatchV20AutonomousStub(),
            v21Rata = root.optJSONObject("v21Rata")?.let { vr ->
                WatchV21RataStub(
                    disciplineLabel = vr.optString("disciplineLabel", "Archery"),
                    lineStatus = vr.optString("lineStatus", "COLD_SAFE"),
                    ratioBadge = vr.optString("ratioBadge", "Ratio Verified"),
                    activeRelayNumber = vr.optInt("activeRelayNumber", 1),
                    relayDurationMinutes = vr.optInt("relayDurationMinutes", 15),
                    relayEndEpochMs = vr.optLong("relayEndEpochMs", 0L),
                    onLineUnitSummary = vr.optString("onLineUnitSummary", "Cold Line • Ready"),
                )
            } ?: WatchV21RataStub(),
        )
    }

    fun encodeSnapshot(s: WatchSnapshot): String = JSONObject().apply {
        put("updatedAtEpochMs", s.updatedAtEpochMs)
        put("selectedCycleYear", s.selectedCycleYear)
        put("districtName", s.districtName)
        put("weatherHoldEpochMs", s.weatherHoldEpochMs)
        put("nextRoundtableDate", s.nextRoundtableDate)
        put("daysUntilRoundtable", s.daysUntilRoundtable)
        put("eventBoardCode", s.eventBoardCode)
        put("volunteerBoardCode", s.volunteerBoardCode)
        put("vanityBaseUrl", s.vanityBaseUrl)
        put("v21Rata", JSONObject().apply {
            put("disciplineLabel", s.v21Rata.disciplineLabel)
            put("lineStatus", s.v21Rata.lineStatus)
            put("ratioBadge", s.v21Rata.ratioBadge)
            put("activeRelayNumber", s.v21Rata.activeRelayNumber)
            put("relayDurationMinutes", s.v21Rata.relayDurationMinutes)
            put("relayEndEpochMs", s.v21Rata.relayEndEpochMs)
            put("onLineUnitSummary", s.v21Rata.onLineUnitSummary)
        })
        put("v20Autonomous", JSONObject().apply {
            put("autonomousLocked", s.v20Autonomous.autonomousLocked)
            put("warRoomEnabled", s.v20Autonomous.warRoomEnabled)
            put("federationSummary", s.v20Autonomous.federationSummary)
            put("portalSlug", s.v20Autonomous.portalSlug)
            put("eapSummary", s.v20Autonomous.eapSummary)
            put("cachedRosBlockCount", s.v20Autonomous.cachedRosBlockCount)
            put("cachedUnitCount", s.v20Autonomous.cachedUnitCount)
            put("checkpointCount", s.v20Autonomous.checkpointCount)
        })
        put("v19Command", JSONObject().apply {
            put("wayfinderTargetName", s.v19Command.wayfinderTargetName)
            put("wayfinderSummary", s.v19Command.wayfinderSummary)
            put("wayfinderMagneticDeg", s.v19Command.wayfinderMagneticDeg)
            put("wayfinderCardinal", s.v19Command.wayfinderCardinal)
            put("wayfinderYards", s.v19Command.wayfinderYards)
            put("waypointCount", s.v19Command.waypointCount)
            put("hqRoomCode", s.v19Command.hqRoomCode)
            put("hqRoomLive", s.v19Command.hqRoomLive)
            put("hqPeerCount", s.v19Command.hqPeerCount)
            put("hqLatestPulse", s.v19Command.hqLatestPulse)
            put("dressRehearsalScorePct", s.v19Command.dressRehearsalScorePct)
            put("dressRehearsalVerdict", s.v19Command.dressRehearsalVerdict)
            put("checkedInUnitCount", s.v19Command.checkedInUnitCount)
            put("checkedInYouthTotal", s.v19Command.checkedInYouthTotal)
            put("livePillActive", s.v19Command.livePillActive)
            put("laneBiasBadge", s.v19Command.laneBiasBadge)
            put("laneBiasNeedsAttention", s.v19Command.laneBiasNeedsAttention)
            put("ballotSummary", s.v19Command.ballotSummary)
            put("tactileSignatureCode", s.v19Command.tactileSignatureCode)
            put("tactileFiredEpochMs", s.v19Command.tactileFiredEpochMs)
            put("largePrint14pt", s.v19Command.largePrint14pt)
        })
        put("springBracket", JSONObject().apply {
            put("eventModeLabel", s.springBracket.eventModeLabel)
            put("hasActiveMatch", s.springBracket.hasActiveMatch)
            put("matchNumber", s.springBracket.matchNumber)
            put("roundNumber", s.springBracket.roundNumber)
            put("bracketSide", s.springBracket.bracketSide)
            put("lane1Craft", s.springBracket.lane1Craft)
            put("lane1Unit", s.springBracket.lane1Unit)
            put("lane2Craft", s.springBracket.lane2Craft)
            put("lane2Unit", s.springBracket.lane2Unit)
            put("leaderSummary", s.springBracket.leaderSummary)
        })
        put("campfireCue", JSONObject().apply {
            put("totalItems", s.campfireCue.totalItems)
            put("doneCount", s.campfireCue.doneCount)
            put("currentId", s.campfireCue.currentId)
            put("currentTitle", s.campfireCue.currentTitle)
            put("currentUnit", s.campfireCue.currentUnit)
            put("currentKind", s.campfireCue.currentKind)
            put("nextTitle", s.campfireCue.nextTitle)
            put("screened", s.campfireCue.screened)
        })
        put("dayCampDirector", JSONObject().apply {
            put("activeDayCode", s.dayCampDirector.activeDayCode)
            put("activeDayLabel", s.dayCampDirector.activeDayLabel)
            put("dailyTheme", s.dayCampDirector.dailyTheme)
            put("heatIndexF", s.dayCampDirector.heatIndexF)
            put("hydrationTierBadge", s.dayCampDirector.hydrationTierBadge)
            put("intervalMinutes", s.dayCampDirector.intervalMinutes)
            put("bellsLoggedToday", s.dayCampDirector.bellsLoggedToday)
            put("lastBellRangAtLabel", s.dayCampDirector.lastBellRangAtLabel)
            put("paritySummaryBadge", s.dayCampDirector.paritySummaryBadge)
            put("allDensAccountedFor", s.dayCampDirector.allDensAccountedFor)
            put("ncapReadyPct", s.dayCampDirector.ncapReadyPct)
        })
        put("firstAid", JSONObject().apply {
            put("stationName", s.firstAid.stationName)
            put("scenarioTitle", s.firstAid.scenarioTitle)
            put("problemDurationSec", s.firstAid.problemDurationSec)
            put("rankedPatrolCount", s.firstAid.rankedPatrolCount)
            put("topPatrolSummary", s.firstAid.topPatrolSummary)
            put("liveRoomCode", s.firstAid.liveRoomCode)
        })
        put("derby", JSONObject().apply {
            put("carsPassed", s.derby.carsPassed)
            put("heatsCompleted", s.derby.heatsCompleted)
            put("totalHeats", s.derby.totalHeats)
            put("onTrackHeatNumber", s.derby.onTrackHeatNumber)
            put("onTrackLanes", s.derby.onTrackLanes)
            put("onDeckHeatNumber", s.derby.onDeckHeatNumber)
            put("onDeckCars", s.derby.onDeckCars)
            put("leaderSummary", s.derby.leaderSummary)
        })
        put("rotation", JSONObject().apply {
            put("activePeriodNumber", s.rotation.activePeriodNumber)
            put("totalPeriods", s.rotation.totalPeriods)
            put("blockMinutes", s.rotation.blockMinutes)
            put("startClock", s.rotation.startClock)
            put("endClock", s.rotation.endClock)
            put("assignments", JSONArray().apply {
                s.rotation.assignments.forEach { a ->
                    put(JSONObject().put("group", a.group).put("station", a.station))
                }
            })
        })
        put("activities", JSONArray().apply {
            s.activities.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("track", a.track)
                    put("targetDate", a.targetDate)
                    put("venue", a.venue)
                    put("dateLockStatus", a.dateLockStatus)
                    put("checkedInYouth", a.checkedInYouth)
                    put("checkedInAdults", a.checkedInAdults)
                    put("walkInYouthCount", a.walkInYouthCount)
                    put("walkInAdultCount", a.walkInAdultCount)
                    put("envelopeDepositDollars", a.envelopeDepositDollars)
                    put("runOfShow", JSONArray().apply {
                        a.runOfShow.forEach { r ->
                            put(JSONObject().apply {
                                put("id", r.id)
                                put("timeLabel", r.timeLabel)
                                put("title", r.title)
                                put("ownerRole", r.ownerRole)
                                put("done", r.done)
                            })
                        }
                    })
                })
            }
        })
        put("speedDial", JSONArray().apply {
            s.speedDial.forEach { d ->
                put(JSONObject().apply {
                    put("name", d.name)
                    put("role", d.role)
                    put("displayPhone", d.displayPhone)
                    put("dial", d.dial)
                })
            }
        })
        put("klondikeSummary", s.klondikeSummary)
        put("klondikePatrolNames", JSONArray().apply { s.klondikePatrolNames.forEach { put(it) } })
        put("latestDispatchSummary", s.latestDispatchSummary)
        put("latestGateArrival", s.latestGateArrival)
        put("chairBriefing", s.chairBriefing)
        put("activeGearLoans", s.activeGearLoans)
        put("customCompSummary", s.customCompSummary)
        put("customCompetitions", JSONArray().apply {
            s.customCompetitions.forEach { cc ->
                put(JSONObject().apply {
                    put("id", cc.id)
                    put("title", cc.title)
                    put("track", cc.track)
                    put("criteria", JSONArray().apply {
                        cc.criteria.forEach { cr ->
                            put(JSONObject().apply {
                                put("id", cr.id)
                                put("label", cr.label)
                                put("maxPoints", cr.maxPoints)
                            })
                        }
                    })
                    put("entries", JSONArray().apply {
                        cc.entries.forEach { ent ->
                            put(JSONObject().apply {
                                put("id", ent.id)
                                put("unitLabel", ent.unitLabel)
                                put("teamOrDenName", ent.teamOrDenName)
                                put("scores", JSONObject().apply {
                                    ent.scoresByCriterionId.forEach { (k, v) -> put(k, v) }
                                })
                            })
                        }
                    })
                })
            }
        })
        put("proactiveAlertCount", s.proactiveAlertCount)
        put("overdueGearCount", s.overdueGearCount)
        put("expiringToteCount", s.expiringToteCount)
        put("shelterRollCalls", JSONArray().apply {
            s.shelterRollCalls.forEach { rc ->
                put(JSONObject().apply {
                    put("id", rc.id)
                    put("activityId", rc.activityId)
                    put("unitLabel", rc.unitLabel)
                    put("shelterZone", rc.shelterZone)
                    put("accountedFor", rc.accountedFor)
                })
            }
        })
        put("derbyPitQueue", JSONArray().apply {
            s.derbyPitQueue.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("carNumber", p.carNumber)
                    put("unitLabel", p.unitLabel)
                    put("measuredWeightOz", p.measuredWeightOz)
                    put("status", p.status)
                })
            }
        })
        put("orienteeringRuns", JSONArray().apply {
            s.orienteeringRuns.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("waveNumber", r.waveNumber)
                    put("unitLabel", r.unitLabel)
                    put("patrolOrTeamName", r.patrolOrTeamName)
                    put("status", r.status)
                    put("netTimeLabel", r.netTimeLabel)
                })
            }
        })
        put("pendingCoLeadCount", s.pendingCoLeadCount)
        put("roundtableUnits", JSONArray().apply {
            s.roundtableUnits.forEach { u ->
                put(JSONObject().apply {
                    put("unitLabel", u.unitLabel)
                    put("needsPersonalInvite", u.needsPersonalInvite)
                    put("lastTouchDate", u.lastTouchDate)
                })
            }
        })
        put("loadManifest", JSONArray().apply {
            s.loadManifest.forEach { lm ->
                put(JSONObject().apply {
                    put("id", lm.id)
                    put("itemName", lm.itemName)
                    put("vehicleZone", lm.vehicleZone)
                    put("loadStage", lm.loadStage)
                })
            }
        })
        put("venueWeather", JSONObject().apply {
            put("hasData", s.venueWeather.hasData)
            put("venueLabel", s.venueWeather.venueLabel)
            put("lat", s.venueWeather.lat)
            put("lon", s.venueWeather.lon)
            put("tempF", s.venueWeather.tempF)
            put("windChillF", s.venueWeather.windChillF)
            put("heatIndexF", s.venueWeather.heatIndexF)
            put("feelsLikeF", s.venueWeather.feelsLikeF)
            put("feelsLikeKind", s.venueWeather.feelsLikeKind)
            put("windSpeedMph", s.venueWeather.windSpeedMph)
            put("windLabel", s.venueWeather.windLabel)
            put("shortForecast", s.venueWeather.shortForecast)
            put("activeAlert", s.venueWeather.activeAlert)
            put("severity", s.venueWeather.severity)
            put("recommendHold", s.venueWeather.recommendHold)
            put("sunsetLabel", s.venueWeather.sunsetLabel)
        })
        put("gateUnits", JSONArray().apply {
            s.gateUnits.forEach { gu ->
                put(JSONObject().apply {
                    put("unitId", gu.unitId)
                    put("activityId", gu.activityId)
                    put("unitLabel", gu.unitLabel)
                    put("unitType", gu.unitType)
                    put("participationStage", gu.participationStage)
                    put("youthCount", gu.youthCount)
                    put("adultCount", gu.adultCount)
                    put("shelterAccountedFor", gu.shelterAccountedFor)
                })
            }
        })
        put("lostAndFoundItems", JSONArray().apply {
            s.lostAndFoundItems.forEach { lf ->
                put(JSONObject().apply {
                    put("id", lf.id)
                    put("itemCode", lf.itemCode)
                    put("activityId", lf.activityId)
                    put("description", lf.description)
                    put("foundAtZone", lf.foundAtZone)
                    put("pickupLocation", lf.pickupLocation)
                    put("isClaimed", lf.isClaimed)
                })
            }
        })
        put("parkingStatus", s.parkingStatus)
        put("lntPendingCount", s.lntPendingCount)
    }.toString()

    fun formatParkingShortBadge(code: String): String = when (code) {
        "OVERFLOW_FIELD_ACTIVE" -> "🟡 Overflow"
        "DROP_OFF_15M_ONLY" -> "🟠 15m Drop"
        else -> "🟢 Main Open"
    }

    fun nextParkingStatus(code: String): String = when (code) {
        "MAIN_LOT_OPEN" -> "OVERFLOW_FIELD_ACTIVE"
        "OVERFLOW_FIELD_ACTIVE" -> "DROP_OFF_15M_ONLY"
        else -> "MAIN_LOT_OPEN"
    }

    fun loadMultiClockPrefs(context: Context): WatchMultiClockPrefs {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WatchMultiClockPrefs(
            faEndEpochMs = sp.getLong("mc_fa_end_ms", 0L),
            faPausedRemainingSec = sp.getInt("mc_fa_paused_sec", 0),
            rotEndEpochMs = sp.getLong("mc_rot_end_ms", 0L),
            rotPausedRemainingSec = sp.getInt("mc_rot_paused_sec", 0),
            klStartEpochMs = sp.getLong("mc_kl_start_ms", 0L),
            klAccumulatedSec = sp.getInt("mc_kl_accum_sec", 0),
            fiveMinRosHapticEnabled = sp.getBoolean("mc_5min_ros_haptic", true),
            camporeeAodEnabled = sp.getBoolean("mc_camporee_aod", false),
            redNightVisionEnabled = sp.getBoolean("mc_red_night_vision", false),
            winterGloveEnabled = sp.getBoolean("mc_winter_glove", false),
        )
    }

    fun saveMultiClockPrefs(context: Context, prefs: WatchMultiClockPrefs) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong("mc_fa_end_ms", prefs.faEndEpochMs)
            .putInt("mc_fa_paused_sec", prefs.faPausedRemainingSec)
            .putLong("mc_rot_end_ms", prefs.rotEndEpochMs)
            .putInt("mc_rot_paused_sec", prefs.rotPausedRemainingSec)
            .putLong("mc_kl_start_ms", prefs.klStartEpochMs)
            .putInt("mc_kl_accum_sec", prefs.klAccumulatedSec)
            .putBoolean("mc_5min_ros_haptic", prefs.fiveMinRosHapticEnabled)
            .putBoolean("mc_camporee_aod", prefs.camporeeAodEnabled)
            .putBoolean("mc_red_night_vision", prefs.redNightVisionEnabled)
            .putBoolean("mc_winter_glove", prefs.winterGloveEnabled)
            .apply()
    }

    fun parseClockMinutesOfDay(timeLabel: String): Int? {
        val m = Regex("""^\s*(\d{1,2})(?::(\d{2}))?\s*([AaPp][Mm])?\s*$""")
            .matchEntire(timeLabel.trim()) ?: return null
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

    fun evaluateNextRunOfShowBlock(
        runOfShow: List<WatchRunOfShowStub>,
        nowTime: LocalTime = LocalTime.now(),
    ): WatchRosNextCountdown? {
        val nowMins = nowTime.hour * 60 + nowTime.minute
        val nextPair = runOfShow
            .filter { !it.done }
            .mapNotNull { blk ->
                val mins = parseClockMinutesOfDay(blk.timeLabel) ?: return@mapNotNull null
                blk to (mins - nowMins)
            }
            .filter { it.second >= -15 }
            .minByOrNull { it.second } ?: return null
        return WatchRosNextCountdown(
            block = nextPair.first,
            minutesUntil = nextPair.second,
            isWithinFiveMinWindow = nextPair.second in 0..5,
        )
    }

    fun parseWristLostAndFoundSpeech(rawTranscript: String): Pair<String, String>? {
        var cleaned = rawTranscript
            .replace(
                Regex("""(?:(?:\b(?:or|and)\s+)?\b(?:please\s+)?(?:call|text|phone|email|contact|reach)(?:\s+me)?(?:\s+at)?\s+)?\S+@\S+\.\S+""", RegexOption.IGNORE_CASE),
                ""
            )
            .replace(
                Regex("""(?:(?:\b(?:or|and)\s+)?\b(?:please\s+)?(?:call|text|phone|email|contact|reach)(?:\s+me)?(?:\s+at)?\s+)?\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b""", RegexOption.IGNORE_CASE),
                ""
            )
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', ',', ';', '!', '?')
            .replace(
                Regex("""^(?:lost\s+and\s+found|lost|found|missing|dropped|left\s+behind|post|log)\s+""", RegexOption.IGNORE_CASE),
                ""
            )
            .trim()
        if (cleaned.isBlank()) return null

        var zone = "Field / Station Area"
        val zm = Regex(
            """\s+(?:found\s+at|found\s+near|found\s+by|found\s+in|at|near|by|outside|inside)\s+([A-Za-z0-9#&\-\s]{2,32})$""",
            RegexOption.IGNORE_CASE
        ).find(cleaned)
        if (zm != null) {
            val zCandidate = zm.groupValues[1].trim()
            val dCandidate = cleaned.substring(0, zm.range.first)
                .replace(Regex("""\s+found$""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (zCandidate.isNotBlank() && dCandidate.length >= 2) {
                zone = zCandidate.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                }
                cleaned = dCandidate
            }
        }
        val desc = cleaned.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }.take(90)
        return if (desc.isBlank()) null else (desc to zone)
    }

    fun nextWristLfCode(existing: List<WatchLostAndFoundStub>): String {
        val maxNum = existing.mapNotNull {
            Regex("""LF-(\d+)""", RegexOption.IGNORE_CASE)
                .find(it.itemCode)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
        }.maxOrNull() ?: existing.size
        return "LF-%02d".format(Locale.US, maxNum + 1)
    }

    /**
     * Formats Watch-Face Complication text (shortTitle, shortVal, longVal) for live Venue NWS Weather.
     */
    fun formatVenueWeatherComplicationSummary(
        wx: WatchVenueWeatherStub,
        fallbackBadge: String = "",
        fallbackTitle: String = "",
    ): Triple<String, String, String> {
        if (!wx.hasData) {
            return Triple(
                "Frontier",
                fallbackBadge.take(7).ifBlank { "HQ" },
                if (fallbackTitle.isNotBlank()) "$fallbackBadge • $fallbackTitle" else "Frontier Activities Hub",
            )
        }
        val hasAlert = wx.activeAlert.isNotBlank() || wx.recommendHold
        val icon = when {
            wx.recommendHold -> "⚡"
            hasAlert -> "⚠️"
            wx.feelsLikeKind == "WIND_CHILL" && wx.windChillF <= 32 -> "🥶"
            wx.feelsLikeKind == "HEAT_INDEX" && wx.heatIndexF >= 90 -> "🌡️"
            else -> "☁️"
        }
        val shortTitle = when {
            wx.recommendHold -> "⚡ STORM"
            hasAlert -> "⚠️ NWS"
            wx.feelsLikeKind == "WIND_CHILL" && wx.windChillF < wx.tempF -> "WC ${wx.windChillF}°"
            wx.feelsLikeKind == "HEAT_INDEX" && wx.heatIndexF > wx.tempF -> "HI ${wx.heatIndexF}°"
            else -> wx.venueLabel.take(8).ifBlank { "NWS" }
        }
        val shortVal = "$icon${wx.tempF}°F".take(7)
        val feelsClause = when {
            wx.feelsLikeKind == "WIND_CHILL" && wx.windChillF < wx.tempF -> " (WC ${wx.windChillF}°F)"
            wx.feelsLikeKind == "HEAT_INDEX" && wx.heatIndexF > wx.tempF -> " (HI ${wx.heatIndexF}°F)"
            else -> ""
        }
        val longVal = if (hasAlert) {
            "$icon ${wx.activeAlert.ifBlank { "Severe Storm" }} • ${wx.tempF}°F$feelsClause"
        } else {
            "${wx.venueLabel.take(12)}: ${wx.tempF}°F$feelsClause • ${wx.shortForecast.ifBlank { "Clear" }}"
        }
        return Triple(shortTitle, shortVal, longVal)
    }

    /**
     * Direct standalone Wi-Fi/LTE National Weather Service (`api.weather.gov`) fetcher on Pixel Watch 4
     * when the paired phone is out of Bluetooth range in camp.
     */
    suspend fun fetchStandaloneNwsWeatherOnWatch(
        context: Context,
        current: WatchSnapshot,
    ): WatchSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            val lat = current.venueWeather.lat.takeIf { it in -90.0..90.0 && it != 0.0 } ?: 40.3621
            val lon = current.venueWeather.lon.takeIf { it in -180.0..180.0 && it != 0.0 } ?: -75.7457
            val coord = "%.4f,%.4f".format(Locale.US, lat, lon)
            fun getJson(urlStr: String): JSONObject {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("User-Agent", "FrontierActivitiesHub-WearOS/15.0 (HawkMountainCouncil)")
                    setRequestProperty("Accept", "application/geo+json")
                }
                return try {
                    conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                } finally {
                    conn.disconnect()
                }
            }

            val pt = getJson("https://api.weather.gov/points/$coord")
            val props = pt.getJSONObject("properties")
            val fcUrl = props.optString("forecastHourly").ifBlank { props.getString("forecast") }
            val first = getJson(fcUrl).getJSONObject("properties").getJSONArray("periods").getJSONObject(0)
            val tempF = first.optInt("temperature", 60)
            val windStr = first.optString("windSpeed", "5 mph")
            val windDir = first.optString("windDirection", "")
            val windMph = Regex("\\d+").findAll(windStr).mapNotNull { it.value.toIntOrNull() }.maxOrNull() ?: 5
            val shortFc = first.optString("shortForecast", "Clear")
            val wc = if (tempF <= 50 && windMph > 3) {
                val p = windMph.toDouble().pow(0.16)
                (35.74 + 0.6215 * tempF - 35.75 * p + 0.4275 * tempF * p).roundToInt()
            } else tempF

            val activeAlert = runCatching {
                val al = getJson("https://api.weather.gov/alerts/active?point=$coord")
                val feats = al.optJSONArray("features")
                if (feats != null && feats.length() > 0) {
                    feats.getJSONObject(0).getJSONObject("properties").optString("event", "")
                } else ""
            }.getOrDefault("")

            val combined = "$activeAlert $shortFc".lowercase(Locale.US)
            val recHold = listOf("thunder", "lightning", "tornado", "squall").any { combined.contains(it) }
            val updatedWx = current.venueWeather.copy(
                hasData = true,
                lat = lat,
                lon = lon,
                tempF = tempF,
                windChillF = wc,
                heatIndexF = tempF,
                feelsLikeF = wc,
                feelsLikeKind = if (wc < tempF) "WIND_CHILL" else "ACTUAL",
                windSpeedMph = windMph,
                windLabel = "$windStr $windDir".trim(),
                shortForecast = shortFc,
                activeAlert = activeAlert,
                severity = when {
                    recHold -> "HOLD_RECOMMENDED"
                    activeAlert.isNotBlank() || wc <= 15 -> "CAUTION"
                    else -> "ALL_CLEAR"
                },
                recommendHold = recHold,
            )
            saveSnapshotObject(context, current.copy(venueWeather = updatedWx))
        }.getOrNull()
    }

    fun loadCachedSnapshot(context: Context): WatchSnapshot {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SNAPSHOT_JSON, null)
        return if (raw.isNullOrBlank()) defaultSnapshot() else decodeSnapshot(raw)
    }

    fun saveCachedSnapshot(context: Context, rawJson: String): WatchSnapshot {
        val parsed = decodeSnapshot(rawJson)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SNAPSHOT_JSON, encodeSnapshot(parsed))
            .apply()
        refreshWatchSurfaces(context)
        return parsed
    }

    fun saveSnapshotObject(context: Context, snapshot: WatchSnapshot): WatchSnapshot {
        val raw = encodeSnapshot(snapshot)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SNAPSHOT_JSON, raw)
            .apply()
        refreshWatchSurfaces(context)
        return snapshot
    }

    fun formatWeatherHoldRemaining(weatherHoldEpochMs: Long, nowMs: Long = System.currentTimeMillis()): String? {
        if (weatherHoldEpochMs <= 0L) return null
        val endMs = weatherHoldEpochMs + 30L * 60_000L
        val remSec = ((endMs - nowMs) / 1000L).toInt()
        if (remSec <= 0) return null
        val mins = remSec / 60
        val secs = remSec % 60
        val clearClock = Instant.ofEpochMilli(endMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a"))
        return "%02d:%02d left • Clear %s".format(mins, secs, clearClock)
    }

    fun nextUpcomingActivitySummary(snapshot: WatchSnapshot, today: LocalDate = LocalDate.now()): Pair<String, String> {
        val dated = snapshot.activities.mapNotNull { act ->
            val d = runCatching { LocalDate.parse(act.targetDate.trim()) }.getOrNull()
            if (d != null && !d.isBefore(today)) act to ChronoUnit.DAYS.between(today, d) else null
        }.minByOrNull { it.second }

        return if (dated != null) {
            val (act, days) = dated
            val shortDays = if (days == 0L) "TODAY" else "${days}d"
            shortDays to act.title
        } else {
            val rtShort = if (snapshot.daysUntilRoundtable == 0L) "RT NOW" else "RT ${snapshot.daysUntilRoundtable}d"
            rtShort to "2nd Wed Roundtable (${snapshot.nextRoundtableDate})"
        }
    }

    fun refreshWatchSurfaces(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            TileService.getUpdater(appCtx).requestUpdate(FrontierWatchTileService::class.java)
        }
        runCatching {
            ComplicationDataSourceUpdateRequester.create(
                appCtx,
                ComponentName(appCtx, FrontierWatchComplicationService::class.java),
            ).requestUpdateAll()
        }
    }

    fun notifyWatchUi(context: Context, toast: String = "") {
        val intent = Intent(ACTION_WEAR_SNAPSHOT_UPDATED).apply {
            setPackage(context.packageName)
            putExtra("toast", toast)
        }
        context.sendBroadcast(intent)
    }

    suspend fun pullFromDataLayer(context: Context): WatchSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val buffer = Wearable.getDataClient(appCtx).getDataItems(
                Uri.parse("wear://*$PATH_WATCH_SNAPSHOT")
            ).await()
            var newestJson: String? = null
            var newestTs = -1L
            try {
                for (item in buffer) {
                    val map = DataMapItem.fromDataItem(item).dataMap
                    val ts = map.getLong("ts", 0L)
                    val payload = map.getString("payload_json")
                    if (!payload.isNullOrBlank() && ts >= newestTs) {
                        newestTs = ts
                        newestJson = payload
                    }
                }
            } finally {
                buffer.release()
            }
            newestJson?.let { saveCachedSnapshot(appCtx, it) }
        }.getOrNull()
    }

    suspend fun countConnectedPhones(context: Context): Int = withContext(Dispatchers.IO) {
        runCatching {
            Wearable.getNodeClient(context.applicationContext).connectedNodes.await().size
        }.getOrDefault(0)
    }

    suspend fun sendCommandToPhone(context: Context, cmdObj: JSONObject): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
            if (nodes.isEmpty()) return@withContext false
            val bytes = cmdObj.toString().toByteArray(Charsets.UTF_8)
            nodes.forEach { node ->
                Wearable.getMessageClient(appCtx)
                    .sendMessage(node.id, PATH_WATCH_CMD, bytes)
                    .await()
            }
            true
        }.getOrDefault(false)
    }

    private const val KEY_OFFLINE_CMD_QUEUE = "offline_cmd_queue_v20"

    fun parseQueuedCommandsJson(rawQueueJson: String?): List<JSONObject> {
        if (rawQueueJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawQueueJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    if (o.optString("action", "").isNotBlank()) add(o)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun appendCommandToQueueJson(
        existingQueueJson: String?,
        cmdObj: JSONObject,
        maxItems: Int = 40,
    ): String {
        val current = parseQueuedCommandsJson(existingQueueJson)
        val combined = (current + cmdObj).takeLast(maxItems.coerceIn(1, 100))
        return JSONArray().apply { combined.forEach { put(it) } }.toString()
    }

    fun getQueuedOfflineCommandCount(context: Context): Int {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OFFLINE_CMD_QUEUE, null)
        return parseQueuedCommandsJson(raw).size
    }

    fun enqueueOfflineCommand(context: Context, cmdObj: JSONObject): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updatedJson = appendCommandToQueueJson(prefs.getString(KEY_OFFLINE_CMD_QUEUE, null), cmdObj)
        prefs.edit().putString(KEY_OFFLINE_CMD_QUEUE, updatedJson).apply()
        return parseQueuedCommandsJson(updatedJson).size
    }

    suspend fun flushQueuedOfflineCommands(context: Context): Int = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pending = parseQueuedCommandsJson(prefs.getString(KEY_OFFLINE_CMD_QUEUE, null))
        if (pending.isEmpty()) return@withContext 0
        var deliveredCount = 0
        val remaining = mutableListOf<JSONObject>()
        for (idx in pending.indices) {
            val cmd = pending[idx]
            if (remaining.isEmpty() && sendCommandToPhone(context, cmd)) {
                deliveredCount += 1
            } else {
                remaining += cmd
            }
        }
        val nextJson = JSONArray().apply { remaining.forEach { put(it) } }.toString()
        prefs.edit().putString(KEY_OFFLINE_CMD_QUEUE, nextJson).apply()
        deliveredCount
    }

    /**
     * Sends a command immediately if the Pixel phone is in Bluetooth range, or persists it
     * to the Pixel Watch 4 offline command queue so zero field actions are lost on the ridge.
     * Returns (sentImmediately, remainingQueuedCount).
     */
    suspend fun sendOrQueueCommandToPhone(context: Context, cmdObj: JSONObject): Pair<Boolean, Int> {
        val sentNow = sendCommandToPhone(context, cmdObj)
        return if (sentNow) {
            flushQueuedOfflineCommands(context)
            true to getQueuedOfflineCommandCount(context)
        } else {
            val queuedTotal = enqueueOfflineCommand(context, cmdObj)
            false to queuedTotal
        }
    }

    fun dialFromWrist(context: Context, dialDigits: String) {
        if (dialDigits.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialDigits")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

object WatchHaptics {

    private fun vibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun tick(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(VibrationEffect.createOneShot(32L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun twoMinuteWarning(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 180L, 110L, 220L), -1)
            )
        }
    }

    fun timeUpAlert(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 280L, 120L, 280L, 120L, 380L), -1)
            )
        }
    }

    // Distinct Tactile Signatures for Simultaneous Multi-Clock Engine (v15.0.0):
    /** 1. First Aid Problem — clinical rapid double-pulse cadence */
    fun firstAidClinicalWarning(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 95L, 70L, 95L, 190L, 95L, 70L, 95L), -1)
            )
        }
    }

    fun firstAidTimeUp(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 130L, 75L, 130L, 75L, 430L), -1)
            )
        }
    }

    /** 2. Station Rotation Bell — 3 resonant camp-bell chimes */
    fun rotationBellChime(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 340L, 160L, 340L, 160L, 340L), -1)
            )
        }
    }

    /** 3. 30-Minute GTSS Weather Hold All-Clear — ascending 3-step sweep */
    fun weatherHoldAllClear(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 90L, 90L, 190L, 90L, 380L), -1)
            )
        }
    }

    /** 4. Run-of-Show "T-5 Minute Next Block" — gentle 3-tap wrist nudge */
    fun fiveMinuteNextBlockNudge(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 65L, 95L, 65L, 95L, 110L), -1)
            )
        }
    }

    // Wave 9 (v19.4.0) Eyes-Free Distinct Pixel Watch 4 Tactile Alert Signatures:
    /** 5A. Medical Channel 3 Urgent Dispatch — unmistakable SOS triple-pulse + long hold */
    fun medicalChannel3Alert(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 180L, 90L, 180L, 90L, 420L), -1)
            )
        }
    }

    /** 5B. 30-Minute GTSS Weather Hold Trigger — 2 heavy shelter surges */
    fun weatherHoldSurgeAlert(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 450L, 160L, 450L), -1)
            )
        }
    }

    /** 5C. Score / Judge Ballot Submitted — crisp double-tap confirmation */
    fun scoreSubmittedConfirm(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 75L, 65L, 95L), -1)
            )
        }
    }

    /** 5D. 2-Minute Station Warning — staccato 3-tap cadence */
    fun twoMinuteStaccatoAlert(context: Context) {
        runCatching {
            vibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 90L, 70L, 90L, 70L, 90L), -1)
            )
        }
    }

    fun playSignatureByCode(context: Context, code: String): String = when (code.trim().uppercase()) {
        "MEDICAL_CH3" -> {
            medicalChannel3Alert(context)
            "🚑 Medical Ch 3 Tactile SOS"
        }
        "WEATHER_HOLD" -> {
            weatherHoldSurgeAlert(context)
            "⚡ 30m Weather Hold Surge"
        }
        "SCORE_SUBMITTED" -> {
            scoreSubmittedConfirm(context)
            "🏅 Score Submitted Confirm"
        }
        else -> {
            twoMinuteStaccatoAlert(context)
            "⏰ 2-Min Staccato Warning"
        }
    }
}

object WatchVoiceSpeaker {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var queued: String? = null

    fun speakOnWatch(context: Context, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val existing = tts
        if (existing != null && ready) {
            existing.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "watch-pa-${System.currentTimeMillis()}")
            return
        }
        queued = clean
        if (existing == null) {
            val appCtx = context.applicationContext
            tts = TextToSpeech(appCtx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(0.98f)
                    ready = true
                    queued?.let { q ->
                        queued = null
                        tts?.speak(q, TextToSpeech.QUEUE_FLUSH, null, "watch-pa-init")
                    }
                }
            }
        }
    }
}
