package com.dhandrishti.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.data.EntryWriter
import com.dhandrishti.app.data.LedgerEntry
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.ledger.DayTotals
import com.dhandrishti.core.ledger.EffectiveSale
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUi(val today: DayTotals = DayTotals(), val recent: List<EffectiveSale> = emptyList(), val entryCount: Int = 0)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val writer: EntryWriter,
) : ViewModel() {
    val ui: StateFlow<HomeUi> = ledger.entries.map { list: List<LedgerEntry> ->
        val v = ledger.view(list)
        HomeUi(v.totalsFor(LocalDate.now(ledger.zone)), v.sales.sortedByDescending { it.seq }.take(5), list.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUi())

    init { viewModelScope.launch { runCatching { ledger.ensureGenesis() } } }

    fun addManual(kind: ManualKind, paise: Long, customerName: String?) = viewModelScope.launch {
        writer.commit(SaleDraft.manual(kind.type, kind.mode, paise, customerName = customerName))
    }
}
