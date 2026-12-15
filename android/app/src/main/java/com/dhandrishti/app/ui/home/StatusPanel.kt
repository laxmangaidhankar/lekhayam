package com.dhandrishti.app.ui.home

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.audio.AudioPipeline
import com.dhandrishti.app.audio.AudioState
import com.dhandrishti.app.capture.CameraHost
import com.dhandrishti.app.capture.CameraState
import com.dhandrishti.app.capture.CaptureService
import com.dhandrishti.app.llm.LlmClient
import com.dhandrishti.app.models.ModelManager
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Amber
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.app.vision.NoteDetectorProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class InputStatus(
    val running: Boolean = false,
    val camera: CameraState = CameraState(),
    val audio: AudioState = AudioState.OFF,
    val upiAccess: Boolean = false,
    val notesModel: Boolean = false,
    val llm: String = "UNAVAILABLE",
)

/** What each capture input is doing right now, so the vendor (or tester) can see which part is alive. */
@HiltViewModel
class StatusViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    camera: CameraHost,
    audio: AudioPipeline,
    llm: LlmClient,
    private val models: ModelManager,
) : ViewModel() {
    private val polled = flow {
        while (true) {
            emit(Triple(
                context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context),
                models.exists(NoteDetectorProvider.MODEL),
                Unit,
            ))
            delay(2000)
        }
    }

    val status: StateFlow<InputStatus> = combine(CaptureService.isRunning, camera.state, audio.state, llm.backend, polled) { run, cam, au, be, p ->
        InputStatus(run, cam, au, p.first, p.second, be)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InputStatus())
}

@Composable
fun StatusPanel(vm: StatusViewModel = hiltViewModel()) {
    val s by vm.status.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.status_title), style = MaterialTheme.typography.titleSmall)
            val cam = s.camera
            Line(
                stringResource(R.string.status_camera),
                when {
                    !s.running || !cam.running -> stringResource(R.string.status_off)
                    else -> stringResource(R.string.status_camera_on, cam.fps, if (cam.motion) "✋" else "—",
                        cam.lastGrams?.let { "$it g" } ?: stringResource(R.string.status_no_weight))
                },
                if (s.running && cam.running) Leaf else Alarm,
            )
            Line(
                stringResource(R.string.status_mic),
                stringResource(when (s.audio) {
                    AudioState.LISTENING -> R.string.status_listening
                    AudioState.NO_MODEL -> R.string.status_no_speech_model
                    AudioState.ERROR -> R.string.status_error
                    AudioState.OFF -> R.string.status_off
                }),
                when (s.audio) { AudioState.LISTENING -> Leaf; AudioState.NO_MODEL -> Amber; else -> Alarm },
            )
            Line(
                stringResource(R.string.status_upi),
                stringResource(if (s.upiAccess) R.string.status_upi_on else R.string.status_upi_off),
                if (s.upiAccess) Leaf else Alarm,
                onClick = if (s.upiAccess) null else { { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } },
            )
            Line(stringResource(R.string.status_notes), stringResource(if (s.notesModel) R.string.status_ready else R.string.status_no_model),
                if (s.notesModel) Leaf else Amber)
            Line(stringResource(R.string.status_ai), if (s.llm == "UNAVAILABLE") stringResource(R.string.status_no_model) else s.llm,
                if (s.llm == "UNAVAILABLE") Amber else Leaf)
        }
    }
}

@Composable
private fun Line(label: String, value: String, color: Color, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text("● $value", color = color, style = MaterialTheme.typography.bodyMedium)
    }
}
