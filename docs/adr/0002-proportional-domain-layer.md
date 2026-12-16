# ADR 0002 — Proportional domain layer and port seams

Status: accepted (2026-12-16).

## Context

Android's architecture guidance calls the domain layer optional: add it when
logic is complex or reused across multiple ViewModels. The app already has an
`ItemManager` data port, but it mixes Rx callback methods with blocking
`@WorkerThread` reads and several screens bypassed Dagger for the database
singleton.

## Decision

Apply port-and-adapter seams where they pay off:

- Introduce the narrow `ItemReader` port for blocking worker-thread reads;
  `ItemManager` extends it and retains the async callbacks.
- Inject `MaterialisticDatabase` through Dagger in UI/adapters.
- Split `Preferences` into per-concern facades over one `PreferenceStore`,
  preserving all keys and files.
- Extract pure/stateless policy logic (`ArticleUrlPolicy`, `GestureIntent`,
  `SettleTracker`, `UrlSanitizer`, `WebViewSettingsPolicy`) and keep it
  JVM/Robolectric testable.

Do not introduce a separate Clean-Architecture domain module or a use-case
layer for simple pass-through reads.

## Consequences

- Blocking consumers depend only on what they use; tests stay fast.
- `ItemManager` remains a composite port until async callers are migrated.
- New shared business rules get a use-case seam only when a second consumer
  appears.
