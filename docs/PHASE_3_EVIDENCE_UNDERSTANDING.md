# Phase 3 — Evidence Understanding and Review

## Goal

Build an offline-first, evidence-grounded review pipeline that turns user-selected screenshots and user notes into traceable, editable records. The app must not change game settings or interact with gameplay.

## Existing foundations

- ML Kit Latin text recognition dependency is already present.
- `SensitivityOcrParser` extracts conservative setting candidates from OCR text.
- `FreeFireSettingsProfile` validates device- and edition-scoped user-confirmed values.
- `FreeFireSettingsProfileStore` persists profiles and immutable history locally.
- `EvidenceGroundedCoach` abstains when evidence is insufficient and includes limitations.
- `AssessmentReliabilityGate` is available for quality gating.

## Phase 3 deliverables

1. User-initiated screenshot import and clear source/consent explanation.
2. OCR adapter that runs locally and returns text plus recognition status.
3. Candidate review UI: every extracted value remains unconfirmed until the user edits or accepts it.
4. Validation against supplied game UI ranges; never assume one universal sensitivity scale.
5. Persist accepted profiles with source screenshot metadata and history.
6. Evidence-grounded report generation with explicit evidence IDs, confidence, and limitations.
7. Tests for OCR parsing, ambiguous lines, missing labels, invalid ranges, import cancellation, and no-evidence abstention.

## Safety and privacy boundaries

- No hidden or continuous screen capture for OCR; screenshot import is user initiated.
- No game memory/process access, input injection, auto-aim, automated firing, or anti-cheat bypass.
- No automatic writing of values into the game.
- OCR results are suggestions, never authoritative settings; the user reviews each value.
- Screenshots and derived text remain local by default. Any future export must be an explicit user action.

## Latest implementation notes

- Multi-control annotation batches are validated for non-empty unique labels, normalized finite bounds, and a maximum of 32 regions; the screenshot review UI supports adding multiple labelled regions before one explicit save.
- Annotation archives validate schema, source SHA-256, original screenshot dimensions, region labels and bounds, and reject corrupt/oversized archives without overwriting prior data.
- Screenshot review stores the original source image dimensions even when the on-screen preview is downsampled for memory safety.
- OCR candidates retain their source line and review-required confidence. The parser no longer imposes the old fixed 0–200 setting scale; numeric candidates are extracted conservatively and the user-confirmed game UI range is enforced by the profile validator at save time.
- OCR review records the source screenshot SHA-256, recognizer identity, candidate count, and explicit user-review status in the local profile notes. OCR failure, invalid image, fingerprint failure, and storage failure paths surface errors and do not claim a save.
- Automated tests cover multi-control validation, annotation archive integrity, ambiguous/multiline OCR, device-specific numeric ranges, and profile range acceptance.

## Completion gates

Phase 3 is complete only after the adapter and review flow are integrated, all JVM tests and Android build pass, and privacy/error paths are tested. Physical-device OCR quality remains a separate final validation item.


## Final implementation hardening (2027-01-01)

- OCR review no longer pre-fills a presumed 0–200 range. Minimum and maximum are blank and must be entered from the user's own game UI before the profile validator accepts the record.
- Screenshot fingerprinting is shared by OCR and HUD annotation import and rejects empty files or inputs larger than 20 MiB before hashing completes.
- Per-setting OCR source line and review-required confidence are retained in the profile model and portable JSON codec; screenshot SHA-256, recognizer identity, and review status are retained in profile notes.
- HUD annotation batches support up to 32 uniquely labelled regions and persist atomically as a validated archive. Invalid JSON, schema, dimensions, hash, duplicate labels, bounds, and storage failures are surfaced without overwriting prior archive content.
- Import cancellation is non-destructive; selected profile read/parse/validation/storage failures are surfaced to the user. OCR cancellation/failure and unsupported images do not create profiles.
- Automated coverage includes parser boundaries and ambiguity, user-supplied device-specific ranges, provenance JSON round-trip, annotation batch limits, archive corruption, and profile validation.

## Phase 3 acceptance status

**Implementation deliverables: complete. Automated acceptance: pending the latest CI run. Physical-device acceptance: deferred to the final candidate by the project rule not to install intermediate APKs.** On-device OCR accuracy, image-provider edge cases, and annotation touch behaviour must still be exercised on the Redmi Note 12 5G before the phase can be marked fully accepted.
