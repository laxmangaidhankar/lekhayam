package com.dhandrishti.core

import kotlinx.serialization.json.Json
import java.io.File

object TestSupport {
    val prettyJson = Json { prettyPrint = true; prettyPrintIndent = "  " }
    fun resource(name: String): String =
        TestSupport::class.java.classLoader.getResource(name)?.readText(Charsets.UTF_8) ?: error("missing resource $name")
}
