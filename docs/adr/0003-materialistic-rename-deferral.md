# ADR 0003 — Defer renaming `Materialistic*` classes

Status: accepted (2026-12-16).

## Context

The app ships as Material HN (`in.rahulja.materialhn`), while
`MaterialisticApplication` and `MaterialisticDatabase` retain upstream names.
The database class name feeds the Room schema directory
(`app/schemas/in.rahulja.materialhn.data.MaterialisticDatabase/`) and the
on-disk database is `Materialistic.db`.

## Decision

Keep the legacy class names for now. A rename is a schema-path and
data-migration change, not a find-replace.

## Consequences

- Zero risk to existing installs or exported schemas.
- New code uses product language (Story, Item, Favorite, Read) in method and
  package names; any future rename must ship with a schema-directory move and
  migration test.
