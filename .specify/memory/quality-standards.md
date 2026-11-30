# Quality Standards

These standards apply to every feature and phase. A feature may define stricter requirements, but must not silently weaken these baselines.

## 1. Engineering standards

- Use clear module boundaries and high cohesion; avoid circular dependencies.
- Keep domain rules out of controllers and framework adapters.
- Prefer constructor injection, immutable value types where appropriate, and explicit contracts.
- Validate external input at system boundaries.
- Handle errors explicitly; do not swallow exceptions or return misleading success responses.
- Avoid premature abstractions and speculative generalization.
- Use meaningful names and keep methods/classes focused.
- Do not commit generated artifacts, local media, credentials, or environment-specific configuration.

## 2. Backend standards

- Keep the application as a modular monolith for the MVP.
- Separate domain/application logic from infrastructure integrations.
- Use DTOs for API boundaries; do not expose persistence entities directly.
- Use transactions at application use-case boundaries where appropriate.
- Use Flyway for schema evolution; do not rely on Hibernate schema mutation in production.
- Add database constraints and indexes that enforce real invariants and support measured query patterns.
- Make retryable operations idempotent where possible.
- Define timeouts, cancellation, and failure behavior for external operations.
- Avoid blocking work on request threads when it can be performed asynchronously with bounded resource usage.
- Do not introduce reactive programming or virtual threads solely for novelty; justify them against the workload and supported runtime.

## 3. Frontend standards

- Keep UI state and API communication separated from presentation components where practical.
- Represent loading, empty, error, and success states explicitly.
- Prevent duplicate requests and stale responses from corrupting visible state.
- Handle player lifecycle events and progress persistence defensively.
- Throttle or debounce progress writes; never persist on every animation frame or unthrottled playback event.
- Keep accessibility and keyboard operation in scope for core navigation and playback controls.

## 4. Testing standards

Required test layers depend on the feature:
- Unit tests for domain rules and deterministic application logic.
- Integration tests for persistence, framework wiring, and external adapters where practical.
- Contract tests or API-level tests for externally visible HTTP behavior.
- End-to-end tests for critical user journeys when the environment supports them.

Tests must cover:
- expected behavior;
- invalid input and boundary conditions;
- failure and recovery paths;
- idempotency and duplicate events where relevant;
- concurrency and out-of-order updates where relevant;
- regression scenarios for previously fixed defects.

QA must derive at least some test scenarios independently from acceptance criteria. Re-running only the Developer's tests is not an independent review.

## 5. Security and privacy

- Never store Telegram credentials, login codes, passwords, or session material in plaintext in source control.
- Keep secrets outside the repository and use environment-specific secret handling.
- Redact secrets and personal data from logs and test reports.
- Validate file identifiers and paths; prevent path traversal and arbitrary file access.
- Restrict local media access to the intended application boundary.
- Apply safe defaults to CORS, HTTP headers, filesystem permissions, and network binding.
- Do not expose the local application to a public network by default.
- Document any security limitation accepted for the local-first MVP.

## 6. Reliability and media handling

- Treat Telegram connectivity, file availability, and download operations as unreliable external dependencies.
- Define retry boundaries and avoid unbounded retry loops.
- Support cancellation and cleanup of interrupted media operations.
- Do not assume a direct, permanent Telegram media URL exists.
- Validate progressive download, byte-range behavior, seeking, and caching before claiming streaming support.
- Prevent concurrent progress updates from moving a user's saved position backwards unless an explicit user action requires it.
- Progress updates should be idempotent and resilient to duplicate or out-of-order client events.

## 7. Performance

- Measure before optimizing.
- Avoid N+1 database access and unbounded collection loading.
- Paginate potentially large lists.
- Bound concurrent downloads and memory/disk usage.
- Do not load entire video files into memory.
- Record performance assumptions and the evidence used to validate them.

## 8. Quality gate policy

A mandatory check that was not run is **NOT VERIFIED**, not PASS.
A failed mandatory check is **BLOCKED**.
A waived check requires explicit user approval, a documented reason, scope, and expiry/condition for revisiting it. Agents cannot waive their own failed criteria.
