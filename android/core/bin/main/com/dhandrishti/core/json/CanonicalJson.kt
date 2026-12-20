package com.dhandrishti.core.json

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class CanonicalJsonException(message: String) : IllegalArgumentException(message)

/**
 * Canonical JSON (spec §6.1). Byte-exact twin of web/src/lib/canonicalJson.ts.
 * - keys sorted by UTF-16 code unit, ASCII only
 * - no whitespace
 * - null properties omitted
 * - integers only, |n| <= 2^53-1
 * - minimal string escaping; everything else raw UTF-8
 */
object CanonicalJson {
    const val MAX_SAFE_INTEGER = 9007199254740991L

    /** kotlinx config used to turn data classes into a JsonElement tree before canonicalising. */
    val json: Json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    fun <T> encode(serializer: KSerializer<T>, value: T): ByteArray =
        encode(json.encodeToJsonElement(serializer, value))

    fun <T> encodeToString(serializer: KSerializer<T>, value: T): String =
        encode(serializer, value).toString(Charsets.UTF_8)

    fun encode(element: JsonElement): ByteArray = StringBuilder().also { write(element, it) }.toString().toByteArray(Charsets.UTF_8)

    fun encodeToString(element: JsonElement): String = encode(element).toString(Charsets.UTF_8)

    /** Parses JSON text and re-canonicalises it. */
    fun canonicalize(text: String): ByteArray = encode(Json.parseToJsonElement(text))

    private fun write(e: JsonElement, out: StringBuilder) {
        when (e) {
            is JsonNull -> out.append("null")
            is JsonObject -> {
                out.append('{')
                var first = true
                for (key in e.keys.sorted()) {
                    val v = e.getValue(key)
                    if (v is JsonNull) continue
                    require(key.all { it.code < 0x80 }) { "non-ASCII key: $key" }
                    if (!first) out.append(',')
                    first = false
                    writeString(key, out)
                    out.append(':')
                    write(v, out)
                }
                out.append('}')
            }
            is JsonArray -> {
                out.append('[')
                e.forEachIndexed { i, v -> if (i > 0) out.append(','); write(v, out) }
                out.append(']')
            }
            is JsonPrimitive -> when {
                e.isString -> writeString(e.content, out)
                e.content == "true" || e.content == "false" -> out.append(e.content)
                else -> out.append(integer(e.content))
            }
        }
    }

    private fun require(cond: Boolean, msg: () -> String) { if (!cond) throw CanonicalJsonException(msg()) }

    private fun integer(raw: String): String {
        if (!Regex("-?(0|[1-9][0-9]*)").matches(raw)) throw CanonicalJsonException("only integers allowed, got $raw")
        val n = raw.toLongOrNull() ?: throw CanonicalJsonException("integer out of range: $raw")
        if (n > MAX_SAFE_INTEGER || n < -MAX_SAFE_INTEGER) throw CanonicalJsonException("integer out of range: $raw")
        return n.toString()
    }

    private fun writeString(s: String, out: StringBuilder) {
        out.append('"')
        for (c in s) {
            when (c) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (c.code < 0x20) out.append("\\u%04x".format(c.code)) else out.append(c)
            }
        }
        out.append('"')
    }
}
