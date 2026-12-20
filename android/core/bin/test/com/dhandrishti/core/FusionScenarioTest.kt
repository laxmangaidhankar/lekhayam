package com.dhandrishti.core

import com.dhandrishti.core.fusion.CommitPolicy
import com.dhandrishti.core.fusion.FusionEngine
import com.dhandrishti.core.fusion.FusionEvent
import com.dhandrishti.core.fusion.Resolution
import com.dhandrishti.core.fusion.Signal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Table-driven fusion scenarios (spec §8.4): `core/src/test/resources/fusion_scenarios.json`. */
class FusionScenarioTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val cases = json.parseToJsonElement(TestSupport.resource("fusion_scenarios.json")).jsonArray.map { it.jsonObject }

    @Test fun atLeast25Scenarios() = assertTrue("have ${cases.size}", cases.size >= 25)

    @Test fun allScenarios() {
        val failures = cases.mapNotNull { c -> runCatching { run(c) }.exceptionOrNull()?.let { "${c.str("name")}: ${it.message}" } }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun run(c: JsonObject) {
        val rates = c["rates"]?.jsonObject?.mapValues { it.value.jsonPrimitive.long } ?: emptyMap()
        val engine = FusionEngine(rateOf = { rates[it] })
        val signals = c["signals"]!!.jsonArray.map { json.decodeFromJsonElement<Signal>(it) }
        val events = ArrayList<FusionEvent>()
        var now = 0L
        for (s in signals) {
            while (now + 250 < s.tsMs) { now += 250; events += engine.tick(now) }
            events += engine.onSignal(s); now = maxOf(now, s.tsMs)
        }
        val tickTo = c["tickTo"]?.jsonPrimitive?.long ?: (now + 20_000)
        while (now < tickTo) { now += 250; events += engine.tick(now) }

        val outcomes = events.filter { it !is FusionEvent.WindowOpened }
        val expect = c["expect"]!!.jsonArray.map { it.jsonObject }
        assertEquals("number of outcomes ${outcomes.map { describe(it) }}", expect.size, outcomes.size)
        val llm = c["llm"]?.jsonPrimitive?.boolean ?: false
        expect.zip(outcomes).forEach { (e, ev) -> check(e, ev, llm) }
    }

    private fun check(e: JsonObject, ev: FusionEvent, llm: Boolean) {
        when (e.str("kind")) {
            "cancelled" -> assertTrue("expected cancel, got ${describe(ev)}", ev is FusionEvent.WindowCancelled)
            "unmatched" -> assertTrue("expected unmatched, got ${describe(ev)}",
                ev is FusionEvent.WindowClosed && ev.resolution is Resolution.Unmatched)
            "closed" -> {
                assertTrue("expected close, got ${describe(ev)}", ev is FusionEvent.WindowClosed)
                ev as FusionEvent.WindowClosed
                e.str("reason")?.let { assertEquals("reason", it, ev.reason.name) }
                e["atMs"]?.let { assertEquals("closed at", it.jsonPrimitive.long, ev.tsMs) }
                e["minAtMs"]?.let { assertTrue("closed at ${ev.tsMs}", ev.tsMs >= it.jsonPrimitive.long) }
                e["maxAtMs"]?.let { assertTrue("closed at ${ev.tsMs}", ev.tsMs <= it.jsonPrimitive.long) }
                val r = ev.resolution
                assertTrue("expected resolved, got ${describe(ev)}", r is Resolution.Resolved)
                r as Resolution.Resolved
                val d = r.draft
                e.str("case")?.let { assertEquals("case", it, r.case.name) }
                e.str("entry")?.let { assertEquals("entry type", it, d.type.name) }
                e.str("mode")?.let { assertEquals("mode", it, d.mode.name) }
                e["amount"]?.let { assertEquals("amount", it.jsonPrimitive.long, d.amountPaise) }
                e["cash"]?.let { assertEquals("cash", it.jsonPrimitive.long, d.cashPaise) }
                e["upi"]?.let { assertEquals("upi", it.jsonPrimitive.long, d.upiPaise) }
                e["grams"]?.let { assertEquals("grams", it.jsonPrimitive.long, d.evidence.scaleGrams) }
                e.str("customer")?.let { assertEquals("customer", it, d.customerName) }
                e.str("sceneHash")?.let { assertEquals("scene", it, d.evidence.sceneHash) }
                e["minBp"]?.let { assertTrue("bp ${d.confidenceBp}", d.confidenceBp >= it.jsonPrimitive.int) }
                e["maxBp"]?.let { assertTrue("bp ${d.confidenceBp}", d.confidenceBp <= it.jsonPrimitive.int) }
                e.str("action")?.let { assertEquals("action (bp ${d.confidenceBp})", it, CommitPolicy.decide(d.confidenceBp, llm).name) }
                assertEquals("cash + upi = amount unless udhaar", true,
                    d.mode.name == "UDHAAR" || d.cashPaise + d.upiPaise == d.amountPaise)
            }
            else -> error("bad kind")
        }
    }

    private fun describe(ev: FusionEvent): String = when (ev) {
        is FusionEvent.WindowClosed -> "closed(${ev.reason} @${ev.tsMs}, ${(ev.resolution as? Resolution.Resolved)?.let { "${it.case} ${it.draft.amountPaise} ${it.draft.confidenceBp}bp" } ?: "unmatched"})"
        is FusionEvent.WindowCancelled -> "cancelled"
        is FusionEvent.WindowOpened -> "opened"
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content
}
