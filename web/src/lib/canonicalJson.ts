/**
 * Canonical JSON (spec §6.1). Byte-exact twin of android/core/.../json/CanonicalJson.kt.
 * Any change here must also change the Kotlin side and shared/test-vectors/.
 */
import { utf8 } from './bytes';

export class CanonicalJsonError extends Error {}

export type Json = null | boolean | number | string | Json[] | { [k: string]: Json };

export function canonicalString(value: unknown): string {
  return write(value);
}

export function canonicalBytes(value: unknown): Uint8Array {
  return utf8.encode(write(value));
}

function write(v: unknown): string {
  if (v === null) return 'null';
  if (typeof v === 'boolean') return v ? 'true' : 'false';
  if (typeof v === 'number') {
    if (!Number.isSafeInteger(v)) throw new CanonicalJsonError(`only safe integers allowed, got ${v}`);
    return Object.is(v, -0) ? '0' : String(v);
  }
  if (typeof v === 'string') return str(v);
  if (Array.isArray(v)) return '[' + v.map(write).join(',') + ']';
  if (typeof v === 'object') {
    const o = v as Record<string, unknown>;
    const parts: string[] = [];
    for (const k of Object.keys(o).sort()) {
      const x = o[k];
      if (x === null || x === undefined) continue;
      if (!/^[\x00-\x7f]*$/.test(k)) throw new CanonicalJsonError(`non-ASCII key: ${k}`);
      parts.push(str(k) + ':' + write(x));
    }
    return '{' + parts.join(',') + '}';
  }
  throw new CanonicalJsonError(`unsupported type ${typeof v}`);
}

function str(s: string): string {
  let out = '"';
  for (let i = 0; i < s.length; i++) {
    const c = s.charCodeAt(i);
    const ch = s[i];
    if (ch === '"') out += '\\"';
    else if (ch === '\\') out += '\\\\';
    else if (c === 0x08) out += '\\b';
    else if (c === 0x0c) out += '\\f';
    else if (c === 0x0a) out += '\\n';
    else if (c === 0x0d) out += '\\r';
    else if (c === 0x09) out += '\\t';
    else if (c < 0x20) out += '\\u' + c.toString(16).padStart(4, '0');
    else out += ch;
  }
  return out + '"';
}
