package com.dhandrishti.app.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.components.CardShape
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Paper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.dhandrishti.app.R
import com.dhandrishti.app.audio.AudioPipeline
import com.dhandrishti.app.audio.AudioState
import com.dhandrishti.app.capture.CaptureService
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Amber
import dagger.hilt.android.lifecycle.HiltViewModel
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

    /** Test tool (debug builds): typed text goes through the same parser as speech. */
    fun typed(text: String) = viewModelScope.launch { audio.emitParsed(text, settings.current().asrLang, System.currentTimeMillis()) }
}

private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

/**
 * The capture block on Home. Stopped: one big black "Start capturing" card. Running: the live camera,
 * a listening row with Stop, and the last thing the microphone heard.
 */
@Composable
fun CaptureControls(testTools: Boolean, autoStart: Boolean = false, vm: CaptureViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val running by vm.running.collectAsStateWithLifecycle()
    val audioState by vm.audioState.collectAsStateWithLifecycle()
    val heard by vm.lastHeard.collectAsStateWithLifecycle()
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.RECORD_AUDIO] == true) CaptureService.start(ctx, camera = res[Manifest.permission.CAMERA] == true)
    }
    val start = {
        val need = buildList {
            add(Manifest.permission.RECORD_AUDIO); add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (need.all { granted(ctx, it) }) CaptureService.start(ctx, camera = true) else perms.launch(need.toTypedArray())
    }
    LaunchedEffect(Unit) { if (autoStart && !running) start() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!running) {
            Row(
                Modifier.fillMaxWidth().clip(CardShape).background(Ink).clickable { start() }.padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.start_capture), color = Paper, style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.start_capture_help), color = Paper.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
                Box(Modifier.size(64.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Mic, stringResource(R.string.start_capture), Modifier.size(34.dp), tint = Ink)
                }
            }
        } else {
            Box(Modifier.fillMaxWidth().clip(CardShape)) { LiveCameraCard() }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (audioState == AudioState.NO_MODEL) Amber else Alarm))
                Text(stringResource(R.string.listening), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                BigOutlinedButton(stringResource(R.string.stop_capture), Modifier.width(150.dp)) { CaptureService.stop(ctx) }
            }
            if (audioState == AudioState.NO_MODEL) Text(stringResource(R.string.asr_model_missing), color = Amber, style = MaterialTheme.typography.bodySmall)
            heard?.let { Text("“${it.text}”", style = MaterialTheme.typography.headlineMedium) }
        }
        if (testTools && running) {
            var text by remember { mutableStateOf("") }
            SectionCard {
                Text(stringResource(R.string.type_utterance), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(text, { text = it }, Modifier.weight(1f), singleLine = true, shape = CardShape)
                    BigButton(stringResource(R.string.send), Modifier.weight(0.45f), enabled = text.isNotBlank()) { vm.typed(text); text = "" }
                }
            }
        }
    }
}
