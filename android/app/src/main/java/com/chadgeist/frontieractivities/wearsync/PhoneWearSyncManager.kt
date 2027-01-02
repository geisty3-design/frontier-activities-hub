package com.chadgeist.frontieractivities.wearsync

import android.content.Context
import android.content.Intent
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.network.AppUpdater
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.V400CommandSuite
import com.chadgeist.frontieractivities.util.V500CommandSuite
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class ConnectedWatchNode(
    val id: String,
    val displayName: String,
    val isNearby: Boolean,
)

data class WatchCommandOutcome(
    val updatedState: ActivitiesHubState,
    val stateChanged: Boolean,
    val paAnnouncementToSpeak: String? = null,
    val phoneToDial: String? = null,
    val requestBluetoothWatchOta: Boolean = false,
    val requestLiveVenueWeatherFetch: Boolean = false,
    val summaryLabel: String = "",
)

object PhoneWearSyncManager {

    const val PATH_WATCH_SNAPSHOT = "/frontier/watch_snapshot"
    const val PATH_WATCH_SNAPSHOT_MSG = "/frontier/snapshot_push"
    const val PATH_WATCH_CMD = "/frontier/cmd"
    const val PATH_PHONE_PING = "/frontier/ping"
    const val PATH_WATCH_OTA_META = "/frontier/ota_meta"
    const val PATH_WATCH_OTA_APK = "/frontier/ota_watch_apk"
    const val ACTION_WATCH_STATE_UPDATED = "com.chadgeist.frontieractivities.ACTION_WATCH_STATE_UPDATED"

    /**
     * Builds a compact, strictly zero-youth-PII wrist snapshot JSON (< 28 KB) for Pixel Watch 4
     * covering Weather Hold, Venue NWS Weather, First Aid Meet clock & standings, Pinewood Derby
     * On-Track/On-Deck heats, Station Rotation Bell period, Unit Gate Check-In & Shelter Roll-Call,
     * Lost & Found (#LF-XX), 2nd-Wed Roundtable, and Speed-Dial.
     */
    fun buildWatchSnapshotJson(
        state: ActivitiesHubState,
        today: LocalDate = LocalDate.now(),
        context: Context? = null,
    ): String {
        val yearActs = state.activities.filter { it.cycleYear == state.selectedCycleYear }
        val rt = V500CommandSuite.computeRoundtableSchedule(today)
        val faStandings = ActivitiesDomainLogic.computeMultiStationStandings(state.firstAidMeet)
        val topPatrol = faStandings.firstOrNull()

        val dc = state.derbyAndCheckIn
        val derbyStandings = V400CommandSuite.computePerfectNDerbyStandings(dc.derbyCars, dc.perfectNHeats)
        val pendingHeats = dc.perfectNHeats.filter { !it.completed }
        val onTrack = pendingHeats.firstOrNull()
        val onDeck = pendingHeats.getOrNull(1)
        val topCar = derbyStandings.firstOrNull()

        val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
        val activeSlot = slots.firstOrNull { it.periodNumber == state.rotationConfig.activePeriodNumber }
            ?: slots.firstOrNull()

        val root = JSONObject()
        root.put("updatedAtEpochMs", state.updatedAtEpochMs)
        root.put("selectedCycleYear", state.selectedCycleYear)
        root.put("districtName", state.profile.districtName)
        root.put("weatherHoldEpochMs", dc.lastWeatherHoldEpochMs)
        root.put("nextRoundtableDate", rt.nextDate.toString())
        root.put("daysUntilRoundtable", rt.daysUntil)
        root.put(
            "eventBoardCode",
            if (state.publicEventBoard.isLive) state.publicEventBoard.boardCode else state.publicEventBoard.boardCode,
        )
        root.put("volunteerBoardCode", state.volunteerShiftBoard.boardCode)
        root.put("vanityBaseUrl", state.vanityBaseUrl)

        root.put("firstAid", JSONObject().apply {
            put("stationName", state.firstAidMeet.stationName)
            put("scenarioTitle", state.firstAidMeet.activeScenarioTitle)
            put("problemDurationSec", state.firstAidMeet.problemDurationSec)
            put("rankedPatrolCount", faStandings.size)
            put(
                "topPatrolSummary",
                if (topPatrol != null) {
                    "#1 ${topPatrol.unitLabel} • ${topPatrol.patrolName} (${topPatrol.cumulativePoints} pts)"
                } else {
                    "No patrols scored yet"
                }
            )
            put("liveRoomCode", if (state.firstAidMeet.liveRoom.isOpen) state.firstAidMeet.liveRoom.roomCode else "")
        })

        root.put("derby", JSONObject().apply {
            put("carsPassed", maxOf(dc.carsPassedInspection, dc.derbyCars.count { it.passedInspection }))
            put("heatsCompleted", dc.perfectNHeats.count { it.completed })
            put("totalHeats", dc.perfectNHeats.size)
            put("onTrackHeatNumber", onTrack?.heatNumber ?: 0)
            put(
                "onTrackLanes",
                when {
                    onTrack != null -> onTrack.lanes.joinToString(" • ") { "L${it.laneNumber} #${it.carNumber}" }
                    dc.perfectNHeats.isNotEmpty() -> "All ${dc.perfectNHeats.size} heats complete"
                    else -> "No Perfect-N heats queued"
                }
            )
            put("onDeckHeatNumber", onDeck?.heatNumber ?: 0)
            put(
                "onDeckCars",
                onDeck?.lanes?.joinToString(", ") { "#${it.carNumber}" }.orEmpty()
            )
            put(
                "leaderSummary",
                if (topCar != null) {
                    "#1 Car #${topCar.carNumber} (${topCar.unitLabel}) • ${topCar.points} pts"
                } else {
                    "Awaiting first heat"
                }
            )
        })

        root.put("rotation", JSONObject().apply {
            put("activePeriodNumber", activeSlot?.periodNumber ?: state.rotationConfig.activePeriodNumber)
            put("totalPeriods", slots.size)
            put("blockMinutes", state.rotationConfig.blockMinutes)
            put("startClock", activeSlot?.startClock ?: state.rotationConfig.startClock)
            put("endClock", activeSlot?.endClock ?: "")
            put("assignments", JSONArray().apply {
                activeSlot?.assignments?.forEach { (grp, st) ->
                    put(JSONObject().put("group", grp).put("station", st))
                }
            })
        })

        root.put("activities", JSONArray().apply {
            val depositByActId = state.gateDeposits.associateBy { it.activityId }
            yearActs.take(20).forEach { act ->
                val env = depositByActId[act.id]
                put(JSONObject().apply {
                    put("id", act.id)
                    put("title", act.title)
                    put("track", act.track)
                    put("targetDate", act.targetDate)
                    put("venue", act.venue)
                    put("dateLockStatus", act.dateLockStatus)
                    put("checkedInYouth", act.checkedInYouth)
                    put("checkedInAdults", act.checkedInAdults)
                    put("walkInYouthCount", env?.walkInYouthCount ?: 0)
                    put("walkInAdultCount", env?.walkInAdultCount ?: 0)
                    put("envelopeDepositDollars", env?.totalEnvelopeDeposit ?: 0.0)
                    put("runOfShow", JSONArray().apply {
                        act.runOfShow.take(16).forEach { blk ->
                            put(JSONObject().apply {
                                put("id", blk.id)
                                put("timeLabel", blk.timeLabel)
                                put("title", blk.title)
                                put("ownerRole", blk.ownerRole)
                                put("done", blk.done)
                            })
                        }
                    })
                })
            }
        })

        val priorityContactIds = listOf(
            "district-executive",
            "hmc-camping-support",
            "hmc-scout-shop-reg",
            "hmc-accounting",
            "hmc-ceo",
            "district-commissioner",
            "frontier-district-chair",
            "district-vc-program",
        )
        val contactsById = state.leadershipContacts.associateBy { it.id }
        root.put("speedDial", JSONArray().apply {
            priorityContactIds.mapNotNull { contactsById[it] }
                .filter { it.phone.isNotBlank() }
                .forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.personName.ifBlank { c.roleTitle })
                        put("role", c.roleTitle)
                        put("displayPhone", c.phone)
                        put("dial", FieldIntents.formatDialablePhone(c.phone))
                    })
                }
        })

        // v7.0.0 Klondike Derby, Active Tactical Dispatch & Gate Arrival summary for Pixel Watch 4
        val klStandings = com.chadgeist.frontieractivities.util.V700CommandSuite
            .computeKlondikeStandings(state.klondikeDerby.patrolRuns)
        val topKl = klStandings.firstOrNull()
        root.put(
            "klondikeSummary",
            if (topKl != null) {
                "#1 ${topKl.unitLabel} • ${topKl.patrolName} (${topKl.totalPoints} pts)"
            } else {
                "No Klondike sleds scored yet"
            }
        )
        root.put("klondikePatrolNames", JSONArray().apply {
            state.klondikeDerby.patrolRuns.take(12).forEach { r ->
                put("${r.unitLabel} • ${r.patrolName}")
            }
        })
        val latestDisp = state.tacticalDispatches.firstOrNull { !it.resolved }
        root.put(
            "latestDispatchSummary",
            if (latestDisp != null) {
                "${com.chadgeist.frontieractivities.util.TacticalDispatchKind.badge(latestDisp.kind)} @ ${latestDisp.zoneLabel} (${latestDisp.timestampLabel})"
            } else {
                "Radio Net Clear • Ch 1 HQ"
            }
        )
        val recentGate = state.unitBoardSubmissions
            .lastOrNull { it.submissionType == "GATE_CHECKIN" }
        root.put(
            "latestGateArrival",
            if (recentGate != null) {
                "${recentGate.unitLabel}: ${recentGate.youthCount}Y / ${recentGate.adultCount}A ✓"
            } else ""
        )

        // v8.0.0 Chair Audio Briefing, Active Gear Loans & Custom Competition summary
        root.put(
            "chairBriefing",
            com.chadgeist.frontieractivities.util.V800CommandSuite.buildChairMorningAudioBriefing(state, today),
        )
        root.put("activeGearLoans", state.gearLoans.count { !it.isReturned })
        val firstComp = state.customCompetitions.firstOrNull()
        val topCompStanding = firstComp?.let {
            com.chadgeist.frontieractivities.util.V800CommandSuite.computeCustomCompetitionStandings(it).firstOrNull()
        }
        root.put(
            "customCompSummary",
            if (firstComp != null && topCompStanding != null) {
                "${firstComp.title}: #1 ${topCompStanding.unitLabel} ${topCompStanding.teamOrDenName} (${topCompStanding.totalPoints} pts)"
            } else if (firstComp != null) {
                "${firstComp.title}: Ready for scoring"
            } else ""
        )

        // v9.0.0 Full Custom Competitions Quick-Judge Deck + Proactive Alerts / Overdue Gear
        root.put("customCompetitions", JSONArray().apply {
            state.customCompetitions.take(6).forEach { comp ->
                put(JSONObject().apply {
                    put("id", comp.id)
                    put("title", comp.title)
                    put("track", comp.track)
                    put("criteria", JSONArray().apply {
                        comp.criteria.take(6).forEach { cr ->
                            put(JSONObject().apply {
                                put("id", cr.id)
                                put("label", cr.label)
                                put("maxPoints", cr.maxPoints)
                            })
                        }
                    })
                    put("entries", JSONArray().apply {
                        comp.entries.take(18).forEach { ent ->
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
        root.put(
            "proactiveAlertCount",
            com.chadgeist.frontieractivities.util.V900CommandSuite.evaluateProactiveAlerts(state, today).size,
        )
        root.put(
            "overdueGearCount",
            state.gearLoans.count { !it.isReturned && it.isOverdue(today) },
        )
        root.put(
            "expiringToteCount",
            com.chadgeist.frontieractivities.util.V1100CommandSuite
                .evaluateGearToteExpirations(state.gearTotes, today)
                .count {
                    it.tone == com.chadgeist.frontieractivities.model.HorizonVerdictTone.URGENT ||
                        it.tone == com.chadgeist.frontieractivities.model.HorizonVerdictTone.WARN
                },
        )
        root.put("shelterRollCalls", JSONArray().apply {
            state.shelterRollCalls.take(32).forEach { rc ->
                put(JSONObject().apply {
                    put("id", rc.id)
                    put("activityId", rc.activityId)
                    put("unitLabel", rc.unitLabel)
                    put("shelterZone", rc.shelterZone)
                    put("accountedFor", rc.accountedFor)
                })
            }
        })
        root.put("derbyPitQueue", JSONArray().apply {
            state.derbyPitQueue
                .filter { it.status != com.chadgeist.frontieractivities.util.DerbyPitStatus.PASSED_INSPECTION }
                .take(24)
                .forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("carNumber", p.carNumber)
                        put("unitLabel", p.unitLabel)
                        put("measuredWeightOz", p.measuredWeightOz)
                        put("status", p.status)
                    })
                }
        })
        val trailStandings = com.chadgeist.frontieractivities.util.V1200CommandSuite
            .computeOrienteeringStandings(state.orienteeringRuns, state.orienteeringConfig)
        root.put("orienteeringRuns", JSONArray().apply {
            trailStandings.take(24).forEach { st ->
                put(JSONObject().apply {
                    put("id", st.run.id)
                    put("waveNumber", st.run.waveNumber)
                    put("unitLabel", st.run.unitLabel)
                    put("patrolOrTeamName", st.run.patrolOrTeamName)
                    put("status", st.status)
                    put("netTimeLabel", com.chadgeist.frontieractivities.util.V1200CommandSuite.formatDurationMmSs(st.netAdjustedSec))
                })
            }
        })
        root.put(
            "pendingCoLeadCount",
            state.coLeadBoard.pendingUpdates.count {
                it.status == com.chadgeist.frontieractivities.util.CoLeadProposalStatus.PENDING
            },
        )
        val outreachRadar = com.chadgeist.frontieractivities.util.V1300CommandSuite
            .computeUnitOutreachRadar(state, today)
        root.put("roundtableUnits", JSONArray().apply {
            outreachRadar.take(24).forEach { row ->
                put(JSONObject().apply {
                    put("unitLabel", row.unitLabel)
                    put("needsPersonalInvite", row.needsPersonalInvite)
                    put("lastTouchDate", row.lastTouchDate)
                })
            }
        })
        root.put("loadManifest", JSONArray().apply {
            state.vehicleLoadManifest.take(24).forEach { lm ->
                put(JSONObject().apply {
                    put("id", lm.id)
                    put("itemName", lm.itemName)
                    put("vehicleZone", lm.vehicleZone)
                    put("loadStage", lm.loadStage)
                })
            }
        })

        // v15.0.0 Venue NWS Weather (for Watch Face Complication, Tile & Camporee AOD),
        // Rotary-Crown Unit Gate Check-In Roster, and Zero-PII Lost & Found (#LF-XX)
        root.put(
            "venueWeather",
            com.chadgeist.frontieractivities.util.V1500CommandSuite.buildWatchVenueWeatherJson(
                context = context,
                state = state,
                today = today,
            ),
        )
        val gateUnits = com.chadgeist.frontieractivities.util.V1500CommandSuite.buildWatchGateUnits(state)
        root.put("gateUnits", JSONArray().apply {
            gateUnits.take(40).forEach { gu ->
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
        root.put("lostAndFoundItems", JSONArray().apply {
            state.lostAndFoundItems.take(16).forEach { lf ->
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
        root.put("parkingStatus", state.parkingTraffic.status)
        root.put(
            "lntPendingCount",
            state.lntCheckouts.count {
                it.status != com.chadgeist.frontieractivities.util.LntCheckoutStatus.PATCHES_RELEASED
            },
        )

        val spring = state.cubSpringDerby
        val springPodium = com.chadgeist.frontieractivities.util.V1820CommandSuite.computeSpringBracketPodium(spring)
        val activeMatch = springPodium.activeMatches.firstOrNull()
        val craftMap = spring.entries.associateBy { it.craftNumber }
        root.put("springBracket", JSONObject().apply {
            put("eventModeLabel", com.chadgeist.frontieractivities.util.SpringEventMode.label(spring.eventMode))
            put("hasActiveMatch", activeMatch != null)
            put("matchNumber", activeMatch?.matchNumber ?: 0)
            put("roundNumber", activeMatch?.roundNumber ?: 0)
            put("bracketSide", activeMatch?.bracketSide.orEmpty())
            put("lane1Craft", activeMatch?.craftA.orEmpty())
            put("lane1Unit", activeMatch?.let { craftMap[it.craftA]?.unitLabel }.orEmpty())
            put("lane2Craft", activeMatch?.craftB.orEmpty())
            put("lane2Unit", activeMatch?.let { craftMap[it.craftB]?.unitLabel }.orEmpty())
            put(
                "leaderSummary",
                springPodium.championEntry?.let {
                    if (springPodium.isTournamentComplete) {
                        "🏆 Champ: ${it.craftNumber} (${it.unitLabel}) ${it.wins}W-${it.losses}L"
                    } else {
                        "Lead: ${it.craftNumber} (${it.unitLabel}) ${it.wins}W-${it.losses}L"
                    }
                } ?: "Add Regatta / Rocket craft on Pixel",
            )
        })

        val orderedFire = state.campfireProgram.sortedBy { it.orderIndex }
        val pendingFire = orderedFire.filter { !it.performedDone }
        val curFire = pendingFire.firstOrNull()
        val nextFire = pendingFire.getOrNull(1)
        root.put("campfireCue", JSONObject().apply {
            put("totalItems", orderedFire.size)
            put("doneCount", orderedFire.count { it.performedDone })
            put("currentId", curFire?.id.orEmpty())
            put("currentTitle", curFire?.title.orEmpty())
            put("currentUnit", curFire?.unitLabel.orEmpty())
            put("currentKind", curFire?.let { com.chadgeist.frontieractivities.util.CampfireItemKind.label(it.itemKind) }.orEmpty())
            put("nextTitle", nextFire?.let { "${if (it.unitLabel.isNotBlank()) "${it.unitLabel}: " else ""}${it.title}" }.orEmpty())
            put("screened", curFire?.screenedApproved ?: true)
        })

        val dcCode = state.dayCampWeekPlan.activeDayCode
        val dcDayPlan = state.dayCampWeekPlan.planFor(dcCode)
        val hydEval = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateHeatIndexHydrationTier(
            state.hydrationBellConfig.observedTempF,
            state.hydrationBellConfig.observedHumidityPct,
        )
        val dcParity = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateDailyDenParity(
            state.dayCampParityLogs,
            dcCode,
        )
        val ncapEval = com.chadgeist.frontieractivities.util.V1830CommandSuite.evaluateNcapReadiness(state.ncapReadiness)
        root.put("dayCampDirector", JSONObject().apply {
            put("activeDayCode", dcCode)
            put("activeDayLabel", com.chadgeist.frontieractivities.util.CampWeekday.shortLabel(dcCode))
            put("dailyTheme", dcDayPlan.dailyTheme)
            put("heatIndexF", hydEval.heatIndexF)
            put("hydrationTierBadge", hydEval.badge)
            put("intervalMinutes", state.hydrationBellConfig.intervalMinutes)
            put("bellsLoggedToday", state.hydrationBellConfig.bellsLoggedToday)
            put("lastBellRangAtLabel", state.hydrationBellConfig.lastBellRangAtLabel)
            put("paritySummaryBadge", dcParity.statusBadge)
            put("allDensAccountedFor", dcParity.allAccountedFor)
            put("ncapReadyPct", ncapEval.pctReady)
        })

        // Wave 5 (v19.0.0): Offline Trail Wayfinder, Multi-Device HQ Room & 25-Pt Dress Rehearsal
        val mapCfg = state.offlineTrailMap
        val activeWp = mapCfg.waypoints.firstOrNull { it.id == mapCfg.activeTargetWaypointId }
            ?: mapCfg.waypoints.firstOrNull()
        val wpBearing = activeWp?.let {
            com.chadgeist.frontieractivities.util.V1900CommandSuite.computeGeodesicBearingAndDistance(
                mapCfg.observerLat,
                mapCfg.observerLon,
                it.lat,
                it.lon,
                mapCfg.magneticDeclinationDeg,
            )
        }
        val focusedForAudit = yearActs.firstOrNull() ?: state.activities.firstOrNull()
        val dressEval = com.chadgeist.frontieractivities.util.V1900CommandSuite
            .runDressRehearsalSimulator(state, focusedForAudit, today)
        val checkedUnitsCount = maxOf(
            dc.unitCheckIns.size,
            gateUnits.count { it.participationStage == "CHECKED_IN" },
        )
        val checkedYouthSum = maxOf(
            dc.unitCheckIns.sumOf { it.youthCount },
            yearActs.sumOf { it.checkedInYouth },
        )
        val laneBias = com.chadgeist.frontieractivities.util.V1940CommandSuite
            .computeTrackLaneBiasDiagnostics(dc.perfectNHeats, state.trackTimerAndBallot.laneBiasThresholdSec)
        val ballotTally = com.chadgeist.frontieractivities.util.V1940CommandSuite
            .tallySpectatorDerbyBallots(state.trackTimerAndBallot.localBallotVotes)
        val leadCraft = ballotTally.craftsmanship.firstOrNull()
        val leadSpirit = ballotTally.scoutSpirit.firstOrNull()
        val leadDesign = ballotTally.design.firstOrNull()
        val ballotSummary = when {
            leadCraft != null -> "🗳️ Craft: Car #${leadCraft.carNumber} (${leadCraft.votes}/${ballotTally.totalVotes} votes)"
            leadSpirit != null -> "🗳️ Spirit: Car #${leadSpirit.carNumber} (${leadSpirit.votes}/${ballotTally.totalVotes} votes)"
            leadDesign != null -> "🗳️ Design: Car #${leadDesign.carNumber} (${leadDesign.votes}/${ballotTally.totalVotes} votes)"
            else -> "🗳️ Ballot Ready (${ballotTally.totalVotes} votes)"
        }
        root.put("v19Command", JSONObject().apply {
            put("wayfinderTargetName", activeWp?.name.orEmpty())
            put("wayfinderSummary", wpBearing?.summaryLabel.orEmpty())
            put("wayfinderMagneticDeg", wpBearing?.magneticBearingDeg ?: 0)
            put("wayfinderCardinal", wpBearing?.cardinalDirection.orEmpty())
            put("wayfinderYards", wpBearing?.distanceYards ?: 0)
            put("waypointCount", mapCfg.waypoints.size)
            put("hqRoomCode", state.hqCommandRoom.roomCode)
            put("hqRoomLive", state.hqCommandRoom.isLive)
            put("hqPeerCount", state.hqCommandRoom.connectedPeerCount)
            put("hqLatestPulse", state.hqCommandRoom.recentPulses.firstOrNull()?.summary.orEmpty())
            put("dressRehearsalScorePct", dressEval.readinessScorePct)
            put("dressRehearsalVerdict", dressEval.verdict)
            put("checkedInUnitCount", checkedUnitsCount)
            put("checkedInYouthTotal", checkedYouthSum)
            put("livePillActive", state.liveCommandPill.isActive)
            put("laneBiasBadge", laneBias.overallBadge)
            put("laneBiasNeedsAttention", laneBias.flaggedSlowLanesCount > 0)
            put("ballotSummary", ballotSummary)
            put("tactileSignatureCode", state.accessibilityAndCockpit.lastTactileSignatureCode)
            put("tactileFiredEpochMs", state.accessibilityAndCockpit.lastTactileFiredEpochMs)
            put("largePrint14pt", state.accessibilityAndCockpit.largePrintPdfEnabled)
        })

        // Wave 10 (v20.0.0): Full-Weekend Autonomous Event-Director Cache, Council Federation & SHA-256 Checkpoints
        val fedSplit = com.chadgeist.frontieractivities.util.V2000CommandSuite
            .computeFederationJointSplit(state.councilFederation)
        val firstEap = state.eapCards.firstOrNull()
        val eapSummary = if (firstEap != null) {
            "Shelter: ${firstEap.severeWeatherShelterZone.take(28)} • Ch 3 Med"
        } else {
            "Shelter: Main Dining Hall / Gym • Ch 3 Med"
        }
        root.put("v20Autonomous", JSONObject().apply {
            put("autonomousLocked", state.councilFederation.watchWeekendAutonomousLocked)
            put("warRoomEnabled", state.councilFederation.warRoomDualPaneEnabled)
            put("federationSummary", fedSplit.cupLeaderBadge)
            put("portalSlug", if (state.councilFederation.portalPublished) state.councilFederation.portalSlug else "")
            put("eapSummary", eapSummary)
            put("cachedRosBlockCount", yearActs.sumOf { it.runOfShow.size })
            put("cachedUnitCount", gateUnits.size)
            put("checkpointCount", state.rollingCheckpoints.size)
        })

        // Wave 11 (v21.1.0): RATA Range Officer Relay Timer & Ceasefire Haptic Lock
        val rata = state.rataRangeCommand
        val rataSpec = com.chadgeist.frontieractivities.util.RataDiscipline.specFor(rata.activeDiscipline)
        val rataEval = com.chadgeist.frontieractivities.util.V2110CommandSuite.evaluateRataRatio(rata)
        val onLineSlot = rata.relays.firstOrNull { it.status == "ON_LINE" }
        val onLineSummary = onLineSlot?.let { "Relay #${it.relayNumber}: ${it.unitLabel} (${it.benchAssignment})" }
            ?: com.chadgeist.frontieractivities.util.RataLineStatus.label(rata.lineStatus)
        root.put("v21Rata", JSONObject().apply {
            put("disciplineLabel", rataSpec.label)
            put("lineStatus", rata.lineStatus)
            put("ratioBadge", rataEval.badge)
            put("activeRelayNumber", rata.activeRelayNumber)
            put("relayDurationMinutes", rata.relayDurationMinutes)
            put("relayEndEpochMs", rata.relayEndEpochMs)
            put("onLineUnitSummary", onLineSummary)
        })

        return root.toString()
    }

    /**
     * Pure deterministic reducer for incoming Pixel Watch 4 wrist commands.
     */
    fun applyWatchCommandToState(
        state: ActivitiesHubState,
        rawCommandJson: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): WatchCommandOutcome {
        val obj = runCatching { JSONObject(rawCommandJson) }.getOrElse {
            return WatchCommandOutcome(state, stateChanged = false)
        }
        return when (obj.optString("action", "")) {
            "REQUEST_SYNC" -> WatchCommandOutcome(
                updatedState = state,
                stateChanged = false,
                summaryLabel = "Synced with Pixel Watch 4",
            )

            "TRIGGER_RATA_CEASEFIRE_HOLD" -> {
                val holdActive = if (obj.has("hold")) {
                    obj.optBoolean("hold", true)
                } else {
                    state.rataRangeCommand.lineStatus != com.chadgeist.frontieractivities.util.RataLineStatus.CEASEFIRE_HOLD
                }
                val nextStatus = if (holdActive) {
                    com.chadgeist.frontieractivities.util.RataLineStatus.CEASEFIRE_HOLD
                } else {
                    com.chadgeist.frontieractivities.util.RataLineStatus.COLD_SAFE
                }
                val nextRata = state.rataRangeCommand.copy(
                    lineStatus = nextStatus,
                    relayEndEpochMs = 0L,
                )
                WatchCommandOutcome(
                    updatedState = state.copy(rataRangeCommand = nextRata),
                    stateChanged = true,
                    summaryLabel = if (holdActive) "RATA CEASEFIRE HOLD triggered from Watch 4"
                    else "RATA Ceasefire cleared -> Cold Line",
                )
            }

            "TOGGLE_RATA_RELAY_TIMER" -> {
                val cur = state.rataRangeCommand
                val isRunning = cur.relayEndEpochMs > nowEpochMs
                val nextRata = if (isRunning) {
                    cur.copy(
                        relayEndEpochMs = 0L,
                        lineStatus = com.chadgeist.frontieractivities.util.RataLineStatus.COLD_SAFE,
                    )
                } else {
                    cur.copy(
                        relayEndEpochMs = nowEpochMs + cur.relayDurationMinutes * 60_000L,
                        lineStatus = com.chadgeist.frontieractivities.util.RataLineStatus.HOT_FIRING,
                    )
                }
                WatchCommandOutcome(
                    updatedState = state.copy(rataRangeCommand = nextRata),
                    stateChanged = true,
                    summaryLabel = if (isRunning) "Stopped RATA Relay #${cur.activeRelayNumber} -> Cold Line"
                    else "Started ${cur.relayDurationMinutes}m RATA Relay #${cur.activeRelayNumber}",
                )
            }

            "ADVANCE_RATA_RELAY" -> {
                val nextRata = com.chadgeist.frontieractivities.util.V2110CommandSuite
                    .advanceToNextRelay(state.rataRangeCommand.copy(relayEndEpochMs = 0L))
                WatchCommandOutcome(
                    updatedState = state.copy(rataRangeCommand = nextRata),
                    stateChanged = true,
                    summaryLabel = "Advanced RATA Range to Relay #${nextRata.activeRelayNumber}",
                )
            }

            "TOGGLE_WATCH_WEEKEND_AUTONOMOUS" -> {
                val targetLock = if (obj.has("locked")) {
                    obj.optBoolean("locked", !state.councilFederation.watchWeekendAutonomousLocked)
                } else {
                    !state.councilFederation.watchWeekendAutonomousLocked
                }
                val nextFed = state.councilFederation.copy(watchWeekendAutonomousLocked = targetLock)
                val nextCheckpoints = if (targetLock) {
                    com.chadgeist.frontieractivities.util.V2000CommandSuite.recordRollingCheckpoint(
                        state = state.copy(councilFederation = nextFed),
                        label = "Watch 4 Weekend Autonomous Lock",
                    )
                } else state.rollingCheckpoints
                val updated = state.copy(
                    councilFederation = nextFed,
                    rollingCheckpoints = nextCheckpoints,
                )
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    summaryLabel = if (targetLock) "Locked Watch 4 Full-Weekend Autonomous Cache ✓"
                    else "Unlocked Watch 4 Weekend Cache",
                )
            }

            "SAVE_WRIST_CHECKPOINT" -> {
                val label = obj.optString("label", "Pixel Watch 4 Field Checkpoint").trim()
                    .ifBlank { "Pixel Watch 4 Field Checkpoint" }
                val nextRing = com.chadgeist.frontieractivities.util.V2000CommandSuite
                    .recordRollingCheckpoint(state, label)
                WatchCommandOutcome(
                    updatedState = state.copy(rollingCheckpoints = nextRing),
                    stateChanged = true,
                    summaryLabel = "Saved SHA-256 Checkpoint from Watch 4 (${nextRing.size}/10) ✓",
                )
            }

            "TRIGGER_WEATHER_HOLD" -> {
                val focused = state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
                    ?: state.activities.firstOrNull()
                val syncedRoll = com.chadgeist.frontieractivities.util.V1100CommandSuite
                    .syncShelterRollCallFromEventUnits(state, focused)
                val updated = state.copy(
                    derbyAndCheckIn = state.derbyAndCheckIn.copy(lastWeatherHoldEpochMs = nowEpochMs),
                    shelterRollCalls = syncedRoll,
                )
                val pa = if (obj.optBoolean("speakPa", false)) {
                    V500CommandSuite.buildWeatherHoldPaAnnouncement()
                } else null
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    paAnnouncementToSpeak = pa,
                    summaryLabel = "30m Weather Hold & Shelter Roll-Call triggered from Pixel Watch 4",
                )
            }

            "CLEAR_WEATHER_HOLD" -> {
                val updated = state.copy(
                    derbyAndCheckIn = state.derbyAndCheckIn.copy(lastWeatherHoldEpochMs = 0L)
                )
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    summaryLabel = "Cleared 30m Weather Hold from Pixel Watch 4",
                )
            }

            "TRIGGER_WRIST_TACTILE_SIGNATURE" -> {
                val sigCode = obj.optString("signatureCode", "TWO_MIN_WARNING").trim().ifBlank { "TWO_MIN_WARNING" }
                val sigLabel = com.chadgeist.frontieractivities.util.V1940CommandSuite
                    .WATCH4_TACTILE_SIGNATURES.firstOrNull { it.code == sigCode }?.label ?: sigCode
                val nextAcc = state.accessibilityAndCockpit.copy(
                    lastTactileSignatureCode = sigCode,
                    lastTactileFiredEpochMs = nowEpochMs,
                )
                WatchCommandOutcome(
                    updatedState = state.copy(accessibilityAndCockpit = nextAcc),
                    stateChanged = true,
                    summaryLabel = "Watch 4 Tactile Signature: $sigLabel",
                )
            }

            "SPEAK_PA" -> {
                val paKind = obj.optString("paKind", "DERBY_HEAT")
                val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
                val activeSlot = slots.firstOrNull { it.periodNumber == state.rotationConfig.activePeriodNumber }
                    ?: slots.firstOrNull()
                val text = when (paKind) {
                    "OPENING_FLAGS",
                    "PASSING_BELL_5M",
                    "LUNCH_WAVE",
                    "SCALE_CLOSING_15M",
                    "WEATHER_HOLD_30M",
                    "LNT_PATCH_PICKUP" -> com.chadgeist.frontieractivities.util.V1940CommandSuite.buildPaSoundboardScript(paKind)
                    "CHAIR_BRIEFING" -> com.chadgeist.frontieractivities.util.V800CommandSuite.buildChairMorningAudioBriefing(state)
                    "WEATHER_HOLD" -> V500CommandSuite.buildWeatherHoldPaAnnouncement()
                    "SHELTER_ROLL_CALL" -> {
                        val missing = state.shelterRollCalls.filter { !it.accountedFor }.map { it.unitLabel }
                        if (state.shelterRollCalls.isEmpty()) {
                            "Attention Frontier Unit Leaders: report unit headcount to HQ Shelter Roll-Call on Channel 1."
                        } else if (missing.isEmpty()) {
                            "Frontier Shelter Roll-Call all clear! All ${state.shelterRollCalls.size} units are accounted for."
                        } else {
                            "Attention Unit Leaders: Shelter Roll-Call awaiting confirmation from ${missing.joinToString(", ")}."
                        }
                    }
                    "DERBY_PIT_REWEIGH" -> {
                        val readyCars = state.derbyPitQueue
                            .filter { it.status == com.chadgeist.frontieractivities.util.DerbyPitStatus.READY_FOR_REWEIGH }
                            .map { "Car ${it.carNumber}" }
                        if (readyCars.isEmpty()) {
                            "Attention Pinewood Derby Pit Table: official 5-ounce re-weigh scale is open."
                        } else {
                            "Attention Pinewood Derby Pit Table! ${readyCars.joinToString(", ")}, report to the 5-ounce inspection scale for re-weigh."
                        }
                    }
                    "FIRST_AID_START" -> V500CommandSuite.buildFirstAidPaAnnouncement(
                        state.firstAidMeet.stationName,
                        state.firstAidMeet.activeScenarioTitle,
                        state.firstAidMeet.problemDurationSec,
                    )
                    "FIRST_AID_2MIN" -> V500CommandSuite.buildFirstAidPaAnnouncement(
                        state.firstAidMeet.stationName,
                        state.firstAidMeet.activeScenarioTitle,
                        120,
                    )
                    "FIRST_AID_END" -> V500CommandSuite.buildFirstAidPaAnnouncement(
                        state.firstAidMeet.stationName,
                        state.firstAidMeet.activeScenarioTitle,
                        0,
                    )
                    "ROTATION_BELL" -> V500CommandSuite.buildRotationBellPaAnnouncement(activeSlot)
                    else -> V500CommandSuite.buildDerbyHeatPaAnnouncement(state.derbyAndCheckIn.perfectNHeats)
                }
                WatchCommandOutcome(
                    updatedState = state,
                    stateChanged = false,
                    paAnnouncementToSpeak = text,
                    summaryLabel = "Bluetooth PA voice announcement ($paKind) triggered from Pixel Watch 4",
                )
            }

            "ADD_VOICE_MEMO" -> {
                val transcript = obj.optString("transcript", "").trim()
                if (transcript.isBlank()) {
                    return WatchCommandOutcome(state, stateChanged = false)
                }
                val bucket = obj.optString(
                    "bucket",
                    com.chadgeist.frontieractivities.util.VoiceMemoBucket.ACTION_ITEM,
                )
                val orgSection = obj.optString("orgSection", "FRONTIER_DISTRICT")
                val (nextState, summary) = com.chadgeist.frontieractivities.util.V800CommandSuite.fileVoiceFieldMemoIntoState(
                    state = state,
                    transcript = transcript,
                    targetBucket = bucket,
                    orgSection = orgSection,
                    sourceDevice = "PIXEL_WATCH_4",
                )
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = nextState != state,
                    summaryLabel = summary,
                )
            }

            "ADVANCE_ROTATION_PERIOD" -> {
                val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
                if (slots.isEmpty()) return WatchCommandOutcome(state, stateChanged = false)
                val nextP = (state.rotationConfig.activePeriodNumber % slots.size) + 1
                val updatedCfg = state.rotationConfig.copy(activePeriodNumber = nextP)
                val updatedPill = if (state.liveCommandPill.isActive) {
                    state.liveCommandPill.copy(
                        headlineLabel = "Period $nextP/${slots.size} Active",
                        startedEpochMs = nowEpochMs,
                    )
                } else state.liveCommandPill
                val updated = state.copy(rotationConfig = updatedCfg, liveCommandPill = updatedPill)
                val nextSlot = slots.firstOrNull { it.periodNumber == nextP }
                val pa = if (obj.optBoolean("speakPa", false)) {
                    V500CommandSuite.buildRotationBellPaAnnouncement(nextSlot)
                } else null
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    paAnnouncementToSpeak = pa,
                    summaryLabel = "Advanced to Period $nextP from Pixel Watch 4",
                )
            }

            "CYCLE_WAYFINDER_TARGET" -> {
                val wps = state.offlineTrailMap.waypoints
                if (wps.isEmpty()) return WatchCommandOutcome(state, stateChanged = false)
                val curIdx = wps.indexOfFirst { it.id == state.offlineTrailMap.activeTargetWaypointId }
                val nextWp = wps[(curIdx + 1).mod(wps.size)]
                val updated = state.copy(
                    offlineTrailMap = state.offlineTrailMap.copy(activeTargetWaypointId = nextWp.id),
                )
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    summaryLabel = "Watch 4 Wayfinder → ${nextWp.name}",
                )
            }

            "BROADCAST_HQ_WRIST_PULSE" -> {
                val summary = obj.optString("summary", "Wrist HQ Check-In All Clear").trim()
                val cfg = state.hqCommandRoom.let {
                    if (it.roomCode.isBlank()) {
                        it.copy(
                            roomCode = com.chadgeist.frontieractivities.util.V1900CommandSuite.generateHqRoomCode(),
                            roomPin = it.roomPin.ifBlank { com.chadgeist.frontieractivities.util.V1900CommandSuite.generateHqRoomPin() },
                            isLive = true,
                        )
                    } else it.copy(isLive = true)
                }
                val pulse = com.chadgeist.frontieractivities.util.V1900CommandSuite.createHqPulse(
                    config = cfg.copy(myDeviceLabel = "Pixel Watch 4"),
                    pulseKind = obj.optString("pulseKind", "HEARTBEAT"),
                    summary = summary,
                    nowEpochMs = nowEpochMs,
                )
                val updated = com.chadgeist.frontieractivities.util.V1900CommandSuite.applyHqRoomPulseToState(
                    state.copy(hqCommandRoom = cfg),
                    pulse,
                )
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    summaryLabel = "HQ Room (${cfg.roomCode}): $summary",
                )
            }

            "SET_FIRST_AID_DURATION" -> {
                val sec = obj.optInt("durationSec", 720).coerceIn(300, 1800)
                val updated = state.copy(
                    firstAidMeet = state.firstAidMeet.copy(problemDurationSec = sec)
                )
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    summaryLabel = "Updated First Aid duration to ${sec / 60}m",
                )
            }

            "COMPLETE_ACTIVE_DERBY_HEAT" -> {
                val heats = state.derbyAndCheckIn.perfectNHeats
                val active = heats.firstOrNull { !it.completed }
                    ?: return WatchCommandOutcome(state, stateChanged = false)
                val updatedHeats = heats.map { h ->
                    if (h.heatNumber == active.heatNumber) {
                        val filledLanes = if (h.lanes.all { it.finishPlace == 0 }) {
                            h.lanes.map { ln -> ln.copy(finishPlace = ln.laneNumber) }
                        } else h.lanes
                        h.copy(lanes = filledLanes, completed = true)
                    } else h
                }
                val doneCount = updatedHeats.count { it.completed }
                val nextHeat = updatedHeats.firstOrNull { !it.completed }
                val updated = state.copy(
                    derbyAndCheckIn = state.derbyAndCheckIn.copy(
                        perfectNHeats = updatedHeats,
                        heatsCompleted = doneCount,
                        currentHeatLabel = nextHeat?.let { "Perfect-N Heat #${it.heatNumber}" } ?: "Championship Complete",
                    )
                )
                val pa = if (obj.optBoolean("speakPa", false)) {
                    V500CommandSuite.buildDerbyHeatPaAnnouncement(updatedHeats)
                } else null
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    paAnnouncementToSpeak = pa,
                    summaryLabel = "Completed Heat #${active.heatNumber} from Pixel Watch 4",
                )
            }

            "ADJUST_HEADCOUNT" -> {
                val targetId = obj.optString("activityId", "")
                val youthDelta = obj.optInt("youthDelta", 0)
                val adultDelta = obj.optInt("adultDelta", 0)
                val target = state.activities.firstOrNull { it.id == targetId }
                    ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
                    ?: return WatchCommandOutcome(state, stateChanged = false)
                val updatedActs = state.activities.map { a ->
                    if (a.id == target.id) {
                        a.copy(
                            checkedInYouth = (a.checkedInYouth + youthDelta).coerceAtLeast(0),
                            checkedInAdults = (a.checkedInAdults + adultDelta).coerceAtLeast(0),
                        )
                    } else a
                }
                WatchCommandOutcome(
                    updatedState = state.copy(activities = updatedActs),
                    stateChanged = true,
                    summaryLabel = "Updated ${target.title} gate headcount from Pixel Watch 4",
                )
            }

            "DIAL_ON_PHONE" -> {
                val phone = obj.optString("phone", "").trim()
                WatchCommandOutcome(
                    updatedState = state,
                    stateChanged = false,
                    phoneToDial = phone.takeIf { it.isNotBlank() },
                    summaryLabel = "Opening dialer from Pixel Watch 4",
                )
            }

            "SEND_TACTICAL_DISPATCH" -> {
                val kind = obj.optString("kind", com.chadgeist.frontieractivities.util.TacticalDispatchKind.TRACK_READY)
                val zone = obj.optString("zone", "Wrist HQ").trim().ifBlank { "Wrist HQ" }
                val speakPa = obj.optBoolean("speakPa", false)
                val alert = com.chadgeist.frontieractivities.util.V700CommandSuite.createTacticalDispatch(
                    kind = kind,
                    zoneLabel = zone,
                    nowEpochMs = nowEpochMs,
                )
                val updatedList = (listOf(alert) + state.tacticalDispatches).take(30)
                WatchCommandOutcome(
                    updatedState = state.copy(tacticalDispatches = updatedList),
                    stateChanged = true,
                    paAnnouncementToSpeak = if (speakPa) alert.message else null,
                    summaryLabel = "${com.chadgeist.frontieractivities.util.TacticalDispatchKind.badge(kind)} @ $zone",
                )
            }

            "LOG_KLONDIKE_SPRINT" -> {
                val elapsedSec = obj.optInt("elapsedSec", 0).coerceAtLeast(1)
                val patrolLabel = obj.optString("patrolLabel", "").trim()
                val existingRuns = state.klondikeDerby.patrolRuns
                val updatedRuns = if (existingRuns.isNotEmpty()) {
                    val targetRun = existingRuns.firstOrNull {
                        patrolLabel.isNotBlank() && "${it.unitLabel} • ${it.patrolName}".equals(patrolLabel, ignoreCase = true)
                    } ?: existingRuns.firstOrNull { it.sledRaceElapsedSec == 0 } ?: existingRuns.first()
                    existingRuns.map { r ->
                        if (r.id == targetRun.id) r.copy(sledRaceElapsedSec = elapsedSec) else r
                    }
                } else {
                    val unitPart = patrolLabel.substringBefore("•", "BSA Unit").trim().ifBlank { "BSA Unit" }
                    val patrolPart = patrolLabel.substringAfter("•", "Trail Patrol").trim().ifBlank { "Trail Patrol" }
                    listOf(
                        com.chadgeist.frontieractivities.util.KlondikePatrolRun(
                            id = "kl-$nowEpochMs",
                            unitLabel = unitPart,
                            patrolName = patrolPart,
                            sledRaceElapsedSec = elapsedSec,
                        )
                    )
                }
                val mmSs = com.chadgeist.frontieractivities.util.V700CommandSuite.formatElapsedMmSs(elapsedSec)
                WatchCommandOutcome(
                    updatedState = state.copy(
                        klondikeDerby = state.klondikeDerby.copy(patrolRuns = updatedRuns)
                    ),
                    stateChanged = true,
                    summaryLabel = "Logged Klondike Sled Sprint ($mmSs) from Pixel Watch 4",
                )
            }

            "TOGGLE_RUN_OF_SHOW_BLOCK" -> {
                val activityId = obj.optString("activityId", "")
                val blockId = obj.optString("blockId", "")
                if (activityId.isBlank() || blockId.isBlank()) {
                    return WatchCommandOutcome(state, stateChanged = false)
                }
                var toggledLabel = ""
                var changed = false
                val updatedActs = state.activities.map { act ->
                    if (act.id != activityId) return@map act
                    val nextRos = act.runOfShow.map { blk ->
                        if (blk.id == blockId) {
                            val nextDone = if (obj.has("done")) obj.optBoolean("done", !blk.done) else !blk.done
                            changed = true
                            toggledLabel = "${blk.timeLabel} ${blk.title} → ${if (nextDone) "Done ✓" else "Pending"}".trim()
                            blk.copy(done = nextDone)
                        } else blk
                    }
                    act.copy(runOfShow = nextRos)
                }
                WatchCommandOutcome(
                    updatedState = if (changed) state.copy(activities = updatedActs) else state,
                    stateChanged = changed,
                    summaryLabel = if (changed) "Run-of-Show: $toggledLabel (Watch 4)" else "",
                )
            }

            "SCORE_CUSTOM_COMP_ENTRY" -> {
                val compId = obj.optString("compId", "")
                val entryId = obj.optString("entryId", "")
                val scoresObj = obj.optJSONObject("scores") ?: return WatchCommandOutcome(state, stateChanged = false)
                val targetComp = state.customCompetitions.firstOrNull { it.id == compId }
                    ?: state.customCompetitions.firstOrNull()
                    ?: return WatchCommandOutcome(state, stateChanged = false)

                val incomingMap = mutableMapOf<String, Int>()
                targetComp.criteria.forEach { cr ->
                    if (scoresObj.has(cr.id)) {
                        incomingMap[cr.id] = scoresObj.optInt(cr.id, 0).coerceIn(0, cr.maxPoints.coerceAtLeast(1))
                    }
                }
                if (incomingMap.isEmpty()) return WatchCommandOutcome(state, stateChanged = false)

                val unitLbl = obj.optString("unitLabel", "").trim().ifBlank { "Unit" }
                val teamLbl = obj.optString("teamOrDenName", "").trim().ifBlank { "Patrol" }
                var matchedSummary = ""

                val nextEntries = if (targetComp.entries.any { it.id == entryId }) {
                    targetComp.entries.map { ent ->
                        if (ent.id == entryId) {
                            val merged = ent.scoresByCriterionId + incomingMap
                            matchedSummary = "${ent.unitLabel} • ${ent.teamOrDenName} (${merged.values.sum()} pts)"
                            ent.copy(scoresByCriterionId = merged)
                        } else ent
                    }
                } else {
                    val created = com.chadgeist.frontieractivities.util.CustomCompEntry(
                        id = entryId.ifBlank { "ce-watch-$nowEpochMs" },
                        unitLabel = unitLbl,
                        teamOrDenName = teamLbl,
                        scoresByCriterionId = incomingMap,
                    )
                    matchedSummary = "${created.unitLabel} • ${created.teamOrDenName} (${incomingMap.values.sum()} pts)"
                    targetComp.entries + created
                }

                val nextComps = state.customCompetitions.map { c ->
                    if (c.id == targetComp.id) c.copy(entries = nextEntries) else c
                }
                WatchCommandOutcome(
                    updatedState = state.copy(customCompetitions = nextComps),
                    stateChanged = true,
                    summaryLabel = "Scored ${targetComp.title}: $matchedSummary (Watch 4)",
                )
            }

            "ADJUST_WALK_IN_TALLY" -> {
                val actId = obj.optString("activityId", "")
                val yDelta = obj.optInt("youthDelta", 0)
                val aDelta = obj.optInt("adultDelta", 0)
                val (nextState, msg) = com.chadgeist.frontieractivities.util.V1000CommandSuite
                    .applyWristWalkInDelta(state, actId, yDelta, aDelta)
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = nextState != state,
                    summaryLabel = "$msg (Watch 4)",
                )
            }

            "SYNC_SHELTER_UNITS" -> {
                val actId = obj.optString("activityId", "")
                val targetAct = state.activities.firstOrNull { it.id == actId }
                    ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
                    ?: state.activities.firstOrNull()
                val synced = com.chadgeist.frontieractivities.util.V1100CommandSuite
                    .syncShelterRollCallFromEventUnits(state, targetAct)
                WatchCommandOutcome(
                    updatedState = state.copy(shelterRollCalls = synced),
                    stateChanged = synced != state.shelterRollCalls,
                    summaryLabel = "Synced ${synced.size} unit(s) into Shelter Roll-Call (Watch 4)",
                )
            }

            "TOGGLE_SHELTER_UNIT" -> {
                val entryId = obj.optString("entryId", "")
                val unitLabel = obj.optString("unitLabel", "").trim()
                val accounted = obj.optBoolean("accountedFor", true)
                val stamp = if (accounted) {
                    java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
                } else ""
                val matched = state.shelterRollCalls.any {
                    (entryId.isNotBlank() && it.id == entryId) ||
                        (unitLabel.isNotBlank() && it.unitLabel.equals(unitLabel, ignoreCase = true))
                }
                val nextRoll = if (matched) {
                    state.shelterRollCalls.map { rc ->
                        if ((entryId.isNotBlank() && rc.id == entryId) ||
                            (unitLabel.isNotBlank() && rc.unitLabel.equals(unitLabel, ignoreCase = true))
                        ) {
                            rc.copy(accountedFor = accounted, checkedAtLabel = stamp)
                        } else rc
                    }
                } else if (unitLabel.isNotBlank()) {
                    state.shelterRollCalls + com.chadgeist.frontieractivities.util.ShelterAccountabilityEntry(
                        id = entryId.ifBlank { "shrc-watch-$nowEpochMs" },
                        activityId = obj.optString("activityId", ""),
                        unitLabel = unitLabel,
                        accountedFor = accounted,
                        checkedAtLabel = stamp,
                    )
                } else {
                    state.shelterRollCalls
                }
                WatchCommandOutcome(
                    updatedState = state.copy(shelterRollCalls = nextRoll),
                    stateChanged = nextRoll != state.shelterRollCalls,
                    summaryLabel = "${unitLabel.ifBlank { "Unit" }} Shelter Roll-Call: ${if (accounted) "Accounted ✓" else "Awaiting"} (Watch 4)",
                )
            }

            "ADVANCE_DERBY_PIT_CAR" -> {
                val carNum = obj.optString("carNumber", "").trim()
                val requestedStatus = obj.optString("nextStatus", "")
                val existing = state.derbyPitQueue.firstOrNull {
                    it.carNumber.equals(carNum, ignoreCase = true)
                } ?: return WatchCommandOutcome(state, stateChanged = false)
                val nextStatus = requestedStatus.ifBlank {
                    com.chadgeist.frontieractivities.util.DerbyPitStatus.next(existing.status)
                }
                val updatedItem = existing.copy(
                    status = nextStatus,
                    measuredWeightOz = if (nextStatus == com.chadgeist.frontieractivities.util.DerbyPitStatus.PASSED_INSPECTION) {
                        existing.measuredWeightOz.coerceAtMost(5.00)
                    } else existing.measuredWeightOz,
                    updatedAtLabel = "",
                    updatedAtEpochMs = nowEpochMs,
                )
                val nextState = com.chadgeist.frontieractivities.util.V1200CommandSuite
                    .upsertDerbyPitRepairItem(state, updatedItem, nowEpochMs)
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = nextState != state,
                    summaryLabel = "Car #$carNum -> ${com.chadgeist.frontieractivities.util.DerbyPitStatus.label(nextStatus)} (Watch 4)",
                )
            }

            "START_NEXT_TRAIL_WAVE" -> {
                val nextStaged = state.orienteeringRuns
                    .filter { it.status == com.chadgeist.frontieractivities.util.OrienteeringRunStatus.STAGED }
                    .minByOrNull { it.waveNumber }
                    ?: return WatchCommandOutcome(state, stateChanged = false)
                val updatedRuns = state.orienteeringRuns.map {
                    if (it.id == nextStaged.id) {
                        it.copy(startEpochMs = nowEpochMs, updatedAtEpochMs = nowEpochMs)
                    } else it
                }
                WatchCommandOutcome(
                    updatedState = state.copy(orienteeringRuns = updatedRuns),
                    stateChanged = true,
                    summaryLabel = "Launched Wave #${nextStaged.waveNumber} (${nextStaged.unitLabel}) from Watch 4 🚀",
                )
            }

            "FINISH_TRAIL_RUN" -> {
                val runId = obj.optString("runId", "").trim()
                val target = state.orienteeringRuns.firstOrNull {
                    it.id == runId && it.status == com.chadgeist.frontieractivities.util.OrienteeringRunStatus.ON_TRAIL
                } ?: state.orienteeringRuns.firstOrNull {
                    it.status == com.chadgeist.frontieractivities.util.OrienteeringRunStatus.ON_TRAIL
                } ?: return WatchCommandOutcome(state, stateChanged = false)
                val finishMs = maxOf(nowEpochMs, target.startEpochMs + 1000L)
                val updatedRuns = state.orienteeringRuns.map {
                    if (it.id == target.id) {
                        it.copy(finishEpochMs = finishMs, updatedAtEpochMs = finishMs)
                    } else it
                }
                WatchCommandOutcome(
                    updatedState = state.copy(orienteeringRuns = updatedRuns),
                    stateChanged = true,
                    summaryLabel = "Stamped Finish for ${target.unitLabel} ${target.patrolOrTeamName} (Watch 4) 🏁",
                )
            }

            "ROUNDTABLE_UNIT_CHECKIN" -> {
                val unitLabel = obj.optString("unitLabel", "").trim()
                if (unitLabel.isBlank()) {
                    return WatchCommandOutcome(state, stateChanged = false)
                }
                val entry = com.chadgeist.frontieractivities.util.UnitOutreachTouchpoint(
                    id = "uot-watch-$nowEpochMs",
                    unitLabel = unitLabel,
                    channel = com.chadgeist.frontieractivities.util.OutreachTouchChannel.ROUNDTABLE,
                    outcome = com.chadgeist.frontieractivities.util.OutreachTouchOutcome.CHECKED_IN_RT,
                    loggedDate = LocalDate.now().toString(),
                    notes = "Checked in at 2nd-Wed Roundtable via Pixel Watch 4",
                )
                WatchCommandOutcome(
                    updatedState = state.copy(unitOutreachLogs = listOf(entry) + state.unitOutreachLogs),
                    stateChanged = true,
                    summaryLabel = "Logged $unitLabel Checked In @ Roundtable (Watch 4) ✓",
                )
            }

            "SYNC_TOTES_TO_LOAD_PLAN" -> {
                val (nextState, added) = com.chadgeist.frontieractivities.util.V1400CommandSuite
                    .syncGearTotesIntoLoadManifest(state)
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = added > 0,
                    summaryLabel = if (added > 0) "Synced $added tote(s) into Trailer Load-Plan (Watch 4)" else "Trailer Load-Plan already synced",
                )
            }

            "CYCLE_LOAD_MANIFEST_ITEM" -> {
                val itemId = obj.optString("itemId", "").trim()
                if (itemId.isBlank()) {
                    return WatchCommandOutcome(state, stateChanged = false)
                }
                val stepped = com.chadgeist.frontieractivities.util.V1400CommandSuite
                    .advanceLoadItemStage(state, itemId)
                    ?: return WatchCommandOutcome(state, stateChanged = false)
                val (nextState, item) = stepped
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = true,
                    summaryLabel = "${item.itemName} → ${com.chadgeist.frontieractivities.util.VehicleLoadStage.label(item.loadStage)} (Watch 4)",
                )
            }

            "UNIT_GATE_CHECKIN" -> {
                val actId = obj.optString("activityId", "").trim()
                val unitId = obj.optString("unitId", "").trim()
                val unitLabel = obj.optString("unitLabel", "").trim()
                val arrived = obj.optBoolean("arrived", true)
                val youthDelta = obj.optInt("youthDelta", 0)
                val adultDelta = obj.optInt("adultDelta", 0)
                val (nextState, msg) = com.chadgeist.frontieractivities.util.V1500CommandSuite
                    .applyWristUnitGateCheckIn(
                        state = state,
                        activityId = actId,
                        unitId = unitId,
                        unitLabel = unitLabel,
                        arrived = arrived,
                        youthDelta = youthDelta,
                        adultDelta = adultDelta,
                        nowEpochMs = nowEpochMs,
                    )
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = nextState != state,
                    summaryLabel = if (msg.isNotBlank()) "$msg (Watch 4)" else "",
                )
            }

            "POST_VOICE_LOST_AND_FOUND" -> {
                val transcript = obj.optString("transcript", "").trim()
                val actId = obj.optString("activityId", "").trim()
                val pickup = obj.optString("pickupLocation", "HQ Check-In Canopy").trim()
                val speakPa = obj.optBoolean("speakPa", false)
                val posted = com.chadgeist.frontieractivities.util.V1500CommandSuite
                    .postVoiceLostAndFoundIntoState(
                        state = state,
                        rawTranscript = transcript,
                        activityId = actId,
                        pickupLocation = pickup,
                        nowEpochMs = nowEpochMs,
                    ) ?: return WatchCommandOutcome(state, stateChanged = false)
                val (nextState, item) = posted
                val pa = if (speakPa) {
                    "Attention Frontier District! Lost and Found item ${item.itemCode}: ${item.description}, found near ${item.foundAtZone}. Pick up at ${item.pickupLocation}."
                } else null
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = true,
                    paAnnouncementToSpeak = pa,
                    summaryLabel = "Posted #${item.itemCode} (${item.description}) from Watch 4 🎒",
                )
            }

            "TOGGLE_LOST_AND_FOUND_CLAIMED" -> {
                val itemId = obj.optString("itemId", "").trim()
                val claimedByUnit = obj.optString("claimedByUnit", "").trim()
                val toggled = com.chadgeist.frontieractivities.util.V1500CommandSuite
                    .toggleLostAndFoundClaimedInState(state, itemId, claimedByUnit)
                    ?: return WatchCommandOutcome(state, stateChanged = false)
                val (nextState, item) = toggled
                WatchCommandOutcome(
                    updatedState = nextState,
                    stateChanged = true,
                    summaryLabel = "#${item.itemCode} → ${if (item.isClaimed) "Claimed ✓" else "Unclaimed"} (Watch 4)",
                )
            }

            "CYCLE_PARKING_STATUS" -> {
                val requested = obj.optString("status", "").trim()
                val nextCode = if (requested in com.chadgeist.frontieractivities.util.ParkingTrafficStatus.ordered) {
                    requested
                } else {
                    com.chadgeist.frontieractivities.util.ParkingTrafficStatus.next(state.parkingTraffic.status)
                }
                val updated = state.copy(
                    parkingTraffic = state.parkingTraffic.copy(
                        status = nextCode,
                        updatedAtLabel = com.chadgeist.frontieractivities.util.V1600CommandSuite.nowClockLabel(),
                    )
                )
                WatchCommandOutcome(
                    updatedState = updated,
                    stateChanged = true,
                    summaryLabel = "Parking Ticker → ${com.chadgeist.frontieractivities.util.ParkingTrafficStatus.shortBadge(nextCode)} (Watch 4)",
                )
            }

            "REQUEST_LIVE_NWS_WEATHER" -> WatchCommandOutcome(
                updatedState = state,
                stateChanged = false,
                requestLiveVenueWeatherFetch = true,
                summaryLabel = "Refreshing live NWS venue weather for Pixel Watch 4...",
            )

            "REQUEST_BLUETOOTH_OTA" -> WatchCommandOutcome(
                updatedState = state,
                stateChanged = false,
                requestBluetoothWatchOta = true,
                summaryLabel = "Pixel Watch 4 requested Bluetooth OTA update",
            )

            "RECORD_SPRING_BRACKET_WINNER" -> {
                val matchNum = obj.optInt("matchNumber", 0)
                val winnerCraft = obj.optString("winnerCraft", "").trim()
                if (matchNum <= 0 || winnerCraft.isBlank()) {
                    return WatchCommandOutcome(state, stateChanged = false)
                }
                val nextSpring = com.chadgeist.frontieractivities.util.V1820CommandSuite
                    .recordAndAutoAdvanceSpringBracket(state.cubSpringDerby, matchNum, winnerCraft)
                WatchCommandOutcome(
                    updatedState = state.copy(cubSpringDerby = nextSpring),
                    stateChanged = nextSpring != state.cubSpringDerby,
                    summaryLabel = "Heat #$matchNum Winner: $winnerCraft (Watch 4) ✓",
                )
            }

            "MARK_CAMPFIRE_ITEM_DONE" -> {
                val itemId = obj.optString("itemId", "").trim()
                if (itemId.isBlank()) {
                    return WatchCommandOutcome(state, stateChanged = false)
                }
                val nextFire = state.campfireProgram.map {
                    if (it.id == itemId) it.copy(performedDone = true) else it
                }
                WatchCommandOutcome(
                    updatedState = state.copy(campfireProgram = nextFire),
                    stateChanged = nextFire != state.campfireProgram,
                    summaryLabel = "🔥 Campfire act marked complete from Watch 4 ✓",
                )
            }

            "RING_HYDRATION_BELL" -> {
                val speakPa = obj.optBoolean("speakPa", true)
                val updatedHyd = com.chadgeist.frontieractivities.util.V1830CommandSuite
                    .ringHydrationBellAndRecord(state.hydrationBellConfig)
                val pa = if (speakPa) {
                    com.chadgeist.frontieractivities.util.V1830CommandSuite
                        .buildHydrationBellPaCallout(updatedHyd)
                } else null
                WatchCommandOutcome(
                    updatedState = state.copy(hydrationBellConfig = updatedHyd),
                    stateChanged = true,
                    paAnnouncementToSpeak = pa,
                    summaryLabel = "💧 Hydration & Shade-Break Bell (#${updatedHyd.bellsLoggedToday}) triggered from Watch 4 ✓",
                )
            }

            "CYCLE_DAY_CAMP_DAY" -> {
                val ordered = com.chadgeist.frontieractivities.util.CampWeekday.ordered
                val curIdx = ordered.indexOf(state.dayCampWeekPlan.activeDayCode).coerceAtLeast(0)
                val nextCode = ordered[(curIdx + 1) % ordered.size]
                val nextWeek = state.dayCampWeekPlan.copy(activeDayCode = nextCode)
                WatchCommandOutcome(
                    updatedState = state.copy(dayCampWeekPlan = nextWeek),
                    stateChanged = true,
                    summaryLabel = "☀️ Camp Day → ${com.chadgeist.frontieractivities.util.CampWeekday.fullLabel(nextCode)} (Watch 4)",
                )
            }

            else -> WatchCommandOutcome(state, stateChanged = false)
        }
    }

    suspend fun listConnectedWatches(context: Context): List<ConnectedWatchNode> = withContext(Dispatchers.IO) {
        runCatching {
            val nodes = Wearable.getNodeClient(context.applicationContext).connectedNodes.await()
            nodes.map { n ->
                ConnectedWatchNode(
                    id = n.id,
                    displayName = n.displayName.ifBlank { "Pixel Watch" },
                    isNearby = n.isNearby,
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun pushSnapshotToWear(
        context: Context,
        state: ActivitiesHubState,
        forceLiveWeatherFetch: Boolean = false,
    ): Int = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            if (forceLiveWeatherFetch) {
                runCatching {
                    com.chadgeist.frontieractivities.util.V1500CommandSuite.buildWatchVenueWeatherJson(
                        context = appCtx,
                        state = state,
                        forceLiveFetch = true,
                    )
                }
            }
            val json = buildWatchSnapshotJson(state, context = appCtx)
            val bytes = json.toByteArray(Charsets.UTF_8)

            // 1. Persist latest snapshot into Wearable DataClient so watch receives it even if asleep
            val putReq = PutDataMapRequest.create(PATH_WATCH_SNAPSHOT).apply {
                dataMap.putString("payload_json", json)
                dataMap.putLong("ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(appCtx).putDataItem(putReq).await()

            // 2. Also send immediate MessageClient push to all connected watch nodes for instant UI refresh
            val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
            nodes.forEach { node ->
                runCatching {
                    Wearable.getMessageClient(appCtx)
                        .sendMessage(node.id, PATH_WATCH_SNAPSHOT_MSG, bytes)
                        .await()
                }
            }
            nodes.size
        }.getOrDefault(0)
    }

    suspend fun sendPingToWear(context: Context): Int = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
            val payload = " Frontier Activities Hub • Pixel 10 Connected!".toByteArray(Charsets.UTF_8)
            nodes.forEach { node ->
                Wearable.getMessageClient(appCtx)
                    .sendMessage(node.id, PATH_PHONE_PING, payload)
                    .await()
            }
            nodes.size
        }.getOrDefault(0)
    }

    /**
     * Downloads the latest `FrontierActivitiesHub-pixelwatch4.apk` release asset onto the Pixel phone
     * and streams it over Bluetooth (`Wearable.getChannelClient`) directly to all paired Pixel Watches,
     * popping up the native Wear OS PackageInstaller confirmation on the wrist.
     */
    suspend fun pushWatchApkOtaViaBluetooth(
        context: Context,
        repoSlug: String = AppUpdater.DEFAULT_REPO,
        onProgress: (String, Int) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
            require(nodes.isNotEmpty()) {
                "No paired Pixel Watch 4 is currently connected over Bluetooth."
            }

            onProgress("Checking latest GitHub Release for Pixel Watch 4 APK...", 5)
            val cleanedRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
            val info = AppUpdater.checkLatestRelease(cleanedRepo, "0.0.0").getOrNull()
            val tagName = info?.tagName?.ifBlank { "latest" } ?: "latest"
            val watchUrl = info?.watchApkDownloadUrl?.ifBlank { null }
                ?: "https://github.com/$cleanedRepo/releases/latest/download/FrontierActivitiesHub-pixelwatch4.apk"

            val updatesDir = File(appCtx.cacheDir, "updates").apply { mkdirs() }
            val safeTag = tagName.replace(Regex("[^A-Za-z0-9._-]+"), "_")
            val targetApk = File(updatesDir, "FrontierActivitiesHub-$safeTag-pixelwatch4.apk")

            if (!targetApk.exists() || targetApk.length() < 1_000_000L) {
                val tempPart = File(updatesDir, "${targetApk.name}.part")
                val conn = (URL(watchUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 10_000
                    readTimeout = 25_000
                    setRequestProperty("User-Agent", "FrontierActivitiesHub-WatchRelay")
                }
                try {
                    if (conn.responseCode !in 200..299) {
                        error("Watch APK download returned HTTP ${conn.responseCode}")
                    }
                    val total = conn.contentLengthLong
                    var downloaded = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(tempPart).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var read: Int
                            while (input.read(buf).also { read = it } != -1) {
                                output.write(buf, 0, read)
                                downloaded += read
                                if (total > 0L) {
                                    val pct = 5 + (((downloaded * 45L) / total).toInt().coerceIn(0, 45))
                                    onProgress("Downloading Watch APK ($tagName)...", pct)
                                }
                            }
                        }
                    }
                    if (targetApk.exists()) targetApk.delete()
                    tempPart.renameTo(targetApk)
                } finally {
                    conn.disconnect()
                    if (tempPart.exists()) runCatching { tempPart.delete() }
                }
            }

            val totalBytes = targetApk.length()
            require(totalBytes > 1_000_000L) { "Downloaded Watch APK appears incomplete." }

            val metaBytes = JSONObject()
                .put("tagName", tagName)
                .put("sizeBytes", totalBytes)
                .toString()
                .toByteArray(Charsets.UTF_8)

            val channelClient = Wearable.getChannelClient(appCtx)
            val msgClient = Wearable.getMessageClient(appCtx)

            nodes.forEach { node ->
                runCatching {
                    msgClient.sendMessage(node.id, PATH_WATCH_OTA_META, metaBytes).await()
                }
                onProgress("Streaming $tagName over Bluetooth to ${node.displayName}...", 55)
                val channel = channelClient.openChannel(node.id, PATH_WATCH_OTA_APK).await()
                try {
                    channelClient.getOutputStream(channel).await().use { out ->
                        FileInputStream(targetApk).use { input ->
                            val buf = ByteArray(16 * 1024)
                            var sent = 0L
                            var read: Int
                            while (input.read(buf).also { read = it } != -1) {
                                out.write(buf, 0, read)
                                sent += read
                                val pct = 55 + (((sent * 45L) / totalBytes).toInt().coerceIn(0, 45))
                                onProgress("Streaming $tagName to ${node.displayName}...", pct)
                            }
                            out.flush()
                        }
                    }
                } finally {
                    runCatching { channelClient.close(channel).await() }
                }
            }

            onProgress("Sent $tagName to ${nodes.first().displayName} — confirm install on your wrist!", 100)
            "Sent $tagName to ${nodes.joinToString { it.displayName }} — tap Update on your Pixel Watch 4!"
        }
    }

    fun notifyLocalUiStateUpdated(context: Context, summary: String) {
        val intent = Intent(ACTION_WATCH_STATE_UPDATED).apply {
            setPackage(context.packageName)
            putExtra("summary", summary)
        }
        context.sendBroadcast(intent)
    }
}
