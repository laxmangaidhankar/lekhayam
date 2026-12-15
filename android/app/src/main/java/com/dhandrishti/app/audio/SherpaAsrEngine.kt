package com.dhandrishti.app.audio

import android.util.Log
import com.dhandrishti.app.models.ModelManager
import com.dhandrishti.core.model.Lang
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * sherpa-onnx OfflineRecognizer (spec §7.6). Model folder files/models/asr/<mr|hi>/ holds either
 * a NeMo CTC export (model*.onnx + tokens.txt, e.g. IndicConformer) or a transducer (encoder/decoder/joiner + tokens.txt).
 */
@Singleton
class SherpaAsrEngine @Inject constructor(private val models: ModelManager) : AsrEngine {
    private var recognizer: OfflineRecognizer? = null
    private var loadedLang: Lang? = null

    override val available: Boolean get() = recognizer != null

    @Synchronized
    override fun load(lang: Lang): Boolean {
        if (loadedLang == lang && recognizer != null) return true
        release()
        val dir = models.file(ModelManager.asrDir(lang.name.lowercase()))
        val tokens = File(dir, "tokens.txt")
        if (!tokens.isFile) return false
        fun pick(prefix: String) = dir.listFiles()?.filter { it.name.startsWith(prefix) && it.name.endsWith(".onnx") }
            ?.minByOrNull { if (it.name.contains("int8")) 0 else 1 }?.absolutePath
        val encoder = pick("encoder")
        val modelConfig = if (encoder != null) {
            OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(encoder = encoder, decoder = pick("decoder") ?: return false, joiner = pick("joiner") ?: return false),
                tokens = tokens.absolutePath, numThreads = 2, provider = "cpu",
            )
        } else {
            OfflineModelConfig(nemo = OfflineNemoEncDecCtcModelConfig(model = pick("model") ?: return false), tokens = tokens.absolutePath, numThreads = 2, provider = "cpu")
        }
        return runCatching {
            recognizer = OfflineRecognizer(null, OfflineRecognizerConfig(featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80), modelConfig = modelConfig))
            loadedLang = lang
            true
        }.onFailure { Log.e("SherpaAsr", "load failed", it) }.getOrDefault(false)
    }

    @Synchronized
    override fun transcribe(samples: FloatArray, sampleRate: Int): AsrResult? {
        val r = recognizer ?: return null
        val t0 = System.nanoTime()
        val stream = r.createStream()
        return try {
            stream.acceptWaveform(samples, sampleRate)
            r.decode(stream)
            AsrResult(r.getResult(stream).text.trim(), (System.nanoTime() - t0) / 1_000_000, samples.size * 1000L / sampleRate)
        } finally { stream.release() }
    }

    @Synchronized
    override fun release() { recognizer?.release(); recognizer = null; loadedLang = null }
}
