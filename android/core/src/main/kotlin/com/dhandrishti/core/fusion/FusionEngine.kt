package com.dhandrishti.core.fusion

import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Evidence
import com.dhandrishti.core.model.ItemLine
import com.dhandrishti.core.model.NoteEvidence
import com.dhandrishti.core.model.PaymentMode

/** Which rule of spec §8.2 produced a resolution. */
enum class FusionCase { UDHAAR, REPAID, UPI_ONLY, UPI_PLUS_NOTES, SPOKEN_NOTES_CHANGE, SPOKEN_NOTES_INCONSISTENT, SPOKEN_ONLY, NOTES_ONLY, WEIGHT_ONLY, NONE }

enum class CloseReason { DONE_CUE, UPI_GRACE, SCALE_ZERO, MAX_WINDOW }

sealed interface Resolution {
    val signals: List<Signal>
    data class Resolved(val draft: SaleDraft, val case: FusionCase, override val signals: List<Signal>) : Resolution
    data class Unmatched(val reason: String, override val signals: List<Signal>) : Resolution
}

sealed interface FusionEvent {
    data class WindowOpened(val tsMs: Long) : FusionEvent
    data class WindowClosed(val tsMs: Long, val reason: CloseReason, val resolution: Resolution) : FusionEvent
    data class WindowCancelled(val tsMs: Long, val signals: List<Signal>) : FusionEvent
}

data class FusionConfig(
    val upiGraceMs: Long = 1500,
    val scaleZeroQuietMs: Long = 3000,
    val maxWindowMs: Long = 15000,
)

/**
 * Transaction-window state machine + deterministic resolution rules (spec §8).
 * Pure: time comes only from signal timestamps and [tick]. Not thread-safe; drive it from one coroutine.
 */
class FusionEngine(
    private val config: FusionConfig = FusionConfig(),
    private val rateOf: (itemCode: String) -> Long? = { null },
) {
    private var openedAt: Long? = null
    private val window = ArrayList<Signal>()
    private var upiDeadline: Long? = null
    private var zeroAt: Long? = null
    private var motionActive = false
    private var motionQuietSince = 0L
    /** Note tracks that belonged to already-closed windows; a late serial re-send for them must not open a new one. */
    private val closedTracks = ArrayDeque<Long>()

    val isOpen: Boolean get() = openedAt != null

    fun onSignal(s: Signal): List<FusionEvent> {
        val out = ArrayList<FusionEvent>()
        if (s is MotionChange) {
            motionActive = s.active
            if (!s.active) motionQuietSince = s.tsMs
        }
        out += tick(s.tsMs)
        if (openedAt == null && s is NoteSeen && s.trackId in closedTracks) return out
        if (openedAt == null) {
            val opens = s is ScaleStable || s is NoteSeen || s is SpeechAmount || s is UpiCredit || s is SpeechItem
            if (!opens) return out
            openedAt = s.tsMs
            out += FusionEvent.WindowOpened(s.tsMs)
        }
        when (s) {
            is SpeechCue -> when (s.cue) {
                Cue.DONE -> { window += s; out += close(s.tsMs, CloseReason.DONE_CUE) }
                Cue.CANCEL -> { out += FusionEvent.WindowCancelled(s.tsMs, window.toList()); reset() }
                Cue.YES, Cue.NO -> {} // handled by the commit controller
            }
            is UpiCredit -> { window += s; if (upiDeadline == null) upiDeadline = s.tsMs + config.upiGraceMs }
            is ScaleZero -> { window += s; zeroAt = s.tsMs }
            is ScaleStable -> { window += s; zeroAt = null }
            is MotionChange -> {}
            else -> window += s
        }
        return out
    }

    /** Advance time; closes windows whose deadline passed. Call about every 250 ms. */
    fun tick(nowMs: Long): List<FusionEvent> {
        val opened = openedAt ?: return emptyList()
        upiDeadline?.let { if (nowMs >= it) return close(it, CloseReason.UPI_GRACE) }
        zeroAt?.let { z ->
            val quietFrom = maxOf(z, motionQuietSince)
            if (!motionActive && nowMs - quietFrom >= config.scaleZeroQuietMs) return close(nowMs, CloseReason.SCALE_ZERO)
        }
        if (nowMs - opened >= config.maxWindowMs) return close(opened + config.maxWindowMs, CloseReason.MAX_WINDOW)
        return emptyList()
    }

    /** Close the current window now (e.g. user tapped "done"). */
    fun forceClose(nowMs: Long): List<FusionEvent> = if (openedAt == null) emptyList() else close(nowMs, CloseReason.DONE_CUE)

    private fun close(ts: Long, reason: CloseReason): List<FusionEvent> {
        val signals = window.toList()
        signals.filterIsInstance<NoteSeen>().forEach { closedTracks.addLast(it.trackId); if (closedTracks.size > 64) closedTracks.removeFirst() }
        reset()
        return listOf(FusionEvent.WindowClosed(ts, reason, resolve(signals, rateOf)))
    }

    private fun reset() { openedAt = null; window.clear(); upiDeadline = null; zeroAt = null }

    companion object {
        /** Deterministic rules of spec §8.2 (order documented in BUILD_LOG). Confidence in basis points. */
        fun resolve(signals: List<Signal>, rateOf: (String) -> Long? = { null }): Resolution {
            val upis = signals.filterIsInstance<UpiCredit>()
            val upi = upis.sumOf { it.paise }
            // One note per track; a later sighting of the same track may carry the serial hash (close-up gesture).
            val notes = signals.filterIsInstance<NoteSeen>().groupBy { it.trackId }.values.map { g -> g.firstOrNull { it.serialHash != null }?.let { s -> g.first().copy(serialHash = s.serialHash) } ?: g.first() }
            val notesPaise = notes.sumOf { it.denom * 100L }
            val spokenSig = signals.filterIsInstance<SpeechAmount>().lastOrNull()
            val spoken = spokenSig?.paise
            val grams = signals.filterIsInstance<ScaleStable>().lastOrNull()?.grams
            val itemCode = spokenSig?.itemCode ?: signals.filterIsInstance<SpeechItem>().lastOrNull()?.itemCode
            val rate = itemCode?.let(rateOf)
            val est = if (rate != null && grams != null) rate * grams / 1000 else null
            val intent = spokenSig?.intent ?: Intent.NONE

            data class R(val type: EntryType, val mode: PaymentMode, val amount: Long, val cash: Long, val upi: Long, val bp: Int, val case: FusionCase)

            val r: R = when {
                spoken != null && intent == Intent.UDHAAR -> {
                    val hasCustomer = spokenSig.customerId != null || spokenSig.customerName != null
                    R(EntryType.UDHAAR_GIVEN, PaymentMode.UDHAAR, spoken, 0, 0, 8000, FusionCase.UDHAAR)
                }
                spoken != null && intent == Intent.REPAID ->
                    if (upi > 0) R(EntryType.UDHAAR_REPAID, PaymentMode.UPI, spoken, 0, spoken, 8000, FusionCase.REPAID)
                    else R(EntryType.UDHAAR_REPAID, PaymentMode.CASH, spoken, spoken, 0, 8000, FusionCase.REPAID)
                upi > 0 && notes.isEmpty() -> {
                    val conflict = spoken != null && spoken != upi
                    R(EntryType.SALE, PaymentMode.UPI, upi, 0, upi, if (conflict) 7500 else 9500, FusionCase.UPI_ONLY)
                }
                upi > 0 -> {
                    val cashPart = if (spoken != null && spoken > upi) spoken - upi else notesPaise
                    R(EntryType.SALE, PaymentMode.MIXED, upi + cashPart, cashPart, upi, 7500, FusionCase.UPI_PLUS_NOTES)
                }
                spoken != null && notes.isNotEmpty() -> {
                    val smallest = notes.minOf { it.denom } * 100L
                    if (notesPaise >= spoken && notesPaise - spoken < smallest)
                        R(EntryType.SALE, PaymentMode.CASH, spoken, spoken, 0, 9000, FusionCase.SPOKEN_NOTES_CHANGE)
                    else R(EntryType.SALE, PaymentMode.CASH, spoken, spoken, 0, 5500, FusionCase.SPOKEN_NOTES_INCONSISTENT)
                }
                spoken != null ->
                    if (intent == Intent.UPI) R(EntryType.SALE, PaymentMode.UPI, spoken, 0, spoken, 7000, FusionCase.SPOKEN_ONLY)
                    else R(EntryType.SALE, PaymentMode.CASH, spoken, spoken, 0, 7000, FusionCase.SPOKEN_ONLY)
                notes.isNotEmpty() -> R(EntryType.SALE, PaymentMode.CASH, notesPaise, notesPaise, 0, 5500, FusionCase.NOTES_ONLY)
                est != null && est > 0 -> R(EntryType.SALE, PaymentMode.CASH, est, est, 0, 4000, FusionCase.WEIGHT_ONLY)
                else -> return Resolution.Unmatched("no usable amount", signals)
            }

            var bp = r.bp
            if (est != null && est > 0 && kotlin.math.abs(r.amount - est) * 100 > 35 * est) bp -= 2000
            val own = signals.mapNotNull {
                when (it) { is ScaleStable -> it.confBp; is NoteSeen -> it.confBp; is SpeechAmount -> it.confBp; else -> null }
            }
            if (own.isNotEmpty()) bp = (bp * 7 + own.average().toInt() * 3) / 10
            bp = bp.coerceIn(0, 10000)
            // §8.2: udhaar needs a customer; without one it must be confirmed, never auto-committed.
            if (r.type == EntryType.UDHAAR_GIVEN && spokenSig?.customerId == null && spokenSig?.customerName == null)
                bp = minOf(bp, CommitPolicy.AUTO_BP - 1)

            val evidence = Evidence(
                scaleGrams = grams,
                notes = notes.map { NoteEvidence(it.denom, it.serialHash) },
                speechAmountPaise = spoken,
                speechIntent = spokenSig?.intent?.takeIf { it != Intent.NONE }?.name,
                upiAmountPaise = upi.takeIf { it > 0 },
                upiRefHash = upis.firstNotNullOfOrNull { it.refHash },
                sceneHash = signals.filterIsInstance<SceneSnapshot>().lastOrNull()?.dHashHex,
            )
            val spokenLines = spokenSig?.lines.orEmpty()
            val items = when {
                spokenLines.isNotEmpty() -> spokenLines.map { ItemLine(it.code, name = it.name, qty = it.qty, amountPaise = it.amountPaise) }
                itemCode != null && grams != null -> listOf(ItemLine(itemCode, grams = grams, ratePaisePerKg = rate))
                else -> emptyList()
            }
            val draft = SaleDraft(
                type = r.type, mode = r.mode, amountPaise = r.amount, cashPaise = r.cash, upiPaise = r.upi, items = items,
                customerId = spokenSig?.customerId,
                customerName = spokenSig?.customerName ?: upis.firstNotNullOfOrNull { it.payerName }.takeIf { r.type == EntryType.UDHAAR_REPAID },
                confidenceBp = bp, evidence = evidence,
            )
            return Resolution.Resolved(draft, r.case, signals)
        }
    }
}

/** Commit policy (spec §8.3). */
enum class CommitAction { PENDING_COMMIT, ASK_LLM, CONFIRM, UNMATCHED }

object CommitPolicy {
    const val AUTO_BP = 7500
    const val CONFIRM_BP = 5000

    fun decide(confBp: Int, llmAvailable: Boolean): CommitAction = when {
        confBp >= AUTO_BP -> CommitAction.PENDING_COMMIT
        confBp >= CONFIRM_BP -> if (llmAvailable) CommitAction.ASK_LLM else CommitAction.CONFIRM
        else -> CommitAction.UNMATCHED
    }
}
