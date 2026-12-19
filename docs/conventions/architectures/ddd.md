# Domain-driven design in the hexagon

Optional: a repository follows this file when its `AGENTS.md` says so (ARCH-010), on top of `hexagonal.md`. It fits a
domain with lifecycles (an order is placed, then shipped or cancelled) and several bounded contexts that react to
each other's events. A domain made of decisions computed from data needs only `hexagonal.md`. The core and HEXA rules
still apply, except where a rule below says it replaces one.

```
context A                                                  context B
  inbound adapter → use case   (one transaction)             consumer → use case → aggregate
                     ├─ aggregate.cancel(now) → event              ▲
                     ├─ repository.save(aggregate)                 │
                     └─ outbox.append(event)                       │
                                  └──── relay → broker ────────────┘   (ARCH-011)
```

In these terms: aggregates, value objects, domain events and their closed exception live in `domain`; the use case
loads one aggregate, calls one business method, saves it and appends the returned event to the outbox, inside one
transaction (ARCH-003); a pure rule computed from data stays a `Policy` (PRAC-013). The examples files show the
aggregate as EX-11.

### DOMN-001 — Bounded contexts are modules that never import each other
**MUST.** Each bounded context is one hexagon (HEXA-001 per context rather than per feature) with its own glossary
terms. A context never imports another's code: it learns what happened from events (ARCH-011) or asks through an
explicit API. Code shared between contexts is technical only (outbox, relay, configuration).
*Why:* a context can change its model without breaking the others, which see only its events.
*Checked by:* architecture test, review.

### DOMN-002 — An aggregate root guards its invariants and changes only through business methods
**MUST.** The root of an aggregate is a class with an identity and private state, and no setter. A factory named
after the business act creates it with its creation rules (`place`); a separate factory rebuilds a stored one
without applying them again (`restore`). Value objects inside it stay immutable (PRAC-002); the root is the exception.
*Why:* the only way to change the state is through a method that checks the rule.
*Checked by:* review.

### DOMN-003 — A business method checks its rule, changes the state and returns its event
**SHOULD.** A method that changes an aggregate (`cancel`, `complete`) receives what it needs as parameters, the
current time included (ARCH-002), checks its rule, changes the state, and returns the domain event it produces. The
use case stores the aggregate and appends that event to the outbox in the same transaction. Replaces PRAC-013 for
aggregate methods.
*Why:* the rule, the state change and the fact it produced live in one place, tested without infrastructure.
*Checked by:* review.

### DOMN-004 — A violated rule throws an exception from one closed hierarchy per context
**SHOULD.** When a business method refuses (wrong status, limit reached), it throws an exception from a closed
hierarchy owned by the context's domain (a sealed class, a union of error classes), carrying the identifiers and
values that explain the refusal. Each inbound boundary maps the whole hierarchy in one place, with an exhaustive
match and no default branch (PRAC-012). "Not found" belongs to the use case, not to the domain. Replaces the typed
result of CONS-005 for aggregate methods.
*Why:* the method keeps returning its event, and adding a new refusal breaks the build where it must be mapped.
*Checked by:* build (exhaustiveness, where the language checks it), review.

### DOMN-005 — One aggregate per transaction; other aggregates by identifier and events
**SHOULD.** A transaction changes one aggregate. An aggregate refers to another by its identifier, never by holding
it; a change that must follow in another aggregate or context follows the event. Each root has one repository port
that loads and saves it whole, with an optimistic version so that a concurrent change is refused rather than lost
(PRAC-008).
*Why:* small transactions do not lock each other, and each aggregate stays consistent on its own.
*Checked by:* review, a concurrency test (TEST-004).
