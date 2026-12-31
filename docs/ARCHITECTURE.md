# Architecture

## Product direction
Rebuild this repository as a local-first, read-only AI Esports Coach for Free Fire and Free Fire MAX. Kotlin + Jetpack Compose is the selected Android UI stack. The application ID and existing SQLite database are retained during the rebuild to avoid an unnecessary package/data break.

The product is not a game modification tool. It uses public Android APIs, user-provided settings and explicitly consented screen capture. It does not inspect private game memory/files, inject input, automate gameplay, bypass anti-cheat protections or claim access to server-side hit registration.

## Current implementation status
- **UI foundation:** Jetpack Compose compiler plugin and Compose UI/Material 3 dependencies are enabled. The existing MainActivity is still a legacy Android Views screen; Compose screen migration has not yet been completed.
- **Domain:** existing session, settings-profile and evidence modules remain in place. A new coach domain contract now models observation provenance, visual candidate kinds, evidence references, hypotheses and reversible experiments.
- **Decision safety:** CoachDecisionGate validates evidence references, confidence and required explanation/limitation fields, and abstains for missing evidence or low confidence. This is a display gate, not a trained model or accuracy proof.
- **Data:** existing SQLiteOpenHelper schema v4 and app-private frame storage are retained. No destructive migration is part of this rebuild.
- **Vision:** no trained Free Fire visual classifier or OCR pipeline is implemented yet.

## Target Compose experience
- Coach Home: capture readiness, latest evidence-backed insights and limitations.
- Training Session: guided practice checklist and capture controls.
- Settings Profile: values entered or reviewed by the user, including game edition/version and UI-reported ranges.
- Evidence Review: frame timeline, ROI review and user annotations.
- Coach Chat: text/voice answers grounded in saved evidence.
- Privacy & Storage: capture state, retention, export and deletion.

An optional floating entry point may be added only with explicit overlay permission. It must not intercept game touches. If a non-obstructive overlay cannot be guaranteed, use a notification or app-return shortcut.

## Core data flow
Practice session → explicit capture explanation and MediaProjection consent → foreground capture service → bounded frame sampler → private frame storage with session/timestamp/hash → vision candidate observations or abstention → user review/annotation → diagnostic engine → evidence-linked hypothesis and reversible experiment → repeated session comparison → local profile feedback.

No evidence is uploaded by default.

## MediaProjection and Android boundaries
- Request Android system consent for each capture session.
- On Android 14+, declare the required foreground-service permissions/type and follow the documented consent/service start order.
- Show a persistent notification and in-app capture indicator.
- Handle projection stop, rotation, display-size changes, revocation, memory pressure and thermal pressure.
- Bound resolution, frame rate, queues and storage; drop stale frames under load.
- Android MotionEvent reports pointer events delivered to this app's own Views. It cannot provide another app's private raw touch stream.

## Visual analysis
Treat colour, shape and position as candidate features, not universal truths. A red damage number is not automatically a confirmed headshot. Validate per game edition, version, scene, graphics settings and capture pipeline using labelled data.

Every visual finding must include exact frame evidence IDs, timestamp, model version, calibrated confidence and an abstention path. Screen pixels cannot prove server-side hit registration, hidden hitboxes or internal aim-assist decisions.

## Diagnostic reasoning and recommendations
Each finding must separate observed facts from inferred causes and unknowns. It must state evidence, confidence, limitations and one reversible user-controlled experiment. Change one variable per experiment. Never automatically change game, OEM Game Turbo or Android settings. Do not claim causality from a single session.

## Personal learning and privacy
Keep profiles and learning history local by default. Partition calibration by game edition/version, device/display context and control layout. Do not train on unreviewed pseudo-labels. Cloud or cross-device learning requires separate consent and privacy/security review.

No analytics/ads SDK by default, no precise location or unnecessary permissions. Keep signing keys and credentials out of Git. Missing data is never zero.
