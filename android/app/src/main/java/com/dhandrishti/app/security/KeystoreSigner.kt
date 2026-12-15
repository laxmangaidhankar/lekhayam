package com.dhandrishti.app.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Log
import com.dhandrishti.core.crypto.EcdsaFormat
import com.dhandrishti.core.crypto.P256
import com.dhandrishti.core.crypto.Signer
import com.dhandrishti.core.model.SecurityLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hardware-backed P-256 device key (spec §6.3). No user-auth requirement: signing must be automatic.
 * Tries StrongBox first, then TEE.
 */
@Singleton
class KeystoreSigner @Inject constructor() : Signer {
    private val ks: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    fun hasKey(): Boolean = ks.containsAlias(ALIAS)

    /** Creates the key if missing. Returns its security level. */
    suspend fun ensureKey(challenge: ByteArray): SecurityLevel = withContext(Dispatchers.Default) {
        if (!hasKey()) {
            val created = generate(challenge, strongBox = true) || generate(challenge, strongBox = false)
            check(created) { "Could not create a device key" }
        }
        securityLevel()
    }

    private fun generate(challenge: ByteArray, strongBox: Boolean): Boolean {
        if (strongBox && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        // Some devices reject attestation; fall back to a key without it rather than failing onboarding.
        for (withAttestation in listOf(true, false)) {
            try {
                val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .apply { if (withAttestation) setAttestationChallenge(challenge) }
                    .apply { if (strongBox) setIsStrongBoxBacked(true) }
                    .build()
                KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE).run { initialize(spec); generateKeyPair() }
                return true
            } catch (e: StrongBoxUnavailableException) {
                return false
            } catch (e: Exception) {
                Log.w(TAG, "keygen strongBox=$strongBox attestation=$withAttestation failed: ${e.javaClass.simpleName}")
                runCatching { ks.deleteEntry(ALIAS) }
            }
        }
        return false
    }

    private fun privateKey(): PrivateKey = ks.getKey(ALIAS, null) as PrivateKey

    override val publicKeyRaw: ByteArray
        get() = P256.rawFromPublicKey(ks.getCertificate(ALIAS).publicKey as ECPublicKey)

    val fingerprint: String get() = P256.fingerprint(publicKeyRaw)

    /** SHA256withECDSA over [message]; returns P1363 r||s (64 bytes). */
    override suspend fun sign(message: ByteArray): ByteArray = withContext(Dispatchers.Default) {
        val der = Signature.getInstance("SHA256withECDSA").run { initSign(privateKey()); update(message); sign() }
        EcdsaFormat.derToP1363(der)
    }

    fun securityLevel(): SecurityLevel {
        val key = privateKey()
        val info = KeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE).getKeySpec(key, KeyInfo::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            when (info.securityLevel) {
                KeyProperties.SECURITY_LEVEL_STRONGBOX -> SecurityLevel.STRONGBOX
                KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT, KeyProperties.SECURITY_LEVEL_UNKNOWN_SECURE -> SecurityLevel.TEE
                else -> SecurityLevel.SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            if (info.isInsideSecureHardware) SecurityLevel.TEE else SecurityLevel.SOFTWARE
        }
    }

    /** Attestation certificate chain, leaf first, as DER bytes. */
    fun certificateChain(): List<ByteArray> = ks.getCertificateChain(ALIAS)?.map { it.encoded } ?: emptyList()

    companion object {
        const val ALIAS = "dd_signing_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TAG = "KeystoreSigner"
    }
}
