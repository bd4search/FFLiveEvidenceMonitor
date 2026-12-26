# Implementation Roadmap

## Product scope
Build a local-first Free Fire / Free Fire MAX companion with an evidence-grounded Expert Coach. The app is intended for a global Android range, but compatibility must be demonstrated by a device/OS matrix. No universal sensitivity scale, guaranteed headshot rate, or claim of server-side hit verification is valid.

## Phase 0 — Foundation and privacy
- [x] Android native app, local SQLite evidence and reproducible CI.
- [x] User-consented MediaProjection capture with visible foreground notification and bounded local frame storage.
- [x] Explicit privacy boundary: no game-process inspection, hidden touch capture, input injection, or silent upload.

## Phase 1 — Device and session diagnostics
- [x] Device profile, capability summary, battery/thermal snapshot, session history and export.
- [x] Session/profile comparison with descriptive-only interpretation.
- [ ] Physical-device lifecycle validation: capture consent, notification stop, rotation, process death, storage cleanup and long-session stability.
- [ ] Compatibility matrix across Android versions, OEMs and low-memory devices.

## Phase 2 — Settings profiles
- [x] Local Free Fire / Free Fire MAX settings profiles with user-entered UI ranges.
- [x] Profile revision history, session linking, JSON import/export and descriptive comparison.
- [ ] Profile-aware recommendations based on repeated, comparable session outcomes; do not infer causality from a single comparison.

## Phase 3 — Expert Coach experience
- [x] Offline deterministic evidence-grounded Coach core with explicit abstention.
- [x] Initial Expert Coach workspace preview in the Android dashboard.
- [ ] Replace preview-only input with a persistent conversation and evidence-linked history.
- [ ] Connect selected saved profile, session, annotations and recommendations.
- [ ] Add guided app-local touch diagnostic (does not observe touch input in the game).

## Phase 4 — Computer Vision
- [x] Define consented frame batch, evidence-reference, visual event and model-version contracts.
- [x] Validate frame provenance, session consistency, confidence bounds and abstention constraints.
- [ ] Implement frame review/annotation workflow for crosshair-target relation, visible target region and observable movement.
- [ ] Collect a consented, representative, labelled dataset across devices, game editions, versions, weapons, scenes and display conditions.
- [ ] Train/select an on-device vision model; evaluate on held-out users/sessions/devices with per-class precision/recall, calibration and abstention.
- [ ] Only then enable automatic visual findings. Until then the vision pipeline is a contract, not a functioning classifier.

## Phase 5 — Expert reasoning and personal learning
- [ ] Ground chat answers in model findings, profile values, session evidence and user context; cite evidence IDs in every specific diagnosis.
- [ ] Clearly separate observed facts, inferred causes and unverified hypotheses.
- [ ] Add controlled, reversible recommendation experiments: change one user-controlled setting at a time and compare repeated sessions.
- [ ] Add user feedback, recommendation history, local retention limits and delete/export controls.
- [ ] Evaluate any language model for hallucination, privacy, offline fallback, latency and cost before integration.
- [ ] Learn device/game-version cohorts only from consented, privacy-reviewed data.

## Phase 6 — Global release
- [ ] Threat model, localization, accessibility, performance and data-protection review.
- [ ] Optional sync only after security/backend cost review; offline core must remain functional.
- [ ] Release signing, upgrade validation, crash monitoring with privacy safeguards and compatibility evidence.
- [ ] Publish only after automated and physical acceptance gates pass.

## Product truthfulness rules
- Screen pixels can support visual observations, but cannot prove server-side hit registration, hidden hitbox state, or the game's internal aim-assist decisions.
- A visible region label is not proof of a registered head/body/leg hit.
- Never promise a headshot percentage or a guaranteed setting.
- Never present a user report as an automatic model detection.
- Every model finding must include model version, frame evidence IDs, calibrated confidence and an abstention path.

## Acceptance gates
- Unit tests and debug APK CI pass for the exact PR head.
- Physical-device validation covers capture consent, start/stop, rotation, process death, notification stop and storage cleanup.
- Settings profiles retain game edition/version, device context, capture source and UI-reported ranges.
- Visual model passes held-out device/session evaluation with documented metrics and calibration.
- Recommendations are evidence-linked, reversible and tested across repeated comparable sessions.
- No production AI claims until the model and dataset are independently evaluated.
