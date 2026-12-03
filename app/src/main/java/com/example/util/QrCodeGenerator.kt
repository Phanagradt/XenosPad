package com.example.util

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1..15)
 * producing crisp scannable Android Bitmaps / Compose ImageBitmaps with zero external deps.
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val eccPerBlock: Int,
        val g1Blocks: Int,
        val g1DataLen: Int,
        val g2Blocks: Int = 0,
        val g2DataLen: Int = 0,
        val alignmentCoords: IntArray
    )

    // Exact ISO/IEC 18004 ECC Level L capacity & block tables (Versions 1..15)
    private val VERSION_SPECS = listOf(
        VersionSpec(1, 26, 19, 7, 1, 19, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 34, 10, 1, 34, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 55, 15, 1, 55, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 80, 20, 1, 80, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 108, 26, 1, 108, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 172, 136, 18, 2, 68, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 156, 20, 2, 78, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 194, 24, 2, 97, 0, 0, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 232, 30, 2, 116, 0, 0, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 274, 18, 2, 68, 2, 69, intArrayOf(6, 28, 50)),
        VersionSpec(11, 404, 324, 20, 4, 81, 0, 0, intArrayOf(6, 30, 54)),
        VersionSpec(12, 466, 370, 24, 2, 92, 2, 93, intArrayOf(6, 32, 58)),
        VersionSpec(13, 532, 428, 26, 4, 107, 0, 0, intArrayOf(6, 34, 62)),
        VersionSpec(14, 581, 461, 30, 3, 115, 1, 116, intArrayOf(6, 26, 46, 66)),
        VersionSpec(15, 655, 523, 22, 5, 87, 1, 88, intArrayOf(6, 26, 48, 70))
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeRemainder(data: ByteArray, eccLen: Int): ByteArray {
        val gen = rsGeneratorPoly(eccLen)
        val rem = IntArray(eccLen)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            System.arraycopy(rem, 1, rem, 0, eccLen - 1)
            rem[eccLen - 1] = 0
            for (j in 0 until eccLen) {
                rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return ByteArray(eccLen) { rem[it].toByte() }
    }

    fun encodeToImageBitmap(
        content: String,
        sizePx: Int = 512,
        darkColor: Int = AndroidColor.BLACK,
        lightColor: Int = AndroidColor.WHITE,
        quietZoneModules: Int = 4
    ): ImageBitmap? {
        val matrix = encodeMatrix(content) ?: return null
        val modules = matrix.size
        val totalModules = modules + quietZoneModules * 2
        val scale = (sizePx / totalModules).coerceAtLeast(2)
        val finalSize = totalModules * scale
        val pixels = IntArray(finalSize * finalSize) { lightColor }
        for (r in 0 until modules) {
            for (c in 0 until modules) {
                if (matrix[r][c]) {
                    val startY = (r + quietZoneModules) * scale
                    val startX = (c + quietZoneModules) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * finalSize + startX
                        for (dx in 0 until scale) {
                            pixels[rowOffset + dx] = darkColor
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(pixels, finalSize, finalSize, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    fun encodeMatrix(content: String): Array<BooleanArray>? {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val spec = VERSION_SPECS.firstOrNull { candidate ->
            val countBits = if (candidate.version <= 9) 8 else 16
            val neededBits = 4 + countBits + bytes.size * 8
            neededBits <= candidate.dataCodewords * 8
        } ?: return null

        val dataCodewords = buildDataCodewords(bytes, spec)
        val allCodewords = interleaveAndAddEcc(dataCodewords, spec)
        val size = spec.version * 4 + 17

        val isFunction = Array(size) { BooleanArray(size) }
        val baseModules = Array(size) { BooleanArray(size) }
        drawFunctionPatterns(spec, size, baseModules, isFunction)
        placeDataBits(allCodewords, size, baseModules, isFunction)

        var bestMask = 0
        var bestScore = Int.MAX_VALUE
        var bestGrid: Array<BooleanArray>? = null

        for (mask in 0..7) {
            val candidate = Array(size) { r -> baseModules[r].clone() }
            applyMask(mask, size, candidate, isFunction)
            drawFormatBits(mask, size, candidate)
            if (spec.version >= 7) {
                drawVersionBits(spec.version, size, candidate)
            }
            val score = computePenalty(candidate)
            if (score < bestScore) {
                bestScore = score
                bestMask = mask
                bestGrid = candidate
            }
        }
        return bestGrid
    }

    private fun buildDataCodewords(bytes: ByteArray, spec: VersionSpec): ByteArray {
        val bits = ArrayList<Boolean>(spec.dataCodewords * 8)
        fun appendBits(value: Int, length: Int) {
            for (i in length - 1 downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }
        // Byte mode indicator = 0100
        appendBits(0b0100, 4)
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(bytes.size, countBits)
        for (b in bytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val capacityBits = spec.dataCodewords * 8
        val terminator = minOf(4, capacityBits - bits.size)
        appendBits(0, terminator)
        while (bits.size % 8 != 0) {
            bits.add(false)
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < capacityBits) {
            appendBits(padBytes[padIdx % 2], 8)
            padIdx++
        }
        return ByteArray(spec.dataCodewords) { byteIdx ->
            var v = 0
            for (bit in 0 until 8) {
                if (bits[byteIdx * 8 + bit]) v = v or (1 shl (7 - bit))
            }
            v.toByte()
        }
    }

    private fun interleaveAndAddEcc(data: ByteArray, spec: VersionSpec): ByteArray {
        val dataBlocks = ArrayList<ByteArray>()
        val eccBlocks = ArrayList<ByteArray>()
        var offset = 0
        repeat(spec.g1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g1DataLen)
            offset += spec.g1DataLen
            dataBlocks.add(block)
            eccBlocks.add(rsComputeRemainder(block, spec.eccPerBlock))
        }
        repeat(spec.g2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g2DataLen)
            offset += spec.g2DataLen
            dataBlocks.add(block)
            eccBlocks.add(rsComputeRemainder(block, spec.eccPerBlock))
        }

        val out = ByteArray(spec.totalCodewords)
        var outIdx = 0
        val maxDataLen = maxOf(spec.g1DataLen, spec.g2DataLen)
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) out[outIdx++] = block[i]
            }
        }
        for (i in 0 until spec.eccPerBlock) {
            for (ecc in eccBlocks) {
                out[outIdx++] = ecc[i]
            }
        }
        return out
    }

    private fun drawFunctionPatterns(
        spec: VersionSpec,
        size: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        // Timing patterns
        for (i in 0 until size) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        // Finder patterns + 1-module white separator
        fun drawFinder(centerR: Int, centerC: Int) {
            for (dr in -4..4) {
                for (dc in -4..4) {
                    val r = centerR + dr
                    val c = centerC + dc
                    if (r in 0 until size && c in 0 until size) {
                        val dist = maxOf(abs(dr), abs(dc))
                        setFunc(r, c, dist != 2 && dist != 4)
                    }
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(3, size - 4)
        drawFinder(size - 4, 3)

        // Alignment patterns
        val coords = spec.alignmentCoords
        for (i in coords.indices) {
            for (j in coords.indices) {
                val isCorner = (i == 0 && j == 0) ||
                    (i == 0 && j == coords.lastIndex) ||
                    (i == coords.lastIndex && j == 0)
                if (!isCorner) {
                    val cr = coords[i]
                    val cc = coords[j]
                    for (dr in -2..2) {
                        for (dc in -2..2) {
                            val dist = maxOf(abs(dr), abs(dc))
                            setFunc(cr + dr, cc + dc, dist != 1)
                        }
                    }
                }
            }
        }

        // Reserve format info areas & dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunc(8, size - 1 - i, false)
            if (i < 7) setFunc(size - 1 - i, 8, false)
        }
        setFunc(size - 8, 8, true) // Dark module

        // Reserve version info areas for V >= 7
        if (spec.version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    setFunc(size - 11 + j, i, false)
                    setFunc(i, size - 11 + j, false)
                }
            }
        }
    }

    private fun placeDataBits(
        codewords: ByteArray,
        size: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!isFunction[r][c]) {
                        val isDark = if (bitIdx < totalBits) {
                            val b = codewords[bitIdx ushr 3].toInt() and 0xFF
                            ((b ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[r][c] = isDark
                        bitIdx++
                    }
                }
            }
            col -= 2
            upward = !upward
        }
    }

    private fun applyMask(
        mask: Int,
        size: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!isFunction[r][c]) {
                    val invert = when (mask) {
                        0 -> (r + c) % 2 == 0
                        1 -> r % 2 == 0
                        2 -> c % 3 == 0
                        3 -> (r + c) % 3 == 0
                        4 -> ((r / 2) + (c / 3)) % 2 == 0
                        5 -> ((r * c) % 2) + ((r * c) % 3) == 0
                        6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
                        7 -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
                        else -> false
                    }
                    if (invert) modules[r][c] = !modules[r][c]
                }
            }
        }
    }

    private fun drawFormatBits(mask: Int, size: Int, modules: Array<BooleanArray>) {
        // Error correction level L format indicator = 01
        val data = (0b01 shl 3) or mask
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun bit(pos: Int): Boolean = ((bits ushr pos) and 1) != 0

        // Copy 1 (top-left)
        modules[8][0] = bit(14)
        modules[8][1] = bit(13)
        modules[8][2] = bit(12)
        modules[8][3] = bit(11)
        modules[8][4] = bit(10)
        modules[8][5] = bit(9)
        modules[8][7] = bit(8)
        modules[8][8] = bit(7)
        modules[7][8] = bit(6)
        modules[5][8] = bit(5)
        modules[4][8] = bit(4)
        modules[3][8] = bit(3)
        modules[2][8] = bit(2)
        modules[1][8] = bit(1)
        modules[0][8] = bit(0)

        // Copy 2 (bottom-left & top-right)
        for (i in 0..6) {
            modules[size - 1 - i][8] = bit(14 - i)
        }
        for (i in 0..7) {
            modules[8][size - 8 + i] = bit(7 - i)
        }
    }

    private fun drawVersionBits(version: Int, size: Int, modules: Array<BooleanArray>) {
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            modules[a][b] = dark
            modules[b][a] = dark
        }
    }

    private fun computePenalty(modules: Array<BooleanArray>): Int {
        val size = modules.size
        var score = 0
        // Rule 1: adjacent modules in row/col of same color
        for (r in 0 until size) {
            var runColor = modules[r][0]
            var runLen = 1
            for (c in 1 until size) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        for (c in 0 until size) {
            var runColor = modules[0][c]
            var runLen = 1
            for (r in 1 until size) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        // Rule 2: 2x2 blocks of same color
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val color = modules[r][c]
                if (modules[r][c + 1] == color && modules[r + 1][c] == color && modules[r + 1][c + 1] == color) {
                    score += 3
                }
            }
        }
        // Rule 4: balance of dark modules
        var darkCount = 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (modules[r][c]) darkCount++
            }
        }
        val total = size * size
        val k = (abs(darkCount * 20 - total * 10) + total - 1) / total - 1
        score += k.coerceAtLeast(0) * 10
        return score
    }
}
