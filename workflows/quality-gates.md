# Quality Gates

## Gate 0 — Discovery / Technical Feasibility

Required before committing to a high-risk external integration:
- relevant official documentation reviewed;
- smallest proof of concept identified and executed where possible;
- authentication and permission requirements understood;
- failure modes and operational constraints recorded;
- assumptions clearly separated from verified behavior.

**Telegram MVP priority:** validate TDLib login, discovery of groups the account can access, video metadata retrieval, file download behavior, seeking/byte-range feasibility, and session storage/security before building substantial UI around assumed capabilities.

## Gate 1 — Spec Ready

- user problem and expected outcome are explicit;
- requirements are testable;
- acceptance criteria are observable;
- edge cases and failure states are represented;
- exclusions are explicit;
- no unresolved ambiguity blocks planning.

## Gate 2 — Plan Ready

- module ownership and dependencies are clear;
- data model and API changes are defined;
- compatibility and migration impact are considered;
- security, privacy, reliability, and performance risks are documented;
- test strategy maps to acceptance criteria;
- significant decisions have ADRs.

## Gate 3 — Implementation Ready

- tasks are ordered and small enough to verify;
- dependencies and file/contract ownership are clear;
- no task relies on an unresolved product or architecture decision;
- completion evidence is defined.

## Gate 4 — Implementation Complete

- approved tasks are implemented;
- relevant unit and integration tests exist;
- build and required static checks have been run;
- no unrelated scope has been added;
- migrations and documentation are updated.

## Gate 5 — QA Accepted

- QA independently reviewed acceptance criteria;
- critical user journeys and negative paths were validated;
- regressions were checked;
- security and data-integrity requirements were checked;
- every mandatory criterion has evidence;
- no critical/high-severity unresolved defect remains.

## Gate 6 — Phase Closed

- all prior gates passed or explicitly approved limitations are documented;
- validation report is complete;
- `project-state.md` is updated;
- roadmap reflects actual status;
- next phase dependencies are understood.

## Verdict semantics

- **PASS:** all mandatory checks executed and passed.
- **BLOCKED:** at least one mandatory check failed or is unverified.
- **NOT STARTED:** work has not begun.
- **PASS WITH ACCEPTED LIMITATIONS:** user-approved non-critical limitations are documented with rationale and revisit condition.

A check that was not run must never be represented as passed.

## Phase Validation Report template

```markdown
# Phase Validation Report

- Phase:
- Date:
- Commit/revision:
- Scope:

## Implementation
- [ ] All approved tasks completed
- Evidence:

## Automated checks
| Check | Command | Result | Evidence |
|---|---|---|---|
| Build | | PASS / FAIL / NOT RUN | |
| Unit tests | | PASS / FAIL / NOT RUN | |
| Integration tests | | PASS / FAIL / NOT RUN | |
| Static analysis | | PASS / FAIL / NOT RUN | |
| Security checks | | PASS / FAIL / NOT RUN | |

## Acceptance criteria
| Criterion | Verification method | Result | Evidence |
|---|---|---|---|

## QA review
- Independent scenarios:
- Defects:
- Regression result:
- Unverified areas:

## Risks and limitations
- 

## Final verdict
BLOCKED / PASS / PASS WITH ACCEPTED LIMITATIONS

## Blocking issues
- 

## Next phase recommendation
-
```
