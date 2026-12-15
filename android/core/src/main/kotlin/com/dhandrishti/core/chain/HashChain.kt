package com.dhandrishti.core.chain

import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.crypto.Hex
import com.dhandrishti.core.crypto.P256
import com.dhandrishti.core.crypto.Sha256
import java.nio.ByteBuffer

/** Hash-chain primitives (spec §6.2). */
object HashChain {
    private val DOMAIN = "DD-ENTRY-v1".toByteArray(Charsets.US_ASCII)
    val GENESIS_PREV: ByteArray = ByteArray(32)
    val GENESIS_PREV_HEX: String = Hex.encode(GENESIS_PREV)

    fun payloadHash(payloadBytes: ByteArray): ByteArray = Sha256.of(payloadBytes)

    fun entryHash(seq: Long, prevHash: ByteArray, payloadHash: ByteArray): ByteArray {
        require(prevHash.size == 32 && payloadHash.size == 32)
        val seqBytes = ByteBuffer.allocate(8).putLong(seq).array() // big-endian u64
        return Sha256.of(DOMAIN, seqBytes, prevHash, payloadHash)
    }

    /** Everything needed for a ledger row except the signature. */
    data class Built(val seq: Long, val payloadJson: String, val payloadHashHex: String, val prevHashHex: String, val entryHash: ByteArray) {
        val entryHashHex: String get() = Hex.encode(entryHash)
    }

    fun build(seq: Long, prevHashHex: String, payloadBytes: ByteArray): Built {
        val ph = payloadHash(payloadBytes)
        val eh = entryHash(seq, Hex.decode(prevHashHex), ph)
        return Built(seq, payloadBytes.toString(Charsets.UTF_8), Hex.encode(ph), prevHashHex, eh)
    }
}

/** A stored ledger row, as the verifier sees it. */
data class ChainRow(
    val seq: Long,
    val payloadJson: String,
    val payloadHashHex: String,
    val prevHashHex: String,
    val entryHashHex: String,
    val sigB64u: String,
)

enum class ChainFailure(val description: String) {
    EMPTY("Ledger is empty"),
    SEQ_GAP("An entry is missing or out of order"),
    PAYLOAD_ALTERED("Recorded data altered after capture"),
    ENTRY_HASH_MISMATCH("Entry hash does not match its contents"),
    PREV_LINK_BROKEN("Link to the previous entry is broken"),
    BAD_SIGNATURE("Signature does not match the device key"),
}

data class ChainReport(
    val valid: Boolean,
    val length: Int,
    val headHashHex: String?,
    val firstBadSeq: Long? = null,
    val reason: ChainFailure? = null,
)

/** Pure chain verification (spec §6.2). */
object ChainVerifier {
    fun verify(rows: List<ChainRow>, publicKeyRaw: ByteArray): ChainReport {
        if (rows.isEmpty()) return ChainReport(false, 0, null, null, ChainFailure.EMPTY)
        val sorted = rows.sortedBy { it.seq }
        var prevHex = HashChain.GENESIS_PREV_HEX
        sorted.forEachIndexed { i, r ->
            fun fail(f: ChainFailure) = ChainReport(false, rows.size, sorted.last().entryHashHex, r.seq, f)
            if (r.seq != i.toLong()) return fail(ChainFailure.SEQ_GAP)
            val ph = HashChain.payloadHash(r.payloadJson.toByteArray(Charsets.UTF_8))
            if (Hex.encode(ph) != r.payloadHashHex) return fail(ChainFailure.PAYLOAD_ALTERED)
            if (r.prevHashHex != prevHex) return fail(ChainFailure.PREV_LINK_BROKEN)
            val eh = HashChain.entryHash(r.seq, Hex.decode(r.prevHashHex), ph)
            if (Hex.encode(eh) != r.entryHashHex) return fail(ChainFailure.ENTRY_HASH_MISMATCH)
            val sig = runCatching { B64u.decode(r.sigB64u) }.getOrNull()
            if (sig == null || !P256.verify(publicKeyRaw, eh, sig)) return fail(ChainFailure.BAD_SIGNATURE)
            prevHex = r.entryHashHex
        }
        return ChainReport(true, rows.size, sorted.last().entryHashHex)
    }
}
