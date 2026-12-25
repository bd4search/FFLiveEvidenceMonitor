# Architecture

## Product boundary
This is a Free Fire / Free Fire MAX companion, not a game modification tool. It uses public Android APIs, user-provided settings, and explicitly consented screen capture. It does not inspect private game memory/files, inject input, automate gameplay, bypass anti-cheat protections, or claim access to server-side hit registration.

## Current implementation (verified in source)
- **UI:** Native Android Views in MainActivity; no Compose UI currently.
- **Domain:** session clock, frame timing, evidence validation, descriptive session comparison, user-confirmed Free Fire settings-profile validation, append-only profile revision snapshots, optional profile-to-session links, validated versioned JSON portability, and descriptive profile comparison.
- **Data:** SQLite via one canonical SQLiteOpenHelper (schema v4) and app-private media storage; profile history and session links remain local. Room is not currently used.
- **Platform adapters:** device/build/display, battery, thermal, app-process CPU time, MediaProjection and release metadata check.
- **Analysis:** deterministic summaries and an evidence-linked abstention gate. No trained Free Fire visual model or AI chat is implemented.

## Global product model
Every settings snapshot must be scoped to game edition, user-reported game version, device model, Android API level, capture time and capture source. Do not assume one sensitivity scale or one profile fits every game version/device. Preserve the range displayed by the user's game UI with each numeric value. Mark manually entered or screenshot-reviewed values as user-confirmed, not independently verified.

## Session state and recovery
IDLE → PREPARING → RUNNING → STOPPING → COMPLETED, with FAILED and INTERRUPTED terminal states. Capture consent is separate and optional. A session without screen capture must still work. Persisted active sessions after process death must be marked incomplete; a monotonic timer must not be resumed across process death.

## MediaProjection
- Explain what is captured, where it is stored and how to stop.
- Request Android system consent for each capture session.
- On Android 14+, declare FOREGROUND_SERVICE and FOREGROUND_SERVICE_MEDIA_PROJECTION, set android:foregroundServiceType="mediaProjection", and follow the documented consent/service start order.
- Show a persistent notification and in-app capture indicator.
- Handle projection stop callbacks, rotation, display-size changes and app-window selection.
- Bound resolution, frame rate and buffers; drop stale frames under load.
- Do not upload captures automatically; allow user retention and deletion.
- INTERNET is reserved for the explicit user-triggered GitHub release metadata check; evidence is not sent.

## Touch diagnostics boundary
Android MotionEvent reports pointer events delivered to this app's own Views. It cannot provide another app's private raw touch stream. An optional calibration surface may measure touch behavior only inside this app.

## Visual analysis and AI
Start with manual frame review and annotations. Generic object detection is not proof of a Free Fire event. Any custom model requires consented, provenance-tracked labelled data, session/device-held-out evaluation, precision/recall/F1, false-positive analysis, confidence calibration, human correction and abstention for unsupported input. Every result must include model version and exact evidence IDs. Never represent visual estimates as server-confirmed gameplay truth.

## Recommendations and learning
A recommendation must state its evidence, scope, uncertainty, and a reversible user action. Never auto-change game, OEM Game Turbo or Android settings. Compare outcomes descriptively; do not claim causality from a single session. Keep user data local by default until a separate backend/privacy design is reviewed. No silent uploads.

## Data and performance
Use monotonic and UTC timestamps where available. Bound queues and storage. Reduce optional analysis during thermal pressure or low battery. Measure this app's own CPU, memory, battery and storage overhead. Missing data is never zero.

## Privacy and security
No analytics/ads SDK by default, no precise location, contacts, account identifiers or unnecessary permissions. Redact optional device identifiers in exports. Keep signing keys and credentials out of Git. Every metric reports an explicit availability status.
