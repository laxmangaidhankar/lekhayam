package com.dhandrishti.app.ui.passport

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.data.IssuedPassport
import com.dhandrishti.app.data.PassportService
import com.dhandrishti.app.data.TrustService
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.components.KeyValue
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Amber
import com.dhandrishti.app.ui.theme.Leaf
import com.dhandrishti.core.passport.Aggregates
import com.dhandrishti.core.passport.Metrics
import com.dhandrishti.core.plausibility.Band
import com.dhandrishti.core.plausibility.TrustResult
import com.dhandrishti.core.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class PassportUi(
    val days: Int = 30,
    val metrics: Metrics? = null,
    val trust: TrustResult? = null,
    val chainValid: Boolean = true,
    val issued: IssuedPassport? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val explanation: String? = null,
)

@HiltViewModel
class PassportViewModel @Inject constructor(
    private val trustService: TrustService,
    private val passports: PassportService,
    private val explainer: com.dhandrishti.app.llm.Explainer,
    private val settings: com.dhandrishti.app.data.SettingsRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(PassportUi())
    val ui = _ui.asStateFlow()

    init { refresh() }

    private fun range(): Pair<LocalDate, LocalDate> = LocalDate.now().let { it.minusDays(_ui.value.days - 1L) to it }

    fun setDays(d: Int) { _ui.update { it.copy(days = d) }; refresh() }

    fun refresh() = viewModelScope.launch {
        _ui.update { it.copy(busy = true, error = null) }
        val (from, to) = range()
        val ev = trustService.evaluate(from, to)
        val metrics = Aggregates.compute(ev.view, from, to).metrics
        _ui.update { it.copy(busy = false, metrics = metrics, trust = ev.trust, chainValid = ev.chain.valid, explanation = null) }
        if (explainer.available) {
            val text = runCatching { explainer.passport(metrics, ev.trust, settings.current().lang) }.getOrNull()
            _ui.update { it.copy(explanation = text) }
        }
    }

    fun issue() = viewModelScope.launch {
        _ui.update { it.copy(busy = true, error = null) }
        val (from, to) = range()
        runCatching { passports.issue(from, to) }
            .onSuccess { p -> _ui.update { it.copy(busy = false, issued = p) } }
            .onFailure { e -> _ui.update { it.copy(busy = false, error = e.message) } }
    }

    fun closeQr() = _ui.update { it.copy(issued = null) }
}

@Composable
fun bandColor(b: Band): Color = when (b) { Band.HIGH -> Leaf; Band.MEDIUM -> Amber; Band.LOW -> Alarm }

@Composable
fun PassportScreen(vm: PassportViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.passport_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.passport_explainer), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30, 90).forEach { d -> FilterChip(ui.days == d, { vm.setDays(d) }, label = { Text(stringResource(R.string.last_n_days, d)) }) }
        }
        ui.trust?.let { t ->
            com.dhandrishti.app.ui.integrity.TrustCard(t, stringResource(R.string.trust_score))
        }
        ui.metrics?.let { m ->
            SectionCard {
                KeyValue(stringResource(R.string.m_avg_daily), Money.format(m.avgDailySalesPaise))
                KeyValue(stringResource(R.string.m_active_days), m.activeDays.toString())
                KeyValue(stringResource(R.string.m_total), Money.format(m.totalSalesPaise))
                KeyValue(stringResource(R.string.m_cash_upi), "${m.cashShareBp / 100}% / ${m.upiShareBp / 100}%")
                KeyValue(stringResource(R.string.m_udhaar_out), Money.format(m.udhaarOutstandingPaise))
            }
        }
        ui.explanation?.let { SectionCard {
            Text(stringResource(R.string.ai_explanation), style = MaterialTheme.typography.labelMedium)
            Text(it)
        } }
        if (!ui.chainValid) Text(stringResource(R.string.passport_blocked), color = Alarm, style = MaterialTheme.typography.titleMedium)
        ui.error?.let { Text(it, color = Alarm) }
        BigButton(stringResource(R.string.show_qr), enabled = !ui.busy && ui.chainValid) { vm.issue() }
    }
    ui.issued?.let { QrDialog(it, vm::closeQr) }
}

@Composable
private fun QrDialog(p: IssuedPassport, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val bmp = remember(p.qrText) { qrBitmap(p.qrText, 1024) }
    DisposableEffect(Unit) {
        val w = (ctx as? Activity)?.window
        val old = w?.attributes?.screenBrightness
        w?.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
        onDispose { w?.attributes = w.attributes.apply { screenBrightness = old ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
    }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color.White).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(p.passport.vendor.alias + " · " + p.passport.period.fromDay + " → " + p.passport.period.toDay, style = MaterialTheme.typography.titleMedium)
            Image(bmp.asImageBitmap(), contentDescription = stringResource(R.string.show_qr), Modifier.fillMaxWidth().widthIn(min = 300.dp))
            Text(stringResource(R.string.qr_hint), style = MaterialTheme.typography.bodySmall)
            BigOutlinedButton(stringResource(R.string.copy_text)) {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("passport", p.qrText))
            }
            BigButton(stringResource(R.string.close), onClick = onClose)
        }
    }
}
