package com.chadgeist.frontieractivities.util

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.ChecklistTask
import com.chadgeist.frontieractivities.model.DateLockStatus
import com.chadgeist.frontieractivities.model.DistrictActivity
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class DeviceGoogleCalendar(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val isPrimary: Boolean,
)

data class ExternalCalendarEvent(
    val uid: String,
    val title: String,
    val startIsoDate: String,
    val location: String = "",
    val description: String = "",
    val calendarName: String = "",
    val suggestedTrack: String = ActivityTrack.CUB_SCOUTS,
    val calendarId: Long = 0L,
)

object GoogleCalendarSyncHelper {

    private const val PREFS_NAME = "frontier_gcal_sync_prefs"
    private const val KEY_AUTO_SYNC = "auto_sync_enabled_v721"
    private const val KEY_SELECTED_CAL_IDS = "selected_calendar_ids"
    private const val KEY_KEYWORD_FILTER = "keyword_filter"

    private val SCOUTING_KEYWORDS_REGEX = Regex(
        """\b(scout|scouts|scouting|cub|cubs|pack|troop|patrol|crew|frontier|hawk\s*mountain|hmc|hmsr|beaver|pinewood|derby|klondike|camporee|day\s*camp|twilight|roundtable|first\s*aid|regatta|raingutter|rocket|webelos|arrow\s*of\s*light|aol|oa|merit\s*badge|blue\s*and\s*gold|court\s*of\s*honor|crossover|district|council)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun isLikelyScoutingEvent(ev: ExternalCalendarEvent): Boolean {
        return SCOUTING_KEYWORDS_REGEX.containsMatchIn("${ev.title} ${ev.location} ${ev.description} ${ev.calendarName}")
    }

    fun hasReadCalendarPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isAutoSyncEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_SYNC, false)

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_SYNC, enabled)
            .apply()
    }

    fun getSavedCalendarIds(context: Context): Set<Long> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_SELECTED_CAL_IDS, emptySet())
            .orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun setSavedCalendarIds(context: Context, ids: Set<Long>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_SELECTED_CAL_IDS, ids.map { it.toString() }.toSet())
            .apply()
    }

    fun getSavedKeywordFilter(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_KEYWORD_FILTER, "")
            .orEmpty()

    fun setSavedKeywordFilter(context: Context, filter: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_KEYWORD_FILTER, filter.trim())
            .apply()
    }

    fun listDeviceCalendars(context: Context): List<DeviceGoogleCalendar> {
        if (!hasReadCalendarPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.VISIBLE,
        )
        val out = mutableListOf<DeviceGoogleCalendar>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                val idxName = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val idxAcct = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                val idxType = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_TYPE)
                val idxPrimary = cursor.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)
                while (cursor.moveToNext()) {
                    val id = if (idxId >= 0) cursor.getLong(idxId) else continue
                    val name = (if (idxName >= 0) cursor.getString(idxName) else null)?.trim().orEmpty()
                    val acct = (if (idxAcct >= 0) cursor.getString(idxAcct) else null)?.trim().orEmpty()
                    val type = (if (idxType >= 0) cursor.getString(idxType) else null)?.trim().orEmpty()
                    val primary = idxPrimary >= 0 && cursor.getInt(idxPrimary) == 1
                    if (name.isNotBlank()) {
                        out += DeviceGoogleCalendar(
                            id = id,
                            displayName = name,
                            accountName = acct,
                            accountType = type,
                            isPrimary = primary,
                        )
                    }
                }
            }
        }
        return out.sortedWith(
            compareByDescending<DeviceGoogleCalendar> { it.accountType == "com.google" }
                .thenByDescending { it.isPrimary }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun queryCalendarEvents(
        context: Context,
        calendarIds: Set<Long>,
        monthsBack: Long = 1L,
        monthsForward: Long = 18L,
        keywordFilter: String = "",
        fallbackTrack: String = ActivityTrack.CUB_SCOUTS,
        maxEvents: Int = 200,
        routing: OrgCalendarRoutingConfig = OrgCalendarRoutingConfig(),
    ): List<ExternalCalendarEvent> {
        if (!hasReadCalendarPermission(context) || calendarIds.isEmpty()) return emptyList()
        val safeCalIds = calendarIds.take(25)
        val zone = ZoneId.systemDefault()
        val startMs = LocalDate.now().minusMonths(monthsBack).atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = LocalDate.now().plusMonths(monthsForward).atStartOfDay(zone).toInstant().toEpochMilli()

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMs)
        ContentUris.appendId(builder, endMs)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.UID_2445,
        )

        val placeholders = safeCalIds.joinToString(",") { "?" }
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN ($placeholders)"
        val selectionArgs = safeCalIds.map { it.toString() }.toTypedArray()

        val needle = keywordFilter.trim().lowercase()
        val results = linkedMapOf<String, ExternalCalendarEvent>()

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val idxEventId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val idxLoc = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                val idxDesc = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
                val idxCalId = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)
                val idxCalName = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                val idxSyncId = cursor.getColumnIndex(CalendarContract.Instances.UID_2445)

                while (cursor.moveToNext()) {
                    if (results.size >= maxEvents) break
                    val calId = if (idxCalId >= 0) cursor.getLong(idxCalId) else continue
                    if (calId !in calendarIds) continue

                    val title = (if (idxTitle >= 0) cursor.getString(idxTitle) else null)?.trim().orEmpty()
                    if (title.isBlank()) continue

                    val beginMs = if (idxBegin >= 0) cursor.getLong(idxBegin) else 0L
                    if (beginMs <= 0L) continue
                    val isAllDay = idxAllDay >= 0 && cursor.getInt(idxAllDay) == 1
                    val isoDate = Instant.ofEpochMilli(beginMs)
                        .atZone(if (isAllDay) ZoneOffset.UTC else zone)
                        .toLocalDate()
                        .toString()

                    val location = (if (idxLoc >= 0) cursor.getString(idxLoc) else null)?.trim().orEmpty()
                    val desc = (if (idxDesc >= 0) cursor.getString(idxDesc) else null)?.trim().orEmpty()
                    val calName = (if (idxCalName >= 0) cursor.getString(idxCalName) else null)?.trim().orEmpty()
                    val syncId = (if (idxSyncId >= 0) cursor.getString(idxSyncId) else null)?.trim().orEmpty()
                    val eventId = if (idxEventId >= 0) cursor.getLong(idxEventId) else 0L

                    if (needle.isNotBlank()) {
                        val hay = "$title $location $desc $calName".lowercase()
                        if (!hay.contains(needle)) continue
                    }

                    val baseUid = syncId.ifBlank { "devcal-$calId-$eventId" }
                    val instanceUid = "$baseUid::$isoDate"
                    val routedTrack = routing.trackForDeviceCalId(calId)
                        ?: inferTrackFromText(title, "$desc $calName", fallbackTrack)
                    if (instanceUid !in results) {
                        results[instanceUid] = ExternalCalendarEvent(
                            uid = instanceUid,
                            title = title,
                            startIsoDate = isoDate,
                            location = location,
                            description = desc,
                            calendarName = calName,
                            suggestedTrack = routedTrack,
                            calendarId = calId,
                        )
                    }
                }
            }
        }
        return results.values.toList()
    }

    /**
     * Pure-Kotlin RFC 5545 .ics (Google Calendar export / feed) parser.
     */
    fun parseIcsEvents(
        rawIcs: String,
        fallbackTrack: String = ActivityTrack.CUB_SCOUTS,
    ): List<ExternalCalendarEvent> {
        if (rawIcs.isBlank()) return emptyList()
        val unfolded = mutableListOf<String>()
        rawIcs.replace("\r\n", "\n").replace("\r", "\n").lines().forEach { line ->
            if ((line.startsWith(" ") || line.startsWith("\t")) && unfolded.isNotEmpty()) {
                unfolded[unfolded.lastIndex] = unfolded.last() + line.drop(1)
            } else {
                unfolded += line
            }
        }

        val events = mutableListOf<ExternalCalendarEvent>()
        var inEvent = false
        var uid = ""
        var summary = ""
        var dtStartRaw = ""
        var location = ""
        var description = ""

        fun unescapeIcs(v: String): String =
            v.replace("\\n", "\n")
                .replace("\\N", "\n")
                .replace("\\,", ",")
                .replace("\\;", ";")
                .replace("\\\\", "\\")
                .trim()

        fun parseIcsDateToIso(rawVal: String): String {
            val clean = rawVal.trim()
            val digits = Regex("""^(\d{4})(\d{2})(\d{2})""").find(clean) ?: return ""
            return "${digits.groupValues[1]}-${digits.groupValues[2]}-${digits.groupValues[3]}"
        }

        for (line in unfolded) {
            val trimmed = line.trim()
            when {
                trimmed.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    uid = ""
                    summary = ""
                    dtStartRaw = ""
                    location = ""
                    description = ""
                }
                trimmed.equals("END:VEVENT", ignoreCase = true) -> {
                    if (inEvent && summary.isNotBlank()) {
                        val iso = parseIcsDateToIso(dtStartRaw)
                        if (iso.isNotBlank()) {
                            val effectiveUid = uid.ifBlank { "ics-${summary.lowercase()}-$iso" }
                            events += ExternalCalendarEvent(
                                uid = "$effectiveUid::$iso",
                                title = summary,
                                startIsoDate = iso,
                                location = location,
                                description = description,
                                calendarName = "Google Calendar (.ics)",
                                suggestedTrack = inferTrackFromText(summary, description, fallbackTrack),
                            )
                        }
                    }
                    inEvent = false
                }
                inEvent -> {
                    val colonIdx = line.indexOf(':')
                    if (colonIdx > 0) {
                        val rawKey = line.substring(0, colonIdx).substringBefore(';').uppercase()
                        val rawVal = line.substring(colonIdx + 1)
                        when (rawKey) {
                            "UID" -> uid = unescapeIcs(rawVal)
                            "SUMMARY" -> summary = unescapeIcs(rawVal)
                            "DTSTART" -> dtStartRaw = rawVal.trim()
                            "LOCATION" -> location = unescapeIcs(rawVal)
                            "DESCRIPTION" -> description = unescapeIcs(rawVal)
                        }
                    }
                }
            }
        }
        return events.distinctBy { it.uid }.sortedBy { it.startIsoDate }
    }

    fun inferTrackFromText(
        title: String,
        details: String = "",
        fallbackTrack: String = ActivityTrack.CUB_SCOUTS,
    ): String {
        val hay = "$title $details".lowercase()
        return when {
            hay.contains("day camp") || hay.contains("twilight camp") -> ActivityTrack.DAY_CAMP
            hay.contains("pinewood") ||
                hay.contains("cub") ||
                hay.contains("pack ") ||
                hay.contains("regatta") ||
                hay.contains("raingutter") ||
                hay.contains("rocket") ||
                hay.contains("webelos") ||
                hay.contains("arrow of light") ||
                hay.contains("spook") -> ActivityTrack.CUB_SCOUTS
            hay.contains("first aid") ||
                hay.contains("klondike") ||
                hay.contains("camporee") ||
                hay.contains("scouts bsa") ||
                hay.contains("troop") ||
                hay.contains("patrol") ||
                hay.contains("merit badge") ||
                hay.contains("order of the arrow") -> ActivityTrack.SCOUTS_BSA
            else -> fallbackTrack
        }
    }

    fun inferSeasonFromIsoDate(isoDate: String): String {
        val date = ActivitiesDomainLogic.parseIsoDate(isoDate) ?: return "Fall"
        return when (date.monthValue) {
            3, 4, 5 -> "Spring"
            6, 7, 8 -> "Summer"
            9, 10, 11 -> "Fall"
            else -> "Winter"
        }
    }

    fun inferCategoryKey(title: String, track: String): String {
        val low = title.lowercase()
        return when {
            low.contains("pinewood") -> "PINEWOOD_DERBY"
            low.contains("first aid") -> "BSA_FIRST_AID"
            track == ActivityTrack.DAY_CAMP -> "DAY_CAMP"
            track == ActivityTrack.CUB_SCOUTS && (low.contains("spring") || low.contains("regatta") || low.contains("rocket")) -> "CUB_SPRING"
            track == ActivityTrack.CUB_SCOUTS && low.contains("fall") -> "CUB_FALL"
            else -> "GCAL_SYNC"
        }
    }

    fun stableActivityIdForCalendarUid(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(uid.trim().toByteArray(Charsets.UTF_8))
            .take(10)
            .joinToString("") { "%02x".format(it) }
        return "gcal-$digest"
    }

    /**
     * Deduplicated upsert of selected Google Calendar / .ics events into ActivitiesHubState.
     * Preserves any existing checklists, budgets, attendance counts, or user edits on previously synced events.
     * When [respectTombstones] is true (background auto-sync), previously deleted events stay deleted.
     */
    fun syncCalendarEventsIntoState(
        state: ActivitiesHubState,
        events: List<ExternalCalendarEvent>,
        overrideTrack: String? = null,
        respectTombstones: Boolean = false,
    ): Pair<ActivitiesHubState, Int> {
        if (events.isEmpty()) return state to 0
        val currentList = state.activities.toMutableList()
        val unTombstoned = state.deletedActivityIds.toMutableSet()
        var affectedCount = 0

        events.forEach { ev ->
            val titleClean = ev.title.trim()
            if (titleClean.isBlank()) return@forEach
            val stableId = stableActivityIdForCalendarUid(ev.uid)
            if (respectTombstones && stableId in unTombstoned) return@forEach

            val parsedDate = ActivitiesDomainLogic.parseIsoDate(ev.startIsoDate)
            val cycleYr = parsedDate?.year ?: state.selectedCycleYear
            val season = inferSeasonFromIsoDate(ev.startIsoDate)
            val track = overrideTrack?.takeIf { it in setOf(ActivityTrack.CUB_SCOUTS, ActivityTrack.SCOUTS_BSA, ActivityTrack.DAY_CAMP) }
                ?: ev.suggestedTrack

            if (!respectTombstones) {
                unTombstoned.remove(stableId)
            }

            val existingIdx = currentList.indexOfFirst { existing ->
                existing.id == stableId ||
                    (existing.googleCalendarEventId.isNotBlank() && existing.googleCalendarEventId == ev.uid) ||
                    (existing.googleCalendarEventId.isBlank() &&
                        existing.title.equals(titleClean, ignoreCase = true) &&
                        existing.targetDate == ev.startIsoDate)
            }

            if (existingIdx >= 0) {
                val prev = currentList[existingIdx]
                if (!respectTombstones) {
                    unTombstoned.remove(prev.id)
                }
                val updated = prev.copy(
                    title = titleClean,
                    targetDate = ev.startIsoDate.ifBlank { prev.targetDate },
                    cycleYear = cycleYr,
                    seasonLabel = season,
                    venue = ev.location.ifBlank { prev.venue },
                    promoNotes = prev.promoNotes.ifBlank { ev.description.take(400) },
                    googleCalendarEventId = ev.uid,
                )
                if (updated != prev) {
                    currentList[existingIdx] = updated
                    affectedCount += 1
                }
            } else {
                val ts = System.currentTimeMillis() + affectedCount
                currentList += DistrictActivity(
                    id = stableId,
                    title = titleClean,
                    track = track,
                    categoryKey = inferCategoryKey(titleClean, track),
                    cycleYear = cycleYr,
                    seasonLabel = season,
                    targetDate = ev.startIsoDate,
                    dateLockStatus = if (track == ActivityTrack.DAY_CAMP) {
                        DateLockStatus.DAY_CAMP_COUNCIL
                    } else {
                        DateLockStatus.NEEDS_DATE
                    },
                    venue = ev.location,
                    promoNotes = ev.description.take(400),
                    googleCalendarEventId = ev.uid,
                    checklist = listOf(
                        ChecklistTask("g1-$ts", "Confirm 18-month date lock with Council Activities Committee"),
                        ChecklistTask("g2-$ts", "Verify venue reservation, COI & SAFE pre-flight"),
                        ChecklistTask("g3-$ts", "Assign Support Team Lead & share promo with District Ambassador"),
                    ),
                )
                affectedCount += 1
            }
        }

        if (affectedCount == 0 && unTombstoned.size == state.deletedActivityIds.size) {
            return state to 0
        }

        val sorted = currentList.sortedWith(
            compareBy<DistrictActivity> { it.targetDate.ifBlank { "9999-99-99" } }
                .thenBy { it.title.lowercase() }
                .thenBy { it.id }
        )
        val nextSelectedYear = if (state.activities.isEmpty() && sorted.isNotEmpty()) {
            val years = sorted.map { it.cycleYear }
            if (state.selectedCycleYear in years) state.selectedCycleYear else years.first()
        } else {
            state.selectedCycleYear
        }

        return state.copy(
            selectedCycleYear = nextSelectedYear,
            activities = sorted,
            deletedActivityIds = unTombstoned.toList(),
        ) to affectedCount
    }

    fun runAutoSyncIfEnabled(
        context: Context,
        state: ActivitiesHubState,
    ): Pair<ActivitiesHubState, Int> {
        if (!isAutoSyncEnabled(context) || !hasReadCalendarPermission(context)) return state to 0
        val r = state.orgCalendarRouting
        val routedIds = listOf(
            r.cubScoutsDeviceCalId,
            r.scoutsBsaDeviceCalId,
            r.dayCampDeviceCalId,
            r.frontierDistrictDeviceCalId,
        ).filter { it > 0L }.toSet()
        val combinedIds = getSavedCalendarIds(context) + routedIds
        if (combinedIds.isEmpty()) return state to 0
        val kw = getSavedKeywordFilter(context)
        val events = queryCalendarEvents(
            context = context,
            calendarIds = combinedIds,
            keywordFilter = kw,
            maxEvents = 120,
            routing = r,
        )
        val filteredForAuto = if (kw.isBlank()) {
            events.filter { ev ->
                (ev.calendarId > 0L && r.trackForDeviceCalId(ev.calendarId) != null) ||
                    isLikelyScoutingEvent(ev)
            }
        } else {
            events
        }
        if (filteredForAuto.isEmpty()) return state to 0
        return syncCalendarEventsIntoState(
            state = state,
            events = filteredForAuto,
            respectTombstones = true,
        )
    }

    fun hasWriteCalendarPermission(context: Context): Boolean =
        hasReadCalendarPermission(context) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun listWritableDeviceCalendars(context: Context): List<DeviceGoogleCalendar> {
        if (!hasReadCalendarPermission(context)) return emptyList()
        val cols = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
        )
        val writable = mutableListOf<DeviceGoogleCalendar>()
        runCatching {
            context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, cols, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val access = c.getInt(5)
                    if (access >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) {
                        val title = c.getString(1)?.trim().orEmpty()
                        if (title.isNotBlank()) {
                            writable += DeviceGoogleCalendar(
                                id = c.getLong(0),
                                displayName = title,
                                accountName = c.getString(2)?.trim().orEmpty(),
                                accountType = c.getString(3)?.trim().orEmpty(),
                                isPrimary = c.getInt(4) == 1,
                            )
                        }
                    }
                }
            }
        }
        return writable.sortedWith(
            compareByDescending<DeviceGoogleCalendar> { it.accountType == "com.google" }
                .thenByDescending { it.isPrimary }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun resolveRoutedCalendarId(
        track: String,
        routing: OrgCalendarRoutingConfig,
        writableCalendars: List<DeviceGoogleCalendar>,
    ): Long {
        val mapped = routing.deviceCalIdForTrack(track)
        if (mapped > 0L && writableCalendars.any { it.id == mapped }) return mapped
        val preferred = writableCalendars.firstOrNull { it.accountType == "com.google" && it.isPrimary }
            ?: writableCalendars.firstOrNull { it.accountType == "com.google" }
            ?: writableCalendars.firstOrNull()
        return preferred?.id ?: 0L
    }

    fun pushAllOrgEventsToMappedCalendars(
        context: Context,
        state: ActivitiesHubState,
        includeGateAlerts: Boolean = true,
    ): Result<Pair<ActivitiesHubState, String>> = runCatching {
        require(hasWriteCalendarPermission(context)) { "Grant Calendar write access first." }
        val writable = listWritableDeviceCalendars(context)
        require(writable.isNotEmpty()) { "No writable Google Calendar found on device." }
        var pushedCount = 0
        val nextActs = state.activities.map { act ->
            if (ActivitiesDomainLogic.parseIsoDate(act.targetDate) == null) {
                act
            } else {
                val targetCalId = resolveRoutedCalendarId(act.track, state.orgCalendarRouting, writable)
                if (targetCalId <= 0L) {
                    act
                } else {
                    pushOrUpdateActivityToDeviceCalendar(
                        context = context,
                        act = act,
                        calendarId = targetCalId,
                        includeGateAlerts = includeGateAlerts,
                    ).getOrNull()?.let { (savedAct, _) ->
                        pushedCount += 1
                        savedAct
                    } ?: act
                }
            }
        }
        state.copy(activities = nextActs) to "Routed & synced $pushedCount scheduled event(s) across mapped Google Calendars"
    }

    fun formatFrontierCalendarNotes(act: DistrictActivity): String = buildString {
        append("Frontier District • ${ActivityTrack.label(act.track)} (${act.cycleYear})\n")
        append("18m Lock: ${DateLockStatus.label(act.dateLockStatus)}\n")
        if (act.feePerYouth > 0.0) append("Fee: $%.2f\n".format(act.feePerYouth))
        if (act.registrationUrl.isNotBlank()) append("Reg URL: ${act.registrationUrl}\n")
        if (act.promoNotes.isNotBlank()) append("\n${act.promoNotes}\n")
        if (act.runOfShow.isNotEmpty()) {
            append("\nRun-of-Show:\n")
            act.runOfShow.take(10).forEach { b -> append("• ${b.timeLabel} ${b.title}\n") }
        }
    }.trim()

    fun pushOrUpdateActivityToDeviceCalendar(
        context: Context,
        act: DistrictActivity,
        calendarId: Long,
        includeGateAlerts: Boolean = true,
    ): Result<Pair<DistrictActivity, String>> = runCatching {
        require(hasWriteCalendarPermission(context)) { "Grant Calendar permission to push directly." }
        val localDay = ActivitiesDomainLogic.parseIsoDate(act.targetDate)
            ?: error("Enter a YYYY-MM-DD Target Date on ${act.title} first.")
        val startMs = localDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val endMs = localDay.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        var rowId = act.deviceCalendarEventId
        if (rowId <= 0L) {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events._ID),
                "${CalendarContract.Events.CALENDAR_ID}=? AND ${CalendarContract.Events.TITLE}=? AND ${CalendarContract.Events.DTSTART}=? AND ${CalendarContract.Events.DELETED}=0",
                arrayOf(calendarId.toString(), act.title.trim(), startMs.toString()),
                null,
            )?.use { cur -> if (cur.moveToFirst()) rowId = cur.getLong(0) }
        }

        val cv = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, act.title.trim())
            put(CalendarContract.Events.EVENT_LOCATION, act.venue.trim())
            put(CalendarContract.Events.DESCRIPTION, formatFrontierCalendarNotes(act))
            put(CalendarContract.Events.DTSTART, startMs)
            put(CalendarContract.Events.DTEND, endMs)
            put(CalendarContract.Events.ALL_DAY, 1)
            put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
        }

        var didUpdate = false
        if (rowId > 0L) {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, rowId)
            didUpdate = runCatching { context.contentResolver.update(uri, cv, null, null) }.getOrDefault(0) > 0
            if (!didUpdate) rowId = 0L
        }
        if (!didUpdate) {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, cv)
                ?: error("Could not insert calendar entry.")
            rowId = ContentUris.parseId(uri)
            if (includeGateAlerts && rowId > 0L) {
                for (mins in listOf(20_160, 2_880)) {
                    runCatching {
                        val rem = ContentValues().apply {
                            put(CalendarContract.Reminders.EVENT_ID, rowId)
                            put(CalendarContract.Reminders.MINUTES, mins)
                            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                        }
                        context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, rem)
                    }
                }
            }
        }

        val linkedUid = act.googleCalendarEventId.ifBlank { "devcal-$calendarId-$rowId::${act.targetDate}" }
        val savedAct = act.copy(deviceCalendarEventId = rowId, googleCalendarEventId = linkedUid)
        savedAct to "${if (didUpdate) "Updated" else "Pushed"} '${act.title}' in Google Calendar"
    }

    fun launchCalendarAppInsert(context: Context, act: DistrictActivity) {
        val localDay = ActivitiesDomainLogic.parseIsoDate(act.targetDate) ?: LocalDate.now().plusMonths(3)
        val startMs = localDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val endMs = localDay.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            putExtra(CalendarContract.Events.TITLE, act.title)
            putExtra(CalendarContract.Events.EVENT_LOCATION, act.venue)
            putExtra(CalendarContract.Events.DESCRIPTION, formatFrontierCalendarNotes(act))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
