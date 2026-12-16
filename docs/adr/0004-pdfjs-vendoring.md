# ADR 0004 — PDF.js vendoring and tracked build directory

Status: accepted (2026-12-16).

## Context

The in-app PDF reader loads a local viewer (`app/src/main/assets/pdf/`) built
from `pdfjs-dist@4.10.38` legacy build. The viewer needs the two large build
files `pdf.mjs` and `pdf.worker.mjs` plus `cmaps/` and `standard_fonts/`.
The repository-level `.gitignore` rule `build/` silently matched
`assets/pdf/vendor/pdfjs/build/`, leaving the two runtime files untracked and
missing from clean checkouts and CI builds.

## Decision

- Track `app/src/main/assets/pdf/vendor/pdfjs/build/**` explicitly in
  `.gitignore` and git.
- Vendor the viewer with `script.js`, `index.html`, `LICENSE`,
  `build/pdf.mjs`, `build/pdf.worker.mjs`, `cmaps/` and `standard_fonts/`.
- Remove the unused root `pdfjs-legacy/` viewer snapshot.
- Keep `cmaps/` and `standard_fonts/` until a device PDF matrix proves a subset
  is unnecessary (see `docs/plans/2026-12-16-dead-weight-audit.md`).

## Regeneration

From `pdfjs-dist@4.10.38` legacy build copy `legacy/build/pdf.mjs`,
`legacy/build/pdf.worker.mjs`, `legacy/cmaps/`, `legacy/standard_fonts/` and
`LICENSE` into `app/src/main/assets/pdf/vendor/pdfjs/`.
