package com.dhandrishti.core

import com.dhandrishti.core.fusion.Cue
import com.dhandrishti.core.fusion.Intent
import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.speech.NumberWords
import com.dhandrishti.core.speech.SpeechParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechParserTest {
    private val cases = Json.parseToJsonElement(TestSupport.resource("speech_cases.json")).jsonArray.map { it.jsonObject }

    @Test fun enoughCasesPerLanguage() {
        assertTrue(cases.count { it["lang"]!!.jsonPrimitive.content == "MR" } >= 60)
        assertTrue(cases.count { it["lang"]!!.jsonPrimitive.content == "HI" } >= 60)
    }

    @Test fun tablesAreComplete() {
        assertEquals((0..100).toSet(), NumberWords.MR.values.toSet())
        assertEquals((0..100).toSet(), NumberWords.HI.values.toSet())
    }

    @Test fun allCases() {
        val failures = ArrayList<String>()
        for (c in cases) {
            val lang = Lang.valueOf(c["lang"]!!.jsonPrimitive.content)
            val text = c["text"]!!.jsonPrimitive.content
            val p = SpeechParser.parse(text, lang)
            val wantAmount = c["amount"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.long
            val wantIntent = c["intent"]?.jsonPrimitive?.content?.let(Intent::valueOf) ?: Intent.NONE
            val wantCues = c["cues"]?.jsonArray?.map { Cue.valueOf(it.jsonPrimitive.content) } ?: emptyList()
            val problems = buildList {
                if (p.amountPaise != wantAmount) add("amount ${p.amountPaise} ≠ $wantAmount")
                if (p.intent != wantIntent) add("intent ${p.intent} ≠ $wantIntent")
                if (p.cues != wantCues) add("cues ${p.cues} ≠ $wantCues")
                c["name"]?.jsonPrimitive?.content?.let { if (p.nameCandidate != it) add("name ${p.nameCandidate} ≠ $it") }
                c["bp"]?.jsonPrimitive?.int?.let { if (p.confBp != it) add("bp ${p.confBp} ≠ $it") }
            }
            if (problems.isNotEmpty()) failures += "[$lang] $text → ${problems.joinToString("; ")}"
        }
        assertTrue("${failures.size} of ${cases.size} failed:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun itemFromPriceList() {
        val p = SpeechParser.parse("टोमॅटो ऐंशी रुपये", Lang.MR, mapOf("टोमॅटो" to "TOMATO"))
        assertEquals("TOMATO", p.itemCode)
        assertEquals(8000L, p.amountPaise)
    }
}
