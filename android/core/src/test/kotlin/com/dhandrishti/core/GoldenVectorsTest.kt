package com.dhandrishti.core

import com.dhandrishti.core.chain.ChainRow
import com.dhandrishti.core.chain.ChainVerifier
import com.dhandrishti.core.chain.HashChain
import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.crypto.Hex
import com.dhandrishti.core.crypto.SoftwareSigner
import com.dhandrishti.core.json.CanonicalJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Cross-language golden vectors (spec §18). Kotlin and TypeScript must both pass these files.
 * Regenerate only with `gradlew :core:test -PregenVectors=true` after an agreed format change.
 */
class GoldenVectorsTest {
    private val canonicalFile = File(TestSupport.vectorsDir, "canonical_json.json")
    private val chainFile = File(TestSupport.vectorsDir, "hash_chain.json")

    private val canonicalInputs = listOf(
        "sorted_drop_null" to """{"b":1,"a":"x","c":null}""",
        "utf16_key_order" to """{"a":0,"_":0,"B":0,"1":0,"Z":0}""",
        "nested" to """{"z":{},"a":[3,1,{"y":false,"x":true}],"m":[]}""",
        "devanagari" to """{"text":"रमेश, एकशे वीस झाले","rupee":"₹120"}""",
        "escapes" to "{\"s\":\"q\\\"b\\\\s\\nn\\tt\\rr\\bb\\ff\\u0001\\u001f/\u007f\"}",
        "emoji" to """{"e":"🙂 ok"}""",
        "integers" to "[0,-5,9007199254740991,-9007199254740991,12000]",
        "array_null" to "[null,1]",
        "sale_payload" to """{"type":"SALE","tsMs":1765000100000,"monoMs":5000,"bootId":"b1","amountPaise":12000,"mode":"CASH","cashPaise":12000,"upiPaise":0,"items":[],"source":"AUTO","confidenceBp":9000,"evidence":{"notes":[{"denom":200,"serialHash":"0f"}],"llmUsed":false,"speechAmountPaise":12000}}""",
    )
    private val canonicalErrors = listOf(
        "float" to "{\"a\":1.5}",
        "unsafe_integer" to "{\"a\":9007199254740992}",
        "non_ascii_key" to """{"की":1}""",
    )

    @Test fun canonicalJsonVectors() {
        if (TestSupport.regen || !canonicalFile.exists()) writeCanonical()
        val root = Json.parseToJsonElement(canonicalFile.readText()).jsonObject
        root.getValue("cases").jsonArray.forEach { c ->
            val o = c.jsonObject
            val name = o.getValue("name").jsonPrimitive.content
            val input = o.getValue("input")
            if (o["error"]?.jsonPrimitive?.boolean == true) {
                try { CanonicalJson.encode(input); fail("$name should fail") } catch (_: IllegalArgumentException) {}
            } else {
                assertEquals(name, o.getValue("canonicalHex").jsonPrimitive.content, Hex.encode(CanonicalJson.encode(input)))
            }
        }
    }

    private fun writeCanonical() {
        val cases = buildJsonArray {
            canonicalInputs.forEach { (name, text) ->
                val bytes = CanonicalJson.canonicalize(text)
                add(buildJsonObject {
                    put("name", name); put("input", Json.parseToJsonElement(text))
                    put("canonical", bytes.toString(Charsets.UTF_8)); put("canonicalHex", Hex.encode(bytes))
                })
            }
            canonicalErrors.forEach { (name, text) ->
                add(buildJsonObject { put("name", name); put("input", Json.parseToJsonElement(text)); put("error", true) })
            }
        }
        canonicalFile.writeText(TestSupport.prettyJson.encodeToString(JsonObject.serializer(), buildJsonObject {
            put("spec", "DhanDrishti_SPEC.md §6.1"); put("cases", cases)
        }) + "\n")
    }

    @Test fun hashChainVectors() {
        if (TestSupport.regen || !chainFile.exists()) writeChain()
        val root = Json.parseToJsonElement(chainFile.readText()).jsonObject
        val pub = B64u.decode(root.getValue("publicKeyRawB64u").jsonPrimitive.content)
        val rows = root.getValue("rows").jsonArray.map { it.jsonObject }.map { o ->
            val payloadBytes = CanonicalJson.encode(o.getValue("payload"))
            assertEquals(o.getValue("payloadJson").jsonPrimitive.content, payloadBytes.toString(Charsets.UTF_8))
            val seq = o.getValue("seq").jsonPrimitive.long
            val b = HashChain.build(seq, o.getValue("prevHashHex").jsonPrimitive.content, payloadBytes)
            assertEquals(o.getValue("payloadHashHex").jsonPrimitive.content, b.payloadHashHex)
            assertEquals(o.getValue("entryHashHex").jsonPrimitive.content, b.entryHashHex)
            ChainRow(seq, b.payloadJson, b.payloadHashHex, b.prevHashHex, b.entryHashHex, o.getValue("sigB64u").jsonPrimitive.content)
        }
        assertTrue(ChainVerifier.verify(rows, pub).valid)
        val t = root.getValue("tampered").jsonObject
        val seq = t.getValue("seq").jsonPrimitive.long
        val bad = rows.map { if (it.seq == seq) it.copy(payloadJson = t.getValue("payloadJson").jsonPrimitive.content) else it }
        val report = ChainVerifier.verify(bad, pub)
        assertFalse(report.valid)
        assertEquals(seq, report.firstBadSeq)
        assertEquals(t.getValue("expectedReason").jsonPrimitive.content, report.reason!!.name)
    }

    private fun writeChain() {
        val signer = SoftwareSigner.generate()
        val rows = ChainFixture.build(signer)
        val obj = buildJsonObject {
            put("spec", "DhanDrishti_SPEC.md §6.2 — test-only key, never used on a device")
            put("publicKeyRawB64u", B64u.encode(signer.publicKeyRaw))
            put("rows", JsonArray(rows.map { r ->
                buildJsonObject {
                    put("seq", r.seq); put("payload", Json.parseToJsonElement(r.payloadJson)); put("payloadJson", r.payloadJson)
                    put("payloadHashHex", r.payloadHashHex); put("prevHashHex", r.prevHashHex)
                    put("entryHashHex", r.entryHashHex); put("sigB64u", r.sigB64u)
                }
            }))
            put("tampered", buildJsonObject {
                put("seq", 1); put("payloadJson", rows[1].payloadJson.replace("\"amountPaise\":12000", "\"amountPaise\":120000"))
                put("expectedReason", "PAYLOAD_ALTERED")
            })
        }
        chainFile.writeText(TestSupport.prettyJson.encodeToString(JsonObject.serializer(), obj) + "\n")
    }

}
