package com.dhandrishti.app.vision

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.dhandrishti.app.R
import com.dhandrishti.app.camera.Frames
import com.dhandrishti.app.capture.CameraHost
import com.dhandrishti.app.capture.CaptureCoordinator
import com.dhandrishti.app.capture.FrameHook
import com.dhandrishti.app.capture.SignalBus
import com.dhandrishti.app.data.Settings
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.data.db.SerialSeenDao
import com.dhandrishti.app.perf.PerfTracker
import com.dhandrishti.core.fusion.NoteSeen
import com.dhandrishti.core.plausibility.ReplayDetector
import com.dhandrishti.core.vision.NoteTracker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Banknote path on the camera frames (spec §7.4–7.5): detector on the cash-area crop → [NoteTracker] →
 * `NoteSeen`; on the close-up gesture, a still is read for the serial and the same track is re-sent with its
 * `serialHash`. A hash already received in the last 24 h shows a notice (the flag itself is computed from the ledger).
 */
@Singleton
class NoteHook @Inject constructor(
    @ApplicationContext private val context: Context,
    private val camera: CameraHost,
    private val provider: NoteDetectorProvider,
    private val serials: SerialReader,
    private val serialSeen: SerialSeenDao,
    private val bus: SignalBus,
    private val coordinator: CaptureCoordinator,
    private val perf: PerfTracker,
    settingsRepo: SettingsRepository,
) : FrameHook {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tracker = NoteTracker()
    @Volatile private var settings = Settings()
    @Volatile var detectorLabel: String? = null
        private set
    private var serialBusy = false

    /** Confirmed note tracks on the last analysed frame, for the live overlay. */
    data class LiveNote(val denom: Int, val box: com.dhandrishti.core.vision.Box)
    val liveNotes = kotlinx.coroutines.flow.MutableStateFlow<List<LiveNote>>(emptyList())

    init { scope.launch { settingsRepo.settings.collect { settings = it } } }

    fun attach() { if (this !in camera.hooks) camera.hooks += this }
    fun detach() { camera.hooks -= this; tracker.reset(); liveNotes.value = emptyList() }

    override fun onFrame(frame: Bitmap, tsMs: Long, active: Boolean) {
        if (!active) return
        val detector = runBlocking { provider.current() } ?: return
        detectorLabel = detector.label
        val roi = settings.counterRoi
        val dets = perf.time("notes") { detector.detect(Frames.crop(frame, roi)) }
            .map { it.copy(box = it.box.inside(roi.left, roi.top, roi.right, roi.bottom)) }
        val u = tracker.update(tsMs, dets)
        liveNotes.value = tracker.active.filter { it.confirmed && it.lastTs == tsMs }.map { LiveNote(it.denom, it.box) }
        u.seen.forEach(bus::emit)
        u.closeUps.firstOrNull()?.let { c -> if (!serialBusy) readSerial(c, frame, tsMs) }
    }

    private fun readSerial(c: NoteTracker.CloseUp, frame: Bitmap, tsMs: Long) {
        serialBusy = true
        scope.launch {
            try {
                val t0 = System.nanoTime()
                val hash = camera.imageCapture?.let { serials.read(it, c.box) } ?: serials.readFrom(frame, c.box)
                perf.record("serial", (System.nanoTime() - t0) / 1_000_000)
                if (hash == null) return@launch
                bus.emit(NoteSeen(System.currentTimeMillis(), c.denom, c.trackId, 9000, hash))
                val prev = serialSeen.get(hash)
                if (prev != null && tsMs - prev.lastTsMs in 0..ReplayDetector.WINDOW_MS) {
                    coordinator.notice(context.getString(R.string.note_seen_before, c.denom))
                }
            } catch (e: Exception) {
                Log.w("NoteHook", "serial read failed", e)
            } finally { serialBusy = false }
        }
    }
}
