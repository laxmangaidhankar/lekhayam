package com.dhandrishti.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dhandrishti.app.data.db.AppDatabase
import com.dhandrishti.app.data.db.LedgerEntity
import com.dhandrishti.app.security.KeystoreSigner
import com.dhandrishti.core.chain.ChainRow
import com.dhandrishti.core.chain.ChainVerifier
import com.dhandrishti.core.chain.HashChain
import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.crypto.P256
import com.dhandrishti.core.crypto.Sha256
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Spec §18 "app (instrumented)": Keystore key + sign + verify; Room append; ChainVerifier over Room. */
@RunWith(AndroidJUnit4::class)
class TrustLayerInstrumentedTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun keystoreSignVerify() = runBlocking {
        val signer = KeystoreSigner()
        signer.ensureKey(ByteArray(32) { it.toByte() })
        val msg = Sha256.of("hello".toByteArray())
        val sig = signer.sign(msg)
        assertEquals(64, sig.size)
        assertTrue(P256.verify(signer.publicKeyRaw, msg, sig))
        assertTrue(signer.certificateChain().isNotEmpty())
    }

    @Test fun roomChainVerifies() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).build()
        val signer = KeystoreSigner().also { it.ensureKey(ByteArray(32)) }
        var prev = HashChain.GENESIS_PREV_HEX
        for (seq in 0L..4L) {
            val b = HashChain.build(seq, prev, """{"n":$seq,"type":"SALE"}""".toByteArray())
            db.ledgerDao().insert(LedgerEntity(seq, "id$seq", "SALE", b.payloadJson, b.payloadHashHex, b.prevHashHex, b.entryHashHex, B64u.encode(signer.sign(b.entryHash)), 0))
            prev = b.entryHashHex
        }
        val rows = db.ledgerDao().all().map { ChainRow(it.seq, it.payloadJson, it.payloadHashHex, it.prevHashHex, it.entryHashHex, it.sigB64u) }
        assertTrue(ChainVerifier.verify(rows, signer.publicKeyRaw).valid)
        db.openHelper.writableDatabase.execSQL("UPDATE ledger SET payloadJson = '{\"n\":99,\"type\":\"SALE\"}' WHERE seq = 3")
        val tampered = db.ledgerDao().all().map { ChainRow(it.seq, it.payloadJson, it.payloadHashHex, it.prevHashHex, it.entryHashHex, it.sigB64u) }
        val r = ChainVerifier.verify(tampered, signer.publicKeyRaw)
        assertFalse(r.valid); assertEquals(3L, r.firstBadSeq)
        db.close()
    }
}
