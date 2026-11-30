# Code Review Checklist

Review every change against the approved spec, plan, and quality standards.

## Correctness
- [ ] Acceptance criteria are implemented.
- [ ] Domain rules are enforced in the correct layer.
- [ ] Error and boundary cases are handled.
- [ ] No silent behavior or contract changes.

## Design
- [ ] Module boundaries remain clear.
- [ ] No unnecessary abstraction or infrastructure.
- [ ] Dependencies point in the intended direction.
- [ ] Public contracts and persistence invariants are preserved.

## Data and reliability
- [ ] Transactions and constraints are appropriate.
- [ ] Migrations are versioned and reversible where feasible.
- [ ] Retries are bounded and safe.
- [ ] Duplicate/out-of-order operations are handled where relevant.
- [ ] Resources and temporary files are cleaned up.

## Security
- [ ] No secrets or private session data are committed or logged.
- [ ] Input, identifiers, and file paths are validated.
- [ ] Local service exposure is intentional and restricted.
- [ ] Error messages do not leak sensitive data.

## Tests and docs
- [ ] Tests cover success, failure, and edge cases.
- [ ] Tests are meaningful and not weakened to pass.
- [ ] Build and checks were actually executed.
- [ ] API, architecture, ADR, and feature docs are updated as needed.

## Review outcome

Choose:
- APPROVED
- CHANGES REQUESTED
- BLOCKED

List findings by severity and include file/line references where available. Do not approve with unresolved critical or high-severity findings.
