# Agent Instructions — Telegram Course Platform

## 1. Purpose and authority

This file is the entry point for any AI agent or human contributor working in this repository.

The repository's approved SDD artifacts are the source of truth. Before changing code or documentation, read:
1. `.specify/memory/constitution.md`
2. `.specify/memory/quality-standards.md`
3. `project-state.md`
4. The relevant product and technical documents under `docs/`
5. The relevant feature's `spec.md`, `plan.md`, and `tasks.md`
6. The workflow and role instructions relevant to the task

If instructions conflict, use this order:
1. Explicit user decision for the current task
2. Approved feature specification and accepted ADRs
3. `.specify/memory/constitution.md`
4. `.specify/memory/quality-standards.md`
5. This file and workflow documents
6. Agent assumptions

Never resolve a product or architectural conflict by silently choosing an interpretation. Record the conflict and request a decision when it affects scope, security, data integrity, public contracts, or a significant architectural choice.

## 2. Operating principles

- Follow Specification-Driven Development (SDD).
- Work incrementally: one bounded phase or task group at a time.
- Do not implement work that has not passed its required readiness gate.
- Keep the MVP local-first, single-user, Java-first, and based on a modular monolith.
- Treat Telegram access through a user client/TDLib as a technical risk that must be validated with a proof of concept before depending on it for the product.
- Do not assume Telegram media can always be exposed as a stable direct URL. Validate file access, download behavior, seeking, and streaming constraints.
- Do not introduce Python, microservices, message brokers, Kubernetes, or other infrastructure without a demonstrated need and an approved ADR.
- Do not weaken tests, quality checks, security controls, or acceptance criteria to make a gate pass.
- Do not claim a command, test, build, review, or manual validation succeeded unless it was actually executed and its result observed.
- Never expose Telegram authentication codes, passwords, session data, API hashes, tokens, or other secrets in logs, reports, commits, or examples.

## 3. Agent roles

The role definitions are in `agents/`:
- `agents/manager.md`
- `agents/architect.md`
- `agents/developer.md`
- `agents/qa.md`

The Manager coordinates work and owns project status. The Architect owns technical proposals and ADRs. The Developer implements approved tasks. QA independently validates outcomes. If the environment does not support spawning separate agents, perform the roles as distinct review passes and clearly label each pass; do not pretend that independent agents were run.

## 4. Mandatory execution loop

For each feature or phase:

1. **Inspect** — read current state, specifications, code, tests, and relevant decisions.
2. **Clarify** — identify missing or conflicting requirements. Ask the user only when a decision is genuinely required.
3. **Specify** — create or update `spec.md` with observable acceptance criteria.
4. **Plan** — create or update `plan.md`, including affected modules, contracts, data, risks, and test strategy.
5. **Break down** — create ordered, independently verifiable tasks in `tasks.md`.
6. **Approve readiness** — satisfy Spec Ready, Plan Ready, and Implementation Ready gates.
7. **Implement** — execute only approved tasks, keeping changes small.
8. **Verify** — run relevant tests, build, static analysis, and security checks available in the project.
9. **Independent QA** — validate acceptance criteria and design additional tests based on requirements, not just the Developer's implementation.
10. **Close** — update docs, ADRs, `project-state.md`, and produce a phase validation report.

Do not proceed to a dependent phase while a mandatory gate is blocked.

## 5. Scope and change control

- Preserve existing public API, persistence, and domain invariants unless the approved spec explicitly changes them.
- A change to an endpoint, DTO, database schema, event, module boundary, or Telegram integration contract requires impact analysis.
- Database changes must include versioned Flyway migrations and appropriate migration tests or verification.
- Update OpenAPI/API documentation when public API behavior changes.
- If implementation reveals that a spec is infeasible, stop the affected work, document evidence, and propose a spec/plan revision. Do not silently rewrite requirements.
- Prefer the smallest solution that satisfies acceptance criteria.

## 6. Required handoff

Every role or work session must finish with the handoff format in `workflows/development-workflow.md`. Every completed phase must also produce a validation report using `workflows/quality-gates.md`.

## 7. Completion standard

A task is not complete merely because code was written. It is complete only when:
- the approved behavior is implemented;
- relevant automated checks pass;
- acceptance criteria have evidence;
- documentation is consistent;
- known limitations and unresolved risks are reported;
- project state is updated.
