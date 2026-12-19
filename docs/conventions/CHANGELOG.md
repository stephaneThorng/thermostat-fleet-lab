# Changelog

## 0.8.0 — 2026-12-19

- OPER-004: an event stored for later publication (ARCH-011) keeps the trace context of the request that produced it,
  and the publisher sends it, so that the consumer continues the same trace; checked by a test. Without it, the
  outbox's relay publishes under its own trace and the consumer's logs no longer match the request's.

## 0.7.0 — 2026-12-19

Domain-driven design inside the hexagon, as an optional file. No identifier changes.

- New `architectures/ddd.md`, declared in `AGENTS.md` on top of `hexagonal.md`: DOMN-001 (MUST, bounded contexts never
  import each other), DOMN-002 (MUST, the aggregate root changes only through business methods; `place` and
  `restore` factories), DOMN-003 (a business method returns its event), DOMN-004 (a refusal is an exception of one
  closed hierarchy per context, mapped exhaustively), DOMN-005 (one aggregate per transaction, optimistic version).
- PRAC-002, PRAC-013 and CONS-005 name their exception under `ddd.md`: aggregate roots are mutable, an aggregate's
  decision is its method, its refusal is thrown. Decisions computed from data stay pure functions.
- PRAC-010: a use case interface stays even with one implementation: it is the boundary of HEXA-002.
- New EX-11 in both examples files (`Order.cancel` returns `OrderCancelled` or throws `OrderNotCancellable`), with
  its compiled code and tests; `OrderStatus` gains `CANCELLED`.
- `templates/AGENTS.md` mentions `ddd.md` in the *Architecture* section.

## 0.6.0 — 2026-12-19

Lessons from a modular monolith with an outbox (Spring Boot, MariaDB, RabbitMQ). No identifier changes.

- New ARCH-011 (MUST): an event for other modules or systems goes through a transactional outbox in the same database
  as the write, then a relay; never a direct publish or an in-memory after-commit listener.
- ARCH-003: code that must run inside the transaction refuses to run without one; checked by the architecture test
  when it can express it.
- ARCH-008: the framework's own errors are Problem Details too; the OpenAPI description is generated from the code
  by default, written first only for a contract agreed with other teams.
- PRAC-004: the entry point rejects malformed input by parsing it into business types; a format is written once, in
  the business type, not repeated in annotations.
- PRAC-007: a request refused because of the caller is never logged as ERROR.
- OPER-004: a log entry about a business object carries its identifier under a stable key (`order.id`).
- CONS-013: one language for code, comments, logs and documentation (English by default); the glossary maps business
  terms in another language to their names in the code. `templates/GLOSSARY.md` says so.

## 0.5.1 — 2026-12-15

- `architectures/hexagonal.md`: an example layout of one feature, each folder with the rule it follows.

## 0.5.0 — 2026-12-14

The core assumes no language and no architecture, and no rule requires installing a tool. Structural change: update
the references in `AGENTS.md` and `docs/DEVIATIONS.md` with the mapping below.

| Before | After | | Before | After |
|---|---|---|---|---|
| ARCH-001 | HEXA-001 | | CONS-001 | HEXA-004 |
| ARCH-002 | ARCH-001 | | CONS-002 | HEXA-005 |
| ARCH-003 | HEXA-002 | | CONS-003 to CONS-017 | CONS-001 to CONS-015 (number minus 2) |
| ARCH-004 | HEXA-003 | | ARCH-005 to ARCH-012 | ARCH-002 to ARCH-009 (number minus 3) |
| | | | (new) | ARCH-010 |

- Hexagonal architecture moves to the optional `architectures/hexagonal.md`, chosen in `AGENTS.md` (HEXA-001 to
  HEXA-005: layers, dependencies between adapters, names by role).
- New ARCH-010: the repository declares its architecture in `AGENTS.md`; an existing structure wins.
- Reworded without hexagon terms, same meaning: ARCH-001 to ARCH-005, PRAC-004, PRAC-009, PRAC-010, PRAC-014,
  TEST-001, TEST-008, TEST-010, LLMS-001, LLMS-004, OPER-001, OPER-003, CONS-001, CONS-004, CONS-006. ARCH-006
  becomes SHOULD: dependency rules are checked by the repository's tool when it has one.
- No language syntax in the core: the code examples of CODE-001 and PRAC-006 are neutral.
- New *Tools* section in `README.md`: a tool named by *Checked by* is used when the repository has it, otherwise the
  rule is checked in review. JAVA-001 and TSCR-001 keep their MUST on the code, not on the checker.
- `templates/AGENTS.md`: new *Architecture* section.
- New HEXA-006: each data type lives where its purpose says (domain rule, use case contract, `application/model`
  for what a use case and a port share, adapter format). The examples move `OrderSummary` and `NewOrder` from
  `domain` to `application/model`.
- PRAC-013 is concrete: a decision returned as a value, small named conditions, validations that report every
  failure, no functional programming library by default.

## 0.4.0 — 2026-12-14

- New `languages/typescript.md` (TSCR-001 to TSCR-016, three of them MUST: strict compiler without `any`, every
  promise awaited or returned, time from an injected clock with `Temporal`) and its default libraries.
- New `languages/typescript-examples.md`: EX-01 to EX-10 with the same building blocks as Java, quoting code that
  passes its check (`examples/typescript` in the conventions source repository).
- README: the MUST count covers the core only (24 rules), plus the rules of the language file in use.

## 0.3.2 — 2026-12-14

- README *Install and update*: the source repository's `scripts/sync.py` installs and updates `docs/conventions/`;
  the installed copy is never edited in place, adaptations go to `docs/DEVIATIONS.md` or `AGENTS.md`.

## 0.3.1 — 2026-12-14

- `languages/java-examples.md` quotes code that compiles and passes its tests (`examples/java` in the conventions
  source repository). Fixes on the way: the accepted decision carries the delivery date; the command refuses two
  lines for one product; the stock lock also reads the closed days, and locks rows in a fixed order; rejections and
  invalid input answer in the Problem Details format (ARCH-011) through one error mapping; request fields are
  nullable and checked by `toCommand`, unknown fields are dropped; the composition root sets the tool error handler.

## 0.3.0 — 2026-12-14

- MUST now means non-negotiable: 26 rules stay MUST (24 in the core, JAVA-001 and JAVA-009), the other 63 become
  SHOULD. README *Deviating from a rule* says what each strength needs to deviate: an ADR for a MUST, a line in
  `docs/DEVIATIONS.md` ("not applicable" or the value used instead) for a SHOULD.
- Thresholds are defaults a repository overrides in `AGENTS.md` (CODE-004 function length, TEST-010 coverage).
- `AGENTS.md` template: a trivial change needs only `AGENTS.md`; the mandatory reading applies to new building blocks
  and behavior changes.
- `DEVIATIONS.md` template: sections *Rules adapted for this repository*, *To fix first*, *Other gaps*; read only the
  lines about the files you change.
- README *Evolving the conventions*: what triggers a new rule, versioning (patch, minor, major), real-task checks
  before a release.
- Without a CI, checks run locally: TEST-010 and JAVA-015 accept a local SonarQube server; CONS-017 runs the
  vulnerability scan in the build. *Definition of done*: a gap noticed outside the task is reported in the final
  answer, not fixed.
- TEST-007: a test skipped for lack of environment has not passed. ARCH-005: interpreting external input stays in
  the adapter. Inbound adapter tests go through the model framework's executor for tools.

## 0.2.0 — 2026-12-13

- The conventions are project norms only: every reference to personal skills is removed; process expectations are
  stated on the result (TEST-005 test-first, CONS-010 the diff contains only what the task requires).
- New rules: ARCH-010 (ADRs), CONS-011 to CONS-015 (third occurrence, migrate then delete, comments, change size,
  glossary), PRAC-015 to PRAC-017 (illegal states, idempotence, root cause), TEST-008 and TEST-009 (behavior through
  public interfaces, proof on the real artifact), JAVA-010 (formatter in the build).
- Changed: CONS-005, CONS-009 and JAVA-007 (`shouldXxx`), PRAC-008, PRAC-010 (a test fake counts as a second
  implementation), ARCH-002, ARCH-004 and PRAC-012 (*Checked by* states what tools really check), ARCH-009 (naming
  rules), CONS-002 (read outputs `<Concept>Summary`), CONS-003 and the consistency intro (order of what to follow:
  conventions, examples, existing code), PRAC-014 (what a capability is).
- New core files: `code-design.md` (CODE-001 to CODE-007: composition over inheritance, flag parameters,
  command-query separation, short functions, magic values, money, exceptions) and `operations.md` (OPER-001 to
  OPER-004: timeouts and retries, bounded memory, caches, structured logs). Optional `llm.md` (LLMS-001 to LLMS-006).
- More new rules: ARCH-011 (versioned HTTP APIs, Problem Details), ARCH-012 (migrations), CONS-016 (commits),
  CONS-017 (pinned and scanned dependencies), PRAC-018 (parameterized queries, least privilege), TEST-010 (coverage
  and static analysis), JAVA-011 to JAVA-015 (Lombok, `var`, `Optional.get`, unmodifiable collections, JaCoCo and
  Sonar), and a *Default libraries* table in `languages/java.md`.
- New: `languages/java-examples.md` (EX-01 to EX-10); templates `DEVIATIONS.md`, `GLOSSARY.md`, `ADR.md`;
  `templates/CLAUDE.md` renamed `CLAUDE.md.template`; README section *Evolving the conventions*.
- `AGENTS.md` template: *How to work* replaced by *Definition of done*; deviations move to `docs/DEVIATIONS.md`;
  *Commands* gives a validation ladder.

## 0.1.0 — 2026-12-13

Initial core: 40 rules (ARCH-001…009, CONS-001…010, PRAC-001…014, TEST-001…007) and Java rules (JAVA-001…009).
