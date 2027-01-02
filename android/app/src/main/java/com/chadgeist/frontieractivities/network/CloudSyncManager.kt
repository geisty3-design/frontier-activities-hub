package com.chadgeist.frontieractivities.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.chadgeist.frontieractivities.data.ActivitiesSeedAndCodec
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

data class CloudSyncAccount(
    val uid: String,
    val email: String,
    val displayName: String,
    val lastSyncedIso: String?,
)

data class CloudSyncOutcome(
    val success: Boolean,
    val updatedState: ActivitiesHubState?,
    val pulledFromCloud: Boolean,
    val message: String,
)

object CloudSyncManager {
    private const val PREFS_NAME = "frontier_activities_cloud_sync"
    private const val FIREBASE_API_KEY = "AIzaSyAdBuaovQNnrp9FbjeGQ_apDg4UqzDSLy0"
    private const val GCP_PROJECT_ID = "single-complex-h3x0l"
    private const val FIRESTORE_DB_ID = "frontier-activities-db"
    const val DEFAULT_WEB_COMPANION_URL = "https://frontier-activities-hub-160011858577.us-east1.run.app"

    fun getWebCompanionUrl(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("web_companion_url", DEFAULT_WEB_COMPANION_URL)
            ?.trim()
            ?.trimEnd('/')
            ?.ifBlank { DEFAULT_WEB_COMPANION_URL }
            ?: DEFAULT_WEB_COMPANION_URL

    fun setWebCompanionUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("web_companion_url", url.trim().trimEnd('/').ifBlank { DEFAULT_WEB_COMPANION_URL })
            .apply()
    }

    fun getConnectedAccount(context: Context): CloudSyncAccount? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val uid = prefs.getString("uid", null) ?: return null
        val refresh = prefs.getString("refresh_token", null) ?: return null
        if (uid.isBlank() || refresh.isBlank()) return null
        return CloudSyncAccount(
            uid = uid,
            email = prefs.getString("email", "") ?: "",
            displayName = prefs.getString("display_name", "") ?: "",
            lastSyncedIso = prefs.getString("last_synced_iso", null),
        )
    }

    fun startSignInInBrowser(context: Context) {
        val base = getWebCompanionUrl(context)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("$base/?nativeAuth=1")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openGymTvInBrowser(context: Context) {
        val base = getWebCompanionUrl(context)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(base)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun handleAuthDeepLink(context: Context, uri: Uri?): CloudSyncAccount? {
        if (uri == null) return null
        if (uri.scheme != "frontieractivities" || uri.host != "auth") return null
        val uid = uri.getQueryParameter("uid")?.trim().orEmpty()
        val refreshToken = uri.getQueryParameter("refreshToken")?.trim().orEmpty()
        if (uid.isBlank() || refreshToken.isBlank()) return null
        val email = uri.getQueryParameter("email")?.trim().orEmpty()
        val name = uri.getQueryParameter("name")?.trim().orEmpty()

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("uid", uid)
            .putString("email", email)
            .putString("display_name", name)
            .putString("refresh_token", refreshToken)
            .remove("cached_id_token")
            .remove("cached_expiry_ms")
            .apply()

        return getConnectedAccount(context)
    }

    fun signOut(context: Context) {
        val savedUrl = getWebCompanionUrl(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .clear()
            .putString("web_companion_url", savedUrl)
            .apply()
    }

    private fun fetchFreshIdTokenBlocking(context: Context): Pair<String, String>? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedUid = prefs.getString("uid", null) ?: return null
        val refreshToken = prefs.getString("refresh_token", null) ?: return null

        val now = System.currentTimeMillis()
        val cachedToken = prefs.getString("cached_id_token", null)
        val cachedExpiry = prefs.getLong("cached_expiry_ms", 0L)
        if (!cachedToken.isNullOrBlank() && now + 300_000L < cachedExpiry) {
            return storedUid to cachedToken
        }

        val url = URL("https://securetoken.googleapis.com/v1/token?key=$FIREBASE_API_KEY")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }

        return try {
            val body = "grant_type=refresh_token&refresh_token=" +
                URLEncoder.encode(refreshToken, "UTF-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) return null
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            val idToken = json.optString("id_token", "")
            val newRefresh = json.optString("refresh_token", refreshToken)
            val userId = json.optString("user_id", storedUid)
            val expiresInSec = json.optLong("expires_in", 3600L)
            if (idToken.isBlank()) return null

            prefs.edit()
                .putString("uid", userId)
                .putString("refresh_token", newRefresh)
                .putString("cached_id_token", idToken)
                .putLong("cached_expiry_ms", now + expiresInSec * 1000L)
                .apply()

            userId to idToken
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun stampSyncTime(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("last_synced_iso", Instant.now().toString())
            .apply()
    }

    private fun pushWorkspaceBlocking(
        wsUrl: String,
        uid: String,
        idToken: String,
        state: ActivitiesHubState,
    ): Boolean {
        val docBody = JSONObject().apply {
            put("fields", JSONObject().apply {
                put("ownerId", JSONObject().put("stringValue", uid))
                put("payloadJson", JSONObject().put("stringValue", ActivitiesSeedAndCodec.encodeToJson(state)))
                put("schemaVersion", JSONObject().put("integerValue", "6"))
                put("updatedAt", JSONObject().put("stringValue", Instant.now().toString()))
            })
        }
        val conn = (URL(wsUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "PATCH"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        val ok = try {
            conn.outputStream.use { it.write(docBody.toString().toByteArray(Charsets.UTF_8)) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn.disconnect()
        }
        if (ok && state.publicEventBoard.isLive && state.publicEventBoard.boardCode.isNotBlank()) {
            runCatching {
                pushEventBoardBlocking(
                    uid = uid,
                    idToken = idToken,
                    state = state,
                    boardCode = state.publicEventBoard.boardCode,
                    focusedActivityId = state.publicEventBoard.focusedActivityId,
                    isLive = true,
                )
            }
        }
        return ok
    }

    private fun pushEventBoardBlocking(
        uid: String,
        idToken: String,
        state: ActivitiesHubState,
        boardCode: String,
        focusedActivityId: String,
        isLive: Boolean,
    ): com.chadgeist.frontieractivities.util.PublicEventBoardState {
        val cleanCode = boardCode.trim().uppercase()
        val act = state.activities.firstOrNull { it.id == focusedActivityId }
            ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
        val activeWeatherHold = com.chadgeist.frontieractivities.model.ActivitiesDomainLogic.formatActiveWeatherHold(
            state.derbyAndCheckIn.lastWeatherHoldEpochMs
        )
        val boardJson = com.chadgeist.frontieractivities.util.V500CommandSuite.buildPublicEventBoardJson(
            state = state,
            focusedActivity = act,
            activeWeatherHoldBanner = activeWeatherHold,
        )
        val nowIso = Instant.now().toString()
        val eventTitle = (act?.title ?: "Frontier District Live Event HQ").take(120).ifBlank { "Frontier District Event" }
        val venueSummary = (act?.venue ?: state.profile.districtName).take(200)
        val weatherBanner = (activeWeatherHold ?: "All Frontier Stations Operating Normally").take(200)

        val boardUrl =
            "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/publicEventBoards/$cleanCode"
        val body = JSONObject().apply {
            put("fields", JSONObject().apply {
                put("ownerId", JSONObject().put("stringValue", uid))
                put("boardCode", JSONObject().put("stringValue", cleanCode))
                put("eventTitle", JSONObject().put("stringValue", eventTitle))
                put("venueSummary", JSONObject().put("stringValue", venueSummary))
                put("weatherBanner", JSONObject().put("stringValue", weatherBanner))
                put("boardJson", JSONObject().put("stringValue", boardJson))
                put("isLive", JSONObject().put("booleanValue", isLive))
                put("updatedAt", JSONObject().put("stringValue", nowIso))
            })
        }
        val conn = (URL(boardUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "PATCH"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                error("Event Board HTTP ${conn.responseCode}")
            }
            return com.chadgeist.frontieractivities.util.PublicEventBoardState(
                boardCode = cleanCode,
                isLive = isLive,
                focusedActivityId = act?.id.orEmpty(),
                lastBroadcastIso = nowIso,
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun publishUnitLeaderEventBoard(
        context: Context,
        state: ActivitiesHubState,
        boardCode: String,
        focusedActivityId: String,
        isLive: Boolean,
    ): Result<com.chadgeist.frontieractivities.util.PublicEventBoardState> = withContext(Dispatchers.IO) {
        runCatching {
            val authPair = fetchFreshIdTokenBlocking(context)
                ?: error("Connect your Google account in Settings first to broadcast a Live Unit Leader Board.")
            val (uid, idToken) = authPair
            pushEventBoardBlocking(
                uid = uid,
                idToken = idToken,
                state = state,
                boardCode = boardCode,
                focusedActivityId = focusedActivityId,
                isLive = isLive,
            )
        }
    }

    internal fun getFreshUidAndIdToken(context: Context): Pair<String, String>? =
        fetchFreshIdTokenBlocking(context)

    fun mergeWorkspaces(local: ActivitiesHubState, remote: ActivitiesHubState): ActivitiesHubState {
        val normLocal = ActivitiesSeedAndCodec.migrateToUserOnlyV6(local)
        val normRemote = ActivitiesSeedAndCodec.migrateToUserOnlyV6(remote)
        val preferRemoteScalar = normRemote.updatedAtEpochMs > normLocal.updatedAtEpochMs
        val primary = if (preferRemoteScalar) normRemote else normLocal
        val secondary = if (preferRemoteScalar) normLocal else normRemote

        val unionDeletedIds = (primary.deletedActivityIds + secondary.deletedActivityIds).distinct()
        val deletedSet = unionDeletedIds.toSet()

        val mergedContacts = ActivitiesSeedAndCodec.mergeAndEnrichLeadershipContacts(
            (primary.leadershipContacts + secondary.leadershipContacts).distinctBy { it.id }
        )
        val secondaryActById = secondary.activities.associateBy { it.id }
        val primaryActIds = primary.activities.map { it.id }.toSet()
        val mergedActivities = (primary.activities.map { p ->
            val s = secondaryActById[p.id]
            if (s == null) p else p.copy(
                targetDate = p.targetDate.ifBlank { s.targetDate },
                councilSubmittedDate = p.councilSubmittedDate.ifBlank { s.councilSubmittedDate },
                venue = p.venue.ifBlank { s.venue },
                registrationUrl = p.registrationUrl.ifBlank { s.registrationUrl },
                feePerYouth = if (p.feePerYouth > 0.0) p.feePerYouth else s.feePerYouth,
                fixedCostEstimate = if (p.fixedCostEstimate > 0.0) p.fixedCostEstimate else s.fixedCostEstimate,
                perScoutVariableCost = if (p.perScoutVariableCost > 0.0) p.perScoutVariableCost else s.perScoutVariableCost,
                checkedInUnits = if (p.checkedInUnits > 0) p.checkedInUnits else s.checkedInUnits,
                checkedInYouth = if (p.checkedInYouth > 0) p.checkedInYouth else s.checkedInYouth,
                checkedInAdults = if (p.checkedInAdults > 0) p.checkedInAdults else s.checkedInAdults,
                budgetIncome = if (p.budgetIncome > 0.0) p.budgetIncome else s.budgetIncome,
                budgetExpenses = if (p.budgetExpenses > 0.0) p.budgetExpenses else s.budgetExpenses,
                budgetNotes = p.budgetNotes.ifBlank { s.budgetNotes },
                unitParticipation = s.unitParticipation + p.unitParticipation,
                safePreflightChecks = (p.safePreflightChecks + s.safePreflightChecks).distinct(),
                advancementTags = (p.advancementTags + s.advancementTags).distinct(),
                packingListNotes = p.packingListNotes.ifBlank { s.packingListNotes },
                checkInLogisticsNotes = p.checkInLogisticsNotes.ifBlank { s.checkInLogisticsNotes },
                aarKeep = p.aarKeep.ifBlank { s.aarKeep },
                aarFix = p.aarFix.ifBlank { s.aarFix },
                aarNotes = p.aarNotes.ifBlank { s.aarNotes },
                googleCalendarEventId = p.googleCalendarEventId.ifBlank { s.googleCalendarEventId },
                deviceCalendarEventId = if (p.deviceCalendarEventId > 0L) p.deviceCalendarEventId else s.deviceCalendarEventId,
            )
        } + secondary.activities.filterNot { it.id in primaryActIds })
            .filterNot { it.id in deletedSet }
        val mergedTeam = (primary.teamMembers + secondary.teamMembers).distinctBy { it.id }
        val mergedUnits = (primary.frontierUnits + secondary.frontierUnits).distinctBy { it.unitLabel.lowercase() }
        val mergedScores = (primary.firstAidMeet.patrolScores + secondary.firstAidMeet.patrolScores).distinctBy { it.id }
        val mergedImported = linkedMapOf<String, List<com.chadgeist.frontieractivities.model.FirstAidPatrolScore>>().apply {
            putAll(secondary.firstAidMeet.importedStationScores)
            putAll(primary.firstAidMeet.importedStationScores)
        }
        val mergedDerbyCars = (primary.derbyAndCheckIn.derbyCars + secondary.derbyAndCheckIn.derbyCars)
            .distinctBy { it.carNumber.trim().lowercase() }
        val mergedPerfectHeats = primary.derbyAndCheckIn.perfectNHeats.ifEmpty {
            secondary.derbyAndCheckIn.perfectNHeats
        }
        val mergedTotes = (primary.gearTotes + secondary.gearTotes).distinctBy { it.id }
        val mergedScenarios = (primary.medicalScenarios + secondary.medicalScenarios).distinctBy { it.id }
        val mergedVenues = (primary.venueDirectory + secondary.venueDirectory).distinctBy { it.id }
        val mergedProcurement = (primary.procurementItems + secondary.procurementItems).distinctBy { it.id }
        val mergedPins = (primary.venueMapPins + secondary.venueMapPins).distinctBy { it.id }
        val mergedLedger = (primary.expenseLedger + secondary.expenseLedger).distinctBy { it.id }
        val mergedIncidents = (primary.safetyIncidents + secondary.safetyIncidents).distinctBy { it.id }
        val mergedNotes = (primary.meetingNotes + secondary.meetingNotes).distinctBy { it.id }
        val mergedRoom = if (primary.firstAidMeet.liveRoom.roomCode.isNotBlank()) {
            primary.firstAidMeet.liveRoom
        } else {
            secondary.firstAidMeet.liveRoom
        }
        val mergedBoard = if (primary.publicEventBoard.boardCode.isNotBlank()) {
            primary.publicEventBoard
        } else {
            secondary.publicEventBoard
        }
        val mergedVolunteerBoard = if (primary.volunteerShiftBoard.boardCode.isNotBlank()) {
            primary.volunteerShiftBoard.copy(
                pendingClaims = (primary.volunteerShiftBoard.pendingClaims + secondary.volunteerShiftBoard.pendingClaims)
                    .distinctBy { it.id }
            )
        } else {
            secondary.volunteerShiftBoard.copy(
                pendingClaims = (primary.volunteerShiftBoard.pendingClaims + secondary.volunteerShiftBoard.pendingClaims)
                    .distinctBy { it.id }
            )
        }
        val mergedKlondikeRuns = (primary.klondikeDerby.patrolRuns + secondary.klondikeDerby.patrolRuns)
            .distinctBy { "${it.unitLabel.lowercase()}::${it.patrolName.lowercase()}" }
        val mergedSpringEntries = (primary.cubSpringDerby.entries + secondary.cubSpringDerby.entries)
            .distinctBy { it.craftNumber.trim().lowercase() }
        val mergedSpringMatches = primary.cubSpringDerby.matches.ifEmpty { secondary.cubSpringDerby.matches }
        val mergedUnitSubmissions = (primary.unitBoardSubmissions + secondary.unitBoardSubmissions).distinctBy { it.id }
        val mergedDispatches = (primary.tacticalDispatches + secondary.tacticalDispatches)
            .distinctBy { it.id }
            .sortedByDescending { it.epochMs }
            .take(30)
        val mergedFacilityRequests = (primary.facilityRequests + secondary.facilityRequests).distinctBy { it.id }
        val mergedGearLoans = (primary.gearLoans + secondary.gearLoans).distinctBy { it.id }
        val mergedVoiceMemos = (primary.voiceFieldMemos + secondary.voiceFieldMemos).distinctBy { it.id }.take(60)
        val mergedCustomComps = (primary.customCompetitions + secondary.customCompetitions).distinctBy { it.id }
        val mergedLostAndFound = (primary.lostAndFoundItems + secondary.lostAndFoundItems).distinctBy { it.id }
        val mergedGateDeposits = (primary.gateDeposits + secondary.gateDeposits).distinctBy { it.id }
        val mergedCsvSnapshots = (primary.csvImportSnapshots + secondary.csvImportSnapshots).distinctBy { it.activityId }
        val mergedSafeSignOffs = (primary.safeRangeSignOffs + secondary.safeRangeSignOffs).distinctBy { it.id }
        val mergedShelterRolls = (primary.shelterRollCalls + secondary.shelterRollCalls)
            .distinctBy { "${it.activityId}::${it.unitLabel.trim().lowercase()}" }
        val mergedSiteZones = (primary.siteCapacityZones + secondary.siteCapacityZones).distinctBy { it.id }
        val mergedEapCards = (primary.eapCards + secondary.eapCards).distinctBy { it.id }
        val mergedDerbyPit = (primary.derbyPitQueue + secondary.derbyPitQueue)
            .groupBy { it.carNumber.trim().lowercase() }
            .values
            .map { candidates -> candidates.maxByOrNull { it.updatedAtEpochMs } ?: candidates.first() }
        val mergedOrienteering = (primary.orienteeringRuns + secondary.orienteeringRuns)
            .distinctBy { "${it.activityId}::${it.unitLabel.trim().lowercase()}::${it.patrolOrTeamName.trim().lowercase()}" }
        val mergedSupplyBurn = (primary.supplyBurnLog + secondary.supplyBurnLog).distinctBy { it.id }
        val mergedCoLeadBoard = if (primary.coLeadBoard.boardCode.isNotBlank()) {
            primary.coLeadBoard.copy(
                pendingUpdates = (primary.coLeadBoard.pendingUpdates + secondary.coLeadBoard.pendingUpdates).distinctBy { it.id }
            )
        } else {
            secondary.coLeadBoard.copy(
                pendingUpdates = (primary.coLeadBoard.pendingUpdates + secondary.coLeadBoard.pendingUpdates).distinctBy { it.id }
            )
        }
        val mergedOutreachLogs = (primary.unitOutreachLogs + secondary.unitOutreachLogs).distinctBy { it.id }
        val mergedCrossoverBridges = (primary.crossoverBridges + secondary.crossoverBridges).distinctBy { it.id }
        val mergedPatchQuotes = (primary.patchQuoteSheets + secondary.patchQuoteSheets).distinctBy { it.id }
        val mergedInKind = (primary.inKindSponsorships + secondary.inKindSponsorships).distinctBy { it.id }
        val mergedLoadManifest = (primary.vehicleLoadManifest + secondary.vehicleLoadManifest).distinctBy { it.id }
        val mergedCarryover = (primary.carryoverCredits + secondary.carryoverCredits).distinctBy { it.id }
        val mergedMileage = (primary.mileageLogs + secondary.mileageLogs).distinctBy { it.id }
        val mergedAiDrafts = (primary.aiCoPilotDrafts + secondary.aiCoPilotDrafts).distinctBy { it.id }.take(30)
        val mergedHqRoom = if (primary.hqCommandRoom.roomCode.isNotBlank()) {
            primary.hqCommandRoom.copy(
                recentPulses = (primary.hqCommandRoom.recentPulses + secondary.hqCommandRoom.recentPulses)
                    .distinctBy { it.id }
                    .take(40),
            )
        } else {
            secondary.hqCommandRoom.copy(
                recentPulses = (primary.hqCommandRoom.recentPulses + secondary.hqCommandRoom.recentPulses)
                    .distinctBy { it.id }
                    .take(40),
            )
        }
        val mergedTrailMap = primary.offlineTrailMap.copy(
            waypoints = (primary.offlineTrailMap.waypoints + secondary.offlineTrailMap.waypoints).distinctBy { it.id },
            trails = (primary.offlineTrailMap.trails + secondary.offlineTrailMap.trails).distinctBy { it.id },
            activeTargetWaypointId = primary.offlineTrailMap.activeTargetWaypointId.ifBlank {
                secondary.offlineTrailMap.activeTargetWaypointId
            },
        )
        val mergedTrackTimer = primary.trackTimerAndBallot.copy(
            ballotCode = primary.trackTimerAndBallot.ballotCode.ifBlank { secondary.trackTimerAndBallot.ballotCode },
            localBallotVotes = (primary.trackTimerAndBallot.localBallotVotes + secondary.trackTimerAndBallot.localBallotVotes)
                .distinctBy { "${it.voterToken}::${it.category}" },
        )
        val mergedSynergy = primary.crossCommitteeSynergy.copy(
            oaYouthStaffBlocks = (primary.crossCommitteeSynergy.oaYouthStaffBlocks + secondary.crossCommitteeSynergy.oaYouthStaffBlocks).distinctBy { it.id },
            leaderTrainingBlocks = (primary.crossCommitteeSynergy.leaderTrainingBlocks + secondary.crossCommitteeSynergy.leaderTrainingBlocks).distinctBy { it.id },
            bringABuddyLogs = (primary.crossCommitteeSynergy.bringABuddyLogs + secondary.crossCommitteeSynergy.bringABuddyLogs).distinctBy { it.id },
            crossChairActions = (primary.crossCommitteeSynergy.crossChairActions + secondary.crossCommitteeSynergy.crossChairActions).distinctBy { it.id },
        )
        val mergedFiscalVault = primary.fiscalForecastAndVault.copy(
            campershipWaivers = (primary.fiscalForecastAndVault.campershipWaivers + secondary.fiscalForecastAndVault.campershipWaivers).distinctBy { it.id },
        )
        val mergedAccessibility = primary.accessibilityAndCockpit.copy(
            adaptiveZones = (primary.accessibilityAndCockpit.adaptiveZones + secondary.accessibilityAndCockpit.adaptiveZones).distinctBy { it.id },
            bilingualSpanishNotes = primary.accessibilityAndCockpit.bilingualSpanishNotes.ifBlank { secondary.accessibilityAndCockpit.bilingualSpanishNotes },
        )
        val mergedFederation = primary.councilFederation.copy(
            jointEventTitle = primary.councilFederation.jointEventTitle.ifBlank { secondary.councilFederation.jointEventTitle },
            jointTargetDate = primary.councilFederation.jointTargetDate.ifBlank { secondary.councilFederation.jointTargetDate },
            portalSlug = primary.councilFederation.portalSlug.ifBlank { secondary.councilFederation.portalSlug },
            subCampAssignments = (primary.councilFederation.subCampAssignments + secondary.councilFederation.subCampAssignments).distinctBy { it.id },
        )
        val mergedRollingCheckpoints = (primary.rollingCheckpoints + secondary.rollingCheckpoints)
            .distinctBy { it.id }
            .take(10)
        val mergedRataRangeCommand = primary.rataRangeCommand.copy(
            rangeOfficerLeadName = primary.rataRangeCommand.rangeOfficerLeadName.ifBlank { secondary.rataRangeCommand.rangeOfficerLeadName },
            credentialCertIdNote = primary.rataRangeCommand.credentialCertIdNote.ifBlank { secondary.rataRangeCommand.credentialCertIdNote },
            checkedCommandSteps = (primary.rataRangeCommand.checkedCommandSteps + secondary.rataRangeCommand.checkedCommandSteps).distinct(),
            relays = (primary.rataRangeCommand.relays + secondary.rataRangeCommand.relays).distinctBy { it.id },
            armorerLots = (primary.rataRangeCommand.armorerLots + secondary.rataRangeCommand.armorerLots).distinctBy { it.id },
            postalScores = (primary.rataRangeCommand.postalScores + secondary.rataRangeCommand.postalScores).distinctBy { it.id },
        )

        return primary.copy(
            schemaVersion = 6,
            deletedActivityIds = unionDeletedIds,
            leadershipContacts = mergedContacts,
            frontierUnits = mergedUnits,
            activities = mergedActivities,
            teamMembers = mergedTeam,
            firstAidMeet = primary.firstAidMeet.copy(
                patrolScores = mergedScores,
                importedStationScores = mergedImported,
                liveRoom = mergedRoom,
            ),
            derbyAndCheckIn = primary.derbyAndCheckIn.copy(
                derbyCars = mergedDerbyCars,
                perfectNHeats = mergedPerfectHeats,
            ),
            gearTotes = mergedTotes,
            medicalScenarios = mergedScenarios,
            venueDirectory = mergedVenues,
            procurementItems = mergedProcurement,
            venueMapPins = mergedPins,
            expenseLedger = mergedLedger,
            publicEventBoard = mergedBoard,
            safetyIncidents = mergedIncidents,
            volunteerShiftBoard = mergedVolunteerBoard,
            klondikeDerby = primary.klondikeDerby.copy(patrolRuns = mergedKlondikeRuns),
            cubSpringDerby = primary.cubSpringDerby.copy(
                entries = mergedSpringEntries,
                matches = mergedSpringMatches,
            ),
            unitBoardSubmissions = mergedUnitSubmissions,
            tacticalDispatches = mergedDispatches,
            lastFieldhouseSyncIso = primary.lastFieldhouseSyncIso.ifBlank { secondary.lastFieldhouseSyncIso },
            facilityRequests = mergedFacilityRequests,
            gearLoans = mergedGearLoans,
            voiceFieldMemos = mergedVoiceMemos,
            customCompetitions = mergedCustomComps,
            lostAndFoundItems = mergedLostAndFound,
            gateDeposits = mergedGateDeposits,
            csvImportSnapshots = mergedCsvSnapshots,
            safeRangeSignOffs = mergedSafeSignOffs,
            shelterRollCalls = mergedShelterRolls,
            siteCapacityZones = mergedSiteZones,
            eapCards = mergedEapCards,
            derbyPitQueue = mergedDerbyPit,
            orienteeringRuns = mergedOrienteering,
            supplyBurnLog = mergedSupplyBurn,
            coLeadBoard = mergedCoLeadBoard,
            unitOutreachLogs = mergedOutreachLogs,
            crossoverBridges = mergedCrossoverBridges,
            patchQuoteSheets = mergedPatchQuotes,
            inKindSponsorships = mergedInKind,
            vehicleLoadManifest = mergedLoadManifest,
            carryoverCredits = mergedCarryover,
            mileageLogs = mergedMileage,
            aiCoPilotDrafts = mergedAiDrafts,
            hqCommandRoom = mergedHqRoom,
            offlineTrailMap = mergedTrailMap,
            trackTimerAndBallot = mergedTrackTimer,
            crossCommitteeSynergy = mergedSynergy,
            fiscalForecastAndVault = mergedFiscalVault,
            accessibilityAndCockpit = mergedAccessibility,
            councilFederation = mergedFederation,
            rollingCheckpoints = mergedRollingCheckpoints,
            rataRangeCommand = mergedRataRangeCommand,
            meetingNotes = mergedNotes,
        )
    }

    suspend fun publishVolunteerShiftBoard(
        context: Context,
        state: ActivitiesHubState,
        boardCode: String,
        focusedActivityId: String,
        isOpen: Boolean,
    ): Result<com.chadgeist.frontieractivities.util.VolunteerShiftBoardState> = withContext(Dispatchers.IO) {
        runCatching {
            val authPair = fetchFreshIdTokenBlocking(context)
                ?: error("Connect your Google account in Settings first to publish a Volunteer Shift Board.")
            val (uid, idToken) = authPair
            val cleanCode = boardCode.trim().uppercase()
            val act = state.activities.firstOrNull { it.id == focusedActivityId }
                ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
            val nowIso = Instant.now().toString()
            val eventTitle = (act?.title ?: "Frontier District Event Volunteer Signup").take(120).ifBlank { "Frontier District Event" }
            val eventDateLabel = (act?.targetDate ?: "${state.selectedCycleYear}").take(60)
            val venueLabel = (act?.venue ?: state.profile.districtName).take(160)
            val shiftsJson = com.chadgeist.frontieractivities.util.V700CommandSuite
                .encodeVolunteerShiftsJson(state.volunteerShiftBoard.shifts)
                .take(39_500)

            val url =
                "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/publicVolunteerBoards/$cleanCode"
            val body = JSONObject().apply {
                put("fields", JSONObject().apply {
                    put("ownerId", JSONObject().put("stringValue", uid))
                    put("boardCode", JSONObject().put("stringValue", cleanCode))
                    put("eventTitle", JSONObject().put("stringValue", eventTitle))
                    put("eventDateLabel", JSONObject().put("stringValue", eventDateLabel))
                    put("venueLabel", JSONObject().put("stringValue", venueLabel))
                    put("shiftsJson", JSONObject().put("stringValue", shiftsJson))
                    put("isOpen", JSONObject().put("booleanValue", isOpen))
                    put("updatedAt", JSONObject().put("stringValue", nowIso))
                })
            }
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) {
                    error("Volunteer Board HTTP ${conn.responseCode}")
                }
                state.volunteerShiftBoard.copy(
                    boardCode = cleanCode,
                    isOpen = isOpen,
                    focusedActivityId = act?.id.orEmpty(),
                    lastSyncedIso = nowIso,
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun pullVolunteerShiftClaims(
        context: Context,
        localState: ActivitiesHubState,
    ): CloudSyncOutcome = withContext(Dispatchers.IO) {
        val boardCode = localState.volunteerShiftBoard.boardCode.trim().uppercase()
        if (boardCode.isBlank()) {
            return@withContext CloudSyncOutcome(false, null, false, "Open a Volunteer Shift Board first.")
        }
        val authPair = fetchFreshIdTokenBlocking(context)
            ?: return@withContext CloudSyncOutcome(false, null, false, "Connect account in Settings first.")
        val (uid, idToken) = authPair

        val queryUrl =
            "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/publicVolunteerBoards/$boardCode:runQuery"
        val queryBody = JSONObject().apply {
            put("structuredQuery", JSONObject().apply {
                put("from", org.json.JSONArray().put(JSONObject().put("collectionId", "shiftClaims")))
                put("where", JSONObject().put("fieldFilter", JSONObject().apply {
                    put("field", JSONObject().put("fieldPath", "boardOwnerId"))
                    put("op", "EQUAL")
                    put("value", JSONObject().put("stringValue", uid))
                }))
            })
        }
        val conn = (URL(queryUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        try {
            conn.outputStream.use { it.write(queryBody.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                return@withContext CloudSyncOutcome(false, null, false, "Could not query Shift Claims (${conn.responseCode})")
            }
            val arr = org.json.JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            val existingById = localState.volunteerShiftBoard.pendingClaims.associateBy { it.id }
            val pulled = mutableListOf<com.chadgeist.frontieractivities.util.VolunteerShiftClaim>()
            for (i in 0 until arr.length()) {
                val docObj = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
                val claimId = docObj.optString("name", "claim-$i").substringAfterLast('/')
                val f = docObj.optJSONObject("fields") ?: continue
                val prev = existingById[claimId]
                pulled += com.chadgeist.frontieractivities.util.VolunteerShiftClaim(
                    id = claimId,
                    shiftId = f.optJSONObject("shiftId")?.optString("stringValue", "").orEmpty(),
                    shiftTitle = f.optJSONObject("shiftTitle")?.optString("stringValue", "").orEmpty(),
                    volunteerName = f.optJSONObject("volunteerName")?.optString("stringValue", "").orEmpty(),
                    unitAffiliation = f.optJSONObject("unitAffiliation")?.optString("stringValue", "").orEmpty(),
                    credentialTagsCsv = f.optJSONObject("credentialTagsCsv")?.optString("stringValue", "YPT").orEmpty(),
                    yptExpirationDate = f.optJSONObject("yptExpirationDate")?.optString("stringValue", "").orEmpty(),
                    contactNote = f.optJSONObject("contactNote")?.optString("stringValue", "").orEmpty(),
                    updatedAt = f.optJSONObject("updatedAt")?.optString("stringValue", "").orEmpty(),
                    approvedIntoTeam = prev?.approvedIntoTeam ?: false,
                )
            }
            val mergedClaims = (pulled + localState.volunteerShiftBoard.pendingClaims).distinctBy { it.id }
            val nextState = localState.copy(
                volunteerShiftBoard = localState.volunteerShiftBoard.copy(
                    pendingClaims = mergedClaims,
                    lastSyncedIso = Instant.now().toString(),
                )
            )
            CloudSyncOutcome(
                success = true,
                updatedState = nextState,
                pulledFromCloud = true,
                message = "Pulled ${pulled.size} volunteer shift signup(s)",
            )
        } catch (e: Exception) {
            CloudSyncOutcome(false, null, false, "Volunteer board offline: ${e.message ?: "no signal"}")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun pullUnitBoardSubmissions(
        context: Context,
        localState: ActivitiesHubState,
        targetActivityId: String,
    ): CloudSyncOutcome = withContext(Dispatchers.IO) {
        val boardCode = localState.publicEventBoard.boardCode.trim().uppercase()
        if (boardCode.isBlank()) {
            return@withContext CloudSyncOutcome(false, null, false, "Broadcast a Unit Leader Live Event Board first.")
        }
        val authPair = fetchFreshIdTokenBlocking(context)
            ?: return@withContext CloudSyncOutcome(false, null, false, "Connect account in Settings first.")
        val (uid, idToken) = authPair

        val queryUrl =
            "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/publicEventBoards/$boardCode:runQuery"
        val queryBody = JSONObject().apply {
            put("structuredQuery", JSONObject().apply {
                put("from", org.json.JSONArray().put(JSONObject().put("collectionId", "unitSubmissions")))
                put("where", JSONObject().put("fieldFilter", JSONObject().apply {
                    put("field", JSONObject().put("fieldPath", "boardOwnerId"))
                    put("op", "EQUAL")
                    put("value", JSONObject().put("stringValue", uid))
                }))
            })
        }
        val conn = (URL(queryUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        try {
            conn.outputStream.use { it.write(queryBody.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                return@withContext CloudSyncOutcome(false, null, false, "Could not query Unit Check-Ins (${conn.responseCode})")
            }
            val arr = org.json.JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            var workingState = localState
            val resolvedActId = targetActivityId.ifBlank {
                localState.publicEventBoard.focusedActivityId.ifBlank {
                    localState.activities.firstOrNull { it.cycleYear == localState.selectedCycleYear }?.id.orEmpty()
                }
            }
            var count = 0
            for (i in 0 until arr.length()) {
                val docObj = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
                val subId = docObj.optString("name", "usub-$i").substringAfterLast('/')
                val f = docObj.optJSONObject("fields") ?: continue
                val sub = com.chadgeist.frontieractivities.util.UnitBoardSubmission(
                    id = subId,
                    submissionType = f.optJSONObject("submissionType")?.optString("stringValue", "GATE_CHECKIN").orEmpty(),
                    unitLabel = f.optJSONObject("unitLabel")?.optString("stringValue", "Frontier Unit").orEmpty(),
                    youthCount = f.optJSONObject("youthCount")?.optString("integerValue", "0")?.toIntOrNull() ?: 0,
                    adultCount = f.optJSONObject("adultCount")?.optString("integerValue", "0")?.toIntOrNull() ?: 0,
                    dietarySummary = f.optJSONObject("dietarySummary")?.optString("stringValue", "").orEmpty(),
                    ratingStars = f.optJSONObject("ratingStars")?.optString("integerValue", "0")?.toIntOrNull() ?: 0,
                    aarKeep = f.optJSONObject("aarKeep")?.optString("stringValue", "").orEmpty(),
                    aarFix = f.optJSONObject("aarFix")?.optString("stringValue", "").orEmpty(),
                    updatedAt = f.optJSONObject("updatedAt")?.optString("stringValue", "").orEmpty(),
                )
                workingState = com.chadgeist.frontieractivities.util.V700CommandSuite
                    .applyUnitBoardSubmissionToState(workingState, resolvedActId, sub)
                count += 1
            }
            CloudSyncOutcome(
                success = true,
                updatedState = workingState,
                pulledFromCloud = true,
                message = "Merged $count Unit Gate Check-In / AAR submission(s) ✓",
            )
        } catch (e: Exception) {
            CloudSyncOutcome(false, null, false, "Unit submissions offline: ${e.message ?: "no signal"}")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun syncLiveMeetRoomHeader(
        context: Context,
        roomCode: String,
        meetTitle: String,
        isOpen: Boolean,
    ): Result<com.chadgeist.frontieractivities.util.LiveMeetRoomState> = withContext(Dispatchers.IO) {
        runCatching {
            val authPair = fetchFreshIdTokenBlocking(context)
                ?: error("Connect your Google account in Settings first to host a Live Meet Room.")
            val (uid, idToken) = authPair
            val cleanCode = roomCode.trim().uppercase()
            val roomUrl =
                "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/liveMeetRooms/$cleanCode"
            val nowIso = Instant.now().toString()
            val body = JSONObject().apply {
                put("fields", JSONObject().apply {
                    put("ownerId", JSONObject().put("stringValue", uid))
                    put("roomCode", JSONObject().put("stringValue", cleanCode))
                    put("meetTitle", JSONObject().put("stringValue", meetTitle.take(120).ifBlank { "Frontier First Aid Meet" }))
                    put("isOpen", JSONObject().put("booleanValue", isOpen))
                    put("updatedAt", JSONObject().put("stringValue", nowIso))
                })
            }
            val conn = (URL(roomUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) {
                    error("Room sync HTTP ${conn.responseCode}")
                }
                com.chadgeist.frontieractivities.util.LiveMeetRoomState(
                    roomCode = cleanCode,
                    isOpen = isOpen,
                    meetTitle = meetTitle,
                    lastSyncedIso = nowIso,
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun pullLiveMeetRoomScores(
        context: Context,
        localState: ActivitiesHubState,
    ): CloudSyncOutcome = withContext(Dispatchers.IO) {
        val roomCode = localState.firstAidMeet.liveRoom.roomCode.trim().uppercase()
        if (roomCode.isBlank()) {
            return@withContext CloudSyncOutcome(false, null, false, "No Live Meet Room open yet.")
        }
        val authPair = fetchFreshIdTokenBlocking(context)
            ?: return@withContext CloudSyncOutcome(false, null, false, "Connect account in Settings first.")
        val (uid, idToken) = authPair

        val queryUrl =
            "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/liveMeetRooms/$roomCode:runQuery"
        val queryBody = JSONObject().apply {
            put("structuredQuery", JSONObject().apply {
                put("from", org.json.JSONArray().put(JSONObject().put("collectionId", "judgeSubmissions")))
                put("where", JSONObject().put("fieldFilter", JSONObject().apply {
                    put("field", JSONObject().put("fieldPath", "roomOwnerId"))
                    put("op", "EQUAL")
                    put("value", JSONObject().put("stringValue", uid))
                }))
            })
        }

        val conn = (URL(queryUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }

        try {
            conn.outputStream.use { it.write(queryBody.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                return@withContext CloudSyncOutcome(false, null, false, "Could not query Live Room (${conn.responseCode})")
            }
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = org.json.JSONArray(raw)
            val grouped = linkedMapOf<String, MutableList<com.chadgeist.frontieractivities.model.FirstAidPatrolScore>>()
            var totalFetched = 0

            for (i in 0 until arr.length()) {
                val docObj = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
                val docName = docObj.optString("name", "sub-$i").substringAfterLast('/')
                val f = docObj.optJSONObject("fields") ?: continue
                val stName = f.optJSONObject("stationName")?.optString("stringValue", "Station 1").orEmpty()
                val score = com.chadgeist.frontieractivities.model.FirstAidPatrolScore(
                    id = "room-$docName",
                    unitLabel = f.optJSONObject("unitLabel")?.optString("stringValue", "Troop").orEmpty(),
                    patrolName = f.optJSONObject("patrolName")?.optString("stringValue", "Patrol").orEmpty(),
                    scenarioTitle = f.optJSONObject("scenarioTitle")?.optString("stringValue", stName).orEmpty(),
                    sceneSafety20 = f.optJSONObject("sceneSafety20")?.optString("integerValue", "0")?.toIntOrNull() ?: 0,
                    primarySkill40 = f.optJSONObject("primarySkill40")?.optString("integerValue", "0")?.toIntOrNull() ?: 0,
                    teamwork20 = f.optJSONObject("teamwork20")?.optString("integerValue", "0")?.toIntOrNull() ?: 0,
                    emsTransport20 = f.optJSONObject("emsTransport20")?.optString("integerValue", "0")?.toIntOrNull() ?: 0,
                    judgeNotes = f.optJSONObject("judgeNotes")?.optString("stringValue", "").orEmpty(),
                    scoredAtDate = f.optJSONObject("updatedAt")?.optString("stringValue", "").orEmpty().take(10),
                )
                grouped.getOrPut(stName) { mutableListOf() }.add(score)
                totalFetched += 1
            }

            val nextImported = localState.firstAidMeet.importedStationScores.toMutableMap()
            grouped.forEach { (st, list) ->
                val existing = nextImported[st].orEmpty().filterNot { it.id.startsWith("room-") }
                nextImported[st] = existing + list
            }
            val nextState = localState.copy(
                firstAidMeet = localState.firstAidMeet.copy(
                    importedStationScores = nextImported,
                    liveRoom = localState.firstAidMeet.liveRoom.copy(lastSyncedIso = Instant.now().toString()),
                )
            )
            val wsUrl =
                "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/activitiesWorkspaces/$uid"
            pushWorkspaceBlocking(wsUrl, uid, idToken, nextState)
            CloudSyncOutcome(
                success = true,
                updatedState = nextState,
                pulledFromCloud = true,
                message = "Pulled $totalFetched live judge submission(s) across ${grouped.size} station(s)",
            )
        } catch (e: Exception) {
            CloudSyncOutcome(false, null, false, "Live Room sync error: ${e.message ?: "offline"}")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun syncWorkspace(
        context: Context,
        localState: ActivitiesHubState,
        forcePushLocal: Boolean = false,
    ): CloudSyncOutcome = withContext(Dispatchers.IO) {
        val authPair = fetchFreshIdTokenBlocking(context)
            ?: return@withContext CloudSyncOutcome(
                success = false,
                updatedState = null,
                pulledFromCloud = false,
                message = "Cloud Sync session expired — tap Connect in Settings.",
            )

        val (uid, idToken) = authPair
        val wsUrl =
            "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/activitiesWorkspaces/$uid"

        try {
            if (!forcePushLocal) {
                val getConn = (URL(wsUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Authorization", "Bearer $idToken")
                }
                val code = getConn.responseCode
                if (code in 200..299) {
                    val docJson = JSONObject(getConn.inputStream.bufferedReader().use { it.readText() })
                    getConn.disconnect()
                    val fields = docJson.optJSONObject("fields")
                    val remotePayload = fields?.optJSONObject("payloadJson")?.optString("stringValue", "").orEmpty()
                    if (remotePayload.isNotBlank()) {
                        val decodedRemote = ActivitiesSeedAndCodec.decodeFromJson(remotePayload)
                        val merged = mergeWorkspaces(localState, decodedRemote)
                        val remoteNewer = decodedRemote.updatedAtEpochMs > localState.updatedAtEpochMs
                        if (!remoteNewer) {
                            pushWorkspaceBlocking(wsUrl, uid, idToken, merged)
                        }
                        stampSyncTime(context)
                        return@withContext CloudSyncOutcome(
                            success = true,
                            updatedState = merged,
                            pulledFromCloud = remoteNewer,
                            message = "Synced Frontier Activities with Web & Gym-TV",
                        )
                    }
                } else {
                    getConn.disconnect()
                }
            }

            val ok = pushWorkspaceBlocking(wsUrl, uid, idToken, localState)
            if (ok) stampSyncTime(context)
            CloudSyncOutcome(
                success = ok,
                updatedState = null,
                pulledFromCloud = false,
                message = if (ok) "Pushed latest Frontier Activities to Cloud Sync" else "Cloud Sync push failed",
            )
        } catch (e: Exception) {
            CloudSyncOutcome(
                success = false,
                updatedState = null,
                pulledFromCloud = false,
                message = "Offline — local changes saved (${e.message ?: "no signal"})",
            )
        }
    }

    suspend fun publishCoLeadBoard(
        context: Context,
        state: ActivitiesHubState,
        boardCode: String,
        focusedActivityId: String,
        coLeadRoleLabel: String,
        isOpen: Boolean,
    ): Result<com.chadgeist.frontieractivities.util.CoLeadShareBoardState> = withContext(Dispatchers.IO) {
        runCatching {
            val authPair = fetchFreshIdTokenBlocking(context)
                ?: error("Connect your Google account in Settings first to share a Single-Event Co-Lead Portal.")
            val (uid, idToken) = authPair
            val cleanCode = boardCode.trim().uppercase()
            val act = state.activities.firstOrNull { it.id == focusedActivityId }
                ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear }
                ?: state.activities.firstOrNull()
                ?: error("Add or sync an event first before sharing a Single-Event Co-Lead link.")
            val nowIso = Instant.now().toString()
            val planJson = com.chadgeist.frontieractivities.util.V1300CommandSuite.buildPublicCoLeadPlanJson(act)
            val url =
                "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/publicCoLeadBoards/$cleanCode"
            val body = JSONObject().apply {
                put("fields", JSONObject().apply {
                    put("ownerId", JSONObject().put("stringValue", uid))
                    put("boardCode", JSONObject().put("stringValue", cleanCode))
                    put("activityId", JSONObject().put("stringValue", act.id.take(120)))
                    put("eventTitle", JSONObject().put("stringValue", act.title.take(120).ifBlank { "Frontier District Event" }))
                    put("eventDateLabel", JSONObject().put("stringValue", act.targetDate.take(60)))
                    put("venueLabel", JSONObject().put("stringValue", act.venue.ifBlank { state.profile.districtName }.take(160)))
                    put("coLeadRoleLabel", JSONObject().put("stringValue", coLeadRoleLabel.ifBlank { "Event Co-Lead" }.take(120)))
                    put("planJson", JSONObject().put("stringValue", planJson))
                    put("isOpen", JSONObject().put("booleanValue", isOpen))
                    put("updatedAt", JSONObject().put("stringValue", nowIso))
                })
            }
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) {
                    error("Co-Lead Board HTTP ${conn.responseCode}")
                }
                state.coLeadBoard.copy(
                    boardCode = cleanCode,
                    focusedActivityId = act.id,
                    coLeadRoleLabel = coLeadRoleLabel.ifBlank { "Event Co-Lead" },
                    isOpen = isOpen,
                    lastSyncedIso = nowIso,
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun pullCoLeadUpdates(
        context: Context,
        localState: ActivitiesHubState,
    ): CloudSyncOutcome = withContext(Dispatchers.IO) {
        val boardCode = localState.coLeadBoard.boardCode.trim().uppercase()
        if (boardCode.isBlank()) {
            return@withContext CloudSyncOutcome(false, null, false, "Open a Single-Event Co-Lead Share Link first.")
        }
        val authPair = fetchFreshIdTokenBlocking(context)
            ?: return@withContext CloudSyncOutcome(false, null, false, "Connect account in Settings first.")
        val (uid, idToken) = authPair

        val queryUrl =
            "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIRESTORE_DB_ID/documents/publicCoLeadBoards/$boardCode:runQuery"
        val queryBody = JSONObject().apply {
            put("structuredQuery", JSONObject().apply {
                put("from", org.json.JSONArray().put(JSONObject().put("collectionId", "coLeadUpdates")))
                put("where", JSONObject().put("fieldFilter", JSONObject().apply {
                    put("field", JSONObject().put("fieldPath", "boardOwnerId"))
                    put("op", "EQUAL")
                    put("value", JSONObject().put("stringValue", uid))
                }))
            })
        }
        val conn = (URL(queryUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        try {
            conn.outputStream.use { it.write(queryBody.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                return@withContext CloudSyncOutcome(false, null, false, "Could not query Co-Lead Updates (${conn.responseCode})")
            }
            val arr = org.json.JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            val existingById = localState.coLeadBoard.pendingUpdates.associateBy { it.id }
            val pulled = mutableListOf<com.chadgeist.frontieractivities.util.CoLeadProposalItem>()
            for (i in 0 until arr.length()) {
                val docObj = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
                val updId = docObj.optString("name", "clu-$i").substringAfterLast('/')
                val f = docObj.optJSONObject("fields") ?: continue
                val summary = f.optJSONObject("summaryText")?.optString("stringValue", "").orEmpty().trim()
                if (summary.isBlank()) continue
                val prev = existingById[updId]
                pulled += com.chadgeist.frontieractivities.util.CoLeadProposalItem(
                    id = updId,
                    activityId = localState.coLeadBoard.focusedActivityId,
                    coLeadName = f.optJSONObject("coLeadName")?.optString("stringValue", "Event Co-Lead").orEmpty().ifBlank { "Event Co-Lead" },
                    itemKind = f.optJSONObject("itemKind")?.optString("stringValue", com.chadgeist.frontieractivities.util.CoLeadProposalKind.FIELD_NOTE).orEmpty(),
                    targetItemId = f.optJSONObject("targetItemId")?.optString("stringValue", "").orEmpty(),
                    summaryText = summary,
                    proposedDone = f.optJSONObject("proposedDone")?.optBoolean("booleanValue", true) ?: true,
                    status = prev?.status ?: com.chadgeist.frontieractivities.util.CoLeadProposalStatus.PENDING,
                    updatedAtIso = f.optJSONObject("updatedAt")?.optString("stringValue", "").orEmpty(),
                )
            }
            val mergedUpdates = (pulled + localState.coLeadBoard.pendingUpdates).distinctBy { it.id }
            val nextState = localState.copy(
                coLeadBoard = localState.coLeadBoard.copy(
                    pendingUpdates = mergedUpdates,
                    lastSyncedIso = Instant.now().toString(),
                )
            )
            CloudSyncOutcome(
                success = true,
                updatedState = nextState,
                pulledFromCloud = true,
                message = "Pulled ${pulled.size} Co-Lead proposal(s)",
            )
        } catch (e: Exception) {
            CloudSyncOutcome(false, null, false, "Co-Lead portal offline: ${e.message ?: "no signal"}")
        } finally {
            conn.disconnect()
        }
    }
}
