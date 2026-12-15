package com.dhandrishti.app.receipt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.core.ledger.EffectiveSale
import com.dhandrishti.core.util.Money
import java.io.File

/** Receipt is ready: share it (WhatsApp, email, …) or print it. */
@Composable
fun ReceiptDialog(sale: EffectiveSale, file: File, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val title = stringResource(R.string.receipt_ready, sale.seq)
    val shareTitle = stringResource(R.string.share_receipt)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                sale.items.forEach { Text("• ${it.name ?: it.itemCode}" + (it.qty?.let { q -> " ($q)" } ?: "") + (it.amountPaise?.let { p -> "  " + Money.format(p) } ?: "")) }
                Text(stringResource(R.string.receipt_total) + ": " + Money.format(sale.amountPaise), style = MaterialTheme.typography.titleLarge)
                BigButton(shareTitle) { ReceiptPdf.share(ctx, file, shareTitle) }
                BigOutlinedButton(stringResource(R.string.print_receipt)) { ReceiptPdf.print(ctx, file, title) }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
