# CI/CD Workflows

This document explains the CI/CD workflows for this project, which are managed using GitHub Actions. It is generated from the actual files in `.github/workflows/`.

## Workflows

The repository includes the following automated workflows:

1. **CI (`ci.yml`):** On push/PR to `master` and manual dispatch. The `verify` job runs `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, `./gradlew assembleDebug`, and `./gradlew assembleRelease`, uploading test/lint reports on failure. The `submit-dependencies` job (push to `master` only) submits the Gradle dependency graph so Dependabot alerts cover Gradle dependencies.
2. **Release (`release.yml`):** On `v*` tag push and manual dispatch (version bump choice or custom version). Builds the signed release APK via `./gradlew assembleRelease`, generates a categorized changelog and SHA-256 checksums, attests build provenance, generates a CycloneDX SBOM (`sbom.cyclonedx.json`, uploaded as a workflow artifact and a release asset), and publishes a GitHub Release.
3. **Debug Build (`debug.yml`):** Manual dispatch only. Runs `./gradlew assembleDebug` and uploads the debug APK as a workflow artifact.
4. **CodeQL Advanced (`codeql.yml`):** On push/PR to `master` and a weekly schedule. Manual-build `java-kotlin` analysis (`security-extended` queries; build step runs `./gradlew assembleDebug`).
5. **OSV Scan (`osv.yml`):** On push to `master`, pull requests, and a weekly schedule. Runs `osv-scanner scan source` against the committed Gradle lockfiles (`OSV hard gate` — failures fail the job) and uploads `osv-report.json` as an artifact.
6. **Gitleaks (`gitleaks.yml`):** On push to `master` and on pull requests. Runs a pinned `gitleaks detect` secrets scan.
7. **OpenSSF Scorecard (`scorecard.yml`):** On push to `master`, weekly schedule, `branch_protection_rule`, and manual dispatch. Publishes Scorecard SARIF results.
8. **Store metadata (`store.yml`):** On release publication and manual dispatch. Validates store metadata with `python3 scripts/validate_store_metadata.py` (pinned `pyyaml`/`pillow`).

### CI Workflow

The CI workflow is defined in `.github/workflows/ci.yml`. It performs the following steps:

1. **Sets up the environment:** Provisions Ubuntu with Java 21 and the Android SDK, and validates the Gradle wrapper.
2. **Caches dependencies:** Caches Gradle dependencies to speed up future runs.
3. **Runs tests:** Executes unit tests via `./gradlew testDebugUnitTest`.
4. **Runs lint:** Executes `./gradlew lintDebug`.
5. **Assembles APKs:** Builds `./gradlew assembleDebug` and `./gradlew assembleRelease` (the release variant exercises R8 shrinking/obfuscation so a lost reflection keep fails here, not in a release).

### Release Workflow

The Release workflow is defined in `.github/workflows/release.yml`. It supports one-click releases:

1. **Triggering:**
   - **Manual (`workflow_dispatch`):** Choose the version increment segment (`patch`, `minor`, `major`) or enter an optional `custom_version`.
   - **Tag Push:** Triggered on pushes matching `v*`.
2. **Automated Steps:**
   - On manual dispatch only: increments `version.properties`, commits the bump with `[skip ci]`, generates the annotated git tag (e.g. `v3.4.14`), and pushes both to the repository.
   - Compiles and signs the release APK via `./gradlew assembleRelease`.
   - Generates categorized changelog with Conventional Commits, PR references, commit hashes, authors, and SHA-256 checksums.
   - Publishes the GitHub Release with attached `in.rahulja.materialhn-vX.Y.Z.apk`, `sha256sum.txt`, R8 `mapping.txt`, and `sbom.cyclonedx.json`.

## Commands

- `./gradlew testDebugUnitTest` — unit tests
- `./gradlew lintDebug` — lint
- `./gradlew assembleDebug` — debug APK
- `./gradlew assembleRelease` — release APK (R8)

## Validating the Workflows

To validate the workflows:

* **CI Workflow:** Create or update a pull request to `master`.
* **Debug Workflow:** Trigger manually from the "Actions" tab.
* **Release Workflow:** Trigger manually from the Actions tab (select Release workflow -> Run workflow -> select increment type) or push a version tag (e.g., `git tag v3.4.14 && git push origin v3.4.14`).
