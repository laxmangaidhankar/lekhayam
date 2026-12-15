package com.dhandrishti.app.ui.home

import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.capture.CameraHost
import com.dhandrishti.app.data.NormRect
import com.dhandrishti.app.data.Settings
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.app.ui.theme.Saffron
import com.dhandrishti.app.ui.theme.Sky
import com.dhandrishti.app.vision.NoteHook
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class LiveCameraViewModel @Inject constructor(
    val camera: CameraHost,
    notes: NoteHook,
    settings: SettingsRepository,
) : ViewModel() {
    val state = camera.state
    val liveNotes = notes.liveNotes
    val settings = settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
}

/**
 * Live camera on the Live screen: the same 4:3 frame the analyser uses, with the scale box (blue, current
 * weight), the cash-area box (green; orange while hands move) and confirmed banknotes. View only.
 */
@Composable
fun LiveCameraCard(vm: LiveCameraViewModel = hiltViewModel()) {
    val cam by vm.state.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val notes by vm.liveNotes.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(Color.Black)) {
        if (!cam.running) {
            Text(stringResource(R.string.live_camera_off), color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp))
            return@Box
        }
        val view = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
        DisposableEffect(view) {
            vm.camera.setPreviewSurface(view.surfaceProvider)
            onDispose { vm.camera.setPreviewSurface(null) }
        }
        AndroidView({ view }, Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            box(s.scaleRoi, Sky)
            box(s.counterRoi, if (cam.motion) Saffron else Leaf)
            notes.forEach { n -> box(NormRect(n.box.left, n.box.top, n.box.right, n.box.bottom), Color.Yellow, 8f) }
        }
        val weight = cam.lastGrams?.let { if (it >= 1000) "%.3f kg".format(it / 1000.0) else "$it g" } ?: "—"
        Text(
            stringResource(R.string.live_scale_reads, weight),
            color = Color.White, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(Alignment.TopStart).background(Sky.copy(alpha = 0.8f)).padding(6.dp),
        )
        Text(
            stringResource(if (cam.active) R.string.live_active else R.string.live_idle, cam.fps) +
                (if (notes.isNotEmpty()) "  " + notes.joinToString(" ") { "₹${it.denom}" } else ""),
            color = Color.White, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.6f)).padding(6.dp),
        )
    }
}

private fun DrawScope.box(r: NormRect, c: Color, w: Float = 5f) = drawRect(
    c, Offset(r.left * size.width, r.top * size.height), Size((r.right - r.left) * size.width, (r.bottom - r.top) * size.height),
    style = Stroke(width = w),
)
