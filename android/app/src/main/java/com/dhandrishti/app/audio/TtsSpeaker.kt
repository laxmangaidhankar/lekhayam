package com.dhandrishti.app.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import com.dhandrishti.core.model.Lang
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Spoken readback via Android TextToSpeech: mr-IN → hi-IN → en-IN fallback (spec §3.1). Works offline if voices are installed. */
@Singleton
class TtsSpeaker @Inject constructor(@ApplicationContext private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val queue = ArrayList<Pair<String, Lang>>()
    @Volatile var speaking = false
        private set

    private fun ensure() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) synchronized(queue) { queue.forEach { (t, l) -> speakNow(t, l) }; queue.clear() }
        }
    }

    fun speak(text: String, lang: Lang) {
        ensure()
        if (!ready) synchronized(queue) { queue += text to lang } else speakNow(text, lang)
    }

    private fun speakNow(text: String, lang: Lang) {
        val t = tts ?: return
        val candidates = when (lang) {
            Lang.MR -> listOf(Locale.forLanguageTag("mr-IN"), Locale.forLanguageTag("hi-IN"), Locale.forLanguageTag("en-IN"))
            Lang.HI -> listOf(Locale.forLanguageTag("hi-IN"), Locale.forLanguageTag("en-IN"))
            Lang.EN -> listOf(Locale.forLanguageTag("en-IN"), Locale.ENGLISH)
        }
        candidates.firstOrNull { t.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }?.let { t.language = it }
        speaking = true
        t.speak(text, TextToSpeech.QUEUE_ADD, null, "dd-${System.nanoTime()}")
        t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(id: String?) { speaking = true }
            override fun onDone(id: String?) { speaking = false }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { speaking = false }
        })
    }
}
