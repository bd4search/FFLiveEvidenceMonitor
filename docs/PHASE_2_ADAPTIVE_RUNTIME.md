# Phase 2 — Adaptive Runtime Foundation

## Scope

This phase adds a deterministic resource policy for future on-device, read-only evidence analysis. It is a planning layer, not an AI model or inference engine.

## Implemented

- `AdaptiveRuntimePlanner` selects CONSERVATIVE, STANDARD, or HIGH_CAPACITY processing limits.
- Inputs include currently available RAM, Android low-RAM classification, thermal status, battery percentage, and optional free storage.
- Output bounds frame dimensions, minimum frame interval, queue depth, and analysis concurrency.
- Severe thermal states disable on-device vision in the returned plan.
- Policy is pure Kotlin and covered by unit tests, so resource decisions can be validated without a physical device.

## Safety and correctness boundaries

- The planner does not start screen capture, request permissions, inspect another app's private data, or interact with gameplay.
- A returned `allowOnDeviceVision` value is advisory. Callers must separately check model availability, capture consent, lifecycle state, and memory pressure before running analysis.
- The tier is not a promise that a particular ML model fits or performs well on the device.
- Runtime signals are snapshots and can change; the caller must refresh them before scheduling substantial work.
- Device-specific thermal behavior and OEM resource reporting still require physical-device validation.

## Not yet implemented in Phase 2

- Model packaging, model selection, or inference execution.
- Direct control of the MediaProjection capture pipeline; current integration records the live plan with diagnostic snapshots, but the sampler still uses its fixed bounded capture settings.
- Persistent model cache or download manager.
- Voice coach, chat reasoning, or new vision/OCR features.
- Device-specific performance claims.

## Runtime integration status\n\nThe diagnostic action now samples available RAM, Android low-RAM classification, thermal status, battery percentage, and app-private free storage. It computes a fresh plan and persists the selected tier, frame limit, interval, concurrency limit, and vision-allowed flag as evidence metrics. This is a real Android runtime integration for diagnostics, not yet an enforcement layer for the screen sampler.\n\n## Verification

CI runs the JVM unit tests and Android debug build. Physical-device validation is deferred until the complete app is ready, consistent with the no-intermediate-APK-install requirement.
