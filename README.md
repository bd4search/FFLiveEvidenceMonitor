# FFLiveEvidenceMonitor

A privacy-first Android companion for collecting and reviewing game-session and device-performance evidence. First validation target: Redmi Note 12 5G / Android 14; install baseline Android 5.0 (API 21) with runtime capability detection for older and lower-resource devices.

## Status
- [x] Repository verified; default branch: `main`.
- [x] Foundation branch created: `docs/foundation-blueprint`.
- [ ] Android app scaffold, telemetry, session storage, capture, analysis, CI and device validation.

## Principles
1. Evidence before conclusions: separate direct measurements, user input, visual inference, derived metrics and unknowns.
2. User control: screen capture only after Android's explicit consent, with persistent status and immediate stop.
3. Local-first: no automatic uploads; export is user initiated.
4. Transparent operation: no hidden capture, input injection, app modification, private app-data access or protection bypass.
5. Honest confidence: inferred events carry confidence and can be marked uncertain.
6. Low overhead: configurable sampling, bounded buffers, thermal/battery-aware analysis.
7. Reproducibility: record app version, OS/API, device profile, timestamps and test conditions.

## Planned features
- Device/build/display profile and available performance observations.
- Cross-device capability detection with graceful feature fallback; low-memory mode for basic diagnostics.
- Session start/stop, elapsed time, notes and timeline.
- CPU/memory/frame/thermal/battery observations where supported by public APIs.
- User-consented MediaProjection evidence capture.
- Local review, manual annotations, generic visual assistance and JSON/CSV export.
- Clear evidence-quality warnings and explicit unavailable states.

## Non-goals
- Modifying other apps, reading private app memory/files, injecting input, or bypassing platform protections.
- Claiming visual evidence reveals hidden or server-side state.
- Promising guaranteed gameplay outcomes.

## Repository map
- `docs/ARCHITECTURE.md` — components, data flow and Android lifecycle.
- `docs/EVIDENCE_SCHEMA.md` — versioned evidence model.
- `docs/ROADMAP.md` — phases and acceptance gates.
- `docs/TEST_PLAN.md` — functional, privacy and device tests.

## Build status
This repository does not yet contain an Android source project or CI workflow. It is not yet an installable APK. Current work is documentation on `docs/foundation-blueprint`.

## Official references
- [MediaProjection](https://developer.android.com/media/grow/media-projection)
- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Android 14 foreground-service requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required)
- [MotionEvent](https://developer.android.com/reference/android/view/MotionEvent)
- [ML Kit object detection](https://developers.google.com/ml-kit/vision/object-detection/android)

Recheck API and dependency versions at implementation time.
