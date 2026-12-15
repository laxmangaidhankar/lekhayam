package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.dhandrishti.app.ui.components.AppTextField
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.components.problemText
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Paper
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.ItemLine
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.util.Money
import com.dhandrishti.core.util.Validate
import com.dhandrishti.core.util.Validate.Unit as QtyUnit

/** Cash only for now. Udhaar comes back in a later phase. */
enum class EntryKind(val type: EntryType, val mode: PaymentMode, val label: Int) {
    CASH(EntryType.SALE, PaymentMode.CASH, R.string.kind_cash_sale),
}

data class EntryInput(val kind: EntryKind, val totalPaise: Long, val customer: String?, val items: List<ItemLine>)

private class ItemRow(name: String = "", qty: String = "", unit: QtyUnit = QtyUnit.KG, amount: String = "") {
    var name by mutableStateOf(name); var qty by mutableStateOf(qty); var unit by mutableStateOf(unit); var amount by mutableStateOf(amount)
    val paise get() = Money.parseRupees(amount.ifBlank { "0" }) ?: 0L
    val nameProblem get() = if (name.isBlank()) Validate.Problem.REQUIRED else null
    val qtyProblem get() = Validate.qty(qty, unit)
    val amountProblem get() = Validate.rupees(amount)
    val ok get() = nameProblem == null && qtyProblem == null && amountProblem == null
}

/** "1200" or "12.50": no grouping, so it can be edited and parsed back. */
private fun plainRupees(p: Long) = if (p % 100 == 0L) (p / 100).toString() else "%d.%02d".format(p / 100, p % 100)

/** Digits and one dot, at most [decimals] after it. */
private fun numberOnly(v: String, decimals: Int): String {
    val f = v.filter { it.isDigit() || it == '.' }
    val i = f.indexOf('.')
    return if (i < 0) f.take(7) else f.substring(0, i).take(7) + "." + f.substring(i + 1).replace(".", "").take(decimals)
}

fun SaleDraft.toEntryKind() = EntryKind.CASH

/**
 * Add or correct a cash sale: item rows (name, quantity + unit, amount) and the total.
 * With items the total is their sum; without items the total is typed. Save stays off until every field is valid.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySheet(initial: SaleDraft? = null, onDismiss: () -> Unit, onSave: (EntryInput) -> Unit) {
    val rows = remember {
        mutableStateListOf<ItemRow>().apply {
            initial?.items?.forEach {
                val q = Validate.splitQty(it.qty)
                add(ItemRow(it.name ?: it.itemCode, q?.first ?: "", q?.second ?: QtyUnit.KG, it.amountPaise?.let { p -> plainRupees(p) } ?: ""))
            }
        }
    }
    var typedTotal by remember { mutableStateOf(initial?.takeIf { it.items.isEmpty() }?.amountPaise?.let { plainRupees(it) } ?: "") }
    var tried by remember { mutableStateOf(false) }
    val total = if (rows.isNotEmpty()) rows.sumOf { it.paise } else Money.parseRupees(typedTotal.ifBlank { "0" }) ?: 0L
    val totalOk = total in 100..5_000_000
    val allOk = totalOk && rows.all { it.ok }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Paper) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.manual_title), style = MaterialTheme.typography.headlineMedium)

            rows.forEachIndexed { i, r ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppTextField(r.name, { r.name = it.take(30) }, stringResource(R.string.receipt_item), Modifier.weight(1f),
                            error = if (tried || r.name.isNotEmpty()) problemText(r.nameProblem)?.let { stringResource(R.string.err_item_name) } else null, words = true)
                        IconButton({ rows.removeAt(i) }) { Icon(Icons.Outlined.Delete, stringResource(R.string.remove)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        AppTextField(r.qty, { r.qty = numberOnly(it, 3) }, stringResource(R.string.qty_number), Modifier.weight(0.9f),
                            error = problemText(r.qtyProblem), keyboard = KeyboardType.Decimal)
                        UnitPicker(r.unit, { r.unit = it }, Modifier.weight(0.8f).padding(top = 8.dp))
                        AppTextField(r.amount, { r.amount = numberOnly(it, 2) }, stringResource(R.string.amount), Modifier.weight(1.1f),
                            error = if (tried || r.amount.isNotEmpty()) r.amountProblem?.let { stringResource(R.string.err_amount) } else null,
                            keyboard = KeyboardType.Decimal, prefix = "₹")
                    }
                }
            }
            BigOutlinedButton(stringResource(R.string.add_item)) { rows.add(ItemRow()) }

            if (rows.isEmpty()) AppTextField(
                typedTotal, { typedTotal = numberOnly(it, 2) }, stringResource(R.string.receipt_total),
                error = if (tried || typedTotal.isNotEmpty()) Validate.rupees(typedTotal)?.let { stringResource(R.string.err_amount) } else null,
                keyboard = KeyboardType.Decimal, prefix = "₹", textStyle = MaterialTheme.typography.headlineMedium,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.receipt_total), style = MaterialTheme.typography.titleMedium)
                Text(Money.format(total), style = MaterialTheme.typography.headlineMedium)
            }
            BigButton(stringResource(R.string.save)) {
                tried = true
                if (!allOk) return@BigButton
                val items = rows.map {
                    ItemLine(itemCode = it.name.trim().uppercase().replace(' ', '_'), name = it.name.trim(),
                        qty = Validate.formatQty(it.qty, it.unit), amountPaise = it.paise)
                }
                onSave(EntryInput(EntryKind.CASH, total, null, items))
            }
        }
    }
}

@Composable
private fun UnitPicker(unit: QtyUnit, onPick: (QtyUnit) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton({ open = true }, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
            Text(unit.label, color = Ink, style = MaterialTheme.typography.bodyLarge)
            Icon(Icons.Filled.ArrowDropDown, stringResource(R.string.unit), tint = Ink)
        }
        DropdownMenu(open, { open = false }, containerColor = Paper) {
            QtyUnit.entries.forEach { u -> DropdownMenuItem({ Text(u.label) }, { onPick(u); open = false }) }
        }
    }
}
