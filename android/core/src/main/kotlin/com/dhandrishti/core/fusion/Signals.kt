package com.dhandrishti.core.fusion

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class Intent { CASH, UPI, UDHAAR, REPAID, NONE }
enum class Cue { DONE, YES, NO, CANCEL }

/**
 * Capture signals (spec §7.9). Serializable so demo scenarios and the LLM resolver can use them.
 * Not part of any signed format.
 */
@Serializable
sealed interface Signal { val tsMs: Long }

@Serializable @SerialName("ScaleStable")
data class ScaleStable(override val tsMs: Long = 0, val grams: Long, val confBp: Int = 9000) : Signal

@Serializable @SerialName("ScaleZero")
data class ScaleZero(override val tsMs: Long = 0) : Signal

@Serializable @SerialName("NoteSeen")
data class NoteSeen(override val tsMs: Long = 0, val denom: Int, val trackId: Long, val confBp: Int = 9000, val serialHash: String? = null) : Signal

@Serializable @SerialName("SpeechAmount")
data class SpeechAmount(
    override val tsMs: Long = 0,
    val paise: Long,
    val intent: Intent = Intent.NONE,
    val customerId: String? = null,
    val confBp: Int = 8000,
    /** Price-list item heard in the same utterance (extension of spec §7.9, used for `est`). */
    val itemCode: String? = null,
    /** Customer name heard; resolved to customerId by the app. Never signed. */
    val customerName: String? = null,
    /** Spoken receipt lines; when present, [paise] is their total. */
    val lines: List<com.dhandrishti.core.speech.SpokenLine> = emptyList(),
) : Signal

/** An item name heard without an amount (extension, used for the weight-only rule). */
@Serializable @SerialName("SpeechItem")
data class SpeechItem(override val tsMs: Long = 0, val itemCode: String) : Signal

@Serializable @SerialName("SpeechCue")
data class SpeechCue(override val tsMs: Long = 0, val cue: Cue) : Signal

@Serializable @SerialName("UpiCredit")
data class UpiCredit(override val tsMs: Long = 0, val paise: Long, val payerName: String? = null, val refHash: String? = null, val pkg: String = "") : Signal

@Serializable @SerialName("MotionChange")
data class MotionChange(override val tsMs: Long = 0, val active: Boolean) : Signal

@Serializable @SerialName("SceneSnapshot")
data class SceneSnapshot(override val tsMs: Long = 0, val dHashHex: String) : Signal
