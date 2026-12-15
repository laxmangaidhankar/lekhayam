package com.dhandrishti.app.vision

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import com.dhandrishti.app.camera.Frames
import com.dhandrishti.app.data.NormRect
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.core.crypto.Hmac
import com.dhandrishti.core.vision.Box
import com.dhandrishti.core.vision.SerialText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Banknote serial reader (spec §7.5): high-resolution still → crop the note box (+10 %) → ML Kit OCR →
 * normalise → pattern → HMAC with the device salt. The raw serial never leaves this function.
 */
@Singleton
class SerialReader @Inject constructor(
    private val ocr: TextOcr,
    private val settings: SettingsRepository,
) {
    private val executor = Executors.newSingleThreadExecutor()

    /** Returns `serialHash` (32 hex) or null. [box] is normalised to the upright full frame. */
    suspend fun read(capture: ImageCapture, box: Box): String? {
        val still = takeStill(capture) ?: return null
        return readFrom(still, box)
    }

    suspend fun readFrom(frame: Bitmap, box: Box): String? = withContext(Dispatchers.Default) {
        val crop = Frames.crop(frame, NormRect(box.left, box.top, box.right, box.bottom), marginFrac = 0.10f)
        val tokens = ocr.recognize(crop)
        val serial = SerialText.extract(tokens.map { it.text })
            // Number panels are often printed rotated on the crop; try 90° turns.
            ?: listOf(90f, 270f).firstNotNullOfOrNull { deg -> SerialText.extract(ocr.recognize(rotate(crop, deg)).map { it.text }) }
            ?: return@withContext null
        Hmac.shortHash(settings.deviceSalt(), serial)
    }

    private suspend fun takeStill(capture: ImageCapture): Bitmap? = suspendCancellableCoroutine { cont ->
        capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bmp = try { Frames.upright(image) } finally { image.close() }
                cont.resume(bmp)
            }
            override fun onError(exception: ImageCaptureException) { cont.resume(null) }
        })
    }

    private fun rotate(b: Bitmap, deg: Float): Bitmap =
        Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(deg) }, true)
}
