package com.dhandrishti.core.passport

import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.crypto.P256
import com.dhandrishti.core.crypto.Signer
import com.dhandrishti.core.json.CanonicalJson
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/** Passport signing (spec §11.2). */
object PassportSigning {
    private val DOMAIN = "DD-PASSPORT-v1\n".toByteArray(Charsets.US_ASCII)
    const val EXPIRY_MS = 30L * 24 * 60 * 60 * 1000

    fun canonical(p: Passport): ByteArray = CanonicalJson.encode(Passport.serializer(), p)

    fun message(canonicalPayload: ByteArray): ByteArray = DOMAIN + canonicalPayload

    suspend fun sign(p: Passport, signer: Signer): SignedPassport {
        val bytes = canonical(p)
        return SignedPassport(bytes, signer.publicKeyRaw, signer.sign(message(bytes)))
    }

    fun verify(sp: SignedPassport): Boolean = P256.verify(sp.publicKeyRaw, message(sp.payload), sp.signature)
}

class SignedPassport(val payload: ByteArray, val publicKeyRaw: ByteArray, val signature: ByteArray)

/** "DD1." + b64u(deflateRaw(payload)) + "." + b64u(pub65) + "." + b64u(sigP1363)  (spec §11.3) */
object QrCodec {
    const val PREFIX = "DD1."

    fun encode(sp: SignedPassport): String =
        PREFIX + B64u.encode(deflateRaw(sp.payload)) + "." + B64u.encode(sp.publicKeyRaw) + "." + B64u.encode(sp.signature)

    fun decode(text: String): SignedPassport {
        val t = text.trim()
        require(t.startsWith(PREFIX)) { "not a DD1 passport" }
        val parts = t.removePrefix(PREFIX).split('.')
        require(parts.size == 3) { "expected 3 parts" }
        return SignedPassport(inflateRaw(B64u.decode(parts[0])), B64u.decode(parts[1]), B64u.decode(parts[2]))
    }

    fun deflateRaw(b: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_COMPRESSION, true)
        d.setInput(b); d.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return out.toByteArray()
    }

    fun inflateRaw(b: ByteArray, maxBytes: Int = 64 * 1024): ByteArray {
        val i = Inflater(true)
        i.setInput(b)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!i.finished()) {
            val n = i.inflate(buf)
            if (n == 0 && (i.needsInput() || i.needsDictionary())) break
            out.write(buf, 0, n)
            require(out.size() <= maxBytes) { "payload too large" }
        }
        i.end()
        return out.toByteArray()
    }
}
