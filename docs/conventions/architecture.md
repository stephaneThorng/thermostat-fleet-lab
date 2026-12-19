# Architecture

What every repository respects, whatever its architecture. The architecture itself (hexagonal, layered, modular, or
the structure a legacy code base already has) is the repository's choice, declared in its `AGENTS.md` (ARCH-010).
`architectures/hexagonal.md` is the one these conventions describe in full; a repository that follows another
describes it in its `AGENTS.md`.

### ARCH-001 — Business rules depend on no framework and do no I/O; dependencies point towards them
**MUST.** The code that holds the business rules depends only on the language's standard library: no framework, no
database, no HTTP, no logging, no I/O. Technical code depends on the business code, never the reverse.
*Why:* business rules stay testable in milliseconds and survive any change of technology.
*Checked by:* the repository's dependency check if it has one (ARCH-006), review.

### ARCH-002 — Business decisions are pure rules with an injected clock
**MUST.** Any decision (is this allowed, how much, which one) is made by a business rule that receives everything it
needs as input, including the current time through an injected clock. Code that stores, loads, translates or
orchestrates does not decide. Interpreting external input (parsing, matching what a user typed to a known item) is
translation: it stays at the boundary (PRAC-015).
*Why:* a rule written once, in one place, tested without infrastructure.
*Checked by:* review.

### ARCH-003 — The business operation opens the transaction
**SHOULD.** When several writes must succeed or fail together, the business operation that needs them opens the
transaction and runs the writes inside it. The HTTP layer and the persistence code never open one on their own
initiative; code that must run inside it (a write that belongs with others, an outbox entry, ARCH-011) refuses to run
without one.
*Why:* the unit of consistency is a business decision, not a technical one.
*Checked by:* the repository's architecture test when it can express it (the operation's entry point carries the
transaction), review.

### ARCH-004 — External formats are their own types; business objects never cross a boundary as is
**SHOULD.** What goes out (HTTP response, message, LLM tool output) or comes in is a type of the boundary, mapped from
or to the business objects. A business object is never serialized directly.
*Why:* renaming a business field must not silently change a public contract or what a model reads.
*Checked by:* review.

### ARCH-005 — Objects are created and connected in one place
**MUST.** Objects are created and connected in one composition place (or by the repository's dependency injection
container). Business code receives its dependencies and never creates a technical component, reads the environment,
or looks up a global.
*Why:* one place shows the whole application; any dependency can be replaced in a test.
*Checked by:* review.

### ARCH-006 — Dependency rules are checked by the repository's tool when it has one
**SHOULD.** When the repository has a tool that checks dependencies (an architecture test, a dependency linter, a
module system), it enforces ARCH-001 and the rules of the declared architecture, and runs with the normal build.
Without one, these rules are checked in review; adding one is a separate change, decided by the repository.
*Why:* a boundary that is checked by a tool does not erode at the first deadline.
*Checked by:* build when the tool exists, review otherwise.

### ARCH-007 — Structural decisions are recorded as ADRs
**SHOULD.** A decision that shapes the code beyond one change (a new module, a framework, a persistence model, an
accepted deviation from these conventions) is recorded as an Architecture Decision Record in `docs/adr/`: context,
options considered, decision, consequences. An ADR is never edited after acceptance; a new ADR supersedes it.
*Why:* the next person, or agent, needs the why to avoid undoing a decision by accident.
*Checked by:* review.

### ARCH-008 — Public HTTP APIs are versioned, backward compatible within a version, with Problem Details errors
**SHOULD.** Public paths carry a major version (`/api/v1/...`). Within a version, changes are backward compatible: add
optional fields or endpoints, never remove, rename or change the meaning of one. Errors use the Problem Details format
(RFC 9457) with a stable `type` per kind of error, the framework's own errors (unreadable body, malformed path
parameter) included. The API description (OpenAPI) is generated from the code by default; it is written first, and
code generated from it, only when the contract is agreed with other teams before the code exists. Generation gives
interfaces and types, never the security or the logic.
*Why:* clients upgrade on their own schedule, and every error is handled the same way.
*Checked by:* review.

### ARCH-009 — An applied migration is never edited; breaking schema changes go expand, migrate, contract
**MUST.** A migration that has run in a shared environment is never edited: a new migration follows it. A change that
would break the running version (rename, drop, new required column) is split: expand (add the new form), migrate the
data and the code, then contract (remove the old form) in a later release.
*Why:* edited migrations break existing databases, and a single breaking step breaks the version still running.
*Checked by:* review (the migration tool refuses an edited migration whose checksum changed).

### ARCH-010 — The repository declares its architecture; an existing structure wins
**MUST.** `AGENTS.md` says which architecture the repository follows: `docs/conventions/architectures/hexagonal.md`,
or a short description of its own (layers or modules, what may depend on what, where each kind of code goes). In an
existing code base, new code follows the structure already there; moving to another architecture is an ADR
(ARCH-007), done piece by piece.
*Why:* an agent imitates what it is told is the model; without a declared architecture it invents one.
*Checked by:* review.

### ARCH-011 — An event for other modules or systems is stored in the business transaction, then relayed
**MUST.** An event that another module or system must receive after a write is stored in the same database, in the
same transaction as the write (a transactional outbox), then published by a relay that retries until the broker
accepts it. The business operation never publishes to a broker, calls another system or relies on an in-memory
after-commit listener to deliver it. Each stored event has a stable type name, independent of class names, and a
payload of its own format (ARCH-004); consumers accept the same event twice (PRAC-016).
*Why:* a write and a publish to two systems cannot be atomic: either the event is lost after the commit, or an event
goes out for a write that was rolled back. An outbox in another database brings the same double write back.
*Checked by:* a test that writing to the outbox outside a transaction fails, review.
