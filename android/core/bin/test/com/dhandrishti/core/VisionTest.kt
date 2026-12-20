package com.dhandrishti.core

import com.dhandrishti.core.fusion.ScaleStable
import com.dhandrishti.core.fusion.ScaleZero
import com.dhandrishti.core.vision.DHash
import com.dhandrishti.core.vision.Luma
import com.dhandrishti.core.vision.MotionCalibrator
import com.dhandrishti.core.vision.MotionDetector
import com.dhandrishti.core.vision.OcrToken
import com.dhandrishti.core.vision.ScaleOcr
import com.dhandrishti.core.vision.ScaleStabilizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionTest {
    private fun flat(v: Int) = Luma(64, 48, IntArray(64 * 48) { v })

    @Test fun motion() {
        val m = MotionDetector(threshold = 12)
        assertEquals(0, m.update(flat(100)))
        assertFalse(m.isMotion(m.update(flat(102))))
        assertTrue(m.isMotion(m.update(flat(160))))
    }

    @Test fun calibration() {
        assertEquals(6, MotionCalibrator.threshold(listOf(1, 1, 1, 1)))
        assertTrue(MotionCalibrator.threshold(listOf(2, 8, 3, 9, 2, 7)) > 9)
    }

    @Test fun dhashStableAndSensitive() {
        val grad = Luma(64, 48, IntArray(64 * 48) { (it % 64) * 4 })
        val same = DHash.of(grad)
        assertEquals(16, same.length)
        assertEquals(0, DHash.hamming(same, DHash.of(grad)))
        val inv = Luma(64, 48, IntArray(64 * 48) { 255 - (it % 64) * 4 })
        assertTrue(DHash.hamming(same, DHash.of(inv)) > 40)
    }

    @Test fun scaleOcr() {
        assertEquals(1500L, ScaleOcr.pick(listOf(OcrToken("1.500", 900), OcrToken("kg", 100))))
        assertEquals(250L, ScaleOcr.pick(listOf(OcrToken("0.25", 500))))
        assertEquals(2000L, ScaleOcr.pick(listOf(OcrToken("12.3", 50), OcrToken("2.O", 800)))) // largest wins, O→0
        assertEquals(750L, ScaleOcr.pick(listOf(OcrToken("750", 300)), unitKg = false))
        assertNull(ScaleOcr.pick(listOf(OcrToken("TARE", 900))))
    }

    @Test fun stabilizer() {
        val s = ScaleStabilizer()
        assertTrue(s.onReading(0, 1500, true).isEmpty())
        assertTrue(s.onReading(300, 1502, true).isEmpty())
        val st = s.onReading(700, 1499, true).single() as ScaleStable
        assertEquals(1500L, st.grams)
        assertTrue("no repeat", s.onReading(900, 1500, false).isEmpty())
        assertTrue(s.onReading(1500, 0, false).isEmpty())
        assertTrue(s.onReading(2600, 0, false).single() is ScaleZero)
        assertTrue("zero only once", s.onReading(3600, 0, false).isEmpty())
    }

    @Test fun stabilizerNeedsSpan() {
        val s = ScaleStabilizer()
        s.onReading(0, 500, true); s.onReading(100, 500, true)
        assertTrue(s.onReading(200, 500, true).isEmpty())
        assertTrue(s.onReading(650, 500, true).single() is ScaleStable)
    }
}
