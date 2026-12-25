package com.chadgeist.frontieractivities.network

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.util.V500CommandSuite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

data class FieldhouseMergeResult(
    val updatedActivitiesState: ActivitiesHubState,
    val updatedFieldhousePayloadJson: String,
    val activitiesSyncedCount: Int,
    val unitsSyncedCount: Int,
    val summary: String,
)

/**
 * Two-Way Cross-App Sync Bridge with Frontier Fieldhouse (`com.chadgeist.frontierfieldhouse`).
 *
 * Supports both:
 *  1) Live Cloud Cross-Database Sync (`frontier-activities-db` <-> `frontier-fieldhouse-db`
 *     on shared GCP project `single-complex-h3x0l` using the user's Google Auth session), and
 *  2) Offline Pixel-to-Pixel Cross-App Intent / Clipboard Bundle (`FAH1|FIELDHOUSE|{json}`).
 */
object FieldhouseBridgeManager {

    const val FIELDHOUSE_PACKAGE = "com.chadgeist.frontierfieldhouse"
    private const val GCP_PROJECT_ID = "single-complex-h3x0l"
    private const val FIELDHOUSE_DB_ID = "frontier-fieldhouse-db"
    const val BRIDGE_PREFIX = "FAH1|FIELDHOUSE|"

    /**
     * Pure two-way state merger between `ActivitiesHubState` and Frontier Fieldhouse's
     * `FieldhouseState` JSON (`fieldhouseWorkspaces/{uid}.payloadJson`), strictly preserving
     * zero youth PII and Fieldhouse's exact TypeScript/Kotlin schema.
     */
    fun mergeWithFieldhousePayload(
        activitiesState: ActivitiesHubState,
        fieldhousePayloadJson: String,
        today: LocalDate = LocalDate.now(),
    ): FieldhouseMergeResult {
        val fhRoot = runCatching { JSONObject(fieldhousePayloadJson) }.getOrElse { JSONObject() }

        // 1. Pull any new Frontier Packs/Troops from Fieldhouse `units` into ActivitiesHubState
        val existingUnitLabels = activitiesState.frontierUnits.map { it.unitLabel.lowercase(Locale.US) }.toMutableSet()
        val mergedUnits = activitiesState.frontierUnits.toMutableList()
        var unitsAdded = 0
        fhRoot.optJSONArray("units")?.let { uArr ->
            for (i in 0 until uArr.length()) {
                val uo = uArr.optJSONObject(i) ?: continue
                val name = uo.optString("name", "").trim()
                if (name.isNotBlank() && name.lowercase(Locale.US) !in existingUnitLabels) {
                    val uType = if (uo.optString("unitType", "Pack").equals("Troop", true) || name.startsWith("Troop", true)) {
                        "TROOP"
                    } else {
                        "PACK"
                    }
                    val uId = uo.optString("id", "").ifBlank {
                        "unit-${name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-")}"
                    }
                    mergedUnits += DistrictUnitEntry(id = uId, unitLabel = name, unitType = uType)
                    existingUnitLabels += name.lowercase(Locale.US)
                    unitsAdded += 1
                }
            }
        }

        // 2. Pull any retrospective notes written inside Fieldhouse `districtActivities` back into ActivitiesHubState
        val fhActNotesByTitle = mutableMapOf<String, String>()
        val existingFhActivities = fhRoot.optJSONArray("districtActivities") ?: JSONArray()
        for (i in 0 until existingFhActivities.length()) {
            val fo = existingFhActivities.optJSONObject(i) ?: continue
            val titleKey = fo.optString("title", "").trim().lowercase(Locale.US)
            val retro = fo.optString("retrospectiveNotes", "").trim()
            if (titleKey.isNotBlank() && retro.isNotBlank()) {
                fhActNotesByTitle[titleKey] = retro
            }
        }

        val updatedActivities = activitiesState.activities.map { act ->
            val fhRetro = fhActNotesByTitle[act.title.trim().lowercase(Locale.US)].orEmpty()
            if (fhRetro.isNotBlank() && act.aarNotes.isBlank()) {
                act.copy(aarNotes = fhRetro)
            } else {
                act
            }
        }

        // 3. Push current-cycle Frontier District Activities into Fieldhouse `districtActivities` & `milestones`
        val cycleActivities = updatedActivities.filter { it.cycleYear == activitiesState.selectedCycleYear }
        val fhCardsById = linkedMapOf<String, JSONObject>()
        for (i in 0 until existingFhActivities.length()) {
            val fo = existingFhActivities.optJSONObject(i) ?: continue
            fhCardsById[fo.optString("id", "fh-act-$i")] = fo
        }

        cycleActivities.forEach { act ->
            val cardId = "fah-sync-${act.categoryKey.lowercase(Locale.US)}-${act.cycleYear}"
            val leadName = activitiesState.teamMembers.firstOrNull { it.id == act.leadMemberId }?.name
                ?: activitiesState.profile.name
            val stage = when {
                act.aarKeep.isNotBlank() || act.aarFix.isNotBlank() -> "Retrospective"
                act.dateLockStatus == DateLockStatus.COUNCIL_LOCKED -> "Ready / Active"
                else -> "Planning"
            }
            val gearSummary = activitiesState.gearTotes.joinToString(", ") { "${it.label} (${it.status})" }.take(240)
            val retroCombined = listOf(
                act.aarKeep.takeIf { it.isNotBlank() }?.let { "Keep: $it" },
                act.aarFix.takeIf { it.isNotBlank() }?.let { "Improve: $it" },
                act.aarNotes.takeIf { it.isNotBlank() },
            ).filterNotNull().joinToString(" | ").take(500)

            val checklistArr = JSONArray().apply {
                act.checklist.take(12).forEach { ck ->
                    put(
                        JSONObject()
                            .put("id", ck.id)
                            .put("label", ck.title)
                            .put("completed", ck.done)
                    )
                }
            }

            fhCardsById[cardId] = JSONObject()
                .put("id", cardId)
                .put("title", act.title)
                .put("dateLabel", act.targetDate.ifBlank { "${act.seasonLabel} ${act.cycleYear} (TBD)" })
                .put("stage", stage)
                .put("isFrontier", true)
                .put("volunteerLeads", leadName)
                .put("gearBins", gearSummary)
                .put("facilityNotes", act.venue.ifBlank { "Frontier District Venue TBD" })
                .put("patrolCount", act.checkedInUnits.coerceAtLeast(act.expectedUnits))
                .put("retrospectiveNotes", retroCombined)
                .put("checklist", checklistArr)
        }

        val nextFhActivitiesArr = JSONArray().apply {
            fhCardsById.values.forEach { put(it) }
        }
        fhRoot.put("districtActivities", nextFhActivitiesArr)

        // Update Fieldhouse `milestones` for locked Frontier activity dates + next 2nd-Wed Roundtable
        val existingMilestones = fhRoot.optJSONArray("milestones") ?: JSONArray()
        val milestonesById = linkedMapOf<String, JSONObject>()
        for (i in 0 until existingMilestones.length()) {
            val mo = existingMilestones.optJSONObject(i) ?: continue
            milestonesById[mo.optString("id", "ms-$i")] = mo
        }
        cycleActivities.filter { it.targetDate.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) }.forEach { act ->
            val msId = "fah-ms-${act.id}"
            milestonesById[msId] = JSONObject()
                .put("id", msId)
                .put("title", "Frontier Activity: ${act.title}")
                .put("date", act.targetDate)
                .put("category", "Roundtable")
                .put("isFrontier", true)
                .put("location", act.venue)
        }
        fhRoot.optJSONObject("roundtable")?.let { rtObj ->
            val nextRt = V500CommandSuite.computeRoundtableSchedule(today).nextDate.toString()
            if (rtObj.optString("nextMeetingDate", "").isBlank()) {
                rtObj.put("nextMeetingDate", nextRt)
            }
        }
        fhRoot.put("milestones", JSONArray().apply { milestonesById.values.forEach { put(it) } })
        fhRoot.put("updatedAt", Instant.now().toString())
        if (!fhRoot.has("schemaVersion")) fhRoot.put("schemaVersion", 3)
        if (!fhRoot.has("frontierOnlyFilter")) fhRoot.put("frontierOnlyFilter", true)

        val nextActivitiesState = activitiesState.copy(
            frontierUnits = mergedUnits,
            activities = updatedActivities,
            lastFieldhouseSyncIso = Instant.now().toString(),
        )

        return FieldhouseMergeResult(
            updatedActivitiesState = nextActivitiesState,
            updatedFieldhousePayloadJson = fhRoot.toString(),
            activitiesSyncedCount = cycleActivities.size,
            unitsSyncedCount = mergedUnits.size,
            summary = "Synced ${cycleActivities.size} Frontier activities & ${mergedUnits.size} units with Frontier Fieldhouse" +
                (if (unitsAdded > 0) " (+$unitsAdded new unit(s))" else ""),
        )
    }

    /**
     * Builds a compact offline Pixel-to-Pixel cross-app sync bundle (`FAH1|FIELDHOUSE|{json}`)
     * that can be beamed straight to `com.chadgeist.frontierfieldhouse` or copied to clipboard.
     */
    fun buildOfflineBridgeBundle(state: ActivitiesHubState, today: LocalDate = LocalDate.now()): String {
        val rt = V500CommandSuite.computeRoundtableSchedule(today)
        val obj = JSONObject().apply {
            put("sourceApp", "FrontierActivitiesHub")
            put("version", "7.0.0")
            put("cycleYear", state.selectedCycleYear)
            put("nextRoundtableDate", rt.nextDate.toString())
            put("units", JSONArray().apply {
                state.frontierUnits.forEach { u ->
                    put(JSONObject().put("id", u.id).put("unitLabel", u.unitLabel).put("unitType", u.unitType))
                }
            })
            put("activities", JSONArray().apply {
                state.activities.filter { it.cycleYear == state.selectedCycleYear }.forEach { a ->
                    put(
                        JSONObject()
                            .put("id", a.id)
                            .put("title", a.title)
                            .put("targetDate", a.targetDate)
                            .put("dateLockStatus", a.dateLockStatus)
                            .put("venue", a.venue)
                            .put("checkedInUnits", a.checkedInUnits)
                            .put("checkedInYouth", a.checkedInYouth)
                    )
                }
            })
        }
        return BRIDGE_PREFIX + obj.toString()
    }

    fun parseIncomingBridgeBundle(state: ActivitiesHubState, rawPayload: String): ActivitiesHubState? {
        val clean = rawPayload.trim()
        val jsonPart = when {
            clean.startsWith(BRIDGE_PREFIX) -> clean.removePrefix(BRIDGE_PREFIX)
            clean.startsWith("{") && clean.contains("districtActivities") -> clean
            else -> return null
        }
        if (clean.startsWith("{") && clean.contains("districtActivities")) {
            return mergeWithFieldhousePayload(state, jsonPart).updatedActivitiesState
        }
        return runCatching {
            val root = JSONObject(jsonPart)
            val existingLabels = state.frontierUnits.map { it.unitLabel.lowercase(Locale.US) }.toMutableSet()
            val nextUnits = state.frontierUnits.toMutableList()
            root.optJSONArray("units")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val lbl = o.optString("unitLabel", o.optString("name", "")).trim()
                    if (lbl.isNotBlank() && lbl.lowercase(Locale.US) !in existingLabels) {
                        val tp = if (lbl.startsWith("Troop", true)) "TROOP" else "PACK"
                        nextUnits += DistrictUnitEntry(
                            id = o.optString("id", "unit-${nextUnits.size + 1}"),
                            unitLabel = lbl,
                            unitType = tp,
                        )
                        existingLabels += lbl.lowercase(Locale.US)
                    }
                }
            }
            state.copy(
                frontierUnits = nextUnits,
                lastFieldhouseSyncIso = Instant.now().toString(),
            )
        }.getOrNull()
    }

    fun beamOfflineBundleToFieldhouse(context: Context, state: ActivitiesHubState): String {
        val bundle = buildOfflineBridgeBundle(state)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Frontier Fieldhouse Sync Bundle", bundle))

        val directIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage(FIELDHOUSE_PACKAGE)
            putExtra(Intent.EXTRA_SUBJECT, "Frontier Activities Hub v7.0.0 Sync")
            putExtra(Intent.EXTRA_TEXT, bundle)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(directIntent) }.isSuccess) {
            return "Beamed District Activities bundle to Frontier Fieldhouse ✓"
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(FIELDHOUSE_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchIntent != null && runCatching { context.startActivity(launchIntent) }.isSuccess) {
            return "Copied sync bundle & opened Frontier Fieldhouse ✓"
        }
        return "Copied Fieldhouse sync bundle to clipboard ✓"
    }

    /**
     * Live Two-Way Cloud Cross-Database Sync against `frontier-fieldhouse-db` (`fieldhouseWorkspaces/{uid}`)
     * on the shared `single-complex-h3x0l` Firebase project!
     */
    suspend fun syncWithFrontierFieldhouseCloud(
        context: Context,
        localState: ActivitiesHubState,
    ): CloudSyncOutcome = withContext(Dispatchers.IO) {
        val tokenPair = CloudSyncManager.getFreshUidAndIdToken(context)
            ?: return@withContext CloudSyncOutcome(
                success = false,
                updatedState = null,
                pulledFromCloud = false,
                message = "Sign in to Google Cloud Sync first (or use Offline Fieldhouse Beam).",
            )
        val (uid, idToken) = tokenPair
        val docUrl = "https://firestore.googleapis.com/v1/projects/$GCP_PROJECT_ID/databases/$FIELDHOUSE_DB_ID/documents/fieldhouseWorkspaces/$uid"

        try {
            val getConn = (URL(docUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            val (existingPayload, existingSchemaVer, existsRemote) = try {
                if (getConn.responseCode == 404) {
                    Triple("{}", 3, false)
                } else if (getConn.responseCode !in 200..299) {
                    return@withContext CloudSyncOutcome(
                        success = false,
                        updatedState = null,
                        pulledFromCloud = false,
                        message = "Fieldhouse DB HTTP ${getConn.responseCode}",
                    )
                } else {
                    val raw = getConn.inputStream.bufferedReader().use { it.readText() }
                    val doc = JSONObject(raw)
                    val fields = doc.optJSONObject("fields")
                    val pJson = fields?.optJSONObject("payloadJson")?.optString("stringValue", "{}") ?: "{}"
                    val sVer = fields?.optJSONObject("schemaVersion")?.optString("integerValue", "3")?.toIntOrNull() ?: 3
                    Triple(pJson, sVer, true)
                }
            } finally {
                getConn.disconnect()
            }

            val merged = mergeWithFieldhousePayload(localState, existingPayload)
            // Respect fieldhouseWorkspaces firestore.rules payloadJson <= 250000 chars
            if (merged.updatedFieldhousePayloadJson.length <= 248_000 && existsRemote) {
                val nowIso = Instant.now().toString()
                val firestoreBody = JSONObject().apply {
                    put(
                        "fields",
                        JSONObject()
                            .put("ownerId", JSONObject().put("stringValue", uid))
                            .put("payloadJson", JSONObject().put("stringValue", merged.updatedFieldhousePayloadJson))
                            .put("schemaVersion", JSONObject().put("integerValue", existingSchemaVer.toString()))
                            .put("updatedAt", JSONObject().put("stringValue", nowIso))
                    )
                }
                val patchConn = (URL(docUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "PATCH"
                    connectTimeout = 12_000
                    readTimeout = 12_000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $idToken")
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                try {
                    patchConn.outputStream.use { it.write(firestoreBody.toString().toByteArray(Charsets.UTF_8)) }
                    if (patchConn.responseCode !in 200..299) {
                        return@withContext CloudSyncOutcome(
                            success = true,
                            updatedState = merged.updatedActivitiesState,
                            pulledFromCloud = true,
                            message = "${merged.summary} (pulled Fieldhouse data)",
                        )
                    }
                } finally {
                    patchConn.disconnect()
                }
            }

            CloudSyncOutcome(
                success = true,
                updatedState = merged.updatedActivitiesState,
                pulledFromCloud = true,
                message = if (existsRemote) "${merged.summary} ✓" else "Local Activities ready — sign into Frontier Fieldhouse once to initialize its cloud doc.",
            )
        } catch (e: Exception) {
            CloudSyncOutcome(
                success = false,
                updatedState = null,
                pulledFromCloud = false,
                message = "Fieldhouse sync offline: ${e.message?.take(60) ?: "check connection"}",
            )
        }
    }
}
