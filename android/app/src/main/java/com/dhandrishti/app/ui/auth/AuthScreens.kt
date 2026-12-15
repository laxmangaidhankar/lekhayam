package com.dhandrishti.app.ui.auth

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.data.Profile
import com.dhandrishti.app.data.ProfileRepository
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.theme.Alarm
import kotlinx.coroutines.launch

private val BUSINESS = listOf(R.string.biz_vegetables, R.string.biz_fruits, R.string.biz_kirana, R.string.biz_other)

/** First run: shop details → owner photo → signature → PIN. Everything stays on this phone. */
@Composable
fun RegistrationScreen(repo: ProfileRepository, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var store by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var business by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    val sig = remember { SignatureState() }
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { it?.let { b -> photo = b } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { photo = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, it)) { d, _, _ -> d.setTargetSampleSize(4) } }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.reg_title, stringResource(R.string.app_name)), style = MaterialTheme.typography.headlineMedium)
        LinearProgressIndicator(progress = { (step + 1) / 4f }, modifier = Modifier.fillMaxWidth())
        when (step) {
            0 -> {
                Text(stringResource(R.string.reg_step_details), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(store, { store = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.reg_store) + " *") }, singleLine = true)
                OutlinedTextField(owner, { owner = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.reg_owner) + " *") }, singleLine = true)
                OutlinedTextField(mobile, { v -> mobile = v.filter { it.isDigit() }.take(10) }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.reg_mobile) + " *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.reg_address)) })
                Text(stringResource(R.string.reg_business), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BUSINESS.forEach { id -> val label = stringResource(id); FilterChip(business == label, { business = label }, label = { Text(label) }) }
                }
                BigButton(stringResource(R.string.next), enabled = store.isNotBlank() && owner.isNotBlank() && mobile.length == 10) { step = 1 }
            }
            1 -> {
                Text(stringResource(R.string.reg_step_photo), style = MaterialTheme.typography.titleMedium)
                photo?.let { Image(it.asImageBitmap(), null, Modifier.size(160.dp).clip(CircleShape).align(Alignment.CenterHorizontally), contentScale = ContentScale.Crop) }
                BigOutlinedButton(stringResource(R.string.reg_take_photo)) { takePhoto.launch(null) }
                BigOutlinedButton(stringResource(R.string.reg_pick_photo)) { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                BigButton(stringResource(R.string.next), enabled = photo != null) { step = 2 }
                BigOutlinedButton(stringResource(R.string.back)) { step = 0 }
            }
            2 -> {
                Text(stringResource(R.string.reg_step_signature), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.reg_signature_help), style = MaterialTheme.typography.bodySmall)
                SignaturePad(sig)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigOutlinedButton(stringResource(R.string.clear), Modifier.weight(1f)) { sig.clear() }
                    BigButton(stringResource(R.string.next), Modifier.weight(1f), enabled = !sig.isEmpty) { step = 3 }
                }
                BigOutlinedButton(stringResource(R.string.back)) { step = 1 }
            }
            else -> {
                Text(stringResource(R.string.reg_step_pin), style = MaterialTheme.typography.titleMedium)
                PinField(pin, { pin = it }, stringResource(R.string.reg_pin))
                PinField(pin2, { pin2 = it }, stringResource(R.string.reg_pin_again))
                error?.let { Text(it, color = Alarm) }
                val mismatch = stringResource(R.string.reg_pin_mismatch)
                BigButton(stringResource(R.string.reg_finish), enabled = pin.length == 4 && pin2.length == 4) {
                    if (pin != pin2) { error = mismatch; return@BigButton }
                    scope.launch {
                        photo?.let { repo.savePhoto(it) }
                        sig.toBitmap()?.let { repo.saveSignature(it) }
                        repo.saveDetails(Profile(store, owner, mobile, address, business))
                        repo.setPin(pin)
                        onDone()
                    }
                }
                BigOutlinedButton(stringResource(R.string.back)) { step = 2 }
            }
        }
    }
}

@Composable
fun PinField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value, { v -> onChange(v.filter { it.isDigit() }.take(4)) }, Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), textStyle = MaterialTheme.typography.headlineMedium)
}

/** Every time the app opens: mobile number + 4-digit PIN. */
@Composable
fun LoginScreen(repo: ProfileRepository, profile: Profile, onSuccess: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mobile by remember { mutableStateOf(profile.mobile) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val photo = remember { repo.photo() }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        photo?.let { Image(it.asImageBitmap(), null, Modifier.size(120.dp).clip(CircleShape), contentScale = ContentScale.Crop) }
        Text(profile.storeName, style = MaterialTheme.typography.headlineMedium)
        Text(profile.ownerName, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(mobile, { v -> mobile = v.filter { it.isDigit() }.take(10) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.reg_mobile)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        PinField(pin, { pin = it; error = false }, stringResource(R.string.login_pin))
        if (error) Text(stringResource(R.string.login_wrong), color = Alarm)
        BigButton(stringResource(R.string.login), enabled = mobile.length == 10 && pin.length == 4) {
            scope.launch { if (repo.checkLogin(mobile, pin)) onSuccess() else { error = true; pin = "" } }
        }
    }
}
