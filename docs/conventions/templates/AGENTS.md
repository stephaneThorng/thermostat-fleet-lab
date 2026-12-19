# AGENTS.md

## What this repo is
<!-- 2-3 lines: what the application does, for whom, and its main entry points. -->

## Mandatory reading
A trivial change (text, comment, configuration value, a rename inside one file) needs only this file. Before
creating a building block or changing a behavior, read:
1. `docs/conventions/architecture.md`, `docs/conventions/consistency.md`, `docs/conventions/code-design.md`, the
   architecture below and `docs/GLOSSARY.md`.
2. The language file `docs/conventions/languages/<language>.md`, and its examples file when writing a new building
   block. <!-- name the files, e.g. java.md and java-examples.md; delete this item if no language file exists -->
3. `docs/conventions/testing.md` before writing a test; `docs/conventions/good-practices.md` before touching external
   input, identity, time, errors, logs or configuration; `docs/conventions/operations.md` before adding an outbound
   call, a cache, an in-memory store or a log; `docs/adr/` before a structural change.
4. `docs/conventions/llm.md` before changing a prompt, a tool or the agent. <!-- delete if no language model -->
5. `docs/DEVIATIONS.md` before imitating existing code: imitate the examples and the conventions, not a listed gap.

## Definition of done
- Every behavior change comes with its tests, written first (TEST-005).
- The diff contains only what the task requires (CONS-008). A gap you notice outside the task (rule identifier,
  file) is reported in your final answer, not fixed: the user decides whether to fix it or list it in
  `docs/DEVIATIONS.md`.
- The full build command below is green (TEST-007); a change visible from outside was exercised for real (TEST-009).

## Stack
<!-- Language and version, frameworks, database, build tool, notable libraries. One line each. -->

## Commands
<!-- Say whether a CI runs these checks or whether they run locally only. A validation ladder, then the other commands:
     1. one test while iterating; 2. the tests of the module before finishing; 3. the full build to declare done.
     Then: run the app, start local dependencies, format the code. Required environment variables and where their
     local values live. -->

## Architecture
<!-- ARCH-010. Either: "Follow `docs/conventions/architectures/hexagonal.md`" (and `architectures/ddd.md` for
     aggregates and bounded contexts). Or the repository's own, in a few lines:
     its layers or modules, what may depend on what, where business rules, entry points, outside-system code and the
     composition place live. In an existing code base, describe the structure already there. -->

## Layout
<!-- Define path shorthands first (e.g. $M = base package folder). Then modules or folders and their role in the
     architecture above. -->

## How the conventions are enforced here
<!-- Table: rule identifier(s) → mechanism the repository has (test class, compiler check, formatter, linter,
     quality server); everything else is review. -->

## Recipes
<!-- Step-by-step for the frequent changes: add a business operation, an entry point (HTTP route, tool, consumer),
     code reaching an outside system, a migration. For each: files to create (paths), the example to imitate (EX-nn of
     the examples file), where to wire it, which test to write. Repository-specific steps only: what the examples file
     cannot know. -->

## Pitfalls
<!-- Traps specific to this stack or repository that cost time when unknown. -->

## Conventions version
<!-- The version of docs/conventions/ in use, e.g. 0.2.0. -->
