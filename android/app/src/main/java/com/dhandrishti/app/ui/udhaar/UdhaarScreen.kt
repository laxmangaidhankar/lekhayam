package com.dhandrishti.app.ui.udhaar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.data.CustomerRepository
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.core.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class UdhaarRow(val name: String, val balancePaise: Long)

@HiltViewModel
class UdhaarViewModel @Inject constructor(ledger: LedgerRepository, customers: CustomerRepository) : ViewModel() {
    /** Outstanding udhaar per customer: given − repaid. */
    val rows = ledger.entries.map { list ->
        val names = customers.all().associate { it.id to it.displayName }
        ledger.view(list).udhaarBalances().filter { it.value != 0L }
            .map { (id, bal) -> UdhaarRow(names[id] ?: "—", bal) }.sortedByDescending { it.balancePaise }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable
fun UdhaarScreen(vm: UdhaarViewModel = hiltViewModel()) {
    val rows by vm.rows.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.udhaar_title), style = MaterialTheme.typography.headlineMedium) }
        item {
            SectionCard {
                Text(stringResource(R.string.udhaar_total), style = MaterialTheme.typography.titleMedium)
                Text(Money.format(rows.filter { it.balancePaise > 0 }.sumOf { it.balancePaise }), style = MaterialTheme.typography.headlineMedium, color = Alarm)
            }
        }
        if (rows.isEmpty()) item { Text(stringResource(R.string.udhaar_none)) }
        items(rows) { r ->
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(r.name, style = MaterialTheme.typography.titleMedium)
                    Text(Money.format(r.balancePaise), style = MaterialTheme.typography.titleMedium, color = if (r.balancePaise > 0) Alarm else Leaf)
                }
            }
        }
        item { Text(stringResource(R.string.udhaar_help), style = MaterialTheme.typography.bodySmall) }
    }
}
