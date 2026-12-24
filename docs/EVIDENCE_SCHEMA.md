# Evidence Schema v1

## Source types
- `SYSTEM_API`: Android API reading.
- `APP_DIAGNOSTIC`: measurement inside this app.
- `USER_INPUT`: entered or confirmed by user.
- `SCREEN_VISUAL`: inference from a user-consented frame.
- `DERIVED`: computed from other records.
- `UNKNOWN`: not measured or unavailable.

## Required fields
| Field | Type | Purpose |
|---|---|---|
| schemaVersion | string | Schema version |
| evidenceId | UUID | Unique record |
| sessionId | UUID | Parent session |
| timestampUtc | ISO-8601 | Wall-clock time |
| elapsedRealtimeMs | integer/null | Monotonic time, if available |
| sourceType | enum | Source category |
| metric | string | Stable metric key |
| value | typed JSON/null | Measurement or null |
| unit | string/null | ms, bytes, percent, etc. |
| status | enum | OK / UNAVAILABLE / PERMISSION_DENIED / UNSUPPORTED / STALE / ERROR |
| confidence | number/null | 0–1 for inference; otherwise null |
| method | string | API/model/formula identifier |
| notes | string/null | Limitation or annotation |

## Example
```json
{
  "schemaVersion": "1.0",
  "evidenceId": "b6d1b8e8-13f2-4c86-a8bb-3aab7d3f1d21",
  "sessionId": "7cbf88a7-4f83-4c17-bc13-cd6c65ad2d7e",
  "timestampUtc": "2026-12-24T12:00:00Z",
  "elapsedRealtimeMs": 123456789,
  "sourceType": "SYSTEM_API",
  "metric": "device.battery.level",
  "value": 78,
  "unit": "percent",
  "status": "OK",
  "confidence": null,
  "method": "BatteryManager",
  "notes": null
}
```

## Quality rules
- Null plus explicit status for unavailable values; never substitute zero.
- Direct readings retain API source and units.
- User input is never presented as independently verified.
- Visual inference records model/version, frame timestamp, confidence and review status.
- Derived records include formula version and source evidence IDs.
- Reject invalid UUIDs, timestamps, non-finite numbers and unsupported schema versions.
- Preserve raw samples; summaries are additional records.
- Detect duplicates, clock discontinuities and missing intervals.
- Test every schema migration against saved fixtures.

## Session metadata
Store session ID, start/end, lifecycle state, app build, Android API, optional device model, display properties where available, sampling profile, capture-consent state, retention choice and completion reason. Do not store IMEI, serial, advertising ID or precise location.
