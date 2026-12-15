package com.dhandrishti.app.ui.calibrate

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.camera.Frames
import com.dhandrishti.app.capture.CaptureService
import com.dhandrishti.app.data.NormRect
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.app.ui.theme.Sky
import com.dhandrishti.app.vision.MlKitScaleReader
import com.dhandrishti.core.vision.MotionCalibrator
import com.dhandrishti.core.vision.MotionDetector
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import javax.inject.Inject

data class CalibUi(
    val scale: NormRect = NormRect.DEFAULT_SCALE,
    val counter: NormRect = NormRect.DEFAULT_COUNTER,
    val editing: Int = 0,
    val testResult: String? = null,
    val baselineRunning: Boolean = false,
    val threshold: Int? = null,
)

@HiltViewModel
class CalibrationViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val scaleReader: MlKitScaleReader,
) : ViewModel() {
    val ui = MutableStateFlow(CalibUi())
    @Volatile var latest: Bitmap? = null
    private val mads = ArrayList<Int>()
    private val detector = MotionDetector()

    init {
        viewModelScope.launch {
            val s = settings.current()
            ui.update { it.copy(scale = s.scaleRoi, counter = s.counterRoi, threshold = s.motionThreshold) }
        }
    }

    fun onFrame(bmp: Bitmap) {
        latest = bmp
        if (ui.value.baselineRunning) {
            val l = Frames.luma(Frames.crop(bmp, ui.value.counter)).downscale(64, 48)
            synchronized(mads) { mads += detector.update(l) }
        }
    }

    fun setRect(r: NormRect) = ui.update { if (it.editing == 0) it.copy(scale = r) else it.copy(counter = r) }
    fun select(i: Int) = ui.update { it.copy(editing = i) }

    fun testScale() = viewModelScope.launch {
        val bmp = latest ?: return@launch
        val r = scaleReader.read(Frames.crop(bmp, ui.value.scale))
        ui.update { it.copy(testResult = r?.let { g -> "${g.grams} g" } ?: "—") }
    }

    fun baseline() = viewModelScope.launch {
        synchronized(mads) { mads.clear() }; detector.reset()
        ui.update { it.copy(baselineRunning = true) }
        delay(4000)
        val t = MotionCalibrator.threshold(synchronized(mads) { mads.drop(1) })
        ui.update { it.copy(baselineRunning = false, threshold = t) }
    }

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val u = ui.value
        settings.update { it.copy(cameraReady = true, scaleRoi = u.scale, counterRoi = u.counter, motionThreshold = u.threshold ?: it.motionThreshold) }
        onDone()
    }
}

@Composable
fun CalibrationScreen(onDone: () -> Unit, vm: CalibrationViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    var hasCam by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCam = it }
    LaunchedEffect(Unit) { CaptureService.stop(ctx); if (!hasCam) launcher.launch(Manifest.permission.CAMERA) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.calib_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.calib_help), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(ui.editing == 0, { vm.select(0) }, label = { Text(stringResource(R.string.roi_scale)) })
            FilterChip(ui.editing == 1, { vm.select(1) }, label = { Text(stringResource(R.string.roi_counter)) })
        }
        if (hasCam) Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            CameraPreview(vm::onFrame)
            RoiOverlay(ui, vm::setRect)
        }
        BigOutlinedButton(stringResource(R.string.test_scale)) { vm.testScale() }
        ui.testResult?.let { Text(stringResource(R.string.scale_reads, it), style = MaterialTheme.typography.titleLarge) }
        BigOutlinedButton(if (ui.baselineRunning) stringResource(R.string.baseline_running) else stringResource(R.string.measure_baseline), enabled = !ui.baselineRunning) { vm.baseline() }
        ui.threshold?.let { Text(stringResource(R.string.motion_threshold, it), style = MaterialTheme.typography.bodySmall) }
        BigButton(stringResource(R.string.save)) { vm.save(onDone) }
    }
}

@Composable
private fun CameraPreview(onFrame: (Bitmap) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    DisposableEffect(owner) {
        val executor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            val p = future.get()
            val sel = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
            val preview = Preview.Builder().setResolutionSelector(sel).build().also { it.surfaceProvider = previewView.surfaceProvider }
            val analysis = ImageAnalysis.Builder().setResolutionSelector(sel).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            var last = 0L
            analysis.setAnalyzer(executor) { img ->
                val now = System.currentTimeMillis()
                if (now - last < 200) { img.close(); return@setAnalyzer }
                last = now
                val bmp = try { Frames.upright(img) } finally { img.close() }
                onFrame(bmp)
            }
            runCatching { p.unbindAll(); p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis) }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { runCatching { future.get().unbindAll() }; executor.shutdown() }
    }
    AndroidView({ previewView }, Modifier.fillMaxSize())
}

@Composable
private fun RoiOverlay(ui: CalibUi, onRect: (NormRect) -> Unit) {
    var start by remember { mutableStateOf<Offset?>(null) }
    Canvas(
        Modifier.fillMaxSize().pointerInput(ui.editing) {
            detectDragGestures(
                onDragStart = { start = it },
                onDrag = { change, _ ->
                    val s = start ?: return@detectDragGestures
                    val e = change.position
                    onRect(NormRect(
                        (minOf(s.x, e.x) / size.width).coerceIn(0f, 1f), (minOf(s.y, e.y) / size.height).coerceIn(0f, 1f),
                        (maxOf(s.x, e.x) / size.width).coerceIn(0f, 1f), (maxOf(s.y, e.y) / size.height).coerceIn(0f, 1f),
                    ))
                },
                onDragEnd = { start = null },
            )
        },
    ) {
        fun draw(r: NormRect, c: androidx.compose.ui.graphics.Color) = drawRect(
            c, Offset(r.left * size.width, r.top * size.height), Size((r.right - r.left) * size.width, (r.bottom - r.top) * size.height),
            style = Stroke(width = 6f),
        )
        draw(ui.scale, Sky); draw(ui.counter, Leaf)
    }
}
