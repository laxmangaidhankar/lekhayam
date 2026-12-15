package com.dhandrishti.core

import com.dhandrishti.core.chain.ChainReport
import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.crypto.P256
import com.dhandrishti.core.crypto.SoftwareSigner
import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.ledger.SeqPayload
import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Evidence
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.model.SalePayload
import com.dhandrishti.core.model.StockPayload
import com.dhandrishti.core.passport.Aggregates
import com.dhandrishti.core.passport.Device
import com.dhandrishti.core.passport.Passport
import com.dhandrishti.core.passport.PassportBuilder
import com.dhandrishti.core.passport.PassportSigning
import com.dhandrishti.core.passport.QrCodec
import com.dhandrishti.core.passport.Vendor
import com.dhandrishti.core.plausibility.Band
import com.dhandrishti.core.plausibility.PlausibilityEngine
import com.dhandrishti.core.plausibility.PlausibilityInput
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

object PassportFixture {
    val from: LocalDate = LocalDate.of(2026, 11, 20)
    val to: LocalDate = LocalDate.of(2026, 12, 19)

    /** 20 active days of sales with a deterministic pattern, plus stock purchases and udhaar. */
    fun view(): LedgerView {
        val rows = ArrayList<SeqPayload>()
        var seq = 1L
        for (d in 0 until 20) {
            val day = from.plusDays(d.toLong())
            val base = day.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            for (k in 0 until 10) {
                val amount = 10000L + (d * 37 + k * 53) % 9000 * 10
                val upi = k % 3 == 0
                rows += SeqPayload(seq++, SalePayload(EntryType.SALE, base + k * 600_000L, k * 600_000L, "b$d", amount,
                    if (upi) PaymentMode.UPI else PaymentMode.CASH, cashPaise = if (upi) 0 else amount, upiPaise = if (upi) amount else 0,
                    source = if (k == 9) CaptureSource.MANUAL else CaptureSource.AUTO, confidenceBp = 9000, evidence = Evidence()))
            }
            if (d % 5 == 0) rows += SeqPayload(seq++, StockPayload(EntryType.STOCK_PURCHASE, base, 0, "b$d", 400000, emptyList(), null, CaptureSource.MANUAL))
            if (d % 4 == 0) rows += SeqPayload(seq++, SalePayload(EntryType.UDHAAR_GIVEN, base + 1, 1, "b$d", 5000, PaymentMode.UDHAAR, customerId = "c1", source = CaptureSource.AUTO, confidenceBp = 8000, evidence = Evidence()))
            if (d % 4 == 2) rows += SeqPayload(seq++, SalePayload(EntryType.UDHAAR_REPAID, base + 2, 2, "b$d", 4000, PaymentMode.CASH, cashPaise = 4000, customerId = "c1", source = CaptureSource.AUTO, confidenceBp = 8000, evidence = Evidence()))
        }
        return LedgerView(rows, ZoneOffset.UTC)
    }

    fun passport(signerRaw: ByteArray): Passport {
        val v = view()
        val trust = PlausibilityEngine.evaluate(PlausibilityInput(v, true, null, from, to))
        return PassportBuilder.build(
            v, from, to, Vendor("Sunita V.", city = "Pune"),
            ChainReport(true, 260, "ab".repeat(32)), trust,
            Device(P256.fingerprint(signerRaw), "TEE", "1.0.0"),
            nowMs = 1766100000000, pid = "00000000-0000-4000-8000-000000000001",
        )
    }
}

class PassportTest {
    @Test fun aggregatesAreIntegerAndConsistent() {
        val r = Aggregates.compute(PassportFixture.view(), PassportFixture.from, PassportFixture.to)
        val m = r.metrics
        assertEquals(20, m.activeDays)
        assertEquals(m.totalSalesPaise / 20, m.avgDailySalesPaise)
        assertEquals(10000, m.cashShareBp + m.upiShareBp)
        assertEquals(1600000L, m.stockPurchasesPaise)
        assertEquals(5 * 5000L - 5 * 4000L, m.udhaarOutstandingPaise)
        assertTrue(m.p10DailySalesPaise <= m.medianDailySalesPaise)
        assertEquals(205, m.salesCount)
    }

    @Test fun percentiles() {
        assertEquals(1L, Aggregates.percentileNearestRank(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), 10))
        assertEquals(2L, Aggregates.percentileNearestRank(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11), 10))
        assertEquals(5L, Aggregates.median(listOf(4, 6)))
    }

    @Test fun signVerifyAndQrRoundTrip() = runTest {
        val signer = SoftwareSigner.generate()
        val p = PassportFixture.passport(signer.publicKeyRaw)
        val sp = PassportSigning.sign(p, signer)
        val qr = QrCodec.encode(sp)
        assertTrue("QR length ${qr.length}", qr.length in 300..1200)
        val back = QrCodec.decode(qr)
        assertArrayEquals(sp.payload, back.payload)
        assertTrue(PassportSigning.verify(back))
        val tampered = com.dhandrishti.core.passport.SignedPassport(
            String(back.payload).replace("\"trustScore\":${p.integrity.trustScore}", "\"trustScore\":99").toByteArray(), back.publicKeyRaw, back.signature)
        assertFalse(PassportSigning.verify(tampered))
        assertEquals(Band.HIGH.name, p.integrity.band) // 20 active days ≥ 14 and manual share ~10% → no penalties
    }

    private val file = File(TestSupport.vectorsDir, "passport_sig.json")

    @Test fun passportVector() = runTest {
        if (TestSupport.regen || !file.exists()) {
            val signer = SoftwareSigner.generate()
            val p = PassportFixture.passport(signer.publicKeyRaw)
            val sp = PassportSigning.sign(p, signer)
            file.writeText(TestSupport.prettyJson.encodeToString(JsonObject.serializer(), buildJsonObject {
                put("spec", "DhanDrishti_SPEC.md §11 — test-only key, never used on a device")
                put("qr", QrCodec.encode(sp))
                put("publicKeyRawB64u", B64u.encode(signer.publicKeyRaw))
                put("keyFp", P256.fingerprint(signer.publicKeyRaw))
                put("payloadCanonical", sp.payload.toString(Charsets.UTF_8))
                put("validAtMs", p.issuedAtMs + 1000)
                put("expiredAtMs", p.expiresAtMs + 1)
            }) + "\n")
        }
        val v = Json.parseToJsonElement(file.readText()).jsonObject
        val sp = QrCodec.decode(v.getValue("qr").jsonPrimitive.content)
        assertTrue(PassportSigning.verify(sp))
        assertEquals(v.getValue("payloadCanonical").jsonPrimitive.content, sp.payload.toString(Charsets.UTF_8))
        val p = Json.decodeFromString(Passport.serializer(), sp.payload.toString(Charsets.UTF_8))
        assertEquals(v.getValue("keyFp").jsonPrimitive.content, p.device.keyFp)
        assertTrue(v.getValue("validAtMs").jsonPrimitive.long < p.expiresAtMs)
        assertArrayEquals(sp.payload, PassportSigning.canonical(p))
    }
}
