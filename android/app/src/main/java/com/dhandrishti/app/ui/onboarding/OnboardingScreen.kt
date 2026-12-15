package com.dhandrishti.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.data.LedgerRepository
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.ui.components.BigButton
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {
    fun finish(onDone: () -> Unit) = viewModelScope.launch {
        ledger.ensureGenesis()
        settings.update { it.copy(onboarded = true) }
        onDone()
    }
}

/** Minimal onboarding; the full 7-step flow arrives in phase 14. */
@Composable
fun OnboardingScreen(onDone: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Welcome", style = MaterialTheme.typography.headlineMedium)
        BigButton("Start") { vm.finish(onDone) }
    }
}
