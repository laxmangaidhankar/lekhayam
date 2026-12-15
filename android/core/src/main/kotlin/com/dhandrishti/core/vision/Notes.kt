package com.dhandrishti.core.vision

import com.dhandrishti.core.fusion.NoteSeen

/** Axis-aligned box in normalised full-frame coordinates (0..1). */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val area get() = maxOf(0f, width) * maxOf(0f, height)
    fun iou(o: Box): Float {
        val iw = minOf(right, o.right) - maxOf(left, o.left)
        val ih = minOf(bottom, o.bottom) - maxOf(top, o.top)
        if (iw <= 0f || ih <= 0f) return 0f
        val inter = iw * ih
        return inter / (area + o.area - inter)
    }
    /** Map a box given relative to [roi] into the full frame. */
    fun inside(roiLeft: Float, roiTop: Float, roiRight: Float, roiBottom: Float): Box {
        val w = roiRight - roiLeft; val h = roiBottom - roiTop
        return Box(roiLeft + left * w, roiTop + top * h, roiLeft + right * w, roiTop + bottom * h)
    }
}

/** One detector output: denomination in rupees (10, 20, 50, 100, 200, 500). */
data class NoteDetection(val denom: Int, val box: Box, val scoreBp: Int)

/**
 * IoU tracker for banknote detections (spec §7.4). A track is confirmed after ≥[minHits] detections spanning
 * ≥[minSpanMs]; it then yields exactly one [NoteSeen]. The denomination is the majority vote of the track.
 * A confirmed track whose box is ≥[closeUpWidth] of the frame width and stays put for [closeUpMs] yields a
 * close-up event once (spec §7.5 "show the note to the phone" gesture).
 */
class NoteTracker(
    private val iouMin: Float = 0.4f,
    private val minHits: Int = 3,
    private val minSpanMs: Long = 400,
    private val expireMs: Long = 1000,
    private val closeUpWidth: Float = 0.35f,
    private val closeUpMs: Long = 500,
    private val closeUpIou: Float = 0.6f,
) {
    class Track(val id: Long, var box: Box, val firstTs: Long) {
        var lastTs = firstTs
        var hits = 1
        val votes = HashMap<Int, Int>()
        var scoreSum = 0L
        var confirmed = false
        var closeUpSince: Long? = null
        var closeUpBox: Box? = null
        var closeUpFired = false
        val denom get() = votes.maxByOrNull { it.value }!!.key
    }

    data class CloseUp(val trackId: Long, val denom: Int, val box: Box)
    data class Update(val seen: List<NoteSeen>, val closeUps: List<CloseUp>)

    private var nextId = 1L
    private val tracks = ArrayList<Track>()
    val active: List<Track> get() = tracks

    fun update(tsMs: Long, detections: List<NoteDetection>): Update {
        tracks.removeAll { tsMs - it.lastTs > expireMs }
        val seen = ArrayList<NoteSeen>()
        val closeUps = ArrayList<CloseUp>()
        val free = tracks.toMutableSet()
        for (d in detections.sortedByDescending { it.scoreBp }) {
            val t = free.maxByOrNull { it.box.iou(d.box) }?.takeIf { it.box.iou(d.box) > iouMin }
            val track = if (t != null) {
                free -= t
                t.box = d.box; t.lastTs = tsMs; t.hits++; t
            } else Track(nextId++, d.box, tsMs).also { tracks += it }
            track.votes.merge(d.denom, 1, Int::plus)
            track.scoreSum += d.scoreBp

            if (!track.confirmed && track.hits >= minHits && tsMs - track.firstTs >= minSpanMs) {
                track.confirmed = true
                seen += NoteSeen(tsMs, track.denom, track.id, (track.scoreSum / track.hits).toInt())
            }
            if (track.confirmed && !track.closeUpFired) {
                val big = d.box.width >= closeUpWidth
                val anchor = track.closeUpBox
                if (!big) { track.closeUpSince = null; track.closeUpBox = null }
                else if (anchor == null || anchor.iou(d.box) < closeUpIou) { track.closeUpSince = tsMs; track.closeUpBox = d.box }
                else if (tsMs - track.closeUpSince!! >= closeUpMs) {
                    track.closeUpFired = true
                    closeUps += CloseUp(track.id, track.denom, d.box)
                }
            }
        }
        return Update(seen, closeUps)
    }

    fun reset() { tracks.clear() }
}

/** Indian banknote number panel (spec §7.5): one digit, two letters, six digits, e.g. "9AB123456". */
object SerialText {
    val PATTERN = Regex("^[0-9][A-Z]{2}[0-9]{6}$")
    private val toDigit = mapOf('O' to '0', 'Q' to '0', 'D' to '0', 'I' to '1', 'L' to '1', 'Z' to '2', 'S' to '5', 'B' to '8', 'G' to '6')
    private val toLetter = mapOf('0' to 'O', '1' to 'I', '5' to 'S', '8' to 'B', '2' to 'Z', '6' to 'G')

    /** Uppercase, drop everything that is not A–Z / 0–9. */
    fun clean(s: String): String = s.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    /** Fix OCR confusions by position, then check the pattern. */
    fun normalise(candidate: String): String? {
        if (candidate.length != 9) return null
        // At least one letter slot must already be a letter, so plain digit runs are not turned into serials.
        if (!candidate[1].isLetter() && !candidate[2].isLetter()) return null
        val out = CharArray(9) { i ->
            val c = candidate[i]
            if (i == 1 || i == 2) toLetter[c] ?: c else toDigit[c] ?: c
        }
        return String(out).takeIf { PATTERN.matches(it) }
    }

    /**
     * Find a serial in OCR lines. Each line and each pair of adjacent lines is cleaned and scanned with a
     * 9-character window. Returns the first match.
     */
    fun extract(lines: List<String>): String? {
        val cleaned = lines.map(::clean).filter { it.isNotEmpty() }
        val candidates = cleaned + cleaned.zipWithNext { a, b -> a + b }
        for (c in candidates) for (i in 0..c.length - 9) normalise(c.substring(i, i + 9))?.let { return it }
        return null
    }
}
