# Good practices

How the code itself is written, whatever the layer. Read before touching external input, time, errors or
configuration.

### PRAC-001 — Absence is explicit (null-safety or equivalent)
**MUST.** Every value is non-null by default. A value that may be absent says so in its type or annotation, and the
compiler or a checker enforces it. A method that may find nothing returns an explicit "maybe" type.
*Why:* the most common runtime crash becomes a compile error.
*Checked by:* build.

### PRAC-002 — Immutable by default
**SHOULD.** Data objects are immutable: fields set once in the constructor, collections copied defensively, no
setters. Mutation stays local to a function. The roots of aggregates are the exception under `architectures/ddd.md`
(DOMN-002).
*Why:* immutable objects can be shared, cached and reasoned about without tracking who changed them.
*Checked by:* review.

### PRAC-003 — Time comes from an injected clock; time zones are explicit
**MUST.** Code never asks the system for "now": it receives a clock. Any date computed from an instant names its time
zone (the business's, not the server's default).
*Why:* tests control time, and a server in another zone does not move "today".
*Checked by:* review.

### PRAC-004 — Validate at the boundaries; business types guard their invariants
**MUST.** Entry points (HTTP routes, consumers, tools) reject malformed input (format, required fields) by parsing
it into business types (PRAC-015). Business types check their own invariants when they are created, so an invalid
value cannot exist. A format is written once, in the business type: the entry point checks presence and shape, and
does not repeat the format (pattern, length) in its own annotations (CONS-003).
*Why:* validation happens once, and everything past the boundary can trust its inputs.
*Checked by:* review.

### PRAC-005 — No secret in code, logs or tests
**MUST.** Secrets (keys, passwords, tokens) come from configuration at runtime. They never appear in source, test
fixtures, logs, error messages or default values.
*Why:* a repository and its logs are copied far more widely than anyone plans.
*Checked by:* review.

### PRAC-006 — Identity comes from a server-side authenticated context, never from untrusted input (LLM output included)
**MUST.** Who the user is and which tenant they act for comes from an authenticated context established by the
server (session, verified token, signed webhook). It is never read from a request field the client controls, nor
from a parameter filled by a language model.
*Why:* anything a user or a prompt can write, an attacker can forge.
*Checked by:* review.

```
tool cancelOrder(userId, orderId)                  ✘  the model can be talked into any userId
tool cancelOrder(orderId)  + userId from context   ✔  the server binds the caller's identity
```

### PRAC-007 — Logs carry no personal data; levels are consistent
**MUST.** Log identifiers, not personal data (names, phone numbers, message contents) or secrets. ERROR means
someone must act, WARN means an expected failure worth watching, INFO means a business event, DEBUG is for diagnosis.
A request refused because of the caller (invalid input, unknown resource, business rule) is never ERROR.
*Why:* logs are kept long and read by many; levels drive alerting.
*Checked by:* review.

### PRAC-008 — Concurrent invariants are protected by the database and tested
**MUST.** An invariant that concurrent requests could break (no double booking, unique reference, stock never
negative) is protected by a database lock or constraint, inside the transaction, and covered by a concurrency test.
*Why:* a check-then-write in application memory always loses a race eventually.
*Checked by:* review (the test itself is TEST-004).

### PRAC-009 — A cache wraps the interface it caches
**SHOULD.** Cache by wrapping the interface of the code that reaches an outside system in another implementation of
the same interface, wired in the composition place (ARCH-005). Never cache inside an entry point or business code.
*Why:* caching stays optional, testable and invisible to the business code.
*Checked by:* review.

### PRAC-010 — No dead code, no unused abstraction
**SHOULD.** Delete code that is not called, state that is never read and parameters that are ignored. Do not write
code "for later". An interface needs two implementations to be a real seam; for an interface to an outside system, the
hand-written fake used by the tests counts as the second one, so such interfaces stay. A use case interface stays
too: it is the boundary inbound adapters depend on (HEXA-002), and their tests fake it.
*Why:* unused code misleads readers and tools into imitating it.
*Checked by:* review.

### PRAC-011 — Declarative over imperative: transformation pipelines over loops with mutable accumulators
**SHOULD.** Transform collections with map, filter and reduce pipelines rather than loops that fill a mutable
accumulator. A plain loop stays acceptable for early exit with side effects, backtracking, or when it is clearly
shorter.
*Why:* a pipeline states what is computed; a loop makes the reader execute it.
*Checked by:* review.

### PRAC-012 — Closed sets of outcomes are closed hierarchies, handled exhaustively without a default branch
**SHOULD.** When a value can be one of a known set of cases (accepted or rejected, created or duplicate), model it as a
closed hierarchy and handle it with an exhaustive match that has no default branch.
*Why:* adding a case breaks the build at every place that must handle it.
*Checked by:* build (exhaustiveness, where the language checks it), review (no default branch).

### PRAC-013 — Business rules are pure functions that return their decision as a value
**SHOULD.** A functional core inside an imperative shell: business rules take their inputs as parameters and return
a result, without side effects, hidden state or I/O; the code around them does the I/O. In practice:
- A decision is a value (accepted with its dates, rejected with its reason), never an action taken or an exception.
- A business condition is a small named function (`isClosedOn`, `hasAtLeast`), composed with others rather than
  nested in a long `if` chain.
- A validation that can fail for several reasons returns all of them, not only the first.
- The language's own features are enough (closed types, exhaustive matching, immutable values, pipelines); a
  functional programming library is a dependency like any other (CONS-002).
Under `architectures/ddd.md`, a decision that changes an aggregate is its business method instead (DOMN-003); a
decision computed from data stays a pure function.
*Why:* pure functions are trivial to test and safe to reuse, and a decision returned as a value can be tested
without any infrastructure.
*Checked by:* review.

### PRAC-014 — SOLID, made concrete
**SHOULD.** Whatever the architecture, SOLID means:
- **S**: one reason to change per unit (one business operation orchestrated; one aggregate persisted).
- **O**: extend by adding a new implementation or a new result case, not by editing a growing `if` chain.
- **L**: every implementation of an interface honours the contract documented on the interface.
- **I**: one interface per capability (the operations on one business concept, such as ordering or menus), never
  one interface for the whole application.
- **D**: business code depends on interfaces it owns; the code that reaches outside systems implements them.
*Why:* these are the properties that keep the code cheap to change.
*Checked by:* review, the repository's dependency check for D (ARCH-006).

### PRAC-015 — Make illegal states unrepresentable; parse external data at the boundary
**SHOULD.** Design types so that an invalid combination cannot be built: a closed hierarchy instead of a status field
plus optional fields, a value object instead of a raw string, a non-empty collection type when empty is invalid.
External data (request, file, message, model output) is parsed once at the boundary into these types; past the
boundary, code never re-checks it.
*Why:* a state that cannot be represented needs no test, no check and no bug fix.
*Checked by:* review.

### PRAC-016 — Operations are idempotent
**MUST.** An operation that may be retried (HTTP call, message, tool call by a model, job) converges to the same
result when run twice or after a partial run: use an idempotency key or a natural unique key, and make "already
done" an expected result, not an error.
*Why:* networks, queues and language models all retry.
*Checked by:* review.

### PRAC-017 — Fix the root cause, not the symptom
**SHOULD.** Trace a failure back to the first place the system went wrong and fix it there, with a test that
reproduces it. Do not silence it downstream: no extra null check, catch-and-ignore or retry added only to make the
symptom disappear.
*Why:* a silenced bug comes back elsewhere, harder to find.
*Checked by:* review.

### PRAC-018 — Queries are parameterized; the application runs with the least privilege
**MUST.** Values are passed to databases, shells and URLs as parameters or through a builder that encodes them,
never concatenated into the command. The application's accounts can do only what it needs at runtime: no
administrator rights, and schema changes run with a separate account when the platform allows.
*Why:* injection is still the most exploited flaw, and a stolen account can only do what it was allowed.
*Checked by:* review.
