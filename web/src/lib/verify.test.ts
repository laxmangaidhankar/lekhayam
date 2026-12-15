import { describe, expect, test } from 'vitest';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { deflateRawSync } from 'node:zlib';
import { verifyPassportQr } from './verify';
import { b64uDecode, b64uEncode, utf8 } from './bytes';
import { suggestedLimitPaise } from './eligibility';
import type { Passport } from './passport';

const v = JSON.parse(readFileSync(resolve(__dirname, '../../../shared/test-vectors/passport_sig.json'), 'utf8'));
const [, , pubPart, sigPart] = (v.qr as string).split('.');

function rebuild(payloadText: string, pub = pubPart, sig = sigPart) {
  return `DD1.${b64uEncode(new Uint8Array(deflateRawSync(utf8.encode(payloadText))))}.${pub}.${sig}`;
}

describe('verifyPassportQr', () => {
  test('golden passport verifies', async () => {
    const r = await verifyPassportQr(v.qr, v.validAtMs);
    expect(r.checks.filter((c) => !c.ok)).toEqual([]);
    expect(r.ok).toBe(true);
    expect(r.keyFp).toBe(v.keyFp);
    expect(r.passport?.vendor.alias).toBe('Sunita V.');
  });

  test('altered payload fails signature', async () => {
    const altered = v.payloadCanonical.replace(/"trustScore":\d+/, '"trustScore":99').replace(/"avgDailySalesPaise":\d+/, '"avgDailySalesPaise":99999999');
    const r = await verifyPassportQr(rebuild(altered), v.validAtMs);
    expect(r.ok).toBe(false);
    expect(r.checks.at(-1)?.id).toBe('signature');
  });

  test('non-canonical payload is rejected', async () => {
    const pretty = JSON.stringify(JSON.parse(v.payloadCanonical), null, 1);
    const r = await verifyPassportQr(rebuild(pretty), v.validAtMs);
    expect(r.checks.at(-1)?.id).toBe('canonical');
  });

  test('bad signature fails', async () => {
    const sig = b64uDecode(sigPart);
    sig[10] ^= 1;
    const r = await verifyPassportQr(rebuild(v.payloadCanonical, pubPart, b64uEncode(sig)), v.validAtMs);
    expect(r.checks.at(-1)?.id).toBe('signature');
  });

  test('another key cannot vouch for this passport', async () => {
    const kp = (await crypto.subtle.generateKey({ name: 'ECDSA', namedCurve: 'P-256' }, true, ['sign', 'verify'])) as CryptoKeyPair;
    const raw = new Uint8Array(await crypto.subtle.exportKey('raw', kp.publicKey));
    const msg = new Uint8Array([...utf8.encode('DD-PASSPORT-v1\n'), ...utf8.encode(v.payloadCanonical)]);
    const sig = new Uint8Array(await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, kp.privateKey, msg));
    const r = await verifyPassportQr(rebuild(v.payloadCanonical, b64uEncode(raw), b64uEncode(sig)), v.validAtMs);
    expect(r.checks.find((c) => c.id === 'signature')?.ok).toBe(true);
    expect(r.checks.at(-1)?.id).toBe('fingerprint');
    expect(r.ok).toBe(false);
  });

  test('expired passport fails', async () => {
    const r = await verifyPassportQr(v.qr, v.expiredAtMs);
    expect(r.ok).toBe(false);
    expect(r.checks.at(-1)?.id).toBe('expiry');
  });

  test('garbage input fails at format', async () => {
    expect((await verifyPassportQr('hello')).checks[0].ok).toBe(false);
    expect((await verifyPassportQr('DD1.a.b')).checks[0].ok).toBe(false);
  });
});

describe('eligibility', () => {
  const base = JSON.parse(v.payloadCanonical) as Passport;
  const withBand = (band: Passport['integrity']['band'], avg: number, days: number): Passport => ({
    ...base, metrics: { ...base.metrics, avgDailySalesPaise: avg, activeDays: days }, integrity: { ...base.integrity, band },
  });
  test('HIGH: 25% of monthly revenue, rounded down to ₹500', () => {
    // ₹2,500/day × 26 = ₹65,000 → 25% = ₹16,250 → ₹16,000
    expect(suggestedLimitPaise(withBand('HIGH', 250000, 30))).toBe(1600000);
  });
  test('MEDIUM ×0.6, LOW 0, cap ₹50,000', () => {
    expect(suggestedLimitPaise(withBand('MEDIUM', 250000, 26))).toBe(950000);
    expect(suggestedLimitPaise(withBand('LOW', 250000, 26))).toBe(0);
    expect(suggestedLimitPaise(withBand('HIGH', 5000000, 26))).toBe(5000000);
  });
});
