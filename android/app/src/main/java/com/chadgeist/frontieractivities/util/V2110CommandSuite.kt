package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

// ============================================================================
// v21.1.0 — WAVE 11: CLEAN GOOGLE-CALENDAR-STYLE SEASONAL PHOTOGRAPHY &
// RANGE & TARGET ACTIVITIES (RATA) RELAY, ARMORER & RATIO COMMAND
// ============================================================================

object CleanCoverPhotoCatalog {
    const val AUTO = "AUTO"
    const val NONE = "NONE"
    const val CUSTOM = "CUSTOM"

    const val FRONTIER_RIDGE = "frontier_ridge"
    const val HMSR_CAMP = "hmsr_camp"
    const val KLONDIKE_SLED = "klondike_sled"
    const val TRAIL_BRIDGE = "trail_bridge"
    const val COMPASS_TOPO = "compass_topo"
    const val CAMP_COFFEE = "camp_coffee"

    data class PhotoOption(
        val key: String,
        val label: String,
        val drawableRes: Int?,
        val webPath: String?,
        val caption: String,
    )

    val presets: List<PhotoOption> = listOf(
        PhotoOption(AUTO, "Auto Seasonal", null, null, "Matches season & event type"),
        PhotoOption(FRONTIER_RIDGE, "Frontier Ridge", R.drawable.photo_frontier_ridge, "/photos/photo_frontier_ridge.jpg", "Blue Mountain & Appalachian Ridge"),
        PhotoOption(HMSR_CAMP, "HMSR Camp", R.drawable.photo_hmsr_camp, "/photos/photo_hmsr_camp.jpg", "Hawk Mountain Scout Reservation"),
        PhotoOption(KLONDIKE_SLED, "Winter Klondike", R.drawable.photo_klondike_sled, "/photos/photo_klondike_sled.jpg", "Winter Klondike Trail & Sled"),
        PhotoOption(TRAIL_BRIDGE, "Trail Bridge", R.drawable.photo_trail_bridge, "/photos/photo_trail_bridge.jpg", "Woodland Trail & Pioneering Bridge"),
        PhotoOption(COMPASS_TOPO, "Compass & Topo", R.drawable.photo_compass_topo, "/photos/photo_compass_topo.jpg", "Orienteering, Navigation & Fieldcraft"),
        PhotoOption(CAMP_COFFEE, "Camp Hospitality", R.drawable.photo_camp_coffee, "/photos/photo_camp_coffee.jpg", "Morning Camp Coffee & Roundtable"),
        PhotoOption(NONE, "No Photo", null, null, "Compact text-only header"),
    )

    fun inferPresetKeyForActivity(activity: DistrictActivity): String {
        val text = "${activity.title} ${activity.categoryKey} ${activity.seasonLabel} ${activity.venue}".lowercase(Locale.US)
        val month = runCatching { LocalDate.parse(activity.targetDate.trim()).monthValue }.getOrNull()

        return when {
            text.contains("klondike") || text.contains("sled") || text.contains("winter") || text.contains("okpik") -> KLONDIKE_SLED
            text.contains("day camp") || text.contains("hmsr") || text.contains("hawk mountain") || text.contains("summer") -> HMSR_CAMP
            text.contains("orienteer") || text.contains("compass") || text.contains("first aid") || text.contains("range") || text.contains("rata") || text.contains("archery") -> COMPASS_TOPO
            text.contains("pioneer") || text.contains("bridge") || text.contains("crossover") || text.contains("webelos") || text.contains("regatta") -> TRAIL_BRIDGE
            text.contains("cook") || text.contains("dinner") || text.contains("banquet") || text.contains("roundtable") || text.contains("coffee") -> CAMP_COFFEE
            month in listOf(12, 1, 2) -> KLONDIKE_SLED
            month in 3..5 -> TRAIL_BRIDGE
            month in 6..8 -> HMSR_CAMP
            activity.track == ActivityTrack.DAY_CAMP -> HMSR_CAMP
            else -> FRONTIER_RIDGE
        }
    }

    fun inferSeasonalBannerKey(today: LocalDate = LocalDate.now()): PhotoOption {
        val key = when (today.monthValue) {
            12, 1, 2 -> KLONDIKE_SLED
            3, 4, 5 -> TRAIL_BRIDGE
            6, 7, 8 -> HMSR_CAMP
            else -> FRONTIER_RIDGE
        }
        return presets.first { it.key == key }
    }

    fun resolveDrawableRes(activity: DistrictActivity): Int? {
        val key = when (activity.coverPhotoKey.ifBlank { AUTO }) {
            NONE -> return null
            CUSTOM -> if (activity.coverPhotoDataUrl.isNotBlank()) return null else inferPresetKeyForActivity(activity)
            AUTO -> inferPresetKeyForActivity(activity)
            else -> activity.coverPhotoKey
        }
        return presets.firstOrNull { it.key == key }?.drawableRes ?: R.drawable.photo_frontier_ridge
    }

    /**
     * Decodes a user-selected image URI, downscales to <= 960px max edge, and re-encodes as
     * fresh JPEG bytes (which strips 100% of raw EXIF/GPS/device camera metadata).
     */
    fun importExifStrippedCoverDataUrl(context: Context, uri: Uri, maxEdgePx: Int = 960): String? {
        return runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sample = 1
            while (max(boundsOpts.outWidth / sample, boundsOpts.outHeight / sample) > maxEdgePx * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

            val longest = max(decoded.width, decoded.height)
            val scaled = if (longest > maxEdgePx) {
                val ratio = maxEdgePx.toFloat() / longest.toFloat()
                val w = max(1, (decoded.width * ratio).toInt())
                val h = max(1, (decoded.height * ratio).toInt())
                Bitmap.createScaledBitmap(decoded, w, h, true)
            } else {
                decoded
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        }.getOrNull()
    }

    fun decodeDataUrlBitmap(dataUrl: String): Bitmap? {
        if (!dataUrl.startsWith("data:image/")) return null
        val comma = dataUrl.indexOf(',')
        if (comma < 0) return null
        return runCatching {
            val bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}

object RataDiscipline {
    const val ARCHERY = "ARCHERY"
    const val BB_GUN = "BB_GUN"
    const val SLINGSHOT = "SLINGSHOT"
    const val RIFLE_22 = "RIFLE_22"
    const val SHOTGUN = "SHOTGUN"
    const val CHALKBALL = "CHALKBALL"
    const val TOMAHAWK = "TOMAHAWK"

    data class Spec(
        val code: String,
        val label: String,
        val requiredCredential: String,
        val maxShootersPerSupervisor: Int,
        val maxShootersPerCoach: Int,
        val cubEligible: Boolean,
        val ageRuleNote: String,
    )

    val all: List<Spec> = listOf(
        Spec(
            code = ARCHERY,
            label = "Archery",
            requiredCredential = "USA Archery Level 1+ or Scouting Rangemaster",
            maxShootersPerSupervisor = 8,
            maxShootersPerCoach = 8,
            cubEligible = true,
            ageRuleNote = "Cub Scouts (District/Council range only) & Scouts BSA/Venturing • Max 1:8 line ratio",
        ),
        Spec(
            code = BB_GUN,
            label = "BB Gun",
            requiredCredential = "NRA RSO or Scouting Rangemaster",
            maxShootersPerSupervisor = 8,
            maxShootersPerCoach = 8,
            cubEligible = true,
            ageRuleNote = "Tiger–AOL & Scouts BSA (Lions not eligible for BB; Tigers require 1:1 adult partner)",
        ),
        Spec(
            code = SLINGSHOT,
            label = "Slingshot",
            requiredCredential = "Scouting Rangemaster or NRA RSO",
            maxShootersPerSupervisor = 8,
            maxShootersPerCoach = 8,
            cubEligible = true,
            ageRuleNote = "Lion–AOL Cub Scouts & Scouts BSA (District/Council range) • Max 1:8 line ratio",
        ),
        Spec(
            code = RIFLE_22,
            label = ".22 Rimfire Rifle",
            requiredCredential = "NRA Certified RSO + NRA Rifle Instructor",
            maxShootersPerSupervisor = 8,
            maxShootersPerCoach = 2,
            cubEligible = false,
            ageRuleNote = "Scouts BSA, Venturing & Sea Scouts ONLY (Not permitted for Cub Scouts)",
        ),
        Spec(
            code = SHOTGUN,
            label = "Shotgun / Clays",
            requiredCredential = "NRA Certified RSO + NRA Shotgun Instructor",
            maxShootersPerSupervisor = 8,
            maxShootersPerCoach = 1,
            cubEligible = false,
            ageRuleNote = "Scouts BSA, Venturing & Sea Scouts ONLY • Strict 1:1 coach at active firing station",
        ),
        Spec(
            code = CHALKBALL,
            label = "Chalkball / Sporting Arrows",
            requiredCredential = "NRA Certified RSO or Trained Rangemaster",
            maxShootersPerSupervisor = 8,
            maxShootersPerCoach = 4,
            cubEligible = false,
            ageRuleNote = "Scouts BSA, Venturing & Sea Scouts ONLY (Targets only — zero human targets per GTSS)",
        ),
        Spec(
            code = TOMAHAWK,
            label = "Tomahawk / Throwing",
            requiredCredential = "Trained Range Supervisor (21+)",
            maxShootersPerSupervisor = 4,
            maxShootersPerCoach = 4,
            cubEligible = false,
            ageRuleNote = "Scouts BSA, Venturing & Sea Scouts ONLY • 15-ft throwing-bay spacing & max 1:4 ratio",
        ),
    )

    fun specFor(code: String): Spec = all.firstOrNull { it.code == code } ?: all.first()
}

object RataLineStatus {
    const val COLD_SAFE = "COLD_SAFE"
    const val HOT_FIRING = "HOT_FIRING"
    const val CEASEFIRE_HOLD = "CEASEFIRE_HOLD"

    fun label(code: String): String = when (code) {
        HOT_FIRING -> "Hot Line — Firing Active"
        CEASEFIRE_HOLD -> "CEASEFIRE HOLD"
        else -> "Cold Line — Safe / Target Pull"
    }
}

data class RataRelaySlot(
    val id: String,
    val relayNumber: Int,
    val timeLabel: String = "9:00 AM",
    val unitLabel: String,
    val benchAssignment: String = "Benches A–D",
    val shooterCount: Int = 6,
    val status: String = "STAGED", // STAGED, ON_LINE, COMPLETE
)

data class RataArmorerLotEntry(
    val id: String,
    val itemLabel: String,
    val lotCode: String = "",
    val issuedQty: Int = 0,
    val returnedUnfiredQty: Int = 0,
    val expendedQty: Int = 0,
    val eyeEarSanitized: Boolean = true,
) {
    val varianceQty: Int
        get() = issuedQty - (returnedUnfiredQty + expendedQty)
}

data class RataPostalQualifierScore(
    val id: String,
    val discipline: String = RataDiscipline.ARCHERY,
    val unitLabel: String,
    val shooterBib: String, // Zero Youth PII: Bib # only (e.g., R-104)
    val points: Int,
    val xRingCount: Int = 0,
)

data class RataRangeCommandConfig(
    val activeDiscipline: String = RataDiscipline.ARCHERY,
    val activeTrackContext: String = ActivityTrack.CUB_SCOUTS,
    val activeFiringBenches: Int = 8,
    val certifiedRsoOrRangemasters: Int = 1,
    val certifiedInstructorsOrCoaches: Int = 2,
    val rangeOfficerLeadName: String = "",
    val credentialCertIdNote: String = "",
    val lineStatus: String = RataLineStatus.COLD_SAFE,
    val relayDurationMinutes: Int = 15,
    val activeRelayNumber: Int = 1,
    val relayEndEpochMs: Long = 0L,
    val ceasefireReasonNote: String = "",
    val checkedCommandSteps: List<String> = emptyList(),
    val relays: List<RataRelaySlot> = emptyList(),
    val armorerLots: List<RataArmorerLotEntry> = emptyList(),
    val postalScores: List<RataPostalQualifierScore> = emptyList(),
)

data class RataRatioEvaluation(
    val isCompliant: Boolean,
    val badge: String,
    val detail: String,
    val tone: HorizonVerdictTone,
    val requiredSupervisors: Int,
    val requiredCoaches: Int,
)

object V2110CommandSuite {

    val RANGE_BRIEFING_STEPS: List<Pair<String, String>> = listOf(
        "cmd-ppe" to "1. Eye & ear/arm-guard PPE fitted on all shooters & coaches behind wait line",
        "cmd-flags" to "2. Red range flag raised, downrange berm & side safety gates verified clear",
        "cmd-ready-q" to "3. Range Officer call: \"Archers / Shooters to the line — Is the Line Ready?\"",
        "cmd-load" to "4. Range Officer call: \"The Line Is Ready — Load / Nock on command only\"",
        "cmd-fire" to "5. Range Officer call: \"Commence Firing\" (1 whistle blast)",
        "cmd-cease" to "6. End of relay: \"Cease Fire — Unload, actions open / bows racked, step back\"",
        "cmd-cold" to "7. Chamber/bow check verified -> \"The Line Is Cold & Safe — Retrieve targets\"",
    )

    fun evaluateRataRatio(config: RataRangeCommandConfig): RataRatioEvaluation {
        val spec = RataDiscipline.specFor(config.activeDiscipline)
        val benches = config.activeFiringBenches.coerceIn(1, 32)
        val reqSup = max(1, ceil(benches.toDouble() / spec.maxShootersPerSupervisor.toDouble()).toInt())
        val reqCoach = if (spec.code == RataDiscipline.RIFLE_22 || spec.code == RataDiscipline.SHOTGUN || spec.code == RataDiscipline.CHALKBALL) {
            max(1, ceil(benches.toDouble() / spec.maxShootersPerCoach.toDouble()).toInt())
        } else {
            reqSup
        }

        if (config.activeTrackContext == ActivityTrack.CUB_SCOUTS && !spec.cubEligible) {
            return RataRatioEvaluation(
                isCompliant = false,
                badge = "Cub Track Restricted",
                detail = "${spec.label} is restricted to Scouts BSA / Venturing / Sea Scouts under Scouting America GTSS.",
                tone = HorizonVerdictTone.URGENT,
                requiredSupervisors = reqSup,
                requiredCoaches = reqCoach,
            )
        }

        if (config.lineStatus == RataLineStatus.CEASEFIRE_HOLD) {
            return RataRatioEvaluation(
                isCompliant = false,
                badge = "CEASEFIRE HOLD",
                detail = config.ceasefireReasonNote.ifBlank { "All equipment grounded & actions open until Range Officer clears hold." },
                tone = HorizonVerdictTone.URGENT,
                requiredSupervisors = reqSup,
                requiredCoaches = reqCoach,
            )
        }

        val supShort = max(0, reqSup - config.certifiedRsoOrRangemasters)
        val coachShort = if (spec.code in listOf(RataDiscipline.RIFLE_22, RataDiscipline.SHOTGUN, RataDiscipline.CHALKBALL)) {
            max(0, reqCoach - config.certifiedInstructorsOrCoaches)
        } else 0

        return if (supShort == 0 && coachShort == 0) {
            RataRatioEvaluation(
                isCompliant = true,
                badge = "Ratio Verified ($benches Benches)",
                detail = "${spec.label}: ${config.certifiedRsoOrRangemasters}/$reqSup RSO/Rangemaster • ${spec.requiredCredential}",
                tone = HorizonVerdictTone.GOOD,
                requiredSupervisors = reqSup,
                requiredCoaches = reqCoach,
            )
        } else {
            val parts = buildList {
                if (supShort > 0) add("+$supShort RSO/Rangemaster")
                if (coachShort > 0) add("+$coachShort Instructor/Coach")
            }.joinToString(" & ")
            RataRatioEvaluation(
                isCompliant = false,
                badge = "Needs $parts",
                detail = "For $benches active benches in ${spec.label}, GTSS requires $reqSup supervisor(s) and $reqCoach line coach(es).",
                tone = HorizonVerdictTone.WARN,
                requiredSupervisors = reqSup,
                requiredCoaches = reqCoach,
            )
        }
    }

    fun rankPostalScores(scores: List<RataPostalQualifierScore>, disciplineFilter: String? = null): List<RataPostalQualifierScore> {
        return scores
            .filter { disciplineFilter.isNullOrBlank() || it.discipline == disciplineFilter }
            .sortedWith(
                compareByDescending<RataPostalQualifierScore> { it.points }
                    .thenByDescending { it.xRingCount }
                    .thenBy { it.shooterBib }
            )
    }

    fun advanceToNextRelay(config: RataRangeCommandConfig): RataRangeCommandConfig {
        if (config.relays.isEmpty()) {
            return config.copy(
                activeRelayNumber = config.activeRelayNumber + 1,
                lineStatus = RataLineStatus.COLD_SAFE,
            )
        }
        val sorted = config.relays.sortedBy { it.relayNumber }
        val currentOnline = sorted.firstOrNull { it.status == "ON_LINE" }
        val nextStaged = sorted.firstOrNull { it.status == "STAGED" }
        val updatedRelays = sorted.map { slot ->
            when {
                currentOnline != null && slot.id == currentOnline.id -> slot.copy(status = "COMPLETE")
                nextStaged != null && slot.id == nextStaged.id -> slot.copy(status = "ON_LINE")
                else -> slot
            }
        }
        val nextNum = nextStaged?.relayNumber ?: (currentOnline?.relayNumber?.plus(1) ?: config.activeRelayNumber)
        return config.copy(
            relays = updatedRelays,
            activeRelayNumber = nextNum,
            lineStatus = RataLineStatus.COLD_SAFE,
        )
    }

    fun encodeRataConfigJson(cfg: RataRangeCommandConfig): JSONObject = JSONObject().apply {
        put("activeDiscipline", cfg.activeDiscipline)
        put("activeTrackContext", cfg.activeTrackContext)
        put("activeFiringBenches", cfg.activeFiringBenches)
        put("certifiedRsoOrRangemasters", cfg.certifiedRsoOrRangemasters)
        put("certifiedInstructorsOrCoaches", cfg.certifiedInstructorsOrCoaches)
        put("rangeOfficerLeadName", cfg.rangeOfficerLeadName)
        put("credentialCertIdNote", cfg.credentialCertIdNote)
        put("lineStatus", cfg.lineStatus)
        put("relayDurationMinutes", cfg.relayDurationMinutes)
        put("activeRelayNumber", cfg.activeRelayNumber)
        put("relayEndEpochMs", cfg.relayEndEpochMs)
        put("ceasefireReasonNote", cfg.ceasefireReasonNote)
        put("checkedCommandSteps", JSONArray().apply { cfg.checkedCommandSteps.forEach { put(it) } })
        put("relays", JSONArray().apply {
            cfg.relays.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("relayNumber", r.relayNumber)
                    put("timeLabel", r.timeLabel)
                    put("unitLabel", r.unitLabel)
                    put("benchAssignment", r.benchAssignment)
                    put("shooterCount", r.shooterCount)
                    put("status", r.status)
                })
            }
        })
        put("armorerLots", JSONArray().apply {
            cfg.armorerLots.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("itemLabel", a.itemLabel)
                    put("lotCode", a.lotCode)
                    put("issuedQty", a.issuedQty)
                    put("returnedUnfiredQty", a.returnedUnfiredQty)
                    put("expendedQty", a.expendedQty)
                    put("eyeEarSanitized", a.eyeEarSanitized)
                })
            }
        })
        put("postalScores", JSONArray().apply {
            cfg.postalScores.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("discipline", s.discipline)
                    put("unitLabel", s.unitLabel)
                    put("shooterBib", s.shooterBib)
                    put("points", s.points)
                    put("xRingCount", s.xRingCount)
                })
            }
        })
    }

    fun decodeRataConfigJson(obj: JSONObject?): RataRangeCommandConfig {
        if (obj == null) return RataRangeCommandConfig()
        val steps = obj.optJSONArray("checkedCommandSteps")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotBlank()) add(v)
                }
            }
        } ?: emptyList()

        val relays = obj.optJSONArray("relays")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        RataRelaySlot(
                            id = o.optString("id", "rel-$i"),
                            relayNumber = o.optInt("relayNumber", i + 1),
                            timeLabel = o.optString("timeLabel", "9:00 AM"),
                            unitLabel = o.optString("unitLabel", "Unit"),
                            benchAssignment = o.optString("benchAssignment", "Benches A–D"),
                            shooterCount = o.optInt("shooterCount", 6),
                            status = o.optString("status", "STAGED"),
                        )
                    )
                }
            }
        } ?: emptyList()

        val lots = obj.optJSONArray("armorerLots")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        RataArmorerLotEntry(
                            id = o.optString("id", "lot-$i"),
                            itemLabel = o.optString("itemLabel", ""),
                            lotCode = o.optString("lotCode", ""),
                            issuedQty = o.optInt("issuedQty", 0),
                            returnedUnfiredQty = o.optInt("returnedUnfiredQty", 0),
                            expendedQty = o.optInt("expendedQty", 0),
                            eyeEarSanitized = o.optBoolean("eyeEarSanitized", true),
                        )
                    )
                }
            }
        } ?: emptyList()

        val scores = obj.optJSONArray("postalScores")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        RataPostalQualifierScore(
                            id = o.optString("id", "ps-$i"),
                            discipline = o.optString("discipline", RataDiscipline.ARCHERY),
                            unitLabel = o.optString("unitLabel", "Unit"),
                            shooterBib = o.optString("shooterBib", "R-${101 + i}"),
                            points = o.optInt("points", 0),
                            xRingCount = o.optInt("xRingCount", 0),
                        )
                    )
                }
            }
        } ?: emptyList()

        return RataRangeCommandConfig(
            activeDiscipline = obj.optString("activeDiscipline", RataDiscipline.ARCHERY),
            activeTrackContext = obj.optString("activeTrackContext", ActivityTrack.CUB_SCOUTS),
            activeFiringBenches = obj.optInt("activeFiringBenches", 8).coerceIn(1, 32),
            certifiedRsoOrRangemasters = obj.optInt("certifiedRsoOrRangemasters", 1).coerceIn(0, 16),
            certifiedInstructorsOrCoaches = obj.optInt("certifiedInstructorsOrCoaches", 2).coerceIn(0, 32),
            rangeOfficerLeadName = obj.optString("rangeOfficerLeadName", ""),
            credentialCertIdNote = obj.optString("credentialCertIdNote", ""),
            lineStatus = obj.optString("lineStatus", RataLineStatus.COLD_SAFE),
            relayDurationMinutes = obj.optInt("relayDurationMinutes", 15).coerceIn(5, 60),
            activeRelayNumber = obj.optInt("activeRelayNumber", 1).coerceAtLeast(1),
            relayEndEpochMs = obj.optLong("relayEndEpochMs", 0L),
            ceasefireReasonNote = obj.optString("ceasefireReasonNote", ""),
            checkedCommandSteps = steps,
            relays = relays,
            armorerLots = lots,
            postalScores = scores,
        )
    }

    /**
     * Generates a clean 1-Page RATA Range Marshal, Relay, Armorer & Zero-PII Postal Qualifier PDF.
     */
    fun exportRataMarshalReportPdf(context: Context, state: ActivitiesHubState): File {
        val cfg = state.rataRangeCommand
        val spec = RataDiscipline.specFor(cfg.activeDiscipline)
        val eval = evaluateRataRatio(cfg)
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 87, 208)
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val h2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 31, 31)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 58, 64)
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 226, 235)
            strokeWidth = 1f
        }

        var y = 44f
        canvas.drawText("FRONTIER DISTRICT • RATA RANGE MARSHAL & ARMORER REPORT", 36f, y, titlePaint)
        y += 16f
        canvas.drawText(
            "${state.profile.councilName} • Beaver Family Service Center (610) 926-3406 ext. 1218 / 1225 • Zero Youth PII",
            36f,
            y,
            bodyPaint,
        )
        y += 12f
        canvas.drawLine(36f, y, 576f, y, linePaint)
        y += 20f

        canvas.drawText("1. DISCIPLINE, CREDENTIALS & RATIO GATE", 36f, y, h2Paint)
        y += 15f
        canvas.drawText("• Discipline: ${spec.label} (${ActivityTrack.label(cfg.activeTrackContext)}) • Status: ${RataLineStatus.label(cfg.lineStatus)}", 42f, y, bodyPaint)
        y += 13f
        canvas.drawText("• Ratio Verdict: ${eval.badge} — ${eval.detail}", 42f, y, bodyPaint)
        y += 13f
        canvas.drawText(
            "• Range Officer: ${cfg.rangeOfficerLeadName.ifBlank { "________________" }} • Credential / Cert: ${cfg.credentialCertIdNote.ifBlank { spec.requiredCredential }}",
            42f,
            y,
            bodyPaint,
        )
        y += 20f

        canvas.drawText("2. FIRING-LINE RELAY DISPATCH (${cfg.relays.size} Relays • ${cfg.relayDurationMinutes}m Blocks)", 36f, y, h2Paint)
        y += 15f
        if (cfg.relays.isEmpty()) {
            canvas.drawText("• No relays queued yet — assign Units & Benches in RATA Range Command.", 42f, y, bodyPaint)
            y += 14f
        } else {
            cfg.relays.sortedBy { it.relayNumber }.take(10).forEach { r ->
                canvas.drawText(
                    "• Relay #${r.relayNumber} (${r.timeLabel}) — ${r.unitLabel} • ${r.benchAssignment} (${r.shooterCount} shooters) [${r.status}]",
                    42f,
                    y,
                    bodyPaint,
                )
                y += 13f
            }
        }
        y += 10f

        canvas.drawText("3. ARMORER AMMO, CO2, TARGET & PPE SANITATION LEDGER", 36f, y, h2Paint)
        y += 15f
        if (cfg.armorerLots.isEmpty()) {
            canvas.drawText("• No sealed lots logged.", 42f, y, bodyPaint)
            y += 14f
        } else {
            cfg.armorerLots.take(8).forEach { lot ->
                val ppe = if (lot.eyeEarSanitized) "PPE Sanitized ✓" else "Sanitize Pending"
                canvas.drawText(
                    "• ${lot.itemLabel} (Lot ${lot.lotCode.ifBlank { "—" }}): Issued ${lot.issuedQty} | Ret ${lot.returnedUnfiredQty} | Exp ${lot.expendedQty} | Var ${lot.varianceQty} | $ppe",
                    42f,
                    y,
                    bodyPaint,
                )
                y += 13f
            }
        }
        y += 10f

        canvas.drawText("4. ZERO-PII POSTAL SHOOT QUALIFIER STANDINGS (UNIT # + BIB # ONLY)", 36f, y, h2Paint)
        y += 15f
        val topScores = rankPostalScores(cfg.postalScores).take(10)
        if (topScores.isEmpty()) {
            canvas.drawText("• No postal target qualifiers recorded.", 42f, y, bodyPaint)
        } else {
            topScores.forEachIndexed { idx, sc ->
                val dSpec = RataDiscipline.specFor(sc.discipline)
                canvas.drawText(
                    "#${min(idx + 1, 99)} Bib ${sc.shooterBib} (${sc.unitLabel}) — ${dSpec.label}: ${sc.points} pts (${sc.xRingCount}X)",
                    42f,
                    y,
                    bodyPaint,
                )
                y += 13f
            }
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "Frontier_RATA_Range_Marshal_${LocalDate.now()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}
