package com.dhandrishti.app.receipt

import android.content.Context
import com.dhandrishti.app.R
import com.dhandrishti.app.data.CustomerRepository
import com.dhandrishti.app.data.ProfileRepository
import com.dhandrishti.core.ledger.EffectiveSale
import com.dhandrishti.core.model.EntryType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Builds the receipt PDF for one record-book entry. */
@Singleton
class ReceiptService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profiles: ProfileRepository,
    private val customers: CustomerRepository,
) {
    suspend fun pdfFor(s: EffectiveSale): File = withContext(Dispatchers.IO) {
        val r = context.resources
        val title = r.getString(when (s.type) {
            EntryType.UDHAAR_GIVEN -> R.string.receipt_title_udhaar
            EntryType.UDHAAR_REPAID -> R.string.receipt_title_repaid
            else -> R.string.receipt_title_sale
        })
        val payment = r.getString(when (s.type) {
            EntryType.UDHAAR_GIVEN -> R.string.mode_udhaar
            else -> R.string.mode_cash
        })
        val lines = s.items.map { ReceiptData.Line(it.name ?: it.itemCode, it.qty ?: it.grams?.let { g -> "$g g" }, it.amountPaise) }
            .ifEmpty { listOf(ReceiptData.Line(r.getString(R.string.receipt_goods), null, s.amountPaise)) }
        val customer = s.customerId?.let { customers.get(it)?.displayName }
        val data = ReceiptData(s.seq, s.tsMs, title, payment, customer, lines, s.amountPaise)
        val labels = ReceiptLabels(
            r.getString(R.string.receipt_no), r.getString(R.string.receipt_date), r.getString(R.string.receipt_item),
            r.getString(R.string.receipt_qty), r.getString(R.string.amount), r.getString(R.string.receipt_total),
            r.getString(R.string.receipt_payment), r.getString(R.string.customer_name), r.getString(R.string.receipt_signature),
            r.getString(R.string.receipt_thanks),
        )
        ReceiptPdf.write(context, data, profiles.current(), profiles.signature(), labels)
    }
}
