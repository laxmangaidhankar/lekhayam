package com.dhandrishti.app.llm

import android.content.Context
import com.dhandrishti.core.model.Lang
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Prompt templates from the `assets/prompts` folder (.txt) (spec §9.3). */
@Singleton
class PromptStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val cache = HashMap<String, String>()
    fun get(name: String, lang: Lang? = null): String {
        val t = synchronized(cache) { cache.getOrPut(name) { context.assets.open("prompts/$name.txt").bufferedReader().use { it.readText() } } }
        return if (lang == null) t else t.replace("{LANG}", when (lang) { Lang.MR -> "Marathi (Devanagari script)"; Lang.HI -> "Hindi (Devanagari script)"; else -> "simple English" })
    }
}
