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
                put("schemaVersion", JSONObject().put("integerValue", "3"))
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
        return try {
            conn.outputStream.use { it.write(docBody.toString().toByteArray(Charsets.UTF_8)) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn.disconnect()
        }
    }

    fun mergeWorkspaces(local: ActivitiesHubState, remote: ActivitiesHubState): ActivitiesHubState {
        val preferRemoteScalar = remote.updatedAtEpochMs > local.updatedAtEpochMs
        val primary = if (preferRemoteScalar) remote else local
        val secondary = if (preferRemoteScalar) local else remote

        val mergedContacts = ActivitiesSeedAndCodec.mergeAndEnrichLeadershipContacts(
            (primary.leadershipContacts + secondary.leadershipContacts).distinctBy { it.id }
        )
        val mergedActivities = (primary.activities + secondary.activities).distinctBy { it.id }
        val mergedTeam = (primary.teamMembers + secondary.teamMembers).distinctBy { it.id }
        val mergedUnits = (primary.frontierUnits + secondary.frontierUnits).distinctBy { it.unitLabel.lowercase() }
        val mergedScores = (primary.firstAidMeet.patrolScores + secondary.firstAidMeet.patrolScores).distinctBy { it.id }
        val mergedImported = linkedMapOf<String, List<com.chadgeist.frontieractivities.model.FirstAidPatrolScore>>().apply {
            putAll(secondary.firstAidMeet.importedStationScores)
            putAll(primary.firstAidMeet.importedStationScores)
        }
        val mergedTotes = (primary.gearTotes + secondary.gearTotes).distinctBy { it.id }
        val mergedScenarios = (primary.medicalScenarios + secondary.medicalScenarios).distinctBy { it.id }
        val mergedVenues = (primary.venueDirectory + secondary.venueDirectory).distinctBy { it.id }
        val mergedNotes = (primary.meetingNotes + secondary.meetingNotes).distinctBy { it.id }

        return primary.copy(
            leadershipContacts = mergedContacts,
            frontierUnits = mergedUnits,
            activities = mergedActivities,
            teamMembers = mergedTeam,
            firstAidMeet = primary.firstAidMeet.copy(
                patrolScores = mergedScores,
                importedStationScores = mergedImported,
            ),
            gearTotes = mergedTotes,
            medicalScenarios = mergedScenarios,
            venueDirectory = mergedVenues,
            meetingNotes = mergedNotes,
        )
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
}
