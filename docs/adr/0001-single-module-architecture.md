# ADR 0001 — Keep the single `:app` Gradle module

Status: accepted (2026-12-16).

## Context

Material HN is one Android application module (~153 main source files) with
Dagger, Room, Retrofit and WebView integrations. `docs/TD.md` describes
package-level layers; manifest class names, the Room schema directory, Gson
field names and ProGuard rules all depend on current paths.

## Decision

Keep the single `:app` module and organize by package and bounded context
(`data/`, `widget/`, `accounts/`, `appwidget/`, `preference/`). Do not split
into Gradle feature modules or move packages wholesale.

## Consequences

- No build-graph churn or manifest/schema-path changes.
- Module boundaries remain enforced by review and dependency rules in
  `docs/TD.md`; Android guidance notes there is no single modularization
  strategy that fits every app.
- Revisit only if a feature needs independent compilation or strict API
  isolation.
