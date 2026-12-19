# ADR-0003 — Spring Modulith to verify and document modules, not to publish events

Status: proposed · Date: 2026-12-19

## Context
The project is a DDD x hexagonal modular monolith on Spring Boot (ADR-0001, ADR-0002). Spring Modulith brings two
distinct things: verification and documentation of the boundaries between modules on one side, an event publication
registry with externalization to RabbitMQ (a ready-made outbox) on the other. The brief asks to build the outbox
yourself (relay, `FOR UPDATE SKIP LOCKED`, `messageId`, already-processed messages, DLQ) and to be able to explain it
in the interview.

## Options considered
- **Without Spring Modulith**: ArchUnit is enough for the rules, but no module diagrams and no "module" view.
- **Spring Modulith for verification and documentation only**: `ApplicationModules.verify()` and `Documenter`, with no
  runtime effect.
- **Full Spring Modulith, event registry included**: less code, but it replaces the outbox, the relay and the
  idempotence the project is meant to practise.

## Decision
Spring Modulith for verification and documentation only: `spring-modulith-api` (annotations) and
`spring-modulith-starter-test`. No `spring-modulith-starter-core` (it enables `moments`), no
`spring-modulith-events-*`.
- Modules: `installation`, `fleet` (`allowedDependencies = "shared :: outbox"`) and `shared`, of which only the named
  interface `outbox` may be used by the contexts.
- `ModularityTest` verifies the modules and writes the diagrams (C4, PlantUML) to `target/spring-modulith-docs`.
- The brief's rules stay in `ArchitectureTest` (ArchUnit), as the brief asks.

Reason: we gain verification and documentation of the boundaries without hiding the outbox, which is what must be
explained.

## Consequences
- Two architecture tests overlap on context isolation: ArchUnit for the brief's rules, Modulith for the per-module view
  and the diagrams.
- The Spring Modulith event registry (Event Publication Registry, `@Externalized`) may be evaluated as a last step,
  once the hand-written outbox exists: a new ADR will then say whether it replaces it.
- One more dependency, versioned by its own BOM (`spring-modulith-bom`), absent from the Spring Boot BOM.
