package com.dhandrishti.app.vision

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.models.ModelManager
import com.dhandrishti.core.vision.Box
import com.dhandrishti.core.vision.NoteDetection
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton

/** Banknote detector (spec §7.4). Boxes are normalised to the input bitmap. */
interface NoteDetector {
    val label: String
    fun detect(bitmap: Bitmap): List<NoteDetection>
}

/** MediaPipe ObjectDetector with our `inr_notes.tflite` (labels 10, 20, 50, 100, 200, 500). */
class MediaPipeNoteDetector(context: Context, model: java.io.File) : NoteDetector, AutoCloseable {
    override val label = "MediaPipe inr_notes"
    private val detector: ObjectDetector

    init {
        val buf = RandomAccessFile(model, "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()) }
        val opts = ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(buf).build())
            .setRunningMode(RunningMode.IMAGE)
            .setScoreThreshold(0.6f)
            .setMaxResults(6)
            .build()
        detector = ObjectDetector.createFromOptions(context, opts)
    }

    override fun detect(bitmap: Bitmap): List<NoteDetection> {
        val w = bitmap.width.toFloat(); val h = bitmap.height.toFloat()
        return detector.detect(BitmapImageBuilder(bitmap).build()).detections().mapNotNull { d ->
            val cat = d.categories().maxByOrNull { it.score() } ?: return@mapNotNull null
            val denom = cat.categoryName().filter { it.isDigit() }.toIntOrNull()?.takeIf { it in DENOMS } ?: return@mapNotNull null
            val b = d.boundingBox()
            NoteDetection(denom, Box(b.left / w, b.top / h, b.right / w, b.bottom / h), (cat.score() * 10000).toInt())
        }
    }

    override fun close() = detector.close()

    companion object { val DENOMS = setOf(10, 20, 50, 100, 200, 500) }
}

/**
 * DEMO MODE ONLY (CLAUDE.md: no fake AI results in normal mode). Reports a note the presenter asked for from the
 * demo panel for [HOLD_MS], centred in the cash area; `closeUp` makes it large for the serial gesture so the
 * real serial OCR runs on the real camera still. The UI labels it "Demo: simulated note detector".
 */
@Singleton
class FakeNoteDetector @Inject constructor() : NoteDetector {
    override val label = "Demo: simulated note detector"
    private data class Shown(val denom: Int, val closeUp: Boolean, val until: Long)
    @Volatile private var shown: Shown? = null

    fun show(denom: Int, closeUp: Boolean = false) { shown = Shown(denom, closeUp, System.currentTimeMillis() + HOLD_MS) }

    override fun detect(bitmap: Bitmap): List<NoteDetection> {
        val s = shown?.takeIf { System.currentTimeMillis() < it.until } ?: return emptyList()
        val box = if (s.closeUp) Box(0.05f, 0.1f, 0.95f, 0.9f) else Box(0.35f, 0.35f, 0.65f, 0.6f)
        return listOf(NoteDetection(s.denom, box, 9000))
    }

    companion object { const val HOLD_MS = 2000L }
}

/** Picks the detector: the real model if installed; the fake only in demo mode; otherwise none. */
@Singleton
class NoteDetectorProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val models: ModelManager,
    private val settings: SettingsRepository,
    private val fake: FakeNoteDetector,
) {
    @Volatile private var real: MediaPipeNoteDetector? = null
    @Volatile private var failed = false

    suspend fun current(): NoteDetector? {
        real?.let { return it }
        if (!failed && models.exists(MODEL)) {
            runCatching { MediaPipeNoteDetector(context, models.file(MODEL)) }
                .onSuccess { real = it; return it }
                .onFailure { failed = true; Log.e("NoteDetector", "model load failed", it) }
        }
        return if (settings.current().demoMode) fake else null
    }

    companion object { const val MODEL = "vision/inr_notes.tflite" }
}
