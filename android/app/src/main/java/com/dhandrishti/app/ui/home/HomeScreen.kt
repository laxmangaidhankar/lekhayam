package com.dhandrishti.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhandrishti.app.R
import com.dhandrishti.app.receipt.ReceiptDialog
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.typeLabel
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.ledger.DayTotals
import com.dhandrishti.core.ledger.EffectiveSale
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.util.Money
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(onSetupCamera: () -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val cameraReady by vm.cameraReady.collectAsStateWithLifecycle()
    val unmatched by vm.unmatched.collectAsStateWithLifecycle()
    val receipt by vm.receipt.collectAsStateWithLifecycle()
    var showEntry by remember { mutableStateOf(false) }
    var converting by remember { mutableStateOf<UnmatchedUi?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                vm.photo?.let { Image(it.asImageBitmap(), null, Modifier.size(56.dp).clip(CircleShape), contentScale = ContentScale.Crop) }
                Column {
                    Text(profile.storeName, style = MaterialTheme.typography.titleLarge)
                    Text(profile.ownerName, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!cameraReady) SectionCard {
                Text(stringResource(R.string.setup_camera_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.setup_camera_help), style = MaterialTheme.typography.bodySmall)
                BigButton(stringResource(R.string.calib_title), onClick = onSetupCamera)
            }
            CaptureControls(vm.testTools)
            live.pending?.let { PendingCard(it, vm::undo, vm::commitNow, vm::editPending) }
            live.confirm?.let { ConfirmCard(it, vm::accept, vm::reject) }
            live.lastMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            CheckTheseCard(unmatched, onConvert = { converting = it }, onDismiss = { vm.dismissUnmatched(it.id) })
            TodayCard(ui.today)
            Text(stringResource(R.string.recent_entries), style = MaterialTheme.typography.titleMedium)
            if (ui.recent.isEmpty()) Text(stringResource(R.string.no_entries_yet), style = MaterialTheme.typography.bodyLarge)
            ui.recent.forEach { EntryRow(it, onReceipt = { vm.makeReceipt(it) }) }
            Box(Modifier.size(80.dp))
        }
        FloatingActionButton(onClick = { showEntry = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp).size(72.dp)) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.manual_title), Modifier.size(40.dp))
        }
    }
    if (showEntry) EntrySheet(onDismiss = { showEntry = false }) { vm.add(it); showEntry = false }
    live.editDraft?.let { d -> EntrySheet(initial = d, onDismiss = vm::clearEdit) { vm.add(it); vm.clearEdit() } }
    converting?.let { u ->
        val initial = u.hintPaise?.let { SaleDraft.manual(EntryType.SALE, PaymentMode.CASH, it) }
        EntrySheet(initial = initial, onDismiss = { converting = null }) { vm.add(it, u.id); converting = null }
    }
    receipt?.let { ReceiptDialog(it.sale, it.file, vm::closeReceipt) }
}

@Composable
private fun TodayCard(t: DayTotals) {
    SectionCard {
        Text(stringResource(R.string.today), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text(stringResource(R.string.kind_cash_sale)); Text(Money.format(t.cashPaise), style = MaterialTheme.typography.headlineSmall) }
            Column { Text(stringResource(R.string.type_udhaar_given)); Text(Money.format(t.udhaarGivenPaise), style = MaterialTheme.typography.headlineSmall) }
            Column { Text(stringResource(R.string.type_udhaar_repaid)); Text(Money.format(t.udhaarRepaidPaise), style = MaterialTheme.typography.headlineSmall) }
        }
        Text(stringResource(R.string.sales_count, t.salesCount), style = MaterialTheme.typography.bodySmall)
    }
}

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun EntryRow(s: EffectiveSale, onReceipt: () -> Unit, extra: @Composable () -> Unit = {}) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("#${s.seq}  " + timeFmt.format(Instant.ofEpochMilli(s.tsMs).atZone(ZoneId.systemDefault())) + "  " + typeLabel(s.type),
                    style = MaterialTheme.typography.bodySmall)
                Text(Money.format(s.amountPaise), style = MaterialTheme.typography.titleLarge)
                if (s.items.isNotEmpty()) Text(s.items.joinToString(", ") { it.name ?: it.itemCode }, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onReceipt) { Icon(Icons.Filled.Receipt, stringResource(R.string.receipt)) }
        }
        extra()
    }
}
