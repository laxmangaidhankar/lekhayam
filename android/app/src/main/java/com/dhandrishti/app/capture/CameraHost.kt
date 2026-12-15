package com.dhandrishti.app.capture

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.dhandrishti.app.camera.Frames
import com.dhandrishti.app.data.Settings
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.perf.CaptureRates
import com.dhandrishti.app.perf.PerfTracker
import com.dhandrishti.app.vision.MlKitScaleReader
import com.dhandrishti.core.fusion.MotionChange
import com.dhandrishti.core.fusion.SceneSnapshot
import com.dhandrishti.core.vision.DHash
import com.dhandrishti.core.vision.MotionDetector
import com.dhandrishti.core.vision.ScaleStabilizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

data class CameraState(val running: Boolean = false, val active: Boolean = false, val motion: Boolean = false, val mad: Int = 0, val lastGrams: Long? = null, val fps: Int = 0)

/** Per-frame hook for later stages (banknote detector, phase 8). Runs on the analysis thread. */
fun interface FrameHook { fun onFrame(frame: Bitmap, tsMs: Long, active: Boolean) }

/**
 * CameraX pipeline owned by CaptureService (spec §7.2): ImageAnalysis 640×480, KEEP_ONLY_LATEST.
 * IDLE analyses 1 fps for motion only; ACTIVE runs detectors at the governor's rate and returns to IDLE
 * after 3 s without motion with the scale at zero.
 */
@Singleton
class CameraHost @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bus: SignalBus,
    settingsRepo: SettingsRepository,
    private val scaleReader: MlKitScaleReader,
    private val rates: CaptureRates,
    private val perf: PerfTracker,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val executor = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    @Volatile private var settings = Settings()
    @Volatile var imageCapture: ImageCapture? = null
        private set
    val hooks = mutableListOf<FrameHook>()

    private val motion = MotionDetector()
    private val stabilizer = ScaleStabilizer()
    private var lastAnalyzed = 0L
    private var lastOcr = 0L
    private var lastMotionTs = 0L
    private var lastMotion = false
    private var scaleAtZero = true
    private var frames = 0
    private var fpsWindowStart = 0L

    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state

    init { scope.launch { settingsRepo.settings.collect { settings = it; motion.threshold = it.motionThreshold } } }

    /** Switch to ACTIVE now (demo panel: a simulated note should be analysed at the full rate). */
    fun wake() { lastMotionTs = System.currentTimeMillis(); _state.value = _state.value.copy(active = true) }

    /** On-screen preview for the Live screen. It shows what the analyser sees; nothing is recorded or stored. */
    private val preview = Preview.Builder().setResolutionSelector(
        ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build(),
    ).build()

    /** Attach (or detach with null) the Live screen's PreviewView. Main thread. */
    fun setPreviewSurface(provider: Preview.SurfaceProvider?) { preview.surfaceProvider = provider }

    fun start(owner: LifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val p = future.get()
            provider = p
            val selector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build()
            val analysis = ImageAnalysis.Builder().setResolutionSelector(selector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { image ->
                val now = System.currentTimeMillis()
                val interval = if (_state.value.active) 1000L / rates.current.value.detectorFps.coerceAtLeast(1) else 1000L
                if (now - lastAnalyzed < interval) { image.close(); return@setAnalyzer }
                lastAnalyzed = now
                val bmp = try { Frames.upright(image) } finally { image.close() }
                runCatching { analyze(bmp, now) }.onFailure { Log.w(TAG, "analysis failed", it) }
            }
            val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
            imageCapture = capture
            runCatching {
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, capture)
                _state.value = _state.value.copy(running = true)
            }.onFailure { Log.e(TAG, "bind failed", it) }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun analyze(frame: Bitmap, now: Long) {
        val counter = Frames.luma(Frames.crop(frame, settings.counterRoi)).downscale(64, 48)
        val mad = perf.time("motion") { motion.update(counter) }
        val moving = motion.isMotion(mad)
        if (moving != lastMotion) {
            bus.emit(MotionChange(now, moving))
            if (!moving) bus.emit(SceneSnapshot(now, DHash.of(counter))) // scene settled: fingerprint it
            lastMotion = moving
        }
        var active = _state.value.active
        if (moving) { active = true; lastMotionTs = now }

        var grams = _state.value.lastGrams
        if (active && now - lastOcr >= 1000L / rates.current.value.ocrFps.coerceAtLeast(1)) {
            lastOcr = now
            val reading = perf.time("ocr") { runBlocking { scaleReader.read(Frames.crop(frame, settings.scaleRoi)) } }
            grams = reading?.grams
            scaleAtZero = grams == null || grams == 0L
            stabilizer.onReading(now, grams, moving, reading?.confBp ?: 0).forEach(bus::emit)
        }
        hooks.forEach { it.onFrame(frame, now, active) }
        if (active && !moving && scaleAtZero && now - lastMotionTs > 3000) active = false

        frames++
        if (now - fpsWindowStart >= 1000) { _state.value = _state.value.copy(fps = frames); frames = 0; fpsWindowStart = now }
        _state.value = _state.value.copy(active = active, motion = moving, mad = mad, lastGrams = grams)
    }

    fun stop() {
        runCatching { provider?.unbindAll() }
        imageCapture = null
        motion.reset()
        _state.value = CameraState()
    }

    companion object { private const val TAG = "CameraHost" }
}
