# AI4FFbd — AI Game Coach

**Your Personal AI Game Coach**

## 1. Product definition

Rebuild this repository into a local-first, read-only AI Game Coach for Free Fire and Free Fire MAX. The Android app identity is AI4FFbd; Kotlin + Jetpack Compose is the UI foundation. The app observes only data the user explicitly supplies or permits Android to expose. It never controls gameplay.

The previous evidence-monitor UI is not the product direction. Existing platform code may be reused only after review; the application ID is intentionally retained to preserve the possibility of an in-place update signed with the same release key. Do not change the application ID or signing identity casually.

## 2. Non-negotiable boundaries

- No game-process memory reads, private game-file access, modification, patching or reverse-engineered runtime hooks.
- No touch injection, auto-fire, auto-aim, macro, gameplay automation or anti-cheat evasion.
- Screen capture requires Android MediaProjection system consent and a persistent foreground-service notification with a stop action.
- Raw touch events from Free Fire are not available to an ordinary third-party app. MotionEvent data is limited to this app's own views.
- Screen pixels cannot prove server-side hit registration, hidden hitboxes, aim-assist internals or authoritative head/body hit labels.
- The coach must separate observed, inferred, user-reported and unknown information.
- No guaranteed headshot rate or universal sensitivity recommendation.

## 3. Target architecture

### Android presentation
Jetpack Compose screens:
- Coach Home: current permission and analysis readiness, latest evidence-backed insights.
- Training Session: user-guided practice checklist and capture controls.
- Settings Profile: manually entered or user-reviewed HUD/sensitivity values with source and game-version context.
- Evidence Review: frame timeline, crop/ROI review and user annotations.
- Coach Chat: voice/text interface grounded in saved evidence.
- Privacy & Storage: capture status, retention, export and deletion controls.

A small optional floating entry point may be added only with explicit overlay permission. It must not intercept game touches; if it cannot remain non-obstructive, use a notification/quick return path instead.

### Platform and capture
MediaProjection → bounded ImageReader pipeline → frame sampler → app-private evidence store. Capture is optional and session-scoped. Handle projection stop, orientation/display changes, permission revocation, low-memory conditions and thermal pressure. Keep the foreground notification visible while capture runs.

### Vision pipeline
1. Frame normalization and privacy-safe preprocessing.
2. Configurable regions of interest (ROI), initially reviewed by the user.
3. OCR candidate extraction for visible text and numeric overlays.
4. Visual event candidate detection for crosshair, target silhouettes and visible effects.
5. Temporal association across adjacent frames.
6. Confidence calibration and abstention.
7. Evidence references linking each output to exact frame IDs and timestamps.

Do not encode assumptions such as 'red damage number always means headshot' as truth. Treat colour, shape and position as candidate features; validate per game edition, version, scene, graphics settings and capture pipeline using labelled data.

### Diagnostic engine
A deterministic, testable rules layer consumes typed observations and user-confirmed settings. Each result contains:
- observation(s) and exact evidence IDs;
- hypothesis, not an asserted cause;
- confidence and known limitations;
- one reversible user-controlled experiment;
- a comparison plan using repeated, comparable sessions.

Change one variable per experiment. Do not automatically change game or Android settings.

### Personal learning
Keep profiles and learning history local by default. Partition calibration by game edition/version, device/display context and control layout. Preserve model version and data provenance. Do not train on unreviewed pseudo-labels. Cross-device or cloud learning requires a separate consent, privacy and security review.

### Voice and language
Speech recognition and TTS are optional adapters. Bengali, Banglish and English are presentation/localization layers. LLM answers must be grounded in evidence IDs and must not invent measurements. An offline deterministic fallback remains available.

## 4. Core data flow

User starts a practice session → reviews capture explanation and grants MediaProjection consent → foreground capture service samples bounded frames → frame store writes frame + timestamp + SHA-256 + session ID → vision pipeline emits candidate observations or abstains → user can correct/annotate observations → diagnostic engine compares observations with the selected settings profile → coach displays evidence, confidence, uncertainty and a reversible experiment → later session is compared under similar conditions → personal profile stores the outcome and user feedback.

No evidence is uploaded by default.
