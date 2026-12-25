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
