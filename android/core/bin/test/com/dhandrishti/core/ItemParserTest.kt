package com.dhandrishti.core

import com.dhandrishti.core.fusion.FusionEngine
import com.dhandrishti.core.fusion.Resolution
import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.speech.ItemParser
import com.dhandrishti.core.speech.SpeechParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemParserTest {
    private fun lines(t: String, lang: Lang = Lang.MR) = ItemParser.parse(t, lang).map { Triple(it.code, it.qty, it.amountPaise) }

    @Test fun marathiTwoItems() = assertEquals(
        listOf(Triple("TOMATO", null, 4000L), Triple("ONION", null, 6000L)),
        lines("टोमॅटो चाळीस, कांदा साठ झाले"),
    )

    @Test fun quantityIsKeptAsText() = assertEquals(
        listOf(Triple("TOMATO", "एक किलो", 4000L), Triple("POTATO", "दोन किलो", 5000L)),
        lines("टोमॅटो एक किलो चाळीस बटाटे दोन किलो पन्नास रुपये"),
    )

    @Test fun hindi() = assertEquals(
        listOf(Triple("ONION", "दो किलो", 6000L), Triple("CORIANDER", null, 1000L), Triple("LEMON", null, 2000L)),
        lines("प्याज दो किलो साठ रुपये, धनिया दस, नींबू बीस हो गया", Lang.HI),
    )

    @Test fun hundredsAndDigits() = assertEquals(
        listOf(Triple("MANGO", "1 डझन", 25000L), Triple("BANANA", null, 6000L)),
        lines("आंबा 1 डझन दोनशे पन्नास, केळी ₹60"),
    )

    @Test fun itemWithoutAmountIsDropped() = assertEquals(listOf(Triple("ONION", null, 3000L)), lines("टोमॅटो, कांदा तीस"))

    @Test fun noItemsNoLines() = assertTrue(ItemParser.parse("एकशे वीस झाले", Lang.MR).isEmpty())

    @Test fun totalIsSumOfLines() {
        val p = SpeechParser.parse("टोमॅटो चाळीस कांदा साठ मिरची दहा झाले", Lang.MR)
        assertEquals(11000L, p.amountPaise)
        assertEquals(3, p.lines.size)
        val r = FusionEngine.resolve(SpeechParser.toSignals(p, 0)) as Resolution.Resolved
        assertEquals(11000L, r.draft.amountPaise)
        assertEquals(listOf(4000L, 6000L, 1000L), r.draft.items.map { it.amountPaise })
        assertEquals("कांदा", r.draft.items[1].name)
    }

    @Test fun udhaarWithItems() {
        val p = SpeechParser.parse("शामला उधार टोमॅटो चाळीस कांदा तीस", Lang.MR)
        assertEquals(7000L, p.amountPaise)
        assertEquals("शाम", p.nameCandidate)
    }
}
