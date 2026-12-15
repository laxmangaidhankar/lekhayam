package com.dhandrishti.core.crypto

import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec

/** Signs with an ECDSA P-256 key. Returns P1363 (r||s, 64 bytes). Message is hashed with SHA-256 by the signer. */
interface Signer {
    val publicKeyRaw: ByteArray
    suspend fun sign(message: ByteArray): ByteArray
}

/** DER <-> IEEE P1363 conversion for P-256 signatures (spec §6.2). */
object EcdsaFormat {
    private const val N = 32

    fun derToP1363(der: ByteArray): ByteArray {
        var i = 0
        require(der[i++] == 0x30.toByte()) { "not a DER SEQUENCE" }
        i += lenBytes(der, i).second
        val (r, afterR) = readInt(der, i)
        val (s, _) = readInt(der, afterR)
        return toFixed(r) + toFixed(s)
    }

    fun p1363ToDer(sig: ByteArray): ByteArray {
        require(sig.size == 2 * N) { "P1363 signature must be 64 bytes" }
        val r = encInt(sig.copyOfRange(0, N))
        val s = encInt(sig.copyOfRange(N, 2 * N))
        val body = r + s
        return byteArrayOf(0x30) + encLen(body.size) + body
    }

    private fun lenBytes(b: ByteArray, at: Int): Pair<Int, Int> {
        val first = b[at].toInt() and 0xFF
        if (first < 0x80) return first to 1
        val n = first and 0x7F
        var len = 0
        for (k in 1..n) len = (len shl 8) or (b[at + k].toInt() and 0xFF)
        return len to 1 + n
    }

    private fun readInt(b: ByteArray, at: Int): Pair<ByteArray, Int> {
        require(b[at] == 0x02.toByte()) { "expected DER INTEGER" }
        val (len, lb) = lenBytes(b, at + 1)
        val start = at + 1 + lb
        return b.copyOfRange(start, start + len) to start + len
    }

    private fun toFixed(x: ByteArray): ByteArray {
        var v = x
        while (v.size > N && v[0] == 0.toByte()) v = v.copyOfRange(1, v.size)
        require(v.size <= N) { "integer too large" }
        return ByteArray(N - v.size) + v
    }

    private fun encInt(x: ByteArray): ByteArray {
        var v = x
        while (v.size > 1 && v[0] == 0.toByte() && (v[1].toInt() and 0x80) == 0) v = v.copyOfRange(1, v.size)
        if ((v[0].toInt() and 0x80) != 0) v = byteArrayOf(0) + v
        return byteArrayOf(0x02) + encLen(v.size) + v
    }

    private fun encLen(n: Int): ByteArray = if (n < 0x80) byteArrayOf(n.toByte()) else byteArrayOf(0x81.toByte(), n.toByte())
}

object P256 {
    /** SubjectPublicKeyInfo header for an uncompressed P-256 point. */
    private val SPKI_PREFIX = Hex.decode("3059301306072a8648ce3d020106082a8648ce3d030107034200")

    fun publicKeyFromRaw(raw65: ByteArray): ECPublicKey {
        require(raw65.size == 65 && raw65[0] == 0x04.toByte()) { "expected 65-byte uncompressed point" }
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(SPKI_PREFIX + raw65)) as ECPublicKey
    }

    fun rawFromPublicKey(key: ECPublicKey): ByteArray {
        fun fixed(x: BigInteger): ByteArray {
            val b = x.toByteArray()
            return when {
                b.size == 32 -> b
                b.size > 32 -> b.copyOfRange(b.size - 32, b.size)
                else -> ByteArray(32 - b.size) + b
            }
        }
        return byteArrayOf(0x04) + fixed(key.w.affineX) + fixed(key.w.affineY)
    }

    /** keyFingerprint = hex SHA-256 of the 65-byte uncompressed point (spec §6.3). */
    fun fingerprint(raw65: ByteArray): String = Sha256.hex(raw65)

    fun verify(raw65: ByteArray, message: ByteArray, sigP1363: ByteArray): Boolean = runCatching {
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(publicKeyFromRaw(raw65))
            update(message)
            verify(EcdsaFormat.p1363ToDer(sigP1363))
        }
    }.getOrDefault(false)
}
