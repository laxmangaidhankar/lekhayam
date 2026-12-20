package com.dhandrishti.core

import com.dhandrishti.core.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun format() {
        assertEquals("₹120", Money.format(12000))
        assertEquals("₹120.50", Money.format(12050))
        assertEquals("₹1,200", Money.format(120000))
        assertEquals("₹1,20,000", Money.format(12000000))
        assertEquals("₹0.05", Money.format(5))
    }
    @Test fun parse() {
        assertEquals(12000L, Money.parseRupees("120"))
        assertEquals(12050L, Money.parseRupees("120.5"))
        assertEquals(120005L, Money.parseRupees("₹1,200.05"))
        assertNull(Money.parseRupees("12.345"))
        assertNull(Money.parseRupees("abc"))
    }
}
