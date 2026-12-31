package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.chadgeist.frontieractivities.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// =========================================================================
// v18.2.0 — SPECIALIZED CUB & SCOUTS BSA EVENT ENGINES
// 1. Double-Elimination Bracket & Lane-Heat Engine (Raingutter Regatta & Space Derby)
// 2. District Fishing Derby Catch-and-Release Ledger (Outdoor Program ext. 1225)
// 3. Merit Badge Midway & Cub Adventure Classroom Matrix (Dudley Edward Snyder)
// 4. Evening Camporee Campfire Run-Order & Skit Screening Builder
// 5. Conservation & Good-Turn Service Impact Tracker + Unit Service Certificates PDF
// 6. Pixel Watch 4 Bracket Winner Quick-Tap & Campfire Emcee Cue Helpers
// 100% USER-ONLY DATA • ZERO PRE-SEEDED DUMMY RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

data class SpringBracketPodiumSummary(
    val activeMatches: List<SpringBracketMatch>,
    val completedMatches: List<SpringBracketMatch>,
    val championEntry: SpringCraftEntry?,
    val runnerUpEntry: SpringCraftEntry?,
    val thirdPlaceEntry: SpringCraftEntry?,
    val isTournamentComplete: Boolean,
)

object FishSpeciesPreset {
    val ordered = listOf(
        "Largemouth Bass",
        "Smallmouth Bass",
        "Bluegill / Sunfish",
        "Rainbow Trout",
        "Brook / Brown Trout",
        "Channel Catfish",
        "Yellow Perch",
        "Crappie",
        "Carp",
    )
}

data class FishingCatchEntry(
    val id: String,
    val activityId: String = "",
    val unitLabel: String, // e.g. "Pack 412" or "Troop 358" (Zero Youth PII)
    val anglerBibNumber: String, // e.g. "A-14" (Zero Youth PII)
    val species: String = "Bluegill / Sunfish",
    val lengthInches: Double, // rounded to 0.25"
    val releasedAlive: Boolean = true,
    val loggedAtLabel: String = "",
)

data class AnglerFishingStanding(
    val anglerBibNumber: String,
    val unitLabel: String,
    val totalCaught: Int,
    val longestInches: Double,
    val longestSpecies: String,
    val distinctSpeciesCount: Int,
    val allReleasedAlive: Boolean,
)

data class FishingDerbyLeaderboards(
    val totalCatches: Int,
    val liveReleasePct: Int,
    val byLongestFish: List<AnglerFishingStanding>,
    val byMostCaught: List<AnglerFishingStanding>,
    val bySpeciesVariety: List<AnglerFishingStanding>,
)

data class MidwayClassroomEntry(
    val id: String,
    val activityId: String = "",
    val track: String = ActivityTrack.SCOUTS_BSA,
    val badgeOrAdventureTitle: String,
    val periodLabel: String = "Period 1 (9:00–10:15 AM)",
    val roomOrPavilion: String = "Pavilion A",
    val counselorName: String = "",
    val counselorYptCbcVerified: Boolean = true,
    val capacitySeats: Int = 16,
    val prerequisitesNote: String = "",
    val unitSeatAllocations: Map<String, Int> = emptyMap(), // "Troop 358" -> 4 (Zero Youth PII)
) {
    val filledSeats: Int
        get() = unitSeatAllocations.values.sumOf { it.coerceAtLeast(0) }

    val openSeats: Int
        get() = (capacitySeats - filledSeats).coerceAtLeast(0)
}

object CampfireItemKind {
    const val OPENING_FLAGS = "OPENING_FLAGS"
    const val UNIT_SKIT = "UNIT_SKIT"
    const val UNIT_SONG_CHEER = "UNIT_SONG_CHEER"
    const val RECOGNITION_OA = "RECOGNITION_OA"
    const val SCOUTMASTER_VESPERS = "SCOUTMASTER_VESPERS"

    val ordered = listOf(
        OPENING_FLAGS,
        UNIT_SKIT,
        UNIT_SONG_CHEER,
        RECOGNITION_OA,
        SCOUTMASTER_VESPERS,
    )

    fun label(code: String): String = when (code) {
        OPENING_FLAGS -> "🇺🇸 Opening Flags / Flame Lighting"
        UNIT_SONG_CHEER -> "🎶 Unit Song / Run-On Cheer"
        RECOGNITION_OA -> "🏅 Awards / OA Call-Out"
        SCOUTMASTER_VESPERS -> "🕯️ Scoutmaster Minute / Vespers"
        else -> "🎭 Screened Unit Skit"
    }
}

data class CampfireProgramItem(
    val id: String,
    val activityId: String = "",
    val orderIndex: Int = 1,
    val itemKind: String = CampfireItemKind.UNIT_SKIT,
    val unitLabel: String = "",
    val title: String,
    val notesOrProps: String = "",
    val screenedApproved: Boolean = true,
    val performedDone: Boolean = false,
)

data class ConservationServiceEntry(
    val id: String,
    val activityId: String = "",
    val projectTitle: String,
    val unitLabel: String,
    val projectDate: String = "",
    val trailFeetCleared: Int = 0,
    val trashLbsRemoved: Double = 0.0,
    val treesPlanted: Int = 0,
    val foodDriveItems: Int = 0,
    val volunteerHours: Int = 0,
)

data class ConservationAggregateImpact(
    val totalProjects: Int,
    val participatingUnits: Int,
    val totalTrailFeet: Int,
    val totalTrashLbs: Double,
    val totalTreesPlanted: Int,
    val totalFoodItems: Int,
    val totalVolunteerHours: Int,
)

object V1820CommandSuite {

    private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun nowClockLabel(): String = runCatching { LocalTime.now().format(timeFmt) }.getOrDefault("")

    fun roundQuarterInch(raw: Double): Double =
        ((raw.coerceIn(0.25, 96.0) * 4.0).roundToInt() / 4.0)

    // -------------------------------------------------------------------------
    // 1. JSON CODECS FOR ActivitiesHubState
    // -------------------------------------------------------------------------

    fun encodeFishingCatchesArray(items: List<FishingCatchEntry>): JSONArray = JSONArray().apply {
        items.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id)
                put("activityId", c.activityId)
                put("unitLabel", V1800CommandSuite.scrubZeroYouthPiiText(c.unitLabel))
                put("anglerBibNumber", c.anglerBibNumber.trim())
                put("species", c.species)
                put("lengthInches", roundQuarterInch(c.lengthInches))
                put("releasedAlive", c.releasedAlive)
                put("loggedAtLabel", c.loggedAtLabel)
            })
        }
    }

    fun decodeFishingCatchesArray(arr: JSONArray?): List<FishingCatchEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val bib = o.optString("anglerBibNumber", "").trim()
                val unit = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("unitLabel", ""))
                val len = o.optDouble("lengthInches", 0.0)
                if (bib.isBlank() || len <= 0.0) continue
                add(
                    FishingCatchEntry(
                        id = o.optString("id", "fish-$i"),
                        activityId = o.optString("activityId", ""),
                        unitLabel = unit.ifBlank { "Frontier Unit" },
                        anglerBibNumber = bib,
                        species = o.optString("species", "Bluegill / Sunfish"),
                        lengthInches = roundQuarterInch(len),
                        releasedAlive = o.optBoolean("releasedAlive", true),
                        loggedAtLabel = o.optString("loggedAtLabel", ""),
                    )
                )
            }
        }
    }

    fun encodeMidwayClassroomsArray(items: List<MidwayClassroomEntry>): JSONArray = JSONArray().apply {
        items.forEach { m ->
            put(JSONObject().apply {
                put("id", m.id)
                put("activityId", m.activityId)
                put("track", m.track)
                put("badgeOrAdventureTitle", m.badgeOrAdventureTitle)
                put("periodLabel", m.periodLabel)
                put("roomOrPavilion", m.roomOrPavilion)
                put("counselorName", m.counselorName)
                put("counselorYptCbcVerified", m.counselorYptCbcVerified)
                put("capacitySeats", m.capacitySeats.coerceAtLeast(1))
                put("prerequisitesNote", m.prerequisitesNote)
                put("unitSeatAllocations", JSONObject().apply {
                    m.unitSeatAllocations.forEach { (u, cnt) ->
                        if (u.isNotBlank() && cnt > 0) put(u, cnt)
                    }
                })
            })
        }
    }

    fun decodeMidwayClassroomsArray(arr: JSONArray?): List<MidwayClassroomEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("badgeOrAdventureTitle", "").trim()
                if (title.isBlank()) continue
                val allocObj = o.optJSONObject("unitSeatAllocations")
                val allocs = mutableMapOf<String, Int>()
                if (allocObj != null) {
                    val keys = allocObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = allocObj.optInt(k, 0)
                        if (k.isNotBlank() && v > 0) allocs[k] = v
                    }
                }
                add(
                    MidwayClassroomEntry(
                        id = o.optString("id", "mid-$i"),
                        activityId = o.optString("activityId", ""),
                        track = o.optString("track", ActivityTrack.SCOUTS_BSA),
                        badgeOrAdventureTitle = title,
                        periodLabel = o.optString("periodLabel", "Period 1 (9:00–10:15 AM)"),
                        roomOrPavilion = o.optString("roomOrPavilion", "Pavilion A"),
                        counselorName = o.optString("counselorName", ""),
                        counselorYptCbcVerified = o.optBoolean("counselorYptCbcVerified", true),
                        capacitySeats = o.optInt("capacitySeats", 16).coerceAtLeast(1),
                        prerequisitesNote = o.optString("prerequisitesNote", ""),
                        unitSeatAllocations = allocs,
                    )
                )
            }
        }
    }

    fun encodeCampfireProgramArray(items: List<CampfireProgramItem>): JSONArray = JSONArray().apply {
        items.sortedBy { it.orderIndex }.forEachIndexed { idx, item ->
            put(JSONObject().apply {
                put("id", item.id)
                put("activityId", item.activityId)
                put("orderIndex", idx + 1)
                put("itemKind", item.itemKind)
                put("unitLabel", V1800CommandSuite.scrubZeroYouthPiiText(item.unitLabel))
                put("title", V1800CommandSuite.scrubZeroYouthPiiText(item.title))
                put("notesOrProps", V1800CommandSuite.scrubZeroYouthPiiText(item.notesOrProps))
                put("screenedApproved", item.screenedApproved)
                put("performedDone", item.performedDone)
            })
        }
    }

    fun decodeCampfireProgramArray(arr: JSONArray?): List<CampfireProgramItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("title", ""))
                if (title.isBlank()) continue
                add(
                    CampfireProgramItem(
                        id = o.optString("id", "cf-$i"),
                        activityId = o.optString("activityId", ""),
                        orderIndex = o.optInt("orderIndex", i + 1),
                        itemKind = o.optString("itemKind", CampfireItemKind.UNIT_SKIT),
                        unitLabel = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("unitLabel", "")),
                        title = title,
                        notesOrProps = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("notesOrProps", "")),
                        screenedApproved = o.optBoolean("screenedApproved", true),
                        performedDone = o.optBoolean("performedDone", false),
                    )
                )
            }
        }.sortedBy { it.orderIndex }
    }

    fun encodeConservationArray(items: List<ConservationServiceEntry>): JSONArray = JSONArray().apply {
        items.forEach { e ->
            put(JSONObject().apply {
                put("id", e.id)
                put("activityId", e.activityId)
                put("projectTitle", e.projectTitle)
                put("unitLabel", V1800CommandSuite.scrubZeroYouthPiiText(e.unitLabel))
                put("projectDate", e.projectDate)
                put("trailFeetCleared", e.trailFeetCleared.coerceAtLeast(0))
                put("trashLbsRemoved", e.trashLbsRemoved.coerceAtLeast(0.0))
                put("treesPlanted", e.treesPlanted.coerceAtLeast(0))
                put("foodDriveItems", e.foodDriveItems.coerceAtLeast(0))
                put("volunteerHours", e.volunteerHours.coerceAtLeast(0))
            })
        }
    }

    fun decodeConservationArray(arr: JSONArray?): List<ConservationServiceEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("projectTitle", "").trim()
                val unit = V1800CommandSuite.scrubZeroYouthPiiText(o.optString("unitLabel", ""))
                if (title.isBlank() || unit.isBlank()) continue
                add(
                    ConservationServiceEntry(
                        id = o.optString("id", "cons-$i"),
                        activityId = o.optString("activityId", ""),
                        projectTitle = title,
                        unitLabel = unit,
                        projectDate = o.optString("projectDate", ""),
                        trailFeetCleared = o.optInt("trailFeetCleared", 0).coerceAtLeast(0),
                        trashLbsRemoved = o.optDouble("trashLbsRemoved", 0.0).coerceAtLeast(0.0),
                        treesPlanted = o.optInt("treesPlanted", 0).coerceAtLeast(0),
                        foodDriveItems = o.optInt("foodDriveItems", 0).coerceAtLeast(0),
                        volunteerHours = o.optInt("volunteerHours", 0).coerceAtLeast(0),
                    )
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. DOUBLE-ELIMINATION BRACKET & LANE-HEAT ENGINE (REGATTA & SPACE DERBY)
    // -------------------------------------------------------------------------

    fun recordAndAutoAdvanceSpringBracket(
        springState: CubSpringDerbyState,
        matchNumber: Int,
        winnerCraftNumber: String,
    ): CubSpringDerbyState {
        val afterWin = V700CommandSuite.recordSpringMatchWinner(springState, matchNumber, winnerCraftNumber)
        val hasOpenMatches = afterWin.matches.any { it.winnerCraft.isBlank() && it.craftB != "BYE" }
        val activeSurvivors = afterWin.entries.filter { !it.isEliminated }
        return if (!hasOpenMatches && activeSurvivors.size >= 2) {
            V700CommandSuite.generateNextDoubleEliminationRound(afterWin)
        } else {
            afterWin
        }
    }

    fun computeSpringBracketPodium(springState: CubSpringDerbyState): SpringBracketPodiumSummary {
        val openMatches = springState.matches.filter { it.winnerCraft.isBlank() && it.craftB != "BYE" }
        val closedMatches = springState.matches.filter { it.winnerCraft.isNotBlank() || it.craftB == "BYE" }
        val survivors = springState.entries.filter { !it.isEliminated }
        val isComplete = springState.entries.size >= 2 && survivors.size == 1 && openMatches.isEmpty()

        val ranked = springState.entries.sortedWith(
            compareBy<SpringCraftEntry> { it.losses }
                .thenByDescending { it.wins }
                .thenByDescending { it.bestMetric }
                .thenBy { it.craftNumber }
        )
        return SpringBracketPodiumSummary(
            activeMatches = openMatches,
            completedMatches = closedMatches,
            championEntry = if (isComplete) survivors.first() else ranked.getOrNull(0),
            runnerUpEntry = ranked.firstOrNull { it.craftNumber != (if (isComplete) survivors.first().craftNumber else ranked.getOrNull(0)?.craftNumber) },
            thirdPlaceEntry = ranked.getOrNull(2),
            isTournamentComplete = isComplete,
        )
    }

    fun generateSpringDoubleEliminationBracketPdf(
        context: Context,
        state: ActivitiesHubState,
    ): Result<File> = runCatching {
        val spring = state.cubSpringDerby
        val podium = computeSpringBracketPodium(spring)
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(792, 612, 1).create()) // Landscape Letter
        val c: Canvas = page.canvas
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 10f
        }
        val secBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
        }

        c.drawRoundRect(RectF(24f, 20f, 768f, 68f), 8f, 8f, hdrPaint)
        c.drawText(
            "${studio.crestEmblem} FRONTIER DISTRICT • ${SpringEventMode.label(spring.eventMode).uppercase(Locale.US)} BRACKET",
            36f,
            42f,
            titleWhite,
        )
        c.drawText(
            "Double-Elimination Win & Consolation Bracket (${spring.entries.size} Craft • ${spring.matches.size} Heats • Zero Youth PII)",
            36f,
            58f,
            subWhite,
        )

        val byUnit = spring.entries.associateBy { it.craftNumber }
        c.drawText("PODIUM & STANDINGS", 28f, 90f, secBold)
        c.drawRoundRect(RectF(24f, 98f, 270f, 584f), 8f, 8f, borderPaint)
        var sy = 118f
        spring.entries.sortedWith(compareBy<SpringCraftEntry> { it.losses }.thenByDescending { it.wins }).take(22).forEachIndexed { idx, e ->
            val status = if (e.isEliminated) "Elim (2L)" else if (e.losses == 1) "1-Loss" else "Undefeated"
            c.drawText("#${idx + 1} ${e.craftNumber} (${e.unitLabel}) — ${e.wins}W-${e.losses}L [$status]", 34f, sy, rowPaint)
            sy += 20f
        }

        c.drawText("WINNERS, CONSOLATION & CHAMPIONSHIP LANE HEATS", 290f, 90f, secBold)
        c.drawRoundRect(RectF(286f, 98f, 768f, 584f), 8f, 8f, borderPaint)
        var my = 118f
        spring.matches.take(22).forEach { m ->
            val uA = byUnit[m.craftA]?.unitLabel.orEmpty()
            val uB = byUnit[m.craftB]?.unitLabel.orEmpty()
            val winTxt = if (m.winnerCraft.isNotBlank()) "Winner: ${m.winnerCraft} ✓" else "ON DECK / PENDING"
            c.drawText(
                "Heat #${m.matchNumber} [R${m.roundNumber} ${m.bracketSide}]: L1 ${m.craftA} ($uA) vs L2 ${m.craftB} ($uB)  →  $winTxt",
                298f,
                my,
                rowPaint,
            )
            my += 20f
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-double-elimination-bracket-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    // -------------------------------------------------------------------------
    // 3. DISTRICT FISHING DERBY CATCH-AND-RELEASE LEDGER (OUTDOOR PROGRAM EXT. 1225)
    // -------------------------------------------------------------------------

    fun computeFishingDerbyLeaderboards(
        catches: List<FishingCatchEntry>,
        activityIdFilter: String = "",
    ): FishingDerbyLeaderboards {
        val scoped = if (activityIdFilter.isBlank()) catches else catches.filter {
            it.activityId.isBlank() || it.activityId == activityIdFilter
        }
        if (scoped.isEmpty()) {
            return FishingDerbyLeaderboards(0, 100, emptyList(), emptyList(), emptyList())
        }
        val releasedCount = scoped.count { it.releasedAlive }
        val livePct = ((releasedCount * 100.0) / scoped.size).roundToInt()

        val grouped = scoped.groupBy { "${it.unitLabel.lowercase(Locale.US)}::${it.anglerBibNumber.lowercase(Locale.US)}" }
        val standings = grouped.values.map { list ->
            val longest = list.maxBy { it.lengthInches }
            AnglerFishingStanding(
                anglerBibNumber = list.first().anglerBibNumber,
                unitLabel = list.first().unitLabel,
                totalCaught = list.size,
                longestInches = longest.lengthInches,
                longestSpecies = longest.species,
                distinctSpeciesCount = list.map { it.species.lowercase(Locale.US) }.distinct().size,
                allReleasedAlive = list.all { it.releasedAlive },
            )
        }

        return FishingDerbyLeaderboards(
            totalCatches = scoped.size,
            liveReleasePct = livePct,
            byLongestFish = standings.sortedWith(
                compareByDescending<AnglerFishingStanding> { it.longestInches }
                    .thenByDescending { it.totalCaught }
                    .thenBy { it.anglerBibNumber }
            ),
            byMostCaught = standings.sortedWith(
                compareByDescending<AnglerFishingStanding> { it.totalCaught }
                    .thenByDescending { it.longestInches }
                    .thenBy { it.anglerBibNumber }
            ),
            bySpeciesVariety = standings.sortedWith(
                compareByDescending<AnglerFishingStanding> { it.distinctSpeciesCount }
                    .thenByDescending { it.longestInches }
                    .thenBy { it.anglerBibNumber }
            ),
        )
    }

    fun generateFishingDerbyLeaderboardPdf(
        context: Context,
        state: ActivitiesHubState,
    ): Result<File> = runCatching {
        val board = computeFishingDerbyLeaderboards(state.fishingCatches)
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            strokeWidth = 2f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10.5f
        }

        c.drawRoundRect(RectF(28f, 22f, 584f, 70f), 8f, 8f, hdrPaint)
        c.drawText("${studio.crestEmblem} FRONTIER DISTRICT • CATCH-AND-RELEASE FISHING DERBY", 40f, 44f, titleWhite)
        c.drawText(
            "Total Catches: ${board.totalCatches} • Live Release Rate: ${board.liveReleasePct}% • Outdoor Program (ext. 1225) • Zero Youth PII",
            40f,
            59f,
            subWhite,
        )

        var y = 96f
        fun drawCategory(heading: String, rows: List<String>) {
            c.drawText(heading, 32f, y, secPaint)
            c.drawLine(32f, y + 5f, 580f, y + 5f, linePaint)
            y += 22f
            if (rows.isEmpty()) {
                c.drawText("• Log catches by Unit # and Angler Bib # to populate standings.", 40f, y, bodyPaint)
                y += 20f
            } else {
                rows.take(8).forEach { r ->
                    c.drawText(r, 40f, y, bodyPaint)
                    y += 18f
                }
            }
            y += 12f
        }

        drawCategory(
            "🏆 LONGEST FISH STANDINGS (0.25\" PRECISION)",
            board.byLongestFish.mapIndexed { i, s ->
                "#${i + 1} Bib #${s.anglerBibNumber} (${s.unitLabel}) — %.2f\" %s (%d caught)".format(
                    Locale.US,
                    s.longestInches,
                    s.longestSpecies,
                    s.totalCaught,
                )
            },
        )
        drawCategory(
            "🎣 MOST FISH CAUGHT & RELEASED",
            board.byMostCaught.mapIndexed { i, s ->
                "#${i + 1} Bib #${s.anglerBibNumber} (${s.unitLabel}) — ${s.totalCaught} fish released (Best %.2f\")".format(
                    Locale.US,
                    s.longestInches,
                )
            },
        )
        drawCategory(
            "🐟 MULTI-SPECIES ANGLER VARIETY",
            board.bySpeciesVariety.mapIndexed { i, s ->
                "#${i + 1} Bib #${s.anglerBibNumber} (${s.unitLabel}) — ${s.distinctSpeciesCount} species (${s.totalCaught} total)"
            },
        )

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-fishing-derby-standings-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    // -------------------------------------------------------------------------
    // 4. MERIT BADGE MIDWAY & CUB ADVENTURE CLASSROOM MATRIX (DUDLEY SNYDER)
    // -------------------------------------------------------------------------

    fun allocateMidwayUnitSeats(
        classroom: MidwayClassroomEntry,
        unitLabel: String,
        seatCount: Int,
    ): MidwayClassroomEntry {
        val cleanUnit = V1800CommandSuite.scrubZeroYouthPiiText(unitLabel.trim())
        if (cleanUnit.isBlank()) return classroom
        val nextMap = classroom.unitSeatAllocations.toMutableMap()
        if (seatCount <= 0) {
            nextMap.remove(cleanUnit)
        } else {
            val othersSum = nextMap.filterKeys { !it.equals(cleanUnit, ignoreCase = true) }.values.sum()
            val maxAllowed = (classroom.capacitySeats - othersSum).coerceAtLeast(0)
            val existingKey = nextMap.keys.firstOrNull { it.equals(cleanUnit, ignoreCase = true) } ?: cleanUnit
            nextMap[existingKey] = seatCount.coerceAtMost(maxAllowed.coerceAtLeast(seatCount))
        }
        return classroom.copy(unitSeatAllocations = nextMap)
    }

    fun generateMidwayClassroomCatalogPdf(
        context: Context,
        state: ActivitiesHubState,
        trackFilter: String = "",
    ): Result<File> = runCatching {
        val classes = state.midwayClassrooms.filter {
            trackFilter.isBlank() || it.track == trackFilter
        }
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val clsBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f
        }

        c.drawRoundRect(RectF(28f, 22f, 584f, 70f), 8f, 8f, hdrPaint)
        c.drawText("${studio.crestEmblem} FRONTIER ADVANCEMENT & MERIT BADGE MIDWAY MATRIX", 40f, 44f, titleWhite)
        c.drawText(
            "Advancement Chair: Dudley Edward Snyder • ${classes.size} Classroom(s) • Aggregate Unit Seats Only (Zero Youth PII)",
            40f,
            59f,
            subWhite,
        )

        var y = 86f
        if (classes.isEmpty()) {
            c.drawText("Add Merit Badge or Cub Adventure classrooms in the Midway Matrix to print your catalog.", 36f, 110f, bodyPaint)
        } else {
            classes.take(9).forEach { cl ->
                c.drawRoundRect(RectF(28f, y, 584f, y + 68f), 8f, 8f, borderPaint)
                c.drawText(
                    "${cl.badgeOrAdventureTitle} • ${cl.periodLabel} @ ${cl.roomOrPavilion}",
                    38f,
                    y + 18f,
                    clsBold,
                )
                val clr = if (cl.counselorYptCbcVerified) "YPT/CBC Verified ✓" else "Verify Clearance"
                c.drawText(
                    "Counselor: ${cl.counselorName.ifBlank { "TBD" }} ($clr) • Seats: ${cl.filledSeats}/${cl.capacitySeats} filled (${cl.openSeats} open)",
                    38f,
                    y + 36f,
                    bodyPaint,
                )
                val unitsTxt = cl.unitSeatAllocations.entries.joinToString(", ") { "${it.key}: ${it.value}" }
                    .ifBlank { "Open registration" }
                c.drawText(
                    "Units: ${unitsTxt.take(54)}${if (cl.prerequisitesNote.isNotBlank()) " • Prereq: ${cl.prerequisitesNote.take(32)}" else ""}",
                    38f,
                    y + 54f,
                    bodyPaint,
                )
                y += 76f
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-midway-classroom-matrix-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    // -------------------------------------------------------------------------
    // 5. EVENING CAMPOREE CAMPFIRE RUN-ORDER & SKIT SCREENING BUILDER
    // -------------------------------------------------------------------------

    fun moveCampfireProgramItem(
        items: List<CampfireProgramItem>,
        itemId: String,
        direction: Int, // -1 up, +1 down
    ): List<CampfireProgramItem> {
        val sorted = items.sortedBy { it.orderIndex }.toMutableList()
        val idx = sorted.indexOfFirst { it.id == itemId }
        if (idx < 0) return sorted
        val targetIdx = (idx + direction).coerceIn(0, sorted.lastIndex)
        if (targetIdx == idx) return sorted
        val tmp = sorted[idx]
        sorted[idx] = sorted[targetIdx]
        sorted[targetIdx] = tmp
        return sorted.mapIndexed { i, it -> it.copy(orderIndex = i + 1) }
    }

    fun generateCampfireEmceeScriptPdf(
        context: Context,
        state: ActivitiesHubState,
    ): Result<File> = runCatching {
        val lineup = state.campfireProgram.sortedBy { it.orderIndex }
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        // Warm low-glare parchment/dark-header layout suitable for campfire flashlight or red-light reading
        c.drawColor(Color.WHITE)

        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(28, 12, 8) }
        val titleRed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 215, 170)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subRed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(253, 186, 116)
            textSize = 9.5f
        }
        val actBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(124, 45, 18)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
        }

        c.drawRoundRect(RectF(28f, 22f, 584f, 70f), 8f, 8f, hdrPaint)
        c.drawText("🔥 FRONTIER DISTRICT CAMPOREE • EVENING CAMPFIRE EMCEE SCRIPT", 40f, 44f, titleRed)
        c.drawText(
            "${lineup.size} Program Block(s) • ${lineup.count { it.screenedApproved }} Screened Scouting-Appropriate ✓ • Red-Flashlight Friendly",
            40f,
            59f,
            subRed,
        )

        var y = 96f
        if (lineup.isEmpty()) {
            c.drawText("Add Opening Flags, Unit Skits/Songs, OA Call-Outs, and Scoutmaster Vespers to print your script.", 36f, y, bodyPaint)
        } else {
            lineup.take(18).forEachIndexed { idx, item ->
                val unitPrefix = if (item.unitLabel.isNotBlank()) "${item.unitLabel} — " else ""
                val screenBadge = if (item.screenedApproved) "[Screened ✓]" else "[NEEDS SCREENING]"
                c.drawText(
                    "${idx + 1}. $unitPrefix${item.title}  •  ${CampfireItemKind.label(item.itemKind)} $screenBadge",
                    36f,
                    y,
                    actBold,
                )
                if (item.notesOrProps.isNotBlank()) {
                    y += 15f
                    c.drawText("   Cue / Props: ${item.notesOrProps}", 42f, y, bodyPaint)
                }
                y += 23f
            }
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-campfire-emcee-script-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    // -------------------------------------------------------------------------
    // 6. CONSERVATION & GOOD-TURN SERVICE IMPACT TRACKER + CERTIFICATES PDF
    // -------------------------------------------------------------------------

    fun computeConservationImpact(entries: List<ConservationServiceEntry>): ConservationAggregateImpact {
        return ConservationAggregateImpact(
            totalProjects = entries.size,
            participatingUnits = entries.map { it.unitLabel.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }.distinct().size,
            totalTrailFeet = entries.sumOf { it.trailFeetCleared.coerceAtLeast(0) },
            totalTrashLbs = entries.sumOf { it.trashLbsRemoved.coerceAtLeast(0.0) },
            totalTreesPlanted = entries.sumOf { it.treesPlanted.coerceAtLeast(0) },
            totalFoodItems = entries.sumOf { it.foodDriveItems.coerceAtLeast(0) },
            totalVolunteerHours = entries.sumOf { it.volunteerHours.coerceAtLeast(0) },
        )
    }

    fun generateConservationCertificatesPdf(
        context: Context,
        state: ActivitiesHubState,
    ): Result<File> = runCatching {
        val studio = state.crestStudio
        val hdrRgb = CrestPalettePreset.headerRgb(studio.accentPalette)
        val accRgb = CrestPalettePreset.accentRgb(studio.accentPalette)
        val entries = state.conservationLogs.ifEmpty {
            listOf(
                ConservationServiceEntry(
                    id = "sample",
                    projectTitle = "Frontier District Conservation & Good-Turn Service",
                    unitLabel = "Frontier District Units",
                    projectDate = LocalDate.now().toString(),
                )
            )
        }

        val doc = PdfDocument()
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hdrRgb }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accRgb
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val unitHero = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hdrRgb
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val centerBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 13f
            textAlign = Paint.Align.CENTER
        }

        entries.take(24).forEachIndexed { idx, entry ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(792, 612, idx + 1).create()) // Landscape
            val c = page.canvas
            c.drawColor(Color.WHITE)
            c.drawRoundRect(RectF(28f, 28f, 764f, 584f), 14f, 14f, borderPaint)
            c.drawRoundRect(RectF(48f, 48f, 744f, 112f), 10f, 10f, hdrPaint)
            c.drawText(
                "${studio.crestEmblem} HAWK MOUNTAIN COUNCIL • FRONTIER DISTRICT GOOD-TURN & CONSERVATION AWARD",
                68f,
                86f,
                titleWhite,
            )

            c.drawText("Presented with Scouting Gratitude to", 396f, 190f, centerBody)
            c.drawText(entry.unitLabel, 396f, 236f, unitHero)
            c.drawText("In recognition of outstanding Conservation & Community Good-Turn Service:", 396f, 286f, centerBody)
            c.drawText(entry.projectTitle, 396f, 318f, centerBody)

            val metrics = buildList {
                if (entry.volunteerHours > 0) add("${entry.volunteerHours} Service Hours")
                if (entry.trailFeetCleared > 0) add("${entry.trailFeetCleared} ft Trail Cleared")
                if (entry.trashLbsRemoved > 0.0) add("%.1f lbs Litter Removed".format(Locale.US, entry.trashLbsRemoved))
                if (entry.treesPlanted > 0) add("${entry.treesPlanted} Trees Planted")
                if (entry.foodDriveItems > 0) add("${entry.foodDriveItems} Food-Drive Items")
            }.joinToString("  •  ").ifBlank { "Dedicated Scout Conservation & Community Stewardship" }

            c.drawText(metrics, 396f, 372f, centerBody)
            c.drawText(
                "Date: ${entry.projectDate.ifBlank { LocalDate.now().toString() }}  •  ${state.profile.name}, Frontier District Activities Chair",
                396f,
                470f,
                centerBody,
            )
            c.drawText(
                "Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406",
                396f,
                532f,
                centerBody,
            )
            doc.finishPage(page)
        }

        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(outDir, "frontier-conservation-service-certificates-${LocalDate.now()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }
}
