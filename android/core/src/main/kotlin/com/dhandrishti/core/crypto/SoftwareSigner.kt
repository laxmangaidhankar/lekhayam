package com.dhandrishti.core.crypto

import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec

/** JVM software P-256 signer. Used by tests and golden-vector generation, never for the real ledger. */
class SoftwareSigner(private val privateKey: PrivateKey, override val publicKeyRaw: ByteArray) : Signer {
    override suspend fun sign(message: ByteArray): ByteArray = signBlocking(message)

    fun signBlocking(message: ByteArray): ByteArray {
        val der = Signature.getInstance("SHA256withECDSA").run { initSign(privateKey); update(message); sign() }
        return EcdsaFormat.derToP1363(der)
    }

    val privateKeyPkcs8: ByteArray get() = privateKey.encoded

    companion object {
        fun generate(): SoftwareSigner {
            val kp: KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
            return SoftwareSigner(kp.private, P256.rawFromPublicKey(kp.public as ECPublicKey))
        }

        fun fromPkcs8(pkcs8: ByteArray, publicKeyRaw: ByteArray): SoftwareSigner =
            SoftwareSigner(KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(pkcs8)), publicKeyRaw)
    }
}
