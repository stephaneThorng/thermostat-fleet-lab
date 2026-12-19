# Testing

Read before writing a test.

| Code | Kind of test | Test doubles allowed |
|---|---|---|
| Business rules | Unit test, plain inputs and outputs | None (fixed clock only) |
| Business operations (orchestration) | Unit test | Hand-written fakes of the outside systems' interfaces |
| Entry points (HTTP, consumers, tools) | Test through the entry point (real HTTP call; tool call through the model library) | Hand-written fake of the business operation |
| Code that reaches an outside system | Integration test against the real technology (database in a container) | None |
| Whole repository | The dependency check, if the repository has one (ARCH-006) | Not applicable |

### TEST-001 — Business rules: unit tests without mocks. Outside systems: hand-written fakes
**SHOULD.** Tests of business rules use real objects only. Tests of a business operation replace the outside systems
it reaches with small hand-written fakes of their interfaces (an in-memory repository, a recording gateway), not a
mocking library.
*Why:* fakes test behaviour, not call sequences, and survive refactoring.
*Checked by:* review.

### TEST-002 — Persistence against a real database; HTTP through a real call
**SHOULD.** A repository is tested against the same database engine as production, started for the test. An HTTP
route is tested by sending a real request to the running application.
*Why:* query syntax, constraints and serialization only fail for real.
*Checked by:* review.

### TEST-003 — One architecture test (see ARCH-006)
**SHOULD.** The repository contains the architecture test of ARCH-006 and it runs with the build.
*Why:* it is the only test that protects the structure itself.
*Checked by:* build.

### TEST-004 — One concurrency test per critical invariant
**SHOULD.** Each invariant protected under PRAC-008 has a test that runs two competing operations at the same time
and asserts that only one wins.
*Why:* a lock that is never exercised is a lock you hope works.
*Checked by:* review.

### TEST-005 — Test first for any behavior change; one test per behavior, named after it
**MUST.** Every behavior change arrives with its tests, written before the code: one failing test, the minimal code
to pass it, then the next behavior. A bug fix starts with a test that reproduces the bug. Each test checks one
behavior and its name states it (`shouldRejectOrderWhenStockIsEmpty`, not `testPlaceOrder2`).
*Why:* a test seen failing proves it tests something; its name is the specification.
*Checked by:* review.

### TEST-006 — Tests are deterministic: fixed clock, no external network, no sleep
**SHOULD.** Tests use a fixed clock, no third-party network service, no sleep-based waiting, and no dependency on
execution order or on the machine's time zone or locale.
*Why:* a flaky test is ignored, and an ignored test protects nothing.
*Checked by:* review.

### TEST-007 — Done means the repo's build command is green, architecture test included
**MUST.** A task is done only when the repository's full build command (see `AGENTS.md`, *Commands*) passes:
compilation, static checks, all tests, architecture test included. Faster commands are for iterating, not for
declaring done. A test skipped because its environment is missing (no container, no key) has not passed: report it.
*Why:* "it works on the part I touched" is not evidence.
*Checked by:* build.

### TEST-008 — Tests verify behavior through public interfaces
**SHOULD.** Test through the public entry point of the unit (business operation, rule, entry point), never private
methods or internal call sequences. A test keeps passing when only the internals change. Sanity check: invert one
condition in the code under test; at least one test must fail. A test that would pass if every method returned nothing
is rewritten or deleted.
*Why:* tests coupled to the implementation break on every refactoring and miss real regressions.
*Checked by:* review.

### TEST-009 — Prove it works on the real artifact
**SHOULD.** "It compiles" and "the unit tests pass" are not proof for a change visible from outside. Exercise the real
artifact the change affects (run the application and call the endpoint, run the migration on a real database, send
the real message) and say what was run and what it returned.
*Why:* the integration is where the remaining bugs are.
*Checked by:* review.

### TEST-010 — Coverage is measured and static analysis runs where available
**SHOULD.** The build produces a coverage report. When a code quality server is available (such as SonarQube: the
organization's, or one started locally), the analysis is sent to it and its quality gate on new code must pass.
Coverage of new business code is expected at about 80 % of lines by default (a repository sets its own
in `AGENTS.md`); it is a signal read in review, never a reason to write a test that checks nothing (TEST-008).
*Why:* untested new code shows up before review, not in production.
*Checked by:* build, quality gate where available, review.
