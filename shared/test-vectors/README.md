# Cross-language golden vectors

These files are consumed by **both** `android/core` (JUnit) and `web` (Vitest).
They pin the byte-exact signed/hashed formats of spec §6 and §11.

| File | Pins |
|---|---|
| `canonical_json.json` | Canonical JSON bytes (hex) for a set of inputs, incl. Devanagari and control chars |
| `hash_chain.json` | payloadHash / entryHash for a 3-entry chain |
| `passport_sig.json` | A `DD1.` passport QR string signed with a fixed **test-only** P-256 key |

Never edit these by hand. Regenerate with `.\gradlew.bat :core:test -Ddd.regenVectors=true`
only when a format change has been agreed, then make sure both sides still pass.
