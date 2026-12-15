package com.dhandrishti.core.speech

import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.model.PaymentMode

/** Spoken readback and confirmation prompts (spec §8.3). Every automatic action is also spoken. */
object Phrases {
    fun amount(paise: Long, lang: Lang): String {
        val r = paise / 100
        val p = paise % 100
        return when (lang) {
            Lang.MR -> "$r रुपये" + if (p > 0) " $p पैसे" else ""
            Lang.HI -> "$r रुपये" + if (p > 0) " $p पैसे" else ""
            Lang.EN -> "$r rupees" + if (p > 0) " $p paise" else ""
        }
    }

    fun kind(type: EntryType, mode: PaymentMode, lang: Lang): String = when (lang) {
        Lang.MR -> when {
            type == EntryType.UDHAAR_GIVEN -> "उधारी"
            type == EntryType.UDHAAR_REPAID -> "उधारी जमा"
            mode == PaymentMode.UPI -> "यूपीआय"
            mode == PaymentMode.MIXED -> "रोख आणि यूपीआय"
            else -> "रोख"
        }
        Lang.HI -> when {
            type == EntryType.UDHAAR_GIVEN -> "उधार"
            type == EntryType.UDHAAR_REPAID -> "उधार वापसी"
            mode == PaymentMode.UPI -> "यूपीआई"
            mode == PaymentMode.MIXED -> "नकद और यूपीआई"
            else -> "नकद"
        }
        Lang.EN -> when {
            type == EntryType.UDHAAR_GIVEN -> "credit given"
            type == EntryType.UDHAAR_REPAID -> "credit repaid"
            mode == PaymentMode.UPI -> "UPI"
            mode == PaymentMode.MIXED -> "cash and UPI"
            else -> "cash"
        }
    }

    /** "₹120 रोख नोंदवले" */
    fun recorded(paise: Long, type: EntryType, mode: PaymentMode, lang: Lang): String = when (lang) {
        Lang.MR -> "${amount(paise, lang)} ${kind(type, mode, lang)} नोंदवले"
        Lang.HI -> "${amount(paise, lang)} ${kind(type, mode, lang)} दर्ज किया"
        Lang.EN -> "${amount(paise, lang)} ${kind(type, mode, lang)} recorded"
    }

    /** "₹120 रोख, बरोबर?" */
    fun confirm(paise: Long, type: EntryType, mode: PaymentMode, lang: Lang): String = when (lang) {
        Lang.MR -> "${amount(paise, lang)} ${kind(type, mode, lang)}, बरोबर?"
        Lang.HI -> "${amount(paise, lang)} ${kind(type, mode, lang)}, सही?"
        Lang.EN -> "${amount(paise, lang)} ${kind(type, mode, lang)}, correct?"
    }

    fun cancelled(lang: Lang): String = when (lang) { Lang.MR -> "रद्द केले"; Lang.HI -> "रद्द किया"; Lang.EN -> "cancelled" }
}
