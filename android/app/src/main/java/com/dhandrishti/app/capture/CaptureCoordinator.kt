package com.dhandrishti.app.capture

import android.util.Log
import com.dhandrishti.app.audio.TtsSpeaker
import com.dhandrishti.app.data.EntryWriter
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.data.db.PriceDao
import com.dhandrishti.app.data.db.UnmatchedDao
import com.dhandrishti.app.data.db.UnmatchedEntity
import com.dhandrishti.app.llm.LlmResolver
import com.dhandrishti.app.perf.PerfTracker
import com.dhandrishti.core.fusion.CommitAction
import com.dhandrishti.core.fusion.CommitPolicy
import com.dhandrishti.core.fusion.Cue
import com.dhandrishti.core.fusion.FusionEngine
import com.dhandrishti.core.fusion.FusionEvent
import com.dhandrishti.core.fusion.Resolution
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.fusion.Signal
import com.dhandrishti.core.fusion.SpeechCue
import com.dhandrishti.core.fusion.NoteSeen
import com.dhandrishti.core.fusion.SpeechAmount
import com.dhandrishti.core.fusion.UpiCredit
import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.speech.Phrases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID
import com.dhandrishti.core.model.EntryType
import javax.inject.Inject
import javax.inject.Singleton

data class PendingUi(val id: String, val draft: SaleDraft, val deadlineMs: Long, val spoken: String)
data class ConfirmUi(val id: String, val draft: SaleDraft, val question: String, val listenUntilMs: Long)

data class LiveState(
    val windowOpen: Boolean = false,
    val pending: PendingUi? = null,
    val confirm: ConfirmUi? = null,
    /** Draft to open in the manual edit sheet after a "NO". */
    val editDraft: SaleDraft? = null,
    val lastMessage: String? = null,
)

/**
 * Drives the FusionEngine from the SignalBus and applies the commit policy (spec §8.3):
 * pending commit with 5 s undo, confirm card with voice YES/NO, or the unmatched log.
 * Process-wide so UPI notifications are handled even when the camera service is off.
 */
@Singleton
class CaptureCoordinator @Inject constructor(
    private val bus: SignalBus,
    private val writer: EntryWriter,
    private val settings: SettingsRepository,
    private val tts: TtsSpeaker,
    private val priceDao: PriceDao,
    private val unmatchedDao: UnmatchedDao,
    private val llm: LlmResolver,
    private val perf: PerfTracker,
    @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) {
    private val udhaarOffText get() = context.getString(com.dhandrishti.app.R.string.udhaar_off)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    @Volatile private var rates: Map<String, Long> = emptyMap()
    @Volatile private var lang: Lang = Lang.MR
    @Volatile private var demo: Boolean = false
    private val engine = FusionEngine(rateOf = { rates[it] })
    private var pendingJob: Job? = null
    private var started = false
    /** Last transcript heard, stored only in local_notes. */
    @Volatile var lastTranscript: String? = null

    private sealed interface Input { data class Sig(val s: Signal) : Input; data class Tick(val now: Long) : Input }

    @Synchronized
    fun start() {
        if (started) return
        started = true
        scope.launch { priceDao.observeAll().collect { list -> rates = list.associate { it.itemCode to it.ratePaisePerKg } } }
        scope.launch { settings.settings.collect { lang = it.lang; demo = it.demoMode } }
        val ticks = flow { while (true) { emit(Input.Tick(System.currentTimeMillis())); delay(250) } }
        scope.launch {
            merge(bus.signals.map { Input.Sig(it) }, ticks).collect { input ->
                val events = when (input) {
                    is Input.Sig -> { handleCue(input.s); engine.onSignal(input.s) }
                    is Input.Tick -> engine.tick(input.now)
                }
                _state.update { it.copy(windowOpen = engine.isOpen) }
                events.forEach { handle(it) }
            }
        }
    }

    /** YES / NO / CANCEL apply to the pending commit or the confirm card. */
    private fun handleCue(s: Signal) {
        if (s !is SpeechCue) return
        val st = _state.value
        when (s.cue) {
            Cue.NO, Cue.CANCEL -> when {
                st.pending != null -> undo()
                st.confirm != null -> reject()
            }
            Cue.YES -> if (st.confirm != null && System.currentTimeMillis() <= st.confirm.listenUntilMs + 2000) accept()
            Cue.DONE -> {}
        }
    }

    private suspend fun handle(e: FusionEvent) {
        when (e) {
            is FusionEvent.WindowOpened -> {}
            is FusionEvent.WindowCancelled -> say(Phrases.cancelled(lang))
            is FusionEvent.WindowClosed -> {
                val t0 = System.nanoTime()
                when (val r = e.resolution) {
                    is Resolution.Unmatched -> logUnmatched(r.signals, r.reason)
                    is Resolution.Resolved -> route(withSource(r.draft), r.signals)
                }
                perf.record("fusion", (System.nanoTime() - t0) / 1_000_000)
            }
        }
    }

    private fun withSource(d: SaleDraft) = if (demo) d.copy(source = CaptureSource.DEMO) else d

    private suspend fun route(draft: SaleDraft, signals: List<Signal>) {
        // Cash only for now: udhaar is parked in "Check these" so nothing is lost and nothing wrong is saved.
        if (!UDHAAR_ENABLED && draft.type != EntryType.SALE) {
            logDraftUnmatched(draft, "udhaar off")
            notice(udhaarOffText)
            return
        }
        when (CommitPolicy.decide(draft.confidenceBp, llm.available)) {
            CommitAction.PENDING_COMMIT -> pending(draft)
            CommitAction.CONFIRM -> confirm(draft)
            CommitAction.UNMATCHED -> logUnmatched(signals, "low confidence ${draft.confidenceBp / 100}%")
            CommitAction.ASK_LLM -> {
                val resolved = llm.resolve(signals, draft, lastTranscript)
                if (resolved != null && resolved.confidenceBp >= CommitPolicy.AUTO_BP) pending(resolved) else confirm(resolved ?: draft)
            }
        }
    }

    private suspend fun pending(draft: SaleDraft) {
        // A new sale arrived while the previous one was still in its undo window: commit the previous one now
        // (it would have committed anyway) instead of dropping it.
        _state.value.pending?.let { prev ->
            pendingJob?.cancel()
            _state.update { it.copy(pending = null) }
            commit(prev.draft)
        }
        val text = Phrases.recorded(draft.amountPaise, draft.type, draft.mode, lang)
        val p = PendingUi(UUID.randomUUID().toString(), draft, System.currentTimeMillis() + UNDO_MS, text)
        _state.update { it.copy(pending = p, lastMessage = text) }
        say(text)
        pendingJob?.cancel()
        pendingJob = scope.launch {
            delay(UNDO_MS)
            if (_state.value.pending?.id == p.id) {
                commit(p.draft)
                _state.update { if (it.pending?.id == p.id) it.copy(pending = null) else it }
            }
        }
    }

    private suspend fun confirm(draft: SaleDraft) {
        // An unanswered confirm card is not lost: it goes to "Check these".
        _state.value.confirm?.let { prev ->
            _state.update { it.copy(confirm = null) }
            logDraftUnmatched(prev.draft, "not confirmed")
        }
        val q = Phrases.confirm(draft.amountPaise, draft.type, draft.mode, lang)
        _state.update { it.copy(confirm = ConfirmUi(UUID.randomUUID().toString(), draft, q, System.currentTimeMillis() + LISTEN_MS)) }
        say(q)
    }

    fun undo() {
        pendingJob?.cancel()
        _state.update { it.copy(pending = null, lastMessage = Phrases.cancelled(lang)) }
        say(Phrases.cancelled(lang))
    }

    /** YES on the confirm card (voice or tap). */
    fun accept() {
        val c = _state.value.confirm ?: return
        _state.update { it.copy(confirm = null) }
        val d = c.draft.copy(source = if (demo) CaptureSource.DEMO else CaptureSource.VOICE_CONFIRMED)
        scope.launch {
            commit(d)
            say(Phrases.recorded(d.amountPaise, d.type, d.mode, lang))
        }
    }

    /** NO on the confirm card → open the manual edit sheet prefilled. */
    fun reject() {
        val c = _state.value.confirm ?: return
        _state.update { it.copy(confirm = null, editDraft = c.draft) }
    }

    /** A short on-screen message (no speech), e.g. "this note was already received today". */
    fun notice(text: String) = _state.update { it.copy(lastMessage = text) }

    /** "Edit" on the pending card: stop the auto-save and open the entry sheet with this draft. */
    fun editPending() {
        val p = _state.value.pending ?: return
        pendingJob?.cancel()
        _state.update { it.copy(pending = null, editDraft = p.draft) }
    }

    fun clearEdit() = _state.update { it.copy(editDraft = null) }

    /** Commit the pending entry immediately (tap on the chip). */
    fun commitNow() {
        val p = _state.value.pending ?: return
        pendingJob?.cancel()
        _state.update { it.copy(pending = null) }
        scope.launch { commit(p.draft) }
    }

    private suspend fun commit(d: SaleDraft) {
        val t0 = System.nanoTime()
        runCatching { writer.commit(d, asrText = lastTranscript) }
            .onFailure { Log.e(TAG, "commit failed", it) }
        lastTranscript = null
        perf.record("ledger_write", (System.nanoTime() - t0) / 1_000_000)
    }

    private suspend fun logDraftUnmatched(d: SaleDraft, reason: String) {
        val signals = buildList<Signal> {
            d.evidence.upiAmountPaise?.let { add(UpiCredit(0, it)) }
            d.evidence.notes.forEachIndexed { i, n -> add(NoteSeen(0, n.denom, i.toLong())) }
            add(SpeechAmount(0, d.amountPaise))
        }
        logUnmatched(signals, reason)
    }

    private suspend fun logUnmatched(signals: List<Signal>, reason: String) {
        if (signals.isEmpty()) return
        unmatchedDao.insert(UnmatchedEntity(tsMs = System.currentTimeMillis(), signalsJson = signalJson.encodeToString(ListSerializer(Signal.serializer()), signals), reason = reason))
    }

    private fun say(text: String) = tts.speak(text, lang)

    companion object {
        /** Udhaar capture is switched off in this phase (cash only). */
        const val UDHAAR_ENABLED = false

        const val UNDO_MS = 5000L
        const val LISTEN_MS = 6000L
        private const val TAG = "CaptureCoordinator"
        val signalJson = Json { encodeDefaults = false; classDiscriminator = "kind" }
    }
}
