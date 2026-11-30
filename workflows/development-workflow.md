# Development Workflow

## 1. Purpose

Define a repeatable SDD lifecycle from request to validated delivery. This workflow is mandatory for feature work and phase completion.

## 2. Lifecycle

1. **Intake:** Manager records the requested outcome, constraints, and scope.
2. **Specification:** Manager creates or updates `spec.md` with actors, requirements, scenarios, acceptance criteria, and exclusions.
3. **Architecture:** Architect reviews feasibility, module boundaries, contracts, persistence, security, risks, and tests; updates `plan.md` and ADRs.
4. **Task breakdown:** Manager/Architect split work into ordered, verifiable tasks in `tasks.md`.
5. **Readiness review:** Manager checks Spec Ready, Plan Ready, and Implementation Ready.
6. **Implementation:** Developer completes only authorized tasks and tests.
7. **Independent validation:** QA derives and executes tests independently.
8. **Correction:** Developer fixes defects; QA reruns affected and regression tests.
9. **Closure:** Manager checks gates, updates documentation and `project-state.md`, and records a phase validation report.

## 3. Feature artifact contract

Each feature directory must contain:
- `spec.md` — what and why;
- `plan.md` — how and technical impact;
- `tasks.md` — ordered executable work;
- `research.md` — optional evidence for uncertain technical questions.

Do not duplicate long architectural explanations across every feature. Link to canonical documents and ADRs.

## 4. Handoff format

Every role handoff must use:

```markdown
## Handoff
- Role:
- Feature/phase:
- Artifacts read:
- Artifacts changed:
- Tasks completed:
- Commands executed:
- Test/build results:
- Decisions made:
- Risks and limitations:
- Blockers:
- Next responsible role:
- Gate recommendation: PASS / BLOCKED / NOT VERIFIED
```

## 5. Parallel work

Parallel execution is allowed only when tasks have stable contracts and do not modify the same files or shared invariants. The Manager must identify file ownership and integration order. Architecture, shared schema, and public contract decisions should be serialized.

If the environment does not support actual multi-agent execution, use sequential role-based reviews and disclose that limitation.

## 6. Phase closure

A phase closes only when:
- all in-scope tasks are complete or explicitly deferred;
- mandatory automated checks pass;
- acceptance criteria have evidence;
- QA has issued a verdict;
- docs and ADRs are synchronized;
- `project-state.md` and the validation report are updated.
