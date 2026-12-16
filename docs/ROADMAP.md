# Roadmap

Three buckets, no dates. `Now` is the work in flight; `Next` is agreed and
unblocked; `Later` is wanted but not scheduled. Items leave this file when they
ship.

## Now

- Article tab and bundled PDF viewer: complete the manual device smoke pass
  (no device was attached during the latest maintenance pass).
- PDF.js assets: `cmaps/` and `standard_fonts/` stay vendored until a device
  PDF matrix proves a subset can be pruned — see
  `docs/plans/2026-12-16-dead-weight-audit.md`.

## Next

Reliability and maintenance, in rough order:

1. Room: replace the `SharedFlow` event bus with per-query `Flow`, removing the
   lossy broadcast (ADR 0005). Needs device verification of snackbar/undo and
   bookmark refresh behaviour.
2. OkHttp 5.5.x upgrade: blocked while `compileSdk` is 36 — okhttp-android
   5.5.x requires compileSdk 37. KSP is on 2.3.15; verify CodeQL and R8 when
   compileSdk moves.
3. Room Flow migration device smoke and release-process check (master ruleset
   requires PR checks; release tags are pushed after the version-bump PR).

## Later

Product work, only after the app is listed:

- Content filtering: keyword, domain and author blocklists (FEAT-01).
- Search filter chips backed by Algolia facets (FEAT-03).
- Predictive back navigation on all activities.
- Baseline profile + startup trace.
- Widget feed selector and quick actions.

Explicitly rejected: AI summarisation, reply/karma push notifications, and any
feature that needs a server the maintainer operates. They add cost, privacy risk
or a backend that nobody maintains.
