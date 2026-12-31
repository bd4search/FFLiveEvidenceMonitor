# AI4FFbd Phase 0 — Repository Audit & Architecture Baseline

**Audit ref:** `docs/foundation-blueprint`  
**Audited head:** `bfa5033b83ac7fd68475282dac35bd4500ae39e9`  
**Date:** 2026-12-30  
**Scope:** Repository tree, Android build configuration, manifest, capture service, documented architecture/roadmap/test plan, CI and release workflows.

## Executive decision

Keep the existing Android application and its application ID/data path. The repository already contains a meaningful evidence/session foundation and a passing CI baseline. Do not perform a destructive rewrite or delete domain/data code merely because it is not yet connected to the intended AI-first experience.

Phase 0 establishes a migration boundary: retain the current single `:app` module for now, introduce package-level boundaries incrementally, and only split Gradle modules when an independently buildable runtime/model component justifies the added build complexity.

## Repository inventory

- Root: Android Gradle project, one `:app` module, README, Gradle properties, CI and release workflows.
- Main Android source: one primary package with Compose home, legacy Activity workflows, evidence/session/profile/vision/coach helpers, capture service, and device capability readers.
- Tests: JVM unit tests covering evidence integrity/database/session, OCR parsing, profile codec/comparison/validation, capability profile, timing, semantic version, and coach decision logic.
- Docs: architecture, esports coach blueprint, evidence schema, release, roadmap, and test plan.
- No Gradle Wrapper files are present in the audited tree; CI currently installs Gradle 8.13 explicitly.
- No Android instrumentation-test source tree was present in the audited tree.

## Build and dependency audit

Observed configuration:
- Android Gradle Plugin 8.13.2; Kotlin 2.2.20; Compose compiler plugin 2.2.20.
- Compile SDK 36, target SDK 35, min SDK 23, Java/Kotlin target 17.
- Compose BOM 2025.10.01, Activity Compose 1.11.0, Compose UI/Material 3.
- Bundled ML Kit Latin text recognition 16.0.1.
- JUnit 4.13.2 and Robolectric 4.14.1.
- No Room, WorkManager, LiteRT, speech, or navigation dependencies are currently declared. Do not claim those capabilities are implemented.

Decisions:
- **KEEP** Compose and ML Kit OCR dependencies; they are directly aligned with the product.
- **KEEP** JUnit/Robolectric while current JVM tests depend on them.
- **DO NOT ADD YET** LiteRT, WorkManager, Navigation, TTS/STT or other libraries until a concrete implementation and compatibility requirement exists.
- **REVIEW** the release signing configuration: release signing reads environment variables and the release workflow validates secrets, but the Gradle DSL currently creates a release signing config even for ordinary builds. Make signing configuration conditional in a later release-engineering change and ensure no keystore is committed.
- **REVIEW** lack of Gradle Wrapper. Add a wrapper only after selecting and validating the repository's supported Gradle distribution and wrapper checksum; CI's pinned Gradle 8.13 is currently explicit.

## Manifest and Android permission audit

Current manifest declarations:
- INTERNET
- FOREGROUND_SERVICE
- FOREGROUND_SERVICE_MEDIA_PROJECTION
- Non-exported `ScreenEvidenceService`, declared as `mediaProjection`.
- Exported launcher Activity.

Findings:
- The foreground service type and Android 14 media-projection permission are declared.
- Capture service validates a fresh consent result and session UUID, enters foreground before obtaining the MediaProjection token, registers a stop callback, and exposes a persistent Stop notification action.
- Capture is bounded to 120 sampled frames, 1280 px maximum dimension, and 32 MiB per session.
- INTERNET is retained provisionally because the source tree includes a release-update checker; remove only after verifying that checker is removed and no network feature remains.
- No overlay, microphone, camera, location, contacts, accessibility-service or broad storage permission is currently declared. This is a good least-privilege baseline.
- The floating assistant is not implemented yet. Overlay permission must be requested contextually through Android's special-access flow; do not add a permission declaration until the overlay service/UX is implemented and reviewed.
- Voice must be opt-in at the moment of use. Do not add microphone permission for text-only chat or assume offline Bengali recognition is available.

Follow-up risks to validate in later phases:
- MediaProjection stop/revocation, configuration/display changes, low-memory backpressure, service restart and cleanup require dedicated tests.
- The capture service currently samples frames and stores file paths in the evidence DB; full hash/provenance linkage is not yet wired into every record.
- Capture code should be reviewed for bounded allocation and lifecycle races before extending it to continuous vision.

## Existing component disposition

### KEEP (with normal maintenance)
- `EvidenceDatabase`: existing SQLite schema and user data are valuable; preserve migrations and data path.
- `EvidenceSessionStore`, session clock/comparison and frame timing: core session domain.
- `EvidenceFrameIntegrity`: reusable integrity/path-safety primitives; verify call-site coverage before claiming end-to-end protection.
- `FreeFireSettingsProfile`, codec, comparator, store and validator: settings-profile domain.
- `SensitivityOcrParser`: conservative candidate parsing; keep human confirmation.
- `AssessmentReliabilityGate`, `CoachDomain`, `EvidenceGroundedCoach`: evidence traceability and abstention foundations.
- `DeviceCapabilityProfile`, `DevicePerformanceReader`: advisory device diagnostics, not proof of model compatibility.
- `ConsentedGameplayVision`: retain its evidence contract and tests; it is not a trained visual model.
- `ScreenEvidenceService`: retain as the capture adapter, subject to lifecycle hardening.
- Existing unit tests and documentation.

### REFACTOR
- `MainActivity`: currently large legacy coordinator (about 72 KB); progressively extract navigation, state holders, permission coordination, and repositories. Avoid a risky all-at-once rewrite.
- `AI4FFbdHomeScreen`: retain visual/Compose foundation, but simplify the user-facing surface to the floating assistant + chat + one Train AI action.
- Capture and evidence persistence: separate capture lifecycle from evidence repository and add integrity/provenance linkage.
- Coach: make observed facts, user-provided facts, hypotheses and unknowns explicit in chat/report contracts.
- Flat source package: introduce packages by responsibility (app, assistant, capture, evidence, vision, coach, device, data) without moving every file in one giant commit.

### REPLACE (only at the UI boundary)
- Legacy Views-based secondary screens and dashboard navigation should be replaced incrementally with the AI-first Compose experience. Preserve underlying data/domain logic.

### REMOVE
- No production source file or dependency is approved for deletion by this audit alone. The current tree does not provide sufficient evidence of dead code, and several apparently old components are referenced by the existing workflows/tests. Remove code only after reference search, migration coverage and CI prove it is unused.

## Target module and dependency design

Keep one Gradle Android module during the first implementation wave. Establish these package-level boundaries:

```
app (composition root, Activity, application lifecycle)
 ├─ assistant (floating entry, chat UI, assistant state)
 ├─ permissions (contextual permission coordinator)
 ├─ capture (MediaProjection adapter, foreground service)
 ├─ evidence (records, provenance, integrity, retention)
 ├─ vision (OCR, frame preprocessing, model interfaces)
 ├─ coach (grounded reasoning, confidence/abstention, reports)
 ├─ device (capability, thermal and resource snapshots)
 ├─ data (SQLite repositories and migrations)
 └─ voice (opt-in TTS/STT adapters, capability checks)
```

Dependency direction:
- UI depends on domain interfaces and use cases.
- Domain must not depend on Android UI or platform services.
- Platform adapters implement domain interfaces.
- Evidence/data is the source of truth; coach consumes evidence through repositories.
- Vision emits candidate observations with model/version/provenance/confidence; it does not write conclusions directly.
- Coach may only state findings supported by evidence and must abstain when evidence is missing or confidence is insufficient.
- Device profile selects among validated model variants; RAM/CPU heuristics alone must never assert model compatibility.
- Voice and overlay are optional adapters. Core chat and diagnostics must remain usable without them.

## CI and release workflow audit

CI:
- Runs on pushes to main and the foundation branch, pull requests, and manual dispatch.
- Uses Java 17, Android SDK platform 36/build-tools 36, Gradle 8.13.
- Runs `gradle testDebugUnitTest`, then `gradle assembleDebug`, then uploads the debug APK for seven days.
- Latest audited run #351 at head `bfa5033b83ac7fd68475282dac35bd4500ae39e9` completed successfully.
- CI does not currently run Android lint, instrumentation tests, dependency vulnerability review, or physical-device tests.

Release:
- Tag/manual workflow validates semantic version, requires four signing secrets, builds signed release APK and publishes a GitHub Release with SHA-256 checksum.
- Keep signing material in repository secrets/runner temp only. Never commit keystores or credentials.
- Release workflow needs a dry-run review and artifact verification before the first public release.

## Phase 0 exit status

**Audit and baseline design: complete.**  
**Destructive cleanup: intentionally none.**  
**Implementation gaps carried into later phases:** Compose migration, floating assistant/overlay, chat orchestration, adaptive model runtime, frame provenance integration, trained/evaluated vision model, voice adapters, Android instrumentation/device validation, lint and release hardening.

A green CI build is evidence that the current tested source compiles and its current unit tests pass. It is not evidence that the product's unimplemented features exist or that OEM-specific behaviour is validated.
