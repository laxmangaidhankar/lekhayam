package com.dhandrishti.core

import com.dhandrishti.core.json.CanonicalJson
import com.dhandrishti.core.json.CanonicalJsonException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CanonicalJsonTest {
    private fun c(s: String) = CanonicalJson.canonicalize(s).toString(Charsets.UTF_8)

    @Test fun sortsKeysAndDropsNulls() = assertEquals("""{"a":"x","b":1}""", c("""{ "b": 1, "a": "x", "c": null }"""))
    @Test fun utf16KeyOrder() = assertEquals("""{"1":0,"B":0,"_":0,"a":0}""", c("""{"a":0,"_":0,"B":0,"1":0}"""))
    @Test fun nested() = assertEquals("""{"a":[3,1,{"x":true,"y":false}],"z":{}}""", c("""{"z":{},"a":[3,1,{"y":false,"x":true}]}"""))
    @Test fun devanagariRaw() = assertEquals("\"एकशे वीस ₹120\"", c("\"एकशे वीस ₹120\""))
    @Test fun escapes() = assertEquals("\"a\\\"b\\\\c\\nd\\te\\u0001\\u001f/\u007f\"", c("\"a\\\"b\\\\c\\nd\\te\\u0001\\u001f\\/\u007f\""))
    @Test fun backspaceFormfeed() = assertEquals("\"\\b\\f\\r\"", c("\"\\b\\f\\r\""))
    @Test fun safeIntegers() = assertEquals("[0,-5,9007199254740991,-9007199254740991]", c("[0,-5,9007199254740991,-9007199254740991]"))
    @Test fun rejectsFloat() { assertThrows(CanonicalJsonException::class.java) { c("1.5") } }
    @Test fun rejectsUnsafeInteger() { assertThrows(CanonicalJsonException::class.java) { c("9007199254740992") } }
    @Test fun rejectsNonAsciiKey() { assertThrows(CanonicalJsonException::class.java) { c("""{"की":1}""") } }
}
