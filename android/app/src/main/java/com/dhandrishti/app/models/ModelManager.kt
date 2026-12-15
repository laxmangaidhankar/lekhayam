package com.dhandrishti.app.models

import android.content.Context
import android.util.Log
import com.dhandrishti.core.crypto.Hex
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

enum class ModelStatus { MISSING, PRESENT_UNVERIFIED, VERIFIED, CHECKSUM_MISMATCH }

data class ModelInfo(val path: String, val expectedSha256: String?, val file: File, val status: ModelStatus, val sizeBytes: Long)

/**
 * Model files live outside the APK in getExternalFilesDir(null)/models (spec §3.4) and are pushed with
 * tools/push_models.ps1. Expected SHA-256s come from tools/checksums.txt (copied into assets at build time).
 */
@Singleton
class ModelManager @Inject constructor(@ApplicationContext private val context: Context) {
    val root: File get() = File(context.getExternalFilesDir(null), "models")

    fun file(rel: String) = File(root, rel)

    private val expected: Map<String, String?> by lazy {
        runCatching { context.assets.open("models/checksums.txt").bufferedReader().readLines() }.getOrDefault(emptyList())
            .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line -> line.split(Regex("\\s+")).takeIf { it.size >= 2 }?.let { it[1] to it[0].takeIf { h -> h != "-" } } }
            .toMap()
    }

    /**
     * Create the model folders from the app itself, so they belong to the app. Folders made by `adb shell mkdir`
     * belong to the shell user, and on Android 11+ the app cannot read inside them even though the files are there.
     */
    fun ensureDirs() {
        listOf("asr/mr", "asr/hi", "vision", "llm").forEach { rel ->
            val d = File(root, rel)
            if (!d.isDirectory && !d.mkdirs()) Log.w(TAG, "cannot create $d")
        }
        if (!root.canRead()) Log.w(TAG, "models folder not readable by the app: $root (re-create it, see tools/push_models.ps1)")
    }

    fun exists(rel: String): Boolean = file(rel).let { it.isFile && it.length() > 0 }

    /** Quick check without hashing (used on the capture path). */
    fun available(vararg rel: String): Boolean = rel.all { exists(it) }

    /** Full check with SHA-256 (onboarding "Models" step). Hashing a 2.6 GB LLM takes a while; run off the main thread. */
    suspend fun inspect(): List<ModelInfo> = withContext(Dispatchers.IO) {
        expected.map { (rel, sha) ->
            val f = file(rel)
            val status = when {
                !f.isFile -> ModelStatus.MISSING
                sha == null -> ModelStatus.PRESENT_UNVERIFIED
                sha256(f) == sha.lowercase() -> ModelStatus.VERIFIED
                else -> ModelStatus.CHECKSUM_MISMATCH
            }
            ModelInfo(rel, sha, f, status, if (f.isFile) f.length() else 0)
        }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().buffered(1 shl 20).use { s ->
            val buf = ByteArray(1 shl 20)
            while (true) { val n = s.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return Hex.encode(md.digest())
    }

    companion object {
        private const val TAG = "ModelManager"
        const val VAD = "asr/silero_vad.onnx"
        fun asrDir(lang: String) = "asr/$lang"
        const val NOTES = "vision/inr_notes.tflite"
        const val NOTES_LABELS = "vision/labels.txt"
        const val SEVENSEG = "vision/sevenseg.tflite"
        const val LLM = "llm/gemma.litertlm"
    }
}
