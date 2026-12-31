package com.chadgeist.frontieractivities.wear

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Text
import kotlin.math.abs

/**
 * Pure Kotlin zero-dependency ISO/IEC 18004 QR Code Matrix Encoder for Pixel Watch 4 Wrist HQ Pass.
 */
object WatchQrMatrixEncoder {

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
        val rawBytes = input.ifBlank { "https://frontier-activities-hub-160011858577.us-east1.run.app" }
            .toByteArray(Charsets.UTF_8)
        val utf8 = if (rawBytes.size > 150) {
            IntArray(150) { idx -> rawBytes[idx].toInt() and 0xFF }
        } else {
            IntArray(rawBytes.size) { rawBytes[it].toInt() and 0xFF }
        }

        val spec = SPECS_L.firstOrNull { s ->
            val capCw = s.group1Blocks * s.group1DataCodewords + s.group2Blocks * s.group2DataCodewords
            ((capCw * 8 - 12) / 8) >= utf8.size
        } ?: SPECS_L.last()

        val dataCapCw = spec.group1Blocks * spec.group1DataCodewords + spec.group2Blocks * spec.group2DataCodewords
        val bits = ArrayList<Int>(dataCapCw * 8)
        fun pushBits(value: Int, len: Int) {
            for (i in len - 1 downTo 0) bits.add((value ushr i) and 1)
        }

        pushBits(0b0100, 4)
        pushBits(utf8.size, 8)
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
                    val dist = maxOf(abs(dr - 3), abs(dc - 3))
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
                        setFunc(centers[i] + dr, centers[j] + dc, maxOf(abs(dr), abs(dc)) != 1)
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
}

@Composable
fun WatchScannableQrPassOverlay(
    snapshot: WatchSnapshot,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("EVENT_BOARD") } // EVENT_BOARD or VOLUNTEER_BOARD

    // Boost watch screen brightness temporarily for instant outdoor camera scanning
    DisposableEffect(Unit) {
        val win = (context as? Activity)?.window
        val prevBrightness = win?.attributes?.screenBrightness ?: -1f
        if (win != null) {
            val lp = win.attributes
            lp.screenBrightness = 1.0f
            win.attributes = lp
        }
        onDispose {
            if (win != null) {
                val lp = win.attributes
                lp.screenBrightness = prevBrightness
                win.attributes = lp
            }
        }
    }

    val baseOrigin = snapshot.vanityBaseUrl.trim().trimEnd('/').takeIf {
        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
    } ?: "https://frontier-activities-hub-160011858577.us-east1.run.app"

    val qrTarget = remember(mode, snapshot.eventBoardCode, snapshot.volunteerBoardCode, baseOrigin) {
        if (mode == "VOLUNTEER_BOARD") {
            val vCode = snapshot.volunteerBoardCode.trim()
            if (vCode.isNotBlank()) "$baseOrigin/?volunteerBoard=$vCode" else baseOrigin
        } else {
            val eCode = snapshot.eventBoardCode.trim()
            if (eCode.isNotBlank()) "$baseOrigin/?eventBoard=$eCode" else baseOrigin
        }
    }

    val matrix = remember(qrTarget) { WatchQrMatrixEncoder.encodeMatrix(qrTarget) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (mode == "VOLUNTEER_BOARD") "🙋 VOLUNTEER QR PASS" else "🌐 LIVE EVENT QR PASS",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF34D399),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .padding(6.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val n = matrix.size.coerceAtLeast(1)
                    val cell = size.minDimension / n.toFloat()
                    for (r in matrix.indices) {
                        for (c in matrix[r].indices) {
                            if (matrix[r][c]) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(c * cell, r * cell),
                                    size = Size(cell + 0.35f, cell + 0.35f),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CompactChip(
                    onClick = {
                        WatchHaptics.tick(context)
                        mode = if (mode == "EVENT_BOARD") "VOLUNTEER_BOARD" else "EVENT_BOARD"
                    },
                    label = {
                        Text(
                            if (mode == "EVENT_BOARD") "🙋 Vol QR" else "🌐 Event QR",
                            fontSize = 9.sp,
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF16333F)),
                    modifier = Modifier.weight(1f),
                )
                CompactChip(
                    onClick = {
                        WatchHaptics.tick(context)
                        onClose()
                    },
                    label = { Text("✕ Close", fontSize = 9.sp) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF281616)),
                    modifier = Modifier.weight(0.85f),
                )
            }
        }
    }
}
