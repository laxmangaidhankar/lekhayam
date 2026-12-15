/** Passport verification (spec §12.2). Steps 1–7 work fully offline. */
import { equalBytes, sha256, toHex, utf8, utf8Decoder, concat } from './bytes';
import { canonicalBytes } from './canonicalJson';
import { importP256, verifyP256 } from './chain';
import { inflateRaw, parseQr } from './qrCodec';
import type { Passport } from './passport';

export type CheckId = 'format' | 'inflate' | 'canonical' | 'key' | 'signature' | 'fingerprint' | 'expiry';

export interface Check { id: CheckId; label: string; ok: boolean; detail?: string }

export interface VerifyResult {
  ok: boolean;
  checks: Check[];
  passport?: Passport;
  keyFp?: string;
}

const DOMAIN = utf8.encode('DD-PASSPORT-v1\n');

const LABELS: Record<CheckId, string> = {
  format: 'Passport code format (DD1)',
  inflate: 'Payload decompressed',
  canonical: 'Payload is in canonical form',
  key: 'Device public key readable',
  signature: 'Signature valid',
  fingerprint: 'Key fingerprint matches the passport',
  expiry: 'Not expired',
};

export async function verifyPassportQr(text: string, nowMs: number = Date.now()): Promise<VerifyResult> {
  const checks: Check[] = [];
  const pass = (id: CheckId, detail?: string) => checks.push({ id, label: LABELS[id], ok: true, detail });
  const fail = (id: CheckId, detail: string): VerifyResult => {
    checks.push({ id, label: LABELS[id], ok: false, detail });
    return { ok: false, checks };
  };

  let parts;
  try { parts = parseQr(text); } catch (e) { return fail('format', (e as Error).message); }
  pass('format');

  let payloadBytes: Uint8Array;
  let passport: Passport;
  try {
    payloadBytes = await inflateRaw(parts.compressed);
    passport = JSON.parse(utf8Decoder.decode(payloadBytes)) as Passport;
  } catch (e) { return fail('inflate', (e as Error).message || 'Could not decompress'); }
  pass('inflate');

  try {
    if (!equalBytes(canonicalBytes(passport), payloadBytes)) return fail('canonical', 'Bytes differ from canonical form');
  } catch (e) { return fail('canonical', (e as Error).message); }
  pass('canonical');

  let key: CryptoKey;
  try { key = await importP256(parts.publicKeyRaw); } catch { return fail('key', 'Not a P-256 public key'); }
  pass('key');

  const message = concat(DOMAIN, payloadBytes);
  if (!(await verifyP256(key, parts.signature, message))) return fail('signature', 'Signature does not match the payload');
  pass('signature');

  const keyFp = toHex(await sha256(parts.publicKeyRaw));
  if (keyFp !== passport.device?.keyFp) return { ...fail('fingerprint', 'Key in the code is not the key named in the passport'), passport, keyFp };
  pass('fingerprint', keyFp.slice(0, 16) + '…');

  if (!(nowMs <= passport.expiresAtMs)) return { ...fail('expiry', `Expired on ${new Date(passport.expiresAtMs).toLocaleDateString('en-IN')}`), passport, keyFp };
  pass('expiry', `Valid until ${new Date(passport.expiresAtMs).toLocaleDateString('en-IN')}`);

  return { ok: true, checks, passport, keyFp };
}
