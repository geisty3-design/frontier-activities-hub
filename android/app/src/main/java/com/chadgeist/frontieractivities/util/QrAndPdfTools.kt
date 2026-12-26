package com.chadgeist.frontieractivities.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.chadgeist.frontieractivities.model.*
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * Pure Kotlin zero-dependency ISO/IEC 18004 QR Code Matrix Generator (Byte Mode, ECC Level L).
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val group1Blocks: Int,
        val group1DataCodewords: Int,
        val group2Blocks: Int,
        val group2DataCodewords: Int,
        val alignmentCenters: IntArray,
    )

    private val SPECS_L = listOf(
        VersionSpec(1, 26, 7, 1, 19, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 10, 1, 34, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 15, 1, 55, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 20, 1, 80, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 26, 1, 108, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 172, 18, 2, 68, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 20, 2, 78, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 24, 2, 97, 0, 0, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 30, 2, 116, 0, 0, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 18, 2, 68, 2, 69, intArrayOf(6, 28, 50)),
        VersionSpec(11, 404, 20, 4, 81, 0, 0, intArrayOf(6, 30, 54)),
        VersionSpec(12, 466, 24, 2, 92, 2, 93, intArrayOf(6, 32, 58)),
        VersionSpec(13, 532, 26, 4, 107, 0, 0, intArrayOf(6, 34, 62)),
        VersionSpec(14, 581, 30, 3, 115, 1, 116, intArrayOf(6, 26, 46, 66)),
    )

    private fun gfMul(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11d)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun rsDivisor(degree: Int): IntArray {
        val res = IntArray(degree)
        res[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                res[j] = gfMul(res[j], root)
                if (j + 1 < degree) res[j] = res[j] xor res[j + 1]
            }
            root = gfMul(root, 0x02)
        }
        return res
    }

    private fun rsRemainder(data: IntArray, divisor: IntArray): IntArray {
        val res = IntArray(divisor.size)
        for (b in data) {
            val factor = b xor res[0]
            for (k in 0 until res.size - 1) res[k] = res[k + 1]
            res[res.size - 1] = 0
            for (i in divisor.indices) {
                res[i] = res[i] xor gfMul(divisor[i], factor)
            }
        }
        return res
    }

    private fun getBit(x: Int, i: Int): Boolean = ((x ushr i) and 1) != 0

    fun encodeMatrix(input: String): Array<BooleanArray> {
        val rawBytes = input.ifBlank { "https://hmc-bsa.org" }.toByteArray(Charsets.UTF_8)
        val utf8 = if (rawBytes.size > 450) {
            IntArray(450) { idx -> if (idx < 447) (rawBytes[idx].toInt() and 0xFF) else 46 }
        } else {
            IntArray(rawBytes.size) { rawBytes[it].toInt() and 0xFF }
        }

        val spec = SPECS_L.firstOrNull { s ->
            val capCw = s.group1Blocks * s.group1DataCodewords + s.group2Blocks * s.group2DataCodewords
            val headerBits = 4 + if (s.version <= 9) 8 else 16
            ((capCw * 8 - headerBits) / 8) >= utf8.size
        } ?: SPECS_L.last()

        val dataCapCw = spec.group1Blocks * spec.group1DataCodewords + spec.group2Blocks * spec.group2DataCodewords
        val bits = ArrayList<Int>(dataCapCw * 8)
        fun pushBits(value: Int, len: Int) {
            for (i in len - 1 downTo 0) bits.add((value ushr i) and 1)
        }

        pushBits(0b0100, 4)
        pushBits(utf8.size, if (spec.version <= 9) 8 else 16)
        for (b in utf8) pushBits(b, 8)
        pushBits(0, minOf(4, dataCapCw * 8 - bits.size))
        while (bits.size % 8 != 0) bits.add(0)

        val dataBytes = ArrayList<Int>(dataCapCw)
        var idx = 0
        while (idx < bits.size) {
            var byteVal = 0
            for (j in 0 until 8) byteVal = (byteVal shl 1) or bits[idx + j]
            dataBytes.add(byteVal)
            idx += 8
        }
        var padToggle = true
        while (dataBytes.size < dataCapCw) {
            dataBytes.add(if (padToggle) 0xEC else 0x11)
            padToggle = !padToggle
        }

        val divisor = rsDivisor(spec.ecCodewordsPerBlock)
        val dataBlocks = ArrayList<IntArray>()
        val ecBlocks = ArrayList<IntArray>()
        var offset = 0
        repeat(spec.group1Blocks) {
            val blk = IntArray(spec.group1DataCodewords) { dataBytes[offset + it] }
            offset += spec.group1DataCodewords
            dataBlocks.add(blk)
            ecBlocks.add(rsRemainder(blk, divisor))
        }
        repeat(spec.group2Blocks) {
            val blk = IntArray(spec.group2DataCodewords) { dataBytes[offset + it] }
            offset += spec.group2DataCodewords
            dataBlocks.add(blk)
            ecBlocks.add(rsRemainder(blk, divisor))
        }

        val allCodewords = ArrayList<Int>(spec.totalCodewords)
        val maxDataLen = maxOf(spec.group1DataCodewords, spec.group2DataCodewords)
        for (i in 0 until maxDataLen) {
            for (blk in dataBlocks) if (i < blk.size) allCodewords.add(blk[i])
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (blk in ecBlocks) allCodewords.add(blk[i])
        }

        val size = spec.version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunc[r][c] = true
            }
        }

        fun drawFinder(topR: Int, leftC: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val dist = maxOf(kotlin.math.abs(dr - 3), kotlin.math.abs(dc - 3))
                    setFunc(topR + dr, leftC + dc, dist != 2 && dist != 4)
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        for (i in 8 until size - 8) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        val centers = spec.alignmentCenters
        for (i in centers.indices) {
            for (j in centers.indices) {
                if ((i == 0 && j == 0) ||
                    (i == 0 && j == centers.lastIndex) ||
                    (i == centers.lastIndex && j == 0)
                ) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        setFunc(
                            centers[i] + dr,
                            centers[j] + dc,
                            maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1,
                        )
                    }
                }
            }
        }

        setFunc(size - 8, 8, true)

        fun drawFormatBits(mask: Int) {
            val data = (0b01 shl 3) or mask
            var rem = data
            repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
            val fmt = ((data shl 10) or rem) xor 0x5412

            for (i in 0..5) setFunc(i, 8, getBit(fmt, i))
            setFunc(7, 8, getBit(fmt, 6))
            setFunc(8, 8, getBit(fmt, 7))
            setFunc(8, 7, getBit(fmt, 8))
            for (i in 9..14) setFunc(8, 14 - i, getBit(fmt, i))

            for (i in 0..7) setFunc(8, size - 1 - i, getBit(fmt, i))
            for (i in 8..14) setFunc(size - 15 + i, 8, getBit(fmt, i))
        }
        drawFormatBits(0)

        if (spec.version >= 7) {
            var rem = spec.version
            repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
            val verBits = (spec.version shl 12) or rem
            for (i in 0 until 18) {
                val bit = getBit(verBits, i)
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunc(a, b, bit)
                setFunc(b, a, bit)
            }
        }

        var bitIdx = 0
        val totalBits = allCodewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                for (j in 0..1) {
                    val c = right - j
                    val upward = ((right + 1) and 2) == 0
                    val r = if (upward) size - 1 - vert else vert
                    if (!isFunc[r][c] && bitIdx < totalBits) {
                        val cw = allCodewords[bitIdx ushr 3]
                        modules[r][c] = getBit(cw, 7 - (bitIdx and 7))
                        bitIdx++
                    }
                }
            }
            right -= 2
        }

        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!isFunc[r][c] && (r + c) % 2 == 0) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }
        drawFormatBits(0)
        return modules
    }

    fun renderBitmap(payload: String, targetSizePx: Int = 280): Bitmap {
        val matrix = encodeMatrix(payload)
        val quiet = 2
        val gridCount = matrix.size + quiet * 2
        val cell = (targetSizePx / gridCount).coerceAtLeast(3)
        val outPx = gridCount * cell
        val bmp = Bitmap.createBitmap(outPx, outPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 23, 28)
            style = Paint.Style.FILL
        }
        for (r in matrix.indices) {
            for (c in matrix[r].indices) {
                if (matrix[r][c]) {
                    val left = (c + quiet) * cell.toFloat()
                    val top = (r + quiet) * cell.toFloat()
                    canvas.drawRect(left, top, left + cell, top + cell, darkPaint)
                }
            }
        }
        return bmp
    }
}

object PdfExporter {

    fun shareOnePageBriefPdf(
        context: Context,
        fileNameStem: String,
        eyebrow: String,
        headline: String,
        subhead: String,
        bodyText: String,
        qrPayload: String? = null,
        siteMapTitle: String? = null,
        siteMapPins: List<VenueMapPin> = emptyList(),
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        // Header banner
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(13, 33, 40) }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 118f, headerPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 149, 28) }
        canvas.drawRect(0f, 114f, pageWidth.toFloat(), 118f, accentPaint)

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(251, 191, 36)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(eyebrow.uppercase(), 40f, 34f, eyebrowPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(headline.take(48), 40f, 64f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 224, 232)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(subhead.take(78), 40f, 88f, subPaint)

        if (!qrPayload.isNullOrBlank()) {
            val qrBmp = QrCodeGenerator.renderBitmap(qrPayload, 84)
            canvas.drawBitmap(qrBmp, null, RectF(492f, 16f, 576f, 100f), null)
        }

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 42, 52)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 37, 41)
            textSize = 10.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val bodyBottomLimit = if (siteMapPins.isNotEmpty()) 548f else 736f
        var y = 148f
        val maxWidth = 532f
        bodyText.lines().forEach { rawLine ->
            if (y > bodyBottomLimit) return@forEach
            val line = rawLine.trimEnd()
            if (line.isBlank()) {
                y += 8f
                return@forEach
            }
            if (line.startsWith("────")) {
                val rulePaint = Paint().apply {
                    color = Color.rgb(210, 222, 228)
                    strokeWidth = 1f
                }
                canvas.drawLine(40f, y - 4f, 572f, y - 4f, rulePaint)
                y += 8f
                return@forEach
            }
            val isHeading = line == line.uppercase() && line.length in 4..72 && !line.startsWith("•")
            val paintToUse = if (isHeading) sectionPaint else bodyPaint
            val wrapped = wrapLine(line, paintToUse, maxWidth)
            wrapped.forEach { seg ->
                if (y <= bodyBottomLimit + 4f) {
                    canvas.drawText(seg, 40f, y, paintToUse)
                    y += if (isHeading) 16f else 14.5f
                }
            }
        }

        // Optional Embedded Tactical Site-Map Pinboard Vector Box
        if (siteMapPins.isNotEmpty()) {
            val mapTop = 574f
            val mapBottom = 738f
            val mapRect = RectF(40f, mapTop, 572f, mapBottom)
            val mapBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(241, 247, 249)
                style = Paint.Style.FILL
            }
            val mapBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 62, 74)
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            }
            canvas.drawRoundRect(mapRect, 10f, 10f, mapBg)
            canvas.drawRoundRect(mapRect, 10f, 10f, mapBorder)

            // Subtle topo grid lines
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(215, 228, 233)
                strokeWidth = 0.8f
            }
            for (gx in 1..4) {
                val x = mapRect.left + (mapRect.width() * gx / 5f)
                canvas.drawLine(x, mapRect.top, x, mapRect.bottom, gridPaint)
            }
            for (gy in 1..2) {
                val gyLine = mapRect.top + (mapRect.height() * gy / 3f)
                canvas.drawLine(mapRect.left, gyLine, mapRect.right, gyLine, gridPaint)
            }

            canvas.drawText(
                ("TACTICAL SITE MAP: ${siteMapTitle ?: "EVENT STATION LAYOUT"}").take(68),
                50f,
                mapTop - 6f,
                sectionPaint,
            )

            val pinLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(13, 33, 40)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            siteMapPins.forEach { pin ->
                val px = mapRect.left + 16f + (mapRect.width() - 32f) * pin.xPct.coerceIn(0.04f, 0.96f)
                val py = mapRect.top + 16f + (mapRect.height() - 32f) * pin.yPct.coerceIn(0.08f, 0.92f)
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = when (pin.category) {
                        "HQ" -> Color.rgb(232, 149, 28)
                        "MEDICAL" -> Color.rgb(210, 45, 45)
                        "TRACK" -> Color.rgb(18, 128, 92)
                        else -> Color.rgb(24, 84, 110)
                    }
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(px, py, 5.5f, dotPaint)
                canvas.drawText(pin.label.take(26), (px + 8f).coerceAtMost(mapRect.right - 120f), py + 3f, pinLabelPaint)
            }
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 128, 136)
            textSize = 8.5f
        }
        canvas.drawText(
            "Hawk Mountain Council • Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • ${LocalDate.now()}",
            40f,
            766f,
            footerPaint,
        )

        doc.finishPage(page)
        return shareGeneratedPdf(context, doc, fileNameStem, headline)
    }

    fun shareVolunteerCertificatePdf(
        context: Context,
        member: com.chadgeist.frontieractivities.model.SupportTeamMember,
        profile: com.chadgeist.frontieractivities.model.ChairProfile,
        cycleYear: Int,
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        // Landscape US Letter (792 x 612)
        val pageWidth = 792
        val pageHeight = 612
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 33, 40)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(232, 149, 28)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRect(28f, 28f, pageWidth - 28f, pageHeight - 28f, outerBorder)
        canvas.drawRect(38f, 38f, pageWidth - 38f, pageHeight - 38f, innerBorder)

        val centerEyebrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(184, 112, 14)
            textSize = 13f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val centerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 33, 40)
            textSize = 32f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val centerName = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 98, 72)
            textSize = 30f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        }
        val centerBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 54, 60)
            textSize = 14f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 33, 40)
            textSize = 11.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val cx = pageWidth / 2f
        canvas.drawText("${profile.councilName.uppercase()} • ${profile.districtName.uppercase()}", cx, 108f, centerEyebrow)
        canvas.drawText("Certificate of Appreciation", cx, 162f, centerTitle)
        canvas.drawText("PROUDLY PRESENTED TO", cx, 212f, centerEyebrow)
        canvas.drawText(member.name, cx, 268f, centerName)

        val trackLbl = com.chadgeist.frontieractivities.model.ActivityTrack.label(member.focusTrack)
        canvas.drawText(
            "In grateful recognition of dedicated Scouting service on the $cycleYear ${profile.districtName} Activities Support Team",
            cx,
            326f,
            centerBody,
        )
        canvas.drawText(
            "Role: ${member.roleTitle} ($trackLbl) • Events Served: ${member.eventsServedCount.coerceAtLeast(1)} • Logged Service: ${member.serviceHours.coerceAtLeast(4)} hrs",
            cx,
            356f,
            centerBody,
        )

        val linePaint = Paint().apply {
            color = Color.rgb(140, 158, 166)
            strokeWidth = 1.2f
        }
        canvas.drawLine(110f, 480f, 340f, 480f, linePaint)
        canvas.drawLine(452f, 480f, 682f, 480f, linePaint)

        canvas.drawText("${profile.name} • ${profile.roleTitle}", 225f, 502f, sigPaint)
        canvas.drawText("Randy Michael Harders (Chair) • Abby Rose Wertman (DE)", 567f, 502f, sigPaint)
        canvas.drawText("Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • Issued ${LocalDate.now()}", cx, 550f, centerBody.apply { textSize = 10f })

        doc.finishPage(page)
        return shareGeneratedPdf(
            context = context,
            doc = doc,
            fileNameStem = "frontier-certificate-${member.name}",
            headline = "Frontier District Certificate — ${member.name}",
        )
    }

    fun shareEventFlyerPosterPdf(
        context: Context,
        activity: com.chadgeist.frontieractivities.model.DistrictActivity,
        profile: com.chadgeist.frontieractivities.model.ChairProfile,
        boardUrlOrRegUrl: String,
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        // Deep Frontier Ridge Poster Hero Banner
        val heroBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 29, 36) }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 210f, heroBg)
        val copperBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 149, 28) }
        canvas.drawRect(0f, 204f, pageWidth.toFloat(), 210f, copperBar)

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(251, 191, 36)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val heroTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 27f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val heroSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 224, 232)
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        canvas.drawText(
            "SCOUTING AMERICA • ${profile.councilName.uppercase()} • ${profile.districtName.uppercase()}",
            40f,
            46f,
            eyebrowPaint,
        )
        canvas.drawText(activity.title.take(36), 40f, 92f, heroTitlePaint)
        canvas.drawText(
            "${com.chadgeist.frontieractivities.model.ActivityTrack.label(activity.track)} • ${activity.seasonLabel} ${activity.cycleYear}",
            40f,
            122f,
            heroSubPaint,
        )
        val hook = activity.promoNotes.ifBlank {
            "Join Packs & Troops from across ${profile.districtName} for hands-on Scouting adventure, teamwork & patches!"
        }
        wrapLine(hook, heroSubPaint, 370f).take(3).forEachIndexed { idx, ln ->
            canvas.drawText(ln, 40f, 152f + idx * 17f, heroSubPaint)
        }

        // Large Scannable Registration / Live Event QR in Hero Corner
        val qrTarget = activity.registrationUrl.ifBlank {
            boardUrlOrRegUrl.ifBlank { "https://hmc-bsa.org • ${profile.districtName}: ${activity.title}" }
        }
        val qrBmp = QrCodeGenerator.renderBitmap(qrTarget, 146)
        canvas.drawBitmap(qrBmp, null, RectF(434f, 32f, 574f, 172f), null)

        // WHEN / WHERE / FEE Info Box
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(242, 247, 249) }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 68, 82)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val infoBox = RectF(40f, 236f, 572f, 366f)
        canvas.drawRoundRect(infoBox, 14f, 14f, cardBg)
        canvas.drawRoundRect(infoBox, 14f, 14f, cardBorder)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(184, 112, 14)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 33, 40)
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 45, 50)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val feeDisplay = if (activity.feePerYouth > 0.0) {
            "${"$%.2f".format(activity.feePerYouth)} per Scout (includes event patch & program supplies)"
        } else {
            "See Council registration link or Roundtable flyer for unit registration details"
        }

        canvas.drawText("EVENT DATE", 58f, 260f, labelPaint)
        canvas.drawText(activity.targetDate.ifBlank { "Date Announced at Frontier Roundtable" }, 58f, 279f, valPaint)

        canvas.drawText("LOCATION / CAMP VENUE", 58f, 304f, labelPaint)
        canvas.drawText(activity.venue.ifBlank { "Frontier District • Hawk Mountain Council" }.take(64), 58f, 323f, valPaint)

        canvas.drawText("REGISTRATION & SCOUT FEE", 58f, 344f, labelPaint)
        canvas.drawText(feeDisplay.take(76), 220f, 344f, bodyPaint)

        // Program Highlights / Run-of-Show Snapshot
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 33, 40)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        var y = 404f
        canvas.drawText("EVENT-DAY SCHEDULE HIGHLIGHTS", 40f, y, secPaint)
        y += 22f
        if (activity.runOfShow.isEmpty()) {
            canvas.drawText("• Check-In, Opening Flags, Program Rotations & Closing Awards", 48f, y, bodyPaint)
            y += 18f
        } else {
            activity.runOfShow.take(6).forEach { blk ->
                canvas.drawText("• ${blk.timeLabel} — ${blk.title}", 48f, y, bodyPaint)
                y += 18f
            }
        }

        y += 18f
        canvas.drawText("WHAT YOUR PACK / TROOP SHOULD BRING", 40f, y, secPaint)
        y += 22f
        V500CommandSuite.buildEventFlyerWhatToBring(activity).forEach { item ->
            wrapLine("• $item", bodyPaint, 520f).forEach { seg ->
                canvas.drawText(seg, 48f, y, bodyPaint)
                y += 16.5f
            }
        }

        y += 18f
        canvas.drawText("SCAN QR ABOVE TO REGISTER OR CONTACT FRONTIER ACTIVITIES", 40f, y, secPaint)
        y += 20f
        canvas.drawText("• Registration URL: ${qrTarget.take(78)}", 48f, y, bodyPaint)
        y += 17f
        canvas.drawText("• Frontier Activities Chair: ${profile.name} • Frontier DE: Abby Rose Wertman (ext. 1233)", 48f, y, bodyPaint)
        y += 17f
        canvas.drawText("• Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406", 48f, y, bodyPaint)

        doc.finishPage(page)
        return shareGeneratedPdf(
            context = context,
            doc = doc,
            fileNameStem = "frontier-flyer-${activity.id}",
            headline = "${profile.districtName} Flyer — ${activity.title}",
        )
    }

    /**
     * Generates a Multi-Page Master Council & Roundtable Binder PDF (or Accounting Closeout PDF
     * with embedded OCR Receipt Thumbnails) and optionally routes directly to Google Drive (`com.google.android.apps.docs`).
     */
    fun shareMultiPageBinderPdf(
        context: Context,
        title: String,
        subtitle: String,
        bodyText: String,
        receiptThumbPaths: List<Pair<String, String>> = emptyList(),
        fileNameStem: String = "frontier-council-roundtable-binder",
        preferGoogleDriveApp: Boolean = false,
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 33, 40)
            style = Paint.Style.FILL
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 190, 92)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 33, 40)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 42, 48)
            textSize = 10f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 128, 136)
            textSize = 8.5f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, pageNum).create())
        var canvas = page.canvas

        fun drawHeaderAndFooter(c: android.graphics.Canvas, pNum: Int) {
            c.drawRect(0f, 0f, 612f, 76f, headerFill)
            c.drawText(title.take(62), 36f, 34f, titlePaint)
            c.drawText("$subtitle • Page $pNum".take(84), 36f, 56f, subPaint)
            c.drawText(
                "Hawk Mountain Council • Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • ${LocalDate.now()}",
                36f,
                768f,
                footerPaint,
            )
        }

        drawHeaderAndFooter(canvas, pageNum)
        var y = 102f

        for (rawLine in bodyText.lines()) {
            val line = rawLine.trimEnd()
            if (line.isBlank()) {
                y += 8f
                continue
            }
            val isHeading = line.startsWith("SECTION ") || line.startsWith("===") || (line == line.uppercase() && line.length in 6..72 && line.any { it.isLetter() })
            val paintToUse = if (isHeading) secPaint else bodyPaint
            for (seg in wrapLine(line, paintToUse, 536f)) {
                if (y > 736f) {
                    doc.finishPage(page)
                    pageNum += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, pageNum).create())
                    canvas = page.canvas
                    drawHeaderAndFooter(canvas, pageNum)
                    y = 102f
                }
                canvas.drawText(seg, 38f, y, paintToUse)
                y += if (isHeading) 15.5f else 13.5f
            }
        }

        // Optional OCR Receipt Thumbnails Sheet for Linda Preston (ext. 1212)
        val validThumbs = receiptThumbPaths.mapNotNull { (caption, path) ->
            if (path.isBlank()) null
            else {
                val f = File(path)
                if (!f.exists()) null
                else runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()?.let { caption to it }
            }
        }
        if (validThumbs.isNotEmpty()) {
            doc.finishPage(page)
            pageNum += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, pageNum).create())
            canvas = page.canvas
            drawHeaderAndFooter(canvas, pageNum)
            canvas.drawText("ATTACHED OCR RECEIPT THUMBNAILS (ACCOUNTING EXT. 1212)", 38f, 102f, secPaint)
            var tx = 38f
            var ty = 120f
            validThumbs.take(4).forEachIndexed { idx, (caption, bmp) ->
                val boxW = 250f
                val boxH = 260f
                val ratio = minOf(boxW / bmp.width.coerceAtLeast(1), (boxH - 22f) / bmp.height.coerceAtLeast(1))
                val drawW = bmp.width * ratio
                val drawH = bmp.height * ratio
                val dest = RectF(tx, ty + 16f, tx + drawW, ty + 16f + drawH)
                canvas.drawText(caption.take(42), tx, ty + 11f, bodyPaint)
                canvas.drawBitmap(bmp, null, dest, null)
                if (idx % 2 == 0) {
                    tx = 316f
                } else {
                    tx = 38f
                    ty += 292f
                }
            }
        }

        doc.finishPage(page)
        shareGeneratedPdf(
            context = context,
            doc = doc,
            fileNameStem = fileNameStem,
            headline = title,
            preferGoogleDriveApp = preferGoogleDriveApp,
        ).getOrThrow()
    }

    private fun shareGeneratedPdf(
        context: Context,
        doc: PdfDocument,
        fileNameStem: String,
        headline: String,
        preferGoogleDriveApp: Boolean = false,
    ): Result<Unit> = runCatching {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeStem = fileNameStem.replace(Regex("[^A-Za-z0-9_-]+"), "-").trim('-')
        val pdfFile = File(exportsDir, "$safeStem-${LocalDate.now()}.pdf")
        FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
        doc.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        if (preferGoogleDriveApp) {
            val driveIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage("com.google.android.apps.docs")
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, headline)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(driveIntent) }.isSuccess) {
                return@runCatching
            }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, headline)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * Generates a 1-Page Frontier District PDF and launches Gmail (or email chooser fallback)
     * with recipient email(s), subject line, summary body, and PDF attachment already pre-loaded.
     */
    fun emailOnePageBriefPdf(
        context: Context,
        recipientEmails: Array<String>,
        emailSubject: String,
        emailBody: String,
        fileNameStem: String,
        eyebrow: String,
        headline: String,
        subhead: String,
        bodyText: String,
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(13, 33, 40) }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 118f, headerPaint)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 149, 28) }
        canvas.drawRect(0f, 114f, pageWidth.toFloat(), 118f, accentPaint)

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(251, 191, 36)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(eyebrow.uppercase(), 40f, 34f, eyebrowPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(headline.take(48), 40f, 64f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 224, 232)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(subhead.take(78), 40f, 88f, subPaint)

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 42, 52)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 37, 41)
            textSize = 10.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        var y = 148f
        val maxWidth = 532f
        bodyText.lines().forEach { rawLine ->
            if (y > 736f) return@forEach
            val line = rawLine.trimEnd()
            if (line.isBlank()) {
                y += 8f
                return@forEach
            }
            if (line.startsWith("────")) {
                val rulePaint = Paint().apply {
                    color = Color.rgb(210, 222, 228)
                    strokeWidth = 1f
                }
                canvas.drawLine(40f, y, 572f, y, rulePaint)
                y += 12f
                return@forEach
            }
            val isHeading = line == line.uppercase() && line.any { it.isLetter() } && !line.startsWith("•")
            val activePaint = if (isHeading) sectionPaint else bodyPaint
            wrapLine(line, activePaint, maxWidth).forEach { wrapped ->
                if (y <= 736f) {
                    canvas.drawText(wrapped, 40f, y, activePaint)
                    y += if (isHeading) 16f else 14f
                }
            }
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 128, 136)
            textSize = 8.5f
        }
        canvas.drawText(
            "Hawk Mountain Council • Beaver Family Service Center • 5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406 • ${LocalDate.now()}",
            40f,
            766f,
            footerPaint,
        )
        doc.finishPage(page)

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeStem = fileNameStem.replace(Regex("[^A-Za-z0-9_-]+"), "-").trim('-')
        val pdfFile = File(exportsDir, "$safeStem-${LocalDate.now()}.pdf")
        FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
        doc.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val nonBlankRecipients = recipientEmails.map { it.trim() }.filter { it.isNotBlank() }.toTypedArray()

        val gmailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            setPackage("com.google.android.gm")
            if (nonBlankRecipients.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, nonBlankRecipients)
            putExtra(Intent.EXTRA_SUBJECT, emailSubject)
            putExtra(Intent.EXTRA_TEXT, emailBody)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(gmailIntent) }.isSuccess) {
            return@runCatching
        }

        val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            if (nonBlankRecipients.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, nonBlankRecipients)
            putExtra(Intent.EXTRA_SUBJECT, emailSubject)
            putExtra(Intent.EXTRA_TEXT, emailBody)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(fallbackIntent, emailSubject).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    private fun wrapLine(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(" ")
        val out = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) out.add(current)
                current = w
            }
        }
        if (current.isNotEmpty()) out.add(current)
        return out
    }
}

object FieldIntents {

    const val BEAVER_SERVICE_CENTER_MAIN_PHONE = "(610) 926-3406"
    private val EXT_REGEX = Regex(
        """^(.*?)\s*(?:[-–—•,]?\s*)?(?:ext\.?|extension|x)\s*(\d+)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun hasExtension(phone: String): Boolean = EXT_REGEX.containsMatchIn(phone.trim())

    /**
     * Converts "(610) 926-3406 ext. 1233" into "6109263406,1233" so the Android dialer
     * pauses 2 seconds after dialing the Beaver Family Service Center and enters the extension.
     */
    fun formatDialablePhone(phone: String): String {
        val trimmed = phone.trim()
        if (trimmed.isBlank()) return ""
        val match = EXT_REGEX.matchEntire(trimmed)
        if (match != null) {
            val baseDigits = match.groupValues[1].filter { it.isDigit() || it == '+' }
            val extDigits = match.groupValues[2].filter { it.isDigit() }
            if (baseDigits.isNotEmpty() && extDigits.isNotEmpty()) {
                return "$baseDigits,$extDigits"
            }
        }
        return trimmed.filter { it.isDigit() || it == '+' || it == ',' || it == ';' || it == '#' || it == '*' }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val mgr = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        mgr.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun sharePlainText(context: Context, subject: String, body: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(
            Intent.createChooser(send, subject).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    fun dialPhone(context: Context, phone: String) {
        val dialable = formatDialablePhone(phone)
        if (dialable.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialable")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun sendSms(context: Context, phone: String, draftBody: String) {
        if (hasExtension(phone)) return
        val clean = formatDialablePhone(phone)
        if (clean.isBlank()) return
        val uri = Uri.parse("smsto:$clean")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", draftBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun sendEmail(context: Context, email: String, subject: String, draftBody: String) {
        val uri = Uri.parse("mailto:${email.trim()}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, draftBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun shareIcsFile(context: Context, activity: DistrictActivity): Result<Unit> = runCatching {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val icsFile = File(exportsDir, "${activity.id}.ics")
        icsFile.writeText(ActivitiesDomainLogic.buildIcsEvent(activity))
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            icsFile,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, activity.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Add to Pixel Calendar").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    fun shareMultiEventDistrictIcs(
        context: Context,
        activities: List<DistrictActivity>,
        districtName: String,
    ): Result<Unit> = runCatching {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val icsFile = File(exportsDir, "frontier-district-activities-${LocalDate.now()}.ics")
        icsFile.writeText(ActivitiesDomainLogic.buildMultiEventDistrictIcs(activities, districtName))
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            icsFile,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$districtName Yearly Activities Calendar (.ics)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Sync Frontier Activities (.ics)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    fun launchFrontierFieldhouse(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage("com.chadgeist.frontierfieldhouse")
            ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }
}
