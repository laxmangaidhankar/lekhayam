package com.dhandrishti.core

import com.dhandrishti.core.util.Validate
import com.dhandrishti.core.util.Validate.Problem
import com.dhandrishti.core.util.Validate.Unit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValidateTest {
    @Test fun names() {
        assertNull(Validate.name("Ramesh Bhaji"))
        assertNull(Validate.name("रमेश भाजीवाले"))
        assertNull(Validate.name("Shri Sai & Sons"))
        assertEquals(Problem.REQUIRED, Validate.name("  "))
        assertEquals(Problem.TOO_SHORT, Validate.name("R"))
        assertEquals(Problem.BAD_CHARS, Validate.name("Ram@123"))
        assertEquals(Problem.BAD_CHARS, Validate.name("12345"))
        assertEquals(Problem.TOO_LONG, Validate.name("a".repeat(41)))
    }

    @Test fun mobiles() {
        assertNull(Validate.mobile("9876543210"))
        assertEquals(Problem.BAD_MOBILE, Validate.mobile("5551578787"))
        assertEquals(Problem.BAD_MOBILE, Validate.mobile("98765"))
        assertEquals(Problem.REQUIRED, Validate.mobile(""))
    }

    @Test fun pins() {
        assertNull(Validate.pin("4826"))
        assertEquals(Problem.PIN_EASY, Validate.pin("1111"))
        assertEquals(Problem.PIN_EASY, Validate.pin("1234"))
        assertEquals(Problem.PIN_EASY, Validate.pin("9876"))
        assertEquals(Problem.PIN_LENGTH, Validate.pin("12"))
    }

    @Test fun rupees() {
        assertNull(Validate.rupees("120"))
        assertNull(Validate.rupees("12.50"))
        assertEquals(Problem.TOO_SMALL, Validate.rupees("0.5"))
        assertEquals(Problem.TOO_LARGE, Validate.rupees("60000"))
        assertEquals(Problem.BAD_NUMBER, Validate.rupees("12.345"))
        assertEquals(Problem.REQUIRED, Validate.rupees(""))
    }

    @Test fun quantities() {
        assertNull(Validate.qty("1.5", Unit.KG))
        assertNull(Validate.qty("", Unit.KG))
        assertNull(Validate.qty("500", Unit.G))
        assertEquals(Problem.BAD_NUMBER, Validate.qty("1.2345", Unit.KG))
        assertEquals(Problem.BAD_NUMBER, Validate.qty("abc", Unit.KG))
        assertEquals(Problem.TOO_SMALL, Validate.qty("0", Unit.KG))
        assertEquals(Problem.TOO_LARGE, Validate.qty("900", Unit.KG))
    }

    @Test fun splitSpokenQuantity() {
        assertEquals("2" to Unit.KG, Validate.splitQty("2 kg"))
        assertEquals("500" to Unit.G, Validate.splitQty("500g"))
        assertEquals("1.5" to Unit.KG, Validate.splitQty("1.5 किलो"))
        assertEquals("0.5" to Unit.KG, Validate.splitQty("अर्धा किलो"))
        assertEquals("1" to Unit.DOZEN, Validate.splitQty("एक डझन"))
        assertEquals("3" to Unit.KG, Validate.splitQty("3"))
        assertNull(Validate.splitQty("थोडे"))
        assertEquals("1.5 kg", Validate.formatQty("1.5", Unit.KG))
    }
}
