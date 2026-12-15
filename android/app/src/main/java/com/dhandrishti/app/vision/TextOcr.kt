package com.dhandrishti.app.vision

import android.graphics.Bitmap
import com.dhandrishti.core.vision.OcrToken
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** On-device OCR (spec §3.1). Element-level tokens with their box area. */
interface TextOcr {
    suspend fun recognize(bitmap: Bitmap): List<OcrToken>
}

/** ML Kit Text Recognition v2, bundled Latin model: works offline, no download. */
@Singleton
class MlKitTextOcr @Inject constructor() : TextOcr {
    private val client by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    override suspend fun recognize(bitmap: Bitmap): List<OcrToken> = suspendCancellableCoroutine { cont ->
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                val tokens = text.textBlocks.flatMap { b -> b.lines.flatMap { l -> l.elements } }.map { e ->
                    val r = e.boundingBox
                    OcrToken(e.text, if (r == null) 0 else r.width() * r.height())
                } + text.textBlocks.flatMap { it.lines }.map { l ->
                    // Also offer whole lines: 7-segment digits are often split into separate elements.
                    val r = l.boundingBox
                    OcrToken(l.text.replace(" ", ""), if (r == null) 0 else r.width() * r.height())
                }
                cont.resume(tokens)
            }
            .addOnFailureListener { cont.resume(emptyList()) }
    }
}
