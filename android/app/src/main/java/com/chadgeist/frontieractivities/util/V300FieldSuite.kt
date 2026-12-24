package com.chadgeist.frontieractivities.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import android.provider.CalendarContract
import com.chadgeist.frontieractivities.model.*
import java.time.ZoneId

data class MedicalScenarioCard(
    val id: String,
    val title: String,
    val prompt: String,
    val moulage: String,
    val supplies: String,
    val rubricKey: String,
)

data class VenuePlaybook(
    val id: String,
    val name: String,
    val address: String,
    val capacity: String,
    val rainBackup: String,
    val coiNotes: String,
    val nearestEr: String,
    val notes: String = "",
)

data class ZeroPiiCsvOutcome(
    val units: List<String>,
    val youthCount: Int,
    val adultCount: Int,
    val dietarySummary: String,
)

object V300FieldSuite {

    const val NFC_MIME_TYPE = "application/vnd.com.chadgeist.frontieractivities"

    // =========================================================================
    // 1. 12 SEALED SCOUTS BSA FIRST AID MEET SCENARIOS & VICTIM MOULAGE CARDS
    // =========================================================================
    fun defaultMedicalScenarios(): List<MedicalScenarioCard> = listOf(
        MedicalScenarioCard(
            id = "sc-1",
            title = "1. Compound Tibia Fracture & Trail Shock",
            prompt = "Hiker slipped 8 ft down wet rocks; lower leg angulated with pale, clammy skin.",
            moulage = "Torn sock, rigid shin padding, pale stage powder; victim shivers lightly.",
            supplies = "SAM/board splints, cravats, trauma dressing, wool blanket.",
            rubricKey = "Scene safety & BSI gloves (20) • Direct pressure + splint immobilized above/below joint + shock warmth (40) • Calm patrol delegation (20) • 911 EMS brief (20).",
        ),
        MedicalScenarioCard(
            id = "sc-2",
            title = "2. Severe Arterial Forearm Bleed",
            prompt = "Scout carving camp gadget lacerated forearm; bright red spurting blood.",
            moulage = "Red theatrical gel along forearm sleeve; rapid anxious breathing.",
            supplies = "Nitrile gloves, sterile gauze, roller bandage, commercial tourniquet trainer.",
            rubricKey = "BSI gloves & hazard check (20) • Firm direct pressure, pressure dressing & high/tight tourniquet trainer if uncontrolled (40) • Shock care & teamwork (20) • Log time & EMS handoff (20).",
        ),
        MedicalScenarioCard(
            id = "sc-3",
            title = "3. Hypothermia & Wet Cold Exposure",
            prompt = "November rainstorm; hiker shivering uncontrollably, fumbling pack buckles, slurred speech.",
            moulage = "Damp outer shell, shivering cues, slow confused answers.",
            supplies = "Tarp/foam pad, dry wool/fleece layer, sleeping bag, warm sweet drink.",
            rubricKey = "Shelter out of wind/wet (20) • Replace wet cotton, insulate from ground, warm core gradually—no rough rubbing (40) • Patrol roles (20) • Evacuation plan (20).",
        ),
        MedicalScenarioCard(
            id = "sc-4",
            title = "4. Heat Exhaustion vs. Heat Stroke Triage",
            prompt = "July Day Camp setup; volunteer dizzy, hot red skin, rapid pulse, confused on day of week.",
            moulage = "Hot-skin cue card, disoriented speech.",
            supplies = "Shade fly, water bottles, cold packs (neck/armpits/groin), fan.",
            rubricKey = "Recognize Heat Stroke emergency red flags (20) • Immediate 911 + rapid active cooling in shade (40) • Patrol coordination (20) • Airway & vitals watch (20).",
        ),
        MedicalScenarioCard(
            id = "sc-5",
            title = "5. Anaphylaxis & Bee-Sting Airway Triage",
            prompt = "Scout stung near yellowjacket nest; hives on neck, hoarse voice, carries prescribed EpiPen trainer.",
            moulage = "Red hive marks on neck/wrist, wheezing acting prompt, trainer auto-injector.",
            supplies = "EpiPen trainer, AHMR emergency card, blanket.",
            rubricKey = "Verify area clear of swarm & call 911 (20) • Assist victim w/ prescribed EpiPen outer thigh (hold 3-10s) & upright airway monitoring (40) • Calm reassurance (20) • Dose time to EMS (20).",
        ),
        MedicalScenarioCard(
            id = "sc-6",
            title = "6. Camp-Stove Flash & 2nd-Degree Forearm Burn",
            prompt = "Backpacking stove flare-up blistered 4-inch patch on cook's forearm (fuel valve now off).",
            moulage = "Redness + faux blister wax on forearm.",
            supplies = "Cool potable water, sterile non-stick gauze, loose wrap.",
            rubricKey = "Confirm stove cold/off (20) • Cool w/ clean water 10+ min—never pop blisters or apply ice/butter—loose dry sterile dressing (40) • Remove rings/watch & shock care (20) • Medical review (20).",
        ),
        MedicalScenarioCard(
            id = "sc-7",
            title = "7. Fall from Boulders — C-Spine Precaution",
            prompt = "Climber fell backward 6 ft landing on shoulders; complains of neck pain and tingling fingers.",
            moulage = "Lying supine beside pack, alert, tender neck.",
            supplies = "Blankets for warmth, trauma kit, vitals notepad.",
            rubricKey = "Immediate manual head/neck stabilization—DO NOT move victim (20) • ABCs, finger/toe CMS check, insulate without lifting spine (40) • Dedicated 911 runner (20) • Trailhead EMS guide (20).",
        ),
        MedicalScenarioCard(
            id = "sc-8",
            title = "8. Impaled Branch in Palm Stabilization",
            prompt = "Scout tripped carrying firewood; 5-inch branch splinter impaled in palm.",
            moulage = "Dowel taped upright to palm pad with red stage gel.",
            supplies = "Bulky gauze rolls, cravats, roller bandage, sling.",
            rubricKey = "BSI gloves + NEVER pull out impaled object (20) • Stabilize object in place with bulky donut/rolls & wrap securely (40) • Elevate/sling & shock care (20) • Urgent transport (20).",
        ),
        MedicalScenarioCard(
            id = "sc-9",
            title = "9. Diabetic Hypoglycemia on Morning Hike",
            prompt = "Scout with Type 1 diabetes skipped breakfast; shaky, sweaty, irritable, still able to swallow safely.",
            moulage = "Medical ID tag, pale/sweaty acting prompt.",
            supplies = "Glucose tablets / juice pouch, protein snack, log sheet.",
            rubricKey = "Check Medical ID & Rule of 15 (20) • Give 15-20g fast sugar while conscious/swallowing, recheck in 15m (40) • Buddy care (20) • Adult/911 escalation if worsening (20).",
        ),
        MedicalScenarioCard(
            id = "sc-10",
            title = "10. Timber Rattlesnake Bite on Ridge Trail",
            prompt = "Hiker stepped over log on Blue Mountain ridge; two puncture marks on calf with spreading swelling.",
            moulage = "Two red puncture dots + pen swelling contour on calf.",
            supplies = "Pen, clean dry dressing, immobilizing splint, watch.",
            rubricKey = "Move patrol clear of snake—no cutting, suction, ice, or tourniquet (20) • Loosen boot/rings, circle swelling edge w/ time, immobilize limb at/below heart (40) • Carry/911 dispatch (20) • Calm vitals (20).",
        ),
        MedicalScenarioCard(
            id = "sc-11",
            title = "11. Choking Adult -> Unresponsive CPR & AED",
            prompt = "Adult clutching throat at cracker barrel, cannot cough or speak, then becomes unresponsive on mat.",
            moulage = "CPR manikin + AED trainer staged at station.",
            supplies = "CPR manikin, pocket mask, AED trainer.",
            rubricKey = "Abdominal thrusts while responsive, then immediate 911 + AED call (20) • High-quality compressions (100-120/min, 2 in) & prompt AED pads (40) • 2-min compressor rotation (20) • EMS brief (20).",
        ),
        MedicalScenarioCard(
            id = "sc-12",
            title = "12. Multi-Victim Washout (Championship Tie-Breaker)",
            prompt = "Flash storm washed out footbridge: Victim A screaming w/ sprained ankle; Victim B quiet w/ heavy leg bleed; Victim C shivering.",
            moulage = "3 volunteer victims spaced 12 ft apart.",
            supplies = "Full patrol trail first-aid kit, blankets, splints.",
            rubricKey = "START triage—prioritize quiet arterial bleeder (Victim B) over loud walking-wounded (20) • Simultaneous bleed control, hypothermia wrap & ankle splint (40) • Patrol Leader command (20) • 3-patient 911 report (20).",
        ),
    )

    fun buildScenarioJudgePdfBody(scenario: MedicalScenarioCard): String = buildString {
        append("SEALED PATROL READ-ALOUD PROMPT\n")
        append("${scenario.prompt}\n\n")
        append("VICTIM ACTING & MOULAGE STAGING\n")
        append("• ${scenario.moulage}\n\n")
        append("REQUIRED STATION SUPPLIES\n")
        append("• ${scenario.supplies}\n\n")
        append("100-POINT JUDGE RUBRIC KEY\n")
        append("• ${scenario.rubricKey}\n\n")
        append("ZERO-PII SCORING REMINDER\n")
        append("• Record Unit # and Patrol Name only. Flash Station Judge QR at end of round for instant multi-bay tabulation.")
    }

    // =========================================================================
    // 2. HAWK MOUNTAIN COUNCIL & FRONTIER DISTRICT VENUE DIRECTORY
    // =========================================================================
    fun defaultFrontierVenues(): List<VenuePlaybook> = listOf(
        VenuePlaybook(
            id = "ven-hmsr",
            name = "Hawk Mountain Scout Reservation (HMSR)",
            address = "402 Blue Mountain Rd, Schuylkill Haven, PA 17972",
            capacity = "500+ Outdoor / Pavilions & Dining Hall",
            rainBackup = "Dining Hall, Handicraft Pavilions & Admin Buildings",
            coiNotes = "Council-owned camp — reserve 12-18m ahead via Abby Rose Wertman (ext. 1233) & Cole Mitchell / Camping Support (ext. 1218).",
            nearestEr = "Lehigh Valley Hospital-Schuylkill (Pottsville)",
            notes = "Flagship council camp for Cub Fall/Spring Events & outdoor First Aid Meet stations (Outdoor Program: Andrew Nam, ext. 1225).",
        ),
        VenuePlaybook(
            id = "ven-hmc",
            name = "Beaver Family Service Center (Hawk Mountain Council)",
            address = "5027 Pottsville Pike, Reading, PA 19605",
            capacity = "45-80 Conference / Training Rooms • Scout Shop On-Site",
            rainBackup = "Indoor climate-controlled conference rooms",
            coiNotes = "Main Line (610) 926-3406 — reserve room calendar via Abby Rose Wertman (ext. 1233) or Cole Mitchell (ext. 1218).",
            nearestEr = "Penn State Health St. Joseph / Reading Hospital",
            notes = "Council HQ & Scout Shop (Victoria Krott, ext. 1210; Accounting: Linda Preston, ext. 1212).",
        ),
        VenuePlaybook(
            id = "ven-oley",
            name = "Oley Valley Fairgrounds / Community Hall",
            address = "26 Jefferson St, Oley, PA 19547",
            capacity = "250+ Indoor Hall & Covered Pavilions",
            rainBackup = "Main Exhibition Hall & Covered Pavilions",
            coiNotes = "Request HMC Certificate of Insurance (COI) 60 days prior naming host association.",
            nearestEr = "Tower Health Reading Hospital (West Reading)",
            notes = "Central Frontier hub with flat trailer access for the District Pinewood Derby track.",
        ),
        VenuePlaybook(
            id = "ven-gym",
            name = "Frontier School Gymnasium / Fire Co. Hall (Template)",
            address = "Frontier District, Berks County, PA",
            capacity = "200+ Gym Floor w/ Bleachers & PA",
            rainBackup = "100% Indoor Gymnasium",
            coiNotes = "Submit School District / Fire Co. facility request + HMC COI at -90 days.",
            nearestEr = "Tower Health Reading Hospital",
            notes = "Verify 120V floor power near finish line for electronic Pinewood timer + pit tables.",
        ),
    )

    fun openAddressInGoogleMaps(context: Context, address: String) {
        if (address.isBlank()) return
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(address.trim())}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    // =========================================================================
    // 3. COUNCIL BLACK PUG / TENTAROO ZERO-PII CSV ATTENDANCE IMPORTER
    // =========================================================================
    fun parseZeroPiiRegistrationCsv(rawCsv: String): ZeroPiiCsvOutcome {
        val lines = rawCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 2) return ZeroPiiCsvOutcome(emptyList(), 0, 0, "")

        val unitRegex = Regex("""\b(Pack|Troop)\s*#?\s*(\d{1,4})\b""", RegexOption.IGNORE_CASE)
        val adultRegex = Regex("""\b(adult|leader|parent|asm|scoutmaster|cubmaster|den leader|committee)\b""", RegexOption.IGNORE_CASE)
        val dietaryTokens = listOf("Peanut", "Tree Nut", "Gluten", "Dairy", "Vegetarian", "Mobility", "Asthma")

        val unitsSet = linkedSetOf<String>()
        var youth = 0
        var adults = 0
        val dietaryCounts = linkedMapOf<String, Int>()

        // Discard header row; inspect data rows strictly in RAM and retain zero names/DOB/PII
        lines.drop(1).forEach { row ->
            val cleaned = row.replace("\"", " ")
            unitRegex.find(cleaned)?.let { m ->
                val kind = m.groupValues[1].lowercase().replaceFirstChar { it.uppercase() }
                val num = m.groupValues[2]
                unitsSet.add("$kind $num")
            }
            if (adultRegex.containsMatchIn(cleaned)) {
                adults += 1
            } else {
                youth += 1
            }
            dietaryTokens.forEach { flag ->
                if (cleaned.contains(flag, ignoreCase = true)) {
                    dietaryCounts[flag] = (dietaryCounts[flag] ?: 0) + 1
                }
            }
        }

        val summary = dietaryCounts.entries.joinToString(", ") { "${it.value} ${it.key}" }
        return ZeroPiiCsvOutcome(
            units = unitsSet.toList(),
            youthCount = youth,
            adultCount = adults,
            dietarySummary = summary,
        )
    }

    fun applyCsvOutcomeToState(
        state: ActivitiesHubState,
        targetActivityId: String,
        outcome: ZeroPiiCsvOutcome,
    ): ActivitiesHubState {
        val mutableUnits = state.frontierUnits.toMutableList()
        val registeredUnitIds = mutableListOf<String>()

        outcome.units.forEach { label ->
            var existing = mutableUnits.firstOrNull { it.unitLabel.equals(label, ignoreCase = true) }
            if (existing == null) {
                existing = DistrictUnitEntry(
                    id = "u-${label.lowercase().replace(Regex("\\s+"), "-")}",
                    unitLabel = label,
                    unitType = if (label.startsWith("Troop", ignoreCase = true)) "TROOP" else "PACK",
                )
                mutableUnits.add(existing)
            }
            registeredUnitIds.add(existing.id)
        }

        val nextActivities = state.activities.map { act ->
            if (act.id != targetActivityId) {
                act
            } else {
                val nextPart = act.unitParticipation.toMutableMap()
                registeredUnitIds.forEach { uid ->
                    nextPart[uid] = UnitParticipationStage.REGISTERED
                }
                val nextNotes = if (outcome.dietarySummary.isNotBlank()) {
                    val tag = "CSV Dietary/Access Flags: ${outcome.dietarySummary}"
                    if (act.budgetNotes.isBlank()) tag else "${act.budgetNotes}\n$tag"
                } else {
                    act.budgetNotes
                }
                act.copy(
                    checkedInUnits = nextPart.values.count {
                        it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                    },
                    checkedInYouth = outcome.youthCount,
                    checkedInAdults = outcome.adultCount,
                    unitParticipation = nextPart,
                    budgetNotes = nextNotes,
                )
            }
        }

        return state.copy(
            frontierUnits = mutableUnits,
            activities = nextActivities,
        )
    }

    // =========================================================================
    // 4. PIXEL HARDWARE NFC READER & NTAG213/215 STICKER WRITER
    // =========================================================================
    fun isNfcEnabled(context: Context): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(context)
        return adapter != null && adapter.isEnabled
    }

    fun buildNdefStickerMessage(payload: String): NdefMessage {
        val mimeRec = NdefRecord.createMime(NFC_MIME_TYPE, payload.toByteArray(Charsets.UTF_8))
        val textRec = NdefRecord.createTextRecord("en", payload)
        return NdefMessage(arrayOf(mimeRec, textRec))
    }

    private fun decodeNdefRecordPayload(record: NdefRecord): String? = runCatching {
        when {
            record.tnf == NdefRecord.TNF_MIME_MEDIA -> String(record.payload, Charsets.UTF_8).trim()
            record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT) -> {
                val p = record.payload
                if (p.isEmpty()) return null
                val langLen = p[0].toInt() and 0x3F
                String(p, 1 + langLen, p.size - 1 - langLen, Charsets.UTF_8).trim()
            }
            else -> null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun extractPayloadFromNfcIntent(intent: Intent?): String? {
        if (intent == null) return null
        if (intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED &&
            intent.action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            intent.action != NfcAdapter.ACTION_TECH_DISCOVERED
        ) return null

        val rawMsgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, android.os.Parcelable::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        } ?: return null

        for (m in rawMsgs) {
            val ndefMsg = m as? NdefMessage ?: continue
            for (rec in ndefMsg.records) {
                val txt = decodeNdefRecordPayload(rec)
                if (txt != null && txt.startsWith("FAH1|")) return txt
            }
        }
        return null
    }

    fun enableForegroundNfcWriter(
        activity: Activity,
        payloadToWrite: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return false
        if (!adapter.isEnabled) return false
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V

        adapter.enableReaderMode(
            activity,
            { tag: Tag? ->
                if (tag == null) return@enableReaderMode
                val msg = buildNdefStickerMessage(payloadToWrite)
                val wrote = runCatching {
                    val ndef = Ndef.get(tag)
                    if (ndef != null) {
                        ndef.connect()
                        ndef.use {
                            if (!it.isWritable) error("Sticker is read-only")
                            if (it.maxSize < msg.byteArrayLength) error("Sticker capacity too small")
                            it.writeNdefMessage(msg)
                        }
                    } else {
                        val fmt = NdefFormatable.get(tag) ?: error("Tag does not support NDEF")
                        fmt.connect()
                        fmt.use { it.format(msg) }
                    }
                }
                activity.runOnUiThread {
                    wrote.onSuccess { onSuccess() }
                        .onFailure { e -> onError(e.message ?: "NFC write failed") }
                }
            },
            flags,
            null,
        )
        return true
    }

    fun disableForegroundNfcWriter(activity: Activity) {
        runCatching { NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity) }
    }

    // =========================================================================
    // 5. 1-TAP GOOGLE CALENDAR & GOOGLE DOCS PIXEL WORKSPACE BRIDGES
    // =========================================================================
    fun insertIntoPixelGoogleCalendar(context: Context, activity: DistrictActivity): Boolean = runCatching {
        val startDate = ActivitiesDomainLogic.parseIsoDate(activity.targetDate) ?: return false
        val startMs = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = startDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "Frontier District: ${activity.title}")
            putExtra(CalendarContract.Events.EVENT_LOCATION, activity.venue.ifBlank { "Frontier District • Hawk Mountain Council" })
            putExtra(
                CalendarContract.Events.DESCRIPTION,
                "${ActivityTrack.label(activity.track)} • ${DateLockStatus.label(activity.dateLockStatus)}",
            )
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openReportInNewGoogleDoc(context: Context, label: String, reportText: String) {
        FieldIntents.copyToClipboard(context, label, reportText)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://docs.new")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
