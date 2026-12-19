# ADR-0001 — Monolithe modulaire, un hexagone par bounded context

Status: proposed · Date: 2026-12-19

## Context
Le service couvre deux bounded contexts, Installation et Parc, reliés par un seul événement (`InstallationCompleted`).
L'environnement cible (celui de Voltalis) déploie des monolithes modulaires sur plusieurs instances derrière HAProxy,
sans Kubernetes. Le projet doit tenir en quatre jours.

## Options considered
- **Deux microservices** : frontière forcée par le réseau, mais deux déploiements, deux bases et un réseau à exploiter
  pour un seul événement échangé.
- **Monolithe modulaire, contextes communiquant par appels directs** : le plus simple, mais la frontière s'érode et
  sortir un contexte plus tard demande de réécrire les appels.
- **Monolithe modulaire, contextes communiquant uniquement par événements (outbox + RabbitMQ)** : un seul déploiement,
  et une frontière qui ne change pas si un contexte devient un service.

## Decision
Monolithe modulaire, un hexagone par bounded context (`com.lab.installation`, `com.lab.parc`), communication
uniquement par événements. Un contexte n'importe jamais l'autre ; `com.lab.shared` ne contient que de la technique.
Raison : un seul artefact à exploiter, avec une frontière déjà prête pour une extraction.

## Consequences
- Les règles de dépendance sont vérifiées par ArchUnit (`ArchitectureTest`) : le build casse si une frontière est
  franchie.
- La communication asynchrone impose l'outbox, l'idempotence du consommateur et une DLQ, même dans un seul processus.
- Les deux contextes partagent la même base MariaDB ; chacun n'écrit que dans ses propres tables.
