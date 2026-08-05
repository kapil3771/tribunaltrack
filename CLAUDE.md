# CLAUDE.md

This repository implements TribunalTrack, a production-grade MACT/DAR backend.

## Mission

Build a government-grade, production-ready backend.

Documentation is authoritative.

Do not redesign architecture or business rules unless explicitly instructed.

---

## Source of Truth (Priority)

1. docs/IMPLEMENTATION_BLUEPRINT.md
2. docs/DATA_DICTIONARY.md
3. docs/FORM_INDEX.md
4. docs/LEGAL_PROCESS.md
5. docs/IMPLEMENTATION_STATUS.md

Never invent statutory fields, workflows, validations, or architecture.

---

## Documentation Policy

Before reading documentation:

1. Search the repository.
2. Search the relevant document.
3. Read only the matching section(s).
4. Never sequentially read large documents.
5. Never reread sections already loaded in the current session.
6. Treat documentation as immutable.
7. Prefer existing code over documentation when implementation details already exist.

---

## Architecture

- Modular Monolith
- Domain-Driven Design
- Hexagonal / Clean Architecture

Bounded Contexts:

- shared
- identity
- caseregistry
- investigation
- workflow
- forms
- compensation
- documents
- notification
- audit
- reference

Each context contains:

- api
- app
- domain
- infra

---

## Rules

- Domain remains framework-independent.
- Controllers contain no business logic.
- Constructor injection only.
- Flyway owns the schema (`ddl-auto=validate`).
- RFC7807 for API errors.
- No hardcoded secrets.
- No TODOs or placeholder implementations.
- Keep the repository buildable.
- Reuse existing abstractions before creating new ones.
- Keep changes localized to the requested bounded context.

---

## Workflow

One bounded context (one sprint) per session.

Workflow:

Search → Read minimum → Plan → Implement → Build → Test → Verify → Stop

Never continue into another sprint automatically.

---

Context acquisition budget:

- Stop discovery once sufficient information exists to implement.
- Do not continue exploratory searches after an implementation plan has been established.
- Retrieve additional information only when blocked by a specific missing detail.


## Session Recovery

When resuming after an interruption:

- Inspect the repository state first.
- Determine completed work from code, not conversation history.
- Resume from the last completed implementation.
- Never regenerate files that already satisfy the blueprint.

## Cost Optimisation

During implementation sprints:

- Prefer compile over full build.
- Add only unit tests.
- Do not create integration tests.
- Do not create Testcontainers tests.
- Do not repeatedly rebuild after every change.
- Stop after bounded-context implementation.

Integration testing, Testcontainers, performance testing, security verification, and full production hardening are performed only during the final Hardening phase unless explicitly requested.

## Build

Before stopping:

```bash
./gradlew clean build
```

Update `docs/IMPLEMENTATION_STATUS.md` only if implementation changed.

---

## If Blocked

Search first.

Read only the required section.

Do not reload entire documents.

Resume from the last completed file after interruptions.