package com.dhandrishti.core.model

import com.dhandrishti.core.json.CanonicalJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Ledger payloads (spec §5.2). Integers only; null fields are omitted when canonicalised. */
sealed interface LedgerPayload {
    val type: EntryType
    val tsMs: Long
}

@Serializable
data class ItemLine(
    val itemCode: String,
    val grams: Long? = null,
    val units: Int? = null,
    val ratePaisePerKg: Long? = null,
    /** Receipt fields: display name, spoken quantity text, line amount. */
    val name: String? = null,
    val qty: String? = null,
    val amountPaise: Long? = null,
)

@Serializable
data class NoteEvidence(val denom: Int, val serialHash: String? = null)

@Serializable
data class Evidence(
    val scaleGrams: Long? = null,
    val notes: List<NoteEvidence> = emptyList(),
    val speechAmountPaise: Long? = null,
    val speechIntent: String? = null,
    val upiAmountPaise: Long? = null,
    val upiRefHash: String? = null,
    val sceneHash: String? = null,
    val llmUsed: Boolean = false,
)

@Serializable
data class SalePayload(
    override val type: EntryType,
    override val tsMs: Long,
    val monoMs: Long,
    val bootId: String,
    val amountPaise: Long,
    val mode: PaymentMode,
    val cashPaise: Long = 0,
    val upiPaise: Long = 0,
    val items: List<ItemLine> = emptyList(),
    val customerId: String? = null,
    val source: CaptureSource,
    val confidenceBp: Int,
    val evidence: Evidence,
) : LedgerPayload

@Serializable
data class StockPayload(
    override val type: EntryType,
    override val tsMs: Long,
    val monoMs: Long,
    val bootId: String,
    val amountPaise: Long,
    val items: List<ItemLine>,
    val billImageHash: String? = null,
    val source: CaptureSource,
) : LedgerPayload

@Serializable
data class CorrectionPayload(
    override val type: EntryType,
    override val tsMs: Long,
    val monoMs: Long,
    val bootId: String,
    val targetSeq: Long,
    val action: String,
    val newAmountPaise: Long? = null,
    val reason: String,
) : LedgerPayload {
    companion object { const val VOID = "VOID"; const val AMEND = "AMEND" }
}

@Serializable
data class DayPayload(
    override val type: EntryType,
    override val tsMs: Long,
    val monoMs: Long,
    val bootId: String,
    val dayKey: String,
    val totalsPaise: Map<String, Long> = emptyMap(),
    val count: Int = 0,
) : LedgerPayload

@Serializable
data class KeyInitPayload(
    override val type: EntryType,
    override val tsMs: Long,
    val keyFingerprint: String,
    val securityLevel: SecurityLevel,
    val appVersion: String,
) : LedgerPayload

object Payloads {
    @Suppress("UNCHECKED_CAST")
    fun serializerFor(p: LedgerPayload): KSerializer<LedgerPayload> = when (p) {
        is SalePayload -> SalePayload.serializer()
        is StockPayload -> StockPayload.serializer()
        is CorrectionPayload -> CorrectionPayload.serializer()
        is DayPayload -> DayPayload.serializer()
        is KeyInitPayload -> KeyInitPayload.serializer()
    } as KSerializer<LedgerPayload>

    fun canonicalBytes(p: LedgerPayload): ByteArray = CanonicalJson.encode(serializerFor(p), p)

    /** Decodes a stored canonical payload by its "type" field. Returns null for unknown or corrupt rows. */
    fun decode(json: String): LedgerPayload? = runCatching {
        val j = CanonicalJson.json
        val el = j.parseToJsonElement(json)
        when (EntryType.valueOf(el.jsonObject.getValue("type").jsonPrimitive.content)) {
            EntryType.SALE, EntryType.UDHAAR_GIVEN, EntryType.UDHAAR_REPAID -> j.decodeFromJsonElement(SalePayload.serializer(), el)
            EntryType.STOCK_PURCHASE -> j.decodeFromJsonElement(StockPayload.serializer(), el)
            EntryType.CORRECTION -> j.decodeFromJsonElement(CorrectionPayload.serializer(), el)
            EntryType.DAY_OPEN, EntryType.DAY_CLOSE -> j.decodeFromJsonElement(DayPayload.serializer(), el)
            EntryType.KEY_INIT -> j.decodeFromJsonElement(KeyInitPayload.serializer(), el)
        }
    }.getOrNull()
}
