package com.dhandrishti.app.ui.home

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.BuildConfig
import com.dhandrishti.app.capture.CaptureCoordinator
import com.dhandrishti.app.capture.LiveState
import com.dhandrishti.app.data.EntryWriter
import com.dhandrishti.app.data.LedgerEntry
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.data.db.UnmatchedDao
import com.dhandrishti.app.upi.UpiSimulator
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.ledger.DayTotals
import com.dhandrishti.core.ledger.EffectiveSale
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUi(val today: DayTotals = DayTotals(), val recent: List<EffectiveSale> = emptyList(), val entryCount: Int = 0)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ledger: LedgerRepository,
    private val writer: EntryWriter,
    private val coordinator: CaptureCoordinator,
    private val upiSim: UpiSimulator,
    private val unmatchedDao: UnmatchedDao,
    private val fakeNotes: com.dhandrishti.app.vision.FakeNoteDetector,
    private val camera: com.dhandrishti.app.capture.CameraHost,
    settings: SettingsRepository,
) : ViewModel() {
    val ui: StateFlow<HomeUi> = ledger.entries.map { list: List<LedgerEntry> ->
        val v = ledger.view(list)
        HomeUi(v.totalsFor(LocalDate.now(ledger.zone)), v.sales.sortedByDescending { it.seq }.take(5), list.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUi())

    val live: StateFlow<LiveState> = coordinator.state

    val unmatched: StateFlow<List<UnmatchedUi>> = unmatchedDao.observeOpen().map { l -> l.map(UnmatchedMapper::map) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** "Add as entry": a MANUAL entry (counted by plausibility), then the row leaves the list. */
    fun convertUnmatched(id: Long, kind: ManualKind, paise: Long, customerName: String?) = viewModelScope.launch {
        writer.commit(SaleDraft.manual(kind.type, kind.mode, paise, customerName = customerName))
        unmatchedDao.markResolved(id)
    }

    fun dismissUnmatched(id: Long) = viewModelScope.launch { unmatchedDao.markResolved(id) }
    val demoTools: StateFlow<Boolean> = settings.settings.map { BuildConfig.DEBUG || it.demoMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BuildConfig.DEBUG)
    val demoMode: StateFlow<Boolean> = settings.settings.map { it.demoMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _listenerEnabled = MutableStateFlow(true)
    val listenerEnabled = _listenerEnabled.asStateFlow()

    init { viewModelScope.launch { runCatching { ledger.ensureGenesis() } } }

    fun refreshPermissions() {
        _listenerEnabled.value = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
    }

    fun addManual(kind: ManualKind, paise: Long, customerName: String?) = viewModelScope.launch {
        writer.commit(SaleDraft.manual(kind.type, kind.mode, paise, customerName = customerName))
    }

    /** Demo mode only: the labelled fake detector reports a note; the camera must be running. */
    fun simulateNote(denom: Int, closeUp: Boolean) {
        if (!demoMode.value) return
        fakeNotes.show(denom, closeUp); camera.wake()
    }

    fun simulateUpi(paise: Long) = viewModelScope.launch { upiSim.post(paise) }
    fun undo() = coordinator.undo()
    fun commitNow() = coordinator.commitNow()
    fun accept() = coordinator.accept()
    fun reject() = coordinator.reject()
    fun clearEdit() = coordinator.clearEdit()
}
