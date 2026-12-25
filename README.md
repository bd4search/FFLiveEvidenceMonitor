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
- [ ] Real-device validation across Android versions and vendors.
- [ ] Validated game-specific visual model and labelled dataset.
- [ ] Held-out model evaluation, confidence calibration and false-positive analysis.
- [ ] Release signing, accessibility and final release audit.

CI passing means the code compiled and the configured automated tests passed for that commit. It does not prove device compatibility, MediaProjection behavior on every OEM, or AI accuracy.

## AI reliability

The current app contains a validation gate for future visual-model assessments. A finding must include a known evidence ID, a model version, a valid finite confidence value and a label. Low-confidence or evidence-free outputs abstain. This gate is not itself a trained AI model and does not detect game events.

A game-specific model must not be enabled as reliable until it has a consented, labelled dataset and a locked evaluation split by session and device. Report precision, recall, F1, false-positive rate and confidence calibration. Never treat screen interpretation as proof of server-side game state.

## Device compatibility

The install baseline is Android 5.0 (API 21). Runtime features vary by OS version, device vendor, memory and permissions. Resource tiers are heuristic guidance, not guarantees. Core diagnostics are intended to remain useful when optional screen capture or visual analysis is unavailable. Physical testing is still required.

## Privacy and product boundaries

- Screen capture requires the Android system consent prompt and displays an ongoing notification with a stop control.
- Captures and evidence are stored locally; export is user initiated.
- No automatic upload or analytics SDK is included in the baseline.
- The app does not read Free Fire private memory/files, inject input, modify the game, bypass platform protections or claim access to server-side hit registration.
- It does not promise headshot percentages or guaranteed gameplay outcomes.

## Build and CI

GitHub Actions runs unit tests and assembles a debug APK. The workflow artifact is a development build, not a signed production release. Download the artifact from the successful run's Actions page:
https://github.com/bd4search/FFLiveEvidenceMonitor/actions

## Repository map

- `docs/ARCHITECTURE.md` — architecture and privacy boundaries.
- `docs/EVIDENCE_SCHEMA.md` — evidence and session schema.
- `docs/ROADMAP.md` — implementation and acceptance gates.
- `docs/TEST_PLAN.md` — automated, device, privacy and AI evaluation tests.

## Official Android references

- [MediaProjection](https://developer.android.com/media/grow/media-projection)
- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Android 14 foreground-service requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required)
- [MotionEvent](https://developer.android.com/reference/android/view/MotionEvent)
