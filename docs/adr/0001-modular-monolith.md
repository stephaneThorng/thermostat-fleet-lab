# ADR-0001 — Modular monolith, one hexagon per bounded context

Status: proposed · Date: 2026-12-19

## Context
The service covers two bounded contexts, Installation and Fleet, linked by a single event (`InstallationCompleted`).
The target environment (Voltalis's) deploys modular monoliths on several instances behind HAProxy, without
Kubernetes. The project must fit in four days.

## Options considered
- **Two microservices**: a boundary enforced by the network, but two deployments, two databases and a network to
  operate for a single exchanged event.
- **Modular monolith, contexts talking through direct calls**: the simplest, but the boundary erodes and extracting
  a context later means rewriting the calls.
- **Modular monolith, contexts talking only through events (outbox + RabbitMQ)**: a single deployment, and a boundary
  that does not change if a context becomes a service.

## Decision
Modular monolith, one hexagon per bounded context (`com.lab.installation`, `com.lab.fleet`), communicating only
through events. A context never imports the other; `com.lab.shared` holds technical code only.
Reason: a single artifact to operate, with a boundary already ready for an extraction.

## Consequences
- Dependency rules are checked by ArchUnit (`ArchitectureTest`): the build fails if a boundary is crossed.
- Asynchronous communication requires the outbox, an idempotent consumer and a DLQ, even within a single process.
- Both contexts share the same MariaDB database; each writes only to its own tables.
