package com.dhandrishti.core

import com.dhandrishti.core.fusion.FusionEngine
import com.dhandrishti.core.fusion.Intent
import com.dhandrishti.core.fusion.NoteSeen
import com.dhandrishti.core.fusion.Resolution
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.fusion.Signal
import com.dhandrishti.core.fusion.SpeechAmount
import com.dhandrishti.core.fusion.UpiCredit
import com.dhandrishti.core.llm.LlmDecision
import com.dhandrishti.core.llm.ResolverProtocol
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.PaymentMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolverProtocolTest {
    private val signals: List<Signal> = listOf(SpeechAmount(0, 15000), NoteSeen(100, 100, 1))
    private val base: SaleDraft = (FusionEngine.resolve(signals) as Resolution.Resolved).draft

    @Test fun parsesJsonInsideProse() {
        val d = ResolverProtocol.parse("Sure! ```json\n{\"type\":\"SALE\",\"mode\":\"CASH\",\"amountPaise\":15000,\"confidenceBp\":8000,\"reason\":\"spoken\"}\n```")
        assertEquals(LlmDecision("SALE", "CASH", 15000, 8000, "spoken"), d)
    }

    @Test fun rejectsUnknownKeysAndBadJson() {
        assertNull(ResolverProtocol.parse("{\"type\":\"SALE\",\"mode\":\"CASH\",\"amountPaise\":1,\"confidenceBp\":1,\"reason\":\"\",\"x\":1}"))
        assertNull(ResolverProtocol.parse("{\"type\":\"SALE\",\"mode\":\"CASH\",\"amountPaise\":15000.5,\"confidenceBp\":1,\"reason\":\"\"}"))
        assertNull(ResolverProtocol.parse("no json"))
    }

    @Test fun acceptsSupportedAmountAndMarksLlm() {
        val d = ResolverProtocol.toDraft(LlmDecision("SALE", "CASH", 15000, 9900, "r"), signals, base, emptyMap())
        assertNotNull(d)
        assertEquals(9000, d!!.confidenceBp) // capped
        assertTrue(d.evidence.llmUsed)
        assertEquals(15000L, d.cashPaise)
    }

    @Test fun rejectsInventedAmount() {
        assertNull(ResolverProtocol.toDraft(LlmDecision("SALE", "CASH", 12500, 8000, "r"), signals, base, emptyMap()))
    }

    @Test fun rejectsNoneAndInconsistentModes() {
        assertNull(ResolverProtocol.toDraft(LlmDecision("NONE", "CASH", 15000, 8000, "r"), signals, base, emptyMap()))
        assertNull(ResolverProtocol.toDraft(LlmDecision("SALE", "UDHAAR", 15000, 8000, "r"), signals, base, emptyMap()))
        assertNull(ResolverProtocol.toDraft(LlmDecision("SALE", "BITCOIN", 15000, 8000, "r"), signals, base, emptyMap()))
        assertNull(ResolverProtocol.toDraft(LlmDecision("UDHAAR_GIVEN", "UDHAAR", 15000, 8000, "r"), signals, base, emptyMap()))
    }

    @Test fun mixedNeedsUpi() {
        val s = listOf(UpiCredit(0, 5000), NoteSeen(100, 100, 1))
        val b = (FusionEngine.resolve(s) as Resolution.Resolved).draft
        val d = ResolverProtocol.toDraft(LlmDecision("SALE", "MIXED", 15000, 8000, "r"), s, b, emptyMap())!!
        assertEquals(5000L, d.upiPaise); assertEquals(10000L, d.cashPaise)
        assertNull(ResolverProtocol.toDraft(LlmDecision("SALE", "MIXED", 15000, 8000, "r"), signals, base, emptyMap()))
    }

    @Test fun udhaarNeedsSpokenIntentAndCustomer() {
        val s = listOf(SpeechAmount(0, 20000, Intent.UDHAAR, customerName = "Sham"))
        val b = (FusionEngine.resolve(s) as Resolution.Resolved).draft
        assertEquals(EntryType.UDHAAR_GIVEN, ResolverProtocol.toDraft(LlmDecision("UDHAAR_GIVEN", "UDHAAR", 20000, 8000, "r"), s, b, emptyMap())!!.type)
        assertEquals(PaymentMode.UDHAAR, b.mode)
    }

    @Test fun userMessageHasNoNames() {
        val s = listOf(SpeechAmount(0, 20000, Intent.UDHAAR, customerName = "Sham"), UpiCredit(0, 100, payerName = "RAMESH K", refHash = "abc"))
        val msg = ResolverProtocol.userMessage(s, base, emptyMap(), transcript = null)
        assertFalse(msg.contains("Sham")); assertFalse(msg.contains("RAMESH")); assertFalse(msg.contains("abc"))
        assertTrue(msg.contains("\"customerMentioned\":true"))
    }
}
