# Consistency

The code base should read as if one person wrote it. What to follow, in this order: these conventions, then the
language's examples file, then the existing code for whatever the first two do not cover. Personal taste comes last,
and a gap listed in the repository's `docs/DEVIATIONS.md` is never a model. Naming by architectural role (use cases,
ports, adapters) is in `architectures/hexagonal.md` (HEXA-004, HEXA-005), for the repositories that follow it.

### CONS-001 — Find the existing equivalent and imitate it before writing
**SHOULD.** Before creating anything, check whether an existing function, operation or component already does it or can
be extended. Before creating a class, look at the language's examples file and at the closest existing class of the same
kind, and follow their structure, naming, error handling and tests. Where they disagree, the examples file wins unless
the existing class follows a repository-specific rule written in `AGENTS.md`. Never imitate a listed deviation.
*Why:* consistency comes from imitation; every unjustified variant is one more pattern to learn.
*Checked by:* review.

### CONS-002 — One way per concern; a new dependency is justified
**SHOULD.** Use the mechanism the repository already uses for a concern (serialization, logging, validation, HTTP
client, testing). Do not add a second library for the same need. A new dependency is justified in the change:
what it solves, why the existing ones do not.
*Why:* two ways of doing the same thing double the reading and the maintenance; every dependency is a liability.
*Checked by:* review.

### CONS-003 — Each piece of logic lives in one place
**SHOULD.** A rule, a conversion or a fallback (translation lookup, identifier parsing, money formatting, caching) has
one owner and is reused from there. Duplicated business logic is extracted following CONS-009.
*Why:* duplicated logic drifts; the next fix lands in one copy only.
*Checked by:* review.

### CONS-004 — Identifiers are value objects, used the same way everywhere
**SHOULD.** An identifier (`OrderId`, `CustomerId`) is a value object that validates its format once. Pass the value
object across the application; convert to a raw type only at the boundary that needs it.
*Why:* no layer re-parses or re-validates, and two kinds of identifier cannot be mixed up.
*Checked by:* review.

### CONS-005 — Expected outcomes are typed results; exceptions are for bugs and infrastructure; one error mapping per inbound boundary
**SHOULD.** A business outcome that can happen (rejected, not found, already done) is part of the return type, as a
closed set of results. Exceptions signal bugs and infrastructure failures. Each inbound boundary (HTTP, tool,
consumer) maps results and exceptions to its own protocol in one place. Under `architectures/ddd.md`, an aggregate's
business method throws its refusal instead (DOMN-004).
*Why:* the caller cannot forget an expected case, and errors look the same everywhere at a boundary.
*Checked by:* review.

### CONS-006 — Configuration is read once at startup, passed in, and fails fast when missing
**MUST.** Read environment and configuration files in the composition place only (ARCH-005), into typed configuration
objects passed to constructors. A missing required value stops the application at startup. No placeholder defaults for
secrets or endpoints.
*Why:* a misconfigured application fails before serving traffic, not at the first request.
*Checked by:* review.

### CONS-007 — Booleans are named as predicates: `isXxx`, `hasXxx`, `canXxx`
**SHOULD.** Boolean fields, variables, parameters and methods read as a question: `isActive`, `hasCapacity`,
`canMergeTables`, and `shouldXxx` for a decision to take. Never a bare noun or adjective (`active`, `capacity`).
*Why:* `if (table.isActive())` reads as a sentence; `if (table.active())` makes the reader stop.
*Checked by:* review.

### CONS-008 — The diff contains only what the task requires
**MUST.** Solve the task with the smallest change: reuse what exists, leave unrelated code untouched (formatting,
renames, "while I was there" fixes), add no abstraction "for later", and remove what the change made unused. Prefer
fewer lines over elegant-looking boilerplate. Read your own diff before handing it over.
*Why:* small diffs are easier to review, safer to ship and cheaper to revert.
*Checked by:* review.

### CONS-009 — Extract duplication at the third occurrence
**SHOULD.** Two similar blocks may stay as they are; at the third, extract the shared part to the layer that owns it.
Three similar lines are better than a premature abstraction. Business rules are the exception: they are never
duplicated (CONS-003).
*Why:* an abstraction drawn from two cases usually guesses wrong.
*Checked by:* review.

### CONS-010 — Migrate every caller, then delete the old API in the same change
**SHOULD.** When replacing a method, type or endpoint, move all its callers to the new one and delete the old one in
the same change. Two parallel ways to do the same thing are not left behind. A public contract used outside the
repository is deprecated with a removal date instead.
*Why:* a half-finished migration doubles the code paths and the tests.
*Checked by:* review.

### CONS-011 — Comments explain why; a constraint becomes a type, a check or a test
**SHOULD.** A comment explains why the code is as it is (a decision, a trade-off, a non-obvious constraint), never what
it does. A rule written in a comment ("must be called inside a transaction", "never negative") is turned into a type,
a runtime check or a test whenever possible.
*Why:* comments are not executed and drift; types and tests do not.
*Checked by:* review.

### CONS-012 — Changes stay small; one dependency upgrade per change
**SHOULD.** Aim for changes of about a hundred changed lines; split any change above about a thousand (generated code
excluded) into independently reviewable steps. Upgrade one dependency per change.
*Why:* review quality drops with size, and a failing upgrade must be easy to isolate.
*Checked by:* review.

### CONS-013 — Names come from the domain glossary
**SHOULD.** Domain types, methods and fields use the terms of the repository's glossary (`docs/GLOSSARY.md`). A new
domain concept is added to the glossary in the same change. Code, comments, logs and documentation use one language,
English unless `AGENTS.md` says otherwise; when the business speaks another, the glossary gives each business term in
its own language with its name in the code.
*Why:* one name per concept, shared by the code, the team and the business.
*Checked by:* review.

### CONS-014 — Commits follow Conventional Commits; one logical change per commit
**SHOULD.** Messages read `type(scope): summary`, with type among `feat`, `fix`, `refactor`, `test`, `docs`, `build`,
`chore`; the body says why. Each commit holds one logical change and leaves the build green.
*Why:* history becomes searchable, reviewable commit by commit, and usable to generate release notes.
*Checked by:* review (a commit-message hook where the repository has one).

### CONS-015 — Dependencies are pinned, declared in one place and scanned
**SHOULD.** Every dependency has a fixed version: no snapshot, no range, no `latest`. Versions are declared in one
place for the whole repository (a version catalog or a bill of materials). A vulnerability scan runs in the build (or
in the CI when there is one), and a known critical vulnerability fails it.
*Why:* the same commit always builds the same thing, and a vulnerable library is caught before it ships.
*Checked by:* build or CI (the scan), review.
