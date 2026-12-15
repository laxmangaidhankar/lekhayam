package com.dhandrishti.app.vision

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.scale
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.core.vision.ScaleOcr
import javax.inject.Inject
import javax.inject.Singleton

data class ScaleReading(val grams: Long, val confBp: Int)

/** Reads the weight shown on the scale display ROI (spec §7.3). */
interface ScaleReader {
    suspend fun read(roiBitmap: Bitmap): ScaleReading?
}

/** Grayscale + contrast stretch (+ invert for light-on-dark LCDs) + ×2 upscale, then ML Kit OCR. */
@Singleton
class MlKitScaleReader @Inject constructor(
    private val ocr: TextOcr,
    private val settings: SettingsRepository,
) : ScaleReader {
    override suspend fun read(roiBitmap: Bitmap): ScaleReading? {
        val unitKg = settings.current().scaleUnitKg
        for (invert in listOf(false, true)) {
            val img = preprocess(roiBitmap, invert)
            ScaleOcr.pick(ocr.recognize(img), unitKg)?.let { return ScaleReading(it, if (invert) 8000 else 9000) }
        }
        return null
    }

    companion object {
        fun preprocess(src: Bitmap, invert: Boolean): Bitmap {
            val w = src.width; val h = src.height
            val px = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
            val g = IntArray(px.size) { val c = px[it]; (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000 }
            val sorted = g.sorted()
            val lo = sorted[sorted.size / 50]; val hi = sorted[sorted.size - 1 - sorted.size / 50]
            val range = maxOf(1, hi - lo)
            for (i in g.indices) {
                var v = ((g[i] - lo) * 255 / range).coerceIn(0, 255)
                if (invert) v = 255 - v
                px[i] = Color.rgb(v, v, v)
            }
            return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).scale(w * 2, h * 2)
        }
    }
}

/**
 * Fallback for seven-segment LCDs that ML Kit misreads (spec §7.3). Needs `vision/sevenseg.tflite`
 * (see tools/checksums.txt). The model is not trained yet, so this returns null and capture uses
 * [MlKitScaleReader]. It never invents a reading.
 */
@Singleton
class SevenSegScaleReader @Inject constructor(
    private val models: com.dhandrishti.app.models.ModelManager,
) : ScaleReader {
    val available: Boolean get() = models.exists(MODEL)
    override suspend fun read(roiBitmap: Bitmap): ScaleReading? = null
    companion object { const val MODEL = "vision/sevenseg.tflite" }
}
