package com.dhandrishti.core

import com.dhandrishti.core.fusion.CloseReason
import com.dhandrishti.core.fusion.CommitAction
import com.dhandrishti.core.fusion.CommitPolicy
import com.dhandrishti.core.fusion.FusionCase
import com.dhandrishti.core.fusion.FusionEngine
import com.dhandrishti.core.fusion.FusionEvent
import com.dhandrishti.core.fusion.Resolution
import com.dhandrishti.core.fusion.UpiCredit
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.upi.UpiDeduper
import com.dhandrishti.core.upi.UpiParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiParserTest {
    @Test fun phonepeReceived() {
        val r = UpiParser.parse("Received ₹120 from Ramesh", "₹120 received from Ramesh Patil. UPI Ref No 412345678901")!!
        assertEquals(12000L, r.paise); assertEquals("Ramesh", r.payerName); assertEquals("412345678901", r.ref)
    }
    @Test fun gpayPaidYou() {
        val r = UpiParser.parse("Ramesh Patil paid you ₹80.50", "Tap to view")!!
        assertEquals(8050L, r.paise); assertEquals("Ramesh Patil", r.payerName)
    }
    @Test fun paytmRs() = assertEquals(120000L, UpiParser.parse("Payment Received", "Rs. 1,200 received from SHAMA via UPI")!!.paise)
    @Test fun creditedInr() = assertEquals(5000L, UpiParser.parse(null, "INR 50.00 credited to your account")!!.paise)
    @Test fun marathi() = assertEquals(8000L, UpiParser.parse("₹80 मिळाले", null)!!.paise)
    @Test fun hindi() = assertEquals(4500L, UpiParser.parse("₹45 प्राप्त हुए", "")!!.paise)
    @Test fun ignoresSent() = assertNull(UpiParser.parse("You paid ₹120 to Ramesh", "Payment successful"))
    @Test fun ignoresDebited() = assertNull(UpiParser.parse("₹500 debited", "from your account; received by Shop"))
    @Test fun ignoresNoAmount() = assertNull(UpiParser.parse("Payment received", "Tap to see"))
    @Test fun ignoresPromo() = assertNull(UpiParser.parse("Get ₹100 cashback", "On your next recharge"))

    @Test fun dedupe() {
        val d = UpiDeduper()
        assertTrue(d.accept("p", 12000, 0)); assertFalse(d.accept("p", 12000, 30_000))
        assertTrue(d.accept("q", 12000, 30_000)); assertTrue(d.accept("p", 8000, 30_000))
        assertTrue(d.accept("p", 12000, 61_000))
    }
}

class FusionUpiTest {
    @Test fun upiClosesAfterGrace() {
        val e = FusionEngine()
        val opened = e.onSignal(UpiCredit(1000, 12000, "Ramesh", "ab", "com.phonepe.app"))
        assertTrue(opened.single() is FusionEvent.WindowOpened)
        assertTrue(e.tick(2000).isEmpty())
        val closed = e.tick(2500).single() as FusionEvent.WindowClosed
        assertEquals(CloseReason.UPI_GRACE, closed.reason)
        val r = closed.resolution as Resolution.Resolved
        assertEquals(FusionCase.UPI_ONLY, r.case)
        assertEquals(PaymentMode.UPI, r.draft.mode)
        assertEquals(12000L, r.draft.amountPaise)
        assertEquals(9500, r.draft.confidenceBp)
        assertEquals("ab", r.draft.evidence.upiRefHash)
        assertNull("UPI payer names are not attached to sales", r.draft.customerName)
        assertEquals(CommitAction.PENDING_COMMIT, CommitPolicy.decide(r.draft.confidenceBp, llmAvailable = false))
        assertFalse(e.isOpen)
    }

    @Test fun twoUpiInGraceAreSummed() {
        val e = FusionEngine()
        e.onSignal(UpiCredit(0, 5000)); e.onSignal(UpiCredit(1000, 3000))
        val r = (e.tick(1500).single() as FusionEvent.WindowClosed).resolution as Resolution.Resolved
        assertEquals(8000L, r.draft.amountPaise)
    }

    @Test fun policyBands() {
        assertEquals(CommitAction.PENDING_COMMIT, CommitPolicy.decide(7500, false))
        assertEquals(CommitAction.ASK_LLM, CommitPolicy.decide(7499, true))
        assertEquals(CommitAction.CONFIRM, CommitPolicy.decide(5000, false))
        assertEquals(CommitAction.UNMATCHED, CommitPolicy.decide(4999, true))
    }
}
