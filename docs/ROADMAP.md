# AI4FFbd — AI Game Coach Implementation Roadmap

## Product scope
A local-first Free Fire / Free Fire MAX read-only coach. No game-process access, private game-file access, input injection, macros, gameplay automation, anti-cheat bypass or server-side hit claims. No universal sensitivity scale or guaranteed headshot rate.

## Stage A — Rebuild foundation
- [x] Keep the existing repository, application ID and SQLite data store.
- [x] Enable Kotlin Jetpack Compose compiler plugin and Compose UI/Material 3 dependencies.
- [x] Add AI Esports Coach technical blueprint.
- [x] Add typed coach observation/finding/evidence contracts.
- [x] Add evidence/confidence decision-gate unit tests.
- [x] Replace the primary legacy Views dashboard with a branded Compose coach dashboard.
- [ ] Migrate secondary workflows and add Compose navigation.
- [ ] Introduce explicit UI state, ViewModels and lifecycle-aware state collection.
- [x] Set Android app label and launcher icon to AI4FFbd.
- [x] Set tagline to Your Personal AI Game Coach.

## Stage B — Capture and evidence integrity
- [x] Existing user-consented MediaProjection capture and visible foreground notification.
- [x] Add reusable SHA-256 frame fingerprint and private-root / archive-entry path-safety helpers with unit tests.\n- [ ] Wire frame fingerprints and provenance metadata into every saved frame record.
- [ ] Integrate path validation into frame loading and ZIP export/import; report missing frames.
- [ ] Handle display rotation/size changes, projection revocation and low-memory backpressure.
- [ ] Test consent, stop, process death, storage cleanup and long-session behavior on physical devices.

## Stage C — HUD and settings scanner
- [x] Existing user-entered settings profiles with game edition/version and UI-reported ranges.
- [x] Add user-selected screenshot import through Android's system photo picker.
- [x] Add bundled on-device OCR and conservative sensitivity-label/value candidate extraction.
- [x] Show OCR candidates and recognized text in a review dialog; candidates remain review-required until user confirmation.
- [x] Add editable value and min/max range controls for every candidate.
- [x] Save only user-confirmed candidates as a local SQLite settings profile with screenshot-review source and timestamp.
- [x] Compute and store the selected screenshot SHA-256 digest in the reviewed profile notes.
- [x] Persist each candidate's original OCR source line and review-required confidence marker through SQLite and profile JSON export/import.
- [x] Add a user-guided HUD screenshot annotation workflow with drag-to-select Fire Button bounds.
- [x] Validate normalized bounds and save source screenshot SHA-256, image dimensions, timestamp and review-required marker locally.
- [ ] Associate saved HUD annotations with named device/game-edition profiles and support multiple labelled controls.
- [x] Do not infer undocumented sensitivity scales; all numeric ranges remain user-confirmed.

## Stage D — Evidence review and computer vision
- [x] Existing visual evidence contract and abstention validation.
- [x] New CoachDecisionGate validates known evidence IDs and confidence.
- [ ] Build frame review and annotation studio for visible crosshair/target/overlay candidates.
- [ ] Define a label guide and review workflow.
- [ ] Collect consented representative data across devices, game editions, versions, weapons, scenes and display conditions.
- [ ] Train/select an on-device model and evaluate on held-out users/sessions/devices.
- [ ] Report per-class precision, recall, F1, false-positive rate, confidence calibration and abstention.
- [ ] Enable automatic findings only after documented acceptance thresholds are met.

## Stage E — Diagnostic engine and personal learning
- [ ] Implement deterministic, evidence-grounded diagnostic rules.
- [ ] Separate observed facts, inferred hypotheses and unknowns in every report.
- [ ] Add reversible one-variable experiments and repeated-session comparison.
- [ ] Add persistent coach conversation and evidence-linked history.
- [ ] Add local user feedback, retention, export and deletion controls.
- [ ] Evaluate any LLM for grounding, privacy, offline fallback, latency and cost.
- [ ] Add optional Bengali/Banglish/English speech recognition and TTS.

## Stage F — Global readiness
- [ ] Android/OEM compatibility matrix and accessibility review.
- [ ] Performance/thermal/battery testing on low- and mid-range devices.
- [ ] Security and privacy review; optional sync only after separate consent and design.
- [ ] Signed release and old-to-new upgrade validation.
- [ ] Publish only after automated and physical acceptance gates pass.

## Product truthfulness rules
- A visible region label is not proof of a registered head/body/leg hit.
- Damage colour is a candidate feature, not a universal hit classification.
- Screen pixels cannot reveal raw game touch trajectories or server-authoritative hit registration.
- Never present a user report as automatic model detection.
- Every model finding must include model version, exact frame evidence IDs, calibrated confidence and abstention.
