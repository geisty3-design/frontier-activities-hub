package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.DistrictActivity
import com.chadgeist.frontieractivities.model.EventGearTote
import com.chadgeist.frontieractivities.model.HorizonVerdictTone
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

// =========================================================================
// WAVE 3 (v11.0.0) SCOUTING AMERICA SAFE, RANGE OPS & EMERGENCY READINESS
// 100% USER-ONLY DATA • ZERO PRE-SEEDED RECORDS • STRICTLY ZERO YOUTH PII
// =========================================================================

object SafeRangeDiscipline {
    const val ARCHERY = "ARCHERY"
    const val BB_GUN = "BB_GUN"
    const val SLINGSHOT = "SLINGSHOT"
    const val RIFLE_SHOTGUN_1_TO_1 = "RIFLE_SHOTGUN_1_TO_1"
    const val CAMPFIRE_PROGRAM = "CAMPFIRE_PROGRAM"
    const val PARKING_TRAFFIC = "PARKING_TRAFFIC"
    const val TWO_DEEP_GENERAL = "TWO_DEEP_GENERAL"

    val preflightOrdered = listOf(
        ARCHERY,
        BB_GUN,
        SLINGSHOT,
        CAMPFIRE_PROGRAM,
        PARKING_TRAFFIC,
        TWO_DEEP_GENERAL,
    )

    val rangeThroughputOrdered = listOf(
        ARCHERY,
        BB_GUN,
        SLINGSHOT,
        RIFLE_SHOTGUN_1_TO_1,
    )

    fun label(code: String): String = when (code) {
        ARCHERY -> "Archery Range (1:8 Scouting America Ratio)"
        BB_GUN -> "BB Gun Range (1:8 Scouting America Ratio)"
        SLINGSHOT -> "Slingshot / Wrist-Rocket Range (1:8 Ratio)"
        RIFLE_SHOTGUN_1_TO_1 -> "Scouts BSA Rifle / Shotgun (1:8 RSO + 1:1 Coach)"
        CAMPFIRE_PROGRAM -> "Campfire Arena & Fire-Guard Pre-Flight"
        PARKING_TRAFFIC -> "Parking, Traffic Cones & EMS Fire-Lane"
        else -> "Scouting America SAFE & Two-Deep Event Sign-Off"
    }

    fun shortLabel(code: String): String = when (code) {
        ARCHERY -> "🏹 Archery"
        BB_GUN -> "🎯 BB Gun"
        SLINGSHOT -> "🪨 Slingshot"
        RIFLE_SHOTGUN_1_TO_1 -> "🔫 Rifle/Shotgun"
        CAMPFIRE_PROGRAM -> "🔥 Campfire"
        PARKING_TRAFFIC -> "🚧 Parking/EMS"
        else -> "🛡️ SAFE & 2-Deep"
    }

    fun maxShootersPerRangemaster(code: String): Int = when (code) {
        RIFLE_SHOTGUN_1_TO_1 -> 8
        else -> 8
    }
}

data class SafeRangePreflightRecord(
    val id: String,
    val activityId: String = "",
    val discipline: String = SafeRangeDiscipline.ARCHERY,
    val rangemasterOrLeadName: String = "",
    val credentialOrCertNote: String = "",
    val verifierTwoDeepName: String = "",
    val bayCount: Int = 8,
    val checkedItemKeys: List<String> = emptyList(),
    val notes: String = "",
    val signedOffAtIso: String = "",
) {
    val totalRequiredItems: Int
        get() = V1100CommandSuite.checklistItemsForDiscipline(discipline).size

    val isFullyChecked: Boolean
        get() {
            val reqKeys = V1100CommandSuite.checklistItemsForDiscipline(discipline).map { it.first }
            return reqKeys.all { it in checkedItemKeys }
        }

    val isSignedAndCompliant: Boolean
        get() = isFullyChecked &&
            rangemasterOrLeadName.isNotBlank() &&
            verifierTwoDeepName.isNotBlank() &&
            signedOffAtIso.isNotBlank()
}

data class ShootingSportsThroughputResult(
    val discipline: String,
    val firingBays: Int,
    val relayMinutes: Int,
    val rotationBlockMinutes: Int,
    val operatingHours: Double,
    val expectedYouth: Int,
    val maxShootersPerRangemaster: Int,
    val requiredCertifiedRangemasters: Int,
    val requiredLineCoachesOrAssistants: Int,
    val totalTwoDeepRangeStaff: Int,
    val relaysPerBlock: Int,
    val maxYouthPerRotationBlock: Int,
    val scoutsPerHour: Int,
    val maxDailyCapacity: Int,
    val totalRelaysNeededForExpectedYouth: Int,
    val hoursNeededForExpectedYouth: Double,
    val capacityMarginYouth: Int,
    val tone: HorizonVerdictTone,
    val verdictBadge: String,
    val recommendation: String,
)

data class EmergencyActionPlanConfig(
    val id: String,
    val activityId: String = "",
    val venueOverrideName: String = "",
    val emsGateDropInstructions: String = "Keep main camp / school fire-lane clear; meet EMS rig at main entrance with orange strobe & guide to station.",
    val severeWeatherShelterZone: String = "Main Dining Hall / School Gymnasium Interior Corridor",
    val healthOfficerName: String = "",
    val healthOfficerPhone: String = "",
    val radioMedicalChannel: String = "FRS/GMRS Ch 3 • Medical / Safety (Ch 1 • Event HQ)",
    val customNotes: String = "",
)

data class ShelterAccountabilityEntry(
    val id: String,
    val activityId: String = "",
    val unitLabel: String,
    val youthCount: Int = 0,
    val adultCount: Int = 0,
    val shelterZone: String = "Main Shelter",
    val accountedFor: Boolean = false,
    val checkedAtLabel: String = "",
    val notes: String = "",
)

data class ShelterAccountabilitySummary(
    val totalUnits: Int,
    val accountedUnits: Int,
    val missingUnits: Int,
    val totalYouth: Int,
    val accountedYouth: Int,
    val totalAdults: Int,
    val accountedAdults: Int,
    val allClear: Boolean,
)

object SiteZoneKind {
    const val CAMPSITE = "CAMPSITE"
    const val PAVILION = "PAVILION"
    const val PIT_TABLE = "PIT_TABLE"
    const val ACTIVITY_BAY = "ACTIVITY_BAY"

    val ordered = listOf(CAMPSITE, PAVILION, PIT_TABLE, ACTIVITY_BAY)

    fun label(kind: String): String = when (kind) {
        PAVILION -> "Pavilion / Rain Shelter"
        PIT_TABLE -> "Gym Pit Table / Den Bay"
        ACTIVITY_BAY -> "Program / Range Area"
        else -> "HMSR / Camporee Campsite"
    }
}

data class AssignedZoneUnit(
    val unitLabel: String,
    val headcount: Int,
    val notes: String = "",
)

data class SiteCapacityZone(
    val id: String,
    val activityId: String = "",
    val zoneName: String,
    val zoneKind: String = SiteZoneKind.CAMPSITE,
    val maxHeadcount: Int = 30,
    val assignedUnits: List<AssignedZoneUnit> = emptyList(),
    val notes: String = "",
) {
    val usedHeadcount: Int
        get() = assignedUnits.sumOf { it.headcount.coerceAtLeast(0) }

    val remainingHeadcount: Int
        get() = maxHeadcount - usedHeadcount

    val utilizationPct: Int
        get() = if (maxHeadcount <= 0) 0 else ((usedHeadcount.toDouble() / maxHeadcount.toDouble()) * 100.0).roundToInt()

    val isOverbooked: Boolean
        get() = maxHeadcount > 0 && usedHeadcount > maxHeadcount
}

object ToteInspectionKind {
    const val SCALE_5OZ_CALIBRATION = "SCALE_5OZ_CALIBRATION"
    const val FIRST_AID_RESTOCK = "FIRST_AID_RESTOCK"
    const val RANGE_BOW_BB_CHECK = "RANGE_BOW_BB_CHECK"
    const val FIRE_EXTINGUISHER_TAG = "FIRE_EXTINGUISHER_TAG"
    const val RADIO_BATTERY_CYCLE = "RADIO_BATTERY_CYCLE"
    const val GENERAL_TOTE_AUDIT = "GENERAL_TOTE_AUDIT"

    val ordered = listOf(
        SCALE_5OZ_CALIBRATION,
        FIRST_AID_RESTOCK,
        RANGE_BOW_BB_CHECK,
        FIRE_EXTINGUISHER_TAG,
        RADIO_BATTERY_CYCLE,
        GENERAL_TOTE_AUDIT,
    )

    fun label(kind: String): String = when (kind) {
        SCALE_5OZ_CALIBRATION -> "⚖️ 5.00 oz Derby Scale Calibration"
        FIRST_AID_RESTOCK -> "🩺 First Aid Tote Restock & Expiration"
        RANGE_BOW_BB_CHECK -> "🏹 Bowstring / BB Eye-Pro Safety Check"
        FIRE_EXTINGUISHER_TAG -> "🧯 Fire Extinguisher & Camp Stove Tag"
        RADIO_BATTERY_CYCLE -> "📻 FRS/GMRS Radio Battery Cycle"
        else -> "🧰 General Equipment Tote Inspection"
    }
}

data class GearToteExpirationStatus(
    val tote: EventGearTote,
    val dueDate: LocalDate?,
    val daysRemaining: Long?,
    val tone: HorizonVerdictTone,
    val statusBadge: String,
)

object MarshalTorchMode {
    const val RED_NIGHT_VISION = "RED_NIGHT_VISION"
    const val AMBER_STROBE = "AMBER_STROBE"
    const val WHITE_FLOOD = "WHITE_FLOOD"
    const val SOS_BEACON = "SOS_BEACON"

    val ordered = listOf(RED_NIGHT_VISION, AMBER_STROBE, WHITE_FLOOD, SOS_BEACON)

    fun label(mode: String): String = when (mode) {
        AMBER_STROBE -> "🚨 Amber Marshal Strobe"
        WHITE_FLOOD -> "🔦 Max White Gym/Field Torch"
        SOS_BEACON -> "🆘 Emergency Morse SOS"
        else -> "🔴 Red Night-Vision Camporee Torch"
    }
}

/**
 * Zero-asset, 100% offline synthesized dual-tone referee / field marshal pea-whistle
 * using Android AudioTrack 16-bit PCM (2850 Hz + 3140 Hz with 22 Hz pea-trill envelope).
 * Runs strictly on Dispatchers.IO so the main UI thread never blocks.
 */
object FieldMarshalAudioSynthesizer {

    @Volatile
    private var activeTrack: AudioTrack? = null

    suspend fun playMarshalWhistleBlast(
        durationMs: Int = 650,
        tripleAttentionBlast: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            stop()
            val sampleRate = 24_000
            val patternSegments = if (tripleAttentionBlast) {
                // Three crisp short blasts + 110ms gaps ("Attention on the floor!")
                listOf(210 to true, 100 to false, 210 to true, 100 to false, 420 to true)
            } else {
                listOf(durationMs.coerceIn(200, 1800) to true)
            }
            val totalMs = patternSegments.sumOf { it.first }
            val totalSamples = (sampleRate * totalMs) / 1000
            val pcm = ShortArray(totalSamples)

            var cursor = 0
            for ((segMs, soundOn) in patternSegments) {
                val segSamples = ((sampleRate * segMs) / 1000).coerceAtMost(totalSamples - cursor)
                if (soundOn && segSamples > 0) {
                    val attackSamples = (sampleRate * 0.015).toInt().coerceAtLeast(1)
                    val releaseSamples = (sampleRate * 0.030).toInt().coerceAtLeast(1)
                    for (i in 0 until segSamples) {
                        val t = i.toDouble() / sampleRate.toDouble()
                        // Dual cavity frequencies + 23 Hz pea modulation
                        val peaMod = 0.72 + 0.28 * sin(2.0 * PI * 23.0 * t)
                        val wave = 0.54 * sin(2.0 * PI * 2845.0 * t) +
                            0.46 * sin(2.0 * PI * 3140.0 * t)
                        val env = when {
                            i < attackSamples -> i.toDouble() / attackSamples.toDouble()
                            i > segSamples - releaseSamples -> (segSamples - i).toDouble() / releaseSamples.toDouble()
                            else -> 1.0
                        }.coerceIn(0.0, 1.0)
                        val sampleVal = (wave * peaMod * env * Short.MAX_VALUE * 0.86).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[cursor + i] = sampleVal.toShort()
                    }
                }
                cursor += segSamples
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            activeTrack = track
            track.write(pcm, 0, pcm.size)
            track.play()
        }
    }

    fun stop() {
        runCatching {
            activeTrack?.let { tr ->
                if (tr.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    tr.stop()
                }
                tr.release()
            }
            activeTrack = null
        }
    }
}

object V1100CommandSuite {

    private val ARCHERY_ITEMS = listOf(
        "arch-cert" to "Current Scouting America / USA Archery Rangemaster credential verified on-site (21+)",
        "arch-ratio" to "1:8 maximum shooters-to-Rangemaster firing-line ratio & Two-Deep leadership active",
        "arch-zones" to "Firing line, 5-yd waiting line, spectator boundary & clear downrange safety curtain roped",
        "arch-gear" to "Bows, bowstrings, nocks, arrows, armguards & finger tabs inspected (damaged gear pulled)",
        "arch-cmds" to "Whistle / voice commands ('Line Ready', 'Begin Shooting', 'Cease Fire / Retrieve') briefed",
        "arch-flag" to "Range-Hot red flag raised, trauma First-Aid kit staged & Ch 3 Medical radio tested",
    )

    private val BB_ITEMS = listOf(
        "bb-cert" to "Current Scouting America / NRA Rifle or BB Rangemaster credential verified on-site (21+)",
        "bb-ratio" to "1:8 maximum shooters-to-Rangemaster firing-line ratio (Lions excluded per GTSS age matrix)",
        "bb-eyepro" to "ANSI Z87.1 wrap-around safety glasses worn by ALL shooters, coaches & range staff",
        "bb-backstop" to "Approved BB trap / heavy canvas backstop, 5-m target line & downrange danger zone clear",
        "bb-muzzle" to "Muzzles pointed downrange on mats, actions open / safeties engaged until 'Commence Firing'",
        "bb-med" to "Hand-washing / wipes after lead/BB handling, trauma kit & Ch 3 Medical radio verified",
    )

    private val SLINGSHOT_ITEMS = listOf(
        "sl-cert" to "Qualified Scouting America Shooting Sports Rangemaster & Two-Deep adults on firing line",
        "sl-ratio" to "1:8 maximum shooters-to-Rangemaster ratio & roped waiting/spectator lines enforced",
        "sl-eyepro" to "ANSI safety glasses worn by everyone inside the range perimeter",
        "sl-ammo" to "Biodegradable clay / paper-wad ammo only (strictly zero rocks/steel shot); bands inspected for cracks",
        "sl-backstop" to "Energy-absorbing catch curtain / safe downrange backdrop free of ricochet hazards",
        "sl-med" to "Range commands briefed, First-Aid kit staged & Ch 3 Medical radio tested",
    )

    private val CAMPFIRE_ITEMS = listOf(
        "cf-permit" to "Local / HMSR burn status checked (no Red Flag wind warning) & site cleared 10 ft to mineral soil",
        "cf-water" to "Charged ABC fire extinguisher + two 5-gal Fire-Guard water buckets & shovel at ring edge",
        "cf-supervision" to "Designated Adult Fire Warden assigned; zero liquid accelerants permitted in camp",
        "cf-seating" to "Walkways, arena benches & dimly lit steps marked; trip hazards cleared before dusk",
        "cf-skits" to "Program skits/songs pre-screened for Scouting Oath & Law appropriateness",
        "cf-coldout" to "Cold-out ash dousing & stir-test owner assigned before lights-out",
    )

    private val PARKING_ITEMS = listOf(
        "pk-firelane" to "20-ft Emergency EMS / Fire Apparatus lane coned & kept 100% clear to HQ / trailhead",
        "pk-vests" to "Adult traffic marshals wearing high-visibility vests (no youth directing moving vehicles per GTSS)",
        "pk-dropoff" to "One-way Pack/Troop trailer & Scout gear drop-off loop separated from pedestrian crosswalk",
        "pk-ada" to "Accessible parking spaces & dry path to Check-In canopy marked",
        "pk-lighting" to "Dusk / evening headlamp & amber marshal beacon coverage ready for departure window",
        "pk-radio" to "Parking Lead checked in on FRS/GMRS Ch 1 HQ with Gate Check-In table",
    )

    private val TWO_DEEP_SAFE_ITEMS = listOf(
        "td-ypt" to "Two-Deep 21+ registered leadership & current YPT verified across every active station",
        "td-buddy" to "Youth buddy system & age-appropriate Scouting America SAFE station boundaries enforced",
        "td-health" to "Qualified Event Health Officer on-site with First-Aid HQ logbook & laminated EAP card posted",
        "td-wx" to "NWS forecast & 30-minute GTSS lightning / wind-chill / heat-index shelter trigger reviewed",
        "td-water" to "Potable drinking water igloos, hand-washing & restrooms unlocked and stocked",
        "td-comms" to "Beaver Service Center emergency extensions (Abby ext. 1233 / Andrew Nam ext. 1225) on clipboard",
    )

    fun checklistItemsForDiscipline(discipline: String): List<Pair<String, String>> = when (discipline) {
        SafeRangeDiscipline.ARCHERY -> ARCHERY_ITEMS
        SafeRangeDiscipline.BB_GUN -> BB_ITEMS
        SafeRangeDiscipline.SLINGSHOT -> SLINGSHOT_ITEMS
        SafeRangeDiscipline.CAMPFIRE_PROGRAM -> CAMPFIRE_ITEMS
        SafeRangeDiscipline.PARKING_TRAFFIC -> PARKING_ITEMS
        else -> TWO_DEEP_SAFE_ITEMS
    }

    // =========================================================================
    // 2. SHOOTING SPORTS RANGEMASTER RATIO & HOURLY BAY THROUGHPUT CALCULATOR
    // =========================================================================

    fun computeShootingSportsThroughput(
        discipline: String = SafeRangeDiscipline.ARCHERY,
        firingBays: Int = 8,
        relayMinutes: Int = 15,
        rotationBlockMinutes: Int = 45,
        operatingHours: Double = 5.0,
        expectedYouth: Int = 64,
    ): ShootingSportsThroughputResult {
        val safeBays = firingBays.coerceIn(1, 40)
        val safeRelayMin = relayMinutes.coerceIn(5, 60)
        val safeBlockMin = rotationBlockMinutes.coerceIn(safeRelayMin, 240)
        val safeHours = operatingHours.coerceIn(0.5, 14.0)
        val safeYouth = expectedYouth.coerceAtLeast(0)

        val ratioCap = SafeRangeDiscipline.maxShootersPerRangemaster(discipline)
        val reqRangemasters = ceil(safeBays.toDouble() / ratioCap.toDouble()).toInt().coerceAtLeast(1)
        val reqAssistants = when (discipline) {
            SafeRangeDiscipline.RIFLE_SHOTGUN_1_TO_1 -> safeBays // 1:1 line coach per active shooter + RSO
            else -> 1.coerceAtLeast(2 - reqRangemasters) // Ensures Two-Deep + waiting-line safety marshal
        }
        val totalStaff = (reqRangemasters + reqAssistants).coerceAtLeast(2)

        val relaysPerBlock = (safeBlockMin / safeRelayMin).coerceAtLeast(1)
        val maxPerBlock = safeBays * relaysPerBlock
        val scoutsPerHour = ((safeBays * 60.0) / safeRelayMin.toDouble()).roundToInt().coerceAtLeast(1)
        val maxDailyCap = (scoutsPerHour * safeHours).roundToInt()

        val totalRelaysNeeded = if (safeYouth == 0) 0 else ceil(safeYouth.toDouble() / safeBays.toDouble()).toInt()
        val hoursNeeded = (totalRelaysNeeded * safeRelayMin) / 60.0
        val margin = maxDailyCap - safeYouth

        val (tone, badge, rec) = when {
            safeYouth == 0 -> Triple(
                HorizonVerdictTone.NEUTRAL,
                "$scoutsPerHour Scouts/hr Capacity",
                "Enter expected event youth turnout to verify full-day range throughput.",
            )
            margin < 0 -> {
                val extraBays = ceil(safeYouth.toDouble() / ((60.0 / safeRelayMin) * safeHours)).toInt() - safeBays
                Triple(
                    HorizonVerdictTone.URGENT,
                    "Over Capacity by ${-margin} Scouts",
                    "Add +${extraBays.coerceAtLeast(1)} firing bays, extend range hours to ${String.format(Locale.US, "%.1f", hoursNeeded)}h, or trim relay cycle time.",
                )
            }
            margin < safeBays * 2 -> Triple(
                HorizonVerdictTone.WARN,
                "Tight Buffer (+$margin Slots)",
                "Fits $safeYouth Scouts in ${String.format(Locale.US, "%.1f", hoursNeeded)}h ($totalRelaysNeeded relays), leaving minimal weather-hold buffer.",
            )
            else -> Triple(
                HorizonVerdictTone.GOOD,
                "Clears $safeYouth Scouts ✓ (+$margin Buffer)",
                "Completes $totalRelaysNeeded relays in ${String.format(Locale.US, "%.1f", hoursNeeded)}h with $reqRangemasters Certified Rangemaster(s) + $reqAssistants Line/Waiting Marshal(s).",
            )
        }

        return ShootingSportsThroughputResult(
            discipline = discipline,
            firingBays = safeBays,
            relayMinutes = safeRelayMin,
            rotationBlockMinutes = safeBlockMin,
            operatingHours = safeHours,
            expectedYouth = safeYouth,
            maxShootersPerRangemaster = ratioCap,
            requiredCertifiedRangemasters = reqRangemasters,
            requiredLineCoachesOrAssistants = reqAssistants,
            totalTwoDeepRangeStaff = totalStaff,
            relaysPerBlock = relaysPerBlock,
            maxYouthPerRotationBlock = maxPerBlock,
            scoutsPerHour = scoutsPerHour,
            maxDailyCapacity = maxDailyCap,
            totalRelaysNeededForExpectedYouth = totalRelaysNeeded,
            hoursNeededForExpectedYouth = hoursNeeded,
            capacityMarginYouth = margin,
            tone = tone,
            verdictBadge = badge,
            recommendation = rec,
        )
    }

    // =========================================================================
    // 3. SEVERE-WEATHER SHELTER ROLL-CALL & SITE CAPACITY MATRIX HELPERS
    // =========================================================================

    /**
     * Collects strictly Chad's real user-entered / checked-in / registered units for an event
     * (zero pre-seeded or fake units). Returns list of Triple(unitLabel, youthCount, adultCount).
     */
    fun collectRealEventUnits(
        state: ActivitiesHubState,
        activity: DistrictActivity?,
    ): List<Triple<String, Int, Int>> {
        val byKey = linkedMapOf<String, Triple<String, Int, Int>>()

        // 1. Live event-day check-in records
        state.derbyAndCheckIn.unitCheckIns
            .filter { activity == null || it.activityId.isBlank() || it.activityId == activity.id }
            .forEach { ci ->
                val clean = ci.unitLabel.trim()
                if (clean.isNotBlank()) {
                    byKey[clean.lowercase()] = Triple(clean, ci.youthCount, ci.adultCount)
                }
            }

        // 2. Two-way QR Gate Arrival submissions from Unit Leaders
        state.unitBoardSubmissions
            .filter { it.submissionType == "GATE_CHECKIN" && it.unitLabel.isNotBlank() }
            .forEach { sub ->
                val clean = sub.unitLabel.trim()
                val key = clean.lowercase()
                if (key !in byKey) {
                    byKey[key] = Triple(clean, sub.youthCount, sub.adultCount)
                }
            }

        // 3. Latest Black Pug / Tentaroo CSV snapshot for this activity
        if (activity != null) {
            state.csvImportSnapshots
                .filter { it.activityId == activity.id }
                .maxByOrNull { it.importedAtIso }
                ?.let { snap ->
                    snap.units.forEach { u ->
                        val clean = u.trim()
                        val key = clean.lowercase()
                        if (clean.isNotBlank() && key !in byKey) {
                            val hc = snap.unitHeadcounts[clean] ?: 0
                            byKey[key] = Triple(clean, hc, 0)
                        }
                    }
                }

            // 4. Units marked REGISTERED or CHECKED_IN on the activity's unitParticipation map
            activity.unitParticipation.forEach { (unitId, stage) ->
                if (stage == UnitParticipationStage.REGISTERED || stage == UnitParticipationStage.CHECKED_IN) {
                    val unitObj = state.frontierUnits.firstOrNull { it.id == unitId }
                    val label = (unitObj?.unitLabel ?: unitId).trim()
                    val key = label.lowercase()
                    if (label.isNotBlank() && key !in byKey) {
                        byKey[key] = Triple(label, 0, 0)
                    }
                }
            }
        }

        return byKey.values.toList()
    }

    /**
     * Merges live event units into `state.shelterRollCalls` for the selected activity while
     * preserving existing `accountedFor`, `shelterZone`, and `checkedAtLabel` statuses.
     */
    fun syncShelterRollCallFromEventUnits(
        state: ActivitiesHubState,
        activity: DistrictActivity?,
        defaultShelterZone: String = "Main Rain / Lightning Shelter",
    ): List<ShelterAccountabilityEntry> {
        val actId = activity?.id.orEmpty()
        val existingOther = state.shelterRollCalls.filter { it.activityId != actId }
        val existingScoped = state.shelterRollCalls.filter { it.activityId == actId }.toMutableList()
        val knownKeys = existingScoped.map { it.unitLabel.trim().lowercase() }.toMutableSet()

        val assignedZoneByUnit = state.siteCapacityZones
            .filter { actId.isBlank() || it.activityId.isBlank() || it.activityId == actId }
            .flatMap { z -> z.assignedUnits.map { au -> au.unitLabel.trim().lowercase() to z.zoneName } }
            .toMap()

        collectRealEventUnits(state, activity).forEach { (unitLabel, youth, adults) ->
            val key = unitLabel.trim().lowercase()
            if (key !in knownKeys) {
                knownKeys += key
                existingScoped += ShelterAccountabilityEntry(
                    id = "shrc-${System.currentTimeMillis()}-${knownKeys.size}",
                    activityId = actId,
                    unitLabel = unitLabel,
                    youthCount = youth,
                    adultCount = adults,
                    shelterZone = assignedZoneByUnit[key] ?: defaultShelterZone,
                    accountedFor = false,
                )
            } else {
                val idx = existingScoped.indexOfFirst { it.unitLabel.trim().lowercase() == key }
                if (idx >= 0) {
                    val cur = existingScoped[idx]
                    if (cur.youthCount == 0 && youth > 0) {
                        existingScoped[idx] = cur.copy(youthCount = youth, adultCount = adults)
                    }
                }
            }
        }
        return existingOther + existingScoped
    }

    fun summarizeShelterAccountability(
        entries: List<ShelterAccountabilityEntry>,
        activityId: String = "",
    ): ShelterAccountabilitySummary {
        val scoped = if (activityId.isNotBlank()) {
            entries.filter { it.activityId == activityId || it.activityId.isBlank() }
        } else {
            entries
        }
        val total = scoped.size
        val accounted = scoped.count { it.accountedFor }
        val totalYouth = scoped.sumOf { it.youthCount.coerceAtLeast(0) }
        val accYouth = scoped.filter { it.accountedFor }.sumOf { it.youthCount.coerceAtLeast(0) }
        val totalAdults = scoped.sumOf { it.adultCount.coerceAtLeast(0) }
        val accAdults = scoped.filter { it.accountedFor }.sumOf { it.adultCount.coerceAtLeast(0) }
        return ShelterAccountabilitySummary(
            totalUnits = total,
            accountedUnits = accounted,
            missingUnits = (total - accounted).coerceAtLeast(0),
            totalYouth = totalYouth,
            accountedYouth = accYouth,
            totalAdults = totalAdults,
            accountedAdults = accAdults,
            allClear = total > 0 && accounted == total,
        )
    }

    // =========================================================================
    // 4. GEAR TOTE CALIBRATION, INSPECTION & RESTOCK EXPIRATION RADAR
    // =========================================================================

    fun evaluateGearToteExpirations(
        gearTotes: List<EventGearTote>,
        today: LocalDate = LocalDate.now(),
        warningWindowDays: Long = 30L,
    ): List<GearToteExpirationStatus> {
        return gearTotes.map { tote ->
            val due = ActivitiesDomainLogic.parseIsoDate(tote.expirationOrCalibrationDate)
            if (due == null) {
                GearToteExpirationStatus(
                    tote = tote,
                    dueDate = null,
                    daysRemaining = null,
                    tone = HorizonVerdictTone.NEUTRAL,
                    statusBadge = "No Expiration Set",
                )
            } else {
                val days = ChronoUnit.DAYS.between(today, due)
                when {
                    days < 0L -> GearToteExpirationStatus(
                        tote = tote,
                        dueDate = due,
                        daysRemaining = days,
                        tone = HorizonVerdictTone.URGENT,
                        statusBadge = "EXPIRED ${-days}d ago",
                    )
                    days == 0L -> GearToteExpirationStatus(
                        tote = tote,
                        dueDate = due,
                        daysRemaining = 0L,
                        tone = HorizonVerdictTone.URGENT,
                        statusBadge = "DUE TODAY",
                    )
                    days <= warningWindowDays -> GearToteExpirationStatus(
                        tote = tote,
                        dueDate = due,
                        daysRemaining = days,
                        tone = HorizonVerdictTone.WARN,
                        statusBadge = "Due in ${days}d ($due)",
                    )
                    else -> GearToteExpirationStatus(
                        tote = tote,
                        dueDate = due,
                        daysRemaining = days,
                        tone = HorizonVerdictTone.GOOD,
                        statusBadge = "Current ✓ ($due)",
                    )
                }
            }
        }.sortedWith(
            compareBy<GearToteExpirationStatus> { it.daysRemaining ?: Long.MAX_VALUE }
                .thenBy { it.tote.label }
        )
    }

    // =========================================================================
    // 5. SCOUTING AMERICA SAFE & RANGE PRE-FLIGHT COMPLIANCE PDF (ext. 1233 / 1225)
    // =========================================================================

    fun generateSafePreflightCompliancePdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
        records: List<SafeRangePreflightRecord>,
    ): File {
        val doc = PdfDocument()
        val safeRecords = records.ifEmpty {
            listOf(
                SafeRangePreflightRecord(
                    id = "blank",
                    activityId = activity?.id.orEmpty(),
                    discipline = SafeRangeDiscipline.TWO_DEEP_GENERAL,
                    rangemasterOrLeadName = state.profile.name,
                )
            )
        }

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(12, 34, 42) }
        val emeraldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 122, 87) }
        val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(180, 83, 9) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val headerWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 10f
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 34, 42)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
        }
        val smallMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
        }

        // 2 records per Portrait Letter page (612 x 792 pt)
        val chunks = safeRecords.chunked(2)
        chunks.forEachIndexed { pageIdx, pageRecords ->
            val pageInfo = PdfDocument.PageInfo.Builder(612, 792, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            // Header bar
            c.drawRect(0f, 0f, 612f, 76f, navyPaint)
            c.drawText("SCOUTING AMERICA SAFE & SHOOTING SPORTS RANGE PRE-FLIGHT VAULT", 32f, 30f, headerWhite)
            val eventLine = buildString {
                append(activity?.title ?: "Frontier District Field Operations")
                if (!activity?.targetDate.isNullOrBlank()) append("  •  Date: ${activity?.targetDate}")
                if (!activity?.venue.isNullOrBlank()) append("  •  Venue: ${activity?.venue}")
            }
            c.drawText(eventLine.take(96), 32f, 48f, headerSub)
            c.drawText(
                "Hawk Mountain Council (#528) • Routing: Abby Rose Wertman (DE, ext. 1233) & Andrew Nam (Outdoor Program / SE, ext. 1225)",
                32f,
                64f,
                headerSub,
            )

            var y = 96f
            pageRecords.forEach { rec ->
                val items = checklistItemsForDiscipline(rec.discipline)
                val boxHeight = 304f
                c.drawRoundRect(RectF(28f, y, 584f, y + boxHeight), 10f, 10f, borderPaint)

                c.drawText(SafeRangeDiscipline.label(rec.discipline), 42f, y + 22f, sectionTitle)
                val statusStr = if (rec.isSignedAndCompliant) {
                    "SIGNED & CLEARED ✓ (${rec.signedOffAtIso.take(16).replace('T', ' ')})"
                } else {
                    "PRE-FLIGHT IN PROGRESS (${rec.checkedItemKeys.size}/${items.size})"
                }
                val badgePaint = if (rec.isSignedAndCompliant) emeraldPaint else amberPaint
                badgePaint.textSize = 10f
                badgePaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                c.drawText(statusStr, 360f, y + 22f, badgePaint)

                c.drawText(
                    "Rangemaster / Lead: ${rec.rangemasterOrLeadName.ifBlank { "Pending" }}   •   Cert/ID: ${rec.credentialOrCertNote.ifBlank { "Verified on-site" }}   •   Bays: ${rec.bayCount}",
                    42f,
                    y + 40f,
                    bodyPaint,
                )
                c.drawText(
                    "Two-Deep Verifier (21+): ${rec.verifierTwoDeepName.ifBlank { "Pending Second Adult Verifier" }}",
                    42f,
                    y + 55f,
                    bodyPaint,
                )

                var itemY = y + 78f
                items.forEach { (key, text) ->
                    val checked = key in rec.checkedItemKeys
                    val prefix = if (checked) "[✓] " else "[  ] "
                    c.drawText((prefix + text).take(102), 44f, itemY, bodyPaint)
                    itemY += 24f
                }

                if (rec.notes.isNotBlank()) {
                    c.drawText("Field Notes: ${rec.notes.take(98)}", 42f, y + boxHeight - 38f, smallMuted)
                }

                c.drawLine(42f, y + boxHeight - 16f, 280f, y + boxHeight - 16f, borderPaint)
                c.drawText("Rangemaster / Station Lead Signature", 42f, y + boxHeight - 5f, smallMuted)
                c.drawLine(320f, y + boxHeight - 16f, 566f, y + boxHeight - 16f, borderPaint)
                c.drawText("Activities Chair / Two-Deep Verifier Signature", 320f, y + boxHeight - 5f, smallMuted)

                y += boxHeight + 18f
            }

            c.drawText(
                "Prepared by ${state.profile.name} (${state.profile.roleTitle}, BSA ID ${state.profile.bsaId}) • Generated ${LocalDate.now()} • Strictly Zero Youth PII",
                32f,
                770f,
                smallMuted,
            )
            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = (activity?.id ?: "district").replace(Regex("[^a-zA-Z0-9_-]"), "")
        val outFile = File(dir, "frontier-safe-range-preflight-$slug-${LocalDate.now()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    // =========================================================================
    // 6. 1-PAGE LAMINATED EMERGENCY ACTION PLAN (EAP) & EMS GATE-DROP CARD PDF
    // =========================================================================

    fun generateLaminatedEapCardPdf(
        context: Context,
        state: ActivitiesHubState,
        activity: DistrictActivity?,
        eap: EmergencyActionPlanConfig,
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val matchedVenue = state.venueDirectory.firstOrNull { v ->
            val target = eap.venueOverrideName.ifBlank { activity?.venue.orEmpty() }
            target.isNotBlank() && (target.contains(v.name.take(12), ignoreCase = true) || v.name.contains(target.take(12), ignoreCase = true))
        } ?: state.venueDirectory.firstOrNull()

        val venueLookupKey = eap.venueOverrideName
            .ifBlank { activity?.venue.orEmpty() }
            .ifBlank { matchedVenue?.id.orEmpty() }
        val gps = V700CommandSuite.lookupVenueGps(venueLookupKey)
        val venueResolved = V900CommandSuite.resolveEventVenueLocation(activity, state.venueDirectory)
        val displayLat = if (activity?.venue?.isNotBlank() == true) venueResolved.lat else gps.hqLat
        val displayLon = if (activity?.venue?.isNotBlank() == true) venueResolved.lon else gps.hqLon
        val displayVenueName = eap.venueOverrideName
            .ifBlank { activity?.venue.orEmpty() }
            .ifBlank { gps.venueName }

        val redBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 28, 28)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val redFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(185, 28, 28) }
        val navyFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(12, 34, 42) }
        val softBoxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
        val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val bannerWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bannerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 226, 226)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boxTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 28, 28)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10.5f
        }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
        }

        // Outer high-visibility red laminated frame
        c.drawRoundRect(RectF(18f, 18f, 594f, 774f), 12f, 12f, redBorder)
        c.drawRect(21f, 21f, 591f, 92f, redFill)
        c.drawText("EMERGENCY ACTION PLAN (EAP) & 911 EMS GATE-DROP CARD", 36f, 50f, bannerWhite)
        c.drawText(
            "POST AT CHECK-IN HQ, FIRST-AID STATION & ALL SHOOTING SPORTS RANGES • CALL 911 FOR LIFE/LIMB EMERGENCY",
            36f,
            72f,
            bannerSub,
        )

        // Box 1: Read This Verbatim to 911 Dispatcher (WGS84 GPS + Gate Drop)
        val b1 = RectF(32f, 106f, 580f, 232f)
        c.drawRoundRect(b1, 8f, 8f, softBoxFill)
        c.drawRoundRect(b1, 8f, 8f, boxStroke)
        c.drawText("1. READ VERBATIM TO 911 COUNTY EMS DISPATCHER", 44f, 126f, boxTitle)
        c.drawText("Event & Venue: ${(activity?.title ?: "Frontier District Scouting Event")} @ $displayVenueName", 44f, 146f, boldBody)
        c.drawText(
            String.format(
                Locale.US,
                "HQ WGS84 GPS Coordinates: %.5f, %.5f   •   EMS Gate / Parking GPS: %.5f, %.5f",
                displayLat,
                displayLon,
                gps.parkingLat,
                gps.parkingLon,
            ),
            44f,
            166f,
            boldBody,
        )
        val gateLines = wrapLine(eap.emsGateDropInstructions, 86)
        c.drawText("EMS Gate-Drop Protocol: ${gateLines.firstOrNull().orEmpty()}", 44f, 188f, body)
        if (gateLines.size > 1) {
            c.drawText(gateLines[1], 44f, 204f, body)
        }
        c.drawText("Radio Net: ${eap.radioMedicalChannel}", 44f, 222f, boldBody)

        // Box 2: On-Site Medical, Chair & Nearest Hospital ER
        val b2 = RectF(32f, 246f, 580f, 382f)
        c.drawRoundRect(b2, 8f, 8f, softBoxFill)
        c.drawRoundRect(b2, 8f, 8f, boxStroke)
        c.drawText("2. ON-SITE MEDICAL LEAD, EVENT COMMAND & NEAREST HOSPITAL ER", 44f, 266f, boxTitle)
        val healthLine = if (eap.healthOfficerName.isNotBlank()) {
            "${eap.healthOfficerName} (${eap.healthOfficerPhone.ifBlank { "On Radio Ch 3 Medical" }})"
        } else {
            "Designated Event Health Officer / First-Aid HQ (Monitor FRS/GMRS Ch 3 Medical)"
        }
        c.drawText("Event Health Officer / EMT: $healthLine", 44f, 288f, boldBody)
        c.drawText("District Activities Chair: ${state.profile.name} (BSA ID ${state.profile.bsaId}) • Event HQ Ch 1", 44f, 308f, body)
        c.drawText("Nearest Hospital Emergency Room: ${gps.erName}", 44f, 330f, boldBody)
        c.drawText("ER Street Address: ${gps.erAddress}  (GPS: ${String.format(Locale.US, "%.4f, %.4f", gps.erLat, gps.erLon)})", 44f, 348f, body)
        c.drawText("Important: Two-Deep 21+ adult leadership required on any non-EMS private vehicle hospital transport.", 44f, 368f, muted)

        // Box 3: Severe Weather & Lightning 30-Minute GTSS Shelter Protocol
        val b3 = RectF(32f, 396f, 580f, 514f)
        c.drawRoundRect(b3, 8f, 8f, softBoxFill)
        c.drawRoundRect(b3, 8f, 8f, boxStroke)
        c.drawText("3. SEVERE WEATHER, LIGHTNING (30-MIN GTSS HOLD) & SHELTER ROLL-CALL", 44f, 416f, boxTitle)
        c.drawText("Primary Hard-Topped Shelter: ${eap.severeWeatherShelterZone}", 44f, 438f, boldBody)
        c.drawText("• Sound 3 Long Whistle / Air-Horn Blasts & broadcast 30-Minute Weather Hold on Ch 1–3 & Live Unit QR Board.", 44f, 458f, body)
        c.drawText("• Immediately clear Archery/BB/Slingshot ranges, waterfront, parade fields & ridge lines; avoid isolated trees.", 44f, 476f, body)
        c.drawText("• Unit Leaders report Pack/Troop headcount 'Accounted For ✓' on Shelter Roll-Call Board before hold lifts.", 44f, 494f, body)

        // Box 4: Hawk Mountain Council Escalation Chain (Beaver Family Service Center)
        val b4 = RectF(32f, 528f, 580f, 676f)
        c.drawRoundRect(b4, 8f, 8f, softBoxFill)
        c.drawRoundRect(b4, 8f, 8f, boxStroke)
        c.drawRect(32f, 528f, 580f, 554f, navyFill)
        val whiteSec = Paint(bannerSub).apply { color = Color.WHITE; textSize = 11f }
        c.drawText("4. HAWK MOUNTAIN COUNCIL EMERGENCY & INCIDENT ESCALATION CHAIN", 44f, 545f, whiteSec)
        c.drawText("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • Main: (610) 926-3406", 44f, 574f, boldBody)
        c.drawText("• Scout Executive / CEO & Outdoor Program (Interim): Andrew Nam — (610) 926-3406 ext. 1225", 44f, 594f, body)
        c.drawText("• Frontier District Executive: Abby Rose Wertman — (610) 926-3406 ext. 1233", 44f, 612f, body)
        c.drawText("• Field Director: Brennan Malenovitch — (610) 926-3406 ext. 1224", 44f, 630f, body)
        c.drawText("• Office Manager / Camping & HMSR Support: Cole Mitchell — (610) 926-3406 ext. 1218", 44f, 648f, body)
        c.drawText("Mandatory: Notify Scout Executive / DE immediately after 911 EMS dispatch & file Zero-PII Incident Report within 24h.", 44f, 666f, muted)

        // Box 5: Venue / Event Specific Notes
        if (eap.customNotes.isNotBlank()) {
            c.drawText("Site Notes: ${eap.customNotes.take(100)}", 36f, 704f, boldBody)
        } else {
            c.drawText("Youth Protection & Privacy: Never broadcast youth names over open FRS/GMRS radio — use Unit # & Station Bay.", 36f, 704f, boldBody)
        }

        val ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        c.drawText(
            "Frontier Activities Hub v11.0.0 • Laminated Station EAP Card • Generated $ts • Frontier District, Hawk Mountain Council",
            36f,
            754f,
            muted,
        )

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val slug = (activity?.id ?: "venue").replace(Regex("[^a-zA-Z0-9_-]"), "")
        val outFile = File(dir, "frontier-laminated-eap-card-$slug-${LocalDate.now()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    private fun wrapLine(text: String, maxChars: Int): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            if (current.isEmpty()) {
                current.append(w)
            } else if (current.length + 1 + w.length <= maxChars) {
                current.append(' ').append(w)
            } else {
                lines += current.toString()
                current = StringBuilder(w)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }
}
