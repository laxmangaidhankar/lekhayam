package com.dhandrishti.app.ui.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.data.EntryWriter
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.app.receipt.ReceiptDialog
import com.dhandrishti.app.receipt.ReceiptService
import com.dhandrishti.app.ui.home.EntryRow
import com.dhandrishti.app.ui.home.ReceiptReady
import com.dhandrishti.core.ledger.EffectiveSale
import com.dhandrishti.core.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class RecordsViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val writer: EntryWriter,
    private val receipts: ReceiptService,
) : ViewModel() {
    /** Newest first, grouped by day. Cancelled entries are left out (their CORRECTION stays in the book). */
    val days = ledger.entries.map { list -> ledger.view(list).sales.sortedByDescending { it.seq }.groupBy { it.day } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _receipt = MutableStateFlow<ReceiptReady?>(null)
    val receipt = _receipt.asStateFlow()
    fun makeReceipt(s: EffectiveSale) = viewModelScope.launch { _receipt.value = ReceiptReady(s, receipts.pdfFor(s)) }
    fun closeReceipt() { _receipt.value = null }
    fun cancel(s: EffectiveSale) = viewModelScope.launch { writer.void(s.seq, "cancelled by vendor") }
}

private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")

@Composable
fun LedgerScreen(vm: RecordsViewModel = hiltViewModel()) {
    val days by vm.days.collectAsStateWithLifecycle()
    val receipt by vm.receipt.collectAsStateWithLifecycle()
    var toCancel by remember { mutableStateOf<EffectiveSale?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.records_title), style = MaterialTheme.typography.headlineMedium) }
        if (days.isEmpty()) item { Text(stringResource(R.string.no_entries_yet)) }
        days.forEach { (day, sales) ->
            item {
                val cash = sales.sumOf { it.cashPaise }
                Text((if (day == LocalDate.now()) stringResource(R.string.today) else dayFmt.format(day)) + " · " + Money.format(cash),
                    style = MaterialTheme.typography.titleMedium)
            }
            items(sales, key = { it.seq }) { s ->
                EntryRow(s, onReceipt = { vm.makeReceipt(s) }) {
                    TextButton({ toCancel = s }) { Text(stringResource(R.string.cancel_entry)) }
                }
            }
        }
    }
    toCancel?.let { s ->
        AlertDialog(
            onDismissRequest = { toCancel = null },
            title = { Text(stringResource(R.string.cancel_entry_q, s.seq, Money.format(s.amountPaise))) },
            text = { Text(stringResource(R.string.cancel_entry_help)) },
            confirmButton = { TextButton({ vm.cancel(s); toCancel = null }) { Text(stringResource(R.string.cancel_entry)) } },
            dismissButton = { TextButton({ toCancel = null }) { Text(stringResource(R.string.close)) } },
        )
    }
    receipt?.let { ReceiptDialog(it.sale, it.file, vm::closeReceipt) }
}
