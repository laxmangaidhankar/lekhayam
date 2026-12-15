package com.dhandrishti.app.ui.auth

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dhandrishti.app.R
import com.dhandrishti.app.data.Profile
import com.dhandrishti.app.data.ProfileRepository
import com.dhandrishti.app.ui.components.AppTextField
import com.dhandrishti.app.ui.components.BigButton
import com.dhandrishti.app.ui.components.BigOutlinedButton
import com.dhandrishti.app.ui.components.PinBoxes
import com.dhandrishti.app.ui.components.problemText
import com.dhandrishti.app.ui.theme.Alarm
import com.dhandrishti.app.ui.theme.Hairline
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Muted
import com.dhandrishti.app.ui.theme.Paper
import com.dhandrishti.core.util.Validate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BUSINESS = listOf(R.string.biz_vegetables, R.string.biz_fruits, R.string.biz_kirana, R.string.biz_other)
private const val STEPS = 4

/** Header shared by every step: big serif title, "Step n of 4", four bars. */
@Composable
private fun StepHeader(step: Int, title: String) {
    Text(stringResource(R.string.welcome_big), style = MaterialTheme.typography.displayMedium)
    Text(stringResource(R.string.reg_step_of, step + 1, STEPS).uppercase(), style = MaterialTheme.typography.labelSmall, color = Muted)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(STEPS) { i -> Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= step) Ink else Hairline)) }
    }
    Spacer(Modifier.height(4.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall)
}

/** First run: shop details → owner photo → signature → PIN. Everything stays on this phone. */
@Composable
fun RegistrationScreen(repo: ProfileRepository, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var store by rememberSaveable { mutableStateOf("") }
    var owner by rememberSaveable { mutableStateOf("") }
    var mobile by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var business by rememberSaveable { mutableStateOf("") }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    val sig = remember { SignatureState() }
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { it?.let { b -> photo = b } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { photo = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, it)) { d, _, _ -> d.setTargetSampleSize(4) } }
    }
    fun go(to: Int) { step = to; tried = false }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (step) {
            0 -> {
                StepHeader(0, stringResource(R.string.reg_step_details))
                val storeP = Validate.name(store); val ownerP = Validate.name(owner); val mobileP = Validate.mobile(mobile)
                AppTextField(store, { store = it.take(40) }, stringResource(R.string.reg_store) + " *",
                    error = if (tried || store.isNotEmpty()) problemText(storeP) else null, words = true)
                AppTextField(owner, { owner = it.take(40) }, stringResource(R.string.reg_owner) + " *",
                    error = if (tried || owner.isNotEmpty()) problemText(ownerP) else null, words = true)
                AppTextField(mobile, { v -> mobile = v.filter { it.isDigit() }.take(10) }, stringResource(R.string.reg_mobile) + " *",
                    error = if (tried || mobile.length == 10) problemText(mobileP) else null, hint = stringResource(R.string.reg_mobile_hint),
                    keyboard = KeyboardType.Phone, prefix = "+91 ")
                AppTextField(address, { address = it.take(80) }, stringResource(R.string.reg_address), singleLine = false, words = true)
                Text(stringResource(R.string.reg_business), style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BUSINESS.forEach { id ->
                        val label = stringResource(id)
                        FilterChip(
                            business == label, { business = label }, label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Ink, selectedLabelColor = Paper),
                        )
                    }
                }
                BigButton(stringResource(R.string.next)) {
                    tried = true
                    if (storeP == null && ownerP == null && mobileP == null) go(1)
                }
            }
            1 -> {
                StepHeader(1, stringResource(R.string.reg_step_photo))
                Text(stringResource(R.string.reg_photo_help), style = MaterialTheme.typography.bodyMedium, color = Muted)
                Box(
                    Modifier.size(180.dp).clip(CircleShape).background(Paper).border(1.dp, if (tried && photo == null) Alarm else Ink, CircleShape)
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center,
                ) {
                    photo?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        ?: Icon(Icons.Outlined.Person, null, Modifier.size(90.dp), tint = Hairline)
                }
                if (tried && photo == null) Text(stringResource(R.string.err_required), color = Alarm, modifier = Modifier.align(Alignment.CenterHorizontally))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigOutlinedButton(stringResource(R.string.reg_take_photo), Modifier.weight(1f)) { takePhoto.launch(null) }
                    BigOutlinedButton(stringResource(R.string.reg_pick_photo), Modifier.weight(1f)) {
                        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
                BigButton(stringResource(R.string.next)) { tried = true; if (photo != null) go(2) }
                BackLink { go(0) }
            }
            2 -> {
                StepHeader(2, stringResource(R.string.reg_step_signature))
                Text(stringResource(R.string.reg_signature_help), style = MaterialTheme.typography.bodyMedium, color = Muted)
                SignaturePad(sig)
                if (tried && sig.isEmpty) Text(stringResource(R.string.err_required), color = Alarm)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigOutlinedButton(stringResource(R.string.clear), Modifier.weight(1f)) { sig.clear() }
                    BigButton(stringResource(R.string.next), Modifier.weight(1f)) { tried = true; if (!sig.isEmpty) go(3) }
                }
                BackLink { go(1) }
            }
            else -> {
                StepHeader(3, stringResource(R.string.reg_step_pin))
                Text(stringResource(R.string.reg_pin_help), style = MaterialTheme.typography.bodyMedium, color = Muted)
                val pinP = Validate.pin(pin)
                Text(stringResource(R.string.reg_pin), style = MaterialTheme.typography.titleMedium)
                PinBoxes(pin, { pin = it }, isError = pin.length == 4 && pinP != null)
                if (pin.length == 4 || tried) problemText(pinP)?.let { Text(it, color = Alarm) }
                Text(stringResource(R.string.reg_pin_again), style = MaterialTheme.typography.titleMedium)
                val mismatch = pin2.length == 4 && pin2 != pin
                PinBoxes(pin2, { pin2 = it }, isError = mismatch)
                if (mismatch) Text(stringResource(R.string.reg_pin_mismatch), color = Alarm)
                BigButton(stringResource(R.string.reg_finish), enabled = !saving) {
                    tried = true
                    if (pinP != null || pin2 != pin) return@BigButton
                    saving = true
                    scope.launch {
                        photo?.let { repo.savePhoto(it) }
                        sig.toBitmap()?.let { repo.saveSignature(it) }
                        repo.saveDetails(Profile(store.trim(), owner.trim(), mobile, address.trim(), business))
                        repo.setPin(pin)
                        onDone()
                    }
                }
                BackLink { go(2) }
            }
        }
    }
}

@Composable
private fun BackLink(onClick: () -> Unit) =
    androidx.compose.material3.TextButton(onClick, Modifier.fillMaxWidth()) { Text("← " + stringResource(R.string.back), color = Ink) }

/** Every time the app opens: mobile + 4-digit PIN. 5 wrong tries → wait 30 seconds. */
@Composable
fun LoginScreen(repo: ProfileRepository, profile: Profile, onSuccess: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mobile by remember { mutableStateOf(profile.mobile) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var fails by remember { mutableIntStateOf(0) }
    var lockedUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(lockedUntil) { while (System.currentTimeMillis() < lockedUntil) { now = System.currentTimeMillis(); delay(500) }; now = System.currentTimeMillis() }
    val locked = now < lockedUntil

    fun tryLogin() {
        if (locked || mobile.length != 10 || pin.length != 4) return
        scope.launch {
            if (repo.checkLogin(mobile, pin)) onSuccess()
            else {
                error = true; pin = ""; fails++
                if (fails >= 5) { fails = 0; lockedUntil = System.currentTimeMillis() + 30_000 }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(profile.storeName.uppercase(), style = MaterialTheme.typography.labelSmall, color = Muted)
        Column {
            Text(stringResource(R.string.welcome_back), style = MaterialTheme.typography.headlineLarge)
            Text(profile.ownerName.substringBefore(' ') + ".", style = MaterialTheme.typography.displayMedium)
        }
        Spacer(Modifier.height(8.dp))
        AppTextField(mobile, { v -> mobile = v.filter { it.isDigit() }.take(10); error = false }, stringResource(R.string.reg_mobile),
            error = if (mobile.isNotEmpty() && mobile.length < 10) stringResource(R.string.err_bad_mobile) else null,
            keyboard = KeyboardType.Phone, prefix = "+91 ")
        Text(stringResource(R.string.login_help), style = MaterialTheme.typography.titleMedium)
        PinBoxes(pin, { pin = it; error = false; if (it.length == 4) tryLogin() }, Modifier.focusRequester(focus), isError = error)
        when {
            locked -> Text(stringResource(R.string.err_login_locked, ((lockedUntil - now) / 1000 + 1).toInt()), color = Alarm, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            error -> Text(stringResource(R.string.login_wrong), color = Alarm, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        BigButton(stringResource(R.string.login), enabled = !locked && mobile.length == 10 && pin.length == 4) { tryLogin() }
    }
}
