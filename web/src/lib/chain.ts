/** Hash chain verification (spec §6.2). Twin of core/chain/HashChain.kt. */
import { b64uDecode, buf, concat, fromHex, sha256, toHex, utf8 } from './bytes';

const DOMAIN = utf8.encode('DD-ENTRY-v1');
export const GENESIS_PREV_HEX = '0'.repeat(64);

export interface ChainRow {
  seq: number;
  payloadJson: string;
  payloadHashHex: string;
  prevHashHex: string;
  entryHashHex: string;
  sigB64u: string;
}

export type ChainFailure = 'EMPTY' | 'SEQ_GAP' | 'PAYLOAD_ALTERED' | 'ENTRY_HASH_MISMATCH' | 'PREV_LINK_BROKEN' | 'BAD_SIGNATURE';

export interface ChainReport { valid: boolean; length: number; headHashHex?: string; firstBadSeq?: number; reason?: ChainFailure }

function u64be(n: number): Uint8Array {
  const b = new Uint8Array(8);
  new DataView(b.buffer).setBigUint64(0, BigInt(n));
  return b;
}

export async function entryHash(seq: number, prevHash: Uint8Array, payloadHash: Uint8Array): Promise<Uint8Array> {
  return sha256(concat(DOMAIN, u64be(seq), prevHash, payloadHash));
}

export async function importP256(raw65: Uint8Array): Promise<CryptoKey> {
  return crypto.subtle.importKey('raw', buf(raw65), { name: 'ECDSA', namedCurve: 'P-256' }, false, ['verify']);
}

export async function verifyP256(key: CryptoKey, sig64: Uint8Array, message: Uint8Array): Promise<boolean> {
  if (sig64.length !== 64) return false;
  return crypto.subtle.verify({ name: 'ECDSA', hash: 'SHA-256' }, key, buf(sig64), buf(message));
}

export async function verifyChain(rows: ChainRow[], publicKeyRaw: Uint8Array): Promise<ChainReport> {
  if (rows.length === 0) return { valid: false, length: 0, reason: 'EMPTY' };
  const sorted = [...rows].sort((a, b) => a.seq - b.seq);
  const key = await importP256(publicKeyRaw);
  const head = sorted[sorted.length - 1].entryHashHex;
  let prev = GENESIS_PREV_HEX;
  for (let i = 0; i < sorted.length; i++) {
    const r = sorted[i];
    const fail = (reason: ChainFailure): ChainReport => ({ valid: false, length: rows.length, headHashHex: head, firstBadSeq: r.seq, reason });
    if (r.seq !== i) return fail('SEQ_GAP');
    const ph = await sha256(utf8.encode(r.payloadJson));
    if (toHex(ph) !== r.payloadHashHex) return fail('PAYLOAD_ALTERED');
    if (r.prevHashHex !== prev) return fail('PREV_LINK_BROKEN');
    const eh = await entryHash(r.seq, fromHex(r.prevHashHex), ph);
    if (toHex(eh) !== r.entryHashHex) return fail('ENTRY_HASH_MISMATCH');
    let sig: Uint8Array;
    try { sig = b64uDecode(r.sigB64u); } catch { return fail('BAD_SIGNATURE'); }
    if (!(await verifyP256(key, sig, eh))) return fail('BAD_SIGNATURE');
    prev = r.entryHashHex;
  }
  return { valid: true, length: rows.length, headHashHex: head };
}
