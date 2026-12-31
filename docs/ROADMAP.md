# AI4FFbd — Roadmap Index

The **single controlling engineering plan** is [MASTER_PHASE_ROADMAP.md](MASTER_PHASE_ROADMAP.md).

It defines exactly **9 phases (Phase 0 through Phase 8)**, their implementation scope, status, and global acceptance rule. This file is retained as a compatibility entry point for older links; it is intentionally not a second checklist.

## Completion policy

A phase may be marked complete only when:
1. Every code and UX deliverable in the controlling roadmap is implemented and integrated.
2. Automated unit, integration, migration, and lint checks required by that phase pass.
3. Failure, cancellation, permission-revocation, and data-safety paths are tested where applicable.
4. Required device validation is complete. Physical-device-only gates may be deferred to the final candidate, but the phase must remain **open** until then.
5. No documentation-only change or green CI run is treated as proof of feature completeness.

## Current project truth

- Phase 0: repository audit recorded.
- Phase 1: Android foundation implemented; final physical-device acceptance remains open.
- Phase 2: adaptive runtime planner and bounded sampler implemented with automated tests; physical thermal/performance validation remains open.
- Phase 3: screenshot OCR/profile review foundation exists; evidence provenance wiring, annotation workflow completion, and review/error-path coverage remain open.
- Phases 4–8: see the controlling roadmap for exact scope and current status.

Do not use the older Stage A–F grouping as a phase count. The project has **9 controlling phases**.
