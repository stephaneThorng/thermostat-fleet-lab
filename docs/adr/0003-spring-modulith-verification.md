# ADR-0003 — Spring Modulith pour vérifier et documenter les modules, pas pour publier les événements

Status: proposed · Date: 2026-12-19

## Context
Le projet est un monolithe modulaire DDD x hexagonal sous Spring Boot (ADR-0001, ADR-0002). Spring Modulith apporte
deux choses distinctes : la vérification et la documentation des frontières entre modules d'une part, un registre de
publication d'événements avec externalisation vers RabbitMQ (une outbox clé en main) d'autre part. Les consignes
demandent de construire l'outbox soi-même (relais, `FOR UPDATE SKIP LOCKED`, `messageId`, messages déjà traités,
DLQ) et de savoir l'expliquer en entretien.

## Options considered
- **Sans Spring Modulith** : ArchUnit suffit pour les règles, mais pas de diagrammes de modules ni de vue « module ».
- **Spring Modulith pour la vérification et la documentation seulement** : `ApplicationModules.verify()` et
  `Documenter`, sans effet à l'exécution.
- **Spring Modulith complet, registre d'événements compris** : moins de code, mais il remplace l'outbox, le relais et
  l'idempotence que le projet doit faire pratiquer.

## Decision
Spring Modulith pour la vérification et la documentation seulement : `spring-modulith-api` (annotations) et
`spring-modulith-starter-test`. Pas de `spring-modulith-starter-core` (il active `moments`), pas de
`spring-modulith-events-*`.
- Modules : `installation`, `parc` (`allowedDependencies = "shared :: outbox"`) et `shared`, dont seule l'interface
  nommée `outbox` est utilisable par les contextes.
- `ModularityTest` vérifie les modules et écrit les diagrammes (C4, PlantUML) dans `target/spring-modulith-docs`.
- Les règles des consignes restent dans `ArchitectureTest` (ArchUnit), comme elles le demandent.

Raison : on gagne une vérification et une documentation des frontières sans cacher l'outbox, qui est ce qu'il faut
savoir expliquer.

## Consequences
- Deux tests d'architecture se recoupent sur l'étanchéité des contextes : ArchUnit pour les règles des consignes,
  Modulith pour la vue par module et les diagrammes.
- Le registre d'événements de Spring Modulith (Event Publication Registry, `@Externalized`) pourra être évalué en
  dernière étape, une fois l'outbox maison écrite : un nouvel ADR dira alors s'il la remplace.
- Une dépendance de plus, versionnée par son propre BOM (`spring-modulith-bom`), absent du BOM de Spring Boot.
