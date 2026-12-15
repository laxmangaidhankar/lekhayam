# Build log

## Phase 1 — Skeleton
- Converted the wizard project in place (team decision): the Gradle project moved from the repo root into `android/`,
  package `com.example.vouchai` → `com.dhandrishti.app`, minSdk 24 → 29, Views/AppCompat → Jetpack Compose.
  `CLAUDE.md` and the spec moved from `app/` to the repo root.
- Kept AGP 9.5.3 and Gradle 9.6.0. **compileSdk raised 37.0 → 37.2**, because Compose BOM 2026.12.00 needs 37.1+.
- AGP 9 built-in Kotlin, with KGP pinned to 2.4.0. Added the `core` module (pure Kotlin/JVM), Hilt 2.61, KSP 2.3.15,
  Room 2.8.5 (all spec entities, an insert-only ledger DAO), DataStore settings, Navigation Compose with every screen as a placeholder.
- Web: Vite 8 + React 19 + TS 5.9 + Tailwind v4 + Vitest 4.1. Vitest 5, jsdom and react-router need Node 22+;
  the local Node is 20.19, so those were avoided (the router is a small in-house one).
- Firebase: `firebase.json` (Hosting + Firestore only), `firestore.rules` (spec §13.3), empty indexes.
- Tests: `:core:test` ✅, `:app:testDebugUnitTest` ✅, `:app:assembleDebug` ✅, web typecheck/test/build ✅.
- Note: on Windows, run Vitest from a `C:\…` path (upper-case drive). A lower-case `c:` cwd makes Vitest load twice
  and fail with "failed to find the current suite".
- Needs team: install the APK on a phone to confirm it launches.
