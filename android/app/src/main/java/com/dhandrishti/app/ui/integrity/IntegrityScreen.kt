package com.dhandrishti.app.ui.integrity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.BuildConfig
import com.dhandrishti.app.R
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.data.TamperSimulator
import com.dhandrishti.app.security.KeystoreSigner
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.components.KeyValue
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.core.chain.ChainFailure
import com.dhandrishti.core.chain.ChainReport
import com.dhandrishti.core.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class IntegrityUi(
    val report: ChainReport? = null,
    val verifying: Boolean = false,
    val keyFp: String = "",
    val securityLevel: String = "",
    val tamperMessage: String? = null,
    val canRestore: Boolean = false,
    val trust: com.dhandrishti.core.plausibility.TrustResult? = null,
)

@HiltViewModel
class IntegrityViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val tamper: TamperSimulator,
    private val signer: KeystoreSigner,
    private val trustService: com.dhandrishti.app.data.TrustService,
    settings: SettingsRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(IntegrityUi(canRestore = tamper.canRestore))
    val ui = _ui.asStateFlow()
    val showSimulator = settings.settings.map { BuildConfig.DEBUG || it.demoMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BuildConfig.DEBUG)

    init {
        viewModelScope.launch {
            runCatching { ledger.ensureGenesis() }
            if (signer.hasKey()) _ui.update { it.copy(keyFp = signer.fingerprint, securityLevel = signer.securityLevel().name) }
        }
    }

    fun verify() = viewModelScope.launch {
        _ui.update { it.copy(verifying = true) }
        val r = ledger.verify()
        _ui.update { it.copy(report = r, verifying = false) }
        val today = java.time.LocalDate.now(ledger.zone)
        val t = runCatching { trustService.evaluate(today.minusDays(29), today).trust }.getOrNull()
        _ui.update { it.copy(trust = t) }
    }

    fun simulateEdit() = viewModelScope.launch {
        val res = tamper.simulateEdit()
        _ui.update {
            it.copy(
                tamperMessage = res?.let { (seq, old, new) -> "#$seq: ${Money.format(old)} → ${Money.format(new)}" },
                canRestore = tamper.canRestore, report = null,
            )
        }
    }

    fun restore() = viewModelScope.launch {
        tamper.restore()
        _ui.update { it.copy(tamperMessage = null, canRestore = tamper.canRestore, report = null) }
    }
}

@Composable
fun failureText(f: ChainFailure?): String = stringResource(
    when (f) {
        ChainFailure.EMPTY -> R.string.chain_empty
        ChainFailure.SEQ_GAP -> R.string.chain_seq_gap
        ChainFailure.PAYLOAD_ALTERED -> R.string.chain_payload_altered
        ChainFailure.ENTRY_HASH_MISMATCH -> R.string.chain_entry_hash
        ChainFailure.PREV_LINK_BROKEN -> R.string.chain_prev_link
        ChainFailure.BAD_SIGNATURE, null -> R.string.chain_bad_sig
    },
)

@Composable
fun IntegrityScreen(vm: IntegrityViewModel = hiltViewModel(), extra: @Composable () -> Unit = {}) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val showSim by vm.showSimulator.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.integrity_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.integrity_explainer), style = MaterialTheme.typography.bodyMedium)
        BigButton(stringResource(R.string.verify_chain), enabled = !ui.verifying) { vm.verify() }
        ui.report?.let { r ->
            SectionCard(container = if (r.valid) Leaf else Alarm) {
                val c = Color.White
                if (r.valid) Text("✅ " + stringResource(R.string.chain_valid, r.length), color = c, style = MaterialTheme.typography.titleLarge)
                else {
                    Text("❌ " + stringResource(R.string.chain_broken_at, r.firstBadSeq ?: -1), color = c, style = MaterialTheme.typography.titleLarge)
                    Text(failureText(r.reason), color = c)
                }
            }
        }
        ui.trust?.let { TrustCard(it, stringResource(R.string.consistency_30d)) }
        SectionCard {
            KeyValue(stringResource(R.string.chain_length), (ui.report?.length ?: 0).toString())
            KeyValue(stringResource(R.string.head_hash), ui.report?.headHashHex?.take(16)?.plus("…") ?: "—")
            KeyValue(stringResource(R.string.key_fp), ui.keyFp.take(16) + "…")
            KeyValue(stringResource(R.string.secure_hardware), ui.securityLevel)
        }
        extra()
        if (showSim) SectionCard {
            Text(stringResource(R.string.tamper_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.tamper_explainer), style = MaterialTheme.typography.bodySmall)
            BigButton(stringResource(R.string.simulate_edit), enabled = !ui.canRestore, color = Alarm) { vm.simulateEdit() }
            ui.tamperMessage?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            if (ui.canRestore) BigOutlinedButton(stringResource(R.string.restore)) { vm.restore() }
        }
    }
}
