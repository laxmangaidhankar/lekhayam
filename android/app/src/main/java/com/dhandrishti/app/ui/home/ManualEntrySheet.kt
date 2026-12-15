package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.util.Money

enum class ManualKind(val type: EntryType, val mode: PaymentMode) {
    CASH(EntryType.SALE, PaymentMode.CASH),
    UPI(EntryType.SALE, PaymentMode.UPI),
    UDHAAR(EntryType.UDHAAR_GIVEN, PaymentMode.UDHAAR),
    REPAID(EntryType.UDHAAR_REPAID, PaymentMode.CASH),
}

/** Big numeric keypad for manual entries (spec §8.3). Amount typed in rupees, stored as paise. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntrySheet(
    initialPaise: Long? = null,
    onDismiss: () -> Unit,
    onSave: (ManualKind, Long, String?) -> Unit,
) {
    var digits by remember { mutableStateOf(initialPaise?.let { (it / 100).toString() } ?: "") }
    var kind by remember { mutableStateOf(ManualKind.CASH) }
    var customer by remember { mutableStateOf("") }
    val paise = Money.parseRupees(digits.ifEmpty { "0" }) ?: 0L
    val needsCustomer = kind == ManualKind.UDHAAR || kind == ManualKind.REPAID

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.manual_title), style = MaterialTheme.typography.titleLarge)
            Text(Money.format(paise), style = MaterialTheme.typography.displayLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ManualKind.entries.forEach { k ->
                    FilterChip(selected = kind == k, onClick = { kind = k }, label = {
                        Text(stringResource(when (k) {
                            ManualKind.CASH -> R.string.mode_cash
                            ManualKind.UPI -> R.string.mode_upi
                            ManualKind.UDHAAR -> R.string.type_udhaar_given
                            ManualKind.REPAID -> R.string.type_udhaar_repaid
                        }))
                    })
                }
            }
            if (needsCustomer) OutlinedTextField(customer, { customer = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.customer_name)) }, singleLine = true)
            val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫"))
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        FilledTonalButton(
                            onClick = {
                                digits = when (k) {
                                    "⌫" -> digits.dropLast(1)
                                    else -> (digits + k).takeIf { Money.parseRupees(it) != null || it.endsWith(".") && !it.dropLast(1).contains('.') } ?: digits
                                }
                            },
                            modifier = Modifier.weight(1f).height(64.dp),
                        ) { Text(k, style = MaterialTheme.typography.headlineMedium) }
                    }
                }
            }
            BigButton(stringResource(R.string.save), enabled = paise in 100..5_000_000 && (!needsCustomer || customer.isNotBlank())) {
                onSave(kind, paise, customer.takeIf { needsCustomer && it.isNotBlank() })
            }
        }
    }
}
