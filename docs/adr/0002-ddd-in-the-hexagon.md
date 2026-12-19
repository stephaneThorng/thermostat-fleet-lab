# ADR-0002 — DDD inside the hexagon: the aggregate returns its event, a violated rule throws a business exception

Status: proposed · Date: 2026-12-19

## Context
The brief asks for DDD (rich aggregates, value objects, events) placed in a hexagonal architecture (ADR-0001). The
conventions in `docs/conventions/` describe the hexagon but lean towards a "functional core": immutable objects
(PRAC-002), rules as pure functions returning their decision as a value (PRAC-013), expected business outcomes in the
return type rather than as exceptions (CONS-005). A DDD aggregate is instead a class with identity, which changes
state and refuses a forbidden transition. We also need to decide how events leave the aggregate to reach the outbox.
Without a written decision, an agent reading the conventions would turn the aggregates into pure functions.

## Options considered
**How the aggregate signals a refusal**
- **Business exception**: the most common DDD style; the nominal path stays linear. Risk: forgetting to handle a case.
- **Typed result** (`sealed`: accepted | refused): complies with CONS-005, but one result type per business method and
  a `switch` at every call.

**How the event leaves the aggregate**
- **The method returns the event** (`InstallationCompleted complete(...)`): explicit, nothing to forget.
- **The aggregate collects its events** in an internal list, drained by the use case (`pullEvents()`): useful when a
  method emits several events, but hidden state that one can forget to drain. The Spring variant
  (`AbstractAggregateRoot`, `@DomainEvents`) is excluded: no Spring in the domain.

## Decision
The aggregate returns its event; a violated rule throws a business exception from a `sealed` hierarchy.
- **Aggregate root** (`Installation`, `Device`): a plain class, with identity and life cycle, without setters. Each
  business method checks its rule, changes the state and **returns the event** it produces. Time comes in as a
  parameter (`Instant`, read from the `Clock` by the use case).

  ```java
  public InstallationCompleted complete(Instant completedAt) {
      if (status != InstallationStatus.SCHEDULED) {
          throw new InvalidStatusTransition(id, status, InstallationStatus.COMPLETED);
      }
      status = InstallationStatus.COMPLETED;
      return new InstallationCompleted(id, customerId, serialNumber, completedAt);
  }
  ```
- **Business exceptions**: one `sealed` hierarchy per context, without technical dependency, carrying the identifier
  concerned and the reason. Installation: `InstallationRuleViolation permits InvalidStatusTransition`. Fleet: debounce
  and offline device (names to be set with the Fleet context).
- **Value objects and events**: records, validated in the compact constructor. An invalid value received from outside
  (serial number, out-of-range setpoint) is rejected at the boundary while parsing (PRAC-015): malformed data, 400.
- **Use cases**: load the aggregate through its port, call the business method, save the aggregate and append the
  returned event to the outbox, in the same transaction. They decide nothing.
- **Inbound adapters**: a single `@RestControllerAdvice` per context translates business exceptions with an exhaustive
  `switch` over the `sealed` hierarchy, without `default`: `InvalidStatusTransition` and offline device → 409,
  debounce → 429, `@Version` conflict → 409. It logs each refusal at WARN with its reason and the identifier, and
  increments a counter per reason.

Reason: the rule stays in the aggregate, as DDD wants, and the nominal path stays linear. The `sealed` hierarchy keeps
the guarantee a typed result would give: the compiler rejects a `switch` that forgets a reason.

## Consequences
- Domain tests check the returned event, the aggregate state and the exception thrown, without Spring or test doubles.
- The reason for a setpoint refusal (debounce, offline, out of range) is logged and counted in one place: this is what
  the "VT-00001234" scenario asks for.
- If a method must one day emit several events, it returns a list; switching to internal collection would be a new
  ADR.
- Accepted deviations from the conventions, listed in `docs/DEVIATIONS.md`: PRAC-002 (mutable aggregate roots),
  PRAC-013 and CONS-005 (violated rule = business exception). CODE-003 still holds: a command returns its own result,
  the event.
