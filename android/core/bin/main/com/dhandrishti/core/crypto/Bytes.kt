package com.dhandrishti.core.crypto

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Hex {
    private val DIGITS = "0123456789abcdef".toCharArray()
    fun encode(b: ByteArray): String = buildString(b.size * 2) {
        for (x in b) { append(DIGITS[(x.toInt() shr 4) and 0xF]); append(DIGITS[x.toInt() and 0xF]) }
    }
    fun decode(s: String): ByteArray {
        require(s.length % 2 == 0) { "odd hex length" }
        return ByteArray(s.length / 2) { i -> s.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }
}

object B64u {
    fun encode(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    fun decode(s: String): ByteArray = Base64.getUrlDecoder().decode(s)
}

object Sha256 {
    fun of(vararg parts: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").run { parts.forEach { update(it) }; digest() }
    fun hex(vararg parts: ByteArray): String = Hex.encode(of(*parts))
}

object Hmac {
    fun sha256Hex(key: ByteArray, data: String): String =
        Hex.encode(Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); doFinal(data.toByteArray(Charsets.UTF_8)) })

    /** Spec §5.2: serialHash = HMAC-SHA256(deviceSalt, serial) hex, first 32 chars. */
    fun shortHash(key: ByteArray, data: String): String = sha256Hex(key, data).take(32)
}
