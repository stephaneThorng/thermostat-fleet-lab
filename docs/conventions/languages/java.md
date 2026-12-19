# Java

Concrete Java rules for repositories written in Java (21 or later). Each rule implements one or more rules of the
core; read the core first. Read this file before changing any Java code; `java-examples.md` shows them applied.

### JAVA-001 — Every class is `@NullMarked` (JSpecify); nullable values are `@Nullable`
**MUST.** Annotate every class (or package) with `@NullMarked` and every value that may be null with `@Nullable`.
When the repository has a null checker (NullAway or equivalent), it runs as a compile error on production code.
*Implements:* PRAC-001
*Why:* nullness is part of the type, and a checker can then prove it at compile time.
*Checked by:* build when the repository has a null checker, review otherwise.

```java
@NullMarked
public record Closure(LocalDate date, @Nullable String reason) {}
```

### JAVA-002 — `Optional` only as a return type; never a field, a parameter, or inside a collection
**SHOULD.** Return `Optional<T>` from a method that may find nothing. Use `@Nullable` for an optional field or
parameter. Never `Optional<List<T>>`: return an empty list.
*Implements:* PRAC-001
*Why:* `Optional` is designed for return values; elsewhere it adds allocation and noise.
*Checked by:* review.

```java
Optional<Order> findById(OrderId id);                    // do
void place(Optional<String> note);                       // don't: use @Nullable String note
```

### JAVA-003 — Records for value objects, commands, queries, results and DTOs; validation and defensive copies in the compact constructor
**SHOULD.** Model data carriers as records. Validate invariants and copy collections in the compact constructor.
*Implements:* PRAC-002, PRAC-004
*Why:* immutability, equality and validation in a few lines, with no setter to bypass.
*Checked by:* review.

```java
public record PlaceOrderCommand(CustomerId customerId, List<OrderLine> lines) {
    public PlaceOrderCommand {
        if (lines.isEmpty()) throw new IllegalArgumentException("an order needs at least one line");
        lines = List.copyOf(lines);
    }
}
```

### JAVA-004 — Closed outcomes are a `sealed interface` of records, consumed with `switch` pattern matching and no `default`
**SHOULD.** Model a closed set of outcomes as a `sealed interface` whose cases are records, and consume it with a
`switch` over the patterns, without a `default` branch.
*Implements:* PRAC-012, CONS-005
*Why:* the compiler forces every caller to handle a new case.
*Checked by:* build, review.

```java
sealed interface PlaceOrderResult {
    record Placed(OrderId id) implements PlaceOrderResult {}
    record Rejected(RejectionReason reason) implements PlaceOrderResult {}
}
return switch (result) {
    case Placed placed -> "Order " + placed.id().value();
    case Rejected rejected -> "Rejected: " + rejected.reason().code();
};
```

### JAVA-005 — Streams for transformations (`.toList()`); a plain loop only for early exit, backtracking or checked exceptions
**SHOULD.** Transform collections with streams ending in `.toList()` (unmodifiable). Keep a `for` loop for early exit
with side effects, recursive or backtracking algorithms, checked exceptions, or when it is clearly shorter.
*Implements:* PRAC-011
*Why:* a pipeline states the intent; the exceptions avoid contorted streams.
*Checked by:* review.

```java
List<String> codes = tables.stream().filter(Table::isActive).map(Table::number).toList();   // do
```

### JAVA-006 — `java.util.function` types and method references over anonymous classes and ad-hoc single-method interfaces
**SHOULD.** Pass behaviour as `Function`, `Supplier`, `Predicate`… and prefer method references (`Table::isActive`)
to lambdas that only forward a call. Declare a custom functional interface only when its name carries domain meaning.
*Implements:* PRAC-013
*Why:* standard functional types compose and need no explanation.
*Checked by:* review.

### JAVA-007 — Boolean names `isXxx`/`hasXxx`/`canXxx`, record components included (`boolean isActive`)
**SHOULD.** Name boolean fields, record components, parameters, variables and methods as predicates (`shouldXxx` for
a decision to take, as in CONS-007). A record component is named `isActive`, which gives the accessor `isActive()`.
*Implements:* CONS-007
*Why:* `table.isActive()` reads as a question; `table.active()` does not.
*Checked by:* review.

### JAVA-008 — Classes are `final` by default, dependencies are constructor-injected, no mutable static state
**SHOULD.** Declare classes `final` unless designed for extension. Receive dependencies through the constructor, stored
in `private final` fields. No mutable `static` field; `static final` constants only.
*Implements:* PRAC-002, ARCH-005
*Why:* explicit dependencies, no hidden shared state, no accidental subclassing.
*Checked by:* review.

### JAVA-009 — Time comes from an injected `java.time.Clock`; never `now()` without a clock
**MUST.** Inject a `java.time.Clock` and call `LocalDate.now(clock)`, `Instant.now(clock)`. Never `now()` without
argument, never `ZoneId.systemDefault()` in business code. Tests pass `Clock.fixed(...)`.
*Implements:* PRAC-003
*Why:* deterministic tests and a "today" that does not depend on the server.
*Checked by:* review.

### JAVA-010 — Formatting is done by a formatter in the build
**SHOULD.** Code is formatted by a formatter plugged into the build (Spotless with palantir-java-format or
google-java-format): `spotlessCheck` fails the build, `spotlessApply` fixes it. Formatting is never a review topic
and never a manual edit.
*Implements:* CONS-002, CONS-008
*Why:* a deterministic tool settles style; people and agents spend no attention on it.
*Checked by:* build.

### JAVA-011 — No Lombok
**SHOULD.** Records, constructors and the IDE replace Lombok; no annotation processor generates accessors or builders.
*Implements:* PRAC-002, CONS-002
*Why:* the code that runs is the code that is read, and records already remove the boilerplate.
*Checked by:* build (no such dependency), review.

### JAVA-012 — `var` only when the type is obvious on the same line
**SHOULD.** Use `var` when the right-hand side names the type (`var orders = new ArrayList<Order>()`); write the type
when it comes from a method call.
*Implements:* CODE-004
*Why:* the reader should never have to open another file to know a local variable's type.
*Checked by:* review.

### JAVA-013 — Never `Optional.get()`
**SHOULD.** Consume an `Optional` with `map`, `orElse`, `orElseGet`, `orElseThrow` or `ifPresent`; never `isPresent()`
followed by `get()`.
*Implements:* PRAC-001
*Why:* `get()` is a null dereference under another name.
*Checked by:* review (Error Prone flags some cases).

### JAVA-014 — Collections are unmodifiable
**SHOULD.** Create collections with `List.of`, `Map.of`, `.toList()`, and copy inputs with `List.copyOf`. Never expose a
mutable internal collection.
*Implements:* PRAC-002
*Why:* a caller cannot change an object's state behind its back.
*Checked by:* review.

### JAVA-015 — JaCoCo in the build; Sonar analysis when a server is available
**SHOULD.** The JaCoCo plugin produces a coverage report on `./gradlew build` (or `mvn verify`). When a SonarQube
server is available (the organization's, or a local container started with Docker), the Sonar scanner runs with that
report and the quality gate on new code must pass.
*Implements:* TEST-010
*Why:* coverage and static analysis are computed by tools, not estimated in review.
*Checked by:* build, quality gate.

## Default libraries

When the repository has no library yet for a concern, use these. An existing choice wins, and there is one library
per concern (CONS-002).

| Concern | Default | For |
|---|---|---|
| Null checking | Error Prone + NullAway (JSpecify mode) | JAVA-001 |
| Formatting | Spotless + palantir-java-format | JAVA-010 |
| Architecture test | ArchUnit | ARCH-006 |
| Integration tests | Testcontainers | TEST-002 |
| Coverage, static analysis | JaCoCo; SonarQube (organization server or local container) | TEST-010 |
| Vulnerability scan | OWASP Dependency-Check, run by the build | CONS-015 |
| Timeout, retry, circuit breaker, rate limiter | Resilience4j | OPER-001, LLMS-005 |
| In-process cache | Caffeine (`maximumSize` and `expireAfterWrite` always set) | OPER-002, OPER-003 |
| Structured logs, correlation | SLF4J with MDC, logstash-logback-encoder | OPER-004 |
