package com.dhandrishti.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhandrishti.app.R
import com.dhandrishti.app.receipt.ReceiptDialog
import com.dhandrishti.app.ui.components.CardShape
import com.dhandrishti.app.ui.components.ListTile
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.components.SectionLabel
import com.dhandrishti.app.ui.theme.Hairline
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Muted
import com.dhandrishti.app.ui.theme.Paper
import com.dhandrishti.app.ui.typeLabel
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.ledger.DayTotals
import com.dhandrishti.core.ledger.EffectiveSale
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.util.Money
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(onSetupCamera: () -> Unit, onSeeAll: () -> Unit = {}, vm: HomeViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val cameraReady by vm.cameraReady.collectAsStateWithLifecycle()
    val unmatched by vm.unmatched.collectAsStateWithLifecycle()
    val receipt by vm.receipt.collectAsStateWithLifecycle()
    var showEntry by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var converting by remember { mutableStateOf<UnmatchedUi?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header: shop name + owner photo, then the greeting.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(profile.storeName.lowercase() + ".", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            vm.photo?.let { Image(it.asImageBitmap(), null, Modifier.size(44.dp).clip(CircleShape).border(1.dp, Ink, CircleShape), contentScale = ContentScale.Crop) }
        }
        Column {
            Text(stringResource(greeting()), style = MaterialTheme.typography.headlineLarge)
            Text(profile.ownerName.substringBefore(' ') + ".", style = MaterialTheme.typography.displayMedium)
        }
        WeekStrip(ui.activeDays)

        SectionLabel(stringResource(R.string.sec_today))
        TodayTiles(ui.today)

        SectionLabel(stringResource(R.string.sec_live))
        CaptureControls(vm.testTools)
        live.pending?.let { PendingCard(it, vm::undo, vm::commitNow, vm::editPending) }
        live.confirm?.let { ConfirmCard(it, vm::accept, vm::reject) }
        live.lastMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Muted) }
        CheckTheseCard(unmatched, onConvert = { converting = it }, onDismiss = { vm.dismissUnmatched(it.id) })

        SectionLabel(stringResource(R.string.sec_quick))
        ListTile(stringResource(R.string.manual_title), Icons.Outlined.AddCircleOutline, subtitle = stringResource(R.string.manual_sub)) { showEntry = true }
        ListTile(
            stringResource(R.string.setup_camera_title), Icons.Outlined.CameraAlt,
            subtitle = stringResource(if (cameraReady) R.string.setup_camera_done else R.string.setup_camera_pending), onClick = onSetupCamera,
        )
        ListTile(stringResource(R.string.help_title), Icons.Outlined.HelpOutline, subtitle = stringResource(R.string.help_sub)) { showHelp = true }

        SectionLabel(stringResource(R.string.sec_recent))
        if (ui.recent.isEmpty()) Text(stringResource(R.string.no_entries_yet), style = MaterialTheme.typography.bodyLarge, color = Muted)
        ui.recent.forEach { EntryRow(it, onReceipt = { vm.makeReceipt(it) }) }
        if (ui.recent.isNotEmpty()) TextButton(onSeeAll, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.see_all)) }
        Spacer(Modifier.height(12.dp))
    }
    if (showEntry) EntrySheet(onDismiss = { showEntry = false }) { vm.add(it); showEntry = false }
    if (showHelp) HelpSheet { showHelp = false }
    live.editDraft?.let { d -> EntrySheet(initial = d, onDismiss = vm::clearEdit) { vm.add(it); vm.clearEdit() } }
    converting?.let { u ->
        val initial = u.hintPaise?.let { SaleDraft.manual(EntryType.SALE, PaymentMode.CASH, it) }
        EntrySheet(initial = initial, onDismiss = { converting = null }) { vm.add(it, u.id); converting = null }
    }
    receipt?.let { ReceiptDialog(it.sale, it.file, vm::closeReceipt) }
}

private fun greeting(): Int = when (LocalTime.now().hour) {
    in 4..11 -> R.string.greet_morning
    in 12..16 -> R.string.greet_afternoon
    else -> R.string.greet_evening
}

/** Mon–Sun of this week: a tick on days with entries, today boxed, future days faded. */
@Composable
private fun WeekStrip(active: Set<LocalDate>) {
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (0L..6L).map { monday.plusDays(it) }.forEach { d ->
            val future = d.isAfter(today)
            val c = if (future) Hairline else Ink
            Column(
                Modifier.width(42.dp).then(if (d == today) Modifier.border(1.dp, Ink, RoundedCornerShape(10.dp)) else Modifier).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), style = MaterialTheme.typography.bodySmall, color = if (future) Hairline else Muted)
                when {
                    d in active && d != today -> Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = Ink)
                    else -> Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = c)
                }
            }
        }
    }
}

/** White tile for cash, black tile for udhaar (like a day/night pair). */
@Composable
private fun TodayTiles(t: DayTotals) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(stringResource(R.string.tile_cash), Money.format(t.cashPaise), dark = false, Modifier.weight(1f))
        Tile(stringResource(R.string.tile_udhaar), Money.format(t.udhaarGivenPaise), dark = true, Modifier.weight(1f))
    }
    Text(
        stringResource(R.string.today_footer, t.salesCount, Money.format(t.udhaarRepaidPaise)),
        Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = Muted, textAlign = TextAlign.Center,
    )
}

@Composable
private fun Tile(label: String, value: String, dark: Boolean, modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().clip(CardShape).background(if (dark) Ink else Paper)
            .then(if (dark) Modifier else Modifier.border(1.dp, Ink.copy(alpha = 0.85f), CardShape)).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (dark) Paper else Ink, textAlign = TextAlign.Center)
        Text(value, style = MaterialTheme.typography.headlineMedium, color = if (dark) Paper else Ink, textAlign = TextAlign.Center)
    }
}

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun EntryRow(s: EffectiveSale, onReceipt: () -> Unit, extra: @Composable () -> Unit = {}) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    typeLabel(s.type) + " · " + timeFmt.format(Instant.ofEpochMilli(s.tsMs).atZone(ZoneId.systemDefault())) + " · #${s.seq}",
                    style = MaterialTheme.typography.bodySmall, color = Muted,
                )
                Text(Money.format(s.amountPaise), style = MaterialTheme.typography.headlineSmall)
                if (s.items.isNotEmpty()) Text(s.items.joinToString(", ") { it.name ?: it.itemCode }, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onReceipt) { Icon(Icons.Outlined.Receipt, stringResource(R.string.receipt), Modifier.size(28.dp)) }
        }
        extra()
    }
}
