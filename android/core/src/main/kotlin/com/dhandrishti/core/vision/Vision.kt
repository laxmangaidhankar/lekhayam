package com.dhandrishti.core.vision

import com.dhandrishti.core.fusion.ScaleStable
import com.dhandrishti.core.fusion.ScaleZero
import com.dhandrishti.core.fusion.Signal
import kotlin.math.abs
import kotlin.math.sqrt

/** Grayscale image as 0..255 ints, row-major. */
class Luma(val w: Int, val h: Int, val px: IntArray) {
    init { require(px.size == w * h) }

    /** Box-filter downscale (spec §7.2: counter ROI → 64×48). */
    fun downscale(outW: Int, outH: Int): Luma {
        val out = IntArray(outW * outH)
        for (oy in 0 until outH) for (ox in 0 until outW) {
            val x0 = ox * w / outW; val x1 = maxOf(x0 + 1, (ox + 1) * w / outW)
            val y0 = oy * h / outH; val y1 = maxOf(y0 + 1, (oy + 1) * h / outH)
            var sum = 0L; var n = 0
            for (y in y0 until y1) for (x in x0 until x1) { sum += px[y * w + x]; n++ }
            out[oy * outW + ox] = (sum / n).toInt()
        }
        return Luma(outW, outH, out)
    }
}

/**
 * Mean-absolute-difference against an exponential running background (α = 0.05). motion = mad > threshold.
 * Pure; the app feeds it the 64×48 counter-ROI luma.
 */
class MotionDetector(var threshold: Int = 12, private val alpha: Double = 0.05) {
    private var bg: DoubleArray? = null

    /** Returns the MAD of this frame vs the background; updates the background. */
    fun update(frame: Luma): Int {
        val b = bg ?: DoubleArray(frame.px.size) { frame.px[it].toDouble() }.also { bg = it; return 0 }
        var sum = 0.0
        for (i in frame.px.indices) {
            sum += abs(frame.px[i] - b[i])
            b[i] += alpha * (frame.px[i] - b[i])
        }
        return (sum / frame.px.size).toInt()
    }

    fun isMotion(mad: Int) = mad > threshold
    fun reset() { bg = null }
}

/** Idle-scene calibration: threshold = mean + 4σ of idle MADs, at least 6 (spec §7.2). */
object MotionCalibrator {
    fun threshold(idleMads: List<Int>, minimum: Int = 6): Int {
        if (idleMads.isEmpty()) return 12
        val mean = idleMads.average()
        val sd = sqrt(idleMads.sumOf { (it - mean) * (it - mean) } / idleMads.size)
        return maxOf(minimum, (mean + 4 * sd).toInt() + 1)
    }
}

/** 64-bit difference hash of a 9×8 downscale, hex (spec §5.2 sceneHash). */
object DHash {
    fun of(img: Luma): String {
        val s = img.downscale(9, 8)
        var bits = 0UL
        for (y in 0 until 8) for (x in 0 until 8) {
            bits = bits shl 1
            if (s.px[y * 9 + x] < s.px[y * 9 + x + 1]) bits = bits or 1UL
        }
        return bits.toString(16).padStart(16, '0')
    }

    fun hamming(a: String, b: String): Int = (a.toULong(16) xor b.toULong(16)).countOneBits()
}

data class OcrToken(val text: String, val area: Int)

/** Picks the scale reading from OCR tokens (spec §7.3): numeric tokens only, largest area wins. */
object ScaleOcr {
    private val NUM = Regex("""^\d{1,3}([.,]\d{1,3})?$""")

    /** Returns grams. [unitKg]: display shows kg (default) → grams = value × 1000. */
    fun pick(tokens: List<OcrToken>, unitKg: Boolean = true): Long? {
        val t = tokens.map { it.copy(text = clean(it.text)) }.filter { NUM.matches(it.text) }.maxByOrNull { it.area } ?: return null
        val parts = t.text.replace(',', '.').split('.')
        val whole = parts[0].toLong()
        val frac = parts.getOrNull(1) ?: ""
        return if (unitKg) whole * 1000 + (frac.padEnd(3, '0').take(3).toLongOrNull() ?: 0) else whole
    }

    /** Common 7-segment OCR confusions. */
    private fun clean(s: String) = s.trim().replace('O', '0').replace('o', '0').replace('D', '0')
        .replace('l', '1').replace('I', '1').replace('S', '5').replace('B', '8').replace(" ", "")
}

/**
 * Emits ScaleStable when the same weight (±5 g) is read in ≥3 consecutive frames spanning ≥600 ms,
 * and ScaleZero when the reading is 0 (or unreadable with no motion) for ≥1 s after a stable weight (spec §7.3).
 */
class ScaleStabilizer(
    private val toleranceG: Long = 5,
    private val minFrames: Int = 3,
    private val minSpanMs: Long = 600,
    private val zeroHoldMs: Long = 1000,
) {
    private val run = ArrayList<Pair<Long, Long>>() // ts, grams
    private var lastEmitted: Long? = null
    private var zeroSince: Long? = null
    private var hadStable = false

    fun onReading(tsMs: Long, grams: Long?, motion: Boolean, confBp: Int = 9000): List<Signal> {
        val out = ArrayList<Signal>()
        val isZero = grams == 0L || (grams == null && !motion)
        if (isZero) {
            run.clear()
            if (hadStable) {
                val since = zeroSince ?: tsMs.also { zeroSince = it }
                if (tsMs - since >= zeroHoldMs) { out += ScaleZero(tsMs); hadStable = false; lastEmitted = null; zeroSince = null }
            }
            return out
        }
        zeroSince = null
        if (grams == null) return out
        if (run.isNotEmpty() && abs(run.last().second - grams) > toleranceG) run.clear()
        run += tsMs to grams
        if (run.size >= minFrames && run.last().first - run.first().first >= minSpanMs) {
            val median = run.map { it.second }.sorted()[run.size / 2]
            if (lastEmitted == null || abs(lastEmitted!! - median) > toleranceG) {
                out += ScaleStable(tsMs, median, confBp)
                lastEmitted = median
                hadStable = true
            }
        }
        return out
    }
}
