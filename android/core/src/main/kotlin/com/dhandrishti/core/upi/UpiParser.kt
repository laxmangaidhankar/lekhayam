package com.dhandrishti.core.upi

import com.dhandrishti.core.util.Money

/** A parsed incoming-payment notification. [ref] is raw and must be HMAC-hashed by the caller immediately. */
data class UpiParsed(val paise: Long, val payerName: String?, val ref: String?)

/**
 * Parses UPI "money received" notifications (spec §7.8). Pure and table-driven so formats can be
 * adjusted after testing on real devices. Outgoing payments (sent/paid/debited) are ignored.
 */
object UpiParser {
    val DEFAULT_PACKAGES = listOf(
        "com.phonepe.app",                         // PhonePe
        "com.phonepe.app.business",                // PhonePe Business (verify on device)
        "com.google.android.apps.nbu.paisa.user",  // Google Pay
        "net.one97.paytm",                         // Paytm
        "com.paytm.business",                      // Paytm for Business (verify on device)
        "in.org.npci.upiapp",                      // BHIM
    )

    private val AMOUNT = Regex("""(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val CREDIT = Regex("""received|credited|paid you|sent you|प्राप्त|मिळाले|जमा""", RegexOption.IGNORE_CASE)
    private val INCOMING_VERB = Regex("""paid you|sent you""", RegexOption.IGNORE_CASE)
    private val DEBIT = Regex("""\b(debited|you paid|paid to|sent to|you sent)\b|भेजे|पाठवले""", RegexOption.IGNORE_CASE)
    private val NAME = """[A-Za-zऀ-ॿ][A-Za-zऀ-ॿ .']{0,40}?"""
    private val FROM = Regex("""\bfrom\s+($NAME)(?=\s*(?:[.,:;]|\bon\b|\bvia\b|\bto\b|\bupi\b|\bref\b|$))""", RegexOption.IGNORE_CASE)
    private val PAID_YOU = Regex("""^($NAME)\s+(?:has\s+)?(?:paid|sent)\s+you""", RegexOption.IGNORE_CASE)
    private val REF = Regex("""(?:upi\s*ref(?:erence)?(?:\s*no)?|ref(?:erence)?\s*no|utr|txn\s*id)\.?[\s:#-]*([A-Za-z0-9]{8,35})""", RegexOption.IGNORE_CASE)

    fun parse(title: String?, text: String?, bigText: String? = null): UpiParsed? {
        val lines = listOfNotNull(title, text, bigText).map { it.trim() }.filter { it.isNotEmpty() }
        val all = lines.joinToString(" \n ")
        if (all.isEmpty() || !CREDIT.containsMatchIn(all)) return null
        if (DEBIT.containsMatchIn(all) && !INCOMING_VERB.containsMatchIn(all)) return null
        val paise = AMOUNT.find(all)?.groupValues?.get(1)?.let(Money::parseRupees) ?: return null
        if (paise <= 0) return null
        val payer = lines.firstNotNullOfOrNull { FROM.find(it)?.groupValues?.get(1)?.trim() }
            ?: lines.firstNotNullOfOrNull { PAID_YOU.find(it)?.groupValues?.get(1)?.trim() }
        return UpiParsed(paise, payer?.takeIf { it.isNotBlank() }, REF.find(all)?.groupValues?.get(1))
    }
}

/** Drops a repeat of the same amount from the same package within 60 s (spec §7.8). */
class UpiDeduper(private val windowMs: Long = 60_000) {
    private val recent = ArrayDeque<Triple<String, Long, Long>>() // pkg, paise, ts

    @Synchronized
    fun accept(pkg: String, paise: Long, tsMs: Long): Boolean {
        while (recent.isNotEmpty() && tsMs - recent.first().third > windowMs) recent.removeFirst()
        if (recent.any { it.first == pkg && it.second == paise }) return false
        recent.addLast(Triple(pkg, paise, tsMs))
        return true
    }
}
