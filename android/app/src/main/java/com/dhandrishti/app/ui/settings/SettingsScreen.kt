package com.dhandrishti.app.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dhandrishti.app.R
import com.dhandrishti.app.data.Profile
import com.dhandrishti.app.data.ProfileRepository
import com.dhandrishti.app.data.Settings
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.components.KeyValue
import com.dhandrishti.app.ui.components.SectionCard
import com.dhandrishti.core.model.Lang
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val settingsRepo: SettingsRepository, profiles: ProfileRepository) : ViewModel() {
    val settings = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
    val profile = profiles.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Profile())
    val photo = profiles.photo()
    val signature = profiles.signature()
    /** Language for listening and for the spoken readback. */
    fun setLang(l: Lang) = viewModelScope.launch { settingsRepo.update { it.copy(lang = l, asrLang = l) } }
}

@Composable
fun SettingsScreen(onSetupCamera: () -> Unit, onLock: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val p by vm.profile.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.headlineMedium)
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                vm.photo?.let { Image(it.asImageBitmap(), null, Modifier.size(72.dp).clip(CircleShape), contentScale = ContentScale.Crop) }
                Column { Text(p.storeName, style = MaterialTheme.typography.titleLarge); Text(p.ownerName) }
            }
            KeyValue(stringResource(R.string.reg_mobile), p.mobile)
            if (p.address.isNotBlank()) KeyValue(stringResource(R.string.reg_address), p.address)
            if (p.businessType.isNotBlank()) KeyValue(stringResource(R.string.reg_business), p.businessType)
            vm.signature?.let {
                Text(stringResource(R.string.receipt_signature), style = MaterialTheme.typography.bodySmall)
                Image(it.asImageBitmap(), null, Modifier.height(60.dp).width(180.dp).background(Color.White))
            }
        }
        BigButton(stringResource(R.string.calib_title), onClick = onSetupCamera)
        SectionCard {
            Text(stringResource(R.string.speech_language), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Lang.MR to "मराठी", Lang.HI to "हिंदी", Lang.EN to "English").forEach { (l, name) ->
                    FilterChip(s.lang == l, { vm.setLang(l) }, label = { Text(name) })
                }
            }
        }
        BigOutlinedButton(stringResource(R.string.lock_app), onClick = onLock)
    }
}
