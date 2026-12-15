package com.dhandrishti.app.vision

import android.graphics.Bitmap
import com.dhandrishti.app.camera.Frames
import com.dhandrishti.app.capture.CameraHost
import com.dhandrishti.app.capture.FrameHook
import com.dhandrishti.app.capture.SignalBus
import com.dhandrishti.app.data.Settings
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.perf.PerfTracker
import com.dhandrishti.core.vision.Box
import com.dhandrishti.core.vision.NoteTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/** Banknotes on the camera frames: detector on the cash-area crop → [NoteTracker] → `NoteSeen` signals. */
@Singleton
class NoteHook @Inject constructor(
    private val camera: CameraHost,
    private val provider: NoteDetectorProvider,
    private val bus: SignalBus,
    private val perf: PerfTracker,
    settingsRepo: SettingsRepository,
) : FrameHook {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tracker = NoteTracker()
    @Volatile private var settings = Settings()

    data class LiveNote(val denom: Int, val box: Box)
    /** Confirmed notes on the last analysed frame, for the live overlay. */
    val liveNotes = MutableStateFlow<List<LiveNote>>(emptyList())

    init { scope.launch { settingsRepo.settings.collect { settings = it } } }

    fun attach() { if (this !in camera.hooks) camera.hooks += this }
    fun detach() { camera.hooks -= this; tracker.reset(); liveNotes.value = emptyList() }

    override fun onFrame(frame: Bitmap, tsMs: Long, active: Boolean) {
        if (!active) return
        val detector = runBlocking { provider.current() } ?: return
        val roi = settings.counterRoi
        val dets = perf.time("notes") { detector.detect(Frames.crop(frame, roi)) }
            .map { it.copy(box = it.box.inside(roi.left, roi.top, roi.right, roi.bottom)) }
        val u = tracker.update(tsMs, dets)
        liveNotes.value = tracker.active.filter { it.confirmed && it.lastTs == tsMs }.map { LiveNote(it.denom, it.box) }
        u.seen.forEach(bus::emit)
    }
}
