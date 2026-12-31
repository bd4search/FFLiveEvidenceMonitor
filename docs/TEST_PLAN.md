# Test Plan

## Unit tests
- Session state transitions and invalid transitions.
- Evidence field, enum, unit and range validation.
- Missing-value handling (null plus status, never implicit zero).
- Derived metric reproducibility.
- Schema migration and export parse-back.
- Session metadata creation, completion and interrupted-session recovery.
- Session history ordering, per-session timeline ordering and record counts.
- Session-specific export contains only the selected session.
- Session deletion removes only the selected session and its evidence in one transaction.
- v1 database migration preserves evidence and reconstructs lifecycle state.
- Settings profile save appends an immutable revision snapshot.
- Profile-to-session links require both records to exist and are removed with either parent record.
- Profile deletion removes current profile, revision history and session links transactionally.
- Profile JSON export/import round-trip preserves fields; unsupported schemas, invalid ranges and unknown enums are rejected.
- Import assigns a fresh local profile ID to avoid accidental overwrite.
- Profile comparison matches setting keys case-insensitively and flags incompatible context without normalization.

## Android integration
- Fresh install, launch and database CRUD.
- Process death during session.
- Rotation and display-size changes.
- Permission denied/granted/revoked.
- MediaProjection start/stop ordering on Android 14.
- Notification stop action and projection stop callback.
- Unsupported APIs return explicit status.

## Privacy
- No capture before explicit consent.
- No capture after stop/revoke.
- No network upload in baseline build.
- No sensitive identifiers in logs/exports by default.
- Delete session removes associated metadata and media.
- Export preview lists exactly what will be shared.
- No unrelated permissions.

## Performance
Test on Redmi Note 12 5G and another lower-resource Android device when available:
- Idle, telemetry-only, capture-only and combined overhead.
- Peak memory and bounded queue behavior.
- Thermal behavior over repeated sessions.
- Storage growth per minute by capture profile.
- Dropped frames and analysis latency.

Set numeric budgets only after collecting a baseline; do not invent thresholds in advance.

## Visual model evaluation
Use consented, labelled data with documented provenance. Split by session/device to prevent adjacent-frame leakage. Report precision, recall, F1, false-positive rate and confidence calibration. Test blur, occlusion, overlays, lighting and resolution changes. Keep manual review and abstention.

## Release
Clean clone builds; dependency/license audit; manifest permission audit; no keys/keystores/passwords in Git; privacy disclosures match behavior; release logs sanitized; artifact version and checksum recorded.


## Consent-based screen evidence manual validation
- Starting screen capture without an active diagnostic session is blocked.
- Android's system consent prompt appears for every new capture session; denial stores no screen frame.
- On Android 14+, verify the user can choose an app window or the full display and that the selected content is what is sampled.
- While active, a persistent foreground notification is visible and its Stop action ends projection.
- Stopping the diagnostic session also stops screen capture.
- System revocation, screen lock, process death and service errors release ImageReader, VirtualDisplay and MediaProjection resources.
- Sampling is limited to one frame per second, at most 120 frames, maximum 1280 px on the longest dimension, and 32 MiB per session.
- JPEG files remain in app-private storage; deleting a session removes its private frame directory.
- Verify rotation and selected-window resize behavior; this remains a device-level gate before Phase 4 completion.
- Confirm no network permission, automatic upload, hidden capture, or capture without explicit system consent.


## Cross-device compatibility matrix
- Android 5.0–7.x: core diagnostics and user-consented MediaProjection where the OS supports it; no thermal-status API; legacy notification behavior.
- Android 8–9: core diagnostics and MediaProjection; notification channels and foreground-service start compatibility.
- Android 10–13: thermal status where available; MediaProjection foreground-service requirements.
- Android 14+: typed MediaProjection foreground service and per-session consent; app-window sharing depends on OS UI/device implementation.
- Low-memory devices: core features remain available; reduce sampling and disable optional on-device visual inference when the memory budget is insufficient.
- Tests must include API 21, 26, 29, 33, 34 and current API emulators where available, plus at least one low-memory physical Android device.

## Frame review and export
- Gallery lists only frame records belonging to the selected session.
- Invalid, missing and out-of-app-private-directory paths are rejected.
- Export ZIP contains the selected session JSON and only that session's referenced JPEG frames.
- ZIP can be opened and parsed; image entries decode as JPEG.
- Export cancellation leaves no claim of successful export.

## Session comparison
- Compare only numeric OK values for the same metric and same unit.
- Use the latest valid sample per metric in each session.
- Missing, nonnumeric, non-finite and unit-mismatched values are excluded.
- A zero baseline has no percentage delta; do not divide by zero.
- Comparison is descriptive and must not be interpreted as proof of causality or gameplay outcome.

## AI reliability gate
- Known evidence IDs and nonblank model version are mandatory.
- Null, NaN, infinite and out-of-range confidence values are invalid.
- Below-threshold and evidence-free outputs abstain.
- No game-event model is production-enabled without a session/device-held-out labelled evaluation set.


## Release update checker
- Check is initiated only by an explicit user action.
- Latest-release API failures, malformed tags and invalid release URLs show an error without crashing.
- Semantic versions compare numeric major/minor/patch components, not lexicographic strings.
- A newer stable release opens only the official repository release page.
- No captured frame, session record or device identifier is sent to GitHub.
- APK installation remains user-approved by Android; verify same application ID, signing key and increasing versionCode on upgrade.
