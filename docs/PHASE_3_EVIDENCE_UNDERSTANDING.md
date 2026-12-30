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

## Completion gates

Phase 3 is complete only after the adapter and review flow are integrated, all JVM tests and Android build pass, and privacy/error paths are tested. Physical-device OCR quality remains a separate final validation item.
