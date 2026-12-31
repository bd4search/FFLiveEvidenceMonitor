# AI4FFbd Master Roadmap — 9 Phases

This is the current controlling roadmap. The earlier four-phase outline was an initial product grouping and is superseded by this nine-phase engineering plan.

## Product contract

AI4FFbd is a local-first, read-only Android evidence coach. It may inspect user-selected screenshots and explicitly consented screen evidence, explain observable signals and uncertainty, preserve user-confirmed settings, and compare sessions. It must not read game memory/private files, inject touch, automate aiming/firing, change game settings, bypass anti-cheat, or claim to know server-authoritative hit registration. No guaranteed headshot percentage or universal sensitivity values.

## Phase 0 — Repository audit and foundation
**Status: implementation baseline recorded; physical validation not applicable yet.**
- Audit existing Android architecture, dependencies, storage, CI and release workflows.
- Preserve application ID and existing user data.
- Record risks, test gaps and migration constraints.
- Evidence: `docs/PHASE_0_AUDIT.md`.

## Phase 1 — Android Assistant Core
**Status: CI-tested foundation; physical-device validation remains open.**
- Branded Compose assistant entry screen and floating assistant.
- Explicit overlay permission flow.
- User-controlled session lifecycle and MediaProjection consent.
- Visible foreground notification with Stop.
- Keep assistant claims honest: session capture is not model training.

## Phase 2 — Adaptive AI Runtime
**Status: planner/sampler foundation implemented and CI-tested; real-device thermal/performance validation remains open.**
- Read public Android device capability, memory, thermal and performance signals.
- Select bounded runtime tiers and sampling limits.
- Separate capture persistence permission from model inference permission.
- Apply conservative fallback when diagnostics are unavailable.
- Tests cover tier limits, interval/queue bounds and severe thermal pause.
- Evidence: `docs/PHASE_2_ADAPTIVE_RUNTIME.md`.

## Phase 3 — Vision and Evidence Engine
**Status: implementation deliverables complete; automated CI and final physical-device acceptance remain gates.**
- User-selected screenshot import and bundled offline OCR.
- Conservative OCR candidate extraction and ambiguity rejection.
- User review/edit/range confirmation before local profile save.
- Implemented: evidence provenance for OCR candidates and HUD annotation archives, multi-control annotation, screenshot review UI, bounded import/fingerprint reads, surfaced import/OCR/storage failures, and acceptance tests.
- Remaining gate: verify OCR/annotation quality and import-provider behaviour on the final Redmi Note 12 5G release candidate. No calibrated gameplay vision model is claimed in Phase 3; model-backed visual understanding belongs to Phase 4/5 integration.
- Evidence: `docs/PHASE_3_EVIDENCE_UNDERSTANDING.md`.

## Phase 4 — AI Training Orchestrator
**Status: implementation expanded and automated tests added; Phase 4 remains OPEN because no real trained model artifact or consented labelled dataset is present, and physical-device runtime validation is pending.**
- Typed manifest and resource-readiness contract for consent, thermal, API, memory and storage gates.
- Bounded streaming artifact size/SHA-256 verification; verified app-private copy is opened by the TensorFlow Lite CPU adapter.
- Dataset metadata validation for consent, source hash, declared labels, annotation provenance, duplicate prevention and train/validation/test split presence.
- Held-out evaluator reports accuracy, per-class precision/recall/F1 and macro metrics, and rejects missing test classes.
- Inference orchestrator re-checks consent/resource/thermal gates, validates output labels/confidences, and owns runtime cleanup.
- Evidence: `docs/PHASE_4_AI_TRAINING_ORCHESTRATOR.md`.
- Remaining hard blockers: create/approve a real consented labelled dataset, train and deliver a real model, publish a model card with genuine held-out metrics, verify preprocessing/model compatibility, and measure runtime latency/memory/thermal behaviour on Redmi Note 12 5G. Unit-test fakes are not model evidence.

## Phase 5 — AI Coach and Bengali Voice
**Status: deterministic offline chat foundation implemented; optional Bengali TTS output added, but voice input and model-backed reasoning remain open.**
- Evidence-grounded chat with Bengali/Banglish/English responses.
- Separate observations, user reports, hypotheses and unknowns.
- Optional voice input/output only after explicit permission and visible controls.
- Offline fallback and clear model availability status.

## Phase 6 — Reports and Intelligence
**Status: partially integrated; session history and shareable reports are available, with evidence IDs/source/method provenance in report output. Profile history and comparisons exist; confidence calibration, broader linked report views and retention UX remain open.**
- Evidence-linked session reports, profile history and comparisons.
- Confidence, limitations and missing-evidence explanations.
- User-controlled export, retention and deletion.
- No unsupported claims about hit registration or guaranteed outcomes.

## Phase 7 — Full Integration and Hardening
**Status: not started as a complete gate.**
- Compose navigation and lifecycle-aware UI state.
- End-to-end tests for cancellation, process death, rotation, storage pressure and permission revocation.
- Privacy/security review, dependency and data migration checks.
- Performance, battery and thermal tests across representative devices.

## Phase 8 — Release Engineering
**Status: not started as a release gate.**
- Reproducible signed release build and checksum verification.
- Upgrade and rollback validation with the stable application ID.
- Final physical-device acceptance, accessibility and compatibility matrix.
- Publish only after all required gates pass.

## Global acceptance rule

A phase is not complete merely because documentation exists or CI is green. Completion requires its code deliverables, automated tests, integration checks, and any required physical-device validation. Do not ask the user to install intermediate APKs; defer the single end-to-end device validation until the complete candidate is ready.
