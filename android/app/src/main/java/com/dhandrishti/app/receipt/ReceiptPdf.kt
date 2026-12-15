package com.dhandrishti.app.receipt

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.dhandrishti.app.data.Profile
import com.dhandrishti.core.util.Money
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Everything printed on one receipt. Amounts in paise. */
data class ReceiptData(
    val number: Long,
    val tsMs: Long,
    val title: String,
    val paymentLabel: String,
    val customer: String?,
    val lines: List<Line>,
    val totalPaise: Long,
) {
    data class Line(val name: String, val qty: String?, val amountPaise: Long?)
}

/** Labels in the vendor's language, passed in from string resources. */
data class ReceiptLabels(val receiptNo: String, val date: String, val item: String, val qty: String, val amount: String,
                         val total: String, val payment: String, val customer: String, val signature: String, val thanks: String)

/**
 * Draws a receipt as a one-page PDF, 80 mm wide (fits thermal printers and phone screens), height grows with
 * the number of items. Devanagari item names render with the system font.
 */
object ReceiptPdf {
    private const val W = 226 // 80 mm in PDF points
    private const val M = 12f

    fun write(context: Context, r: ReceiptData, profile: Profile, signature: Bitmap?, l: ReceiptLabels): File {
        val lineH = 16f
        val h = (250 + r.lines.size * lineH * 2 + (if (signature != null) 70 else 30) + (if (profile.address.isNotBlank()) 14 else 0)).toInt()
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W, h, 1).create())
        draw(page.canvas, r, profile, signature, l, lineH)
        doc.finishPage(page)
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val f = File(dir, "receipt_${r.number}.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    private fun draw(c: Canvas, r: ReceiptData, p: Profile, sig: Bitmap?, l: ReceiptLabels, lineH: Float) {
        val ink = Color.BLACK
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val center = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 8.5f; textAlign = Paint.Align.CENTER }
        val left = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 9f }
        val right = Paint(left).apply { textAlign = Paint.Align.RIGHT }
        val small = Paint(left).apply { textSize = 7.5f; color = Color.DKGRAY }
        val rule = Paint().apply { color = ink; strokeWidth = 0.6f }
        val cx = W / 2f
        var y = 24f

        c.drawText(p.storeName, cx, y, bold); y += 13f
        c.drawText(p.ownerName + "  ·  " + p.mobile, cx, y, center); y += 11f
        if (p.address.isNotBlank()) { c.drawText(p.address.take(48), cx, y, center); y += 11f }
        y += 4f; c.drawLine(M, y, W - M, y, rule); y += 13f

        c.drawText(r.title, cx, y, Paint(bold).apply { textSize = 10.5f }); y += 14f
        val date = DateTimeFormatter.ofPattern("dd-MM-yyyy  HH:mm").format(Instant.ofEpochMilli(r.tsMs).atZone(ZoneId.systemDefault()))
        c.drawText("${l.receiptNo}: ${r.number}", M, y, left); c.drawText(date, W - M, y, right); y += 12f
        r.customer?.let { c.drawText("${l.customer}: $it", M, y, left); y += 12f }
        y += 2f; c.drawLine(M, y, W - M, y, rule); y += 12f

        val headBold = Paint(left).apply { typeface = Typeface.DEFAULT_BOLD }
        val headRight = Paint(headBold).apply { textAlign = Paint.Align.RIGHT }
        c.drawText(l.item, M, y, headBold); c.drawText(l.amount, W - M, y, headRight); y += 4f
        c.drawLine(M, y, W - M, y, rule); y += 12f
        r.lines.forEachIndexed { i, line ->
            c.drawText("${i + 1}. ${line.name}".take(30), M, y, left)
            c.drawText(line.amountPaise?.let { Money.format(it) } ?: "", W - M, y, right)
            y += lineH * 0.75f
            line.qty?.let { c.drawText("    ${l.qty}: $it", M, y, small); y += lineH * 0.7f }
            y += 3f
        }
        c.drawLine(M, y, W - M, y, rule); y += 15f
        val totalPaint = Paint(left).apply { textSize = 12f; typeface = Typeface.DEFAULT_BOLD }
        c.drawText(l.total, M, y, totalPaint); c.drawText(Money.format(r.totalPaise), W - M, y, Paint(totalPaint).apply { textAlign = Paint.Align.RIGHT }); y += 14f
        c.drawText("${l.payment}: ${r.paymentLabel}", M, y, left); y += 18f

        if (sig != null) {
            val dst = RectF(W - M - 90f, y, W - M, y + 40f)
            c.drawBitmap(sig, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            y += 44f
        } else y += 10f
        c.drawLine(W - M - 90f, y, W - M, y, rule); y += 10f
        c.drawText(l.signature, W - M - 45f, y, Paint(small).apply { textAlign = Paint.Align.CENTER }); y += 18f
        c.drawText(l.thanks, cx, y, center)
    }

    fun share(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Hands the finished PDF to Android printing (any installed printer service, or "Save as PDF"). */
    fun print(context: Context, file: File, jobName: String) {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        pm.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, cancel: CancellationSignal?, cb: LayoutResultCallback, extras: Bundle?) {
                if (cancel?.isCanceled == true) { cb.onLayoutCancelled(); return }
                cb.onLayoutFinished(PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), true)
            }
            override fun onWrite(pages: Array<out PageRange>?, dest: ParcelFileDescriptor, cancel: CancellationSignal?, cb: WriteResultCallback) {
                runCatching {
                    file.inputStream().use { input -> ParcelFileDescriptor.AutoCloseOutputStream(dest).use { input.copyTo(it) } }
                }.onSuccess { cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }.onFailure { cb.onWriteFailed(it.message) }
            }
        }, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A6).build())
    }
}
