package com.dhandrishti.app.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.BuildConfig
import com.dhandrishti.app.R
import com.dhandrishti.app.audio.AudioPipeline
import com.dhandrishti.app.audio.AudioState
import com.dhandrishti.app.capture.CaptureService
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.Pill
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Leaf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CaptureViewModel @Inject constructor(
    private val audio: AudioPipeline,
    private val settings: SettingsRepository,
) : ViewModel() {
    val running = CaptureService.isRunning
    val audioState = audio.state
    val lastHeard = audio.lastHeard
    val demoTools = settings.settings.map { BuildConfig.DEBUG || it.demoMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BuildConfig.DEBUG)

    /** Typed text goes through the real parser (debug/demo tool, labelled in the UI). */
    fun typed(text: String) = viewModelScope.launch { audio.emitParsed(text, settings.current().asrLang, System.currentTimeMillis()) }
}

private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

@Composable
fun CaptureControls(vm: CaptureViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val running by vm.running.collectAsStateWithLifecycle()
    val audioState by vm.audioState.collectAsStateWithLifecycle()
    val heard by vm.lastHeard.collectAsStateWithLifecycle()
    val demoTools by vm.demoTools.collectAsStateWithLifecycle()
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.RECORD_AUDIO] == true) CaptureService.start(ctx, camera = res[Manifest.permission.CAMERA] == true)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Pill(stringResource(if (running) R.string.listening else R.string.paused), if (running) Leaf else Alarm)
        BigButton(stringResource(if (running) R.string.stop_capture else R.string.start_capture), Modifier.weight(1f)) {
            if (running) CaptureService.stop(ctx)
            else {
                val need = listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA, Manifest.permission.POST_NOTIFICATIONS)
                if (need.all { granted(ctx, it) }) CaptureService.start(ctx, camera = true) else perms.launch(need.toTypedArray())
            }
        }
    }
    LiveCameraCard()
    StatusPanel()
    if (running && audioState == AudioState.NO_MODEL) Text(stringResource(R.string.asr_model_missing), color = Alarm, style = MaterialTheme.typography.bodySmall)
    heard?.let { Text(stringResource(R.string.heard, it.text), style = MaterialTheme.typography.bodyMedium) }
    if (demoTools) {
        var text by remember { mutableStateOf("") }
        SectionCard {
            Text(stringResource(R.string.type_utterance), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it }, Modifier.weight(1f), singleLine = true)
                BigButton(stringResource(R.string.send), Modifier.weight(0.4f), enabled = text.isNotBlank()) { vm.typed(text); text = "" }
            }
        }
    }
}
