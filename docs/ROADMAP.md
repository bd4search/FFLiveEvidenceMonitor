# Implementation Roadmap

## Product scope
Initial product scope is Free Fire and Free Fire MAX only. The Android app is intended for a global range of supported Android devices. Device- and game-version-specific behavior must be represented explicitly; no universal sensitivity profile or headshot guarantee is valid.

## Phase 0 — Foundation
Architecture, privacy boundary, evidence schema, test plan and reproducible CI.

## Phase 1 — Android diagnostics foundation
Native Android UI, device profile, local sessions, SQLite evidence history, exports, consent-based bounded screen capture, release metadata checker. CI currently validates unit tests and debug APK assembly; physical-device checks remain separate.

## Phase 2 — Free Fire settings profiles (local workflow implemented; device validation pending)
- Capture edition (Free Fire / Free Fire MAX), user-reported game version, device profile and timestamp.
- Store sensitivity values with the minimum/maximum range shown in the user's game UI; never hardcode one scale across versions.
- Capture Game Turbo / OEM gaming settings as user-entered or screenshot-reviewed observations; do not claim private settings are readable.
- Preserve source and confidence/provenance for every field.
- Validate required fields, duplicates, numeric ranges and device metadata.
- [x] Add append-only profile revision history and optional links to saved diagnostic sessions.
- [x] Add local profile create, edit, list, delete, revision-history and session-link UI.
- [x] Add versioned JSON profile export and validated import with a new local ID to avoid accidental overwrite.
- [x] Add descriptive comparison that flags edition, game-version, device, API and display-context differences.
- [ ] Add an evidence-backed recommendation engine; do not infer causal performance from profile differences.

## Phase 3 — Gameplay evidence and feedback
- Consent-based screen capture and manual frame gallery.
- User annotation of observable issues (for example: aim movement described by the user, missed tracking, or inconsistent visual alignment).
- Frame timestamps and event context linked to exact evidence IDs.
- Do not label headshot registration or server-side outcomes from pixels alone.
- Add a guided touch diagnostic surface for app-local touch behavior only.

## Phase 4 — Analysis and AI Coach
- Deterministic analysis/reporting first.
- Chat interface that answers only from available profile/evidence plus clearly labelled general guidance.
- Explicit uncertainty and abstention when evidence is missing.
- Custom visual model only after a consented labelled dataset, adjudication and held-out evaluation.
- No model accuracy claims without published measured results.

## Phase 5 — Personal learning
- User-controlled profile history, recommendations and outcome feedback.
- Track what was recommended, whether the user tried it, and the user's reported/observed result.
- Learn per device/game-version cohorts only from appropriately consented and privacy-reviewed data.
- Provide delete/export controls and retention limits.
- Do not silently collect gameplay or settings.

## Phase 6 — Global service and release
- Threat model, account/security design, abuse controls, backend cost model, localization, accessibility and data-protection review.
- Backend sync is opt-in and must not be required for core offline diagnostics.
- Cross-device physical test matrix, release signing and upgrade validation.
- Publish only after privacy, reliability and compatibility gates pass.

## Acceptance gates
- Unit tests and debug APK CI pass for the exact PR head.
- Physical-device validation covers capture consent, start/stop, rotation, process death, notification stop and storage cleanup.
- Settings profiles retain game edition/version, device context, capture source and UI-reported ranges.
- Recommendations are traceable, reversible and never promise headshot rates.
- Any visual model passes session/device-held-out evaluation with calibration and abstention.
- No production AI claims until the model and dataset are independently evaluated.
