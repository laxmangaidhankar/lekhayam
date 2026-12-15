import { describe, expect, test } from 'vitest';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { canonicalBytes, canonicalString } from './canonicalJson';
import { b64uDecode, toHex } from './bytes';
import { verifyChain, type ChainRow } from './chain';

const dir = resolve(__dirname, '../../../shared/test-vectors');
const load = (f: string) => JSON.parse(readFileSync(resolve(dir, f), 'utf8'));

describe('canonical_json.json golden vectors', () => {
  const { cases } = load('canonical_json.json');
  for (const c of cases) {
    test(c.name, () => {
      if (c.error) expect(() => canonicalBytes(c.input)).toThrow();
      else {
        expect(canonicalString(c.input)).toBe(c.canonical);
        expect(toHex(canonicalBytes(c.input))).toBe(c.canonicalHex);
      }
    });
  }
});

describe('hash_chain.json golden vectors', () => {
  const v = load('hash_chain.json');
  const pub = b64uDecode(v.publicKeyRawB64u);
  const rows: ChainRow[] = v.rows.map((r: ChainRow & { payload: unknown }) => {
    expect(canonicalString(r.payload)).toBe(r.payloadJson);
    return { seq: r.seq, payloadJson: r.payloadJson, payloadHashHex: r.payloadHashHex, prevHashHex: r.prevHashHex, entryHashHex: r.entryHashHex, sigB64u: r.sigB64u };
  });

  test('valid chain verifies', async () => {
    const rep = await verifyChain(rows, pub);
    expect(rep.valid).toBe(true);
    expect(rep.length).toBe(rows.length);
  });

  test('tampered entry is detected at the right seq', async () => {
    const bad = rows.map((r) => (r.seq === v.tampered.seq ? { ...r, payloadJson: v.tampered.payloadJson } : r));
    const rep = await verifyChain(bad, pub);
    expect(rep.valid).toBe(false);
    expect(rep.firstBadSeq).toBe(v.tampered.seq);
    expect(rep.reason).toBe(v.tampered.expectedReason);
  });
});
