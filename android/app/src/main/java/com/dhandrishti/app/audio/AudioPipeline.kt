package com.dhandrishti.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import com.dhandrishti.app.capture.CaptureCoordinator
import com.dhandrishti.app.capture.SignalBus
import com.dhandrishti.app.data.CustomerRepository
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.data.db.PriceDao
import com.dhandrishti.app.models.ModelManager
import com.dhandrishti.app.perf.PerfTracker
import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.speech.SpeechParser
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

enum class AudioState { OFF, NO_MODEL, LISTENING, ERROR }

data class Heard(val text: String, val tsMs: Long)

/**
 * AudioRecord 16 kHz mono → Silero VAD → offline ASR → SpeechParser → SignalBus (spec §7.6).
 * Audio is processed in memory and discarded. Transcripts go only to local_notes.
 */
@Singleton
class AudioPipeline @Inject constructor(
    private val models: ModelManager,
    private val asr: SherpaAsrEngine,
    private val bus: SignalBus,
    private val settings: SettingsRepository,
    private val customers: CustomerRepository,
    private val priceDao: PriceDao,
    private val coordinator: CaptureCoordinator,
    private val tts: TtsSpeaker,
    private val perf: PerfTracker,
) {
    private var job: Job? = null
    private var vad: Vad? = null
    val state = MutableStateFlow(AudioState.OFF)
    private val _lastHeard = MutableStateFlow<Heard?>(null)
    val lastHeard: StateFlow<Heard?> = _lastHeard

    fun hasModels(lang: Lang) = models.available(ModelManager.VAD, ModelManager.asrDir(lang.name.lowercase()) + "/tokens.txt")

    @SuppressLint("MissingPermission") // RECORD_AUDIO is requested before CaptureService starts
    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.Default) {
            val lang = settings.current().asrLang
            if (!hasModels(lang) || !asr.load(lang)) {
                Log.w(TAG, "no speech model for $lang: vad=${models.exists(ModelManager.VAD)} tokens=${models.exists(ModelManager.asrDir(lang.name.lowercase()) + "/tokens.txt")} root=${models.root}")
                state.value = AudioState.NO_MODEL; return@launch
            }
            val v = runCatching {
                Vad(null, VadModelConfig(
                    sileroVadModelConfig = SileroVadModelConfig(
                        model = models.file(ModelManager.VAD).absolutePath, threshold = 0.5f,
                        minSilenceDuration = 0.35f, minSpeechDuration = 0.3f, windowSize = WINDOW, maxSpeechDuration = 8f,
                    ),
                    sampleRate = RATE, numThreads = 1,
                ))
            }.getOrElse { Log.e(TAG, "VAD load failed", it); state.value = AudioState.ERROR; return@launch }
            vad = v
            val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE))
            if (rec.state != AudioRecord.STATE_INITIALIZED) { state.value = AudioState.ERROR; return@launch }
            rec.startRecording()
            state.value = AudioState.LISTENING
            val frame = ShortArray(FRAME) // 30 ms
            val pending = FloatArray(WINDOW * 4)
            var filled = 0
            try {
                while (isActive) {
                    val n = rec.read(frame, 0, frame.size)
                    if (n <= 0) continue
                    if (tts.speaking) { filled = 0; continue } // don't transcribe our own readback
                    for (i in 0 until n) pending[filled++] = frame[i] / 32768f
                    while (filled >= WINDOW) {
                        v.acceptWaveform(pending.copyOfRange(0, WINDOW))
                        System.arraycopy(pending, WINDOW, pending, 0, filled - WINDOW); filled -= WINDOW
                    }
                    while (!v.empty()) {
                        val seg = v.front().samples; v.pop()
                        handleSegment(seg, lang)
                    }
                }
            } finally {
                rec.stop(); rec.release(); v.release(); vad = null
                state.value = AudioState.OFF
            }
        }
    }

    private fun handleSegment(samples: FloatArray, lang: Lang) {
        val res = asr.transcribe(samples, RATE) ?: return
        perf.record("asr", res.decodeMs)
        if (res.audioMs > 0) perf.record("asr_rtf_x100", res.decodeMs * 100 / res.audioMs)
        if (res.text.isBlank()) return
        val now = System.currentTimeMillis()
        _lastHeard.value = Heard(res.text, now)
        runBlocking { emitParsed(res.text, lang, now) }
    }

    /** Also used by the demo injector's semi-live mode and by typed test input. */
    suspend fun emitParsed(text: String, lang: Lang, tsMs: Long) {
        val items = priceDao.all().flatMap { listOf(it.nameMr to it.itemCode, it.nameHi to it.itemCode) }.toMap()
        val parsed = SpeechParser.parse(text, lang, items)
        val customerId = parsed.nameCandidate?.let { customers.find(it)?.id }
        val signals = SpeechParser.toSignals(parsed, tsMs, customerId)
        if (signals.isNotEmpty()) coordinator.lastTranscript = text
        signals.forEach(bus::emit)
    }

    fun stop() { job?.cancel(); job = null }

    companion object {
        const val RATE = 16000
        const val FRAME = 480   // 30 ms
        const val WINDOW = 512  // Silero window
        private const val TAG = "AudioPipeline"
    }
}
