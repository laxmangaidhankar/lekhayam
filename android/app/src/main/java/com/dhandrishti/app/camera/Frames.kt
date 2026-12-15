package com.dhandrishti.app.camera

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.dhandrishti.app.data.NormRect
import com.dhandrishti.core.vision.Luma

/** Frame helpers. Frames stay in memory and are dropped right after analysis (spec §16). */
object Frames {
    /** Upright bitmap of the analysis frame. */
    fun upright(image: ImageProxy): Bitmap {
        val bmp = image.toBitmap()
        val rot = image.imageInfo.rotationDegrees
        if (rot == 0) return bmp
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot.toFloat()) }, false)
    }

    fun crop(bmp: Bitmap, r: NormRect, marginFrac: Float = 0f): Bitmap {
        val mx = (r.right - r.left) * marginFrac; val my = (r.bottom - r.top) * marginFrac
        val l = ((r.left - mx).coerceIn(0f, 1f) * bmp.width).toInt()
        val t = ((r.top - my).coerceIn(0f, 1f) * bmp.height).toInt()
        val rr = ((r.right + mx).coerceIn(0f, 1f) * bmp.width).toInt()
        val b = ((r.bottom + my).coerceIn(0f, 1f) * bmp.height).toInt()
        return Bitmap.createBitmap(bmp, l, t, maxOf(1, rr - l), maxOf(1, b - t))
    }

    fun luma(bmp: Bitmap): Luma {
        val px = IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
        return Luma(bmp.width, bmp.height, IntArray(px.size) { val c = px[it]; (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000 })
    }
}
