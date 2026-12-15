package com.dhandrishti.core

import com.dhandrishti.core.chain.ChainFailure
import com.dhandrishti.core.chain.ChainRow
import com.dhandrishti.core.chain.ChainVerifier
import com.dhandrishti.core.chain.HashChain
import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.crypto.EcdsaFormat
import com.dhandrishti.core.crypto.Hex
import com.dhandrishti.core.crypto.P256
import com.dhandrishti.core.crypto.Sha256
import com.dhandrishti.core.crypto.SoftwareSigner
import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Evidence
import com.dhandrishti.core.model.KeyInitPayload
import com.dhandrishti.core.model.LedgerPayload
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.model.Payloads
import com.dhandrishti.core.model.SalePayload
import com.dhandrishti.core.model.SecurityLevel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

object ChainFixture {
    fun payloads(fp: String): List<LedgerPayload> = listOf(
        KeyInitPayload(EntryType.KEY_INIT, 1765000000000, fp, SecurityLevel.TEE, "1.0.0"),
        SalePayload(EntryType.SALE, 1765000100000, 5000, "b1-test", 12000, PaymentMode.CASH, cashPaise = 12000,
            source = CaptureSource.AUTO, confidenceBp = 9000, evidence = Evidence(scaleGrams = 1500, speechAmountPaise = 12000, speechIntent = "CASH")),
        SalePayload(EntryType.SALE, 1765000200000, 105000, "b1-test", 8000, PaymentMode.UPI, upiPaise = 8000,
            source = CaptureSource.AUTO, confidenceBp = 9500, evidence = Evidence(upiAmountPaise = 8000, upiRefHash = "ab12")),
    )

    fun build(signer: SoftwareSigner): List<ChainRow> {
        var prev = HashChain.GENESIS_PREV_HEX
        return payloads(P256.fingerprint(signer.publicKeyRaw)).mapIndexed { i, p ->
            val b = HashChain.build(i.toLong(), prev, Payloads.canonicalBytes(p))
            prev = b.entryHashHex
            ChainRow(b.seq, b.payloadJson, b.payloadHashHex, b.prevHashHex, b.entryHashHex, B64u.encode(signer.signBlocking(b.entryHash)))
        }
    }
}

class EcdsaAndChainTest {
    private val signer = SoftwareSigner.generate()

    @Test fun derP1363RoundTrip() {
        repeat(50) {
            val msg = Sha256.of(byteArrayOf(it.toByte()))
            val p1363 = signer.signBlocking(msg)
            assertEquals(64, p1363.size)
            assertArrayEquals(p1363, EcdsaFormat.derToP1363(EcdsaFormat.p1363ToDer(p1363)))
            assertTrue(P256.verify(signer.publicKeyRaw, msg, p1363))
        }
    }

    @Test fun derWithHighBitAndShortInts() {
        val r = ByteArray(32).also { it[0] = 0x80.toByte(); it[31] = 1 }
        val s = ByteArray(32).also { it[31] = 7 } // leading zeros → short DER integer
        val der = EcdsaFormat.p1363ToDer(r + s)
        assertEquals("3026022100" + Hex.encode(r) + "020107", Hex.encode(der))
        assertArrayEquals(r + s, EcdsaFormat.derToP1363(der))
    }

    @Test fun validChainVerifies() {
        val rows = ChainFixture.build(signer)
        val report = ChainVerifier.verify(rows, signer.publicKeyRaw)
        assertTrue(report.valid); assertEquals(3, report.length); assertEquals(rows.last().entryHashHex, report.headHashHex)
    }

    @Test fun alteredAmountDetected() {
        val rows = ChainFixture.build(signer).toMutableList()
        rows[1] = rows[1].copy(payloadJson = rows[1].payloadJson.replace("\"amountPaise\":12000", "\"amountPaise\":120000"))
        val r = ChainVerifier.verify(rows, signer.publicKeyRaw)
        assertFalse(r.valid); assertEquals(1L, r.firstBadSeq); assertEquals(ChainFailure.PAYLOAD_ALTERED, r.reason)
    }

    @Test fun recomputedPayloadHashStillCaught() {
        val rows = ChainFixture.build(signer).toMutableList()
        val json = rows[1].payloadJson.replace("12000", "120000")
        rows[1] = rows[1].copy(payloadJson = json, payloadHashHex = Sha256.hex(json.toByteArray()))
        assertEquals(ChainFailure.ENTRY_HASH_MISMATCH, ChainVerifier.verify(rows, signer.publicKeyRaw).reason)
    }

    @Test fun fullyRecomputedEntryNeedsTheKey() {
        val rows = ChainFixture.build(signer).toMutableList()
        val json = rows[2].payloadJson.replace("8000", "80000")
        val b = HashChain.build(2, rows[2].prevHashHex, json.toByteArray())
        rows[2] = rows[2].copy(payloadJson = json, payloadHashHex = b.payloadHashHex, entryHashHex = b.entryHashHex)
        val r = ChainVerifier.verify(rows, signer.publicKeyRaw)
        assertEquals(ChainFailure.BAD_SIGNATURE, r.reason); assertEquals(2L, r.firstBadSeq)
    }

    @Test fun deletedEntryDetected() {
        val rows = ChainFixture.build(signer).filter { it.seq != 1L }
        assertEquals(ChainFailure.SEQ_GAP, ChainVerifier.verify(rows, signer.publicKeyRaw).reason)
    }

    @Test fun wrongKeyFails() {
        val rows = ChainFixture.build(signer)
        assertEquals(ChainFailure.BAD_SIGNATURE, ChainVerifier.verify(rows, SoftwareSigner.generate().publicKeyRaw).reason)
    }

    @Test fun payloadDecodeRoundTrip() {
        val p = ChainFixture.payloads("ff")[1]
        val decoded = Payloads.decode(Payloads.canonicalBytes(p).toString(Charsets.UTF_8))
        assertEquals(p, decoded)
    }
}
