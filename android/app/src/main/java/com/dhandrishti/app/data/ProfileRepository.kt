package com.dhandrishti.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.profileStore by preferencesDataStore(name = "profile")

/** Shop and owner details from registration. Stored only on this phone. */
data class Profile(
    val storeName: String = "",
    val ownerName: String = "",
    val mobile: String = "",
    val address: String = "",
    val businessType: String = "",
) {
    val registered get() = storeName.isNotBlank() && ownerName.isNotBlank() && mobile.length == 10
}

/**
 * Registration and PIN login (offline). The PIN is stored as PBKDF2-SHA256 with a random salt;
 * the owner photo and signature are PNG/JPEG files in the app's private storage.
 */
@Singleton
class ProfileRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val store = stringPreferencesKey("store_name")
        val owner = stringPreferencesKey("owner_name")
        val mobile = stringPreferencesKey("mobile")
        val address = stringPreferencesKey("address")
        val business = stringPreferencesKey("business_type")
        val pinHash = stringPreferencesKey("pin_hash")
        val pinSalt = stringPreferencesKey("pin_salt")
    }

    private val dir get() = File(context.filesDir, "profile").apply { mkdirs() }
    val photoFile get() = File(dir, "owner_photo.jpg")
    val signatureFile get() = File(dir, "signature.png")

    val profile: Flow<Profile> = context.profileStore.data.map {
        Profile(it[K.store] ?: "", it[K.owner] ?: "", it[K.mobile] ?: "", it[K.address] ?: "", it[K.business] ?: "")
    }

    /** True once details and a PIN have been saved. */
    val isRegistered: Flow<Boolean> = context.profileStore.data.map { p ->
        p[K.pinHash] != null && Profile(p[K.store] ?: "", p[K.owner] ?: "", p[K.mobile] ?: "").registered
    }

    suspend fun current(): Profile = profile.first()

    suspend fun saveDetails(p: Profile) {
        context.profileStore.edit {
            it[K.store] = p.storeName.trim(); it[K.owner] = p.ownerName.trim(); it[K.mobile] = p.mobile.trim()
            it[K.address] = p.address.trim(); it[K.business] = p.businessType.trim()
        }
    }

    suspend fun setPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() })
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = withContext(Dispatchers.Default) { hash(pin, salt) }
        context.profileStore.edit {
            it[K.pinSalt] = Base64.getEncoder().encodeToString(salt)
            it[K.pinHash] = Base64.getEncoder().encodeToString(hash)
        }
    }

    suspend fun checkLogin(mobile: String, pin: String): Boolean {
        val p = context.profileStore.data.first()
        if (p[K.mobile] != mobile.trim()) return false
        val salt = p[K.pinSalt]?.let { Base64.getDecoder().decode(it) } ?: return false
        val expected = p[K.pinHash]?.let { Base64.getDecoder().decode(it) } ?: return false
        val got = withContext(Dispatchers.Default) { hash(pin, salt) }
        return java.security.MessageDigest.isEqual(expected, got)
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pin.toCharArray(), salt, 60_000, 256)).encoded

    suspend fun savePhoto(bmp: Bitmap) = withContext(Dispatchers.IO) {
        photoFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }

    suspend fun saveSignature(bmp: Bitmap) = withContext(Dispatchers.IO) {
        signatureFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun photo(): Bitmap? = photoFile.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
    fun signature(): Bitmap? = signatureFile.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
}
