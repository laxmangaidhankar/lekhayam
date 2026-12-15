/** "DD1." + b64u(deflateRaw(payload)) + "." + b64u(pub65) + "." + b64u(sigP1363)  (spec §11.3). Twin of QrCodec.kt. */
import { b64uDecode, buf } from './bytes';

export const PREFIX = 'DD1.';
const MAX_PAYLOAD = 64 * 1024;

export interface DecodedQr { compressed: Uint8Array; publicKeyRaw: Uint8Array; signature: Uint8Array }

export function parseQr(text: string): DecodedQr {
  const t = text.trim();
  if (!t.startsWith(PREFIX)) throw new Error('Not a DD1 passport code');
  const parts = t.slice(PREFIX.length).split('.');
  if (parts.length !== 3) throw new Error('Expected 3 parts after DD1.');
  return { compressed: b64uDecode(parts[0]), publicKeyRaw: b64uDecode(parts[1]), signature: b64uDecode(parts[2]) };
}

/** Inflates raw DEFLATE with the platform DecompressionStream, capped at 64 KiB. */
export async function inflateRaw(data: Uint8Array): Promise<Uint8Array> {
  const stream = new Blob([buf(data)]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
  const reader = stream.getReader();
  const chunks: Uint8Array[] = [];
  let total = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    total += value.length;
    if (total > MAX_PAYLOAD) { await reader.cancel(); throw new Error('Payload too large'); }
    chunks.push(value);
  }
  const out = new Uint8Array(total);
  let o = 0;
  for (const c of chunks) { out.set(c, o); o += c.length; }
  return out;
}
