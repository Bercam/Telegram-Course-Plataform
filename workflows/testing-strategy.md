# Testing Strategy

## 1. General rule

Tests must verify externally observable behavior and domain invariants. The exact test layers are selected per feature in its `plan.md`.

## 2. Backend

- **Unit:** domain rules, mapping, validation, progress calculations, ordering, and deterministic application services.
- **Integration:** repositories, transactions, Flyway migrations, Spring wiring, and infrastructure adapters.
- **API/contract:** request validation, status codes, response schemas, error format, and compatibility.
- **External integration:** isolate TDLib behind an adapter; use fakes for deterministic tests and a separately controlled integration/PoC test for real Telegram behavior.

## 3. Frontend

- Component tests for rendering and interaction states.
- Service tests for API behavior, retries, and error handling.
- Player tests for play/pause, seek, ended, source failure, and restoration of saved position.
- E2E tests for adding a course, opening a lesson, playback, and resuming progress where practical.

## 4. Critical scenarios

### Telegram
- invalid or expired authentication state;
- account without access to a selected group;
- group unavailable or removed;
- Telegram/network interruption;
- media metadata unavailable;
- file download interrupted or cancelled;
- session persistence and restart;
- secrets never appear in logs.

### Media
- missing or removed media;
- unsupported format;
- partial download;
- seeking before required byte ranges are available;
- concurrent requests for the same media;
- bounded disk and memory use;
- cleanup after cancellation.

### Progress
- periodic checkpoint;
- pause and ended events;
- page close or abrupt interruption (best effort only);
- duplicate updates;
- out-of-order updates;
- simultaneous updates from multiple tabs;
- resume when saved position is near the end;
- failed persistence and retry.

### API and persistence
- invalid identifiers and payloads;
- not-found behavior;
- transaction rollback;
- migration from the previous schema;
- pagination boundaries;
- idempotency where specified.

## 5. Test data

- Use synthetic fixtures; do not commit real private Telegram content or session data.
- Keep tests deterministic and independent of a live Telegram account unless explicitly marked as an integration/PoC test.
- Never make the default test suite depend on an external network.
