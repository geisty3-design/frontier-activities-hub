package com.chadgeist.frontieractivities.util

import android.content.Context
import android.speech.tts.TextToSpeech
import com.chadgeist.frontieractivities.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.ceil

data class PublicEventBoardState(
    val boardCode: String = "",
    val isLive: Boolean = false,
    val focusedActivityId: String = "",
    val lastBroadcastIso: String = "",
)

object AdultCredentialTag {
    const val YPT = "YPT"
    const val HAZ_WX = "HAZ_WX"
    const val BALOO = "BALOO"
    const val IOLS = "IOLS"
    const val EMT_WFA = "EMT_WFA"
    const val RANGEMASTER = "RANGEMASTER"
    const val STCA_5YR = "STCA_5YR"

    val allOrdered = listOf(YPT, HAZ_WX, BALOO, IOLS, EMT_WFA, RANGEMASTER, STCA_5YR)

    fun label(tag: String): String = when (tag) {
        YPT -> "YPT Current"
        HAZ_WX -> "Hazardous Weather"
        BALOO -> "BALOO (Cub Outdoor)"
        IOLS -> "IOLS"
        EMT_WFA -> "EMT / RN / WFA"
        RANGEMASTER -> "Archery / BB Rangemaster"
        STCA_5YR -> "5-Yr Short-Term Camp Admin"
        else -> tag
    }
}

data class CredentialCheckVerdict(
    val memberId: String,
    val memberName: String,
    val tone: HorizonVerdictTone,
    val badge: String,
    val detail: String,
)

object IncidentSeverity {
    const val FIRST_AID_ONLY = "FIRST_AID_ONLY"
    const val PARENT_PICKUP = "PARENT_PICKUP"
    const val EMS_TRANSPORT = "EMS_TRANSPORT"
    const val NEAR_MISS = "NEAR_MISS"

    val ordered = listOf(FIRST_AID_ONLY, NEAR_MISS, PARENT_PICKUP, EMS_TRANSPORT)

    fun label(code: String): String = when (code) {
        PARENT_PICKUP -> "Parent / Leader Handoff"
        EMS_TRANSPORT -> "EMS / ER Transport (24h Council Report)"
        NEAR_MISS -> "Near-Miss / Hazard Mitigated"
        else -> "Minor Station First Aid"
    }
}

data class SafetyIncidentEntry(
    val id: String,
    val caseCode: String, // e.g. "FA-01" (Zero Youth PII)
    val activityId: String = "",
    val timestampLabel: String,
    val locationBay: String,
    val personGroup: String = "YOUTH", // "YOUTH" or "ADULT_VOLUNTEER"
    val severity: String = IncidentSeverity.FIRST_AID_ONLY,
    val summary: String,
    val actionTaken: String,
    val hazardResolved: Boolean = true,
)

data class HospitalityPlan(
    val totalParticipants: Int,
    val youthCount: Int,
    val adultAndStaffCount: Int,
    val waterGallons: Int,
    val fiveGalIgloosNeeded: Int,
    val adultCoffeeCups: Int,
    val standardCrackerBarrelPortions: Int,
    val allergyBreakdown: Map<String, Int>,
    val dedicatedAllergySafePacks: Int,
    val estimatedCostUsd: Double,
)

data class RoundtableCountdown(
    val nextDate: LocalDate,
    val daysUntil: Long,
    val upcomingSixDates: List<LocalDate>,
)

/**
 * Hardware-backed Android TextToSpeech Bluetooth PA / Bullhorn Announcer for Pinewood Derby
 * On-Track / On-Deck Car # callouts, First Aid 2-minute warnings, Station Rotation bells,
 * and 30-minute GTSS Severe Weather Hold shelter announcements.
 */
object PixelPaVoiceAnnouncer {
    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var pendingUtterance: String? = null

    fun speak(context: Context, announcement: String) {
        val clean = announcement.trim()
        if (clean.isEmpty()) return
        val existing = tts
        if (existing != null && isReady) {
            existing.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "fah-pa-${System.currentTimeMillis()}")
            return
        }
        pendingUtterance = clean
        if (existing == null) {
            val appCtx = context.applicationContext
            tts = TextToSpeech(appCtx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(0.97f)
                    isReady = true
                    pendingUtterance?.let { queued ->
                        pendingUtterance = null
                        tts?.speak(queued, TextToSpeech.QUEUE_FLUSH, null, "fah-pa-init")
                    }
                }
            }
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }
}

object V500CommandSuite {

    private const val BOARD_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRng = SecureRandom()

    // =========================================================================
    // 1. ZERO-INSTALL, ZERO-LOGIN "UNIT LEADER LIVE EVENT BOARD" QR
    // =========================================================================
    fun generateEventBoardCode(): String = buildString {
        append("EB")
        repeat(8) {
            append(BOARD_ALPHABET[secureRng.nextInt(BOARD_ALPHABET.length)])
        }
    }

    fun buildEventBoardJoinUrl(baseWebUrl: String, boardCode: String): String {
        val cleanBase = baseWebUrl.trim().trimEnd('/')
        val enc = URLEncoder.encode(boardCode.trim().uppercase(), "UTF-8")
        return "$cleanBase/?eventBoard=$enc"
    }

    /**
     * Serializes a strictly zero-PII public bulletin snapshot (<= 60,000 chars) for
     * Cubmasters, Den Leaders, and Scoutmasters scanning the Check-In / Roundtable QR.
     * Excludes all volunteer phone numbers, emails, and youth PII.
     */
    fun buildPublicEventBoardJson(
        state: ActivitiesHubState,
        focusedActivity: DistrictActivity?,
        activeWeatherHoldBanner: String?,
    ): String {
        val act = focusedActivity
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
        val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
        val activeSlot = slots.firstOrNull { it.periodNumber == state.rotationConfig.activePeriodNumber }
            ?: slots.firstOrNull()
        val derbyStandings = V400CommandSuite.computePerfectNDerbyStandings(
            state.derbyAndCheckIn.derbyCars,
            state.derbyAndCheckIn.perfectNHeats,
        )
        val faStandings = ActivitiesDomainLogic.computeMultiStationStandings(state.firstAidMeet)
        val pendingHeats = state.derbyAndCheckIn.perfectNHeats.filter { !it.completed }
        val onTrackHeat = pendingHeats.firstOrNull()
        val onDeckHeat = pendingHeats.getOrNull(1)

        val matchedVenue = state.venueDirectory.firstOrNull { v ->
            act?.venue?.contains(v.name.take(14), ignoreCase = true) == true
        } ?: state.venueDirectory.firstOrNull()
        val pins = if (matchedVenue != null) {
            state.venueMapPins.filter { it.venueId == matchedVenue.id }
        } else emptyList()

        val root = JSONObject()
        root.put("districtName", state.profile.districtName)
        root.put("councilName", state.profile.councilName)
        root.put("cycleYear", state.selectedCycleYear)
        root.put("eventTitle", act?.title ?: "Frontier District Live Event HQ")
        root.put("targetDate", act?.targetDate.orEmpty())
        root.put("venue", act?.venue?.ifBlank { matchedVenue?.name.orEmpty() }.orEmpty())
        root.put("registrationUrl", act?.registrationUrl.orEmpty())
        root.put("weatherHold", activeWeatherHoldBanner.orEmpty())

        root.put("runOfShow", JSONArray().apply {
            act?.runOfShow?.forEach { blk ->
                put(JSONObject().apply {
                    put("timeLabel", blk.timeLabel)
                    put("title", blk.title)
                    put("done", blk.done)
                })
            }
        })

        if (activeSlot != null) {
            root.put("activeRotation", JSONObject().apply {
                put("periodNumber", activeSlot.periodNumber)
                put("startClock", activeSlot.startClock)
                put("endClock", activeSlot.endClock)
                put("assignments", JSONArray().apply {
                    activeSlot.assignments.forEach { (grp, st) ->
                        put(JSONObject().put("group", grp).put("station", st))
                    }
                })
            })
        }

        if (onTrackHeat != null) {
            root.put("onTrackHeat", JSONObject().apply {
                put("heatNumber", onTrackHeat.heatNumber)
                put("lanes", JSONArray().apply {
                    onTrackHeat.lanes.forEach { ln ->
                        put(JSONObject().put("lane", ln.laneNumber).put("carNumber", ln.carNumber))
                    }
                })
            })
        }
        if (onDeckHeat != null) {
            root.put("onDeckHeat", JSONObject().apply {
                put("heatNumber", onDeckHeat.heatNumber)
                put("lanes", JSONArray().apply {
                    onDeckHeat.lanes.forEach { ln ->
                        put(JSONObject().put("lane", ln.laneNumber).put("carNumber", ln.carNumber))
                    }
                })
            })
        }

        root.put("derbyStandings", JSONArray().apply {
            derbyStandings.take(8).forEach { c ->
                put(JSONObject().apply {
                    put("carNumber", c.carNumber)
                    put("unitLabel", c.unitLabel)
                    put("rankLabel", c.rankLabel)
                    put("points", c.points)
                    put("averageSec", c.averageSec)
                })
            }
        })

        root.put("firstAidStandings", JSONArray().apply {
            faStandings.take(10).forEach { s ->
                put(JSONObject().apply {
                    put("unitLabel", s.unitLabel)
                    put("patrolName", s.patrolName)
                    put("points", s.cumulativePoints)
                    put("stations", s.stationsCompleted)
                })
            }
        })

        root.put("siteMapTitle", matchedVenue?.name.orEmpty())
        val gpsMeta = V700CommandSuite.lookupVenueGps(matchedVenue?.id?.ifBlank { act?.venue.orEmpty() } ?: act?.venue.orEmpty())
        root.put("venueGps", JSONObject().apply {
            put("hqLat", gpsMeta.hqLat)
            put("hqLon", gpsMeta.hqLon)
            put("parkingLat", gpsMeta.parkingLat)
            put("parkingLon", gpsMeta.parkingLon)
            put("erName", gpsMeta.erName)
            put("satelliteUrl", V700CommandSuite.buildGoogleMapsSatelliteUrl(gpsMeta.hqLat, gpsMeta.hqLon))
            put("parkingUrl", V700CommandSuite.buildGoogleMapsPinSearchUrl(gpsMeta.parkingLat, gpsMeta.parkingLon))
            put("erRouteUrl", V700CommandSuite.buildHospitalErTurnByTurnUrl(gpsMeta))
        })
        root.put("siteMapPins", JSONArray().apply {
            pins.take(20).forEach { p ->
                val (pinLat, pinLon) = V700CommandSuite.interpolatePinGps(gpsMeta, p.xPct, p.yPct)
                put(JSONObject().apply {
                    put("label", p.label)
                    put("category", p.category)
                    put("xPct", p.xPct.toDouble())
                    put("yPct", p.yPct.toDouble())
                    put("lat", pinLat)
                    put("lon", pinLon)
                })
            }
        })

        // v7.0.0 Klondike Derby, Cub Spring Regatta/Rocket, and Tactical Radio Dispatches (Zero PII)
        val klondikeStandings = V700CommandSuite.computeKlondikeStandings(state.klondikeDerby.patrolRuns)
        root.put("klondikeStandings", JSONArray().apply {
            klondikeStandings.take(10).forEach { k ->
                put(JSONObject().apply {
                    put("rank", k.rank)
                    put("unitLabel", k.unitLabel)
                    put("patrolName", k.patrolName)
                    put("totalPoints", k.totalPoints)
                    put("sledTime", V700CommandSuite.formatElapsedMmSs(k.sledRaceElapsedSec))
                })
            }
        })

        val springStandings = V700CommandSuite.computeSpringStandings(state.cubSpringDerby)
        root.put("springEventMode", SpringEventMode.label(state.cubSpringDerby.eventMode))
        root.put("springStandings", JSONArray().apply {
            springStandings.take(10).forEach { sp ->
                put(JSONObject().apply {
                    put("craftNumber", sp.craftNumber)
                    put("unitLabel", sp.unitLabel)
                    put("rankLabel", sp.rankLabel)
                    put("wins", sp.wins)
                    put("losses", sp.losses)
                    put("bestMetric", sp.bestMetric)
                })
            }
        })

        root.put("activeDispatches", JSONArray().apply {
            state.tacticalDispatches.filter { !it.resolved }.sortedByDescending { it.epochMs }.take(6).forEach { d ->
                put(JSONObject().apply {
                    put("badge", TacticalDispatchKind.badge(d.kind))
                    put("zoneLabel", d.zoneLabel)
                    put("message", d.message)
                    put("timestampLabel", d.timestampLabel)
                })
            }
        })

        // v8.0.0 Custom Competition Standings & Zero-PII Event-Day Lost & Found Board
        root.put("customCompetitions", JSONArray().apply {
            state.customCompetitions.take(4).forEach { comp ->
                val standings = V800CommandSuite.computeCustomCompetitionStandings(comp)
                put(JSONObject().apply {
                    put("title", comp.title)
                    put("maxPoints", comp.maxPossiblePoints)
                    put("standings", JSONArray().apply {
                        standings.take(10).forEach { st ->
                            put(JSONObject().apply {
                                put("rank", st.rank)
                                put("unitLabel", st.unitLabel)
                                put("teamOrDenName", st.teamOrDenName)
                                put("totalPoints", st.totalPoints)
                                put("breakdown", st.breakdownSummary)
                            })
                        }
                    })
                })
            }
        })

        root.put("lostAndFound", JSONArray().apply {
            state.lostAndFoundItems.take(6).forEach { lf ->
                put(JSONObject().apply {
                    put("itemCode", lf.itemCode)
                    put("description", lf.description)
                    put("foundAtZone", lf.foundAtZone)
                    put("pickupLocation", lf.pickupLocation)
                    put("isClaimed", lf.isClaimed)
                    put("claimedByUnit", lf.claimedByUnit)
                    if (lf.photoDataUrl.length in 20..8_500) {
                        put("photoDataUrl", lf.photoDataUrl)
                    }
                })
            }
        })

        // v11.0.0 Wave 3: Campsite / Pavilion / Pit-Table Assignments & Severe-Weather Shelter Roll-Call (Zero PII)
        val scopedZones = state.siteCapacityZones.filter { z ->
            act == null || z.activityId.isBlank() || z.activityId == act.id
        }
        root.put("siteAssignments", JSONArray().apply {
            scopedZones.take(24).forEach { z ->
                put(JSONObject().apply {
                    put("zoneName", z.zoneName)
                    put("zoneKind", SiteZoneKind.label(z.zoneKind))
                    put("maxHeadcount", z.maxHeadcount)
                    put("usedHeadcount", z.usedHeadcount)
                    put("isOverbooked", z.isOverbooked)
                    put("assignedUnits", JSONArray().apply {
                        z.assignedUnits.forEach { au ->
                            put(JSONObject().apply {
                                put("unitLabel", au.unitLabel)
                                put("headcount", au.headcount)
                                put("notes", au.notes)
                            })
                        }
                    })
                })
            }
        })

        val scopedRollCalls = state.shelterRollCalls.filter { rc ->
            act == null || rc.activityId.isBlank() || rc.activityId == act.id
        }
        val rollSummary = V1100CommandSuite.summarizeShelterAccountability(scopedRollCalls)
        root.put("shelterRollCall", JSONObject().apply {
            put("totalUnits", rollSummary.totalUnits)
            put("accountedUnits", rollSummary.accountedUnits)
            put("missingUnits", rollSummary.missingUnits)
            put("allClear", rollSummary.allClear)
            put("entries", JSONArray().apply {
                scopedRollCalls.take(40).forEach { rc ->
                    put(JSONObject().apply {
                        put("unitLabel", rc.unitLabel)
                        put("shelterZone", rc.shelterZone)
                        put("accountedFor", rc.accountedFor)
                        put("checkedAtLabel", rc.checkedAtLabel)
                    })
                }
            })
        })

        // v12.0.0 Wave 4: Pinewood Derby Pit-Repair Queue (Car # Only — Zero Youth PII) & Timed Orienteering Standings
        val scopedPit = state.derbyPitQueue.filter { p ->
            act == null || p.activityId.isBlank() || p.activityId == act.id
        }
        root.put("pitRepairQueue", JSONArray().apply {
            scopedPit.take(36).forEach { p ->
                put(JSONObject().apply {
                    put("carNumber", p.carNumber)
                    put("unitLabel", p.unitLabel)
                    put("rankLabel", p.rankLabel)
                    put("measuredWeightOz", p.measuredWeightOz)
                    put("defectsLabel", p.defectTags.joinToString(", ") { DerbyPitDefectTag.label(it) })
                    put("status", p.status)
                    put("statusLabel", DerbyPitStatus.label(p.status))
                    put("updatedAtLabel", p.updatedAtLabel)
                })
            }
        })

        val scopedTrailRuns = state.orienteeringRuns.filter { r ->
            act == null || r.activityId.isBlank() || r.activityId == act.id
        }
        val trailStandings = V1200CommandSuite.computeOrienteeringStandings(
            scopedTrailRuns,
            state.orienteeringConfig,
        )
        root.put("orienteeringTitle", state.orienteeringConfig.courseTitle)
        root.put("orienteeringStandings", JSONArray().apply {
            trailStandings.take(24).forEach { st ->
                put(JSONObject().apply {
                    put("rank", st.rank)
                    put("waveNumber", st.run.waveNumber)
                    put("unitLabel", st.run.unitLabel)
                    put("patrolOrTeamName", st.run.patrolOrTeamName)
                    put("status", st.status)
                    put("checkpointsPunched", st.run.checkpointsPunched)
                    put("totalCheckpoints", state.orienteeringConfig.totalCheckpoints)
                    put("rawTimeLabel", V1200CommandSuite.formatDurationMmSs(st.rawElapsedSec))
                    put("netTimeLabel", V1200CommandSuite.formatDurationMmSs(st.netAdjustedSec))
                })
            }
        })

        root.put("parkingTraffic", V1600CommandSuite.encodeParkingTrafficJson(state.parkingTraffic))
        val scopedLnt = state.lntCheckouts.filter { entry ->
            act == null || entry.activityId.isBlank() || entry.activityId == act.id
        }
        root.put("lntCheckouts", V1600CommandSuite.encodeLntCheckoutsArray(scopedLnt.take(40)))

        val serialized = root.toString()
        if (serialized.length <= 78_500) return serialized
        // Strip photo thumbnails if total boardJson approaches Firestore 80KB cap so JSON always stays valid
        root.optJSONArray("lostAndFound")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.remove("photoDataUrl")
            }
        }
        return root.toString()
    }

    // =========================================================================
    // 2. PIXEL TEXT-TO-SPEECH BLUETOOTH PA / BULLHORN ANNOUNCER SCRIPTS
    // =========================================================================
    fun buildDerbyHeatPaAnnouncement(heats: List<DerbyPerfectNHeat>): String {
        val pending = heats.filter { !it.completed }
        if (pending.isEmpty()) {
            return "Attention Frontier District Pinewood Derby racers! All scheduled heats are now complete. Please gather near the awards stage for our championship trophy presentation."
        }
        val onTrack = pending.first()
        val onDeck = pending.getOrNull(1)
        val laneCallout = onTrack.lanes.joinToString(", ") { "Lane ${it.laneNumber}, Car ${it.carNumber}" }
        val deckCallout = onDeck?.let { nxt ->
            val cars = nxt.lanes.joinToString(", ") { "Car ${it.carNumber}" }
            " On deck at the staging table for Heat ${nxt.heatNumber}: $cars."
        }.orEmpty()
        return "Attention Pinewood Derby racers! Heat ${onTrack.heatNumber} is now on track: $laneCallout.$deckCallout"
    }

    fun buildFirstAidPaAnnouncement(stationName: String, scenarioTitle: String, remainingSec: Int): String {
        val cleanScenario = scenarioTitle.replace(Regex("""^\d+\.\s*"""), "")
        return when {
            remainingSec <= 0 -> "Time is up on $cleanScenario! Pencils and bandages down. Station judges, please finalize your 100-point patrol rubrics."
            remainingSec <= 125 -> "Two-minute warning at $stationName on $cleanScenario! Patrols, prepare your emergency medical handoff report."
            else -> {
                val mins = (remainingSec + 59) / 60
                "Attention Scouts BSA patrols! $cleanScenario is now underway. You have $mins minutes on the clock. Scene safety first — begin!"
            }
        }
    }

    fun buildRotationBellPaAnnouncement(slot: RotationPeriodSlot?): String {
        if (slot == null) return "Attention Frontier District Packs and Dens! Please rotate calmly to your next assigned activity station."
        val moves = slot.assignments.entries.joinToString(". ") { (grp, st) -> "$grp report to $st" }
        return "Frontier District station rotation bell! Period ${slot.periodNumber}, ${slot.startClock} to ${slot.endClock}, begins shortly. $moves."
    }

    fun buildWeatherHoldPaAnnouncement(shelterLocation: String = "the main indoor hall or covered pavilions"): String =
        "Attention all Frontier District Scouts, leaders, and station judges. A 30-minute Scouting America severe weather hold is now active. Pause all outdoor activities immediately and move calmly to $shelterLocation."

    // =========================================================================
    // 3. HOSPITALITY, CRACKER BARREL & ALLERGY-SAFE HYDRATION CALCULATOR
    // =========================================================================
    fun computeHospitalityPlan(
        youthCount: Int,
        adultAndStaffCount: Int,
        dietaryNotesSource: String = "",
        eventHours: Int = 4,
    ): HospitalityPlan {
        val safeYouth = youthCount.coerceAtLeast(0)
        val safeAdults = adultAndStaffCount.coerceAtLeast(0)
        val total = safeYouth + safeAdults
        val hrs = eventHours.coerceIn(2, 12)

        val waterGal = ceil(total * hrs * 0.13).toInt().coerceAtLeast(if (total > 0) 3 else 0)
        val igloos = ceil(waterGal / 5.0).toInt()
        val coffeeCups = ceil(safeAdults * 1.6).toInt()

        val allergyMap = linkedMapOf<String, Int>()
        listOf("Peanut", "Tree Nut", "Gluten", "Dairy", "Vegetarian").forEach { flag ->
            val m = Regex("""(\d+)\s+$flag""", RegexOption.IGNORE_CASE).find(dietaryNotesSource)
            val cnt = m?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: if (dietaryNotesSource.contains(flag, ignoreCase = true)) 1 else 0
            if (cnt > 0) allergyMap[flag] = cnt
        }
        val dedicatedAllergyPacks = allergyMap.values.sum()
        val estCost = (safeAdults * 2.25) + (total * 1.85) + (dedicatedAllergyPacks * 1.50)

        return HospitalityPlan(
            totalParticipants = total,
            youthCount = safeYouth,
            adultAndStaffCount = safeAdults,
            waterGallons = waterGal,
            fiveGalIgloosNeeded = igloos,
            adultCoffeeCups = coffeeCups,
            standardCrackerBarrelPortions = total,
            allergyBreakdown = allergyMap,
            dedicatedAllergySafePacks = dedicatedAllergyPacks,
            estimatedCostUsd = estCost,
        )
    }

    // =========================================================================
    // 4. ADULT YPT, BALOO, RANGEMASTER, EMT & 5-YR STCA CREDENTIAL RADAR
    // =========================================================================
    fun evaluateMemberCredential(
        member: SupportTeamMember,
        targetEventDate: LocalDate?,
        today: LocalDate = LocalDate.now(),
    ): CredentialCheckVerdict {
        val checkAgainst = targetEventDate ?: today.plusMonths(3)
        val yptDate = ActivitiesDomainLogic.parseIsoDate(member.yptExpirationDate)
        val specDate = ActivitiesDomainLogic.parseIsoDate(member.specialtyCertExpirationDate)

        if (yptDate != null && yptDate.isBefore(checkAgainst)) {
            return CredentialCheckVerdict(
                memberId = member.id,
                memberName = member.name,
                tone = HorizonVerdictTone.URGENT,
                badge = "YPT Expires ${member.yptExpirationDate}",
                detail = "YPT expires before event date ($checkAgainst) — renew at my.scouting.org",
            )
        }
        if (specDate != null && specDate.isBefore(checkAgainst)) {
            return CredentialCheckVerdict(
                memberId = member.id,
                memberName = member.name,
                tone = HorizonVerdictTone.URGENT,
                badge = "Cert Expires ${member.specialtyCertExpirationDate}",
                detail = "Specialty card expires before event date ($checkAgainst)",
            )
        }
        if (yptDate == null && !member.credentialTags.contains(AdultCredentialTag.YPT)) {
            return CredentialCheckVerdict(
                memberId = member.id,
                memberName = member.name,
                tone = HorizonVerdictTone.WARN,
                badge = "Verify YPT",
                detail = "Confirm active Scouting America YPT date before event check-in",
            )
        }
        val tagSummary = if (member.credentialTags.isEmpty()) "YPT Verified"
        else member.credentialTags.joinToString(" • ") { AdultCredentialTag.label(it) }
        return CredentialCheckVerdict(
            memberId = member.id,
            memberName = member.name,
            tone = HorizonVerdictTone.GOOD,
            badge = "Cleared ✓",
            detail = tagSummary + (if (member.yptExpirationDate.isNotBlank()) " (YPT thru ${member.yptExpirationDate})" else ""),
        )
    }

    fun buildTrainingChairCredentialBrief(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val nextEventDate = state.activities
            .filter { it.cycleYear == state.selectedCycleYear }
            .mapNotNull { ActivitiesDomainLogic.parseIsoDate(it.targetDate) }
            .minOrNull()
        return buildString {
            append("FRONTIER DISTRICT • ADULT SUPPORT TEAM TRAINING & YPT READINESS BRIEF (${state.selectedCycleYear})\n")
            append("To: Andrew Clifford Heizmann (Frontier Training Chair) & Abby Rose Wertman (Frontier DE, ext. 1233)\n")
            append("Prepared by: ${state.profile.name} (${state.profile.roleTitle})\n")
            append("Reference Event Gate: ${nextEventDate ?: "Upcoming ${state.selectedCycleYear} Cycle"}\n")
            append("────────────────────────────────────────────\n\n")
            if (state.teamMembers.isEmpty()) {
                append("• Support Team recruiting underway — no adult volunteer credentials logged yet.\n")
            } else {
                state.teamMembers.forEach { m ->
                    val verdict = evaluateMemberCredential(m, nextEventDate, today)
                    append("• ${m.name} (${m.roleTitle}) — [${verdict.badge}]\n")
                    append("  ${verdict.detail}\n")
                }
            }
        }
    }

    // =========================================================================
    // 5. ZERO-PII EVENT HEALTH OFFICER & NEAR-MISS INCIDENT LOG
    // =========================================================================
    fun buildCouncilIncidentPdfBody(
        incidents: List<SafetyIncidentEntry>,
        profile: ChairProfile,
        cycleYear: Int,
    ): String = buildString {
        append("HAWK MOUNTAIN COUNCIL • EVENT HEALTH OFFICER & NEAR-MISS SAFETY LOG ($cycleYear)\n")
        append("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406\n")
        append("To: Abby Rose Wertman (Frontier DE, ext. 1233) & Andrew Nam (Scout Executive / Outdoor Program, ext. 1225)\n")
        append("Prepared by: ${profile.name} (${profile.roleTitle}) • STRICTLY ZERO YOUTH PII\n")
        append("────────────────────────────────────────────\n\n")
        if (incidents.isEmpty()) {
            append("• ZERO INCIDENTS LOGGED — All stations operated cleanly with zero injuries or near-misses.\n")
        } else {
            incidents.forEach { inc ->
                val grpLbl = if (inc.personGroup == "ADULT_VOLUNTEER") "Adult / Volunteer" else "Youth Participant (Anonymous)"
                val resLbl = if (inc.hazardResolved) "Hazard Mitigated ✓" else "Follow-Up Needed"
                append("CASE ${inc.caseCode} • ${inc.timestampLabel} • ${IncidentSeverity.label(inc.severity).uppercase()}\n")
                append("• Location / Bay: ${inc.locationBay} | Group: $grpLbl | Status: $resLbl\n")
                append("• Observation: ${inc.summary}\n")
                append("• Care / Action Taken: ${inc.actionTaken}\n\n")
            }
        }
        append("SCOUTING AMERICA REPORTING REMINDER\n")
        append("• Report any EMS transport, ER visit, or significant incident to Beaver Family Service Center (610) 926-3406 within 24 hours.\n")
    }

    // =========================================================================
    // 6. 1-PAGE PRINTABLE EVENT FLYER & ROUNDTABLE POSTER COPY
    // =========================================================================
    fun buildEventFlyerWhatToBring(activity: DistrictActivity): List<String> = when (activity.categoryKey) {
        "PINEWOOD_DERBY" -> listOf(
            "Official BSA Pinewood Derby Car (≤ 5.00 oz, ≤ 7.00\" L × 2.75\" W, dry graphite only)",
            "Class A Field Uniform, Pack Spirit Banner & Refillable Water Bottle",
            "Check-In & Official 5.00 oz Scale Inspection opens promptly — arrive early for pit adjustments",
        )
        "FIRST_AID_MEET" -> listOf(
            "Full Patrol Trail First-Aid Kit, SAM/Board Splints, Cravats, Trauma Dressings & Blankets",
            "Patrol Flag, Notepad + Pencil for Victim Vitals & 911 EMS Handoff Reports",
            "Current Annual Health & Medical Record (Parts A & B) held by Troop Adult Leader on-site",
        )
        else -> listOf(
            "6 Cub Scout Essentials: Filled Water Bottle, Sun/Rain Gear, Trail Snack, First-Aid Kit, Whistle",
            "Closed-Toe Trail Shoes, Pack/Den Flag & Class A/B Activity Uniform",
            "Unit Two-Deep Adult Leadership & Annual Health & Medical Records (Parts A & B) with Unit Leader",
        )
    }

    // =========================================================================
    // 7. 2ND WEDNESDAY FRONTIER ROUNDTABLE AUTO-COUNTDOWN & PACKET COMPILER
    // =========================================================================
    fun computeRoundtableSchedule(today: LocalDate = LocalDate.now()): RoundtableCountdown {
        val thisMonthSecondWed = today.withDayOfMonth(1)
            .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.WEDNESDAY))
        val firstUpcoming = if (!thisMonthSecondWed.isBefore(today)) {
            thisMonthSecondWed
        } else {
            today.plusMonths(1).withDayOfMonth(1)
                .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.WEDNESDAY))
        }
        val sixDates = (0L..5L).map { offset ->
            firstUpcoming.plusMonths(offset).withDayOfMonth(1)
                .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.WEDNESDAY))
        }
        val days = ChronoUnit.DAYS.between(today, firstUpcoming)
        return RoundtableCountdown(
            nextDate = firstUpcoming,
            daysUntil = days,
            upcomingSixDates = sixDates,
        )
    }

    fun buildTonightRoundtablePacket(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
    ): String {
        val rt = computeRoundtableSchedule(today)
        val yrActs = state.activities.filter { it.cycleYear == state.selectedCycleYear }
        val atRisk = V400CommandSuite.findAtRiskInactiveUnits(state, state.selectedCycleYear)
        val openDayCamp = state.dayCampSupport.sumOf { (it.neededCount - it.filledCount).coerceAtLeast(0) }

        return buildString {
            append("FRONTIER DISTRICT • 2ND WEDNESDAY ROUNDTABLE ACTIVITIES PACKET\n")
            append("Next Roundtable: ${rt.nextDate} (${if (rt.daysUntil == 0L) "TONIGHT" else "in ${rt.daysUntil} day(s)"})\n")
            append("Activities Chair: ${state.profile.name} • Partners: Andrew Rimby (Commissioner), Elizabeth Jane Witters (Membership), Abby Rose Wertman (DE, ext. 1233)\n")
            append("────────────────────────────────────────────\n\n")
            append("1. ${state.selectedCycleYear} FRONTIER ACTIVITY DATES & REGISTRATION STATUS\n")
            yrActs.forEach { a ->
                val regUnits = a.unitParticipation.values.count {
                    it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                }
                val feeStr = if (a.feePerYouth > 0.0) " • ${"$%.2f".format(a.feePerYouth)}/Scout" else ""
                append("• ${a.title}: ${a.targetDate.ifBlank { "Date Lock Pending" }} @ ${a.venue.ifBlank { "Venue TBD" }}$feeStr ($regUnits unit(s) registered)\n")
            }
            append("\n2. AD-HOC SUPPORT TEAM & DAY CAMP VOLUNTEER ASKS TONIGHT\n")
            append("• Confirmed / Appointed Support Team Scouters: ${state.teamMembers.count { it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED }}\n")
            append("• Open District Day Camp Supplemental Slots Needed: $openDayCamp\n")
            append("• Ask at Breakout: Single-event station judges (First Aid Meet), Pinewood weigh-in crew & Cub rotation leads.\n\n")
            append("3. UNITS TO INVITE / NUDGE AT BREAKOUT\n")
            if (atRisk.isEmpty()) {
                append("• Every tracked Frontier Pack & Troop is registered for at least one ${state.selectedCycleYear} event!\n")
            } else {
                append("• Connect with Leaders from: ${atRisk.joinToString(", ") { it.unitLabel }}\n")
            }
        }
    }

    // =========================================================================
    // 8. 1-TAP "CARRY-FORWARD & ROLL AAR FIXES INTO NEXT YEAR" CONTINUITY ENGINE
    // =========================================================================
    fun carryForwardActivityToNextYear(
        state: ActivitiesHubState,
        sourceActivity: DistrictActivity,
    ): Pair<ActivitiesHubState, DistrictActivity> {
        val nextYear = sourceActivity.cycleYear + 1
        val ensuredList = state.activities

        val aarFixTasks = sourceActivity.aarFix
            .lines()
            .map { it.trim().removePrefix("•").removePrefix("-").trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, line ->
                ChecklistTask(
                    id = "aar-${sourceActivity.cycleYear}-$idx-${System.currentTimeMillis()}",
                    title = "AAR Improvement (${sourceActivity.cycleYear}): $line",
                    done = false,
                )
            }

        val existingTarget = ensuredList.firstOrNull {
            it.cycleYear == nextYear && it.title.equals(sourceActivity.title, ignoreCase = true)
        }

        val carriedRos = sourceActivity.runOfShow.map { it.copy(done = false) }
        val updatedTarget = if (existingTarget != null) {
            val existingTitles = existingTarget.checklist.map { it.title.lowercase() }.toSet()
            val dedupedAar = aarFixTasks.filterNot { it.title.lowercase() in existingTitles }
            existingTarget.copy(
                venue = sourceActivity.venue.ifBlank { existingTarget.venue },
                isOvernightEvent = sourceActivity.isOvernightEvent,
                feePerYouth = if (sourceActivity.feePerYouth > 0.0) sourceActivity.feePerYouth else existingTarget.feePerYouth,
                fixedCostEstimate = if (sourceActivity.fixedCostEstimate > 0.0) sourceActivity.fixedCostEstimate else existingTarget.fixedCostEstimate,
                perScoutVariableCost = if (sourceActivity.perScoutVariableCost > 0.0) sourceActivity.perScoutVariableCost else existingTarget.perScoutVariableCost,
                expectedYouthForBudget = sourceActivity.expectedYouthForBudget,
                runOfShow = carriedRos.ifEmpty { existingTarget.runOfShow },
                checklist = dedupedAar + existingTarget.checklist,
            )
        } else {
            sourceActivity.copy(
                id = "${sourceActivity.categoryKey.lowercase()}-$nextYear-${System.currentTimeMillis()}",
                cycleYear = nextYear,
                targetDate = "",
                dateLockStatus = if (sourceActivity.track == ActivityTrack.DAY_CAMP) {
                    DateLockStatus.DAY_CAMP_COUNCIL
                } else {
                    DateLockStatus.NEEDS_DATE
                },
                councilSubmittedDate = "",
                registrationUrl = "",
                promoStage = PromoStage.NOT_STARTED,
                checkedInUnits = 0,
                checkedInYouth = 0,
                checkedInAdults = 0,
                budgetIncome = 0.0,
                budgetExpenses = 0.0,
                unitParticipation = emptyMap(),
                safePreflightChecks = emptyList(),
                checklist = aarFixTasks + sourceActivity.checklist.map { it.copy(done = false) },
                runOfShow = carriedRos,
                aarKeep = "",
                aarFix = "",
                aarNotes = "Carried forward from ${sourceActivity.cycleYear}",
                googleCalendarEventId = "",
                deviceCalendarEventId = 0L,
            )
        }

        val finalActivities = if (existingTarget != null) {
            ensuredList.map { if (it.id == existingTarget.id) updatedTarget else it }
        } else {
            ensuredList + updatedTarget
        }

        return state.copy(
            selectedCycleYear = nextYear,
            activities = finalActivities,
        ) to updatedTarget
    }
}
