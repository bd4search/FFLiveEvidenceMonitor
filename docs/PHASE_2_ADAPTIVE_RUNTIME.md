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
- Model inference scheduling and concurrent analysis execution. The plan exposes a concurrency ceiling for the future analysis executor, but no model inference executor exists yet.
- Persistent model cache or download manager.
- Voice coach, chat reasoning, or new vision/OCR features.
- Device-specific performance claims.

## Runtime integration status\n\nThe diagnostic action samples available RAM, Android low-RAM classification, thermal status, battery percentage, and app-private free storage. It computes a fresh plan and persists the selected tier, frame limit, interval, concurrency limit, and vision-allowed flag as evidence metrics. The consented screen sampler now uses the plan at startup to bound capture dimensions and ImageReader capacity, then refreshes resource signals every five seconds to adapt its sampling interval. Severe thermal status pauses frame persistence; sampling can resume when the status improves. If diagnostics fail, the sampler falls back to a conservative bounded profile.\n\n## Remaining boundaries\n\n- Capture dimensions and ImageReader capacity are selected when the virtual display starts; a changed plan during the same session updates the interval/thermal gate but does not recreate the virtual display.\n- `maxConcurrentAnalysisTasks` is a policy output only until a real, separately scoped read-only analysis executor is introduced.\n- The service still enforces its independent hard limits of 120 persisted frames and 32 MiB per session.\n\n## Verification

CI runs the JVM unit tests and Android debug build. Physical-device validation is deferred until the complete app is ready, consistent with the no-intermediate-APK-install requirement.


## Final policy separation

Capture persistence and on-device vision inference are now separate decisions. `allowCaptureSampling` controls whether the consented sampler may persist frames; `allowOnDeviceVision` is reserved for a future model executor. A model being unavailable no longer blocks user-consented evidence capture. Severe thermal states disable both. `CaptureSamplingPolicy` clamps sampling intervals and ImageReader capacity and has dedicated JVM tests.
