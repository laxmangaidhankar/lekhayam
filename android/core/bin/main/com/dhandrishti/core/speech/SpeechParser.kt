package com.dhandrishti.core.speech

import com.dhandrishti.core.fusion.Cue
import com.dhandrishti.core.fusion.Intent
import com.dhandrishti.core.fusion.Signal
import com.dhandrishti.core.fusion.SpeechAmount
import com.dhandrishti.core.fusion.SpeechCue
import com.dhandrishti.core.fusion.SpeechItem
import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.util.Text

/** Result of parsing one ASR transcript. Raw text never leaves the device. */
data class ParsedUtterance(
    val amountPaise: Long?,
    val intent: Intent,
    val cues: List<Cue>,
    val nameCandidate: String?,
    val itemCode: String?,
    val confBp: Int,
    val allAmounts: List<Long>,
    /** Receipt lines when items were named ("टोमॅटो चाळीस, कांदा साठ"); then [amountPaise] is their total. */
    val lines: List<SpokenLine> = emptyList(),
)

/** Intent keywords (spec §7.7). Multi-word phrases are matched on token boundaries and consumed. */
object IntentWords {
    val REPAID = listOf("उधार दिले", "उधारी दिली", "उधारी दिले", "बाकी दिले", "चुकता", "जमा", "उधार वापस", "पैसे परत", "परत दिले")
    val UDHAAR = listOf("उधार", "उधारी", "लिहून ठेव", "लिहून ठेवा", "लिख दो", "लिख लो", "खाते में", "खात्यात", "बाकी ठेव")
    val UPI = listOf("फोनपे", "फोन पे", "phonepe", "phone pe", "gpay", "g pay", "गूगल पे", "गुगल पे", "paytm", "पेटीएम", "ऑनलाइन", "ऑनलाईन", "online", "स्कॅन", "स्कैन", "scan", "upi", "यूपीआय", "यूपीआई")
    val CASH = listOf("रोख", "कॅश", "कैश", "नगद", "नकद", "cash", "छुट्टा", "चुट्टा", "सुट्टे")
    val DONE = listOf("हो गया", "हो गए", "ठीक है", "झाले", "झालं", "झाला", "दिया", "done", "ठीक")
    val CANCEL = listOf("रद्द", "कॅन्सल", "कैंसल", "कैन्सल", "cancel")
    val YES = listOf("हो", "होय", "हां", "हाँ", "बरोबर", "सही", "yes")
    val NO = listOf("नाही", "नहीं", "नको", "चूक", "गलत", "no")
}

/**
 * Pure transcript parser: numbers (mr/hi/en words, digits, fractions, ranges), intent, cues,
 * customer name candidate and price-list item (spec §7.7).
 */
object SpeechParser {
    const val MIN_PAISE = 100L
    const val MAX_PAISE = 5_000_000L
    private const val BASE_BP = 8000

    private val NAME_STOP = setOf(
        "मला", "तुला", "त्याला", "तिला", "आम्हाला", "तुम्हाला", "त्यांना", "सगळ्यांना", "कोणाला", "कुणाला", "आपल्याला",
        "केला", "झाला", "आला", "गेला", "दिला", "घेतला", "ठेवला", "सांगितला", "आपला", "माझा", "तुझा", "त्याचा", "पाहिजेला",
        "मुझको", "तुमको", "उसको", "इसको", "आपको", "सबको", "किसको", "हमको",
    ).map(TextNorm::norm).toSet()

    private class Tok(val orig: String, val norm: String) { var consumed = false }

    /** Original and normalised tokens, for [ItemParser]. */
    fun tokens(text: String): List<Pair<String, String>> = tokenize(text).map { it.orig to it.norm }

    fun parse(text: String, lang: Lang, items: Map<String, String> = emptyMap(), withItems: Boolean = true): ParsedUtterance {
        val toks = tokenize(text)
        val joined = " " + toks.joinToString(" ") { it.norm } + " "
        fun has(list: List<String>) = list.any { joined.contains(" " + TextNorm.norm(it) + " ") }

        val intent = when {
            has(IntentWords.REPAID) -> Intent.REPAID
            has(IntentWords.UDHAAR) -> Intent.UDHAAR
            has(IntentWords.UPI) -> Intent.UPI
            has(IntentWords.CASH) -> Intent.CASH
            else -> Intent.NONE
        }
        // Consume keyword phrases so words like "दो" in "लिख दो" are not read as numbers.
        val allPhrases = (IntentWords.REPAID + IntentWords.UDHAAR + IntentWords.UPI + IntentWords.CASH + IntentWords.DONE + IntentWords.CANCEL)
            .map { TextNorm.norm(it).split(' ') }.sortedByDescending { it.size }
        for (p in allPhrases) consume(toks, p)

        val name = nameCandidate(toks, lang)
        val num = numbers(toks, lang)
        val amounts = num.amounts
        val lines = if (withItems) ItemParser.parse(text, lang, items) else emptyList()
        val amount = (if (lines.isNotEmpty()) lines.sumOf { it.amountPaise } else amounts.lastOrNull())?.takeIf { it in MIN_PAISE..MAX_PAISE }

        val cues = ArrayList<Cue>()
        if (has(IntentWords.CANCEL)) cues += Cue.CANCEL
        if (has(IntentWords.DONE)) cues += Cue.DONE
        if (amount == null && toks.size <= 3 && cues.isEmpty()) {
            if (has(IntentWords.YES)) cues += Cue.YES
            else if (has(IntentWords.NO)) cues += Cue.NO
        }

        var bp = BASE_BP
        if (num.fuzzy || num.range) bp -= 2000
        if (lines.isEmpty() && !num.range && num.all.distinct().size > 1) bp -= 2000
        val item = items.entries.firstOrNull { (n, _) -> toks.any { it.norm == TextNorm.norm(n) } }?.value
            ?: items.entries.firstOrNull { (n, _) -> val nn = TextNorm.norm(n); nn.length >= 4 && toks.any { Text.levenshtein(it.norm, nn) <= 1 } }?.value
        return ParsedUtterance(amount, intent, cues, name, item, bp.coerceIn(0, 10000), num.all, lines)
    }

    /** Converts a parse into capture signals (spec §7.6). */
    fun toSignals(p: ParsedUtterance, tsMs: Long, customerId: String? = null): List<Signal> = buildList {
        if (p.amountPaise != null) add(SpeechAmount(tsMs, p.amountPaise, p.intent, customerId, p.confBp, p.itemCode, p.nameCandidate, p.lines))
        else if (p.itemCode != null) add(SpeechItem(tsMs, p.itemCode))
        p.cues.forEach { add(SpeechCue(tsMs + 1, it)) }
    }

    private fun tokenize(text: String): MutableList<Tok> {
        var t = text.replace(Regex("(?<=\\d),(?=\\d{2,3}\\b)"), "")       // 1,200 → 1200
        t = t.replace(Regex("(?<=[०-९0-9])(?=[^०-९0-9.\\s])|(?<=[^०-९0-9.\\s])(?=[०-९0-9])"), " ") // ₹120 → ₹ 120
        t = t.replace(Regex("(?<![०-९0-9])\\.|\\.(?![०-९0-9])"), " ")      // keep decimal points only
        t = t.replace(Regex("[,!?।॥\"'“”‘’:;()\\[\\]{}/-]"), " ")
        return t.split(Regex("\\s+")).filter { it.isNotBlank() }.map { Tok(it, TextNorm.norm(it)) }.toMutableList()
    }

    private fun consume(toks: List<Tok>, phrase: List<String>) {
        if (phrase.isEmpty()) return
        var i = 0
        while (i + phrase.size <= toks.size) {
            if (phrase.indices.all { toks[i + it].norm == phrase[it] }) { phrase.indices.forEach { toks[i + it].consumed = true }; i += phrase.size } else i++
        }
    }

    private fun nameCandidate(toks: List<Tok>, lang: Lang): String? {
        val table = NumberWords.forLang(lang)
        fun ok(t: Tok) = !t.consumed && t.norm !in table && t.norm.length >= 2 && t.norm.none { it.isDigit() } && t.norm !in NumberWords.CURRENCY
        for ((i, t) in toks.withIndex()) {
            if (t.consumed) continue
            // Hindi "X को", Marathi separate "X ला", English "from X"
            if ((t.norm == "को" || t.norm == "ला" || t.norm == "ना") && i > 0 && ok(toks[i - 1]) && toks[i - 1].norm !in NAME_STOP) return toks[i - 1].orig
            if (t.norm == "from" && i + 1 < toks.size && ok(toks[i + 1])) return toks[i + 1].orig
            // Marathi fused dative "शामला", "रमेशना"
            if (lang != Lang.EN && (t.norm.endsWith("ला") || t.norm.endsWith("ना")) && t.norm !in NAME_STOP) {
                val stem = t.orig.dropLast(2)
                if (stem.length >= 3 && TextNorm.norm(stem) !in table && !stem.last().isMatra()) return stem
            }
        }
        return null
    }

    private fun Char.isMatra() = this in 'ा'..'ौ'

    private sealed interface NumTok {
        data class Value(val hundredths: Long, val fuzzy: Boolean = false) : NumTok
        data class Mod(val hundredths: Long) : NumTok
        data object Hundred : NumTok
        data object Thousand : NumTok
        data object Currency : NumTok
        data object Unit : NumTok
        data object Joiner : NumTok
        data object Other : NumTok
    }

    private fun classify(norm: String, table: Map<String, Int>, allowFuzzy: Boolean = true): List<NumTok> {
        norm.toBigDecimalOrNull()?.let { bd ->
            if (bd.scale() <= 2 && bd.signum() >= 0) return listOf(NumTok.Value(bd.movePointRight(2).toLong()))
        }
        when (norm) {
            in NumberWords.HUNDRED -> return listOf(NumTok.Hundred)
            in NumberWords.THOUSAND -> return listOf(NumTok.Thousand)
            in NumberWords.CURRENCY -> return listOf(NumTok.Currency)
            in NumberWords.UNITS -> return listOf(NumTok.Unit)
            in NumberWords.JOINERS -> return listOf(NumTok.Joiner)
            in NumberWords.FRACTION_VALUES -> return listOf(NumTok.Value(NumberWords.FRACTION_VALUES.getValue(norm)))
            in NumberWords.MODIFIERS -> return listOf(NumTok.Mod(NumberWords.MODIFIERS.getValue(norm)))
        }
        table[norm]?.let { n -> return listOf(if (n == 100) NumTok.Hundred else NumTok.Value(n * 100L)) }
        // Fused modifiers: "साडेतीनशे"
        NumberWords.MODIFIERS.keys.firstOrNull { norm.startsWith(it) && norm.length > it.length }?.let { m ->
            val rest = classify(norm.removePrefix(m), table, false)
            if (rest.firstOrNull() is NumTok.Value) return listOf(NumTok.Mod(NumberWords.MODIFIERS.getValue(m))) + rest
        }
        // Fused Marathi hundreds: "एकशे", "दीडशे", "एकशेवीस"
        val she = TextNorm.norm("शे")
        val idx = norm.indexOf(she)
        if (idx > 0) {
            val left = classify(norm.substring(0, idx), table, false)
            val rightStr = norm.substring(idx + she.length)
            val right = if (rightStr.isEmpty()) emptyList() else classify(rightStr, table, false)
            if (left.isNotEmpty() && left.all { it is NumTok.Value || it is NumTok.Mod } && right.all { it is NumTok.Value }) return left + NumTok.Hundred + right
        }
        if (allowFuzzy && norm.length >= 4) {
            val best = table.entries.map { it to Text.levenshtein(norm, it.key) }.filter { it.second <= 1 }.minByOrNull { it.second }
            if (best != null) return listOf(if (best.first.value == 100) NumTok.Hundred else NumTok.Value(best.first.value * 100L, fuzzy = true))
        }
        return listOf(NumTok.Other)
    }

    private class Numbers(val amounts: List<Long>, val all: List<Long>, val fuzzy: Boolean, val range: Boolean)

    /** Candidate amounts in paise (order of appearance), plus whether a word was fuzzy-matched or a range was spoken. */
    private fun numbers(toks: List<Tok>, lang: Lang): Numbers {
        val table = NumberWords.forLang(lang)
        val stream = toks.flatMap { if (it.consumed) listOf(NumTok.Other) else classify(it.norm, table) }

        data class Phrase(val value: Long, var currency: Boolean, var unit: Boolean, val fuzzy: Boolean)
        val phrases = ArrayList<Phrase>()
        // Accumulators in hundredths of a rupee: thousands part, hundreds part, and the units since the last multiplier.
        var total = 0L; var hund = 0L; var small = 0L; var mod = 0L
        var inPhrase = false; var lastWasValue = false; var fuzzy = false
        var pendingCurrency = false
        var range = false

        fun emit(value: Long, unit: Boolean) { phrases += Phrase(value, pendingCurrency && !unit, unit, fuzzy) }
        fun reset() { total = 0; hund = 0; small = 0; mod = 0; inPhrase = false; lastWasValue = false; fuzzy = false; pendingCurrency = false }
        fun flush() { if (inPhrase) emit(total + hund + small, false); reset() }

        for (t in stream) {
            when (t) {
                is NumTok.Value -> {
                    if (lastWasValue) { flush(); range = true } // "पन्नास साठ" → range, keep the last
                    else if (small > 0) flush()               // "वीस आणि दोनशे" → a second number
                    small += t.hundredths + mod; mod = 0; inPhrase = true; lastWasValue = true; fuzzy = fuzzy || t.fuzzy
                }
                is NumTok.Mod -> { if (lastWasValue) flush(); mod = t.hundredths; lastWasValue = false }
                NumTok.Hundred -> {
                    if (hund > 0) { // a second hundreds group starts a new number: "एकशे वीस आणि दोनशे"
                        val carry = small; val f = fuzzy
                        small = 0; flush(); small = carry; fuzzy = f
                    }
                    hund += (if (small == 0L) 100 else small) * 100; small = 0; inPhrase = true; lastWasValue = false
                }
                NumTok.Thousand -> {
                    val part = hund + small
                    total += (if (part == 0L) 100 else part) * 1000; hund = 0; small = 0; inPhrase = true; lastWasValue = false
                }
                NumTok.Currency -> if (inPhrase) { pendingCurrency = true; flush() } else pendingCurrency = true
                NumTok.Unit -> if (inPhrase) { emit(total + hund + small, true); reset() }
                NumTok.Joiner -> lastWasValue = false
                NumTok.Other -> flush()
            }
        }
        flush()
        val amounts = phrases.filter { !it.unit }
        val withCurrency = amounts.filter { it.currency }
        val chosen = withCurrency.ifEmpty { amounts }
        return Numbers(chosen.map { it.value }, amounts.map { it.value }, chosen.any { it.fuzzy }, range && chosen.size > 1)
    }
}
