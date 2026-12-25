# Implementation Roadmap

## Cross-device compatibility baseline

- Install baseline is Android 5.0 (API 21), because MediaProjection is available from API 21. This intentionally targets the current Android 5+ Free Fire device range while preserving a clear limitation for older Android 4.4 devices.
- Core session, local evidence, and basic diagnostics must work without screen capture or ML acceleration.
- Optional capabilities are detected at runtime: MediaProjection (API 21+), thermal status (API 29+), app-window capture behavior (API 34+), and available memory/CPU class for analysis mode selection.
- Low-memory devices use lightweight summaries and reduced sampling; visual inference is optional and must never block core recording. Unsupported features show an explicit reason instead of crashing.
- Device capability thresholds are advisory heuristics, not guarantees of model compatibility or gameplay performance.

## Phase 0 — Foundation
Architecture, privacy boundary, evidence schema, test plan. Exit: docs reviewed and platform assumptions checked.

## Phase 1 — Buildable Android shell
Kotlin app, Gradle wrapper, pinned plugin/toolchain versions, Compose screens, Room database, unit tests and GitHub Actions debug build. Exit: clean checkout builds and installs on target device; no secrets committed.

## Phase 2 — Device profile and telemetry
Device/build/API profile; display properties where accessible; battery, thermal, memory and rendering observations where supported; configurable sampling and monitor-overhead measurement. Exit: every metric has source, unit, availability status and device validation.

## Phase 3 — Session recording
Session lifecycle, recovery after process death, SQLite persistence, session history, evidence timeline, full/session-specific JSON export and per-session deletion. Exit: interrupted sessions are marked incomplete; exports validate against schema.

## Phase 4 — Consent-based screen evidence
MediaProjection consent, Android 14+ foreground service requirements, persistent notification, visible capture status, throttled frames, bounded buffers, stop callbacks and retention controls. Current implementation adds a user-triggered consent flow, a non-exported mediaProjection foreground service, one-use projection token handling, local JPEG sampling (one frame/second, maximum 120 frames per session), private app storage and cleanup when a session is deleted. No INTERNET permission or automatic upload is present. Exit: device-level validation of app-window/full-display selection, rotation/resizing, notification Stop, OS revocation, resource release, storage bounds and frame readability; frame files must be included in a deliberate user export workflow before this phase is considered complete.

## Phase 5 — Evidence review
The app now has a manual captured-frame gallery, per-session ZIP export (session JSON plus available JPEGs), descriptive numeric session comparison for shared metrics, and an evidence-linked AI abstention gate. These are evidence-review foundations, not a trained game-event model. Remaining work: manual annotations, a precisely defined visual task, consented labelled dataset, independent label review, session/device-held-out evaluation, confidence calibration and human correction. Exit: precision/recall, F1, false-positive rate and calibration reported on a locked test set; uncertain and out-of-distribution results abstain.

## Phase 6 — Hardening
Battery/thermal/storage tests, accessibility, localization, dependency/license review, manifest permission review, secure release signing and privacy disclosure review. Exit: reproducible build and release checklist complete.

## Priority
1. Reproducible build.
2. Trustworthy device evidence.
3. Reliable session storage.
4. Consent-based screen evidence.
5. Validated visual review.
6. Performance and release hardening.

Do not start custom ML before the evidence pipeline and evaluation dataset are ready.

## AI reliability and acceptance gates

The app must not claim that an AI is error-free. Every future model result must be linked to the exact evidence frames and model version. Missing, stale, invalid or weak evidence must produce an explicit abstention rather than a guessed label.

Before enabling any event-specific model:
- Define the exact visual task and what it cannot infer.
- Build a consented, provenance-tracked labelled dataset with independent labels and adjudication for disagreements.
- Split evaluation by whole session and device; never randomly split adjacent frames across train/test.
- Keep a locked held-out test set and publish confusion matrix, precision, recall, F1, false-positive rate, calibration and subgroup/device results.
- Test blur, compression, occlusion, overlays, variable frame rate, screen scaling, display rotation and unsupported scenes.
- Version model, preprocessing, label schema and thresholds together.
- Require human correction/feedback; never present a visual estimate as server-confirmed game truth.
- Add an abstention path for low confidence, out-of-distribution input, missing frames and unsupported device profiles.
- Keep inference on-device and optional; do not block session recording or silently upload evidence.

No custom model is considered production-ready until the above evidence and evaluation artifacts are reviewed. No accuracy percentage may be claimed without measured held-out results.
