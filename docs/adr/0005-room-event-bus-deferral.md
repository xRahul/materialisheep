# ADR 0005 — Defer Room event-bus removal to a device-tested change

Status: accepted (2026-12-16).

## Context

`MaterialisticDatabase` exposes a `SharedFlow<Uri>` broadcast (as `LiveData`)
consumed by `ListFragment` (snackbar + Undo), `ItemActivity` (bookmark),
`FavoriteActivity` (clear selection) and `StoryRecyclerViewAdapter`
(favorite/viewed updates). Replacing events with per-query `Flow` changes
event-driven UI semantics (initial emission must not show snackbars, clearing
vs single-item removal must stay distinct).

## Decision

Keep the broadcast for now and track the per-query `Flow` migration as the
next reliability item in `docs/ROADMAP.md`. The refactoring pass added no
lossy triggers and left the existing semantics intact.

## Consequences

- No unverified UI behavior change in this pass.
- The ROADMAP item must carry device smoke checks for snackbar/undo,
  bookmark toggling and favorite-list clearing.
