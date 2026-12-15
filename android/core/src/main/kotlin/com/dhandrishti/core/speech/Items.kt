package com.dhandrishti.core.speech

import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.util.Text
import kotlinx.serialization.Serializable

/** One spoken receipt line: "टोमॅटो एक किलो चाळीस" → item TOMATO, qty "एक किलो", ₹40. */
@Serializable
data class SpokenLine(val code: String, val name: String, val qty: String? = null, val amountPaise: Long)

/** Built-in fruit and vegetable names (Marathi, Hindi, English, common spellings). The vendor's price list adds more. */
object ItemWords {
    class Item(val code: String, val en: String, val mr: String, val hi: String, vararg val aliases: String) {
        fun display(lang: Lang) = when (lang) { Lang.MR -> mr; Lang.HI -> hi; Lang.EN -> en }
        val all get() = listOf(en, mr, hi) + aliases
    }

    val ALL = listOf(
        Item("TOMATO", "Tomato", "टोमॅटो", "टमाटर", "टोमाटो", "टमाटे", "tomatoes"),
        Item("ONION", "Onion", "कांदा", "प्याज", "कांदे", "कांद्याचे", "प्याज़", "onions"),
        Item("POTATO", "Potato", "बटाटा", "आलू", "बटाटे", "आलु", "potatoes"),
        Item("CARROT", "Carrot", "गाजर", "गाजर", "carrots"),
        Item("CABBAGE", "Cabbage", "कोबी", "पत्ता गोभी", "पत्तागोभी", "बंद गोभी"),
        Item("CAULIFLOWER", "Cauliflower", "फ्लॉवर", "फूलगोभी", "फुलगोभी", "फ्लावर", "गोभी"),
        Item("BRINJAL", "Brinjal", "वांगी", "बैंगन", "वांगे", "वांग", "eggplant"),
        Item("OKRA", "Okra", "भेंडी", "भिंडी", "bhindi"),
        Item("CHILLI", "Green chilli", "मिरची", "हरी मिर्च", "मिरच्या", "मिर्च", "chilli", "chili"),
        Item("CORIANDER", "Coriander", "कोथिंबीर", "धनिया", "कोथिंबिर", "धनिया पत्ती"),
        Item("METHI", "Fenugreek", "मेथी", "मेथी", "methi"),
        Item("SPINACH", "Spinach", "पालक", "पालक"),
        Item("CUCUMBER", "Cucumber", "काकडी", "खीरा", "ककडी", "खीरे"),
        Item("GINGER", "Ginger", "आले", "अदरक", "आलं"),
        Item("GARLIC", "Garlic", "लसूण", "लहसुन", "लसुण"),
        Item("LEMON", "Lemon", "लिंबू", "नींबू", "लिंबु", "निंबू", "lemons"),
        Item("PEAS", "Green peas", "मटार", "मटर", "वाटाणा"),
        Item("BEANS", "Beans", "फरसबी", "फली", "बीन्स", "beans"),
        Item("CAPSICUM", "Capsicum", "ढोबळी मिरची", "शिमला मिर्च", "सिमला मिरची", "capsicum"),
        Item("BANANA", "Banana", "केळी", "केला", "केळं", "केले", "bananas"),
        Item("APPLE", "Apple", "सफरचंद", "सेब", "apples"),
        Item("MANGO", "Mango", "आंबा", "आम", "आंबे", "mangoes"),
        Item("ORANGE", "Orange", "संत्री", "संतरा", "संत्रे", "oranges"),
        Item("GRAPES", "Grapes", "द्राक्षे", "अंगूर", "द्राक्ष"),
        Item("PAPAYA", "Papaya", "पपई", "पपीता"),
        Item("GUAVA", "Guava", "पेरू", "अमरूद", "पेरु"),
        Item("POMEGRANATE", "Pomegranate", "डाळिंब", "अनार"),
        Item("WATERMELON", "Watermelon", "कलिंगड", "तरबूज"),
        Item("COCONUT", "Coconut", "नारळ", "नारियल"),
    )
}

/**
 * Splits an utterance into receipt lines. Each item word starts a line; the amount is the last money amount
 * spoken before the next item word; "N किलो / ग्राम / डझन / नग" before the amount becomes the quantity text.
 * Words before the first item are ignored for lines. Returns empty when no item word is heard.
 */
object ItemParser {
    private class Vocab(val code: String, val words: List<String>, val name: String)

    fun parse(text: String, lang: Lang, priceNames: Map<String, String> = emptyMap()): List<SpokenLine> {
        val vocab = ItemWords.ALL.map { Vocab(it.code, it.all.map(TextNorm::norm).distinct(), it.display(lang)) } +
            priceNames.map { (name, code) -> Vocab(code, listOf(TextNorm.norm(name)), name) }
        val toks = SpeechParser.tokens(text)
        val norms = toks.map { it.second }

        // Find item word positions (longest phrase first; fuzzy ≤1 edit for words of 5+ characters).
        data class Hit(val at: Int, val len: Int, val v: Vocab)
        val hits = ArrayList<Hit>()
        var i = 0
        while (i < norms.size) {
            var found: Hit? = null
            for (v in vocab) for (w in v.words) {
                val parts = w.split(' ')
                if (i + parts.size > norms.size) continue
                val exact = parts.indices.all { norms[i + it] == parts[it] }
                val fuzzy = !exact && parts.size == 1 && w.length >= 5 && Text.levenshtein(norms[i], w) <= 1
                if ((exact || fuzzy) && (found == null || parts.size > found.len || (exact && found.len == parts.size))) found = Hit(i, parts.size, v)
            }
            if (found != null) { hits += found; i += found.len } else i++
        }
        if (hits.isEmpty()) return emptyList()

        return hits.mapIndexedNotNull { k, h ->
            val end = if (k + 1 < hits.size) hits[k + 1].at else toks.size
            val seg = toks.subList(h.at + h.len, end)
            val segText = seg.joinToString(" ") { it.first }
            val amount = SpeechParser.parse(segText, lang, withItems = false).amountPaise ?: return@mapIndexedNotNull null
            val unitAt = seg.indexOfFirst { it.second in NumberWords.UNITS }
            val qty = if (unitAt >= 0) seg.subList(0, unitAt + 1).joinToString(" ") { it.first } else null
            SpokenLine(h.v.code, h.v.name, qty, amount)
        }
    }
}
