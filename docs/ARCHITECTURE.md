# Architecture

## Product boundary
The app collects device-performance and general game-session evidence. It uses Android public APIs, user-provided notes, and explicitly consented screen capture. It does not inspect private game memory/files, inject input, modify another app, or bypass platform protections.

## Components
- **UI:** Dashboard, Device, Session, Evidence, Export, Settings.
- **Domain:** session state machine, sampling scheduler, evidence validation, report generation.
- **Data:** Room database, app-private media storage, versioned JSON/CSV export, retention/deletion manager.
- **Platform adapters:** device/build/display, battery, thermal, memory, rendering diagnostics where available, MediaProjection, explicit network tests.
- **Analysis:** deterministic summaries first; optional generic on-device visual detection only after dataset and evaluation work.

## Session state machine
`IDLE → PREPARING → RUNNING → STOPPING → COMPLETED`, with `FAILED` and `INTERRUPTED` terminal states. Capture consent is a separate optional step. A session without screen capture must still work.

## MediaProjection
- Explain what is captured, where it is stored and how to stop.
- Request Android system consent for each capture session.
- On Android 14+, declare `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION`, set `android:foregroundServiceType="mediaProjection"`, and follow the documented consent/service start order.
- Show a persistent notification and in-app capture indicator.
- Handle projection stop callbacks, rotation, display-size changes and app-window selection.
- Bound resolution, frame rate and buffers; drop stale frames under load.
- Do not upload captures automatically; allow user retention and deletion.
- The INTERNET permission is reserved for an explicit user-triggered GitHub latest-release metadata check. The update checker sends no captured frames or session evidence.
- Never start hidden capture at boot.

## Touch diagnostics boundary
Android `MotionEvent` reports pointer events delivered to a View. It can measure touch behavior on this app's own diagnostic surface, not another app's private raw touch stream.

## Visual analysis
Start with manual frame review and annotations. ML Kit generic object detection can return bounding boxes and tracking IDs, but its built-in categories are coarse and are not proof of a specific game event. Any later custom model requires consented labelled data, session/device-held-out evaluation, precision/recall reporting, confidence calibration, a human correction path and an explicit abstention path. Each result must identify its model version and exact evidence IDs. A model output is never proof of server-side game state.

## Data and performance
- Room for structured session/evidence metadata.
- App-private files for optional captures.
- Monotonic and UTC timestamps where available.
- Bounded queues; no unbounded frame backlog.
- Reduce optional analysis during thermal pressure or low battery.
- Measure the monitor's own CPU, memory, battery and storage overhead.

## Privacy and security
No analytics/ads SDK by default, no automatic uploads, no precise location, no contacts, no account identifiers. INTERNET is used only by the user-triggered GitHub release checker; it does not transmit evidence. Redact optional device identifiers in exports. Keep signing keys and credentials out of Git. Every metric reports `OK`, `UNAVAILABLE`, `PERMISSION_DENIED`, `UNSUPPORTED`, `STALE` or `ERROR`; missing data is never zero.
