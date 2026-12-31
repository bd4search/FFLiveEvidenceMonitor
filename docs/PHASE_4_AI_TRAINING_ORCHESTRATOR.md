# Phase 4 — AI Training Orchestrator and Local Model Execution

## Scope and safety contract

Phase 4 provides the controlled path for an optional, locally packaged model that classifies user-consented evidence screenshots. It does not inspect game memory, private game files, inject input, automate aiming/firing, bypass anti-cheat, or infer server-authoritative hit registration. Dataset records contain metadata and source hashes, not screenshot pixels.

## Implemented code

- `EvidenceModelManifest.kt`: typed model contract and validation for model ID, semantic version, format, digest, declared size, tensor dimensions, labels and Android API range.
- `EvidenceModelArtifactVerifier.kt`: bounded streaming SHA-256 and exact-size verification; rejects truncated, oversized and modified artifacts.
- `EvidenceDatasetRecord.kt`: consent, label, annotation-version, annotator, source digest and split metadata validation; collection checks duplicate samples/sources and requires train/validation/test splits.
- `EvidenceModelEvaluation.kt`: held-out accuracy, per-class precision/recall/F1 and macro metrics; requires every declared class to be represented and reports limitations.
- `EvidenceModelRuntime.kt`: CPU TensorFlow Lite adapter restricted to FLOAT32 RGB NHWC input and FLOAT32 output matching manifest dimensions/labels. The loader copies to app-private cache, verifies the copied bytes, and only then opens the interpreter.
- `EvidenceModelOrchestrator.kt`: consent/resource/thermal re-check before inference, prediction validation, sorted result output and runtime lifecycle cleanup.
- Unit tests cover artifact tampering/truncation, dataset consent and split integrity, evaluation metrics and class coverage, and orchestration consent/lifecycle gates.

## Runtime contract

The TFLite adapter expects a model whose input is `[1, height, width, 3]` FLOAT32 RGB and whose output contains exactly one FLOAT32 score per manifest label. The caller must perform documented image preprocessing and provide a direct native-order ByteBuffer of the exact tensor size. Scores are normalized with softmax; the adapter does not claim the model is calibrated.

The orchestrator checks the device readiness gate on every inference call. It rejects inference without consent, during severe thermal conditions, on unsupported API levels, or when memory/storage preflight fails. Runtime errors are returned as failures and are not converted into positive predictions.

## Required model card before shipping a model

A real model release must publish:
- model ID/version, source repository/license, training code revision and artifact SHA-256;
- intended use, prohibited uses, architecture, input preprocessing and output semantics;
- dataset origin, consent basis, label definitions, annotator process and train/validation/test split methodology;
- per-class held-out metrics, confusion matrix, sample counts, failure examples and known limitations;
- supported Android API/runtime versions, device memory/latency/thermal measurements and reproducibility notes.

## Remaining release blockers — Phase 4 is NOT complete

The repository does not currently contain a trained TFLite model artifact or a consented, labelled dataset with independently held-out test samples. Therefore no genuine model can yet be executed or evaluated, and the evaluator has no real model results to report. A test double is used only for orchestrator unit tests; it is not an AI model.

To close Phase 4, a real dataset and rights/consent record must be supplied or collected through an approved annotation workflow; a model must then be trained outside this Android app using a reproducible pipeline, converted to the declared TFLite contract, checked into the approved artifact delivery path, evaluated on a held-out set, and accompanied by the model card above. Final runtime performance and thermal behaviour must be validated on the Redmi Note 12 5G release candidate. No synthetic model or fabricated metrics will be presented as trained AI.

## Verification

CI must pass unit tests, lint and debug assembly after these changes. CI success verifies source/build correctness only; it does not replace model quality evaluation or physical-device validation.
