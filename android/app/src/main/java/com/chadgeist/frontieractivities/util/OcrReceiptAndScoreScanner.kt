package com.chadgeist.frontieractivities.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ParsedReceiptOcr(
    val merchantPayee: String,
    val isoDate: String,
    val amountUsd: Double,
    val receiptRef: String,
    val suggestedCategory: String,
    val summaryDescription: String,
)

data class ParsedScorecardOcr(
    val detectedMode: String, // "DERBY_TIMER", "FIRST_AID_RUBRIC", or "KLONDIKE_SCORES"
    val formattedDerbyTimerLine: String, // e.g. "3.041, 3.088, 3.112, 3.195"
    val rubricScores: List<Int>, // e.g. [18, 37, 19, 18]
    val detectedUnitLabel: String,
    val detectedPatrolOrCar: String,
    val rawExcerpt: String,
)

/**
 * 100% On-Device Offline Pixel Camera OCR Engine (ML Kit Text Recognition v2)
 * for instant Scout Shop / Giant / Staples receipt capture into Linda Preston's
 * Financial Closeout Ledger (ext. 1212) and paper judge / electronic timer sheet scanning.
 */
object OcrReceiptAndScoreScanner {

    private val totalKeywordRegex = Regex(
        """(?i)\b(grand\s*total|amount\s*due|balance\s*due|total\s*due|order\s*total|sale\s*total|total)\b[^0-9$\n]{0,36}\$?\s*([0-9]{1,5}\.[0-9]{2})\b"""
    )
    private val subtotalIgnoreRegex = Regex("""(?i)\b(sub\s*total|subtotal|tax|change|tender|savings|discount)\b""")
    private val anyCurrencyRegex = Regex("""\$?\s*([0-9]{1,5}\.[0-9]{2})\b""")
    private val isoDateRegex = Regex("""\b(20[2-3][0-9])[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12][0-9]|3[01])\b""")
    private val usDateRegex = Regex("""\b(0?[1-9]|1[0-2])[/-](0?[1-9]|[12][0-9]|3[01])[/-](20[2-3][0-9]|[2-3][0-9])\b""")
    private val refRegex = Regex(
        """(?i)\b(?:invoice|inv|receipt|rcpt|order|trans|trn|auth|ref)\b\s*(?:no\.?|num|number)?\s*[#:.]?\s*([A-Z0-9-]*[0-9][A-Z0-9-]*)\b"""
    )
    private val laneElapsedRegex = Regex("""\b([2-6]\.[0-9]{3})\b""")
    private val unitRegex = Regex("""(?i)\b(Pack|Troop)\s*#?\s*([0-9]{1,4})\b""")

    /**
     * Pure offline parser extracting merchant, ISO date, total USD amount, receipt ref,
     * and accounting category from raw OCR text.
     */
    fun parseReceiptOcrText(rawText: String, fallbackDate: LocalDate = LocalDate.now()): ParsedReceiptOcr {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val merchant = lines.firstOrNull { line ->
            line.length in 3..48 &&
                line.any { it.isLetter() } &&
                !line.startsWith("http", ignoreCase = true) &&
                !line.matches(Regex("""^[0-9\s/#.,:-]+$"""))
        }?.replace(Regex("""\s+"""), " ") ?: "Scout Shop / Event Vendor"

        // 1. Date extraction (ISO YYYY-MM-DD or US MM/DD/YYYY)
        val isoDate = isoDateRegex.find(rawText)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            runCatching { LocalDate.of(y, mo, d).format(DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        } ?: usDateRegex.find(rawText)?.let { m ->
            val mo = m.groupValues[1].toInt()
            val d = m.groupValues[2].toInt()
            val rawY = m.groupValues[3].toInt()
            val y = if (rawY < 100) 2000 + rawY else rawY
            runCatching { LocalDate.of(y, mo, d).format(DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        } ?: fallbackDate.format(DateTimeFormatter.ISO_LOCAL_DATE)

        // 2. Total USD extraction — prioritize explicit TOTAL lines (skipping SUBTOTAL/TAX/CHANGE)
        var detectedTotal = 0.0
        for (line in lines) {
            if (subtotalIgnoreRegex.containsMatchIn(line) && !line.contains("grand total", ignoreCase = true)) {
                continue
            }
            val match = totalKeywordRegex.find(line)
            if (match != null) {
                val candidate = match.groupValues[2].toDoubleOrNull() ?: 0.0
                if (candidate >= detectedTotal) {
                    detectedTotal = candidate
                }
            }
        }
        if (detectedTotal <= 0.0) {
            val allAmounts = lines
                .filterNot { subtotalIgnoreRegex.containsMatchIn(it) }
                .flatMap { ln -> anyCurrencyRegex.findAll(ln).mapNotNull { it.groupValues[1].toDoubleOrNull() }.toList() }
            detectedTotal = allAmounts.maxOrNull() ?: 0.0
        }

        // 3. Receipt / Invoice reference
        val ref = refRegex.find(rawText)?.groupValues?.getOrNull(1)?.uppercase(Locale.US)
            ?: "OCR-${isoDate.takeLast(5).replace("-", "")}"

        // 4. Smart Accounting Category classification for Linda Preston (ext. 1212)
        val lower = rawText.lowercase(Locale.US)
        val category = when {
            listOf("patch", "trophy", "ribbon", "emblem", "scout shop", "award", "medal", "pinewood kit").any { lower.contains(it) } ->
                "Patches/Awards"
            listOf("coffee", "water", "snack", "cracker", "giant", "weis", "grocery", "pizza", "donut", "cup", "ice").any { lower.contains(it) } ->
                "Food/Hospitality"
            listOf("staples", "print", "sign", "banner", "copy", "laminat", "poster", "flyer").any { lower.contains(it) } ->
                "Printing/Signage"
            listOf("gauze", "splint", "glove", "bandage", "first aid", "medical", "target", "arrow", "rope").any { lower.contains(it) } ->
                "First Aid/Supplies"
            listOf("rental", "pavilion", "hall", "fairground", "permit", "janitor").any { lower.contains(it) } ->
                "Facility/Permits"
            else -> "Program Supplies"
        }

        return ParsedReceiptOcr(
            merchantPayee = merchant.take(48),
            isoDate = isoDate,
            amountUsd = detectedTotal,
            receiptRef = ref.take(20),
            suggestedCategory = category,
            summaryDescription = "$merchant ($category receipt)".take(80),
        )
    }

    /**
     * Pure offline parser extracting 4-lane Pinewood Derby timer readouts (e.g. 3.041s)
     * or First Aid / Klondike station rubric scores from a photographed clipboard or timer printout.
     */
    fun parseScorecardOcrText(rawText: String): ParsedScorecardOcr {
        val cleaned = rawText.replace(",", " ")
        val unitMatch = unitRegex.find(rawText)?.let {
            "${it.groupValues[1].lowercase().replaceFirstChar { c -> c.uppercase() }} ${it.groupValues[2]}"
        }.orEmpty()

        val derbyTimes = laneElapsedRegex.findAll(cleaned)
            .map { it.groupValues[1] }
            .take(4)
            .toList()

        if (derbyTimes.size >= 2) {
            val carMatch = Regex("""(?i)\b(?:car|#)\s*([0-9]{1,4})\b""").find(rawText)?.groupValues?.getOrNull(1).orEmpty()
            return ParsedScorecardOcr(
                detectedMode = "DERBY_TIMER",
                formattedDerbyTimerLine = derbyTimes.joinToString(", "),
                rubricScores = emptyList(),
                detectedUnitLabel = unitMatch,
                detectedPatrolOrCar = carMatch,
                rawExcerpt = rawText.lines().joinToString(" • ") { it.trim() }.take(120),
            )
        }

        val ints = Regex("""\b([0-9]{1,2})\b""").findAll(rawText)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in 0..40 }
            .toList()

        val patrolMatch = Regex("""(?i)\b([A-Za-z]{3,16}\s+Patrol)\b""").find(rawText)?.groupValues?.getOrNull(1).orEmpty()
        val mode = if (ints.size >= 4 && ints[0] <= 20 && ints[1] <= 40 && ints[2] <= 20 && ints[3] <= 20) {
            "FIRST_AID_RUBRIC"
        } else {
            "KLONDIKE_SCORES"
        }

        return ParsedScorecardOcr(
            detectedMode = mode,
            formattedDerbyTimerLine = "",
            rubricScores = ints.take(6),
            detectedUnitLabel = unitMatch,
            detectedPatrolOrCar = patrolMatch,
            rawExcerpt = rawText.lines().joinToString(" • ") { it.trim() }.take(120),
        )
    }

    /**
     * Runs bundled on-device ML Kit Text Recognition on an image URI picked or snapped by the user
     * and optionally saves a downscaled grayscale/compact JPEG receipt thumbnail for PDF closeout embedding.
     */
    suspend fun recognizeTextFromImageUri(
        context: Context,
        imageUri: Uri,
        saveReceiptId: String? = null,
    ): Result<Pair<String, String>> = runCatching {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val visionText = try {
            recognizer.process(image).await()
        } finally {
            runCatching { recognizer.close() }
        }
        var savedThumbPath = ""
        if (!saveReceiptId.isNullOrBlank()) {
            savedThumbPath = saveCompactReceiptThumbnail(context, imageUri, saveReceiptId)
        }
        visionText.text to savedThumbPath
    }

    fun saveCompactReceiptThumbnail(context: Context, imageUri: Uri, receiptId: String): String {
        return runCatching {
            val rawBitmap = context.contentResolver.openInputStream(imageUri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: return ""
            val maxDim = 420
            val ratio = minOf(maxDim.toFloat() / rawBitmap.width.coerceAtLeast(1), maxDim.toFloat() / rawBitmap.height.coerceAtLeast(1), 1f)
            val targetW = (rawBitmap.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
            val dir = File(context.filesDir, "receipt_thumbs").apply { mkdirs() }
            val safeName = receiptId.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val outFile = File(dir, "$safeName.jpg")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
            }
            outFile.absolutePath
        }.getOrDefault("")
    }
}
