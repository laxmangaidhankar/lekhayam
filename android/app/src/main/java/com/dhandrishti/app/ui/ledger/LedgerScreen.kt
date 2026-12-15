package com.dhandrishti.app.ui.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.data.EntryWriter
import com.dhandrishti.app.data.LedgerEntry
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.app.security.KeystoreSigner
import com.dhandrishti.app.ui.components.KeyValue
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.components.SourceIcon
import com.dhandrishti.app.ui.modeLabel
import com.dhandrishti.app.ui.typeLabel
import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.crypto.Hex
import com.dhandrishti.core.crypto.P256
import com.dhandrishti.core.crypto.Sha256
import com.dhandrishti.core.model.CorrectionPayload
import com.dhandrishti.core.model.SalePayload
import com.dhandrishti.core.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val writer: EntryWriter,
    private val signer: KeystoreSigner,
) : ViewModel() {
    val entries = ledger.entries.map { list -> list.groupBy { Instant.ofEpochMilli(it.payload?.tsMs ?: it.entity.createdTsMs).atZone(ZoneId.systemDefault()).toLocalDate() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Checks one entry on its own: payload hash, entry hash link to its own fields, and signature. */
    fun entryValid(e: LedgerEntry): Boolean = runCatching {
        val ph = Sha256.of(e.entity.payloadJson.toByteArray())
        Hex.encode(ph) == e.entity.payloadHashHex &&
            P256.verify(signer.publicKeyRaw, Hex.decode(e.entity.entryHashHex), B64u.decode(e.entity.sigB64u))
    }.getOrDefault(false)

    fun void(seq: Long) = viewModelScope.launch { writer.void(seq, "vendor voided") }
}

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

@Composable
fun LedgerScreen(vm: LedgerViewModel = hiltViewModel()) {
    val byDay by vm.entries.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<LedgerEntry?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        byDay.forEach { (day, list) ->
            item(key = "h$day") { Text(day.toString(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
            items(list, key = { it.entity.seq }) { e -> LedgerRow(e) { selected = e } }
        }
    }
    selected?.let { e -> EntryDetail(e, vm.entryValid(e), onVoid = { vm.void(e.entity.seq); selected = null }) { selected = null } }
}

@Composable
private fun LedgerRow(e: LedgerEntry, onClick: () -> Unit) {
    val p = e.payload
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (p is SalePayload) SourceIcon(p.source)
            Column(Modifier.weight(1f)) {
                Text(
                    when (p) {
                        is SalePayload -> Money.format(p.amountPaise) + " · " + modeLabel(p.mode)
                        is CorrectionPayload -> typeLabel(p.type) + " → #${p.targetSeq}"
                        null -> "⚠ unreadable"
                        else -> typeLabel(p.type)
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text("#${e.entity.seq} · ${p?.let { Instant.ofEpochMilli(it.tsMs).atZone(ZoneId.systemDefault()).format(timeFmt) } ?: ""}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun EntryDetail(e: LedgerEntry, valid: Boolean, onVoid: () -> Unit, onDismiss: () -> Unit) {
    val p = e.payload
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
        dismissButton = { if (p is SalePayload) TextButton(onVoid) { Text(stringResource(R.string.void_entry)) } },
        title = { Text("#${e.entity.seq} · ${p?.let { typeLabel(it.type) } ?: e.entity.type}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (p is SalePayload) {
                    KeyValue(stringResource(R.string.amount), Money.format(p.amountPaise))
                    KeyValue(stringResource(R.string.mode), modeLabel(p.mode))
                    KeyValue(stringResource(R.string.source), p.source.name)
                    KeyValue(stringResource(R.string.confidence), "${p.confidenceBp / 100}%")
                    p.evidence.scaleGrams?.let { KeyValue(stringResource(R.string.ev_scale), "$it g") }
                    if (p.evidence.notes.isNotEmpty()) KeyValue(stringResource(R.string.ev_notes), p.evidence.notes.joinToString { "₹${it.denom}" + if (it.serialHash != null) "*" else "" })
                    p.evidence.speechAmountPaise?.let { KeyValue(stringResource(R.string.ev_speech), Money.format(it) + " " + (p.evidence.speechIntent ?: "")) }
                    p.evidence.upiAmountPaise?.let { KeyValue(stringResource(R.string.ev_upi), Money.format(it)) }
                    if (p.evidence.llmUsed) KeyValue(stringResource(R.string.ev_llm), "✓")
                }
                KeyValue("payloadHash", e.entity.payloadHashHex.take(16) + "…")
                KeyValue("entryHash", e.entity.entryHashHex.take(16) + "…")
                KeyValue(stringResource(R.string.signature), if (valid) "✓ " + stringResource(R.string.valid) else "✗ " + stringResource(R.string.invalid))
            }
        },
    )
}
