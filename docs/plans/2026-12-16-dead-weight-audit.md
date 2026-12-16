# Dead-weight audit — PDF.js assets and root copies

Date: 2026-12-16. Scope: refactoring plan B3 (findings F-08, F-19). No PDF
asset under `app/src/main/assets/pdf/` is deleted by this audit.

## 1. Shipped PDF viewer assets

`app/src/main/assets/pdf/` holds 190 tracked files (2.5 MiB in the worktree
before the build-artifact fix below; 5.9 MiB uncompressed in the release APK
once the two build files are included):

| Path | Files | Use |
|---|---:|---|
| `index.html`, `script.js` | 2 | Minimal viewer page and bridge glue |
| `vendor/pdfjs/LICENSE` | 1 | pdf.js licence |
| `vendor/pdfjs/build/` | 2 | `pdf.mjs` (783 KB) and `pdf.worker.mjs` (2.2 MB) |
| `vendor/pdfjs/cmaps/` | 169 | CJK/legacy PDF character maps |
| `vendor/pdfjs/standard_fonts/` | 16 | Fallback fonts for non-embedded PDF fonts |

`script.js` (pdfjs-dist 4.10.38 legacy build) imports
`./vendor/pdfjs/build/pdf.mjs`, sets `workerSrc` to `pdf.worker.mjs`, and passes
`cMapUrl: './vendor/pdfjs/cmaps/'`, `cMapPacked: true`, and
`standardFontDataUrl: './vendor/pdfjs/standard_fonts/'` to `getDocument`.
Both directories are therefore referenced at runtime.

**Finding fixed during this audit:** `vendor/pdfjs/build/` was untracked because
the root `.gitignore` rule `build/` matched the assets directory. A clean
checkout or CI build shipped without `pdf.mjs` / `pdf.worker.mjs`, breaking PDF
rendering. `.gitignore` now re-includes `app/src/main/assets/pdf/vendor/pdfjs/build/**`
and both files are tracked.

**Decision on pruning cmaps/standard_fonts:** none. They are wired into the
viewer for CJK-encoded and non-embedded-font PDFs. Removing them needs a real
device PDF matrix (manual checklist items 3) first. No runtime proof exists that
any subset is unused.

## 2. Root `pdfjs-legacy/`

Removed (393 files, ~11 MiB). It was a stale snapshot of a pdf.js legacy `web/`
viewer (`viewer.html`, `debugger.*`, sample PDF), referenced by no build file,
workflow, or application source; only `.gitignore` mentioned it. It is preserved
in git history.

Regeneration of the shipped assets: take `pdfjs-dist@4.10.38` legacy build and
copy `legacy/build/pdf.mjs`, `legacy/build/pdf.worker.mjs`, `legacy/cmaps/`,
`legacy/standard_fonts/`, and `LICENSE` into
`app/src/main/assets/pdf/vendor/pdfjs/`.

## 3. Root `assets/`

Nine design source files (`.sketch`, screenshots, feature graphic) at the repo
root. They are not packaged in the APK (the Android asset dir is
`app/src/main/assets/`), and fastlane listing images live under
`fastlane/metadata/android/en-US/images/`. Kept as design sources; no move or
deletion without a separate docs change.
