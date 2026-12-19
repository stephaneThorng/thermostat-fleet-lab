# TypeScript

Concrete TypeScript rules for repositories written in TypeScript on Node.js (26 or later). Each rule implements one
or more rules of the core; read the core first. Read this file before changing any TypeScript code;
`typescript-examples.md` shows them applied, with the same building blocks and numbers as the other languages.

### TSCR-001 — The compiler is strict and `any` is forbidden
**MUST.** `tsconfig.json` sets `strict`, `noUncheckedIndexedAccess` and `exactOptionalPropertyTypes`. No `any`:
unknown data is `unknown` until a schema parses it (TSCR-006). When the repository runs typescript-eslint, its
`strictTypeChecked` rules make `any` and its unsafe uses fail the check.
*Implements:* PRAC-001, PRAC-015
*Why:* the types are the null checker and the first test; `any` switches both off without a trace.
*Checked by:* build (`tsc --noEmit`; `eslint .` when the repository has it), review.

### TSCR-002 — Absence is `undefined`; a lookup returns `T | undefined`, never `null`
**SHOULD.** Use `undefined` for an absent value and an optional field (`detail?: string`). Use `null` only where an
external format requires it, and convert it at the boundary.
*Implements:* PRAC-001
*Why:* one kind of absence, which optional fields, `?.` and `??` already speak.
*Checked by:* review.

```ts
find(customerId: CustomerId, orderId: OrderId): Promise<OrderSummary | undefined>;
```

### TSCR-003 — Identifiers are branded types, created only by their parse functions
**SHOULD.** An identifier is `Brand<string, 'OrderId'>`, produced by `parseOrderId` (trusted input, throws),
`tryParseOrderId` (untrusted input, returns `undefined`) or `newOrderId`. A cast to a brand appears only there.
*Implements:* CONS-004, PRAC-015
*Why:* an `OrderId` cannot be passed where a `CustomerId` is expected, and every value went through validation.
*Checked by:* build, review (casts).

### TSCR-004 — Data is `readonly`; a value with behavior or private state is a class with `#private` fields
**SHOULD.** Commands, queries, results, DTOs and payloads are interfaces or types whose properties and arrays are
`readonly`. A value that guards state behind methods (`StockSnapshot`) is a class with `readonly #fields`, and copies
the collections it receives.
*Implements:* PRAC-002
*Why:* nothing changes an object behind its owner's back, and the compiler says so.
*Checked by:* build, review.

### TSCR-005 — Closed outcomes are discriminated unions on `kind`, consumed by a `switch` without `default`
**SHOULD.** Model a closed set of outcomes as a union of object types with a literal `kind`, and consume it with a
`switch (result.kind)` that has one `case` per member and no `default`.
*Implements:* PRAC-012, CONS-005
*Why:* adding a member breaks every `switch` that does not handle it.
*Checked by:* build (`@typescript-eslint/switch-exhaustiveness-check` with `allowDefaultCaseForExhaustiveSwitch:
false`).

```ts
type PlaceOrderResult =
  | { readonly kind: 'placed'; readonly orderId: OrderId }
  | { readonly kind: 'rejected'; readonly reason: RejectionReason };
```

### TSCR-006 — External data is parsed by a schema at the boundary; unknown fields are dropped
**SHOULD.** A request body, a message, a configuration file or a third-party response is `unknown` until a schema
(zod) parses it, in the adapter. The schema strips unknown fields; the parsed value is then mapped to domain types.
*Implements:* PRAC-004, PRAC-015, ARCH-004
*Why:* past the boundary every value has the type it claims, and a forged field is never read.
*Checked by:* review.

### TSCR-007 — Every promise is awaited or returned
**MUST.** A call that returns a promise is awaited, returned, or passed to a function that handles its rejection.
Independent work runs with `Promise.all`; sequential `await` in a loop only when the order matters (one connection).
*Implements:* CODE-007
*Why:* a floating promise loses its error and outlives its transaction.
*Checked by:* build (`@typescript-eslint/no-floating-promises`, `no-misused-promises`).

### TSCR-008 — Time comes from an injected `Clock`; dates are `Temporal`, never `Date`
**MUST.** Inject a `Clock` (`now(): Temporal.Instant` and the time zone that defines "today"). `Temporal.Now`,
`Date.now()` and `new Date()` appear only in the clock's own module. Calendar dates are `Temporal.PlainDate`; the
database driver returns a date column as text, never as a `Date` at midnight in the server's time zone.
*Implements:* PRAC-003
*Why:* deterministic tests, and a "today" that depends on the shop, not on the server.
*Checked by:* build (`no-restricted-properties`, `no-restricted-syntax`).

### TSCR-009 — Errors are `Error` subclasses with a `name`; a rethrown error keeps its `cause`
**SHOULD.** Throw only instances of `Error` subclasses that set `name`; an expected outcome is a result (TSCR-005),
never thrown. An error that replaces another passes it as `{ cause }`.
*Implements:* CONS-005, CODE-007
*Why:* the error mapping recognizes errors by class, and the log keeps the original stack.
*Checked by:* build (`only-throw-error`, `preserve-caught-error`), review.

### TSCR-010 — Components are classes with constructor injection; no mutable module state
**SHOULD.** Services and adapters are classes that receive their dependencies in the constructor and keep them in
`readonly #private` fields. A module holds no mutable variable or collection: per-request data lives on the request
(framework decorators) or in `AsyncLocalStorage`, per-application data in an object built by the composition root.
*Implements:* ARCH-005, PRAC-002
*Why:* explicit dependencies, nothing shared by accident between requests or tests.
*Checked by:* review.

### TSCR-011 — Erasable syntax only: no `enum`, no `namespace`, no parameter properties
**SHOULD.** `erasableSyntaxOnly` is on. A closed set of values is a union of string literals; a constructor assigns
its fields explicitly.
*Implements:* CONS-002
*Why:* the code is JavaScript plus types, which Node can run by stripping the types.
*Checked by:* build.

### TSCR-012 — ES modules, named exports, `import type` for types
**SHOULD.** `"type": "module"`, `verbatimModuleSyntax`, relative imports with their `.js` extension. Export by name;
no default export (except where a tool requires one, as configuration files), no barrel file re-exporting a folder.
*Implements:* CONS-002
*Why:* one import style, a name that is the same everywhere, and imports that show the real dependency.
*Checked by:* build (`verbatimModuleSyntax`, `consistent-type-imports`), review (default exports, barrels).

### TSCR-013 — Formatting and lint run in one check script
**SHOULD.** Prettier formats the code; `npm run check` runs the compiler, the lint, `prettier --check` and the
tests, and is the command that declares a change done.
*Implements:* CONS-002, CONS-008, TEST-007
*Why:* one command settles style and correctness; nobody reviews formatting.
*Checked by:* build.

### TSCR-014 — Exact versions, a committed lockfile, install scripts reviewed
**SHOULD.** Dependencies are saved with exact versions (`--save-exact`), `package-lock.json` is committed, and an
install script runs only after it has been reviewed and approved (npm blocks them by default).
*Implements:* CONS-015
*Why:* the same code installs everywhere, and a dependency cannot run code at install time unseen.
*Checked by:* review, `npm audit`.

### TSCR-015 — The architecture test applies its rules, and was seen failing once
**SHOULD.** The architecture test runs dependency-cruiser from the test suite with `validate: true` (without it the
rules are not applied and the test always passes). When it is written, one forbidden import is added to see it fail.
*Implements:* ARCH-006, TEST-003, TEST-005
*Why:* a test that cannot fail checks nothing.
*Checked by:* build.

### TSCR-016 — Coverage with Vitest; Sonar analysis when a server is available
**SHOULD.** Vitest's coverage (v8 provider) produces a report on `npm run check`. When a SonarQube server is
available (the organization's, or a local container), the scanner runs with that report and the quality gate on new
code must pass.
*Implements:* TEST-010
*Why:* coverage and static analysis are computed by tools, not estimated in review.
*Checked by:* build, quality gate.

## Default libraries

When the repository has no library yet for a concern, use these. An existing choice wins, and there is one library
per concern (CONS-002).

| Concern | Default | For |
|---|---|---|
| Type checking, lint | TypeScript strict; ESLint + typescript-eslint `strictTypeChecked` (TypeScript 6 until typescript-eslint supports 7) | TSCR-001 |
| Formatting | Prettier | TSCR-013 |
| Schemas at the boundary | zod | TSCR-006 |
| Dates | `Temporal`, built into Node 26 | TSCR-008 |
| Tests, coverage | Vitest, `@vitest/coverage-v8`; SonarQube (organization server or local container) | TEST-001, TEST-010 |
| Integration tests | Testcontainers | TEST-002 |
| Architecture test | dependency-cruiser, run from the test suite | ARCH-006 |
| Vulnerability scan | `npm audit` | CONS-015 |
| Timeout, retry, circuit breaker | cockatiel | OPER-001, LLMS-005 |
| In-process cache | lru-cache (`max` and `ttl` always set) | OPER-002, OPER-003 |
| Structured logs, correlation | pino (the logger of Fastify), with `AsyncLocalStorage` for the correlation id | OPER-004 |
