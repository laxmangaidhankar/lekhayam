package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.capture.CaptureCoordinator
import com.dhandrishti.app.capture.ConfirmUi
import com.dhandrishti.app.capture.PendingUi
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.modeLabel
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.app.ui.theme.Sky
import com.dhandrishti.app.ui.typeLabel
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.util.Money
import kotlinx.coroutines.delay

@Composable
private fun draftLabel(d: SaleDraft) = Money.format(d.amountPaise) + " · " + if (d.type == EntryType.SALE) modeLabel(d.mode) else typeLabel(d.type)

/** Pending commit with a 5-second Undo (spec §8.3). */
@Composable
fun PendingCard(p: PendingUi, onUndo: () -> Unit, onCommit: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(p.id) { while (now < p.deadlineMs) { delay(100); now = System.currentTimeMillis() } }
    val left = ((p.deadlineMs - now).coerceAtLeast(0)).toFloat() / CaptureCoordinator.UNDO_MS
    SectionCard(container = Leaf) {
        Text(draftLabel(p.draft), color = Color.White, style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.confidence) + " ${p.draft.confidenceBp / 100}%", color = Color.White)
        LinearProgressIndicator(progress = { left }, modifier = Modifier.fillMaxWidth(), color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(stringResource(R.string.undo), Modifier.weight(1f), color = Alarm, onClick = onUndo)
            BigButton(stringResource(R.string.ok), Modifier.weight(1f), color = Sky, onClick = onCommit)
        }
    }
}

/** Mid-confidence: ask "बरोबर?" and listen for YES/NO (spec §8.3). */
@Composable
fun ConfirmCard(c: ConfirmUi, onYes: () -> Unit, onNo: () -> Unit) {
    SectionCard(container = MaterialTheme.colorScheme.secondary) {
        Text(c.question, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(draftLabel(c.draft), color = Color.White, style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(stringResource(R.string.yes), Modifier.weight(1f), color = Leaf, onClick = onYes)
            BigButton(stringResource(R.string.no_edit), Modifier.weight(1f), color = Alarm, onClick = onNo)
        }
    }
}

@Composable
fun NotificationAccessCard(onOpen: () -> Unit) {
    SectionCard {
        Text(stringResource(R.string.upi_access_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.upi_access_reason), style = MaterialTheme.typography.bodySmall)
        BigOutlinedButton(stringResource(R.string.open_settings), onClick = onOpen)
    }
}
