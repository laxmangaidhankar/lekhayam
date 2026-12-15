package com.dhandrishti.core.util

/** Input rules for registration, login and manual entries. Each check returns null when OK, else a reason code. */
object Validate {
    enum class Problem { REQUIRED, TOO_SHORT, TOO_LONG, BAD_CHARS, BAD_MOBILE, PIN_LENGTH, PIN_EASY, BAD_NUMBER, TOO_SMALL, TOO_LARGE }

    /** Shop or person name: 2–40 characters, letters (any script incl. Devanagari marks), digits, space and . & ' - */
    fun name(s: String): Problem? {
        val t = s.trim()
        return when {
            t.isEmpty() -> Problem.REQUIRED
            t.length < 2 -> Problem.TOO_SHORT
            t.length > 40 -> Problem.TOO_LONG
            t.any { !(it.isLetterOrDigit() || it == ' ' || it in ".&'-" || Character.getType(it).let { ty -> ty == Character.NON_SPACING_MARK.toInt() || ty == Character.COMBINING_SPACING_MARK.toInt() }) } -> Problem.BAD_CHARS
            t.none { it.isLetter() } -> Problem.BAD_CHARS
            else -> null
        }
    }

    /** Indian mobile: exactly 10 digits, first digit 6–9. */
    fun mobile(s: String): Problem? = when {
        s.isEmpty() -> Problem.REQUIRED
        s.length != 10 || s.any { !it.isDigit() } || s[0] !in '6'..'9' -> Problem.BAD_MOBILE
        else -> null
    }

    /** 4 digits, not all the same and not a straight run (1234, 9876). */
    fun pin(s: String): Problem? {
        if (s.length != 4 || s.any { !it.isDigit() }) return Problem.PIN_LENGTH
        val d = s.map { it - '0' }
        val same = d.all { it == d[0] }
        val up = (1..3).all { d[it] == d[it - 1] + 1 }
        val down = (1..3).all { d[it] == d[it - 1] - 1 }
        return if (same || up || down) Problem.PIN_EASY else null
    }

    /** Rupees as typed ("120", "12.5"): ₹1 to ₹50,000, at most 2 decimals. */
    fun rupees(s: String, minPaise: Long = 100, maxPaise: Long = 5_000_000): Problem? {
        if (s.isBlank()) return Problem.REQUIRED
        val p = Money.parseRupees(s.trim()) ?: return Problem.BAD_NUMBER
        return when { p < minPaise -> Problem.TOO_SMALL; p > maxPaise -> Problem.TOO_LARGE; else -> null }
    }

    /** Units a vendor uses. [label] is what is printed on the receipt. */
    enum class Unit(val label: String, val maxQty: Double, vararg val words: String) {
        KG("kg", 500.0, "kg", "kgs", "kilo", "किलो", "किलोग्राम"),
        G("g", 50_000.0, "g", "gm", "gram", "grams", "ग्राम", "ग्रॅम"),
        PC("pc", 1000.0, "pc", "pcs", "piece", "nag", "नग", "पीस"),
        DOZEN("dozen", 100.0, "dozen", "डझन", "दर्जन"),
        L("L", 500.0, "l", "litre", "liter", "लीटर", "लिटर"),
        ML("ml", 50_000.0, "ml", "मिली");

        companion object {
            fun from(word: String): Unit? = entries.firstOrNull { u -> u.words.any { it.equals(word.trim(), ignoreCase = true) } }
        }
    }

    /** Quantity number: > 0, at most 3 decimals, within the unit's sane maximum. Blank is allowed (quantity optional). */
    fun qty(s: String, unit: Unit): Problem? {
        if (s.isBlank()) return null
        if (!Regex("""\d{1,6}(\.\d{1,3})?""").matches(s.trim())) return Problem.BAD_NUMBER
        val v = s.trim().toDouble()
        return when { v <= 0.0 -> Problem.TOO_SMALL; v > unit.maxQty -> Problem.TOO_LARGE; else -> null }
    }

    /** "2 kg", "500g", "1.5 किलो", "अर्धा किलो" → number text + unit; null when it cannot be read. */
    fun splitQty(text: String?): Pair<String, Unit>? {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return null
        val m = Regex("""^(\d+(?:\.\d+)?)\s*(\S+)?$""").find(t)
        if (m != null) return m.groupValues[1] to (m.groupValues[2].takeIf { it.isNotEmpty() }?.let { Unit.from(it) ?: return null } ?: Unit.KG)
        val words = t.split(Regex("\\s+"))
        val unit = words.lastOrNull()?.let { Unit.from(it) } ?: return null
        val n = when (words.dropLast(1).joinToString(" ")) {
            "", "एक", "ek" -> "1"; "अर्धा", "आधा", "half" -> "0.5"; "पाव" -> "0.25"; "दीड", "डेढ़" -> "1.5"; "दोन", "दो" -> "2"
            else -> return null
        }
        return n to unit
    }

    /** Stored / printed form: "1.5 kg". */
    fun formatQty(number: String, unit: Unit): String? = number.trim().takeIf { it.isNotEmpty() }?.let { "$it ${unit.label}" }
}
