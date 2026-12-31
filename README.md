# AI4FFbd — AI Game Coach

**Your Personal AI Game Coach**

A local-first, read-only Android coaching companion for Free Fire and Free Fire MAX. The project is being rebuilt in this existing repository using Kotlin and Jetpack Compose.

## Brand identity
- App name: **AI4FFbd**
- Product identity: **AI Game Coach**
- Tagline: **Your Personal AI Game Coach**
- Visual direction: dark graphite, metallic white, electric cyan and signal orange.

## Current rebuild status
- [x] Existing repository and application ID retained.
- [x] Android launcher label set to AI4FFbd.
- [x] Original vector launcher icon added, inspired by the approved orange/cyan gaming identity.
- [x] Tagline resource added for app surfaces.
- [x] Jetpack Compose compiler plugin and Compose UI/Material 3 dependencies enabled.
- [x] Technical architecture blueprint added at docs/AI_ESPORTS_COACH_BLUEPRINT.md.
- [x] Typed coach observation, evidence reference and finding contracts added.
- [x] Coach decision gate unit tests added for evidence traceability, confidence and abstention.
- [x] Existing consented MediaProjection capture and local SQLite evidence store retained for staged migration.
- [x] Branded Jetpack Compose coach dashboard replaces the legacy Views dashboard.
- [ ] Compose navigation and remaining secondary screens migration.
- [ ] Frame integrity hashes and robust evidence export validation.
- [ ] HUD/settings screenshot OCR and user-review flow.
- [ ] Frame annotation studio and labelled dataset.
- [ ] Trained, held-out-evaluated on-device vision model.
- [ ] Evidence-grounded diagnostic engine, persistent chat and personal learning.
- [ ] Physical-device and global Android/OEM compatibility validation.

The primary dashboard is now rendered with Jetpack Compose. Existing profile editors, history/export dialogs and some secondary workflows still use legacy Android Views during the staged migration.

## Reliability and safety
The coach must distinguish observed facts, user reports, inferred hypotheses and unknowns. A visible damage colour or target-region estimate is not authoritative proof of a registered headshot. Screen pixels cannot reveal server-side hit registration, hidden hitboxes or the game's internal aim-assist state.

The app does not read Free Fire private memory/files, modify the game, inject touch, automate aiming/firing or bypass anti-cheat. Screen capture requires Android's MediaProjection consent and a visible foreground notification. Evidence remains local unless a future separately reviewed feature obtains explicit consent.

## Build
GitHub Actions runs unit tests and assembles a debug APK. CI success does not prove physical-device compatibility or model accuracy. The stable application ID is retained; in-place upgrades still require the same signing identity and validated database migrations.

See:
- docs/MASTER_PHASE_ROADMAP.md — controlling nine-phase delivery plan
- docs/AI_ESPORTS_COACH_BLUEPRINT.md
- docs/ARCHITECTURE.md
- docs/ROADMAP.md
- docs/EVIDENCE_SCHEMA.md
- docs/TEST_PLAN.md
- docs/RELEASE.md
