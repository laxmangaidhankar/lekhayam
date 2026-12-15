package com.dhandrishti.app.ui.home

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.BuildConfig
import com.dhandrishti.app.capture.CaptureCoordinator
import com.dhandrishti.app.capture.LiveState
import com.dhandrishti.app.data.EntryWriter
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.app.data.Profile
import com.dhandrishti.app.data.ProfileRepository
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.data.db.UnmatchedDao
import com.dhandrishti.app.receipt.ReceiptService
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.ledger.DayTotals
import com.dhandrishti.core.ledger.EffectiveSale
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

data class HomeUi(
    val today: DayTotals = DayTotals(),
    val recent: List<EffectiveSale> = emptyList(),
    /** Days of the last week that have at least one entry (ticks in the week strip). */
    val activeDays: Set<LocalDate> = emptySet(),
)
data class ReceiptReady(val sale: EffectiveSale, val file: File)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val writer: EntryWriter,
    private val coordinator: CaptureCoordinator,
    private val unmatchedDao: UnmatchedDao,
    private val receipts: ReceiptService,
    private val profiles: ProfileRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val ui: StateFlow<HomeUi> = ledger.entries.map { list ->
        val v = ledger.view(list)
        val today = LocalDate.now(ledger.zone)
        HomeUi(
            v.totalsFor(today), v.sales.sortedByDescending { it.seq }.take(6),
            v.sales.map { it.day }.filter { !it.isBefore(today.minusDays(6)) }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUi())

    val profile: StateFlow<Profile> = profiles.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Profile())
    val photo: Bitmap? = profiles.photo()
    val cameraReady: StateFlow<Boolean> = settings.settings.map { it.cameraReady }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val live: StateFlow<LiveState> = coordinator.state
    val capturing: StateFlow<Boolean> = com.dhandrishti.app.capture.CaptureService.isRunning
    val unmatched: StateFlow<List<UnmatchedUi>> = unmatchedDao.observeOpen().map { l -> l.map(UnmatchedMapper::map) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val testTools = BuildConfig.DEBUG

    private val _receipt = MutableStateFlow<ReceiptReady?>(null)
    val receipt = _receipt.asStateFlow()

    fun add(e: EntryInput, unmatchedId: Long? = null) = viewModelScope.launch {
        writer.commit(SaleDraft.manual(e.kind.type, e.kind.mode, e.totalPaise, customerName = e.customer).copy(items = e.items))
        unmatchedId?.let { unmatchedDao.markResolved(it) }
    }

    fun dismissUnmatched(id: Long) = viewModelScope.launch { unmatchedDao.markResolved(id) }

    fun makeReceipt(s: EffectiveSale) = viewModelScope.launch { _receipt.value = ReceiptReady(s, receipts.pdfFor(s)) }
    fun closeReceipt() { _receipt.value = null }

    fun undo() = coordinator.undo()
    fun commitNow() = coordinator.commitNow()
    fun editPending() = coordinator.editPending()
    fun accept() = coordinator.accept()
    fun reject() = coordinator.reject()
    fun clearEdit() = coordinator.clearEdit()
}
