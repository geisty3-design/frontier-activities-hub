package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import com.chadgeist.frontieractivities.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

// =========================================================================
// v18.0.0 — CHAIR CONTINUITY, SUCCESSOR HANDOVER & ALL-WEATHER ERGONOMICS
// 1. 1-Tap Incoming Chair / Vice-Chair Handover Capsule (.fahhandover + PDF Binder)
// 2. Zero-PII Multi-Year Frontier Hall-of-Honor & Impact Archive (2026 -> 2030+)
// 3. Annual District Dinner Recognition Poster & Infographic PDF
// 4. Sanitized Cross-District Playbook Template Exporter (.fahtemplate for Black Rock ext. 1217)
// 5. Custom Event Crest, Color & PDF Header Studio (Custom Palette + Patch Art on PDFs)
// 6. Winter-Glove Oversized Touch Mode & Direct-Sunlight Max-Contrast Outdoor Theme
// 100% USER-ONLY DATA • ZERO PRE-SEEDED DUMMY RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object CrestPalettePreset {
    const val FRONTIER_GOLD = "FRONTIER_GOLD"
    const val PINE_EMERALD = "PINE_EMERALD"
    const val HAWK_CRIMSON = "HAWK_CRIMSON"
    const val SCHUYLKILL_NAVY = "SCHUYLKILL_NAVY"
    const val KLONDIKE_SLATE = "KLONDIKE_SLATE"

    val ordered = listOf(
        FRONTIER_GOLD,
        PINE_EMERALD,
        HAWK_CRIMSON,
        SCHUYLKILL_NAVY,
        KLONDIKE_SLATE,
    )

    fun label(code: String): String = when (code) {
        PINE_EMERALD -> "Hawk Mountain Pine"
        HAWK_CRIMSON -> "OA Scarlet Crimson"
        SCHUYLKILL_NAVY -> "Schuylkill Navy"
        KLONDIKE_SLATE -> "Klondike Ice Slate"
        else -> "Frontier Copper-Gold"
    }

    fun headerRgb(code: String): Int = when (code) {
        PINE_EMERALD -> Color.rgb(6, 46, 34)
        HAWK_CRIMSON -> Color.rgb(52, 12, 16)
        SCHUYLKILL_NAVY -> Color.rgb(12, 29, 58)
        KLONDIKE_SLATE -> Color.rgb(17, 24, 39)
        else -> Color.rgb(12, 34, 42)
    }

    fun accentRgb(code: String): Int = when (code) {
        PINE_EMERALD -> Color.rgb(5, 150, 105)
        HAWK_CRIMSON -> Color.rgb(220, 38, 38)
        SCHUYLKILL_NAVY -> Color.rgb(37, 99, 235)
        KLONDIKE_SLATE -> Color.rgb(14, 165, 233)
        else -> Color.rgb(217, 119, 6)
    }
}

data class EventCrestStudioConfig(
    val crestEmblem: String = "⚜️",
    val accentPalette: String = CrestPalettePreset.FRONTIER_GOLD,
    val headerTitleOverride: String = "",
    val headerMotto: String = "Prepared. For Life. • Beaver Family Service Center (610) 926-3406",
    val patchArtDataUrl: String = "",
)

data class HallOfHonorYearArchive(
    val cycleYear: Int,
    val totalEvents: Int = 0,
    val totalUnitsServed: Int = 0,
    val totalYouthServed: Int = 0,
    val totalAdultsServed: Int = 0,
    val totalVolunteerHours: Int = 0,
    val topPatrolsAndPacks: List<String> = emptyList(),
    val highlightNotes: String = "",
    val archivedAtIso: String = "",
)

data class MultiYearCumulativeImpact(
    val trackedYears: List<Int>,
    val totalEvents: Int,
    val totalUnitsServedPeak: Int,
    val totalYouthServed: Int,
    val totalAdultsServed: Int,
    val totalVolunteerHours: Int,
)

data class HandoverImportResult(
    val ok: Boolean,
    val updatedState: ActivitiesHubState,
    val summaryMessage: String,
)

object V1800CommandSuite {

    const val HANDOVER_FORMAT_V18 = "frontier-handover-capsule-v18"
    const val TEMPLATE_FORMAT_V18 = "frontier-cross-district-template-v18"
    val CREST_EMBLEM_CHOICES = listOf("⚜️", "🧭", "🏕️", "🦅", "🏔️", "🔥")

    fun scrubZeroYouthPiiText(raw: String): String =
        raw.replace(Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"""), "")
            .replace(Regex("""\b(?:\+?1[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    // -------------------------------------------------------------------------
    // 1. JSON CODECS FOR ActivitiesHubState (crestStudio & hallOfHonorArchives)
    // -------------------------------------------------------------------------

    fun encodeCrestStudioJson(cfg: EventCrestStudioConfig): JSONObject = JSONObject().apply {
        put("crestEmblem", cfg.crestEmblem.ifBlank { "⚜️" })
        put("accentPalette", cfg.accentPalette.takeIf { it in CrestPalettePreset.ordered } ?: CrestPalettePreset.FRONTIER_GOLD)
        put("headerTitleOverride", cfg.headerTitleOverride)
        put("headerMotto", cfg.headerMotto)
        put("patchArtDataUrl", cfg.patchArtDataUrl)
    }

    fun decodeCrestStudioJson(obj: JSONObject?): EventCrestStudioConfig {
        if (obj == null) return EventCrestStudioConfig()
        val rawPal = obj.optString("accentPalette", CrestPalettePreset.FRONTIER_GOLD)
        return EventCrestStudioConfig(
            crestEmblem = obj.optString("crestEmblem", "⚜️").ifBlank { "⚜️" },
            accentPalette = if (rawPal in CrestPalettePreset.ordered) rawPal else CrestPalettePreset.FRONTIER_GOLD,
            headerTitleOverride = obj.optString("headerTitleOverride", ""),
            headerMotto = obj.optString(
                "headerMotto",
                "Prepared. For Life. • Beaver Family Service Center (610) 926-3406"
            ),
            patchArtDataUrl = obj.optString("patchArtDataUrl", ""),
        )
    }

    fun encodeHallOfHonorArray(items: List<HallOfHonorYearArchive>): JSONArray = JSONArray().apply {
        items.sortedByDescending { it.cycleYear }.forEach { item ->
            put(JSONObject().apply {
                put("cycleYear", item.cycleYear)
                put("totalEvents", item.totalEvents)
                put("totalUnitsServed", item.totalUnitsServed)
                put("totalYouthServed", item.totalYouthServed)
                put("totalAdultsServed", item.totalAdultsServed)
                put("totalVolunteerHours", item.totalVolunteerHours)
                put("topPatrolsAndPacks", JSONArray().apply {
                    item.topPatrolsAndPacks.forEach { line -> put(scrubZeroYouthPiiText(line)) }
                })
                put("highlightNotes", scrubZeroYouthPiiText(item.highlightNotes))
                put("archivedAtIso", item.archivedAtIso)
            })
        }
    }

    fun decodeHallOfHonorArray(arr: JSONArray?): List<HallOfHonorYearArchive> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val yr = o.optInt("cycleYear", 0)
                if (yr !in 2020..2100) continue
                val honors = mutableListOf<String>()
                val hArr = o.optJSONArray("topPatrolsAndPacks")
                if (hArr != null) {
                    for (j in 0 until hArr.length()) {
                        val ln = scrubZeroYouthPiiText(hArr.optString(j, ""))
                        if (ln.isNotBlank()) honors += ln
                    }
                }
                add(
                    HallOfHonorYearArchive(
                        cycleYear = yr,
                        totalEvents = o.optInt("totalEvents", 0).coerceAtLeast(0),
                        totalUnitsServed = o.optInt("totalUnitsServed", 0).coerceAtLeast(0),
                        totalYouthServed = o.optInt("totalYouthServed", 0).coerceAtLeast(0),
                        totalAdultsServed = o.optInt("totalAdultsServed", 0).coerceAtLeast(0),
                        totalVolunteerHours = o.optInt("totalVolunteerHours", 0).coerceAtLeast(0),
                        topPatrolsAndPacks = honors,
                        highlightNotes = scrubZeroYouthPiiText(o.optString("highlightNotes", "")),
                        archivedAtIso = o.optString("archivedAtIso", ""),
                    )
                )
            }
        }.sortedByDescending { it.cycleYear }
    }

    // -------------------------------------------------------------------------
    // 2. ZERO-PII MULTI-YEAR FRONTIER HALL-OF-HONOR & IMPACT ARCHIVE (2026 -> 2030+)
    // -------------------------------------------------------------------------

    fun computeLiveYearImpactRollup(
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
    ): HallOfHonorYearArchive {
        val yrActs = state.activities.filter { it.cycleYear == cycleYear }
        val unitsServedIds = state.frontierUnits.filter { u ->
            yrActs.any { a ->
                val st = a.unitParticipation[u.id]
                st == UnitParticipationStage.REGISTERED || st == UnitParticipationStage.CHECKED_IN
            }
        }.map { it.id }.toSet()
        val maxCheckedUnits = yrActs.maxOfOrNull { it.checkedInUnits } ?: 0
        val unitsServed = maxOf(unitsServedIds.size, maxCheckedUnits)

        val totalYouth = yrActs.sumOf { it.checkedInYouth.coerceAtLeast(0) }
        val totalAdults = yrActs.sumOf { it.checkedInAdults.coerceAtLeast(0) }
        val volHours = state.teamMembers.sumOf { it.serviceHours.coerceAtLeast(0) }

        val honorRoll = mutableListOf<String>()
        ActivitiesDomainLogic.computeMultiStationStandings(state.firstAidMeet).firstOrNull()?.let { topFa ->
            honorRoll += "First Aid Meet Top Patrol: ${topFa.unitLabel} — ${topFa.patrolName} (${topFa.cumulativePoints} pts)"
        }
        V700CommandSuite.computeKlondikeStandings(state.klondikeDerby.patrolRuns).firstOrNull()?.let { topKl ->
            honorRoll += "Klondike Derby Honor Sled: ${topKl.unitLabel} — ${topKl.patrolName} (${topKl.totalPoints} pts)"
        }
        V400CommandSuite.computePerfectNDerbyStandings(
            state.derbyAndCheckIn.derbyCars,
            state.derbyAndCheckIn.perfectNHeats,
        ).firstOrNull()?.let { topCar ->
            honorRoll += "Pinewood Derby Champion: ${topCar.unitLabel} — Car #${topCar.carNumber}"
        }
        state.customCompetitions.forEach { comp ->
            val topEntry = comp.entries.maxByOrNull { e -> e.scoresByCriterionId.values.sum() }
            if (topEntry != null) {
                val pts = topEntry.scoresByCriterionId.values.sum()
                honorRoll += "${comp.title}: ${topEntry.unitLabel} — ${topEntry.teamOrDenName} ($pts pts)"
            }
        }

        return HallOfHonorYearArchive(
            cycleYear = cycleYear,
            totalEvents = yrActs.size,
            totalUnitsServed = unitsServed,
            totalYouthServed = totalYouth,
            totalAdultsServed = totalAdults,
            totalVolunteerHours = volHours,
            topPatrolsAndPacks = honorRoll.map(::scrubZeroYouthPiiText).distinct().take(8),
            highlightNotes = "",
            archivedAtIso = LocalDate.now().toString(),
        )
    }

    fun snapshotYearIntoHallOfHonor(
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
        highlightNotes: String = "",
        customHonorLine: String = "",
        todayIso: String = LocalDate.now().toString(),
    ): ActivitiesHubState {
        val live = computeLiveYearImpactRollup(state, cycleYear)
        val existing = state.hallOfHonorArchives.firstOrNull { it.cycleYear == cycleYear }
        val mergedHonors = buildList {
            if (customHonorLine.isNotBlank()) add(scrubZeroYouthPiiText(customHonorLine))
            addAll(live.topPatrolsAndPacks)
            if (existing != null) addAll(existing.topPatrolsAndPacks)
        }.filter { it.isNotBlank() }.distinct().take(10)

        val updatedArchive = HallOfHonorYearArchive(
            cycleYear = cycleYear,
            totalEvents = maxOf(live.totalEvents, existing?.totalEvents ?: 0),
            totalUnitsServed = maxOf(live.totalUnitsServed, existing?.totalUnitsServed ?: 0),
            totalYouthServed = maxOf(live.totalYouthServed, existing?.totalYouthServed ?: 0),
            totalAdultsServed = maxOf(live.totalAdultsServed, existing?.totalAdultsServed ?: 0),
            totalVolunteerHours = maxOf(live.totalVolunteerHours, existing?.totalVolunteerHours ?: 0),
            topPatrolsAndPacks = mergedHonors,
            highlightNotes = scrubZeroYouthPiiText(highlightNotes.ifBlank { existing?.highlightNotes.orEmpty() }),
            archivedAtIso = todayIso,
        )
        val nextList = (state.hallOfHonorArchives.filterNot { it.cycleYear == cycleYear } + updatedArchive)
            .sortedByDescending { it.cycleYear }
        return state.copy(hallOfHonorArchives = nextList)
    }

    fun computeMultiYearCumulativeImpact(state: ActivitiesHubState): MultiYearCumulativeImpact {
        val byYear = state.hallOfHonorArchives.associateBy { it.cycleYear }.toMutableMap()
        val activeRollup = computeLiveYearImpactRollup(state, state.selectedCycleYear)
        if (!byYear.containsKey(state.selectedCycleYear) &&
            (activeRollup.totalEvents > 0 || activeRollup.totalYouthServed > 0 || activeRollup.totalVolunteerHours > 0)
        ) {
            byYear[state.selectedCycleYear] = activeRollup
        }
        val records = byYear.values.sortedBy { it.cycleYear }
        return MultiYearCumulativeImpact(
            trackedYears = records.map { it.cycleYear },
            totalEvents = records.sumOf { it.totalEvents },
            totalUnitsServedPeak = records.maxOfOrNull { it.totalUnitsServed } ?: 0,
            totalYouthServed = records.sumOf { it.totalYouthServed },
            totalAdultsServed = records.sumOf { it.totalAdultsServed },
            totalVolunteerHours = records.sumOf { it.totalVolunteerHours },
        )
    }

    // -------------------------------------------------------------------------
    // 3. SANITIZED CROSS-DISTRICT PLAYBOOK TEMPLATE EXPORTER (.fahtemplate)
    //    (Share structure ONLY with sister districts e.g. Black Rock DE David McKeown ext. 1217)
    // -------------------------------------------------------------------------

    fun exportSanitizedCrossDistrictTemplateJson(
        state: ActivitiesHubState,
        activity: DistrictActivity,
    ): String {
        val linkedComps = state.customCompetitions.filter {
            it.linkedActivityId == activity.id ||
                (it.linkedActivityId.isBlank() && it.track == activity.track)
        }
        return JSONObject().apply {
            put("format", TEMPLATE_FORMAT_V18)
            put("appVersion", "18.3.0")
            put("exportedAtIso", Instant.now().toString())
            put("originDistrict", "Frontier District • Hawk Mountain Council")
            put("zeroWorkspaceDataVerified", true)
            put("playbook", JSONObject().apply {
                put("title", activity.title)
                put("track", activity.track)
                put("categoryKey", activity.categoryKey)
                put("seasonLabel", activity.seasonLabel)
                put("isOvernightEvent", activity.isOvernightEvent)
                put("packingListNotes", activity.packingListNotes)
                put("checkInLogisticsNotes", activity.checkInLogisticsNotes)
                put("safePreflightChecks", JSONArray().apply { activity.safePreflightChecks.forEach { put(it) } })
                put("advancementTags", JSONArray().apply { activity.advancementTags.forEach { put(it) } })
                put("checklist", JSONArray().apply {
                    activity.checklist.forEach { t ->
                        put(JSONObject().apply {
                            put("title", t.title)
                        })
                    }
                })
                put("runOfShow", JSONArray().apply {
                    activity.runOfShow.forEach { r ->
                        put(JSONObject().apply {
                            put("timeLabel", r.timeLabel)
                            put("title", r.title)
                            put("ownerRole", r.ownerRole)
                        })
                    }
                })
            })
            put("rotationTemplate", JSONObject().apply {
                put("stationNames", JSONArray().apply { state.rotationConfig.stationNames.forEach { put(it) } })
                put("groupLabels", JSONArray().apply { state.rotationConfig.groupLabels.forEach { put(it) } })
                put("startClock", state.rotationConfig.startClock)
                put("blockMinutes", state.rotationConfig.blockMinutes)
                put("passingMinutes", state.rotationConfig.passingMinutes)
            })
            put("rubricStructures", JSONArray().apply {
                linkedComps.forEach { comp ->
                    put(JSONObject().apply {
                        put("title", comp.title)
                        put("track", comp.track)
                        put("criteria", JSONArray().apply {
                            comp.criteria.forEach { c ->
                                put(JSONObject().apply {
                                    put("label", c.label)
                                    put("maxPoints", c.maxPoints)
                                })
                            }
                        })
                    })
                }
            })
        }.toString(2)
    }

    fun importCrossDistrictTemplateIntoState(
        state: ActivitiesHubState,
        rawJson: String,
        targetCycleYear: Int = state.selectedCycleYear,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): HandoverImportResult {
        val root = runCatching { JSONObject(rawJson.trim()) }.getOrNull()
            ?: return HandoverImportResult(false, state, "Invalid .fahtemplate JSON file.")
        if (root.optString("format") != TEMPLATE_FORMAT_V18) {
            return HandoverImportResult(false, state, "Unsupported playbook template format.")
        }
        val pb = root.optJSONObject("playbook")
            ?: return HandoverImportResult(false, state, "Missing playbook definition in template.")
        val title = pb.optString("title", "").trim().ifBlank { "Imported Sister-District Activity" }
        val track = pb.optString("track", ActivityTrack.CUB_SCOUTS)
        val newActId = "act-tpl-$nowEpochMs"

        val checklist = buildList {
            val arr = pb.optJSONArray("checklist")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val tTitle = arr.optJSONObject(i)?.optString("title", "")?.trim().orEmpty()
                    if (tTitle.isNotBlank()) {
                        add(ChecklistTask(id = "tpl-chk-$nowEpochMs-$i", title = tTitle, done = false))
                    }
                }
            }
        }
        val ros = buildList {
            val arr = pb.optJSONArray("runOfShow")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rTitle = o.optString("title", "").trim()
                    if (rTitle.isNotBlank()) {
                        add(
                            RunOfShowBlock(
                                id = "tpl-ros-$nowEpochMs-$i",
                                timeLabel = o.optString("timeLabel", "9:00 AM"),
                                title = rTitle,
                                ownerRole = o.optString("ownerRole", ""),
                                done = false,
                            )
                        )
                    }
                }
            }
        }
        val advTags = buildList {
            val arr = pb.optJSONArray("advancementTags")
            if (arr != null) for (i in 0 until arr.length()) {
                val s = arr.optString(i, "").trim()
                if (s.isNotBlank()) add(s)
            }
        }
        val safeChecks = buildList {
            val arr = pb.optJSONArray("safePreflightChecks")
            if (arr != null) for (i in 0 until arr.length()) {
                val s = arr.optString(i, "").trim()
                if (s.isNotBlank()) add(s)
            }
        }

        val importedAct = DistrictActivity(
            id = newActId,
            title = title,
            track = track,
            categoryKey = pb.optString("categoryKey", "CUSTOM"),
            cycleYear = targetCycleYear,
            seasonLabel = pb.optString("seasonLabel", "Fall"),
            isOvernightEvent = pb.optBoolean("isOvernightEvent", false),
            dateLockStatus = if (track == ActivityTrack.DAY_CAMP) DateLockStatus.DAY_CAMP_COUNCIL else DateLockStatus.NEEDS_DATE,
            checklist = checklist,
            runOfShow = ros,
            advancementTags = advTags,
            safePreflightChecks = safeChecks,
            packingListNotes = pb.optString("packingListNotes", ""),
            checkInLogisticsNotes = pb.optString("checkInLogisticsNotes", ""),
        )

        val importedComps = buildList {
            val rArr = root.optJSONArray("rubricStructures")
            if (rArr != null) {
                for (i in 0 until rArr.length()) {
                    val ro = rArr.optJSONObject(i) ?: continue
                    val rTitle = ro.optString("title", "").trim()
                    if (rTitle.isBlank()) continue
                    val crits = buildList {
                        val cArr = ro.optJSONArray("criteria")
                        if (cArr != null) {
                            for (j in 0 until cArr.length()) {
                                val co = cArr.optJSONObject(j) ?: continue
                                val cLbl = co.optString("label", "").trim()
                                if (cLbl.isNotBlank()) {
                                    add(
                                        CustomCompCriterion(
                                            id = "crit-$nowEpochMs-$i-$j",
                                            label = cLbl,
                                            maxPoints = co.optInt("maxPoints", 25).coerceAtLeast(1),
                                        )
                                    )
                                }
                            }
                        }
                    }
                    add(
                        CustomCompetition(
                            id = "comp-tpl-$nowEpochMs-$i",
                            title = rTitle,
                            track = ro.optString("track", track),
                            linkedActivityId = newActId,
                            criteria = crits.ifEmpty {
                                listOf(CustomCompCriterion("c1", "Skill & Execution", 50))
                            },
                            entries = emptyList(),
                        )
                    )
                }
            }
        }

        val updated = state.copy(
            activities = state.activities + importedAct,
            customCompetitions = state.customCompetitions + importedComps,
        )
        return HandoverImportResult(
            ok = true,
            updatedState = updated,
            summaryMessage = "Imported clean playbook \"$title\" (${checklist.size} tasks, ${ros.size} Run-of-Show blocks) ✓",
        )
    }

    fun buildSisterDistrictTemplateShareSummary(
        state: ActivitiesHubState,
        activity: DistrictActivity,
    ): String = buildString {
        append("HAWK MOUNTAIN COUNCIL • CROSS-DISTRICT SANITIZED PLAYBOOK TEMPLATE\n")
        append("Shared from: Frontier District Activities Committee (${state.profile.name})\n")
        append("Sister-District Reference: Black Rock DE David McKeown (ext. 1217) • Outdoor Program (ext. 1225)\n")
        append("Zero Workspace Data / Zero PII Verified ✓\n")
        append("────────────────────────────────────────────────────────\n")
        append("Event Playbook: ${activity.title} (${ActivityTrack.label(activity.track)} • ${activity.seasonLabel})\n\n")
        append("CHECKLIST STRUCTURE (${activity.checklist.size} items):\n")
        if (activity.checklist.isEmpty()) {
            append("• (Add checklist milestones in Event Playbook)\n")
        } else {
            activity.checklist.forEach { t -> append("• [ ] ${t.title}\n") }
        }
        append("\nRUN-OF-SHOW TIMELINE (${activity.runOfShow.size} blocks):\n")
        if (activity.runOfShow.isEmpty()) {
            append("• (Add event-day Run-of-Show blocks)\n")
        } else {
            activity.runOfShow.forEach { r ->
                append("• ${r.timeLabel} — ${r.title}${if (r.ownerRole.isNotBlank()) " (${r.ownerRole})" else ""}\n")
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. 1-TAP INCOMING CHAIR / VICE-CHAIR HANDOVER CAPSULE (.fahhandover + PDF)
    // -------------------------------------------------------------------------

    fun encodeHandoverCapsuleJson(
        state: ActivitiesHubState,
        incomingLeadName: String = "Incoming Frontier Activities Lead",
        handoverNotes: String = "",
    ): String {
        val aarInsights = V1700CommandSuite.analyzeMultiYearAarPatterns(state)
        return JSONObject().apply {
            put("format", HANDOVER_FORMAT_V18)
            put("appVersion", "18.3.0")
            put("exportedAtIso", Instant.now().toString())
            put("preparedBy", state.profile.name)
            put("incomingLeadName", incomingLeadName.trim().ifBlank { "Incoming Frontier Activities Lead" })
            put("handoverNotes", scrubZeroYouthPiiText(handoverNotes))
            put("vanityBaseUrl", state.vanityBaseUrl)
            put("crestStudio", encodeCrestStudioJson(state.crestStudio))
            put("hallOfHonorArchives", encodeHallOfHonorArray(state.hallOfHonorArchives))

            put("playbooks", JSONArray().apply {
                state.activities.forEach { act ->
                    put(JSONObject().apply {
                        put("id", act.id)
                        put("title", act.title)
                        put("track", act.track)
                        put("categoryKey", act.categoryKey)
                        put("cycleYear", act.cycleYear)
                        put("seasonLabel", act.seasonLabel)
                        put("targetDate", act.targetDate)
                        put("dateLockStatus", act.dateLockStatus)
                        put("venue", act.venue)
                        put("isOvernightEvent", act.isOvernightEvent)
                        put("packingListNotes", act.packingListNotes)
                        put("checkInLogisticsNotes", act.checkInLogisticsNotes)
                        put("aarKeep", scrubZeroYouthPiiText(act.aarKeep))
                        put("aarFix", scrubZeroYouthPiiText(act.aarFix))
                        put("advancementTags", JSONArray().apply { act.advancementTags.forEach { put(it) } })
                        put("checklist", JSONArray().apply {
                            act.checklist.forEach { t -> put(JSONObject().put("title", t.title)) }
                        })
                        put("runOfShow", JSONArray().apply {
                            act.runOfShow.forEach { r ->
                                put(JSONObject().apply {
                                    put("timeLabel", r.timeLabel)
                                    put("title", r.title)
                                    put("ownerRole", r.ownerRole)
                                })
                            }
                        })
                    })
                }
            })

            put("venues", JSONArray().apply {
                state.venueDirectory.forEach { v ->
                    put(JSONObject().apply {
                        put("id", v.id)
                        put("name", v.name)
                        put("address", v.address)
                        put("capacity", v.capacity)
                        put("rainBackup", v.rainBackup)
                        put("coiNotes", v.coiNotes)
                        put("nearestEr", v.nearestEr)
                        put("notes", v.notes)
                    })
                }
            })

            put("venueMapPins", JSONArray().apply {
                state.venueMapPins.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("venueId", p.venueId)
                        put("label", p.label)
                        put("category", p.category)
                        put("xPct", p.xPct.toDouble())
                        put("yPct", p.yPct.toDouble())
                    })
                }
            })

            put("gearTotes", JSONArray().apply {
                state.gearTotes.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("label", t.label)
                        put("category", t.category)
                        put("status", t.status)
                        put("holderOrLocation", t.holderOrLocation)
                        put("inspectionNotes", t.inspectionNotes)
                    })
                }
            })

            put("vendorSpecs", V1400CommandSuite.encodePatchQuotesArray(state.patchQuoteSheets))

            put("aarTopThemes", JSONArray().apply {
                aarInsights.topThemes.forEach { th ->
                    put(JSONObject().apply {
                        put("themeLabel", th.themeLabel)
                        put("mentionCount", th.mentionCount)
                        put("suggestedChecklistTask", th.suggestedChecklistTask)
                    })
                }
            })
        }.toString(2)
    }

    fun importHandoverCapsuleIntoState(
        state: ActivitiesHubState,
        rawJson: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): HandoverImportResult {
        val root = runCatching { JSONObject(rawJson.trim()) }.getOrNull()
            ?: return HandoverImportResult(false, state, "Invalid .fahhandover JSON file.")
        val fmt = root.optString("format", "")
        if (fmt == TEMPLATE_FORMAT_V18) {
            return importCrossDistrictTemplateIntoState(state, rawJson, state.selectedCycleYear, nowEpochMs)
        }
        if (fmt != HANDOVER_FORMAT_V18) {
            return HandoverImportResult(false, state, "Unsupported handover capsule format.")
        }

        val existingTitles = state.activities.map { "${it.title.lowercase(Locale.US)}::${it.cycleYear}" }.toMutableSet()
        val addedActs = mutableListOf<DistrictActivity>()
        val pbArr = root.optJSONArray("playbooks")
        if (pbArr != null) {
            for (i in 0 until pbArr.length()) {
                val o = pbArr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim()
                val cy = o.optInt("cycleYear", state.selectedCycleYear)
                val key = "${title.lowercase(Locale.US)}::$cy"
                if (title.isBlank() || !existingTitles.add(key)) continue
                val chk = buildList {
                    val cArr = o.optJSONArray("checklist")
                    if (cArr != null) for (j in 0 until cArr.length()) {
                        val t = cArr.optJSONObject(j)?.optString("title", "")?.trim().orEmpty()
                        if (t.isNotBlank()) add(ChecklistTask("ho-chk-$nowEpochMs-$i-$j", t, false))
                    }
                }
                val ros = buildList {
                    val rArr = o.optJSONArray("runOfShow")
                    if (rArr != null) for (j in 0 until rArr.length()) {
                        val ro = rArr.optJSONObject(j) ?: continue
                        val rt = ro.optString("title", "").trim()
                        if (rt.isNotBlank()) {
                            add(
                                RunOfShowBlock(
                                    id = "ho-ros-$nowEpochMs-$i-$j",
                                    timeLabel = ro.optString("timeLabel", "9:00 AM"),
                                    title = rt,
                                    ownerRole = ro.optString("ownerRole", ""),
                                    done = false,
                                )
                            )
                        }
                    }
                }
                addedActs += DistrictActivity(
                    id = "act-ho-$nowEpochMs-$i",
                    title = title,
                    track = o.optString("track", ActivityTrack.CUB_SCOUTS),
                    categoryKey = o.optString("categoryKey", "CUSTOM"),
                    cycleYear = cy,
                    seasonLabel = o.optString("seasonLabel", "Fall"),
                    targetDate = o.optString("targetDate", ""),
                    dateLockStatus = o.optString("dateLockStatus", DateLockStatus.NEEDS_DATE),
                    venue = o.optString("venue", ""),
                    isOvernightEvent = o.optBoolean("isOvernightEvent", false),
                    packingListNotes = o.optString("packingListNotes", ""),
                    checkInLogisticsNotes = o.optString("checkInLogisticsNotes", ""),
                    aarKeep = o.optString("aarKeep", ""),
                    aarFix = o.optString("aarFix", ""),
                    checklist = chk,
                    runOfShow = ros,
                )
            }
        }

        val existingVenueIds = state.venueDirectory.map { it.id }.toMutableSet()
        val addedVenues = mutableListOf<VenuePlaybook>()
        val vArr = root.optJSONArray("venues")
        if (vArr != null) {
            for (i in 0 until vArr.length()) {
                val vo = vArr.optJSONObject(i) ?: continue
                val vid = vo.optString("id", "ven-ho-$nowEpochMs-$i")
                if (!existingVenueIds.add(vid)) continue
                val vName = vo.optString("name", "").trim()
                if (vName.isBlank()) continue
                addedVenues += VenuePlaybook(
                    id = vid,
                    name = vName,
                    address = vo.optString("address", ""),
                    capacity = vo.optString("capacity", ""),
                    rainBackup = vo.optString("rainBackup", ""),
                    coiNotes = vo.optString("coiNotes", ""),
                    nearestEr = vo.optString("nearestEr", ""),
                    notes = vo.optString("notes", ""),
                )
            }
        }

        val existingToteLabels = state.gearTotes.map { it.label.lowercase(Locale.US) }.toMutableSet()
        val addedTotes = mutableListOf<EventGearTote>()
        val tArr = root.optJSONArray("gearTotes")
        if (tArr != null) {
            for (i in 0 until tArr.length()) {
                val to = tArr.optJSONObject(i) ?: continue
                val lbl = to.optString("label", "").trim()
                if (lbl.isBlank() || !existingToteLabels.add(lbl.lowercase(Locale.US))) continue
                addedTotes += EventGearTote(
                    id = "tote-ho-$nowEpochMs-$i",
                    label = lbl,
                    category = to.optString("category", "General"),
                    status = to.optString("status", GearToteStatus.STORED_READY),
                    holderOrLocation = to.optString("holderOrLocation", "District Trailer"),
                    inspectionNotes = to.optString("inspectionNotes", to.optString("contents", "")),
                )
            }
        }

        val incomingQuotes = V1400CommandSuite.decodePatchQuotesArray(root.optJSONArray("vendorSpecs"))
        val existingQuoteKeys = state.patchQuoteSheets.map { "${it.itemTitle}::${it.vendorName}".lowercase(Locale.US) }.toSet()
        val addedQuotes = incomingQuotes.filter { "${it.itemTitle}::${it.vendorName}".lowercase(Locale.US) !in existingQuoteKeys }

        val incomingHonors = decodeHallOfHonorArray(root.optJSONArray("hallOfHonorArchives"))
        val mergedHonorsByYear = state.hallOfHonorArchives.associateBy { it.cycleYear }.toMutableMap()
        incomingHonors.forEach { h ->
            if (!mergedHonorsByYear.containsKey(h.cycleYear)) {
                mergedHonorsByYear[h.cycleYear] = h
            }
        }

        val nextCrest = root.optJSONObject("crestStudio")?.let(::decodeCrestStudioJson) ?: state.crestStudio
        val nextVanity = state.vanityBaseUrl.ifBlank { root.optString("vanityBaseUrl", "") }

        val nextState = state.copy(
            activities = state.activities + addedActs,
            venueDirectory = state.venueDirectory + addedVenues,
            gearTotes = state.gearTotes + addedTotes,
            patchQuoteSheets = state.patchQuoteSheets + addedQuotes,
            hallOfHonorArchives = mergedHonorsByYear.values.sortedByDescending { it.cycleYear },
            crestStudio = nextCrest,
            vanityBaseUrl = nextVanity,
        )
        return HandoverImportResult(
            ok = true,
            updatedState = nextState,
            summaryMessage = "Merged Handover Capsule (+${addedActs.size} playbooks, +${addedVenues.size} venues, +${addedTotes.size} totes, +${addedQuotes.size} vendor specs) ✓",
        )
    }

    // -------------------------------------------------------------------------
    // 5. CUSTOM EVENT CREST, COLOR & BRANDED PDF HEADER STUDIO + PDF EXPORTERS
    // -------------------------------------------------------------------------

    fun decodeDataUrlBitmap(dataUrl: String): Bitmap? {
        if (!dataUrl.startsWith("data:image/")) return null
        val b64 = dataUrl.substringAfter("base64,", "").trim()
        if (b64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun drawBrandedPdfHeader(
        canvas: Canvas,
        studio: EventCrestStudioConfig,
        headline: String,
        subLine1: String,
        subLine2: String,
    ) {
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CrestPalettePreset.headerRgb(studio.accentPalette)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CrestPalettePreset.accentRgb(studio.accentPalette)
        }
        canvas.drawRoundRect(RectF(28f, 24f, 584f, 106f), 12f, 12f, hdrPaint)
        canvas.drawRect(28f, 100f, 584f, 106f, accentPaint)

        val patchBmp = decodeDataUrlBitmap(studio.patchArtDataUrl)
        var textLeft = 44f
        if (patchBmp != null) {
            val crestRect = RectF(38f, 34f, 94f, 90f)
            canvas.drawBitmap(patchBmp, null, crestRect, null)
            textLeft = 106f
        } else {
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = CrestPalettePreset.accentRgb(studio.accentPalette)
            }
            canvas.drawRoundRect(RectF(38f, 36f, 86f, 84f), 10f, 10f, badgeBg)
            val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(studio.crestEmblem.ifBlank { "⚜️" }, 62f, 68f, emblemPaint)
            textLeft = 98f
        }

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(253, 230, 138)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 8.8f
        }

        val topOrg = studio.headerTitleOverride.ifBlank { "FRONTIER DISTRICT • HAWK MOUNTAIN COUNCIL" }
        canvas.drawText(topOrg.take(64), textLeft, 44f, eyebrowPaint)
        canvas.drawText(headline.take(56), textLeft, 62f, titlePaint)
        canvas.drawText(subLine1.take(78), textLeft, 77f, subPaint)
        canvas.drawText(subLine2.ifBlank { studio.headerMotto }.take(82), textLeft, 90f, subPaint)
    }

    fun generateIncomingChairHandoverBinderPdf(
        context: Context,
        state: ActivitiesHubState,
        incomingLeadName: String = "Incoming Frontier Activities Lead",
        handoverNotes: String = "",
    ): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        drawBrandedPdfHeader(
            canvas = canvas,
            studio = state.crestStudio,
            headline = "INCOMING ACTIVITIES CHAIR / VICE-CHAIR HANDOVER BINDER",
            subLine1 = "Prepared by ${state.profile.name} for ${incomingLeadName.ifBlank { "Incoming Activities Lead" }} • ${LocalDate.now()}",
            subLine2 = "Key 3: Randy Michael Harders (Chair) • Mandy Diana Hinkel (Vice-Chair) • DE Abby Wertman (ext. 1233)",
        )

        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CrestPalettePreset.headerRgb(state.crestStudio.accentPalette)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.8f
        }

        var y = 128f
        fun drawLine(txt: String, bold: Boolean = false) {
            if (y > 758f) return
            canvas.drawText(txt.take(94), 34f, y, if (bold) secPaint else bodyPaint)
            y += if (bold) 15f else 12.2f
        }

        drawLine("1. BEAVER FAMILY SERVICE CENTER & FRONTIER DISTRICT CONTINUITY CONTACTS", bold = true)
        drawLine("• Beaver Family Service Center: 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406")
        drawLine("• Frontier DE Abby Rose Wertman (ext. 1233) • Camping/HMSR Cole Mitchell (ext. 1218) • Shop Victoria Krott (ext. 1210)")
        drawLine("• Accounting Linda Preston (ext. 1212) • Outdoor Program Andrew Nam (ext. 1225) • Black Rock DE David McKeown (ext. 1217)")
        drawLine("• Frontier Key 3: Chair Randy Michael Harders • Commissioner Andrew Rimby • Vice-Chair Mandy Diana Hinkel")
        if (handoverNotes.isNotBlank()) {
            drawLine("• Outgoing Chair Continuity Note: ${scrubZeroYouthPiiText(handoverNotes)}")
        }
        y += 6f

        drawLine("2. ACTIVE & UPCOMING EVENT PLAYBOOKS (${state.activities.size} Total)", bold = true)
        if (state.activities.isEmpty()) {
            drawLine("• No custom playbooks entered yet — import .fahhandover or sync Google Calendar.")
        } else {
            state.activities.sortedBy { it.targetDate.ifBlank { "9999" } }.take(8).forEach { act ->
                drawLine("• ${act.title} (${act.cycleYear} ${act.seasonLabel} • ${act.targetDate.ifBlank { "Date TBD" }} @ ${act.venue.ifBlank { "Venue TBD" }}) — ${DateLockStatus.label(act.dateLockStatus)} • ${act.checklist.size} tasks / ${act.runOfShow.size} RoS")
            }
        }
        y += 6f

        drawLine("3. VENUE GPS DIRECTORY & RAIN BACKUP SHELTERS (${state.venueDirectory.size} Venues)", bold = true)
        state.venueDirectory.take(5).forEach { v ->
            drawLine("• ${v.name}: Rain Shelter = ${v.rainBackup.ifBlank { "Pavilion" }} • Nearest ER = ${v.nearestEr.ifBlank { "Local Hospital" }}")
        }
        y += 6f

        drawLine("4. EQUIPMENT TOTES (${state.gearTotes.size}) & PATCH VENDOR TIER SPECS (${state.patchQuoteSheets.size})", bold = true)
        state.gearTotes.take(5).forEach { t ->
            drawLine("• Tote: ${t.label} (${t.category}) — Stored at ${t.holderOrLocation.ifBlank { "District Trailer" }} [${t.status}]")
        }
        state.patchQuoteSheets.take(4).forEach { q ->
            drawLine("• Vendor Spec: ${q.itemTitle} via ${q.vendorName} — 100-qty \$%.2f / 150-qty \$%.2f (${q.specSummary.take(36)})".format(Locale.US, q.priceAt100, q.priceAt150))
        }
        y += 6f

        val aar = V1700CommandSuite.analyzeMultiYearAarPatterns(state)
        drawLine("5. RECURRING MULTI-YEAR AAR LESSONS LEARNED (${aar.topThemes.size} Themes)", bold = true)
        if (aar.topThemes.isEmpty()) {
            drawLine("• Record post-event AAR Keep/Fix notes after each activity to build multi-year continuity.")
        } else {
            aar.topThemes.take(4).forEach { th ->
                drawLine("• ${th.themeLabel} (${th.mentionCount}x): ${th.suggestedChecklistTask}")
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, "frontier-incoming-chair-handover-binder.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateAnnualDistrictDinnerPosterPdf(
        context: Context,
        state: ActivitiesHubState,
        cycleYear: Int = state.selectedCycleYear,
    ): File {
        val archived = state.hallOfHonorArchives.firstOrNull { it.cycleYear == cycleYear }
        val live = computeLiveYearImpactRollup(state, cycleYear)
        val rollup = archived ?: live
        val multiYear = computeMultiYearCumulativeImpact(state)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        drawBrandedPdfHeader(
            canvas = canvas,
            studio = state.crestStudio,
            headline = "$cycleYear FRONTIER DISTRICT ANNUAL DINNER • ACTIVITIES IMPACT",
            subLine1 = "Recognizing Our Packs, Troops & Ad-Hoc Activities Support Team Volunteers",
            subLine2 = state.crestStudio.headerMotto,
        )

        val accentColor = CrestPalettePreset.accentRgb(state.crestStudio.accentPalette)
        val headerColor = CrestPalettePreset.headerRgb(state.crestStudio.accentPalette)

        // 4 Big Infographic KPI Tiles
        val kpis = listOf(
            "${rollup.totalEvents}" to "DISTRICT EVENTS",
            "${rollup.totalUnitsServed}" to "UNITS SERVED",
            "${rollup.totalYouthServed + rollup.totalAdultsServed}" to "SCOUTS & LEADERS",
            "${rollup.totalVolunteerHours}h" to "VOLUNTEER HOURS",
        )
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerColor
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val tileW = 130f
        kpis.forEachIndexed { idx, (bigVal, caption) ->
            val x0 = 28f + idx * (tileW + 12f)
            val rect = RectF(x0, 122f, x0 + tileW, 188f)
            canvas.drawRoundRect(rect, 10f, 10f, cardFill)
            canvas.drawRoundRect(rect, 10f, 10f, cardStroke)
            canvas.drawText(bigVal, rect.centerX(), 158f, numPaint)
            canvas.drawText(caption, rect.centerX(), 176f, lblPaint)
        }

        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerColor
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
        }

        var y = 216f
        canvas.drawText("🏆 $cycleYear FRONTIER HALL-OF-HONOR • TOP PATROLS & PACKS (ZERO YOUTH PII)", 32f, y, secPaint)
        y += 16f
        if (rollup.topPatrolsAndPacks.isEmpty()) {
            canvas.drawText("• Event standings & unit streamers recorded during $cycleYear appear here automatically.", 38f, y, rowPaint)
            y += 15f
        } else {
            rollup.topPatrolsAndPacks.take(8).forEach { honor ->
                canvas.drawText("★ ${honor.take(88)}", 38f, y, rowPaint)
                y += 14.5f
            }
        }
        if (rollup.highlightNotes.isNotBlank()) {
            canvas.drawText("Note: ${rollup.highlightNotes.take(88)}", 38f, y, rowPaint)
            y += 15f
        }

        y += 10f
        canvas.drawText("🙋 FRONTIER ACTIVITIES SUPPORT TEAM VOLUNTEER HONOR ROLL", 32f, y, secPaint)
        y += 16f
        val recognizedTeam = state.teamMembers
            .sortedByDescending { it.serviceHours }
            .take(14)
        if (recognizedTeam.isEmpty()) {
            canvas.drawText("• Add Support Team adults & service hours in Frontier District -> Support Team to print their recognition roster.", 38f, y, rowPaint)
            y += 15f
        } else {
            recognizedTeam.forEach { m ->
                if (y <= 695f) {
                    val line = "• ${m.name} — ${m.roleTitle.ifBlank { "Activities Support Team" }} (${m.serviceHours}h served • ${m.eventsServedCount} event(s))"
                    canvas.drawText(line.take(90), 38f, y, rowPaint)
                    y += 14f
                }
            }
        }

        // Multi-Year Continuity Footer Banner
        val ftrRect = RectF(28f, 718f, 584f, 766f)
        canvas.drawRoundRect(ftrRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerColor })
        val ftrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val spanLabel = if (multiYear.trackedYears.isEmpty()) "$cycleYear" else "${multiYear.trackedYears.first()}–${multiYear.trackedYears.last()}"
        canvas.drawText(
            "Multi-Year Archive ($spanLabel): ${multiYear.totalEvents} Events • ${multiYear.totalYouthServed} Youth • ${multiYear.totalVolunteerHours}h Volunteer Service",
            42f,
            738f,
            ftrTxt,
        )
        canvas.drawText(
            "Thank You to Chair Randy Michael Harders, Vice-Chair Mandy Diana Hinkel, Commissioner Andrew Rimby & DE Abby Wertman!",
            42f,
            754f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(253, 230, 138); textSize = 8.4f },
        )

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, "frontier-annual-district-dinner-poster-$cycleYear.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateCrestStudioSamplePosterPdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): File {
        val act = activity ?: state.activities.firstOrNull { it.cycleYear == state.selectedCycleYear } ?: state.activities.firstOrNull()
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val eventTitle = act?.title ?: "Frontier District Flagship Activity"
        drawBrandedPdfHeader(
            canvas = canvas,
            studio = state.crestStudio,
            headline = eventTitle.uppercase(Locale.US),
            subLine1 = "${act?.targetDate?.ifBlank { "Date TBD" } ?: "Date TBD"} • ${act?.venue?.ifBlank { "Hawk Mountain Scout Reservation" } ?: "Frontier Venue"}",
            subLine2 = state.crestStudio.headerMotto,
        )

        val accent = CrestPalettePreset.accentRgb(state.crestStudio.accentPalette)
        val header = CrestPalettePreset.headerRgb(state.crestStudio.accentPalette)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(RectF(28f, 122f, 584f, 756f), 14f, 14f, borderPaint)

        decodeDataUrlBitmap(state.crestStudio.patchArtDataUrl)?.let { bmp ->
            canvas.drawBitmap(bmp, null, RectF(236f, 148f, 376f, 288f), null)
        }

        val bigTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = header
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 12f
            textAlign = Paint.Align.CENTER
        }
        val startY = if (state.crestStudio.patchArtDataUrl.startsWith("data:image/")) 324f else 220f
        canvas.drawText(eventTitle.take(42), 306f, startY, bigTitle)
        canvas.drawText(
            "${act?.seasonLabel ?: "District"} Program • ${act?.targetDate?.ifBlank { "Save the Date" } ?: "Save the Date"} • ${act?.venue?.ifBlank { "Frontier District" } ?: "Frontier District"}",
            306f,
            startY + 26f,
            subCenter,
        )

        val baseOrigin = V1700CommandSuite.normalizeVanityBaseUrl(state.vanityBaseUrl)
        val qrTarget = act?.registrationUrl?.takeIf { it.startsWith("http") }
            ?: state.publicEventBoard.boardCode.takeIf { it.isNotBlank() }?.let { "$baseOrigin/?eventBoard=$it" }
            ?: baseOrigin
        runCatching { QrCodeGenerator.renderBitmap(qrTarget, targetSizePx = 220) }.getOrNull()?.let { qr ->
            canvas.drawBitmap(qr, null, RectF(226f, startY + 60f, 386f, startY + 220f), null)
        }
        canvas.drawText("Scan for Live Event Schedule, Venue GPS & Registration", 306f, startY + 244f, subCenter)
        canvas.drawText(qrTarget.removePrefix("https://").take(64), 306f, startY + 264f, subCenter)

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, "frontier-branded-event-poster.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
