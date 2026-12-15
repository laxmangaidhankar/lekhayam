package com.dhandrishti.app.ui.auth

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Strokes drawn with a finger. Coordinates are in the pad's own pixels. */
class SignatureState {
    val strokes: SnapshotStateList<SnapshotStateList<Offset>> = mutableStateListOf()
    var width = 1; var height = 1
    val isEmpty get() = strokes.sumOf { it.size } < 8
    fun clear() = strokes.clear()

    /** Black ink on a transparent background, cropped to the drawing. */
    fun toBitmap(): Bitmap? {
        if (isEmpty) return null
        val pts = strokes.flatten()
        val pad = 12f
        val minX = (pts.minOf { it.x } - pad).coerceAtLeast(0f); val minY = (pts.minOf { it.y } - pad).coerceAtLeast(0f)
        val maxX = (pts.maxOf { it.x } + pad).coerceAtMost(width.toFloat()); val maxY = (pts.maxOf { it.y } + pad).coerceAtMost(height.toFloat())
        val w = (maxX - minX).toInt().coerceAtLeast(1); val h = (maxY - minY).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK; style = android.graphics.Paint.Style.STROKE; strokeWidth = 6f
            strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
        }
        strokes.forEach { s ->
            val path = android.graphics.Path()
            s.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x - minX, o.y - minY) else path.lineTo(o.x - minX, o.y - minY) }
            c.drawPath(path, p)
        }
        return bmp
    }
}

@Composable
fun SignaturePad(state: SignatureState, modifier: Modifier = Modifier) {
    Canvas(
        modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, Color(0xFF111111), RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                state.width = size.width; state.height = size.height
                detectDragGestures(
                    onDragStart = { state.strokes.add(mutableStateListOf(it)) },
                    onDrag = { change, _ -> state.strokes.lastOrNull()?.add(change.position) },
                )
            },
    ) {
        state.strokes.forEach { s ->
            if (s.size < 2) return@forEach
            val path = Path().apply { moveTo(s[0].x, s[0].y); s.drop(1).forEach { lineTo(it.x, it.y) } }
            drawPath(path, Color.Black, style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
