# Development conventions

Version **0.7.0** · see `CHANGELOG.md`.

A shared core of conventions, identical in every repository that uses it, so that people and AI coding agents write
code that fits the first time. The core assumes no language and no architecture: those are the repository's choice,
declared in its `AGENTS.md`. These are project norms: they describe what the result must respect, whatever tools
or personal workflow produced it. Each repository adds its own `AGENTS.md` at its root (stack, commands, recipes),
plus `docs/DEVIATIONS.md`, `docs/GLOSSARY.md` and `docs/adr/`.

## Contents

| File | What it covers |
|---|---|
| `architecture.md` | Business rules apart from I/O, dependency direction, transactions, events, ADRs, APIs, migrations (ARCH-nnn) |
| `architectures/hexagonal.md` | Optional: layers, ports and adapters, and their names, for repositories that follow it (HEXA-nnn) |
| `architectures/ddd.md` | Optional, on top of the hexagon: bounded contexts, aggregates, domain events, refusals (DOMN-nnn) |
| `consistency.md` | Imitation, one way per concern, naming, small diffs, glossary (CONS-nnn) |
| `code-design.md` | Composition, flag parameters, command-query separation, short functions, money, exceptions (CODE-nnn) |
| `good-practices.md` | Null-safety, immutability, time, validation, security, idempotence, SOLID (PRAC-nnn) |
| `operations.md` | Timeouts and retries, bounded memory, caches, structured logs (OPER-nnn) |
| `testing.md` | Test pyramid, test-first, behavior over implementation, coverage, definition of done (TEST-nnn) |
| `llm.md` | Optional: prompts, tools and model output in applications that use a language model (LLMS-nnn) |
| `languages/java.md` | Optional: concrete Java rules and default libraries (JAVA-nnn) |
| `languages/java-examples.md` | Java code for each building block of the hexagonal architecture (EX-01 to EX-10) and the aggregate (EX-11) |
| `languages/typescript.md` | Optional: concrete TypeScript rules and default libraries (TSCR-nnn) |
| `languages/typescript-examples.md` | TypeScript code for each building block (EX-01 to EX-11, same blocks as Java) |
| `templates/` | `AGENTS.md`, `CLAUDE.md.template`, `DEVIATIONS.md`, `GLOSSARY.md`, `ADR.md` for a repository |

## When to read which file

- Before any code change: `architecture.md`, `consistency.md`, `code-design.md`, the architecture the repository
  declares (`architectures/hexagonal.md`, with `architectures/ddd.md` when declared, or its `AGENTS.md`), the language file if there is one, and the
  repository's `docs/GLOSSARY.md`.
- When writing a new building block: the matching example in the language's examples file.
- Before writing a test: `testing.md`.
- Before touching external input, identity, time, errors, logs or configuration: `good-practices.md`.
- Before adding an outbound call, a cache, an in-memory store or a log: `operations.md`.
- Before changing a prompt, a tool or the agent, in a repository that uses a language model: `llm.md`.
- Before a structural change: the repository's `docs/adr/`.

## Existing codebases

When a repository did not follow these conventions before, new code follows them and existing code is left as is
outside the task at hand. Known gaps are listed in the repository's `docs/DEVIATIONS.md`; imitate the examples file
and the conventions, not a listed gap.

## Deviating from a rule

Never edit the files of this folder inside a repository. What a deviation needs depends on the rule's strength:

| | **MUST** (non-negotiable) | **SHOULD** (the default) |
|---|---|---|
| Lasting, for the whole repository | An ADR (ARCH-007), then a line in `docs/DEVIATIONS.md` | A line in `docs/DEVIATIONS.md`: "not applicable", or the value the repository uses instead |
| In a single change | Not allowed without an ADR | Justified in the change, with the rule's identifier |

Thresholds written in a rule (function length, coverage) are defaults: a repository sets its own in `AGENTS.md`.

## Rule identifiers

Every rule has a stable identifier: a four-letter prefix and a number (`ARCH-002`). Prefixes: ARCH architecture,
CONS consistency, CODE code design, PRAC good practices, OPER operations, TEST testing, LLMS language models, and one
per language (JAVA for Java, TSCR for TypeScript). Cite the identifier in reviews, deviations and ADRs. Each rule
states its strength (**MUST** or **SHOULD**), why it exists, and what checks it. HEXA marks the optional hexagonal
architecture file, DOMN the optional domain-driven design file.

## Tools

*Checked by* names a tool (an architecture test, a null checker, a linter, a quality server such as SonarQube) only
as the way to check the rule when the repository has that tool. Without it, the rule is checked in review: no rule
requires installing a tool, and adding one is the repository's decision (an `AGENTS.md` line or an ADR).

## Evolving the conventions

When the same mistake comes back, fix it at the highest level that works, in this order:
1. **Design**: make the mistake impossible (a type, a module boundary, an interface).
2. **Automated checks** the repository already has: the compiler, a linter, the formatter, a dependency check, a test.
3. **Documentation**: a rule in this folder or a line in `AGENTS.md`, only when nothing above can express it.

A new rule starts from a signal: the same review comment made twice, or a mistake an agent repeats. A rule that a
tool can check is added to the tool, and its text here stays short. Rule identifiers change only in a structural
release, whose `CHANGELOG.md` entry gives the mapping from the old ones.

Each change gets a `CHANGELOG.md` entry and a version: patch for wording and examples, minor for a new rule or a
stricter rule (a new MUST included), major for a change of structure (files, identifiers, the meaning of MUST and
SHOULD). When a change could alter what an agent writes, the real-task checks of the conventions' source
repository run again (`evals/README.md`).

## Install and update

Install in a repository:
1. Copy this folder to `docs/conventions/`.
2. Copy `templates/AGENTS.md` to the repository root and fill it from the actual code. If the repository has no
   `CLAUDE.md`, copy `templates/CLAUDE.md.template` to the root as `CLAUDE.md` (the suffix keeps Claude Code from
   loading the template as instructions while it lives in this folder).
   If it already has one, add the line `@AGENTS.md` to it.
3. Copy `templates/DEVIATIONS.md` and `templates/GLOSSARY.md` to `docs/`, and create `docs/adr/` from
   `templates/ADR.md`. Fill them from the actual code.
4. Fill the *Architecture* section of `AGENTS.md` (ARCH-010), and the table *How the conventions are enforced
   here* with the tools the repository already has. Adding a tool is optional, decided by the repository.

The source repository's `scripts/sync.py` does step 1 and copies the templates of steps 2 and 3 that the repository
lacks; filling them stays manual.

Update: run `scripts/sync.py` again, or replace `docs/conventions/` as a whole with the new version, then read the
new `CHANGELOG.md` entries and adjust `AGENTS.md` and `docs/`. Never edit `docs/conventions/` in place: adapt a rule in
`docs/DEVIATIONS.md` or `AGENTS.md`.
