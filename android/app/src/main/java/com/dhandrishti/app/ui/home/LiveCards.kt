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
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Paper
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.modeLabel
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Amber
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.app.ui.theme.Sky
import com.dhandrishti.app.ui.typeLabel
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.util.Money
import kotlinx.coroutines.delay

@Composable
private fun draftLabel(d: SaleDraft) = Money.format(d.amountPaise) + " · " + if (d.type == EntryType.SALE) modeLabel(d.mode) else typeLabel(d.type)

/** Item lines of a draft, one per row. */
@Composable
private fun DraftItems(d: SaleDraft) {
    d.items.forEach { i -> Text("• ${i.name ?: i.itemCode}" + (i.qty?.let { " ($it)" } ?: "") + (i.amountPaise?.let { "  " + Money.format(it) } ?: ""), color = Color.White) }
    d.customerName?.let { Text(stringResource(R.string.customer_name) + ": " + it, color = Color.White) }
}

/** Saved automatically after 5 seconds unless Undo or Edit is tapped (or the vendor says "नाही"). */
@Composable
fun PendingCard(p: PendingUi, onUndo: () -> Unit, onCommit: () -> Unit, onEdit: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(p.id) { while (now < p.deadlineMs) { delay(100); now = System.currentTimeMillis() } }
    val left = ((p.deadlineMs - now).coerceAtLeast(0)).toFloat() / CaptureCoordinator.UNDO_MS
    SectionCard(container = Ink) {
        Text(draftLabel(p.draft), color = Color.White, style = MaterialTheme.typography.headlineMedium)
        DraftItems(p.draft)
        LinearProgressIndicator(progress = { left }, modifier = Modifier.fillMaxWidth(), color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigOutlinedButton(stringResource(R.string.undo), Modifier.weight(1f), light = true, onClick = onUndo)
            BigOutlinedButton(stringResource(R.string.edit), Modifier.weight(1f), light = true, onClick = onEdit)
            BigButton(stringResource(R.string.ok), Modifier.weight(1f), color = Paper, onClick = onCommit)
        }
    }
}

/** Not sure enough: ask "बरोबर?" and listen for हो / नाही. */
@Composable
fun ConfirmCard(c: ConfirmUi, onYes: () -> Unit, onNo: () -> Unit) {
    SectionCard(container = Ink) {
        Text(c.question, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(draftLabel(c.draft), color = Color.White, style = MaterialTheme.typography.headlineMedium)
        DraftItems(c.draft)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(stringResource(R.string.yes), Modifier.weight(1f), color = Paper, onClick = onYes)
            BigOutlinedButton(stringResource(R.string.no_edit), Modifier.weight(1f), light = true, onClick = onNo)
        }
    }
}
