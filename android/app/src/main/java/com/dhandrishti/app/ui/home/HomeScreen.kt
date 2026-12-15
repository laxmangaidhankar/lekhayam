package com.dhandrishti.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.components.SourceIcon
import com.dhandrishti.app.ui.modeLabel
import com.dhandrishti.app.ui.typeLabel
import com.dhandrishti.core.ledger.DayTotals
import com.dhandrishti.core.ledger.EffectiveSale
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.util.Money

@Composable
fun HomeScreen(vm: HomeViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showManual by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            TodayCard(ui.today)
            Text(stringResource(R.string.recent_entries), style = MaterialTheme.typography.titleMedium)
            if (ui.recent.isEmpty()) Text(stringResource(R.string.no_entries_yet), style = MaterialTheme.typography.bodyLarge)
            ui.recent.forEach { EntryRow(it) }
            Box(Modifier.size(80.dp))
        }
        FloatingActionButton(onClick = { showManual = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp).size(72.dp)) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.manual_title), Modifier.size(40.dp))
        }
    }
    if (showManual) ManualEntrySheet(onDismiss = { showManual = false }) { kind, paise, customer ->
        vm.addManual(kind, paise, customer); showManual = false
    }
}

@Composable
fun TodayCard(t: DayTotals) {
    SectionCard {
        Text(stringResource(R.string.today_sales), style = MaterialTheme.typography.titleMedium)
        Text(Money.format(t.salesPaise), style = MaterialTheme.typography.displayLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text(stringResource(R.string.mode_cash)); Text(Money.format(t.cashPaise), style = MaterialTheme.typography.titleLarge) }
            Column { Text(stringResource(R.string.mode_upi)); Text(Money.format(t.upiPaise), style = MaterialTheme.typography.titleLarge) }
            Column { Text(stringResource(R.string.mode_udhaar)); Text(Money.format(t.udhaarGivenPaise), style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
fun EntryRow(s: EffectiveSale) {
    SectionCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SourceIcon(s.source)
            Column(Modifier.weight(1f)) {
                Text(Money.format(s.amountPaise), style = MaterialTheme.typography.titleLarge)
                Text(
                    (if (s.type == EntryType.SALE) modeLabel(s.mode) else typeLabel(s.type)) + " · #${s.seq}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text("${s.confidenceBp / 100}%", style = MaterialTheme.typography.bodySmall)
        }
    }
}
