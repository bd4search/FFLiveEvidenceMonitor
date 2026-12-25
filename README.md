# FFLiveEvidenceMonitor

A privacy-first Android companion for collecting and reviewing device-performance and user-consented visual evidence during game sessions.

## Current implementation status

- [x] Android Kotlin application and GitHub Actions build workflow.
- [x] Device profile and runtime capability profile (heuristic only).
- [x] Local session recording, SQLite history, timeline, JSON export and deletion.
- [x] Public Android battery, thermal and app-process CPU-time observations where supported.
- [x] App-window/display capture request through Android MediaProjection consent.
- [x] Bounded local frame sampling and private storage.
- [x] Evidence-linked AI assessment reliability gate with abstention rules.
- [x] Captured-frame gallery and per-session ZIP export (JSON plus saved JPEG frames).
- [x] Descriptive numeric session comparison for metrics shared with matching units.
- [x] Free Fire / Free Fire MAX settings-profile domain model with game-edition, device, timestamp, capture-source and UI-reported range validation.
- [ ] Real-device validation across Android versions and vendors.
- [x] Local Free Fire settings-profile UI, persistence, list, edit and delete.
- [x] Settings-profile revision history and optional evidence-session linkage.
- [ ] Game Turbo / OEM gaming-settings observation workflow.
- [ ] Guided touch diagnostic surface (app-local only).
- [ ] Validated game-specific visual model and labelled dataset.
- [ ] Held-out model evaluation, confidence calibration and false-positive analysis.
- [ ] AI Coach chat, evidence-grounded recommendations and user-feedback learning.
- [ ] Global opt-in backend sync, privacy controls, localization and abuse protections.
- [x] Release signing configuration and tag-triggered GitHub Release workflow scaffold (requires repository signing secrets).
- [ ] Configure signing secrets, validate a signed release APK, accessibility and final release audit.
- [x] User-initiated GitHub latest-release check and release-page handoff.
- [ ] Direct APK download/install handoff and end-to-end old-to-new upgrade validation.

CI passing means the code compiled and the configured automated tests passed for that commit. It does not prove device compatibility, MediaProjection behavior on every OEM, or AI accuracy.

## Free Fire product scope

The initial product scope is Free Fire and Free Fire MAX. Settings profiles must retain the game edition/version, device context, capture source and the numeric range shown in the user's own game UI. The app now supports local settings-profile entry, validation, persistence, listing, editing and deletion. Values and ranges are user-entered from the game UI; screenshot parsing, recommendations and AI Coach are not implemented yet.

## AI reliability

The current app contains a validation gate for future visual-model assessments. A finding must include a known evidence ID, a model version, a valid finite confidence value and a label. Low-confidence or evidence-free outputs abstain. This gate is not itself a trained AI model and does not detect game events.

A game-specific model must not be enabled as reliable until it has a consented, labelled dataset and a locked evaluation split by session and device. Report precision, recall, F1, false-positive rate and confidence calibration. Never treat screen interpretation as proof of server-side game state.

## Device compatibility

The install baseline is Android 5.0 (API 21). Runtime features vary by OS version, device vendor, memory and permissions. Resource tiers are heuristic guidance, not guarantees. Core diagnostics are intended to remain useful when optional screen capture or visual analysis is unavailable. Physical testing is still required.

## Privacy and product boundaries

- Screen capture requires the Android system consent prompt and displays an ongoing notification with a stop control.
- Captures and evidence are stored locally; export is user initiated.
- No automatic upload or analytics SDK is included. The INTERNET permission is used only for the user-initiated GitHub release check; captured evidence is not sent.
- The app does not read Free Fire private memory/files, inject input, modify the game, bypass platform protections or claim access to server-side hit registration.
- It does not promise headshot percentages or guaranteed gameplay outcomes.

## Build and CI

GitHub Actions runs unit tests and assembles a debug APK. The workflow artifact is a development build, not a signed production release.

## Signed release automation

The `.github/workflows/android-release.yml` workflow is triggered by a version tag such as `v0.1.0`. It runs tests, builds a signed release APK, calculates a SHA-256 checksum and publishes both as a GitHub Release.

Before using it, configure these repository Actions secrets under Settings → Secrets and variables → Actions:
- `RELEASE_KEYSTORE_BASE64`: base64-encoded Android release keystore.
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

Create and back up the signing key securely outside the repository. Never commit the keystore, passwords or signing material. Loss of the key can prevent updates to existing direct-download installations. The release workflow intentionally fails if any required secret is missing. A successful debug CI run does not mean a signed release is ready.

To publish after secrets and release checks are ready, push a stable tag such as `v0.1.0`. The workflow validates the tag and derives Android version metadata from it. Reusing an existing GitHub Release tag is not an update path; publish a new higher version instead.

The app includes a user-initiated latest-release check. It contacts the GitHub Releases API only when the user taps the check button, then opens the official release page if a newer stable version is found. It does not silently download or install an APK. Android still requires user approval to install an APK downloaded outside an app store.

Download debug artifacts from the successful run's Actions page:
https://github.com/bd4search/FFLiveEvidenceMonitor/actions

## Repository map

- `docs/ARCHITECTURE.md` — architecture and privacy boundaries.
- `docs/EVIDENCE_SCHEMA.md` — evidence and session schema.
- `docs/ROADMAP.md` — implementation and acceptance gates.
- `docs/TEST_PLAN.md` — automated, device, privacy and AI evaluation tests.
- `docs/RELEASE.md` — secure signing-key setup, GitHub Release workflow and upgrade checklist.

## Official Android references

- [MediaProjection](https://developer.android.com/media/grow/media-projection)
- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Android 14 foreground-service requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required)
- [MotionEvent](https://developer.android.com/reference/android/view/MotionEvent)
