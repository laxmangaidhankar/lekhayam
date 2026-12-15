package com.dhandrishti.core

import com.dhandrishti.core.fusion.FusionEngine
import com.dhandrishti.core.fusion.NoteSeen
import com.dhandrishti.core.fusion.Resolution
import com.dhandrishti.core.fusion.SpeechAmount
import com.dhandrishti.core.vision.Box
import com.dhandrishti.core.vision.NoteDetection
import com.dhandrishti.core.vision.NoteTracker
import com.dhandrishti.core.vision.SerialText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesTest {
    private val small = Box(0.40f, 0.50f, 0.60f, 0.60f)
    private fun det(denom: Int, b: Box = small, s: Int = 8000) = NoteDetection(denom, b, s)

    @Test fun iou() {
        assertEquals(1f, small.iou(small), 1e-6f)
        assertEquals(0f, small.iou(Box(0f, 0f, 0.1f, 0.1f)), 1e-6f)
        assertEquals(1f / 3f, Box(0f, 0f, 2f, 1f).iou(Box(1f, 0f, 3f, 1f)), 1e-6f)
    }

    @Test fun trackConfirmsAfterThreeHitsOver400ms() {
        val t = NoteTracker()
        assertTrue(t.update(0, listOf(det(100))).seen.isEmpty())
        assertTrue(t.update(200, listOf(det(100))).seen.isEmpty())
        val u = t.update(400, listOf(det(100)))
        assertEquals(1, u.seen.size)
        assertEquals(100, u.seen[0].denom)
        assertTrue("counted once", t.update(600, listOf(det(100))).seen.isEmpty())
    }

    @Test fun threeFastHitsAreNotEnough() {
        val t = NoteTracker()
        t.update(0, listOf(det(50))); t.update(100, listOf(det(50)))
        assertTrue(t.update(200, listOf(det(50))).seen.isEmpty())
        assertEquals(1, t.update(400, listOf(det(50))).seen.size)
    }

    @Test fun denominationIsMajorityVote() {
        val t = NoteTracker()
        t.update(0, listOf(det(200))); t.update(200, listOf(det(500))); t.update(300, listOf(det(500)))
        assertEquals(500, t.update(450, listOf(det(500))).seen.single().denom)
    }

    @Test fun twoNotesGetTwoTracks() {
        val t = NoteTracker()
        val a = Box(0.1f, 0.1f, 0.3f, 0.2f); val b = Box(0.6f, 0.6f, 0.8f, 0.7f)
        var seen = emptyList<NoteSeen>()
        for (ts in listOf(0L, 200, 400)) seen = seen + t.update(ts, listOf(det(100, a), det(20, b))).seen
        assertEquals(setOf(100, 20), seen.map { it.denom }.toSet())
        assertEquals(2, seen.map { it.trackId }.distinct().size)
    }

    @Test fun trackExpiresAndANewOneStarts() {
        val t = NoteTracker()
        for (ts in listOf(0L, 200, 400)) t.update(ts, listOf(det(100)))
        val later = (2000L..2400L step 200).flatMap { t.update(it, listOf(det(100))).seen }
        assertEquals(1, later.size)
    }

    @Test fun closeUpFiresOnceWhenBigAndStill() {
        val t = NoteTracker()
        val big = Box(0.2f, 0.3f, 0.7f, 0.6f)
        val ups = (0L..1400L step 100).flatMap { t.update(it, listOf(det(100, big))).closeUps }
        assertEquals(1, ups.size)
    }

    @Test fun noCloseUpForSmallNotes() {
        val t = NoteTracker()
        assertTrue((0L..2000L step 100).flatMap { t.update(it, listOf(det(100))).closeUps }.isEmpty())
    }

    @Test fun serialNormalisation() {
        assertEquals("9AB123456", SerialText.extract(listOf("9AB 123456")))
        assertEquals("9AB123456", SerialText.extract(listOf("noise", "9A8 I23456"))) // 8→B in a letter slot, I→1 in a digit slot
        assertEquals("0PQ000105", SerialText.extract(listOf("OPQ OOO1O5")))
        assertEquals("4CD765432", SerialText.extract(listOf("RESERVE BANK", "4CD", "765432")))
        assertNull(SerialText.extract(listOf("RESERVE BANK OF INDIA", "100")))
        assertNull(SerialText.normalise("155123456"))
        assertNull(SerialText.extract(listOf("Ph 9876543210")))
        assertEquals("1ZB123456", SerialText.normalise("12B123456"))
    }

    @Test fun lateSerialHashIsKeptByFusion() {
        val r = FusionEngine.resolve(listOf(
            SpeechAmount(0, 10000), NoteSeen(100, 100, trackId = 5), NoteSeen(900, 100, trackId = 5, serialHash = "abc"),
        )) as Resolution.Resolved
        assertEquals(1, r.draft.evidence.notes.size)
        assertEquals("abc", r.draft.evidence.notes[0].serialHash)
    }
}
