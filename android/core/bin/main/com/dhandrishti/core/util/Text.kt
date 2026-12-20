package com.dhandrishti.core.util

object Text {
    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /** Best fuzzy match with Levenshtein distance ≤ [maxDistance] (spec §7.7). */
    fun <T> fuzzyFind(query: String, candidates: List<T>, maxDistance: Int = 2, key: (T) -> String): T? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        return candidates.map { it to levenshtein(q, key(it).trim().lowercase()) }
            .filter { it.second <= maxDistance }
            .minByOrNull { it.second }?.first
    }
}
