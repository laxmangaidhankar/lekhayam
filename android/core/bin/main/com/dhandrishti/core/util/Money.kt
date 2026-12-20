package com.dhandrishti.core.util

/** Money helpers. All amounts are Long paise; no floating point anywhere. */
object Money {
    /** "₹1,20,000" or "₹120.50" with Indian digit grouping. */
    fun format(paise: Long, symbol: Boolean = true): String {
        val neg = paise < 0
        val abs = kotlin.math.abs(paise)
        val rupees = abs / 100
        val p = abs % 100
        val s = group(rupees.toString()) + if (p != 0L) "." + p.toString().padStart(2, '0') else ""
        return (if (neg) "-" else "") + (if (symbol) "₹" else "") + s
    }

    private fun group(d: String): String {
        if (d.length <= 3) return d
        val last3 = d.takeLast(3)
        val rest = d.dropLast(3)
        return rest.reversed().chunked(2).joinToString(",").reversed() + "," + last3
    }

    /** Parses "120", "120.5", "1,200.50" to paise without floats. Returns null if invalid. */
    fun parseRupees(text: String): Long? {
        val t = text.trim().replace(",", "").removePrefix("₹").trim()
        if (!Regex("\\d{1,9}(\\.\\d{0,2})?").matches(t)) return null
        val parts = t.split('.')
        val r = parts[0].toLong()
        val p = parts.getOrNull(1)?.padEnd(2, '0')?.takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        return r * 100 + p
    }
}
