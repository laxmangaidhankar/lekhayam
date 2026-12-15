package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhandrishti.app.R
import com.dhandrishti.app.receipt.ReceiptDialog
import com.dhandrishti.app.ui.theme.Muted
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.PaymentMode

/** The live page: camera, listening state, the 5-second undo card, confirm questions and "Check these". */
@Composable
fun CaptureScreen(onBack: () -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val live by vm.live.collectAsStateWithLifecycle()
    val unmatched by vm.unmatched.collectAsStateWithLifecycle()
    val receipt by vm.receipt.collectAsStateWithLifecycle()
    var converting by remember { mutableStateOf<UnmatchedUi?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.capture_title), style = MaterialTheme.typography.headlineMedium)
        }
        CaptureControls(vm.testTools, autoStart = true)
        live.pending?.let { PendingCard(it, vm::undo, vm::commitNow, vm::editPending) }
        live.confirm?.let { ConfirmCard(it, vm::accept, vm::reject) }
        live.lastMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Muted) }
        CheckTheseCard(unmatched, onConvert = { converting = it }, onDismiss = { vm.dismissUnmatched(it.id) })
        Spacer(Modifier.height(12.dp))
    }
    live.editDraft?.let { d -> EntrySheet(initial = d, onDismiss = vm::clearEdit) { vm.add(it); vm.clearEdit() } }
    converting?.let { u ->
        val initial = u.hintPaise?.let { SaleDraft.manual(EntryType.SALE, PaymentMode.CASH, it) }
        EntrySheet(initial = initial, onDismiss = { converting = null }) { vm.add(it, u.id); converting = null }
    }
    receipt?.let { ReceiptDialog(it.sale, it.file, vm::closeReceipt) }
}
