package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.ItemLine
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.util.Money

/** Cash only for now (plus udhaar given / repaid in cash). */
enum class EntryKind(val type: EntryType, val mode: PaymentMode, val label: Int) {
    CASH(EntryType.SALE, PaymentMode.CASH, R.string.kind_cash_sale),
    UDHAAR(EntryType.UDHAAR_GIVEN, PaymentMode.UDHAAR, R.string.type_udhaar_given),
    REPAID(EntryType.UDHAAR_REPAID, PaymentMode.CASH, R.string.type_udhaar_repaid),
}

data class EntryInput(val kind: EntryKind, val totalPaise: Long, val customer: String?, val items: List<ItemLine>)

private class Row(name: String = "", qty: String = "", amount: String = "") {
    var name by mutableStateOf(name); var qty by mutableStateOf(qty); var amount by mutableStateOf(amount)
    val paise get() = Money.parseRupees(amount.ifBlank { "0" }) ?: 0L
}

/** "1200" or "12.50": no grouping, so it can be edited and parsed back. */
private fun plainRupees(p: Long) = if (p % 100 == 0L) (p / 100).toString() else "%d.%02d".format(p / 100, p % 100)

fun SaleDraft.toEntryKind() = when (type) { EntryType.UDHAAR_GIVEN -> EntryKind.UDHAAR; EntryType.UDHAAR_REPAID -> EntryKind.REPAID; else -> EntryKind.CASH }

/**
 * Add or correct an entry: kind, customer (for udhaar), item rows (name, quantity, amount) and the total.
 * With items the total is their sum; without items the total is typed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySheet(initial: SaleDraft? = null, onDismiss: () -> Unit, onSave: (EntryInput) -> Unit) {
    var kind by remember { mutableStateOf(initial?.toEntryKind() ?: EntryKind.CASH) }
    var customer by remember { mutableStateOf(initial?.customerName ?: "") }
    val rows = remember {
        mutableStateListOf<Row>().apply {
            initial?.items?.forEach { add(Row(it.name ?: it.itemCode, it.qty ?: "", it.amountPaise?.let { p -> plainRupees(p) } ?: "")) }
        }
    }
    var typedTotal by remember { mutableStateOf(initial?.takeIf { it.items.isEmpty() }?.amountPaise?.let { plainRupees(it) } ?: "") }
    val total = if (rows.isNotEmpty()) rows.sumOf { it.paise } else Money.parseRupees(typedTotal.ifBlank { "0" }) ?: 0L
    val needsCustomer = kind != EntryKind.CASH

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.manual_title), style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EntryKind.entries.forEach { k -> FilterChip(kind == k, { kind = k }, label = { Text(stringResource(k.label)) }) }
            }
            if (needsCustomer) OutlinedTextField(customer, { customer = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.customer_name) + " *") }, singleLine = true)

            Text(stringResource(R.string.items), style = MaterialTheme.typography.titleMedium)
            rows.forEachIndexed { i, r ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(r.name, { r.name = it }, Modifier.weight(1.4f), label = { Text(stringResource(R.string.receipt_item)) }, singleLine = true)
                    OutlinedTextField(r.qty, { r.qty = it }, Modifier.weight(0.9f), label = { Text(stringResource(R.string.receipt_qty)) }, singleLine = true)
                    OutlinedTextField(r.amount, { v -> r.amount = v.filter { it.isDigit() || it == '.' } }, Modifier.weight(1f),
                        label = { Text("₹") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    IconButton({ rows.removeAt(i) }) { Icon(Icons.Filled.Delete, stringResource(R.string.remove)) }
                }
            }
            BigOutlinedButton(stringResource(R.string.add_item)) { rows.add(Row()) }

            if (rows.isEmpty()) OutlinedTextField(typedTotal, { v -> typedTotal = v.filter { it.isDigit() || it == '.' } }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.receipt_total) + " (₹)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), textStyle = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.receipt_total) + ": " + Money.format(total), style = MaterialTheme.typography.headlineSmall)

            val itemsOk = rows.all { it.name.isNotBlank() && it.paise > 0 }
            BigButton(stringResource(R.string.save), enabled = total in 100..5_000_000 && itemsOk && (!needsCustomer || customer.isNotBlank())) {
                val items = rows.map { ItemLine(itemCode = it.name.trim().uppercase().replace(' ', '_'), name = it.name.trim(), qty = it.qty.trim().ifBlank { null }, amountPaise = it.paise) }
                onSave(EntryInput(kind, total, customer.trim().takeIf { needsCustomer && it.isNotBlank() }, items))
            }
        }
    }
}
